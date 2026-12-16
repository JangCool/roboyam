/**
 * 공개 홈 가젯 API(`GET /api/home/gadgets`)가 주고받는 모양 — 서버 `GadgetService`(site-theme-layout-contract 「API」, 2026-10-29).
 * `GROUP_BUY` 줄은 회원 공구 목록(`GET /api/group-buys`)과 같은 모양이다. `GalleryItem.kind` 는 null, `locked` 는 false 다(노출 기간·보는 사람 설정 없음).
 * community `docs/api-home-gadgets.md` 1·2·4절의 공개 응답을 아이로빗으로 옮겼다. 다른 점:
 *  - **템플릿 = 사이트 테마**(사용자 결정 2026-10-28) — 응답의 배치는 서버가 지금 사이트 테마(`default` 기본형 · `daum` 다음식 · `irobit` 아이로빗형 · `naver` 네이버형)로 정한다.
 *    요청에 템플릿·테마를 싣지 않는다. 이용자 유형별 템플릿 규칙·「기본 템플릿」 고르기는 없다. 응답의 `theme` 은 이 배치가 어느 테마 것인지 알려 주는 값이다.
 *  - **배치 = 격자 좌표**(사용자 결정 2026-10-28 — community 의 고정 칸 이름(`MAIN`·`SIDE` …) 대신): 운영자가 관리자 홈 배치 편집기에서 테마마다 칸 수(12·24)와 가젯별 위치·크기를 정한다.
 *    모양·계산은 공유 레이어 `@irobit/home-layout`(`UtilHomeLayout`) — 행 높이 15px · 간격 16px 고정, `h` 는 최소 높이. 모바일 한 열 순서는 배치의 `mobileOrder`(운영자가 정한 가젯 ID 차례 — null 이면 템플릿 한 열 모양으로 PC 배치에서 계산, `UtilHomeStack`).
 *  - 가젯 종류는 8종(`HIGHLIGHT`·`POST_LIST`·`BOARD_CARDS`·`GALLERY`·`GROUPS`·`GROUP_BUY`·`QUICK_LINKS`·`NOTICE_TEXT`) + 광고 2종(`AD` · `AD_TEXT_LINE` — 서버 종류 등록 전).
 *    광고 가젯은 서버가 `data` 를 비워 보내고 화면이 채운다(`useAdGadgets`). 커뮤니티의 핫딜·직접홍보(`DEAL_PLACEMENT`·`PROMO_TOP`)는 없다.
 *    회원 핫딜 1차의 `HOT_DEALS`(진행 중인 핫딜 가격 줄 목록 — `hotdeal-contract.md`)는 서버 2단계에서 데이터를 싣는다(모양 `HotDealsData` 확정).
 *  - `GROUPS`·`GROUP_BUY` 도 가젯 `data` 에 목록을 싣는다(community 는 `null` + 컴포넌트가 따로 받음) — 컴포넌트는 서버를 부르지 않는다(아이로빗 `components.md`).
 *  - 노출 기간·보는 사람(`audience`)은 **서버가 걸러** 응답에서 뺀다. 로그인한 사람만 보는 가젯을 로그인하지 않은 방문자에게 안내로 보일 때만 `locked: true` 뼈대로 온다.
 * ⚠ ID 는 문자열(Snowflake), 시각은 UTC ISO. 화면은 없는 칸·모르는 값에도 깨지지 않게 `UtilGadget.sanitize` 로 한 번 읽는다(모르는 종류는 건너뛴다).
 */
import type { HomeLayout } from '#layers/home-layout/utils/util-home-layout';
import type { PostFeedRow, QaStatus } from '~/composables/board/api/usePostApi.types';
import type { GroupRow } from '~/composables/group/api/useGroupApi.types';
import type { GroupBuyListItem } from '~/composables/groupbuy/api/useGroupBuyApi.types';
import type { PopularPeriod } from '~/composables/home/api/useHomeApi.types';
import type { DealSort } from '~/composables/hotdeal/api/useHotdealApi.types';

