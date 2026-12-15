import type { StockChatMessage, StockChatSent } from '~/composables/stock/api/useStockApi.types';
import type { StockChatStickerCatalog, StockChatStickerPinnedList, StockChatStickerRank, StockChatStickerRankPeriod, StockChatStickerSendRequest } from '~/composables/stock/api/useStockChatStickerApi.types';

/**
 * 채팅 스티커 API(docs/features/stock-chat-sticker-contract.md 「API」) — 서버 주소 `/api/stock/chat/stickers…` 가 있는 유일한 곳. 상태는 없다.
 *  - `GET  /api/stock/chat/stickers` → `StockChatStickerCatalog`(켠 상품 순서대로 + `sendIntervalSec`·`pinSec`·`nextSendAt`)
 *  - `POST /api/stock/chat/stickers/send {stickerId, qty, message}`(회원) → `StockChatSent`(메시지에 `sticker`). 실시간은 기존 SSE `message` 에 같은 모양
 *      · 간격 `429 CHAT_STICKER_TOO_FAST`(`retryAfterSeconds`) · 채팅 제한 `403 CHAT_RESTRICTED` · `400 VALIDATION`(`fields.stickerId`·`qty`·`message`) · 링크 `CHAT_LINK` · 홍보 낱말 `CHAT_BLOCKED_WORD`
 *  - `GET  /api/stock/chat/stickers/pinned` → 지금 머무는 스티커 메시지(새것부터, 최대 20)
 *  - `GET  /api/stock/chat/stickers/rank?period=DAY|WEEK|MONTH` → 순위(1~10위 · 참여 수 · 나 · 초기화 시각)
 */
const PATH = {
    stickers: '/api/stock/chat/stickers',
    send: '/api/stock/chat/stickers/send',
    pinned: '/api/stock/chat/stickers/pinned',
    rank: '/api/stock/chat/stickers/rank',
};

export function useStockChatStickerApi() {
    const auth = useAuthApi();
    const client = useApiClient({ refreshCsrf: () => auth.me() });

    return {
        /** 고르기 창 상품 목록 + 보내기 간격 · 머무는 시간 */
        catalog: (signal?: AbortSignal): Promise<StockChatStickerCatalog> =>
            // REAL:
            client.get<StockChatStickerCatalog>(PATH.stickers, { signal }),

        /** 스티커 보내기(회원) — 만든 메시지(보통 메시지 보내기와 같은 `StockChatSent` 의 `message`, `sticker` 가 붙는다) */
        send: async (request: StockChatStickerSendRequest): Promise<StockChatMessage> =>
            // REAL:
            (await client.post<StockChatSent>(PATH.send, request)).message,

        /** 지금 위 띠에 머무는 스티커 메시지 */
        pinned: (signal?: AbortSignal): Promise<StockChatStickerPinnedList> =>
            // REAL:
            client.get<StockChatStickerPinnedList>(PATH.pinned, { signal }),

        /** 순위 — 오늘 · 이번 주 · 이번 달 */
        rank: (period: StockChatStickerRankPeriod, signal?: AbortSignal): Promise<StockChatStickerRank> =>
            // REAL:
            client.get<StockChatStickerRank>(PATH.rank, { query: { period }, signal }),
    };
}
