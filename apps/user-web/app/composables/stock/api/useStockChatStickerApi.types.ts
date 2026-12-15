/**
 * 채팅 스티커(docs/features/stock-chat-sticker-contract.md 「API」) — 서버와 주고받는 모양을 이 파일 한 곳에 모은다.
 * 칸 이름은 서버 `StockChatMessageView.Sticker` · `StockChatStickersView` · `StockChatStickerPinnedView` · `StockChatStickerRankView`(server/api, 같은 때 작업 중)를 따랐다 — 서버가 바뀌면 여기만 고친다.
 */

/**
 * 메시지에 붙은 스티커(`StockChatMessage.sticker` — 스티커 메시지만, 그 밖 · 가렸으면 null). 보낸 때의 스냅숏이라 상품을 나중에 고쳐도 그대로다.
 * 첫 조회 · before/after · SSE `message` · 보내기 응답 · 위 띠 모두 같은 모양.
 */
export interface StockChatSticker {
    /** 상품 ID — 상품이 지워졌으면 null */
    id: string | null;
    /** 상품명(보낸 때) — 일반 이름(「상한가」)이거나 포인트 자체(「5,000P」). 가격을 덧붙이지 않는다 */
    name: string;
    /** 그림 주소(보낸 때) — GIF · PNG · WEBP · SVG */
    imageUrl: string;
    /** 수량 1 · 3 · 5 · 10 */
    qty: number;
    /** 포인트 합(가격 × 수량) — 지금은 0(무료) */
    points: number;
    /** 함께 보낸 한 마디 — 없으면 null */
    message: string | null;
    /** 위 띠에 머무는 끝 시각(ISO-8601) */
    pinnedUntil: string;
}

/** 고르기 창의 상품 한 칸(`GET /api/stock/chat/stickers` 의 `stickers`) — 켠 것만 순서대로 */
export interface StockChatStickerItem {
    id: string;
    name: string;
    imageUrl: string;
    /** 개당 가격(포인트) — 지금은 모두 0(「무료」) */
    pricePoints: number;
}

/** `GET /api/stock/chat/stickers` — 켠 상품 + 설정 */
export interface StockChatStickerCatalog {
    stickers: StockChatStickerItem[];
    /** 회원마다 보내기 간격(초, 관리자 설정 — 기본 30) */
    sendIntervalSec: number;
    /** 위 띠에 머무는 시간(초, 관리자 설정 — 기본 300) */
    pinSec: number;
    /** 로그인 회원이 다음에 보낼 수 있는 시각 — 지금 보낼 수 있거나 손님이면 null */
    nextSendAt: string | null;
}

/** 보낼 수 있는 수량 */
export type StockChatStickerQty = 1 | 3 | 5 | 10;

/** `POST /api/stock/chat/stickers/send` 본문(회원만) — 응답은 보통 메시지 보내기와 같은 `StockChatSent`(메시지에 `sticker`) */
export interface StockChatStickerSendRequest {
    stickerId: string;
    qty: StockChatStickerQty;
    /** 함께 보낼 한 마디(30자) — 없으면 null */
    message: string | null;
}

/** 위 띠 칩 한 개(`GET /api/stock/chat/stickers/pinned` 의 `items` — 새것부터, 최대 20, 가린 것은 빠진다) */
export interface StockChatStickerPinned {
    /** 메시지 ID(기록 속 그 메시지로 이동) */
    messageId: string;
    nickname: string;
    avatarUrl: string | null;
    /** 움직이는 아바타의 정지 그림 — 정지 아바타면 null */
    avatarStillUrl: string | null;
    sticker: StockChatSticker;
    /** 보낸 시각 */
    createdAt: string;
}

/** `GET /api/stock/chat/stickers/pinned` */
export interface StockChatStickerPinnedList {
    items: StockChatStickerPinned[];
}

/** 순위 기간 — 오늘 · 이번 주 · 이번 달(한국 시각 자정 · 월요일 · 1일 시작) */
export type StockChatStickerRankPeriod = 'DAY' | 'WEEK' | 'MONTH';

/** 순위 합계 기준 — 지금은 개수(`COUNT`), 유료 뒤엔 포인트(`POINTS`) */
export type StockChatStickerRankBasis = 'COUNT' | 'POINTS';

/** 대표 상품(그 회원이 기간 안 가장 많이 보낸 상품 — 지금 상품의 이름 · 그림) */
export interface StockChatStickerRankFavorite {
    id: string;
    name: string;
    imageUrl: string;
}

/** 순위 한 줄(1~10위 · 나) */
export interface StockChatStickerRankMember {
    /** 순번(1부터) */
    rank: number;
    userId: string;
    /** 닉네임(프로필이 없으면 빈 글자) */
    nickname: string;
    avatarUrl: string | null;
    avatarStillUrl: string | null;
    /** 개수 합(수량 합) */
    count: number;
    /** 포인트 합 */
    points: number;
    /** 대표 상품 — 상품이 지워졌으면 null */
    favorite: StockChatStickerRankFavorite | null;
    /** 1위가 되려면 더 보내야 할 양(`basis` 단위) — 1위면 null */
    toFirst: number | null;
}

/** `GET /api/stock/chat/stickers/rank?period=DAY|WEEK|MONTH` */
export interface StockChatStickerRank {
    period: StockChatStickerRankPeriod;
    basis: StockChatStickerRankBasis;
    /** 1~10위 */
    members: StockChatStickerRankMember[];
    /** 기간 안 참여 회원 수 */
    total: number;
    /** 로그인 회원의 줄 — 기간 안 보낸 적 없거나 손님이면 null(10위 안이어도 준다) */
    me: StockChatStickerRankMember | null;
    /** 이 기간이 끝나는 시각(다음 기간 시작) */
    resetsAt: string;
}
