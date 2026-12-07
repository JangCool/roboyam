import type { PostRow } from '~/composables/board/api/usePostApi.types';
import type {
    StockBoard,
    StockBuzz,
    StockChat,
    StockChatMessage,
    StockChatSendRequest,
    StockDisclosureList,
    StockEventList,
    StockInfoPosts,
    StockIssue,
    StockNight,
    StockPeriod,
    StockRestList,
    StockSentiment,
    StockSeries,
    StockStory,
    StockVote,
    StockVoteRequest,
    StockVoteResult,
    StockUniverse,
    StockWatchlist,
} from '~/composables/stock/api/useStockApi.types';
import {
    mockStockBuzz,
    mockStockChat,
    mockStockChatSend,
    mockStockStory,
} from '~/composables/stock/api/mock/stock-mock';
import UtilStock from '~/utils/util-stock';

/**
 * 주식 페이지 API(`/stock`, `docs/features/stock-page-contract.md`) — 서버 주소 문자열(`/api/stock/…`)이 있는 **유일한 곳**이다. 상태는 없다.
 * 서버 1차(2026-12-07)로 붙은 것 — board · universe · watchlist(담기·빼기) · series · issue · night · sentiment(코인 공포·탐욕만) · events · vote(투표하기) · vote/result · rest(`// REAL:`). 정보 글은 기존 게시판 API(실제 글).
 * 값은 무료이고 상업적으로 다시 보여 줘도 되는 실제 출처 것만 쓴다(사용자 2026-12-07) — 등락 종목 수(KRX) · 변동성(VIX·VKOSPI) · 국장 공포·탐욕은 뺐다.
 * 공시(DART)는 무료 인증키가 필요하지만 상업적 활용이 허용돼 되살렸다(admin 배치가 모은다 — 키가 없으면 `configured: false` 로 카드를 숨긴다).
 * ⚠ MOCK: 아직 서버가 없는 커뮤니티 기능(buzz · story · chat · popular)은 `./mock/stock-mock.ts` 의 목업을 부른다. 서버가 붙으면 `// MOCK:` 줄을 지우고 `// REAL:` 줄을 살린다.
 *
 *  - `GET /api/stock/board` 왼쪽 시세 목록(묶음 · 항목 · 기준일 · 작은 선) — 해외 추정가 묶음 포함
 *  - `GET /api/stock/universe` 「전체」 탭 항목 전체(지금은 시세 목록과 같은 항목)
 *  - `GET /api/stock/watchlist` · `PUT /api/stock/watchlist/{key}` · `DELETE /api/stock/watchlist/{key}` 내 관심 항목(회원만 · 30개까지 — 넘으면 `409 WATCHLIST_FULL`)
 *  - `GET /api/stock/series?key&period=DAY|WEEK|MONTH` 차트 종가 줄
 *  - `GET /api/stock/issue` 「지금 이슈」 띠(+ 다음 개장 시각)
 *  - `GET /api/stock/night` 코스피200 야간 추정(가운데 맨 위 주인공 카드 — 하이퍼리퀴드 기반 자체 추정, 5분 흐름 · 변동 범위)
 *  - `GET /api/stock/sentiment` 코인 공포·탐욕(alternative.me — 키 없음). 변동성은 빈 목록
 *  - `GET /api/stock/disclosures?size` 주요 공시(DART — 실적 · 증자 · 자사주 · 계약 · 주요사항, 최근 순)
 *  - `GET /api/stock/buzz` 커뮤니티 화제 종목(언급 24시간)
 *  - `GET /api/stock/story?key` 고른 항목의 이야기(채팅 언급 · 태그된 글)
 *  - `GET /api/stock/chat?after` · `POST /api/stock/chat` 실시간 채팅(3차 — 서버는 SSE + LISTEN/NOTIFY 후보, 화면 단계는 몇 초마다 묻는다)
 *  - `GET /api/stock/events?from&to` 경제 일정(출처 미정 — 운영자 입력 표 후보)
 *  - `GET /api/stock/vote` · `POST /api/stock/vote` 오늘의 투표(하루 한 번, 회원만)
 *  - `GET /api/stock/vote/result` 어제 투표 결과 · 이번 주 적중왕 · 내 적중 기록(회원만 — 비회원은 `me: null`)
 *  - `GET /api/stock/rest` 휴게소 사진 글(보기 조건 포함)
 *  - `GET /api/stock/popular?size` 주식 인기글(후보 — 게시판 지정 인기글 API 가 아직 없다)
 * 주식 정보 글은 기존 게시판 글 목록을 「정보」 말머리로 거른다(새 API 없음). 주식 최신글은 기존 게시판 글 목록(`useBoardApi().posts` — 산업·주식 게시판)을 그대로 쓴다(실제 데이터).
 */
