-- 배치 합치기(2026-12-16) — 메인 DB 파티션 조각 배치 셋을 하나(`board-post-partitions`, 00:20)로. docs/features/batch-contract.md 「배치 합치기(2026-12-16)」.
-- 옛 `deal-click-partitions`(00:50) · `ad-view-mark-cleanup`(04:15) 의 일은 R__batch_17 의 프로시저 batch_board_post_partitions 가 대상 ②③ 으로 한다(이 V 다음에 R__ 가 다시 적용된다 —
-- Flyway 는 새 V 를 모두 적용한 뒤 바뀐 R__ 를 적용한다). 조각을 만들고 지우는 함수(deal_*·ad_*)는 앱도 부르므로 그대로 둔다. 여기서는 옛 배치의 흔적만 지운다:
--   ① 설정값 — 광고 판정 조각 보관 일수(ad-view-mark-cleanup.retention_days)를 운영자가 바꿔 두었으면 합친 배치의 ad_view_retention_days 로 옮기고, 옛 설정 줄을 지운다.
--   ② pg_cron 등록 — pg_cron 을 쓸 수 있을 때만(확장·cron 스키마 사용 권한이 있을 때) 그 이름의 작업을 cron.unschedule 한다. 못 지우면 경고만 남기고 마이그레이션은 계속한다
--      (그 작업은 아래 ④ 로 프로시저가 없어 매번 실패할 뿐 데이터는 건드리지 않는다 — 운영 배포 뒤 cron.job 을 확인한다).
--   ③ 정의 줄(batch_db_jobs) — 남아 있으면 관리자 서버가 뜰 때 batch_register_missing() 이 다시 등록하므로 지운다.
--   ④ 옛 프로시저 — DROP PROCEDURE IF EXISTS.
-- R__ 의 도우미(batch_pg_cron_ready 등)는 새 설치에서는 이 V 보다 늦게 만들어지므로 쓰지 않고, pg_extension·cron 스키마를 직접 본다.

-- ① 설정값 옮기기(운영자가 2~30 안으로 바꿔 둔 값만 — 범위 밖 값은 batch_param 이 어차피 기본값을 쓴다)
INSERT INTO batch_params (job_key, param_key, param_value, updated_at)
SELECT 'board-post-partitions', 'ad_view_retention_days', param_value, now()
  FROM batch_params
 WHERE job_key = 'ad-view-mark-cleanup' AND param_key = 'retention_days' AND param_value BETWEEN 2 AND 30
ON CONFLICT (job_key, param_key) DO NOTHING;

DELETE FROM batch_params WHERE job_key IN ('ad-view-mark-cleanup', 'deal-click-partitions');

-- ② pg_cron 등록 지우기
DO $$
DECLARE
    v_job record;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_extension WHERE extname = 'pg_cron')
       OR to_regnamespace('cron') IS NULL
       OR NOT has_schema_privilege('cron', 'USAGE') THEN
        RETURN; -- pg_cron 이 없으면 지울 등록도 없다
    END IF;
    FOR v_job IN EXECUTE 'SELECT jobid, jobname FROM cron.job WHERE jobname IN (''deal-click-partitions'', ''ad-view-mark-cleanup'')' LOOP
        BEGIN
            EXECUTE 'SELECT cron.unschedule($1)' USING v_job.jobid;
            RAISE NOTICE '옛 배치의 pg_cron 등록을 지웠다 job=% (jobid %)', v_job.jobname, v_job.jobid;
        EXCEPTION WHEN OTHERS THEN
            RAISE WARNING '옛 배치의 pg_cron 등록을 지우지 못했다 job=% (jobid %): % — 운영자가 SELECT cron.unschedule(%) 로 지운다',
                v_job.jobname, v_job.jobid, SQLERRM, v_job.jobid;
        END;
    END LOOP;
END
$$;

-- ③ 정의 줄 지우기
DELETE FROM batch_db_jobs WHERE job_key IN ('deal-click-partitions', 'ad-view-mark-cleanup');

-- ④ 옛 프로시저 지우기
DROP PROCEDURE IF EXISTS batch_deal_click_partitions(text, bigint, bigint);
DROP PROCEDURE IF EXISTS batch_ad_view_mark_cleanup(text, bigint, bigint);
