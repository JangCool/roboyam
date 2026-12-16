-- 상시 작업 켜기·끄기(docs/features/batch-workers-contract.md) — 관리자 서버에서 몇 초~몇 분마다 계속 도는 @Scheduled 작업(배치 카탈로그 밖)을 운영자가 끄고 켠다.
-- 작업의 정의(이름·묶음·주기 설정 키)는 코드(관리자 서버의 WorkerCatalog)가 원천이고, 이 표는 켜짐 여부와 마지막으로 바꾼 사람·까닭만 둔다.
-- 줄이 없으면 켜짐이다(새 작업은 줄 없이도 돈다). 각 스케줄러가 바퀴 시작에 이 표를 짧은 캐시(몇 초)로 읽는다 — 관리자 서버가 여러 대여도, 다시 띄워도 같이 꺼진다.
-- worker_key 는 worker_heartbeats.worker_key 와 같은 값·같은 형식이다(V61).
-- reason: 끈 까닭(업무·배치 기반 작업을 끌 때 필수, 200자까지). 켤 때 지운다 — 꺼져 있는 동안만 보인다.
-- updated_by: 마지막으로 켜거나 끈 운영자(batch_jobs.updated_by 와 같은 관례). 마이그레이션이 넣은 줄은 null.
CREATE TABLE worker_switches (
    worker_key  varchar(60)  PRIMARY KEY,
    enabled     boolean      NOT NULL,
    reason      varchar(200),
    updated_by  bigint       REFERENCES operators (id) ON DELETE SET NULL,
    updated_at  timestamptz  NOT NULL,
    CONSTRAINT ck_worker_switches_key CHECK (worker_key ~ '^[a-z][a-z0-9-]{0,59}$')
);

-- 지금의 상시 작업 13개를 켜진 채로 넣어 둔다 — 켜고 끌 때 줄을 잠그고 고치기만 하게(처음 끄는 두 요청이 겹쳐도 같은 줄에서 줄 선다)
INSERT INTO worker_switches (worker_key, enabled, updated_at)
VALUES ('mail-outbox', true, now()),
       ('payment-cancel', true, now()),
       ('reward-event-runs', true, now()),
       ('groupbuy-state', true, now()),
       ('groupbuy-refund', true, now()),
       ('groupbuy-fulfillment', true, now()),
       ('groupbuy-deadline', true, now()),
       ('groupbuy-tracking', true, now()),
       ('stock-live', true, now()),
       ('ai-member-runner', true, now()),
       ('hotdeal-url-draft', true, now()),
       ('batch-request-poller', true, now()),
       ('batch-run-watcher', true, now())
ON CONFLICT (worker_key) DO NOTHING;
