package com.community.hotdeal.dto.request;

import java.util.List;

/**
 * 주소로 핫딜 쓰기 요청 본문(admin-web {@code useHotdealUrlDraftApi.types.ts}) — 검사 순서·칸 경로({@code fields."deal.*"}·{@code fields.checks}·{@code fields."urls[0]"})가 계약이라
 * Bean Validation 없이 서비스({@code HotdealUrlDraftAdminService})가 본다. ID 는 글자.
 */
public final class HotdealUrlDraftRequest {

    private HotdealUrlDraftRequest() {
    }

    /**
     * 만들기 — 주소 줄({@code urls})과 쿠팡 파트너스 HTML 코드 줄({@code snippets}) 합쳐 1~10건(앞뒤 공백을 떼고 같은 주소는 한 번만 — 둘 사이에서도) · 핫딜 게시판.
     * 둘 다 null·빈 목록이어도 된다(합이 0건이면 {@code fields.urls}).
     *
     * @param ai 참이면 AI 소개까지 만든다(보조 단추 [AI 초안 만들기]). null·거짓이면 AI 를 부르지 않고 소개를 비운다(기본 단추 [초안 만들기]) — 줄마다 저장해 다시 시도도 따른다
     */
    public record Create(List<String> urls, List<Snippet> snippets, String boardId, Boolean ai) {

        public boolean useAi() {
            return Boolean.TRUE.equals(ai);
        }
    }

    /**
     * 쿠팡 파트너스 「이미지+텍스트 HTML 코드」 한 줄을 화면이 푼 값(hotdeal-url-draft-contract 「쿠팡 파트너스 HTML 코드 붙여넣기」) — 서버는 이 주소의 페이지를 읽지 않고
     * 리디렉션 체인 판정만 한다.
     *
     * @param url      {@code <a href>} — http(s)
     * @param title    {@code <img alt>} 상품 이름(null 가능 — 앞뒤 공백을 떼고 글 제목 최대 길이로 자른다)
     * @param imageUrl    {@code <img src>} — https 만(null 가능, 우리 서버 OG 사본으로 복사한다)
     * @param dealPrice   딜가(정수 원, null 가능 — 「페이지 소스로 만들기」가 소스에서 읽은 값). 음수면 {@code fields."snippets[i].dealPrice"}, 핫딜 설정 가격 상한을 넘으면 그 칸만 버린다
     * @param normalPrice 정상가(정수 원, null 가능) — 딜가와 같은 규칙({@code fields."snippets[i].normalPrice"})
     * @param stockState  재고({@code UNKNOWN·IN_STOCK·LOW·SOLD_OUT}, null 가능 — 그 밖의 값은 무시)
     */
    public record Snippet(String url, String title, String imageUrl, Long dealPrice, Long normalPrice, String stockState) {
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

    /** 게시한 글 고치기({@code PUT /{id}/post}) — 딜 칸 + 새 링크(없으면 지금 글의 링크 그대로, http(s) ≤ {@code DealHosts.URL_MAX}자). 제목·소개·말머리는 쓰지 않는다 */
    public record PostEdit(Deal deal, String url) {
    }

    /** 링크 바꾸기({@code PUT /{id}/link}) — 새 상품·제휴 링크(http(s) ≤ {@code DealHosts.URL_MAX}자) */
    public record Link(String url) {
    }

    /** 설정 — 글쓴이(운영자 회원 계정 회원 ID) · 하루 상한 1~200 */
    public record Settings(String authorMemberId, Integer dailyLimit) {
    }

    /** 일괄 조치({@code POST /bulk}) — {@code action} 지금은 DELETE 만, {@code ids} 1~50개(앞뒤 공백을 떼고 같은 ID 는 한 번만) */
    public record Bulk(String action, List<String> ids) {
    }
}
