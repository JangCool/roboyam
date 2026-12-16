# 배치 계약 (서버 구현됨 2026-10-21 — Java 배치 + DB 배치(저장 프로시저·pg_cron). 화면 연결됨. 0-2 요청 표·실행 상세 2026-10-23)

**의도**: 관리자가 정해진 시각에 도는 일(배치)을 보고, 켜고 끄고, 주기(cron)를 바꾸고, 지금 실행하고, 실행 결과 로그를 본다. 배치는 두 종류다 — **JAVA**(관리자 서버가 돌린다)와 **POSTGRESQL**(DB 의 저장 프로시저를 pg_cron 이 부른다). 한 화면·한 API·한 로그 표(`batch_runs`)에 같이 보인다. 배치 정의(이름·설명·분류)는 코드(카탈로그)가 원천이다. 구조·테이블·락·가정은 `roles-contract.md` 「배치 인프라 결과」, DB 배치의 설치·규약은 아래 「DB 배치」.

## 화면 (admin-web — **실제 서버 연결 완료**, 2026-10-21: Java·DB(pg_cron) 배치 한 목록, 「어디서」 딱지, 사용 불가 DB 배치는 흐리게+이유, 주기 변경 대화상자 `batch.manage`, 지금 실행 `batch.run`)
| 경로 | 내용 |
|---|---|
| `/settings/batches` | 배치 목록: 이름·설명·주기(cron)·켜기/끄기·마지막 실행·지금 실행 |
| `/settings/batch-logs` | 실행 로그: 배치·결과 필터, 시작/끝·상태·처리 건수·메시지 |
- 타입의 기준: `app/composables/batch/api/useBatchApi.types.ts`. 서버 응답은 그 타입에 아래 칸을 **더한** 모양이다(어긋남은 아래 「프론트 타입과의 차이」).

## API (`/api/admin`, 응답은 `ApiResponse`)
| | 권한 | 내용 |
|---|---|---|
| `GET /batch-jobs` | `batch.read` | `BatchJobView[]` (카탈로그 순서 — Java 와 DB 배치가 섞여 있다) |
| `PUT /batch-jobs/{jobName}` `{enabled}` | `batch.manage` | 켜기/끄기 → 바뀐 목록 전체. DB 배치는 `cron.alter_job(active)` |
| `POST /batch-jobs/bulk-toggle` `{jobNames, enabled}` | `batch.manage` | 고른 배치(1~100개) 한 번에 켜기/끄기 → `{done, failed:[{jobName, code}], jobs}`(`jobs` = 처리 뒤 목록 전체). `BatchBulkService` 가 배치마다 위 켜기/끄기(`BatchAdminService.toggle`)를 그대로 불러 같은 검사·감사로 따로 커밋 — 하나가 실패(404·409 `BATCH_UNAVAILABLE` 등)해도 나머지 처리. 400 `fields.jobNames`·`fields.enabled`(2026-12-16) |
| `PUT /batch-jobs/{jobName}/schedule` `{schedule}` | `batch.manage` | cron 수정(재기동 없이 반영) → 바뀐 목록 전체. 화면에 아직 입력칸이 없다. **문법이 source 마다 다르다**(아래) |
| `POST /batch-jobs/{jobName}/run` | `batch.run`(민감) | **0-2 에서 바뀜 — 아래 「0-2 보강」**: 요청 표에 넣고 202 + 요청. 꺼져 있어도 돈다. DB 배치는 요청을 집은 서버가 같은 저장 프로시저를 `CALL` |
| `GET /batch-logs?jobName&status&trigger&from&to&page&size` | `batch.read` | `{items, total, page(0부터), size}`, 시작 시각 최근순. Java·DB 로그가 한 목록 |
| `GET /batch-logs/{logId}` | `batch.read` | 상세 |
- `jobName` = 배치 키. Java: `file-orphan-cleanup`. DB: `grade-promotion`(업무 배치 — 아래) · `auth-token-cleanup` · `login-attempt-cleanup` · `operator-invitation-cleanup` · `audit-log-retention` · `batch-log-cleanup` · `notification-cleanup`(관리자 알림 정리, 03:50 — `docs/features/notification-contract.md`). 오류: 404 `BATCH_NOT_FOUND`·`BATCH_LOG_NOT_FOUND`, **409 `BATCH_RUNNING`**(이미 실행 중), **409 `BATCH_UNAVAILABLE`**(DB 배치를 지금 쓸 수 없음 — pg_cron 없음·미등록. 이유는 목록의 `unavailableReason`), 400 `VALIDATION`(`fields.schedule` — 형식 오류·실행 시각 없음·간격 60초 미만, 로그 조건 칸).
- `BatchJobView`: 목업 칸(`jobName displayName description i18n descI18n source schedule enabled lastRunAt lastStatus lastMessage runnable`) + `category`(`MEMBER`/`SYSTEM`) · `defaultSchedule` · `nextRunAt` · `lastAffectedCount` · `running` + **`available`**(쓸 수 있나) · **`unavailableReason`**(쓸 수 없는 이유, 요청 언어로 푼 글 — 쓸 수 있으면 null) · **`scheduleZone`**(`schedule` 을 해석하는 시간대 IANA 이름). `displayName`·`description`·`lastMessage` 는 **서버가 요청 언어로 푼 글**이고 `i18n`·`descI18n` 은 항상 null(화면은 `dbText` 규칙대로 서버 글을 쓴다).
  - `source`: `JAVA` 또는 `POSTGRESQL`. `schedule`/`defaultSchedule` 의 문법: JAVA = Spring 6칸(초 분 시 일 월 요일), POSTGRESQL = pg_cron 5칸(분 시 일 월 요일). 시간대: JAVA = `Asia/Seoul`, POSTGRESQL = pg_cron 의 `cron.timezone`(우리 구성은 `Asia/Seoul`, 설정이 없으면 `GMT`) — 그래서 `scheduleZone` 을 같이 본다.
  - `runnable`: JAVA 는 항상 true, POSTGRESQL 은 `available` 과 같다. `available=false`(DB 배치만 가능)면 `enabled=false`·`nextRunAt=null` 이고 `schedule` 은 기본 cron(모르면 빈 글)이며, 켜기/끄기·cron·지금 실행은 409 `BATCH_UNAVAILABLE`.
