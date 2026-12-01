package com.community.boardfavorite.service;

import com.community.boardfavorite.entity.BoardFavoriteEntity;
import com.community.boardfavorite.repository.master.BoardFavoriteRepository;
import com.community.boardfavorite.repository.master.BoardFavoriteRepositoryQDSL;
import com.community.boardfavorite.repository.master.BoardFavoriteStateRepository;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 즐겨찾기 줄의 DB 일 — 메서드마다 짧은 트랜잭션(부르는 쪽 트랜잭션이 있으면 참여 — 가입). 어느 게시판을 넣을지(보이는지·기본 목록)는 부르는 쪽이 정해 넘긴다.
 *
 * <p>동시성(서버 여러 대): 채움 상태 행({@code board_favorite_states})이 회원 단위 잠금 자리다. 지연 채우기는 {@code ON CONFLICT DO NOTHING} 으로 행을 만든 요청 하나만
 * 기본 목록을 넣고, 차례 저장은 {@code ON CONFLICT DO UPDATE} 로 그 행을 잠근 뒤 줄을 갈아 끼운다 — 두 흐름이 겹치면 늦은 쪽이 앞 트랜잭션의 커밋을 기다린다.
 */
@Service
public class BoardFavoriteWriter {

    private final BoardFavoriteRepository favorites;
    private final BoardFavoriteStateRepository states;
    private final BoardFavoriteRepositoryQDSL queries;
    private final SnowflakeIdGenerator ids;

    public BoardFavoriteWriter(BoardFavoriteRepository favorites, BoardFavoriteStateRepository states, BoardFavoriteRepositoryQDSL queries, SnowflakeIdGenerator ids) {
        this.favorites = favorites;
        this.states = states;
        this.queries = queries;
        this.ids = ids;
    }

    /** 즐겨찾기를 채운 적 있는가(상태 행 있음) */
    @Transactional(readOnly = true)
    public boolean filled(long userId) {
        return states.existsById(userId);
    }

    /** 회원의 즐겨찾기 게시판 ID — 회원이 정한 차례(보이는지와 무관한 저장 그대로) */
    @Transactional(readOnly = true)
    public List<Long> boardIds(long userId) {
        return queries.boardIdsOf(userId);
    }

    /**
     * 채운 적이 없으면 기본 목록을 넣고 채움으로 표시한다 — 넣었으면 true. 이미 채웠으면(다른 요청이 막 채웠어도) 아무것도 하지 않는다.
     * 기본 목록이 비었으면 채움으로 표시하지 않는다(메뉴가 꺼졌거나 비어 있던 때의 가입·조회가 「모두 뺐다」로 굳지 않게 — 뒤 조회가 다시 시도한다).
     *
     * @param boardIds 기본 목록(차례대로, 중복 없음, 최대 {@value BoardFavoriteRules#MAX}개 — {@link BoardFavoriteRules#defaults})
     */
    @Transactional
    public boolean seedIfAbsent(long userId, List<Long> boardIds) {
        if (boardIds.isEmpty()) {
            return false;
        }
        Instant now = Instant.now();
        if (queries.insertStateIfAbsent(userId, now) == 0) {
            return false;
        }
        insertAll(userId, boardIds, now);
        return true;
    }

    /**
     * 차례 전체를 바꾼다(빈 목록 = 회원이 모두 뺐다 — 채움 상태는 남아 기본 목록으로 다시 채우지 않는다). 검사는 부르는 쪽이 끝냈다.
     *
     * @param boardIds 새 차례(맨 앞 = 즐겨찾기 줄 맨 앞, 중복 없음, 최대 {@value BoardFavoriteRules#MAX}개)
     */
    @Transactional
    public void replace(long userId, List<Long> boardIds) {
        Instant now = Instant.now();
        queries.upsertStateLocked(userId, now);
        // 대량 DELETE 는 바로 실행된다 — 뒤의 persist(커밋 때 INSERT)와 (회원, 게시판) 유일 제약이 부딪히지 않는다
        queries.deleteAllOf(userId);
        insertAll(userId, boardIds, now);
    }

    private void insertAll(long userId, List<Long> boardIds, Instant now) {
        int order = 0;
        for (Long boardId : boardIds) {
            favorites.persist(BoardFavoriteEntity.create(ids.nextId(), userId, boardId, order++, now));
        }
    }
}
