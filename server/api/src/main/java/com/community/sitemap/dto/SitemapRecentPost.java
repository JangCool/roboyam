package com.community.sitemap.dto;

/**
 * 첫 HTML 의 「최근 글」 링크 한 줄 재료 — 사이트맵에 넣는 글({@code SitemapPostRepositoryQDSL})과 같은 판정의 글(sitemap-contract 「첫 HTML 의 홈·게시판」).
 *
 * @param boardId 금지어 가림을 게시판별로 하려고 함께 읽는다
 */
public record SitemapRecentPost(Long id, Long boardId, String title) {
}
