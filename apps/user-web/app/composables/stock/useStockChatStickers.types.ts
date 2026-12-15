import type { Ref } from 'vue';
import type { StockChatMessage } from '~/composables/stock/api/useStockApi.types';
import type { StockChatSticker, StockChatStickerItem, StockChatStickerPinned, StockChatStickerQty, StockChatStickerRank, StockChatStickerRankPeriod } from '~/composables/stock/api/useStockChatStickerApi.types';
import type { ApiError } from '~/composables/common/useApiClient';

/** 위 띠의 칩 한 개 — 머무는 스티커 메시지 + 「방금 온」(분홍 테두리) 여부 */
export interface StockChatStickerChip extends StockChatStickerPinned {
    /** 이 화면에 실시간으로 막 도착했다(잠깐 뒤 false) */
    fresh: boolean;
}

/** 팡 한 번 — 실시간으로 도착한 스티커 메시지(내가 보낸 것 포함) · 누른 카드 · 칩의 다시 보기 */
export interface StockChatStickerBurstItem {
    /** 메시지 ID(다시 보기는 `replay-` 를 붙인 새 ID — 같은 메시지를 다시 눌러도 처음부터 터진다) */
    id: string;
    nickname: string;
    name: string;
    imageUrl: string;
    qty: number;
}

/** 채팅 상태(`useStockChat`)가 스티커 상태에 넘겨 주는 것 */
export interface StockChatStickerDeps {
    /** 보낸 메시지를 채팅 목록에 넣는다(실시간 이벤트로 먼저 왔으면 같은 ID 로 바꾼다) */
    insert: (message: StockChatMessage) => void;
    /** 지금 내 쓰기가 막혀 있다(강퇴 · 차단) */
    restricted: () => boolean;
    /** 보내기가 `403 CHAT_RESTRICTED` 로 막혔다 — 채팅 상태가 내 제한을 고친다 */
    onRestricted: (e: ApiError) => void;
}

/**
 * 채팅 스티커 문맥(stock-chat-sticker-contract) — 채팅 상태(`useStockChat`)가 만들어 아래 채팅 카드 · 스티커 부품이 받는다(`useStockChatStickers`).
 * 상품 목록 · 위 띠 · 팡 대기열 · 보내기 · 순위.
 */
export interface StockChatStickers {
    /** 상품 목록을 받았고 하나 이상 있다 — 아니면 🎁 단추를 숨긴다 */
    ready: Readonly<Ref<boolean>>;
    items: Readonly<Ref<StockChatStickerItem[]>>;
    /** 모든 상품이 무료(지금) — 「지금은 무료」 칩 */
    allFree: Readonly<Ref<boolean>>;
    /** 보내기 간격(초) */
    sendIntervalSec: Readonly<Ref<number>>;
    /** 위 띠 머무는 시간(초) — 남은 시간 막대의 기준 */
    pinSec: Readonly<Ref<number>>;
    /** 위 띠 칩(새것부터) — 끝 시각이 지나거나 가려지면 빠진다 */
    chips: Readonly<Ref<StockChatStickerChip[]>>;
    /** 팡 대기열 — 맨 앞이 지금 터지는 것 */
    bursts: Readonly<Ref<StockChatStickerBurstItem[]>>;
    sending: Readonly<Ref<boolean>>;
    /** 보내기 — 막히면 그 까닭(보일 문구), 보냈으면 null */
    send: (stickerId: string, qty: StockChatStickerQty, message: string) => Promise<string | null>;
    /** 지금 팡이 끝났다 — 다음 것으로 */
    nextBurst: () => void;
    /** 다시 보기(기록 카드 · 위 띠 칩을 눌렀다) — 지금 것을 끊고 바로 터뜨린다. 「스티커 효과」를 꺼도 누른 것은 보인다 */
    replay: (src: { id: string; nickname: string; sticker: StockChatSticker }) => void;
    /** 순위 — 실패는 `ApiError` 로 던진다 */
    rank: (period: StockChatStickerRankPeriod, signal?: AbortSignal) => Promise<StockChatStickerRank>;
}
