import type {
    AdFallbackConfig,
    AdFallbackKind,
    AdFallbackSource,
    AdWhenEmpty,
    HomeAdBannerType,
    HomeBoardScope,
    GadgetConfig,
    GadgetCardStyle,
    HomeGroupBuySort,
    HomeHotDealSort,
    HomeIrobitTalkTopicConfig,
    HomeIrobitTalkTopicKey,
    HomeLayoutGadget,
    HomePostLead,
    HomePostLikes,
    HomePostListSort,
    HomePostMeta,
    HomePostRowStyle,
    HomePostThumbnail,
    HomeQuickLink,
    HomeQuickLinkKind,
} from '~/composables/home/api/useHomeLayoutApi.types';
import UtilGadgetStyle from '~/utils/util-gadget-style';
import UtilHighlight from '~/utils/util-highlight';
import UtilTag from '~/utils/util-tag';
import { HIGHLIGHT_PLACE_HOME } from '~/composables/content/api/useHighlightApi.types';
import type { FilePurpose } from '~/composables/media/api/useFileApi.types';

/** 가젯이 놓인 자리 — 홈 · 가젯 페이지 · 게시판 레이아웃(고를 수 있는 대상 게시판 범위가 다르다: `FOLDER` 는 페이지에서만, `BOARD` 는 게시판 레이아웃에서만) */
export type GadgetPlace = 'HOME' | 'PAGE' | 'BOARD';

/** 개수 칸 하나 — 칸 이름 · 범위 · 처음 값 */
export interface GadgetCountSpec {
    field: 'count' | 'perBoard';
    min: number;
    max: number;
    initial: number;
}

/** 고칠 수 있는 종류 하나의 공통 칸 — 서버 `GadgetService`·user-web `UtilGadget` 이 읽는 칸·범위·처음 값과 같다. 종류만의 칸은 `normalize` 에 */
export interface GadgetConfigSpec {
    /** 대상 게시판을 고르는가 */
    boards: boolean;
    /** 개수 칸(없으면 null — 바로가기·안내 글) */
    count: GadgetCountSpec | null;
    /** 고를 정렬(없으면 정렬 칸 없음) */
    sorts: readonly string[];
    /** 정렬 처음 값 */
    sort: string | null;
}

/** 설정 창이 막는 문제 하나 — 바로가기 항목의 칸 */
export interface GadgetConfigProblem {
    /** 항목 차례(0부터) */
    index: number;
    field: 'label' | 'value';
    /** 문구 키(`homeLayout.<키>`) */
    key: 'quickLabelRequired' | 'quickBoardRequired' | 'quickPathInvalid';
}

const GROUP_BUY_SORTS: readonly HomeGroupBuySort[] = ['DEADLINE', 'NEWEST', 'POPULAR'];
const HOT_DEALS_SORTS: readonly HomeHotDealSort[] = ['LATEST', 'POPULAR', 'ENDING_SOON'];
const POST_LIST_SORTS: readonly HomePostListSort[] = ['LATEST', 'POPULAR', 'VIEWS', 'LIKES', 'COMMENTS'];
const ROW_STYLES: readonly HomePostRowStyle[] = ['HEADLINE', 'RANK', 'ARTICLE', 'COMPACT', 'LINE'];
/** 글 목록 맨 위 글 — 서버 `GadgetConfigs.POST_LIST_LEADS` */
const POST_LEADS: readonly HomePostLead[] = ['NONE', 'HERO', 'THUMB'];
/** 글 목록 추천 표시 · 줄 간격 — 서버 `GadgetConfigs.LIKES_STYLES`·`ROW_SPACINGS`(home-news-contract) */
const LIKES_STYLES: readonly HomePostLikes[] = ['TEXT', 'ICON', 'LEAD'];
const ROW_SPACINGS: readonly ('NORMAL' | 'TIGHT')[] = ['NORMAL', 'TIGHT'];
/** 글 목록 줄 사진 모양 · 말머리 자리 — 서버 `GadgetConfigs.THUMB_SHAPES`·`PREFIX_PLACES`(알뜰구매 회원장터 2026-12-04) */
const THUMB_SHAPES: readonly ('WIDE' | 'SQUARE')[] = ['WIDE', 'SQUARE'];
const PREFIX_PLACES: readonly ('TITLE' | 'META')[] = ['TITLE', 'META'];
/** 모바일 쪽 넘기기 쪽 수(1 = 끔) · 한 쪽 글 수 — 서버 `GadgetConfigs.MOBILE_PAGES_MAX`·`MOBILE_PAGE_SIZE_*` */
const MOBILE_PAGES = { min: 1, max: 3, initial: 1 } as const;
const MOBILE_PAGE_SIZE = { min: 3, max: 10, initial: 5 } as const;
/** 글 목록 말머리 모양 — 기본(사이트 말머리 모양) · 테두리 칩(서버 POST_LIST `prefixShape` 후보, 처음 DEFAULT) */
const PREFIX_SHAPES: readonly ('DEFAULT' | 'OUTLINE')[] = ['DEFAULT', 'OUTLINE'];
/** 글 목록 「말머리만 보기」 — 말머리 이름 0~10개, 각 1~20자(서버 POST_LIST `prefixNames` 와 같은 범위) */
const PREFIX_NAMES = { max: 10, len: 20 } as const;
/** 하이라이트 좁은 칸 모양 — 서버 `GadgetConfigs.HIGHLIGHT_NARROWS` */
const HIGHLIGHT_NARROWS: readonly ('DEFAULT' | 'LIST')[] = ['DEFAULT', 'LIST'];
const THUMBNAILS: readonly HomePostThumbnail[] = ['AUTO', 'NONE', 'RIGHT', 'LEFT'];
const META: readonly HomePostMeta[] = ['BOARD', 'PREFIX', 'COMMENTS', 'TIME', 'AUTHOR', 'LIKES'];
/** 글 줄 정보 처음 값 — user-web `DEFAULT_META` */
const DEFAULT_META: readonly HomePostMeta[] = ['BOARD', 'PREFIX', 'COMMENTS', 'TIME'];
const QUICK_KINDS: readonly HomeQuickLinkKind[] = ['ALL', 'POPULAR', 'LATEST', 'GROUPS', 'GROUP_BUY', 'BOARD', 'PATH'];
/** 보일 차례 */
const AD_BANNER_TYPES: readonly HomeAdBannerType[] = ['WIDE_BANNER', 'STRIP_BANNER', 'SQUARE_BANNER', 'SMALL_BANNER', 'HALF_BANNER'];
const AD_KINDS: readonly string[] = ['AD', 'AD_TEXT_LINE'];
/** 광고 배너가 없을 때(보일 차례 — 첫 값이 처음 값) · 대신 보일 내용 종류(사이트 소개가 첫째) · 글 하나 고르는 곳 — ad-gadget-fallback-contract */
const AD_WHEN_EMPTY: readonly AdWhenEmpty[] = ['HIDE', 'KEEP', 'FALLBACK'];
const AD_FALLBACK_KINDS: readonly AdFallbackKind[] = ['ABOUT', 'QUIET', 'IMAGE', 'TEXT', 'POST'];
const AD_FALLBACK_SOURCES: readonly AdFallbackSource[] = ['HIGHLIGHT', 'NOTICE'];
/** 안내 문구 글자 한도 · 누르면 갈 곳 글자 한도 */
const AD_FALLBACK_TEXT_MAX = 40;
const AD_FALLBACK_HREF_MAX = 500;
/**
 * 대신 보일 그림 배너를 올리는 파일 쓰임 — 서버 `GADGET_IMAGE`(권한 `layout.settings`, 검사는 하이라이트 대표 이미지와 같음: PNG·JPG·GIF·WEBP 2MB).
 */
