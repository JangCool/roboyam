<template>
    <!--
        주식 페이지 시세 목록 줄(stock-page-contract) — 덩어리(묶음 또는 「관심 종목」)마다 머리(이름 · 실시간/기준일) + 줄(이름·보조 글 · 작은 선 · 값 · 등락률 · 별).
        해외 추정가 줄은 보조 글이 「해외 추정 · 종가 대비」(미국은 「NVDA · 해외 추정 · 달러」)다(거래소 체결가 아님 — 참고값). 추정가 묶음 머리는 기초 시장 상태(「장중」 초록 · 「장외 추정」 주황), 가격 튐을 거른 줄은 값 대신 「확인 중」. 작은 선은 최근 30칸 종가(꾸밈 — 화면 읽기 프로그램은 건너뛴다).
        줄은 단추 — 누르면(키보드 Enter·Space 도) 가운데 차트가 그 항목으로 바뀐다(`select`). 고른 줄은 옅은 바탕 + 왼쪽 주 색상 막대 + `aria-pressed`.
        별은 줄 단추와 따로 있는 단추(채움 = 관심에 있음, `aria-pressed`) — 누르면 `star` 를 알리고 담기·빼기는 부르는 쪽이 한다(비회원이면 로그인 안내).
        「관심 종목」 덩어리는 여러 묶음에서 온 줄이라 보조 글의 기준일은 줄마다 원래 묶음을 따른다.
        등락 색은 오름 빨강 · 내림 파랑(`price-up`·`price-down`, 늘 부호와 함께). 숫자는 고정 폭 숫자(tabular-nums).
    -->
    <div class="min-w-0">
        <section
            v-for="section in sections"
            :key="section.key"
            :aria-labelledby="`${uid}-${section.key}`"
            class="pt-2 first:pt-0"
            :class="folded && !section.rows.some((r) => mobileKeep!.has(r.quote.key)) ? 'max-md:hidden' : ''" :data-testid="`stock-group-${section.key}`">
            <div class="flex items-baseline justify-between gap-2 px-1 pb-1 pt-1.5 text-xs">
                <h2 :id="`${uid}-${section.key}`" class="m-0 text-xs font-bold text-muted-color">{{ section.group ? t(`stock.group.${section.group.key}`) : t('stock.watchTitle') }}</h2>
                <span v-if="section.group" class="inline-flex items-center gap-1 tabular-nums" :class="noteClass(section.group)" :data-testid="`stock-group-note-${section.key}`">
                    <span v-if="section.group.kind === 'LIVE'" class="size-1.5 rounded-full bg-current" aria-hidden="true" />
                    {{ UtilStockMessages.groupNote(t, section.group) }}
                </span>
                <span v-else class="tabular-nums text-muted-color">{{ t('stock.watchCount', { n: section.rows.length, max: UtilStock.WATCH_LIMIT }) }}</span>
            </div>
            <ul class="m-0 list-none p-0">
                <li v-for="{ quote, group } in section.rows" :key="quote.key" class="flex items-center" :class="folded && !mobileKeep!.has(quote.key) ? 'max-md:hidden' : ''">
                    <button
                        type="button"
                        class="relative flex min-w-0 flex-1 cursor-pointer items-center gap-2 rounded-lg py-1.5 pl-2 pr-1 text-left hover:bg-surface-100 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary dark:hover:bg-surface-800"
                        :class="quote.key === selected ? 'bg-surface-100 dark:bg-surface-800' : ''"
                        :aria-pressed="quote.key === selected"
                        :data-testid="`stock-quote-${quote.key}`"
                        @click="emit('select', quote.key)"
                    >
                        <span v-if="quote.key === selected" class="absolute inset-y-1.5 left-0 w-0.5 rounded-full bg-primary" aria-hidden="true" />
                        <span class="min-w-0 flex-1">
                            <span class="block truncate text-[0.8125rem] font-semibold text-color">{{ localizedName(quote.name, quote.nameEn) }}</span>
                            <span class="block truncate text-[0.6875rem] text-muted-color">{{ UtilStockMessages.quoteSub(t, quote, group) }}</span>
                        </span>
                        <svg v-if="quote.spark.length > 1" width="44" height="18" viewBox="0 0 60 24" class="shrink-0" :class="UtilStock.toneClass(quote.changePct)" aria-hidden="true">
                            <path :d="UtilStock.sparkPath(quote.spark)" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round" />
                        </svg>
                        <span v-if="quote.checking" class="w-[5.25rem] shrink-0 text-right text-xs font-semibold text-muted-color" :title="t('stock.checkingHint')" :data-testid="`stock-checking-${quote.key}`">
                            <i class="pi pi-hourglass mr-1 text-[0.625rem]" aria-hidden="true" />{{ t('stock.checking') }}
                        </span>
                        <span v-else class="w-[5.25rem] shrink-0 text-right tabular-nums">
                            <span class="block text-[0.8125rem] font-bold text-color">{{ UtilStock.value(quote.value, quote.decimals) }}</span>
                            <span class="block text-[0.6875rem] font-semibold" :class="UtilStock.toneClass(quote.changePct)">{{ UtilStock.pct(quote.changePct) }}</span>
                        </span>
                    </button>
                    <button
                        type="button"
                        class="grid size-7 shrink-0 cursor-pointer place-items-center rounded-md hover:bg-surface-100 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary dark:hover:bg-surface-800"
                        :class="watched.has(quote.key) ? 'text-amber-500 dark:text-amber-400' : 'text-surface-400 hover:text-color dark:text-surface-500'"
                        :aria-pressed="watched.has(quote.key)"
                        :aria-label="t('stock.watchStar', { name: localizedName(quote.name, quote.nameEn) })"
                        :data-testid="`stock-star-${quote.key}`"
                        @click="emit('star', quote.key)"
                    >
                        <i :class="watched.has(quote.key) ? 'pi pi-star-fill' : 'pi pi-star'" class="text-xs" aria-hidden="true" />
                    </button>
                </li>
            </ul>
        </section>
        <!-- 모바일 접기·펼치기(`mobileKeep` 이 있을 때만, md 이상은 늘 전부) -->
        <button
            v-if="mobileKeep && hiddenCount > 0"
            type="button"
            class="mt-1 flex w-full cursor-pointer items-center justify-center gap-1 rounded-lg border border-hairline py-2 text-[0.8125rem] font-semibold text-muted-color hover:text-color focus-visible:outline-2 focus-visible:outline-primary md:hidden"
            :aria-expanded="expanded"
            data-testid="stock-quote-more"
            @click="expanded = !expanded"
        >
            {{ expanded ? t('stock.showLess') : t('stock.showMore', { n: hiddenCount }) }}
            <i :class="expanded ? 'pi pi-chevron-up' : 'pi pi-chevron-down'" class="text-[0.625rem]" aria-hidden="true" />
        </button>
    </div>
