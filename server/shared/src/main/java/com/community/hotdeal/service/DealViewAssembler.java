package com.community.hotdeal.service;

import com.community.hotdeal.dto.DealSettings;
import com.community.hotdeal.dto.response.DealBusinessView;
import com.community.hotdeal.dto.response.DealEndRequestsView;
import com.community.hotdeal.dto.response.DealImageView;
import com.community.hotdeal.dto.response.DealRevisionView;
import com.community.hotdeal.dto.response.PostDealView;
import com.community.hotdeal.entity.DealView;
import com.community.hotdeal.entity.DealViews;
import com.community.hotdeal.entity.PostDealEntity;
import com.community.hotdeal.repository.master.DealQueries;
import com.community.hotdeal.service.SiteAffiliateLinker.SiteStore;
import com.community.operator.service.OperatorMemberAccountService;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 딜 보기({@link PostDealView}) 한 장을 만드는 공용 계산 — 공개 글 상세·목록 줄(api {@code DealReader})과 관리자 핫딜 목록·상세(admin 3단계)가 <b>같은 판정</b>을 쓴다.
 * 상태·할인율·기간 종료·되돌리기 기한·자동 종료 예정·HOT·제휴 표시 종류는 넘겨받은 지금 설정·규칙으로 계산한다. 집계(종료 요청 수·같은 딜 수·추천 수)는 부르는 쪽이 한 번에 세어 넘긴다.
 */
@Component
public class DealViewAssembler {

    public static final String BUY_PATH = "/api/deals/%d/go";
    public static final String KIND_MEMBER = "MEMBER";
    public static final String KIND_SITE = "SITE";

    private final DealRuleBook rules;
    private final OperatorMemberAccountService operatorAccounts;

    public DealViewAssembler(DealRuleBook rules, OperatorMemberAccountService operatorAccounts) {
        this.operatorAccounts = operatorAccounts;
        this.rules = rules;
    }

    /**
     * @param counts    종료 요청 집계(요청이 없으면 null)
     * @param mine      보는 회원이 보낸 사유(공개 쪽만 — 관리자는 null)
     * @param sameCount 공개·진행 중인 같은 딜 수(이 글 제외)
     * @param originUrl OG 사본의 원본 주소 — <b>관리자 응답만</b>(공개 응답은 늘 null)
     * @param operatorAuthor 작성자가 힘이 살아 있는 운영자 회원 계정인가 — 여러 글이면 {@link #operatorAuthors} 로 한 번에 모아 넘긴다
     */
    public PostDealView view(PostDealEntity d, int likeCount, DealQueries.EndCounts counts, String mine, int sameCount, DealSettings s, Instant now,
                             String originUrl, boolean operatorAuthor) {
        DealView view = d.view(s.autoExpireDays(), now);
        Instant autoEndAt = !d.isBusiness() && view == DealView.FLAGGED && s.endGraceHours() > 0 && d.getFlaggedAt() != null ? d.getFlaggedAt().plus(Duration.ofHours(s.endGraceHours()))
                : null;
        DealEndRequestsView requests = counts == null ? new DealEndRequestsView(0, 0, 0, 0, mine)
                : new DealEndRequestsView(counts.total(), counts.soldOut(), counts.priceChanged(), counts.linkDead(), mine);
        String affiliateKind = null;
        String programName = null;
        if (s.siteMode()) {
            Optional<SiteStore> store = rules.siteStore(d.getProductHost(), d.getFinalHost());
            if (store.isPresent()) {
                affiliateKind = KIND_SITE;
                programName = store.get().programName();
            }
        } else if (d.isAffiliate()) {
            affiliateKind = KIND_MEMBER;
        }
        // 가젯에서 「수수료」까지 보일지 — 회원 글은 그 회원의 승인 상태를 모르니 늘 참, 운영자 회원 계정 글만 링크 규칙의 「수수료 받는 중」을 본다(읽을 때 계산)
        boolean affiliateCommission = KIND_MEMBER.equals(affiliateKind) && (!operatorAuthor || rules.commissionActive(d.getProductHost(), d.getFinalHost()));
        DealImageView image = d.getImageSource() == null ? null
                : new DealImageView(d.getImageUrl(), d.getImageSource(), d.getImageId() == null ? null : Long.toString(d.getImageId()),
                        PostDealEntity.IMAGE_OG.equals(d.getImageSource()) ? originUrl : null);
        return new PostDealView(d.getSource(), d.getStoreName(), d.getProductUrl(), d.getProductHost(), d.getFinalHost(), d.getNormalPrice(), d.getDealPrice(),
                DealViews.discountRate(d.getNormalPrice(), d.getDealPrice()), d.getShippingFee(), d.getCouponNote(), d.getPriceBasisKind(), d.isDutyIncluded(),
                d.getPriceBasis(), d.getEndsAt(), DealViews.autoExpireAt(d.getEndsAt(), d.getCreatedAt(), s.autoExpireDays()), d.getStockState(), d.isAffiliate(),
                image, d.getStatus(), view.name(), d.getEndedBy(), d.getEndedAt(), d.reopenUntil(now), requests, d.getFlaggedAt(),
                autoEndAt, d.getKeepCount(), s.keepMaxCount(), new DealRevisionView(d.getPriceEditCount(), d.isLinkChanged(), d.getLastEditedAt()),
                !d.isBusiness() && likeCount >= s.hotLikeThreshold(), sameCount, String.format(BUY_PATH, d.getPostId()), affiliateKind, programName,
                d.isBusiness() ? new DealBusinessView(d.getBusinessName()) : null, affiliateCommission, buyTarget(d, view, s));
    }