const AD_FALLBACK_IMAGE_PURPOSE: FilePurpose = 'GADGET_IMAGE';
/** 마우스 올림 효과 칸(`hover`, 기본 켬 — 사용자 2026-11-10)이 있는 종류 — 누르면 가는 항목이 있는 것(안내 글·광고 2종은 없다). 서버 `GadgetConfigs.HOVER_KINDS`·user-web `UtilGadget.hoverOn` 과 같다 */
const HOVER_KINDS: readonly string[] = ['HIGHLIGHT', 'POST_LIST', 'BOARD_CARDS', 'GALLERY', 'GROUPS', 'GROUP_BUY', 'HOT_DEALS', 'QUICK_LINKS', 'ADULT_POSTS'];
/** 가젯 유형 칸(`cardStyle`)이 있는 종류 — 서버 가젯 유형 종류 목록과 같다(모든 테마 — 카드형 모양은 지금 휴대폰 화면만 그린다) */
const CARD_STYLE_KINDS: readonly string[] = ['POST_LIST', 'HIGHLIGHT', 'GALLERY', 'POINT_GAMES', 'GROUPS', 'HOT_DEALS', 'LAB_SCHEDULE', 'AI_VERIFY', 'ECONOMY_SCHEDULE'];
/** 내용 칸이 가젯 유형(`cardStyle`)뿐인 종류 — ⚙ 「내용」에 종류 안내·저장 전 안내 없이 그 칸만(포인트 게임 · AI·로봇 연구소 2종) */
const CARD_STYLE_ONLY_KINDS: readonly string[] = ['POINT_GAMES', 'LAB_SCHEDULE', 'AI_VERIFY', 'ECONOMY_SCHEDULE'];
/** 가젯 유형 값(보일 차례 — 첫 값이 처음 값) — 기본형 · 카드형(글·항목마다 카드) · 카드형(가젯 하나를 카드 한 장) */
const CARD_STYLES: readonly GadgetCardStyle[] = ['BASIC', 'EACH', 'ONE'];

/** 내용 설정(⚙)을 고칠 수 있는 종류 — 8종 전부(2026-10-30) + 광고 2종 + 포인트 게임(가젯 유형만). user-web `UtilAdminPreview` 의 `SETTABLE_KINDS` 와 같은 종류 */
const SPECS: Readonly<Record<string, GadgetConfigSpec>> = {
    GROUP_BUY: { boards: false, count: { field: 'count', min: 1, max: 10, initial: 5 }, sorts: GROUP_BUY_SORTS, sort: 'DEADLINE' },
    // 핫딜(회원 핫딜 1차) — 핫딜 게시판 고르기는 종류만의 칸(`boards` — 일반 대상 게시판 `boardScope` 와 다르다, `normalize`)
    HOT_DEALS: { boards: false, count: { field: 'count', min: 1, max: 10, initial: 5 }, sorts: HOT_DEALS_SORTS, sort: 'LATEST' },
    POST_LIST: { boards: true, count: { field: 'count', min: 1, max: 30, initial: 10 }, sorts: POST_LIST_SORTS, sort: 'LATEST' },
    // 19금 전용 가젯(adult-board-contract) — 성인 전용 게시판 고르기는 종류만의 칸(`boards` — 핫딜과 같은 slug 목록, 비우면 모든 성인 전용 게시판), 최신순 목록형
    ADULT_POSTS: { boards: false, count: { field: 'count', min: 1, max: 30, initial: 10 }, sorts: [], sort: null },
    GALLERY: { boards: true, count: { field: 'count', min: 1, max: 24, initial: 6 }, sorts: [], sort: null },
    BOARD_CARDS: { boards: true, count: { field: 'perBoard', min: 1, max: 10, initial: 4 }, sorts: [], sort: null },
    HIGHLIGHT: { boards: false, count: { field: 'count', min: 1, max: 6, initial: 5 }, sorts: [], sort: null },
    GROUPS: { boards: false, count: { field: 'count', min: 1, max: 6, initial: 3 }, sorts: [], sort: null },
    QUICK_LINKS: { boards: false, count: null, sorts: [], sort: null },
    NOTICE_TEXT: { boards: false, count: null, sorts: [], sort: null },
    // 배너 유형(`adType`)은 종류만의 칸(`normalize`)
    AD: { boards: false, count: null, sorts: [], sort: null },
    AD_TEXT_LINE: { boards: false, count: { field: 'count', min: 1, max: 5, initial: 3 }, sorts: [], sort: null },
    // 포인트 게임 — 종류만의 내용 칸은 없고 가젯 유형(`cardStyle`)만 고친다(서버 `GadgetConfigs.view` 가 이 칸을 준다). 주식 띠(`STOCK_STRIP`)는 고칠 것이 없어 ⚙ 가 없다
    POINT_GAMES: { boards: false, count: null, sorts: [], sort: null },
    // AI·로봇 연구소 2종(AI·로봇 일정 · AI 답 검증소, 사용자 2026-12-12) — 포인트 게임처럼 가젯 유형(`cardStyle`)만
    // AI·로봇 일정(옛 「마감 다가오는 일정」·「다가오는 일정」)은 줄 수(`count` 1~5, 처음 5 — 홈도 5, 사용자 2026-12-14)도 고친다
    LAB_SCHEDULE: { boards: false, count: { field: 'count', min: 1, max: 5, initial: 5 }, sorts: [], sort: null },
    AI_VERIFY: { boards: false, count: null, sorts: [], sort: null },
    // 개척자 모집 중(pioneer-history-contract) — 보일 게시판 수만
    PIONEER_RECRUIT: { boards: false, count: { field: 'count', min: 1, max: 10, initial: 6 }, sorts: [], sort: null },
    // 경제 일정(사용자 2026-12-14) — 줄 수(`count` 1~5, 처음 5)·가젯 유형
    ECONOMY_SCHEDULE: { boards: false, count: { field: 'count', min: 1, max: 5, initial: 5 }, sorts: [], sort: null },
    // IROBIT 한 줄 토크(irobit-talk-contract) — 주제 셋 각각 볼 게시판(`topics`, 종류만의 칸 — `normalize`). 지금 채팅 중(`STOCK_CHAT`)은 고칠 것이 없어 ⚙ 가 없다
    IROBIT_TALK: { boards: false, count: null, sorts: [], sort: null },
};

