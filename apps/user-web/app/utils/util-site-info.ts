import UtilDisplayValues from '#layers/display-time/utils/util-display-values';
import UtilVisitSignal from '#layers/analytics/utils/util-visit-signal';
import type { SiteIconResponse, SiteOperatorPublicResponse, SiteOperatorStage } from '~/composables/site/api/useSiteInfoApi.types';
import type { SiteGenderLogos, SiteInfo, SiteLogoBundleView } from '~/composables/site/useSiteInfo.types';
import type { BoardDisplaySettings } from '~/composables/board/api/useBoardApi.types';
import type { SiteGrade } from '~/composables/grade/api/useGradeApi.types';
import UtilGradeSprite from '~/utils/util-grade-sprite';
import UtilBoard from '~/utils/util-board';
import UtilColor from '~/utils/util-color';
import UtilSiteName from '~/utils/util-site-name';
import UtilSiteLogo, { type SiteLogoSet } from '~/utils/util-site-logo';

/**
 * 공개 사이트 정보(`GET /api/site/info`)의 순수 규칙 — 서버 응답에서 쓸 수 있는 칸만 걸러 낸다. 상태도 요청도 없다
 * (상태는 `useSiteInfo`, 서버 호출은 `useSiteInfoApi`).
 *
 * 서버가 준 이름·소개는 이스케이프하지 않은 **원문**이다. 화면은 텍스트 보간으로만 그리고(`v-html` 금지), 여기서는 서버 규칙(`SitePolicy`)과 같은 모양만 받는다.
 * 주소(`logoUrl`·아이콘)는 `<img src>`·`<link href>` 에 들어가므로 같은 출처의 상대 주소(`/media/…`)·`http(s)` 주소·이미지 data URI 만 받는다(`javascript:` 등은 버린다).
 */

/** 한 줄 소개 길이 상한 — 서버와 같다(0~100자) */
const TAGLINE_MAX_LENGTH = 100;

/** 주소 길이 상한 — SVG 로고의 data URI 는 최대 약 133KB 라 그보다 넉넉히 */
const URL_MAX_LENGTH = 200_000;

/** 로고 data URI 로 받는 그림 형식 — 서버는 SVG 만 이 모양으로 주지만 형식이 늘어도 그림이면 받는다 */
const IMAGE_DATA_URI = /^data:image\/(?:png|jpeg|gif|webp|svg\+xml);base64,[A-Za-z0-9+/=]+$/;

