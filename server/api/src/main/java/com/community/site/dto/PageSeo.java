package com.community.site.dto;

import java.util.List;

/**
 * 홈·게시판 목록 주소의 첫 HTML 칸(sitemap-contract 「첫 HTML 의 홈·게시판」) — {@code PageSeoService} 가 만들고 {@code IndexHtmlRenderer#withPage} 가 넣는다.
 * 네이버 Yeti 처럼 자바스크립트를 잘 돌리지 않는 검색로봇이 빈 화면 대신 페이지 이름·설명·글 링크를 읽게 한다.
 *
 * @param title        탭 제목(og·twitter 제목도) — null 이면 사이트 제목을 그대로 둔다(홈)
 * @param description  설명(og·twitter 설명도) — null·빈 값이면 사이트 소개를 그대로 둔다
 * @param canonicalUrl 대표 주소(물음표 뒤 없이) — 공개 주소가 없으면 null
 * @param heading      화면 자리의 {@code <h1>}
 * @param intro        {@code <h1>} 아래 한 줄 — null·빈 값이면 넣지 않는다
 * @param links        글 링크 목록({@code <ul>}) — 사이트 안 주소
 * @param nav          게시판 링크 목록({@code <nav>}) — 홈에만, 없으면 빈 목록
 */
public record PageSeo(String title, String description, String canonicalUrl, String heading, String intro, List<Link> links, List<Link> nav) {

    /**
     * 링크 한 줄.
     *
     * @param text 보이는 글자(이스케이프 전)
     * @param href 사이트 안 주소({@code /posts/1} 꼴)
     */
    public record Link(String text, String href) {
    }
}
