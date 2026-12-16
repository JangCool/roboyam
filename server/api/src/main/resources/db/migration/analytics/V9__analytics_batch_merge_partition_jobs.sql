-- 배치 합치기(2026-12-16) — 분석 DB 파티션 조각 배치 셋을 하나(`analytics-page-view-partitions`, 00:25)로. docs/features/batch-contract.md 「배치 합치기(2026-12-16)」.
-- 옛 `analytics-visit-mark-cleanup`(00:35) · `analytics-period-mark-partitions`(00:55) 의 일은 R__analytics_10 의 프로시저 batch_analytics_page_view_partitions 가 대상 ②③ 으로 한다
-- (이 V 다음에 바뀐 R__ 가 다시 적용된다). 조각을 만들고 지우는 함수(analytics_*_partitions)는 앱도 부르므로 그대로 둔다. 메인 DB 스트림(shared V355)과 섞지 않는다.
-- 여기서는 옛 배치의 흔적만 지운다(shared V355 와 같은 순서):
--   ① 설정 줄(batch_params) — 두 옛 배치는 설정값이 없었지만 남은 줄이 있으면 지운다.
--   ② pg_cron 등록 — pg_cron 을 쓸 수 있을 때만 그 이름의 작업을 cron.unschedule 한다. 못 지우면 경고만 남기고 계속한다(프로시저가 없어 매번 실패할 뿐이다 — 배포 뒤 cron.job 확인).
--   ③ 정의 줄(batch_db_jobs) — 남아 있으면 관리자 서버가 뜰 때 다시 등록되므로 지운다.
--   ④ 옛 프로시저 — DROP PROCEDURE IF EXISTS.
-- 공통 표(batch_params·batch_db_jobs)는 메인 DB 에 있다 — 지금은 분석 DB = 메인 DB 라 그대로 있지만, 분석 DB 를 따로 둔 설치에서도 이 파일이 실패하지 않게 표가 있을 때만 지운다.

DO $$
DECLARE
    v_job record;
BEGIN
    -- ① · ③ 설정·정의 줄
    IF to_regclass('batch_params') IS NOT NULL THEN
        DELETE FROM batch_params WHERE job_key IN ('analytics-visit-mark-cleanup', 'analytics-period-mark-partitions');
    END IF;
    IF to_regclass('batch_db_jobs') IS NOT NULL THEN
        DELETE FROM batch_db_jobs WHERE job_key IN ('analytics-visit-mark-cleanup', 'analytics-period-mark-partitions');
    END IF;

    -- ② pg_cron 등록
    IF EXISTS (SELECT 1 FROM pg_extension WHERE extname = 'pg_cron')
       AND to_regnamespace('cron') IS NOT NULL
       AND has_schema_privilege('cron', 'USAGE') THEN
        FOR v_job IN EXECUTE 'SELECT jobid, jobname FROM cron.job WHERE jobname IN (''analytics-visit-mark-cleanup'', ''analytics-period-mark-partitions'')' LOOP
            BEGIN
                EXECUTE 'SELECT cron.unschedule($1)' USING v_job.jobid;
                RAISE NOTICE '옛 배치의 pg_cron 등록을 지웠다 job=% (jobid %)', v_job.jobname, v_job.jobid;
            EXCEPTION WHEN OTHERS THEN
                RAISE WARNING '옛 배치의 pg_cron 등록을 지우지 못했다 job=% (jobid %): % — 운영자가 SELECT cron.unschedule(%) 로 지운다',
                    v_job.jobname, v_job.jobid, SQLERRM, v_job.jobid;
            END;
        END LOOP;
    END IF;
END
$$;

-- ④ 옛 프로시저
DROP PROCEDURE IF EXISTS batch_analytics_visit_mark_cleanup(text, bigint, bigint);
DROP PROCEDURE IF EXISTS batch_analytics_period_mark_partitions(text, bigint, bigint);
