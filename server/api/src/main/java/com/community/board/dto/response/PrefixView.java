package com.community.board.dto.response;

import java.util.List;

/**
 * 말머리 하나(user-web {@code PrefixView}).
 *
 * @param staffOnly 이 게시판의 매니저·스텝만 고를 수 있다(공지)
 * @param common    공통 말머리(질문·후기·잡담·공지)
 * @param color     표시색 프리셋 이름, null = 자동
 * @param adultOnly 성인 전용 — 고르면 글이 19금이 된다(글쓰기 화면은 19금 체크를 켜고 잠근다)
 * @param templateKey 기본 글 양식 key(V297 — 게시판 {@code writeTemplates} 의 key, write-templates-contract), 없으면 null
 * @param counsel   AI 연애상담소 말머리(V274 — ai-love-counsel-contract) — 목록에 「이번 주 상담 순위」, 글쓰기에 개인정보 경고, 글 보기에 AI 상담 칸
 * @param keywords  찾는 말(V344 — prefix-auto-contract, 적은 차례) — 게시판 {@code prefixAuto} 가 켜져 있으면 글쓰기 화면이 제목·본문에서 찾아 말머리를 골라 둔다. 없으면 빈 목록
 */
public record PrefixView(String id, String name, boolean staffOnly, boolean common, String color, boolean adultOnly, boolean counsel, String templateKey,
                         List<String> keywords) {
}
