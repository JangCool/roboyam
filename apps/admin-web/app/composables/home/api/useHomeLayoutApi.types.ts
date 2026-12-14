/**
 * 관리자 홈 배치 API(`/api/admin/home-layouts/**`)가 주고받는 모양 — 서버 `HomeLayoutController`(site-theme-layout-contract 「API」).
 * 홈 배치는 **테마마다 따로** 둔다(템플릿 = 테마, 사용자 결정 2026-10-28). 배치 모양·고정값·계산은 공유 레이어 `@irobit/home-layout`(`UtilHomeLayout`) — 공개 홈(user-web)과 같은 값이다.
 * 범위는 **위치·크기·칸 수와 가젯 넣기·빼기** + 내용 설정(`config` — 공구의 개수·정렬 2026-10-29, 글 목록·갤러리·게시판 카드의 대상 게시판·개수·정렬은 가젯 페이지 때 넓혔다)이다.
 * 2026-10-30: ⚙ 설정 창이 8종 전부의 내용 설정 + 공통 설정(제목 · 꾸미기 `style` · 노출 `desktop`·`mobile`)을 고친다(gadget-page-contract 「가젯 설정」 — 서버 `HomeLayoutGadgetView`·`HomeLayoutSaveRequest`).
 * 새로 넣은 가젯은 서버가 종류별 처음 설정(테마 기본 꾸미기)으로 만든다. 가젯 페이지(`useGadgetPageApi`)의 배치도 같은 모양이다.
 * ⚠ ID 는 문자열(Snowflake). 화면에서 새로 넣은 가젯은 저장 전까지 `new-<n>`, 테마 기본 배치에서 다시 넣은 가젯은 기본 배치의 ID 를 쓴다(`seed-<n>` — 서버가 그 시드 설정으로, 모르는 ID 면 종류별 처음 값으로 새로 만든다).
 */
import type { HomeLayout } from '#layers/home-layout/utils/util-home-layout';

/** 가젯 종류 8종 + 광고 2종 + 핫딜(`HOT_DEALS` — 회원 핫딜 1차, user-web `GadgetKind` 와 같은 키, 서버 `GadgetKinds.HOT_DEALS`) + 포인트 게임 + 주식 띠(`STOCK_STRIP` — 서버 `GadgetKinds.STOCK_STRIP`) */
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
    | 'ADULT_POSTS'
    | 'POINT_GAMES'
    | 'STOCK_STRIP'
    // AI·로봇 연구소 2종(AI·로봇 일정 · AI 답 검증소 — 서버 `GadgetKinds.LAB_SCHEDULE`·`AI_VERIFY`, 내용 설정 없음)
    | 'LAB_SCHEDULE'
    | 'AI_VERIFY'
    // 개척자 모집 중(pioneer-history-contract — 서버 `GadgetKinds.PIONEER_RECRUIT`, 게시판 수 `count` 1~10)
    | 'PIONEER_RECRUIT'
    // 경제 일정(사용자 2026-12-14 — 서버 `GadgetKinds.ECONOMY_SCHEDULE`, 줄 수 `count` 1~5 · 가젯 유형)
    | 'ECONOMY_SCHEDULE'
    // IROBIT 한 줄 토크(irobit-talk-contract — 서버 `GadgetKinds.IROBIT_TALK`, 휴대폰·PC. 주제마다 볼 게시판 `topics`)
    | 'IROBIT_TALK'
    // 지금 채팅 중(irobit-talk-contract — 서버 `GadgetKinds.STOCK_CHAT`, PC 전용 · 내용 설정 없음)
    | 'STOCK_CHAT'
    | TipsGadgetKind;
/** 팁·강좌·사용기 `/tips` 의 가젯(시스템 페이지 TIPS 배치에서만 — 서버 `GadgetKinds`, tips-contract 「/tips 레이아웃 편집」) */
export type TipsGadgetKind = 'TIPS_HEADLINE' | 'TIPS_LATEST' | 'TIPS_POPULAR' | 'TIPS_TAGS';

/** IROBIT 한 줄 토크 가젯의 주제 키(칩 차례) — 관리자 화면 `IrobitTalkTopic` 과 같은 값 */
export type HomeIrobitTalkTopicKey = 'COMMUNITY' | 'AI_ROBOT' | 'STOCK';

