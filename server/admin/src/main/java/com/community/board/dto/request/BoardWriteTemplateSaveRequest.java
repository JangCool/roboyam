package com.community.board.dto.request;

/**
 * 저장할 글 양식 하나({@code BoardSaveRequest.writeTemplates} 의 한 줄 — write-templates-contract). 목록 순서가 보이는 순서이고 맨 앞이 새 글 기본 양식이다.
 *
 * @param key     게시판 안 유일 열쇠(영숫자·{@code -}·{@code _} 1~40자, 새 양식도 화면이 만들어 보낸다) — 틀리면 400 {@code fields.writeTemplates[i].key}
 * @param name    이름 1~20자(대소문자 무시 유일) — {@code fields.writeTemplates[i].name}
 * @param content 본문 평문 1~2,000자(줄바꿈 {@code \r\n} 은 {@code \n} 으로 맞춘다) — {@code fields.writeTemplates[i].content}
 */
public record BoardWriteTemplateSaveRequest(String key, String name, String content) {
}