/** 가젯 종류 8종 + 광고 2종 — 서버 레지스트리의 키. 서버가 새 종류를 먼저 보내면 화면은 모르는 키로 받아 건너뛴다 */
export type GadgetKind =
    | 'HIGHLIGHT'
    | 'POST_LIST'
    | 'BOARD_CARDS'
    | 'GALLERY'
    | 'GROUPS'
    | 'GROUP_BUY'
    | 'HOT_DEALS'
    | 'QUICK_LINKS'
    | 'NOTICE_TEXT'
    | 'AD'
    | 'AD_TEXT_LINE'
    | 'TIPS_HEADLINE'
    | 'TIPS_LATEST'
    | 'TIPS_POPULAR'
    | 'TIPS_TAGS'
    /**
     * 19금 전용 가젯(adult-board-contract) — 고른 성인 전용 게시판의 글을 목록형으로(`data` 는 `PostListData` 와 같은 모양, 그리기는 글 목록 가젯 부품).
     * 본인인증 성인에게만 — 아니면 서버가 숨김 표시(`hidden`)를 줘 자리째 그리지 않는다(`UtilGadget.isVisible`)
     */
    | 'ADULT_POSTS'
    /**
     * 포인트 게임 입구(point-games-contract 「홈 가젯」) — 룰렛·로또 번호 뽑기 두 입구. 설정 없음, `data` 는 늘 null(오늘 남은 룰렛 횟수는 회원마다 달라 화면이 `useRouletteToday` 로 받는다).
     * 사업자 전용 계정에게는 자리째 감춘다(`UtilGadget.hiddenForViewer`)
     */
    | 'POINT_GAMES'
    /** 주식 띠(불장연구소 — 코스피200 추정 · 공포·탐욕 한 줄, 사용자 2026-12-10). 설정 없음, `data` 는 늘 null(값은 화면이 `/api/stock/*` 로 받는다). 머리는 처음부터 숨김 */
    | 'STOCK_STRIP'
    /**
     * AI·로봇 연구소 가젯 2종(사용자 2026-12-12) — 「AI·로봇 일정」(`LAB_SCHEDULE` — 옛 「마감 다가오는 일정」) · 「질문·답변」(`AI_VERIFY` — 옛 「AI 답 검증소」). 설정은 가젯 유형(`cardStyle`)만, `data` 는 늘 null.
     * 일정은 `/lab/schedule` 와 같은 정적 목록(`LabEvent` — `~/composables/lab/lab-events.ts`, 운영자가 고른 실제 일정), 질문·답변은 아래 `AiVerifyRow` 목업(`./mock/gadget-lab-mock.ts` — 개발 서버에서만). 데이터 API 는 뒤에 정한다
     */
    | 'LAB_SCHEDULE'
    | 'AI_VERIFY'
    /** 개척자 모집 중(pioneer-history-contract) — `config.count` 1~10(기본 6), `data` 는 늘 null(화면이 `/api/pioneers/recruiting` 을 부른다) */
    | 'PIONEER_RECRUIT'
    /** 경제 일정(사용자 2026-12-14) — AI·로봇 일정과 같은 줄 모양, `config.count` 1~5(기본 5), `data` 는 늘 null(화면이 `/api/stock/events` 를 부른다) */
    | 'ECONOMY_SCHEDULE'
    /**
     * IROBIT 한 줄 토크(irobit-talk-contract 「홈 가젯」) — 휴대폰·PC. 주제 칩(커뮤니티·AI·로봇·주식)마다 그 게시판들의 가장 최근 한 줄 토크 질문 글 + 답 수·최근 답(`IrobitTalkData`).
     * 질문 없는 주제는 빠지고, 하나도 없으면 `empty: true`(자리째 감춘다)
     */
    | 'IROBIT_TALK'
    /** 지금 채팅 중(irobit-talk-contract 「지금 채팅 중」) — PC 전용(`mobile: false`), `data` 는 늘 null(화면이 `/api/stock/chat/summary`·`/api/stock/chat` 을 부른다) */
    | 'STOCK_CHAT';

