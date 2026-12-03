import type { DealPriceBasis, DealStock } from '~/composables/hotdeal/api/useHotdealApi.types';
import type { UrlDraft, UrlDraftChecks, UrlDraftDeal, UrlDraftSnippet, UrlDraftTab } from '~/composables/hotdeal/api/useHotdealUrlDraftApi.types';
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

/** 붙여 넣은 주소 칸(주소 줄 + HTML 코드)의 검사 결과 */
export interface UrlLinesCheck {
    /** HTML 밖의 주소 줄 — 앞뒤 공백을 떼고 겹친 줄(HTML 코드의 주소와 같은 줄 포함)을 뺀 것 */
    urls: string[];
    /** HTML 코드에서 풀어낸 건(같은 주소는 한 번) */
    snippets: UrlDraftSnippet[];
    /** 주소가 아닌 줄 번호(1부터) — HTML 코드가 든 부분은 줄로 보지 않는다 */
    invalidLines: number[];
    /** 겹쳐서 뺀 건수(주소 줄 · HTML 코드 모두) */
    duplicates: number;
    /** HTML 코드 안 링크 중 http(s) 가 아니라 뺀 수 */
    ignoredLinks: number;
    /** `<iframe src>` 로만 풀려 이름·그림이 없는 건수(파트너스 iframe 코드 — 블로그형 코드를 붙이라고 알린다) */
    frameOnly: number;
    /** 빈 줄이 아닌 줄 수(HTML 밖) */
    filled: number;
    /** 보낼 건수 = `urls` + `snippets` */
    total: number;
    tooMany: boolean;
}

/** HTML 코드로 보는 글 — `<a`·`<img`·`<iframe` 태그가 있으면 */
const HTML_TAG = /<\s*(?:a|img|iframe)\b/i;

/**
 * 주소로 핫딜 쓰기(`/hotdeals/url-drafts`) — 입력만 보고 답하는 함수. ⚠ 판정은 서버다(`HotdealUrlDraftAdminService` — 줄 수·주소·고친 칸 모양, 게시 때 딜 칸 `DealFieldRules` · 글 판정 `HotdealDraftPostWriter`).
 * 칸 규칙은 회원 핫딜 글쓰기(계약 `hotdeal-contract.md` 「필드·검증」, 서버 `DealFieldRules`)와 같게 둔다: 쇼핑몰 이름 40자 · 메모 100자 · 정상가 ≥ 딜가 · 배송비 「금액」이면 필수 ·
 * 0원 딜이나 할인율 경고 문턱 이상이면 가격 기준 필수. 운영자 검수에만 있는 것: 딜가 필수(페이지에서 못 읽었으면 적어야 게시) · 게시 전 확인 셋(`Checks.allChecked`).
 */
export default class UtilHotdealUrlDraft {
    /** 한 번에 만들 수 있는 건수 — 주소 줄 + HTML 코드 합쳐(서버 `HotdealUrlDraftAdminService.LINES_MAX`) */
    static readonly LINES_MAX = 10;
    /** 한꺼번에 지울 수 있는 초안 수(서버 일괄 `ids` 1~50 — 관리자 글 일괄과 같다) */
    static readonly BULK_MAX = 50;
    /** 하루 게시 상한 기본값 · 범위(설정 — 서버 `DAILY_LIMIT_MIN`·`DAILY_LIMIT_MAX`, 기본은 V295) */
    static readonly DAILY_LIMIT_DEFAULT = 50;
    static readonly DAILY_LIMIT_MIN = 1;
    static readonly DAILY_LIMIT_MAX = 200;
    static readonly STORE_NAME_MAX = 40;
    static readonly NOTE_MAX = UtilHotdeal.NOTE_MAX;
    static readonly TABS: readonly UrlDraftTab[] = ['PENDING', 'PUBLISHED', 'FAILED'];
    static readonly SHIPPING_MODES: readonly DraftShippingMode[] = ['FREE', 'UNKNOWN', 'PAID'];
    static readonly STOCKS: readonly DealStock[] = ['UNKNOWN', 'IN_STOCK', 'LOW', 'SOLD_OUT'];
    static readonly PRICE_BASES: readonly DealPriceBasis[] = ['LISTED', 'COUPON', 'CARD', 'MEMBER', 'OVERSEAS'];
    /** 핫딜 설정의 「주소로 핫딜 쓰기」 묶음(글쓴이·하루 상한) */
    static readonly SETTINGS_PATH = '/hotdeals/settings#hotdeal-url-draft';
    /** 폴센트는 검색 주소 형식이 확실하지 않아 첫 화면으로 보낸다 */
    static readonly FALLCENT_URL = 'https://fallcent.com/';

