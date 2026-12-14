package com.community.pioneer.service;

import com.community.board.entity.BoardEntity;
import com.community.board.repository.master.BoardRepository;
import com.community.board.service.BoardFields;
import com.community.history.service.HistoryReader;
import com.community.pioneer.dto.PioneerBoardRef;
import com.community.pioneer.dto.PioneerMemberView;
import com.community.pioneer.dto.PioneerSettings;
import com.community.pioneer.dto.response.BoardPioneersView;
import com.community.pioneer.dto.response.MyPioneersView;
import com.community.pioneer.dto.response.PioneerEligibilityView;
import com.community.pioneer.dto.response.PioneerHolderView;
import com.community.pioneer.dto.response.PioneerRecruitingView;
import com.community.pioneer.entity.PioneerEntryEntity;
import com.community.pioneer.entity.PioneerHighlightEntity;
import com.community.pioneer.entity.PioneerStatus;
import com.community.pioneer.exception.PioneerException;
import com.community.pioneer.repository.master.PioneerQueries;
import com.community.pioneer.repository.master.PioneerQueries.BoardCounts;
import com.community.title.entity.MemberTitlePrefEntity;
import com.community.title.repository.master.MemberTitlePrefRepository;
import com.community.zconfiguration.time.ServiceTime;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 공개 사이트의 개척자 읽기·내려놓기(pioneer-history-contract 「API」) — 게시판 띠 · 줄 서기 안내 · 홈 모집 가젯 · 내 개척자. 줄을 바꾸는 일은 shared {@link PioneerQueueService} 가 한다.
 */
@Service
public class PublicPioneerService {

    public static final int RECRUIT_DEFAULT = 6;
    public static final int RECRUIT_MAX = 20;

    private final PioneerSettingsReader settings;
    private final PioneerQueries queries;
    private final PioneerQueueService queue;
    private final PioneerMemberResolver members;
    private final BoardRepository boards;
    private final MemberTitlePrefRepository prefs;
    private final Clock clock;