/** 머리 모양 — `HIDDEN` 은 머리를 그리지 않는다(제목은 영역 이름으로만 읽힌다) */
export type GadgetHeaderStyle = 'BAR' | 'UNDERLINE' | 'FILLED' | 'PLAIN' | 'HIDDEN';
export type GadgetTitleSize = 'S' | 'M' | 'L';
/** 카드 모양 — `DEFAULT` 테마의 카드 · `FLAT` 바탕·테두리 없음 · `OUTLINE` 테두리 강조 · `TINT` 옅은 색 바탕 */
export type GadgetCardLook = 'DEFAULT' | 'FLAT' | 'OUTLINE' | 'TINT';
export type GadgetMobileFold = 'NONE' | 'OPEN' | 'CLOSED';

/** 비었을 때 — `keep` 영역(제목·틀)을 남기는가 · `message` 안내를 보이는가 · `text` 안내 문구(비우면 종류별 기본 문구) */
export interface GadgetEmptyStyle {
    keep: boolean;
    message: boolean;
    text: string;
}

/**
 * 가젯 공통 꾸미기(`style`) — community 의 칸 중 공개 화면이 그리는 것만. `density`(줄 간격)는 아이로빗에 목록 밀도 보기 설정이 없어 뺐고,
 * `more`(「더보기」 설정)는 서버가 계산한 `Gadget.more` 만 쓰므로 `style` 에는 두지 않는다.
 */
export interface GadgetStyle {
    /** `pi-…` PrimeIcons 이름 또는 null */
    icon: string | null;
    headerStyle: GadgetHeaderStyle;
    titleSize: GadgetTitleSize;
    /** 색 값(프리셋 12색 이름 또는 `#rrggbb` — `UtilColor`). null 이면 자동(주 색상) */
    titleColor: string | null;
    subtitle: string;
    cardLook: GadgetCardLook;
    /** null 이면 `titleColor` 를 따른다 */
    cardColor: string | null;
    mobileFold: GadgetMobileFold;
    /** 카드 아래 보이는 여백(글자 끝~카드 끝, `useGadgetInk` 목표) — 좌우 여백과 같게 · 좁게 12px(처음 `NORMAL`, home-news-contract) */
    bottomSpace: 'NORMAL' | 'TIGHT';
    empty: GadgetEmptyStyle;
    /** 제목 아이콘 보이기 — null 이면 테마 기본(모든 테마 보이기 — `UtilGadget.titleIcon`) */
    iconShow: boolean | null;
    /** 아이콘 출처 — PrimeIcons(`icon`) · Tabler(`iconTabler`) · 올린 파일(`iconUpload`) */
    iconSource: GadgetIconSource;
    /** Tabler 아이콘 한 개 — 이름과 그림 조각(path) */
    iconTabler: GadgetTablerIcon | null;
    /** 올린 아이콘 — 공개 주소 · SVG 인가(SVG 는 색을 칠한다, PNG·WEBP 는 원래 색) */
    iconUpload: GadgetIconUpload | null;
    /** 아이콘 색 — null 이면 글자색 그대로(제목 색 · 옅은 네모면 그 색) */
    iconColor: string | null;
    /** 아이콘 바탕 — null 이면 테마 기본(아이로빗 옅은 네모, 그 밖 없음) */
    iconBg: GadgetIconBg | null;
}

export type GadgetIconSource = 'PRIME' | 'TABLER' | 'UPLOAD';
export type GadgetIconBg = 'NONE' | 'SOFT';

/** Tabler 아이콘의 path 하나(24×24 · 선 2 · 둥근 끝 — 공개 화면이 요소를 만들어 그린다) */
export interface GadgetTablerPath {
    d: string;
    fill?: 'currentColor' | 'none';
    stroke?: 'currentColor' | 'none';
    opacity?: string;
}

