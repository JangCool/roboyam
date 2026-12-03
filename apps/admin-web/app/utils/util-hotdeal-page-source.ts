import type { DealStock } from '~/composables/hotdeal/api/useHotdealApi.types';
import UtilHotdealUrlDraft from '~/utils/util-hotdeal-url-draft';

/** 페이지 소스에서 풀어낸 상품 — 못 찾은 칸은 null */
export interface PageSourceProduct {
    /** JSON-LD `name`(사이트 꼬리가 없는 이름), 없으면 `og:title` */
    title: string | null;
    /** JSON-LD `image` 첫 번째, 없으면 `og:image` — https 만(`//` 이면 https 를 붙인다) */
    imageUrl: string | null;
    /** 딜가 — `offers.price`(통화가 KRW 이거나 없을 때), 없으면 `product:sale_price:amount` → `product:price:amount` → `og:price:amount` · 정수 원 */
    dealPrice: number | null;
    /** 정상가 — `offers.priceSpecification` 중 `priceType` 이 StrikethroughPrice 인 `price`, 없으면 `product:original_price:amount` · 정수 원 */
    normalPrice: number | null;
    /** 재고 — `offers.availability` InStock → 있음, OutOfStock·SoldOut → 품절, LimitedAvailability → 얼마 안 남음, 그 밖은 null */
    stockState: DealStock | null;
    /** 상품 주소 — `offers.url`, 없으면 `link[rel=canonical]`, 없으면 `og:url` · http(s) 만 */
    productUrl: string | null;
}

type Json = Record<string, unknown>;

/** JSON-LD 를 찾아 들어가는 깊이 상한(`@graph`·배열·`mainEntity` 겹침) */
const SEARCH_DEPTH = 6;

/**
 * 주소로 핫딜 쓰기 › [페이지 소스] — 운영자가 붙인 상품 페이지 소스(`Ctrl+U` 전체)를 화면에서만 푼다(계약 「페이지 소스로 만들기」). 몰을 가리지 않는 표준 데이터(JSON-LD·og)를 읽는다 — 11번가·오늘의집·컬리·쿠팡 상품 페이지가 JSON-LD Product 를 싣는다(2026-12-03 확인).
 * 표준 데이터가 없는 큰 몰만 따로 읽는다: 네이버 스마트스토어·브랜드스토어(`window.__PRELOADED_STATE__` 의 `simpleProductForDetailPage` — `naverStore`).
 * ⚠ 소스에는 운영자 계정 정보가 섞여 있다 — 원본은 서버로 보내지도 저장하지도 않고, 풀어낸 칸만 만들기 요청의 `snippets` 한 건으로 보낸다.
 * `DOMParser` 로 파싱만 하고 문서에 붙이지 않으므로 스크립트·그림을 불러오지 않는다(`DOMParser` 가 없으면 null).
 */
