package com.community.linkpreview.dto.response;

/**
 * {@code GET /api/link-preview} 응답(editor-quick-insert-contract 「API」) — 편집기 링크 카드의 칸. 못 읽은 칸은 null, 페이지를 못 받았으면 {@code url} 말고 모두 null
 * (화면은 {@code title} 이 없으면 링크 글자로 둔다). 글자 한도·모양은 저장 정화(링크 카드 표식)와 같다 — 그대로 저장해도 바뀌지 않는다.
 *
 * @param url         요청한 주소(앞뒤 공백을 뗀 것 — 리디렉션 뒤 주소가 아니다)
 * @param title       {@code og:title}, 없으면 {@code <title>} — 200자
 * @param description {@code og:description}, 없으면 {@code twitter:description}·{@code meta name=description} — 300자
 * @param imageUrl    {@code og:image}(상대 주소는 절대 주소로) — https 만, 2000자
 * @param siteName    {@code og:site_name} — 100자(없으면 null, 화면이 주소의 호스트를 쓴다)
 */
public record LinkPreviewView(String url, String title, String description, String imageUrl, String siteName) {

    /** 못 받았다 — 주소만 */
    public static LinkPreviewView empty(String url) {
        return new LinkPreviewView(url, null, null, null, null);
    }
}
