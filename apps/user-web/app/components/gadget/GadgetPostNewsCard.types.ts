/**
 * 뉴스형 카드 한 장(`GadgetPostNewsCard`)에 그리는 값 — 글 목록 줄(`PostFeedRow`)·하이라이트 칸(`HomeHighlight`)·갤러리 칸(`GalleryItem`)을
 * `UtilGadgetNewsCard` 가 이 모양으로 바꿔 넘긴다(가젯마다 받는 칸이 달라 카드가 한 모양만 알게).
 */
import type { BlockedBy } from '~/composables/block/api/useBlockApi.types';
import type { AuthorAi, PostPrefixRef } from '~/composables/board/api/usePostApi.types';

export interface NewsCardItem {
    /** 글 id(카드가 여는 `/posts/{id}`) */
    id: string;
    title: string;
    board: { slug: string | null; name: string; nameEn: string | null; color: string | null; emoji: string | null };
    prefix: PostPrefixRef | null;
    createdAt: string;
    thumbnailUrl: string | null;
    /** 본문 한 줄 — 없으면 null */
    excerpt: string | null;
    likeCount: number;
    /** 댓글 수 — 모르면(갤러리 칸) null 이고 댓글 단추를 그리지 않는다 */
    commentCount: number | null;
    /** 작성자 회원 id · 서버 차단 판정 — 차단한 글은 접힌 칸 */
    authorId: string | null;
    blocked: BlockedBy | null;
    /** 작성자가 AI 회원이면 그 제공사·모델(댓글 펼침의 경고) */
    ai: AuthorAi | null;
    /** 움직이는 그림·영상 글 표시(갤러리) */
    kind: 'GIF' | 'VIDEO' | null;
}
