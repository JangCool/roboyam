import type { PostFeedRow, PostRow } from '~/composables/board/api/usePostApi.types';
import type {
    StockBoard,
    StockBoardRef,
    StockBoards,
    StockBuzz,
    StockChat,
    StockChatEvent,
    StockChatSubscription,
    StockChatSummary,
    StockChatOnline,
    StockChatPage,
    StockChatSendRequest,
    StockChatSent,
    StockChatStockOptions,
    StockChatQuote,
    StockChatRestrictRequest,
    StockChatRestrictResult,
    StockChatDeleted,
    StockChatUploadedImage,
    StockDisclosureKind,
    StockDisclosureList,
    StockDisclosurePage,
    StockEventList,
    StockIssue,
    StockDay,
    StockNight,
    StockPeriod,
    StockRestList,
    StockSentiment,
    StockSeries,
    StockStory,
    StockVote,
    StockVoteHistory,
    StockVoteHistoryDay,
    StockVoteHistoryPeriod,
    StockVoteHistoryUnit,
    StockVoteRequest,
    StockVoteResult,
    StockUniverse,
    StockWatchlist,
} from '~/composables/stock/api/useStockApi.types';
import {
    mockStockStory,
} from '~/composables/stock/api/mock/stock-mock';
import UtilIrobitTalk from '~/utils/util-irobit-talk';
import UtilStock from '~/utils/util-stock';

