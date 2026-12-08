package com.community.stock.service;

import com.community.holiday.repository.master.SiteHolidayStore;
import com.community.stock.client.StockEventPages;
import com.community.stock.client.StockFetchException;
import com.community.stock.entity.StockEventEntity;
import com.community.stock.entity.StockEventImportance;
import com.community.stock.entity.StockEventSource;
import com.community.stock.repository.master.StockEventRepository;
import com.community.stock.repository.master.StockEventStore;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 경제 일정 자동 채우기(사용자 2026-12-08 「4개 국가 정보 데이터 가져올 수 있으면 가져와」) — 관리자 배치 {@code stock-event-sync} 가 출처마다 부른다(api 에는 예약이 없다).
 * 범위는 올해 + 내년(한국 날짜). 시각은 각 현지 시간대로 계산해 순간으로 두고, {@code event_date} 는 그 순간의 한국 날짜다(시각이 없는 일정은 현지 날짜 그대로).
 *
 * <p><b>맞추기 규칙</b>(출처마다 한 트랜잭션 — 한 출처가 실패해도 다른 출처는 반영된다):
 * <ol>
 *   <li>같은 {@code source_key} 줄이 있으면 — 자동(AUTO) 줄이면 날짜·시각·제목만 고친다. 운영자(OPERATOR) 줄이면(운영자가 고친 자동 줄) 건너뛴다.</li>
 *   <li>키가 없는데 같은 날짜·나라에 같은 일정의 줄이 이미 있으면(V311 씨앗·운영자 입력) <b>덮지 않고</b> 건너뛴다. 「같은 일정」 = 제목이 그 일정의 머리말로 시작
 *       ({@link Candidate#matchPrefix} — 예: 「미국 FOMC 금리 결정」은 「…(통화정책 전략 회의)」도 같은 일정, 「증시 휴장」은 공휴일 이름이 달라도 같은 날이면 같은 일정).</li>
 *   <li>둘 다 아니면 자동 줄로 넣는다.</li>
 *   <li>출처에서 사라진 일정(오늘 이후의 자동 줄인데 이번에 받지 못한 키)은 지우지 않고 로그만 남긴다.</li>
 * </ol>
 * 받지 못한 일정은 만들지 않는다(가짜 값 금지). 미국 CPI·고용(bls.gov)은 자동 접속을 403 으로 막아 다루지 않는다(운영자·씨앗 줄).
 */
@Service
public class StockEventSync {

    private static final Logger log = LoggerFactory.getLogger(StockEventSync.class);

    static final ZoneId FRANKFURT = ZoneId.of("Europe/Berlin");
    static final LocalTime FOMC_DECISION = LocalTime.of(14, 0);
    static final LocalTime ECB_DECISION = LocalTime.of(14, 15);
    static final LocalTime BOK_DECISION = LocalTime.of(10, 0);
    /** 맞춰 볼 줄을 읽는 날짜 여유(조기폐장·FOMC 처럼 한국 날짜가 하루 밀리는 줄) */
    static final int WINDOW_MARGIN_DAYS = 7;

    /** 출처 = 배치 단계 하나. {@code prefixes} = 이 출처가 만드는 키의 머리(사라진 일정 확인용) */
    public enum Source {
        FOMC("fomc", "FOMC:"),
        PCE("pce", "PCE:"),
        ECB("ecb", "ECB:"),
        BOJ("boj", "BOJ:"),
        BOK("bok", "BOK:"),
        KRX("krx", StockEventRules.KRX + ":", StockEventRules.K200 + ":"),
        NYSE("nyse", StockEventRules.NYSE + ":");

        private final String step;
        private final List<String> prefixes;

        Source(String step, String... prefixes) {
            this.step = step;
            this.prefixes = List.of(prefixes);
        }

        public String step() {
            return step;
        }

        boolean owns(String key) {
            return key != null && prefixes.stream().anyMatch(key::startsWith);
        }
    }

    /**
     * 넣을 일정 하나.
     *
     * @param key         출처 안의 키(예: {@code FOMC:2027-01-27})
     * @param date        한국 날짜(시각이 없으면 현지 날짜)
     * @param at          발표 순간(없으면 null)
     * @param matchPrefix 키 없는 기존 줄과 같은 일정인지 볼 제목 머리말
     */
    public record Candidate(String key, LocalDate date, Instant at, String title, String matchPrefix, String country, StockEventImportance importance) {
    }

    /** 출처 하나의 결과 — 받은 수 · 추가 · 수정 · 건너뜀(씨앗·운영자 줄과 겹침) · 사라짐(로그만) · 실패 사유(성공이면 null) */
    public record Result(Source source, int fetched, int added, int updated, int skipped, int missing, String failure) {

        static Result failed(Source source, String reason) {
            return new Result(source, 0, 0, 0, 0, 0, reason);
        }
    }

    private final StockEventPages pages;
    private final StockEventStore store;
    private final StockEventRepository events;
    private final SiteHolidayStore holidays;
    private final SnowflakeIdGenerator ids;
    private final TransactionTemplate tx;
    private final TransactionTemplate readOnly;
    private final Clock clock;

    public StockEventSync(StockEventPages pages, StockEventStore store, StockEventRepository events, SiteHolidayStore holidays, SnowflakeIdGenerator ids,
                          PlatformTransactionManager transactions, ObjectProvider<Clock> clocks) {
        this.pages = pages;
        this.store = store;
        this.events = events;
        this.holidays = holidays;
        this.ids = ids;
        this.tx = new TransactionTemplate(transactions);
        this.readOnly = new TransactionTemplate(transactions);
        this.readOnly.setReadOnly(true);
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    /** 출처 하나를 받아 맞춘다 — 받기·읽기 실패는 예외가 아니라 실패 사유로 돌려준다(다른 출처는 계속) */
    public Result run(Source source) {
        Instant now = clock.instant();
        LocalDate today = StockSessions.kstDate(now);
        int year = today.getYear();
        LocalDate from = LocalDate.of(year, 1, 1);
        LocalDate to = LocalDate.of(year + 1, 12, 31);
        List<Candidate> candidates;
        try {
            candidates = candidates(source, year);
        } catch (StockFetchException e) {
            log.warn("경제 일정 자동 채우기 — {} 받기 실패: {}", source, e.reason());
            return Result.failed(source, e.reason());
        } catch (RuntimeException e) {
            log.warn("경제 일정 자동 채우기 — {} 읽기 실패", source, e);
            return Result.failed(source, e.getClass().getSimpleName());
        }
        Map<String, Candidate> byKey = new LinkedHashMap<>();
        for (Candidate c : candidates) {
            if (!c.date().isBefore(from) && !c.date().isAfter(to)) {
                byKey.putIfAbsent(c.key(), c);
            }
        }
        List<Candidate> list = new ArrayList<>(byKey.values());
        return tx.execute(status -> apply(source, list, from, to, today, now));
    }

    private Result apply(Source source, List<Candidate> list, LocalDate from, LocalDate to, LocalDate today, Instant now) {
        Set<String> keys = Set.copyOf(list.stream().map(Candidate::key).toList());
        List<StockEventEntity> rows = new ArrayList<>(store.forSync(from.minusDays(WINDOW_MARGIN_DAYS), to.plusDays(WINDOW_MARGIN_DAYS), keys));
        Map<String, StockEventEntity> rowByKey = new HashMap<>();
        for (StockEventEntity row : rows) {
            if (row.getSourceKey() != null) {
                rowByKey.put(row.getSourceKey(), row);
            }
        }
        int added = 0;
        int updated = 0;
        int skipped = 0;
        for (Candidate c : list) {
            StockEventEntity existing = rowByKey.get(c.key());
            if (existing != null) {
                if (existing.isHidden()) {
                    skipped++; // 운영자가 지운(숨긴) 자동 줄 — 다시 넣지 않는다
                } else if (existing.getSource() != StockEventSource.AUTO) {
                    skipped++; // 운영자가 고친 자동 줄 — 다시 덮지 않는다
                } else if (existing.refresh(c.date(), c.at(), c.title(), now)) {
                    updated++;
                }
                continue;
            }
            boolean sameEvent = rows.stream().anyMatch(r -> r.getEventDate().equals(c.date()) && c.country().equals(r.getCountry())
                    && r.getTitle() != null && r.getTitle().startsWith(c.matchPrefix()));
            if (sameEvent) {
                skipped++; // 씨앗·운영자 줄과 같은 일정 — 덮지 않는다
                continue;
            }
            StockEventEntity row = StockEventEntity.createAuto(ids.nextId(), c.key(), c.date(), c.at(), c.title(), c.country(), c.importance(), now);
            events.persist(row);
            rows.add(row);
            rowByKey.put(c.key(), row);
            added++;
        }
        List<String> missing = rows.stream()
                .filter(r -> r.getSource() == StockEventSource.AUTO && !r.isHidden() && source.owns(r.getSourceKey()) && !keys.contains(r.getSourceKey())
                        && !r.getEventDate().isBefore(today) && !r.getEventDate().isAfter(to))
                .map(StockEventEntity::getSourceKey).sorted().toList();
        if (!missing.isEmpty()) {
            log.info("경제 일정 자동 채우기 — {} 출처에서 사라진 일정 {}건(지우지 않음): {}", source, missing.size(), missing);
        }
        return new Result(source, list.size(), added, updated, skipped, missing.size(), null);
    }

    /** 출처 하나의 일정(범위 거르기 전) */
    List<Candidate> candidates(Source source, int year) {
        return switch (source) {
            case FOMC -> pages.fomc().stream().map(d -> {
                Instant at = d.date().atTime(FOMC_DECISION).atZone(StockSessions.NEW_YORK).toInstant();
                String title = "미국 FOMC 금리 결정" + ("STRATEGY".equals(d.note()) ? "(통화정책 전략 회의)" : "");
                return new Candidate("FOMC:" + d.date(), StockSessions.kstDate(at), at, title, "미국 FOMC 금리 결정", "US", StockEventImportance.HIGH);
            }).toList();
            case PCE -> pages.beaPce().stream().map(r -> {
                Instant at = r.time() == null ? null : r.date().atTime(r.time()).atZone(StockSessions.NEW_YORK).toInstant();
                int month = r.period().getMonthValue();
                return new Candidate("PCE:" + r.date(), at == null ? r.date() : StockSessions.kstDate(at), at, "미국 " + month + "월 PCE(개인소득·지출)",
                        "미국 " + month + "월 PCE", "US", StockEventImportance.NORMAL);
            }).toList();
            case ECB -> pages.ecb().stream().map(d -> {
                Instant at = d.date().atTime(ECB_DECISION).atZone(FRANKFURT).toInstant();
                return new Candidate("ECB:" + d.date(), StockSessions.kstDate(at), at, "ECB 통화정책 결정", "ECB 통화정책 결정", "EU", StockEventImportance.NORMAL);
            }).toList();
            case BOJ -> pages.boj().stream()
                    .map(d -> new Candidate("BOJ:" + d.date(), d.date(), null, "일본은행 금융정책 결정", "일본은행 금융정책 결정", "JP", StockEventImportance.NORMAL)).toList();
            case BOK -> bok(year);
            case KRX -> krx(year);
            case NYSE -> {
                List<Candidate> out = new ArrayList<>(StockEventRules.nyse(year));
                out.addAll(StockEventRules.nyse(year + 1));
                yield out;
            }
        };
    }

    private List<Candidate> bok(int year) {
        List<Candidate> out = new ArrayList<>();
        for (int y : new int[] {year, year + 1}) {
            for (StockEventPages.Day d : pages.bok(y)) {
                Instant at = d.date().atTime(BOK_DECISION).atZone(StockSessions.KST).toInstant();
                out.add(new Candidate("BOK:" + d.date(), d.date(), at, "한국은행 기준금리 결정", "한국은행 기준금리 결정", "KR", StockEventImportance.HIGH));
            }
        }
        if (out.isEmpty()) {
            throw new StockFetchException(StockEventPages.BOK, "NO_ROWS");
        }
        return out;
    }

    /**
     * 한국 증시 휴장 + 코스피200 동시만기 — 쉬는 날 표(공공데이터·기본값 줄만, 회사 휴무일 제외)로 계산한다. 표에 그 해 공휴일이 하나도 없으면(아직 받지 못한 해)
     * 공휴일 휴장과 동시만기는 넣지 않고 노동절·연말만 넣는다(틀린 날짜를 만들지 않는다).
     */
    private List<Candidate> krx(int year) {
        List<SiteHolidayStore.Row> rows = readOnly.execute(status -> holidays.between(LocalDate.of(year, 1, 1), LocalDate.of(year + 1, 12, 31)));
        Map<LocalDate, String> publicHolidays = new LinkedHashMap<>();
        for (SiteHolidayStore.Row r : rows == null ? List.<SiteHolidayStore.Row>of() : rows) {
            if (r.source().publicHoliday()) {
                publicHolidays.putIfAbsent(r.date(), r.name());
            }
        }
        List<Candidate> out = new ArrayList<>();
        for (int y : new int[] {year, year + 1}) {
            int target = y;
            boolean covered = publicHolidays.keySet().stream().anyMatch(d -> d.getYear() == target);
            if (!covered) {
                log.info("경제 일정 자동 채우기 — 쉬는 날 표에 {}년 공휴일이 없어 한국 증시 공휴일 휴장·동시만기는 넣지 않는다(holiday-sync 확인)", y);
            }
            out.addAll(StockEventRules.krxHolidays(y, publicHolidays, covered));
            if (covered) {
                out.addAll(StockEventRules.kospi200Expiries(y, StockEventRules.krxClosedDays(y, publicHolidays).keySet()));
            }
        }
        return out;
    }

    /** 단계 이름 → 출처 */
    public static List<Source> sources() {
        return Arrays.asList(Source.values());
    }
}
