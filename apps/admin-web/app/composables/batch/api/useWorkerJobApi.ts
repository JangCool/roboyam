import type { WorkerJobBulkResult, WorkerJobBulkToggleRequest, WorkerJobToggleRequest, WorkerJobView } from '~/composables/batch/api/useWorkerJobApi.types';

/**
 * 상시 작업 API — 서버 주소 문자열(`/api/admin/worker-jobs…`)이 있는 **유일한 곳**이다. 상태는 없다.
 *
 * 계약(`docs/features/batch-workers-contract.md` 「API 후보」): 오류는 모두 `ApiError`(useApiClient)로 던져진다.
 *   - `GET  /api/admin/worker-jobs` → 200 `WorkerJobView[]` (`batch.read`)
 *   - `PUT  /api/admin/worker-jobs/{key}` `{ enabled, reason? }` → 200 **바뀐 목록 전체** (`batch.manage`) · 400 `VALIDATION` `fields.reason` · 404
 *   - `POST /api/admin/worker-jobs/bulk-toggle` `{ keys, enabled, reason? }` → 200 `{ jobs, done, failed }` (`batch.manage`) · 같은 이유 검사
 */
const PATH = {
    jobs: '/api/admin/worker-jobs',
    bulkToggle: '/api/admin/worker-jobs/bulk-toggle',
    job: (key: string) => `${PATH.jobs}/${encodeURIComponent(key)}`,
};

export function useWorkerJobApi() {
    const auth = useAdminAuthApi();
    const client = useApiClient({ refreshCsrf: () => auth.me() });

    return {
        /** 상시 작업 목록(상태·마지막 성공·최근 실패) */
        loadJobs: (): Promise<WorkerJobView[]> => client.get<WorkerJobView[]>(PATH.jobs),

        /** 한 개 켜고 끈다. 바뀐 목록 전체를 돌려받는다 */
        toggle: (key: string, body: WorkerJobToggleRequest): Promise<WorkerJobView[]> => client.put<WorkerJobView[]>(PATH.job(key), body),

        /** 고른 작업을 한 번에 켜고 끈다 — 작업마다 따로 처리한 결과와 처리 뒤 목록 전체 */
        bulkToggle: (body: WorkerJobBulkToggleRequest): Promise<WorkerJobBulkResult> => client.post<WorkerJobBulkResult>(PATH.bulkToggle, body),
    };
}
