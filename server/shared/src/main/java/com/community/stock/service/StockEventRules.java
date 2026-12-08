package com.community.stock.service;

import com.community.stock.entity.StockEventImportance;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.Month;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * 경제 일정 규칙 계산(외부 접속 없음) — 자동 채우기 배치 {@code stock-event-sync} 의 한국 증시 휴장 · 코스피200 동시만기 · 뉴욕증시 휴장·조기폐장.
 * 제목은 V311 씨앗과 같은 꼴이다. 값 객체만 다룬다(표 읽기는 부르는 쪽).
 *
 * <ul>
 *   <li><b>한국 증시 휴장</b>(유가증권시장 업무규정 제5조) — 쉬는 날 표의 공휴일(공공데이터·기본값 줄 — 회사 휴무일 제외) 중 평일 + 5/1(노동절, 평일일 때) +
 *       연말 마지막 영업일(12/31, 주말이면 그 앞 평일). 날짜는 한국 날짜, 시각 없음.</li>
 *   <li><b>코스피200 동시만기</b> — 3·6·9·12월 둘째 목요일(휴장이면 앞 영업일). 다른 달 만기는 V311 에 없어 넣지 않는다.</li>
 *   <li><b>뉴욕증시</b>(NYSE 규칙) — 신정·MLK(1월 셋째 월)·대통령의 날(2월 셋째 월)·성금요일·메모리얼(5월 마지막 월)·준틴스(6/19)·독립기념일·노동절(9월 첫 월)·
 *       추수감사절(11월 넷째 목)·크리스마스. 토요일이면 금요일 · 일요일이면 월요일로 대체(「○○ 대체」, 신정이 토요일이면 대체 없음). 휴장 날짜는 미국 현지 날짜, 시각 없음.
 *       조기폐장 13:00 ET — 독립기념일 전날(7/3 이 월~목) · 추수감사절 다음 날 · 크리스마스이브(12/24 가 월~목). 조기폐장 줄의 날짜는 그 순간의 한국 날짜(V311 과 같음).</li>
 * </ul>
 */
public final class StockEventRules {

    public static final String KRX = "KRX";
    public static final String K200 = "K200";
    public static final String NYSE = "NYSE";

    static final LocalTime NYSE_EARLY_CLOSE = LocalTime.of(13, 0);

    private StockEventRules() {
    }

    /** 그 해의 한국 증시 휴장일(날짜 → 이름 — 이름은 제목 괄호 안 문구) */
    public static Map<LocalDate, String> krxClosedDays(int year, Map<LocalDate, String> publicHolidays) {
        Map<LocalDate, String> out = new LinkedHashMap<>();
        new TreeSet<>(publicHolidays.keySet()).stream().filter(d -> d.getYear() == year && weekday(d))
                .forEach(d -> out.put(d, krHolidayName(publicHolidays.get(d))));
        LocalDate labor = LocalDate.of(year, 5, 1);
        if (weekday(labor)) {
            out.putIfAbsent(labor, "노동절");
        }
        LocalDate yearEnd = LocalDate.of(year, 12, 31);
        while (!weekday(yearEnd)) {
            yearEnd = yearEnd.minusDays(1);
        }
        out.putIfAbsent(yearEnd, "연말");
        return out;
    }

    /** 한국 증시 휴장 일정 */
    public static List<StockEventSync.Candidate> krxHolidays(int year, Map<LocalDate, String> publicHolidays, boolean holidaysCovered) {
        List<StockEventSync.Candidate> out = new ArrayList<>();
        Map<LocalDate, String> days = holidaysCovered ? krxClosedDays(year, publicHolidays) : krxClosedDays(year, Map.of());
        days.forEach((d, name) -> out.add(new StockEventSync.Candidate(KRX + ":" + d, d, null, "증시 휴장(" + name + ")", "증시 휴장", "KR",
                StockEventImportance.HOLIDAY)));
        return out;
    }

