import type { InjectionKey } from 'vue';
import type { StockChatOnline } from '~/composables/stock/api/useStockApi.types';

/** 지금 참여 중 목록 읽기 — 비회원 ID(`guestId`)는 채팅 상태가 붙인다 */
export type StockChatOnlineLoader = (signal?: AbortSignal) => Promise<StockChatOnline>;

/**
 * 채팅방 머리 「● n명」 목록(`StockChatOnlineList`)이 읽을 함수를 채팅 상태(`useStockChat` — 페이지가 부른다)에서 넘긴다.
 * 다른 채팅 API 처럼 비회원 ID 를 붙이려고 문맥으로 둔다(카드 속성을 늘리지 않는다 — `useStockChatModeration` 과 같은 방식).
 * ⚠ setup 에서 부른다(`await` 뒤에는 provide/inject 문맥이 없다).
 */
const KEY: InjectionKey<StockChatOnlineLoader> = Symbol('stock-chat-online');

/**
 * 채팅 상태가 부른다 — 아래 채팅 카드의 참여 중 목록이 쓸 읽기 함수를 놓는다.
 * @param {StockChatOnlineLoader} load - 비회원 ID 를 붙여 읽는 함수.
 */
export function provideStockChatOnline(load: StockChatOnlineLoader): void {
    provide(KEY, load);
}

/**
 * 참여 중 목록이 부른다 — 위에서 놓은 읽기 함수(없으면 비회원 ID 없이 읽는다).
 * @returns {StockChatOnlineLoader} 읽기 함수.
 */
export function useStockChatOnline(): StockChatOnlineLoader {
    const provided = inject(KEY, null);
    if (provided) return provided;
    const api = useStockApi();
    return (signal) => api.chatOnline(null, signal);
}