/** IROBIT 한 줄 토크 주제(칩 차례) — 서버 config `topics[].key` */
const IROBIT_TALK_TOPICS: readonly HomeIrobitTalkTopicKey[] = ['COMMUNITY', 'AI_ROBOT', 'STOCK'];
/** 게시판 ID 모양 — Snowflake(서버 long). 숫자로 온 값도 글자로 받는다 */
const BOARD_ID = /^[0-9]{1,19}$/;

/** IROBIT 한 줄 토크 주제 읽기 — 세 주제를 늘 차례대로, 모르는 키는 버리고, 게시판 ID 는 모양이 맞는 것만 겹침 없이 20개까지 */
function readTalkTopics(raw: unknown): HomeIrobitTalkTopicConfig[] {
    const list = Array.isArray(raw) ? raw.map(obj) : [];
    return IROBIT_TALK_TOPICS.map((key) => {
        const found = list.find((it) => it.key === key);
        const ids = Array.isArray(found?.boardIds) ? found.boardIds.map((v) => (typeof v === 'number' ? String(v) : v)).filter((v): v is string => typeof v === 'string' && BOARD_ID.test(v)) : [];
        return { key, boardIds: [...new Set(ids)].slice(0, BOARD_PICK_MAX) };
    });
}

/** 직접 고를 수 있는 게시판 수 한도 */
const BOARD_PICK_MAX = 20;
/** 바로가기 항목 수 · 이름 글자 한도 — user-web `quickLinkItems` 가 이름을 12자로 자른다 */
const QUICK_LINK_MAX = 12;
const QUICK_LABEL_MAX = 12;
/** 안내 글 글자 한도 — user-web `noticeText` 가 300자로 자른다 */
const NOTICE_MAX = 300;
/** 게시판 slug 모양 — user-web `UtilGadget` `SLUG` */
const SLUG = /^[A-Za-z0-9_-]{1,60}$/;

function obj(value: unknown): Record<string, unknown> {
    return typeof value === 'object' && value !== null && !Array.isArray(value) ? (value as Record<string, unknown>) : {};
}

function clamp(value: unknown, min: number, max: number, fallback: number): number {
    const n = typeof value === 'number' && Number.isFinite(value) ? Math.round(value) : fallback;
    return Math.min(max, Math.max(min, n));
}

function oneOf<T extends string>(value: unknown, list: readonly T[], fallback: T): T {
    return list.find((v) => v === value) ?? fallback;
}

/** 칸 이름 차례에 상관없는 JSON 글자 */
function stable(value: unknown): string {
    if (Array.isArray(value)) return `[${value.map(stable).join(',')}]`;
    if (value && typeof value === 'object') {
        const o = value as Record<string, unknown>;
        return `{${Object.keys(o)
            .filter((k) => o[k] !== undefined)
            .sort()
            .map((k) => `${JSON.stringify(k)}:${stable(o[k])}`)
            .join(',')}}`;
    }
    return JSON.stringify(value ?? null);
}

/**
 * 대신 보일 내용 읽기 — 종류가 모르는 값이면 사이트 소개, 그 종류가 쓰는 칸만 남긴다(편집 중에는 다른 종류 칸도 들고 있다가 저장할 때 여기서 덜어 낸다)
 * @param {unknown} raw - 받은 값.
 * @returns {AdFallbackConfig} 대신 보일 내용.
 */
function readFallback(raw: unknown): AdFallbackConfig {
    const f = obj(raw);
    const kind = oneOf(f.kind, AD_FALLBACK_KINDS, 'ABOUT');
    const href = typeof f.href === 'string' && f.href.trim() !== '' ? f.href.slice(0, AD_FALLBACK_HREF_MAX) : null;
    switch (kind) {
        case 'IMAGE':
            return { kind, imageFileId: typeof f.imageFileId === 'string' && f.imageFileId !== '' ? f.imageFileId : typeof f.imageFileId === 'number' ? String(f.imageFileId) : null, href };
        case 'TEXT':
            return { kind, text: typeof f.text === 'string' ? f.text.slice(0, AD_FALLBACK_TEXT_MAX) : '', href };
        case 'POST':
            return { kind, source: oneOf(f.source, AD_FALLBACK_SOURCES, 'HIGHLIGHT') };
        default:
            return { kind };
    }
}

/** 바로가기 한 항목 읽기 — 모르는 종류는 null(뺀다). 이름은 12자로 자른다 */
function readLink(raw: unknown): HomeQuickLink | null {
    const it = obj(raw);
    const kind = QUICK_KINDS.find((k) => k === it.kind);
    if (!kind) return null;
    const label = typeof it.label === 'string' ? it.label.slice(0, QUICK_LABEL_MAX) : '';
    const value = kind === 'BOARD' || kind === 'PATH' ? (typeof it.value === 'string' ? it.value : '') : null;
    return { label, kind, value };
}

