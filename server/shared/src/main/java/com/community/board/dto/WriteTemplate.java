package com.community.board.dto;

import java.util.List;

/**
 * 게시판 글 양식 하나(V297 {@code boards.write_templates} 의 한 칸 — docs/features/write-templates-contract.md). JSON 칸 이름이 저장 형식이고 API 응답 모양이다.
 * 목록 순서가 보이는 순서이고 맨 앞 양식이 새 글 본문의 처음 값이다.
 *
 * @param key     게시판 안에서 유일한 열쇠(영숫자·{@code -}·{@code _} 1~40자) — 말머리 {@code templateKey} 가 가리킨다. 새 양식은 화면이 만들어 보낸다
 * @param name    고르기 목록에 보일 이름(1~20자, 게시판 안에서 대소문자 무시 유일)
 * @param content 본문에 채울 평문(1~2,000자, 줄바꿈 {@code \n})
 */
public record WriteTemplate(String key, String name, String content) {

    /** 예전 글 양식 한 칸({@code write_template}, V153)을 옮길 때의 열쇠·이름 — V297 마이그레이션과 같다 */
    public static final String LEGACY_KEY = "default";
    public static final String LEGACY_NAME = "기본";

    /** 예전 글 양식 한 칸 → 양식 목록(비었으면 빈 목록) */
    public static List<WriteTemplate> fromLegacy(String content) {
        return content == null || content.isBlank() ? List.of() : List.of(new WriteTemplate(LEGACY_KEY, LEGACY_NAME, content));
    }
}
