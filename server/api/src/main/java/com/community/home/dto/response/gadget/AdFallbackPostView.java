package com.community.home.dto.response.gadget;

/**
 * 광고 가젯 대신 보일 글 하나({@code fallback.kind = POST}) — ad-gadget-fallback-contract.
 *
 * @param id          글 ID
 * @param title       보일 제목 — 하이라이트면 운영자 노출 제목(없으면 글 제목), 금지어는 가려서(공지 게시판 글은 그대로)
 * @param imageUrl    대표 사진 — 하이라이트면 운영자 대표 이미지, 없으면 글 썸네일. 없으면 null
 * @param href        글 주소 {@code /posts/{id}}
 * @param source      {@code HIGHLIGHT} · {@code NOTICE}(화면이 출처 라벨을 붙인다)
 * @param boardName   글의 게시판 이름(소모임 글 등 없으면 null)
 * @param boardNameEn 게시판 영문 이름(없으면 null)
 */
public record AdFallbackPostView(String id, String title, String imageUrl, String href, String source, String boardName, String boardNameEn) {
}
