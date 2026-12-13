import type {
    BoardPioneers,
    MyPioneers,
    PioneerEligibility,
    PioneerHighlightStarted,
    PioneerHighlightStatus,
    PioneerRecruiting,
} from '~/composables/pioneer/api/usePioneerApi.types';

/**
 * 개척자 칭호 API(공개 사이트) — 개척자 주소 문자열이 있는 **유일한 곳**이다. 상태는 없다. 계약: `docs/features/pioneer-history-contract.md` 「API」 user.
 * (대표 칭호와의 관계 `PUT /api/me/titles/pioneer-display` 는 내 칭호 주소의 주인인 `useTitleApi` 에 있다)
 *
 *  - `GET    /api/boards/{slug}/pioneers` → `BoardPioneers` — 게시판 개척자 띠·빈 게시판 모집 안내(비회원도)
 *  - `GET    /api/boards/{slug}/pioneer-eligibility` → `PioneerEligibility` — 글쓰기 「이 글로 개척자 줄에 서요」 안내
 *  - `GET    /api/pioneers/recruiting?limit=` → `PioneerRecruiting` — 홈 가젯 「개척자 모집 중」(비회원도)
 *  - `GET    /api/me/pioneers` → `MyPioneers` — 내 칭호 화면(로그인)
 *  - `POST   /api/me/pioneers/{entryId}/step-down` → 204 — 내려놓기
 *  - `GET    /api/posts/{id}/pioneer-highlight` → `PioneerHighlightStatus` — 글 ⋯ 메뉴가 「강조」를 보일지
 *  - `POST   /api/posts/{id}/pioneer-highlight` → `{ endsAt }` · `DELETE` → 204 — 강조 켜기·끄기(글쓰기 화면은 글을 만든 뒤 POST)
 */
const PATH = {
    board: (slug: string) => `/api/boards/${encodeURIComponent(slug)}/pioneers`,
    eligibility: (slug: string) => `/api/boards/${encodeURIComponent(slug)}/pioneer-eligibility`,
    recruiting: '/api/pioneers/recruiting',
    mine: '/api/me/pioneers',
    stepDown: (entryId: string) => `/api/me/pioneers/${encodeURIComponent(entryId)}/step-down`,
    highlight: (postId: string) => `/api/posts/${encodeURIComponent(postId)}/pioneer-highlight`,
};

export function usePioneerApi() {
    // CSRF 쿠키를 다시 받는 호출 — setup 문맥에서 미리 잡아 둔다
    const auth = useAuthApi();
    const client = useApiClient({ refreshCsrf: () => auth.me() });

    return {
        /** 게시판 개척자 띠 — 자리 주인·남은 자리 */
        board: (slug: string, signal?: AbortSignal): Promise<BoardPioneers> => client.get<BoardPioneers>(PATH.board(slug), { signal }),

        /** 이 게시판에 이 글로 줄을 설 수 있나(글쓰기 안내) */
        eligibility: (slug: string, signal?: AbortSignal): Promise<PioneerEligibility> => client.get<PioneerEligibility>(PATH.eligibility(slug), { signal }),

        /** 개척자 모집 중인 게시판(홈 가젯) */
        recruiting: (limit: number, signal?: AbortSignal): Promise<PioneerRecruiting> => client.get<PioneerRecruiting>(PATH.recruiting, { query: { limit }, signal }),

        /** 내 개척자 줄·표시 방식·이번 달 강조 남은 횟수 */
        mine: (signal?: AbortSignal): Promise<MyPioneers> => client.get<MyPioneers>(PATH.mine, { signal }),

        /** 내려놓기 — 그 게시판에서는 다시 받지 못한다 */
        stepDown: (entryId: string): Promise<void> => client.post<void>(PATH.stepDown(entryId)),

        /** 이 글에 강조를 켤 수 있나·켜져 있나 */
        highlightStatus: (postId: string, signal?: AbortSignal): Promise<PioneerHighlightStatus> => client.get<PioneerHighlightStatus>(PATH.highlight(postId), { signal }),

        /** 강조 켜기 */
        startHighlight: (postId: string): Promise<PioneerHighlightStarted> => client.post<PioneerHighlightStarted>(PATH.highlight(postId)),

        /** 강조 끄기(끈 것도 한 번 쓴 것으로 센다) */
        endHighlight: (postId: string): Promise<void> => client.del<void>(PATH.highlight(postId)),
    };
}
