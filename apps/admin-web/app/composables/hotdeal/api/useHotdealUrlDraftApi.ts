import type {
    UrlDraft,
    UrlDraftBoardOption,
    UrlDraftBulkRequest,
    UrlDraftBulkResult,
    UrlDraftCreateRequest,
    UrlDraftDeal,
    UrlDraftListView,
    UrlDraftPublishRequest,
    UrlDraftPublishResult,
    UrlDraftSettingsRequest,
    UrlDraftSettingsView,
} from '~/composables/hotdeal/api/useHotdealUrlDraftApi.types';

/**
 * 주소로 핫딜 쓰기 API(관리자) — 서버 주소(`/api/admin/hotdeal-url-drafts…`)가 있는 **유일한 곳**이다. 상태는 없다.
 * 서버 `HotdealUrlDraftAdminController`·`HotdealUrlDraftAdminService`(계약 `docs/features/hotdeal-url-draft-contract.md`). 권한: 조회 `hotdeal.read`, 나머지 `hotdeal.manage`.
 *   - `GET    /api/admin/hotdeal-url-drafts/boards` → 올릴 수 있는 핫딜 게시판(켜짐 · 종류 DEAL)과 켜진 말머리(성인 전용 제외)
 *   - `GET    /api/admin/hotdeal-url-drafts` → `UrlDraftListView`(최근 만든 순 최대 200건 · 탭별 건수는 전체 · 오늘 게시 수 / 하루 상한)
 *   - `POST   /api/admin/hotdeal-url-drafts` `{ urls, snippets?, boardId, ai }`(`urls` + `snippets` 합쳐 1~10건) → **201** 만드는 중 줄들(서버가 커밋 뒤 비동기로 읽고 PENDING/FAILED 로 바꾼다).
 *     `ai` = 소개까지 AI 로 쓸까(없으면 false — 소개는 빈칸). 응답 초안의 `useAi` 가 그 값(다시 시도도 따른다).
 *     `snippets` = HTML 코드에서 풀어낸 `{ url, title, imageUrl }`(쿠팡처럼 페이지 읽기를 막는 몰 — 링크 판정만 하고 페이지는 읽지 않는다).
 *     [페이지 소스] 탭은 한 건에 `dealPrice`·`normalPrice`(정수 원)·`stockState` 를 더해 보낸다(소스 원본은 보내지 않는다 — 화면이 푼 값만).
 *     칸 오류 `fields.urls`(건수) · `fields."urls[i]"`(앞뒤 공백을 떼고 겹친 줄을 뺀 i번째 주소) · `fields."snippets[i].url|title|imageUrl"` · `fields.boardId`
 *   - `PUT    /api/admin/hotdeal-url-drafts/{id}` `UrlDraftDeal` → 고친 칸 저장(검수 대기만, 아니면 `409 HOTDEAL_DRAFT_STATE_CHANGED`). 칸 모양·길이만 본다(`fields."deal.*"`)
 *   - `PUT    /api/admin/hotdeal-url-drafts/{id}/link` `{ url }` → 링크 바꾸기(검수 대기만 — 처음에 빠뜨린 제휴 링크 등). 링크를 다시 판정해 호스트·체인·제휴를 바꾸고 딜 칸은 그대로.
 *     칸 오류 `fields.url`(주소 모양·단축 주소·차단 몰)
 *   - `PUT    /api/admin/hotdeal-url-drafts/{id}/post` `{ deal, url? }` → 게시한 글 고치기(게시됨만 — 이 화면으로 게시한 글의 딜 칸·링크를 실제 글에 반영, 제목·소개·말머리는 쓰지 않는다).
 *     회원 고치기와 같은 검사(`fields."deal.*"`, 바꾼 링크 판정은 `fields."deal.productUrl"`) · 종료된 딜 `409 DEAL_ENDED` · 게시됨이 아니거나 글이 없으면 `409 HOTDEAL_DRAFT_STATE_CHANGED` · 감사 `HOTDEAL_DRAFT_POST_EDIT`
 *   - `POST   /api/admin/hotdeal-url-drafts/{id}/publish` `{ deal, checks }` → 운영자 회원 계정 이름으로 핫딜 글 게시. 회원 하루 글 수·같은 몰 간격 대신 하루 상한(`429 HOTDEAL_DRAFT_DAILY_LIMIT`).
 *     딜 칸은 회원 핫딜과 같은 검사(`DealFieldRules` — `fields."deal.*"`, 링크 다시 판정은 `fields."deal.productUrl"`) · 확인 셋(`fields.checks`) · 게시판(`fields.boardId`) ·
 *     글쓴이 없음·멈춤 `409 HOTDEAL_DRAFT_AUTHOR_UNAVAILABLE` · 제목·소개·말머리는 공개 글쓰기 판정(`HotdealDraftPostWriter` — 금칙어·게시판 제재·같은 글 반복 등 그 오류 그대로)
 *   - `DELETE /api/admin/hotdeal-url-drafts/{id}` → 삭제(검수 대기·실패만 — 줄이 없어진다. 만드는 중은 `409 HOTDEAL_DRAFT_STATE_CHANGED`, 게시됨은 기록으로 남아 못 지운다)
 *   - `POST   /api/admin/hotdeal-url-drafts/bulk` `{ action: 'DELETE', ids[1~50] }` → `{ done: [id…], failed: [{ id, code, message }] }`(줄마다 따로 — 만드는 중·게시됨·없음은 `failed`, 감사는 지운 줄마다)
 *   - `POST   /api/admin/hotdeal-url-drafts/{id}/retry` → 실패 줄을 다시 만드는 중으로
 *   - `POST   /api/admin/hotdeal-url-drafts/{id}/rewrite` `UrlDraftDeal` → `{ body }`(소개만 새로 — 저장하지 않는다. 못 쓰면 `503 HOTDEAL_DRAFT_AI_UNAVAILABLE`)
 *   - `POST   /api/admin/hotdeal-url-drafts/images` (multipart `file`) → `{ url }`(그림 바꾸기 — 우리 서버 OG 사본, 못 쓰는 그림은 `fields.file`)
 *   - `GET/PUT /api/admin/hotdeal-url-drafts/settings` `{ authorMemberId, dailyLimit(1~200) }`(+ 응답에 고를 수 있는 운영자 회원 계정 `authors`) — 기존 핫딜 설정과 따로 저장
 * 없는 초안 `404 HOTDEAL_DRAFT_NOT_FOUND`. 감사 `HOTDEAL_DRAFT_PUBLISH`·`HOTDEAL_DRAFT_POST_EDIT`·`HOTDEAL_DRAFT_DELETE`·`HOTDEAL_DRAFT_SETTINGS_UPDATE`.
 */
