# 상시 작업 계약 (화면 확정 2026-12-16 · 서버·화면 구현 2026-12-16 `claude/batch-workers` — 개발자 화면 확인 전)

**의도**: 관리자 서버에서 몇 초~몇 분마다 계속 도는 `@Scheduled` 작업 13개(배치 카탈로그 밖)를 배치 화면에서 보고, 비상시 여러 개를 한꺼번에 껐다가 나중에 한꺼번에 다시 켠다. 예약 배치(카탈로그 74개)는 `batch-contract.md`, 여러 개 고르기의 모양은 `claude/batch-bulk` 브랜치(배치 일괄 켜기·끄기)와 같다.

시안: `design/always-on-workers-mockup/shots/` — 확정안은 `BC-1~3`(띠 + 탭 + 여러 개 고르기) + `ALL-1`·`ALL-2`(13개 모두 끄기·다시 켜기). `A-*`·`B-*`·`C-*` 는 비교용으로 버린 안.

## 화면 (`/settings/batches`)
- **맨 위 상태 띠**(두 탭 공통, 접기 가능): 「상시 작업 13 · 정상 n · 꺼짐 n · 멈춤 n · 기록 없음 n」 + 칩 13개(색 점 · 이름 · 「30초마다 · 28초 전」 또는 「꺼짐 · 12분째」, 최근 실패가 있으면 「7일 전 실패」). 칩을 누르면 「상시 작업」 탭의 그 줄로.
  - 꺼진 업무 작업이 있으면 띠 안에 주황 경고 「업무 작업 n개가 m분째 꺼져 있습니다 (이름…) — 그동안 쌓인 일은 다시 켜면 이어서 처리합니다. 누가 껐음 · 사유 「…」」 + **[꺼진 n개 다시 켜기]**.
- **탭** 「예약 배치 74 │ 상시 작업 13」 — 상시 작업에 꺼짐이 있으면 주황 점, 멈춤이 있으면 빨간 점.
- **상시 작업 탭 표**: 묶음 줄(업무 / 콘텐츠 / 배치 기반) 아래 줄마다
  - 체크박스(13개 모두) · 작업(이름 + 하는 일) · 어디서(「앱 서버」) · 주기(「30초마다 · 끝나면 이어서 · 서버 설정값」) · 상태 · 마지막 성공(딱지 + 「28초 전 · 처리 n건」 + 시각 · 서버 번호) · 최근 실패(시각 + 가린 오류 한 줄, 없으면 「없음」) · 켜짐(스위치 + 끄면 어떻게 되는지 한 줄).
  - 꺼진 줄: 딱지 「꺼짐」 + 「m분째 · 누가」 + 사유 · 마지막 성공. 줄 바탕 연한 주황.
  - 지금 실행·주기 변경·로그 보기는 없다(늘 돌고, 주기는 서버 설정, 실행마다 로그를 쌓지 않음).
- **여러 개 고르기**(`batch.manage`): 머리 체크박스 = 13개 전체. 바닥 일괄 줄 「n개 고름 · 안내 · 켜기 n · 끄기 n · 고르기 풀기」(n = 실제로 바뀌는 개수). 예약 배치 탭도 같은 모양(`claude/batch-bulk`).
- **끄기 확인**: 일괄이든 스위치 하나든 업무·배치 기반 작업을 끄면 대화상자 — 무엇이 멈추는지 묶음별 요약 + **끄는 이유(필수)**. 콘텐츠 작업만 끌 때는 이유 없이 확인 한 번. 켜기는 확인 한 번(이유 없음).
- **상태 판정**: 꺼짐(스위치 off) > 기록 없음(heartbeat 줄 없음) > 멈춤(`now - last_success_at > 3 × max(주기, 30초)` — 일이 없으면 30초마다만 기록하므로) > 정상. 30초마다 다시 읽는다.

## 작업 목록 (키 = `worker_heartbeats.worker_key`)
| 묶음 | 키 | 이름 | 주기 |
|---|---|---|---|
| 업무 | `mail-outbox` | 메일 보내기 | 30초 |
| 업무 | `payment-cancel` | 결제 취소 다시 시도 | 60초 |
| 업무 | `reward-event-runs` | 보상 지급 이어 하기 | 5초 |
| 업무 | `groupbuy-state` · `groupbuy-refund` · `groupbuy-fulfillment` · `groupbuy-deadline` · `groupbuy-tracking` | 공동구매 상태 바꾸기 · 환불 · 발송·요청 처리 · 기한 점검 · 배송 조회 | 60초·60초·60초·1시간·5분 |
| 콘텐츠 | `stock-live` · `ai-member-runner` · `hotdeal-url-draft` | 실시간 주식 시세 · AI 회원 활동 · 주소로 핫딜 초안 만들기 | 5초·60초·15초 |
| 배치 기반 | `batch-request-poller` · `batch-run-watcher` | 배치 요청 집기 · 배치 결과 알림 | 2초·30초 |
- 주기는 각 `@Scheduled(fixedDelayString="${irobit.…-poll-millis}")` 의 **실제 설정값**을 서버가 보낸다.

