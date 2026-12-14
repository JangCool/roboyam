package com.community.irobittalk.service;

import com.community.aimember.entity.AiModelEntity;
import com.community.aimember.entity.AiProvider;
import com.community.aimember.entity.AiProviderKeyStatus;
import com.community.aimember.llm.AiLlmClient;
import com.community.aimember.llm.AiLlmException;
import com.community.aimember.llm.AiLlmRequest;
import com.community.aimember.llm.AiLlmResult;
import com.community.aimember.repository.master.AiModelRepository;
import com.community.aimember.service.AiProviderKeys;
import com.community.board.dto.BoardCatalogSnapshot;
import com.community.board.dto.BoardPrefixInfo;
import com.community.board.dto.EffectiveBoard;
import com.community.board.service.BoardCatalog;
import com.community.home.service.HomeLayoutJson;
import com.community.irobittalk.dto.request.IrobitTalkAiDraftRequest;
import com.community.irobittalk.dto.response.IrobitTalkAdminViews;
import com.community.irobittalk.exception.IrobitTalkAiFailedException;
import com.community.irobittalk.exception.IrobitTalkAiUnavailableException;
import com.community.irobittalk.repository.master.IrobitTalkQueries;
import com.community.permission.dto.AdminActor;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.message.MessageRef;
import com.community.zconfiguration.time.ServiceTime;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tools.jackson.databind.node.ArrayNode;

/**
 * 「IROBIT 한 줄 토크」 AI 초안({@code POST /api/admin/irobit-talk/ai-drafts}, irobit-talk-contract) — 고른 게시판의 조회수 상위 글을 근거로 「내 경험」을 묻는 한 줄 질문을 만들어
 * 후보함(출처 AI · 검토 대기)에 넣는다. 매일 자동으로 만들지 않는다(운영자가 누를 때만).
 *
 * <ul>
 *   <li>근거 기간: 한국 시각 어제 0시 ~ 오늘 0시를 {@code days}(1~7)만큼 뒤로 늘린 범위. 근거 글: 그 게시판의 보이는 글 중 조회수 상위 {@code sourceCount}(1~10) —
 *       고정 공지 · 공지 말머리 · 한 줄 토크 말머리 · 비밀 · 가려진 · 19금 · 소모임 글 제외. 성인 전용·익명 게시판은 400 fields.boardId.</li>
 *   <li>최근 30일 질문 제목을 프롬프트에 넣어 겹치지 않게 한다(같은 글자는 버린다).</li>
 *   <li>제공사 차례 OPENAI → GOOGLE → ANTHROPIC 중 키·켜진 기본 모델이 있는 첫 곳(없으면 400 {@code IROBIT_TALK_AI_UNAVAILABLE}). 호출 실패·쓸 만한 줄 없음 503 {@code IROBIT_TALK_AI_FAILED}.</li>
 *   <li>AI 호출은 DB 트랜잭션 밖에서 하고, 후보 넣기만 한 트랜잭션({@link IrobitTalkAdminService#saveAiDrafts}).</li>
 * </ul>
 */
@Service
public class IrobitTalkAiDraftService {

    private static final Logger log = LoggerFactory.getLogger(IrobitTalkAiDraftService.class);

    private static final List<AiProvider> ORDER = List.of(AiProvider.OPENAI, AiProvider.GOOGLE, AiProvider.ANTHROPIC);
    private static final int MAX_TOKENS = 800;
    private static final int SOURCE_TEXT_MAX = 300;
    private static final int RECENT_DAYS = 30;
    private static final int RECENT_TITLES_MAX = 60;
    private static final Pattern BULLET = Pattern.compile("^\\s*(?:[-*•·]+|\\d{1,2}\\s*[.)．:]|Q\\d*\\s*[.:)]?)\\s*");
    private static final Pattern QUOTES = Pattern.compile("^[\"'“”‘’「」『』]+|[\"'“”‘’「」『』]+$");