- `BatchLogView`: 목업 칸 + `logId`(문자열) · `trigger`(`SCHEDULED`/`MANUAL`) · `operatorName`(수동 실행한 운영자). `source` 는 그 줄을 만든 쪽(`JAVA`/`POSTGRESQL`). `jobName` 은 키, `displayName` 은 배치 이름(카탈로그에서 사라진 배치는 키 그대로). `message` 는 성공/건너뜀이면 결과 요약, 실패면 사유. 상세는 거기에 `scheduledAt` · `summary` · `errorMessage` · `nodeId`(DB 배치 줄은 null).
- 상태 값: `RUNNING`(실행 중) · `OK` · `FAIL` · `SKIP`(처리 건수 0). 실패한 DB 배치 줄의 `affectedCount` 는 실패하기 전까지 처리한 건수일 수 있다(Java 배치는 null).

### 여러 개 고르기 (2026-12-16)
- 화면 `/settings/batches`: `batch.manage` 가 있으면 표 첫 칸 체크박스(쓸 수 없는 DB 배치 `available=false` 는 고르지 않음) + 머리 전체 고르기 → 바닥에 붙는 일괄 줄(게시글 관리·하이라이트·게시판 관리·인기글 관리와 같은 모양) 「N개 고름 · 켜기 N · 끄기 N · 고르기 풀기」. N 은 실제로 바뀌는 수(켜기 = 꺼진 것, 끄기 = 켜진 것). 확인 한 번(개수) → `POST /batch-jobs/bulk-toggle` → 돌려받은 목록으로 바꾸고 결과 토스트(일부 실패면 처리·못 함 수). 목록이 바뀌면 남은 배치만 고른 채로 둔다.
- 일괄에 넣은 것: **켜기·끄기**만 — 되돌릴 수 있고(다시 켜면 주기대로) 여러 배치에 같은 뜻이다.
- 넣지 않은 것: **지금 실행·파라미터 지정 실행**(실제 작업을 돌린다 — 정산·등급 반영·정리처럼 되돌릴 수 없는 일이 있고, 배치마다 파라미터·단계·실행 중 잠금이 달라 하나씩 확인해야 한다) · **주기 변경**(배치마다 다른 값이고 Java 6칸·pg_cron 5칸 문법도 달라 여러 개에 같은 식을 걸 뜻이 없다) · **로그 보기**(화면 이동).
- 배치 정의·등록(카탈로그) 코드는 건드리지 않았다.

## 프론트 타입과의 차이 (연결 완료 — 아래는 연결 당시 기록이며 화면은 이미 반영했다)
1. `BatchStatus` 에 **`RUNNING`** 이 없다 — 서버는 실행 중인 줄과 마지막 실행 상태에 `RUNNING` 을 준다(`util-batch.ts`·`util-batch-messages.ts` 의 딱지와 필터에 추가).
2. 목업의 `jobName`(예: `audit-retention`)은 서버의 키(`audit-log-retention` …)와 다르다. **`source: 'POSTGRESQL'` 배치가 실제로 있다** — 목업의 「DB 가 돌립니다」 분기는 더는 「지금 실행 불가」가 아니다: DB 배치도 `runnable`(= `available`)이 true 면 **지금 실행·켜기/끄기·cron 수정이 모두 된다**(서버가 `cron.alter_job`·`CALL` 을 대신한다). `runnable=false`/`available=false` 일 때만 막고 `unavailableReason` 을 그대로 보인다.
3. 서버는 `i18n`/`descI18n` 을 null 로 준다(이름·설명이 이미 번역돼 있다). 목록 호출은 `Accept-Language` 를 따른다.
4. 새 칸(`nextRunAt`·`defaultSchedule`·`category`·`running`·`available`·`unavailableReason`·`scheduleZone`·`logId`·`trigger`·`operatorName`)과 cron 수정·로그 상세·기간/실행 방식 필터는 화면에 아직 없다. cron 입력칸을 만들 때 **source 별 문법 안내**(6칸 / 5칸)가 필요하고, 서버가 틀린 식에 `fields.schedule` 문구로 어느 문법인지 알려 준다.
5. 지금 실행은 **`batch.run`** 권한이고 켜기/끄기는 `batch.manage` 다(목업 주석의 「권한 구분 미정」이 정해졌다).

