package com.community.irobittalk.service;

import com.community.audit.dto.AuditActions;
import com.community.audit.dto.AuditEvent;
import com.community.audit.entity.AuditResult;
import com.community.audit.service.AuditLogService;
import com.community.board.dto.BoardCatalogSnapshot;
import com.community.board.dto.BoardPrefixInfo;
import com.community.board.dto.ContentBody;
import com.community.board.dto.EffectiveBoard;
import com.community.board.service.BoardCatalog;
import com.community.board.service.ContentRules;
import com.community.home.service.HomeLayoutJson;
import com.community.irobittalk.dto.request.IrobitTalkPublishRequest;
import com.community.irobittalk.dto.response.IrobitTalkAdminViews;
import com.community.irobittalk.entity.IrobitTalkCandidateEntity;
import com.community.irobittalk.exception.IrobitTalkCandidateNotFoundException;
import com.community.irobittalk.exception.IrobitTalkCandidateStateException;
import com.community.irobittalk.exception.IrobitTalkWriterNotLinkedException;
import com.community.irobittalk.repository.master.IrobitTalkCandidateRepository;
import com.community.irobittalk.repository.master.IrobitTalkQueries;
import com.community.operator.repository.master.OperatorMemberAccountStore.Link;
import com.community.operator.service.OperatorMemberAccountService;
import com.community.permission.dto.AdminActor;
import com.community.post.entity.PostEntity;
import com.community.post.repository.master.PostRepository;
import com.community.post.service.PostContentFields;
import com.community.user.repository.master.ProfileRepository;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import com.community.zconfiguration.message.MessageRef;
import com.community.zconfiguration.time.ServiceTime;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

/**
 * 관리자 「IROBIT 한 줄 토크」(irobit-talk-contract 「관리자」) — 지금 걸린 질문 · 질문 후보함(AI 초안 · 회원 제안) · 질문 올리기 · 지난 질문.
 *
 * <ul>
 *   <li>주제 → 게시판은 홈 IROBIT_TALK 가젯 설정({@link IrobitTalkTopics}) — 공개 가젯과 같은 기준.</li>
 *   <li>질문 올리기 = 고른 게시판에 「IROBIT 한 줄 토크」 말머리 글(제목 = 질문, 본문 = {@link IrobitTalk#POST_BODY}, 평문)을 로그인한 운영자의 운영자 회원 계정 이름으로 쓴다
 *       (연결 없음·멈춤 400 {@code IROBIT_TALK_WRITER_NOT_LINKED}). 게시판은 질문을 둘 수 있고({@link IrobitTalk#topicBoard}) 켜진 한 줄 토크 말머리가 있어야 한다(아니면 400 fields.boardId).
 *       글 칸 검사는 공지와 같다(운영진 · 회원 규칙).</li>
 *   <li>후보 상태: 검토 대기(PENDING) ↔ 숨김(HIDDEN), 검토 대기 → 올림(PUBLISHED). 올린 후보는 숨기거나 다시 올릴 수 없다(409 {@code IROBIT_TALK_CANDIDATE_STATE}).</li>
 *   <li>목록 쪽 번호는 0부터, 한 쪽 {@value #PAGE_SIZE}줄.</li>
 * </ul>
 */
@Service
public class IrobitTalkAdminService {

    private static final Logger log = LoggerFactory.getLogger(IrobitTalkAdminService.class);

    public static final int PAGE_SIZE = 20;
    private static final String TARGET_POST = "POST";
    private static final String TARGET_CANDIDATE = "IROBIT_TALK_CANDIDATE";

    private final IrobitTalkQueries queries;
    private final IrobitTalkCandidateRepository candidates;
    private final IrobitTalkTopics topics;
    private final BoardCatalog catalog;
    private final PostRepository posts;
    private final ProfileRepository profiles;
    private final OperatorMemberAccountService accounts;
    private final SnowflakeIdGenerator ids;
    private final AuditLogService audit;

