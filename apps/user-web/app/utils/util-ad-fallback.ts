import type { AdFallback, AdFallbackPost, AdWhenEmpty } from '~/composables/ad/usePublicAds.types';
import type { BannerAdType } from '~/composables/ad/api/usePublicAdApi.types';
import type { Gadget } from '~/composables/gadget/api/useGadgetApi.types';

/**
 * 광고 배너 가젯(`AD`)의 「광고가 없을 때」(ad-gadget-fallback-contract) — 서버 응답을 읽고, 지금 그릴 모양을 정한다. 상태도 요청도 없다.
 *
 * **서버 응답 모양은 `read` 한 곳에서만 읽는다**(서버와 맞출 자리):
 *   · 공개 응답(계약 「서버 구현 결과」): AD 가젯 `data = { whenEmpty, fallback: null | { kind, imageUrl, href, text, post } }` — 서버가 못 그리면 이미 HIDE · null 로 낸다.
 *   · `data.whenEmpty` 가 없으면(옛 응답 · 관리자 미리보기의 저장 전 설정) `gadget.config.whenEmpty` — `HIDE`(기본 · 값 없음) · `KEEP` · `FALLBACK`
 *   · `gadget.config.fallback` + `gadget.data.fallback`(같은 이름이면 `data` 쪽이 이긴다):
 *       `kind` · `href` · `text` · `source` · `imageUrl`(올린 그림의 공개 주소 — 파일 ID 가 아니다) · `post { id, title, imageUrl, source }`(서버가 고른 글 — 주소는 `/posts/{id}`)
 *   · 대신 보일 내용을 못 그리면(모르는 종류 · 그림 주소 없음 · 문구 없음 · 고른 글 없음) `HIDE` 로 친다 — 지금처럼 숨는다.
 */

const MODES: readonly AdWhenEmpty[] = ['HIDE', 'KEEP', 'FALLBACK'];
const KINDS: readonly AdFallback['kind'][] = ['ABOUT', 'QUIET', 'IMAGE', 'TEXT', 'POST'];
const SOURCES: readonly ('HIGHLIGHT' | 'NOTICE')[] = ['HIGHLIGHT', 'NOTICE'];
/** 안내 문구 글자 한도 — 관리자 `UtilGadgetConfig.AD_FALLBACK_TEXT_MAX` 와 같다 */
const TEXT_MAX = 40;
const HREF_MAX = 500;
/** 가로로 긴 띠 배너 — 대신 보일 내용을 한 줄로 그린다(그 밖은 상자 모양 — 세로) */
const BAND_TYPES: readonly BannerAdType[] = ['WIDE_BANNER', 'STRIP_BANNER', 'HALF_BANNER', 'SMALL_BANNER'];

function obj(value: unknown): Record<string, unknown> {
    return typeof value === 'object' && value !== null && !Array.isArray(value) ? (value as Record<string, unknown>) : {};
}

function oneOf<T extends string>(value: unknown, list: readonly T[]): T | null {
    return list.find((v) => v === value) ?? null;
}

/** 이 사이트 안 경로인가 — `/` 로 시작하고 `//`·스킴·공백·제어 문자·역슬래시가 없다(`UtilGadget` `safePath` 와 같은 규칙) */
function sitePath(value: string): boolean {
    if (!value.startsWith('/') || value.startsWith('//')) return false;
    // eslint-disable-next-line no-control-regex
    return !/[\s\\\u0000-\u001f]/.test(value) && !/^\/[a-zA-Z][a-zA-Z0-9+.-]*:/.test(value);
}

function httpsUrl(value: string): boolean {
    if (!/^https:\/\/[^\s\\]+$/i.test(value)) return false;
    try {
        return new URL(value).protocol === 'https:';
    } catch {
        return false;
    }
}

/** 누르면 갈 곳 — 사이트 안 경로 또는 https 주소, 아니면 null(누를 수 없다) */
function hrefOf(value: unknown): string | null {
    if (typeof value !== 'string') return null;
    const v = value.trim();
    if (v === '' || v.length > HREF_MAX) return null;
    return sitePath(v) || httpsUrl(v) ? v : null;
}

/** 그림 주소 — 사이트 안 경로 또는 https 주소 */
function imageOf(value: unknown): string | null {
    return hrefOf(value);
}

