package com.community.post.dto.response;

/**
 * 글이 가리키는 말머리(user-web {@code PostPrefixRef}).
 *
 * @param counsel   AI 연애상담소 말머리(V274 — ai-love-counsel-contract) — 글 보기가 AI 상담 칸을 그린다
 * @param commonKey 공통 말머리 키(QUESTION · REVIEW · CHAT · NOTICE · TRIAL · IROBIT_TALK), 고유 말머리는 null — IROBIT 한 줄 토크 글(irobit-talk-contract)을 화면이 알아본다
 */
public record PostPrefixRefView(String id, String name, boolean staffOnly, String color, boolean counsel, String commonKey) {
}
