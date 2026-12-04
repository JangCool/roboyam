package com.community.hotdeal.service;

import com.community.hotdeal.dto.DealValues;
import com.community.hotdeal.entity.PostDealEntity;
import com.community.hotdeal.entity.PostDealRevisionEntity;
import com.community.hotdeal.repository.master.PostDealRepository;
import com.community.hotdeal.repository.master.PostDealRevisionRepository;
import com.community.notification.dto.NotificationContext;
import com.community.notification.entity.AdminNotificationEvent;
import com.community.notification.service.NotificationPublisher;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * 검사를 마친 딜 칸을 지금 딜에 저장한다 — 회원 글 고치기(api {@code DealWriter#apply})와 운영자 「주소로 핫딜 쓰기」로 게시한 글 고치기(admin)가 <b>같은 저장</b>을 쓴다.
 * 바뀐 칸이 있으면 수정 이력({@code post_deal_revisions} — {@code [{field, before, after}]}) → {@link PostDealEntity#edit} → 재고를 품절로 저장해 종료됐으면 요청자 보상 →
 * 판매처가 바뀌었으면 관리자 알림({@code HOTDEAL_LINK_HOST_CHANGED}). 바뀐 칸이 없어도 끝으로 고른 이미지를 글에 붙인다. 부르는 쪽이 딜 줄을 잠그고 종료 여부를 본다.
 */
@Component
public class DealEditApplier {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final PostDealRepository deals;
    private final PostDealRevisionRepository revisions;
    private final DealFieldRules fieldRules;
    private final DealEndService ends;
    private final NotificationPublisher publisher;
    private final SnowflakeIdGenerator ids;

    public DealEditApplier(PostDealRepository deals, PostDealRevisionRepository revisions, DealFieldRules fieldRules, DealEndService ends,
                           NotificationPublisher publisher, SnowflakeIdGenerator ids) {
        this.deals = deals;
        this.revisions = revisions;
        this.fieldRules = fieldRules;
        this.ends = ends;
        this.publisher = publisher;
        this.ids = ids;
    }

    /**
     * @param actorKind 이력의 고친 쪽 — {@link PostDealRevisionEntity#BY_AUTHOR}(운영자가 게시한 글을 고칠 때도 글쓴이 자리 — 누가 고쳤는지는 감사 로그)
     * @param actorId   이력의 고친 회원 ID
     * @return 바뀐 칸이 있었는가
     */
    public boolean apply(PostDealEntity current, DealValues values, PostDealEntity.Link link, String actorKind, Long actorId, Instant now) {
        long postId = current.getPostId();
        List<Map<String, String>> changes = diff(current, values);
        if (!changes.isEmpty()) {
            boolean priceEdit = !Objects.equals(current.getDealPrice(), values.dealPrice()) || !Objects.equals(current.getNormalPrice(), values.normalPrice());
            boolean hostChanged = !Objects.equals(storeHost(current.getProductHost(), current.getFinalHost()), storeHost(link.productHost(), link.finalHost()));
            revisions.persist(PostDealRevisionEntity.create(ids.nextId(), postId, actorKind, actorId, json(changes), hostChanged, priceEdit, now));
            current.edit(values, link, priceEdit, hostChanged, now);
            deals.flush();
            if (current.isEnded()) {
                ends.rewardRequesters(current); // 재고를 품절로 저장 = 작성자 종료(규칙 6) — 의심이었으면 의심 구간 요청자 보상(규칙 5)
            }
            if (hostChanged) {
                publisher.publish(AdminNotificationEvent.HOTDEAL_LINK_HOST_CHANGED,
                        NotificationContext.empty().dedupe(Long.toString(postId)).link("postId", Long.toString(postId)));
            }
        }
        fieldRules.attachImage(postId, values, now);
        return !changes.isEmpty();
    }

    /** 판매처 = 최종 호스트, 없으면 호스트 */
    public static String storeHost(String productHost, String finalHost) {
        return finalHost != null ? finalHost : productHost;
    }

    /** 바뀐 딜 칸 [{field, before, after}](값은 글자, 이미지는 주소) */
    public static List<Map<String, String>> diff(PostDealEntity d, DealValues v) {
        List<Map<String, String>> out = new ArrayList<>();
        add(out, "storeName", d.getStoreName(), v.storeName());
        add(out, "productUrl", d.getProductUrl(), v.productUrl());
        add(out, "normalPrice", d.getNormalPrice(), v.normalPrice());
        add(out, "dealPrice", d.getDealPrice(), v.dealPrice());
        add(out, "shippingFee", d.getShippingFee(), v.shippingFee());
        add(out, "couponNote", d.getCouponNote(), v.couponNote());
        add(out, "priceBasisKind", d.getPriceBasisKind(), v.priceBasisKind());
        add(out, "dutyIncluded", d.isDutyIncluded(), v.dutyIncluded());
        add(out, "priceBasis", d.getPriceBasis(), v.priceBasis());
        add(out, "endsAt", d.getEndsAt(), v.endsAt());
        add(out, "stockState", d.getStockState(), v.stockState());
        add(out, "affiliate", d.isAffiliate(), v.affiliate());
        add(out, "image", d.getImageUrl(), v.imageUrl());
        return out;
    }

    private static void add(List<Map<String, String>> out, String field, Object before, Object after) {
        if (!Objects.equals(before, after)) {
            Map<String, String> change = new LinkedHashMap<>();
            change.put("field", field);
            change.put("before", before == null ? null : before.toString());
            change.put("after", after == null ? null : after.toString());
            out.add(change);
        }
    }

    private static String json(List<Map<String, String>> changes) {
        try {
            return MAPPER.writeValueAsString(changes);
        } catch (JacksonException e) {
            throw new IllegalStateException("이력 JSON", e);
        }
    }
}