    static final String SYSTEM = """
            너는 한국어 커뮤니티 「아이로빗」의 운영자를 돕는 편집자다. 홈의 「IROBIT 한 줄 토크」에 걸 질문 후보를 만든다. 회원들은 질문에 100자 이내 댓글 한 줄로 답한다.
            규칙:
            1. 질문마다 회원의 「내 경험」·「내 선택」·「내 생각」을 묻는다(예: 「요즘 내가 제일 자주 쓰는 AI 기능은?」). 정답이 있는 퀴즈·지식 문제는 만들지 않는다.
            2. 정치, 실존 인물, 정당, 선거, 종교에 대한 찬반이나 평가를 묻지 않는다. 특정 회원·특정 글을 가리키지 않는다.
            3. 근거 글은 요즘 관심사를 알기 위한 참고일 뿐이다 — 근거 글의 제목·문장·숫자·작성자·게시판 사람 이름을 질문에 옮기지 않는다.
            4. 질문 하나는 한 줄, 공백 포함 100자 이내, 쉬운 말로 짧게, 물음표로 끝낸다. 이모지·해시태그·따옴표를 쓰지 않는다.
            5. 「이미 쓴 질문」과 같거나 비슷한 질문은 만들지 않는다.
            출력: 질문만 한 줄에 하나씩, 번호·설명·머리말 없이.
            """;

    private final IrobitTalkQueries queries;
    private final IrobitTalkAdminService admin;
    private final BoardCatalog catalog;
    private final AiProviderKeys keys;
    private final AiModelRepository models;
    private final AiLlmClient llm;

    public IrobitTalkAiDraftService(IrobitTalkQueries queries, IrobitTalkAdminService admin, BoardCatalog catalog, AiProviderKeys keys, AiModelRepository models,
                                    AiLlmClient llm) {
        this.queries = queries;
        this.admin = admin;
        this.catalog = catalog;
        this.keys = keys;
        this.models = models;
        this.llm = llm;
    }

    /** 검사 차례: 칸(400) → 근거 글(400 fields.days) → 제공사(400) → 호출(503) → 넣기 */
    public List<IrobitTalkAdminViews.Candidate> draft(AdminActor actor, IrobitTalkAiDraftRequest body) {
        BoardCatalogSnapshot s = catalog.snapshot();
        Map<String, MessageRef> fields = new LinkedHashMap<>();
        String topic = body == null ? null : IrobitTalkAdminService.blankToNull(body.topic());
        if (!IrobitTalk.isTopic(topic)) {
            fields.put("topic", new MessageRef("irobitTalk.topic.invalid"));
        }
        Long boardId = IrobitTalkAdminService.parseId(body == null ? null : body.boardId());
        EffectiveBoard board = boardId == null ? null : s.board(boardId).orElse(null);
        if (board != null && (board.adultOnly() || board.anonymous())) {
            fields.put("boardId", new MessageRef("irobitTalk.aiDraft.boardNotAllowed"));
        } else if (!IrobitTalk.topicBoard(board)) {
            fields.put("boardId", new MessageRef("irobitTalk.board.invalid"));
        }
        int days = range(body == null ? null : body.days(), 1, 1, 7, "days", fields);
        int sourceCount = range(body == null ? null : body.sourceCount(), 5, 1, 10, "sourceCount", fields);
        int count = range(body == null ? null : body.count(), 3, 1, 5, "count", fields);
        if (!fields.isEmpty()) {
            throw new ValidationException(fields);
        }

        Instant now = Instant.now();
        Instant to = ServiceTime.dateOf(now).atStartOfDay(ServiceTime.ZONE).toInstant();
        Instant from = ServiceTime.dateOf(now).minusDays(days).atStartOfDay(ServiceTime.ZONE).toInstant();
        List<Long> exclude = board.prefixes().stream().filter(p -> "NOTICE".equals(p.commonKey()) || IrobitTalk.PREFIX.equals(p.commonKey())).map(BoardPrefixInfo::id).toList();
        List<IrobitTalkQueries.SourcePost> sources = queries.topViewed(board.id(), from, to, exclude, sourceCount, now);
        if (sources.isEmpty()) {
            throw ValidationException.of("days", new MessageRef("irobitTalk.aiDraft.noSource"));
        }
        List<String> recent = queries.titlesSince(IrobitTalkAdminService.talkPrefixIds(s.boards()), now.minus(Duration.ofDays(RECENT_DAYS)), RECENT_TITLES_MAX, now);

        Picked picked = pick().orElseThrow(IrobitTalkAiUnavailableException::new);
        String text;
        try {
            AiLlmResult result = llm.generate(new AiLlmRequest(picked.provider(), picked.model(), SYSTEM, user(board, topic, sources, recent, count), MAX_TOKENS),
                    picked.key().value());
            text = result.text();
            log.info("IROBIT 한 줄 토크 AI 초안 provider={} model={} in={} out={}", picked.provider(), picked.model(), result.inputTokens(), result.outputTokens());
        } catch (AiLlmException e) {
            log.info("IROBIT 한 줄 토크 AI 초안 실패 provider={} model={} 까닭={}", picked.provider(), picked.model(), e.reason());
            if (e.pausesProvider()) {
                keys.pause(picked.provider(), e.reason(), e.detail(), picked.key().keyUpdatedAt(), now);
            }
            throw new IrobitTalkAiFailedException();
        }
        List<String> bodies = parse(text, recent, count);
        if (bodies.isEmpty()) {
            throw new IrobitTalkAiFailedException();
        }
        ArrayNode evidence = HomeLayoutJson.array();
        sources.forEach(p -> evidence.addObject().put("postId", Long.toString(p.id())).put("title", p.title()).put("views", p.views()));
        Map<String, Object> facts = new LinkedHashMap<>();
        facts.put("days", days);
        facts.put("sourceCount", sourceCount);
        facts.put("provider", picked.provider().name());
        facts.put("model", picked.model());
        return admin.saveAiDrafts(actor, topic, board, bodies, HomeLayoutJson.write(evidence), facts);
    }

