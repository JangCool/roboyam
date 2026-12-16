import type { PostFeedRow } from '~/composables/board/api/usePostApi.types';
import type { GroupRow } from '~/composables/group/api/useGroupApi.types';
import type { GroupBuyListItem } from '~/composables/groupbuy/api/useGroupBuyApi.types';
import type { PopularPeriod } from '~/composables/home/api/useHomeApi.types';
import type {
    BoardCard,
    BoardCardsConfig,
    GadgetBadgeConfig,
    GadgetEmptyStyle,
    GadgetKind,
    GadgetMore,
    GadgetStyle,
    GadgetIconUpload,
    GadgetTablerIcon,
    GadgetTablerPath,
    GadgetTitleIcon,
    GalleryItem,
    HighlightConfig,
    Gadget,
    GadgetsResponse,
    GroupBuyShape,
    HomeHighlight,
    HotDealsConfig,
    IrobitTalkAvatar,
    IrobitTalkData,
    IrobitTalkTopic,
    IrobitTalkTopicKey,
    NoticeTextData,
    PostListConfig,
    PostListLikes,
    PostListMeta,
    PostListThumbnail,
    QuickLinkItem,
    QuickLinksConfig,
} from '~/composables/gadget/api/useGadgetApi.types';
import UtilHomeLayout from '#layers/home-layout/utils/util-home-layout';
import UtilAdFallback from '~/utils/util-ad-fallback';
import UtilColor from '~/utils/util-color';
import UtilGroupBuy from '~/utils/util-group-buy';
import UtilPostTag from '~/utils/util-post-tag';

/**
 * 가젯의 순수 계산 — 서버 응답(`GET /api/home/gadgets`)을 읽고(없는 칸·모르는 값에도 깨지지 않게), 가젯을 폭에 따라 거르고,
 * 「더보기」·바로가기 주소, 글 줄 모양, 꾸미기 CSS 변수를 정한다. 상태도 요청도 없다. community `utils/util-home-gadget.ts` 를 아이로빗 가젯 8종으로 줄였다.
 * 색 값은 `UtilColor`(프리셋 12색·자유 색 보정), 종류 → 컴포넌트는 `UtilGadgetRegistry`.
 *
 * **모르는 키는 건너뛴다**: 모르는 종류(`type`)는 `isVisible` 이 false(그리지 않는다), 모르는 값은 칸마다 기본값.
 */

/** 보는 사람 — 사람에 따라 자리째 감추는 가젯(`hiddenForViewer`)이 본다 */
export interface GadgetViewer {
    /** 사업자 전용 계정인가(포인트가 없다 — 포인트 게임 가젯을 감춘다) */
    businessAccount: boolean;
}

/** 가젯 종류 8종 + 광고 2종 — 화면이 아는 것 */
const KINDS: readonly GadgetKind[] = ['HIGHLIGHT', 'POST_LIST', 'BOARD_CARDS', 'GALLERY', 'GROUPS', 'GROUP_BUY', 'HOT_DEALS', 'QUICK_LINKS', 'NOTICE_TEXT', 'AD', 'AD_TEXT_LINE', 'TIPS_HEADLINE', 'TIPS_LATEST', 'TIPS_POPULAR', 'TIPS_TAGS', 'ADULT_POSTS', 'POINT_GAMES', 'STOCK_STRIP', 'LAB_SCHEDULE', 'AI_VERIFY', 'ECONOMY_SCHEDULE', 'IROBIT_TALK', 'STOCK_CHAT'];

/** 머리를 숨기는 것이 처음 꾸미기인 종류(키가 빠진 응답의 기본값) — 광고는 「광고」 표시가 제목 노릇을 한다(admin `UtilGadgetStyle.initial` 과 같다) */
const HEADERLESS_KINDS: readonly string[] = ['AD', 'AD_TEXT_LINE', 'STOCK_STRIP'];
/** 카드 없이(평평) 그리는 것이 처음 꾸미기인 종류 — 배너는 그림 자체가 면이라 카드를 겹치지 않는다 */
const FLAT_KINDS: readonly string[] = ['AD'];

const META_KEYS: readonly PostListMeta[] = ['BOARD', 'PREFIX', 'COMMENTS', 'TIME', 'AUTHOR', 'LIKES'];
/** 글 가젯의 기본 표시 칸(community 계약서 2-1) */
const DEFAULT_META: readonly PostListMeta[] = ['BOARD', 'PREFIX', 'COMMENTS', 'TIME'];

/** 비어도 영역을 남기는 종류(키가 빠진 응답의 기본값) — 제목이 있는 내용 영역. 공구·바로가기·안내 글은 비면 사라진다 */
const KEEP_KINDS: readonly GadgetKind[] = ['POST_LIST', 'BOARD_CARDS', 'GALLERY', 'HIGHLIGHT', 'GROUPS'];

const ICON = /^pi-[a-z0-9-]{2,60}$/;
/** Tabler 아이콘 — 이름 · path 의 d(경로 명령·숫자만) · 칠(currentColor/none) · 투명도 0~1 (서버 `GadgetStyles.tabler` 와 같은 검사) */
const TABLER_NAME = /^[a-z0-9]+(?:-[a-z0-9]+)*$/;
const PATH_D = /^[MmLlHhVvCcSsQqTtAaZz0-9.,\s+\-eE]+$/;
const OPACITY = /^(?:0|1|0?\.\d{1,3}|1\.0{1,3})$/;
const FILE_ID = /^[0-9]{1,19}$/;
const SLUG = /^[A-Za-z0-9_-]{1,60}$/;
/** 한 줄 토크 주제 칩의 차례(커뮤니티 · AI·로봇 · 주식 — irobit-talk-contract 「이름·모양」) — 응답 차례와 무관하게 이 차례로 보인다 */
const IROBIT_TALK_TOPICS: readonly IrobitTalkTopicKey[] = ['COMMUNITY', 'AI_ROBOT', 'STOCK'];
/** 휴대폰(한 열)에서는 그리지 않는 종류 — 지금 채팅 중(하단 탭에 채팅이 있다, irobit-talk-contract 「지금 채팅 중」). 서버도 `mobile: false` 로 준다 */
const DESKTOP_ONLY_KINDS: readonly string[] = ['STOCK_CHAT'];
/** 응답 한 번에 받을 가젯 상한 — 이상한 응답에 화면이 무거워지지 않게(서버 한도는 템플릿당 20) */
const MAX_GADGETS = 40;
/** 마우스 올림 효과 칸(`hover`)이 있는 종류 — 서버 `GadgetConfigs.HOVER_KINDS` 와 같다 */
const HOVER_KINDS: readonly string[] = ['HIGHLIGHT', 'POST_LIST', 'BOARD_CARDS', 'GALLERY', 'GROUPS', 'GROUP_BUY', 'HOT_DEALS', 'QUICK_LINKS', 'ADULT_POSTS'];

function obj(value: unknown): Record<string, unknown> {
    return typeof value === 'object' && value !== null && !Array.isArray(value) ? (value as Record<string, unknown>) : {};
}

