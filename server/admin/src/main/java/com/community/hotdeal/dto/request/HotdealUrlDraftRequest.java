package com.community.hotdeal.dto.request;

import java.util.List;

/**
 * 주소로 핫딜 쓰기 요청 본문(admin-web {@code useHotdealUrlDraftApi.types.ts}) — 검사 순서·칸 경로({@code fields."deal.*"}·{@code fields.checks}·{@code fields."urls[0]"})가 계약이라
 * Bean Validation 없이 서비스({@code HotdealUrlDraftAdminService})가 본다. ID 는 글자.
 */
public final class HotdealUrlDraftRequest {

    private HotdealUrlDraftRequest() {
    }

    /** 만들기 — 주소 1~10줄(앞뒤 공백을 떼고 겹친 줄은 한 번만) · 핫딜 게시판 */
    public record Create(List<String> urls, String boardId) {
    }

    /** 그림 — 우리 서버 OG 사본 주소 */
    public record Image(String url) {
    }

    /**
     * 딜 칸(admin-web {@code UrlDraftDeal}) — 회원 핫딜과 같은 칸 + 제목·말머리·소개. 빈 값은 null.
     *
     * @param endsAt 마감(UTC ISO, null = 마감 없음)
     */
    public record Deal(String title, Image image, String storeName, Long dealPrice, Long normalPrice, Long shippingFee, String endsAt, String stockState,
                       String priceBasisKind, Boolean dutyIncluded, String priceBasis, String couponNote, String prefixId, String body) {
    }

    /** 게시 전 확인 셋 — 셋 다 true 여야 받는다 */
    public record Checks(Boolean lowestPrice, Boolean finalPrice, Boolean endsAt) {

        public boolean allChecked() {
            return Boolean.TRUE.equals(lowestPrice) && Boolean.TRUE.equals(finalPrice) && Boolean.TRUE.equals(endsAt);
        }
    }

    public record Publish(Deal deal, Checks checks) {
    }

    /** 설정 — 글쓴이(운영자 회원 계정 회원 ID) · 하루 상한 1~200 */
    public record Settings(String authorMemberId, Integer dailyLimit) {
    }
}
