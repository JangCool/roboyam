package com.community.batch.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.community.admin.AdminApplication;
import com.community.audit.dto.AuditActions;
import com.community.batch.config.BatchProperties;
import com.community.batch.core.WorkerHeartbeats;
import com.community.batch.dto.request.WorkerBulkToggleRequest;
import com.community.batch.dto.response.WorkerBulkResultView;
import com.community.batch.dto.response.WorkerJobView;
import com.community.batch.exception.WorkerJobNotFoundException;
import com.community.groupbuy.service.GroupBuyDeadlineWatch;
import com.community.hotdeal.service.HotdealUrlDraftWorker;
import com.community.mail.outbox.dto.MailOutboxPolicy;
import com.community.mail.outbox.dto.OutboxDelivery;
import com.community.mail.outbox.repository.master.MailOutboxStore;
import com.community.mail.outbox.service.MailOutboxWorker;
import com.community.notification.service.BatchRunWatcher;
import com.community.payment.config.PaymentProperties;
import com.community.payment.service.PaymentCancelWorker;
import com.community.permission.dto.AdminActor;
import com.community.stock.service.StockLiveCollector;
import com.community.testsupport.AuditLogQuery;
import com.community.testsupport.CommerceTestDatabase;
import com.community.testsupport.OperatorFixture;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * 상시 작업 켜기·끄기(docs/features/batch-workers-contract.md) — 관리자 앱 문맥 그대로(JPA 매핑·메시지 번들·감사) 실제 PostgreSQL(커머스 시험 DB)에서 본다.
 *
 * <ul>
 *   <li>(a) 꺼진 작업은 스케줄러 바퀴가 일을 하지 않고(메일 보내기·결제 취소 다시 시도), 다시 켜면 돈다 — 이 서버에서 바꾸면 스위치 사본을 바로 버린다.</li>
 *   <li>(b) 업무·배치 기반 작업을 이유 없이 끄면 400 {@code fields.reason}, 콘텐츠 작업은 이유 없이 꺼진다. 켜면 이유를 지운다. 감사 {@code WORKER_TOGGLE}.</li>
 *   <li>(c) 목록의 상태 판정(꺼짐 &gt; 기록 없음 &gt; 멈춤 &gt; 정상)과 실제 주기 설정값.</li>
 *   <li>(d) 일괄 켜기·끄기의 done·failed·jobs.</li>
 * </ul>
 * 이 서버는 배치를 끈 채(irobit.batch.enabled=false) 띄워 문맥의 스케줄러가 표를 건드리지 않게 하고, 바퀴는 시험이 만든 스케줄러로 직접 돌린다. 끝나면 스위치를 모두 켠다.
 */
