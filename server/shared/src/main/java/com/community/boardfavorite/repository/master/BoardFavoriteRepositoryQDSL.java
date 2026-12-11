package com.community.boardfavorite.repository.master;

import com.community.boardfavorite.dto.BoardFavoriteTarget;
import com.community.boardfavorite.entity.QBoardFavoriteEntity;
import com.querydsl.core.Tuple;
import com.community.zconfiguration.jpa.IrobitRepositoryQDSL;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Repository;

/**
 * 즐겨찾기 줄 읽기·지우기와 채움 상태 upsert. <b>트랜잭션은 부르는 서비스가 연다</b>({@code BoardFavoriteWriter}).
 */
@Repository
public class BoardFavoriteRepositoryQDSL extends IrobitRepositoryQDSL {

    private static final QBoardFavoriteEntity FAVORITE = QBoardFavoriteEntity.boardFavoriteEntity;

    private final EntityManager entityManager;

    public BoardFavoriteRepositoryQDSL(JPAQueryFactory query, EntityManager entityManager) {
        super(query);
        this.entityManager = entityManager;
    }

    /**
     * 채움 상태 행이 없으면 만든다 — 만들었으면 1, 이미 있었으면 0. 다른 트랜잭션이 같은 회원의 행을 막 만들고 있으면 그 커밋까지 기다린 뒤 0 이다
     * (첫 조회 지연 채우기를 동시 요청 중 하나만 하게).
     *
     * <p>Native SQL 인 이유: PostgreSQL 의 {@code INSERT ... ON CONFLICT DO NOTHING} 은 JPQL·QueryDSL 에 대응 문법이 없다.
     * 「찾아보고 없으면 넣는다」로 바꾸면 두 문장 사이에 경합이 생겨 {@code duplicate key} 로 깨진다.
     */
    public int insertStateIfAbsent(long userId, Instant now) {
        return entityManager.createNativeQuery(
                        "insert into board_favorite_states (user_id, created_at, updated_at) values (?1, ?2, ?2) on conflict (user_id) do nothing")
                .setParameter(1, userId)
                .setParameter(2, now)
                .executeUpdate();
    }

    /**
     * 채움 상태 행을 만들거나(없으면) 고치며 <b>잠근다</b> — 같은 회원의 차례 저장·지연 채우기를 한 줄로 세운다(트랜잭션 끝까지 행 잠금).
     *
     * <p>Native SQL 인 이유: 행이 아직 없을 수도 있어 「없으면 넣고 있으면 잠근다」를 한 문장으로 해야 한다 — {@code INSERT ... ON CONFLICT DO UPDATE}.
     */
    public void upsertStateLocked(long userId, Instant now) {
        entityManager.createNativeQuery(
                        "insert into board_favorite_states (user_id, created_at, updated_at) values (?1, ?2, ?2) "
                                + "on conflict (user_id) do update set updated_at = excluded.updated_at")
                .setParameter(1, userId)
                .setParameter(2, now)
                .executeUpdate();
    }

    /** 회원의 즐겨찾기(게시판·메뉴 링크 항목) — 회원이 정한 차례 */
    public List<BoardFavoriteTarget> targetsOf(long userId) {
        List<Tuple> rows = query.select(FAVORITE.boardId, FAVORITE.menuNodeId).from(FAVORITE).where(FAVORITE.userId.eq(userId))
                .orderBy(FAVORITE.sortOrder.asc(), FAVORITE.id.asc()).fetch();
        return rows.stream().map(row -> new BoardFavoriteTarget(row.get(FAVORITE.boardId), row.get(FAVORITE.menuNodeId))).toList();
    }

    /** 회원의 즐겨찾기 줄을 모두 지운다(대량 DELETE — 바로 실행된다) */
    public long deleteAllOf(long userId) {
        return query.delete(FAVORITE).where(FAVORITE.userId.eq(userId)).execute();
    }
}
