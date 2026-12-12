package com.community.qa.repository.master;

import com.community.aimember.entity.AiDraftEntity;
import com.community.aimember.entity.AiDraftKind;
import com.community.aimember.entity.QAiDraftEntity;
import com.community.aimember.repository.master.AiMemberQueries;
import com.community.comment.entity.QCommentEntity;
import com.community.post.entity.QPostEntity;
import com.community.post.repository.master.PostRepositoryQDSL;
import com.community.qa.entity.QQaPostEntity;
import com.community.qa.entity.QaAiState;
import com.community.qa.entity.QaPostEntity;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import com.community.zconfiguration.jpa.IrobitRepositoryQDSL;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

/**
 * 질문·답변 질의(V329) — 실행기의 새 질문·답 차례, 하루 상한 셈, 도우미 답(그 글에 도우미가 단 원댓글)·생성 줄, 글 목록의 해결 거르기.
 * 「질문」 = 「질문·답변 쓰기」({@code boards.qa_enabled})가 켜진 게시판의 글. 글 표는 id(Snowflake = 시각) 범위 파티션이라 시각 조건에 id 하한을 같이 건다.
 */
@Repository
public class QaQueries extends IrobitRepositoryQDSL {

    private static final QPostEntity P = QPostEntity.postEntity;
    private static final QCommentEntity C = QCommentEntity.commentEntity;
    private static final QAiDraftEntity D = QAiDraftEntity.aiDraftEntity;
    private static final QQaPostEntity Q = QQaPostEntity.qaPostEntity;

    public QaQueries(JPAQueryFactory query) {
        super(query);
    }

    /** 판정할 새 질문 */
    public record NewPost(long postId, long boardId, long authorId, String title, Instant createdAt) {
    }

    /**
     * 아직 판정하지 않은 질문 — {@code since}~{@code until} 에 쓴 것, 오래된 것이 위. 보이는 글 · 숨김 아님 · 비밀글 아님 · 소모임 글 아님 · 회원 글(비회원·AI 회원 글 제외) ·
     * AI 제외 설정을 켜지 않은 회원 · 질문 줄이 없거나 판정 전({@code ai_state} NULL — 글쓴이가 먼저 채택해 줄만 생긴 것).
     */
    public List<NewPost> untriaged(Collection<Long> boardIds, Instant since, Instant until, Instant now, int limit) {
        if (boardIds == null || boardIds.isEmpty()) {
            return List.of();
        }
        BooleanExpression where = PostRepositoryQDSL.alive(P, now).and(PostRepositoryQDSL.notHidden(P, now)).and(P.secret.isFalse()).and(P.groupId.isNull())
                .and(P.boardId.in(boardIds)).and(P.authorId.isNotNull()).and(AiMemberQueries.notAiAuthor(P.authorId))
                .and(AiMemberQueries.notOptedOut(P.authorId)) // 「내 글·댓글을 AI 회원에게 보내지 않기」(V264)를 켠 회원의 질문은 제공사로 보내지 않는다
                .and(P.id.goe(SnowflakeIdGenerator.floorIdAt(since))).and(P.createdAt.goe(since)).and(P.createdAt.loe(until))
                .and(JPAExpressions.selectOne().from(Q).where(Q.postId.eq(P.id), Q.aiState.isNotNull()).notExists());
        return query.select(P.id, P.boardId, P.authorId, P.title, P.createdAt).from(P).where(where).orderBy(P.id.asc()).limit(limit).fetch().stream()
                .map(t -> new NewPost(t.get(P.id), t.get(P.boardId), t.get(P.authorId), t.get(P.title), t.get(P.createdAt))).toList();
    }

    /** 답을 만들 질문(WAITING) — 오래된 것이 위 */
    public List<QaPostEntity> waitingRows(int limit) {
        return query.selectFrom(Q).where(Q.aiState.eq(QaAiState.WAITING)).orderBy(Q.createdAt.asc()).limit(limit).fetch();
    }

    /**
     * 그 시각 뒤 답 차례에 든 질문 수 — 하루 상한(사이트 · 회원). 위험·상한으로 달지 않은 질문은 세지 않고, 차례에 들었다가 실패한 질문은 센다(제공사를 이미 불렀다).
     *
     * @param authorId 그 회원만(null 이면 사이트 전체)
     */
    public long queuedSince(Long authorId, Instant since) {
        BooleanExpression where = Q.queuedAt.goe(since);
        if (authorId != null) {
            where = where.and(Q.authorId.eq(authorId));
        }
        Long n = query.select(Q.postId.count()).from(Q).where(where).fetchOne();
        return n == null ? 0 : n;
    }

    /** 그 글에 도우미가 단 AI 답 — 원댓글 중 가장 먼저 단 것(지운 것 제외, 숨긴 것은 포함 — 화면이 숨김 자리로 그린다) */
    public Optional<Long> answerId(long postId, long helperUserId) {
        Long id = query.select(C.id).from(C).where(C.postId.eq(postId), C.parentId.isNull(), C.deletedAt.isNull(), C.authorId.eq(helperUserId))
                .orderBy(C.id.asc()).fetchFirst();
        return Optional.ofNullable(id);
    }

    /** 그 글에 도우미가 만든 댓글 생성 줄(모든 상태 — 실패 포함, 오래된 것이 위) */
    public List<AiDraftEntity> drafts(long postId, long helperId) {
        return query.selectFrom(D).where(D.postId.eq(postId), D.kind.eq(AiDraftKind.COMMENT), D.aiMemberId.eq(helperId)).orderBy(D.id.asc()).fetch();
    }

    /**
     * 글 목록의 해결 거르기({@code ?qa=SOLVED|UNSOLVED}) — SOLVED 는 채택한 답이 있는 글, UNSOLVED 는 그 밖(질문 줄이 없는 글 포함).
     *
     * @param solved true = 해결됨
     */
    public static BooleanExpression solvedFilter(QPostEntity post, boolean solved) {
        BooleanExpression picked = JPAExpressions.selectOne().from(Q).where(Q.postId.eq(post.id), Q.pickedCommentId.isNotNull()).exists();
        return solved ? picked : picked.not();
    }
}