@SpringBootTest(classes = AdminApplication.class, webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class WorkerJobSwitchTest {

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        CommerceTestDatabase.migrated("admin");
        registry.add("spring.datasource.url", CommerceTestDatabase::jdbcUrl);
        registry.add("spring.datasource.username", CommerceTestDatabase::username);
        registry.add("spring.datasource.password", CommerceTestDatabase::password);
        registry.add("irobit.batch.enabled", () -> "false");
        registry.add("irobit.notification.watcher-enabled", () -> "false");
    }

    @Autowired
    private WorkerJobAdminService service;

    @Autowired
    private WorkerJobBulkService bulk;

    @Autowired
    private WorkerJobQueryService queries;

    @Autowired
    private WorkerSwitches switches;

    @Autowired
    private WorkerHeartbeats heartbeats;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private SnowflakeIdGenerator ids;

    @Autowired
    private ApplicationContext context;

    @AfterEach
    void allOn() {
        jdbc.update("UPDATE worker_switches SET enabled = true, reason = NULL");
        switches.invalidate();
    }

    private AdminActor operator() {
        long id = ids.nextId();
        String name = "상시" + (id % 100_000_000L);
        new OperatorFixture(context).operator(id, "worker" + id + "@test.invalid", name, "x");
        return new AdminActor(id, name, "worker" + id + "@test.invalid", true, Set.of(), "127.0.0.1");
    }

    private static BatchProperties batchOn() {
        return new BatchProperties(true, "Asia/Seoul", 30, 60, 4, 2000, 120, 30);
    }

    private static Map<String, WorkerJobView> byKey(List<WorkerJobView> jobs) {
        return jobs.stream().collect(Collectors.toMap(WorkerJobView::key, Function.identity()));
    }

    // ── (a) 꺼진 작업은 바퀴가 일을 하지 않고, 다시 켜면 돈다 ─────────────────────────

    @Test
    void 메일_보내기를_끄면_바퀴가_대기열을_읽지_않고_다시_켜면_돈다() {
        AtomicInteger calls = new AtomicInteger();
        MailOutboxWorker worker = new MailOutboxWorker(new MailOutboxStore(dataSource), (userId, kind, variables) -> OutboxDelivery.sent(null), MailOutboxPolicy.DEFAULTS,
                931, Clock.systemUTC()) {
            @Override
            public int runOnce() {
                calls.incrementAndGet();
                return 2;
            }
        };
        MailOutboxScheduler scheduler = new MailOutboxScheduler(batchOn(), worker, heartbeats, switches);
        AdminActor actor = operator();

        service.toggle(actor, MailOutboxWorker.WORKER_KEY, false, "메일 서버 점검");
        assertThat(scheduler.tick()).as("꺼짐 — 이 서버에서 바꿨으니 사본을 기다리지 않는다").isEqualTo(-1);
        assertThat(calls.get()).isZero();

        service.toggle(actor, MailOutboxWorker.WORKER_KEY, true, null);
        assertThat(scheduler.tick()).as("다시 켜면 돈다").isEqualTo(2);
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void 결제_취소_다시_시도를_끄면_바퀴가_일을_하지_않고_다시_켜면_돈다() {
        AtomicInteger calls = new AtomicInteger();
        PaymentCancelWorker worker = new PaymentCancelWorker(null, null, PaymentProperties.DEFAULTS, duration -> {
        }, Clock.systemUTC()) {
            @Override
            public int runOnce() {
                calls.incrementAndGet();
                return 3;
            }
        };
        PaymentCancelScheduler scheduler = new PaymentCancelScheduler(batchOn(), worker, heartbeats, switches);
        AdminActor actor = operator();

        WorkerBulkResultView off = bulk.toggle(actor, new WorkerBulkToggleRequest(List.of(PaymentCancelWorker.WORKER_KEY), false, "PG 점검"));
        assertThat(off.done()).containsExactly(PaymentCancelWorker.WORKER_KEY);
        assertThat(scheduler.tick()).isEqualTo(-1);
        assertThat(calls.get()).isZero();

        bulk.toggle(actor, new WorkerBulkToggleRequest(List.of(PaymentCancelWorker.WORKER_KEY), true, null));
        assertThat(scheduler.tick()).isEqualTo(3);
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void 다른_서버가_끈_것은_사본_시간_안에_따라온다() {
        AtomicInteger calls = new AtomicInteger();
        PaymentCancelWorker worker = new PaymentCancelWorker(null, null, PaymentProperties.DEFAULTS, duration -> {
        }, Clock.systemUTC()) {
            @Override
            public int runOnce() {
                return calls.incrementAndGet();
            }
        };
        // 다른 관리자 서버의 사본 — 같은 표를 읽지만 이 서버의 켜고 끄기가 버려 주지 않는다(사본 시간 0 이면 바퀴마다 읽는다)
        WorkerSwitchesProbe other = new WorkerSwitchesProbe(jdbc);
        PaymentCancelScheduler scheduler = new PaymentCancelScheduler(batchOn(), worker, heartbeats, other.switches());
        assertThat(scheduler.tick()).isEqualTo(1);
        service.toggle(operator(), PaymentCancelWorker.WORKER_KEY, false, "PG 점검");
        assertThat(scheduler.tick()).as("다른 서버도 표를 다시 읽으면 꺼진다").isEqualTo(-1);
        assertThat(calls.get()).isEqualTo(1);
    }

    /** 다른 서버 흉내 — 표를 바퀴마다 직접 읽는 사본 */
    private record WorkerSwitchesProbe(JdbcTemplate jdbc) {
        WorkerSwitches switches() {
            return new WorkerSwitches(() -> jdbc.query("SELECT worker_key, enabled FROM worker_switches", rs -> {
                Map<String, Boolean> map = new java.util.HashMap<>();
                while (rs.next()) {
                    map.put(rs.getString(1), rs.getBoolean(2));
                }
                return map;
            }), Duration.ZERO, Clock.systemUTC());
        }
    }

    // ── (b) 이유 규칙 · 감사 ───────────────────────────────────────────────

    @Test
    void 업무_작업을_이유_없이_끄면_400_reason_이고_아무것도_바뀌지_않는다() {
        AdminActor actor = operator();
        assertThatThrownBy(() -> service.toggle(actor, MailOutboxWorker.WORKER_KEY, false, null))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getFields()).containsOnlyKeys("reason"));
        assertThatThrownBy(() -> service.toggle(actor, PaymentCancelWorker.WORKER_KEY, false, "   "))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getFields().get("reason").key()).isEqualTo("worker.reason.required"));
        assertThatThrownBy(() -> service.toggle(actor, BatchRequestPoller.WORKER_KEY, false, ""))
                .as("배치 기반 작업도 이유가 필요하다").isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> service.toggle(actor, MailOutboxWorker.WORKER_KEY, false, "가".repeat(201)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getFields().get("reason").key()).isEqualTo("worker.reason.size"));
        assertThatThrownBy(() -> service.toggle(actor, MailOutboxWorker.WORKER_KEY, null, "x"))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getFields()).containsOnlyKeys("enabled"));
        assertThatThrownBy(() -> service.toggle(actor, "no-such-worker", false, "x")).isInstanceOf(WorkerJobNotFoundException.class);

        Map<String, WorkerJobView> jobs = byKey(queries.list());
        assertThat(jobs.get(MailOutboxWorker.WORKER_KEY).enabled()).isTrue();
        assertThat(jobs.get(PaymentCancelWorker.WORKER_KEY).enabled()).isTrue();
        assertThat(new AuditLogQuery(context).where().actor(actor.operatorId()).action(AuditActions.WORKER_TOGGLE).count()).isZero();
    }

    @Test
    void 콘텐츠_작업은_이유_없이_꺼지고_켜면_이유를_지운다_바뀐_때만_감사를_남긴다() {
        AdminActor actor = operator();
        Map<String, WorkerJobView> off = byKey(service.toggle(actor, StockLiveCollector.WORKER_KEY, false, null));
        WorkerJobView stock = off.get(StockLiveCollector.WORKER_KEY);
        assertThat(stock.enabled()).isFalse();
        assertThat(stock.state()).isEqualTo(WorkerJobQueryService.OFF);
        assertThat(stock.disabledBy()).isEqualTo(actor.operatorName());
        assertThat(stock.disabledAt()).isNotNull();
        assertThat(stock.disabledReason()).isNull();

        service.toggle(actor, StockLiveCollector.WORKER_KEY, false, null); // 이미 꺼짐 — 바뀌지 않는다
        WorkerJobView mail = byKey(service.toggle(actor, MailOutboxWorker.WORKER_KEY, false, "  메일 서버 점검  ")).get(MailOutboxWorker.WORKER_KEY);
        assertThat(mail.disabledReason()).as("앞뒤 공백을 걷는다").isEqualTo("메일 서버 점검");

        WorkerJobView on = byKey(service.toggle(actor, MailOutboxWorker.WORKER_KEY, true, "켤 때 이유는 받지 않는다")).get(MailOutboxWorker.WORKER_KEY);
        assertThat(on.enabled()).isTrue();
        assertThat(on.disabledReason()).isNull();
        assertThat(on.disabledBy()).isNull();
        assertThat(on.disabledAt()).isNull();
        assertThat(jdbc.queryForObject("SELECT reason FROM worker_switches WHERE worker_key = ?", String.class, MailOutboxWorker.WORKER_KEY)).isNull();

        AuditLogQuery audit = new AuditLogQuery(context);
        assertThat(audit.where().actor(actor.operatorId()).action(AuditActions.WORKER_TOGGLE).count()).as("주식 끄기 · 메일 끄기 · 메일 켜기(이미 꺼진 주식 끄기는 없음)").isEqualTo(3);
        assertThat(audit.where().actor(actor.operatorId()).action(AuditActions.WORKER_TOGGLE).targetType("WORKER").target(MailOutboxWorker.WORKER_KEY)
                .detailContains("메일 서버 점검").count()).isEqualTo(1);
    }


    // ── (c) 목록·상태 판정 ─────────────────────────────────────────────────

    @Test
    void 상태_판정은_꺼짐_기록없음_멈춤_정상_차례다() {
        Instant now = Instant.parse("2026-12-16T03:00:00Z");
        assertThat(WorkerJobQueryService.state(false, now, 30, 30, now)).isEqualTo(WorkerJobQueryService.OFF);
        assertThat(WorkerJobQueryService.state(false, null, 30, 30, now)).as("꺼짐이 기록 없음보다 앞").isEqualTo(WorkerJobQueryService.OFF);
        assertThat(WorkerJobQueryService.state(true, null, 30, 30, now)).isEqualTo(WorkerJobQueryService.NO_RECORD);
        // 2초 작업도 기록 간격(30초)으로 잰다 — 3 × 30 = 90초
        assertThat(WorkerJobQueryService.state(true, now.minusSeconds(90), 2, 30, now)).isEqualTo(WorkerJobQueryService.OK);
        assertThat(WorkerJobQueryService.state(true, now.minusSeconds(91), 2, 30, now)).isEqualTo(WorkerJobQueryService.STALLED);
        // 1시간 작업은 3시간
        assertThat(WorkerJobQueryService.state(true, now.minus(Duration.ofHours(3)), 3600, 30, now)).isEqualTo(WorkerJobQueryService.OK);
        assertThat(WorkerJobQueryService.state(true, now.minus(Duration.ofHours(3)).minusSeconds(1), 3600, 30, now)).isEqualTo(WorkerJobQueryService.STALLED);
    }

    @Test
    void 목록은_카탈로그_차례로_13개이고_실제_주기와_워커_기록으로_상태를_낸다() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        String ok = StockLiveCollector.WORKER_KEY;
        String stalled = GroupBuyDeadlineWatch.WORKER_KEY;
        String noRecord = HotdealUrlDraftWorker.LOCK_KEY;
        upsertBeat(ok, now, 15, null, null);
        upsertBeat(stalled, now.minus(Duration.ofDays(10)), 0, "IllegalStateException: db down", now.minus(Duration.ofDays(9)));
        jdbc.update("DELETE FROM worker_heartbeats WHERE worker_key = ?", noRecord);
        AdminActor actor = operator();
        service.toggle(actor, MailOutboxWorker.WORKER_KEY, false, "점검");

        List<WorkerJobView> jobs = queries.list();
        assertThat(jobs).extracting(WorkerJobView::key).containsExactlyElementsOf(Arrays.stream(WorkerCatalog.values()).map(WorkerCatalog::key).toList());
        assertThat(jobs).hasSize(13);
        Map<String, WorkerJobView> map = byKey(jobs);

        assertThat(map.get(ok).state()).isEqualTo(WorkerJobQueryService.OK);
        assertThat(map.get(ok).lastCount()).isEqualTo(15L);
        assertThat(map.get(ok).nodeId()).isEqualTo(941);
        assertThat(map.get(ok).group()).isEqualTo("CONTENT");
        assertThat(map.get(stalled).state()).isEqualTo(WorkerJobQueryService.STALLED);
        assertThat(map.get(stalled).lastError()).contains("IllegalStateException");
        assertThat(map.get(stalled).lastErrorAt()).isNotNull();
        assertThat(map.get(stalled).intervalSeconds()).as("기한 점검 1시간").isEqualTo(3600);
        assertThat(map.get(noRecord).state()).isEqualTo(WorkerJobQueryService.NO_RECORD);
        assertThat(map.get(MailOutboxWorker.WORKER_KEY).state()).isEqualTo(WorkerJobQueryService.OFF);
        assertThat(map.get(MailOutboxWorker.WORKER_KEY).disabledReason()).isEqualTo("점검");
        assertThat(map.get(MailOutboxWorker.WORKER_KEY).group()).isEqualTo("BUSINESS");
        assertThat(map.get(BatchRequestPoller.WORKER_KEY).intervalSeconds()).as("설정 파일의 2초").isEqualTo(2);
        assertThat(map.get(BatchRequestPoller.WORKER_KEY).group()).isEqualTo("INFRA");
        assertThat(map.get(BatchRunWatcher.WORKER_KEY).intervalSeconds()).as("초 단위 설정").isEqualTo(30);
        assertThat(jobs).allSatisfy(job -> {
            assertThat(job.name()).isNotBlank().doesNotStartWith("worker.job.");
            assertThat(job.description()).isNotBlank().doesNotStartWith("worker.job.");
            assertThat(job.warn()).isNotBlank().doesNotStartWith("worker.job.");
        });
    }


    private void upsertBeat(String key, Instant lastSuccess, long count, String error, Instant errorAt) {
        jdbc.update("INSERT INTO worker_heartbeats (worker_key, node_id, last_success_at, last_count, last_error, last_error_at, updated_at) VALUES (?, 941, ?, ?, ?, ?, now()) "
                        + "ON CONFLICT (worker_key) DO UPDATE SET node_id = 941, last_success_at = EXCLUDED.last_success_at, last_count = EXCLUDED.last_count, "
                        + "last_error = EXCLUDED.last_error, last_error_at = EXCLUDED.last_error_at, updated_at = now()",
                key, Timestamp.from(lastSuccess), count, error, errorAt == null ? null : Timestamp.from(errorAt));
    }

    // ── (d) 일괄 ──────────────────────────────────────────────────────────

    @Test
    void 일괄_끄기는_작업마다_처리하고_없는_키는_failed_로_돌려준다() {
        AdminActor actor = operator();
        String stock = StockLiveCollector.WORKER_KEY;
        WorkerBulkResultView result = bulk.toggle(actor,
                new WorkerBulkToggleRequest(List.of(MailOutboxWorker.WORKER_KEY, stock, "no-such-worker", MailOutboxWorker.WORKER_KEY), false, "비상 점검"));
        assertThat(result.done()).as("요청 차례, 같은 키는 한 번").containsExactly(MailOutboxWorker.WORKER_KEY, stock);
        assertThat(result.failed()).containsExactly(new WorkerBulkResultView.Failure("no-such-worker", "WORKER_JOB_NOT_FOUND"));
        assertThat(result.jobs()).hasSize(13);
        Map<String, WorkerJobView> jobs = byKey(result.jobs());
        assertThat(jobs.get(MailOutboxWorker.WORKER_KEY).state()).isEqualTo(WorkerJobQueryService.OFF);
        assertThat(jobs.get(stock).disabledReason()).isEqualTo("비상 점검");

        WorkerBulkResultView on = bulk.toggle(actor, new WorkerBulkToggleRequest(List.of(MailOutboxWorker.WORKER_KEY, stock), true, null));
        assertThat(on.done()).containsExactly(MailOutboxWorker.WORKER_KEY, stock);
        assertThat(on.failed()).isEmpty();
        assertThat(byKey(on.jobs()).get(stock).enabled()).isTrue();
        assertThat(byKey(on.jobs()).get(stock).disabledReason()).isNull();
    }

    @Test
    void 일괄_끄기에_업무_작업이_하나라도_있으면_이유가_필요하고_콘텐츠만이면_없어도_된다() {
        AdminActor actor = operator();
        String stock = StockLiveCollector.WORKER_KEY;
        assertThatThrownBy(() -> bulk.toggle(actor, new WorkerBulkToggleRequest(List.of(stock, PaymentCancelWorker.WORKER_KEY), false, " ")))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getFields()).containsOnlyKeys("reason"));
        assertThat(byKey(queries.list()).get(stock).enabled()).as("검사에 걸리면 하나도 바꾸지 않는다").isTrue();

        WorkerBulkResultView content = bulk.toggle(actor, new WorkerBulkToggleRequest(List.of(stock, AiMemberScheduler.LOCK_KEY), false, null));
        assertThat(content.done()).containsExactly(stock, AiMemberScheduler.LOCK_KEY);
        assertThat(content.failed()).isEmpty();

        assertThatThrownBy(() -> bulk.toggle(actor, new WorkerBulkToggleRequest(List.of(), false, "x")))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getFields()).containsOnlyKeys("keys"));
        assertThatThrownBy(() -> bulk.toggle(actor, new WorkerBulkToggleRequest(List.of(stock), null, null)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getFields()).containsOnlyKeys("enabled"));
    }
}