    public IrobitTalkAdminService(IrobitTalkQueries queries, IrobitTalkCandidateRepository candidates, IrobitTalkTopics topics, BoardCatalog catalog,
                                  PostRepository posts, ProfileRepository profiles, OperatorMemberAccountService accounts, SnowflakeIdGenerator ids,
                                  AuditLogService audit) {
        this.queries = queries;
        this.candidates = candidates;
        this.topics = topics;
        this.catalog = catalog;
        this.posts = posts;
        this.profiles = profiles;
        this.accounts = accounts;
        this.ids = ids;
        this.audit = audit;
    }

    // ── 지금 걸린 질문 ──────────────────────────────────────────────────────

    /** 주제마다 그 주제 게시판들의 가장 최근 보이는 한 줄 토크 글(주제 차례 — 커뮤니티 · AI·로봇 · 주식) */
    @Transactional(readOnly = true)
    public List<IrobitTalkAdminViews.Current> current() {
        BoardCatalogSnapshot s = catalog.snapshot();
        Instant now = Instant.now();
        List<IrobitTalkAdminViews.Current> out = new ArrayList<>();
        Map<String, IrobitTalkQueries.TalkPost> found = new LinkedHashMap<>();
        List<IrobitTalk.Topic> list = topics.current(s);
        for (IrobitTalk.Topic t : list) {
            queries.latest(talkPrefixIds(t.boards()), now).ifPresent(p -> found.put(t.key(), p));
        }
        Map<Long, String> nicknames = nicknames(found.values().stream().map(IrobitTalkQueries.TalkPost::authorId).filter(Objects::nonNull).toList());
        for (IrobitTalk.Topic t : list) {
            IrobitTalkQueries.TalkPost p = found.get(t.key());
            if (p == null) {
                out.add(new IrobitTalkAdminViews.Current(t.key(), t.boards().isEmpty() ? null : boardRef(t.boards().getFirst()), null, 0, 0));
                continue;
            }
            IrobitTalkAdminViews.BoardRef board = s.board(p.boardId()).map(IrobitTalkAdminService::boardRef).orElse(null);
            int days = (int) Math.max(0, ChronoUnit.DAYS.between(ServiceTime.dateOf(p.createdAt()), ServiceTime.dateOf(now)));
            out.add(new IrobitTalkAdminViews.Current(t.key(), board,
                    new IrobitTalkAdminViews.CurrentPost(Long.toString(p.id()), p.title(), p.createdAt(), p.authorId() == null ? null : nicknames.get(p.authorId())),
                    p.comments(), days));
        }
        return out;
    }

    // ── 후보함 ──────────────────────────────────────────────────────────────

    /**
     * @param source ALL(기본) · AI · MEMBER — 틀리면 전체
     * @param topic  주제 키(비면 전체 — 틀리면 400 fields.topic)
     * @param status PENDING(기본) · HIDDEN — 틀리면 검토 대기
     * @param page   0부터
     */
    @Transactional(readOnly = true)
    public IrobitTalkAdminViews.CandidatePage candidates(String source, String topic, String status, Integer page) {
        String src = IrobitTalkCandidateEntity.AI.equals(source) || IrobitTalkCandidateEntity.MEMBER.equals(source) ? source : null;
        String top = blankToNull(topic);
        if (top != null && !IrobitTalk.isTopic(top)) {
            throw ValidationException.of("topic", new MessageRef("irobitTalk.topic.invalid"));
        }
        String st = IrobitTalkCandidateEntity.HIDDEN.equals(status) ? IrobitTalkCandidateEntity.HIDDEN : IrobitTalkCandidateEntity.PENDING;
        int p = page == null ? 0 : Math.max(0, page);
        IrobitTalkQueries.CandidatePage result = queries.candidates(src, top, st, (long) p * PAGE_SIZE, PAGE_SIZE);
        Map<String, Long> counts = queries.countsBySource(top, st);
        long ai = counts.getOrDefault(IrobitTalkCandidateEntity.AI, 0L);
        long member = counts.getOrDefault(IrobitTalkCandidateEntity.MEMBER, 0L);
        return new IrobitTalkAdminViews.CandidatePage(views(result.items()), result.total(), new IrobitTalkAdminViews.Counts(ai + member, ai, member));
    }

