import type { PostAuthor, PostFeedRow } from '~/composables/board/api/usePostApi.types';
import type { GalleryItem, HomeHighlight } from '~/composables/gadget/api/useGadgetApi.types';
import type { GroupRow } from '~/composables/group/api/useGroupApi.types';
import type { GroupBuyListItem } from '~/composables/groupbuy/api/useGroupBuyApi.types';

/**
 * 가젯 「자리 줄」(ghost) 계산 — 격자 모양(`full`·`half`)에서 개수 설정이 있는 목록 가젯은 줄이 모자라도 **설정 개수만큼 다 찼을 때의 높이**를 지킨다
 * (사용자 2026-12-02 「데이터(행)이 없어도 데이터가 다 꽉 찬 상태일 때의 높이가 유지되어야 한다」). 상태도 요청도 없다.
 *  - 모자란 줄은 보이지 않는 자리 줄로 그린다 — 실제 줄이 있으면 마지막 실제 줄을 본뜨고(같은 마크업이라 줄 높이가 같다), 없으면 같은 줄 부품에 넣을 가짜 줄(`sample*`).
 *  - 자리 줄 요소에는 `attrs(true)` — `invisible`·`aria-hidden`·`inert`(포커스·화면 읽기 없음) + `data-gadget-ghost`(카드 여백 맞추기 `useGadgetInk` 가 보이는 줄처럼 센다).
 *  - 사진은 받지 않는다 — 본뜬 줄은 작성자 아바타·소모임 그림 주소를 비우고, 사진 칸은 `GadgetGhost` 로 감싸 `GadgetThumb` 이 같은 크기 빈 상자만 그린다.
 *  - 가짜 줄의 글자는 보이지 않는 자리 채움이라 i18n 키가 아니다(화면 읽기에서도 빠진다).
 * 켜는 조건(격자 안 + 한 열 아님)은 `useGadgetFillRows`, 비었을 때 빈 문구를 자리 줄 위에 겹치는 것은 `GadgetFrame` 의 `ghost`.
 */

/** 자리 줄 표시 — 원본 객체 그대로 가려낸다(줄 객체가 같은 것인지로) */
export interface GadgetGhostFill<T> {
    /** 실제 줄 + 자리 줄(앞이 실제) */
    rows: T[];
    /** 자리 줄 */
    ghosts: ReadonlySet<T>;
}

/** 자리 줄 요소에 붙일 속성 */
export interface GadgetGhostAttrs {
    class?: string;
    'aria-hidden'?: 'true';
    inert?: boolean;
    'data-gadget-ghost'?: '';
}

const NO_ATTRS: Readonly<GadgetGhostAttrs> = Object.freeze({});
const GHOST_ATTRS: Readonly<GadgetGhostAttrs> = Object.freeze({ class: 'invisible', 'aria-hidden': 'true', inert: true, 'data-gadget-ghost': '' });

/** 가짜 줄 글자 — 보이지 않는다. 제목은 두 줄 말줄임 칸에서 두 줄이 차는 길이(꽉 찬 모양) */
const SAMPLE_TITLE = '자리 표시 글 제목 자리 표시 글 제목 자리 표시 글 제목 자리 표시 글 제목';
const SAMPLE_TEXT = '자리 표시 요약 자리 표시 요약 자리 표시 요약 자리 표시 요약 자리 표시 요약 자리 표시 요약';
const SAMPLE_NAME = '자리 표시';
const GHOST_ID = '__ghost';

function obj(value: unknown): Record<string, unknown> {
    return value !== null && typeof value === 'object' && !Array.isArray(value) ? (value as Record<string, unknown>) : {};
}

/** 본뜬 줄의 작성자 — 아바타·장식 그림은 받지 않고, 차단 접힘(회원 ID)이 걸리지 않게 */
function ghostAuthor(author: PostAuthor): PostAuthor {
    return { ...author, memberId: author.memberId === null ? null : GHOST_ID, avatarUrl: null, avatarStillUrl: null, decoration: null };
}

export default class UtilGadgetGhost {
    /** 같은 상자 규칙으로 직접 그리는 자리 줄의 글자(보이지 않는다 — 줄 상자 높이와 여백 맞추기의 잉크만 낸다) */
    static readonly TEXT = SAMPLE_TITLE;
    static readonly SHORT = SAMPLE_NAME;