/** IROBIT 한 줄 토크 가젯 config 의 주제 하나 — 그 칩이 볼 게시판들(게시판 ID — 서버는 long, 화면은 Snowflake 라 글자) */
export interface HomeIrobitTalkTopicConfig {
    key: HomeIrobitTalkTopicKey;
    boardIds: string[];
}

/** 가젯 유형 값(`config.cardStyle`) — 기본형 · 카드형(글·항목마다 카드) · 카드형(가젯 하나를 카드 한 장) */
export type GadgetCardStyle = 'BASIC' | 'EACH' | 'ONE';

/** 광고 일정표 유형(`AdType`) 중 배너 다섯 */
export type HomeAdBannerType = 'WIDE_BANNER' | 'STRIP_BANNER' | 'SQUARE_BANNER' | 'SMALL_BANNER' | 'HALF_BANNER';

/** 광고 배너 가젯(`AD`)에 걸린 광고가 없을 때 — 숨기기(기본 · 값 없는 옛 가젯도) · 자리 비워 두기 · 대신 보일 내용(ad-gadget-fallback-contract) */
export type AdWhenEmpty = 'HIDE' | 'KEEP' | 'FALLBACK';
/** 대신 보일 내용 종류 — 사이트 소개 배너(올릴 그림 없음) · 차분한 자리 채움 배너(올릴 그림 없음 · 누를 수 없음) · 그림 배너 · 안내 문구 · 글 하나(자동) */
export type AdFallbackKind = 'ABOUT' | 'QUIET' | 'IMAGE' | 'TEXT' | 'POST';
/** 글 하나(`POST`)를 고르는 곳 — 그 화면 하이라이트 곳에서 아직 안 보인 것 · 최신 공지 1개 */
export type AdFallbackSource = 'HIGHLIGHT' | 'NOTICE';

/**
 * 대신 보일 내용(`whenEmpty: FALLBACK` 일 때만 저장) — 종류마다 쓰는 칸만 보낸다(`UtilGadgetConfig.normalize`).
 *   · `IMAGE` `imageFileId`(파일 API 로 올린 그림) + `href` · `TEXT` `text`(1~40자) + `href` · `POST` `source` · `ABOUT`·`QUIET` 칸 없음
 *   · `href` 는 사이트 안 경로(`/…`) 또는 `https://…` — 비우면(null) 누를 수 없다
 *   · 관리자 응답이 저장된 그림의 주소(`imageUrl`)를 함께 주면 설정 창이 미리보기로만 쓴다(보내지 않는다 — 서버 결과에 맞춰 확인할 칸)
 */
export interface AdFallbackConfig {
    kind: AdFallbackKind;
    imageFileId?: string | null;
    href?: string | null;
    text?: string;
    source?: AdFallbackSource;
}

/** 공구 가젯 정렬 — 마감 임박 순(기본) · 새로 시작한 순 · 참여 많은 순(사용자 결정 2026-10-29) */
export type HomeGroupBuySort = 'DEADLINE' | 'NEWEST' | 'POPULAR';

/** 핫딜 가젯 정렬 — 최신(기본) · 인기 · 마감 임박(hotdeal-contract 「가젯 `HOT_DEALS` 설정」) */
export type HomeHotDealSort = 'LATEST' | 'POPULAR' | 'ENDING_SOON';

/** 글 목록 가젯 정렬 — 서버 `GadgetService` 가 읽는 값: 최신 · 인기(순위 스냅샷) · 조회 · 추천 · 댓글(셋은 이번 주 인기글 후보를 그 수로 다시 정렬) */
export type HomePostListSort = 'LATEST' | 'POPULAR' | 'VIEWS' | 'LIKES' | 'COMMENTS';

/**
 * 대상 게시판 — `ALL` 전체 게시판(최신글과 같은 범위, 홈의 처음 값) · `FOLDER` 이 페이지가 연결된 메뉴 폴더의 게시판 전체(가젯 페이지에서만 — 폴더에 게시판을 넣고 빼면 따라간다) ·
 * `PICK` 직접 고른 게시판(`boardIds` = 게시판 slug, 고른 차례). 사용자 결정 2026-10-29.
 * `BOARD` 지금 보는 게시판(게시판 레이아웃에서만 — 공개 화면이 그 게시판 slug 로 고른다, 게시판 레이아웃에서 새로 넣은 가젯의 처음 값. 2026-10-30).
 */
