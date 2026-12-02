/**
 * 공개 사이트 정보 API(`GET /api/site/info`)가 주고받는 모양 — 서버 `SiteInfoResponse` 와 같다(`docs/features/site-settings-contract.md` 「공개 읽기 경로 구현 결과」).
 * 이 모양은 서버가 준 **원문**이다(이름·소개는 이스케이프하지 않았다) — 화면은 `UtilSiteInfo.fromResponse` 로 걸러 쓰고, 글자는 텍스트 보간(`{{ }}`)으로만 그린다.
 */
// 게시판 표시 기본값의 모양은 게시판 업무가 주인이다(타입만 가져온다)
import type { BoardDisplaySettings } from '~/composables/board/api/useBoardApi.types';
// 방문 수집 스위치의 모양은 방문 신호 레이어가 주인이다(타입만 가져온다)
import type { VisitCollectSwitch } from '#layers/analytics/utils/util-visit-signal';

/** 운영자가 올린 사이트 아이콘의 주소들 — 상대 주소(`/media/…`). `version` 은 내용이 바뀌면 바뀐다 */
export interface SiteIconResponse {
    version: string;
    favicon32: string;
    favicon48: string;
    appleTouch: string;
    icon192: string;
    icon512: string;
}

/** 관리자가 정한 표시 기본값 — 값 형태는 공유 레이어의 `DisplayValues` 와 같다(`H24`·`H12`, `YMD_DASH` 등). 설정 행이 없으면 처음 값(ko · Asia/Seoul · H24 · YMD_DASH) */
export interface SiteDisplayDefaultsResponse {
    language: string;
    zoneId: string;
    timeFormat: string;
    dateFormat: string;
}

/** `GET /api/site/info` 응답(비로그인) */
export interface SiteInfoResponse {
    /** 사이트 이름 — 설정 행이 없으면(설치 전) null */
    siteName: string | null;
    /** 한 줄 소개 — 없으면 null */
    tagline: string | null;
    /** 로고 ① 칸(`logos.koLight`)과 같은 값 — 하위 호환으로 남은 칸. `/media/…` 상대 주소이거나, SVG 로고면 큰 data URI(최대 약 133KB). 없으면 null */
    logoUrl: string | null;
    /**
     * 로고 4칸(언어 × 바탕 — `docs/features/site-logo-variants-contract.md`, 서버 V237) — 원본 칸만, 빈 칸 null(서버는 대신 채우지 않는다 — 대체 순서는 `UtilSiteLogo.resolve`).
     * 값 모양은 `logoUrl` 과 같다. 칸이 없는 옛 서버에는 없다(그러면 `logoUrl` 을 ① 로 본다).
     */
    logos?: { koLight: string | null; koDark: string | null; enLight: string | null; enDark: string | null } | null;
    /** 로고 그림에 사이트 이름이 들어 있음 — 켜져 있으면 로고 옆 이름 글자를 숨긴다. 기본 false, 옛 서버에는 없다 */
    logoNameIncluded?: boolean;
    /** 모바일 상단에서 로고 캐릭터 숨기기(menu-logo-side-contract) — 켜져 있으면 모바일 상단 바의 로고만 그림의 글자 부분(SVG #wordmark)을 보인다. 기본 false, 옛 서버에는 없다 */
    logoMobileTextOnly?: boolean;
    /**
     * 성별 규칙의 묶음(서버 V249 — `site-logo-library-contract.md`) — 기념일이 안 걸린 날이고 남성·여성 가운데 하나라도 묶음이 정해져 있을 때만 있다(아니면 칸 자체가 없다).
     * 위 `logos`·`logoNameIncluded`·`logoUrl` 은 오늘의 성별 무관 묶음(기념일이 걸리면 그 묶음, 아니면 평소 로고)이다. SVG 칸 주소는 `/api/site/logos/{칸}.svg?b=<묶음 id>&v=<지문>`.
     */
    genderLogos?: {
        male: { logos: { koLight: string | null; koDark: string | null; enLight: string | null; enDark: string | null }; nameIncluded: boolean } | null;
        female: { logos: { koLight: string | null; koDark: string | null; enLight: string | null; enDark: string | null }; nameIncluded: boolean } | null;
    } | null;
    /** 올린 아이콘이 없으면 null(기본 아이콘) */
    icon: SiteIconResponse | null;
    /** 링크 미리보기 이미지 — 서버가 `<head>` 에 직접 넣는다(화면은 쓰지 않는다) */
    ogImageUrl: string;
    displayDefaults: SiteDisplayDefaultsResponse;
    /** 공개 게시판 표시 기본값(날짜 표시 방식·새 글 기준) — 서버 `BoardDisplayView`. 옛 응답에는 없을 수 있다 */
    boardDisplay?: BoardDisplaySettings | null;
    /**
     * 방문 수집 스위치(`{ enabled, visits, rawEvents, referrers, flows }` — `docs/features/site-analytics-contract.md` 「API (확정)」 + 2단계 `environment`(켜졌으면 세션 첫 페이지 신호에 `env`)). 브라우저는 `enabled` 이고 하나라도 켜졌을 때만 방문 신호를 보낸다.
     * 옛 응답에는 없다(없으면 보내지 않는다).
     */
    analytics?: VisitCollectSwitch | null;
    /** 운영 주체의 단계·연락 이메일(terms-operator-contract — 서버 `SiteOperatorPublicView`). 운영 주체 행이 없으면 개인 단계·이메일 null. 옛 응답에는 없다 */
    operator?: SiteOperatorPublicResponse | null;
    /** 사이트 소개(`GET /api/site/about`)가 있으면 true — 푸터 「사이트 소개」 링크를 보인다. 옛 응답에는 없다(없으면 숨김) */
    about?: boolean;
}

/** 운영 주체 단계 — 개인(사업자등록 전) · 개인사업자 · 법인 */
export type SiteOperatorStage = 'INDIVIDUAL' | 'SOLE_PROPRIETOR' | 'CORPORATION';

/** 푸터 안내 문구를 언제 보일까 — 개인 단계에서만(기본) · 늘(사업자 정보 표가 있어도) */
export type SiteFooterNoticeScope = 'INDIVIDUAL_ONLY' | 'ALWAYS';

/** 공개 사이트 정보의 운영 주체 — 푸터의 「문의 이메일」 한 줄(사업자 정보가 없을 때)과 푸터 안내 문구가 쓴다 */
export interface SiteOperatorPublicResponse {
    stage: SiteOperatorStage;
    /** 연락 이메일 — 아직 저장하지 않았으면 null */
    contactEmail: string | null;
    /** 푸터 안내 줄(관리자 운영 주체 화면에서 정한다, 최대 3줄) — 숨김이면 null. `{사이트}` 와 뒤 조사는 그대로 온다(푸터가 사이트 이름으로 바꾼다 — `UtilFooterNotice`) */
    footerNotice: string[] | null;
    /** 푸터 안내를 보일 때 */
    footerNoticeScope: SiteFooterNoticeScope;
    /** 푸터 「고객 지원」 끝의 「사업자 신청」 링크 보이기(관리자 운영 주체 화면, 기본 켬 — 칸이 없는 옛 서버도 켬) */
    footerBusinessApply: boolean;
}
