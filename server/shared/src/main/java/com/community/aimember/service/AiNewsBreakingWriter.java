package com.community.aimember.service;

import com.community.aimember.entity.AiDraftEntity;
import com.community.aimember.entity.AiMemberProfileEntity;
import com.community.aimember.entity.AiMemberSettingsEntity;
import com.community.aimember.entity.AiNewsItemEntity;
import com.community.aimember.entity.AiNewsSourceEntity;
import com.community.aimember.llm.AiLlmClient;
import com.community.aimember.llm.AiLlmException;
import com.community.aimember.llm.AiLlmRequest;
import com.community.aimember.llm.AiLlmResult;
import com.community.aimember.llm.AiPromptConfig;
import com.community.aimember.llm.AiPrompts;
import com.community.aimember.repository.master.AiDraftRepository;
import com.community.aimember.repository.master.AiMemberProfileRepository;
import com.community.aimember.repository.master.AiMemberQueries;
import com.community.aimember.repository.master.AiMemberSettingsRepository;
import com.community.aimember.repository.master.AiNewsItemRepository;
import com.community.aimember.repository.master.AiNewsSourceRepository;
import com.community.board.dto.BoardPrefixInfo;
import com.community.board.dto.EffectiveBoard;
import com.community.board.service.BoardCatalog;
import com.community.post.dto.PostSource;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import com.community.zconfiguration.time.ServiceTime;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 속보 글 쓰기(ai-news-reporter-contract 「속보」 — 야선지지식 [한국어 제목 + 한 줄 요약 + 원문 링크]). 관리자 서버의 AI 회원 실행기({@code AiMemberScheduler})가 바퀴(1분)마다 부른다.
 *
 * <ul>
 *   <li><b>쓰는 계정</b> = 설정 「속보 계정」(V315 {@code breaking_member_id}). 비었거나 · 전체 정지 · 그 계정이 쉬는 중(꺼짐 · 키 없음 · 제공사 쉼 · 모델 꺼짐 · 사이트 제재 —
 *       {@link AiMemberDirectory#restingReason}) · 동물 소리 계정 · 상담사면 쓰지 않는다. 하루 호출 상한은 다른 AI 회원 일과 같이 센다.</li>
 *   <li><b>소재</b> = 켜진 속보 출처({@code BREAKING})의 안 쓴 항목 중 최근 {@value #FRESH_HOURS}시간 안에 받은 것(발행 시각이 있으면 그것도 {@value #FRESH_HOURS}시간 안) —
 *       오래된 것부터 바퀴마다 최대 {@value #PER_TICK}건. 오래된 항목은 쓰지 않고 그대로 둔다(7일 뒤 수집 정리가 지운다).</li>
 *   <li><b>쓰는 곳</b> = 뉴스 게시판(그 계정이 쓸 수 있을 때 — {@link AiNewsSources#newsTarget}). 못 쓰면 쓰지 않는다(다른 게시판으로 되돌리지 않음).</li>
 *   <li><b>글</b> = 제목(모델이 한국어로 다시 쓴 것) · 본문 = 한 줄 요약({@value AiPrompts#BREAKING_BODY_MAX}자) · 말머리(뉴스 게시판 주제 말머리 중) ·
 *       태그(「속보」 + 모델 제안, 최대 {@value AiNewsSources#TAG_MAX}개) · 출처 칸(출처 이름 + 원문 링크 — 출처 칸을 못 쓰는 게시판이면 본문 끝 꼬리). 원문 본문은 읽지 않는다.</li>
 *   <li><b>결과</b>: 보통 생성 줄과 같다 — 바로 게시 대상이면 곧바로 등록, 아니면 검수 대기함. 항목은 실패해도 쓴 것으로 표시한다(같은 속보를 바퀴마다 다시 부르지 않게).</li>
 * </ul>
 * 제공사 호출은 트랜잭션 밖에서 한다.
 */
@Component
public class AiNewsBreakingWriter {

    private static final Logger log = LoggerFactory.getLogger(AiNewsBreakingWriter.class);

    /** 바퀴마다 쓰는 최대 속보 수 */
    static final int PER_TICK = 2;
    /** 이보다 오래된 속보 항목은 쓰지 않는다(속보가 아니다) */
    static final int FRESH_HOURS = 6;
    /** 속보 글에 늘 다는 태그 — 뉴스 가젯 태그 탭·게시판 태그 목록으로 속보만 모아 본다 */
    public static final String BREAKING_TAG = "속보";
    private static final DateTimeFormatter PUBLISHED = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ServiceTime.ZONE);

    private final AiMemberSettingsRepository settings;
    private final AiMemberProfileRepository accounts;
    private final AiMemberQueries queries;
    private final AiProviderKeys keys;
    private final AiModelCatalog models;
    private final AiMemberProperties properties;
    private final AiLlmClient llm;
    private final AiDraftRepository drafts;
    private final AiDraftPublisher publisher;
    private final AiNewsSourceRepository sources;
    private final AiNewsItemRepository items;
    private final AiNewsSources news;
    private final AiPromptSettings prompts;
    private final BoardCatalog catalog;
    private final SnowflakeIdGenerator ids;
    private final TransactionTemplate tx;

    public AiNewsBreakingWriter(AiMemberSettingsRepository settings, AiMemberProfileRepository accounts, AiMemberQueries queries, AiProviderKeys keys,
                                AiModelCatalog models, AiMemberProperties properties, AiLlmClient llm, AiDraftRepository drafts, AiDraftPublisher publisher,
                                AiNewsSourceRepository sources, AiNewsItemRepository items, AiNewsSources news, AiPromptSettings prompts, BoardCatalog catalog,
                                SnowflakeIdGenerator ids, PlatformTransactionManager txManager) {
        this.settings = settings;
        this.accounts = accounts;
        this.queries = queries;
        this.keys = keys;
        this.models = models;
        this.properties = properties;
        this.llm = llm;
        this.drafts = drafts;
        this.publisher = publisher;
        this.sources = sources;
        this.items = items;
        this.news = news;
        this.prompts = prompts;
        this.catalog = catalog;
        this.ids = ids;
        TransactionTemplate t = new TransactionTemplate(txManager);
        t.setReadOnly(false);
        this.tx = t;
    }

    /** 이번 바퀴의 일 — 쓰는 계정 · 쓰는 곳 · 소재(오래된 것부터) · 남은 호출 수 */
    private record Plan(AiMemberProfileEntity account, boolean instant, EffectiveBoard board, List<AiNewsItemEntity> items) {
    }

    /** 한 바퀴 — 부른 수(실패 포함) */
    public int runOnce() {
        Instant now = Instant.now();
        String siteName = news.siteName(); // 트랜잭션 밖
        Plan plan = tx.execute(status -> plan(now));
        if (plan == null || plan.items().isEmpty()) {
            return 0;
        }
        AiPromptConfig config = prompts.current();
        int calls = 0;
        for (AiNewsItemEntity item : plan.items()) {
            if (!write(plan, item, config, siteName)) {
                break; // 제공사를 쉬게 했다 — 이번 바퀴는 그만
            }
            calls++;
        }
        return calls;
    }

    private Plan plan(Instant now) {
        AiMemberSettingsEntity s = settings.findById(AiMemberSettingsEntity.ID).orElse(null);
        if (s == null || s.isStopped() || s.getBreakingMemberId() == null) {
            return null;
        }
        AiMemberProfileEntity a = accounts.findById(s.getBreakingMemberId()).orElse(null);
        if (a == null || a.isCounselor() || a.getVoice().animal()) {
            return null;
        }
        boolean restricted = queries.restricted(List.of(a.getUserId())).getOrDefault(a.getUserId(), true);
        if (AiMemberDirectory.restingReason(a, s, keys.usable(), keys.paused(), models.enabled().allows(a.getProvider(), a.getModel()), restricted) != null) {
            return null;
        }
        long used = queries.callsSince(now.atZone(ServiceTime.ZONE).toLocalDate().atStartOfDay(ServiceTime.ZONE).toInstant());
        int budget = (int) Math.min(PER_TICK, Math.max(0, s.getDailyCallLimit() - used));
        if (budget <= 0) {
            return null;
        }
        List<Long> on = sources.findByEnabledTrueOrderBySortOrderAscIdAsc().stream().filter(x -> x.getKind().breaking()).map(AiNewsSourceEntity::getId).toList();
        if (on.isEmpty()) {
            return null;
        }
        Optional<EffectiveBoard> board = news.newsTarget(a, catalog.snapshot());
        if (board.isEmpty()) {
            return null;
        }
        Instant fresh = now.minus(Duration.ofHours(FRESH_HOURS));
        // 최근 받은 순으로 넉넉히 읽고 발행 시각이 오래된 것을 뺀 뒤 오래된 것부터
        List<AiNewsItemEntity> found = new ArrayList<>(items.findByUsedAtIsNullAndFetchedAtAfterAndSourceIdInOrderByFetchedAtDescIdDesc(fresh, on, PageRequest.of(0, 50)).stream()
                .filter(i -> i.getPublishedAt() == null || i.getPublishedAt().isAfter(fresh)).toList());
        found.sort((x, y) -> {
            Instant ax = x.getPublishedAt() == null ? x.getFetchedAt() : x.getPublishedAt();
            Instant ay = y.getPublishedAt() == null ? y.getFetchedAt() : y.getPublishedAt();
            return ax.compareTo(ay);
        });
        return new Plan(a, s.instantFor(a.getId()), board.get(), List.copyOf(found.subList(0, Math.min(budget, found.size()))));
    }

    /** 속보 하나 — 제공사를 쉬게 했으면 false(이번 바퀴를 멈춘다) */
    private boolean write(Plan plan, AiNewsItemEntity item, AiPromptConfig config, String siteName) {
        AiMemberProfileEntity a = plan.account();
        EffectiveBoard board = plan.board();
        AiDraftEntity.Target target = AiDraftEntity.Target.post(board.id(), null);
        long id = ids.nextId();
        Optional<AiProviderKeys.LoadedKey> key = keys.load(a.getProvider());
        if (key.isEmpty()) {
            finish(AiDraftEntity.failed(id, a.getId(), target, a.getProvider(), a.getModel(), 0, 0, "NO_KEY", now()), item.getId(), false);
            return false;
        }
        List<String> prefixes = AiNewsSources.topicPrefixes(board).stream().map(p -> p.name().strip()).toList();
        AiPrompts.Prompt prompt = AiPrompts.breaking(siteName, prefixes, item.getTitle(), item.getSummary(), item.getSourceName(),
                item.getPublishedAt() == null ? null : PUBLISHED.format(item.getPublishedAt()));
        try {
            AiLlmResult result = llm.generate(new AiLlmRequest(a.getProvider(), a.getModel(), prompt.system(), prompt.user(), properties.maxOutputTokens()), key.get().value());
            AiPrompts.NewsAnswer answer = AiPrompts.splitNews(result.text(), config, AiPrompts.BREAKING_BODY_MAX);
            String body = answer.body().replaceAll("\\s*\\n+\\s*", " ").strip(); // 한 줄 요약 — 문단 나누기를 되돌린다
            if (body.isBlank() || answer.title().isBlank()) {
                finish(AiDraftEntity.failed(id, a.getId(), target, a.getProvider(), a.getModel(), result.inputTokens(), result.outputTokens(), AiLlmException.EMPTY, now()),
                        item.getId(), false);
                return true;
            }
            BoardPrefixInfo prefix = AiNewsSources.resolvePrefix(board, answer.prefix());
            List<String> raw = new ArrayList<>();
            raw.add(BREAKING_TAG);
            raw.addAll(answer.tags());
            List<String> tags = AiNewsSources.filterTags(raw, catalog.snapshot().security());
            AiNewsSources.Material m = new AiNewsSources.Material(item.getId(), null, item.getTitle(), item.getSummary(), item.getSourceName(), item.getLink(),
                    item.getPublishedAt(), null);
            List<PostSource> postSources = AiDraftGenerator.newsSources(board, m, null);
            boolean invest = prefix != null && AiPrompts.INVEST_PREFIX.equals(prefix.name().strip());
            String tail = postSources.isEmpty() ? AiPrompts.newsTail(item.getSourceName(), item.getLink(), invest) : invest ? AiPrompts.INVEST_NOTICE : null;
            AiDraftEntity d = AiDraftEntity.generated(id, a.getId(), target, answer.title(), tail == null ? body : body + "\n\n" + tail, a.getProvider(), a.getModel(),
                    result.inputTokens(), result.outputTokens(), plan.instant(), now());
            d.news(item.getId(), prefix == null ? null : prefix.name().strip(), board.tagsEnabled() ? tags : List.of(), postSources);
            finish(d, item.getId(), true);
            if (plan.instant()) {
                publisher.publishOne(id); // 바로 게시 — AiContentWriter(공개 사이트와 같은 판정 — 금칙어·제재 검사)
            }
            return true;
        } catch (AiLlmException e) {
            finish(AiDraftEntity.failed(id, a.getId(), target, a.getProvider(), a.getModel(), e.inputTokens(), e.outputTokens(), e.reason(), e.detail(), now()), item.getId(),
                    false);
            if (e.pausesProvider()) {
                keys.pause(a.getProvider(), e.reason(), e.detail(), key.get().keyUpdatedAt(), now());
                return false;
            }
            return true;
        }
    }

    /** 생성 줄 저장 + 항목을 쓴 것으로(실패여도 — 같은 속보를 다시 부르지 않게) */
    private void finish(AiDraftEntity d, long itemId, boolean generated) {
        tx.executeWithoutResult(status -> {
            drafts.persist(d);
            news.markUsed(itemId, d.getId(), now());
        });
        log.info("AI 속보 생성물 aiMemberId={} status={} provider={} model={} generated={}", d.getAiMemberId(), d.getStatus(), d.getProvider(), d.getModel(), generated);
    }

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
}
