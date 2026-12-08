package com.community.stock.entity;

/**
 * 경제 일정 줄을 누가 관리하나({@code stock_events.source}, shared V312).
 *
 * <ul>
 *   <li>{@link #OPERATOR} — 운영자 입력·마이그레이션 씨앗(V311). 자동 채우기 배치가 절대 건드리지 않는다.</li>
 *   <li>{@link #AUTO} — 자동 채우기 배치({@code stock-event-sync})가 넣은 줄. 같은 {@code source_key} 로 다시 받으면 날짜·시각·제목을 고친다.
 *       운영자가 관리자 화면에서 고치면 {@link #OPERATOR} 로 바뀐다.</li>
 * </ul>
 */
public enum StockEventSource {
    OPERATOR, AUTO
}
