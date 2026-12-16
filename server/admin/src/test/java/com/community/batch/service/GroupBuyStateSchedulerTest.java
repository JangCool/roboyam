package com.community.batch.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.community.batch.config.BatchProperties;
import com.community.batch.core.BatchLockService;
import com.community.batch.core.WorkerHeartbeats;
import com.community.groupbuy.service.GroupBuyRefundWorker;
import com.community.groupbuy.service.GroupBuyFulfillmentWorker;
import com.community.groupbuy.service.GroupBuyStateWorker;
import com.community.testsupport.CommerceTestDatabase;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 공구 워커 둘의 「언제 돌릴지」(commerce.md 15-4, 계약 결정 61 — 상태 {@code groupbuy-state}·환불 {@code groupbuy-refund} 따로) — 배치를 켠 관리자 서버에서만 돌고 바퀴마다
 * {@code worker_heartbeats} 를 남긴다(실패는 가린 한 줄). 한 바퀴의 일은 shared 시험({@code GroupBuyStateWorkerTest})이 본다. 실제 PostgreSQL.
 */
class GroupBuyStateSchedulerTest {

    /** 상시 작업 스위치 — 모두 켜짐(줄 없음). 꺼짐·다시 켜짐은 WorkerJobSwitchTest 가 본다 */
    private static final WorkerSwitches ALL_ON = new WorkerSwitches(Map::of, Duration.ZERO, Clock.systemUTC());

    private static DataSource dataSource;
    private static JdbcTemplate jdbc;

    @BeforeAll
    static void database() {
        dataSource = CommerceTestDatabase.migrated("admin");
        jdbc = new JdbcTemplate(dataSource);
    }

    private static BatchProperties properties(boolean enabled) {
        return new BatchProperties(enabled, "Asia/Seoul", 30, 60, 4, 2000, 120, 30);
    }

    private static GroupBuyStateWorker state(AtomicInteger calls, int handled) {
        return new GroupBuyStateWorker(null, null, null, null, null, null, null, null, null,
                new StaticListableBeanFactory(Map.of("clock", Clock.systemUTC())).getBeanProvider(Clock.class)) {
            @Override
            public int runOnce() {
                calls.incrementAndGet();
                if (handled < 0) {
                    throw new IllegalStateException("db down for kim@example.com");
                }
                return handled;
            }
        };
    }

    private static final AtomicInteger FULFILLMENT_CALLS = new AtomicInteger();

    private static GroupBuyFulfillmentWorker fulfillment() {
        return new GroupBuyFulfillmentWorker(null, null, null) {
            @Override
            public int runOnce() {
                FULFILLMENT_CALLS.incrementAndGet();
                return 3;
            }
        };
    }

    private static final AtomicInteger DEADLINE_CALLS = new AtomicInteger();

    /** 기한 점검(2b-4 — 1시간) — 한 바퀴의 일은 shared GroupBuyNotificationsTest 가 본다 */
    private static com.community.groupbuy.service.GroupBuyDeadlineWatch deadline() {
        return new com.community.groupbuy.service.GroupBuyDeadlineWatch(null, null, null, null, null, null, null) {
            @Override
            public Result runOnce() {
                DEADLINE_CALLS.incrementAndGet();
                return new Result(2, 5, 1);
            }
        };
    }

    private static GroupBuyRefundWorker refund(AtomicInteger calls, int handled) {
        return new GroupBuyRefundWorker(null, null, null, null) {
            @Override
            public int runOnce() {
                calls.incrementAndGet();
                return handled;
            }
        };
    }

