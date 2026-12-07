package com.community.stock.service;

import com.community.holiday.service.BusinessDayCalendar;
import com.community.zconfiguration.time.ServiceTime;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * 장 시간 규칙(값 계산만 — 상태 없음). 국내 정규장 09:00~15:30(한국 시각, 업무일 = {@link BusinessDayCalendar} — 토·일·사이트 쉬는 날 제외),
 * 미국 정규장 09:30~16:00(뉴욕 시각, 평일 — 미국 공휴일은 보지 않는다), 코스피200 야간 추정 시간대 18:00~다음 날 06:00(한국 시각).
 */
public final class StockSessions {

    public static final ZoneId KST = ServiceTime.ZONE;
    public static final ZoneId NEW_YORK = ZoneId.of("America/New_York");
    public static final LocalTime KR_OPEN = LocalTime.of(9, 0);
    public static final LocalTime KR_CLOSE = LocalTime.of(15, 30);
    public static final LocalTime US_OPEN = LocalTime.of(9, 30);
    public static final LocalTime US_CLOSE = LocalTime.of(16, 0);
    public static final LocalTime NIGHT_FROM = LocalTime.of(18, 0);
    public static final LocalTime NIGHT_TO = LocalTime.of(6, 0);
    /** 코인 하루의 시작(등락 기준) — 한국 09:00 = UTC 00:00. 거래소 일봉 경계와 같고, 국내 코인 거래소들이 쓰는 「전일 대비」 기준 시각과도 같다 */
    public static final LocalTime COIN_DAY_START = LocalTime.of(9, 0);
    /** 실시간 수집기가 마감 스냅샷을 찍는 시간(마감 직후 이만큼) — 그 뒤에 처음 도는 값은 마감 값이 아니라 찍지 않는다(하루 배치가 5분 캔들로 메운다) */
    public static final java.time.Duration SNAPSHOT_WINDOW = java.time.Duration.ofMinutes(10);

    private StockSessions() {
    }

    public static LocalDate kstDate(Instant at) {
        return at.atZone(KST).toLocalDate();
    }

    public static LocalDate newYorkDate(Instant at) {
        return at.atZone(NEW_YORK).toLocalDate();
    }

    /** 국내 정규장이 열려 있나 */
    public static boolean krOpen(Instant at, BusinessDayCalendar calendar) {
        ZonedDateTime z = at.atZone(KST);
        LocalTime t = z.toLocalTime();
        return calendar.businessDay(z.toLocalDate()) && !t.isBefore(KR_OPEN) && t.isBefore(KR_CLOSE);
    }

    /** 미국 정규장이 열려 있나(평일만 — 미국 공휴일은 모른다) */
    public static boolean usOpen(Instant at) {
        ZonedDateTime z = at.atZone(NEW_YORK);
        LocalTime t = z.toLocalTime();
        return weekday(z.toLocalDate()) && !t.isBefore(US_OPEN) && t.isBefore(US_CLOSE);
    }

    /** 국내 마감 스냅샷을 찍을 때인가(업무일 15:30 ~ 15:30 + {@link #SNAPSHOT_WINDOW}, 한국 시각) */
    public static boolean krSnapshotTime(Instant at, BusinessDayCalendar calendar) {
        ZonedDateTime z = at.atZone(KST);
        LocalTime t = z.toLocalTime();
        return calendar.businessDay(z.toLocalDate()) && !t.isBefore(KR_CLOSE) && t.isBefore(KR_CLOSE.plus(SNAPSHOT_WINDOW));
    }

    /** 미국 마감 스냅샷을 찍을 때인가(평일 16:00 ~ 16:00 + {@link #SNAPSHOT_WINDOW}, 뉴욕 시각) */
    public static boolean usSnapshotTime(Instant at) {
        ZonedDateTime z = at.atZone(NEW_YORK);
        LocalTime t = z.toLocalTime();
        return weekday(z.toLocalDate()) && !t.isBefore(US_CLOSE) && t.isBefore(US_CLOSE.plus(SNAPSHOT_WINDOW));
    }

    /** 코인 등락 기준 스냅샷을 찍을 때인가(매일 09:00 ~ 09:00 + {@link #SNAPSHOT_WINDOW}, 한국 시각 = UTC 00:00 — 일봉이 열리는 순간) */
    public static boolean coinSnapshotTime(Instant at) {
        LocalTime t = at.atZone(KST).toLocalTime();
        return !t.isBefore(COIN_DAY_START) && t.isBefore(COIN_DAY_START.plus(SNAPSHOT_WINDOW));
    }

    /** 그 날 스냅샷 순간 — 국내 업무일 15:30 한국 · 미국 평일 16:00 뉴욕 · 코인({@code COIN}) 매일 09:00 한국. 찍지 않는 날이면 null */
    public static Instant closeAt(String market, LocalDate day, BusinessDayCalendar calendar) {
        if ("COIN".equals(market)) {
            return day.atTime(COIN_DAY_START).atZone(KST).toInstant();
        }
        if ("US".equals(market)) {
            return weekday(day) ? day.atTime(US_CLOSE).atZone(NEW_YORK).toInstant() : null;
        }
        return calendar.businessDay(day) ? day.atTime(KR_CLOSE).atZone(KST).toInstant() : null;
    }

    /** 일봉 날짜 — 거래소 일봉과 같은 UTC 하루(한국 09:00 시작) */
    public static LocalDate barDate(Instant at) {
        return at.atZone(java.time.ZoneOffset.UTC).toLocalDate();
    }

    /** 다음 국내 정규장 개장 순간(지금 이후 — 열려 있으면 다음 업무일) */
    public static Instant nextKrOpen(Instant at, BusinessDayCalendar calendar) {
        LocalDate d = kstDate(at);
        for (int i = 0; i < 30; i++) {
            Instant open = d.atTime(KR_OPEN).atZone(KST).toInstant();
            if (calendar.businessDay(d) && open.isAfter(at)) {
                return open;
            }
            d = d.plusDays(1);
        }
        return d.atTime(KR_OPEN).atZone(KST).toInstant();
    }

    /** {@code day} 다음의 국내 거래일 */
    public static LocalDate nextTradingDay(LocalDate day, BusinessDayCalendar calendar) {
        return calendar.onOrAfter(day.plusDays(1));
    }

    /**
     * 지금 보일 야간 시간대 — 진행 중이면 그 시간대, 아니면 막 끝난 지난밤.
     *
     * @return {@code [from, to)} 와 진행 중 여부
     */
    public static Night night(Instant at) {
        ZonedDateTime z = at.atZone(KST);
        LocalDate start = z.toLocalTime().isBefore(NIGHT_FROM) ? z.toLocalDate().minusDays(1) : z.toLocalDate();
        Instant from = start.atTime(NIGHT_FROM).atZone(KST).toInstant();
        Instant to = start.plusDays(1).atTime(NIGHT_TO).atZone(KST).toInstant();
        return new Night(from, to, at.isBefore(to));
    }

    /** 야간 시간대 */
    public record Night(Instant from, Instant to, boolean live) {
    }

    private static boolean weekday(LocalDate d) {
        return d.getDayOfWeek() != DayOfWeek.SATURDAY && d.getDayOfWeek() != DayOfWeek.SUNDAY;
    }
}