</template>

<script setup lang="ts">
import type { StockBoardGroup } from '~/composables/stock/api/useStockApi.types';
import UtilStock, { type StockQuoteSection } from '~/utils/util-stock';
import UtilStockMessages from '~/utils/util-stock-messages';

interface Props {
    sections: StockQuoteSection[];
    /** 고른 항목 키 */
    selected: string;
    /** 관심에 담긴 키 */
    watched?: ReadonlySet<string>;
    /** 모바일에서 접어 둔 채 보일 키 — 나머지는 「더보기」를 눌러야 보인다. null 이면 늘 전부 */
    mobileKeep?: ReadonlySet<string> | null;
}

const props = withDefaults(defineProps<Props>(), { watched: () => new Set<string>(), mobileKeep: null });

/** 모바일에서 펼쳤나 */
const expanded = ref(false);
/** 지금 접혀 있나(모바일에서만 뜻이 있다) */
const folded = computed(() => !!props.mobileKeep && !expanded.value);
/** 접으면 숨는 줄 수 */
const hiddenCount = computed(() => (props.mobileKeep ? props.sections.reduce((n, s) => n + s.rows.filter((r) => !props.mobileKeep!.has(r.quote.key)).length, 0) : 0));

const emit = defineEmits<{ select: [key: string]; star: [key: string] }>();

const { t } = useI18n();
const { localizedName } = useLocalizedName();
const uid = useId();

/** 묶음 머리 글 색 — 장중·실시간 초록 · 장외 추정 주황 · 그 밖은 흐린 글 */
function noteClass(group: StockBoardGroup): string {
    if (group.session === 'CLOSED') return 'font-semibold text-amber-600 dark:text-amber-400';
    if (group.kind === 'LIVE') return 'font-semibold text-green-600 dark:text-green-400';
    return 'text-muted-color';
}
</script>
