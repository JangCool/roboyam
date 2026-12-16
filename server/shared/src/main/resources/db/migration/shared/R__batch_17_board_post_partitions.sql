-- DB 배치 `board-post-partitions` — 메인 DB 파티션 조각 관리(배치 합치기 2026-12-16: 글 월 조각 + 핫딜 클릭 판정 조각 + 광고 노출 판정 조각).
-- 예전에는 셋이 따로 돌았다 — board-post-partitions(00:20) · deal-click-partitions(00:50, R__batch_43) · ad-view-mark-cleanup(04:15, R__batch_33). 가장 이른 이 키·시각·프로시저를
-- 이어 쓰고(pg_cron 작업·실행 기록이 그대로 이어진다), 옛 두 작업의 pg_cron 등록·정의·설정값은 V355 가 정리했다. 조각을 만들고 지우는 함수는 각 파일(R__batch_17·33·43)에 그대로 있다 —
-- 앱(Java)도 부르므로 바꾸지 않는다. docs/features/batch-contract.md 「배치 합치기」.
-- 대상(차례대로, 대상마다 COMMIT — 한 대상이 실패해도 나머지는 돈다. 실패는 대상 이름을 붙여 모아 FAIL 로 남긴다):
--   ① 글(posts) 월 조각 — docs/features/board-contract.md 「데이터 구조」「배치」. posts 는 id(Snowflake) 범위로 달마다 조각을 나눈다. 지난달~months_ahead(기본 6)개월 뒤(UTC 달 경계)까지의
--      조각이 없으면 만든다 — 조각 없는 달의 글은 저장이 실패한다. 조각은 떼거나 지우지 않는다. 서버 여러 대·배치가 동시에 불러도 안전하게 어드바이저리 트랜잭션 잠금 아래에서 만들고,
--      이미 있는 조각은 건너뛴다. 부르는 곳: 이 파일 끝(마이그레이션 때 한 번) · 앱이 뜰 때(api·admin 모두 — BoardPartitionBootstrap) · 이 배치.
--      Snowflake 비트 배치: (UTC ms - 1767225600000) << 22 — SnowflakeIdGenerator.EPOCH_MS · NODE_BITS(10) + SEQUENCE_BITS(12) 와 반드시 같아야 한다.
--   ② 핫딜 구매 링크 클릭 판정 표(deal_click_daily) — 어제~모레 조각 만들기 + 어제보다 앞선 조각 DROP(규칙은 R__batch_43 머리말).
--   ③ 공개 광고 하루 1번 판정 표(ad_view_marks) — 오늘~모레 조각 만들기 + 한국 날짜가 ad_view_retention_days(기본 2 — 오늘·어제, 2~30)를 넘긴 조각 DROP(규칙은 R__batch_33 머리말).
--   ②③ 의 DROP 은 부모 표 잠금을 오래 기다리지 않는다(lock_timeout 5초 — 쓰기가 몰리면 다음 날 다시). 만들기가 실패한 대상은 지우기를 건너뛴다.
-- 기본 실행: 매일 00:20 (한국시간 — batch_daily_cron 이 환산). 설정값(batch_params, 키 board-post-partitions): months_ahead(6) · ad_view_retention_days(2 — 옛 ad-view-mark-cleanup 의
-- retention_days 를 V355 가 옮겼다).
-- 결과: 처리 건수 = 만든 조각 + 지운 조각(셋의 합), 0 이면 SKIP. 요약 batch.result.partitionUpkeep 의 인자 = 글 조각 · 클릭 만듦 · 클릭 지움 · 광고 만듦 · 광고 지움 · 앞 개월 · 광고 보관 일수.
-- 호출: CALL batch_board_post_partitions();  (「지금 실행」은 CALL batch_board_post_partitions('MANUAL', 운영자ID, NULL))

-- 시각 → 그 시각의 가장 작은 Snowflake ID
CREATE OR REPLACE FUNCTION board_snowflake_floor(ts timestamptz) RETURNS bigint
LANGUAGE sql IMMUTABLE AS
$$ SELECT ((floor(extract(epoch FROM ts) * 1000)::bigint - 1767225600000) << 22) $$;

-- 지난달 ~ p_months_ahead 개월 뒤의 월 조각을 만든다. 돌려주는 값 = 새로 만든 조각 수
CREATE OR REPLACE FUNCTION board_ensure_post_partitions(p_months_ahead int DEFAULT 6) RETURNS int
LANGUAGE plpgsql AS
$fn$
DECLARE
    v_month   date;
    v_lo      bigint;
    v_hi      bigint;
    v_part    text;
    v_created int := 0;
BEGIN
    PERFORM pg_advisory_xact_lock(hashtext('board_post_partitions'));
    FOR i IN -1..greatest(p_months_ahead, 0) LOOP
        v_month := (date_trunc('month', now() AT TIME ZONE 'UTC') + make_interval(months => i))::date;
        v_lo    := board_snowflake_floor(v_month::timestamp AT TIME ZONE 'UTC');
        v_hi    := board_snowflake_floor((v_month + interval '1 month')::timestamp AT TIME ZONE 'UTC');
        v_part  := format('posts_%s', to_char(v_month, 'YYYY_MM'));
        IF to_regclass(v_part) IS NULL THEN
            EXECUTE format('CREATE TABLE %I PARTITION OF posts FOR VALUES FROM (%s) TO (%s)', v_part, v_lo, v_hi);
            v_created := v_created + 1;
        END IF;
    END LOOP;
    RETURN v_created;
