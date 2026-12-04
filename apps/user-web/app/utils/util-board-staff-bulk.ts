import type { BoardSanctionWho, BoardStaffTools } from '~/composables/board/api/useBoardStaffApi.types';
import type { PostRow } from '~/composables/board/api/usePostApi.types';

/** 선택 목록에서 고를 수 없는 까닭 — 공지·고정 · 이미 숨긴 글 · 소모임 글 · 내 글 · 같은 게시판 운영진의 글 */
export type BoardStaffBulkBlock = 'PINNED' | 'HIDDEN' | 'GROUP' | 'MINE' | 'STAFF';

/** 일괄 제재 대상 한 명 — 회원은 회원 ID 로 한 번(여러 글을 골라도 한 번), 익명 글은 글마다(누구인지 모르므로) */
export interface BoardStaffBulkSanctionTarget {
    /** 화면 키 — `m:{회원 ID}` · `a:{글 ID}` */
    key: string;
    who: BoardSanctionWho;
    /** 보일 이름 — 익명이면 빈 글자(화면이 「익명 작성자」) */
    name: string;
    anonymous: boolean;
    /** 계기 글 — 그 사람의 고른 글 중 첫 글(익명은 그 글) */
    postId: string;
    /** 계기 글 제목 */
    title: string;
}

/** 일괄 제재 대상 나누기 결과 — 받을 수 있는 사람 · 뺀 글 수(비회원 글·탈퇴 회원 글) */
export interface BoardStaffBulkSanctionPlan {
    targets: BoardStaffBulkSanctionTarget[];
    /** 비회원 글 — 게시판 제재는 회원에게만(board-sanction-contract 「규칙」) */
    guestPosts: number;
    /** 탈퇴한 회원의 글 */
    withdrawnPosts: number;
}

/** 한 번에 고를 수 있는 글 수 — 한 쪽(20개)보다 넉넉히, 한 건씩 차례로 보내므로 너무 크지 않게 */
const BULK_MAX = 50;

/**
 * 게시판 목록 다중 선택·일괄 처리(매니저·스텝·운영자 회원 계정) 계산 — 게시판 목록 `/boards/{slug}` 의 「선택」 모드.
 * 일괄 처리는 서버에 새 API 없이 **이미 있는 단건 API 를 글마다 차례로** 부른다(board-staff-action-contract · board-sanction-contract).
 * 그래서 권한·처리 불가 대상·하루 한도·감사 기록·작성자 알림은 단건과 똑같이 서버가 한 건씩 판정한다 — 여기서 미리 빼는 것은 화면 편의뿐이다.
 */
export default class UtilBoardStaffBulk {
    static readonly BULK_MAX = BULK_MAX;

    /**
     * 「선택」 모드를 켤 수 있나 — 그 게시판 운영 도구가 있고 글 삭제나 제재 중 하나라도 할 수 있을 때
     * @param {BoardStaffTools | null} tools - 게시판 응답의 `viewer.staffTools`.
     * @returns {boolean} 켤 수 있으면 true.
     */
    static enabled(tools: BoardStaffTools | null): boolean {
        return Boolean(tools && (tools.abilities.postDelete || tools.abilities.sanction));
    }

    /**
     * 이 줄을 고를 수 없는 까닭 — 단건 ⋯ 메뉴가 빼는 것과 같다(공지·고정 · 이미 숨긴 글 · 소모임 글 · 내 글 · 같은 게시판 운영진의 글 `staffProtected`).
     * 운영진 글 표시가 없는 옛 응답이면 고를 수 있고, 서버가 `409 BOARD_STAFF_TARGET_PROTECTED` 로 막는다(결과에 「처리할 수 없는 글」).
     * @param {PostRow} row - 글 줄.
     * @param {boolean} pinnedRow - 고정 공지 자리의 줄인가.
     * @param {string | null} myId - 내 회원 ID.
     * @returns {BoardStaffBulkBlock | null} 까닭. 고를 수 있으면 null.
     */
    static blockOf(row: PostRow, pinnedRow: boolean, myId: string | null): BoardStaffBulkBlock | null {
        if (pinnedRow || row.pinned) return 'PINNED';
        if (row.hiddenReason) return 'HIDDEN';
        if (row.group) return 'GROUP';
        if (myId && row.author.memberId === myId) return 'MINE';
        if (row.staffProtected) return 'STAFF';
        return null;
    }

    /**
     * 일괄 제재 대상으로 나눈다 — 회원은 회원 ID 로 묶어 한 번만, 익명 글은 글마다, 비회원 글·탈퇴 회원 글은 뺀다. 고른 차례를 지킨다.
     * @param {PostRow[]} rows - 고른 글(고른 차례).
     * @returns {BoardStaffBulkSanctionPlan} 나눈 결과.
     */
    static sanctionPlan(rows: PostRow[]): BoardStaffBulkSanctionPlan {
        const targets: BoardStaffBulkSanctionTarget[] = [];
        const seen = new Set<string>();
        let guestPosts = 0;
        let withdrawnPosts = 0;
        for (const row of rows) {
            const a = row.author;
            if (a.kind === 'GUEST') {
                guestPosts++;
                continue;
            }
            if (a.kind === 'ANONYMOUS') {
                targets.push({ key: `a:${row.id}`, who: { anonymousPostId: row.id }, name: '', anonymous: true, postId: row.id, title: row.title });
                continue;
            }
            if (!a.memberId || a.name === null) {
                withdrawnPosts++;
                continue;
            }
            const key = `m:${a.memberId}`;
            if (seen.has(key)) continue;
            seen.add(key);
            targets.push({ key, who: { userId: a.memberId }, name: a.name, anonymous: false, postId: row.id, title: row.title });
        }
        return { targets, guestPosts, withdrawnPosts };
    }
}
