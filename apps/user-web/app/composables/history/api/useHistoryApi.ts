import type { HistoryBoardChronicle, HistoryPage, HistoryQuery } from '~/composables/history/api/useHistoryApi.types';

/**
 * 아이로빗 역사관 API(공개 사이트, 비회원도) — 역사관 주소 문자열이 있는 **유일한 곳**이다. 상태는 없다. 계약: `docs/features/pioneer-history-contract.md` 「API」 user.
 *
 *  - `GET /api/history?kind=&board=&cursor=&size=30` → `HistoryPage` — 최신이 위, 커서 쪽(`nextCursor`)
 *  - `GET /api/history/boards/{slug}` → `HistoryBoardChronicle` — 게시판을 고르면 위에 연혁 카드
 */
const PATH = {
    list: '/api/history',
    board: (slug: string) => `/api/history/boards/${encodeURIComponent(slug)}`,
};

export function useHistoryApi() {
    const client = useApiClient();

    return {
        /** 연표 한 쪽 */
        list: (query: HistoryQuery, signal?: AbortSignal): Promise<HistoryPage> =>
            client.get<HistoryPage>(PATH.list, {
                query: { kind: query.kind || undefined, board: query.board || undefined, cursor: query.cursor || undefined, size: query.size ?? 30 },
                signal,
            }),

        /** 게시판 연혁 카드 */
        board: (slug: string, signal?: AbortSignal): Promise<HistoryBoardChronicle> => client.get<HistoryBoardChronicle>(PATH.board(slug), { signal }),
    };
}
