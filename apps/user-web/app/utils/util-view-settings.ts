import type { CommentOrderSetting, DarkVariantSetting, TextScaleSetting, ThemeSetting, ViewSettings } from '~/composables/view/api/useViewSettingsApi.types';
import UtilMenuPosition from '~/utils/util-menu-position';

/**
 * 보기 설정의 순수 규칙 — 기본값·고를 수 있는 값·서버 응답 읽기·합치기·되돌리기·야간 모드 풀기·글자 크기 단계·기기별 글자 크기 고르기(community `UtilSettings`·`UtilDisplay` 중 쓰는 것).
 * 값 목록은 서버 후보 `ViewSettingsPolicy` 와 같다. 상태도 요청도 없다.
 */
export default class UtilViewSettings {
    /** 이 브라우저에 저장해 두는 열쇠 — 서버 값이 늦게 와도 첫 화면(야간 모드 깜빡임)을 막는다 */
    static readonly STORAGE_KEY = 'irobit:view-settings';

    static readonly THEMES: readonly ThemeSetting[] = ['AUTO', 'LIGHT', 'DARK'];
    static readonly TEXT_SCALES: readonly TextScaleSetting[] = [90, 95, 100, 105, 110, 115, 120, 125]; // 5 단위(사용자 2026-11-16 — 10 단위는 중간이 없이 크게 뛴다, shared V225)
    static readonly COMMENT_ORDERS: readonly CommentOrderSetting[] = ['OLDEST', 'LATEST'];
    /** 다크 종류 — 진하게(기본) · 부드럽게(회청색, 사용자 확정 2026-11-16 시안 A) */
    static readonly DARK_VARIANTS: readonly DarkVariantSetting[] = ['DEEP', 'SOFT'];

    /** 부드러운 다크일 때 `<html>` 에 거는 속성(`main.css` 「부드러운 다크」) — 진하게면 속성을 두지 않는다 */
    static readonly DARK_VARIANT_ATTR = 'data-dark-variant';

    /** 보기 설정 화면의 견본 두 칸(바탕 · 카드) — `main.css` 의 다크 값(아이로빗 테마 진한 다크 · 부드러운 다크)과 같게 둔다 */
    static readonly DARK_VARIANT_SWATCHES: Readonly<Record<DarkVariantSetting, { page: string; card: string }>> = Object.freeze({
        DEEP: { page: '#17181b', card: '#202125' },
        SOFT: { page: '#222e3d', card: '#2b3a4e' },
    });

    /** 기본값 — 야간 모드는 다크(사용자 2026-12-04 「다크모드를 기본으로」 — PC·휴대폰 모두, 서버 `MemberViewSettingEntity.DEFAULT_THEME`·`spa-loading-template.html` 과 같게) · 글자 크기는 PC·휴대폰 모두 100%(사용자 2026-12-12 — 그 전 휴대폰 110%, 서버 기본값·`main.css` 첫 화면 배율과 같게) */
    static readonly DEFAULTS: Readonly<ViewSettings> = Object.freeze({ theme: 'DARK', textScale: 100, textScaleMobile: 100, commentOrder: 'OLDEST', menuPosition: UtilMenuPosition.MEMBER_DEFAULT, titleBold: false, darkVariant: 'SOFT' });

    /** 칸 이름들 — 같은지 보기·되돌리기가 함께 쓴다 */
    static readonly KEYS = ['theme', 'textScale', 'textScaleMobile', 'commentOrder', 'menuPosition', 'titleBold', 'darkVariant'] as const;

    /** 글자 배율을 담는 CSS 변수 */
    static readonly TEXT_SCALE_VAR = '--text-scale';

    /**
     * 휴대폰 글자 크기를 쓰는 폭 — 셸이 모바일 모양(하단 탭·상단 탭)으로 바뀌는 Tailwind `md`(768px) 경계와 같다(`useIsDesktop` 의 반대). `main.css` 의 첫 화면 배율도 같은 경계다.
     */
    static readonly MOBILE_QUERY = '(max-width: 767.98px)';

    /** 기본값 사본 */
    static defaults(): ViewSettings {
        return { ...UtilViewSettings.DEFAULTS };
    }

    /**
     * 서버 응답·저장해 둔 값을 읽는다 — 모르는 값은 기본값.
     * @param {unknown} raw - 값.
     * @returns {ViewSettings} 설정.
     */
    static sanitize(raw: unknown): ViewSettings {
        const root = typeof raw === 'object' && raw !== null && !Array.isArray(raw) ? (raw as Record<string, unknown>) : {};
        const d = UtilViewSettings.DEFAULTS;
        return {
            theme: UtilViewSettings.THEMES.find((v) => v === root.theme) ?? d.theme,
            textScale: UtilViewSettings.TEXT_SCALES.find((v) => v === root.textScale) ?? d.textScale,
            // 옛 사본·옛 응답(칸이 없음)이면 휴대폰 기본값
            textScaleMobile: UtilViewSettings.TEXT_SCALES.find((v) => v === root.textScaleMobile) ?? d.textScaleMobile,
            commentOrder: UtilViewSettings.COMMENT_ORDERS.find((v) => v === root.commentOrder) ?? d.commentOrder,
            menuPosition: UtilMenuPosition.readMember(root.menuPosition),
            // 옛 사본·옛 응답(칸이 없음)이면 보통 굵기
            titleBold: root.titleBold === true,
            // 옛 사본·옛 응답(칸이 없음)이면 진하게
            darkVariant: UtilViewSettings.DARK_VARIANTS.find((v) => v === root.darkVariant) ?? d.darkVariant,
        };
    }