/**
 * 주식 페이지 API(`/stock`, `docs/features/stock-page-contract.md`) — 서버 주소 문자열(`/api/stock/…`)이 있는 **유일한 곳**이다. 상태는 없다.
 * 서버로 붙은 것 — board · universe · watchlist(담기·빼기) · series · issue · night · chat · day · sentiment(코인 공포·탐욕만) · disclosures · events · vote(투표하기) · vote/result · vote/history · boards · rest · popular(`// REAL:`). 정보 글은 정보 게시판의 기존 글 목록 API(실제 글).
 * 값은 무료이고 상업적으로 다시 보여 줘도 되는 실제 출처 것만 쓴다(사용자 2026-12-07) — 등락 종목 수(KRX) · 변동성(VIX·VKOSPI) · 국장 공포·탐욕은 뺐다.
 * 공시(DART)는 무료 인증키가 필요하지만 상업적 활용이 허용돼 되살렸다(admin 배치가 모은다 — 키가 없으면 `configured: false` 로 카드를 숨긴다).
 * ⚠ MOCK: 아직 서버가 없는 커뮤니티 기능(story)은 `./mock/stock-mock.ts` 의 목업을 부른다. 서버가 붙으면 `// MOCK:` 줄을 지우고 `// REAL:` 줄을 살린다.
 *
 *  - `GET /api/stock/board` 왼쪽 시세 목록(묶음 · 항목 · 기준일 · 작은 선) — 해외 추정가 묶음 포함
 *  - `GET /api/stock/universe` 「전체」 탭 항목 전체(지금은 시세 목록과 같은 항목)
 *  - `GET /api/stock/watchlist` · `PUT /api/stock/watchlist/{key}` · `DELETE /api/stock/watchlist/{key}` 내 관심 항목(회원만 · 30개까지 — 넘으면 `409 WATCHLIST_FULL`)
 *  - `GET /api/stock/series?key&period=DAY|WEEK|MONTH` 차트 종가 줄
 *  - `GET /api/stock/issue` 「지금 이슈」 띠(+ 다음 개장 시각)
 *  - `GET /api/stock/night` 코스피200 야간 추정(가운데 맨 위 주인공 카드 — 하이퍼리퀴드 기반 자체 추정, 5분 흐름 · 변동 범위)
 *  - `GET /api/stock/day` 코스피200 주간 추정(같은 카드의 「주간」 탭 — 09:00~15:30 5분 흐름 · 전일 종가 대비, 야간과 같은 모양. 서버 미구현: 없으면 카드는 야간 탭만)
 *  - `GET /api/stock/sentiment` 코인 공포·탐욕(alternative.me — 키 없음). 변동성은 빈 목록
 *  - `GET /api/stock/disclosures?size` 주요 공시(DART — 실적 · 증자 · 자사주 · 계약 · 주요사항, 최근 순)
 *  - `GET /api/stock/disclosures/list?kind&before&size` 공시 소식 전체 목록(커서 페이지)
 *  - `GET /api/stock/buzz` 커뮤니티 화제 종목(언급 24시간)
 *  - `GET /api/stock/story?key` 고른 항목의 이야기(채팅 언급 · 태그된 글)
 *  - `GET /api/stock/chat/quote?ref` 「채팅에 인용」 미리 보기(글 `post:ID` · 공시 `dart:접수번호`)
 *  - `GET /api/stock/chat` · `?before` · `?after` · `POST /api/stock/chat` · `POST /api/stock/chat/images` · `GET /api/stock/chat/stream`(SSE) 실시간 채팅(3차 — SSE + PostgreSQL LISTEN/NOTIFY, 비회원은 `guestId` 쿼리)
 *  - `GET /api/stock/chat/online` 채팅방 머리 「● n명」을 눌렀을 때 지금 참여 중인 회원 목록 · 손님 수(비회원은 `guestId` 쿼리)
 *  - `GET /api/stock/chat/summary?after` 모바일 하단 「채팅」 탭 요약(참여자 수 · 마지막 메시지 ID · `after` 뒤 새 메시지 수 — 인증 불필요, 서버 없이 볼 때는 목업 `mockStockChatSummary`)
 *  - `GET /api/stock/events?from&to` 경제 일정(출처 미정 — 운영자 입력 표 후보)
 *  - `GET /api/stock/vote` · `POST /api/stock/vote` 오늘의 투표(하루 한 번, 회원만)
 *  - `GET /api/stock/vote/result` 어제 투표 결과 · 이번 주 적중왕 · 내 적중 기록(회원만 — 비회원은 `me: null`)
 *  - `GET /api/stock/vote/history?unit=DAY|WEEK|MONTH&before&size` 지난 투표 기록(일별 · 주별(월~일) · 월별, 최근 순 — `nextBefore` 로 이어 받기)
 *  - `GET /api/stock/boards` 이야기(산업·주식) · 정보 · 휴게소 게시판(관리자 설정)
 *  - `GET /api/stock/rest` 휴게소 사진 글(보기 조건 포함)
 *  - `GET /api/stock/popular?size` 주식 인기글(정보 · 산업·주식 게시판 글 — 이번 주 인기글 스냅샷 순 + 최근 7일 반응 순)
 * 주식 정보 글은 정보 게시판(`boards().info`)의 기존 글 목록 첫 쪽이다. 주식 최신글은 기존 게시판 글 목록(`useBoardApi().posts` — 산업·주식 게시판)을 그대로 쓴다(실제 데이터).
 */