    /**
     * 붙여 넣은 글을 보낼 건으로 — HTML 코드(`<a`·`<img`·`<iframe` 태그가 있을 때)는 `snippets` 로 풀고, 그 밖의 줄은 주소 줄로 본다.
     * 주소 줄: 빈 줄은 건너뛰고, http(s) 주소가 아닌 줄은 번호로 돌려준다. 같은 주소는 한 번(HTML 코드 쪽을 남긴다).
     * @param {string} text - textarea 값.
     */
    static checkLines(text: string): UrlLinesCheck {
        const html = HTML_TAG.test(text);
        const parsed = html ? UtilHotdealUrlDraft.parseSnippets(text) : { snippets: [], ignored: 0, duplicates: 0, frameOnly: 0 };
        const snippetUrls = new Set(parsed.snippets.map((s) => s.url));
        const urls: string[] = [];
        const invalidLines: number[] = [];
        let duplicates = parsed.duplicates;
        let filled = 0;
        (html ? UtilHotdealUrlDraft.stripHtml(text) : text).split(/\r?\n/).forEach((raw, i) => {
            const line = raw.trim();
            if (!line) return;
            filled++;
            if (!UtilHotdealUrlDraft.isHttpUrl(line)) {
                invalidLines.push(i + 1);
                return;
            }
            if (urls.includes(line) || snippetUrls.has(line)) duplicates++;
            else urls.push(line);
        });
        const total = urls.length + parsed.snippets.length;
        return { urls, snippets: parsed.snippets, invalidLines, duplicates, ignoredLinks: parsed.ignored, frameOnly: parsed.frameOnly, filled, total, tooMany: total > UtilHotdealUrlDraft.LINES_MAX };
    }

    /**
     * HTML 코드 → 건 목록. 문서 차례대로 `<a href>` 마다 `{url: href, title: 안의 <img alt>(없으면 링크 글자, 비면 null), imageUrl: 안의 <img src>}`,
     * `<iframe src>` 는 주소만. http(s) 가 아닌 링크는 빼고 센다(`ignored`). 같은 주소가 또 나오면 빈 이름·그림만 채우고 센다(`duplicates`).
     * `<iframe>` 에서 나왔고 끝까지 이름·그림이 비었으면 센다(`frameOnly` — 파트너스 iframe 코드에는 이름·그림이 없다).
     * 화면(브라우저)에서만 푼다 — `DOMParser` 가 없으면 빈 결과. 파싱만 하고 문서에 붙이지 않으므로 스크립트·그림을 불러오지 않는다.
     * @param {string} text - 붙여 넣은 글.
     */
    static parseSnippets(text: string): { snippets: UrlDraftSnippet[]; ignored: number; duplicates: number; frameOnly: number } {
        const snippets: UrlDraftSnippet[] = [];
        const frameUrls = new Set<string>();
        let ignored = 0;
        let duplicates = 0;
        if (typeof DOMParser === 'undefined') return { snippets, ignored, duplicates, frameOnly: 0 };
        const doc = new DOMParser().parseFromString(text, 'text/html');
        doc.querySelectorAll('a, iframe').forEach((el) => {
            const frame = el.tagName === 'IFRAME';
            const url = (el.getAttribute(frame ? 'src' : 'href') ?? '').trim();
            if (!url) return;
            if (!UtilHotdealUrlDraft.isHttpUrl(url)) {
                ignored++;
                return;
            }
            if (frame) frameUrls.add(url);
            const img = frame ? null : el.querySelector('img');
            const title = frame ? null : UtilHotdealUrlDraft.snippetTitle(img?.getAttribute('alt')) || UtilHotdealUrlDraft.snippetTitle(el.textContent);
            const imageUrl = UtilHotdealUrlDraft.httpsImageUrl(img?.getAttribute('src'));
            const same = snippets.find((s) => s.url === url);
            if (same) {
                duplicates++;
                same.title ??= title;
                same.imageUrl ??= imageUrl;
                return;
            }
            snippets.push({ url, title, imageUrl });
        });
        const frameOnly = snippets.filter((s) => frameUrls.has(s.url) && !s.title && !s.imageUrl).length;
        return { snippets, ignored, duplicates, frameOnly };
    }

