package com.community.pioneer.dto.response;

import com.community.pioneer.dto.PioneerMemberView;
import java.time.Instant;

/**
 * 게시판 개척자 띠의 자리 주인 하나(pioneer-history-contract 「API」).
 *
 * @param status      CONFIRMED · PENDING(확정 대기) · DEAD(전설)
 * @param confirmedAt 확정 시각(대기면 null)
 */
public record PioneerHolderView(int rank, boolean first, String status, Instant confirmedAt, PioneerMemberView member) {
}
