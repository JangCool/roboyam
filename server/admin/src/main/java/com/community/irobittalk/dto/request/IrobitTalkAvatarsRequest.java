package com.community.irobittalk.dto.request;

import java.util.List;

/**
 * 질문 글 아바타 줄 저장 — {@code PUT /api/admin/irobit-talk/questions/{postId}/avatars {groups}}.
 *
 * @param groups 묶음(단계) 목록 — 아바타 카탈로그 ID. 묶음 1~4개 · 묶음마다 1~3개 · 모두 6개 이하. 빈 목록 {@code []} 이면 아바타 줄을 지운다
 */
public record IrobitTalkAvatarsRequest(List<List<String>> groups) {
}