/**
 * 가젯 내용 설정(관리자 실제 화면 편집의 ⚙ 설정 창 「내용」)의 순수 계산 — 고칠 수 있는 종류, 종류마다 칸·범위·처음 값, 읽기·바로잡기·검사·비교.
 * 공구(개수·정렬, 2026-10-29) · 글 목록 · 갤러리 · 게시판 카드(대상 게시판·개수·정렬, 가젯 페이지 때 넓힘 2026-10-29) ·
 * 8종 전부 + 글 목록 보기 모양 · 게시판 카드 열 수 · 하이라이트 · 소모임 · 바로가기 · 안내 글(2026-10-30 — 서버 `GadgetConfigs`·`GadgetPatches` 와 같은 칸·범위).
 * 값 범위는 user-web `UtilGadget`(공개 화면이 읽는 쪽)에 맞췄다. 대상 게시판 `FOLDER` 는 가젯 페이지에서만, `BOARD`(지금 보는 게시판)는 게시판 레이아웃에서만 — 홈에서는 `ALL`·`PICK`.
 */
export default class UtilGadgetConfig {
    /** 직접 고를 수 있는 게시판 수 한도 */
    static readonly BOARD_PICK_MAX = BOARD_PICK_MAX;
    static readonly ROW_STYLES = ROW_STYLES;
    static readonly THUMBNAILS = THUMBNAILS;
    static readonly META = META;
    /** 글 목록 열 수 · 제목 줄 수(0 = 줄 모양을 따름) · 큰 글 */
    static readonly POST_COLUMNS: readonly number[] = [1, 2];
    static readonly TITLE_LINES: readonly (0 | 1 | 2)[] = [0, 1, 2];
    static readonly POST_LEADS = POST_LEADS;
    /** 추천 표시 · 줄 간격 · 모바일 쪽 넘기기(쪽 수 · 쪽당 글 수) */
    static readonly LIKES_STYLES = LIKES_STYLES;
    static readonly ROW_SPACINGS = ROW_SPACINGS;
    static readonly THUMB_SHAPES = THUMB_SHAPES;
    static readonly PREFIX_PLACES = PREFIX_PLACES;
    static readonly PREFIX_SHAPES = PREFIX_SHAPES;
    static readonly MOBILE_PAGES = MOBILE_PAGES;
    static readonly MOBILE_PAGE_SIZE = MOBILE_PAGE_SIZE;
    /** NEW 배지(최근 N시간, 0 끔) · HOT 배지(추천 N 이상, 0 끔) 범위 */
    static readonly NEW_BADGE = { min: 0, max: 72 } as const;
    static readonly HOT_BADGE = { min: 0, max: 1000 } as const;
    /** 글 목록 「말머리만 보기」 — 이름 최대 수 · 이름 최대 글자 수 */
    static readonly PREFIX_NAMES = PREFIX_NAMES;

    /**
     * 「말머리만 보기」 이름 목록 읽기 — 글자가 아니거나 비었거나 20자를 넘는 것은 빼고, 앞뒤 공백을 떼고, 같은 이름(대소문자 무시)은 처음 것 하나, 10개까지(서버 `GadgetConfigs.prefixNames` 와 같은 규칙)
     * @param {unknown} value - 설정의 값.
     * @returns {string[]} 말머리 이름(비면 거르지 않는다).
     */
    static prefixNames(value: unknown): string[] {
        if (!Array.isArray(value)) return [];
        let out: string[] = [];
        for (const raw of value) {
            if (typeof raw !== 'string') continue;
            out = UtilGadgetConfig.addPrefixName(out, raw).list;
            if (out.length >= PREFIX_NAMES.max) break;
        }
        return out;
    }

    /**
     * 「말머리만 보기」에 이름 하나 넣기 — 빈 글자·겹침(대소문자 무시)은 그대로(문제 아님), 다 찼거나 너무 길면 까닭. 글자 수는 서버(`String.length`)와 같게 센다
     * @param {readonly string[]} list - 지금 이름.
     * @param {string} raw - 넣을 글자.
     * @returns {{ list: string[]; problem: 'TOO_MANY' | 'TOO_LONG' | null }} 새 목록과 까닭.
     */
    static addPrefixName(list: readonly string[], raw: string): { list: string[]; problem: 'TOO_MANY' | 'TOO_LONG' | null } {
        const name = raw.trim();
        const key = name.toLowerCase();
        if (!name || list.some((x) => x.toLowerCase() === key)) return { list: [...list], problem: null };
        if (name.length > PREFIX_NAMES.len) return { list: [...list], problem: 'TOO_LONG' };
        if (list.length >= PREFIX_NAMES.max) return { list: [...list], problem: 'TOO_MANY' };
        return { list: [...list, name], problem: null };
    }
    /** 게시판 카드 열 수 */
    static readonly CARD_COLUMNS: readonly (number | 'AUTO')[] = ['AUTO', 2, 3];
    /** 하이라이트 큰 글 · 사진 */
    static readonly HIGHLIGHT_LEADS: readonly ('HERO' | 'NONE')[] = ['HERO', 'NONE'];
    static readonly HIGHLIGHT_THUMBS: readonly ('ALL' | 'FIRST' | 'NONE')[] = ['ALL', 'FIRST', 'NONE'];
    /** 하이라이트 좁은 칸 모양 — 기본 · 큰 글 + 글자 줄 */
    static readonly HIGHLIGHT_NARROWS = HIGHLIGHT_NARROWS;
    /** 바로가기 모양 · 종류 · 한도 */
    static readonly QUICK_SHAPES: readonly ('PILL' | 'TAB')[] = ['PILL', 'TAB'];
    /** 공구 가젯 보이는 모양 — 한 장씩 넘기기(기본) · 여러 장 나란히(최대 4장) */
    static readonly GROUP_BUY_SHAPES: readonly ('CAROUSEL' | 'SPREAD')[] = ['CAROUSEL', 'SPREAD'];
    static readonly QUICK_KINDS = QUICK_KINDS;
    static readonly QUICK_LINK_MAX = QUICK_LINK_MAX;
    static readonly QUICK_LABEL_MAX = QUICK_LABEL_MAX;
    /** 안내 글 한도 · 모양 */
    static readonly NOTICE_MAX = NOTICE_MAX;
    static readonly NOTICE_FORMATS: readonly ('PLAIN' | 'BULLETS')[] = ['PLAIN', 'BULLETS'];
    static readonly AD_BANNER_TYPES = AD_BANNER_TYPES;
    /** 광고 배너가 없을 때 · 대신 보일 내용 종류 · 글 하나 고르는 곳 · 안내 문구 한도 · 그림 올리기 쓰임(ad-gadget-fallback-contract) */
    static readonly AD_WHEN_EMPTY = AD_WHEN_EMPTY;
    static readonly AD_FALLBACK_KINDS = AD_FALLBACK_KINDS;
    static readonly AD_FALLBACK_SOURCES = AD_FALLBACK_SOURCES;
    static readonly AD_FALLBACK_TEXT_MAX = AD_FALLBACK_TEXT_MAX;
    static readonly AD_FALLBACK_HREF_MAX = AD_FALLBACK_HREF_MAX;
    static readonly AD_FALLBACK_IMAGE_PURPOSE = AD_FALLBACK_IMAGE_PURPOSE;
    /** 가젯 유형 값 — 기본형 · 카드형(글마다) · 카드형(한 장) */
    static readonly CARD_STYLES = CARD_STYLES;