## 0-2 보강: 요청 표 · 실행 상세 · 다시 실행 (화면 확정 2026-10-23 · 서버 구현·화면 연결 2026-10-23)
정책 원천은 `docs/domain/commerce.md` 15-2~15-4, 결정은 `commerce-foundation-contract.md` 6·7·16. 이 절이 위 「API」 표의 `POST …/run` 과 「가정」의 「지금 실행은 요청 스레드에서 끝날 때까지」를 대신한다.

### 화면 (admin-web — 실제 서버 연결 완료 2026-10-23. 개발자 화면 확인 전)
| 경로 | 바뀐 것 |
|---|---|
| `/settings/batches` | 「지금 실행」 = 요청만 넣는다(토스트 「요청했습니다 · 요청 #번호」). 대기·실행 중이면 행 딱지 + 단추 잠금 + 3초마다 목록 다시 읽기. 대기 30초 넘으면 「배치를 켠 서버가 요청을 아직 집지 않았어요」. 파라미터/고를 단계가 있는 배치는 지금 실행 **왼쪽**에 「파라미터 지정 실행」 아이콘(없는 행도 자리를 비워 줄을 맞춘다). 마지막 실행의 「상세 보기」는 같은 화면 서랍 |
| `/settings/batch-logs` | 행 클릭·행 끝 「상세 보기」 단추 → 같은 화면 서랍. 실행 방식 칸에 「실패 지점부터」/「실패 건만」 딱지, 건수 칸 「처리 · 실패 n」. 거르기·쪽은 주소 쿼리 |
| 실행 상세 서랍(`?run=<logId>`, 두 화면 공통 `BatchRunDetailDrawer`) | 머리 단추 「지금 실행」·「파라미터 지정 실행」·「실패 지점부터 다시」·「실패 건만 다시 (N건)」·「다시 조회」(실행 단추는 `batch.run`). 요청 상태 띠(대기 → 실행 중 → 끝남 + 새 실행 링크), 실행 정보, 건수 4칸(읽음·처리·실패·건너뜀)+체크포인트, 파라미터, 이어 받은/이어 준 실행, 단계별 진행, 실패 건(미해결/해결/전체, 10건씩), 오류 사유. 실행 중이거나 요청이 진행 중이면 3초마다 다시 읽는다. 서랍 안 링크는 서랍 내용만 바꾼다(← 로 앞 실행) |
- 타입의 기준: `apps/admin-web/app/composables/batch/api/useBatchApi.types.ts`(`BatchRunRequestView`·`BatchRunDetailView`·`BatchRunStepView`·`BatchRunFailureView`·`BatchParamDef`·`BatchStepDef`).

### API (`/api/admin`)
| | 권한 | 내용 |
|---|---|---|
| `POST /batch-jobs/{jobName}/run` `{params?, steps?}` | `batch.run` | **202 `BatchRunRequestView`** — 요청 표에 넣고 바로 돌아온다. 꺼져 있어도 돈다. 409 `BATCH_RUNNING`(실행 중이거나 끝나지 않은 요청이 있음) · 409 `BATCH_UNAVAILABLE` · 400 `VALIDATION` `fields.params.<이름>`/`fields.steps` |
| `GET /batch-requests/{requestId}` | `batch.read` | `BatchRunRequestView` · 404 `BATCH_REQUEST_NOT_FOUND` |
| `GET /batch-logs/{logId}` | `batch.read` | `BatchRunDetailView`(기존 상세 칸 + 아래). 404 `BATCH_LOG_NOT_FOUND` |
| `GET /batch-logs/{logId}/failures?resolved&page&size` | `batch.read` | `{items: BatchRunFailureView[], total, page, size}`, 일어난 시각 최근순 |
| `POST /batch-logs/{logId}/resume` | `batch.run` | 202 요청(`RESUME`) · 409 `BATCH_RUNNING` · 409 `BATCH_NOT_RESUMABLE` |
| `POST /batch-logs/{logId}/retry-failures` | `batch.run` | 202 요청(`RETRY_FAILED`) · 409 `BATCH_RUNNING` · 409 `BATCH_NO_FAILURES` |
- `BatchJobView` 에 `lastRunId` · `pendingRequest`(PENDING/RUNNING 요청, 없으면 null) · `params: BatchParamDef[]` · `steps: BatchStepDef[]`(한 단계짜리도 1개) · `resumable` 을 더한다. `BatchLogView` 에 `runMode`(`NORMAL`/`RESUME`/`RETRY_FAILED`) · `failedCount`(DB 배치는 null).
- 요청 `kind`: `NOW`(지금 실행·파라미터 지정 실행) · `RESUME` · `RETRY_FAILED`. `status`: `PENDING` → `RUNNING`(배치를 켠 서버가 집음, `runId` 생김) → `DONE` 또는 `REJECTED`(집을 때 이미 실행 중 등 — `message` 에 사유). `steps` 는 모두 돌리면 null.
- 감사: 요청을 넣을 때 `BATCH_RUN`(종류·요청 번호).

### 확정 규칙 (화면 단계에서 정함)
1. 실행 단위 건수: 읽음·처리·건너뜀 = **주 단계**의 건수, 실패 = **단계 합**. 예외: 모든 단계가 같은 일을 다른 대상에 하는 작업(`BatchJob.countsAllSteps()` — 지금은 데이터 키 교체 `data-key-rotation`, 칸마다 한 단계)은 읽음·처리·건너뜀도 단계 합(2026-11-05).
2. 고를 수 없는 단계(`selectable=false`)는 단계를 골라 실행해도 **늘 돈다**.
3. 한 실행은 **한 번만 이어 받는다** — 이어 받은(RESUME) 실행이 있으면 `canResume=false`. 이어 받은 실행이 또 실패하면 그 실행에서 다시 이어 받는다.
4. 「실패 건만 다시」에서 또 실패한 건은 **새 실행에 새 줄**(시도 = 원래 + 1)로 남고 원래 줄은 미해결인 채 시도 횟수만 +1. 성공한 건은 원래 줄을 해결 표시(`resolvedByRunId` = 새 실행).

### 서버 구현 결과 (2026-10-23 — 구조·시험은 `commerce-foundation-contract.md` 「0-2 구현 결과」)
- 위 API 그대로. 「지금 실행」의 본문은 선택(`{params?, steps?}`), 202 + `BatchRunRequestView`. 409 순서: 없는 배치 404 → 쓸 수 없는 DB 배치 `BATCH_UNAVAILABLE` → 실행 중·끝나지 않은 요청 `BATCH_RUNNING` → 400 `VALIDATION`. 재실행은 `BATCH_NOT_RESUMABLE`/`BATCH_NO_FAILURES` 검사 뒤 `BATCH_RUNNING`.
- 검사: 빈 값은 안 보낸 것으로 본다. `DATE` = 있는 날짜 `YYYY-MM-DD` · `LONG` = 1 이상 정수 · `STRING` = 200자까지. **작업이 정의하지 않은 파라미터 이름은 `fields.params` 한 칸**(입력한 이름을 경로에 쓰지 않는다). 단계는 고를 수 있는 단계만, 빈 목록은 거절.
- 건수: 「실패 건만 다시」 실행의 읽음·처리·건너뜀은 **돈 단계의 합**(실패 건이 주 단계가 아닌 단계에 있을 수 있어서 — 목업과 같다). 그 밖은 확정 규칙 1. 처리·실패가 모두 0 이면 SKIP, 실패 건이 한도 안이면 실행은 OK(실패 건은 「실패 건만 다시」로). 실패 한도를 넘으면 FAIL(`batch.error.failure-limit`, 사유 글 없음 — 문구 키). 실행 중인 Java 실행의 상세 건수는 단계 건수로 계산해 보인다.
- 「실패 건만 다시」에서 대상이 없어진 건은 건너뜀으로 세고 해결 표시한다.
- 단계·파라미터 이름 문구: `batch.job.<키>.step.<단계>` → 없으면 공통 `batch.step.<단계>`(`main` = 「실행」) → 없으면 키. 파라미터 `batch.job.<키>.param.<이름>`(+`.help`, 없으면 null). 대상 종류 `batch.target.<코드>` → 없으면 코드.
- DB 배치: 상세의 단계는 실행 줄로 만든 한 단계(`main`, 처리 건수만), `failedCount`·`readCount`·`skippedCount` null, 재실행 불가. 「지금 실행」도 요청 표를 거쳐 배치를 켠 서버가 `CALL` 한다(그동안 요청은 `RUNNING`, 실행 링크는 끝난 뒤 생긴다).
- `nodeId` 는 문자열로 낸다. 감사 `BATCH_RUN` 의 `detail` = 종류·요청 번호(+ 원래 실행·고른 단계).
- 지금 있는 Java 배치 `file-orphan-cleanup` 은 한 단계(`main`)·파라미터 없음·재시작 불가이고 건별 실패를 기록하지 않는다(저장소 삭제는 트랜잭션으로 되돌릴 수 없어 덩어리 처리 도우미를 쓰지 않았다).

## DB 배치 (저장 프로시저 + pg_cron)

### 구조
- **실행 주체는 DB**(pg_cron)다. 서버를 몇 대 띄우든 DB 가 한 번만 돌린다 — 앱 락이 필요 없다. 관리자 서버가 내려가 있어도 돈다(공개 서버만 있는 설치에서도 돈다). 사용 여부·현재 cron 은 **`cron.job` 이 원천**이고(`batch_jobs` 에 두지 않는다 — 옮겨 적으면 어긋난다), 이름·설명·분류는 코드(`BatchCatalog` 의 `POSTGRESQL` 줄 + 메시지 번들 `batch.job.<키>.name/desc`)다. 기본 cron·프로시저 이름은 마이그레이션이 `batch_db_jobs` 표에 둔다.
- **로그는 같은 `batch_runs` 표**다(`source='POSTGRESQL'`). 프로시저가 직접 쓴다: 시작(`RUNNING`) → 끝(`OK`/`SKIP`/`FAIL`), 처리 건수, 요약(`message_key` + 인자 JSON — 서버가 요청 언어로 푼다), 실패 사유(SQLSTATE + 메시지 첫 줄, 이메일·password/token 값·`(칸)=(값)` 의 값을 가려 500자). 덩어리마다 COMMIT 하므로 시작 줄은 바로 보이고, 중간에 실패해도 그때까지 지운 건수와 사유가 남는다.
- **동시 실행 방지**: Java 배치와 같은 어드바이저리 잠금(`pg_try_advisory_lock(7340002, hashtext(키))`)을 프로시저가 쥔다 + `batch_runs` 유일 색인(RUNNING 하나·예약 시각마다 한 줄). pg_cron 이 도는 중에 「지금 실행」을 누르면 프로시저가 아무것도 하지 않고 돌아와 앱이 409 `BATCH_RUNNING` 을 준다. DB 가 죽어 남은 `RUNNING` 줄은 다음 실행 시작 때(또는 관리자 서버의 주기 점검이) `FAIL`(`batch.error.interrupted`)로 닫는다.
- **마이그레이션**(Flyway shared): `V20__db_batches.sql`(`batch_runs.source`, `batch_db_jobs`, `batch_params`, 색인 2개) + 반복 마이그레이션 `R__batch_00_helpers.sql`(공통 함수) · `R__batch_1x_<이름>.sql`(배치마다: 프로시저 + 설정 기본값 + `batch_define`). 반복 마이그레이션은 내용이 바뀌면 다시 적용되고 모두 멱등이다.

### 설치·설정
| 환경 | 이미지 | 설정 |
|---|---|---|
| local · dev compose | `docker/postgres/Dockerfile` (공식 `postgres:18` + `postgresql-18-cron`, 앱 compose 가 `build:` 로 만든다) | compose `command`: `shared_preload_libraries=pg_cron` · `cron.database_name=irobit`(앱 DB 와 같아야 한다) · `cron.use_background_workers=on` · `cron.timezone=Asia/Seoul` |
| 설치형(`installer/`) | `installer/templates/postgres/Dockerfile`(위의 사본)을 설치기가 `<프로젝트>-postgres:18` 로 빌드. `make-package.sh` 가 패키지에 넣는다 | 위와 같은 `command` (`templates/compose.yml`) |
| 운영(DB 전용 EC2 — **RDS 는 쓰지 않는다**, 사용자 결정 2026-11-04) | `docker/prod/compose.db.yml` — 위와 같은 `docker/postgres/Dockerfile` | 위와 같은 `command`(+ `max_connections=200`). 확장은 관리자 앱이 뜰 때 만든다(`DB_USERNAME` 이 슈퍼유저). 참고: pg_cron 이 GMT 로 도는 서버(RDS 등)에 올리게 되더라도 기본 cron 은 한국시간 값을 `cron.timezone` 에 맞춰 환산해 등록한다(`batch_daily_cron`) |
- 이유: `CREATE EXTENSION pg_cron` 은 슈퍼유저 권한이, 패키지·`shared_preload_libraries`·`cron.database_name` 은 서버 설치·재기동이 필요해 **앱이 대신 못 한다**. 그래서 이미지/서버 설정은 설치 쪽이 맡고, 앱(Flyway)은 가능한 만큼만 한다 — 확장이 없으면 만들 수 있을 때만 만들고(`batch_enable_pg_cron()`: 패키지·설정이 맞고 앱 계정이 슈퍼유저일 때) 아니면 건너뛴다. 처음 만드는 DB 는 이미지의 init 스크립트(`10-pg-cron.sh`)가 슈퍼유저로 `CREATE EXTENSION` 한다.
- **pg_cron 이 없어도 서버는 뜬다.** 마이그레이션은 확장 유무를 검사해(`batch_pg_cron_status()`) 등록을 건너뛰고, 관리자 서버는 기동 때 `batch_enable_pg_cron()`+`batch_register_missing()` 을 시도하다 실패해도 경고 로그만 남긴다. 그때 목록에서 DB 배치는 `available=false` + `unavailableReason`(`MISSING_PACKAGE` 서버에 패키지 없음 · `NOT_PRELOADED` 서버 설정에 없음 · `WRONG_DATABASE` `cron.database_name` 이 다른 DB · `NOT_CREATED` 확장 미생성(슈퍼유저가 해야 함) · `NO_PERMISSION` cron 스키마 권한 없음 · `UNREADABLE` · `NOT_REGISTERED` DB 에 미등록)이고, Java 배치는 영향이 없다. 프로시저 자체는 항상 만들어지므로 DBA 가 `CALL batch_…()` 로 직접 돌릴 수 있다.
- **pg_cron 을 나중에 도입한 설치**: 서버 설정+재기동+확장 생성(또는 앱 계정이 슈퍼유저면 생략) 뒤 관리자 서버를 한 번 재시작하면 기동 때 `batch_register_missing()` 이 빠진 배치를 기본 cron 으로 등록한다.
- **이미 설치된 환경(pg_cron 없음) 업그레이드**: ① 새 이미지를 만든다(local·dev: `docker compose up -d --build` — 볼륨은 그대로, PostgreSQL 18 호환). 설치형: 설치 폴더에서 `docker build -t <프로젝트>-postgres:18 <패키지>/templates/postgres`, `compose.yml` 의 postgres 에 `image: <프로젝트>-postgres:18`·`pull_policy: never`·위 `command` 를 넣고 `docker compose up -d postgres`. ② 앱을 새 버전으로 올린다 — Flyway 가 V20 과 R__ 를 적용하고 관리자 서버가 기동 때 확장을 만들고(`POSTGRES_USER` 가 슈퍼유저) 배치를 등록한다. 앱을 올린 뒤에 DB 를 바꿨다면 ②를 한 번 더(관리자 서버 재시작). 확장 생성이 막혀 있으면(슈퍼유저 아님): `psql -U <슈퍼유저> -d irobit -c 'CREATE EXTENSION pg_cron'` 한 번.
- **cron 시간대를 나중에 바꾸면**(`cron.timezone`) 이미 등록된 cron 식은 옛 시간대 기준 숫자 그대로라 시각이 어긋난다 — 바꾸지 않는 것을 권한다. 바꿨다면 `cron.alter_job` 으로 식을 다시 맞춘다.

### 프로시저 규약 (새 DB 배치를 만들 때) — `.claude/guides/backend/db-batch.md`
1. `BatchCatalog` 에 `XXX("키", 분류, BatchSource.POSTGRESQL, null, true)` 한 줄 + 메시지 번들 두 곳(`batch.job.<키>.name/desc`, 결과 요약 `batch.result.…` + `….none`) — **카탈로그에 한 줄만 있고 SQL 이 없으면 목록에 「미등록」(`NOT_REGISTERED`)으로 보이고, SQL 만 있고 카탈로그에 없으면 목록에 나오지 않는다**(pg_cron 에는 남는다).
2. 반복 마이그레이션 `R__batch_<번호>_<이름>.sql`: 프로시저 `batch_<키의 하이픈을 밑줄로>(p_trigger text DEFAULT 'SCHEDULED', p_operator bigint DEFAULT NULL, INOUT p_run_id bigint DEFAULT NULL)`(plpgsql). 본문 순서: `batch_run_begin`(NULL 이면 이미 도는 중 → RETURN) → `COMMIT` → 덩어리 루프(`BEGIN … EXCEPTION WHEN OTHERS` 안에서 일하고 블록을 나온 뒤 `COMMIT`; 실패는 `batch_error_text` 로 담아 루프 탈출) → `batch_run_close(…)` → `COMMIT`. 기존 `R__batch_1x` 파일을 복사해 시작한다. 설정값은 `batch_param_seed`(처음에만 넣음)+`batch_param`(읽기, 범위 밖이면 기본값). 끝에 `SELECT batch_define('키', '프로시저', 시, 분)` — 한국시간 시각을 pg_cron 시간대로 환산해 **pg_cron 에 없을 때만** 등록한다(있으면 운영자가 바꾼 cron·사용 여부를 건드리지 않는다).
3. 규칙: `EXCEPTION` 블록 안에서는 `COMMIT` 할 수 없다(블록을 닫은 뒤 한다). 대량 삭제는 덩어리(기본 5000)+한 번 실행 상한(기본 100000). 처리 건수 0 은 SKIP. 비밀값을 메시지에 싣지 않는다(`batch_error_text` 가 한 번 더 가린다). 이미 적용된 `V` 파일은 고치지 않는다 — 프로시저는 `R__` 를 고친다(체크섬이 바뀌면 다음 기동에 다시 적용).
4. **기본 cron 을 바꾸는 릴리스**: 이미 등록된 곳에는 반영되지 않는다(운영자 값 보존). 꼭 바꿔야 하면 새 `V` 마이그레이션에서 `cron.alter_job` 을 부르되 pg_cron 이 있을 때만(`batch_pg_cron_ready()`).

### cron 문법 차이
| | JAVA | POSTGRESQL (pg_cron) |
|---|---|---|
| 칸 | 6칸: 초 분 시 일 월 요일 | 5칸: 분 시 일 월 요일 (+ `N seconds` 형식) |
| 시간대 | `Asia/Seoul`(`irobit.batch.zone`) | pg_cron 의 `cron.timezone` (우리 구성 `Asia/Seoul`, 기본 `GMT`) |
| 특수 | `?` `L` `W` `#` `@daily` 등 Spring 문법 | 일 칸 `$`(말일), 월·요일 영문 이름. `? L W #` `@daily` 는 **거절** |
| 간격 하한 | 앞으로 64번의 실행에서 인접 간격 ≥ 60초 | 같다. `N seconds`(1~59초)는 하한 때문에 거절 |
| 일·요일 동시 지정 | AND | pg_cron(Vixie)은 OR — `nextRunAt` 이 어긋날 수 있다(둘 다 지정하는 식은 쓰지 않는 것을 권한다) |
- 서버가 이미 정규화(공백 정리)해 `cron.alter_job` 에 넘기고, pg_cron 이 거절하면 같은 400 `fields.schedule` 로 답한다.

### 등록된 DB 배치 (정리 배치 — 안 쌓이게, 그리고 업무 배치 `grade-promotion`)
- **`grade-promotion` 「등급 일수 승급」(MEMBER, 매일 04:30 KST)** — 정리가 아니라 **업무 배치**다. 예전 Java 배치를 사용자 지시로 DB 배치로 옮겼다(키를 이어 써서 로그·화면 이름이 그대로). 규칙·설정값·잠금은 `roles-contract.md` 「배치 인프라 결과」, 구현은 `R__batch_15_grade_promotion.sql`. **같은 판정이 Java(`GradePromotionService.promoteAll`/`promoteOnEvent`, `GradeRepositoryQDSL#promotable`)에도 있어 둘은 같이 고친다**(서로를 가리키는 주석이 있다). pg_cron 이 없으면 이 배치가 돌지 않아 승급이 멈춘다 → 기동 때 WARN 로그(`pg_cron 이 없어 DB 업무 배치 'grade-promotion' 가 돌지 않는다`)와 목록의 「사용 불가」+이유. DBA 는 `CALL batch_grade_promotion();` 으로 직접 돌릴 수 있다. Java 폴백은 없다.
`docs/features/roles-contract.md` 「배치 인프라 결과」의 표를 본다. 설정값(`batch_params`)은 `UPDATE batch_params SET param_value = … WHERE job_key = … AND param_key = …` 로 바꾼다(화면은 후속). 범위를 벗어난 값은 무시하고 기본값을 쓴다.
- 운영 확인 쿼리: `SELECT jobname, schedule, active FROM cron.job;` · `SELECT * FROM cron.job_run_details ORDER BY start_time DESC LIMIT 20;`(pg_cron 자체 기록 — 프로시저 밖의 실패가 여기 있다) · `SELECT * FROM batch_runs WHERE source='POSTGRESQL' ORDER BY started_at DESC LIMIT 20;`

## 가정 / 미확정
- 등급 승급 시각(04:30 KST 하루 한 번)·cron 간격 하한 60초·`batch.run` 을 지금 실행에만 쓰는 것, **DB 배치의 보관 기간·시각(03:00~03:40 KST)·덩어리 5000·상한 100000(등급 승급은 상한 1000000)** 은 **가정**.
- ~~지금 실행은 요청 스레드에서 끝날 때까지 돈다~~ → 0-2 에서 요청 표(202 + 상태 다시 읽기)로 바꿨다(위 「0-2 보강」).
- 알림(배치 실패 알림)·실행 이력의 상세 처리 내역(건별)·감사 로그 조회 화면·`batch_params` 를 고치는 화면은 후속.
- 서버가 내려가 있던 동안 놓친 Java 배치 예약은 따라잡지 않는다(다음 시각부터). DB 배치는 DB 가 내려가 있던 동안 놓친 시각을 pg_cron 이 따라잡지 않는다.
- **정책이 없어 DB 배치로 만들지 않은 것**: 탈퇴 회원(`users.deleted_at`) 개인정보 파기, 이메일 인증을 끝내지 않은 가입 계정 정리 — 보관 기간 정책 확정 뒤에 추가한다. **탈퇴 쪽 정책은 `docs/domain/commerce.md` 17-3 으로 확정(2026-10-23)**: 개인정보는 탈퇴 즉시 익명화(회원 행은 지우지 않음), 거래 기록(포인트 원장·결제·주문·환불)은 마지막 거래일부터 5년, 재가입 제한 해시는 30일 — 배치는 탈퇴 기능과 함께 만든다(분담은 commerce.md 15-5). 미인증 가입 계정 정리는 여전히 정책 없음. 세션 표(`spring_session`, `admin_spring_session`)는 Spring Session 이 매분 정리하므로 배치를 두지 않았다(아래 표).

## 배치 합치기(2026-12-16)
사용자 결정(2026-12-16): 같은 일을 하는 작은 배치를 묶어 목록·로그를 줄인다. 일(규칙) 자체는 그대로이고, 묶인 일은 단계(Java) 또는 대상(DB 프로시저)으로 남아 따로 실패한다.

| 새 배치(키 · 시각 KST) | 합친 옛 배치 | 방식 |
|---|---|---|
| `point-popular-reward` · 00:00 「인기글 보상·칭호 자동 판정」 | `title-auto-grant`(00:10) | Java 단계 `pick`(고를 수 없음, 인기글을 한 번만 뽑는다) → `reward` → `title`. 칭호는 지급 뒤. 칭호 다시 판정은 `title` 단계만 골라 돈다(`AdminTitleService.retro`) |
| `biz-payment-due-notice` · 매시 05분 | `biz-schedule-notice`(매시 15분) | Java 단계 `payment-due` → `start` → `end`(`BizApplicationNoticeJob`) |
| `file-orphan-cleanup` · 03:45 「저장소 파일 정리」 | `jjal-cleanup`(03:55) · `hotdeal-cleanup`(04:05) | Java 단계 `files` → `jjal` → `hotdeal-og` → `hotdeal-revisions`(`StorageCleanupJob`) |
| `board-post-partitions` · 00:20 「DB 조각 관리」(메인 DB) | `deal-click-partitions`(00:50) · `ad-view-mark-cleanup`(04:15) | 프로시저 `batch_board_post_partitions` 의 대상 ①글 ②클릭 판정 ③광고 판정(대상마다 COMMIT, 실패는 `[대상]` 을 붙여 모아 FAIL). 광고 보관 일수 = `board-post-partitions.ad_view_retention_days`(옛 `retention_days` 를 V355 가 옮김) |
| `analytics-page-view-partitions` · 00:25 「방문 통계 조각 관리」(분석 DB) | `analytics-visit-mark-cleanup`(00:35) · `analytics-period-mark-partitions`(00:55) | 프로시저 `batch_analytics_page_view_partitions` 의 대상 ①원본 ②방문 판정 ③주·월 판정. 메인 DB 와 섞지 않는다(`IROBIT_ANALYTICS_DB_URL`) |

- **마이그레이션**: shared **V355**(`V355__batch_merge_partition_jobs.sql`) · analytics **V9**(`V9__analytics_batch_merge_partition_jobs.sql`). pg_cron 을 쓸 수 있을 때만 옛 작업을 `cron.unschedule`(못 지우면 WARNING 만), 옛 `batch_db_jobs`·`batch_params` 줄과 프로시저를 지운다. 조각을 만들고 지우는 함수(앱 `BoardPartitionBootstrap`·`DealQueries`·`PublicAdStore`·`VisitFlusher`·`AnalyticsWriteStore` 도 부름)는 그대로. 옛 R__ 파일(`R__batch_33`·`43`, `R__analytics_11`·`16`)은 지우지 않고 함수만 남겼다(지우면 Flyway 가 「적용됐는데 파일 없음」으로 멈춘다).
- **Java 배치 키**: 옛 키 `title-auto-grant`·`biz-schedule-notice`·`jjal-cleanup`·`hotdeal-cleanup` 은 카탈로그에서 빠져 `batch_jobs` 줄이 관리자 서버 기동 때 지워진다(`BatchCatalogSynchronizer`). 옛 키로 남은 대기 요청은 집히지 않는다. 옛 실행 기록의 결과 문구 키는 번들에 남겼다.
- **배포 주의**: 새 jar 로 마이그레이션한 DB 에 **옛 jar 를 띄우지 않는다** — 옛 R__ 가 다시 적용돼 옛 크론을 다시 등록한다. 배포 뒤 확인: `SELECT jobname, schedule, active FROM cron.job WHERE jobname IN ('deal-click-partitions','ad-view-mark-cleanup','analytics-visit-mark-cleanup','analytics-period-mark-partitions');` → 0줄이어야 한다(남았으면 `SELECT cron.unschedule(jobid)`). `SELECT job_key FROM batch_db_jobs` 에도 옛 키가 없어야 한다.
- **함께 고친 것**: `dm-retention` 주석·문서를 실제 등록 시각 04:20 으로(등록은 그대로). 관리자 서버의 `GroupBuyStateScheduler`(60초 네 바퀴)·`StockLiveScheduler`(5초)에 워커 키 어드바이저리 잠금(`BatchLockService`) — 관리자 서버가 여러 대여도 한 대만 돈다.
- **남긴 것**: admin-web 문구(`visitAnalytics` 크론 이름, 개인정보 처리방침 템플릿의 배치 키 언급)는 화면 담당 후속.
