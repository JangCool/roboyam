import type { DealPriceBasis, DealStock } from '~/composables/hotdeal/api/useHotdealApi.types';
import type { UrlDraft, UrlDraftChecks, UrlDraftDeal, UrlDraftTab } from '~/composables/hotdeal/api/useHotdealUrlDraftApi.types';
import UtilHotdeal from '~/utils/util-hotdeal';

/** 배송비 고르기 — 무료 · 모름 · 금액(회원 글쓰기 `DealShippingMode` 와 같은 뜻) */
export type DraftShippingMode = 'FREE' | 'UNKNOWN' | 'PAID';

/** 서랍 딜 칸의 입력 값 — 서버 모양(`UrlDraftDeal`)에서 배송비만 고르기 + 금액으로 가른다 */
export interface DraftDealForm {
    title: string;
    image: { url: string } | null;
    storeName: string;
    dealPrice: number | null;
    normalPrice: number | null;
    shippingMode: DraftShippingMode;
    shippingFee: number | null;
    /** ISO 순간 · 비면 '' */
    endsAt: string;
    stockState: DealStock;
    priceBasisKind: DealPriceBasis | null;
    dutyIncluded: boolean;
    priceBasis: string;
    couponNote: string;
    prefixId: string | null;
    body: string;
}

/** 게시를 막는 칸 문제 — 값은 문구 키 끝마디(`hotdealDraft.problem.<값>`) */
export type DraftProblem = 'REQUIRED' | 'DEAL_PRICE_REQUIRED' | 'NORMAL_BELOW_DEAL' | 'SHIPPING_REQUIRED' | 'BASIS_REQUIRED' | 'TOO_LONG' | 'CHECK_REQUIRED' | 'ENDS_PAST';

export type DraftField =
    | 'title'
    | 'image'
    | 'storeName'
    | 'dealPrice'
    | 'normalPrice'
    | 'shippingFee'
    | 'endsAt'
    | 'stockState'
    | 'priceBasisKind'
    | 'priceBasis'
    | 'couponNote'
    | 'prefixId'
    | 'body'
    | 'lowestPrice'
    | 'finalPrice'
    | 'checkEnds';

/** 서랍 딜 칸 중 서버 칸 오류(`fields."deal.<칸>"`)가 붙는 것 — 이름이 서버 칸과 같다 */
const SERVER_DEAL_FIELDS: readonly DraftField[] = ['title', 'image', 'storeName', 'dealPrice', 'normalPrice', 'shippingFee', 'endsAt', 'stockState', 'priceBasisKind', 'priceBasis', 'couponNote', 'prefixId', 'body'];

/** 서버 칸 오류를 서랍 칸에 붙는 것과 칸이 없는 것(서랍 위쪽 한 줄)으로 가른 결과 */
export interface DraftServerFields {
    fields: Partial<Record<DraftField, string>>;
    loose: string[];
}

export type DraftProblems = Partial<Record<DraftField, DraftProblem>>;

/** 붙여 넣은 주소 줄의 검사 결과 */
export interface UrlLinesCheck {
    /** 앞뒤 공백을 떼고 겹친 줄을 뺀 주소 */
    urls: string[];
    /** 주소가 아닌 줄 번호(1부터) */
    invalidLines: number[];
    /** 겹쳐서 뺀 줄 수 */
    duplicates: number;
    /** 빈 줄이 아닌 줄 수 */
    filled: number;
    tooMany: boolean;
}

/**
 * 주소로 핫딜 쓰기(`/hotdeals/url-drafts`) — 입력만 보고 답하는 함수. ⚠ 판정은 서버다(`HotdealUrlDraftAdminService` — 줄 수·주소·고친 칸 모양, 게시 때 딜 칸 `DealFieldRules` · 글 판정 `HotdealDraftPostWriter`).
 * 칸 규칙은 회원 핫딜 글쓰기(계약 `hotdeal-contract.md` 「필드·검증」, 서버 `DealFieldRules`)와 같게 둔다: 쇼핑몰 이름 40자 · 메모 100자 · 정상가 ≥ 딜가 · 배송비 「금액」이면 필수 ·
 * 0원 딜이나 할인율 경고 문턱 이상이면 가격 기준 필수. 운영자 검수에만 있는 것: 딜가 필수(페이지에서 못 읽었으면 적어야 게시) · 게시 전 확인 셋(`Checks.allChecked`).
 */
