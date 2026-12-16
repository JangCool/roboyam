-- 공개 광고 하루 1번 판정 표(ad_view_marks — V118, V194 부터 한국 날짜 하루 범위 파티션) 조각 함수.
-- 배치 합치기(2026-12-16): 예전에는 이 파일이 DB 배치 `ad-view-mark-cleanup`(매일 04:15, 프로시저 batch_ad_view_mark_cleanup, 설정값 retention_days)도 정의했다. 이제 조각을 만들고
-- 지우는 일은 메인 DB 파티션 조각 관리 배치 `board-post-partitions`(R__batch_17, 00:20)의 대상 ③ 이 하고(보관 일수는 그 배치의 ad_view_retention_days — V355 가 옛 값을 옮겼다),
-- 옛 pg_cron 등록·정의·프로시저·설정값은 V355 가 지웠다. 이 파일에는 함수(앱 PublicAdStore 도 부른다)와 마이그레이션 때 한 번 만들기만 남는다 — 아래 「기본 실행」「결과」「호출」은
-- 그 배치(R__batch_17)의 대상 ③ 으로 읽는다.
-- docs/features/ad-contract.md 「공개 노출 목업」 확정 결정(2026-11-01) · docs/features/site-analytics-contract.md 「3단계」 결정 ⑥(날짜 파티션 + DROP, 2026-11-11).
-- 번호: develop 의 반복 마이그레이션 shared R__batch_32 · admin R__batch_30 다음(배치 키·기록은 V118 때 그대로 — 배치 화면의 실행 기록이 이어진다).
-- 규칙:
--   ① 조각 만들기 — 오늘·내일·모레(한국 날짜) 조각이 없으면 만든다(자정에 조각이 없어 노출·클릭 기록이 실패하지 않게 미리). 쓰는 쪽(api PublicAdStore#count)은 조각이 없다는
--      오류(23514)를 받으면 같은 함수를 그 날로 한 번 부르고 다시 쓴다. 여러 서버·배치가 동시에 불러도 어드바이저리 트랜잭션 잠금 아래에서 한 번만 만든다.
--   ② 지난 조각 지우기 — 판정은 한국 날짜 하루 단위다. 한국 날짜가 retention_days 일(기본 2 — 오늘·어제를 남김, 2~30) 넘게 지난 조각을 통째로 DROP 한다
--      (줄 DELETE 를 두지 않는다 — 결정 ⑥). 부모 표 잠금을 오래 기다리지 않는다(lock_timeout 5초 — 노출이 몰리면 다음 날 다시).
--   집계(ad_daily_stats)는 지우지 않는다. 판정 표에는 원본 IP·User-Agent·회원 ID 가 없다(날짜를 섞은 HMAC 64자뿐).
-- 기본 실행: 매일 04:15 (한국시간 — batch_daily_cron 이 환산). 설정값(batch_params): retention_days(2) — 조각 단위로 쓴다.
-- 결과: 처리 건수 = 만든 조각 + 지운 조각, 0 이면 SKIP. 단계마다 COMMIT. 실패하면 그때까지의 건수와 사유(민감값을 가려)를 남기고 FAIL.
-- 호출: CALL batch_ad_view_mark_cleanup();  (「지금 실행」은 CALL batch_ad_view_mark_cleanup('MANUAL', 운영자ID, NULL))

-- 오늘 ~ 모레(한국 날짜) 조각 + p_day(주면 — 쓰는 쪽이 받은 날) 조각을 만든다. 돌려주는 값 = 새로 만든 조각 수. 조각 이름 ad_view_marks_YYYYMMDD
CREATE OR REPLACE FUNCTION ad_ensure_view_mark_partitions(p_day date DEFAULT NULL) RETURNS int
LANGUAGE plpgsql AS $fn$
DECLARE
    v_today   date := (now() AT TIME ZONE 'Asia/Seoul')::date;
    v_days    date[];
    v_day     date;
    v_part    text;
    v_created int := 0;
BEGIN
    PERFORM pg_advisory_xact_lock(hashtext('ad_view_mark_partitions'));
    v_days := ARRAY[v_today, v_today + 1, v_today + 2];
    IF p_day IS NOT NULL AND NOT p_day = ANY(v_days) THEN
        v_days := v_days || p_day;
    END IF;
    FOREACH v_day IN ARRAY v_days LOOP
        v_part := 'ad_view_marks_' || to_char(v_day, 'YYYYMMDD');
        IF to_regclass(v_part) IS NULL THEN
            EXECUTE format('CREATE TABLE %I PARTITION OF ad_view_marks FOR VALUES FROM (%L) TO (%L)', v_part, v_day, v_day + 1);
            v_created := v_created + 1;
        END IF;
    END LOOP;
    RETURN v_created;
END
$fn$;

-- 날이 p_keep_from 앞인 조각을 지운다. 돌려주는 값 = 지운 조각 수. 이름(ad_view_marks_YYYYMMDD)으로 그 조각의 날을 읽는다
CREATE OR REPLACE FUNCTION ad_drop_old_view_mark_partitions(p_keep_from date) RETURNS int
LANGUAGE plpgsql AS $fn$
DECLARE
    v_part    text;
    v_dropped int := 0;
BEGIN
    FOR v_part IN SELECT c.relname
                    FROM pg_inherits i JOIN pg_class c ON c.oid = i.inhrelid
                   WHERE i.inhparent = 'ad_view_marks'::regclass AND c.relname ~ '^ad_view_marks_[0-9]{8}$'
                   ORDER BY c.relname LOOP
        IF to_date(substr(v_part, length('ad_view_marks_') + 1), 'YYYYMMDD') < p_keep_from THEN
            EXECUTE format('DROP TABLE %I', v_part);
            v_dropped := v_dropped + 1;
        END IF;
    END LOOP;
    RETURN v_dropped;
END
$fn$;

-- 마이그레이션 때 조각을 만들어 둔다(V194 가 만든 뒤 날이 바뀌었을 수 있다 — 빈 조각이라 비용이 없다)
SELECT ad_ensure_view_mark_partitions(NULL);