export default class UtilHotdealPageSource {
    /**
     * 소스 → 상품. JSON-LD `@type: Product`(`@graph`·배열 안도)를 먼저 쓰고, 빈 칸은 og·`product:price:amount`·canonical 로 채운다.
     * 아무것도 못 찾으면 null.
     * @param {string} html - 붙여 넣은 페이지 소스.
     */
    static parse(html: string): PageSourceProduct | null {
        if (!html.trim() || typeof DOMParser === 'undefined') return null;
        const doc = new DOMParser().parseFromString(html, 'text/html');
        const product = UtilHotdealPageSource.findProduct(doc);
        const offer = product ? UtilHotdealPageSource.firstOffer(product.offers) : null;
        // JSON-LD 상품이 없을 때만 — 네이버 스토어는 og 이름에 「 : 스토어명」 꼬리가 붙고 가격·주소가 표준 칸에 없다
        const naver = product ? null : UtilHotdealPageSource.naverStore(html);

        const canonical = UtilHotdealPageSource.httpUrl(doc.querySelector('link[rel~="canonical" i]')?.getAttribute('href'));
        const ogUrl = UtilHotdealPageSource.httpUrl(UtilHotdealPageSource.meta(doc, 'og:url'));
        const base = canonical ?? ogUrl;

        const metaCurrency = UtilHotdealPageSource.meta(doc, 'product:price:currency') ?? UtilHotdealPageSource.meta(doc, 'og:price:currency');
        const metaAmount = UtilHotdealPageSource.meta(doc, 'product:sale_price:amount') ?? UtilHotdealPageSource.meta(doc, 'product:price:amount') ?? UtilHotdealPageSource.meta(doc, 'og:price:amount');
        const metaOriginal = UtilHotdealPageSource.meta(doc, 'product:original_price:amount');
        const metaOriginalCurrency = UtilHotdealPageSource.meta(doc, 'product:original_price:currency') ?? metaCurrency;

        const out: PageSourceProduct = {
            title: UtilHotdealPageSource.text(product?.name) ?? naver?.title ?? UtilHotdealPageSource.text(UtilHotdealPageSource.meta(doc, 'og:title')),
            imageUrl: UtilHotdealPageSource.firstImage(product?.image) ?? naver?.imageUrl ?? UtilHotdealUrlDraft.httpsImageUrl(UtilHotdealPageSource.meta(doc, 'og:image')),
            dealPrice:
                (offer && UtilHotdealPageSource.isKrw(offer.priceCurrency) ? UtilHotdealPageSource.won(offer.price) : null) ??
                naver?.dealPrice ??
                (UtilHotdealPageSource.isKrw(metaCurrency) ? UtilHotdealPageSource.won(metaAmount) : null),
            normalPrice:
                (offer ? UtilHotdealPageSource.strikethroughPrice(offer.priceSpecification) : null) ??
                naver?.normalPrice ??
                (UtilHotdealPageSource.isKrw(metaOriginalCurrency) ? UtilHotdealPageSource.won(metaOriginal) : null),
            stockState: (offer ? UtilHotdealPageSource.stock(offer.availability) : null) ?? naver?.stockState ?? null,
            productUrl: (offer ? UtilHotdealPageSource.httpUrl(offer.url, base) : null) ?? naver?.productUrl ?? base,
        };
        const found = out.title !== null || out.imageUrl !== null || out.dealPrice !== null || out.normalPrice !== null || out.productUrl !== null;
        return found ? out : null;
    }

    /** 쿠팡(`coupang.com` 과 하위 도메인 — `link.coupang.com` 포함) 주소인가 */
    static isCoupang(url: string | null | undefined): boolean {
        const host = UtilHotdealPageSource.host(url).toLowerCase();
        return host === 'coupang.com' || host.endsWith('.coupang.com');
    }

    /** 주소의 호스트 — 못 읽으면 '' */
    static host(url: string | null | undefined): string {
        try {
            return url ? new URL(url).host : '';
        } catch {
            return '';
        }
    }

    /* ── 네이버 스마트스토어·브랜드스토어 ── */

    /**
     * 네이버 스토어 상품 — 소스에 JSON-LD·가격 메타·og:url·canonical 이 없고, 상품은 `window.__PRELOADED_STATE__`(JS 객체 글자) 의 `simpleProductForDetailPage` 에 있다(2026-12-03 실제 소스 확인).
     * 이름 `dispName`(없으면 `name`) · 그림 `representativeImageUrl` · 딜가 `benefitsView.dispDiscountedSalePrice`(즉시 할인 뒤, 쿠폰 전) · 정상가 `dispSalePrice`(딜가보다 클 때만)
     * · 재고 `productStatusType` OUTOFSTOCK → 품절, SALE 이고 `stockQuantity` > 0 → 있음 · 주소 = `serverLocationPath` 의 경로(`/{스토어}/products/{번호}` — 광고·추적 쿼리는 뗀다) + 호스트(body 에 `brandstore` 면 brand.naver.com, 아니면 smartstore.naver.com).
     * 스토어 소스가 아니거나 상품 칸을 못 읽으면 null.
     */
    private static naverStore(html: string): PageSourceProduct | null {
        if (!html.includes('__PRELOADED_STATE__')) return null;
        const p = UtilHotdealPageSource.objectAfter(html, '"simpleProductForDetailPage":');
        if (!p) return null;
        const benefits = p.benefitsView !== null && typeof p.benefitsView === 'object' ? (p.benefitsView as Json) : {};
        const sale = UtilHotdealPageSource.positiveWon(p.dispSalePrice) ?? UtilHotdealPageSource.positiveWon(p.salePrice);
        const deal = UtilHotdealPageSource.positiveWon(benefits.dispDiscountedSalePrice) ?? UtilHotdealPageSource.positiveWon(benefits.discountedSalePrice) ?? sale;
        const status = typeof p.productStatusType === 'string' ? p.productStatusType : '';
        const quantity = typeof p.stockQuantity === 'number' ? p.stockQuantity : null;
        const stockState: DealStock | null = status === 'OUTOFSTOCK' ? 'SOLD_OUT' : status === 'SALE' && quantity !== null && quantity > 0 ? 'IN_STOCK' : null;

        let productUrl: string | null = null;
        const path = /"serverLocationPath":("(?:[^"\\]|\\.)*")/.exec(html)?.[1];
        if (path) {
            try {
                const clean = String(JSON.parse(path)).split(/[?#]/)[0] ?? '';
                if (/^\/[^/]+\/products\/\d+$/.test(clean)) {
                    const brand = /<body[^>]*class="[^"]*\bbrandstore\b/i.test(html);
                    productUrl = `https://${brand ? 'brand' : 'smartstore'}.naver.com${clean}`;
                }
            } catch {
                productUrl = null;
            }
        }
        const out = {
            title: UtilHotdealPageSource.text(p.dispName) ?? UtilHotdealPageSource.text(p.name),
            imageUrl: UtilHotdealUrlDraft.httpsImageUrl(typeof p.representativeImageUrl === 'string' ? p.representativeImageUrl : null),
            dealPrice: deal,
            normalPrice: sale !== null && deal !== null && sale > deal ? sale : null,
            stockState,
            productUrl,
        };
        return out.title !== null || out.dealPrice !== null || out.productUrl !== null ? out : null;
    }