    @Transactional
    public void hide(AdminActor actor, String idText) {
        IrobitTalkCandidateEntity c = lockCandidate(idText);
        if (!IrobitTalkCandidateEntity.PENDING.equals(c.getStatus())) {
            if (IrobitTalkCandidateEntity.HIDDEN.equals(c.getStatus())) {
                return; // 이미 숨김 — 같은 결과
            }
            throw new IrobitTalkCandidateStateException();
        }
        c.hide(Instant.now());
        audit.record(AuditEvent.byOperator(actor.operatorId(), actor.ip(), AuditActions.IROBIT_TALK_CANDIDATE_HIDE, AuditResult.SUCCESS)
                .target(TARGET_CANDIDATE, Long.toString(c.getId())));
    }

    @Transactional
    public void unhide(AdminActor actor, String idText) {
        IrobitTalkCandidateEntity c = lockCandidate(idText);
        if (!IrobitTalkCandidateEntity.HIDDEN.equals(c.getStatus())) {
            if (IrobitTalkCandidateEntity.PENDING.equals(c.getStatus())) {
                return;
            }
            throw new IrobitTalkCandidateStateException();
        }
        c.unhide(Instant.now());
        audit.record(AuditEvent.byOperator(actor.operatorId(), actor.ip(), AuditActions.IROBIT_TALK_CANDIDATE_UNHIDE, AuditResult.SUCCESS)
                .target(TARGET_CANDIDATE, Long.toString(c.getId())));
    }

    // ── 질문 올리기 ──────────────────────────────────────────────────────────

    /** 후보에서 올리기 — 검토 대기 후보만(숨김·올림 409). 주제는 후보의 주제, 없으면 그 게시판이 든 주제 */
    @Transactional
    public IrobitTalkAdminViews.Published publishCandidate(AdminActor actor, String idText, IrobitTalkPublishRequest body) {
        IrobitTalkCandidateEntity c = lockCandidate(idText);
        if (!IrobitTalkCandidateEntity.PENDING.equals(c.getStatus())) {
            throw new IrobitTalkCandidateStateException();
        }
        BoardCatalogSnapshot s = catalog.snapshot();
        Written w = write(actor, s, body == null ? null : body.boardId(), body == null ? null : body.body());
        String topic = c.getTopic() != null ? c.getTopic() : IrobitTalk.topicOfBoard(topics.current(s), w.board().id()).orElse(null);
        Instant now = Instant.now();
        c.publish(w.title(), topic, w.board().id(), w.postId(), now);
        audit.record(publishEvent(actor, w, topic).with("candidateId", Long.toString(c.getId())).with("source", c.getSource()));
        log.info("IROBIT 한 줄 토크 질문 올리기(후보) postId={} candidateId={} boardId={} by operatorId={}", w.postId(), c.getId(), w.board().id(), actor.operatorId());
        return new IrobitTalkAdminViews.Published(Long.toString(w.postId()));
    }

    /** 바로 올리기 — 주제 필수(커뮤니티 · AI·로봇 · 주식) */
    @Transactional
    public IrobitTalkAdminViews.Published publish(AdminActor actor, IrobitTalkPublishRequest body) {
        String topic = body == null ? null : blankToNull(body.topic());
        if (!IrobitTalk.isTopic(topic)) {
            throw ValidationException.of("topic", new MessageRef("irobitTalk.topic.invalid"));
        }
        Written w = write(actor, catalog.snapshot(), body.boardId(), body.body());
        audit.record(publishEvent(actor, w, topic));
        log.info("IROBIT 한 줄 토크 질문 올리기 postId={} boardId={} by operatorId={}", w.postId(), w.board().id(), actor.operatorId());
        return new IrobitTalkAdminViews.Published(Long.toString(w.postId()));
    }

    private record Written(long postId, EffectiveBoard board, String title, long writer) {
    }

