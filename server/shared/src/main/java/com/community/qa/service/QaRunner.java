package com.community.qa.service;

import com.community.aimember.entity.AiDraftEntity;
import com.community.aimember.entity.AiDraftKind;
import com.community.aimember.entity.AiDraftStatus;
import com.community.aimember.entity.AiMemberProfileEntity;
import com.community.aimember.entity.AiMemberSettingsEntity;
import com.community.aimember.llm.AiLlmClient;
import com.community.aimember.llm.AiLlmException;
import com.community.aimember.llm.AiLlmRequest;
import com.community.aimember.llm.AiLlmResult;
import com.community.aimember.llm.AiPiiMasker;
import com.community.aimember.llm.AiPrompts;
import com.community.aimember.llm.AiQaPrompts;
import com.community.aimember.repository.master.AiDraftRepository;
import com.community.aimember.repository.master.AiMemberProfileRepository;
import com.community.aimember.repository.master.AiMemberQueries;
import com.community.aimember.repository.master.AiMemberSettingsRepository;
import com.community.aimember.service.AiDraftPublisher;
import com.community.aimember.service.AiMemberDirectory;
import com.community.aimember.service.AiModelCatalog;
import com.community.aimember.service.AiProviderKeys;
import com.community.board.dto.BoardCatalogSnapshot;
import com.community.board.dto.BoardPrefixInfo;
import com.community.board.dto.EffectiveBoard;
import com.community.board.service.BoardCatalog;
import com.community.post.entity.PostEntity;
import com.community.post.repository.master.PostRepository;
import com.community.qa.entity.QaAiState;
import com.community.qa.entity.QaPostEntity;
import com.community.qa.repository.master.QaPostRepository;
import com.community.qa.repository.master.QaQueries;
import com.community.qa.repository.master.QaRowStore;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 질문·답변 AI 첫 답 실행기의 한 바퀴(ai-robot-lab-contract 「질문·답변」) — 관리자 서버의 AI 회원 실행기({@code AiMemberScheduler}, 1분 · 잠금 {@code ai-member-runner})가 바퀴마다
 * AI 연애상담소 다음 차례로 부른다(api 서버에는 배치가 없다). 활동 시간대·「글 쓰는 때」·하루 호출 상한·{@code calls-per-tick} 과 상관없이 돈다 — 양은 질문 하루 상한(회원당 · 사이트)이 정한다.
 * 전체 정지 중이거나 도우미가 없거나 꺼져 있으면 아무것도 하지 않는다(질문은 판정 전으로 남고, 24시간이 지나면 판정하지 않는다).
 *
 * <ol>
 *   <li><b>새 질문 판정</b>({@value #TRIAGE_BATCH}개씩 — 「질문·답변 쓰기」 게시판 · 24시간 안 · 회원 글 · 비밀글·소모임 아님 · AI 제외 끈 회원 · 판정 전): 위험 낱말(상담소 목록)이면
 *       {@code SKIPPED/RISK}, 회원 하루 상한이면 {@code MEMBER_LIMIT}, 사이트 하루 상한이면 {@code SITE_LIMIT}(글은 그대로 — 글쓰기를 막지 않는다), 아니면 {@code WAITING}(답할 도우미를 적는다).</li>
 *   <li><b>답</b>({@code WAITING}): 이미 도우미 원댓글이 있으면 {@code ANSWERED}. 대기·승인 생성 줄이 있으면 {@code REVIEW}, 버린 줄이 있으면 {@code SKIPPED/REJECTED}.
 *       실패가 {@value QaRules#ANSWER_ATTEMPTS}번이거나 글 + {@link QaRules#GIVE_UP} 이 지나면 {@code SKIPPED/FAILED}. 아니면 하나 만든다 — 답에 위험 낱말·개인정보 모양이 있으면 검수 대기함
 *       ({@code REVIEW}), 아니면 바로 게시({@link AiDraftPublisher#publishOne} — 공개 사이트와 같은 쓰기 판정). 키 없음·결제 부족·키 오류는 보통 AI 회원과 같다(실패 줄 + {@link AiProviderKeys#pause}).</li>
 * </ol>
 * 제공사 호출은 트랜잭션 밖에서 한다. 한 바퀴 호출 상한 {@value #CALLS_PER_TICK}.
 */
@Component
public class QaRunner {

    private static final Logger log = LoggerFactory.getLogger(QaRunner.class);

    static final int TRIAGE_BATCH = 20;
    static final int WAITING_BATCH = 20;
    static final int CALLS_PER_TICK = 8;

    private final QaQueries queries;
    private final QaPostRepository rows;
    private final QaRowStore rowStore;
    private final AiMemberProfileRepository accounts;
    private final AiMemberSettingsRepository settings;
    private final AiMemberQueries aiQueries;
    private final AiProviderKeys keys;
    private final AiModelCatalog models;
    private final AiLlmClient llm;
    private final AiDraftRepository drafts;
    private final AiDraftPublisher publisher;
    private final BoardCatalog catalog;
    private final PostRepository posts;
    private final SnowflakeIdGenerator ids;
    private final TransactionTemplate tx;

    public QaRunner(QaQueries queries, QaPostRepository rows, QaRowStore rowStore, AiMemberProfileRepository accounts, AiMemberSettingsRepository settings,
                    AiMemberQueries aiQueries, AiProviderKeys keys, AiModelCatalog models, AiLlmClient llm, AiDraftRepository drafts, AiDraftPublisher publisher,
                    BoardCatalog catalog, PostRepository posts, SnowflakeIdGenerator ids, PlatformTransactionManager txManager) {
        this.queries = queries;
        this.rows = rows;
        this.rowStore = rowStore;
        this.accounts = accounts;
        this.settings = settings;
        this.aiQueries = aiQueries;
        this.keys = keys;
        this.models = models;
        this.llm = llm;
        this.drafts = drafts;
        this.publisher = publisher;
        this.catalog = catalog;
        this.posts = posts;
        this.ids = ids;
        this.tx = new TransactionTemplate(txManager);
    }

    /** 이번 바퀴 — 설정 · 도우미 · 도우미가 지금 쓸 수 있는가 · 질문 게시판 · 게시판 목록 사본 */
    private record Ctx(AiMemberSettingsEntity settings, AiMemberProfileEntity helper, boolean usable, Set<Long> boardIds, BoardCatalogSnapshot snapshot,
                       AtomicBoolean pausedNow) {
    }

    /** 한 바퀴 — 제공사 호출 수(실패 포함) */
    public int runOnce() {
        Instant now = Instant.now();
        Ctx ctx = tx.execute(status -> load());
        if (ctx == null) {
            return 0;
        }
        triage(ctx, now);
        List<QaPostEntity> waiting = tx.execute(status -> queries.waitingRows(WAITING_BATCH));
        int calls = 0;
        for (QaPostEntity row : waiting == null ? List.<QaPostEntity>of() : waiting) {
            if (calls >= CALLS_PER_TICK) {
                break;
            }
            calls += answer(ctx, row.getPostId());
        }
        return calls;
    }

    private Ctx load() {
        AiMemberSettingsEntity s = settings.findById(AiMemberSettingsEntity.ID).orElse(null);
        if (s == null || s.isStopped()) {
            return null;
        }
        BoardCatalogSnapshot snap = catalog.snapshot();
        Set<Long> boardIds = QaRules.qaBoardIds(snap);
        AiMemberProfileEntity helper = accounts.findFirstByQaHelperTrue().orElse(null);
        if (boardIds.isEmpty() || helper == null || !helper.isEnabled()) {
            return null; // 질문 게시판이 없거나 도우미가 없거나 꺼져 있다 — 운영자가 켜기 전에는 판정하지 않는다
        }
        boolean restricted = aiQueries.restricted(List.of(helper.getUserId())).getOrDefault(helper.getUserId(), true);
        boolean usable = AiMemberDirectory.restingReason(helper, s, keys.usable(), keys.paused(), models.enabled().allows(helper.getProvider(), helper.getModel()),
                restricted) == null;
        return new Ctx(s, helper, usable, boardIds, snap, new AtomicBoolean(false));
    }

    // ── 1. 새 질문 판정 ─────────────────────────────────────────────────────

    private void triage(Ctx ctx, Instant now) {
        List<QaQueries.NewPost> fresh = tx.execute(status -> queries.untriaged(ctx.boardIds(), now.minus(QaRules.TRIAGE_LOOKBACK), now, now, TRIAGE_BATCH));
        for (QaQueries.NewPost p : fresh == null ? List.<QaQueries.NewPost>of() : fresh) {
            PostEntity post = tx.execute(status -> posts.findById(p.postId()).orElse(null));
            if (post == null) {
                continue;
            }
            Optional<String> word = QaRules.riskWord(post.getTitle(), AiQaPrompts.questionText(post));
            String verdict = tx.execute(status -> {
                rowStore.ensure(p.postId(), p.boardId(), p.authorId(), p.createdAt(), now());
                QaPostEntity row = rows.findWithLockByPostId(p.postId()).orElse(null);
                if (row == null || row.getAiState() != null) {
                    return null; // 다른 곳이 먼저 판정했다
                }
                if (word.isPresent()) {
                    row.skip(QaPostEntity.SKIP_RISK, now());
                    return QaPostEntity.SKIP_RISK;
                }
                AiMemberSettingsEntity.QaLimits limits = ctx.settings().getQaLimits();
                Instant day = QaRules.startOfDay(now);
                if (queries.queuedSince(p.authorId(), day) >= limits.memberDaily()) {
                    row.skip(QaPostEntity.SKIP_MEMBER_LIMIT, now());
                    return QaPostEntity.SKIP_MEMBER_LIMIT;
                }
                if (queries.queuedSince(null, day) >= limits.siteDaily()) {
                    row.skip(QaPostEntity.SKIP_SITE_LIMIT, now());
                    return QaPostEntity.SKIP_SITE_LIMIT;
                }
                row.queue(ctx.helper().getId(), ctx.helper().getUserId(), now());
                return QaAiState.WAITING.name();
            });
            if (verdict != null) {
                log.info("질문 판정 postId={} 결과={}", p.postId(), verdict);
            }
        }
    }

    // ── 2. 답 ──────────────────────────────────────────────────────────────

    /** @return 호출 수(0 또는 1) */
    private int answer(Ctx ctx, long postId) {
        QaPostEntity row = tx.execute(status -> rows.findById(postId).orElse(null));
        if (row == null || row.getAiState() != QaAiState.WAITING || row.getHelperId() == null || row.getHelperUserId() == null) {
            return 0;
        }
        PostEntity post = tx.execute(status -> posts.findById(postId).orElse(null));
        Instant now = Instant.now();
        if (post == null || post.isGoneAt(now) || post.isHiddenAt(now) || post.isSecret()) {
            settle(postId, r -> r.skip(QaPostEntity.SKIP_UNAVAILABLE, now()));
            return 0;
        }
        long helperId = row.getHelperId();
        long helperUserId = row.getHelperUserId();
        if (Boolean.TRUE.equals(tx.execute(status -> queries.answerId(postId, helperUserId).isPresent()))) {
            settle(postId, r -> r.answered(now()));
            return 0;
        }
        List<AiDraftEntity> made = tx.execute(status -> queries.drafts(postId, helperId));
        List<AiDraftEntity> mine = made == null ? List.of() : made;
        if (mine.stream().anyMatch(d -> d.getStatus() == AiDraftStatus.PENDING || d.getStatus() == AiDraftStatus.APPROVED)) {
            settle(postId, r -> r.review(now())); // 검수 대기함(또는 곧 등록) — 운영자 몫
            return 0;
        }
        if (mine.stream().anyMatch(d -> d.getStatus() == AiDraftStatus.DISCARDED)) {
            settle(postId, r -> r.skip(QaPostEntity.SKIP_REJECTED, now()));
            return 0;
        }
        if (mine.stream().anyMatch(d -> d.getStatus() == AiDraftStatus.PUBLISHED)) {
            settle(postId, r -> r.answered(now())); // 게시했지만 댓글이 지워졌다 — 다시 만들지 않는다(공개 칸은 REMOVED)
            return 0;
        }
        long failed = mine.stream().filter(d -> d.getStatus() == AiDraftStatus.FAILED).count();
        if (failed >= QaRules.ANSWER_ATTEMPTS || now.isAfter(post.getCreatedAt().plus(QaRules.GIVE_UP))) {
            settle(postId, r -> r.skip(QaPostEntity.SKIP_FAILED, now()));
            return 0;
        }
        AiMemberProfileEntity helper = helperId == ctx.helper().getId() ? ctx.helper() : tx.execute(status -> accounts.findById(helperId).orElse(null));
        if (helper == null || !helper.isQaHelper()) {
            settle(postId, r -> r.skip(QaPostEntity.SKIP_OFF, now())); // 판정 뒤 도우미를 바꿨거나 지웠다
            return 0;
        }
        if (helper != ctx.helper() || !ctx.usable() || ctx.pausedNow().get()) {
            return 0; // 도우미가 지금 쉰다(키 없음·결제 부족·모델 꺼짐·제재) — 시한 안이면 다음 바퀴에
        }
        return generate(ctx, helper, row, post) ? 1 : 0;
    }

    /** 제공사를 한 번 부른다 — 불렀으면 true */
    private boolean generate(Ctx ctx, AiMemberProfileEntity helper, QaPostEntity row, PostEntity post) {
        AiDraftEntity.Target target = new AiDraftEntity.Target(AiDraftKind.COMMENT, row.getBoardId(), null, row.getPostId(), null, null, row.getAuthorId(), false, null);
        long id = ids.nextId();
        Optional<AiProviderKeys.LoadedKey> key = keys.load(helper.getProvider());
        if (key.isEmpty()) {
            save(AiDraftEntity.failed(id, helper.getId(), target, helper.getProvider(), helper.getModel(), 0, 0, "NO_KEY", now()));
            ctx.pausedNow().set(true);
            return false;
        }
        EffectiveBoard board = ctx.snapshot().byId().get(row.getBoardId());
        String prefix = board == null || post.getPrefixId() == null ? null : board.prefix(post.getPrefixId()).map(BoardPrefixInfo::name).orElse(null);
        AiPrompts.Prompt prompt = AiQaPrompts.answer(helper, board == null ? null : board.name(), prefix, post.getTitle(), AiQaPrompts.questionText(post));
        try {
            AiLlmResult result = llm.generate(new AiLlmRequest(helper.getProvider(), helper.getModel(), prompt.system(), prompt.user(), AiQaPrompts.ANSWER_MAX_TOKENS),
                    key.get().value());
            String body = AiPrompts.cleanBody(result.text(), AiQaPrompts.ANSWER_BODY_MAX);
            if (body.isBlank()) {
                save(AiDraftEntity.failed(id, helper.getId(), target, helper.getProvider(), helper.getModel(), result.inputTokens(), result.outputTokens(),
                        AiLlmException.EMPTY, now()));
                return true;
            }
            // 바로 게시 — 답에 위험 낱말·개인정보 모양이 있으면 운영자 검수(대기함)로(상담소와 같은 검사)
            boolean review = QaRules.riskWord(body).isPresent() || !AiPiiMasker.mask(body).equals(body);
            save(AiDraftEntity.generated(id, helper.getId(), target, null, body, helper.getProvider(), helper.getModel(), result.inputTokens(), result.outputTokens(),
                    !review, now()));
            if (review) {
                settle(row.getPostId(), r -> r.review(now()));
            } else if (publisher.publishOne(id)) {
                settle(row.getPostId(), r -> r.answered(now()));
            }
            // 등록이 막혔으면(금칙어·쓰기 막힘 등) 생성 줄이 실패로 남는다 — 다음 바퀴에 실패 수로 센다
        } catch (AiLlmException e) {
            save(AiDraftEntity.failed(id, helper.getId(), target, helper.getProvider(), helper.getModel(), e.inputTokens(), e.outputTokens(), e.reason(), e.detail(),
                    now()));
            if (e.pausesProvider()) {
                ctx.pausedNow().set(true);
                keys.pause(helper.getProvider(), e.reason(), e.detail(), key.get().keyUpdatedAt(), now());
            }
        }
        return true;
    }

    /** 답 차례 줄을 잠그고 바꾼다 — 아직 WAITING 일 때만 */
    private void settle(long postId, java.util.function.Consumer<QaPostEntity> change) {
        tx.executeWithoutResult(status -> rows.findWithLockByPostId(postId).filter(r -> r.getAiState() == QaAiState.WAITING).ifPresent(change));
    }

    private void save(AiDraftEntity d) {
        tx.executeWithoutResult(status -> drafts.persist(d));
        log.info("질문 AI 답 aiMemberId={} postId={} status={} provider={} model={}", d.getAiMemberId(), d.getPostId(), d.getStatus(), d.getProvider(), d.getModel());
    }

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
}