    @Test
    void 배치를_끈_서버는_두_워커_모두_돌지_않는다() {
        jdbc.update("DELETE FROM worker_heartbeats WHERE worker_key IN ('groupbuy-state', 'groupbuy-refund')");
        AtomicInteger calls = new AtomicInteger();
        GroupBuyStateScheduler scheduler = new GroupBuyStateScheduler(properties(false), state(calls, 1), refund(calls, 1), fulfillment(), deadline(),
                new WorkerHeartbeats(dataSource, 921, Duration.ZERO, Clock.systemUTC()), new BatchLockService(dataSource), ALL_ON);
        assertThat(scheduler.stateTick()).isEqualTo(-1);
        assertThat(scheduler.refundTick()).isEqualTo(-1);
        assertThat(scheduler.fulfillmentTick()).isEqualTo(-1);
        assertThat(calls.get()).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM worker_heartbeats WHERE worker_key IN ('groupbuy-state', 'groupbuy-refund')", Integer.class)).isZero();
    }

    @Test
    void 배치를_켠_서버는_따로_돌고_각자_워커_기록을_남긴다() {
        AtomicInteger stateCalls = new AtomicInteger();
        AtomicInteger refundCalls = new AtomicInteger();
        GroupBuyStateScheduler scheduler = new GroupBuyStateScheduler(properties(true), state(stateCalls, 4), refund(refundCalls, 7), fulfillment(), deadline(),
                new WorkerHeartbeats(dataSource, 922, Duration.ZERO, Clock.systemUTC()), new BatchLockService(dataSource), ALL_ON);
        assertThat(scheduler.stateTick()).isEqualTo(4);
        assertThat(scheduler.refundTick()).isEqualTo(7);
        assertThat(scheduler.fulfillmentTick()).as("발송·요청 워커(2b-3)").isEqualTo(3);
        assertThat(stateCalls.get()).isEqualTo(1);
        assertThat(refundCalls.get()).isEqualTo(1);
        assertThat(((Number) jdbc.queryForMap("SELECT last_count FROM worker_heartbeats WHERE worker_key = 'groupbuy-state'").get("last_count")).longValue()).isEqualTo(4);
        assertThat(((Number) jdbc.queryForMap("SELECT last_count FROM worker_heartbeats WHERE worker_key = 'groupbuy-refund'").get("last_count")).longValue()).isEqualTo(7);
    }

    @Test
    void 상태_워커가_실패하면_가린_오류를_남기고_환불_워커는_그대로_돈다() {
        AtomicInteger calls = new AtomicInteger();
        GroupBuyStateScheduler scheduler = new GroupBuyStateScheduler(properties(true), state(calls, -1), refund(calls, 2), fulfillment(), deadline(),
                new WorkerHeartbeats(dataSource, 923, Duration.ZERO, Clock.systemUTC()), new BatchLockService(dataSource), ALL_ON);
        assertThat(scheduler.stateTick()).isZero();
        assertThat(scheduler.refundTick()).isEqualTo(2);
        String error = jdbc.queryForObject("SELECT last_error FROM worker_heartbeats WHERE worker_key = 'groupbuy-state'", String.class);
        assertThat(error).contains("IllegalStateException").doesNotContain("kim@example.com");
    }

    @Test
    void 다른_관리자_서버가_그_워커의_잠금을_쥐고_있으면_그_바퀴를_건너뛰고_다른_워커는_돈다() {
        jdbc.update("DELETE FROM worker_heartbeats WHERE worker_key IN ('groupbuy-state', 'groupbuy-refund')");
        AtomicInteger stateCalls = new AtomicInteger();
        AtomicInteger refundCalls = new AtomicInteger();
        BatchLockService locks = new BatchLockService(dataSource);
        GroupBuyStateScheduler scheduler = new GroupBuyStateScheduler(properties(true), state(stateCalls, 4), refund(refundCalls, 7), fulfillment(), deadline(),
                new WorkerHeartbeats(dataSource, 926, Duration.ZERO, Clock.systemUTC()), locks, ALL_ON);
        try (BatchLockService.BatchLock other = locks.tryAcquire(GroupBuyStateWorker.WORKER_KEY).orElseThrow()) {
            assertThat(scheduler.stateTick()).as("다른 서버가 상태 워커를 돌리는 중").isEqualTo(-1);
            assertThat(scheduler.refundTick()).as("잠금은 워커마다 따로").isEqualTo(7);
        }
        assertThat(stateCalls.get()).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM worker_heartbeats WHERE worker_key = 'groupbuy-state'", Integer.class)).as("건너뛴 바퀴는 기록하지 않는다").isZero();
        assertThat(scheduler.stateTick()).as("잠금이 풀리면 돈다").isEqualTo(4);
        assertThat(stateCalls.get()).isEqualTo(1);
    }