    /** 검사 차례: 작성 계정(400) → 게시판(400 fields.boardId) → 질문(400 fields.body) → 글 칸(400) */
    private Written write(AdminActor actor, BoardCatalogSnapshot s, String boardIdText, String bodyText) {
        long writer = accounts.linkOfOperator(actor.operatorId()).filter(Link::active).map(Link::userId).orElseThrow(IrobitTalkWriterNotLinkedException::new);
        Map<String, MessageRef> fields = new LinkedHashMap<>();
        EffectiveBoard board = talkBoard(s, boardIdText).orElse(null);
        BoardPrefixInfo prefix = board == null ? null : IrobitTalk.prefixOf(board).filter(BoardPrefixInfo::active).orElse(null);
        if (prefix == null) {
            fields.put("boardId", new MessageRef("irobitTalk.board.invalid"));
        }
        String body = bodyText == null ? "" : bodyText.strip().replace('\n', ' ');
        int len = body.codePointCount(0, body.length());
        if (len < IrobitTalk.BODY_MIN || len > IrobitTalk.BODY_MAX) {
            fields.put("body", new MessageRef("irobitTalk.body.length", IrobitTalk.BODY_MIN, IrobitTalk.BODY_MAX));
        }
        if (!fields.isEmpty()) {
            throw new ValidationException(fields);
        }
        Map<String, MessageRef> raw = new LinkedHashMap<>();
        PostContentFields.Cleaned c = PostContentFields.check(board, true, ContentRules.Writer.MEMBER, null, Long.toString(prefix.id()), body, "TEXT",
                IrobitTalk.POST_BODY, null, s.security(), raw);
        if (!raw.isEmpty()) {
            Map<String, MessageRef> out = new LinkedHashMap<>();
            raw.forEach((key, message) -> out.putIfAbsent("prefixId".equals(key) || "adult".equals(key) ? "boardId" : "body", message));
            throw new ValidationException(out);
        }
        ContentBody content = c.body();
        long id = ids.nextId();
        Instant now = Instant.now();
        posts.persist(PostEntity.create(id, board.id(), c.prefixId(), writer, null, null, actor.ip(), c.title(), content.format(), content.content(), content.plain(),
                c.adult(), c.hasImage(), now));
        return new Written(id, board, c.title(), writer);
    }

    private static AuditEvent publishEvent(AdminActor actor, Written w, String topic) {
        AuditEvent e = AuditEvent.byOperator(actor.operatorId(), actor.ip(), AuditActions.IROBIT_TALK_PUBLISH, AuditResult.SUCCESS)
                .target(TARGET_POST, Long.toString(w.postId())).with("boardId", Long.toString(w.board().id())).with("authorUserId", Long.toString(w.writer()))
                .with("title", w.title());
        return topic == null ? e : e.with("topic", topic);
    }

    // ── 지난 질문 ──────────────────────────────────────────────────────────

    /** 모든 게시판의 한 줄 토크 글(최신순, 0부터 한 쪽 {@value #PAGE_SIZE}줄) — 주제는 지금 홈 가젯 기준(어느 주제에도 없는 게시판이면 null) */
    @Transactional(readOnly = true)
    public IrobitTalkAdminViews.HistoryPage history(Integer page) {
        BoardCatalogSnapshot s = catalog.snapshot();
        Instant now = Instant.now();
        int p = page == null ? 0 : Math.max(0, page);
        List<Long> prefixIds = talkPrefixIds(s.boards());
        IrobitTalkQueries.TalkPage result = queries.history(prefixIds, (long) p * PAGE_SIZE, PAGE_SIZE, now);
        List<IrobitTalk.Topic> list = topics.current(s);
        List<IrobitTalkAdminViews.HistoryItem> items = result.items().stream().map(t -> {
            Optional<EffectiveBoard> b = s.board(t.boardId());
            return new IrobitTalkAdminViews.HistoryItem(new IrobitTalkAdminViews.HistoryPost(Long.toString(t.id()), t.title(), t.createdAt()),
                    b.map(x -> new IrobitTalkAdminViews.BoardSlugRef(x.slug(), x.name())).orElse(null), IrobitTalk.topicOfBoard(list, t.boardId()).orElse(null),
                    t.comments());
        }).toList();
        return new IrobitTalkAdminViews.HistoryPage(items, result.total());
    }

    // ── AI 초안이 쓰는 것 ────────────────────────────────────────────────────

