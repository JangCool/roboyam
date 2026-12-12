package com.community.qa.service;

import com.community.aimember.entity.AiDraftEntity;
import com.community.aimember.entity.AiDraftStatus;
import com.community.aimember.entity.AiMemberProfileEntity;
import com.community.aimember.repository.master.AiMemberProfileRepository;
import com.community.aimember.repository.master.MemberAiOptOutStore;
import com.community.board.dto.BoardCatalogSnapshot;
import com.community.board.dto.EffectiveBoard;
import com.community.board.service.BoardCatalog;
import com.community.comment.dto.response.CommentView;
import com.community.comment.entity.CommentEntity;
import com.community.comment.exception.CommentNotFoundException;
import com.community.comment.repository.master.CommentRepository;
import com.community.comment.service.CommentService;
import com.community.group.service.GroupPostGate;
import com.community.post.entity.PostEntity;
import com.community.post.exception.PostHiddenException;
import com.community.post.service.PostQueryService;
import com.community.qa.dto.response.PostQaView;
import com.community.qa.entity.QaAiState;
import com.community.qa.entity.QaPostEntity;
import com.community.qa.entity.QaVoteEntity;
import com.community.qa.exception.QaNotFoundException;
import com.community.qa.exception.QaNotPickedException;
import com.community.qa.exception.QaPickForbiddenException;
import com.community.qa.exception.QaPickLockedException;
import com.community.qa.exception.QaPickOwnException;
import com.community.qa.exception.QaPickUnavailableException;
import com.community.qa.exception.QaVoteUnavailableException;
import com.community.qa.repository.master.QaPostRepository;
import com.community.qa.repository.master.QaQueries;
import com.community.qa.repository.master.QaRowStore;
import com.community.qa.repository.master.QaVoteRepository;
import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.exception.ErrorCode;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.message.MessageRef;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 질문·답변 공개 API(ai-robot-lab-contract 「질문·답변」 — 화면 목업 타입 {@code PostVerifyView}). AI 첫 답은 그 글의 댓글(작성자 = 도우미 AI 회원)이고 만들기는 관리자 서버 실행기
 * ({@code QaRunner})가 한다 — 여기서는 질문 칸 읽기 · 채택(고르기 · 취소) · 「해 봤더니」만. 쓰기는 질문 줄({@code qa_posts})을 잠근 채로 해서 서버 여러 대에서도 겹치지 않는다.
 *
 * <ul>
 *   <li><b>채택</b>(글쓴이만, 글에 하나): AI 첫 답 또는 사람 원댓글(답글 · 지운·숨긴 댓글 · 내 댓글 · 도우미가 아닌 AI 회원 댓글 제외). 처음 채택 + 24시간 안에 <b>한 번만</b> 취소하거나
 *       다른 답으로 바꿀 수 있고, 취소한 뒤 다시 고르는 것은 그 한 번에 든다(고른 뒤 고정). 같은 답을 다시 보내면 아무것도 바꾸지 않는다.</li>
 *   <li><b>「해 봤더니」</b>(AI 첫 답에만): 로그인 회원 한 사람 한 표(글쓴이 포함) — 바꾸기 · 취소. 숫자는 상태와 무관.</li>
 * </ul>
 */
@Service
public class QaService {

    static final String WAITING = "WAITING";
    static final String ANSWERED = "ANSWERED";
    static final String SKIPPED = "SKIPPED";

    private final BoardCatalog catalog;
    private final PostQueryService postQueries;
    private final GroupPostGate groupGate;
    private final QaPostRepository rows;
    private final QaRowStore rowStore;
    private final QaVoteRepository votes;
    private final QaQueries queries;
    private final AiMemberProfileRepository accounts;
    private final MemberAiOptOutStore optOuts;
    private final CommentService comments;
    private final CommentRepository commentRows;

    public QaService(BoardCatalog catalog, PostQueryService postQueries, GroupPostGate groupGate, QaPostRepository rows, QaRowStore rowStore, QaVoteRepository votes,
                     QaQueries queries, AiMemberProfileRepository accounts, MemberAiOptOutStore optOuts, CommentService comments, CommentRepository commentRows) {
        this.catalog = catalog;
        this.postQueries = postQueries;
        this.groupGate = groupGate;
        this.rows = rows;
        this.rowStore = rowStore;
        this.votes = votes;
        this.queries = queries;
        this.accounts = accounts;
        this.optOuts = optOuts;
        this.comments = comments;
        this.commentRows = commentRows;
    }

