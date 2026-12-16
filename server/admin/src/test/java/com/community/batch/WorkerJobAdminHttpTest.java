package com.community.batch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.community.batch.service.WorkerSwitches;
import com.community.commerce.Commerce04AdminTestBase;
import com.community.permission.entity.Permission;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * 상시 작업 API 를 실제 HTTP(필터 체인·세션 로그인·CSRF·권한·JSON 직렬화)로 부른다 — docs/features/batch-workers-contract.md 「API 후보」. 응답 칸 이름·시각 형식은 화면 타입
 * {@code apps/admin-web/app/composables/batch/api/useWorkerJobApi.types.ts}({@code WorkerJobView}·{@code WorkerJobBulkResult})와 같아야 한다. 실제 PostgreSQL(커머스 시험 DB).
 * 끝나면 스위치를 모두 켠다(DB 를 다른 시험과 같이 쓴다).
 */
class WorkerJobAdminHttpTest extends Commerce04AdminTestBase {

    /** 화면 타입 WorkerJobView 의 칸(null 도 칸으로 나온다) */
    private static final List<String> VIEW_FIELDS = List.of("key", "name", "description", "warn", "group", "intervalSeconds", "enabled", "disabledAt", "disabledBy",
            "disabledReason", "lastSuccessAt", "lastCount", "lastErrorAt", "lastError", "nodeId", "state");

    /** 배치 API 와 같은 UTC ISO 시각(Instant) */
    private static final Pattern ISO_UTC = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z$");

    private static final String MAIL = "mail-outbox";
    private static final String STOCK = "stock-live";

    @Autowired
    private WorkerSwitches switches;

    @AfterEach
    void allOn() {
        jdbc.update("UPDATE worker_switches SET enabled = true, reason = NULL");
        switches.invalidate();
    }

    private static Map<String, Object> job(String body, String key) {
        List<Map<String, Object>> rows = JsonPath.read(body, "$.data[?(@.key == '" + key + "')]");
        assertThat(rows).hasSize(1);
        return rows.get(0);
    }

    private static Map<String, Object> bulkJob(String body, String key) {
        List<Map<String, Object>> rows = JsonPath.read(body, "$.data.jobs[?(@.key == '" + key + "')]");
        assertThat(rows).hasSize(1);
        return rows.get(0);
    }

