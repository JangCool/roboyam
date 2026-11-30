package com.community.group.dto.request;

/**
 * {@code POST /api/admin/groups} — 운영자 직접 개설(V275). 칸은 회원 개설 신청과 같고 모임장({@code leaderId})이 더해진다. 동의 칸은 없다.
 * 빠진 칸·틀린 칸은 서비스가 모아 {@code 400 VALIDATION fields.<칸>} 으로 돌려준다.
 */
public record GroupAdminCreateRequest(String leaderId, String name, String description, String boardId, String joinType, String visibility, Integer capacity,
                                      Boolean offline, String imageFileId) {
}