    // ── 질문 칸 ────────────────────────────────────────────────────────────

    /** {@code GET /api/posts/{id}/qa} — 글을 열 수 있어야 한다(글 보기와 같은 판정 — 404 · 403). 질문이 아니면 404 {@code QA_NOT_FOUND} */
    @Transactional(readOnly = true)
    public PostQaView view(String postIdText, Long userId, String ip) {
        Opened o = open(postIdText, userId);
        return view(o, rows.findById(o.post().getId()).orElse(null), userId, ip);
    }

    // ── 채택 ───────────────────────────────────────────────────────────────

    /**
     * {@code PUT /api/posts/{id}/qa/pick} — 차례: 401 → 400 {@code fields.commentId} → 글 열기 판정 · 404 {@code QA_NOT_FOUND} → 403 {@code QA_PICK_FORBIDDEN} →
     * 404 {@code COMMENT_NOT_FOUND} → 409 {@code QA_PICK_UNAVAILABLE} → 409 {@code QA_PICK_OWN} → 409 {@code QA_PICK_LOCKED}. 응답은 바뀐 질문 칸.
     */
    @Transactional
    public PostQaView pick(String postIdText, String commentIdText, Long userId, String ip) {
        if (userId == null) {
            throw new CommonException(ErrorCode.UNAUTHENTICATED);
        }
        if (commentIdText == null || commentIdText.isBlank()) {
            throw ValidationException.of("commentId", new MessageRef("qa.commentId.required"));
        }
        Opened o = open(postIdText, userId);
        PostEntity post = o.post();
        if (!userId.equals(post.getAuthorId())) {
            throw new QaPickForbiddenException();
        }
        Long commentId = PostQueryService.parseId(commentIdText.strip());
        CommentEntity c = commentId == null ? null : commentRows.findByPostIdAndId(post.getId(), commentId).orElse(null);
        if (c == null) {
            throw new CommentNotFoundException();
        }
        Instant now = Instant.now();
        if (c.isDeleted() || c.isHiddenAt(now) || c.getParentId() != null) {
            throw new QaPickUnavailableException(); // 지운·숨긴 댓글 · 답글(원댓글만 고른다)
        }
        if (userId.equals(c.getAuthorId())) {
            throw new QaPickOwnException();
        }
        rowStore.ensure(post.getId(), post.getBoardId(), post.getAuthorId(), post.getCreatedAt(), micros(now));
        QaPostEntity row = rows.findWithLockByPostId(post.getId()).orElseThrow(() -> new IllegalStateException("qa_posts 줄을 만들지 못했다"));
        if (c.getAuthorId() != null && accounts.findByUserId(c.getAuthorId()).isPresent() && !c.getAuthorId().equals(row.getHelperUserId())) {
            throw new QaPickUnavailableException(); // 이 질문의 AI 첫 답이 아닌 AI 회원 댓글
        }
        if (c.getId().equals(row.getPickedCommentId())) {
            return view(o, row, userId, ip); // 이미 그 답 — 그대로
        }
        if (row.getPickedCommentId() != null && !QaRules.changeable(row, now)) {
            throw new QaPickLockedException(); // 처음 채택 + 24시간이 지났거나 한 번을 이미 썼다
        }
        // 처음 고르기 · 24시간 안 한 번 바꾸기 · 취소한 뒤 다시 고르기(그 한 번 안의 일)
        row.pick(c.getId(), micros(now));
        rows.flush();
        return view(o, row, userId, ip);
    }

    /** {@code DELETE /api/posts/{id}/qa/pick} — 차례: 401 → 글 열기 판정 · 404 {@code QA_NOT_FOUND} → 403 {@code QA_PICK_FORBIDDEN} → 409 {@code QA_NOT_PICKED} → 409 {@code QA_PICK_LOCKED} */
    @Transactional
    public PostQaView unpick(String postIdText, Long userId, String ip) {
        if (userId == null) {
            throw new CommonException(ErrorCode.UNAUTHENTICATED);
        }
        Opened o = open(postIdText, userId);
        PostEntity post = o.post();
        if (!userId.equals(post.getAuthorId())) {
            throw new QaPickForbiddenException();
        }
        QaPostEntity row = rows.findWithLockByPostId(post.getId()).orElse(null);
        if (row == null || row.getPickedCommentId() == null) {
            throw new QaNotPickedException();
        }
        Instant now = Instant.now();
        if (!QaRules.changeable(row, now)) {
            throw new QaPickLockedException();
        }
        row.unpick(micros(now));
        rows.flush();
        return view(o, row, userId, ip);
    }