function postOf(value: unknown): AdFallbackPost | null {
    const p = obj(value);
    const id = typeof p.id === 'string' && p.id !== '' ? p.id : typeof p.id === 'number' && Number.isFinite(p.id) ? String(p.id) : '';
    const title = typeof p.title === 'string' ? p.title.trim() : '';
    if (id === '' || title === '') return null;
    return { id, title: title.slice(0, 200), imageUrl: imageOf(p.imageUrl ?? p.thumbnailUrl) };
}

function fallbackOf(raw: Record<string, unknown>): AdFallback | null {
    switch (oneOf(raw.kind, KINDS)) {
        case 'ABOUT':
            return { kind: 'ABOUT' };
        case 'QUIET':
            return { kind: 'QUIET' };
        case 'IMAGE': {
            const imageUrl = imageOf(raw.imageUrl);
            return imageUrl ? { kind: 'IMAGE', imageUrl, href: hrefOf(raw.href) } : null;
        }
        case 'TEXT': {
            const text = typeof raw.text === 'string' ? raw.text.trim().slice(0, TEXT_MAX) : '';
            return text ? { kind: 'TEXT', text, href: hrefOf(raw.href) } : null;
        }
        case 'POST': {
            const post = postOf(raw.post);
            // 고른 곳 — 공개 응답은 글 쪽(`post.source`), 설정은 `fallback.source`
            return post ? { kind: 'POST', source: oneOf(obj(raw.post).source, SOURCES) ?? oneOf(raw.source, SOURCES) ?? 'HIGHLIGHT', post } : null;
        }
        default:
            return null;
    }
}

export default class UtilAdFallback {
    /**
     * 서버 응답에서 「광고가 없을 때」를 읽는다 — 응답 모양을 아는 유일한 곳.
     * @param {Record<string, unknown>} config - 가젯 설정(`gadget.config`).
     * @param {unknown} serverData - 서버가 보낸 가젯 `data`(화면이 채우기 전 값).
     * @returns {{ whenEmpty: AdWhenEmpty; fallback: AdFallback | null }} 읽은 값 — 대신 보일 내용을 못 그리면 `HIDE` · null.
     */
    static read(config: Record<string, unknown>, serverData: unknown): { whenEmpty: AdWhenEmpty; fallback: AdFallback | null } {
        // 서버가 그릴 수 있는지 판정해 `data.whenEmpty` 에 싣는다(못 그리면 HIDE) — 없으면(옛 응답·관리자 미리보기의 저장 전 설정) 설정 값
        const mode = oneOf(obj(serverData).whenEmpty, MODES) ?? oneOf(obj(config).whenEmpty, MODES) ?? 'HIDE';
        if (mode !== 'FALLBACK') return { whenEmpty: mode, fallback: null };
        const fallback = fallbackOf({ ...obj(obj(config).fallback), ...obj(obj(serverData).fallback) });
        return fallback ? { whenEmpty: 'FALLBACK', fallback } : { whenEmpty: 'HIDE', fallback: null };
    }

    /**
     * 화면이 채운 광고 가젯 `data`(`useAdGadgets`)에서 지금 모양 — 배너 가젯이 아니면 HIDE
     * @param {Pick<Gadget, 'type' | 'data'>} gadget - 가젯.
     * @returns {AdWhenEmpty} 모양.
     */
    static modeOf(gadget: Pick<Gadget, 'type' | 'data'>): AdWhenEmpty {
        if (gadget.type !== 'AD') return 'HIDE';
        return oneOf(obj(gadget.data).whenEmpty, MODES) ?? 'HIDE';
    }

    /**
     * 대신 보일 내용을 한 줄(띠)로 그리나 — 가로로 긴 배너 유형(넓은·띠·반·작은). 네모 배너는 상자 모양(세로)
     * @param {BannerAdType} type - 배너 유형.
     * @returns {boolean} 띠면 true.
     */
    static isBand(type: BannerAdType): boolean {
        return BAND_TYPES.includes(type);
    }

    /**
     * 사이트 밖 주소인가 — 새 탭으로 연다
     * @param {string} href - 누르면 갈 곳(읽은 값).
     * @returns {boolean} https 주소면 true.
     */
    static isExternal(href: string): boolean {
        return !href.startsWith('/');
    }
}