    /** 0 보다 큰 정수 원만(네이버 빈 상품 칸은 0 이다) */
    private static positiveWon(value: unknown): number | null {
        const n = UtilHotdealPageSource.won(value);
        return n !== null && n > 0 ? n : null;
    }

    /**
     * 글자 안에서 `marker` 바로 뒤의 `{…}` 하나를 떼어 JSON 으로 읽는다 — 따옴표 안의 괄호는 센지 않는다.
     * JS 객체 글자라 `undefined` 값이 섞일 수 있어, 그대로 못 읽으면 `:undefined` 를 `:null` 로 바꿔 한 번 더 읽는다. 못 읽으면 null.
     */
    private static objectAfter(text: string, marker: string): Json | null {
        const at = text.indexOf(marker);
        if (at < 0) return null;
        const start = text.indexOf('{', at + marker.length);
        if (start < 0 || text.slice(at + marker.length, start).trim() !== '') return null;
        let depth = 0;
        let inString = false;
        for (let i = start; i < text.length; i++) {
            const c = text[i];
            if (inString) {
                if (c === '\\') i++;
                else if (c === '"') inString = false;
                continue;
            }
            if (c === '"') inString = true;
            else if (c === '{') depth++;
            else if (c === '}' && --depth === 0) {
                const raw = text.slice(start, i + 1);
                for (const candidate of [raw, raw.replace(/:undefined(?=[,}])/g, ':null')]) {
                    try {
                        const value: unknown = JSON.parse(candidate);
                        if (value !== null && typeof value === 'object' && !Array.isArray(value)) return value as Json;
                    } catch {
                        /* 다음 후보 */
                    }
                }
                return null;
            }
        }
        return null;
    }

    /* ── JSON-LD ── */

    /** 문서의 JSON-LD 중 첫 Product — 읽을 수 없는 블록은 건너뛴다 */
    private static findProduct(doc: Document): Json | null {
        for (const script of Array.from(doc.querySelectorAll('script'))) {
            const type = (script.getAttribute('type') ?? '').trim().toLowerCase();
            if (!type.startsWith('application/ld+json')) continue;
            let data: unknown;
            try {
                data = JSON.parse(script.textContent ?? '');
            } catch {
                continue;
            }
            const product = UtilHotdealPageSource.searchProduct(data, 0);
            if (product) return product;
        }
        return null;
    }

    /** 배열·`@graph`·`mainEntity` 안까지 찾는다 */
    private static searchProduct(node: unknown, depth: number): Json | null {
        if (depth > SEARCH_DEPTH || node === null || typeof node !== 'object') return null;
        if (Array.isArray(node)) {
            for (const item of node) {
                const found = UtilHotdealPageSource.searchProduct(item, depth + 1);
                if (found) return found;
            }
            return null;
        }
        const obj = node as Json;
        if (UtilHotdealPageSource.typeIs(obj['@type'], 'Product')) return obj;
        return UtilHotdealPageSource.searchProduct(obj['@graph'], depth + 1) ?? UtilHotdealPageSource.searchProduct(obj.mainEntity, depth + 1);
    }

    /** `@type` 이 그 이름인가 — 글자·배열, `https://schema.org/Product` 꼴도 */
    private static typeIs(type: unknown, name: string): boolean {
        const types = Array.isArray(type) ? type : [type];
        return types.some((v) => typeof v === 'string' && v.split(/[/:#]/).pop() === name);
    }

    /** `offers` 의 첫 오퍼(객체·배열) — 배열이면 가격이 있는 첫 오퍼, 없으면 첫 오퍼 */
    private static firstOffer(offers: unknown): Json | null {
        const list = (Array.isArray(offers) ? offers : [offers]).filter((o): o is Json => o !== null && typeof o === 'object' && !Array.isArray(o));
        return list.find((o) => o.price !== undefined && o.price !== null && o.price !== '') ?? list[0] ?? null;
    }

    /** `priceSpecification`(객체·배열) 중 StrikethroughPrice 의 가격(통화가 KRW 이거나 없을 때) */
    private static strikethroughPrice(spec: unknown): number | null {
        const list = Array.isArray(spec) ? spec : [spec];
        for (const item of list) {
            if (item === null || typeof item !== 'object') continue;
            const s = item as Json;
            if (!UtilHotdealPageSource.typeIs(s.priceType, 'StrikethroughPrice') || !UtilHotdealPageSource.isKrw(s.priceCurrency)) continue;
            const price = UtilHotdealPageSource.won(s.price);
            if (price !== null) return price;
        }
        return null;
    }

    private static stock(availability: unknown): DealStock | null {
        const name = typeof availability === 'string' ? availability.split(/[/:#]/).pop() : '';
        if (name === 'InStock') return 'IN_STOCK';
        if (name === 'OutOfStock' || name === 'SoldOut') return 'SOLD_OUT';
        if (name === 'LimitedAvailability') return 'LOW';
        return null;
    }

    /** `image` — 글자 · 배열 · `{url}`(ImageObject) 중 첫 https 그림 */
    private static firstImage(image: unknown): string | null {
        const list = Array.isArray(image) ? image : [image];
        for (const item of list) {
            const raw = typeof item === 'string' ? item : item && typeof item === 'object' ? (item as Json).url : null;
            const url = UtilHotdealUrlDraft.httpsImageUrl(typeof raw === 'string' ? raw : null);
            if (url) return url;
        }
        return null;
    }

    /* ── 값 ── */

    private static meta(doc: Document, property: string): string | null {
        const el = doc.querySelector(`meta[property="${property}"], meta[name="${property}"]`);
        const value = el?.getAttribute('content')?.trim();
        return value || null;
    }

    /** 통화가 KRW 이거나 없다 */
    private static isKrw(currency: unknown): boolean {
        if (currency === undefined || currency === null) return true;
        const c = String(currency).trim().toUpperCase();
        return c === '' || c === 'KRW';
    }

    /** 가격 → 정수 원(숫자 · 「12,900」·「12900.00」·「₩12,900원」 꼴 글자) — 못 읽거나 음수면 null */
    private static won(value: unknown): number | null {
        let n: number;
        if (typeof value === 'number') n = value;
        else if (typeof value === 'string') {
            const cleaned = value.replace(/[\s,₩원]/g, '').replace(/^KRW/i, '');
            if (!/^\d+(?:\.\d+)?$/.test(cleaned)) return null;
            n = Number(cleaned);
        } else return null;
        if (!Number.isFinite(n) || n < 0 || n > Number.MAX_SAFE_INTEGER) return null;
        return Math.round(n);
    }

    /** 이름 — 글자 참조(`&amp;`)를 풀고 공백을 하나로 모은다. 비면 null */
    private static text(value: unknown): string | null {
        if (typeof value !== 'string') return null;
        let s = value;
        if (s.includes('&') && typeof DOMParser !== 'undefined') s = new DOMParser().parseFromString(s, 'text/html').documentElement.textContent ?? s;
        s = s.replace(/\s+/g, ' ').trim();
        return s || null;
    }

    /** http(s) 주소 — 상대 주소면 `base` 에 붙여 본다. 아니면 null */
    private static httpUrl(value: unknown, base?: string | null): string | null {
        if (typeof value !== 'string' || !value.trim()) return null;
        const raw = value.trim();
        const full = raw.startsWith('//') ? `https:${raw}` : raw;
        try {
            const url = base ? new URL(full, base) : new URL(full);
            return (url.protocol === 'http:' || url.protocol === 'https:') && url.hostname.includes('.') ? url.href : null;
        } catch {
            return null;
        }
    }
}