    /**
     * 가젯 유형 칸(`cardStyle`)이 있는 종류인가 — ⚙ 「내용」 탭 맨 위에 「가젯 유형」을 보인다
     * @param {string} type - 가젯 종류.
     * @returns {boolean} 있으면 true.
     */
    static hasCardStyle(type: string): boolean {
        return CARD_STYLE_KINDS.includes(type);
    }

    /**
     * 내용 칸이 가젯 유형뿐인 종류인가(포인트 게임 · AI·로봇 연구소 2종) — ⚙ 「내용」에 종류 안내·저장 전 안내를 두지 않는다
     * @param {string} type - 가젯 종류.
     * @returns {boolean} 가젯 유형만 있으면 true.
     */
    static cardStyleOnly(type: string): boolean {
        return CARD_STYLE_ONLY_KINDS.includes(type);
    }

    /**
     * 광고 가젯인가(`AD`·`AD_TEXT_LINE`) — 새로 넣을 때 처음 꾸미기를 싣는다
     * @param {string} type - 가젯 종류.
     * @returns {boolean} 광고 가젯이면 true.
     */
    static isAdKind(type: string): boolean {
        return AD_KINDS.includes(type);
    }

    /**
     * 마우스 올림 효과 칸(`hover`)이 있는 종류인가 — ⚙ 「모양」 탭에 켬/끔을 보인다
     * @param {string} type - 가젯 종류.
     * @returns {boolean} 있으면 true.
     */
    static hasHover(type: string): boolean {
        return HOVER_KINDS.includes(type);
    }

    /**
     * 내용 설정을 고칠 수 있는 종류인가
     * @param {string} type - 가젯 종류.
     * @returns {boolean} 고칠 수 있으면 true.
     */
    static settable(type: string): boolean {
        return type in SPECS;
    }

    /**
     * 종류의 설정 칸(고칠 수 없는 종류는 null)
     * @param {string} type - 가젯 종류.
     * @returns {GadgetConfigSpec | null} 칸.
     */
    static spec(type: string): GadgetConfigSpec | null {
        return SPECS[type] ?? null;
    }

    /**
     * 그 자리에서 고를 수 있는 대상 게시판 범위(보일 차례 — 첫 값이 처음 값)
     * @param {GadgetPlace} place - 가젯이 놓인 자리.
     * @returns {HomeBoardScope[]} 범위.
     */
    static scopes(place: GadgetPlace): HomeBoardScope[] {
        if (place === 'PAGE') return ['FOLDER', 'PICK', 'ALL'];
        if (place === 'BOARD') return ['BOARD', 'PICK', 'ALL'];
        return ['ALL', 'PICK'];
    }

    /**
     * 처음 값 — 새로 넣은 가젯 · 설정이 없는 가젯. 대상 게시판은 가젯 페이지면 폴더 게시판 전체, 게시판 레이아웃이면 지금 보는 게시판, 홈이면 전체.
     * @param {string} type - 가젯 종류.
     * @param {GadgetPlace} place - 가젯이 놓인 자리.
     * @returns {GadgetConfig | null} 설정(고칠 수 없는 종류는 null).
     */
    static initial(type: string, place: GadgetPlace): GadgetConfig | null {
        const spec = SPECS[type];
        if (!spec) return null;
        const out: GadgetConfig = spec.count ? { [spec.count.field]: spec.count.initial } : {};
        if (spec.sort) out.sort = spec.sort as GadgetConfig['sort'];
        if (spec.boards) {
            out.boardScope = UtilGadgetConfig.scopes(place)[0]!;
            out.boardIds = [];
        }
        if (HOVER_KINDS.includes(type)) out.hover = true;
        if (place === 'PAGE' && HOVER_KINDS.includes(type)) out.pageHead = false;
        if (CARD_STYLE_KINDS.includes(type)) out.cardStyle = 'BASIC';
        switch (type) {
            case 'POST_LIST':
                Object.assign(out, {
                    excludeBoardIds: [],
                    periodTabs: false,
                    tagTabs: [],
                    prefixNames: [],
                    rowStyle: 'HEADLINE',
                    columns: 1,
                    thumbnail: 'AUTO',
                    titleLines: 0,
                    lead: 'NONE',
                    meta: [...DEFAULT_META],
                    dividers: false,
                    newBadgeHours: 0,
                    hotBadgeLikes: 0,
                    likes: 'TEXT',
                    rowSpacing: 'NORMAL',
                    thumbShape: 'WIDE',
                    prefixPlace: 'TITLE',
                    prefixShape: 'DEFAULT',
                    mobilePages: MOBILE_PAGES.initial,
                    mobilePageSize: MOBILE_PAGE_SIZE.initial,
                } satisfies GadgetConfig);
                break;
            case 'BOARD_CARDS':
                Object.assign(out, { cardHead: true, columns: 'AUTO', outline: false, dividers: false, leadPlaceholder: true } satisfies GadgetConfig);
                break;
            case 'HIGHLIGHT':
                Object.assign(out, { lead: 'HERO', thumbs: 'ALL', place: HIGHLIGHT_PLACE_HOME, showAuthor: true, narrow: 'DEFAULT' } satisfies GadgetConfig);
                break;
            case 'QUICK_LINKS':
                Object.assign(out, { shape: 'PILL', items: [] } satisfies GadgetConfig);
                break;
            case 'NOTICE_TEXT':
                Object.assign(out, { text: '', format: 'PLAIN' } satisfies GadgetConfig);
                break;
            case 'AD':
                out.adType = 'WIDE_BANNER';
                out.whenEmpty = 'HIDE';
                break;
            case 'AD_TEXT_LINE':
                out.look = 'BAND';
                break;
            case 'GROUP_BUY':
                out.shape = 'CAROUSEL';
                break;
            case 'HOT_DEALS':
                // 비우면 모든 핫딜 게시판
                out.boards = [];
                out.thumbnails = true;
                out.newBadge = true;
                out.adTop = false;
                out.dates = true;
                break;
            case 'ADULT_POSTS':
                // 비우면 모든 성인 전용 게시판
                out.boards = [];
                break;
            // IROBIT_TALK — 처음 값에 `topics` 를 싣지 않는다: 새 가젯은 서버가 기본 게시판(자유 · AI·로봇 · 개미 광장)으로 채운다(계약 「구현 계약」). 설정 창은 `normalize` 로 세 주제를 빈 채 보인다
        }
        return out;
    }

