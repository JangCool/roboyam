package com.community.stock.service;

import com.community.holiday.service.BusinessDayCalendar;
import com.community.holiday.service.SiteHolidayService;
import java.time.Duration;
import org.springframework.stereotype.Service;

/**
 * 쉬는 날 달력 사본 — 몇 초마다 도는 수집기와 공개 시세 응답이 매번 쉬는 날 표를 읽지 않게 10분 동안 같은 달력을 쓴다(쉬는 날 판정은 {@link BusinessDayCalendar} 하나 —
 * 사이트 전체 규칙). 운영자가 휴무일을 바꾸면 늦어도 10분 뒤 반영된다.
 */
@Service
public class StockCalendar {

    static final Duration TTL = Duration.ofMinutes(10);

    private final SiteHolidayService holidays;
    private volatile BusinessDayCalendar cached;
    private volatile long loadedAt;

    public StockCalendar(SiteHolidayService holidays) {
        this.holidays = holidays;
    }

    public BusinessDayCalendar get() {
        long now = System.nanoTime();
        BusinessDayCalendar c = cached;
        if (c == null || now - loadedAt > TTL.toNanos()) {
            c = holidays.calendar();
            cached = c;
            loadedAt = now;
        }
        return c;
    }
}