export default class UtilHotdealUrlDraft {
    /** 한 번에 붙여 넣을 수 있는 주소 줄 수(서버 `HotdealUrlDraftAdminService.LINES_MAX`) */
    static readonly LINES_MAX = 10;
    /** 하루 게시 상한 기본값 · 범위(설정 — 서버 `DAILY_LIMIT_MIN`·`DAILY_LIMIT_MAX`, 기본은 V295) */
    static readonly DAILY_LIMIT_DEFAULT = 50;
    static readonly DAILY_LIMIT_MIN = 1;
    static readonly DAILY_LIMIT_MAX = 200;
    static readonly STORE_NAME_MAX = 40;
    static readonly NOTE_MAX = UtilHotdeal.NOTE_MAX;
    static readonly TABS: readonly UrlDraftTab[] = ['PENDING', 'PUBLISHED', 'FAILED', 'DISCARDED'];
    static readonly SHIPPING_MODES: readonly DraftShippingMode[] = ['FREE', 'UNKNOWN', 'PAID'];
    static readonly STOCKS: readonly DealStock[] = ['UNKNOWN', 'IN_STOCK', 'LOW', 'SOLD_OUT'];
    static readonly PRICE_BASES: readonly DealPriceBasis[] = ['LISTED', 'COUPON', 'CARD', 'MEMBER', 'OVERSEAS'];
    /** 핫딜 설정의 「주소로 핫딜 쓰기」 묶음(글쓴이·하루 상한) */
    static readonly SETTINGS_PATH = '/hotdeals/settings#hotdeal-url-draft';
    /** 폴센트는 검색 주소 형식이 확실하지 않아 첫 화면으로 보낸다 */
    static readonly FALLCENT_URL = 'https://fallcent.com/';

    /**
     * 붙여 넣은 여러 줄을 주소 목록으로 — 빈 줄은 건너뛰고, http(s) 주소가 아닌 줄은 번호로 돌려준다
     * @param {string} text - textarea 값.
     */
    static checkLines(text: string): UrlLinesCheck {
        const urls: string[] = [];
        const invalidLines: number[] = [];
        let duplicates = 0;
        let filled = 0;
        text.split(/\r?\n/).forEach((raw, i) => {
            const line = raw.trim();
            if (!line) return;
            filled++;
            if (!UtilHotdealUrlDraft.isHttpUrl(line)) {
                invalidLines.push(i + 1);
                return;
            }
            if (urls.includes(line)) duplicates++;
            else urls.push(line);
        });
        return { urls, invalidLines, duplicates, filled, tooMany: urls.length > UtilHotdealUrlDraft.LINES_MAX };
    }

    /** 주소가 붙여 넣은 글자의 몇 번째 줄인가(1부터, 없으면 0) — 앞뒤 공백을 뗀 줄과 견준다 */
    static lineOf(text: string, url: string): number {
        return text.split(/\r?\n/).findIndex((line) => line.trim() === url) + 1;
    }

    static isHttpUrl(text: string): boolean {
        try {
            const url = new URL(text);
            return (url.protocol === 'http:' || url.protocol === 'https:') && url.hostname.includes('.');
        } catch {
            return false;
        }
    }

    /** 목록 줄이 어느 탭에 드는가 — 만드는 중은 검수 대기 */
    static tabOf(draft: Pick<UrlDraft, 'status'>): UrlDraftTab {
        return draft.status === 'GENERATING' ? 'PENDING' : draft.status;
    }