    /**
     * 읽기·바로잡기 — 범위 밖 개수는 범위 안으로, 모르는 값은 처음 값으로, 고른 게시판이 없으면 그 자리의 처음 범위, 그 자리에서 못 고르는 범위(`FOLDER`·`BOARD`)는 `ALL`.
     * 인기 정렬이 아니면 기간 탭을 끈다. 글 목록 태그 탭은 태그 글자 규칙으로 8개까지. 바로가기는 모르는 종류의 항목을 빼고 12개까지, 안내 글은 300자까지.
     * @param {string} type - 가젯 종류.
     * @param {GadgetConfig | null | undefined} config - 받은 설정.
     * @param {GadgetPlace} place - 가젯이 놓인 자리.
     * @returns {GadgetConfig | null} 설정(고칠 수 없는 종류는 null).
     */
    static normalize(type: string, config: GadgetConfig | Record<string, unknown> | null | undefined, place: GadgetPlace): GadgetConfig | null {
        const spec = SPECS[type];
        const initial = UtilGadgetConfig.initial(type, place);
        if (!spec || !initial) return null;
        const c = obj(config);
        const out: GadgetConfig = spec.count ? { [spec.count.field]: clamp(c[spec.count.field], spec.count.min, spec.count.max, spec.count.initial) } : {};
        if (spec.sort) out.sort = (spec.sorts.includes(String(c.sort)) ? c.sort : spec.sort) as GadgetConfig['sort'];
        if (spec.boards) {
            const ids = Array.isArray(c.boardIds) ? [...new Set(c.boardIds.filter((s): s is string => typeof s === 'string' && s.trim() !== ''))].slice(0, BOARD_PICK_MAX) : [];
            const known: readonly HomeBoardScope[] = ['ALL', 'FOLDER', 'PICK', 'BOARD'];
            let scope: HomeBoardScope = known.find((k) => k === c.boardScope) ?? (ids.length ? 'PICK' : (initial.boardScope ?? 'ALL'));
            if (!UtilGadgetConfig.scopes(place).includes(scope)) scope = 'ALL';
            if (scope === 'PICK' && !ids.length) scope = initial.boardScope ?? 'ALL';
            out.boardScope = scope;
            out.boardIds = scope === 'PICK' ? ids : [];
        }
        if (HOVER_KINDS.includes(type)) out.hover = c.hover !== false; // 마우스 올림 효과 — 칸이 없는 옛 가젯도 켬
        if (place === 'PAGE' && HOVER_KINDS.includes(type)) out.pageHead = c.pageHead === true; // 제목 카드에 넣기 — 가젯 페이지만(서버 GadgetPatches 도 PAGE 만 받는다)
        // 가젯 유형 — 칸이 없거나 모르는 값이면 기본형(BASIC 으로 보내면 서버가 저장 값에서 키를 지운다)
        if (CARD_STYLE_KINDS.includes(type)) out.cardStyle = oneOf(c.cardStyle, CARD_STYLES, 'BASIC');
        switch (type) {
            case 'POST_LIST':
                // 제외할 게시판 — 전체 범위일 때만 쓴다(다른 범위면 비운다, home-news-contract)
                out.excludeBoardIds =
                    out.boardScope === 'ALL' && Array.isArray(c.excludeBoardIds)
                        ? [...new Set(c.excludeBoardIds.filter((s): s is string => typeof s === 'string' && s.trim() !== ''))].slice(0, BOARD_PICK_MAX)
                        : [];
                out.periodTabs = out.sort === 'POPULAR' && c.periodTabs === true;
                // 태그 탭(post-tags-contract) — 태그 글자 규칙으로, 겹침 없이 8개까지(기간 탭과 함께면 공개 화면이 쓰지 않을 뿐 값은 둔다)
                out.tagTabs = UtilTag.list(c.tagTabs, UtilTag.TAB_MAX);
                // 말머리만 보기 — 말머리 이름(대상 게시판들의 같은 이름 말머리 글만, 비우면 거르지 않는다)
                out.prefixNames = UtilGadgetConfig.prefixNames(c.prefixNames);
                out.rowStyle = oneOf(c.rowStyle, ROW_STYLES, 'HEADLINE');
                out.columns = c.columns === 2 || c.columns === '2' ? 2 : 1;
                out.thumbnail = oneOf(c.thumbnail, THUMBNAILS, 'AUTO');
                out.titleLines = c.titleLines === 1 || c.titleLines === 2 ? c.titleLines : 0;
                out.lead = oneOf(c.lead, POST_LEADS, 'NONE');
                out.meta = Array.isArray(c.meta) ? META.filter((k) => (c.meta as unknown[]).includes(k)) : [...DEFAULT_META];
                out.dividers = typeof c.dividers === 'boolean' ? c.dividers : false; // 기본 끔(2026-11-06 사용자)
                out.newBadgeHours = clamp(c.newBadgeHours, UtilGadgetConfig.NEW_BADGE.min, UtilGadgetConfig.NEW_BADGE.max, 0);
                out.hotBadgeLikes = clamp(c.hotBadgeLikes, UtilGadgetConfig.HOT_BADGE.min, UtilGadgetConfig.HOT_BADGE.max, 0);
                out.likes = oneOf(c.likes, LIKES_STYLES, 'TEXT');
                out.rowSpacing = oneOf(c.rowSpacing, ROW_SPACINGS, 'NORMAL');
                out.thumbShape = oneOf(c.thumbShape, THUMB_SHAPES, 'WIDE');
                out.prefixPlace = oneOf(c.prefixPlace, PREFIX_PLACES, 'TITLE');
                out.prefixShape = oneOf(c.prefixShape, PREFIX_SHAPES, 'DEFAULT');
                out.mobilePages = clamp(c.mobilePages, MOBILE_PAGES.min, MOBILE_PAGES.max, MOBILE_PAGES.initial);
                out.mobilePageSize = clamp(c.mobilePageSize, MOBILE_PAGE_SIZE.min, MOBILE_PAGE_SIZE.max, MOBILE_PAGE_SIZE.initial);
                break;
            case 'BOARD_CARDS':
                out.cardHead = c.cardHead !== false;
                out.outline = c.outline === true;
                out.dividers = c.dividers === true;
                out.leadPlaceholder = c.leadPlaceholder !== false;
                out.columns = c.columns === 2 || c.columns === '2' ? 2 : c.columns === 3 || c.columns === '3' ? 3 : 'AUTO';
                break;
            case 'HIGHLIGHT':
                out.lead = c.lead === 'NONE' ? 'NONE' : 'HERO';
                out.thumbs = oneOf(c.thumbs, UtilGadgetConfig.HIGHLIGHT_THUMBS, 'ALL');
                out.showAuthor = c.showAuthor !== false; // 작성자 보이기 — 칸이 없는 옛 가젯도 켬
                out.narrow = oneOf(c.narrow, HIGHLIGHT_NARROWS, 'DEFAULT');
                // 곳 — 모양만 본다(없는 곳은 공개 읽기가 home 으로 친다, 서버 `GadgetPatches` 와 같다)
                out.place = typeof c.place === 'string' && UtilHighlight.PLACE_KEY.test(c.place) ? c.place : HIGHLIGHT_PLACE_HOME;
                break;
            case 'GROUP_BUY':
                out.shape = oneOf(c.shape, UtilGadgetConfig.GROUP_BUY_SHAPES, 'CAROUSEL'); // 칸이 없는 옛 가젯은 한 장씩 넘기기
                break;
            case 'QUICK_LINKS':
                out.shape = oneOf(c.shape, UtilGadgetConfig.QUICK_SHAPES, 'PILL');
                out.items = (Array.isArray(c.items) ? c.items : [])
                    .map(readLink)
                    .filter((it): it is HomeQuickLink => it !== null)
                    .slice(0, QUICK_LINK_MAX);
                break;
            case 'NOTICE_TEXT':
                out.text = typeof c.text === 'string' ? c.text.slice(0, NOTICE_MAX) : '';
                out.format = oneOf(c.format, UtilGadgetConfig.NOTICE_FORMATS, 'PLAIN');
                break;
            case 'AD':
                out.adType = oneOf(c.adType, AD_BANNER_TYPES, 'WIDE_BANNER');
                // 광고가 없을 때 — 값 없는 옛 가젯은 숨기기. 대신 보일 내용은 FALLBACK 일 때만 싣는다(ad-gadget-fallback-contract)
                out.whenEmpty = oneOf(c.whenEmpty, AD_WHEN_EMPTY, 'HIDE');
                if (out.whenEmpty === 'FALLBACK') out.fallback = readFallback(c.fallback);
                break;
            case 'AD_TEXT_LINE':
                out.look = c.look === 'CARD' ? 'CARD' : 'BAND';
                break;
            case 'HOT_DEALS':
                // 핫딜 게시판 slug — 모양이 맞는 것만, 겹침 없이 고른 차례로(20개까지)
                out.boards = Array.isArray(c.boards) ? [...new Set(c.boards.filter((s): s is string => typeof s === 'string' && SLUG.test(s)))].slice(0, BOARD_PICK_MAX) : [];
                out.thumbnails = c.thumbnails !== false; // 줄 사진 — 칸이 없는 옛 가젯도 켬
                out.newBadge = c.newBadge !== false; // 새 글 N — 칸이 없는 옛 가젯도 켬
                out.adTop = c.adTop === true; // 광고 핫딜 위에 보이기 — 기본 끔
                out.dates = c.dates !== false; // 줄 날짜 보이기 — 기본 켬
                break;
            case 'ADULT_POSTS':
                // 성인 전용 게시판 slug — 핫딜 게시판 고르기와 같은 규칙(모양이 맞는 것만, 겹침 없이 20개까지)
                out.boards = Array.isArray(c.boards) ? [...new Set(c.boards.filter((s): s is string => typeof s === 'string' && SLUG.test(s)))].slice(0, BOARD_PICK_MAX) : [];
                break;
            case 'IROBIT_TALK':
                // 주제 셋 각각 볼 게시판 ID(irobit-talk-contract — 서버 config `topics`)
                out.topics = readTalkTopics(c.topics);
                break;
        }
        return out;
    }

