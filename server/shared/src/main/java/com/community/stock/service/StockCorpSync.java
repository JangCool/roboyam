package com.community.stock.service;

import com.community.stock.client.StockDartCorps;
import com.community.stock.client.StockDartSource;
import com.community.stock.client.StockDartCorps.Company;
import com.community.stock.client.StockDartCorps.Corp;
import com.community.stock.client.StockFetchException;
import com.community.stock.entity.StockCorpEntity;
import com.community.stock.repository.master.StockCorpRepository;
import com.community.stock.repository.master.StockCorpStore;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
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
 * 국내 상장사 목록 맞추기(채팅 「/」 종목 고르기, 사용자 2026-12-08) — 관리자 배치 {@code stock-corp-sync} 가 부른다(api 에는 예약이 없다).
 *
 * <ol>
 *   <li><b>목록</b>({@link #syncList}, 한 트랜잭션): DART 회사 목록에서 종목코드 6자리 줄(약 3,900 — 상장폐지 회사도 섞임)을 넣고(새 줄), 이름·영문명·고유번호·DART 수정일이 바뀐 줄을 고친다
 *       (고유번호·수정일이 바뀌면 확인 시각을 비워 다시 확인). 오늘 목록에서 빠진 종목코드는 상장 아님. 넣기·고치기는 JPA 배치 쓰기(한 번에 모아 flush).</li>
 *   <li><b>상장 확인</b>({@link #check}): 기업개황의 법인구분으로 상장 여부를 정한다(Y·K·N 상장). 대상 = 오늘 목록에 있는 줄 중 확인 시각이 없는 줄 전부 +
 *       확인한 지 가장 오래된 줄 {@link #RECHECK}개(주기적 재확인). 호출 사이 {@link #PAUSE_MILLIS}ms 쉰다(DART 는 분당 과다 호출을 막는다 · 하루 2만 번).
 *       {@link #SAVE_EVERY}줄마다 저장해 도중에 끊겨도 다음 실행이 이어 간다. 한 줄 실패는 건너뛰고 센다. 키·한도 문제(DART 상태 010·011·012·020·021·800·901)나
 *       연속 {@link #MAX_CONSECUTIVE_FAILURES}번 실패면 거기서 멈춘다(그때까지 저장).</li>
 * </ol>
 */
@Service
public class StockCorpSync {

    private static final Logger log = LoggerFactory.getLogger(StockCorpSync.class);

    static final int RECHECK = 400;
    static final long PAUSE_MILLIS = 120;
    static final int SAVE_EVERY = 50;
    static final int MAX_CONSECUTIVE_FAILURES = 20;
    /** 더 불러도 같은 실패가 날 DART 상태 — 키 미등록·사용 불가·IP·요청 한도·점검·기간 만료 */
    static final Set<String> STOP_STATUSES = Set.of("010", "011", "012", "020", "021", "800", "901");

    /** 상장 확인 대상 한 줄 */
    public record Target(String stockCode, String corpCode) {
    }

    /** 목록 맞추기 결과 — 받은 수 · 추가 · 바뀜 · 빠짐(상장 아님으로) · 확인 대상 */
    public record ListResult(long fetched, long added, long updated, long droppedOut, List<Target> targets) {
    }

    /** 상장 확인 결과 — 확인(저장한 줄) · 실패 · 멈춘 사유(끝까지 돌았으면 null) */
    public record CheckResult(long checked, long failed, String stopped) {
    }

    private record Checked(String stockCode, String corpCls, boolean listed) {
    }

    private final StockDartCorps dart;
    private final StockCorpRepository repository;
    private final StockCorpStore store;
    private final TransactionTemplate tx;
    private final Clock clock;

    public StockCorpSync(StockDartCorps dart, StockCorpRepository repository, StockCorpStore store, PlatformTransactionManager transactions, ObjectProvider<Clock> clocks) {
        this.dart = dart;
        this.repository = repository;
        this.store = store;
        this.tx = new TransactionTemplate(transactions);
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    /** 목록 받기·맞추기 — 받기 실패는 {@link StockFetchException} */
    public ListResult syncList(String key) {
        List<Corp> corps = dart.corps(key);
        return tx.execute(status -> apply(corps, store.all(), clock.instant(), RECHECK));
    }

    /** 맞추기 본체(엔티티를 고치고 새 줄은 persist) — 시험이 직접 부른다 */
    ListResult apply(List<Corp> corps, List<StockCorpEntity> existing, Instant now, int recheck) {
        Map<String, StockCorpEntity> byCode = new HashMap<>();
        existing.forEach(e -> byCode.put(e.getStockCode(), e));
        List<StockCorpEntity> inList = new ArrayList<>(corps.size());
        long added = 0;
        long updated = 0;
        for (Corp c : corps) {
            StockCorpEntity row = byCode.remove(c.stockCode());
            if (row == null) {
                row = StockCorpEntity.create(c.stockCode(), c.corpCode(), c.name(), c.nameEn(), c.modified(), now);
                repository.persist(row);
                added++;
            } else if (row.refresh(c.corpCode(), c.name(), c.nameEn(), c.modified(), now)) {
                updated++;
            }
            inList.add(row);
        }
        long droppedOut = 0;
        for (StockCorpEntity gone : byCode.values()) {
            if (gone.dropOut(now)) {
                droppedOut++;
            }
        }
        return new ListResult(corps.size(), added, updated, droppedOut, targets(inList, recheck));
    }

    /** 확인 대상 — 확인 시각이 없는 줄 전부(종목코드 차례) + 확인한 지 가장 오래된 줄 {@code recheck}개 */
    static List<Target> targets(List<StockCorpEntity> inList, int recheck) {
        List<Target> out = new ArrayList<>();
        inList.stream().filter(e -> e.getCheckedAt() == null).sorted(Comparator.comparing(StockCorpEntity::getStockCode))
                .forEach(e -> out.add(new Target(e.getStockCode(), e.getCorpCode())));
        inList.stream().filter(e -> e.getCheckedAt() != null)
                .sorted(Comparator.comparing(StockCorpEntity::getCheckedAt).thenComparing(StockCorpEntity::getStockCode)).limit(recheck)
                .forEach(e -> out.add(new Target(e.getStockCode(), e.getCorpCode())));
        return out;
    }

    /** 상장 확인 — 대상마다 기업개황 한 번(사이 {@link #PAUSE_MILLIS}ms), {@link #SAVE_EVERY}줄마다 저장 */
    public CheckResult check(String key, List<Target> targets) {
        List<Checked> pending = new ArrayList<>();
        long checked = 0;
        long failed = 0;
        int consecutive = 0;
        String stopped = null;
        for (int i = 0; i < targets.size(); i++) {
            if (i > 0 && !pause()) {
                stopped = "INTERRUPTED";
                break;
            }
            Target t = targets.get(i);
            String failure;
            try {
                Company company = dart.company(key, t.corpCode());
                failure = switch (company.status()) {
                    case "000" -> {
                        pending.add(new Checked(t.stockCode(), company.corpCls(), company.corpCls() != null && StockCorpEntity.LISTED_CLS.contains(company.corpCls())));
                        yield null;
                    }
                    // 조회된 데이터 없음 — 법인구분을 모르는 회사(상장 아님으로 두고 확인한 것으로 남긴다)
                    case "013" -> {
                        pending.add(new Checked(t.stockCode(), null, false));
                        yield null;
                    }
                    default -> "STATUS_" + company.status();
                };
            } catch (StockFetchException e) {
                failure = e.reason();
            }
            if (failure == null) {
                consecutive = 0;
            } else {
                failed++;
                consecutive++;
                if (failure.startsWith("STATUS_") && STOP_STATUSES.contains(failure.substring("STATUS_".length()))) {
                    stopped = StockDartSource.DART + " " + failure;
                    break;
                }
                if (consecutive >= MAX_CONSECUTIVE_FAILURES) {
                    stopped = StockDartSource.DART + " " + failure + " x" + consecutive;
                    break;
                }
            }
            if (pending.size() >= SAVE_EVERY) {
                checked += save(pending);
            }
        }
        checked += save(pending);
        if (stopped != null) {
            log.warn("상장사 확인을 멈췄다 — {} (확인 {} · 실패 {} · 대상 {})", stopped, checked, failed, targets.size());
        }
        return new CheckResult(checked, failed, stopped);
    }

    /** 상장 중인 회사 수 */
    public long countListed() {
        return store.countListed();
    }

    private long save(List<Checked> pending) {
        if (pending.isEmpty()) {
            return 0;
        }
        Instant now = clock.instant();
        List<Checked> batch = List.copyOf(pending);
        pending.clear();
        Long n = tx.execute(status -> {
            long done = 0;
            for (Checked c : batch) {
                done += store.markChecked(c.stockCode(), c.corpCls(), c.listed(), now);
            }
            return done;
        });
        return n == null ? 0 : n;
    }

    /** 호출 사이 쉼 — 끼어들기(종료)면 false */
    boolean pause() {
        try {
            Thread.sleep(PAUSE_MILLIS);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