export interface GadgetTablerIcon {
    name: string;
    paths: GadgetTablerPath[];
}

export interface GadgetIconUpload {
    fileId: string;
    url: string;
    svg: boolean;
}

/**
 * 껍데기가 그릴 제목 아이콘(`UtilGadget.titleIcon` — 보이기·테마 기본을 푼 값). `prime` PrimeIcons 글꼴 · `tabler` path 조각 ·
 * `svg` 올린 SVG(모양만 따서 색을 칠한다 — CSS mask) · `image` 올린 PNG·WEBP(원래 색)
 */
export interface GadgetTitleIcon {
    kind: 'prime' | 'tabler' | 'svg' | 'image';
    /** `prime` 의 `pi-…` 이름 · `tabler` 의 이름 */
    name: string | null;
    paths: GadgetTablerPath[];
    url: string | null;
    bg: GadgetIconBg;
}

/** 서버가 계산한 「더보기」 — `label` 이 null 이면 화면의 기본 문구(「더보기」). 없으면 가젯이 null */
export interface GadgetMore {
    label: string | null;
    /** 이 사이트 안 경로 */
    to: string;
}

/**
 * 가젯 한 개. `config`·`data` 의 모양은 종류마다 다르다(아래 `*Config`·`*Data`, 읽는 곳은 `UtilGadget`).
 * `type` 은 string — 모르는 키도 받는다(그리지 않는다).
 */
export interface Gadget {
    id: string;
    type: string;
    /** 서버가 늘 채운다(기능 이름을 따르는 가젯은 그 이름으로) */
    title: string;
    /** 데스크톱(lg 이상)에서 그리는가 — 서버는 기기를 모르므로 화면이 폭에 따라 거른다 */
    desktop: boolean;
    mobile: boolean;
    /** 내용이 없는가(서버 판정) — `style.empty.keep` 이 꺼져 있을 때만 자리째 생략한다 */
    empty: boolean;
    /** 로그인한 사람만 보는 가젯을 로그인하지 않은 방문자가 볼 때 — `config` 는 `{}`·`data` 는 null·`more` 는 null. 머리·틀 + 로그인 안내만 그린다 */
    locked: boolean;
    /**
     * 이 사람에게 그리지 않는 가젯 — 서버 `GadgetView.hidden`(지금은 19금 전용 가젯을 성인이 아닌 사람이 볼 때만 true, 그때 `data` null · `empty` true). 화면은 자리째 뺀다.
     * 옛 응답·화면이 만든 가젯은 칸이 없다(false 로 본다)
     */
    hidden?: boolean;
    style: GadgetStyle;
    config: Record<string, unknown>;
    more: GadgetMore | null;
    data: unknown;
}

/** `GET /api/home/gadgets` 응답 */
export interface GadgetsResponse {
    /** 이 배치가 어느 사이트 테마의 것인가(`default`·`daum`·`irobit`·`naver`) — 화면은 지금 테마의 템플릿(겉모양)으로 그린다 */
    theme: string;
    /** 격자 배치 — 칸 수(12·24) + 가젯마다 `{ gadgetId, x, y, w, h }` + 모바일 순서 `mobileOrder`(가젯 ID 목록 | null). 배치에 자리가 없는 가젯은 화면이 맨 아래에 붙인다(`UtilHomeLayout.read`) */
    layout: HomeLayout;
    /** 가젯 목록(이 테마 배치에 놓인 것). 보이는 폭(`desktop`·`mobile`)은 가젯마다 */
    gadgets: Gadget[];
}

/* ────────────── 종류별 config (정규화한 모양 — `UtilGadget` 가 읽는다) ────────────── */

