import type { PublicAd } from '~/composables/ad/api/usePublicAdApi.types';
import type { AdSenseUnitSpec } from '~/utils/util-adsense';

/** 노출·클릭 집계의 `placement` */
export type AdPlacement = 'HOME' | 'PAGE' | 'BOARD' | 'POST_INLINE' | 'HOTDEAL_TOP' | 'HOTDEAL_CATEGORY' | 'WING_LEFT' | 'WING_RIGHT' | 'BOARD_LIST';

/**
 * 게시판 화면·글 보기가 알려 주는 날개 맥락 — 날개(`AdWings`)는 이 주소일 때 `board` 로 부르고, 소모임·광고 숨김·19금(옵션 꺼짐)이면 그리지 않는다.
 * 주소만으로는 소모임 글인지·숨김 게시판인지 모른다.
 */
export interface WingContext {
    path: string;
    /** 게시판 slug(`board=` 로 넘긴다) */
    board: string;
    adsHidden: boolean;
    /** 19금 게시판(`allowAdult`) 또는 19금 글(`post.adult`) */
    adult: boolean;
    group: boolean;
    /** 비밀글(`post.secret`) — 장부 광고는 보지 않고 애드센스만 뺀다(`UtilAdSense.contextBlocked`) */
    secret?: boolean;
}

/** 광고 가젯의 `data` — 서버가 비워 보내고 화면이 채운다(`useAdGadgets`) */
/**
 * 핫딜 가젯 「광고 핫딜 위에 보이기」(`HOT_DEALS` `adTop`)의 광고 — `useAdGadgets` 가 가젯 `data.topAds` 에 싣는다(서버 `data` 의 다른 칸은 그대로).
 * 후보는 핫딜 게시판 상단(`HOTDEAL_TOP`, `board` 없이 부른다), 노출·클릭 집계 `placement` 는 광고 가젯과 같다(홈 `HOME` · 가젯 페이지 `PAGE` · 게시판 레이아웃 `BOARD`).
 */
export interface HotdealGadgetAds {
    /** null = 받는 중 · [] = 없음(못 받음 포함) */
    ads: PublicAd[] | null;
    placement: AdPlacement;
}

export interface AdGadgetData {
    /** null = 받는 중(자리를 비율 틀로 잡는다) */
    ads: PublicAd[] | null;
    placement: AdPlacement;
    /** 장부 후보가 0건인 배너 가젯을 채울 애드센스 단위 — 없으면 null */
    adsense?: AdSenseUnitSpec | null;
    /** 광고가 오지 않았을 때 접은 표시 키(`useAdSense().markUnfilled`) */
    adsenseKey?: string;
    /** 배너 가젯(`AD`)에 보일 광고가 없을 때 — 읽은 값(`UtilAdFallback.read`, 대신 보일 내용을 못 그리면 HIDE). 없으면 HIDE */
    whenEmpty?: AdWhenEmpty;
    /** `whenEmpty: FALLBACK` 일 때 그릴 대신 보일 내용 — 그 밖에는 null */
    fallback?: AdFallback | null;
}

/** 배너 가젯(`AD`)에 보일 광고가 없을 때 — 숨기기(기본) · 자리 비워 두기 · 대신 보일 내용(ad-gadget-fallback-contract) */
export type AdWhenEmpty = 'HIDE' | 'KEEP' | 'FALLBACK';

/** 대신 보일 글 하나 — 서버가 고른 글(하이라이트에서 아직 안 보인 것 · 최신 공지) */
export interface AdFallbackPost {
    id: string;
    title: string;
    /** 대표 그림 — 없으면 null(상자 칸은 사진 자리 없이 제목만) */
    imageUrl: string | null;
}

/**
 * 대신 보일 내용(읽은 값) — 서버 응답의 모양은 `UtilAdFallback.read` 한 곳에서만 읽는다.
 *   · `ABOUT` 사이트 소개 배너(사이트 로고·이름·한 줄 소개 → `/about`) · `QUIET` 차분한 자리 채움 배너(흰 바탕 · 옅은 로봇·이름 · 누를 수 없음) · `IMAGE` 운영자가 올린 그림 + 누르면 갈 곳 ·
 *     `TEXT` 안내 문구(1~40자) + 누르면 갈 곳 · `POST` 서버가 고른 글 하나(`source` 하이라이트 · 공지)
 *   · `href` 는 사이트 안 경로(`/…`) 또는 `https://…` — null 이면 누를 수 없다
 */
export type AdFallback =
    | { kind: 'ABOUT' }
    | { kind: 'QUIET' }
    | { kind: 'IMAGE'; imageUrl: string; href: string | null }
    | { kind: 'TEXT'; text: string; href: string | null }
    | { kind: 'POST'; source: 'HIGHLIGHT' | 'NOTICE'; post: AdFallbackPost };