    // ── 「해 봤더니」 ──────────────────────────────────────────────────────────

    /**
     * {@code PUT /api/posts/{id}/qa/vote} — 차례: 401 → 400 {@code fields.value}(WORKED · FAILED) → 글 열기 판정 · 404 {@code QA_NOT_FOUND} → 409 {@code QA_VOTE_UNAVAILABLE}(보이는 AI 답이 없다).
     * 같은 값이면 그대로, 다른 값이면 옮긴다.
     */
    @Transactional
    public PostQaView vote(String postIdText, String valueText, Long userId, String ip) {
        if (userId == null) {
            throw new CommonException(ErrorCode.UNAUTHENTICATED);
        }
        String value = valueText == null ? "" : valueText.strip().toUpperCase(Locale.ROOT);
        if (!QaVoteEntity.WORKED.equals(value) && !QaVoteEntity.FAILED.equals(value)) {
            throw ValidationException.of("value", new MessageRef("qa.vote.invalid"));
        }
        Opened o = open(postIdText, userId);
        QaPostEntity row = lockForVote(o.post());
        Instant now = micros(Instant.now());
        QaVoteEntity mine = votes.findByPostIdAndUserId(row.getPostId(), userId).orElse(null);
        if (mine == null) {
            votes.persist(QaVoteEntity.create(row.getPostId(), userId, value, now));
            row.moveVote(null, value, now);
        } else if (!value.equals(mine.getValue())) {
            row.moveVote(mine.getValue(), value, now);
            mine.change(value, now);
        }
        rows.flush();
        return view(o, row, userId, ip);
    }

    /** {@code DELETE /api/posts/{id}/qa/vote} — 내 표 취소(없으면 그대로). 차례는 {@link #vote} 와 같다(값 검사 없음) */
    @Transactional
    public PostQaView unvote(String postIdText, Long userId, String ip) {
        if (userId == null) {
            throw new CommonException(ErrorCode.UNAUTHENTICATED);
        }
        Opened o = open(postIdText, userId);
        QaPostEntity row = lockForVote(o.post());
        votes.findByPostIdAndUserId(row.getPostId(), userId).ifPresent(mine -> {
            row.moveVote(mine.getValue(), null, micros(Instant.now()));
            votes.delete(mine);
        });
        rows.flush();
        return view(o, row, userId, ip);
    }

    /** 「해 봤더니」를 받을 수 있는 질문 줄을 잠근다 — 지우지도 숨기지도 않은 AI 첫 답이 있어야 한다(없으면 409 {@code QA_VOTE_UNAVAILABLE}) */
    private QaPostEntity lockForVote(PostEntity post) {
        QaPostEntity row = rows.findWithLockByPostId(post.getId()).orElse(null);
        if (row == null || row.getHelperUserId() == null) {
            throw new QaVoteUnavailableException();
        }
        Instant now = Instant.now();
        boolean visible = queries.answerId(post.getId(), row.getHelperUserId()).flatMap(id -> commentRows.findByPostIdAndId(post.getId(), id))
                .filter(c -> !c.isDeleted() && !c.isHiddenAt(now)).isPresent();
        if (!visible) {
            throw new QaVoteUnavailableException();
        }
        return row;
    }

    // ── 공통 ───────────────────────────────────────────────────────────────

    /** 글을 열 수 있는 사람인가(글 보기와 같은 판정) + 질문인가(「질문·답변 쓰기」 게시판의 글 · 소모임 글 아님) */
    private Opened open(String postIdText, Long userId) {
        Instant now = Instant.now();
        PostEntity post = postQueries.requireVisible(postIdText, now); // 없거나 지운 글 404 POST_NOT_FOUND
        BoardCatalogSnapshot s = catalog.snapshot();
        EffectiveBoard b = groupGate.resolve(s, post, userId).board(); // 꺼진 게시판 · 소모임 · 19금 · 비밀글 — 글 보기와 같은 오류
        if (post.isHiddenAt(now)) {
            throw new PostHiddenException();
        }
        if (post.isGroupPost() || !b.qaEnabled()) {
            throw new QaNotFoundException();
        }
        return new Opened(post, b, s);
    }

    private record Opened(PostEntity post, EffectiveBoard board, BoardCatalogSnapshot snapshot) {
    }