export type HomeBoardScope = 'ALL' | 'FOLDER' | 'PICK' | 'BOARD';

/** 글 목록 줄 모양 — 헤드라인(제목 2줄 + 오른쪽 사진) · 순위(번호) · 기사(왼쪽 사진) · 촘촘(한 줄) · 뉴스형 한 줄(`LINE`). user-web `PostListRowStyle` 과 같다 */
export type HomePostRowStyle = 'HEADLINE' | 'RANK' | 'ARTICLE' | 'COMPACT' | 'LINE';
/** 글 목록 맨 위 글 — 다른 글과 같게 · 크게 · 첫 글 작은 사진 줄 */
export type HomePostLead = 'NONE' | 'HERO' | 'THUMB';
/** 글 목록 추천 표시(줄 정보 `LIKES` 를 켰을 때) — 글자 · 엄지 아이콘 · 제목 앞 고정 칸(촘촘·뉴스형 한 줄만) */
export type HomePostLikes = 'TEXT' | 'ICON' | 'LEAD';
/** 글 목록 사진 자리 — 자동(줄 모양을 따름) · 없음 · 오른쪽 · 왼쪽 */
export type HomePostThumbnail = 'AUTO' | 'NONE' | 'RIGHT' | 'LEFT';
/** 글 줄에 보일 정보 — 게시판 · 말머리 · 댓글 수 · 시각 · 글쓴이 */
export type HomePostMeta = 'BOARD' | 'PREFIX' | 'COMMENTS' | 'TIME' | 'AUTHOR' | 'LIKES';
/** 바로가기 한 항목의 종류 — user-web `UtilGadget.linkOf` 가 주소를 만든다(`BOARD` 값 = 게시판 slug, `PATH` 값 = `/` 로 시작하는 사이트 안 경로) */
export type HomeQuickLinkKind = 'ALL' | 'POPULAR' | 'LATEST' | 'GROUPS' | 'GROUP_BUY' | 'BOARD' | 'PATH';

/** 바로가기 한 항목 */
export interface HomeQuickLink {
    /** 이름 1~12자 */
    label: string;
    kind: HomeQuickLinkKind;
    /** `BOARD` 면 게시판 slug, `PATH` 면 사이트 안 경로, 나머지는 null */
    value: string | null;
}