END
$fn$;

CREATE OR REPLACE PROCEDURE batch_board_post_partitions(p_trigger text DEFAULT 'SCHEDULED', p_operator bigint DEFAULT NULL, INOUT p_run_id bigint DEFAULT NULL)
LANGUAGE plpgsql AS $proc$
DECLARE
    c_job          CONSTANT text := 'board-post-partitions';
    v_ahead        bigint := batch_param(c_job, 'months_ahead', 6, 1, 24);
    v_ad_keep      bigint := batch_param(c_job, 'ad_view_retention_days', 2, 2, 30);
    v_posts        bigint := 0;
    v_deal_created bigint := 0;
    v_deal_dropped bigint := 0;
    v_ad_created   bigint := 0;
    v_ad_dropped   bigint := 0;
    v_failed       boolean;
    v_err          text;
    v_state        text;
    v_msg          text;
BEGIN
    p_run_id := batch_run_begin(c_job, p_trigger, p_operator);
    IF p_run_id IS NULL THEN
        RETURN; -- 이미 돌고 있다
    END IF;
    COMMIT; -- 시작 줄을 바로 보이게(실행 중 표시)

    -- ① 글 월 조각
    BEGIN
        v_posts := board_ensure_post_partitions(v_ahead::int);
    EXCEPTION WHEN OTHERS THEN
        GET STACKED DIAGNOSTICS v_state = RETURNED_SQLSTATE, v_msg = MESSAGE_TEXT;
        v_err := concat_ws(' / ', v_err, '[posts] ' || batch_error_text(v_state, v_msg));
    END;
    COMMIT;

    -- ② 핫딜 클릭 판정 조각 — 만들기, 어제보다 앞선 조각 지우기
    v_failed := false;
    BEGIN
        v_deal_created := deal_ensure_click_partitions(NULL);
    EXCEPTION WHEN OTHERS THEN
        GET STACKED DIAGNOSTICS v_state = RETURNED_SQLSTATE, v_msg = MESSAGE_TEXT;
        v_err := concat_ws(' / ', v_err, '[deal-click] ' || batch_error_text(v_state, v_msg));
        v_failed := true;
    END;
    COMMIT;
    IF NOT v_failed THEN
        BEGIN
            SET LOCAL lock_timeout = '5s';
            v_deal_dropped := deal_drop_old_click_partitions((now() AT TIME ZONE 'Asia/Seoul')::date - 1);
        EXCEPTION WHEN OTHERS THEN
            GET STACKED DIAGNOSTICS v_state = RETURNED_SQLSTATE, v_msg = MESSAGE_TEXT;
            v_err := concat_ws(' / ', v_err, '[deal-click] ' || batch_error_text(v_state, v_msg));
        END;
        COMMIT;
    END IF;

    -- ③ 광고 노출 판정 조각 — 만들기, 보관 일수보다 오래된 조각 지우기(남길 첫 날 = 기본 2 면 어제)
    v_failed := false;
    BEGIN
        v_ad_created := ad_ensure_view_mark_partitions(NULL);
    EXCEPTION WHEN OTHERS THEN
        GET STACKED DIAGNOSTICS v_state = RETURNED_SQLSTATE, v_msg = MESSAGE_TEXT;
        v_err := concat_ws(' / ', v_err, '[ad-view] ' || batch_error_text(v_state, v_msg));
        v_failed := true;
    END;
    COMMIT;
    IF NOT v_failed THEN
        BEGIN
            SET LOCAL lock_timeout = '5s';
            v_ad_dropped := ad_drop_old_view_mark_partitions((now() AT TIME ZONE 'Asia/Seoul')::date - (v_ad_keep::int - 1));
        EXCEPTION WHEN OTHERS THEN
            GET STACKED DIAGNOSTICS v_state = RETURNED_SQLSTATE, v_msg = MESSAGE_TEXT;
            v_err := concat_ws(' / ', v_err, '[ad-view] ' || batch_error_text(v_state, v_msg));
        END;
        COMMIT;
    END IF;

    PERFORM batch_run_close(p_run_id, c_job, v_posts + v_deal_created + v_deal_dropped + v_ad_created + v_ad_dropped, v_err,
        'batch.result.partitionUpkeep', batch_args(v_posts::text, v_deal_created::text, v_deal_dropped::text, v_ad_created::text, v_ad_dropped::text,
                                                   v_ahead::text, v_ad_keep::text),
        'batch.result.partitionUpkeep.none', batch_args(v_ahead::text, v_ad_keep::text));
    COMMIT;
END
$proc$;

SELECT board_ensure_post_partitions(6);
SELECT batch_param_seed('board-post-partitions', 'months_ahead', 6);
SELECT batch_param_seed('board-post-partitions', 'ad_view_retention_days', 2);
SELECT batch_define('board-post-partitions', 'batch_board_post_partitions', 0, 20);
