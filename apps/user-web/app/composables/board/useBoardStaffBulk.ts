import type { BoardDetail } from '~/composables/board/api/useBoardApi.types';
import type { BoardSanctionKind, BoardSanctionReasonCode, BoardStaffActionReasonCode, BoardStaffQuota } from '~/composables/board/api/useBoardStaffApi.types';
import type { PostRow } from '~/composables/board/api/usePostApi.types';
import type { BoardStaffBulkSanctionTarget } from '~/utils/util-board-staff-bulk';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilBoardSanction from '~/utils/util-board-sanction';
import UtilBoardStaffAction from '~/utils/util-board-staff-action';

/** 일괄 제재 단계 — 사람마다 권장 단계(`RECOMMENDED`) 또는 모두 같은 단계 */
export type BoardStaffBulkSanctionStep = 'RECOMMENDED' | BoardSanctionKind;

/** 결과 한 줄 — 처리됨/못 함 + 까닭(서버 문구) */
export interface BoardStaffBulkResultLine {
    key: string;
    /** 글 제목 또는 대상 이름 */
    label: string;
    ok: boolean;
    /** 못 했을 때 까닭 · 제재했을 때 준 단계(`kind`) */
    message: string;
    kind?: BoardSanctionKind;
}

/** 한 번 돌린 결과 */
export interface BoardStaffBulkResult {
    action: 'DELETE' | 'SANCTION';
    done: BoardStaffBulkResultLine[];
    failed: BoardStaffBulkResultLine[];
}

/**
 * 게시판 목록 일괄 처리 흐름 — 고른 글을 **이미 있는 단건 API 로 한 건씩 차례로** 보낸다(서버 변경 없음).
 * 권한·처리 불가 대상·이미 숨김/삭제·하루 한도·감사 기록·작성자 알림은 단건과 똑같이 서버가 건마다 판정한다(board-staff-action-contract 정책 1~5 · board-sanction-contract 「규칙」).
 *  - 선택 삭제: `POST /api/board-staff/posts/{id}/delete {reasonCode}` 를 글마다. 실패는 그 글만 「못 함」(까닭 = 서버 문구)이고 다음 글로 간다.
 *  - 선택 제재: 고른 글의 작성자(회원은 한 번, 익명 글은 글마다)마다 `POST /api/board-staff/sanctions`. 「권장 단계」면 먼저 `GET …/sanctions/preview` 로 그 사람의 권장 단계를 읽고,
 *    이 게시판에서 진행 중인 쓰기 제한이 있으면 경고로 준다(결정 5 — 진행 중이면 경고만 된다). 같은 단계를 고르면 미리 읽지 않고 바로 주며, 이미 제한 중이면 서버가 `409 BOARD_STAFF_ALREADY_RESTRICTED`.
 *  - 하루 한도 초과·로그인 풀림·권한 없음이 오면 남은 건도 모두 같은 까닭으로 「못 함」 처리하고 멈춘다(보내 봐야 같은 답).
 * 성공·한도 초과 때 게시판의 `viewer.staffTools.post|sanction`(게시판 머리 운영 줄)을 같은 값으로 고친다 — 단건 흐름과 같다.
 */
