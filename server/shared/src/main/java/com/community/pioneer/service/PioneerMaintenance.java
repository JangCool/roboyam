package com.community.pioneer.service;

import com.community.board.entity.BoardEntity;
import com.community.board.repository.master.BoardRepository;
import com.community.membernotification.entity.MemberNotificationType;
import com.community.membernotification.service.MemberNotificationPublisher;
import com.community.pioneer.entity.PioneerHighlightEntity;
import com.community.pioneer.repository.master.PioneerHighlightRepository;
import com.community.pioneer.repository.master.PioneerQueries;
import com.community.post.entity.PostEntity;
import com.community.post.repository.master.PostRepository;
import com.community.user.entity.ProfileEntity;
import com.community.user.repository.master.ProfileRepository;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 개척자 배치({@code pioneer-daily})의 줄 밖 정리 — 끝난 강조(기간 끝 · 글이 숨겨지거나 지워짐 → 강조 끝 알림), 탈퇴 훅이 놓친 탈퇴 회원 쓸어 담기, 게시판 이름 사본 맞추기.
 * 건마다 한 트랜잭션.
 */
@Service
public class PioneerMaintenance {

    private final PioneerQueries queries;
    private final PioneerHighlightRepository highlights;
    private final PioneerQueueService queue;
    private final PostRepository posts;
    private final BoardRepository boards;
    private final ProfileRepository profiles;
    private final MemberNotificationPublisher notifier;

    public PioneerMaintenance(PioneerQueries queries, PioneerHighlightRepository highlights, PioneerQueueService queue, PostRepository posts, BoardRepository boards,
                              ProfileRepository profiles, MemberNotificationPublisher notifier) {
        this.queries = queries;
        this.highlights = highlights;
        this.queue = queue;
        this.posts = posts;
        this.boards = boards;
        this.profiles = profiles;
        this.notifier = notifier;
    }

    /** 강조 하나 — 글이 지워졌거나 숨겨졌으면 HIDDEN, 기간이 끝났으면 EXPIRED 로 끝내고 알린다. 끝냈으면 true */
    @Transactional
    public boolean sweepHighlight(long highlightId, Instant now) {
        PioneerHighlightEntity h = highlights.findById(highlightId).orElse(null);
        if (h == null || h.getEndedAt() != null) {
            return false;
        }
        PostEntity post = posts.findById(h.getPostId()).orElse(null);
        String reason;
        if (post == null || post.isGoneAt(now) || post.isHiddenAt(now)) {
            reason = PioneerHighlightEntity.HIDDEN;
        } else if (!h.getEndsAt().isAfter(now)) {
            reason = PioneerHighlightEntity.EXPIRED;
        } else {
            return false;
        }
        h.end(reason, PioneerHighlightEntity.EXPIRED.equals(reason) ? h.getEndsAt() : now);
        notifier.pioneer(h.getUserId(), MemberNotificationType.PIONEER_HIGHLIGHT_ENDED, post == null ? "" : post.getTitle(), null, null, "/posts/" + h.getPostId());
        return true;
    }

    /** 탈퇴 회원의 남은 줄 — 확정 자리 주인은 전설(닉네임이 이미 지워졌으면 박제 없이), 그 밖은 무효 */
    @Transactional
    public int sweepWithdrawn(long userId, Instant now) {
        String nickname = profiles.findById(userId).map(ProfileEntity::getNickname).orElse(null);
        return queue.onWithdraw(userId, nickname, now);
    }

    /** 게시판 이름 사본을 지금 이름으로(지워진 게시판은 그대로 — 「사라진 게시판」) — 바꾼 줄 수 */
    @Transactional
    public long syncBoardNames() {
        long changed = 0;
        for (Long boardId : queries.boardsWithEntries()) {
            BoardEntity b = boards.findById(boardId).orElse(null);
            if (b != null) {
                changed += queries.renameBoard(boardId, b.getName());
            }
        }
        return changed;
    }
}
