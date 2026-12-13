package com.community.history.dto;

import com.community.pioneer.dto.PioneerBoardRef;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;

/**
 * 역사관 기록 한 줄(pioneer-history-contract 「API」 {@code GET /api/history}).
 *
 * @param board        대표 게시판(지워졌으면 사본 이름 + gone) — 없으면 null
 * @param boards       게시판 열림 한 줄에 묶인 게시판들(계약 밖 덧붙임 — 그 밖 종류는 대표 게시판 하나 또는 빈 목록)
 * @param post         걸린 글(지워졌으면 남긴 제목 + deleted) — 없으면 null
 * @param hidden       관리자 응답에만(공개 응답은 칸 없음)
 * @param hiddenReason 관리자 응답에만
 */
public record HistoryItemView(String id, String kind, Instant occurredAt, PioneerBoardRef board, List<PioneerBoardRef> boards, String title, String titleEn,
                              List<HistoryMemberView> members, Post post, List<Correction> corrections,
                              @JsonInclude(JsonInclude.Include.NON_NULL) Boolean hidden, @JsonInclude(JsonInclude.Include.NON_NULL) String hiddenReason) {

    /** 걸린 글 */
    public record Post(String id, String title, boolean deleted) {
    }

    /** 정정(덧붙임) */
    public record Correction(String body, Instant createdAt) {
    }
}