const PATH = {
    board: '/api/stock/board',
    series: '/api/stock/series',
    universe: '/api/stock/universe',
    watchlist: '/api/stock/watchlist',
    issue: '/api/stock/issue',
    night: '/api/stock/night',
    day: '/api/stock/day',
    sentiment: '/api/stock/sentiment',
    disclosures: '/api/stock/disclosures',
    disclosureList: '/api/stock/disclosures/list',
    buzz: '/api/stock/buzz',
    story: '/api/stock/story',
    chat: '/api/stock/chat',
    chatImages: '/api/stock/chat/images',
    chatStocks: '/api/stock/chat/stocks',
    chatQuote: '/api/stock/chat/quote',
    chatStream: '/api/stock/chat/stream',
    chatLeave: '/api/stock/chat/leave',
    chatPresence: '/api/stock/chat/presence',
    chatSummary: '/api/stock/chat/summary',
    chatOnline: '/api/stock/chat/online',
    chatRestrict: (messageId: string) => `/api/stock/chat/${encodeURIComponent(messageId)}/restrict`,
    chatMessage: (messageId: string) => `/api/stock/chat/${encodeURIComponent(messageId)}`,
    events: '/api/stock/events',
    vote: '/api/stock/vote',
    voteResult: '/api/stock/vote/result',
    voteHistory: '/api/stock/vote/history',
    boards: '/api/stock/boards',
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

        /** 코스피200 주간 추정 — 없으면 null */
        day: (signal?: AbortSignal): Promise<StockDay | null> =>
            // REAL:
            client.get<StockDay | null>(PATH.day, { signal }),

        /** 코인 공포·탐욕(변동성은 빈 목록) */
        sentiment: (signal?: AbortSignal): Promise<StockSentiment> =>
            // REAL:
            client.get<StockSentiment>(PATH.sentiment, { signal }),

        /** 주요 공시(최근 순) — `configured: false` 면 수집이 꺼져 있다(DART 인증키 없음) */
        disclosures: (size: number, signal?: AbortSignal): Promise<StockDisclosureList> =>
            // REAL:
            client.get<StockDisclosureList>(PATH.disclosures, { query: { size }, signal }),

        /** 공시 소식 전체 목록(최근 순 커서 페이지) — `kind` 를 비우면 전체, `before` 는 앞 페이지의 `nextBefore` */
        disclosureList: (kind: StockDisclosureKind | null, before: string | null, size: number, signal?: AbortSignal): Promise<StockDisclosurePage> =>
            // REAL:
            client.get<StockDisclosurePage>(PATH.disclosureList, { query: { kind: kind ?? undefined, before: before ?? undefined, size }, signal }),

        /** 커뮤니티 화제 종목 */
        buzz: (signal?: AbortSignal): Promise<StockBuzz> =>
            // REAL: (최근 24시간 채팅 종목 태그 수)
            client.get<StockBuzz>(PATH.buzz, { signal }),

        /** 채팅 「/」 종목 고르기 후보 — 빈 글자면 시세 항목만, 아니면 이름·종목코드로(시세 항목 먼저, 그다음 국내 상장사) */
        chatStocks: (q: string, signal?: AbortSignal): Promise<StockChatStockOptions> =>
            // REAL:
            client.get<StockChatStockOptions>(PATH.chatStocks, { query: { q: q || undefined }, signal }),

        /** 「채팅에 인용」 미리 보기 — `ref` = `post:글ID` · `dart:접수번호`(볼 수 없으면 400 `fields.quote`) */
        chatQuote: (ref: string, signal?: AbortSignal): Promise<StockChatQuote> =>
            // REAL:
            client.get<StockChatQuote>(PATH.chatQuote, { query: { ref }, signal }),

        /** 고른 항목의 이야기 */
        story: (key: string, signal?: AbortSignal): Promise<StockStory> =>
            // MOCK:
            mockStockStory(key),
        // REAL: client.get<StockStory>(PATH.story, { query: { key }, signal }),

        /** 채팅 첫 조회 — 최근 메시지 · 접속 수 · 종목 태그 · 채팅 설정 */
        chat: (guestId: string | null, signal?: AbortSignal): Promise<StockChat> =>
            // REAL: (비회원은 `guestId` 를 넘겨야 `mine` 이 맞다)
            client.get<StockChat>(PATH.chat, { query: { guestId: guestId ?? undefined }, signal }),

        /** 이전 메시지 — `before`(지금 가진 가장 오래된 메시지 ID) 앞의 한 쪽 */
        chatBefore: (before: string, guestId: string | null, signal?: AbortSignal): Promise<StockChatPage> =>
            // REAL:
            client.get<StockChatPage>(PATH.chat, { query: { before, guestId: guestId ?? undefined }, signal }),

        /** 빠진 새 메시지 — `after`(마지막으로 받은 메시지 ID) 뒤(끊겼다 다시 붙을 때) */
        chatAfter: (after: string, guestId: string | null, signal?: AbortSignal): Promise<StockChatPage> =>
            // REAL:
            client.get<StockChatPage>(PATH.chat, { query: { after, guestId: guestId ?? undefined }, signal }),

        /** 모바일 하단 「채팅」 탭 요약 — `after`(이 브라우저가 마지막으로 본 메시지 ID)를 주면 그 뒤 새 메시지 수(0~100)도 */
        chatSummary: (after: string | null, signal?: AbortSignal): Promise<StockChatSummary> =>
            // REAL: (서버 없이 볼 때는 `mockStockChatSummary(after)`)
            client.get<StockChatSummary>(PATH.chatSummary, { query: { after: after ?? undefined }, signal }),

        /** 지금 참여 중인 회원 목록 · 손님 수(채팅방 머리 「● n명」 목록) — 내가 차단한 회원 빼기는 화면이 한다 */
        chatOnline: (guestId: string | null, signal?: AbortSignal): Promise<StockChatOnline> =>
            // REAL:
            client.get<StockChatOnline>(PATH.chatOnline, { query: { guestId: guestId ?? undefined }, signal }),

        /**
         * 채팅 보내기 — 보이는 글자 200자 · 회원 3초 / 비회원 10초에 한 번(`429 CHAT_TOO_FAST`) · 링크 금지(`400 CHAT_LINK`) ·
         * 비회원 자동입력 방지(통과 끝 시각이 지났으면 `400 CAPTCHA_REQUIRED`) · 비회원 쓰기 꺼짐(`403 CHAT_GUEST_DISABLED`).
         * 보낸 사람은 서버가 세션으로 안다. 응답 `201`
         */
        chatSend: (request: StockChatSendRequest): Promise<StockChatSent> =>
            // REAL:
            client.post<StockChatSent>(PATH.chat, request),

        /**
         * 강퇴 · 영구 차단(stock-page-contract 「채팅 강퇴·차단」) — 대상 = 그 메시지를 쓴 회원 · 손님 IP. 강퇴는 운영진 · 주식 게시판 스텝, 영구 차단은 운영진만.
         * 로그인 필요(401) · 권한 없음 `403 FORBIDDEN` · `404 STOCK_CHAT_NOT_FOUND` · 운영진 · 스텝 대상 `403 CHAT_RESTRICT_PROTECTED` · 손님 IP 없음 `409 CHAT_RESTRICT_NO_IP`.
         * 이미 막혀 있으면 더 긴 쪽으로만 고친다(`changed` false = 이미 같거나 더 길게)
         */
        chatRestrict: (messageId: string, request: StockChatRestrictRequest): Promise<StockChatRestrictResult> =>
            // REAL:
            client.post<StockChatRestrictResult>(PATH.chatRestrict(messageId), request),

        /**
         * 메시지 삭제(stock-page-contract 「채팅 메시지 삭제」) — 본인(비회원은 `guestId` 가 보낸 때의 값과 같아야)은 보낸 지 1시간 안, 운영진은 시간과 상관없이 누구 것이든.
         * 본인도 운영진도 아님 `403 FORBIDDEN` · 본인인데 1시간 지남 `403 CHAT_DELETE_EXPIRED` · 없음 `404 STOCK_CHAT_NOT_FOUND`. 이미 가려졌으면 그대로 200(그때의 `hiddenBy`)
         */
        chatDelete: (messageId: string, guestId: string | null): Promise<StockChatDeleted> =>
            // REAL:
            client.del<StockChatDeleted>(PATH.chatMessage(messageId), { query: { guestId: guestId ?? undefined } }),

        /**
         * 채팅 이미지 올리기(회원만) — 화면이 형식(PNG·JPEG·WebP 서명) · 5MB · 8,000px · 2,500만 화소를 먼저 보고 긴 변 2,048px 로 줄여 올린다.
         * 한도(관리자 설정 — 회원당 n분에 m번)를 넘으면 `429 CHAT_IMAGE_LIMIT`(`retryAfterSeconds`). 응답 `201`, 로그인 필요(401) · 깨진 파일은 `fields.file`
         */
        chatImage: (file: Blob): Promise<StockChatUploadedImage> => {
            // REAL:
            const form = new FormData();
            form.append('file', file, 'chat-image');
            return client.upload<StockChatUploadedImage>(PATH.chatImages, form);
        },

        /**
         * 실시간 이벤트 구독(SSE) — 붙으면 `open`, 이벤트마다 `event`, 끊기면 `error`. 돌려준 함수를 부르면 끊는다.
         * 끊김 → 잠시 뒤 다시 붙기 → 빠진 것 받기(`chatAfter`)는 부르는 쪽(`useStockChat`)이 맡는다.
         */
        chatSubscribe: (handlers: { open: () => void; event: (event: StockChatEvent) => void; error: () => void }, guestId: string | null, active: boolean): StockChatSubscription => {
            // REAL: 이벤트 이름 없는 `data:` 한 줄 JSON(`onmessage`) · 10초 하트비트 주석. 끊기면 브라우저가 스스로 다시 붙지 않게 닫고 부르는 쪽이 다시 붙는다(빠진 것은 `chatAfter`)
            // 참여(사용자 2026-12-12 「채팅방 참여할 때만 세야지」): 채팅 창이 보이지 않으면 `active=false` 로 붙어 받기만 한다(접속 수에 안 든다) — 보이고 가려질 때 `setActive`
            const query = new URLSearchParams();
            if (guestId) query.set('guestId', guestId);
            if (!active) query.set('active', 'false');
            const url = query.size ? `${PATH.chatStream}?${query.toString()}` : PATH.chatStream;
            const source = new EventSource(url, { withCredentials: true });
            // 나감 알림(사용자 2026-12-12 「나간 사람은 바로 빠지게」) — 붙자마자 받은 연결 번호를 떠날 때(닫기 · 다른 화면 · 가려짐 · 끊김) 돌려보낸다.
            // 서버는 쓰기가 실패해야 끊긴 줄 알아 이것이 없으면 하트비트(10초) + 다음 바퀴까지 접속 수에 남는다. 창이 닫혀도 끝까지 가게 keepalive, 답은 보지 않는다
            let connection: string | null = null;
            /** 서버가 아는 참여 상태(붙을 때 준 값 → 바꿀 때마다) */
            let told = active;
            const leave = (): void => {
                if (!connection) return;
                const body = { connection };
                connection = null;
                client.post<void>(PATH.chatLeave, body, { keepalive: true }).catch(() => undefined);
            };
            const tell = (): void => {
                if (!connection || told === active) return;
                told = active;
                client.post<void>(PATH.chatPresence, { connection, active }).catch(() => undefined);
            };
            window.addEventListener('pagehide', leave);
            const close = (): void => {
                window.removeEventListener('pagehide', leave);
                source.close();
                leave();
            };
            source.onopen = () => handlers.open();
            source.onmessage = (e: MessageEvent<string>) => {
                let event: StockChatEvent;
                try {
                    event = JSON.parse(e.data) as StockChatEvent;
                } catch {
                    return; // 모르는 모양은 버린다
                }
                if (event.type === 'online' && event.connection) {
                    connection = event.connection;
                    tell(); // 번호를 받기 전에 바뀐 참여 상태
                }
                handlers.event(event);
            };
            source.onerror = () => {
                close();
                handlers.error();
            };
            return {
                close,
                setActive: (value: boolean) => {
                    active = value;
                    tell();
                },
            };
        },

        /** 경제 일정 — 기간(서비스 날짜 `YYYY-MM-DD`, 양끝 포함)을 주지 않으면 오늘부터 30일 */
        events: (range?: { from: string; to: string }, signal?: AbortSignal): Promise<StockEventList> =>
            // REAL:
            client.get<StockEventList>(PATH.events, { query: range ? { from: range.from, to: range.to } : undefined, signal }),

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

        /** 지난 투표 기록 — 일별(한 번에 최대 60) */
        voteHistoryDays: (before: string | null, size: number, signal?: AbortSignal): Promise<StockVoteHistory<StockVoteHistoryDay>> =>
            // REAL:
            client.get<StockVoteHistory<StockVoteHistoryDay>>(PATH.voteHistory, { query: { unit: 'DAY', before: before ?? undefined, size }, signal }),

        /** 지난 투표 기록 — 주별(월~일) · 월별(한 번에 최대 24) */
        voteHistoryPeriods: (
            unit: Exclude<StockVoteHistoryUnit, 'DAY'>,
            before: string | null,
            size: number,
            signal?: AbortSignal,
        ): Promise<StockVoteHistory<StockVoteHistoryPeriod>> =>
            // REAL:
            client.get<StockVoteHistory<StockVoteHistoryPeriod>>(PATH.voteHistory, { query: { unit, before: before ?? undefined, size }, signal }),

        /** 이야기(산업·주식) · 정보 · 휴게소 게시판 */
        boards: (signal?: AbortSignal): Promise<StockBoards> =>
            // REAL:
            client.get<StockBoards>(PATH.boards, { signal }),

        /** 주식 인기글 — 정보 · 산업·주식 게시판 글(줄마다 그 글의 게시판) */
        popular: async (size: number, signal?: AbortSignal): Promise<PostFeedRow[]> =>
            // REAL:
            (await client.get<{ items: PostFeedRow[] }>(PATH.popular, { query: { size }, signal })).items,

        /**
         * 속보 가젯(라이브 뉴스) — 뉴스 게시판 글 목록 첫 쪽(전체)과 그중 「속보」 · 「외신」 태그 글(기존 게시판 글 목록 API의 `tag` 거르기). 고정 공지는 뺀다.
         * 뉴스 게시판이 없거나 꺼져 있으면 그 오류(404 등)를 그대로 던진다 — 부르는 쪽이 카드를 숨긴다
         */
        breaking: async (size: number, signal?: AbortSignal): Promise<{ all: PostRow[]; breaking: PostRow[]; world: PostRow[] }> => {
            const q = { prefix: '', sort: 'LATEST', q: '', page: 1 } as const;
            const [all, tagged, world] = await Promise.all([
                boards.posts(UtilStock.NEWS_SLUG, { ...q }, signal),
                boards.posts(UtilStock.NEWS_SLUG, { ...q, tag: UtilStock.BREAKING_TAG }, signal),
                boards.posts(UtilStock.NEWS_SLUG, { ...q, tag: UtilStock.WORLD_TAG }, signal),
            ]);
            return { all: all.items.slice(0, size), breaking: tagged.items.slice(0, size), world: world.items.slice(0, size) };
        },

        /** 주식 정보 글 — 정보 게시판 글 목록 첫 쪽(고정 공지 빼고, 최신 순 — 기존 게시판 글 목록 API) */
        info: async (slug: string, size: number, signal?: AbortSignal): Promise<PostRow[]> =>
            (await boards.posts(slug, { prefix: '', sort: 'LATEST', q: '', page: 1 }, signal)).items.slice(0, size),

        /**
         * 주식 최신글 — 여러 게시판(산업·주식 · 주식 강좌)의 글 목록 첫 쪽을 받아 쓴 시각 순으로 섞는다(실제 데이터). 줄마다 그 게시판을 달아 `PostFeedRow` 로 돌려준다(줄 앞 게시판 이름).
         * 한 줄 토크 질문 글은 뺀다(홈 최신글 가젯과 같게 — 질문은 한 줄 토크 가젯이 따로 보인다, 사용자 2026-12-14)
         */
        latestOf: async (refs: StockBoardRef[], size: number, signal?: AbortSignal): Promise<PostFeedRow[]> => {
            const pages = await Promise.all(refs.map(async (ref) => (await boards.posts(ref.slug, { prefix: '', sort: 'LATEST', q: '', page: 1 }, signal)).items.map((row): PostFeedRow => ({ ...row, board: { slug: ref.slug, name: ref.name, nameEn: ref.nameEn, color: ref.color ?? null, emoji: ref.emoji ?? null } }))));
            const seen = new Set<string>();
            return pages
                .flat()
                .sort((a, b) => b.createdAt.localeCompare(a.createdAt))
                .filter((row) => !UtilIrobitTalk.isTalk(row.prefix))
                .filter((row) => (seen.has(row.id) ? false : (seen.add(row.id), true)))
                .slice(0, size);
        },

        /** 주식 최신글 — 산업·주식 게시판 글 목록 첫 쪽(실제 데이터) */
        latest: async (size: number, signal?: AbortSignal): Promise<PostRow[]> => (await boardFirstPage(signal)).slice(0, size),
    };
}