export type PostListSort = 'LATEST' | 'POPULAR' | 'COMMENTS' | 'VIEWS' | 'LIKES';
/** 줄 모양 — 헤드라인(제목 2줄 + 오른쪽 사진) · 순위(번호) · 기사(왼쪽 사진 + 말풍선 댓글 수) · 촘촘(한 줄) · 뉴스형 한 줄(`LINE` — [말머리 색 글자 3자 칸] 제목 댓글 수 …… [추천] [날짜], home-news-contract) */
export type PostListRowStyle = 'HEADLINE' | 'RANK' | 'ARTICLE' | 'COMPACT' | 'LINE';
export type PostListThumbnail = 'AUTO' | 'NONE' | 'RIGHT' | 'LEFT';
export type PostListMeta = 'BOARD' | 'PREFIX' | 'COMMENTS' | 'TIME' | 'AUTHOR' | 'LIKES';
/** 추천 표시(줄 정보 `LIKES` 를 켰을 때) — 글자 「추천 n」 · 엄지 아이콘 + 숫자 · 제목 앞 고정 폭 칸(`COMPACT`·`LINE` 만, 나머지 줄 모양은 `ICON` 처럼) */
export type PostListLikes = 'TEXT' | 'ICON' | 'LEAD';
/** 게시판 이름·로고 색 — 자동(게시판 표시색) · 고정 색 · 회색 */
export type GadgetBadgeMode = 'AUTO' | 'FIXED' | 'NEUTRAL';

export interface GadgetBadgeConfig {
    mode: GadgetBadgeMode;
    /** `FIXED` 일 때만 */
    color: string | null;
}

export interface PostListConfig {
    sort: PostListSort;
    rowStyle: PostListRowStyle;
    thumbnail: PostListThumbnail;
    meta: PostListMeta[];
    badge: GadgetBadgeConfig;
    /** 첫 글 — 없음 · 크게(큰 사진 + 제목) · 작은 사진 줄(왼쪽 작은 사진 + 제목 + 메타 — `LINE` 이면 본문 앞부분 `excerpt` 두 줄, home-news-contract) */
    lead: 'NONE' | 'HERO' | 'THUMB';
    columns: 1 | 2;
    /** 순위 번호 — `show` null 이면 줄 모양이 `RANK` 일 때만. `color` 는 1~3위 색(없으면 주 색상) */
    rank: { show: boolean | null; color: string | null };
    /** 0 이면 줄 모양에 따른다 */
    titleLines: 0 | 1 | 2;
    /** 최근 N시간 글에 NEW(0 끔) */
    newBadgeHours: number;
    /** 추천 N 이상에 HOT(0 끔) */
    hotBadgeLikes: number;
    dividers: boolean;
    /** 추천 표시 모양(처음 `TEXT`) */
    likes: PostListLikes;
    /** 두 줄 줄(`HEADLINE`·`ARTICLE`) 위아래 여백 — 보통 10px · 좁게 7px(처음 `NORMAL`) */
    rowSpacing: 'NORMAL' | 'TIGHT';
    /** 줄 사진 모양 — `WIDE` 16:10(처음) · `SQUARE` 정사각형(핫딜 목록처럼) */
    thumbShape: 'WIDE' | 'SQUARE';
    /** 말머리 자리 — `TITLE` 제목 앞(처음) · `META` 제목 아래 줄 정보 맨 앞(두 줄 줄만 — 한 줄 줄은 제목 앞 그대로) */
    prefixPlace: 'TITLE' | 'META';
    /** 말머리 모양 — `DEFAULT` 사이트 기본(`boardDisplay.listPrefixStyle`, 뉴스형 한 줄은 색 글자) · `OUTLINE` 테두리 칩(말머리 색 테두리 + 글자 — 줄 모양 모두, 처음 DEFAULT) */
    prefixShape: 'DEFAULT' | 'OUTLINE';
    /** 모바일(한 열) 쪽 넘기기 쪽 수 1~3 — 1 이면 끔(처음 1) */
    mobilePages: number;
    /** 모바일 한 쪽 글 수 3~10(처음 5) — 쪽 넘기기를 켰을 때만 */
    mobilePageSize: number;
    /** 게시판 필터가 비었는가(전체 게시판 — 투자 고지 판정 참고용) */
    allBoards: boolean;
    /** 전체 게시판(`boardScope: ALL`)에서 뺀 게시판 slug(20개까지 — 글은 서버가 빼서 준다, 화면은 쓰지 않음, home-news-contract) */
    excludeBoardIds: string[];
    /**
     * 태그 탭(post-tags-contract — 운영자가 고른 태그, 최대 8개, 차례대로) — 비면 탭 없음. 탭마다의 글은 공개 데이터 `tagged`(`UtilGadget.postTagged`).
     * 인기글 기간 탭(`periods`)과 함께면 태그 탭은 쓰지 않는다
     */
    tagTabs: string[];
    /** 말머리만 보기 — 말머리 이름 0~10개(각 1~20자). 비면 거르지 않는다. 글은 서버가 걸러서 준다(화면은 쓰지 않음) */
    prefixNames: string[];
}