/**
 * 가젯 내용 설정(실제 화면의 ⚙ → 설정 창 「내용」) — 서버 JSON 그대로의 평평한 모양이고 종류마다 쓰는 칸만 채운다. 고칠 수 있는 칸·범위·처음 값은 `UtilGadgetConfig`.
 *   · `GROUP_BUY` `count`(1~10) · `sort`(HomeGroupBuySort) · `shape` CAROUSEL(기본)·SPREAD
 *   · `HOT_DEALS` `boards`(핫딜 게시판 slug, 비우면 전체) · `sort`(HomeHotDealSort) · `count`(1~10, 기본 5) — 진행 중만, 비면 영역을 그리지 않는다(hotdeal-contract)
 *   · `ADULT_POSTS`(19금 전용 가젯 — adult-board-contract) `boards`(성인 전용 게시판 slug, 비우면 모든 성인 전용 게시판) · `count`(1~30, 기본 10) — 목록형, 본인인증 성인에게만 그려진다(성인이 아니면 자리도 없다)
 *   · `POST_LIST` `boardScope`·`boardIds` · `count`(1~30) · `sort`(HomePostListSort) · `periodTabs`(인기일 때 실시간·어제·이번 주 탭)
 *       + `excludeBoardIds`(제외할 게시판 slug, 20개까지 — `boardScope` 가 `ALL` 일 때만 쓴다, 다른 범위면 무시) · `prefixNames`(말머리만 보기 — 말머리 이름 0~10개, 각 1~20자, 비면 거르지 않음)
 *       + 보기 모양 `rowStyle` · `columns` 1·2 · `thumbnail` · `titleLines` 0·1·2 · `lead` NONE·HERO·THUMB · `meta` · `dividers` · `newBadgeHours` 0~72 · `hotBadgeLikes` 0~1000
 *       · `likes` TEXT·ICON·LEAD(처음 TEXT) · `rowSpacing` NORMAL·TIGHT(처음 NORMAL) · `thumbShape` WIDE·SQUARE(처음 WIDE) · `prefixPlace` TITLE·META(처음 TITLE) · `prefixShape` DEFAULT·OUTLINE(처음 DEFAULT) · `mobilePages` 1~3(처음 1) · `mobilePageSize` 3~10(처음 5) — home-news-contract
 *   · `GALLERY` `boardScope`·`boardIds` · `count`(1~24)
 *   · `BOARD_CARDS` `boardScope`·`boardIds`(카드로 보일 게시판) · `perBoard`(카드마다 제목 수 1~10) · `cardHead`(카드 머리·「게시판 가기」 보이기, 기본 켬) + `columns` AUTO·2·3 · `outline`·`dividers`(카드 외곽선·줄 구분선, 기본 끔) · `leadPlaceholder`(사진 없는 대표 글에 「이미지 없음」 자리, 기본 켬)
 *   · `HIGHLIGHT` `count` 1~6 · `lead` HERO·NONE · `thumbs` ALL·FIRST·NONE · `showAuthor`(작성자 보이기, 기본 켬) · `narrow` DEFAULT·LIST(좁은 칸 모양, 처음 DEFAULT) / `GROUPS` `count` 1~6 /
 *     `QUICK_LINKS` `shape` PILL·TAB · `items`(12개까지) / `NOTICE_TEXT` `text`(0~300자) · `format` PLAIN·BULLETS
 *   · `AD` `adType`(HomeAdBannerType, 처음 값 WIDE_BANNER) · `whenEmpty`(HIDE·KEEP·FALLBACK, 처음 HIDE) · `fallback`(FALLBACK 일 때만 — `AdFallbackConfig`) / `AD_TEXT_LINE` `count` 1~5(처음 값 3) — 서버 칸 후보
 *   · `IROBIT_TALK` `topics`([{ key: COMMUNITY·AI_ROBOT·STOCK, boardIds }] — 주제마다 게시판 여러 개, 기본은 서버가 자유 · AI·로봇 · 개미 광장) / `STOCK_CHAT` 칸 없음(PC 전용)
 *   · 공통 `hover`(마우스 올림 효과, 기본 켬 — 항목이 있는 종류만: 안내 글·광고 2종 제외, ⚙ 「모양」 탭)
 *   · 공통 `cardStyle`(가젯 유형 BASIC·EACH·ONE, 처음 BASIC — 글 목록·하이라이트·갤러리·포인트 게임·소모임·핫딜만, ⚙ 「내용」 탭 맨 위. 모든 테마 — 카드형 모양은 지금 휴대폰 화면만 그린다. BASIC 을 보내면 서버가 키를 지운다)
 * 관리자 응답은 그 종류의 표 칸 전부(저장 값, 없으면 처음 값 — 서버 `GadgetConfigs.view`)를 준다. 게시판 본문(`BOARD_BODY`)은 null.
 */