    /**
     * 설정 개수 — 서버 `GadgetConfigs.count` 와 같은 범위로 자른다(없거나 정수가 아니면 기본).
     * @param {Record<string, unknown>} config - 가젯 `config`.
     * @param {string} field - 칸 이름(`count`·`perBoard`).
     * @param {{ initial: number; min: number; max: number }} limit - 기본·최소·최대.
     * @returns {number} 개수.
     */
    static count(config: Record<string, unknown>, field: string, limit: { initial: number; min: number; max: number }): number {
        const v = obj(config)[field];
        const n = typeof v === 'number' ? v : typeof v === 'string' && v.trim() !== '' ? Number(v) : Number.NaN;
        if (!Number.isInteger(n)) return limit.initial;
        return Math.min(limit.max, Math.max(limit.min, n));
    }

    /**
     * 모자란 줄 수.
     * @param {number} have - 실제 줄 수.
     * @param {number} want - 꽉 찬 줄 수.
     * @returns {number} 0 이상.
     */
    static missing(have: number, want: number): number {
        return Math.max(0, Math.floor(want) - have);
    }

    /**
     * 실제 줄 뒤에 자리 줄을 붙인다 — 끄면(`on` false) 실제 줄 그대로.
     * @param {readonly T[]} items - 실제 줄.
     * @param {number} want - 꽉 찬 줄 수.
     * @param {boolean} on - 자리 줄을 쓰는가(격자 모양 — `useGadgetFillRows`).
     * @param {(last: T | undefined, index: number) => T} make - 자리 줄 하나 — 마지막 실제 줄(없으면 undefined)을 본떠 만든다. `index` 는 자리 줄 차례(키에 쓴다).
     * @returns {GadgetGhostFill<T>} 줄과 자리 줄.
     */
    static fill<T>(items: readonly T[], want: number, on: boolean, make: (last: T | undefined, index: number) => T): GadgetGhostFill<T> {
        const n = on ? UtilGadgetGhost.missing(items.length, want) : 0;
        if (n === 0) return { rows: [...items], ghosts: new Set() };
        const last = items[items.length - 1];
        const extra = Array.from({ length: n }, (_, i) => make(last, i));
        return { rows: [...items, ...extra], ghosts: new Set(extra) };
    }

    /**
     * 자리 줄 요소의 속성 — `v-bind` 로 단다(보통 줄이면 빈 객체).
     * @param {boolean} ghost - 자리 줄인가.
     * @returns {Readonly<GadgetGhostAttrs>} 속성.
     */
    static attrs(ghost: boolean): Readonly<GadgetGhostAttrs> {
        return ghost ? GHOST_ATTRS : NO_ATTRS;
    }

    /* ── 글 줄(글 목록·핫딜·게시판 카드) ── */

    /**
     * 글 줄 자리 줄 — 마지막 실제 줄을 본뜬다(그림 주소는 `GadgetThumb` 이 받지 않는다 · 아바타는 비운다 · 차단 접힘 없음). 없으면 가짜 줄.
     * @param {PostFeedRow | undefined} last - 마지막 실제 줄.
     * @param {number} index - 자리 줄 차례.
     * @returns {PostFeedRow} 자리 줄.
     */
    static post(last: PostFeedRow | undefined, index: number): PostFeedRow {
        if (!last) return UtilGadgetGhost.samplePost(index);
        const deal = last.deal ? { ...last.deal, image: null } : last.deal;
        return { ...last, id: `${GHOST_ID}-${index}`, author: ghostAuthor(last.author), blocked: null, deal };
    }

    /**
     * 핫딜 줄 자리 줄 — 핫딜 줄 사진(`HotdealThumb`)은 주소가 없어도 같은 크기 빈 칸을 그려 딜 그림·글 썸네일 주소를 모두 비운다.
     * @param {PostFeedRow | undefined} last - 마지막 실제 줄.
     * @param {number} index - 자리 줄 차례.
     * @returns {PostFeedRow} 자리 줄.
     */
    static hotDeal(last: PostFeedRow | undefined, index: number): PostFeedRow {
        return { ...UtilGadgetGhost.post(last, index), thumbnailUrl: null };
    }

    /**
     * 가짜 글 줄 — 같은 줄 부품에 넣어 꽉 찬 줄 높이를 낸다(제목 두 줄 · 본문 앞부분 · 댓글·추천 수 있음, 그림 없음).
     * @param {number} index - 자리 줄 차례.
     * @returns {PostFeedRow} 가짜 줄.
     */
    static samplePost(index: number): PostFeedRow {
        return {
            id: `${GHOST_ID}-${index}`,
            prefix: null,
            title: SAMPLE_TITLE,
            commentCount: 1,
            hasImage: false,
            thumbnailUrl: null,
            author: { kind: 'MEMBER', memberId: GHOST_ID, name: SAMPLE_NAME, grade: null, gradeLabel: null, role: null, ipMasked: null, avatarUrl: null },
            createdAt: new Date(0).toISOString(),
            viewCount: 0,
            likeCount: 1,
            pinned: false,
            adult: false,
            hiddenReason: null,
            board: { slug: GHOST_ID, name: SAMPLE_NAME, nameEn: null, color: null, emoji: null },
            excerpt: SAMPLE_TEXT,
        };
    }