export interface BoardCardsConfig {
    columns: 'AUTO' | 2 | 3;
    badge: GadgetBadgeConfig;
    /** 카드 머리(게시판 로고·이름)와 「게시판 가기」를 보이는가 — 끄면 가젯 제목·「더보기」만(게시판 하나짜리 카드 가젯에서 이름이 두 번 나오지 않게). 없으면 보인다 */
    cardHead: boolean;
    /** 카드마다 둥근 외곽선 — 없으면 끔(2026-11-06) */
    outline: boolean;
    /** 사진 없는 대표 글에도 사진 자리(「이미지 없음」) — 없으면 켬(카드끼리 모양이 같게, 2026-11-06 사용자) */
    leadPlaceholder: boolean;
    /** 줄 구분선(목록 줄 사이·카드 아래 줄) — 없으면 끔 */
    dividers: boolean;
}

export interface HighlightConfig {
    lead: 'NONE' | 'HERO';
    /** 사진을 보일 글 — 모두 · 맨 위 글만 · 없음 */
    thumbs: 'ALL' | 'FIRST' | 'NONE';
    /** 작성자(아바타·닉네임) 보이기 — 칸이 없으면 켬(끄면 날짜만, feed-debate-counts-contract) */
    showAuthor: boolean;
    /** 좁은 칸(카드 폭 40rem 미만, 큰 글 왼쪽 `heroSplit` 템플릿) 모양 — 기본(큰 글 위 · 사진 목록 아래) · 큰 글 + 글자 줄(`LIST`, home-news-contract). 처음 `DEFAULT` */
    narrow: 'DEFAULT' | 'LIST';
}

export interface QuickLinksConfig {
    shape: 'PILL' | 'TAB';
}

/* ────────────── 종류별 data ────────────── */

/** `POST_LIST` — 게시판·정렬·개수는 서버가 정해 준다(화면은 자르지 않는다) */
export interface PostListData {
    items: PostFeedRow[];
    /**
     * 인기글 기간 탭(`config.periodTabs`)의 기간별 순위 — `REALTIME`(실시간)·`YESTERDAY`(어제)·`WEEK`(이번 주). 가젯은 서버를 부르지 않으므로 세 기간을 한 번에 받는다.
     * 없으면 탭 없이 `items` 만 그린다. `items` 는 실시간과 같다(탭을 모르는 화면용).
     */
    periods?: Partial<Record<PopularPeriod, PostFeedRow[]>> | null;
}

/** `BOARD_CARDS` 카드 한 장 — 게시판 하나(대표 글 + 제목들). 글이 없는 게시판도 카드는 온다 */
export interface BoardCard {
    board: {
        slug: string;
        name: string;
        nameEn: string | null;
        /** 운영자가 고른 표시색(프리셋 이름) 또는 null(자동 — 순서로 정한 색) */
        color: string | null;
        /** 투자 고지 게시판(산업·주식) — 카드 아래에 고지 한 줄 */
        investmentNotice: boolean;
    };
    lead: PostFeedRow | null;
    items: PostFeedRow[];
}