export interface GadgetConfig {
    count?: number;
    sort?: HomeGroupBuySort | HomePostListSort | HomeHotDealSort;
    /** 핫딜 가젯의 핫딜 게시판 slug 목록(비우면 모든 핫딜 게시판 — hotdeal-contract) · 19금 전용 가젯의 성인 전용 게시판 slug 목록(비우면 모든 성인 전용 게시판) */
    boards?: string[];
    boardScope?: HomeBoardScope;
    boardIds?: string[];
    /** 글 목록 — 전체 게시판(`boardScope: ALL`)에서 뺄 게시판 slug 목록(20개까지, 다른 범위면 무시 — home-news-contract) */
    excludeBoardIds?: string[];
    periodTabs?: boolean;
    /** 글 목록 — 태그 탭(post-tags-contract — 최대 8개, 차례대로, 비우면 탭 없음). 인기글 기간 탭과 함께면 공개 화면은 태그 탭을 쓰지 않는다 */
    tagTabs?: string[];
    /** 글 목록 — 말머리만 보기: 말머리 이름 0~10개(각 1~20자). 대상 게시판들에서 이 이름의 말머리 글만, 비우면 거르지 않는다 */
    prefixNames?: string[];
    perBoard?: number;
    cardHead?: boolean;
    /** 게시판 카드 — 카드마다 둥근 외곽선(기본 끔) */
    outline?: boolean;
    /** 게시판 카드 — 사진 없는 대표 글에도 사진 자리(「이미지 없음」, 기본 켬) */
    leadPlaceholder?: boolean;
    /** 핫딜(`HOT_DEALS`) 줄 사진 보이기 — 기본 켬 */
    thumbnails?: boolean;
    /** 핫딜(`HOT_DEALS`) 새 글 N 보이기 — 기본 켬(기준 시간은 사이트 「새 글」 설정) */
    newBadge?: boolean;
    /** 핫딜(`HOT_DEALS`) 광고 핫딜 위에 보이기 — 기본 끔. 켜면 핫딜 게시판 상단 광고(`HOTDEAL_TOP`)를 맨 위에 최대 2줄(광고 줄도 `count` 에 든다) */
    adTop?: boolean;
    /** 핫딜(`HOT_DEALS`) 줄 날짜 보이기 — 기본 켬(가격 줄 오른쪽 끝) */
    dates?: boolean;
    rowStyle?: HomePostRowStyle;
    /** 글 목록 1·2 · 게시판 카드 `AUTO`·2·3 */
    columns?: number | 'AUTO';
    thumbnail?: HomePostThumbnail;
    titleLines?: 0 | 1 | 2;
    /** 글 목록 `HomePostLead` · 하이라이트 HERO·NONE */
    lead?: HomePostLead;
    meta?: HomePostMeta[];
    dividers?: boolean;
    newBadgeHours?: number;
    hotBadgeLikes?: number;
    /** 글 목록 — 추천 표시(처음 TEXT) */
    likes?: HomePostLikes;
    /** 글 목록 — 두 줄 줄(헤드라인·기사) 위아래 여백 보통 10px · 좁게 7px(처음 NORMAL) */
    rowSpacing?: 'NORMAL' | 'TIGHT';
    /** 글 목록 — 줄 사진 모양 16:10 · 정사각형(처음 WIDE) */
    thumbShape?: 'WIDE' | 'SQUARE';
    /** 글 목록 — 말머리 자리 제목 앞 · 아래 줄 정보 맨 앞(처음 TITLE, 두 줄 줄만) */
    prefixPlace?: 'TITLE' | 'META';
    /** 글 목록 — 말머리 모양 사이트 기본 · 테두리 칩(말머리 색 테두리 + 글자, 처음 DEFAULT — 서버 칸 후보) */
    prefixShape?: 'DEFAULT' | 'OUTLINE';
    /** 글 목록 — 모바일(한 열) 쪽 넘기기 쪽 수 1~3(1 = 끔) · 한 쪽 글 수 3~10(처음 5, 쪽 넘기기를 켰을 때만) */
    mobilePages?: number;
    mobilePageSize?: number;
    thumbs?: 'ALL' | 'FIRST' | 'NONE';
    /** 하이라이트 가젯이 보일 곳의 목록(`home` · `tips` · 가젯 페이지 키 — 서버 `GadgetConfigs`, 없거나 모양이 틀리면 home, tips-contract V161) */
    place?: string;
    /** 하이라이트 — 작성자(아바타·닉네임) 보이기(기본 켬, 끄면 날짜만 — feed-debate-counts-contract) */
    showAuthor?: boolean;
    /** 하이라이트 — 좁은 칸(40rem 미만) 모양: 기본(위아래) · 큰 글 + 글자 줄(처음 DEFAULT) */
    narrow?: 'DEFAULT' | 'LIST';
    /** 항목 마우스 올림 효과(기본 켬 — 글 줄·카드·바로가기에 옅은 바탕, 사진 카드는 제목 밑줄) */
    hover?: boolean;
    /** 가젯 유형 — 기본형(처음 값) · 카드형 글마다 · 카드형 한 장(카드형 모양은 지금 휴대폰 화면만) */
    cardStyle?: GadgetCardStyle;
    /** 가젯 페이지 제목 카드에 넣기(기본 끔 — 켜면 격자에서 빠지고 페이지 제목 아래 굵은 밑줄 뒤에 붙는다, 가젯 페이지만·한 페이지에 하나, 사용자 2026-11-10) */
    pageHead?: boolean;
    /** 바로가기 `PILL`·`TAB` · 공구(`GROUP_BUY`) `CAROUSEL`(한 장씩 넘기기, 기본)·`SPREAD`(여러 장 나란히, 최대 4장) */
    shape?: 'PILL' | 'TAB' | 'CAROUSEL' | 'SPREAD';
    items?: HomeQuickLink[];
    text?: string;
    format?: 'PLAIN' | 'BULLETS';
    adType?: HomeAdBannerType;
    /** 광고 배너(`AD`) — 광고가 없을 때(처음 HIDE) · 대신 보일 내용(FALLBACK 일 때만, ad-gadget-fallback-contract) */
    whenEmpty?: AdWhenEmpty;
    fallback?: AdFallbackConfig;
    /** 한 줄 광고 가젯 모양 — BAND 글 보기 한 줄 광고처럼(기본) · CARD 가젯 카드 */
    look?: 'BAND' | 'CARD';
    /** IROBIT 한 줄 토크(`IROBIT_TALK`) — 주제 셋(커뮤니티 · AI·로봇 · 주식) 각각 볼 게시판 ID 들. 게시판을 안 고른 주제의 칩은 홈에서 숨는다(irobit-talk-contract 「구현 계약」) */
    topics?: HomeIrobitTalkTopicConfig[];
}

