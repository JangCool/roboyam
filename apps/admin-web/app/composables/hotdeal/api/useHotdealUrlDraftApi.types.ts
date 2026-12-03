import type { DealPriceBasis, DealStock } from '~/composables/hotdeal/api/useHotdealApi.types';

/**
 * 주소로 핫딜 쓰기(운영자 — `/hotdeals/url-drafts`)가 서버와 주고받는 모양 — 서버 `HotdealUrlDraftView`·`HotdealUrlDraftRequest` 와 이름·칸이 같다(ID 는 글자, 빈 값은 null).
 * 초안 한 건 = 운영자가 붙여 넣은 상품 주소 한 줄. 서버가 주소를 따라가(최종 호스트·제휴 판정 — 기존 회원 핫딜 링크 규칙과 같다) 그림·제목·가격을 읽는다.
 * 소개(본문)는 기본으로 비워 두고(운영자가 쓰거나 서랍의 [AI 소개 쓰기]), [AI 초안 만들기](`ai: true`)로 만든 초안만 AI 가 소개까지 쓴다.
 * 운영자가 검수해 게시하면 운영자 회원 계정(설정 「글쓴이」 — 처음에는 비어 있어 핫딜 설정에서 골라야 한다) 이름으로 기존 핫딜 게시판에 글이 된다.
 */

/** 초안 상태 — 만드는 중(서버가 주소를 읽고 AI 가 쓰는 중) · 검수 대기 · 게시됨 · 실패. 검수 대기·실패는 지울 수 있다(삭제 — 줄이 없어진다) */
export type UrlDraftStatus = 'GENERATING' | 'PENDING' | 'PUBLISHED' | 'FAILED';

/** 목록 상태 탭 — 「만드는 중」은 검수 대기 탭에 함께 보인다 */
export const URL_DRAFT_TABS = ['PENDING', 'PUBLISHED', 'FAILED'] as const;
export type UrlDraftTab = (typeof URL_DRAFT_TABS)[number];

/**
 * 실패 까닭 코드 — 문구는 서버 `failure.message`.
 *  · `SHORTENER_BLOCKED` 단축 주소(링크 규칙의 단축 주소 차단 — 회원 핫딜과 같은 뜻) · `BLOCKED_DOMAIN` 차단 도메인 · `FETCH_FAILED` 페이지를 읽지 못함 · `NOT_PRODUCT` 상품 페이지가 아님
 */
export type UrlDraftFailureCode = 'SHORTENER_BLOCKED' | 'BLOCKED_DOMAIN' | 'FETCH_FAILED' | 'NOT_PRODUCT';

/**
 * 딜 칸 — 회원 핫딜 글쓰기(`DealRequest`)와 같은 칸 + 제목·소개·말머리. 빈 값은 null.
 *  · `dealPrice` null = 페이지에서 가격을 못 읽음(게시 전에 운영자가 적어야 한다)
 *  · `shippingFee` null = 모름 · 0 = 무료
 *  · `endsAt` null = 마감 없음(게시하면 설정의 기간 종료 일수 뒤 기간 종료)
 */
export interface UrlDraftDeal {
    title: string;
    image: { url: string } | null;
    storeName: string;
    dealPrice: number | null;
    normalPrice: number | null;
    shippingFee: number | null;
    endsAt: string | null;
    stockState: DealStock;
    priceBasisKind: DealPriceBasis | null;
    dutyIncluded: boolean;
    priceBasis: string | null;
    couponNote: string | null;
    prefixId: string | null;
    /** 소개(본문) — AI 초안으로 만들었으면 AI 가 쓴 글, 아니면 빈칸(운영자가 쓰거나 [AI 소개 쓰기]) */
    body: string;
}

export interface UrlDraftBoardRef {
    id: string;
    /** 게시판이 없어졌으면 '' */
    name: string;
    nameEn: string | null;
}

export interface UrlDraftPrefix {
    id: string;
    name: string;
}

/** 올릴 수 있는 핫딜 게시판(종류 「핫딜」)과 말머리 */
export interface UrlDraftBoardOption extends UrlDraftBoardRef {
    prefixes: UrlDraftPrefix[];
}

export interface UrlDraftAuthor {
    memberId: string;
    /** 프로필이 없으면 null */
    nickname: string | null;
}

export interface UrlDraft {
    id: string;
    status: UrlDraftStatus;
    /** 운영자가 붙여 넣은 주소 그대로 */
    sourceUrl: string;
    /** 붙여 넣은 주소의 호스트(`link.coupang.com`) */
    productHost: string;
    /** 리디렉션을 따라간 최종 호스트(`coupang.com`) — 못 따라갔으면 null */
    finalHost: string | null;
    /** 제휴 링크(쿠팡 파트너스 등 — 링크 규칙 AFFILIATE) — 게시하면 글의 제휴 표시가 켜진다 */
    affiliate: boolean;
    /** [AI 초안 만들기]로 만들었다 — 서버가 소개까지 AI 로 썼다(AI 가 실패하면 빈칸). 다시 시도도 이 값을 따른다 */
    useAi: boolean;
    board: UrlDraftBoardRef;
    /** 글쓴이 — 게시됨은 게시한 계정, 아니면 지금 설정의 운영자 회원 계정. 설정이 비었으면 null(게시하면 `409 HOTDEAL_DRAFT_AUTHOR_UNAVAILABLE`) */
    author: UrlDraftAuthor | null;
    deal: UrlDraftDeal;
    failure: { code: UrlDraftFailureCode; message: string } | null;
    /** 게시됨 — 글 번호·공개 주소(사이트 공개 주소를 정하지 않았으면 null)·게시 시각 */
    published: { postId: string; publicUrl: string | null; at: string } | null;
    createdAt: string;
    updatedAt: string;
}