function text(value: unknown, fallback: string, max = 1000): string {
    return typeof value === 'string' ? value.slice(0, max) : fallback;
}

function bool(value: unknown, fallback: boolean): boolean {
    return typeof value === 'boolean' ? value : fallback;
}

function int(value: unknown, fallback: number, min: number, max: number): number {
    const n = typeof value === 'number' ? value : typeof value === 'string' && value.trim() !== '' ? Number(value) : Number.NaN;
    return Number.isFinite(n) ? Math.min(max, Math.max(min, Math.trunc(n))) : fallback;
}

function oneOf<T extends string>(value: unknown, list: readonly T[], fallback: T): T {
    return list.find((v) => v === value) ?? fallback;
}

function list(value: unknown): unknown[] {
    return Array.isArray(value) ? value : [];
}

/** 이 사이트 안 경로인가 — `/` 로 시작하고 `//`·스킴·공백·제어 문자·역슬래시가 없다 */
function safePath(value: unknown): string | null {
    if (typeof value !== 'string') return null;
    if (!value.startsWith('/') || value.startsWith('//')) return null;
    // eslint-disable-next-line no-control-regex
    if (/[\s\\\u0000-\u001f]/.test(value) || /^\/[a-zA-Z][a-zA-Z0-9+.-]*:/.test(value)) return null;
    return value.length <= 300 ? value : null;
}

/** 한 줄 토크 「아바타 줄」 한도 — 관리자 저장 규칙(묶음 1~4 · 묶음마다 1~3 · 합쳐 6 이하)과 같다. 넘치는 것은 버린다 */
const TALK_AVATAR_LIMIT = { groups: 4, perGroup: 3, total: 6 } as const;

/** 그림 주소로 쓸 수 있는가 — 사이트 안 경로(`/…`, `//` 아님) 또는 http(s) 주소, 공백 없이 500자까지 */
function imageSrc(value: unknown): string | null {
    if (typeof value !== 'string' || value.length > 500 || /\s/.test(value)) return null;
    return (value.startsWith('/') && !value.startsWith('//')) || /^https?:\/\//i.test(value) ? value : null;
}

/** 한 줄 토크 질문의 「아바타 줄」 — 묶음(단계)마다 그림 주소. 빈 묶음·모르는 값은 버리고 한도를 넘으면 자른다 */
function talkAvatarGroups(value: unknown): string[][] {
    const out: string[][] = [];
    let total = 0;
    for (const raw of list(value)) {
        if (out.length >= TALK_AVATAR_LIMIT.groups || total >= TALK_AVATAR_LIMIT.total) break;
        const group = list(raw)
            .map(imageSrc)
            .filter((v): v is string => v !== null)
            .slice(0, Math.min(TALK_AVATAR_LIMIT.perGroup, TALK_AVATAR_LIMIT.total - total));
        if (group.length === 0) continue;
        out.push(group);
        total += group.length;
    }
    return out;
}

/** 게시판이 섞인 글 줄로 쓸 수 있는가 — 그릴 때 꼭 필요한 칸만 본다 */
function isFeedRow(value: unknown): value is PostFeedRow {
    const v = obj(value);
    const board = obj(v.board);
    return typeof v.id === 'string' && typeof v.title === 'string' && typeof v.createdAt === 'string' && typeof board.slug === 'string' && typeof board.name === 'string' && typeof v.author === 'object' && v.author !== null;
}

function isKnownKind(type: unknown): type is GadgetKind {
    return typeof type === 'string' && (KINDS as readonly string[]).includes(type);
}

function readEmpty(raw: unknown, type: unknown): GadgetEmptyStyle {
    const e = obj(raw);
    return { keep: bool(e.keep, UtilGadget.defaultKeep(type)), message: bool(e.message, true), text: text(e.text, '', 40) };
}

function readStyle(raw: unknown, type: unknown): GadgetStyle {
    const s = obj(raw);
    return {
        icon: typeof s.icon === 'string' && ICON.test(s.icon) ? s.icon : null,
        headerStyle: oneOf(s.headerStyle, ['BAR', 'UNDERLINE', 'FILLED', 'PLAIN', 'HIDDEN'] as const, typeof type === 'string' && HEADERLESS_KINDS.includes(type) ? 'HIDDEN' : 'BAR'),
        titleSize: oneOf(s.titleSize, ['S', 'M', 'L'] as const, 'M'),
        titleColor: UtilColor.normalize(s.titleColor),
        subtitle: text(s.subtitle, '', 40),
        cardLook: oneOf(s.cardLook, ['DEFAULT', 'FLAT', 'OUTLINE', 'TINT'] as const, typeof type === 'string' && FLAT_KINDS.includes(type) ? 'FLAT' : 'DEFAULT'),
        cardColor: UtilColor.normalize(s.cardColor),
        mobileFold: oneOf(s.mobileFold, ['NONE', 'OPEN', 'CLOSED'] as const, 'NONE'),
        bottomSpace: oneOf(s.bottomSpace, ['NORMAL', 'TIGHT'] as const, 'NORMAL'),
        empty: readEmpty(s.empty, type),
        iconShow: typeof s.iconShow === 'boolean' ? s.iconShow : null,
        iconSource: oneOf(s.iconSource, ['PRIME', 'TABLER', 'UPLOAD'] as const, 'PRIME'),
        iconTabler: readTabler(s.iconTabler),
        iconUpload: readIconUpload(s.iconUpload),
        iconColor: UtilColor.normalize(s.iconColor),
        iconBg: s.iconBg === 'NONE' || s.iconBg === 'SOFT' ? s.iconBg : null,
    };
}

/** Tabler 아이콘 한 개 — 모양이 하나라도 틀리면 null(그리지 않는다) */
function readTabler(raw: unknown): GadgetTablerIcon | null {
    const t = obj(raw);
    if (typeof t.name !== 'string' || t.name.length > 60 || !TABLER_NAME.test(t.name) || !Array.isArray(t.paths) || t.paths.length === 0 || t.paths.length > 40) return null;
    const paths: GadgetTablerPath[] = [];
    for (const rawPath of t.paths) {
        const p = obj(rawPath);
        if (typeof p.d !== 'string' || p.d.length > 3000 || !PATH_D.test(p.d)) return null;
        const path: GadgetTablerPath = { d: p.d };
        for (const paint of ['fill', 'stroke'] as const) {
            if (p[paint] === undefined) continue;
            if (p[paint] !== 'currentColor' && p[paint] !== 'none') return null;
            path[paint] = p[paint];
        }
        if (p.opacity !== undefined) {
            if (typeof p.opacity !== 'string' || !OPACITY.test(p.opacity)) return null;
            path.opacity = p.opacity;
        }
        paths.push(path);
    }
    return { name: t.name, paths };
}