    /** 코드의 이름 — 공백을 하나로 모으고 앞뒤를 뗀다. 비었거나 주소 자체(`<a>https://…</a>`)면 null */
    static snippetTitle(raw: string | null | undefined): string | null {
        const title = (raw ?? '').replace(/\s+/g, ' ').trim();
        return title && !UtilHotdealUrlDraft.isHttpUrl(title) ? title : null;
    }

    /** 그림 주소 — `//` 로 시작하면 `https:` 를 붙이고, https 가 아니면 null */
    static httpsImageUrl(raw: string | null | undefined): string | null {
        const src = (raw ?? '').trim();
        if (!src) return null;
        const full = src.startsWith('//') ? `https:${src}` : src;
        try {
            const url = new URL(full);
            return url.protocol === 'https:' && url.hostname.includes('.') ? full : null;
        } catch {
            return null;
        }
    }

    /**
     * HTML 코드 부분을 지운 글(주소 줄만 남긴다) — 지운 자리의 줄바꿈은 남겨 줄 번호가 원래 글과 같다.
     * 링크·iframe 은 안의 글자까지, 주석·script·style 은 통째로, 그 밖의 태그는 태그만 지운다.
     */
    static stripHtml(text: string): string {
        const blank = (match: string): string => match.replace(/[^\n]/g, '');
        return text
            .replace(/<!--[\s\S]*?-->/g, blank)
            .replace(/<(script|style|a|iframe)\b[^>]*>[\s\S]*?<\/\1\s*>/gi, blank)
            .replace(/<\/?[a-z][^>]*>/gi, blank);
    }

    /** 미리 보기 이름 — 코드의 이름, 없으면 호스트 + 경로 */
    static snippetLabel(snippet: UrlDraftSnippet): string {
        if (snippet.title) return snippet.title;
        try {
            const url = new URL(snippet.url);
            return `${url.host}${url.pathname === '/' ? '' : url.pathname}`;
        } catch {
            return snippet.url;
        }
    }

    /** 페이지를 읽지 못한 실패(`FETCH_FAILED`) — 어느 몰이든 [페이지 소스] 탭으로 넣으라고 덧붙인다 */
    static fetchFailed(draft: Pick<UrlDraft, 'status' | 'failure'>): boolean {
        return draft.status === 'FAILED' && draft.failure?.code === 'FETCH_FAILED';
    }

    /** 그중 쿠팡(`coupang.com` 과 하위 도메인) — 봇 차단(403)이라 블로그형 HTML 코드도 함께 안내한다 */
    static coupangFetchFailed(draft: Pick<UrlDraft, 'status' | 'failure' | 'productHost' | 'finalHost'>): boolean {
        if (!UtilHotdealUrlDraft.fetchFailed(draft)) return false;
        return [draft.productHost, draft.finalHost].some((host) => {
            const h = (host ?? '').toLowerCase();
            return h === 'coupang.com' || h.endsWith('.coupang.com');
        });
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
