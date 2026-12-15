/** 휴게소(사진 글) 보기 조건 — 서버 `StockRestAccess` */
export type StockRestAccess = 'ALL' | 'MEMBER' | 'ADULT';

/** 경제 일정 중요도 — 서버 `StockEventImportance` */
export type StockEventImportance = 'HIGH' | 'NORMAL' | 'HOLIDAY';

/** `GET/PUT /api/admin/stock/settings` 응답 */
export interface StockSettings {
    /** 시세 출처(하이퍼리퀴드 하나 — 바이낸스·업비트는 약관 때문에 뺐다, stock-page-contract 「시세 출처」) 켜기 */
    hyperliquid: boolean;
    /** 가격 튐 기준 — 기준값 대비 ±N% 밖이면 「확인 중」(0 초과 100 이하, 소수 둘째 자리까지) */
    jumpPct: number;
    /** 투표 질문 — null 이면 기본 문구(「내일 코스피200 오를까?」) */
    voteQuestion: string | null;
    /** 멘탈회복센터 1층(개미 응급실) 게시판 주소(slug) — 차례대로, 사진 없는 글도 보인다 */
    restBoardSlugs: string[];
    /** 2층(현실도피 상영관) 게시판 주소(slug) — 사진 있는 글만, 비우면 2층을 숨긴다 */
    restFloor2Slugs: string[];
    restAccess: StockRestAccess;
    /** 정보 게시판 주소(slug) — 공개 「주식 정보」 카드가 이 게시판 글을 싣고, 주식 인기글은 이 게시판과 산업·주식 글에서 고른다. 보내지 않으면(null) 그대로 둔다 */
    infoBoardSlug: string | null;
    updatedAt: string | null;
    /** 공시(DART) 인증키가 저장돼 있는지 — 키 값은 어디에도 돌려주지 않는다 */
    dartKeyConfigured: boolean;
    dartKeyUpdatedAt: string | null;
    /** 키를 바꾼 운영자 이름 */
    dartKeyUpdatedBy: string | null;
    /** 서버 암호화 키(`IROBIT_CRYPTO_KEY`)가 있는지 — 없으면 키를 저장할 수 없다(`503 CRYPTO_KEY_MISSING`) */
    cryptoConfigured: boolean;
}

/** `PUT /api/admin/stock/settings` 본문(키 상태 칸은 빼고 — 키는 `PUT/DELETE /api/admin/stock/dart-key` 로 따로) */
export type StockSettingsRequest = Omit<StockSettings, 'updatedAt' | 'dartKeyConfigured' | 'dartKeyUpdatedAt' | 'dartKeyUpdatedBy' | 'cryptoConfigured'>;

/** 항목의 최신 값(수집기가 쓴 표) */
export interface StockItemQuote {
    value: number;
    /** 기준 스냅샷이 아직 없으면 null */
    changePct: number | null;
    /** 가격 튐을 걸러 공개 화면에 「확인 중」으로 보이는 중 */
    checking: boolean;
    source: string;
    /** 등락을 셀 때 쓴 기준(종가 또는 스냅샷) — 없으면 null */
    refValue: number | null;
    updatedAt: string;
}

/** `GET /api/admin/stock/items` 한 줄 */
export interface StockItem {
    key: string;
    group: string;
    sortOrder: number;
    type: string;
    name: string;
    nameEn: string | null;
    code: string | null;
    source: string;
    estimate: boolean;
    enabled: boolean;
    /** 하이퍼리퀴드 기호(`xyz:SMSN` · `BTC`) */
    hlSymbol: string;
    /** 1계약 = 몇 주(원화 환산에 곱한다) */
    multiplier: number;
    updatedAt: string | null;
    quote: StockItemQuote | null;
}

/** `PUT /api/admin/stock/items/{key}` 본문 */
export interface StockItemRequest {
    enabled: boolean;
    /** 필수 — 비우면 `400 VALIDATION` */
    hlSymbol: string;
    multiplier: number;
}

/** 경제 일정 한 줄 */
export interface StockEvent {
    id: string;
    /** `YYYY-MM-DD`(서비스 날짜) */
    date: string;
    /** 시각이 정해진 일정의 순간(ISO) — 하루 종일·미정이면 null */
    at: string | null;
    title: string;
    /** 두 글자 나라 코드(KR·US …) */
    country: string;
    importance: StockEventImportance;
    /** 누가 관리하나 — OPERATOR(운영자 입력·씨앗) · AUTO(배치 `stock-event-sync` 가 공식 출처에서 받은 줄, 고치면 OPERATOR 가 된다) */
    source: 'OPERATOR' | 'AUTO';
}