/** 머리 모양 — 막대 · 밑줄 · 색 채움 · 장식 없음 · 머리 숨김 */
export type GadgetHeaderStyle = 'BAR' | 'UNDERLINE' | 'FILLED' | 'PLAIN' | 'HIDDEN';
/** 카드 모양 — 테마 카드 · 평평 · 테두리 강조 · 옅은 색 바탕 */
export type GadgetCardLook = 'DEFAULT' | 'FLAT' | 'OUTLINE' | 'TINT';
/** 모바일 접기 — 없음 · 펼친 채 · 접은 채 */
export type GadgetMobileFold = 'NONE' | 'OPEN' | 'CLOSED';
/** 카드 아래 여백 — 보통 · 좁게 */
export type GadgetBottomSpace = 'NORMAL' | 'TIGHT';

/**
 * 가젯 공통 꾸미기(⚙ 설정 창 「모양」·「노출」) — user-web `GadgetStyle`(공개 응답 `style`)과 같은 칸·값. 처음 값·범위·읽기는 `UtilGadgetStyle`.
 * 관리자 응답은 칸 전부(저장 값, 없으면 테마 기본 꾸미기 — 서버 `GadgetStyles.view`). 저장 때는 보낸 칸만 덮는다(`icon`·`titleColor`·`cardColor` 의 null 은 「없음·자동」으로 저장된다).
 */
export interface GadgetStyle {
    /** `pi-…` PrimeIcons 이름 또는 null(없음) */
    icon: string | null;
    headerStyle: GadgetHeaderStyle;
    titleSize: 'S' | 'M' | 'L';
    /** 프리셋 12색 이름 또는 `#rrggbb`. null 이면 자동(주 색상) */
    titleColor: string | null;
    /** 부제 0~40자 */
    subtitle: string;
    cardLook: GadgetCardLook;
    /** null 이면 제목 색을 따른다 */
    cardColor: string | null;
    mobileFold: GadgetMobileFold;
    /** 카드 아래 보이는 여백 — 보통(좌우 여백과 같게) · 좁게 12px(처음 NORMAL, home-news-contract) */
    bottomSpace: GadgetBottomSpace;
    /** 비었을 때 — 자리 남기기 · 안내 보이기 · 안내 문구(0~40자, 비우면 종류별 기본 문구) */
    empty: { keep: boolean; message: boolean; text: string };
    /** 제목 아이콘 보이기(테마 기본 — 아이로빗 끔, 그 밖 켬 — gadget-page-contract 「가젯 제목 아이콘」) */
    iconShow: boolean;
    /** 아이콘 출처 — PrimeIcons(`icon`) · Tabler Icons(`iconTabler`) · 직접 올리기(`iconUpload`) */
    iconSource: GadgetIconSource;
    /** Tabler 아이콘 한 개 — 이름 + 그림 조각(path). 공개 화면은 이 조각만 그린다 */
    iconTabler: GadgetTablerIcon | null;
    /** 올린 아이콘(`POST /api/admin/home-layouts/icons` 의 결과 — 저장 때 서버가 주소·SVG 여부를 다시 채운다) */
    iconUpload: GadgetIconUpload | null;
    /** 아이콘 색 — null 이면 글자색 그대로, 프리셋 12색 이름 또는 `#rrggbb`(PNG·WEBP 올린 아이콘은 칠하지 않는다) */
    iconColor: string | null;
    /** 아이콘 바탕 — 없음 · 옅은 네모(테마 기본 — 아이로빗 옅은 네모, 그 밖 없음) */
    iconBg: 'NONE' | 'SOFT';
}

