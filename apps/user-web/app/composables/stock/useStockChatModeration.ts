import type { InjectionKey } from 'vue';
import type { StockChatModeration } from '~/composables/stock/useStockChat.types';

/**
 * 채팅 강퇴 · 차단 · 삭제 문맥을 채팅 상태(`useStockChat` — 페이지가 부른다)에서 채팅 카드(`StockChatCard` — 그 아래)로 넘긴다.
 * 카드 속성을 늘리지 않고 페이지와 카드 사이에 문맥으로 둔다(서버 호출은 `useStockChat` 이 한다).
 * ⚠ setup 에서 부른다(`await` 뒤에는 provide/inject 문맥이 없다).
 */
const KEY: InjectionKey<StockChatModeration> = Symbol('stock-chat-moderation');

/** 문맥이 없을 때(채팅 상태 밖) — 막힘 없음 · 관리 동작 없음 */
const NONE: StockChatModeration = {
    restriction: shallowRef(null),
    canKick: shallowRef(false),
    canBan: shallowRef(false),
    canDeleteAny: shallowRef(false),
    restrict: () => Promise.reject(new Error('stock chat moderation is not provided')),
    remove: () => Promise.reject(new Error('stock chat moderation is not provided')),
};

/**
 * 채팅 상태가 부른다 — 아래 채팅 카드가 받을 강퇴 · 차단 문맥을 놓는다.
 * @param {StockChatModeration} moderation - 내 제한 · 할 수 있는 동작 · 제한 걸기.
 */
export function provideStockChatModeration(moderation: StockChatModeration): void {
    provide(KEY, moderation);
}

/**
 * 채팅 카드가 부른다 — 위에서 놓은 강퇴 · 차단 문맥(없으면 막힘 없음 · 관리 동작 없음).
 * @returns {StockChatModeration} 강퇴 · 차단 문맥.
 */
export function useStockChatModeration(): StockChatModeration {
    return inject(KEY, NONE);
}