export interface BoardCardsData {
    cards: BoardCard[];
}

/** `GALLERY` 한 칸 — 사진이 있는 정상 공개 글만 */
export interface GalleryItem {
    postId: string;
    title: string;
    thumbnailUrl: string | null;
    /** 움직이는 그림·영상 글 표시 */
    kind: 'GIF' | 'VIDEO' | null;
    board: { slug: string; name: string; nameEn: string | null };
    likeCount: number;
    createdAt: string;
    /** 말머리 이름(없으면 null) — 모바일 카드형 줄의 썸네일 왼쪽 위 뱃지. 옛 응답에는 칸이 없다 */
    prefix?: string | null;
}

export interface GalleryData {
    items: GalleryItem[];
}

/**
 * `HIGHLIGHT` 한 칸 — 운영자가 고른 글(관리자 하이라이트 `/api/admin/highlights`, `popular-highlight-contract.md`). 노출 중인 것만, 관리자 순서.
 * `title`·`summary`·`imageUrl` 은 운영자가 적은 노출 제목·요약·대표 이미지(없으면 글 제목·요약 없음·글 썸네일).
 */
export interface HomeHighlight {
    id: string;
    post: PostFeedRow;
    title: string | null;
    summary: string | null;
    imageUrl: string | null;
}

export interface HighlightData {
    picks: HomeHighlight[];
}

/** `GROUPS` — 인기 소모임(`GET /api/groups/trending` 과 같은 줄 모양을 가젯 개수만큼) */
export interface GroupsData {
    items: GroupRow[];
}

/**
 * `GROUP_BUY` — 모집 중인 공개 공구를 가젯 `sort` 차례(마감 이른 순 기본 · 새로 시작한 순 · 참여 많은 순)로 `count`(기본 5, 1~10)개. 줄은 회원 공구 목록(`GET /api/group-buys`)의 줄 그대로다.
 * 판매 스위치가 꺼져도 목록처럼 공구는 오고 `salesOpen: false` 다(화면이 「지금은 주문을 받지 않아요」를 덧붙인다).
 */
export interface GroupBuyData {
    items: GroupBuyListItem[];
    salesOpen: boolean;
}

/** `GROUP_BUY` 설정 `shape` — 한 장씩 넘기기(기본, 칸이 없으면 이것) · 여러 장 나란히(격자에서 최대 4장, 개수에 맞춰 칸을 나눔 — 알뜰구매 페이지) */
export type GroupBuyShape = 'CAROUSEL' | 'SPREAD';

/**
 * `HOT_DEALS` 설정(`hotdeal-contract.md` 「가젯 `HOT_DEALS` 설정」 — 공동구매 가젯 ⚙ 방식) — `boards` 핫딜 게시판 slug 목록(비우면 모든 핫딜 게시판) ·
 * `sort` 최신(기본)·인기·마감 임박 · `count` 1~10(기본 5) · `thumbnails` 줄 사진 보이기(기본 켬 — 끄면 제목 / 쇼핑몰·가격 두 줄만) · `newBadge` 새 글 N 보이기(기본 켬 — 기준 시간은 사이트 「새 글」 설정) ·
 * `adTop` 광고 핫딜 위에 보이기(기본 끔 — 켜면 핫딜 게시판 상단 광고 `HOTDEAL_TOP` 을 맨 위에 최대 2줄, 광고 줄도 `count` 에 든다 — 후보는 화면이 `useAdGadgets` 로 받는다). 화면은 그리기만 하고 줄은 서버가 이 설정대로 골라 `data` 에 싣는다.
 */
export interface HotDealsConfig {
    boards: string[];
    sort: DealSort;
    count: number;
    thumbnails: boolean;
    newBadge: boolean;
    adTop: boolean;
    /** 줄 날짜 보이기(기본 켬 — 가격 줄 오른쪽 끝, 광고 줄은 없음) */
    dates: boolean;
}

