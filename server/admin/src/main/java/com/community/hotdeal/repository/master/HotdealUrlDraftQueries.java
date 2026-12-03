package com.community.hotdeal.repository.master;

import com.community.hotdeal.entity.HotdealUrlDraftEntity;
import com.community.hotdeal.entity.HotdealUrlDraftStatus;
import com.community.hotdeal.entity.QHotdealUrlDraftEntity;
import com.community.zconfiguration.jpa.IrobitRepositoryQDSL;
import com.querydsl.core.Tuple;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;

/**
 * 주소로 핫딜 쓰기 초안({@code hotdeal_url_drafts}) 목록·셈·만드는 일 집기 — 관리자 서버. <b>부르는 쪽 트랜잭션에 참여한다</b>(집기는 그 문장 한 번으로 끝나는 조건부 UPDATE).
 */
@Repository
public class HotdealUrlDraftQueries extends IrobitRepositoryQDSL {

    private static final QHotdealUrlDraftEntity D = QHotdealUrlDraftEntity.hotdealUrlDraftEntity;

    public HotdealUrlDraftQueries(JPAQueryFactory query) {
        super(query);
    }

    /** 최근 만든 순(같은 시각이면 ID 큰 것 먼저) */
    public List<HotdealUrlDraftEntity> recent(int limit) {
        return query.selectFrom(D).orderBy(D.createdAt.desc(), D.id.desc()).limit(limit).fetch();
    }

    /** 상태별 건수(한 문장) — 없는 상태는 0 */
    public Map<HotdealUrlDraftStatus, Long> countByStatus() {
        Map<HotdealUrlDraftStatus, Long> out = new EnumMap<>(HotdealUrlDraftStatus.class);
        for (HotdealUrlDraftStatus s : HotdealUrlDraftStatus.values()) {
            out.put(s, 0L);
        }
        for (Tuple t : query.select(D.status, D.id.count()).from(D).groupBy(D.status).fetch()) {
            out.put(t.get(D.status), t.get(D.id.count()));
        }
        return out;
    }

    /** {@code since} 이후 게시한 수(하루 상한 — 한국 시각 하루의 시작을 넘긴다) */
    public long countPublishedSince(Instant since) {
        Long n = query.select(D.id.count()).from(D).where(D.status.eq(HotdealUrlDraftStatus.PUBLISHED), D.publishedAt.goe(since)).fetchOne();
        return n == null ? 0 : n;
    }

    /**
     * 만드는 중인데 아무도 집지 않았거나 집은 지 오래된 줄(서버가 죽었다) — 오래된 것부터.
     *
     * @param staleBefore 이 시각 전에 집은 것은 다시 집는다
     */
    public List<Long> claimable(Instant staleBefore, int limit) {
        return query.select(D.id).from(D)
                .where(D.status.eq(HotdealUrlDraftStatus.GENERATING), D.claimedAt.isNull().or(D.claimedAt.lt(staleBefore)))
                .orderBy(D.createdAt.asc(), D.id.asc()).limit(limit).fetch();
    }

    /**
     * 만드는 일을 집는다(조건부 UPDATE — 서버 여러 대·바로 시작과 주기 훑기가 겹쳐도 한 곳만 1을 받는다). 집은 횟수를 하나 올린다.
     *
     * @return 집었으면 true
     */
    public boolean claim(long id, Instant now, Instant staleBefore) {
        return query.update(D).set(D.claimedAt, now).set(D.attempts, D.attempts.add(1))
                .where(D.id.eq(id), D.status.eq(HotdealUrlDraftStatus.GENERATING), D.claimedAt.isNull().or(D.claimedAt.lt(staleBefore)))
                .execute() == 1;
    }
}