/**
 * 주식 채팅 강퇴 · 차단 한 줄(서버 `StockAdminView.ChatRestriction`, shared V332 — stock-page-contract 「채팅 강퇴·차단」).
 * 회원은 회원 ID 로, 손님은 그 메시지의 IP 해시로 막는다
 */
export interface StockChatRestriction {
    id: string;
    /** `MEMBER` 회원 ID 로 막음 · `GUEST` 손님 IP 로 막음 */
    target: 'MEMBER' | 'GUEST';
    memberId: string | null;
    /** 회원 대상의 닉네임 — 없어진 회원이면 null */
    nickname: string | null;
    /** 손님 대상이면 근거 메시지의 손님 코드(4자) */
    guestCode: string | null;
    /** 손님 대상이면 가린 IP 앞자리(`123.45.*.*`) */
    guestIp: string | null;
    /** 막는 기준(IP 해시) — 손님 대상만 */
    ipHash: string | null;
    /** `KICK` 강퇴(기간) · `BAN` 영구 차단 */
    kind: 'KICK' | 'BAN';
    /** 풀리는 시각 — 영구 차단이면 null */
    until: string | null;
    createdBy: string | null;
    /** 누른 회원(운영진 · 주식 게시판 스텝)의 닉네임 */
    createdByNickname: string | null;
    createdAt: string;
    updatedAt: string;
    /** 근거 메시지 ID */
    messageId: string | null;
    /** 관리자가 푼 시각 — 목록에는 풀지 않은 줄만 나오고, 풀기 응답에서만 값이 있다 */
    liftedAt: string | null;
}

/** `GET /api/admin/stock/chat/restrictions` — 지금 유효한 것만, 새것부터(최대 500) */
export interface StockChatRestrictionList {
    items: StockChatRestriction[];
}

/** `POST /api/admin/stock/events` · `PUT /api/admin/stock/events/{id}` 본문 — `at` 은 비우면 시각 미정 */
export interface StockEventRequest {
    date: string;
    at: string | null;
    title: string;
    country: string;
    importance: StockEventImportance;
}

// ── 채팅 스티커(docs/features/stock-chat-sticker-contract.md 「관리자」 — 서버 `StockStickerAdminView`, `/api/admin/stock/stickers`) ──

/** 채팅 스티커 상품 한 줄 */
export interface StockChatStickerAdmin {
    id: string;
    /** 상품명(1~12자, 아무 글자 — 「5,000P」 도 된다) */
    name: string;
    /** 그림 주소 — 처음 상품은 공개 화면 정적 경로(`/emoticons/bulljang/…` · `/stickers/point-coin.svg`), 올린 그림은 저장소 주소 */
    imageUrl: string;
    /** 개당 가격(포인트) — 지금은 모두 0, 화면은 읽기 전용(유료 전환 때 연다) */
    pricePoints: number;
    enabled: boolean;
    /** 차례(작을수록 앞) */
    sortOrder: number;
    /** 보낸 수(수량 합 · 가린 것 포함 — 채팅 보관 30일 안). 0 보다 크면 「지우기」가 끄기만 한다 */
    sentCount: number;
    createdAt: string;
    updatedAt: string;
}

/** 채팅 스티커 설정 — 보내기 간격(초, 10~600) · 위 띠 머무는 시간(초, 30~3600) */
export interface StockChatStickerSettings {
    sendIntervalSec: number;
    pinSec: number;
}

/** `GET /api/admin/stock/stickers` · 순서 옮기기 응답 — 상품(차례대로, 켠 것 · 끈 것 모두) + 설정 */
export interface StockChatStickerPage {
    stickers: StockChatStickerAdmin[];
    settings: StockChatStickerSettings;
}

/** `POST /api/admin/stock/stickers` · `PUT /{id}` 본문 — 가격은 보내지 않는다(읽기 전용) */
export interface StockChatStickerSaveRequest {
    name: string;
    /** 올린 그림(`POST /images` 의 `fileId`) — 더하기는 필수, 고치기에서 null 이면 그림을 그대로 둔다 */
    imageFileId: string | null;
    enabled: boolean;
}

/** 순서 옮기기 방향 */
export type StockChatStickerMove = 'UP' | 'DOWN';

/** `DELETE /api/admin/stock/stickers/{id}` — 보낸 적 없으면 지움(`deleted` true), 있으면 끄기만(`deleted` false · 끈 상품) */
export interface StockChatStickerDeleteResult {
    deleted: boolean;
    sticker: StockChatStickerAdmin | null;
}

/** `POST /api/admin/stock/stickers/images`(multipart `file`) 응답(201) — `fileId` 를 저장 본문 `imageFileId` 로 */
export interface StockChatStickerUploadedImage {
    fileId: string;
    url: string;
    svg: boolean;
}