/**
 * `HOT_DEALS` — 진행 중인 핫딜(ACTIVE — 의심·종료·기간 지남 제외)·공개 글을 설정 차례로 `count` 개(`boards` 가 비면 모든 핫딜 게시판). 줄은 게시판이 섞인 글 줄(`PostFeedRow` + `deal`) — 핫딜 목록 줄과 같은 모양.
 * `more.to` 는 「핫딜 더 보기」가 갈 곳(`/boards/{slug}`), 없으면 null. 비면 `items` [] — 영역을 그리지 않는다(기본 꾸미기 `empty.keep` 꺼짐).
 */
export interface HotDealsData {
    items: PostFeedRow[];
    more: { to: string } | null;
}

/** `QUICK_LINKS` 한 항목 — `kind` 로 주소를 화면이 만든다(`UtilGadget.linkOf`). `BOARD` 의 `value` 는 게시판 slug, `PATH` 는 사이트 안 경로 */
export interface QuickLinkItem {
    label: string;
    kind: string;
    value: string | null;
}

export interface QuickLinksData {
    items: QuickLinkItem[];
}

/** `NOTICE_TEXT` — 운영자가 적은 평문(HTML 아님, 줄바꿈 가능) */
export interface NoticeTextData {
    text: string;
    format: 'PLAIN' | 'BULLETS';
}

/** `AI_VERIFY` 한 줄(질문·답변) — 목업 모양(서버 계약 아님). 상태는 미해결·해결됨, 오른쪽은 답 수(`answerCount`) */
export interface AiVerifyRow {
    id: string;
    status: QaStatus;
    title: string;
    answerCount: number;
}

/** 한 줄 토크 주제 칩 — 커뮤니티 · AI·로봇 · 주식(서버 `IROBIT_TALK` 가젯 `config.topics[].key`) */
export type IrobitTalkTopicKey = 'COMMUNITY' | 'AI_ROBOT' | 'STOCK';

/** 최근 답한 회원(겹치지 않게 최대 3) — 아바타 동그라미 */
export interface IrobitTalkAvatar {
    nickname: string;
    avatarUrl: string | null;
}

/** 최근 답 한 줄 — 본문은 서버가 앞 80자만 준다(금지어·차단 회원 가림은 서버 규칙대로) */
export interface IrobitTalkLatestComment {
    nickname: string;
    body: string;
    createdAt: string;
}

/** 주제 하나 — 그 주제에 묶인 게시판들에서 가장 최근 한 줄 토크 질문 글 */
export interface IrobitTalkTopic {
    key: IrobitTalkTopicKey;
    board: { slug: string; name: string; nameEn: string | null };
    /**
     * 질문 글. `avatarGroups` = 운영자가 질문에 붙인 「아바타 줄」(예: [청년 남·여] › [중년 남·여] › [노년 남·여]) — 묶음마다 그림 주소(해시 붙은 완전한 경로, 그대로 `<img src>`).
     * 질문 제목 줄 오른쪽에 보인다. 없으면 `[]`(관리자 저장 규칙: 묶음 1~4 · 묶음마다 1~3 · 합쳐 6 이하 — 화면은 넘치는 것을 버린다)
     */
    post: { id: string; title: string; createdAt: string; avatarGroups: string[][] };
    commentCount: number;
    recentAvatars: IrobitTalkAvatar[];
    latestComment: IrobitTalkLatestComment | null;
}

/**
 * `IROBIT_TALK` 가젯 `data`(irobit-talk-contract 「구현 계약」) — `initialTopic` = 가장 최근 글의 주제(처음 고른 칩). 질문 없는 주제는 `topics` 에서 빠진다.
 * 화면은 `UtilGadget.irobitTalk` 로 한 번 읽는다(모르는 주제·모자란 칸은 버린다 — 남는 것이 없으면 null)
 */
export interface IrobitTalkData {
    initialTopic: IrobitTalkTopicKey;
    topics: IrobitTalkTopic[];
}