export interface UrlDraftListView {
    /** 최근 만든 순 최대 200건(서버 `HotdealUrlDraftAdminService.LIST_MAX`) */
    items: UrlDraft[];
    /** 탭별 건수 — 목록 200건이 아니라 전체 기준(검수 대기에는 만드는 중 포함) */
    counts: Record<UrlDraftTab, number>;
    /** 오늘(사이트 시간대) 이 화면으로 게시한 수 · 하루 상한(설정) */
    todayPublished: number;
    dailyLimit: number;
    /** 핫딜 설정 공개 칸 — 할인율 경고 문턱 · 마감 없는 딜의 기간 종료 일수 */
    discountWarnPercent: number;
    autoExpireDays: number;
}

/**
 * 쿠팡 파트너스 등 「블로그형(HTML) 코드」에서 화면이 풀어낸 한 건 — `<a href>` + 안의 `<img src·alt>`(`<iframe src>` 꼴이면 주소만 — 이름·그림이 없다).
 * 서버는 링크의 리디렉션 체인 판정만 하고 상품 페이지를 읽지 않는다(못 읽어도 실패 아님) — 제목 = `title`, 그림 = `imageUrl` 의 우리 서버 사본, 가격은 비운다.
 */
export interface UrlDraftSnippet {
    /** `<a href>`(또는 `<iframe src>`) — http(s) 만 */
    url: string;
    /** 안의 `<img alt>`, 없으면 링크 글자 · 비면 null(서버가 앞뒤 공백 정리·최대 길이로 자른다) */
    title: string | null;
    /** 안의 `<img src>` — https 만(`//` 로 시작하면 `https:` 를 붙인다), 아니면 null */
    imageUrl: string | null;
    /**
     * 아래 셋은 [페이지 소스] 탭에서만 보낸다(HTML 코드 건에는 없다 — 서버는 없으면 null). 화면이 소스의 JSON-LD·메타에서 푼 값이고, 서버는 딜 칸에 그대로 채운다
     * (가격을 채우면 가격 기준은 비워 둔다 — 쿠팡 소스 가격은 와우 회원가일 수 있어 운영자가 고른다).
     * 딜가·정상가 = 정수 원.
     */
    dealPrice?: number | null;
    normalPrice?: number | null;
    stockState?: DealStock | null;
}

export interface UrlDraftCreateRequest {
    /** 한 줄에 하나, 앞뒤 공백을 떼고 겹친 줄을 뺀 주소 — `snippets` 와 합쳐 최대 `UtilHotdealUrlDraft.LINES_MAX`건 */
    urls: string[];
    /** HTML 코드에서 풀어낸 건(`urls` 와 같은 주소는 없다) — 없으면 보내지 않는다 */
    snippets?: UrlDraftSnippet[];
    boardId: string;
    /** 소개까지 AI 로 쓸까 — [AI 초안 만들기]면 true, 기본 [초안 만들기]는 false(서버는 없으면 false) */
    ai: boolean;
}

/** 게시 전 확인 셋 — 셋 다 true 여야 서버가 받는다 */
export interface UrlDraftChecks {
    lowestPrice: boolean;
    finalPrice: boolean;
    endsAt: boolean;
}

export interface UrlDraftPublishRequest {
    deal: UrlDraftDeal;
    checks: UrlDraftChecks;
}

export interface UrlDraftPublishResult {
    draft: UrlDraft;
    todayPublished: number;
}

/* ── 여러 개 고르기·한꺼번에 처리 ── */

/** 한꺼번에 하는 일 — 지금은 삭제만(검수 대기·실패 초안) */
export type UrlDraftBulkAction = 'DELETE';

export interface UrlDraftBulkRequest {
    action: UrlDraftBulkAction;
    /** 1~`UtilHotdealUrlDraft.BULK_MAX`개 — 같은 ID 는 서버가 한 번만 본다 */
    ids: string[];
}

/** 못 한 줄 — 만드는 중·게시됨·없음 등(`message` 는 서버 문구) */
export interface UrlDraftBulkFailure {
    id: string;
    code: string;
    message: string;
}

/** 줄마다 따로 처리한 결과(요청 차례) */
export interface UrlDraftBulkResult {
    done: string[];
    failed: UrlDraftBulkFailure[];
}

/* ── 설정(핫딜 설정 › 주소로 핫딜 쓰기) ── */

/** 글쓴이로 고를 수 있는 운영자 회원 계정(운영자와 회원 계정은 1:1) */
export interface UrlDraftAuthorOption {
    memberId: string;
    nickname: string | null;
    /** 연결된 운영자 이름 */
    operatorName: string;
}

export interface UrlDraftSettingsView {
    /** 글쓴이(운영자 회원 계정 회원 ID) — 처음에는 비어 있다(null) */
    authorMemberId: string | null;
    dailyLimit: number;
    authors: UrlDraftAuthorOption[];
}

export interface UrlDraftSettingsRequest {
    authorMemberId: string;
    dailyLimit: number;
}