    @Test
    void 기한_점검은_배치를_켠_서버만_돌고_한_바퀴의_알린_수를_워커_기록에_남긴다() {
        jdbc.update("DELETE FROM worker_heartbeats WHERE worker_key = ?", com.community.groupbuy.service.GroupBuyDeadlineWatch.WORKER_KEY);
        int before = DEADLINE_CALLS.get();
        GroupBuyStateScheduler off = new GroupBuyStateScheduler(properties(false), state(new AtomicInteger(), 1), refund(new AtomicInteger(), 1), fulfillment(), deadline(),
                new WorkerHeartbeats(dataSource, 924, Duration.ZERO, Clock.systemUTC()), new BatchLockService(dataSource), ALL_ON);
        assertThat(off.deadlineTick()).isEqualTo(-1);
        assertThat(DEADLINE_CALLS.get()).isEqualTo(before);
        GroupBuyStateScheduler on = new GroupBuyStateScheduler(properties(true), state(new AtomicInteger(), 1), refund(new AtomicInteger(), 1), fulfillment(), deadline(),
                new WorkerHeartbeats(dataSource, 925, Duration.ZERO, Clock.systemUTC()), new BatchLockService(dataSource), ALL_ON);
        assertThat(on.deadlineTick()).as("요청 경고 2 + 발송 기한 1건 + 마감 임박 1").isEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM worker_heartbeats WHERE worker_key = ?", Integer.class,
                com.community.groupbuy.service.GroupBuyDeadlineWatch.WORKER_KEY)).isEqualTo(1);
    }

    @Test
    void 상시_작업_스위치는_워커마다_따로다_꺼진_워커는_건너뛰고_기록도_없으며_다시_켜면_돈다() {
        jdbc.update("DELETE FROM worker_heartbeats WHERE worker_key IN ('groupbuy-state', 'groupbuy-refund')");
        AtomicInteger stateCalls = new AtomicInteger();
        AtomicInteger refundCalls = new AtomicInteger();
        java.util.concurrent.atomic.AtomicBoolean stateOn = new java.util.concurrent.atomic.AtomicBoolean(false);
        WorkerSwitches switches = new WorkerSwitches(() -> Map.of(GroupBuyStateWorker.WORKER_KEY, stateOn.get()), Duration.ZERO, Clock.systemUTC());
        GroupBuyStateScheduler scheduler = new GroupBuyStateScheduler(properties(true), state(stateCalls, 4), refund(refundCalls, 7), fulfillment(), deadline(),
                new WorkerHeartbeats(dataSource, 927, Duration.ZERO, Clock.systemUTC()), new BatchLockService(dataSource), switches);

        assertThat(scheduler.stateTick()).as("상태 워커가 꺼짐").isEqualTo(-1);
        assertThat(scheduler.refundTick()).as("줄이 없는 환불 워커는 켜짐").isEqualTo(7);
        assertThat(stateCalls.get()).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM worker_heartbeats WHERE worker_key = 'groupbuy-state'", Integer.class)).as("꺼진 바퀴는 기록하지 않는다").isZero();

        stateOn.set(true);
        assertThat(scheduler.stateTick()).as("다시 켜면 돈다").isEqualTo(4);
        assertThat(stateCalls.get()).isEqualTo(1);
        assertThat(((Number) jdbc.queryForMap("SELECT last_count FROM worker_heartbeats WHERE worker_key = 'groupbuy-state'").get("last_count")).longValue()).isEqualTo(4);
    }
}
