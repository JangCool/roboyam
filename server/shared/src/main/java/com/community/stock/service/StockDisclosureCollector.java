package com.community.stock.service;

import com.community.holiday.service.BusinessDayCalendar;
import com.community.stock.client.StockDartSource;
import com.community.stock.client.StockDartSource.Filing;
import com.community.stock.repository.master.StockDisclosureStore;
import com.community.stock.repository.master.StockDisclosureStore.DisclosureWrite;
import com.community.stock.service.StockDailyCollector.StepResult;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 공시 소식 수집(stock-page-contract 「공시 소식」) — 관리자 배치 {@code stock-disclosure} 가 10분마다 부른다(api 에는 예약이 없다).
 *
 * <ul>
 *   <li>키({@link StockDartKeys} — 관리자 화면에서 넣은 암호문을 푼 값)가 없거나 풀 수 없으면 아무것도 부르지 않는다(로그는 상태가 바뀔 때 한 번만).</li>
 *   <li>기간 = 직전 업무일 ~ 오늘(한국 날짜) — 오늘 이미 한 번 성공했으면 오늘만({@link #from}). 페이지마다 잠깐의 끊김은 다시 부른다({@code StockHttp#getJsonRetrying}). 공시 유형 A(정기공시 — 사업·반기·분기보고서) · B(주요사항보고) · I(거래소공시 — 잠정실적·공급계약)를 한 번씩, 페이지를 넘겨 다 받는다.
 *       유가증권(Y)·코스닥(K)만 남기고 {@link StockDisclosureKinds} 로 나눠 「주요」만 넣는다.</li>
 *   <li>받는 시각: 07:00~20:00(한국)에는 부를 때마다(10분), 그 밖에는 마지막 성공에서 {@link #OFF_HOURS_GAP} 이 지났을 때만(1시간에 한 번).</li>
 *   <li>처음 본 시각 = 이번 수집 시각(목록은 접수 날짜만 준다). 같은 접수번호는 다시 넣지 않는다 — 빈 표를 처음 채울 때 지난 공시도 이 시각으로 들어간다.</li>
 *   <li>세 유형을 모두 받은 뒤에만 쓴다(하나라도 실패하면 이번 바퀴는 아무것도 쓰지 않는다). 성공하면 {@code disclosure_collected_at} 을 남긴다.</li>
 *   <li>처음 본 지 {@link #KEEP_DAYS}일 지난 줄은 지운다.</li>
 * </ul>
 */
@Service
public class StockDisclosureCollector {

    static final List<String> TYPES = List.of("A", StockDisclosureKinds.MAJOR_REPORT, "I");
    static final Set<String> MARKETS = Set.of("Y", "K");
    static final LocalTime BUSY_FROM = LocalTime.of(7, 0);
    static final LocalTime BUSY_TO = LocalTime.of(20, 0);
    /** 한가한 시간의 간격 — 10분 예약이 정각 앞뒤로 조금 어긋나도 한 시간에 한 번이 되게 55분 */
    static final Duration OFF_HOURS_GAP = Duration.ofMinutes(55);
    public static final int KEEP_DAYS = 7;

    private final StockDartKeys keys;
    private final StockDartSource dart;
    private final StockDisclosureStore store;
    private final StockCalendar calendar;
    private final TransactionTemplate tx;
    private final Clock clock;

    public StockDisclosureCollector(StockDartKeys keys, StockDartSource dart, StockDisclosureStore store, StockCalendar calendar,
                                    PlatformTransactionManager transactions, ObjectProvider<Clock> clocks) {
        this.keys = keys;
        this.dart = dart;
        this.store = store;
        this.calendar = calendar;
        this.tx = new TransactionTemplate(transactions);
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    /** 새 공시 받기 — 읽은 줄(유가·코스닥) · 넣은 줄 */
    public StepResult collect() {
        Instant now = clock.instant();
        if (!busy(now) && store.collectedAt().filter(at -> at.isAfter(now.minus(OFF_HOURS_GAP))).isPresent()) {
            return StepResult.skip("OFF_HOURS");
        }
        String key = keys.key().orElse(null);
        if (key == null) {
            return StepResult.skip("NO_KEY");
        }
        LocalDate today = StockSessions.kstDate(now);
        LocalDate from = from(today, store.collectedAt().orElse(null), calendar.get());
        Map<String, DisclosureWrite> rows = new LinkedHashMap<>();
        long read = 0;
        for (String type : TYPES) {
            for (Filing f : dart.list(key, type, from, today)) {
                if (!MARKETS.contains(f.corpCls())) {
                    continue;
                }
                read++;
                String kind = StockDisclosureKinds.classify(f.reportNm(), type);
                if (kind != null) {
                    rows.putIfAbsent(f.rcpNo(), new DisclosureWrite(f.rcpNo(), cut(f.corpName(), 100), f.stockCode(), cut(f.reportNm(), 300), kind, type,
                            f.corpCls(), f.rceptDt()));
                }
            }
        }
        List<DisclosureWrite> list = new ArrayList<>(rows.values());
        Integer written = tx.execute(status -> {
            int n = store.insertNew(list, now);
            store.markCollected(now);
            return n;
        });
        return new StepResult(read, written == null ? 0 : written, null);
    }

    /** 처음 본 지 {@link #KEEP_DAYS}일 지난 줄 지우기 */
    public StepResult cleanup() {
        Long n = tx.execute(status -> store.deleteBefore(clock.instant().minus(Duration.ofDays(KEEP_DAYS))));
        return new StepResult(n == null ? 0 : n, n == null ? 0 : n, null);
    }

    static boolean busy(Instant now) {
        LocalTime t = now.atZone(StockSessions.KST).toLocalTime();
        return !t.isBefore(BUSY_FROM) && t.isBefore(BUSY_TO);
    }

    /**
     * 받을 기간의 첫날 — 오늘(한국) 이미 한 번 성공했으면 오늘만, 아니면 직전 업무일부터(그날 첫 바퀴가 밤사이 공시까지 받는다).
     * 부를 페이지를 줄인다 — 이틀 치를 10분마다 다 받느라 오후에는 한 바퀴가 수십 페이지(1분 넘게)였고, 그만큼 시간 초과에 걸릴 일이 많았다(운영 2026-12-16).
     */
    static LocalDate from(LocalDate today, Instant collectedAt, BusinessDayCalendar cal) {
        if (collectedAt != null && StockSessions.kstDate(collectedAt).equals(today)) {
            return today;
        }
        return previousBusinessDay(today, cal);
    }

    /** 오늘 앞의 가장 가까운 업무일 */
    static LocalDate previousBusinessDay(LocalDate today, BusinessDayCalendar cal) {
        LocalDate d = today.minusDays(1);
        for (int i = 0; i < 30 && !cal.businessDay(d); i++) {
            d = d.minusDays(1);
        }
        return d;
    }

    private static String cut(String s, int max) {
        return s == null ? "" : s.length() <= max ? s : s.substring(0, max);
    }
}