    /**
     * 구매하기가 여는 주소 — 화면의 직접 연결({@code targetUrl})과 서버 경유 {@code /go} 가 같은 판정을 쓴다. 지금 링크 규칙상 차단 호스트(최종 호스트 포함)면 null.
     * 끝난 딜(종료·기간 종료)은 저장된 상품 링크 그대로, 진행 중은 {@code affiliateMode}: MEMBER 저장 링크 그대로 · SITE 개인 제휴(추적) 파라미터를 떼고 켠 사이트 제휴 몰이면
     * 그 몰의 변환(아니면 뗀 주소). 저장된 상품 링크는 바꾸지 않는다.
     */
    public String buyTarget(PostDealEntity d, DealView view, DealSettings s) {
        if (rules.judge(DealFieldRules.hostsOf(d)).blocked()) {
            return null;
        }
        if (!view.live() || !s.siteMode()) {
            return d.getProductUrl();
        }
        String stripped = DealUrlKey.stripTracking(d.getProductUrl());
        return rules.siteStore(d.getProductHost(), d.getFinalHost()).map(store -> SiteAffiliateLinker.transform(store, stripped)).orElse(stripped);
    }

    /**
     * 이 딜들 가운데 작성자가 힘이 살아 있는 운영자 회원 계정인 작성자 ID(한 질의) — {@code affiliateCommission} 판정용. 개인 제휴 표시(MEMBER)가 될 글의 작성자만 묻고,
     * 그런 글이 없으면(사이트 제휴 방식 포함) 질의하지 않는다.
     */
    public Set<Long> operatorAuthors(Collection<PostDealEntity> deals, DealSettings s) {
        if (s.siteMode()) {
            return Set.of();
        }
        Set<Long> authorIds = new HashSet<>();
        for (PostDealEntity d : deals) {
            if (d.isAffiliate() && d.getAuthorId() != null) {
                authorIds.add(d.getAuthorId());
            }
        }
        return authorIds.isEmpty() ? Set.of() : operatorAccounts.activeOperatorUserIds(authorIds);
    }

    /** {@link #operatorAuthors} 결과로 이 딜의 작성자가 운영자 회원 계정인가(작성자 없음 = 아님) */
    public static boolean byOperator(Set<Long> operatorAuthors, PostDealEntity d) {
        return d.getAuthorId() != null && operatorAuthors.contains(d.getAuthorId());
    }
}