    /**
     * 저장해 둔 글(JSON)을 읽는다 — 없거나 깨졌으면 null.
     * @param {string | null} text - 저장된 글.
     * @returns {ViewSettings | null} 설정.
     */
    static parseStored(text: string | null): ViewSettings | null {
        if (!text) return null;
        try {
            return UtilViewSettings.sanitize(JSON.parse(text));
        } catch {
            return null;
        }
    }

    /**
     * 바꿀 칸만 덮는다.
     * @param {ViewSettings} base - 지금 값.
     * @param {Partial<ViewSettings>} partial - 바꿀 칸.
     * @returns {ViewSettings} 새 값.
     */
    static merge(base: ViewSettings, partial: Partial<ViewSettings>): ViewSettings {
        return UtilViewSettings.sanitize({ ...base, ...partial });
    }

    /** 모든 칸이 같은가 */
    static isSame(a: ViewSettings, b: ViewSettings): boolean {
        return UtilViewSettings.KEYS.every((key) => a[key] === b[key]);
    }

    /**
     * 저장 실패 뒤 — 이번에 바꾼 칸(`target` 이 `confirmed` 와 다른 칸)만 서버 확정 값으로 되돌린다. 그 사이 사용자가 또 바꾼 칸은 둔다.
     * @param {ViewSettings} current - 지금 화면 값.
     * @param {ViewSettings} target - 보내려던 값.
     * @param {ViewSettings} confirmed - 서버가 마지막으로 확정한 값.
     * @returns {ViewSettings} 되돌린 값.
     */
    static revert(current: ViewSettings, target: ViewSettings, confirmed: ViewSettings): ViewSettings {
        const out = { ...current };
        for (const key of UtilViewSettings.KEYS) {
            if (current[key] === target[key] && target[key] !== confirmed[key]) (out as Record<string, unknown>)[key] = confirmed[key];
        }
        return UtilViewSettings.sanitize(out);
    }

    /**
     * 야간 모드를 라이트·다크로 푼다 — `AUTO` 면 기기 설정.
     * @param {ThemeSetting} theme - 설정.
     * @param {boolean} systemDark - 기기가 다크인가.
     * @returns {'light' | 'dark'} `<html data-color-scheme>` 값.
     */
    static resolveScheme(theme: ThemeSetting, systemDark: boolean, mobile = false): 'light' | 'dark' {
        if (theme === 'DARK') return 'dark';
        if (theme === 'LIGHT') return 'light';
        // 자동(`AUTO`) — 휴대폰 폭(`MOBILE_QUERY`)은 기기 설정과 상관없이 라이트가 기본(사용자 결정 2026-11-12). 다크로 보려면 보기 설정·상단 달 단추로 직접 고른다
        if (mobile) return 'light';
        return systemDark ? 'dark' : 'light';
    }

    /**
     * `<html data-dark-variant>` 값 — 어두운 화면이고 부드럽게일 때만 `soft`, 아니면 null(속성을 지운다). 자동(`AUTO`)으로 어두워져도 같은 종류를 쓴다.
     * @param {'light' | 'dark'} scheme - 풀린 화면 모드(`resolveScheme`).
     * @param {DarkVariantSetting} variant - 다크 종류.
     * @returns {'soft' | null} 속성 값.
     */
    static darkVariantAttr(scheme: 'light' | 'dark', variant: DarkVariantSetting): 'soft' | null {
        return scheme === 'dark' && variant === 'SOFT' ? 'soft' : null;
    }

    /**
     * 지금 기기에 걸 글자 크기 — 휴대폰 폭이면 `textScaleMobile`, 아니면 `textScale`(PC).
     * @param {ViewSettings} settings - 설정.
     * @param {boolean} mobile - 휴대폰 폭인가(`MOBILE_QUERY`).
     * @returns {TextScaleSetting} 백분율.
     */
    static textScaleFor(settings: ViewSettings, mobile: boolean): TextScaleSetting {
        return mobile ? settings.textScaleMobile : settings.textScale;
    }

    /**
     * 글자 크기를 한 단 옮긴다 — 끝에서는 그대로.
     * @param {number} current - 지금 백분율.
     * @param {number} by - −1·+1.
     * @returns {TextScaleSetting} 새 값.
     */
    static stepTextScale(current: number, by: number): TextScaleSetting {
        const steps = UtilViewSettings.TEXT_SCALES as readonly number[];
        const at = steps.indexOf(current);
        const from = at < 0 ? steps.indexOf(UtilViewSettings.DEFAULTS.textScale) : at;
        return UtilViewSettings.TEXT_SCALES[Math.min(steps.length - 1, Math.max(0, from + by))]!;
    }

    /** 이 방향으로 더 옮길 수 있는가 */
    static canStepTextScale(current: number, by: number): boolean {
        return UtilViewSettings.stepTextScale(current, by) !== UtilViewSettings.stepTextScale(current, 0);
    }
}
