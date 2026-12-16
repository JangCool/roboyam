package com.community.batch;

import static org.assertj.core.api.Assertions.assertThat;

import com.community.batch.core.BatchCatalog;
import com.community.testsupport.CommerceTestDatabase;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.Properties;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 메인 DB 파티션 조각 관리 DB 배치 {@code board-post-partitions}({@code R__batch_17}) — 배치 합치기(2026-12-16)로 옛 {@code deal-click-partitions}(R__batch_43)·
 * {@code ad-view-mark-cleanup}(R__batch_33)의 일을 대상 ②③ 으로 한다. 실제 PostgreSQL 에서 프로시저를 {@code CALL} 한다.
 * <ul>
 *   <li>광고 판정 표(V194 부터 한국 날짜 하루 파티션 — ad-contract 「공개 노출 목업」 확정 2026-11-01, site-analytics-contract 3단계 결정 ⑥): 오늘·내일·모레 조각을 미리 만들고,
 *       한국 날짜로 오늘·어제 조각은 남기고 2일 이상 지난 조각만 통째로 지운다.</li>
 *   <li>핫딜 클릭 판정 표(V193): 어제~모레 조각을 만들고 어제보다 앞선 조각을 지운다.</li>
 *   <li>한 대상이 실패해도 나머지 대상은 돈다 — 실행은 FAIL, 사유에 대상 이름이 붙는다.</li>
 *   <li>옛 두 배치의 정의 줄·설정 줄·프로시저는 V355 가 지웠고, 광고 보관 일수는 합친 배치의 설정값({@code ad_view_retention_days}, 2)이다.</li>
 * </ul>
 */
class PartitionUpkeepBatchTest {

    private static final String JOB = "board-post-partitions";
    private static final DateTimeFormatter PART = DateTimeFormatter.ofPattern("yyyyMMdd");

    private static JdbcTemplate jdbc;

    @BeforeAll
    static void database() {
        DataSource dataSource = CommerceTestDatabase.migrated();
        jdbc = new JdbcTemplate(dataSource);
    }

    private static LocalDate today() {
        return LocalDate.now(ZoneId.of("Asia/Seoul"));
    }

    /** 그 날 광고 판정 조각을 만들고(지난날 조각은 배치가 만들지 않는다) 한 줄 넣는다 */
    private void mark(String hash, int daysAgo) {
        jdbc.queryForObject("SELECT ad_ensure_view_mark_partitions((now() AT TIME ZONE 'Asia/Seoul')::date - ?)", Integer.class, daysAgo);
        jdbc.update("INSERT INTO ad_view_marks (day, visitor_hash, kind, application_id, version, placement) "
                + "VALUES ((now() AT TIME ZONE 'Asia/Seoul')::date - ?, ?, 'I', 1, 1, 'HOME')", daysAgo, hash);
    }

    private boolean exists(String hash) {
        return jdbc.queryForObject("SELECT count(*) FROM ad_view_marks WHERE visitor_hash = ?", Integer.class, hash) > 0;
    }

    private boolean adPartition(LocalDate day) {
        return relation("ad_view_marks_" + day.format(PART));
    }

    private boolean dealPartition(LocalDate day) {
        return relation("deal_click_daily_" + day.format(PART));
    }