const PATH = {
    board: '/api/stock/board',
    series: '/api/stock/series',
    universe: '/api/stock/universe',
    watchlist: '/api/stock/watchlist',
    issue: '/api/stock/issue',
    night: '/api/stock/night',
    sentiment: '/api/stock/sentiment',
    disclosures: '/api/stock/disclosures',
    buzz: '/api/stock/buzz',
    story: '/api/stock/story',
    chat: '/api/stock/chat',
    events: '/api/stock/events',
    vote: '/api/stock/vote',
    voteResult: '/api/stock/vote/result',
    rest: '/api/stock/rest',
    popular: '/api/stock/popular',
};

export function useStockApi() {
    const auth = useAuthApi();
    const client = useApiClient({ refreshCsrf: () => auth.me() });
    const boards = useBoardApi();

    /** 산업·주식 게시판 첫 쪽(고정 공지 빼고) */
    async function boardFirstPage(signal?: AbortSignal): Promise<PostRow[]> {
        const res = await boards.posts(UtilStock.BOARD_SLUG, { prefix: '', sort: 'LATEST', q: '', page: 1 }, signal);
        return res.items;
    }

    return {
        /** 왼쪽 시세 목록 */
        board: (signal?: AbortSignal): Promise<StockBoard> =>
            // REAL:
            client.get<StockBoard>(PATH.board, { signal }),

        /** 「전체」 탭 항목 전체 */
        universe: (signal?: AbortSignal): Promise<StockUniverse> =>
            // REAL:
            client.get<StockUniverse>(PATH.universe, { signal }),

        /** 내 관심 항목 키(담은 차례) — 회원만 */
        watchlist: (signal?: AbortSignal): Promise<StockWatchlist> =>
            // REAL:
            client.get<StockWatchlist>(PATH.watchlist, { signal }),

        /** 관심 담기 — 이미 있으면 그대로. 30개를 넘으면 `409 WATCHLIST_FULL` */
        watchAdd: (key: string): Promise<StockWatchlist> =>
            // REAL:
            client.put<StockWatchlist>(`${PATH.watchlist}/${encodeURIComponent(key)}`),

        /** 관심 빼기 — 없어도 그대로 */
        watchRemove: (key: string): Promise<StockWatchlist> =>
            // REAL:
            client.del<StockWatchlist>(`${PATH.watchlist}/${encodeURIComponent(key)}`),

        /** 차트 종가 줄 — 기간별(일봉 60 · 주봉 52 · 월봉 36칸, 목업 기준) */
        series: (key: string, period: StockPeriod, signal?: AbortSignal): Promise<StockSeries> =>
            // REAL:
            client.get<StockSeries>(PATH.series, { query: { key, period }, signal }),

        /** 「지금 이슈」 띠 — 없으면 null */
        issue: (signal?: AbortSignal): Promise<StockIssue | null> =>
            // REAL:
            client.get<StockIssue | null>(PATH.issue, { signal }),

        /** 코스피200 야간 추정 — 없으면 null(출처가 꺼졌거나 값을 거름) */
        night: (signal?: AbortSignal): Promise<StockNight | null> =>
            // REAL:
            client.get<StockNight | null>(PATH.night, { signal }),

        /** 코인 공포·탐욕(변동성은 빈 목록) */
        sentiment: (signal?: AbortSignal): Promise<StockSentiment> =>
            // REAL:
            client.get<StockSentiment>(PATH.sentiment, { signal }),

        /** 주요 공시(최근 순) — `configured: false` 면 수집이 꺼져 있다(DART 인증키 없음) */
        disclosures: (size: number, signal?: AbortSignal): Promise<StockDisclosureList> =>
            // REAL:
            client.get<StockDisclosureList>(PATH.disclosures, { query: { size }, signal }),

        /** 커뮤니티 화제 종목 */
        buzz: (signal?: AbortSignal): Promise<StockBuzz> =>
            // MOCK:
            mockStockBuzz(),
        // REAL: client.get<StockBuzz>(PATH.buzz, { signal }),

        /** 고른 항목의 이야기 */
        story: (key: string, signal?: AbortSignal): Promise<StockStory> =>
            // MOCK:
            mockStockStory(key),
        // REAL: client.get<StockStory>(PATH.story, { query: { key }, signal }),

        /** 채팅 — `after`(마지막으로 받은 메시지 ID)를 주면 그 뒤 새 메시지만 */
        chat: (after: string | null, signal?: AbortSignal): Promise<StockChat> =>
            // MOCK:
            mockStockChat(after),
        // REAL: client.get<StockChat>(PATH.chat, { query: { after: after ?? undefined }, signal }),

        /**
         * 채팅 보내기 — 회원만 · 200자 · 3초에 한 번(`429 CHAT_TOO_FAST`).
         * `me` 는 목업 전용(보낸 사람 표시 — 서버는 세션으로 안다)
         */
        chatSend: (request: StockChatSendRequest, me: { nickname: string; level: number }): Promise<StockChatMessage> =>
            // MOCK:
            mockStockChatSend(request, me.nickname, me.level),
        // REAL: client.post<StockChatMessage>(PATH.chat, request),

        /** 경제 일정 — 오늘부터 */
        events: (signal?: AbortSignal): Promise<StockEventList> =>
            // REAL:
            client.get<StockEventList>(PATH.events, { signal }),

        /** 오늘의 투표 */
        vote: (signal?: AbortSignal): Promise<StockVote> =>
            // REAL:
            client.get<StockVote>(PATH.vote, { signal }),

        /** 투표하기 — 회원만(비회원은 화면이 로그인 안내를 먼저 띄운다) */
        castVote: (request: StockVoteRequest): Promise<StockVote> =>
            // REAL:
            client.post<StockVote>(PATH.vote, request),

        /** 어제 투표 결과 · 이번 주 적중왕 · 내 적중 기록 */
        voteResult: (signal?: AbortSignal): Promise<StockVoteResult> =>
            // REAL:
            client.get<StockVoteResult>(PATH.voteResult, { signal }),

        /** 휴게소 사진 글 */
        rest: (signal?: AbortSignal): Promise<StockRestList> =>
            // REAL:
            client.get<StockRestList>(PATH.rest, { signal }),

        /**
         * 주식 인기글 — 게시판 지정 인기글 API 가 아직 없다.
         * MOCK 은 실제 산업·주식 게시판 첫 쪽을 반응(추천 + 댓글) 많은 차례로 다시 늘어놓은 근사값이다(링크는 실제 글로 간다).
         */
        popular: async (size: number, signal?: AbortSignal): Promise<PostRow[]> =>
            // MOCK:
            [...(await boardFirstPage(signal))].sort((a, b) => b.likeCount + b.commentCount - (a.likeCount + a.commentCount)).slice(0, size),
        // REAL: (await client.get<{ items: PostRow[] }>(PATH.popular, { query: { size }, signal })).items,

        /**
         * 주식 정보 글 — 산업·주식 게시판의 「정보」 말머리 글 최신 순(기존 게시판 상세 · 글 목록 API, 실제 글).
         */
        info: async (size: number, signal?: AbortSignal): Promise<StockInfoPosts> => {
            const prefixId = (await boards.board(UtilStock.BOARD_SLUG, signal)).prefixes.find((p) => p.name === UtilStock.INFO_PREFIX_NAME)?.id ?? null;
            if (!prefixId) return { prefixId: null, items: [] };
            const res = await boards.posts(UtilStock.BOARD_SLUG, { prefix: prefixId, sort: 'LATEST', q: '', page: 1 }, signal);
            return { prefixId, items: res.items.slice(0, size) };
        },

        /** 주식 최신글 — 산업·주식 게시판 글 목록 첫 쪽(실제 데이터) */
        latest: async (size: number, signal?: AbortSignal): Promise<PostRow[]> => (await boardFirstPage(signal)).slice(0, size),
    };
}
