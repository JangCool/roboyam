/**
 * 상시 작업 API 가 주고받는 모양 — `docs/features/batch-workers-contract.md` 「API 후보」. 관리자 서버에서 몇 초~몇 분마다 계속 도는 `@Scheduled` 작업(배치 카탈로그 밖)이다.
 * ⚠ 서버(`/api/admin/worker-jobs`)를 화면과 함께 만드는 중이라, 실제 응답과 어긋나면 이 파일 한 곳만 맞춘다.
 * 시각은 배치 API 와 같은 UTC ISO(`Instant`) — 화면은 `useDisplayTime()` 으로 그린다. 이름·설명·`warn` 은 서버가 요청 언어로 풀어 준 글이다.
 */

/** 작업 묶음 — `BUSINESS` 업무(메일·결제·공동구매) · `CONTENT` 콘텐츠(시세·AI 회원·핫딜 초안) · `INFRA` 배치 기반(요청 집기·결과 알림) */
export type WorkerJobGroup = 'BUSINESS' | 'CONTENT' | 'INFRA';

/**
 * 서버가 판정한 상태 — 꺼짐 > 기록 없음 > 멈춤 > 정상(계약 「상태 판정」).
 * `OFF` 스위치가 꺼짐 · `NO_RECORD` heartbeat 줄이 없음 · `STALLED` 마지막 성공이 `3 × max(주기, 30초)` 보다 오래됨 · `OK` 정상
 */
export type WorkerJobState = 'OK' | 'STALLED' | 'NO_RECORD' | 'OFF';

export interface WorkerJobView {
    /** 작업 키 — `worker_heartbeats.worker_key`(예: `mail-outbox`) */
    key: string;
    /** 서버가 요청 언어로 풀어 준 이름 */
    name: string;
    /** 하는 일 — 서버 글 */
    description: string | null;
    /** 끄면 어떻게 되는지 한 줄 — 서버 글 */
    warn: string | null;
    group: WorkerJobGroup;
    /** 실제 설정값의 주기(초) — `irobit.…-poll-millis` 를 서버가 초로 */
    intervalSeconds: number;
    enabled: boolean;
    /** 끈 시각 — 켜져 있으면 null */
    disabledAt: string | null;
    /** 끈 운영자 이름 — 켜져 있으면 null */
    disabledBy: string | null;
    /** 끈 이유 — 콘텐츠 작업은 비어 있을 수 있다 */
    disabledReason: string | null;
    /** 마지막 성공 시각 — 기록이 없으면 null */
    lastSuccessAt: string | null;
    /** 마지막 성공에서 처리한 건수 — 모르면 null */
    lastCount: number | null;
    /** 최근 실패 시각 — 없으면 null */
    lastErrorAt: string | null;
    /** 최근 실패의 오류 한 줄 — 서버가 비밀값·개인정보를 가린 글 */
    lastError: string | null;
    /** 마지막으로 기록한 서버 번호(`NODE_ID`) */
    nodeId: number | null;
    state: WorkerJobState;
}

/** `PUT /api/admin/worker-jobs/{key}` — 업무·배치 기반 작업을 끌 때 `reason` 이 비면 400 `VALIDATION` `fields.reason` */
export interface WorkerJobToggleRequest {
    enabled: boolean;
    reason?: string;
}

/** `POST /api/admin/worker-jobs/bulk-toggle` — 같은 이유 검사 */
export interface WorkerJobBulkToggleRequest {
    keys: string[];
    enabled: boolean;
    reason?: string;
}

/** 일괄 켜고 끄기 결과 — 작업마다 따로 처리한 결과와 처리 뒤 목록 전체 */
export interface WorkerJobBulkResult {
    jobs: WorkerJobView[];
    done: string[];
    /** 못 한 작업 키와 까닭 코드(예: `WORKER_JOB_NOT_FOUND`) */
    failed: { key: string; code: string }[];
}