    /** 서버 모양 → 칸 값 */
    static toForm(deal: UrlDraftDeal): DraftDealForm {
        return {
            title: deal.title,
            image: deal.image ? { ...deal.image } : null,
            storeName: deal.storeName,
            dealPrice: deal.dealPrice,
            normalPrice: deal.normalPrice,
            shippingMode: deal.shippingFee === null ? 'UNKNOWN' : deal.shippingFee === 0 ? 'FREE' : 'PAID',
            shippingFee: deal.shippingFee !== null && deal.shippingFee > 0 ? deal.shippingFee : null,
            endsAt: deal.endsAt ?? '',
            stockState: deal.stockState,
            priceBasisKind: deal.priceBasisKind,
            dutyIncluded: deal.dutyIncluded,
            priceBasis: deal.priceBasis ?? '',
            couponNote: deal.couponNote ?? '',
            prefixId: deal.prefixId,
            body: deal.body,
        };
    }

    /** 칸 값 → 서버 모양(앞뒤 공백 떼기 · 빈 메모는 null) — 반응형 객체가 아닌 새 객체 */
    static toDeal(form: DraftDealForm): UrlDraftDeal {
        return {
            title: form.title.trim(),
            image: form.image ? { url: form.image.url } : null,
            storeName: form.storeName.trim(),
            dealPrice: form.dealPrice,
            normalPrice: form.normalPrice,
            shippingFee: form.shippingMode === 'FREE' ? 0 : form.shippingMode === 'UNKNOWN' ? null : form.shippingFee,
            endsAt: form.endsAt || null,
            stockState: form.stockState,
            priceBasisKind: form.priceBasisKind,
            dutyIncluded: form.priceBasisKind === 'OVERSEAS' && form.dutyIncluded,
            priceBasis: form.priceBasis.trim() || null,
            couponNote: form.couponNote.trim() || null,
            prefixId: form.prefixId,
            body: form.body.trim(),
        };
    }

    /** 두 칸 값이 같은가(고친 것이 있는지) */
    static sameDeal(a: DraftDealForm, b: DraftDealForm): boolean {
        return JSON.stringify(UtilHotdealUrlDraft.toDeal(a)) === JSON.stringify(UtilHotdealUrlDraft.toDeal(b));
    }

    /** 할인율 미리보기(내림 정수 %) — 회원 글쓰기 `UtilHotdeal.discountRate`(user-web)와 같은 셈. 정본은 서버가 계산한 값 */
    static discountRate(form: Pick<DraftDealForm, 'normalPrice' | 'dealPrice'>): number | null {
        const { normalPrice: normal, dealPrice: deal } = form;
        if (normal === null || deal === null || normal <= 0 || deal < 0 || normal <= deal) return null;
        const rate = Math.floor(((normal - deal) / normal) * 100);
        return rate > 0 ? rate : null;
    }

    /** 할인율이 경고 문턱 이상 — 경고 + 가격 기준 필수 */
    static discountWarn(form: Pick<DraftDealForm, 'normalPrice' | 'dealPrice'>, warnPercent: number): boolean {
        const rate = UtilHotdealUrlDraft.discountRate(form);
        return rate !== null && rate >= warnPercent;
    }

    /** 가격 기준이 필수인가 — 0원 딜 · 할인율 경고 */
    static basisRequired(form: Pick<DraftDealForm, 'normalPrice' | 'dealPrice'>, warnPercent: number): boolean {
        return form.dealPrice === 0 || UtilHotdealUrlDraft.discountWarn(form, warnPercent);
    }