    /**
     * 저장할 모양으로 — 바로잡고, 바로가기 이름·값과 안내 글의 앞뒤 공백을 뗀다
     * @param {string} type - 가젯 종류.
     * @param {GadgetConfig} config - 편집 중 설정.
     * @param {GadgetPlace} place - 가젯이 놓인 자리.
     * @returns {GadgetConfig | null} 설정.
     */
    static finish(type: string, config: GadgetConfig, place: GadgetPlace): GadgetConfig | null {
        const out = UtilGadgetConfig.normalize(type, config, place);
        if (!out) return null;
        if (out.items) out.items = out.items.map((it) => ({ ...it, label: it.label.trim(), value: it.value === null ? null : it.value.trim() }));
        if (typeof out.text === 'string') out.text = out.text.trim();
        if (out.fallback) {
            const f = out.fallback;
            if (typeof f.text === 'string') f.text = f.text.trim();
            if (typeof f.href === 'string') f.href = f.href.trim() || null;
        }
        return out;
    }

    /**
     * 대신 보일 내용 읽기(종류가 쓰는 칸만, 모르는 종류는 사이트 소개) — 설정 창이 「대신 보일 내용」을 다시 고를 때 저장된 값을 되살린다
     * @param {unknown} raw - 받은 `fallback`(없으면 사이트 소개).
     * @returns {AdFallbackConfig} 대신 보일 내용.
     */
    static fallbackOf(raw: unknown): AdFallbackConfig {
        return readFallback(raw);
    }

