import type { StockChatRestriction, StockChatRestrictionList, StockChatStickerAdmin, StockChatStickerDeleteResult, StockChatStickerMove, StockChatStickerPage, StockChatStickerSaveRequest, StockChatStickerSettings, StockChatStickerUploadedImage, StockEvent, StockEventRequest, StockItem, StockItemRequest, StockSettings, StockSettingsRequest } from '~/composables/stock/api/useStockAdminApi.types';

/**
 * 주식 페이지 관리 API — 서버 주소 문자열(`/api/admin/stock…`)이 있는 **유일한 곳**이다. 상태는 없다. 보기 `site.read`, 바꾸기 `site.manage`.
 *  - `GET  /api/admin/stock/settings` · `PUT` → `StockSettings`  (수집 출처 켜기 · 가격 튐 기준 · 투표 질문 · 멘탈회복센터 1층·2층 게시판·보기 조건)
 *      · 오류: `400 VALIDATION`(`fields.jumpPct`·`voteQuestion`·`restBoardSlugs`·`restFloor2Slugs`·`restAccess`)
 *  - `PUT  /api/admin/stock/dart-key {apiKey}` · `DELETE` → `StockSettings` (공시 DART 인증키 — 암호화 저장, 값은 돌려주지 않는다. 저장할 때 DART 에 한 번 시험 호출)
 *      · 오류: `400 VALIDATION`(`fields.apiKey` — 빈 값 · 형식 · 틀린 키 · 확인 못 함, 400 이면 저장 안 함) · `503 CRYPTO_KEY_MISSING`
 *  - `GET  /api/admin/stock/items` → `StockItem[]`(최신 값 포함) · `PUT /api/admin/stock/items/{key}` → `StockItem`
 *      · 오류: `400 VALIDATION`(`fields.hlSymbol`·`multiplier`) · `404 STOCK_ITEM_NOT_FOUND`
 *  - `GET  /api/admin/stock/events?from` → `StockEvent[]`(from 부터 400일, 비우면 30일 전부터)
 *  - `POST /api/admin/stock/events` · `PUT /api/admin/stock/events/{id}` → `StockEvent` · `DELETE /api/admin/stock/events/{id}` → 204
 *      · 오류: `400 VALIDATION`(`fields.date`·`at`·`title`·`country`·`importance`) · `404 STOCK_EVENT_NOT_FOUND`
 *  - `GET  /api/admin/stock/chat/restrictions` → `StockChatRestrictionList`(채팅 강퇴 · 차단 — 유효한 것만 새것부터 최대 500, `site.read`)
 *  - `POST /api/admin/stock/chat/restrictions/{id}/lift` → `StockChatRestriction`(풀기 — `site.manage`, 이미 풀렸으면 그대로)
 *      · 오류: `404 STOCK_CHAT_RESTRICTION_NOT_FOUND`
 *  - 채팅 스티커(stock-chat-sticker-contract 「관리자」 — 보기 `site.read` · 바꾸기 `site.manage`)
 *      `GET /api/admin/stock/stickers` → `StockChatStickerPage` · `POST` · `PUT /{id}` → `StockChatStickerAdmin`(400 `fields.name`·`imageFileId`)
 *      `DELETE /{id}` → `StockChatStickerDeleteResult`(보낸 적이 있으면 끄기만) · `POST /{id}/move {direction}` → `StockChatStickerPage` · `PUT /settings` → `StockChatStickerSettings`(`fields.sendIntervalSec`·`pinSec`)
 *      `POST /images`(multipart `file` — GIF·PNG·WEBP·SVG, 1MB) → 201 `StockChatStickerUploadedImage`(`fields.file`) · 없는 상품 404 `STOCK_STICKER_NOT_FOUND`
 */
