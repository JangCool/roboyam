import type { StockChatMessage, StockChatUploadedImage } from '~/composables/stock/api/useStockApi.types';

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
