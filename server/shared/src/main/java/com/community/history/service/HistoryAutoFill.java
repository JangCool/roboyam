package com.community.history.service;

import com.community.board.entity.BoardEntity;
import com.community.board.repository.master.BoardRepository;
import com.community.board.service.BoardFields;
import com.community.history.repository.master.HistoryQueries;
import com.community.post.entity.PostEntity;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 역사관 자동 기록 채우기(배치 {@code pioneer-daily} — pioneer-history-contract 「자동 기록」) — 게시판 첫 글(이미 있는 게시판도 빠진 것을 채운다) · 이정표(회원 100·1,000·10,000명,
 * 글 1,000·10,000·100,000개, 첫 공동구매). 열쇠마다 한 번이라 여러 번 돌아도 같다. 기록 시각은 그 일이 일어난 시각(n 번째 가입·글의 시각).
 */
@Service
public class HistoryAutoFill {

    /** 회원 수 이정표 */
    static final long[] MEMBER_MILESTONES = {100, 1_000, 10_000};
    /** 글 수 이정표 */
    static final long[] POST_MILESTONES = {1_000, 10_000, 100_000};

    private final HistoryQueries queries;
    private final HistoryRecorder recorder;
    private final BoardRepository boards;

    public HistoryAutoFill(HistoryQueries queries, HistoryRecorder recorder, BoardRepository boards) {
        this.queries = queries;
        this.recorder = recorder;
        this.boards = boards;
    }

    /** 첫 글 기록이 빠진 게시판들 — 소모임·19금 전용·늘 비밀글 게시판 제외 */
    @Transactional(readOnly = true)
    public List<Long> boardsMissingFirstPost() {
        return boards.findAll().stream()
                .filter(b -> !BoardFields.KIND_GROUP.equals(b.getKind()) && !b.isAdultOnly() && !BoardFields.SECRET_ALWAYS.equals(b.getSecretMode()))
                .filter(b -> queries.byKey("first-post:" + b.getId()).isEmpty())
                .map(BoardEntity::getId).toList();
    }

    /** 게시판 하나의 첫 글 기록 — 남겼으면 true. 익명 글이면 회원 없이 */
    @Transactional
    public boolean fillFirstPost(long boardId, Instant now) {
        BoardEntity board = boards.findById(boardId).orElse(null);
        if (board == null) {
            return false;
        }
        Optional<PostEntity> first = queries.firstPost(boardId);
        if (first.isEmpty()) {
            return false;
        }
        PostEntity p = first.get();
        return recorder.firstPost(boardId, board.getName(), p.getId(), p.getTitle(), p.isAnonymous() ? null : p.getAuthorId(), p.getCreatedAt(), now);
    }

    /** 이정표 — 새로 남긴 수 */
    @Transactional
    public int fillMilestones(Instant now) {
        int made = 0;
        for (long n : MEMBER_MILESTONES) {
            Optional<Instant> at = queries.nthMemberAt(n);
            if (at.isPresent() && recorder.milestone("members-" + n, at.get(), "회원 " + String.format("%,d", n) + "명을 넘었어요",
                    String.format("%,d", n) + " members joined", now)) {
                made++;
            }
        }
        for (long n : POST_MILESTONES) {
            Optional<Instant> at = queries.nthPostAt(n);
            if (at.isPresent() && recorder.milestone("posts-" + n, at.get(), "글 " + String.format("%,d", n) + "개를 넘었어요",
                    String.format("%,d", n) + " posts written", now)) {
                made++;
            }
        }
        Optional<Instant> groupBuy = queries.firstGroupBuyAt();
        if (groupBuy.isPresent() && recorder.milestone("first-group-buy", groupBuy.get(), "첫 공동구매가 열렸어요", "The first group buy opened", now)) {
            made++;
        }
        return made;
    }
}