export type GadgetIconSource = 'PRIME' | 'TABLER' | 'UPLOAD';

/** Tabler 아이콘 path 하나 */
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

/** 올린 아이콘 — `POST /api/admin/home-layouts/icons` 201 과 같은 모양 */
export interface GadgetIconUpload {
    fileId: string;
    /** 공개 주소(`/media/…`) */
    url: string;
    /** SVG 인가 — 그러면 색을 칠할 수 있다 */
    svg: boolean;
}

/** 배치 편집기가 보는 가젯 한 개 */
export interface HomeLayoutGadget {
    id: string;
    /** 종류 — 모르는 키도 받는다(편집기는 기본 아이콘으로 그린다) */
    type: string;
    /** 가젯 제목 1~40자 — ⚙ 설정 창 「모양」에서 고친다 */
    title: string;
    /** 데스크톱(lg 이상)에서 보이는가 — ⚙ 「노출」 */
    desktop: boolean;
    /** 모바일에서 보이는가 — ⚙ 「노출」(둘 다 끌 수 없다) */
    mobile: boolean;
    /**
     * 꾸미기 — 관리자 응답은 칸 전부(게시판 본문은 null). 화면에서 새로 넣은 가젯은 저장 전까지 없다(서버가 테마 기본 꾸미기로 만든다).
     * 저장 때 null 이면 그대로 둔다.
     */
    style?: GadgetStyle | null;
    /** 내용 설정 — 관리자 응답은 그 종류의 표 칸 전부(게시판 본문은 null). 저장 때 보낸 칸만 덮고 null 이면 그대로 */
    config?: GadgetConfig | null;
}

/** 배치 + 가젯 목록 */
export interface HomeLayoutBody {
    /**
     * 칸 수 + 가젯마다 자리 + 모바일 순서 `mobileOrder`(가젯 ID 목록 | null — home-news-contract 「모바일 순서」).
     * 저장 때 `mobileOrder` 에 새 가젯 임시 ID(`new-<n>`)를 그대로 실으면 서버가 실제 ID 로 바꾸고, 배치에 없는·겹친 ID 는 버린다. null = PC 배치에서 계산.
     */
    layout: HomeLayout;
    gadgets: HomeLayoutGadget[];
}

/** `GET /api/admin/home-layouts/{theme}` · `PUT` 응답 */
export interface HomeLayoutView extends HomeLayoutBody {
    theme: string;
    /** 마지막 저장 시각(UTC ISO) — 저장한 적 없으면(테마 기본 배치) null */
    updatedAt: string | null;
    /** 마지막으로 저장한 운영자 이름 */
    updatedBy: string | null;
}

/**
 * `PUT /api/admin/home-layouts/{theme}` 본문 — 가젯은 넣고 뺀 결과 전체(빠진 기존 가젯은 지운다). 가젯마다 `{ id, type, title, desktop, mobile, style, config }`.
 * 저장 가젯·시드 가젯은 `title`·`desktop`·`mobile` 을 보낸 값으로 바꾸고 `style`·`config` 는 보낸 칸만 덮는다(null 이면 그대로). 새 가젯(`new-<n>`)은 `type`·`title` 필수.
 * 400 `fields.gadgets[i].title|desktop|type|style.<칸>|config.<칸>|config.items[j].label|kind|value`(`i` = 보낸 가젯 차례).
 */
/**
 * `base`(2026-11-17, 관리자 QA F-1): 편집기가 배치를 받을 때의 `updatedAt`(저장한 적 없으면 null) — 그사이 다른 저장이 있으면 409 `LAYOUT_VERSION_CONFLICT`.
 * 본문이 「가젯 전체」라 낡은 화면이 저장하면 남이 넣은 가젯이 지워지기 때문이다. 가젯 페이지 배치·게시판 레이아웃 저장도 같다.
 */
export type LayoutSaveBase = { base?: { updatedAt: string | null } };
export type HomeLayoutSaveRequest = HomeLayoutBody & LayoutSaveBase;
