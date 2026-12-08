package com.community.stock.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.community.stock.client.StockDartCorps;
import com.community.stock.client.StockDartCorps.Company;
import com.community.stock.client.StockDartCorps.Corp;
import com.community.stock.client.StockFetchException;
import com.community.stock.entity.StockCorpEntity;
import com.community.stock.repository.master.StockCorpRepository;
import com.community.stock.repository.master.StockCorpStore;
import com.community.stock.service.StockCorpSync.CheckResult;
import com.community.stock.service.StockCorpSync.ListResult;
import com.community.stock.service.StockCorpSync.Target;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

/**
 * 국내 상장사 맞추기({@link StockCorpSync}) — 목록: 새 줄 넣기 · 바뀐 줄 고치기(수정일·고유번호가 바뀌면 다시 확인) · 빠진 줄 상장 아님 · 확인 대상 차례.
 * 상장 확인: 법인구분 Y·K·N 만 상장 · 013 은 상장 아님으로 확인 · 한 줄 실패는 건너뜀 · 키·한도 상태는 멈춤 · 묶음마다 저장.
 * 저장소·DART 는 손으로 만든 가짜(공유 모듈 시험은 Mockito 를 쓰지 않는다 — 한글 홈 경로).
 */
class StockCorpSyncTest {

    private static final Instant NOW = Instant.parse("2026-12-08T20:40:00Z");
    private static final Instant EARLIER = Instant.parse("2026-12-01T20:40:00Z");

    private final List<StockCorpEntity> persisted = new ArrayList<>();
    private final Map<String, String[]> marked = new LinkedHashMap<>();
    private final Map<String, Company> companies = new HashMap<>();
    private int commits;

