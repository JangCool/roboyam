package com.community.stock.dto.response;

import java.util.List;

/**
 * {@code GET /api/stock/vote/history} — 오늘의 투표 기록, 최근 차례. {@code items} 는 {@code unit=DAY} 면 {@link Day}, {@code WEEK}·{@code MONTH} 면 {@link Period}.
 *
 * @param nextBefore 더 오래된 기록이 있으면 다음 요청의 {@code before}(YYYY-MM-DD), 없으면 null
 */
public record StockVoteHistoryView<T>(List<T> items, String nextBefore) {

    /**
     * 하루 한 줄(판정 전 날도 — 오늘 투표 포함).
     *
     * @param date            투표한 날(한국 날짜)
     * @param upPct           오른다 비율(반올림 정수) — 아무도 투표하지 않았으면 null
     * @param actualChangePct 판정 날 실제 등락률(%) — 판정 전·무효면 null
     * @param outcome         {@code UP}·{@code DOWN}·{@code VOID}(등락 0 또는 비교 값 없음)·{@code PENDING}(판정 전)
     * @param myChoice        내 선택 — 비회원·투표 안 함이면 null
     * @param myHit           내 적중 — 비회원·투표 안 함·판정 전·무효면 null
     */
    public record Day(String date, String question, int upCount, int downCount, Integer upPct, Double actualChangePct, String outcome, String myChoice,
                      Boolean myHit) {
    }

    /**
     * 주(월요일 시작) 또는 달 한 줄 — 아무도 투표하지 않은 주·달은 빠진다.
     *
     * @param from            묶음 첫날(주 = 월요일, 달 = 1일)
     * @param to              묶음 끝날(주 = 일요일 — 주말에 연 투표도 그 주에 든다, 달 = 말일)
     * @param votedDays       한 사람 이상 투표한 날 수
     * @param judgedDays      그중 오름·내림으로 판정된 날 수(무효·판정 전 제외)
     * @param participants    그 기간에 한 번이라도 투표한 회원 수
     * @param majorityHitDays 다수 쪽이 판정과 같았던 날 수(같은 수로 갈린 날은 맞힘 아님)
     * @param upDays          오름으로 판정된 날 수
     * @param downDays        내림으로 판정된 날 수
     * @param myVotes         내가 투표한 날 수 — 비회원이면 null
     * @param myHits          내가 맞힌 날 수 — 비회원이면 null
     */
    public record Period(String from, String to, int votedDays, int judgedDays, long participants, int majorityHitDays, int upDays, int downDays,
                         Integer myVotes, Integer myHits) {
    }
}