    private boolean relation(String name) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT to_regclass(?) IS NOT NULL", Boolean.class, name));
    }

    private static String hash(String tag) {
        return (tag + "0".repeat(64)).substring(0, 64);
    }

    private Map<String, Object> lastRun() {
        return jdbc.queryForMap("SELECT status, message_key, message_args, error_message FROM batch_runs WHERE job_key = ? ORDER BY started_at DESC, id DESC LIMIT 1",
                JOB);
    }

    @Test
    void 카탈로그는_DB_배치_하나이고_매일_00시_20분_옛_두_배치의_흔적은_없다() throws Exception {
        assertThat(BatchCatalog.ofKey(JOB)).isEqualTo(BatchCatalog.BOARD_POST_PARTITIONS);
        assertThat(BatchCatalog.BOARD_POST_PARTITIONS.isJava()).isFalse();
        assertThat(BatchCatalog.BOARD_POST_PARTITIONS.procedureName()).isEqualTo("batch_board_post_partitions");
        assertThat(BatchCatalog.ofKey("deal-click-partitions")).as("옛 키").isNull();
        assertThat(BatchCatalog.ofKey("ad-view-mark-cleanup")).as("옛 키").isNull();
        Map<String, Object> defined = jdbc.queryForMap("SELECT procedure_name, kst_hour, kst_minute, cadence FROM batch_db_jobs WHERE job_key = ?", JOB);
        assertThat(((Number) defined.get("kst_hour")).intValue()).isZero();
        assertThat(((Number) defined.get("kst_minute")).intValue()).isEqualTo(20);
        assertThat(defined.get("cadence")).isEqualTo("DAILY");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM batch_db_jobs WHERE job_key IN ('deal-click-partitions', 'ad-view-mark-cleanup')", Integer.class))
                .as("정의 줄이 남으면 관리자 서버가 뜰 때 다시 등록한다").isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM pg_proc WHERE proname IN ('batch_deal_click_partitions', 'batch_ad_view_mark_cleanup')", Integer.class))
                .as("옛 프로시저").isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM batch_params WHERE job_key IN ('deal-click-partitions', 'ad-view-mark-cleanup')", Integer.class))
                .as("옛 설정 줄").isZero();
        assertThat(jdbc.queryForObject("SELECT param_value FROM batch_params WHERE job_key = ? AND param_key = 'ad_view_retention_days'", Long.class, JOB)).isEqualTo(2L);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM pg_proc WHERE proname IN ('deal_ensure_click_partitions', 'deal_drop_old_click_partitions', "
                + "'ad_ensure_view_mark_partitions', 'ad_drop_old_view_mark_partitions')", Integer.class)).as("앱도 부르는 조각 함수는 그대로").isEqualTo(4);
        for (String lang : new String[] {"ko", "en"}) {
            Properties bundle = new Properties();
            try (var in = new java.io.InputStreamReader(PartitionUpkeepBatchTest.class.getResourceAsStream("/messages/messages_" + lang + ".properties"),
                    java.nio.charset.StandardCharsets.UTF_8)) {
                bundle.load(in);
            }
            // 옛 결과 키는 지난 실행 기록이 읽으므로 남긴다
            assertThat(bundle).containsKeys("batch.job." + JOB + ".name", "batch.job." + JOB + ".desc", "batch.result.partitionUpkeep", "batch.result.partitionUpkeep.none",
                    "batch.result.boardPostPartitions", "batch.result.adViewMarkCleanup", "batch.result.adViewMarkPartitions", "batch.result.adViewMarkPartitions.none",
                    "batch.result.dealClickPartitions", "batch.result.dealClickPartitions.none");
            assertThat(bundle).doesNotContainKeys("batch.job.deal-click-partitions.name", "batch.job.ad-view-mark-cleanup.name");
        }
    }

    @Test
    void 판정_표는_한국_날짜_하루_범위_파티션이다() {
        assertThat(jdbc.queryForObject("SELECT relkind::text FROM pg_class WHERE oid = 'ad_view_marks'::regclass", String.class)).isEqualTo("p");
        assertThat(jdbc.queryForObject("SELECT pg_get_partkeydef('ad_view_marks'::regclass)", String.class)).isEqualTo("RANGE (day)");
        assertThat(jdbc.queryForObject("SELECT relkind::text FROM pg_class WHERE oid = 'deal_click_daily'::regclass", String.class)).isEqualTo("p");
    }

    @Test
    void 한_번에_광고_판정과_클릭_판정_조각을_만들고_지난_조각을_지우며_요약에_대상별_건수를_남긴다() {
        String tag = Long.toString(System.nanoTime(), 16);
        String today = hash("a" + tag);
        String yesterday = hash("b" + tag);
        String twoDays = hash("c" + tag);
        String old = hash("d" + tag);
        mark(today, 0);
        mark(yesterday, 1);
        mark(twoDays, 2);
        mark(old, 10);
        LocalDate d = today();
        jdbc.queryForObject("SELECT deal_ensure_click_partitions(?::date)", Integer.class, d.minusDays(5));

        jdbc.execute("CALL batch_board_post_partitions('MANUAL', NULL, NULL)");

        assertThat(exists(today)).isTrue();
        assertThat(exists(yesterday)).isTrue();
        assertThat(exists(twoDays)).isFalse();
        assertThat(exists(old)).isFalse();
        assertThat(adPartition(d.minusDays(10))).isFalse();
        assertThat(adPartition(d.minusDays(2))).isFalse();
        assertThat(adPartition(d.minusDays(1))).isTrue();
        assertThat(adPartition(d)).isTrue();
        assertThat(adPartition(d.plusDays(2))).isTrue();
        assertThat(dealPartition(d.minusDays(5))).as("어제보다 앞선 클릭 판정 조각").isFalse();
        assertThat(dealPartition(d.minusDays(1))).isTrue();
        assertThat(dealPartition(d.plusDays(2))).isTrue();
        Map<String, Object> run = lastRun();
        assertThat(run.get("status")).isEqualTo("OK");
        assertThat(run.get("message_key")).isEqualTo("batch.result.partitionUpkeep");
        // 인자: 글 조각 · 클릭 만듦 · 클릭 지움 · 광고 만듦 · 광고 지움 · 앞 개월 · 광고 보관 일수 — 시험 DB 를 같이 쓰므로 지운 수는 「적어도」로 본다
        String[] args = jdbc.queryForObject("SELECT message_args FROM batch_runs WHERE job_key = ? ORDER BY started_at DESC, id DESC LIMIT 1", String.class, JOB)
                .replaceAll("[\\[\\]\"]", "").split(",");
        assertThat(args).hasSize(7);
        assertThat(Long.parseLong(args[2].trim())).as("클릭 판정 조각을 지운 수").isGreaterThanOrEqualTo(1);
        assertThat(Long.parseLong(args[4].trim())).as("광고 판정 조각을 지운 수").isGreaterThanOrEqualTo(2);
        assertThat(args[5].trim()).isEqualTo("6");
        assertThat(args[6].trim()).isEqualTo("2");
    }

    @Test
    void 한_대상이_실패해도_다른_대상은_돌고_실행은_대상_이름을_붙여_FAIL_로_남는다() {
        LocalDate d = today();
        LocalDate stuck = d.minusDays(20);
        String part = "deal_click_daily_" + stuck.format(PART);
        String view = "partition_upkeep_test_view_" + Long.toString(System.nanoTime(), 16);
        String oldMark = hash("f" + Long.toString(System.nanoTime(), 16));
        jdbc.queryForObject("SELECT deal_ensure_click_partitions(?::date)", Integer.class, stuck);
        jdbc.execute("CREATE VIEW " + view + " AS SELECT * FROM " + part); // 조각에 기대는 객체가 있으면 DROP TABLE 이 실패한다(2BP01)
        try {
            mark(oldMark, 9);

            jdbc.execute("CALL batch_board_post_partitions('MANUAL', NULL, NULL)");

            Map<String, Object> run = lastRun();
            assertThat(run.get("status")).isEqualTo("FAIL");
            assertThat((String) run.get("error_message")).startsWith("[deal-click] ");
            assertThat(dealPartition(stuck)).as("실패한 대상의 조각은 남는다").isTrue();
            assertThat(exists(oldMark)).as("다음 대상(광고)은 돌았다").isFalse();
            assertThat(adPartition(d.minusDays(9))).isFalse();
        } finally {
            jdbc.execute("DROP VIEW IF EXISTS " + view);
        }

        jdbc.execute("CALL batch_board_post_partitions('MANUAL', NULL, NULL)");
        assertThat(lastRun().get("status")).as("막던 객체를 치우면 다음 실행이 지운다").isIn("OK", "SKIP");
        assertThat(dealPartition(stuck)).isFalse();
    }
}
