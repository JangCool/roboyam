import type { BoardDetail, BoardRecommendResponse, BoardTagSuggestion, BoardView } from '~/composables/board/api/useBoardApi.types';
import type { DealPostListQuery, PostListQuery, PostListResponse } from '~/composables/board/api/usePostApi.types';
import UtilHotdeal from '~/utils/util-hotdeal';

/**
 * 게시판 API — 서버 주소 문자열(`/api/boards/…`)이 있는 **유일한 곳**이다 (frontend-guide 2장). 상태는 없다.
 * 글 하나·쓰기는 `usePostApi`, 댓글은 `useCommentApi`. 게시판 아래 글 목록(`/api/boards/{slug}/posts`)은 주소의 주인이 게시판이라 여기 둔다.
 * 규약: `docs/features/board-public-contract.md`.
 *
 *  - `GET /api/boards` 메뉴·허브용 켜진 게시판 전체(로그인 없이)
 *  - `GET /api/boards/writable` 지금 사용자가 글을 쓸 수 있는 게시판(글쓰기 화면의 게시판 고르기 — 판정은 서버)
 *  - `GET /api/boards/{slug}` 게시판 + 유효 정책 + 지금 보는 사람의 판정(viewer). 꺼진 게시판 `403 BOARD_INACTIVE`, 없는 게시판 `404 BOARD_NOT_FOUND`.
 *      핫딜 게시판이면 `kind DEAL` + `dealAffiliateMode` + `dealRules`(공개 설정 칸)
 *  - `GET /api/boards/{slug}/posts?prefix&sort&q&page` 글 목록(고정 공지 포함). `page` 대신 `around={postId}` 면 그 글이 든 쪽(응답 `page` — post-detail-board-list-contract, 글 상세 아래 목록)
 *  - `GET /api/boards/{slug}/tags` 글쓰기 태그 추천 — 이 게시판에서 쓰인 태그 `[{ name, count }]`(많이 쓴 순, 「태그 쓰기」가 꺼졌으면 빈 목록 — post-tags-contract)
 *  - 핫딜 게시판(`kind DEAL`)은 같은 주소에 `?sort=latest|popular|ending&hideEnded=&store=`(응답에 쇼핑몰 칩 `stores`, 줄에 `deal`) — `dealPosts`(`hotdeal-contract.md` 「API 후보」).
 *      `hideEnded` 가 빠지면 서버는 켬으로 본다(화면은 늘 보낸다). 핫딜 게시판이 아니면 `stores` 없음·새 `sort` 값은 무시
 *  - `GET /api/boards/{slug}/recommended` 목록 위 추천 글 카드(최대 3 — 고른 글 → 추천 많은 글 자동 채움, board-recommend-contract). 볼 수 없는 게시판은 게시판 규칙대로 404·403
 * 공개 표시 기본값(날짜 표시 방식·새 글 기준)은 따로 묻지 않는다 — `GET /api/site/info` 의 `boardDisplay`(`useBoardDisplay`).
 *
 * 서버 연결됨(2026-10-22). 핫딜 칸은 서버 1단계에 연결(2026-11-01).
 * 게시판 제재(board-sanction-contract)의 `viewer.staffTools`·`viewer.writeRestriction` 도 서버가 준다(2026-11-04 연결).
 *
 * 운영 게시판(버그 신고·기능 요청)의 비밀글·처리 상태 — 게시판 `secretMode`·`statusEnabled`(목록·하나 모두), 글 줄 `secret`·`processStatus`, 목록 쿼리 `status`.
 * 서버 연결됨(2026-11-08, shared V166). 상태 거르기 중에는 고정 공지를 위에 따로 두지 않는다(서버).
 */
const PATH = {
    boards: '/api/boards',
    writable: '/api/boards/writable',
    board: (slug: string) => `/api/boards/${encodeURIComponent(slug)}`,
    posts: (slug: string) => `/api/boards/${encodeURIComponent(slug)}/posts`,
    tags: (slug: string) => `/api/boards/${encodeURIComponent(slug)}/tags`,
    recommended: (slug: string) => `/api/boards/${encodeURIComponent(slug)}/recommended`,
};

export function useBoardApi() {
    // CSRF 쿠키를 다시 받는 호출 — setup 문맥에서 미리 잡아 둔다(콜백 안에서 컴포저블을 부르지 않는다)
    const auth = useAuthApi();
    const client = useApiClient({ refreshCsrf: () => auth.me() });

    return {
        /** 메뉴·허브용 전체 게시판 — 정렬 순서대로, 로그인 없이 된다 */
        boards: async (signal?: AbortSignal): Promise<BoardView[]> => (await client.get<{ boards: BoardView[] }>(PATH.boards, { signal })).boards,

        /** 지금 사용자가 글을 쓸 수 있는 게시판 — 글쓰기 화면의 게시판 고르기 */
        writable: async (signal?: AbortSignal): Promise<BoardView[]> => (await client.get<{ boards: BoardView[] }>(PATH.writable, { signal })).boards,

        /** 게시판 하나 — 유효 정책과 지금 사용자의 글쓰기·댓글 판정 (+ 포인트 등급 `pointTier` — point-board-tier-contract) */
        board: (slug: string, signal?: AbortSignal): Promise<BoardDetail> => client.get<BoardDetail>(PATH.board(slug), { signal }),

        /** 글쓰기 태그 추천 — 이 게시판에서 쓰인 태그(많이 쓴 순) */
        tags: (slug: string, signal?: AbortSignal): Promise<BoardTagSuggestion[]> => client.get<BoardTagSuggestion[]>(PATH.tags(slug), { signal }),

        /** 목록 위 추천 글 카드 — 최대 3개, 없으면 빈 목록 */
        recommended: (slug: string, signal?: AbortSignal): Promise<BoardRecommendResponse> => client.get<BoardRecommendResponse>(PATH.recommended(slug), { signal }),

        /** 글 목록 — 빈 말머리·처리 상태·검색어는 보내지 않는다. `around`(그 글이 든 쪽 — 글 상세 아래 목록)가 있으면 `page` 대신 보낸다 */
        posts: (slug: string, query: PostListQuery, signal?: AbortSignal): Promise<PostListResponse> =>
            client.get<PostListResponse>(PATH.posts(slug), {
                query: {
                    prefix: query.prefix || undefined,
                    status: query.status || undefined,
                    tag: query.tag || undefined,
                    purchase: query.purchase || undefined,
                    qa: query.qa || undefined,
                    sort: query.sort,
                    q: query.q || undefined,
                    page: query.around ? undefined : query.page,
                    around: query.around || undefined,
                    staffView: query.staffView || undefined,
                },
                signal,
            }),

        /** 핫딜 게시판 글 목록 — 정렬(최신·인기·마감 임박)·종료 숨기기. 기본값(최신·숨김 켬)도 보낸다. `around` 는 `posts` 와 같다 */
        dealPosts: (slug: string, query: DealPostListQuery, signal?: AbortSignal): Promise<PostListResponse> =>
            client.get<PostListResponse>(PATH.posts(slug), {
                query: {
                    prefix: query.prefix || undefined,
                    sort: UtilHotdeal.sortParam(query.sort),
                    hideEnded: query.hideEnded,
                    store: query.store || undefined,
                    q: query.q || undefined,
                    page: query.around ? undefined : query.page,
                    around: query.around || undefined,
                    staffView: query.staffView || undefined,
                },
                signal,
            }),
    };
}