const PATH = {
    settings: '/api/admin/stock/settings',
    dartKey: '/api/admin/stock/dart-key',
    items: '/api/admin/stock/items',
    item: (key: string) => `/api/admin/stock/items/${encodeURIComponent(key)}`,
    events: '/api/admin/stock/events',
    event: (id: string) => `/api/admin/stock/events/${encodeURIComponent(id)}`,
    chatRestrictions: '/api/admin/stock/chat/restrictions',
    chatRestrictionLift: (id: string) => `/api/admin/stock/chat/restrictions/${encodeURIComponent(id)}/lift`,
    stickers: '/api/admin/stock/stickers',
    sticker: (id: string) => `/api/admin/stock/stickers/${encodeURIComponent(id)}`,
    stickerMove: (id: string) => `/api/admin/stock/stickers/${encodeURIComponent(id)}/move`,
    stickerSettings: '/api/admin/stock/stickers/settings',
    stickerImages: '/api/admin/stock/stickers/images',
};

export function useStockAdminApi() {
    const auth = useAdminAuthApi();
    const client = useApiClient({ refreshCsrf: () => auth.me() });

    return {
        settings: (): Promise<StockSettings> => client.get<StockSettings>(PATH.settings),
        saveSettings: (body: StockSettingsRequest): Promise<StockSettings> => client.put<StockSettings>(PATH.settings, body),
        saveDartKey: (apiKey: string): Promise<StockSettings> => client.put<StockSettings>(PATH.dartKey, { apiKey }),
        deleteDartKey: (): Promise<StockSettings> => client.del<StockSettings>(PATH.dartKey),

        items: (): Promise<StockItem[]> => client.get<StockItem[]>(PATH.items),
        saveItem: (key: string, body: StockItemRequest): Promise<StockItem> => client.put<StockItem>(PATH.item(key), body),

        events: (from?: string): Promise<StockEvent[]> => client.get<StockEvent[]>(PATH.events, { query: { from } }),
        createEvent: (body: StockEventRequest): Promise<StockEvent> => client.post<StockEvent>(PATH.events, body),
        updateEvent: (id: string, body: StockEventRequest): Promise<StockEvent> => client.put<StockEvent>(PATH.event(id), body),
        removeEvent: (id: string): Promise<void> => client.del<void>(PATH.event(id)),

        chatRestrictions: (): Promise<StockChatRestrictionList> => client.get<StockChatRestrictionList>(PATH.chatRestrictions),
        liftChatRestriction: (id: string): Promise<StockChatRestriction> => client.post<StockChatRestriction>(PATH.chatRestrictionLift(id)),

        /** 채팅 스티커 상품(차례대로) + 설정 */
        chatStickers: (): Promise<StockChatStickerPage> => client.get<StockChatStickerPage>(PATH.stickers),
        createChatSticker: (body: StockChatStickerSaveRequest): Promise<StockChatStickerAdmin> => client.post<StockChatStickerAdmin>(PATH.stickers, body),
        updateChatSticker: (id: string, body: StockChatStickerSaveRequest): Promise<StockChatStickerAdmin> => client.put<StockChatStickerAdmin>(PATH.sticker(id), body),
        /** 지우기 — 보낸 적이 있으면 서버가 지우지 않고 끈다(`deleted` false) */
        removeChatSticker: (id: string): Promise<StockChatStickerDeleteResult> => client.del<StockChatStickerDeleteResult>(PATH.sticker(id)),
        /** 한 칸 위 · 아래로 — 상품 표 전체 */
        moveChatSticker: (id: string, direction: StockChatStickerMove): Promise<StockChatStickerPage> => client.post<StockChatStickerPage>(PATH.stickerMove(id), { direction }),
        saveChatStickerSettings: (body: StockChatStickerSettings): Promise<StockChatStickerSettings> => client.put<StockChatStickerSettings>(PATH.stickerSettings, body),
        /** 스티커 그림 올리기 — 받은 `fileId` 를 저장 본문 `imageFileId` 로(움직이는 GIF 를 그대로 두는 전용 경로 — 일반 파일 API 는 GIF 첫 장면만 남긴다) */
        uploadChatStickerImage: (file: File): Promise<StockChatStickerUploadedImage> => {
            const form = new FormData();
            form.append('file', file);
            return client.post<StockChatStickerUploadedImage>(PATH.stickerImages, form);
        },
    };
}