    /**
     * 대신 보일 내용의 「누르면 갈 곳」으로 쓸 수 있는가 — 사이트 안 경로(`isSitePath`) 또는 `https://` 주소(공백 없음, 500자 이하)
     * @param {string} value - 주소.
     * @returns {boolean} 쓸 수 있으면 true.
     */
    static isFallbackHref(value: string): boolean {
        if (value.length > AD_FALLBACK_HREF_MAX) return false;
        if (value.startsWith('/')) return UtilGadgetConfig.isSitePath(value);
        if (!/^https:\/\/[^\s\\]+$/i.test(value)) return false;
        try {
            return new URL(value).protocol === 'https:';
        } catch {
            return false;
        }
    }

    /**
     * 광고 배너의 대신 보일 내용에서 적용 전에 막을 문제 — 그림 배너는 그림, 안내 문구는 1자 이상, 누르면 갈 곳은 비우거나 쓸 수 있는 주소(`isFallbackHref`)
     * @param {GadgetConfig | null} config - 편집 중 설정.
     * @returns {('fallbackImageRequired' | 'fallbackTextRequired' | 'fallbackHrefInvalid')[]} 문구 키(`homeLayout.<키>`) — 없으면 빈 배열.
     */
    static fallbackProblems(config: GadgetConfig | null): ('fallbackImageRequired' | 'fallbackTextRequired' | 'fallbackHrefInvalid')[] {
        const f = config?.whenEmpty === 'FALLBACK' ? config.fallback : undefined;
        if (!f) return [];
        const out: ('fallbackImageRequired' | 'fallbackTextRequired' | 'fallbackHrefInvalid')[] = [];
        if (f.kind === 'IMAGE' && !f.imageFileId) out.push('fallbackImageRequired');
        if (f.kind === 'TEXT' && !(f.text ?? '').trim()) out.push('fallbackTextRequired');
        const href = (f.href ?? '').trim();
        if ((f.kind === 'IMAGE' || f.kind === 'TEXT') && href !== '' && !UtilGadgetConfig.isFallbackHref(href)) out.push('fallbackHrefInvalid');
        return out;
    }

    /**
     * 이 사이트 안 경로인가 — `/` 로 시작하고 `//`·스킴·공백·제어 문자·역슬래시가 없고 300자 이하(user-web `safePath` 와 같다)
     * @param {string} value - 경로.
     * @returns {boolean} 쓸 수 있으면 true.
     */
    static isSitePath(value: string): boolean {
        if (!value.startsWith('/') || value.startsWith('//') || value.length > 300) return false;
        // eslint-disable-next-line no-control-regex
        return !/[\s\\\u0000-\u001f]/.test(value) && !/^\/[a-zA-Z][a-zA-Z0-9+.-]*:/.test(value);
    }

    /**
     * 적용 전에 막을 문제 — 바로가기 항목의 이름 없음 · 게시판 안 고름 · 사이트 안 경로가 아님(공개 화면은 그런 항목을 그리지 않는다)
     * @param {string} type - 가젯 종류.
     * @param {GadgetConfig | null} config - 편집 중 설정.
     * @returns {GadgetConfigProblem[]} 문제(없으면 빈 배열).
     */
    static problems(type: string, config: GadgetConfig | null): GadgetConfigProblem[] {
        if (type !== 'QUICK_LINKS' || !config?.items) return [];
        const out: GadgetConfigProblem[] = [];
        config.items.forEach((it, index) => {
            if (!it.label.trim()) out.push({ index, field: 'label', key: 'quickLabelRequired' });
            const value = (it.value ?? '').trim();
            if (it.kind === 'BOARD' && !SLUG.test(value)) out.push({ index, field: 'value', key: 'quickBoardRequired' });
            if (it.kind === 'PATH' && !UtilGadgetConfig.isSitePath(value)) out.push({ index, field: 'value', key: 'quickPathInvalid' });
        });
        return out;
    }

    /**
     * 바뀜 비교용 글자 — 칸 차례에 상관없이 같은 설정이면 같은 글자
     * @param {GadgetConfig | null | undefined} config - 설정.
     * @returns {string} 비교 글자.
     */
    static key(config: GadgetConfig | null | undefined): string {
        return config ? stable(config) : '';
    }

    /**
     * 가젯 하나의 바뀜 비교용 글자 — 제목 · PC/모바일 노출 · 꾸미기 · 내용 설정
     * @param {HomeLayoutGadget} gadget - 가젯.
     * @returns {string} 비교 글자.
     */
    static gadgetKey(gadget: HomeLayoutGadget): string {
        return JSON.stringify([gadget.title, gadget.desktop, gadget.mobile, UtilGadgetStyle.key(gadget.style, gadget.type), UtilGadgetConfig.key(gadget.config)]);
    }

    /**
     * 가젯 사본 — 꾸미기·설정 안의 배열·객체까지 새로 만든다(반응형 감싸기를 벗긴 평범한 값)
     * @param {HomeLayoutGadget} gadget - 가젯.
     * @returns {HomeLayoutGadget} 사본.
     */
    static copy(gadget: HomeLayoutGadget): HomeLayoutGadget {
        return JSON.parse(JSON.stringify(gadget)) as HomeLayoutGadget;
    }
}
