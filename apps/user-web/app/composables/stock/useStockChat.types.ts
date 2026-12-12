import type { Ref } from 'vue';
import type { StockChatDeleted, StockChatKickMinutes, StockChatMessage, StockChatRestrictResult, StockChatRestriction, StockChatRestrictionKind, StockChatUploadedImage } from '~/composables/stock/api/useStockApi.types';

/**
 * 채팅 강퇴 · 차단 · 삭제 문맥(stock-page-contract 「채팅 강퇴·차단」 · 「채팅 메시지 삭제」) — 채팅 상태(`useStockChat`)가 만들어 아래 채팅 카드가 받는다(`useStockChatModeration`).
 * `restriction` 은 지금 걸린 내 쓰기 제한(강퇴는 끝 시각이 지나면 화면이 스스로 null 로 푼다)
 */
export interface StockChatModeration {
    restriction: Readonly<Ref<StockChatRestriction | null>>;
    canKick: Readonly<Ref<boolean>>;
    canBan: Readonly<Ref<boolean>>;
    /** 남의 메시지도 시간과 상관없이 지울 수 있다(운영진) — 아니면 내 메시지만 보낸 지 1시간 안 */
    canDeleteAny: Readonly<Ref<boolean>>;
    /** 그 메시지를 쓴 사람을 강퇴(`minutes`) · 영구 차단(`minutes` null) — 실패는 `ApiError` 로 던진다 */
    restrict: (messageId: string, kind: StockChatRestrictionKind, minutes: StockChatKickMinutes | null) => Promise<StockChatRestrictResult>;
    /** 메시지 삭제 — 성공하면 그 줄을 바로 가린다(실시간 알림을 기다리지 않음). 실패는 `ApiError` 로 던진다 */
    remove: (messageId: string) => Promise<StockChatDeleted>;
}

/** 채팅 화면의 한 줄 — 서버 메시지 + 내가 보내는 중·실패한 줄의 상태(서버에서 받은 줄은 `state` 없음) */
export interface StockChatLine extends StockChatMessage {
    /** `sending` 보내는 중 · `failed` 보내지 못함(「다시 보내기」) */
    state?: 'sending' | 'failed';
}

/** 실시간 연결 상태 — 붙음 · 다시 붙는 중(끊김 · 창이 가려졌다 돌아옴) */
export type StockChatConnection = 'connected' | 'reconnecting';

/** 입력 줄 위에 붙은 이미지 — 올리는 중(이 브라우저 미리 보기) · 올라감(서버 이미지) */
export type StockChatAttachment = { state: 'uploading'; previewUrl: string } | { state: 'ready'; previewUrl: string; image: StockChatUploadedImage };

/** 채팅 설정 판의 탭 — 설정 · 북마크 · 차단 · 단축키 */
export type StockChatSettingsTab = 'settings' | 'bookmarks' | 'blocked' | 'keys';
