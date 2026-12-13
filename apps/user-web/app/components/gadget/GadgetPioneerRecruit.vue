<template>
    <!--
        개척자 모집 중 가젯(`PIONEER_RECRUIT` — pioneer-history-contract, 시안 06). 가젯 `data` 는 늘 null — 줄은 `GET /api/pioneers/recruiting?limit=` 을 브라우저에서 받는다(비회원도).
          · 격자(PC): 한 줄 띠 — 「게시판마다 처음 쓴 n명에게 칭호」 · 게시판 칩(색 점 · 이름 · 자리 점 ●●○) … 「외 n곳」. 넘치면 칩을 줄 끝에서 자른다
          · 한 열(모바일): 게시판마다 한 줄 — 색 점 · 이름 …… 자리 점 · 「남은 자리 n」(아무도 없으면 호박색 「첫 삽 비어 있음」)
        자리 점: 자리 주인 수만큼 호박색, 남은 자리는 점선. 줄을 누르면 그 게시판. 「더보기」는 운영자가 정한 것이 없으면 전체 게시판(`/boards`). 모집 중인 게시판이 없으면(기능 꺼짐 포함) 빈 안내.
    -->
    <GadgetFrame :gadget="frameGadget" empty-icon="pi pi-flag" :empty="state === 'ready' && items.length === 0">
        <div v-if="state === 'loading'" class="h-9 animate-pulse rounded bg-surface-200 dark:bg-surface-800" role="status" :aria-label="t('common.loading')" />
        <ul v-else-if="stacked" class="m-0 list-none p-0" data-testid="home-pioneer-recruit">
            <li class="pb-1.5 text-xs text-muted-color">{{ t('pioneer.gadgetLead') }}</li>
            <li v-for="item in items" :key="item.board.slug" class="border-b border-surface last:border-b-0">
                <NuxtLink :to="`/boards/${item.board.slug}`" class="gadget-hover flex min-h-11 items-center gap-2 rounded py-2 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary">
                    <span class="size-2 shrink-0 rounded-full bg-surface-400" :style="UtilBoard.dotStyle(item.board.color)" aria-hidden="true" />
                    <span class="min-w-0 flex-1 truncate text-[0.9375rem] font-semibold">{{ localizedName(item.board.name, null) }}</span>
                    <span class="inline-flex shrink-0 items-center gap-0.5" aria-hidden="true">
                        <span v-for="dot in dotsOf(item)" :key="dot.i" class="size-2.5 rounded-full" :class="dot.on ? 'bg-amber-400' : 'border border-dashed border-amber-500/70'" />
                    </span>
                    <span class="w-24 shrink-0 text-right text-xs" :class="item.holders === 0 ? 'font-bold text-amber-600 dark:text-[#fbbf24]' : 'text-muted-color'">
                        {{ item.holders === 0 ? t('pioneer.gadgetFirstOpen') : t('pioneer.openSlots', { n: item.openSlots }) }}
                    </span>
                </NuxtLink>
            </li>
        </ul>
        <div v-else class="flex min-w-0 items-center gap-3" data-testid="home-pioneer-recruit">
            <span class="shrink-0 text-xs text-muted-color">{{ t('pioneer.gadgetLead') }}</span>
            <ul class="m-0 flex min-w-0 flex-1 list-none flex-nowrap items-center gap-2 overflow-hidden p-0">
                <li v-for="item in items" :key="item.board.slug" class="shrink-0">
                    <NuxtLink
                        :to="`/boards/${item.board.slug}`"
                        class="gadget-hover inline-flex h-8 items-center gap-1.5 rounded-lg bg-surface-100 px-2.5 text-sm font-semibold focus-visible:outline-2 focus-visible:outline-primary dark:bg-surface-800/70"
                        :aria-label="t('pioneer.gadgetItemLabel', { board: item.board.name, n: item.openSlots })"
                    >
                        <span class="size-2 shrink-0 rounded-full bg-surface-400" :style="UtilBoard.dotStyle(item.board.color)" aria-hidden="true" />
                        <span class="whitespace-nowrap">{{ localizedName(item.board.name, null) }}</span>
                        <span class="inline-flex items-center gap-0.5" aria-hidden="true">
                            <span v-for="dot in dotsOf(item)" :key="dot.i" class="size-2 rounded-full" :class="dot.on ? 'bg-amber-400' : 'border border-dashed border-amber-500/70'" />
                        </span>
                    </NuxtLink>
                </li>
            </ul>
            <span v-if="restCount > 0" class="shrink-0 text-xs text-muted-color">{{ t('pioneer.gadgetRest', { n: restCount }) }}</span>
        </div>
    </GadgetFrame>
</template>

<script setup lang="ts">
import type { Gadget } from '~/composables/gadget/api/useGadgetApi.types';
import type { PioneerRecruitingItem } from '~/composables/pioneer/api/usePioneerApi.types';
import UtilBoard from '~/utils/util-board';

interface Props {
    gadget: Gadget;
}

const props = withDefaults(defineProps<Props>(), {});

/** 받는 줄 수 — 운영자 줄 수(`config.count`, 1~10)가 없으면 이 값(시안 06 — 5~6곳) */
const DEFAULT_LIMIT = 6;

const { t } = useI18n();
const { localizedName } = useLocalizedName();
const stacked = useGadgetStacked();
const api = usePioneerApi();

const limit = computed(() => {
    const n = (props.gadget.config as { count?: unknown } | null)?.count;
    return typeof n === 'number' && Number.isInteger(n) ? Math.min(10, Math.max(1, n)) : DEFAULT_LIMIT;
});

/** 틀의 「더보기」 — 운영자가 정한 것이 없으면 전체 게시판 */
const frameGadget = computed<Gadget>(() => ({ ...props.gadget, more: props.gadget.more ?? { to: '/boards', label: t('pioneer.gadgetAll') } }));

const state = ref<'loading' | 'ready'>('loading');
const items = ref<PioneerRecruitingItem[]>([]);
const total = ref<number | null>(null);
/** 「외 n곳」 — 서버가 전체 수를 주면 */
const restCount = computed(() => (total.value !== null ? Math.max(0, total.value - items.value.length) : 0));

/** 자리 점 — 자리 주인 수만큼 켜고 남은 자리는 점선(최대 3칸) */
function dotsOf(item: PioneerRecruitingItem): { i: number; on: boolean }[] {
    const slots = Math.min(3, Math.max(1, item.holders + item.openSlots));
    return Array.from({ length: slots }, (_, i) => ({ i, on: i < item.holders }));
}

async function load(): Promise<void> {
    try {
        const result = await api.recruiting(limit.value);
        items.value = result.items;
        total.value = result.total ?? null;
    } catch {
        items.value = [];
    } finally {
        state.value = 'ready';
    }
}
onMounted(() => void load());
</script>
