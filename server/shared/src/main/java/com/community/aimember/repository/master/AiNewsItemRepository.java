package com.community.aimember.repository.master;

import com.community.aimember.entity.AiNewsItemEntity;
import com.community.zconfiguration.jpa.IrobitRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** 뉴스 수집 항목({@code ai_news_items}, V228) */
public interface AiNewsItemRepository extends IrobitRepository<AiNewsItemEntity, Long> {

    /** 이미 받은 링크(넣기 전에 거른다 — 링크는 고유) */
    @Query("select i.link from AiNewsItemEntity i where i.link in :links")
    List<String> findExistingLinks(@Param("links") Collection<String> links);

    /** 아직 쓰지 않은 최근 항목(받은 시각 최신부터) — 소재 고르기 */
    List<AiNewsItemEntity> findByUsedAtIsNullAndFetchedAtAfterAndSourceIdInOrderByFetchedAtDescIdDesc(Instant since, Collection<Long> sourceIds, Pageable page);

    /**
     * 외신 속보 후보 — 안 쓴 항목 중 {@code since} 뒤에 받고 발행된(발행 시각이 없으면 받은 시각만) 것, 발행(없으면 받은) 최신부터.
     * 피드에는 며칠 지난 기사가 섞여 있어 받은 시각만으로 자른 뒤 거르면 최근 기사가 빠진다 — 조회에서 함께 거른다.
     */
    @Query("select i from AiNewsItemEntity i where i.usedAt is null and i.sourceId in :sourceIds and i.fetchedAt > :since"
            + " and (i.publishedAt is null or i.publishedAt > :since) order by coalesce(i.publishedAt, i.fetchedAt) desc, i.id desc")
    List<AiNewsItemEntity> findFreshUnused(@Param("since") Instant since, @Param("sourceIds") Collection<Long> sourceIds, Pageable page);

    /** {@code since} 뒤에 글로 쓴(생성 줄이 있는 — 고르기에서 빠진 것 제외) 항목 수 — 외신 속보 시간당 상한 */
    long countByUsedAtAfterAndUsedDraftIdIsNotNullAndSourceIdIn(Instant since, Collection<Long> sourceIds);

    /** 아직 쓰지 않은 항목 수(관리자 화면) */
    long countByUsedAtIsNull();

    /** 보관 기간이 지난 항목 지우기 — 지운 수 */
    @Modifying
    @Query("delete from AiNewsItemEntity i where i.fetchedAt < :before")
    int deleteFetchedBefore(@Param("before") Instant before);
}
