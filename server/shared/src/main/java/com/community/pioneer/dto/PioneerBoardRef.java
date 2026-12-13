package com.community.pioneer.dto;

/**
 * 개척자·역사관 응답의 게시판 표시.
 *
 * @param icon 목록 이모지({@code boards.list_emoji} — 없으면 null)
 * @param gone 게시판이 지워졌다(이름은 사본)
 */
public record PioneerBoardRef(String slug, String name, String nameEn, String icon, String color, boolean gone) {
}
