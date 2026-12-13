package com.community.pioneer.dto.response;

import com.community.pioneer.dto.PioneerBoardRef;
import java.util.List;

/**
 * {@code GET /api/pioneers/recruiting} — 홈 가젯 「개척자 모집 중」. 빈 자리가 있는 개척자 대상 게시판(게시판 차례).
 *
 * @param total 빈 자리가 있는 게시판 전체 수({@code limit} 과 상관없이)
 */
public record PioneerRecruitingView(List<Item> items, int total) {

    /** 게시판 하나 — 빈 자리 수 · 자리 주인 수 */
    public record Item(PioneerBoardRef board, int openSlots, int holders) {
    }
}
