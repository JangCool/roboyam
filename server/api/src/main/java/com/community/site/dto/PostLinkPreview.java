package com.community.site.dto;

/**
 * 글 주소({@code /posts/{id}})를 공유했을 때 링크 미리보기에 쓸 글의 칸 — {@code PostLinkPreviewService} 가 만들고 {@code IndexHtmlRenderer#withPost} 가 머리에 넣는다.
 *
 * @param title       글 제목
 * @param description 본문 앞부분의 보이는 글자(줄여서 — 비어 있으면 사이트 소개를 그대로 둔다)
 * @param imageUrl    핫딜 글이면 딜 상품 그림, 아니면 목록 썸네일 주소(공개 주소가 있으면 절대 주소 — 없으면 null, 사이트 미리보기 그림을 그대로 둔다)
 * @param canonicalUrl 글의 대표 주소 {@code {공개 주소}/posts/{id}}(물음표 뒤 없이 — docs/features/sitemap-contract.md). 공개 주소가 없으면 null
 * @param body        본문의 보이는 글자(줄바꿈 유지, 금지어 가림, 길면 잘라서) — 첫 HTML 의 화면 자리에 싣는다(사이트맵 2단계). null·빈 값이면 제목만 싣는다
 */
public record PostLinkPreview(String title, String description, String imageUrl, String canonicalUrl, String body) {

    /** 본문 없이 — 머리 칸만 쓸 때 */
    public PostLinkPreview(String title, String description, String imageUrl, String canonicalUrl) {
        this(title, description, imageUrl, canonicalUrl, null);
    }
}