    private final StockCorpRepository repository = (StockCorpRepository) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {StockCorpRepository.class},
            (proxy, method, args) -> {
                if (method.getName().equals("persist")) {
                    persisted.add((StockCorpEntity) args[0]);
                    return args[0];
                }
                throw new UnsupportedOperationException(method.getName());
            });

    private final StockCorpStore store = new StockCorpStore(null) {
        @Override
        public long markChecked(String stockCode, String corpCls, boolean listed, Instant now) {
            marked.put(stockCode, new String[] {corpCls, String.valueOf(listed)});
            return 1;
        }
    };

    private final StockDartCorps dart = new StockDartCorps(null) {
        @Override
        public Company company(String key, String corpCode) {
            Company c = companies.get(corpCode);
            if (c == null) {
                throw new StockFetchException("DART", "TIMEOUT");
            }
            return c;
        }
    };

    private final PlatformTransactionManager transactions = new PlatformTransactionManager() {
        @Override
        public TransactionStatus getTransaction(TransactionDefinition definition) {
            return new SimpleTransactionStatus();
        }

        @Override
        public void commit(TransactionStatus status) {
            commits++;
        }

        @Override
        public void rollback(TransactionStatus status) {
        }
    };

    @SuppressWarnings("unchecked")
    private final ObjectProvider<Clock> clocks = (ObjectProvider<Clock>) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {ObjectProvider.class},
            (proxy, method, args) -> Clock.fixed(NOW, ZoneOffset.UTC));

    /** 쉼 없이 도는 맞추기 */
    private final StockCorpSync sync = new StockCorpSync(dart, repository, store, transactions, clocks) {
        @Override
        boolean pause() {
            return true;
        }
    };

    private static StockCorpEntity row(String stock, String corp, String name, LocalDate modified, boolean listed, Instant checkedAt) throws ReflectiveOperationException {
        StockCorpEntity e = StockCorpEntity.create(stock, corp, name, null, modified, EARLIER);
        set(e, "listed", listed);
        set(e, "checkedAt", checkedAt);
        return e;
    }

    private static void set(Object target, String field, Object value) throws ReflectiveOperationException {
        Field f = StockCorpEntity.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static Corp corp(String stock, String corp, String name, LocalDate modified) {
        return new Corp(stock, corp, name, null, modified);
    }

    @Test
    void 목록_맞추기_새_줄_바뀐_줄_빠진_줄() throws ReflectiveOperationException {
        LocalDate d1 = LocalDate.of(2026, 1, 1);
        StockCorpEntity same = row("000001", "00000001", "그대로", d1, true, EARLIER);
        StockCorpEntity renamed = row("000002", "00000002", "옛이름", d1, true, EARLIER);
        StockCorpEntity modified = row("000003", "00000003", "수정됨", d1, true, EARLIER);
        StockCorpEntity gone = row("000004", "00000004", "폐지", d1, true, EARLIER);
        StockCorpEntity goneAgain = row("000005", "00000005", "이미빠짐", d1, false, null);

        ListResult r = sync.apply(List.of(corp("000001", "00000001", "그대로", d1), corp("000002", "00000002", "새이름", d1),
                corp("000003", "00000003", "수정됨", LocalDate.of(2026, 6, 1)), corp("000009", "00000009", "새회사", d1)),
                List.of(same, renamed, modified, gone, goneAgain), NOW, 400);

        assertThat(r.fetched()).isEqualTo(4);
        assertThat(r.added()).isEqualTo(1);
        assertThat(r.updated()).isEqualTo(2);
        assertThat(r.droppedOut()).isEqualTo(1);
        assertThat(persisted).extracting(StockCorpEntity::getStockCode).containsExactly("000009");
        // 이름만 바뀌면 확인 시각은 그대로, 수정일이 바뀌면 비워 다시 확인한다
        assertThat(renamed.getName()).isEqualTo("새이름");
        assertThat(renamed.getCheckedAt()).isEqualTo(EARLIER);
        assertThat(modified.getCheckedAt()).isNull();
        assertThat(gone.isListed()).isFalse();
        assertThat(gone.getCheckedAt()).isNull();
        // 확인 대상 = 오늘 목록의 확인 안 된 줄(종목코드 차례) + 오래된 줄 — 빠진 줄은 대상이 아니다
        assertThat(r.targets()).extracting(Target::stockCode).containsExactly("000003", "000009", "000001", "000002");
    }

    @Test
    void 고유번호가_바뀌어도_다시_확인한다() throws ReflectiveOperationException {
        StockCorpEntity e = row("000001", "00000001", "회사", LocalDate.of(2026, 1, 1), true, EARLIER);
        assertThat(e.refresh("00000099", "회사", null, LocalDate.of(2026, 1, 1), NOW)).isTrue();
        assertThat(e.getCorpCode()).isEqualTo("00000099");
        assertThat(e.getCheckedAt()).isNull();
        assertThat(e.refresh("00000099", "회사", null, LocalDate.of(2026, 1, 1), NOW)).isFalse();
    }

    @Test
    void 확인_대상은_확인_안_된_줄_전부와_오래된_줄_몇_개() throws ReflectiveOperationException {
        List<StockCorpEntity> rows = new ArrayList<>();
        rows.add(row("000010", "00000010", "새로", null, false, null));
        rows.add(row("000020", "00000020", "가장오래", null, true, Instant.parse("2026-11-01T00:00:00Z")));
        rows.add(row("000030", "00000030", "최근", null, true, Instant.parse("2026-12-07T00:00:00Z")));
        rows.add(row("000040", "00000040", "중간", null, true, Instant.parse("2026-11-15T00:00:00Z")));
        rows.add(row("000005", "00000005", "새로2", null, false, null));
        assertThat(StockCorpSync.targets(rows, 2)).extracting(Target::stockCode).containsExactly("000005", "000010", "000020", "000040");
    }

    @Test
    void 상장_확인_법인구분_YKN만_상장_013은_상장_아님_실패는_건너뛴다() {
        companies.put("00000001", new Company("000", "Y"));
        companies.put("00000002", new Company("000", "K"));
        companies.put("00000003", new Company("000", "N"));
        companies.put("00000004", new Company("000", "E"));
        companies.put("00000005", new Company("013", null));
        // 00000006 은 연결 실패(가짜가 TIMEOUT)
        List<Target> targets = List.of(new Target("000001", "00000001"), new Target("000002", "00000002"), new Target("000003", "00000003"),
                new Target("000004", "00000004"), new Target("000005", "00000005"), new Target("000006", "00000006"));

        CheckResult r = sync.check("key", targets);

        assertThat(r.checked()).isEqualTo(5);
        assertThat(r.failed()).isEqualTo(1);
        assertThat(r.stopped()).isNull();
        assertThat(marked.get("000001")).containsExactly("Y", "true");
        assertThat(marked.get("000002")).containsExactly("K", "true");
        assertThat(marked.get("000003")).containsExactly("N", "true");
        assertThat(marked.get("000004")).containsExactly("E", "false");
        assertThat(marked.get("000005")).containsExactly(null, "false");
        assertThat(marked).doesNotContainKey("000006");
    }

    @Test
    void 한도_초과면_거기서_멈추고_그때까지는_저장한다() {
        companies.put("00000001", new Company("000", "Y"));
        companies.put("00000002", new Company("020", null));
        companies.put("00000003", new Company("000", "K"));
        CheckResult r = sync.check("key", List.of(new Target("000001", "00000001"), new Target("000002", "00000002"), new Target("000003", "00000003")));
        assertThat(r.stopped()).isEqualTo("DART STATUS_020");
        assertThat(r.checked()).isEqualTo(1);
        assertThat(r.failed()).isEqualTo(1);
        assertThat(marked).containsOnlyKeys("000001");
    }

    @Test
    void 연속_실패가_쌓이면_멈춘다() {
        List<Target> targets = new ArrayList<>();
        for (int i = 0; i < StockCorpSync.MAX_CONSECUTIVE_FAILURES + 5; i++) {
            targets.add(new Target(String.format("%06d", i), String.format("%08d", i)));
        }
        CheckResult r = sync.check("key", targets);
        assertThat(r.failed()).isEqualTo(StockCorpSync.MAX_CONSECUTIVE_FAILURES);
        assertThat(r.stopped()).startsWith("DART TIMEOUT");
    }

    @Test
    void 묶음마다_따로_저장한다() {
        List<Target> targets = new ArrayList<>();
        for (int i = 0; i < StockCorpSync.SAVE_EVERY * 2 + 3; i++) {
            String corp = String.format("%08d", i);
            companies.put(corp, new Company("000", "K"));
            targets.add(new Target(String.format("%06d", i), corp));
        }
        CheckResult r = sync.check("key", targets);
        assertThat(r.checked()).isEqualTo(targets.size());
        assertThat(commits).isEqualTo(3);
    }
}