    /**
     * 게시 전에 막을 칸 문제(회원 글쓰기와 같은 규칙 + 딜가 필수 + 확인 셋)
     * @param {DraftDealForm} form - 칸 값.
     * @param {UrlDraftChecks} checks - 게시 전 확인 셋.
     * @param {number} warnPercent - 할인율 경고 문턱(설정).
     * @param {number} now - 지금(밀리초).
     */
    static problems(form: DraftDealForm, checks: UrlDraftChecks, warnPercent: number, now: number = Date.now()): DraftProblems {
        const out: DraftProblems = {};
        if (!form.title.trim()) out.title = 'REQUIRED';
        const store = form.storeName.trim();
        if (!store) out.storeName = 'REQUIRED';
        else if (store.length > UtilHotdealUrlDraft.STORE_NAME_MAX) out.storeName = 'TOO_LONG';
        if (form.dealPrice === null) out.dealPrice = 'DEAL_PRICE_REQUIRED';
        if (form.normalPrice !== null && form.dealPrice !== null && form.normalPrice < form.dealPrice) out.normalPrice = 'NORMAL_BELOW_DEAL';
        if (form.shippingMode === 'PAID' && (form.shippingFee === null || form.shippingFee <= 0)) out.shippingFee = 'SHIPPING_REQUIRED';
        if (form.endsAt && Date.parse(form.endsAt) <= now) out.endsAt = 'ENDS_PAST';
        if (!form.priceBasisKind && UtilHotdealUrlDraft.basisRequired(form, warnPercent)) out.priceBasisKind = 'BASIS_REQUIRED';
        if (form.priceBasis.trim().length > UtilHotdealUrlDraft.NOTE_MAX) out.priceBasis = 'TOO_LONG';
        if (form.couponNote.trim().length > UtilHotdealUrlDraft.NOTE_MAX) out.couponNote = 'TOO_LONG';
        if (!form.body.trim()) out.body = 'REQUIRED';
        if (!checks.lowestPrice) out.lowestPrice = 'CHECK_REQUIRED';
        if (!checks.finalPrice) out.finalPrice = 'CHECK_REQUIRED';
        if (!checks.endsAt) out.checkEnds = 'CHECK_REQUIRED';
        return out;
    }

    /**
     * 고치기·게시의 서버 칸 오류(`400 VALIDATION` `fields`)를 가른다 — `deal.<칸>` 은 그 칸 아래, 나머지(`checks`·`boardId`·링크 판정 `deal.productUrl`·`deal` 등 서랍에 칸이 없는 것)는 위쪽 한 줄.
     * @param {Record<string, string>} fields - 서버 `ApiError.fields`.
     */
    static splitServerFields(fields: Record<string, string>): DraftServerFields {
        const out: DraftServerFields = { fields: {}, loose: [] };
        for (const [path, message] of Object.entries(fields)) {
            const name = path.startsWith('deal.') ? (path.slice('deal.'.length) as DraftField) : null;
            if (name && SERVER_DEAL_FIELDS.includes(name)) out.fields[name] = message;
            else out.loose.push(message);
        }
        return out;
    }

    /** 두 칸 값에서 서버 칸 오류가 붙는 칸 중 바뀐 것 — 고친 칸의 서버 오류를 지울 때 */
    static changedFields(before: DraftDealForm, after: DraftDealForm): DraftField[] {
        const a = UtilHotdealUrlDraft.toDeal(before);
        const b = UtilHotdealUrlDraft.toDeal(after);
        return SERVER_DEAL_FIELDS.filter((name) => JSON.stringify(a[name as keyof UrlDraftDeal]) !== JSON.stringify(b[name as keyof UrlDraftDeal]));
    }

    /** 다나와 검색 — 상품 이름(제목)으로 */
    static danawaUrl(title: string): string {
        return `https://search.danawa.com/dsearch.php?query=${encodeURIComponent(title.trim())}`;
    }

    /** 마감으로 고를 수 있는 범위 — 1분 뒤 ~ 365일(회원 글쓰기와 같은 값) */
    static endsRange(now: number): { min: string; max: string } {
        return { min: new Date(now + 60_000).toISOString(), max: new Date(now + 365 * 86_400_000).toISOString() };
    }

    /** 하루 상한 칸 문제 — 정수 1~200 */
    static dailyLimitProblem(text: string): 'REQUIRED' | 'RANGE' | null {
        const trimmed = text.trim();
        if (!trimmed) return 'REQUIRED';
        if (!/^\d+$/.test(trimmed)) return 'RANGE';
        const n = Number(trimmed);
        return n < UtilHotdealUrlDraft.DAILY_LIMIT_MIN || n > UtilHotdealUrlDraft.DAILY_LIMIT_MAX ? 'RANGE' : null;
    }
}
