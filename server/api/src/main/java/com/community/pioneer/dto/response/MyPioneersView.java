package com.community.pioneer.dto.response;

import com.community.pioneer.dto.PioneerBoardRef;
import java.time.Instant;
import java.util.List;

/**
 * {@code GET /api/me/pioneers} — 내 칭호 「개척자」 카드.
 *
 * @param display          개척자 표시(PIONEER_ONLY · BOTH · TITLE_ONLY)
 * @param highlightLeft    이번 달(1일 KST 리필) 남은 강조 횟수
 */
public record MyPioneersView(String display, List<Item> items, int highlightLeft, int highlightPerMonth, int highlightDays) {

    /**
     * 진행 중인 줄 하나.
     *
     * @param status    PENDING(자리 안 확정 대기) · CONFIRMED · WAITING(자리 밖 대기 명단)
     * @param position  줄의 차례(= rank)
     * @param confirmAt 확정 시각(확정이면 그때, 아니면 예정 시각)
     * @param highlight 끝나지 않은 강조(없으면 null)
     */
    public record Item(String entryId, PioneerBoardRef board, int rank, String status, int position, Instant confirmAt, Highlight highlight) {
    }

    /** 강조 */
    public record Highlight(boolean active, String postId, Instant endsAt) {
    }
}