    /** AI 초안 후보를 넣는다(한 트랜잭션) — 넣은 후보 줄 */
    @Transactional
    public List<IrobitTalkAdminViews.Candidate> saveAiDrafts(AdminActor actor, String topic, EffectiveBoard board, List<String> bodies, String evidenceJson,
                                                             Map<String, Object> auditFacts) {
        Instant now = Instant.now();
        List<IrobitTalkCandidateEntity> rows = new ArrayList<>();
        for (String body : bodies) {
            IrobitTalkCandidateEntity row = IrobitTalkCandidateEntity.ai(ids.nextId(), topic, body, board.id(), evidenceJson, now);
            candidates.persist(row);
            rows.add(row);
        }
        AuditEvent e = AuditEvent.byOperator(actor.operatorId(), actor.ip(), AuditActions.IROBIT_TALK_AI_DRAFTS, AuditResult.SUCCESS)
                .target("BOARD", Long.toString(board.id())).with("topic", topic).with("created", rows.size());
        for (Map.Entry<String, Object> f : auditFacts.entrySet()) {
            e = e.with(f.getKey(), f.getValue());
        }
        audit.record(e);
        return views(rows);
    }

    /** 질문을 둘 수 있는 게시판(ID 글자) — 없거나 둘 수 없으면 빈 값 */
    static Optional<EffectiveBoard> talkBoard(BoardCatalogSnapshot s, String idText) {
        Long id = parseId(idText);
        return id == null ? Optional.empty() : s.board(id).filter(IrobitTalk::topicBoard);
    }

    /** 그 게시판들의 한 줄 토크 말머리 ID(꺼진 말머리도 — 예전 글) */
    static List<Long> talkPrefixIds(Collection<EffectiveBoard> boards) {
        return boards.stream().map(IrobitTalk::prefixOf).flatMap(Optional::stream).map(BoardPrefixInfo::id).toList();
    }

    // ── 도우미 ──────────────────────────────────────────────────────────────

    private IrobitTalkCandidateEntity lockCandidate(String idText) {
        Long id = parseId(idText);
        return (id == null ? Optional.<IrobitTalkCandidateEntity>empty() : candidates.findWithLockById(id)).orElseThrow(IrobitTalkCandidateNotFoundException::new);
    }

    private List<IrobitTalkAdminViews.Candidate> views(List<IrobitTalkCandidateEntity> rows) {
        BoardCatalogSnapshot s = catalog.snapshot();
        Map<Long, String> nicknames = nicknames(rows.stream().map(IrobitTalkCandidateEntity::getMemberId).filter(Objects::nonNull).toList());
        return rows.stream().map(c -> new IrobitTalkAdminViews.Candidate(Long.toString(c.getId()), c.getSource(), c.getTopic(), c.getBody(),
                c.getBoardId() == null ? null : s.board(c.getBoardId()).map(IrobitTalkAdminService::boardRef).orElse(null), evidence(c.getEvidence()),
                c.getMemberId() == null ? null : new IrobitTalkAdminViews.MemberRef(Long.toString(c.getMemberId()), nicknames.get(c.getMemberId())),
                c.getCreatedAt())).toList();
    }

    private Map<Long, String> nicknames(Collection<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> out = new HashMap<>();
        profiles.findAllById(Set.copyOf(userIds)).forEach(p -> out.put(p.getUserId(), p.getNickname()));
        return out;
    }

    private static List<IrobitTalkAdminViews.Evidence> evidence(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        JsonNode arr = HomeLayoutJson.read(json);
        if (arr == null || !arr.isArray()) {
            return List.of();
        }
        List<IrobitTalkAdminViews.Evidence> out = new ArrayList<>();
        for (JsonNode e : arr) {
            JsonNode id = e.get("postId");
            out.add(new IrobitTalkAdminViews.Evidence(id == null || id.isNull() ? null : id.asString(), HomeLayoutJson.text(e, "title", ""),
                    HomeLayoutJson.number(e, "views", 0, 0, Integer.MAX_VALUE)));
        }
        return out;
    }

    static IrobitTalkAdminViews.BoardRef boardRef(EffectiveBoard b) {
        return new IrobitTalkAdminViews.BoardRef(Long.toString(b.id()), b.slug(), b.name());
    }

    static Long parseId(String raw) {
        if (raw == null || !raw.strip().matches("\\d{1,19}")) {
            return null;
        }
        try {
            return Long.parseLong(raw.strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
