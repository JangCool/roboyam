package com.community.pioneer.service;

import com.community.board.entity.BoardEntity;
import com.community.board.repository.master.BoardRepository;
import com.community.board.service.BoardCatalog;
import com.community.history.entity.HistoryKind;
import com.community.history.service.HistoryRecorder;
import com.community.membernotification.entity.MemberNotificationType;
import com.community.membernotification.service.MemberNotificationPublisher;
import com.community.pioneer.dto.PioneerSettings;
import com.community.pioneer.entity.PioneerEntryEntity;
import com.community.pioneer.entity.PioneerHighlightEntity;
import com.community.pioneer.entity.PioneerStatus;
import com.community.pioneer.exception.PioneerException;
import com.community.pioneer.repository.master.PioneerEntryRepository;
import com.community.pioneer.repository.master.PioneerQueries;
import com.community.pioneer.repository.master.PioneerQueries.Ref;
import com.community.point.entity.PointReason;
import com.community.point.repository.master.PointPendingGrantStore;
import com.community.point.service.PointService;
import com.community.point.service.PointService.HeldRelease;
import com.community.post.entity.PostEntity;
import com.community.post.repository.master.PostRepository;
import com.community.title.repository.master.TitleQueries;
import com.community.user.entity.ProfileEntity;
import com.community.user.entity.UserEntity;
import com.community.user.repository.master.ProfileRepository;
import com.community.user.repository.master.UserRepository;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 개척자 줄(pioneer-history-contract 규칙 1~9) — 줄 서기 · 순위 다시 세기(이어받음) · 내려놓기 · 박탈 · 탈퇴(사망·무효) · 확정·무효 판정. 줄 순서를 바꾸는 일은 모두 그 게시판의
 * 어드바이저리 잠금({@link PioneerQueries#lockBoard}) 아래에서 하고, 잠근 <b>뒤에</b> 줄 엔티티를 읽는다(먼저 읽으면 다른 서버가 바꾼 값을 못 본다).
 *
 * <ul>
 *   <li>순위 = 살아 있는 줄(대기·확정·전설)을 (queued_at, id) 차례로 센 자리. 1~slots 가 자리 주인. 끝난 줄(무효·내려놓음·박탈)은 순위를 비운다 — 뒤 순번이 한 칸씩 올라 이어받는다.</li>
 *   <li>자리 밖에서 자리 안으로 들어온 줄은 「이어받음」 알림, 이미 확정된 줄이면 역사관 PIONEER_PASSED. 이어받은 사람에게 포인트 보너스는 없다(보너스는 줄 설 때 자리 안일 때만).</li>
 *   <li>탈퇴: 확정된 자리 주인은 전설(DEAD — 자리 유지·닉네임 박제·역사관 PIONEER_DEAD), 그 밖(대기·자리 밖)은 무효.</li>
 * </ul>
 */
@Service
public class PioneerQueueService {

    // 줄 서기 자격이 없는 까닭(GET /api/boards/{slug}/pioneer-eligibility 의 reason)
    public static final String FEATURE_OFF = "FEATURE_OFF";
    public static final String BOARD_OFF = "BOARD_OFF";
    public static final String GUEST = "GUEST";
    public static final String NOT_VERIFIED = "NOT_VERIFIED";
    /** 레벨이 설정 {@code minLevel} 보다 낮다(V352 — 예전의 고정 「견습 등급 이상」 GRADE 를 대신한다) */
    public static final String LEVEL = "LEVEL";
    /** 줄 서는 글을 포함한 살아 있는 글이 설정 {@code minPosts} 보다 적다(V352) */
    public static final String POSTS = "POSTS";
    public static final String ALREADY = "ALREADY";
    public static final String MAX_BOARDS = "MAX_BOARDS";
    public static final String ENDED = "ENDED";
    /** AI 회원·운영팀 계정(계약 밖 덧붙임 — 화면은 줄 서기 안내를 숨기면 된다) */
    public static final String EXCLUDED = "EXCLUDED";

    // 끝난 까닭 코드(end_reason — 박탈은 운영자가 쓴 사유)
    public static final String END_STEPPED_DOWN = "STEPPED_DOWN";
    public static final String END_WITHDRAWN = "WITHDRAWN";
    public static final String END_POST_GONE = "POST_GONE";
    public static final String END_POST_HIDDEN = "POST_HIDDEN";
    public static final String END_TOO_SHORT = "TOO_SHORT";

    /** 대기 줄 판정 결과 */
    public enum Outcome {
        CONFIRMED,
        VOIDED,
        /** 아직 확정 차례가 아니다 */
        WAITING,
        /** 이미 다른 곳이 처리했다 */
        SKIPPED
    }

    private final PioneerSettingsReader settings;
    private final PioneerQueries queries;
    private final PioneerEntryRepository entries;
    private final BoardRepository boards;
    private final BoardCatalog catalog;
    private final UserRepository users;
    private final ProfileRepository profiles;
    private final TitleQueries titleQueries;
    private final PostRepository posts;
    private final PointService points;
    private final PointPendingGrantStore pendingGrants;
    private final MemberNotificationPublisher notifier;
    private final HistoryRecorder history;
    private final SnowflakeIdGenerator ids;
    private final Clock clock;

    public PioneerQueueService(PioneerSettingsReader settings, PioneerQueries queries, PioneerEntryRepository entries, BoardRepository boards, BoardCatalog catalog,
                               UserRepository users, ProfileRepository profiles, TitleQueries titleQueries, PostRepository posts, PointService points,
                               PointPendingGrantStore pendingGrants, MemberNotificationPublisher notifier, HistoryRecorder history, SnowflakeIdGenerator ids,
                               ObjectProvider<Clock> clocks) {
        this.settings = settings;
        this.queries = queries;
        this.entries = entries;
        this.boards = boards;
        this.catalog = catalog;
        this.users = users;
        this.profiles = profiles;
        this.titleQueries = titleQueries;
        this.posts = posts;
        this.points = points;
        this.pendingGrants = pendingGrants;
        this.notifier = notifier;
        this.history = history;
        this.ids = ids;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    /**
     * 그 회원이 지금 그 게시판에 글을 하나 더 쓰면 줄을 설 수 있는가 — 설 수 있으면 null, 아니면 까닭(FEATURE_OFF · BOARD_OFF · GUEST · NOT_VERIFIED · EXCLUDED · LEVEL ·
     * POSTS · ALREADY · ENDED · MAX_BOARDS). 익명 글은 부르는 쪽이 거른다(익명 게시판은 대상이 될 수 없다).
     */
    @Transactional(readOnly = true)
    public String reason(BoardEntity board, Long userId, PioneerSettings s, Instant now) {
        return reason(board, userId, s, now, null);
    }

    /** 줄 서기 최소 글 수까지 먼저 더 써야 하는 글 수 — 지금 쓰는 글을 하나로 친다(0 이면 이번 글로 설 수 있다) */
    @Transactional(readOnly = true)
    public long postsLeft(long userId, PioneerSettings s, Instant now) {
        return Math.max(0, s.minPosts() - (queries.livePostsOf(userId, null, now) + 1));
    }

    /**
     * @param postId 이미 만든 줄 서는 글(글쓰기 훅) — 글 수를 셀 때 이 글은 빼고 세어 「+1」 한다(아직 쓰지 않은 글쓰기 안내와 같은 셈). 없으면 null
     */
    private String reason(BoardEntity board, Long userId, PioneerSettings s, Instant now, Long postId) {
        if (!s.live(now)) {
            return FEATURE_OFF;
        }
        if (board == null || !PioneerBoardRules.queues(board)) {
            return BOARD_OFF;
        }
        if (userId == null) {
            return GUEST;
        }
        UserEntity user = users.findById(userId).orElse(null);
        ProfileEntity profile = profiles.findById(userId).orElse(null);
        if (user == null || user.isGone() || profile == null) {
            return GUEST;
        }
        if (!user.isEmailVerified()) {
            return NOT_VERIFIED;
        }
        if (titleQueries.excluded(userId)) {
            return EXCLUDED;
        }
        if (profile.getLevel() < s.minLevel()) {
            return LEVEL;
        }
        if (s.minPosts() > 1 && queries.livePostsOf(userId, postId, now) + 1 < s.minPosts()) {
            return POSTS;
        }
        Optional<PioneerEntryEntity> mine = queries.nonVoid(board.getId(), userId);
        if (mine.isPresent()) {
            PioneerStatus st = mine.get().getStatus();
            return st == PioneerStatus.STEPPED_DOWN || st == PioneerStatus.DISQUALIFIED ? ENDED : ALREADY;
        }
        if (queries.heldSlots(userId, s.slots()) >= s.maxBoardsPerMember()) {
            return MAX_BOARDS;
        }
        return null;
    }

    /**
     * 글쓰기 훅 — 회원 글을 만든 트랜잭션 안(글쓰기 지급 뒤)에서 부른다. 자격이 있으면 게시판을 잠그고 줄을 세운 뒤 순위를 다시 센다. 자리 안이면 포인트 보너스를 보류한다
     * ({@code postPoints} × (배수 − 1)). 자격이 없으면 아무것도 하지 않는다. 소모임 글·익명 글은 부르지 않는다.
     *
     * @return 세운 줄(없으면 빈)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<PioneerEntryEntity> onPostCreated(long boardId, long userId, long postId, long postPoints, Instant postAt) {
        PioneerSettings s = settings.current();
        if (!s.live(postAt)) {
            return Optional.empty();
        }
        BoardEntity board = boards.findById(boardId).orElse(null);
        if (board == null || !PioneerBoardRules.queues(board)) {
            return Optional.empty();
        }
        queries.lockBoard(boardId);
        if (reason(board, userId, s, postAt, postId) != null) {
            return Optional.empty();
        }
        Instant now = postAt.truncatedTo(ChronoUnit.MICROS);
        PioneerEntryEntity entry = PioneerEntryEntity.queue(ids.nextId(), boardId, userId, postId, now, board.getName(), now);
        entries.persist(entry);
        rerank(board, entry.getBoardNameSnapshot(), boardId, s, now, entry.getId());
        if (entry.getRank() != null && entry.getRank() <= s.slots()) {
            points.pioneerBonus(userId, postId, postPoints, s.pointMultiplier(), s.holdDays());
        }
        return Optional.of(entry);
    }

    /** 회원이 내려놓는다 — 대기·확정 줄만. 뒤 순번이 이어받고 그 게시판에는 다시 서지 못한다 */
    @Transactional
    public PioneerEntryEntity stepDown(long userId, long entryId) {
        long boardId = queries.boardOf(entryId).orElseThrow(PioneerException::notFound);
        queries.lockBoard(boardId);
        PioneerEntryEntity e = entries.findById(entryId).filter(x -> x.getUserId() == userId).orElseThrow(PioneerException::notFound);
        if (!e.getStatus().open()) {
            throw PioneerException.stateInvalid();
        }
        finish(e, PioneerStatus.STEPPED_DOWN, END_STEPPED_DOWN, null, now());
        return e;
    }

    /** 운영자 박탈 — 대기·확정 줄만(사유 필수 · 되돌리지 않는다). 보류 중 포인트는 취소, 이미 확정된 포인트는 둔다. 박탈 알림. 감사는 부르는 쪽 */
    @Transactional
    public PioneerEntryEntity disqualify(long entryId, String reason, long operatorId) {
        long boardId = queries.boardOf(entryId).orElseThrow(PioneerException::notFound);
        queries.lockBoard(boardId);
        PioneerEntryEntity e = entries.findById(entryId).orElseThrow(PioneerException::notFound);
        if (!e.getStatus().open()) {
            throw PioneerException.stateInvalid();
        }
        Integer rank = e.getRank();
        BoardEntity board = finish(e, PioneerStatus.DISQUALIFIED, reason, operatorId, now());
        notifier.pioneer(e.getUserId(), MemberNotificationType.PIONEER_DISQUALIFIED, board == null ? e.getBoardNameSnapshot() : board.getName(), rank, reason, "/me/titles");
        return e;
    }

    /**
     * 탈퇴 — 탈퇴 완료 트랜잭션에서 <b>닉네임을 지우기 전에</b> 부른다(박제할 닉네임이 살아 있을 때). 확정된 자리 주인은 전설(DEAD), 그 밖의 진행 중인 줄은 무효. 기능이 꺼져 있어도 한다.
     * 배치가 놓친 것을 다시 쓸어 담는다({@code nickname} 이 이미 지워졌으면 null — 박제 없이 전설).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public int onWithdraw(long userId, String nickname, Instant at) {
        PioneerSettings s = settings.current();
        Instant now = at.truncatedTo(ChronoUnit.MICROS);
        int changed = 0;
        for (Ref ref : queries.openRefsOfUser(userId)) {
            queries.lockBoard(ref.boardId());
            PioneerEntryEntity e = entries.findById(ref.id()).orElse(null);
            if (e == null || !e.getStatus().open()) {
                continue;
            }
            if (e.getStatus() == PioneerStatus.CONFIRMED && e.getRank() != null && e.getRank() <= s.slots()) {
                e.die(nickname, now);
                endHighlight(e.getId(), PioneerHighlightEntity.ENDED, now);
                BoardEntity board = boards.findById(e.getBoardId()).orElse(null);
                history.pioneer(HistoryKind.PIONEER_DEAD, e, board == null ? null : board.getName(), now);
            } else {
                finish(e, PioneerStatus.VOID, END_WITHDRAWN, null, now);
            }
            changed++;
        }
        return changed;
    }

    /**
     * 대기 줄 하나를 판정한다(배치 — 줄마다 한 트랜잭션). 회원 탈퇴면 무효 · 글이 지워졌거나(예약 삭제 포함) 신고로 숨겨졌으면 무효 · 확정 차례(줄 선 뒤 holdDays)가 됐는데 본문이
     * minBodyChars 보다 짧으면 무효 · 아니면 확정. 자리 주인의 확정이면 보류 보너스를 지급하고 확정 알림 + 역사관 PIONEER_CONFIRMED.
     */
    @Transactional
    public Outcome settle(long entryId, long boardId, Instant at) {
        PioneerSettings s = settings.current();
        Instant now = at.truncatedTo(ChronoUnit.MICROS);
        queries.lockBoard(boardId);
        PioneerEntryEntity e = entries.findById(entryId).orElse(null);
        if (e == null || e.getStatus() != PioneerStatus.PENDING) {
            return Outcome.SKIPPED;
        }
        UserEntity user = users.findById(e.getUserId()).orElse(null);
        if (user == null || user.isGone()) {
            finish(e, PioneerStatus.VOID, END_WITHDRAWN, null, now);
            return Outcome.VOIDED;
        }
        PostEntity post = posts.findById(e.getPostId()).orElse(null);
        if (post == null || post.isGoneAt(now)) {
            finish(e, PioneerStatus.VOID, END_POST_GONE, null, now);
            return Outcome.VOIDED;
        }
        if (post.isHiddenAt(now)) {
            finish(e, PioneerStatus.VOID, END_POST_HIDDEN, null, now);
            return Outcome.VOIDED;
        }
        if (e.getQueuedAt().plus(Duration.ofDays(s.holdDays())).isAfter(now)) {
            return Outcome.WAITING;
        }
        if (PointService.visibleLength(post.plainContent()) < s.minBodyChars()) {
            finish(e, PioneerStatus.VOID, END_TOO_SHORT, null, now);
            return Outcome.VOIDED;
        }
        e.confirm(now);
        if (e.getRank() != null && e.getRank() <= s.slots()) {
            releaseBonus(e, now);
            BoardEntity board = boards.findById(e.getBoardId()).orElse(null);
            String name = board == null ? e.getBoardNameSnapshot() : board.getName();
            notifier.pioneer(e.getUserId(), MemberNotificationType.PIONEER_CONFIRMED, name, e.getRank(), null, board == null ? "/me/titles" : "/boards/" + board.getSlug());
            history.pioneer(HistoryKind.PIONEER_CONFIRMED, e, name, now);
        }
        return Outcome.CONFIRMED;
    }

    /** 확정 시각 — 줄 선 시각 + holdDays */
    public static Instant confirmAt(PioneerEntryEntity e, PioneerSettings s) {
        return e.getQueuedAt().plus(Duration.ofDays(s.holdDays()));
    }

    // ── 안쪽 ─────────────────────────────────────────────────────────────

    /** 줄을 끝내고(순위 비움) 보류 보너스 취소(대기였으면) · 강조 끝 · 순위 다시 세기. 잠금 아래에서 부른다 */
    private BoardEntity finish(PioneerEntryEntity e, PioneerStatus to, String reason, Long operatorId, Instant now) {
        boolean wasPending = e.getStatus() == PioneerStatus.PENDING;
        e.end(to, reason, operatorId, now);
        if (wasPending) {
            points.cancelHeld(PointService.REF_POST, e.getPostId(), PointReason.PIONEER_BONUS, to.name());
        }
        endHighlight(e.getId(), PioneerHighlightEntity.ENDED, now);
        BoardEntity board = boards.findById(e.getBoardId()).orElse(null);
        rerank(board, e.getBoardNameSnapshot(), e.getBoardId(), settings.current(), now, null);
        return board;
    }

    /**
     * 순위를 다시 센다 — 잠금 아래. 자리 밖에서 자리 안으로 들어온 줄(방금 넣은 줄 {@code newEntryId}·전설 제외)에 이어받음 알림, 확정 줄이면 역사관 PIONEER_PASSED.
     */
    private void rerank(BoardEntity board, String snapshotName, long boardId, PioneerSettings s, Instant now, Long newEntryId) {
        List<PioneerEntryEntity> list = queries.ranked(boardId);
        String name = board == null ? snapshotName : board.getName();
        int rank = 1;
        for (PioneerEntryEntity e : list) {
            Integer old = e.getRank();
            if (old == null || old != rank) {
                boolean wasSeat = old != null && old <= s.slots();
                e.changeRank(rank);
                if (!wasSeat && rank <= s.slots() && old != null && !Objects.equals(e.getId(), newEntryId) && e.getStatus() != PioneerStatus.DEAD) {
                    notifier.pioneer(e.getUserId(), MemberNotificationType.PIONEER_INHERITED, name, rank, null, board == null ? "/me/titles" : "/boards/" + board.getSlug());
                    if (e.getStatus() == PioneerStatus.CONFIRMED) {
                        history.pioneer(HistoryKind.PIONEER_PASSED, e, name, now);
                    }
                }
            }
            rank++;
        }
    }

    /** 확정 때 그 글의 보류 보너스를 지급(대상이 사라졌거나 회원이 받을 수 없으면 그 까닭으로 취소) */
    private void releaseBonus(PioneerEntryEntity e, Instant now) {
        pendingGrants.lockPending(PointReason.PIONEER_BONUS.name(), PointService.REF_POST, e.getPostId()).ifPresent(row -> {
            HeldRelease outcome = points.releaseHeld(row.getUserId(), PointReason.PIONEER_BONUS, row.getRefType(), row.getRefId(), row.getAmount());
            if (outcome == HeldRelease.RELEASED) {
                row.release(now);
            } else {
                row.cancel(outcome.name(), now);
            }
        });
    }

    private void endHighlight(long entryId, String reason, Instant now) {
        queries.activeOfEntry(entryId).ifPresent(h -> h.end(reason, now));
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
