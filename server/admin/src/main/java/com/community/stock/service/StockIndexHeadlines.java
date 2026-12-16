package com.community.stock.service;

import com.community.zconfiguration.time.ServiceTime;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;

/**
 * 연합뉴스 증권 피드(market.xml) 제목 → 주식 채팅 지수 카드 종류(순수 함수 — 사용자 2026-12-16 「이대로 개발해」). 실제 제목 예:
 * <pre>
 * [코스피] 126.73p(2.53%) 내린 4,883.31(개장)
 * [코스닥] 8.00p(1.08%) 내린 732.52(장종료)
 * 뉴욕증시, 긴축 우려에 하락…엔비디아 고점 대비 반토막(종합)
 * </pre>
 *
 * <ul>
 *   <li>{@link Kind#KOSPI_OPEN} · {@link Kind#KOSPI_CLOSE} · {@link Kind#KOSDAQ_OPEN} · {@link Kind#KOSDAQ_CLOSE} — 제목이 「[코스피]」·「[코스닥]」으로 시작하고
 *       「(개장)」·「(장종료)」로 끝난다.</li>
 *   <li>{@link Kind#NY_CLOSE} — 제목이 「뉴욕증시,」로 시작하고 「출발」·「개장」이 없으며 한국 시각 {@value #NY_FROM_HOUR}:00~{@value #NY_UNTIL_HOUR}:00 에 나온 기사
 *       (하룻밤 한 건 — 날짜마다 먼저 온 것은 부르는 쪽이 고른다).</li>
 *   <li>「[속보]」 제목은 고르지 않는다(속보는 뉴스 수집 · 속보 글 길로 간다).</li>
 * </ul>
 */
public final class StockIndexHeadlines {

    /** 뉴욕 마감 기사를 받는 한국 시각(시작 포함) */
    static final int NY_FROM_HOUR = 5;
    /** 뉴욕 마감 기사를 받는 한국 시각(끝 제외) */
    static final int NY_UNTIL_HOUR = 10;

    static final String TONE_UP = "RED";
    static final String TONE_DOWN = "BLUE";
    static final String TONE_FLAT = "GRAY";

    private StockIndexHeadlines() {
    }

    /** 지수 카드 종류 — 이름이 {@code quote_ref} · {@code stock_chat_index_posts.event_key} 값이다 */
    public enum Kind {
        KOSPI_OPEN, KOSPI_CLOSE, KOSDAQ_OPEN, KOSDAQ_CLOSE, NY_CLOSE
    }

    /**
     * 제목 분류 — 지수 카드가 아니면 null.
     *
     * @param publishedAt 기사 발행 시각(뉴욕 마감의 시각 창을 본다 — 없으면 뉴욕 마감은 null)
     */
    public static Kind classify(String title, Instant publishedAt) {
        String t = title == null ? "" : title.strip();
        if (t.isEmpty() || t.startsWith("[속보]") || t.startsWith("<속보>") || t.startsWith("【속보】")) {
            return null;
        }
        boolean open = t.endsWith("(개장)");
        boolean close = t.endsWith("(장종료)");
        if (t.startsWith("[코스피]")) {
            return open ? Kind.KOSPI_OPEN : close ? Kind.KOSPI_CLOSE : null;
        }
        if (t.startsWith("[코스닥]")) {
            return open ? Kind.KOSDAQ_OPEN : close ? Kind.KOSDAQ_CLOSE : null;
        }
        if (t.startsWith("뉴욕증시,") && !t.contains("출발") && !t.contains("개장") && publishedAt != null) {
            LocalTime at = publishedAt.atZone(ServiceTime.ZONE).toLocalTime();
            return !at.isBefore(LocalTime.of(NY_FROM_HOUR, 0)) && at.isBefore(LocalTime.of(NY_UNTIL_HOUR, 0)) ? Kind.NY_CLOSE : null;
        }
        return null;
    }

    /** 카드 날짜 — 발행 시각의 한국 날짜 */
    public static LocalDate tradeDate(Instant publishedAt) {
        return ZonedDateTime.ofInstant(publishedAt, ServiceTime.ZONE).toLocalDate();
    }

    /**
     * 카드 색 — 기존 인용 카드(시세 MARKET)와 같은 값: 제목에 「오른」·「상승」·「강세」면 RED(오름), 「내린」·「하락」·「약세」면 BLUE(내림), 그 밖은 GRAY.
     * 둘 다 있으면 먼저 나온 쪽.
     */
    public static String tone(String title) {
        String t = title == null ? "" : title;
        int up = first(t, "오른", "상승", "강세");
        int down = first(t, "내린", "하락", "약세");
        if (up < 0 && down < 0) {
            return TONE_FLAT;
        }
        if (down < 0) {
            return TONE_UP;
        }
        if (up < 0) {
            return TONE_DOWN;
        }
        return up < down ? TONE_UP : TONE_DOWN;
    }

    private static int first(String text, String... words) {
        int best = -1;
        for (String w : words) {
            int i = text.indexOf(w);
            if (i >= 0 && (best < 0 || i < best)) {
                best = i;
            }
        }
        return best;
    }
}