## 권한·정책
- 보기 `batch.read`, 켜기·끄기(한 개·일괄) `batch.manage`. 끄기·켜기는 감사 로그에 남긴다(작업 키·켜짐·사유).
- 끈 동안 할 일은 사라지지 않는다 — 메일·결제 취소는 대기열(PENDING), 배치 알림은 `notified_at` 빈 줄로 남아 켜면 이어서 처리. 주식 시세는 쌓이지 않고 값만 멈춘다.
- 꺼짐은 DB 에 저장 → 서버를 다시 띄워도, 관리자 서버가 여러 대여도 같이 꺼진다. `irobit.batch.enabled=false` 서버는 지금처럼 아예 돌지 않는다(스위치와 별개).

## API 후보 (`/api/admin`)
| | 권한 | 내용 |
|---|---|---|
| `GET /worker-jobs` | `batch.read` | `WorkerJobView[]` 카탈로그 차례 13개: `{key, name, description, warn, group(BUSINESS/CONTENT/INFRA), intervalSeconds(실제 설정값), enabled, disabledAt, disabledBy(운영자 이름), disabledReason, lastSuccessAt, lastCount, lastErrorAt, lastError, nodeId(number), state(OFF/NO_RECORD/STALLED/OK)}` — 이름·설명·warn 은 요청 언어로 푼 글 |
| `PUT /worker-jobs/{key}` `{enabled, reason?}` | `batch.manage` | 바뀐 목록 전체. 404 `WORKER_JOB_NOT_FOUND` |
| `POST /worker-jobs/bulk-toggle` `{keys(1~100), enabled, reason?}` | `batch.manage` | `{jobs, done: string[], failed: {key, code}[]}` — 없는 키는 `failed` |
- 이유 규칙: 업무·배치 기반 작업을 끄는데 `reason` 이 비면 400 `VALIDATION` `fields.reason`(일괄은 하나라도 해당하면 전체 거절 — 아무것도 바꾸지 않음), 200자 상한. 현재 상태와 관계없이 검사하므로 화면은 실제로 바뀌는 키만 보낸다. 켜면 이유를 지운다. 이미 그 상태인 작업은 바꾸지 않고 감사도 남기지 않는다(일괄은 `done`).
- 감사: `WORKER_TOGGLE`, 대상 종류 `WORKER`/키, detail `from`·`to`(+끌 때 `reason`).

## 서버 데이터
- 읽기: `worker_heartbeats`(shared V61) — `last_success_at`·`last_count`·`last_error`·`last_error_at`·`node_id`.
- 새 표 shared `V356__worker_switches.sql`: `worker_switches(worker_key PK, enabled, reason varchar(200), updated_by → operators ON DELETE SET NULL, updated_at)`, 13개 키를 켜진 채로 미리 넣는다(줄이 없어도 켜짐).
- 켜짐 확인 admin `WorkerSwitches`: 표 전체를 5초 캐시(이 서버에서 바꾸면 커밋 뒤 바로 버림, 다른 관리자 서버는 최대 5초 늦게). 읽기에 실패하면 마지막 사본, 사본이 없으면 모두 켜짐. 13개 스케줄러가 바퀴 시작에 묻고, 꺼져 있으면 일도 heartbeat 도 하지 않는다. `HotdealUrlDraftWorker` 는 주기 훑기와 바로 시작 모두(꺼진 동안 초안은 「만드는 중」으로 남았다가 켜면 훑기가 집는다).
- 정의는 admin `WorkerCatalog`(키·묶음·주기 설정 키·기본값) + 메시지 번들 `worker.job.<키>.name/.desc/.warn`.
- `HotdealUrlDraftWorker` 에 heartbeat 기록 추가(키 `hotdeal-url-draft`).

## 미확정
- ~~공동구매 따라잡기~~ → 코드 확인(2026-12-16): 상태·발송·요청·배송 조회는 「시각이 지난 것」을 집고, 환불은 쌓인 주문을 집어 켜면 따라잡는다. 오래 꺼져 있었으면 연장 없이 원래 마감으로 닫히고, 꺼진 동안에도 마감 뒤 신청은 막힌다. **예외: 마감 임박 알림**(마감 24시간 안)은 꺼진 사이 마감된 공구에 뒤늦게 보내지 않는다.
- 화면 가정: 띠 접힘은 localStorage(`irobit:admin:worker-strip-collapsed`), 접어도 꺼짐 경고는 보인다. 「꺼진 n개 다시 켜기」는 꺼진 작업 전부를 켠다. 띠 경고의 누가·사유는 가장 최근에 끈 작업, 「m분째」는 가장 먼저 끈 시각 기준. 켜기도 확인 한 번.
- 감사 화면의 대상 이름 검색(「메일 보내기」)은 안 됨 — 키로는 된다.
- `worker_heartbeats` 는 키마다 한 줄이라 관리자 서버가 여러 대면 마지막에 쓴 서버만 보인다 — 지금 구성(관리자 서버 1대)에서는 문제없음.
- 띠 접기 상태를 어디에 기억할지(화면 설정 저장소 가정).
- `claude/batch-bulk`(예약 배치 여러 개 고르기)와 `claude/batch-merge`(배치 합치기·GroupBuyStateScheduler·StockLiveScheduler 잠금)가 develop 에 들어간 뒤 구현한다 — 같은 파일을 만진다.
