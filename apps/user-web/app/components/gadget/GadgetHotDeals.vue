<template>
    <!--
        핫딜 가젯(`HOT_DEALS` — `hotdeal-contract.md` 「가젯 `HOT_DEALS` 설정」) — 진행 중인 핫딜을 가격 줄 작은 목록으로(썸네일 · 배지 · 제목 · 몰 이름 · 할인율 · 딜가 · 정상가 · 배송비). 설정 `thumbnails` 를 끄면 사진 없이 두 줄, `newBadge` 를 끄면 새 글 N 없음(기준 시간은 사이트 「새 글」 설정).
        줄은 서버가 가젯 설정(`boards`·`sort`·`count`)대로 골라 `data.items` 에 싣는다(컴포넌트는 서버를 부르지 않는다). 줄 모양은 핫딜 목록 줄(`HotdealRowItem compact`)과 같다.
        「더보기」는 다른 가젯처럼 머리 오른쪽(사용자 2026-11-15 — 목록 아래 「핫딜 더 보기 →」 줄을 없애 가젯 높이를 줄였다). 갈 곳은 서버 `data.more.to` 가 있으면 그것,
          그다음 가젯 `more.to`(운영자 꾸미기), 둘 다 없으면 설정 게시판 첫 번째 → 비었으면(모든 핫딜 게시판) 첫 줄의 게시판. 이름은 운영자 `more.label`, 없으면 틀의 기본(「더보기」).
        비면 `GadgetFrame` 의 빈 상태(기본 꾸미기는 영역을 그리지 않는다). 격자 모양에서는 줄이 모자라도 `count` 줄이 다 찼을 때의 높이를 지킨다(보이지 않는 자리 줄, 빈 문구는 그 위에 겹침 — 사용자 2026-12-02). 마우스 올림 효과(설정 `hover`)는 줄에 옅은 바탕(`gadget-hover` — 줄 부품 뿌리 링크에 클래스로 넘긴다, `main.css`). 홈·가젯 페이지·게시판 레이아웃이 같이 쓴다.
    -->
    <GadgetFrame :gadget="frameGadget" :empty="gadget.empty || items.length === 0" empty-icon="pi pi-tag" :ghost="fillOn">
        <ul class="m-0 list-none divide-y divide-surface p-0" data-testid="home-hot-deals">
            <li v-for="row in fill.rows" :key="row.id" v-bind="UtilGadgetGhost.attrs(fill.ghosts.has(row))">
                <HotdealRowItem :row="row" :new-post-hours="newBadge ? display.newPostHours : 0" compact :thumb="thumbnails" class="gadget-hover" />
            </li>
            <!-- 줄이 하나도 없을 때의 자리 줄 — 좁은 핫딜 줄(`HotdealRowItem compact`)과 같은 상자(위아래 8px · 사진 48px · 제목 한 줄 · 몰 이름·가격 줄) -->
            <li v-for="n in blank" :key="`ghost-${n}`" v-bind="UtilGadgetGhost.attrs(true)">
                <div class="flex items-start gap-3 py-2">
                    <span v-if="thumbnails" class="block size-12 shrink-0 rounded-md bg-surface-100 dark:bg-surface-800" />
                    <div class="min-w-0 flex-1">
                        <p class="line-clamp-1 text-sm leading-snug">{{ UtilGadgetGhost.TEXT }}</p>
                        <p class="mt-1 flex min-w-0 flex-wrap items-baseline gap-x-2">
                            <span class="max-w-[10rem] truncate text-xs">{{ UtilGadgetGhost.SHORT }}</span>
                            <span class="inline-flex min-w-0 flex-wrap items-baseline gap-x-1.5 text-sm"><span class="font-bold">{{ UtilGadgetGhost.SHORT }}</span></span>
                        </p>
                    </div>
                </div>
            </li>
        </ul>
    </GadgetFrame>
</template>

<script setup lang="ts">
import type { Gadget } from '~/composables/gadget/api/useGadgetApi.types';
import UtilGadget from '~/utils/util-gadget';
import UtilGadgetGhost from '~/utils/util-gadget-ghost';

interface Props {
    gadget: Gadget;
}

const props = withDefaults(defineProps<Props>(), {});

const { display } = useBoardDisplay();
const items = computed(() => UtilGadget.hotDealItems(props.gadget.data));
/** 줄 사진 — 설정 `thumbnails`(기본 켬) */
const thumbnails = computed(() => UtilGadget.hotDealsConfig(props.gadget.config).thumbnails);
/** 새 글 N — 설정 `newBadge`(기본 켬) */
const newBadge = computed(() => UtilGadget.hotDealsConfig(props.gadget.config).newBadge);
/**
 * 꽉 찬 높이(사용자 2026-12-02) — 격자 모양이면 설정 `count` 만큼 줄이 다 찼을 때의 높이를 지킨다: 모자란 줄은 마지막 줄을 본뜬 보이지 않는 자리 줄(딜 사진·아바타는 비운다),
 * 하나도 없으면 같은 상자의 자리 줄 `count` 개 + 빈 문구는 그 위에 겹친다(`GadgetFrame` `ghost`). 한 열(모바일)은 그대로
 */
const fillOn = useGadgetFillRows();
const want = computed(() => UtilGadget.hotDealsConfig(props.gadget.config).count);
const fill = computed(() => UtilGadgetGhost.fill(items.value, want.value, fillOn.value && items.value.length > 0, UtilGadgetGhost.hotDeal));
const blank = computed(() => (fillOn.value && items.value.length === 0 ? want.value : 0));
/** 틀의 머리 「더보기」 — 갈 곳은 아래 `moreTo` */
const frameGadget = computed<Gadget>(() => ({ ...props.gadget, more: moreTo.value ? { to: moreTo.value, label: props.gadget.more?.label ?? null } : null }));
const moreTo = computed(() => {
    if (props.gadget.locked || items.value.length === 0) return '';
    const fromData = UtilGadget.hotDealsMoreTo(props.gadget.data);
    if (fromData) return fromData;
    if (props.gadget.more?.to) return props.gadget.more.to;
    const boards = UtilGadget.hotDealsConfig(props.gadget.config).boards;
    const slug = boards[0] ?? items.value[0]?.board.slug ?? '';
    return slug ? `/boards/${slug}` : '';
});
</script>