    public PublicPioneerService(PioneerSettingsReader settings, PioneerQueries queries, PioneerQueueService queue, PioneerMemberResolver members, BoardRepository boards,
                                MemberTitlePrefRepository prefs, ObjectProvider<Clock> clocks) {
        this.settings = settings;
        this.queries = queries;
        this.queue = queue;
        this.members = members;
        this.boards = boards;
        this.prefs = prefs;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    /** 게시판 개척자 띠 — 기능이 꺼졌으면 enabled false · 빈 목록 */
    @Transactional(readOnly = true)
    public BoardPioneersView board(String slug) {
        BoardEntity b = visibleBoard(slug);
        PioneerSettings s = settings.current();
        boolean eligible = PioneerBoardRules.queues(b);
        List<PioneerHolderView> holders = s.enabled() ? holders(b.getId(), s, true) : List.of();
        return new BoardPioneersView(s.enabled(), eligible, s.slots(), holders, Math.max(0, s.slots() - holders.size()), s.holdDays(), s.minBodyChars(),
                s.pointMultiplier(), s.highlightPerMonth());
    }

    /** 줄 서기 안내 — 비회원이면 GUEST */
    @Transactional(readOnly = true)
    public PioneerEligibilityView eligibility(String slug, Long userId) {
        BoardEntity b = visibleBoard(slug);
        PioneerSettings s = settings.current();
        Instant now = clock.instant();
        String reason = queue.reason(b, userId, s, now);
        long postsLeft = PioneerQueueService.POSTS.equals(reason) ? queue.postsLeft(userId, s, now) : 0;
        return new PioneerEligibilityView(reason == null, reason, s.holdDays(), s.minBodyChars(), s.pointMultiplier(), s.highlightPerMonth(), s.minLevel(), s.minPosts(),
                postsLeft);
    }

    /** 홈 「개척자 모집 중」 — 빈 자리가 있는 대상 게시판(게시판 차례) 앞 {@code limit} 곳 + 전체 수 */
    @Transactional(readOnly = true)
    public PioneerRecruitingView recruiting(Integer limit) {
        PioneerSettings s = settings.current();
        if (!s.live(clock.instant())) {
            return new PioneerRecruitingView(List.of(), 0);
        }
        int n = limit == null ? RECRUIT_DEFAULT : Math.max(1, Math.min(RECRUIT_MAX, limit));
        List<BoardEntity> targets = boards.findAll().stream().filter(PioneerBoardRules::queues)
                .sorted(Comparator.comparingInt(BoardEntity::getSortOrder).thenComparing(BoardEntity::getId)).toList();
        Map<Long, BoardCounts> counts = queries.counts(targets.stream().map(BoardEntity::getId).toList(), s.slots());
        List<PioneerRecruitingView.Item> open = new ArrayList<>();
        for (BoardEntity b : targets) {
            long held = counts.getOrDefault(b.getId(), BoardCounts.NONE).holders();
            int openSlots = (int) Math.max(0, s.slots() - held);
            if (openSlots > 0) {
                open.add(new PioneerRecruitingView.Item(HistoryReader.boardRef(b, null), openSlots, (int) held));
            }
        }
        return new PioneerRecruitingView(open.size() > n ? open.subList(0, n) : open, open.size());
    }

    /** 내 개척자 — 진행 중인 줄(대기·확정, 자리 밖은 WAITING) + 이번 달 남은 강조 */
    @Transactional(readOnly = true)
    public MyPioneersView mine(long userId) {
        PioneerSettings s = settings.current();
        Instant now = clock.instant();
        List<PioneerEntryEntity> rows = queries.openOfUser(userId);
        Map<Long, BoardEntity> boardMap = boards.findAllById(rows.stream().map(PioneerEntryEntity::getBoardId).toList()).stream()
                .collect(Collectors.toMap(BoardEntity::getId, Function.identity()));
        Map<Long, PioneerHighlightEntity> active = queries.activeOfUser(userId).stream().filter(h -> h.activeAt(now))
                .collect(Collectors.toMap(PioneerHighlightEntity::getEntryId, Function.identity(), (a, b) -> a));
        List<MyPioneersView.Item> items = new ArrayList<>();
        for (PioneerEntryEntity e : rows) {
            int rank = e.getRank() == null ? 0 : e.getRank();
            String status = rank > s.slots() ? "WAITING" : e.getStatus().name();
            Instant confirmAt = e.getStatus() == PioneerStatus.CONFIRMED ? e.getConfirmedAt() : PioneerQueueService.confirmAt(e, s);
            PioneerHighlightEntity h = active.get(e.getId());
            items.add(new MyPioneersView.Item(e.getId().toString(), HistoryReader.boardRef(boardMap.get(e.getBoardId()), e.getBoardNameSnapshot()), rank, status, rank,
                    confirmAt, h == null ? null : new MyPioneersView.Highlight(true, h.getPostId().toString(), h.getEndsAt())));
        }
        String display = prefs.findById(userId).map(MemberTitlePrefEntity::getPioneerDisplay).orElse(MemberTitlePrefEntity.PIONEER_ONLY);
        return new MyPioneersView(display, items, highlightLeft(userId, s, now), s.highlightPerMonth(), s.highlightDays());
    }

    /** 내려놓기 — 204 */
    public void stepDown(long userId, String entryIdText) {
        queue.stepDown(userId, parseId(entryIdText));
    }

    /**
     * 그 게시판의 자리 주인(순위 1~slots) — {@code includePending} 이면 확정 대기도. 비공개 회원은 가리고 전설은 박제 닉네임.
     */
    @Transactional(readOnly = true)
    public List<PioneerHolderView> holders(long boardId, PioneerSettings s, boolean includePending) {
        List<PioneerEntryEntity> seats = queries.ranked(boardId).stream()
                .filter(e -> e.getRank() != null && e.getRank() <= s.slots() && (includePending || e.getStatus() != PioneerStatus.PENDING)).toList();
        Map<Long, PioneerMemberView> views = members.resolve(seats.stream().map(PioneerEntryEntity::getUserId).toList());
        List<PioneerHolderView> out = new ArrayList<>();
        for (PioneerEntryEntity e : seats) {
            PioneerMemberView m = e.getStatus() == PioneerStatus.DEAD && e.getNicknameSnapshot() != null ? PioneerMemberView.legend(e.getUserId(), e.getNicknameSnapshot())
                    : e.getStatus() == PioneerStatus.DEAD ? PioneerMemberView.legend(e.getUserId(), null) : views.get(e.getUserId());
            out.add(new PioneerHolderView(e.getRank(), e.getRank() == 1, e.getStatus().name(), e.getConfirmedAt(), m));
        }
        return out;
    }

    /** 이번 달(1일 KST) 남은 강조 횟수 */
    public int highlightLeft(long userId, PioneerSettings s, Instant now) {
        Instant monthStart = LocalDate.ofInstant(now, ServiceTime.ZONE).withDayOfMonth(1).atStartOfDay(ServiceTime.ZONE).toInstant();
        return (int) Math.max(0, s.highlightPerMonth() - queries.usedSince(userId, monthStart));
    }

    /** 공개 게시판(켜짐 · 소모임 아님) — 없으면 404 */
    BoardEntity visibleBoard(String slug) {
        return boards.findBySlug(slug == null ? "" : slug.strip()).filter(b -> b.isActive() && !BoardFields.KIND_GROUP.equals(b.getKind()))
                .orElseThrow(PioneerException::boardNotFound);
    }

    static long parseId(String text) {
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException | NullPointerException e) {
            throw PioneerException.notFound();
        }
    }
}
