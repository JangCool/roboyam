import type { PostFeedRow } from '~/composables/board/api/usePostApi.types';
import type { GalleryItem, HomeHighlight } from '~/composables/gadget/api/useGadgetApi.types';
import type { NewsCardItem } from '~/components/gadget/GadgetPostNewsCard.types';

/**
 * 가젯 유형 카드형(시안 B안 2026-12-10 · 사용자 「가젯도 유형이 있어야지」) — 가젯 설정 `cardStyle`(`BASIC` 기본형 · `EACH`·`ONE` 카드형). 카드형이면 한 열(모바일)에서 가젯 틀을 카드 없이 두고 글을 카드로 그린다.
 * 유형은 모든 가젯·테마의 설정이지만 카드 모양은 지금 모바일에만 있다 — 격자(PC)는 기본형 모양 그대로(사용자 2026-12-10 「현재 카드 화면은 모바일만」).
 *  - `EACH`(또는 true) — 글마다 카드(`GadgetPostNewsCard`). 글 목록이 첫 글을 크게 보이는 설정이면 첫 글만 카드, 나머지는 카드 상자 안 원래 목록.
 *  - `ONE` — 가젯 하나를 카드 한 장으로. 글 목록 밖(핫딜 등)은 가젯 틀(`GadgetFrame` `boxed`)이 본문 전체를 카드 한 장에 담는다(목록은 그대로). 글 목록은 첫 글을 크게 보이는 설정이면 [첫 글 카드 내용 + 원래 목록], 아니면 원래 목록을 카드 한 장 안에(뉴스·공지, 사용자 2026-12-10).
 * 글 목록(`POST_LIST`)·하이라이트(아추! — 첫 글은 대표 글 카드)·갤러리(영상·짤)·포인트 게임(입구마다 카드)·인기 소모임(소모임마다 카드)이 쓴다(글 목록 밖은 늘 `EACH`).
 * 가젯마다 받는 칸이 달라 카드 한 장 값(`NewsCardItem`)으로 바꾸는 일도 여기서 한다. 상태도 요청도 없다.
 */
export default class UtilGadgetNewsCard {
    /**
     * 모바일 뉴스형 카드 모양 — 가젯 `config.cardStyle`: `EACH`(true 도) · `ONE` · 그 밖은 끔(null)
     * @param {Record<string, unknown>} config - 가젯 `config`.
     * @returns {'EACH' | 'ONE' | null} 모양.
     */
    static mode(config: Record<string, unknown> | null | undefined): 'EACH' | 'ONE' | null {
        const v = config?.cardStyle;
        if (v === true || v === 'EACH') return 'EACH';
        return v === 'ONE' ? 'ONE' : null;
    }

    /**
     * 모바일 뉴스형 카드를 켰는가(모양과 관계없이)
     * @param {Record<string, unknown>} config - 가젯 `config`.
     * @returns {boolean} 켰는가.
     */
    static on(config: Record<string, unknown> | null | undefined): boolean {
        return UtilGadgetNewsCard.mode(config) !== null;
    }

    /**
     * 카드형을 늘 카드 한 장으로 — 글마다 나눌 카드가 없는 한 줄 목록 가젯(AI·로봇 연구소 「마감 다가오는 일정」·「AI 답 검증소」)은 `EACH` 도 `ONE` 과 같게 그린다(가젯 틀 `GadgetFrame` 의 `boxed` 가 `ONE` 만 본다)
     * @param {Record<string, unknown>} config - 가젯 `config`.
     * @returns {Record<string, unknown>} 카드형이면 `cardStyle: 'ONE'` 으로 바꾼 사본, 아니면 그대로.
     */
    static oneBox(config: Record<string, unknown>): Record<string, unknown> {
        return UtilGadgetNewsCard.mode(config) === 'EACH' ? { ...config, cardStyle: 'ONE' } : config;
    }

    /**
     * 글 목록 줄 → 카드 값
     * @param {PostFeedRow} row - 글 목록 줄.
     * @returns {NewsCardItem} 카드 값.
     */
    static fromPost(row: PostFeedRow): NewsCardItem {
        return {
            id: row.id,
            title: row.title,
            board: { slug: row.board.slug, name: row.board.name, nameEn: row.board.nameEn, color: row.board.color, emoji: row.board.emoji ?? null },
            prefix: row.prefix,
            createdAt: row.createdAt,
            thumbnailUrl: row.thumbnailUrl,
            excerpt: row.excerpt ?? null,
            likeCount: row.likeCount,
            commentCount: row.commentCount,
            authorId: row.author.memberId,
            blocked: row.blocked ?? null,
            ai: row.author.ai ?? null,
            kind: null,
        };
    }

    /**
     * 하이라이트 칸 → 카드 값 — 운영자가 적은 노출 제목·요약·대표 이미지가 먼저
     * @param {HomeHighlight} h - 하이라이트 칸.
     * @returns {NewsCardItem} 카드 값.
     */
    static fromHighlight(h: HomeHighlight): NewsCardItem {
        const base = UtilGadgetNewsCard.fromPost(h.post);
        return { ...base, title: h.title ?? base.title, excerpt: h.summary ?? base.excerpt, thumbnailUrl: h.imageUrl ?? base.thumbnailUrl };
    }

    /**
     * 갤러리 칸 → 카드 값 — 갤러리 칸에는 말머리·댓글 수·작성자·본문이 없다(댓글 단추 없음)
     * @param {GalleryItem} item - 갤러리 칸.
     * @returns {NewsCardItem} 카드 값.
     */
    static fromGallery(item: GalleryItem): NewsCardItem {
        return {
            id: item.postId,
            title: item.title,
            board: { slug: item.board.slug, name: item.board.name, nameEn: item.board.nameEn, color: null, emoji: null },
            prefix: null,
            createdAt: item.createdAt,
            thumbnailUrl: item.thumbnailUrl,
            excerpt: null,
            likeCount: item.likeCount,
            commentCount: null,
            authorId: null,
            blocked: null,
            ai: null,
            kind: item.kind,
        };
    }
}
