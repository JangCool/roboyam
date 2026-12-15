package com.community.stock.dto.response;

import java.time.Instant;
import java.util.List;

/**
 * {@code GET /api/stock/chat/stickers/rank?period=DAY|WEEK|MONTH} — 기간(한국 시각 오늘 자정 · 이번 주 월요일 · 이번 달 1일부터) 안 가리지 않은 스티커 메시지의 회원별 합계 순위.
 * 정렬 = 포인트 합 내림 → 개수 합 내림 → 그 합에 먼저 도달한 순(마지막으로 보낸 시각이 이른 쪽).
 *
 * @param period   DAY · WEEK · MONTH
 * @param basis    화면이 보일 합계 — {@code COUNT}(개수 합 — 기간 안 포인트가 모두 0) · {@code POINTS}(포인트 합)
 * @param members  1~10위
 * @param total    기간 안 참여 회원 수(「오늘의 응원 · N명」)
 * @param me       로그인 회원의 줄(기간 안 보낸 적 없거나 손님이면 null) — 10위 안이어도 준다
 * @param resetsAt 이 기간이 끝나는 시각(다음 기간 시작)
 */
public record StockChatStickerRankView(String period, String basis, List<Member> members, int total, Member me, Instant resetsAt) {

    /**
     * 순위 한 줄.
     *
     * @param rank           순번(1부터)
     * @param userId         회원 ID(문자열)
     * @param nickname       닉네임(프로필이 없으면 빈 글자)
     * @param avatarUrl      아바타 주소
     * @param avatarStillUrl 움직이는 아바타의 정지 그림(정지 아바타면 null)
     * @param count          개수 합(수량 합)
     * @param points         포인트 합(가격 × 수량 합 — 지금은 0)
     * @param favorite       대표 상품(그 회원이 기간 안 가장 많이 보낸 상품 — 같으면 최근에 보낸 것, 상품이 지워졌으면 null)
     * @param toFirst        1위가 되려면 더 보내야 할 양({@code basis} 단위 — 1위면 null)
     */
    public record Member(int rank, String userId, String nickname, String avatarUrl, String avatarStillUrl, long count, long points, Favorite favorite, Long toFirst) {
    }

    /** 대표 상품 — 지금 상품의 이름 · 그림 */
    public record Favorite(String id, String name, String imageUrl) {
    }
}