    /* ── 하이라이트 ── */

    /**
     * 하이라이트 자리 칸 — 마지막 실제 칸을 본뜬다(운영자 대표 이미지는 `GadgetThumb` 이 받지 않는다). 없으면 가짜 칸(요약 있음).
     * @param {HomeHighlight | undefined} last - 마지막 실제 칸.
     * @param {number} index - 자리 줄 차례.
     * @returns {HomeHighlight} 자리 칸.
     */
    static highlight(last: HomeHighlight | undefined, index: number): HomeHighlight {
        if (!last) return { id: `${GHOST_ID}-${index}`, post: UtilGadgetGhost.samplePost(index), title: null, summary: SAMPLE_TEXT, imageUrl: null };
        return { ...last, id: `${GHOST_ID}-${index}`, post: UtilGadgetGhost.post(last.post, index) };
    }

    /* ── 갤러리 ── */

    /**
     * 갤러리 자리 칸 — 마지막 실제 칸을 본뜬다. 없으면 가짜 칸.
     * @param {GalleryItem | undefined} last - 마지막 실제 칸.
     * @param {number} index - 자리 줄 차례.
     * @returns {GalleryItem} 자리 칸.
     */
    static gallery(last: GalleryItem | undefined, index: number): GalleryItem {
        const id = `${GHOST_ID}-${index}`;
        if (last) return { ...last, postId: id };
        return { postId: id, title: SAMPLE_TITLE, thumbnailUrl: null, kind: null, board: { slug: GHOST_ID, name: SAMPLE_NAME, nameEn: null }, likeCount: 1, createdAt: new Date(0).toISOString() };
    }

    /* ── 소모임 ── */

    /**
     * 소모임 자리 줄 — 마지막 실제 줄을 본뜬다(대표 그림은 비워 첫 글자 상자 — 같은 크기). 없으면 가짜 줄(한 줄 소개 있음).
     * @param {GroupRow | undefined} last - 마지막 실제 줄.
     * @param {number} index - 자리 줄 차례.
     * @returns {GroupRow} 자리 줄.
     */
    static group(last: GroupRow | undefined, index: number): GroupRow {
        const id = `${GHOST_ID}-${index}`;
        if (last) return { ...last, id, imageUrl: null };
        return {
            id,
            name: SAMPLE_NAME,
            imageUrl: null,
            summary: SAMPLE_TEXT,
            category: null,
            board: { slug: GHOST_ID, name: SAMPLE_NAME },
            joinType: 'OPEN',
            capacity: 10,
            memberCount: 1,
            recruiting: true,
            recruitState: 'OPEN',
            offline: false,
            stockNotice: false,
            visibility: null,
            myState: null,
        };
    }

    /* ── 공동구매 ── */

    /**
     * 가짜 공구 한 장 — 공구가 없을 때 넘기기 카드 자리(사진 · 이름 두 줄 · 할인율·가격 · 리뷰 · 남은 시간 · 진행 막대 · 수량, 그림 없음).
     * @param {number} now - 지금 시각(ms — 남은 시간 표시가 마감 전 모양이게).
     * @returns {GroupBuyListItem} 가짜 장.
     */
    static sampleGroupBuy(now: number): GroupBuyListItem {
        return {
            id: GHOST_ID,
            title: SAMPLE_TITLE,
            thumbnailUrl: null,
            status: 'RECRUITING',
            phase: 'ONGOING',
            closeReason: null,
            fulfillment: 'AFTER_CLOSE',
            groupPrice: 10000,
            priceFrom: false,
            normalPrice: 20000,
            minQty: 10,
            maxQty: 100,
            currentQty: 1,
            remainingQty: 99,
            stockState: 'AVAILABLE',
            startAt: new Date(now).toISOString(),
            endAt: new Date(now + 7 * 86_400_000).toISOString(),
            extendedUntil: null,
            closingSoon: false,
            roundNo: 1,
            categoryId: GHOST_ID,
            reviews: { count: 1, average: 5 },
        };
    }
}