/** 운영 주체 연락 이메일 — 서버(관리자 저장 검사)와 같은 느슨한 모양 + `mailto:` 에 넣을 수 없는 글자(`<>"`) 제외 */
const CONTACT_EMAIL = /^[^\s@<>"]+@[^\s@<>"]+\.[^\s@<>"]+$/;
const CONTACT_EMAIL_MAX_LENGTH = 254;

/** 푸터 안내 문구 — 서버 상한(3줄 · 줄마다 120자)과 같다. 넘는 줄은 버리지 않고 자른다(화면이 망가지지 않게만) */
const FOOTER_NOTICE_LINES_MAX = 3;
const FOOTER_NOTICE_LINE_MAX = 120;

function isObject(value: unknown): value is Record<string, unknown> {
    return typeof value === 'object' && value !== null && !Array.isArray(value);
}

/** 주소 한 개 — 같은 출처 상대 주소(`/…`, `//` 제외) 또는 `http(s)://`. 아니면 null */
function plainUrl(value: unknown): string | null {
    if (typeof value !== 'string') return null;
    const url = value.trim();
    if (url === '' || url.length > URL_MAX_LENGTH || /[\u0000-\u001f\u007f\s]/.test(url)) return null;
    if (url.startsWith('/') && !url.startsWith('//')) return url;
    return /^https?:\/\/[^/]/i.test(url) ? url : null;
}

/** `<head>` 에 넣을 링크 한 개의 모양 — `useHead({ link })` 에 그대로 준다 */
export type SiteHeadLink = { rel: 'icon'; href: string; type: 'image/png'; sizes: string } | { rel: 'apple-touch-icon'; href: string; sizes: string } | { rel: 'manifest'; href: string };

export default class UtilSiteInfo {
    /** 사이트 정보를 담는 공유 상태(`useState`)의 키 — `undefined` 는 아직 안 물어봄, `null` 은 못 받음·쓸 수 없는 응답 */
    static readonly STATE_KEY = 'site-info';

    /**
     * 한 줄 소개로 쓸 수 있는 값인가 — 1~100자, `<`·`>`·제어 문자 없음(서버 `SitePolicy` 와 같다). 앞뒤 공백은 뗀다.
     * @param {unknown} value - 후보 값.
     * @returns {string | null} 앞뒤 공백을 뗀 소개. 없거나 쓸 수 없으면 null.
     */
    static cleanTagline(value: unknown): string | null {
        if (typeof value !== 'string') return null;
        const text = value.trim();
        if (text === '' || Array.from(text).length > TAGLINE_MAX_LENGTH) return null;
        // eslint-disable-next-line no-control-regex
        if (/[<>\u0000-\u001f\u007f]/.test(text)) return null;
        return text;
    }

    /**
     * 로고 주소로 쓸 수 있는 값인가 — 상대 주소·`http(s)` 주소 또는 이미지 data URI(SVG 로고).
     * @param {unknown} value - 후보 값.
     * @returns {string | null} 주소. 없거나 쓸 수 없으면 null.
     */
    static cleanLogoUrl(value: unknown): string | null {
        if (typeof value !== 'string') return null;
        const url = value.trim();
        if (url.length <= URL_MAX_LENGTH && IMAGE_DATA_URI.test(url)) return url;
        return plainUrl(url);
    }

    /**
     * 로고 4칸(`logos`)을 읽는다 — 칸마다 `cleanLogoUrl` 로 거르고, 쓸 수 없는 칸은 null. 서버 값 그대로이고 빈 칸을 기본 그림으로 채우지 않는다(대체 순서는 `UtilSiteLogo.resolve`).
     * @param {unknown} raw - 응답의 `logos`.
     * @param {unknown} legacyLogoUrl - 응답의 `logoUrl` — `logos` 칸이 없는 옛 서버면 이것을 ① 칸으로 본다.
     * @returns {SiteLogoSet} 4칸 값.
     */
    static cleanLogos(raw: unknown, legacyLogoUrl: unknown): SiteLogoSet {
        if (!isObject(raw)) return { ...UtilSiteLogo.EMPTY, koLight: UtilSiteInfo.cleanLogoUrl(legacyLogoUrl) };
        return {
            koLight: UtilSiteInfo.cleanLogoUrl(raw.koLight),
            koDark: UtilSiteInfo.cleanLogoUrl(raw.koDark),
            enLight: UtilSiteInfo.cleanLogoUrl(raw.enLight),
            enDark: UtilSiteInfo.cleanLogoUrl(raw.enDark),
        };
    }

    /**
     * 성별 규칙의 묶음(`genderLogos`)을 읽는다 — 쪽마다 4칸을 `cleanLogoUrl` 로 거르고 「이름 포함」은 `true` 만 켬. 쓸 그림이 한 칸도 없는 쪽은 null(평소 로고를 쓴다).
     * @param {unknown} raw - 응답의 `genderLogos`.
     * @returns {SiteGenderLogos | null} 걸러 낸 값. 칸이 없거나(기념일이 걸린 날·성별 규칙 없음·옛 서버) 두 쪽 모두 쓸 수 없으면 null.
     */
    static cleanGenderLogos(raw: unknown): SiteGenderLogos | null {
        if (!isObject(raw)) return null;
        const side = (value: unknown): SiteLogoBundleView | null => {
            if (!isObject(value) || !isObject(value.logos)) return null;
            const logos = UtilSiteInfo.cleanLogos(value.logos, null);
            if (!UtilSiteLogo.VARIANTS.some((variant) => logos[variant])) return null;
            return { logos, nameIncluded: value.nameIncluded === true };
        };
        const male = side(raw.male);
        const female = side(raw.female);
        return male || female ? { male, female } : null;
    }

    /**
     * 아이콘 주소 묶음을 읽는다 — 여섯 주소가 모두 쓸 수 있어야 한다(하나라도 깨졌으면 올린 아이콘이 없는 것으로 본다).
     * @param {unknown} raw - 응답의 `icon`.
     * @returns {SiteIconResponse | null} 아이콘. 없거나 깨졌으면 null.
     */
    static cleanIcon(raw: unknown): SiteIconResponse | null {
        if (!isObject(raw)) return null;
        const version = typeof raw.version === 'string' ? raw.version.trim() : '';
        const favicon32 = plainUrl(raw.favicon32);
        const favicon48 = plainUrl(raw.favicon48);
        const appleTouch = plainUrl(raw.appleTouch);
        const icon192 = plainUrl(raw.icon192);
        const icon512 = plainUrl(raw.icon512);
        if (!version || !favicon32 || !favicon48 || !appleTouch || !icon192 || !icon512) return null;
        return { version, favicon32, favicon48, appleTouch, icon192, icon512 };
    }

    /**
     * 서버 응답에서 화면이 쓸 칸만 꺼낸다.
     * @param {unknown} raw - `GET /api/site/info` 응답(`data`).
     * @returns {SiteInfo | null} 걸러 낸 정보. 응답이 객체가 아니면 null.
     */
    static fromResponse(raw: unknown): SiteInfo | null {
        if (!isObject(raw)) return null;
        return {
            siteName: UtilSiteName.clean(raw.siteName),
            tagline: UtilSiteInfo.cleanTagline(raw.tagline),
            logoUrl: UtilSiteInfo.cleanLogoUrl(raw.logoUrl),
            logos: UtilSiteInfo.cleanLogos(raw.logos, raw.logoUrl),
            // 「이름 포함」 — `true` 만 켬(칸이 없는 옛 서버·다른 값은 이름 글자를 보인다)
            logoNameIncluded: raw.logoNameIncluded === true,
            // 모바일 상단에서 로고 캐릭터 숨기기 — `true` 만 켬(옛 서버·다른 값은 로고 전체)
            logoMobileTextOnly: raw.logoMobileTextOnly === true,
            genderLogos: UtilSiteInfo.cleanGenderLogos(raw.genderLogos),
            icon: UtilSiteInfo.cleanIcon(raw.icon),
            // 서버 값(`H24`·`YMD_DASH` 등)은 공유 레이어의 표시 값과 같은 이름이라 변환 없이 검사만 한다
            displayDefaults: UtilDisplayValues.sanitize(raw.displayDefaults),
            boardDisplay: UtilSiteInfo.cleanBoardDisplay(raw.boardDisplay),
            // 방문 수집 스위치 — 칸이 없거나 객체가 아니면 null(보내지 않는다). 읽기 규칙은 방문 신호 레이어가 가진다
            analytics: UtilVisitSignal.readSwitch(raw.analytics),
            operator: UtilSiteInfo.cleanOperator(raw.operator),
            grades: UtilSiteInfo.cleanGrades(raw.grades),
            // 사이트 소개가 있는가 — `true` 만 켬(칸이 없는 옛 서버·다른 값은 숨김)
            about: raw.about === true,
        };
    }

    /**
     * 등급 목록(`grades` — grade-level-contract 5절) — 키·이름이 글자이고 서열이 1 이상 정수인 줄만, 서열 순. 도트가 11가지 중 하나가 아니면 서열의 기본 도트.
     * @param {unknown} raw - 서버가 준 `grades`.
     * @returns {SiteGrade[] | null} 걸러 낸 목록. 칸이 없거나 배열이 아니면(옛 서버) null.
     */
    static cleanGrades(raw: unknown): SiteGrade[] | null {
        if (!Array.isArray(raw)) return null;
        const out: SiteGrade[] = [];
        for (const item of raw) {
            if (!isObject(item)) continue;
            const key = typeof item.key === 'string' ? item.key.trim() : '';
            const label = typeof item.label === 'string' ? item.label.trim() : '';
            const level = item.level;
            if (!key || !label || typeof level !== 'number' || !Number.isInteger(level) || level < 1) continue;
            out.push({ key, label, level, sprite: UtilGradeSprite.isKey(item.sprite) ? item.sprite : UtilGradeSprite.defaultFor(level) });
        }
        return out.sort((a, b) => a.level - b.level);
    }

    /**
     * 운영 주체(`operator`) — 단계가 셋 중 하나가 아니면 개인으로 본다. 연락 이메일은 `mailto:` 에 들어가므로 이메일 모양(공백·`<>"` 없음, 254자 이하)만 받는다.
     * 푸터 안내 줄은 글자 줄만(앞뒤 공백 뗌, 빈 줄 버림, 3줄 · 줄마다 120자까지) — 남는 줄이 없거나 칸이 없으면(옛 서버) null(안내 숨김). 보이기가 `ALWAYS` 가 아니면 개인 단계에서만.
     * @param {unknown} raw - 서버가 준 `operator`.
     * @returns {SiteOperatorPublicResponse | null} 걸러 낸 값. 칸이 없거나 객체가 아니면 null.
     */
    static cleanOperator(raw: unknown): SiteOperatorPublicResponse | null {
        if (!isObject(raw)) return null;
        const stage: SiteOperatorStage = raw.stage === 'SOLE_PROPRIETOR' || raw.stage === 'CORPORATION' ? raw.stage : 'INDIVIDUAL';
        const email = typeof raw.contactEmail === 'string' ? raw.contactEmail.trim() : '';
        const contactEmail = email.length <= CONTACT_EMAIL_MAX_LENGTH && CONTACT_EMAIL.test(email) ? email : null;
        const lines = Array.isArray(raw.footerNotice)
            ? raw.footerNotice
                  .filter((line): line is string => typeof line === 'string')
                  .map((line) => Array.from(line.trim()).slice(0, FOOTER_NOTICE_LINE_MAX).join(''))
                  .filter((line) => line.length > 0)
                  .slice(0, FOOTER_NOTICE_LINES_MAX)
            : [];
        return { stage, contactEmail, footerNotice: lines.length ? lines : null, footerNoticeScope: raw.footerNoticeScope === 'ALWAYS' ? 'ALWAYS' : 'INDIVIDUAL_ONLY', footerBusinessApply: raw.footerBusinessApply !== false };
    }

    /**
     * 공개 게시판 표시 기본값(`boardDisplay`) — 날짜 표시 방식이 `STANDARD`·`RELATIVE` 가 아니면 `STANDARD`, 새 글 기준이 1~720시간 정수가 아니면 24, 목록 칩 위치가 셋 중 하나가 아니면(칸이 없는 옛 응답 포함) `ABOVE`, 목록 말머리 모양이 셋 중 하나가 아니면 `TEXT`,
     * 숫자 강조 기준이 0 이상 정수가 아니면 추천 10·조회 1000, 강조 색이 `#rrggbb` 가 아니면 `#e5484d`, 비회원 댓글 지연 안내가 `LOGIN` 이 아니면(칸이 없는 옛 응답 포함) `TIME`.
     * @param {unknown} raw - 서버가 준 `boardDisplay`.
     * @returns {BoardDisplaySettings | null} 걸러 낸 값. 칸이 없거나 객체가 아니면 null.
     */
    static cleanBoardDisplay(raw: unknown): BoardDisplaySettings | null {
        if (!isObject(raw)) return null;
        const hours = raw.newPostHours;
        return {
            dateDisplay: raw.dateDisplay === 'RELATIVE' ? 'RELATIVE' : 'STANDARD',
            newPostHours: typeof hours === 'number' && Number.isInteger(hours) && hours >= 1 && hours <= 720 ? hours : 24,
            listChipPosition: UtilBoard.chipPosition(raw.listChipPosition),
            listPrefixStyle: UtilBoard.prefixStyle(raw.listPrefixStyle),
            likeHighlight: UtilBoard.highlightThreshold(raw.likeHighlight, UtilBoard.LIKES_HIGHLIGHT),
            viewHighlight: UtilBoard.highlightThreshold(raw.viewHighlight, UtilBoard.VIEWS_HIGHLIGHT),
            highlightColor: UtilColor.isHex(raw.highlightColor) ? (raw.highlightColor as string).toLowerCase() : UtilBoard.HIGHLIGHT_COLOR,
            commentDelayNotice: raw.commentDelayNotice === 'LOGIN' ? 'LOGIN' : 'TIME',
            // 추천 이름 — 1~10자 글자만(옛 서버·빈 값·틀린 값이면 null = 기본 이름)
            likeLabel: typeof raw.likeLabel === 'string' && raw.likeLabel.trim().length >= 1 && raw.likeLabel.trim().length <= 10 ? raw.likeLabel.trim() : null,
        };
    }

    /**
     * **개발 서버 전용** 탭 아이콘·manifest 링크 — 운영에서는 서버가 `index.html` 의 `<head>` 를 채우므로 화면이 넣지 않는다(`app.vue` 가 `import.meta.dev` 일 때만 부른다).
     * @param {SiteInfo | null | undefined} info - 사이트 정보.
     * @returns {SiteHeadLink[]} 아이콘 링크 3개(32·48·180 `apple-touch-icon`)와 manifest 링크. 올린 아이콘이 없으면 빈 배열(기본 아이콘은 서버가 넣는다).
     */
    static devHeadLinks(info: SiteInfo | null | undefined): SiteHeadLink[] {
        const icon = info?.icon;
        if (!icon) return [];
        return [
            { rel: 'icon', type: 'image/png', sizes: '32x32', href: icon.favicon32 },
            { rel: 'icon', type: 'image/png', sizes: '48x48', href: icon.favicon48 },
            { rel: 'apple-touch-icon', sizes: '180x180', href: icon.appleTouch },
            { rel: 'manifest', href: '/manifest.webmanifest' },
        ];
    }
}