export function useBoardStaffBulk(board: () => BoardDetail | null) {
    const api = useBoardStaffApi();
    const t = useTranslate();

    const running = ref(false);
    /** 진행 — 보낸 건 수 / 전체 */
    const progress = ref({ done: 0, total: 0 });

    function setQuota(field: 'post' | 'sanction', next: BoardStaffQuota | null, resetsAt: string | null): void {
        const tools = board()?.viewer.staffTools;
        if (!tools) return;
        tools[field] = next;
        if (resetsAt) tools.resetsAt = resetsAt;
    }

    /** 멈춰야 하는 거절인가 — 하루 한도·로그인·권한(남은 건도 같은 답) */
    function fatal(outcome: string): boolean {
        return outcome === 'DAILY_LIMIT' || outcome === 'LOGIN' || outcome === 'FORBIDDEN';
    }

    /**
     * 선택 삭제 — 글마다 차례로
     * @param {PostRow[]} rows - 고른 글.
     * @param {BoardStaffActionReasonCode} reasonCode - 사유(모든 글에 같게).
     * @returns {Promise<BoardStaffBulkResult>} 결과.
     */
    async function deletePosts(rows: PostRow[], reasonCode: BoardStaffActionReasonCode): Promise<BoardStaffBulkResult> {
        const result: BoardStaffBulkResult = { action: 'DELETE', done: [], failed: [] };
        running.value = true;
        progress.value = { done: 0, total: rows.length };
        let stop = '';
        try {
            for (const row of rows) {
                const line = { key: row.id, label: row.title };
                if (stop) {
                    result.failed.push({ ...line, ok: false, message: stop });
                } else {
                    try {
                        const res = await api.deletePost(row.id, { reasonCode });
                        setQuota('post', res.quota, res.resetsAt);
                        result.done.push({ ...line, ok: true, message: '' });
                    } catch (e) {
                        const outcome = UtilBoardStaffAction.outcomeOf(e);
                        const message = UtilBoardMessages.of(t, e);
                        if (outcome === 'DAILY_LIMIT') {
                            const limit = UtilBoardStaffAction.limitOf(e);
                            if (limit) setQuota('post', { limit: limit.limit, used: limit.used, remaining: Math.max(0, limit.limit - limit.used) }, limit.resetsAt);
                        }
                        if (fatal(outcome)) stop = message;
                        result.failed.push({ ...line, ok: false, message });
                    }
                }
                progress.value = { done: progress.value.done + 1, total: rows.length };
            }
        } finally {
            running.value = false;
        }
        return result;
    }

    /**
     * 선택 제재 — 작성자마다 차례로
     * @param {BoardStaffBulkSanctionTarget[]} targets - 대상(회원은 한 번, 익명 글은 글마다).
     * @param {BoardStaffBulkSanctionStep} step - 사람마다 권장 단계 또는 모두 같은 단계.
     * @param {BoardSanctionReasonCode} reasonCode - 사유.
     * @param {string | null} reasonText - 덧붙임(검사한 값).
     * @returns {Promise<BoardStaffBulkResult>} 결과.
     */
    async function sanction(targets: BoardStaffBulkSanctionTarget[], step: BoardStaffBulkSanctionStep, reasonCode: BoardSanctionReasonCode, reasonText: string | null): Promise<BoardStaffBulkResult> {
        const result: BoardStaffBulkResult = { action: 'SANCTION', done: [], failed: [] };
        const boardId = board()?.id ?? '';
        running.value = true;
        progress.value = { done: 0, total: targets.length };
        let stop = '';
        try {
            for (const target of targets) {
                const line = { key: target.key, label: target.anonymous ? t('boardStaffAction.bulkAnonymousTarget', { title: target.title }) : target.name };
                if (stop) {
                    result.failed.push({ ...line, ok: false, message: stop });
                } else {
                    try {
                        let kind: BoardSanctionKind = step === 'RECOMMENDED' ? 'WARNING' : step;
                        if (step === 'RECOMMENDED') {
                            const preview = await api.preview(boardId, target.who);
                            kind = preview.activeRestriction && UtilBoardSanction.isRestrict(preview.recommended) ? 'WARNING' : preview.recommended;
                        }
                        const res = await api.issue({
                            boardId,
                            ...target.who,
                            kind,
                            reasonCode,
                            reasonText,
                            // 익명 대상은 계기가 그 글이라 postId 를 보내지 않는다(계약)
                            postId: target.anonymous ? null : target.postId,
                            commentId: null,
                        });
                        setQuota('sanction', res.quota, res.resetsAt);
                        result.done.push({ ...line, ok: true, message: '', kind: res.kind });
                    } catch (e) {
                        const outcome = UtilBoardSanction.outcomeOf(e);
                        const message = UtilBoardMessages.of(t, e);
                        if (outcome === 'DAILY_LIMIT') {
                            const limit = UtilBoardSanction.limitOf(e);
                            if (limit) setQuota('sanction', { limit: limit.limit, used: limit.used, remaining: Math.max(0, limit.limit - limit.used) }, limit.resetsAt);
                        }
                        if (fatal(outcome)) stop = message;
                        result.failed.push({ ...line, ok: false, message });
                    }
                }
                progress.value = { done: progress.value.done + 1, total: targets.length };
            }
        } finally {
            running.value = false;
        }
        return result;
    }

    return { running, progress, deletePosts, sanction };
}