const PATH = {
    root: '/api/admin/hotdeal-url-drafts',
    bulk: () => `${PATH.root}/bulk`,
    boards: () => `${PATH.root}/boards`,
    images: () => `${PATH.root}/images`,
    settings: () => `${PATH.root}/settings`,
    one: (id: string) => `${PATH.root}/${encodeURIComponent(id)}`,
    publish: (id: string) => `${PATH.one(id)}/publish`,
    retry: (id: string) => `${PATH.one(id)}/retry`,
    link: (id: string) => `${PATH.one(id)}/link`,
    post: (id: string) => `${PATH.one(id)}/post`,
    rewrite: (id: string) => `${PATH.one(id)}/rewrite`,
};

export function useHotdealUrlDraftApi() {
    const auth = useAdminAuthApi();
    const client = useApiClient({ refreshCsrf: () => auth.me() });

    return {
        boards: (): Promise<UrlDraftBoardOption[]> => client.get<UrlDraftBoardOption[]>(PATH.boards()),

        list: (): Promise<UrlDraftListView> => client.get<UrlDraftListView>(PATH.root),

        create: (body: UrlDraftCreateRequest): Promise<UrlDraft[]> => client.post<UrlDraft[]>(PATH.root, body),

        update: (id: string, deal: UrlDraftDeal): Promise<UrlDraft> => client.put<UrlDraft>(PATH.one(id), deal),

        publish: (id: string, body: UrlDraftPublishRequest): Promise<UrlDraftPublishResult> => client.post<UrlDraftPublishResult>(PATH.publish(id), body),

        /** 삭제 — 줄이 없어진다(되돌릴 수 없다) */
        remove: (id: string): Promise<void> => client.del<void>(PATH.one(id)),

        /** 한꺼번에 처리(지금은 삭제) — 줄마다 따로, 못 한 줄은 `failed` */
        bulk: (body: UrlDraftBulkRequest): Promise<UrlDraftBulkResult> => client.post<UrlDraftBulkResult>(PATH.bulk(), body),

        retry: (id: string): Promise<UrlDraft> => client.post<UrlDraft>(PATH.retry(id)),

        /** 링크 바꾸기 — 검수 대기 초안의 주소(제휴 링크 등). 딜 칸은 그대로 */
        relink: (id: string, url: string): Promise<UrlDraft> => client.put<UrlDraft>(PATH.link(id), { url }),

        /** 게시한 글 고치기 — 딜 칸(+ 새 링크, 없으면 지금 링크 그대로)을 실제 글에 저장. 응답은 맞춘 초안 */
        editPost: (id: string, deal: UrlDraftDeal, url?: string): Promise<UrlDraft> => client.put<UrlDraft>(PATH.post(id), url ? { deal, url } : { deal }),

        /** AI 다시 쓰기(소개가 비어 있으면 화면 이름 「AI 소개 쓰기」) — 소개만 새 문장(저장하지 않는다 — 고친 칸 값을 보내 그 제목·가격으로 쓴다) */
        rewrite: (id: string, deal: UrlDraftDeal): Promise<{ body: string }> => client.post<{ body: string }>(PATH.rewrite(id), deal),

        /** 그림 올리기 — multipart 칸 이름 `file` */
        uploadImage: (file: File): Promise<{ url: string }> => {
            const form = new FormData();
            form.append('file', file);
            return client.post<{ url: string }>(PATH.images(), form);
        },

        settings: (): Promise<UrlDraftSettingsView> => client.get<UrlDraftSettingsView>(PATH.settings()),

        saveSettings: (body: UrlDraftSettingsRequest): Promise<UrlDraftSettingsView> => client.put<UrlDraftSettingsView>(PATH.settings(), body),
    };
}