    @Test
    void 권한_batch_read_로_목록을_보고_batch_manage_가_없으면_켜고_끄기가_403() throws Exception {
        Cookie none = login(operatorWith(Permission.MEMBER_READ));
        mvc.perform(get("/api/admin/worker-jobs").cookie(none)).andExpect(status().isForbidden());

        Cookie reader = login(operatorWith(Permission.BATCH_READ));
        mvc.perform(get("/api/admin/worker-jobs").cookie(reader)).andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(14));
        mvc.perform(withCsrf(put("/api/admin/worker-jobs/" + STOCK), reader).content("{\"enabled\":false}")).andExpect(status().isForbidden());
        mvc.perform(withCsrf(post("/api/admin/worker-jobs/bulk-toggle"), reader).content("{\"keys\":[\"" + STOCK + "\"],\"enabled\":false}"))
                .andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("SELECT enabled FROM worker_switches WHERE worker_key = ?", Boolean.class, STOCK)).as("403 이면 바뀌지 않는다").isTrue();
    }

    @Test
    void 목록_JSON_칸과_시각_형식이_화면_타입과_같다() throws Exception {
        Instant beat = Instant.now().minusSeconds(5).truncatedTo(ChronoUnit.MICROS);
        jdbc.update("INSERT INTO worker_heartbeats (worker_key, node_id, last_success_at, last_count, last_error, last_error_at, updated_at) VALUES (?, 951, ?, 7, ?, ?, now()) "
                        + "ON CONFLICT (worker_key) DO UPDATE SET node_id = 951, last_success_at = EXCLUDED.last_success_at, last_count = 7, last_error = EXCLUDED.last_error, "
                        + "last_error_at = EXCLUDED.last_error_at, updated_at = now()",
                STOCK, Timestamp.from(beat), "IllegalStateException: boom", Timestamp.from(beat.minusSeconds(60)));
        long managerId = operatorWith(Permission.BATCH_READ, Permission.BATCH_MANAGE);
        Cookie manager = login(managerId);
        String operator = operatorName(managerId);

        String body = mvc.perform(withCsrf(put("/api/admin/worker-jobs/" + MAIL), manager).header("Accept-Language", "ko")
                        .content("{\"enabled\":false,\"reason\":\"메일 서버 점검\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        List<Map<String, Object>> rows = JsonPath.read(body, "$.data");
        assertThat(rows).hasSize(14).allSatisfy(row -> assertThat(row.keySet()).containsExactlyInAnyOrderElementsOf(VIEW_FIELDS));

        Map<String, Object> mail = job(body, MAIL);
        assertThat(mail.get("name")).isEqualTo("메일 보내기");
        assertThat(mail.get("group")).isEqualTo("BUSINESS");
        assertThat(mail.get("enabled")).isEqualTo(false);
        assertThat(mail.get("state")).isEqualTo("OFF");
        assertThat(mail.get("intervalSeconds")).isEqualTo(30);
        assertThat(mail.get("disabledReason")).isEqualTo("메일 서버 점검");
        assertThat(mail.get("disabledBy")).isEqualTo(operator);
        assertThat((String) mail.get("disabledAt")).matches(ISO_UTC);

        Map<String, Object> stock = job(body, STOCK);
        assertThat(stock.get("group")).isEqualTo("CONTENT");
        assertThat(stock.get("enabled")).isEqualTo(true);
        assertThat(stock.get("state")).isEqualTo("OK");
        assertThat(stock.get("disabledAt")).isNull();
        assertThat(stock.get("disabledBy")).isNull();
        assertThat(stock.get("disabledReason")).isNull();
        assertThat((String) stock.get("lastSuccessAt")).matches(ISO_UTC);
        assertThat(Instant.parse((String) stock.get("lastSuccessAt"))).isEqualTo(beat);
        assertThat((String) stock.get("lastErrorAt")).matches(ISO_UTC);
        assertThat(stock.get("lastError")).isEqualTo("IllegalStateException: boom");
        assertThat(((Number) stock.get("lastCount")).longValue()).isEqualTo(7L);
        assertThat(stock.get("nodeId")).isEqualTo(951);

        // GET 도 같은 모양
        String list = mvc.perform(get("/api/admin/worker-jobs").cookie(manager)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<List<String>>read(list, "$.data[*].key")).startsWith(MAIL, "payment-cancel", "reward-event-runs").endsWith("batch-request-poller", "batch-run-watcher");
        assertThat(job(list, MAIL).get("state")).isEqualTo("OFF");
    }

    @Test
    void 업무_작업을_이유_없이_끄면_400_fields_reason_콘텐츠_작업은_이유_없이_꺼진다() throws Exception {
        Cookie manager = login(operatorWith(Permission.BATCH_READ, Permission.BATCH_MANAGE));
        mvc.perform(withCsrf(put("/api/admin/worker-jobs/" + MAIL), manager).header("Accept-Language", "ko").content("{\"enabled\":false}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("VALIDATION"))
                .andExpect(jsonPath("$.error.fields.reason").value("업무·배치 기반 작업을 끌 때는 이유를 적어 주세요."));
        mvc.perform(withCsrf(put("/api/admin/worker-jobs/" + MAIL), manager).header("Accept-Language", "ko").content("{\"enabled\":false,\"reason\":\"" + "가".repeat(201) + "\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.fields.reason").value("이유는 200자까지 적을 수 있어요."));
        mvc.perform(withCsrf(post("/api/admin/worker-jobs/bulk-toggle"), manager).header("Accept-Language", "ko")
                        .content("{\"keys\":[\"" + STOCK + "\",\"payment-cancel\"],\"enabled\":false,\"reason\":\"  \"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.fields.reason").exists());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM worker_switches WHERE enabled = false", Integer.class)).as("400 이면 하나도 바뀌지 않는다").isZero();

        String body = mvc.perform(withCsrf(put("/api/admin/worker-jobs/" + STOCK), manager).content("{\"enabled\":false}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(job(body, STOCK).get("state")).isEqualTo("OFF");
        assertThat(job(body, STOCK).get("disabledReason")).isNull();
    }

    @Test
    void 없는_키는_404_WORKER_JOB_NOT_FOUND_일괄에서는_failed_로() throws Exception {
        Cookie manager = login(operatorWith(Permission.BATCH_READ, Permission.BATCH_MANAGE));
        mvc.perform(withCsrf(put("/api/admin/worker-jobs/no-such-worker"), manager).header("Accept-Language", "ko").content("{\"enabled\":false,\"reason\":\"x\"}"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.error.code").value("WORKER_JOB_NOT_FOUND"))
                .andExpect(jsonPath("$.error.message").value("없는 상시 작업이에요."));

        String body = mvc.perform(withCsrf(post("/api/admin/worker-jobs/bulk-toggle"), manager)
                        .content("{\"keys\":[\"" + MAIL + "\",\"no-such-worker\",\"" + STOCK + "\"],\"enabled\":false,\"reason\":\"비상 점검\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<Map<String, Object>>read(body, "$.data").keySet()).containsExactlyInAnyOrder("jobs", "done", "failed");
        assertThat(JsonPath.<List<String>>read(body, "$.data.done")).containsExactly(MAIL, STOCK);
        assertThat(JsonPath.<List<Map<String, Object>>>read(body, "$.data.failed")).containsExactly(Map.of("key", "no-such-worker", "code", "WORKER_JOB_NOT_FOUND"));
        assertThat(JsonPath.<List<Object>>read(body, "$.data.jobs")).hasSize(14);
        assertThat(bulkJob(body, MAIL).get("state")).isEqualTo("OFF");
        assertThat(bulkJob(body, STOCK).get("disabledReason")).isEqualTo("비상 점검");

        String on = mvc.perform(withCsrf(post("/api/admin/worker-jobs/bulk-toggle"), manager).content("{\"keys\":[\"" + MAIL + "\",\"" + STOCK + "\"],\"enabled\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.failed.length()").value(0)).andReturn().getResponse().getContentAsString();
        assertThat(bulkJob(on, MAIL).get("enabled")).isEqualTo(true);
        assertThat(bulkJob(on, MAIL).get("disabledReason")).isNull();
        assertThat(auditLogs.where().action("WORKER_TOGGLE").targetType("WORKER").target(MAIL).detailContains("비상 점검").count()).isEqualTo(1);
    }
}