    private record Picked(AiProvider provider, String model, AiProviderKeys.LoadedKey key) {
    }

    /** 키가 쓸 만하고 멈추지 않았고 켜진 기본 모델이 있는 첫 제공사 */
    private Optional<Picked> pick() {
        Set<AiProvider> usable = keys.usable();
        Map<AiProvider, AiProviderKeyStatus> paused = keys.paused();
        for (AiProvider provider : ORDER) {
            if (!usable.contains(provider) || paused.containsKey(provider)) {
                continue;
            }
            Optional<AiModelEntity> model = models.findFirstByProviderAndDefaultModelTrue(provider).filter(AiModelEntity::isEnabled);
            if (model.isEmpty()) {
                continue;
            }
            Optional<AiProviderKeys.LoadedKey> key = keys.load(provider);
            if (key.isPresent()) {
                return Optional.of(new Picked(provider, model.get().getModelId(), key.get()));
            }
        }
        return Optional.empty();
    }

    static String user(EffectiveBoard board, String topic, List<IrobitTalkQueries.SourcePost> sources, List<String> recent, int count) {
        StringBuilder sb = new StringBuilder();
        sb.append("주제: ").append(topicLabel(topic)).append('\n');
        sb.append("게시판: ").append(board.name()).append('\n');
        sb.append("만들 질문 수: ").append(count).append("\n\n");
        sb.append("요즘 많이 본 글(참고용 — 내용·작성자를 질문에 옮기지 말 것):\n");
        int n = 1;
        for (IrobitTalkQueries.SourcePost p : sources) {
            sb.append(n++).append(". ").append(p.title()).append(" — ").append(IrobitTalk.cut(p.plain(), SOURCE_TEXT_MAX)).append('\n');
        }
        sb.append("\n이미 쓴 질문(겹치지 말 것):\n");
        if (recent.isEmpty()) {
            sb.append("(없음)\n");
        } else {
            recent.forEach(t -> sb.append("- ").append(t).append('\n'));
        }
        return sb.toString();
    }

    private static String topicLabel(String topic) {
        return switch (topic) {
            case IrobitTalk.AI_ROBOT -> "AI·로봇";
            case IrobitTalk.STOCK -> "주식";
            default -> "커뮤니티";
        };
    }

    /** AI 답을 질문 줄로 — 머리표·번호·따옴표를 떼고 1~100자, 이미 쓴 질문·서로 같은 줄은 버리고 {@code count} 개까지 */
    static List<String> parse(String text, List<String> recent, int count) {
        if (text == null) {
            return List.of();
        }
        Set<String> used = new HashSet<>();
        recent.forEach(t -> used.add(t.strip()));
        Set<String> out = new LinkedHashSet<>();
        for (String line : text.split("\\R")) {
            String q = QUOTES.matcher(BULLET.matcher(line).replaceFirst("").strip()).replaceAll("").strip();
            int len = q.codePointCount(0, q.length());
            if (len < IrobitTalk.BODY_MIN || len > IrobitTalk.BODY_MAX || used.contains(q)) {
                continue;
            }
            out.add(q);
            if (out.size() >= count) {
                break;
            }
        }
        return new ArrayList<>(out);
    }

    private static int range(Integer value, int fallback, int min, int max, String field, Map<String, MessageRef> fields) {
        if (value == null) {
            return fallback;
        }
        if (value < min || value > max) {
            fields.put(field, new MessageRef("irobitTalk.aiDraft.range", min, max));
            return fallback;
        }
        return value;
    }
}