    private PostQaView view(Opened o, QaPostEntity row, Long userId, String ip) {
        PostEntity post = o.post();
        Instant now = Instant.now();
        Long answerId = row == null || row.getHelperUserId() == null ? null : queries.answerId(post.getId(), row.getHelperUserId()).orElse(null);
        CommentView answer = null;
        boolean answerVisible = false;
        if (answerId != null) {
            Map<Long, CommentView> views = comments.counselAnswerViews(post, o.board(), o.snapshot(), List.of(answerId), userId, ip);
            answer = views.get(answerId);
            answerVisible = answer != null && commentRows.findByPostIdAndId(post.getId(), answerId).filter(c -> !c.isDeleted() && !c.isHiddenAt(now)).isPresent();
        }
        String[] ai = aiState(post, row, answer != null, now);
        boolean mine = userId != null && userId.equals(post.getAuthorId());
        String myVote = userId == null || row == null ? null : votes.findByPostIdAndUserId(post.getId(), userId).map(QaVoteEntity::getValue).orElse(null);
        boolean picked = row != null && row.getPickedCommentId() != null;
        boolean canChange = mine && QaRules.changeable(row, now);
        return new PostQaView(QaRules.status(row), ai[0], ai[1], WAITING.equals(ai[0]) ? post.getCreatedAt().plus(QaRules.ANSWER_DUE) : null, answer,
                row == null ? 0 : row.getWorkedCount(), row == null ? 0 : row.getFailedCount(), myVote, userId != null && answerVisible,
                picked ? Long.toString(row.getPickedCommentId()) : null, picked ? row.getPickedAt() : null, mine && !picked, canChange,
                canChange ? QaRules.changeUntil(row) : null);
    }

    /** AI 첫 답 차례와 달지 않는 까닭 — {state, reason} */
    private String[] aiState(PostEntity post, QaPostEntity row, boolean hasAnswer, Instant now) {
        if (hasAnswer) {
            return new String[]{ANSWERED, null};
        }
        QaAiState state = row == null ? null : row.getAiState();
        if (state != null) {
            return switch (state) {
                case WAITING -> new String[]{WAITING, null};
                case REVIEW -> review(post.getId(), row);
                case ANSWERED -> new String[]{SKIPPED, "REMOVED"}; // 달았던 답이 지워졌다
                case SKIPPED -> new String[]{SKIPPED, row.getSkipReason()};
            };
        }
        // 판정 전 — 실행기가 보지 않을 글이면 그 까닭을, 아니면 기다린다
        if (post.getAuthorId() == null) {
            return new String[]{SKIPPED, "GUEST"};
        }
        if (post.isSecret()) {
            return new String[]{SKIPPED, "SECRET"};
        }
        if (accounts.findByUserId(post.getAuthorId()).isPresent()) {
            return new String[]{SKIPPED, "NOT_ELIGIBLE"};
        }
        if (optOuts.optedOut(post.getAuthorId())) {
            return new String[]{SKIPPED, "OPTED_OUT"};
        }
        if (now.isAfter(post.getCreatedAt().plus(QaRules.TRIAGE_LOOKBACK))) {
            return new String[]{SKIPPED, "EXPIRED"};
        }
        AiMemberProfileEntity helper = accounts.findFirstByQaHelperTrue().orElse(null);
        if (helper == null || !helper.isEnabled()) {
            return new String[]{SKIPPED, QaPostEntity.SKIP_OFF};
        }
        return new String[]{WAITING, null};
    }

    /** 검수 대기함에 간 답 — 대기·승인이면 기다림, 버렸으면 REJECTED, 게시했다 지웠으면 REMOVED, 그 밖(등록 실패) FAILED */
    private String[] review(long postId, QaPostEntity row) {
        List<AiDraftEntity> made = row.getHelperId() == null ? List.of() : queries.drafts(postId, row.getHelperId());
        if (made.stream().anyMatch(d -> d.getStatus() == AiDraftStatus.PENDING || d.getStatus() == AiDraftStatus.APPROVED)) {
            return new String[]{WAITING, null};
        }
        if (made.stream().anyMatch(d -> d.getStatus() == AiDraftStatus.DISCARDED)) {
            return new String[]{SKIPPED, QaPostEntity.SKIP_REJECTED};
        }
        if (made.stream().anyMatch(d -> d.getStatus() == AiDraftStatus.PUBLISHED)) {
            return new String[]{SKIPPED, "REMOVED"};
        }
        return new String[]{SKIPPED, QaPostEntity.SKIP_FAILED};
    }

    private static Instant micros(Instant at) {
        return at.truncatedTo(ChronoUnit.MICROS);
    }
}
