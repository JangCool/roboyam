import type { Ref } from 'vue';
import type { AdGadgetData, AdPlacement, HotdealGadgetAds } from '~/composables/ad/usePublicAds.types';
import type { Gadget, GadgetsResponse } from '~/composables/gadget/api/useGadgetApi.types';
import type { AdSenseUnitSpec } from '~/utils/util-adsense';
import UtilAd from '~/utils/util-ad';
import UtilAdFallback from '~/utils/util-ad-fallback';

/**
 * 광고 가젯(`AD`·`AD_TEXT_LINE`)에 후보를 채운다 — 받는 중이면 `ads = null`, 후보가 없으면 `empty = true`.
 * 서버는 광고 가젯의 `data` 를 null 로 보낸다(배너의 「광고가 없을 때」 풀린 값은 실을 수 있다 — `UtilAdFallback.read`). 가젯 호출은 `board` 를 넘기지 않는다(게시판 레이아웃 가젯도).
 * 애드센스: 배너 가젯(`AD`)의 장부 후보가 0건이고 그 배너 단위 ID 가 있으면 `data.adsense` 로 채우고 비었다고 하지 않는다.
 *   한 줄 광고 가젯(`AD_TEXT_LINE`)도 장부 후보가 0건이면 게시판 목록 한 줄과 같은 인피드 단위(`BOARD_LIST`) 하나로 채운다(2026-11-23 사용자 — 줄 수와 상관없이 하나, 장부가 1건이라도 있으면 넣지 않는다).
 *   게시판 레이아웃(`BOARD`)은 게시판 화면·글 보기가 알려 준 맥락이 19금·광고 숨김·소모임·비밀글이 아닐 때만(장부 가젯은 지금 규칙 그대로). 광고가 오지 않으면 그 가젯을 빈 것으로 본다(`markUnfilled`).
 * 핫딜 가젯(`HOT_DEALS`)이 「광고 핫딜 위에 보이기」(`adTop`)를 켰으면 핫딜 게시판 상단(`HOTDEAL_TOP`) 후보를 board 없이 받아 `data.topAds` 에 싣는다(`HotdealGadgetAds` — 고르기·그리기는 가젯).
 */
export function useAdGadgets(source: Readonly<Ref<GadgetsResponse | null>>, placement: Extract<AdPlacement, 'HOME' | 'PAGE' | 'BOARD'>): Readonly<Ref<GadgetsResponse | null>> {
    const ads = usePublicAds();
    const adsense = useAdSense();
    const route = useRoute();

    const types = computed(() => UtilAd.gadgetTypes(source.value?.gadgets ?? []));
    watch(
        () => types.value.join(','),
        () => {
            if (types.value.length) void ads.ensure(types.value);
        },
        { immediate: true },
    );

    /** 핫딜 가젯 「광고 핫딜 위에 보이기」 — 켠 가젯이 하나라도 있으면 핫딜 게시판 상단 후보를 게시판 없이 받는다(20초 사본) */
    const hotdealTop = computed(() => (source.value?.gadgets ?? []).some(UtilAd.wantsHotdealTop));
    watch(
        hotdealTop,
        (on) => {
            if (on) void ads.ensureHotdeal('', '');
        },
        { immediate: true },
    );

    /** 장부 후보를 받았는데 0건인 광고 가젯의 애드센스 단위 — 배너는 그 배너 단위, 한 줄 광고는 목록 한 줄 인피드. 받는 중·후보 있음·맥락 막힘·접힘이면 null */
    function adsenseOf(type: string, list: readonly unknown[] | undefined, key: string): AdSenseUnitSpec | null {
        if (!list || list.length > 0) return null;
        const place = UtilAd.isBanner(type) ? type : type === 'TEXT_LINE' ? 'BOARD_LIST' : null;
        if (!place) return null;
        if (placement === 'BOARD' && !adsense.contextAllows(route.path)) return null;
        if (adsense.isUnfilled(key)) return null;
        return adsense.unit(place);
    }

    /** 핫딜 가젯 — 서버 `data` 는 그대로 두고 광고 칸 `topAds` 만 덧붙인다(받는 중이면 `ads` null, 데이터가 없는 가젯은 그대로) */
    function fillHotdeal(gadget: Gadget): Gadget {
        if (!UtilAd.wantsHotdealTop(gadget) || typeof gadget.data !== 'object' || gadget.data === null || Array.isArray(gadget.data)) return gadget;
        const topAds: HotdealGadgetAds = { ads: ads.hotdealCandidates('', '') ?? null, placement };
        return { ...gadget, data: { ...(gadget.data as Record<string, unknown>), topAds } };
    }

    function fill(gadget: Gadget): Gadget {
        if (gadget.type === 'HOT_DEALS') return fillHotdeal(gadget);
        const type = UtilAd.gadgetSlotType(gadget);
        if (!type) return gadget;
        const list = ads.candidates(type);
        const adsenseKey = `${route.path}|${placement}|${gadget.id}`;
        const spec = adsenseOf(type, list, adsenseKey);
        // 배너 가젯 — 광고가 없을 때(숨기기·자리 비워 두기·대신 보일 내용)는 서버 응답(설정 + 서버 data)에서 읽어 함께 싣는다(ad-gadget-fallback-contract)
        const empty = gadget.type === 'AD' ? UtilAdFallback.read(gadget.config, gadget.data) : { whenEmpty: 'HIDE' as const, fallback: null };
        const data: AdGadgetData = { ads: list ?? null, placement, adsense: spec, adsenseKey, whenEmpty: empty.whenEmpty, fallback: empty.fallback };
        return { ...gadget, data, empty: list !== undefined && list.length === 0 && spec === null };
    }

    return computed(() => {
        const res = source.value;
        if (!res || !res.gadgets.some((g) => UtilAd.isGadgetKind(g.type) || UtilAd.wantsHotdealTop(g))) return res;
        return { ...res, gadgets: res.gadgets.map(fill) };
    });
}