/** 올린 아이콘 — 주소는 사이트 안(`/…`) 또는 https, CSS `url()` 에 넣을 수 있는 글자만(공백·따옴표·괄호·역슬래시·제어 문자 없음) */
function readIconUpload(raw: unknown): GadgetIconUpload | null {
    const u = obj(raw);
    if (typeof u.fileId !== 'string' || !FILE_ID.test(u.fileId) || typeof u.svg !== 'boolean' || typeof u.url !== 'string') return null;
    const url = u.url;
    const ok = url.length <= 500 && !url.startsWith('//') && (url.startsWith('/') || url.startsWith('https://')) && !/[\s"'()\\\u0000-\u001f]/.test(url);
    return ok ? { fileId: u.fileId, url, svg: u.svg } : null;
}

function readMore(raw: unknown): GadgetMore | null {
    const m = obj(raw);
    const to = safePath(m.to);
    if (to === null) return null;
    return { label: typeof m.label === 'string' && m.label.trim() !== '' ? m.label.trim().slice(0, 12) : null, to };
}

function readBadge(raw: unknown): GadgetBadgeConfig {
    const b = obj(raw);
    const mode = oneOf(b.mode, ['AUTO', 'FIXED', 'NEUTRAL'] as const, 'AUTO');
    const color = UtilColor.normalize(b.color);
    // 색 없는 고정은 그릴 수 없다 — 자동으로
    return mode === 'FIXED' && color === null ? { mode: 'AUTO', color: null } : { mode, color: mode === 'FIXED' ? color : null };
}

function readGadget(raw: unknown): Gadget | null {
    const g = obj(raw);
    const id = typeof g.id === 'string' && g.id !== '' ? g.id : typeof g.id === 'number' && Number.isFinite(g.id) ? String(g.id) : '';
    if (id === '' || typeof g.type !== 'string' || g.type === '') return null;
    return {
        id,
        type: g.type,
        title: text(g.title, '', 40),
        desktop: bool(g.desktop, true),
        mobile: bool(g.mobile, true),
        empty: bool(g.empty, false),
        locked: bool(g.locked, false),
        hidden: bool(g.hidden, false),
        style: readStyle(g.style, g.type),
        config: obj(g.config),
        more: readMore(g.more),
        data: g.data ?? null,
    };
}

export default class UtilGadget {
    /** 데스크톱으로 보는 폭 — Tailwind `lg`(1024px). 가젯의 PC/모바일 노출(`desktop`·`mobile`)과 홈 격자(`GadgetGrid`)의 데스크톱 배치가 이 경계를 쓴다 */
    static readonly WIDE_QUERY = '(min-width: 1024px)';

    /** 가젯 종류 8종 + 광고 2종 */
    static readonly KINDS: readonly GadgetKind[] = KINDS;

    /**
     * 서버 응답을 읽는다 — 없는 칸·모르는 값은 기본값, ID 없는 가젯·같은 ID 는 버린다. 배치는 `UtilHomeLayout.read`(모르는 가젯 자리는 버리고, 자리가 없는 가젯은 맨 아래에).
     * @param {unknown} raw - 서버 응답.
     * @returns {GadgetsResponse | null} 읽은 응답. `gadgets` 가 배열이 아니면 null(화면은 오류로 본다).
     */
    static sanitize(raw: unknown): GadgetsResponse | null {
        const r = obj(raw);
        if (!Array.isArray(r.gadgets)) return null;
        const seen = new Set<string>();
        const gadgets: Gadget[] = [];
        for (const rawGadget of r.gadgets) {
            if (gadgets.length >= MAX_GADGETS) break;
            const gadget = readGadget(rawGadget);
            if (gadget === null || seen.has(gadget.id)) continue;
            seen.add(gadget.id);
            gadgets.push(gadget);
        }
        return {
            theme: text(r.theme, '', 40),
            layout: UtilHomeLayout.read(r.layout, gadgets.map((g) => g.id)),
            gadgets,
        };
    }

    /**
     * 비었을 때 영역을 남기는 종류별 기본값
     * @param {unknown} type - 가젯 종류.
     * @returns {boolean} 기본이 「남김」이면 true.
     */
    static defaultKeep(type: unknown): boolean {
        return typeof type === 'string' && (KEEP_KINDS as readonly string[]).includes(type);
    }

    /**
     * 이 사람에게 자리째 감추는 가젯인가 — 서버 숨김 표시(`hidden` — 지금은 19금 전용 가젯 `ADULT_POSTS` 를 성인이 아닌 사람이 볼 때, adult-board-contract).
     * 19금 전용 가젯은 숨김 표시가 없는 옛 응답이어도 데이터가 없거나(null) 잠겼으면(비로그인) 자리도 남기지 않는다.
     * 포인트 게임 가젯(`POINT_GAMES`)은 사업자 전용 계정에게 감춘다(포인트가 없다 — 서버는 공용 응답이라 사람을 모른다, point-games-contract).
     * @param {Gadget} gadget - 가젯.
     * @param {GadgetViewer} [viewer] - 보는 사람(주지 않으면 사람에 따른 감춤은 하지 않는다).
     * @returns {boolean} 감추면 true.
     */
    static hiddenForViewer(gadget: Gadget, viewer?: GadgetViewer): boolean {
        if (gadget.hidden === true) return true;
        if (gadget.type === 'POINT_GAMES') return viewer?.businessAccount === true;
        return gadget.type === 'ADULT_POSTS' && (gadget.locked || gadget.data === null);
    }

    /**
     * 비었을 때 통째로 감추는가 — 내용이 없고 영역 유지가 꺼져 있을 때. 잠긴 가젯은 감추지 않는다
     * @param {Gadget} gadget - 가젯.
     * @returns {boolean} 감추면 true.
     */
    static hiddenWhenEmpty(gadget: Gadget): boolean {
        if (gadget.locked || !gadget.empty) return false;
        // 한 줄 토크는 질문이 없어도 자리를 두고 「아직 올라온 질문이 없어요」를 보인다(사용자 결정 2026-12-14)
        if (gadget.type === 'IROBIT_TALK') return false;
        // 광고 배너의 「광고가 없을 때」 — 자리 비워 두기·대신 보일 내용이면 감추지 않는다(숨기기면 지금처럼 「비었을 때」 꾸미기를 따른다, ad-gadget-fallback-contract)
        if (UtilAdFallback.modeOf(gadget) !== 'HIDE') return false;
        return !gadget.style.empty.keep;
    }

    /**
     * 광고가 없어 빈 자리로 남기는 광고 배너인가(「자리 비워 두기」) — 한 열(모바일)에서는 빈 칸이 뜻이 없어 격자가 감춘다
     * @param {Gadget} gadget - 가젯.
     * @returns {boolean} 빈 자리면 true.
     */
    static blankWhenEmpty(gadget: Gadget): boolean {
        return !gadget.locked && gadget.empty && UtilAdFallback.modeOf(gadget) === 'KEEP';
    }

    /**
     * 지금 폭에서 그리는가 — 아는 종류 · 이 폭에서 켜짐(`desktop`/`mobile`) · 비었는데 감추는 가젯이 아님
     * @param {Gadget} gadget - 가젯.
     * @param {boolean} wide - 데스크톱 폭(`lg` 이상)인가.
     * @param {GadgetViewer} [viewer] - 보는 사람(`hiddenForViewer`).
     * @returns {boolean} 그리면 true.
     */
    static isVisible(gadget: Gadget, wide: boolean, viewer?: GadgetViewer): boolean {
        if (!isKnownKind(gadget.type)) return false;
        if (UtilGadget.hiddenForViewer(gadget, viewer)) return false;
        if (!(wide ? gadget.desktop : gadget.mobile)) return false;
        if (!wide && DESKTOP_ONLY_KINDS.includes(gadget.type)) return false;
        return !UtilGadget.hiddenWhenEmpty(gadget);
    }

    /**
     * 바로가기 한 개의 주소 — `ALL` `/` · `POPULAR` `/popular` · `LATEST` `/latest` · `GROUPS` `/groups` · `GROUP_BUY` `/group-buys` · `BOARD` `/boards/{slug}` · `PATH` 그대로.
     * community 의 `HOTDEAL` 은 아이로빗에 핫딜이 없어 뺐다(모르는 종류 = 그리지 않는다).
     * @param {{ kind: string; value: string | null }} item - 항목.
     * @returns {string | null} 사이트 안 경로. 모르는 종류·틀린 값이면 null.
     */
    static linkOf(item: { kind: string; value: string | null }): string | null {
        switch (item.kind) {
            case 'ALL':
                return '/';
            case 'POPULAR':
                return '/popular';
            case 'LATEST':
                return '/latest';
            case 'GROUPS':
                return '/groups';
            case 'GROUP_BUY':
                return '/group-buys';
            case 'BOARD':
                return typeof item.value === 'string' && SLUG.test(item.value) ? `/boards/${item.value}` : null;
            case 'PATH':
                return safePath(item.value);
            default:
                return null;
        }
    }

    /**
     * 바로가기 목록 — 이름이 없거나 주소를 만들 수 없는 항목은 뺀다
     * @param {unknown} data - 가젯 `data`.
     * @returns {QuickLinkItem[]} 항목.
     */
    static quickLinkItems(data: unknown): QuickLinkItem[] {
        const out: QuickLinkItem[] = [];
        for (const raw of list(obj(data).items)) {
            const it = obj(raw);
            const label = typeof it.label === 'string' ? it.label.trim().slice(0, 12) : '';
            const item: QuickLinkItem = { label, kind: typeof it.kind === 'string' ? it.kind : '', value: typeof it.value === 'string' ? it.value : null };
            if (label !== '' && UtilGadget.linkOf(item) !== null) out.push(item);
        }
        return out;
    }

    /**
     * 바로가기 설정
     * @param {Record<string, unknown>} config - 가젯 `config`.
     * @returns {QuickLinksConfig} 모양(둥근 버튼·밑줄 탭).
     */
    static quickLinksConfig(config: Record<string, unknown>): QuickLinksConfig {
        return { shape: oneOf(obj(config).shape, ['PILL', 'TAB'] as const, 'PILL') };
    }

    /**
     * 안내 글 — 평문을 줄로 나눠 빈 줄은 뺀다(HTML 로 해석하지 않는다)
     * @param {unknown} data - 가젯 `data`.
     * @param {Record<string, unknown>} config - 가젯 `config`.
     * @returns {{ lines: string[]; format: NoticeTextData['format'] }} 줄과 모양.
     */
    static noticeText(data: unknown, config: Record<string, unknown>): { lines: string[]; format: NoticeTextData['format'] } {
        const d = obj(data);
        const raw = typeof d.text === 'string' ? d.text.slice(0, 300) : '';
        const format = oneOf(d.format ?? obj(config).format, ['PLAIN', 'BULLETS'] as const, 'PLAIN');
        return {
            lines: raw
                .split(/\r?\n/)
                .map((l) => l.trim())
                .filter((l) => l !== ''),
            format,
        };
    }

    /* ───────────── 글 목록 ───────────── */

    /**
     * 글 가젯의 글 줄 — 글 한 줄로 쓸 수 없는 값은 뺀다
     * @param {unknown} data - 가젯 `data`(`{ items }`).
     * @returns {PostFeedRow[]} 글 줄.
     */
    static postItems(data: unknown): PostFeedRow[] {
        return list(obj(data).items).filter(isFeedRow);
    }

    /**
     * 인기글 기간 탭의 기간별 글(`data.periods`) — 기간 키가 하나도 없으면 null(탭을 그리지 않는다).
     * @param {unknown} data - 가젯 `data`.
     * @returns {Partial<Record<PopularPeriod, PostFeedRow[]>> | null} 기간 → 글.
     */
    static postPeriods(data: unknown): Partial<Record<PopularPeriod, PostFeedRow[]>> | null {
        const periods = obj(obj(data).periods);
        const out: Partial<Record<PopularPeriod, PostFeedRow[]>> = {};
        for (const key of ['REALTIME', 'YESTERDAY', 'WEEK'] as const) {
            if (Array.isArray(periods[key])) out[key] = list(periods[key]).filter(isFeedRow);
        }
        return Object.keys(out).length ? out : null;
    }

    /**
     * 글 목록 「말머리만 보기」 이름 읽기 — 글자가 아니거나 비었거나 20자를 넘는 것은 빼고, 앞뒤 공백을 떼고, 같은 이름(대소문자 무시)은 처음 것 하나, 10개까지(서버 `GadgetConfigs.prefixNames`·admin-web `UtilGadgetConfig.prefixNames` 와 같은 규칙)
     * @param {unknown} value - 설정의 값.
     * @returns {string[]} 말머리 이름(비면 거르지 않는다).
     */
    static prefixNames(value: unknown): string[] {
        if (!Array.isArray(value)) return [];
        const out: string[] = [];
        for (const raw of value) {
            if (typeof raw !== 'string') continue;
            const name = raw.trim();
            if (!name || name.length > 20 || out.some((x) => x.toLowerCase() === name.toLowerCase())) continue;
            out.push(name);
            if (out.length >= 10) break;
        }
        return out;
    }

    /**
     * 글 목록 설정(기본값 채움)
     * @param {Record<string, unknown>} config - 가젯 `config`.
     * @returns {PostListConfig} 정규화한 설정.
     */
    static postList(config: Record<string, unknown>): PostListConfig {
        const c = obj(config);
        const rank = obj(c.rank);
        return {
            sort: oneOf(c.sort, ['LATEST', 'POPULAR', 'COMMENTS', 'VIEWS', 'LIKES'] as const, 'LATEST'),
            rowStyle: oneOf(c.rowStyle, ['HEADLINE', 'RANK', 'ARTICLE', 'COMPACT', 'LINE'] as const, 'HEADLINE'),
            thumbnail: oneOf(c.thumbnail, ['AUTO', 'NONE', 'RIGHT', 'LEFT'] as const, 'AUTO'),
            meta: Array.isArray(c.meta) ? META_KEYS.filter((k) => (c.meta as unknown[]).includes(k)) : [...DEFAULT_META],
            badge: readBadge(c.badge),
            lead: oneOf(c.lead, ['NONE', 'HERO', 'THUMB'] as const, 'NONE'),
            columns: c.columns === 2 || c.columns === '2' ? 2 : 1,
            rank: { show: typeof rank.show === 'boolean' ? rank.show : null, color: UtilColor.normalize(rank.color) },
            titleLines: c.titleLines === 1 || c.titleLines === 2 ? c.titleLines : 0,
            newBadgeHours: int(c.newBadgeHours, 0, 0, 72),
            hotBadgeLikes: int(c.hotBadgeLikes, 0, 0, 1000),
            dividers: bool(c.dividers, false), // 구분선은 켠 가젯만(기본 끔 — 2026-11-06 사용자)
            likes: oneOf(c.likes, ['TEXT', 'ICON', 'LEAD'] as const, 'TEXT'),
            rowSpacing: oneOf(c.rowSpacing, ['NORMAL', 'TIGHT'] as const, 'NORMAL'),
            thumbShape: oneOf(c.thumbShape, ['WIDE', 'SQUARE'] as const, 'WIDE'),
            prefixPlace: oneOf(c.prefixPlace, ['TITLE', 'META'] as const, 'TITLE'),
            prefixShape: oneOf(c.prefixShape, ['DEFAULT', 'OUTLINE'] as const, 'DEFAULT'),
            mobilePages: int(c.mobilePages, 1, 1, 3),
            mobilePageSize: int(c.mobilePageSize, 5, 3, 10),
            allBoards: !Array.isArray(c.boardIds) || c.boardIds.length === 0,
            excludeBoardIds: Array.isArray(c.excludeBoardIds) ? [...new Set(c.excludeBoardIds.filter((s): s is string => typeof s === 'string' && s.trim() !== ''))].slice(0, 20) : [],
            tagTabs: UtilPostTag.list(c.tagTabs, UtilPostTag.TAB_MAX),
            prefixNames: UtilGadget.prefixNames(c.prefixNames),
        };
    }

    /**
     * 태그 탭의 탭별 글(`data.tagged` — 태그 → 글 줄, post-tags-contract). 글 한 줄로 쓸 수 없는 값은 뺀다
     * @param {unknown} data - 가젯 `data`.
     * @returns {Record<string, PostFeedRow[]>} 태그 → 글(없으면 빈 객체).
     */
    static postTagged(data: unknown): Record<string, PostFeedRow[]> {
        const tagged = obj(obj(data).tagged);
        const out: Record<string, PostFeedRow[]> = {};
        for (const [tag, rows] of Object.entries(tagged)) if (Array.isArray(rows)) out[tag] = rows.filter(isFeedRow);
        return out;
    }

    /**
     * 태그 하나의 글 — 키는 대소문자를 가리지 않고 찾는다(설정의 모양과 서버 키가 달라도), 없으면 빈 목록
     * @param {Record<string, PostFeedRow[]>} tagged - `postTagged` 결과.
     * @param {string} tag - 태그.
     * @returns {PostFeedRow[]} 글.
     */
    static taggedRows(tagged: Record<string, PostFeedRow[]>, tag: string): PostFeedRow[] {
        if (tagged[tag]) return tagged[tag];
        const key = UtilPostTag.key(tag);
        const hit = Object.keys(tagged).find((k) => UtilPostTag.key(k) === key);
        return hit ? (tagged[hit] ?? []) : [];
    }

    /**
     * 태그 탭의 「더보기」 주소 — 대상이 한 게시판이면 그 게시판을 그 태그로 거른 목록(`/boards/{slug}?tag=`), 아니면 null(기존 「더보기」 그대로).
     * 한 게시판 판정: 가젯 「더보기」가 `/boards/{slug}` 이거나, 직접 고른 게시판(`boardScope: PICK`)이 하나.
     * @param {string | null | undefined} moreTo - 가젯 「더보기」 주소.
     * @param {Record<string, unknown>} config - 가젯 `config`.
     * @param {string} tag - 고른 태그.
     * @returns {string | null} 주소.
     */
    static tagMoreTo(moreTo: string | null | undefined, config: Record<string, unknown>, tag: string): string | null {
        const m = typeof moreTo === 'string' ? /^\/boards\/([A-Za-z0-9_-]{1,60})\/?(?:\?.*)?$/.exec(moreTo) : null;
        const ids = list(obj(config).boardIds).filter((s): s is string => typeof s === 'string' && SLUG.test(s));
        const slug = m?.[1] ?? (obj(config).boardScope === 'PICK' && ids.length === 1 ? ids[0] : null);
        return slug ? `/boards/${slug}?tag=${encodeURIComponent(tag)}` : null;
    }

    /**
     * 사진 자리 — `AUTO` 는 줄 모양에 따른다(헤드라인 오른쪽 · 기사 왼쪽 · 순위·촘촘 없음)
     * @param {PostListConfig} cfg - 설정.
     * @returns {Exclude<PostListThumbnail, 'AUTO'>} 자리.
     */
    static thumbPlacement(cfg: PostListConfig): Exclude<PostListThumbnail, 'AUTO'> {
        if (cfg.thumbnail !== 'AUTO') return cfg.thumbnail;
        return cfg.rowStyle === 'HEADLINE' ? 'RIGHT' : cfg.rowStyle === 'ARTICLE' ? 'LEFT' : 'NONE';
    }

    /**
     * 제목 줄 수 — 0 은 줄 모양에 따른다(촘촘은 1줄, 나머지 2줄)
     * @param {PostListConfig} cfg - 설정.
     * @returns {1 | 2} 줄 수.
     */
    static titleLineCount(cfg: PostListConfig): 1 | 2 {
        if (cfg.titleLines === 1 || cfg.titleLines === 2) return cfg.titleLines;
        return cfg.rowStyle === 'COMPACT' || cfg.rowStyle === 'LINE' ? 1 : 2;
    }

    /**
     * 추천 표시 자리 — 제목 앞 고정 칸(`LEAD`)은 한 줄 모양(`COMPACT`·`LINE`)만, 그 밖의 줄 모양은 아이콘(`ICON`)으로 친다(home-news-contract)
     * @param {PostListConfig} cfg - 설정.
     * @returns {PostListLikes} 그릴 추천 표시.
     */
    static likesShape(cfg: PostListConfig): PostListLikes {
        if (cfg.likes !== 'LEAD') return cfg.likes;
        return cfg.rowStyle === 'COMPACT' || cfg.rowStyle === 'LINE' ? 'LEAD' : 'ICON';
    }

    /**
     * 순위 번호를 그리는가 — `rank.show` 가 null 이면 줄 모양이 `RANK` 일 때, 또는 인기순 촘촘 목록(좁은 칸의 인기글 10개 — 2026-11-06)일 때
     * @param {PostListConfig} cfg - 설정.
     * @returns {boolean} 그리면 true.
     */
    static rankShown(cfg: PostListConfig): boolean {
        return cfg.rank.show ?? (cfg.rowStyle === 'RANK' || (cfg.rowStyle === 'COMPACT' && cfg.sort === 'POPULAR'));
    }

    /**
     * 추천이 기준 이상인 글인가(HOT)
     * @param {number} likeCount - 추천 수.
     * @param {number} threshold - 기준(0 끔).
     * @returns {boolean} HOT 이면 true.
     */
    static isHot(likeCount: number, threshold: number): boolean {
        return threshold > 0 && likeCount >= threshold;
    }

    /* ───────────── 게시판 카드 · 갤러리 · 하이라이트 · 소모임 · 공구 ───────────── */

    /**
     * 게시판 카드 설정
     * @param {Record<string, unknown>} config - 가젯 `config`.
     * @returns {BoardCardsConfig} 설정.
     */
    static boardCardsConfig(config: Record<string, unknown>): BoardCardsConfig {
        const c = obj(config);
        const columns = c.columns === 2 || c.columns === '2' ? 2 : c.columns === 3 || c.columns === '3' ? 3 : 'AUTO';
        return { columns, badge: readBadge(c.badge), cardHead: c.cardHead !== false, outline: c.outline === true, dividers: c.dividers === true, leadPlaceholder: c.leadPlaceholder !== false };
    }

    /**
     * 게시판 카드 — 게시판 slug·이름이 없는 카드는 뺀다(글이 없는 카드는 남는다)
     * @param {unknown} data - 가젯 `data`(`{ cards }`).
     * @returns {BoardCard[]} 카드.
     */
    static boardCards(data: unknown): BoardCard[] {
        const out: BoardCard[] = [];
        for (const raw of list(obj(data).cards)) {
            const c = obj(raw);
            const b = obj(c.board);
            if (typeof b.slug !== 'string' || !SLUG.test(b.slug) || typeof b.name !== 'string') continue;
            out.push({
                board: {
                    slug: b.slug,
                    name: b.name,
                    nameEn: typeof b.nameEn === 'string' ? b.nameEn : null,
                    color: typeof b.color === 'string' ? b.color : null,
                    investmentNotice: b.investmentNotice === true,
                },
                lead: isFeedRow(c.lead) ? c.lead : null,
                items: list(c.items).filter(isFeedRow),
            });
        }
        return out;
    }

    /**
     * 갤러리 칸 — 글 번호·제목이 없는 칸은 뺀다
     * @param {unknown} data - 가젯 `data`(`{ items }`).
     * @returns {GalleryItem[]} 칸.
     */
    static galleryItems(data: unknown): GalleryItem[] {
        const out: GalleryItem[] = [];
        for (const raw of list(obj(data).items)) {
            const g = obj(raw);
            const board = obj(g.board);
            if (typeof g.postId !== 'string' || g.postId === '' || typeof g.title !== 'string') continue;
            out.push({
                postId: g.postId,
                title: g.title,
                thumbnailUrl: typeof g.thumbnailUrl === 'string' && g.thumbnailUrl !== '' ? g.thumbnailUrl : null,
                kind: g.kind === 'GIF' || g.kind === 'VIDEO' ? g.kind : null,
                board: { slug: typeof board.slug === 'string' ? board.slug : '', name: typeof board.name === 'string' ? board.name : '', nameEn: typeof board.nameEn === 'string' ? board.nameEn : null },
                likeCount: typeof g.likeCount === 'number' ? g.likeCount : 0,
                createdAt: typeof g.createdAt === 'string' ? g.createdAt : '',
                prefix: typeof g.prefix === 'string' && g.prefix !== '' ? g.prefix : null,
            });
        }
        return out.slice(0, 12);
    }

    /**
     * 마우스 올림 효과를 켜는가 — 누르면 가는 항목(글 줄·카드·바로가기)에 옅은 바탕(또는 사진 카드는 제목 밑줄, `main.css` `gadget-hover`).
     * 설정 `hover`(관리자 ⚙ 「마우스 올림 효과」, 기본 켬 — 칸이 없는 옛 가젯도 켬, 사용자 2026-11-10). 종류는 서버 `GadgetConfigs.HOVER_KINDS` 와 같다(안내 글·광고 2종은 항목 효과가 없다).
     * @param {string} type - 가젯 종류.
     * @param {Record<string, unknown>} config - 가젯 `config`.
     * @returns {boolean} 켜면 true.
     */
    static hoverOn(type: string, config: Record<string, unknown>): boolean {
        return HOVER_KINDS.includes(type) && obj(config).hover !== false;
    }

    /**
     * 가젯 페이지 제목 카드에 넣는가 — 설정 `pageHead`(관리자 ⚙ 「노출」 「페이지 제목 카드에 넣기」, 기본 끔, 가젯 페이지만 — 사용자 2026-11-10).
     * 종류는 마우스 올림 효과와 같다(안내 글·광고 2종은 넣지 않는다 — 서버 `GadgetPatches` 가 가젯 페이지에서만 받는다).
     * @param {string} type - 가젯 종류.
     * @param {Record<string, unknown>} config - 가젯 `config`.
     * @returns {boolean} 넣으면 true.
     */
    static pageHeadOn(type: string, config: Record<string, unknown>): boolean {
        return HOVER_KINDS.includes(type) && obj(config).pageHead === true;
    }

    /**
     * 하이라이트 설정
     * @param {Record<string, unknown>} config - 가젯 `config`.
     * @returns {HighlightConfig} 설정.
     */
    static highlightConfig(config: Record<string, unknown>): HighlightConfig {
        const c = obj(config);
        return {
            lead: oneOf(c.lead, ['NONE', 'HERO'] as const, 'HERO'),
            thumbs: oneOf(c.thumbs, ['ALL', 'FIRST', 'NONE'] as const, 'ALL'),
            showAuthor: c.showAuthor !== false,
            narrow: oneOf(c.narrow, ['DEFAULT', 'LIST'] as const, 'DEFAULT'),
        };
    }

    /**
     * 하이라이트 칸 — 글이 아닌 칸은 건너뛴다(최대 6)
     * @param {unknown} data - 가젯 `data`(`{ picks }`).
     * @returns {HomeHighlight[]} 하이라이트.
     */
    static highlights(data: unknown): HomeHighlight[] {
        const out: HomeHighlight[] = [];
        for (const raw of list(obj(data).picks)) {
            const h = obj(raw);
            if (typeof h.id !== 'string' || !isFeedRow(h.post)) continue;
            out.push({
                id: h.id,
                post: h.post,
                title: typeof h.title === 'string' && h.title.trim() !== '' ? h.title : null,
                summary: typeof h.summary === 'string' && h.summary.trim() !== '' ? h.summary : null,
                imageUrl: typeof h.imageUrl === 'string' && h.imageUrl !== '' ? h.imageUrl : null,
            });
        }
        return out.slice(0, 6);
    }

    /**
     * 소모임 줄 — 이름·ID 가 없는 줄은 뺀다. 개수는 `config.count`(1~6, 기본 3)로 자른다
     * @param {unknown} data - 가젯 `data`(`{ items }`).
     * @param {Record<string, unknown>} config - 가젯 `config`.
     * @returns {GroupRow[]} 소모임 줄.
     */
    static groupRows(data: unknown, config: Record<string, unknown>): GroupRow[] {
        const count = int(obj(config).count, 3, 1, 6);
        return list(obj(data).items)
            .filter((v): v is GroupRow => {
                const g = obj(v);
                return typeof g.id === 'string' && typeof g.name === 'string' && typeof g.memberCount === 'number';
            })
            .slice(0, count);
    }

    /**
     * 공구 장(회원 공구 목록 줄) — ID·이름·공구가·마감 시각이 없는 장은 뺀다. 서버가 가젯 `count` 만큼 주지만 10장을 넘기지 않는다
     * @param {unknown} data - 가젯 `data`(`{ items, salesOpen }`).
     * @returns {GroupBuyListItem[]} 공구.
     */
    static groupBuyItems(data: unknown): GroupBuyListItem[] {
        return list(obj(data).items)
            .filter((v): v is GroupBuyListItem => {
                const g = obj(v);
                return typeof g.id === 'string' && typeof g.title === 'string' && typeof g.groupPrice === 'number' && typeof g.endAt === 'string';
            })
            .slice(0, 10);
    }

    /**
     * 핫딜 줄(`HOT_DEALS` — 게시판이 섞인 글 줄 + `deal`) — ID·제목·딜이 없는 줄은 뺀다. 서버가 가젯 `count` 만큼 주지만 10줄을 넘기지 않는다
     * @param {unknown} data - 가젯 `data`(`{ items, more }`).
     * @returns {PostFeedRow[]} 핫딜 줄.
     */
    static hotDealItems(data: unknown): PostFeedRow[] {
        return list(obj(data).items)
            .filter((v): v is PostFeedRow => {
                const r = obj(v);
                const d = obj(r.deal);
                return typeof r.id === 'string' && typeof r.title === 'string' && typeof d.dealPrice === 'number' && typeof d.view === 'string';
            })
            .slice(0, 10);
    }

    /**
     * 한 줄 토크 가젯 `data`(irobit-talk-contract 「구현 계약」)를 읽는다 — 모르는 주제·같은 주제 두 번째·글 ID·제목·게시판이 없는 칸은 버리고, 칩 차례(커뮤니티 · AI·로봇 · 주식)로 둔다.
     * 처음 칩(`initialTopic`)이 남은 주제에 없으면 첫 주제. 최근 아바타는 3개까지, 최근 답 본문은 80자까지.
     * @param {unknown} data - 가젯 `data`.
     * @returns {IrobitTalkData | null} 읽은 값. 남는 주제가 없으면 null(가젯을 감춘다).
     */
    static irobitTalk(data: unknown): IrobitTalkData | null {
        const d = obj(data);
        const byKey = new Map<IrobitTalkTopicKey, IrobitTalkTopic>();
        for (const raw of list(d.topics)) {
            const v = obj(raw);
            const key = IROBIT_TALK_TOPICS.find((k) => k === v.key);
            const post = obj(v.post);
            const board = obj(v.board);
            const postId = typeof post.id === 'number' && Number.isFinite(post.id) ? String(post.id) : post.id;
            if (!key || byKey.has(key) || typeof postId !== 'string' || postId === '' || typeof post.title !== 'string' || typeof board.slug !== 'string' || typeof board.name !== 'string') continue;
            const latest = obj(v.latestComment);
            byKey.set(key, {
                key,
                board: { slug: board.slug, name: board.name, nameEn: typeof board.nameEn === 'string' && board.nameEn.trim() !== '' ? board.nameEn : null },
                post: { id: postId, title: text(post.title, '', 200), createdAt: text(post.createdAt, '', 40), avatarGroups: talkAvatarGroups(post.avatarGroups) },
                commentCount: int(v.commentCount, 0, 0, 999_999),
                recentAvatars: list(v.recentAvatars)
                    .map((a): IrobitTalkAvatar | null => {
                        const o = obj(a);
                        return typeof o.nickname === 'string' ? { nickname: o.nickname.slice(0, 40), avatarUrl: typeof o.avatarUrl === 'string' && o.avatarUrl !== '' ? o.avatarUrl : null } : null;
                    })
                    .filter((a): a is IrobitTalkAvatar => a !== null)
                    .slice(0, 3),
                latestComment:
                    typeof latest.body === 'string' && latest.body.trim() !== ''
                        ? { nickname: text(latest.nickname, '', 40), body: latest.body.slice(0, 80), createdAt: text(latest.createdAt, '', 40) }
                        : null,
            });
        }
        const topics = IROBIT_TALK_TOPICS.map((k) => byKey.get(k)).filter((v): v is IrobitTalkTopic => v !== undefined);
        if (topics.length === 0) return null;
        const initial = topics.find((v) => v.key === d.initialTopic)?.key ?? topics[0]!.key;
        return { initialTopic: initial, topics };
    }

    /**
     * 핫딜 가젯의 「핫딜 더 보기」가 갈 곳(`data.more.to` — 사이트 안 경로 `/…` 만). 없으면 빈 글자
     * @param {unknown} data - 가젯 `data`(`{ items, more }`).
     * @returns {string} 경로.
     */
    static hotDealsMoreTo(data: unknown): string {
        const to = obj(obj(data).more).to;
        return typeof to === 'string' && to.startsWith('/') && !to.startsWith('//') ? to : '';
    }

    /**
     * 핫딜 가젯 설정(`hotdeal-contract.md` — 비우면 모든 핫딜 게시판 · 최신 · 5개) — 화면은 고르지 않지만(서버가 줄을 고른다) 「더보기」·문구 판단에 쓴다
     * @param {Record<string, unknown>} config - 가젯 `config`.
     * @returns {HotDealsConfig} 정규화한 설정.
     */
    static hotDealsConfig(config: Record<string, unknown>): HotDealsConfig {
        const boards = list(config.boards).filter((v): v is string => typeof v === 'string' && SLUG.test(v));
        const sort = config.sort === 'POPULAR' || config.sort === 'ENDING_SOON' ? config.sort : 'LATEST';
        const count = typeof config.count === 'number' && Number.isInteger(config.count) ? Math.min(10, Math.max(1, config.count)) : 5;
        return { boards, sort, count, thumbnails: config.thumbnails !== false, newBadge: config.newBadge !== false, adTop: config.adTop === true, dates: config.dates !== false };
    }

    /**
     * 공구 가젯 보이는 모양(`config.shape`) — `SPREAD` 가 아니면(칸이 없는 옛 가젯 포함) 한 장씩 넘기기
     * @param {Record<string, unknown>} config - 가젯 `config`.
     * @returns {GroupBuyShape} 모양.
     */
    static groupBuyShape(config: Record<string, unknown>): GroupBuyShape {
        return config.shape === 'SPREAD' ? 'SPREAD' : 'CAROUSEL';
    }

    /**
     * 판매 스위치 — 칸이 없으면(옛 응답) 켜짐으로 본다
     * @param {unknown} data - 가젯 `data`.
     * @returns {boolean} 주문을 받으면 true.
     */
    static groupBuySalesOpen(data: unknown): boolean {
        return obj(data).salesOpen !== false;
    }

    /**
     * 할인율(%) — 정상가가 없거나 공구가보다 싸지 않으면 null
     * @param {GroupBuyListItem} item - 공구.
     * @returns {number | null} 반올림한 할인율.
     */
    static discountPercent(item: GroupBuyListItem): number | null {
        if (item.normalPrice === null || item.normalPrice <= item.groupPrice) return null;
        return Math.round((1 - item.groupPrice / item.normalPrice) * 100);
    }

    /**
     * 진행 막대(0~100) — 성사형은 확정 / 성사 최소(`UtilGroupBuy.progress`, 목록 화면과 같다), 선착순은 확정 / 최대
     * @param {GroupBuyListItem} item - 공구.
     * @returns {number | null} 비율. 최대 수량이 없으면 null.
     */
    static soldPercent(item: GroupBuyListItem): number | null {
        if (item.minQty > 0) return UtilGroupBuy.progress(item.currentQty, item.minQty);
        if (item.maxQty <= 0) return null;
        return Math.min(100, Math.max(0, Math.round((item.currentQty / item.maxQty) * 100)));
    }

    /**
     * 마감까지 남은 날 — 24시간이 안 남았으면 0(오늘 마감), 지났으면 음수
     * @param {string} endsAt - 마감 시각(ISO).
     * @param {number} now - 지금(밀리초).
     * @returns {number | null} 남은 날(내림). 시각이 틀리면 null.
     */
    static daysLeft(endsAt: string, now: number): number | null {
        const at = Date.parse(endsAt);
        if (!Number.isFinite(at)) return null;
        return Math.floor((at - now) / 86_400_000);
    }

    /* ───────────── 투자 고지 ───────────── */

    /**
     * 홈에 산업·주식(투자 고지) 게시판 글이 보이는가 — 글 줄의 게시판을 `isNotice` 로 판정하고, 게시판 카드는 카드의 `investmentNotice` 도 본다.
     * @param {GadgetsResponse} res - 응답.
     * @param {(slug: string) => boolean} isNotice - 게시판 slug 가 투자 고지 게시판인가(게시판 목록 `investmentNotice` — slug 로 짐작하지 않는다).
     * @returns {boolean} 하나라도 있으면 true.
     */
    static hasInvestmentBoard(res: GadgetsResponse, isNotice: (slug: string) => boolean): boolean {
        for (const g of res.gadgets) {
            if (g.locked) continue;
            if (g.type === 'POST_LIST' && UtilGadget.postItems(g.data).some((r) => isNotice(r.board.slug))) return true;
            if (g.type === 'HIGHLIGHT' && UtilGadget.highlights(g.data).some((h) => isNotice(h.post.board.slug))) return true;
            if (g.type === 'GALLERY' && UtilGadget.galleryItems(g.data).some((i) => isNotice(i.board.slug))) return true;
            if (g.type === 'BOARD_CARDS' && UtilGadget.boardCards(g.data).some((c) => c.board.investmentNotice || isNotice(c.board.slug))) return true;
        }
        return false;
    }

    /* ───────────── 꾸미기 → CSS ───────────── */

    /**
     * 꾸미기를 CSS 변수로 — 색은 라이트·다크 두 값을 `light-dark()` 로 한 번에(자유 색은 두 바탕에서 읽히게 보정, `UtilColor`).
     * `--gx-c` 제목·막대·밑줄·채움 색 / `--gx-on` 채움 위 글자색 / `--gx-card-c` 카드 테두리·바탕 색. 색이 없으면(자동) 걸지 않아 CSS 기본(주 색상)이 쓰인다.
     * @param {GadgetStyle} style - 꾸미기.
     * @returns {Record<string, string>} 인라인 스타일 변수.
     */
    static frameVars(style: GadgetStyle): Record<string, string> {
        const vars: Record<string, string> = {};
        const title = UtilColor.cssPair(style.titleColor);
        const on = UtilColor.cssOnPair(style.titleColor);
        const card = UtilColor.cssPair(style.cardColor ?? style.titleColor);
        const icon = UtilColor.cssPair(style.iconColor);
        if (title) vars['--gx-c'] = title;
        if (on) vars['--gx-on'] = on;
        if (card) vars['--gx-card-c'] = card;
        // 제목 아이콘 색(고른 때만 — 없으면 글자색 그대로)
        if (icon) vars['--gx-ic'] = icon;
        return vars;
    }

    /**
     * 그릴 제목 아이콘(gadget-page-contract 「가젯 제목 아이콘」 2026-11-10) — 숨김이거나 고른 출처의 값이 없으면 null.
     * 칸이 없는 가젯(옛 가젯·시드)은 테마 기본: 모든 테마 보이기(아이로빗도 — 사용자 2026-11-10 「아이로빗 기본 보이기」), 바탕은 아이로빗 옅은 네모·그 밖 없음.
     * @param {GadgetStyle} style - 꾸미기.
     * @param {string} theme - 지금 사이트 테마 id.
     * @returns {GadgetTitleIcon | null} 그릴 아이콘.
     */
    static titleIcon(style: GadgetStyle, theme: string): GadgetTitleIcon | null {
        const irobit = theme === 'irobit';
        if (!(style.iconShow ?? true)) return null;
        const bg = style.iconBg ?? (irobit ? 'SOFT' : 'NONE');
        if (style.iconSource === 'TABLER') return style.iconTabler ? { kind: 'tabler', name: style.iconTabler.name, paths: style.iconTabler.paths, url: null, bg } : null;
        if (style.iconSource === 'UPLOAD') return style.iconUpload ? { kind: style.iconUpload.svg ? 'svg' : 'image', name: null, paths: [], url: style.iconUpload.url, bg } : null;
        return style.icon ? { kind: 'prime', name: style.icon, paths: [], url: null, bg } : null;
    }

    /**
     * 색 하나만 CSS 변수로(배지·순위 번호)
     * @param {string} name - 변수 이름.
     * @param {unknown} color - 색 값.
     * @returns {Record<string, string>} 변수 한 개 또는 빈 객체.
     */
    static colorVar(name: string, color: unknown): Record<string, string> {
        const css = UtilColor.cssPair(color);
        return css ? { [name]: css } : {};
    }

    /**
     * 제목 글자 크기 — 기본형(`classic`) M 은 구역 이름 크기(`text-sm`), 카드형(`card`) M 은 카드 머리 크기(`text-base`)
     * @param {'S' | 'M' | 'L'} size - 제목 크기.
     * @param {'classic' | 'card'} look - 가젯 모양.
     * @returns {string} Tailwind 클래스.
     */
    static titleSizeClass(size: 'S' | 'M' | 'L', look: 'classic' | 'card'): string {
        if (look === 'classic') return size === 'S' ? 'text-xs' : size === 'L' ? 'text-base' : 'text-sm';
        return size === 'S' ? 'text-sm' : size === 'L' ? 'text-lg' : 'text-base';
    }

    /**
     * 모바일에서 접을 수 있는 가젯인가
     * @param {GadgetStyle} style - 꾸미기.
     * @returns {boolean} 접을 수 있으면 true.
     */
    static foldable(style: GadgetStyle): boolean {
        return style.mobileFold !== 'NONE' && style.headerStyle !== 'HIDDEN';
    }
}
