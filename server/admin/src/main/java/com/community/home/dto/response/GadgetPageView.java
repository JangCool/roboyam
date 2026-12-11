package com.community.home.dto.response;

import java.time.Instant;
import java.util.List;

/**
 * 가젯 페이지 한 개 — admin-web {@code GadgetPage}.
 *
 * @param folderId     기준 폴더 ID — 없으면 null
 * @param folderName   기준 폴더 이름 — 폴더가 없거나 지워졌으면 null
 * @param folderBoards 기준 폴더의 게시판(하위 폴더까지, 메뉴 차례 — 꺼진 것 포함)
 * @param menuLinks    이 페이지를 「누르면 가는 곳」으로 쓰는 메뉴 노드 수
 * @param updatedBy    마지막으로 고친 운영자 이름 — 못 찾으면 null
 * @param mobileLook   PC 에서도 모바일 모양
 * @param systemPage   시스템 페이지 값 {@code TIPS}(공개 주소 {@code /tips} — 지울 수 없고 영문 주소를 바꿀 수 없다) · 운영자가 만든 페이지는 null
 */
public record GadgetPageView(String id, String key, String name, String nameEn, String description, String folderId, String folderName,
                             List<Board> folderBoards, boolean writeButton, boolean mobileLook, long menuLinks, Instant updatedAt, String updatedBy, String systemPage) {

    /**
     * @param layout     게시판 목록 모양 {@code LIST}·{@code CARD}·{@code GALLERY}
     * @param viewToggle 목록·갤러리 보기 전환 — 처음 배치의 갤러리 고르기
     * @param active     켜진 게시판인가(꺼진 게시판은 처음 배치·공개 데이터에서 빠진다)
     */
    public record Board(String slug, String name, String nameEn, String layout, boolean viewToggle, boolean active) {
    }
}