    /** 코스피200 동시만기(3·6·9·12월) — 휴장일 집합으로 앞당긴다 */
    public static List<StockEventSync.Candidate> kospi200Expiries(int year, Collection<LocalDate> closedDays) {
        Set<LocalDate> closed = Set.copyOf(closedDays);
        List<StockEventSync.Candidate> out = new ArrayList<>();
        for (int month : new int[] {3, 6, 9, 12}) {
            LocalDate d = LocalDate.of(year, month, 1).with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.THURSDAY));
            while (!weekday(d) || closed.contains(d)) {
                d = d.minusDays(1);
            }
            out.add(new StockEventSync.Candidate(K200 + ":" + d, d, null, month + "월 동시만기(선물·옵션)", month + "월 동시만기", "KR", StockEventImportance.HIGH));
        }
        return out;
    }

    /** 뉴욕증시 휴장·조기폐장 */
    public static List<StockEventSync.Candidate> nyse(int year) {
        List<StockEventSync.Candidate> out = new ArrayList<>();
        LocalDate newYear = LocalDate.of(year, 1, 1);
        if (newYear.getDayOfWeek() == DayOfWeek.SUNDAY) {
            closed(out, newYear.plusDays(1), "신정 대체");
        } else if (newYear.getDayOfWeek() != DayOfWeek.SATURDAY) {
            closed(out, newYear, "신정");
        }
        closed(out, nth(year, Month.JANUARY, 3, DayOfWeek.MONDAY), "마틴 루서 킹 데이");
        closed(out, nth(year, Month.FEBRUARY, 3, DayOfWeek.MONDAY), "대통령의 날");
        closed(out, easter(year).minusDays(2), "성금요일");
        closed(out, LocalDate.of(year, 5, 1).with(TemporalAdjusters.lastInMonth(DayOfWeek.MONDAY)), "메모리얼 데이");
        if (year >= 2022) {
            observed(out, LocalDate.of(year, 6, 19), "준틴스");
        }
        observed(out, LocalDate.of(year, 7, 4), "독립기념일");
        closed(out, nth(year, Month.SEPTEMBER, 1, DayOfWeek.MONDAY), "노동절");
        LocalDate thanksgiving = nth(year, Month.NOVEMBER, 4, DayOfWeek.THURSDAY);
        closed(out, thanksgiving, "추수감사절");
        observed(out, LocalDate.of(year, 12, 25), "크리스마스");

        LocalDate july3 = LocalDate.of(year, 7, 3);
        if (july3.getDayOfWeek().getValue() <= DayOfWeek.THURSDAY.getValue()) {
            early(out, july3, "독립기념일 전날");
        }
        early(out, thanksgiving.plusDays(1), "추수감사절 다음 날");
        LocalDate eve = LocalDate.of(year, 12, 24);
        if (eve.getDayOfWeek().getValue() <= DayOfWeek.THURSDAY.getValue()) {
            early(out, eve, "크리스마스이브");
        }
        return out;
    }

    /** 공공데이터 공휴일 이름 → V311 꼴(「1월 1일」→신정 · 기독탄신일→성탄절 · 「대체공휴일(설날)」→설날 대체공휴일 · 「추석 전날」→추석 연휴) */
    static String krHolidayName(String raw) {
        String name = raw == null ? "" : raw.strip();
        if (name.isEmpty()) {
            return "공휴일";
        }
        if (name.startsWith("대체공휴일(") && name.endsWith(")")) {
            return krHolidayName(name.substring("대체공휴일(".length(), name.length() - 1)) + " 대체공휴일";
        }
        if (name.replace(" ", "").equals("1월1일") || name.equals("신정")) {
            return "신정";
        }
        if (name.equals("기독탄신일") || name.equals("크리스마스")) {
            return "성탄절";
        }
        if (name.equals("삼일절")) {
            return "3·1절";
        }
        if (name.endsWith(" 전날") || name.endsWith(" 다음날") || name.endsWith(" 다음 날")) {
            return name.substring(0, name.lastIndexOf(' ')).strip() + " 연휴";
        }
        return name;
    }

    private static void closed(List<StockEventSync.Candidate> out, LocalDate day, String name) {
        out.add(new StockEventSync.Candidate(NYSE + ":" + day + ":CLOSED", day, null, "뉴욕증시 휴장(" + name + ")", "뉴욕증시 휴장", "US", StockEventImportance.HOLIDAY));
    }

    /** 토요일이면 금요일 · 일요일이면 월요일 대체 */
    private static void observed(List<StockEventSync.Candidate> out, LocalDate day, String name) {
        switch (day.getDayOfWeek()) {
            case SATURDAY -> closed(out, day.minusDays(1), name + " 대체");
            case SUNDAY -> closed(out, day.plusDays(1), name + " 대체");
            default -> closed(out, day, name);
        }
    }

    private static void early(List<StockEventSync.Candidate> out, LocalDate usDay, String name) {
        Instant at = usDay.atTime(NYSE_EARLY_CLOSE).atZone(StockSessions.NEW_YORK).toInstant();
        out.add(new StockEventSync.Candidate(NYSE + ":" + usDay + ":EARLY", StockSessions.kstDate(at), at, "뉴욕증시 조기폐장(" + name + ")", "뉴욕증시 조기폐장", "US",
                StockEventImportance.HOLIDAY));
    }

    private static LocalDate nth(int year, Month month, int n, DayOfWeek day) {
        return LocalDate.of(year, month, 1).with(TemporalAdjusters.dayOfWeekInMonth(n, day));
    }

    private static boolean weekday(LocalDate d) {
        return d.getDayOfWeek() != DayOfWeek.SATURDAY && d.getDayOfWeek() != DayOfWeek.SUNDAY;
    }

    /** 부활절(그레고리력, 익명 알고리즘) */
    static LocalDate easter(int year) {
        int a = year % 19;
        int b = year / 100;
        int c = year % 100;
        int d = b / 4;
        int e = b % 4;
        int f = (b + 8) / 25;
        int g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30;
        int i = c / 4;
        int k = c % 4;
        int l = (32 + 2 * e + 2 * i - h - k) % 7;
        int m = (a + 11 * h + 22 * l) / 451;
        int month = (h + l - 7 * m + 114) / 31;
        int day = ((h + l - 7 * m + 114) % 31) + 1;
        return LocalDate.of(year, month, day);
    }
}
