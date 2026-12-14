<template>
    <!--
        가젯 페이지 `/p/{key}`(사용자 결정 2026-10-29 — 홈처럼 가젯 격자로 꾸미는 페이지. 첫 페이지 「커뮤니티」 `/p/community`, 다음 「주제」).
        `GET /api/pages/{key}`가 준 머리(이름·설명·글쓰기 단추) + 지금 테마의 그 페이지 배치·가젯을 그린다:
          · 머리: 흰 카드에 이름 + 설명(묶음 메뉴 화면 공용 `PageTitleHead`, 2026-11-08), 운영자가 글쓰기 단추를 켰으면 오른쪽 아래 떠 있는 글쓰기 단추(`WriteFloatButton` — 누르면 바로 `/write?board=` 기준 폴더의 첫 게시판, 게시판이 없으면 `/write`)를 띄운다.
          · 아래: 지금 테마의 홈 템플릿(`UtilTheme.resolve(theme, 'home')` — 겉모양만)이 공통 격자 `GadgetGrid` 로 그린다. 가젯 부품·읽기(`UtilGadget.sanitize`)는 홈과 같다.
        메뉴 폴더의 「누르면 가는 곳」이 이 페이지를 가리킬 수 있다(관리자 메뉴 관리, 연결 유형 `GADGET_PAGE`) — 메뉴의 「지금 있는 곳」은 공개 메뉴 응답의 `path` 로 맞춘다.
        없는 페이지는 「찾을 수 없어요」. 응답에 보는 사람 몫이 섞여 캐시하지 않고, 로그인·로그아웃하면 다시 받는다. 맨 아래 투자 고지 띠는 붙이지 않는다(2026-11-06 사용자 — 산업·주식 카드의 고지 한 줄은 가젯에 그대로).
        **관리자 미리보기**(관리자 테마 화면 「레이아웃 › 페이지」의 iframe, `useAdminPreview`): 관리자가 보낸 저장 전 배치(`home`)·머리(`page`)를 덮어 그리고, 편집 중이면 격자에 손잡이가 얹힌다(홈과 같다).
    -->
    <div>
        <EmptyState v-if="status === 'missing'" :title="t('gadgetPage.notFoundTitle')" :description="t('gadgetPage.notFoundText')" icon="pi pi-compass" data-testid="gadget-page-missing">
            <Button type="button" :label="t('gadgetPage.goHome')" severity="secondary" @click="navigateTo('/')" />
        </EmptyState>

        <ErrorState v-else-if="status === 'error'" :title="t('gadgetPage.loadFailed')" :description="errorMessage" retry @retry="load" />

        <!-- 모바일은 본문 위 여백(셸 `main` 의 py-4)을 지워 설명 카드를 메뉴에 붙인다(사용자 2026-12-10 「위의 여백 없애 메뉴랑 붙여」).
             단, 공지 띠가 있으면 끌어올리지 않아 공지 띠와 떨어진다(사용자 2026-12-14 — 주식 시세 띠와 같은 방식, 공지 띠는 모바일에서 -mb-2 를 이미 당긴다).
             「PC 에서도 모바일 모양」 페이지는 폭은 그대로 다 쓰고 격자만 한 열(`stack` — 사용자 2026-12-11 「모바일하고 동일하게」·「폭은 데스크톱 폭 다 써야지」) -->
        <div
            v-else
            class="flex flex-col gap-(--gadget-gap) max-md:-mt-4 max-md:[body:has(.site-notice-bar)_&]:mt-0"
            :aria-busy="status === 'loading'"
            :data-mobile-look="mobileLook ? 'true' : undefined"
            data-cache-area="pages.layout"
        >
            <!-- 제목 머리 — 흰 카드에 이름 + 운영자가 적은 설명(묶음 메뉴 화면 공용 `PageTitleHead` — 팁·강좌·사용기와 같은 글자 크기·여백, 사용자 2026-11-08. 2026-11-05 의 「제목 숨김」을 바꿈).
                 가젯 ⚙ 「페이지 제목 카드에 넣기」를 켠 가젯이 있으면 그 가젯을 격자에서 빼 이 카드 안 굵은 밑줄 아래에 붙인다(팁·강좌·사용기처럼 제목과 첫 내용이 한 카드 — 사용자 2026-11-10).
                 가젯 모양(카드형·기본형)은 템플릿이 정하므로 머리는 템플릿의 `lead` 슬롯으로 넘겨 템플릿 안에서 그린다(불러오는 동안만 밖에서). -->
            <template v-if="!grid">
                <section v-if="head" class="gadget-card" data-headless>
                    <PageTitleHead :title="head.name" :description="head.description" title-testid="gadget-page-title" mobile-title-hidden />
                </section>
                <GadgetSkeleton />
            </template>
            <component :is="template" v-else :layout="grid.layout" :gadgets="grid.gadgets">
                <template v-if="head" #lead>
                    <!-- 모바일은 제목을 화면에서 빼고 설명글만(제목은 읽기 프로그램용으로만 — h1). 위 메뉴 줄이 이미 지금 페이지를 밝힌다(사용자 2026-12-10 「타이틀은 빼고 설명글은 나올 만하지」) -->
                    <section class="gadget-card" data-headless data-testid="gadget-page-head">
                        <PageTitleHead :title="head.name" :description="head.description" :divider="Boolean(headGadget)" title-testid="gadget-page-title" mobile-title-hidden />
                        <div v-if="headGadget" class="page-head-gadget mt-[0.9375rem]" data-testid="gadget-page-head-gadget">
                            <GadgetRenderer :gadget="headGadget" />
                        </div>
                    </section>
                </template>
            </component>

            <!-- 글쓰기 — 운영자가 켰을 때 떠 있는 단추(누르면 바로 글쓰기). 모바일 로그인 회원(사업자 전용 제외)은 꺼져 있어도 게시판 고르는 `/write` 로 같은 단추가 뜬다(`WriteFloatButton`, 사용자 결정 2026-12-03) -->
            <WriteFloatButton :to="head?.writeButton ? writeTarget : null" data-testid="gadget-page-write" />
        </div>
    </div>
</template>

<script setup lang="ts">
import type { Gadget, GadgetsResponse } from '~/composables/gadget/api/useGadgetApi.types';
import type { GadgetPageHead } from '~/composables/page/api/useGadgetPageApi.types';
import { ApiError } from '~/composables/common/useApiClient';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilGadget from '~/utils/util-gadget';
import UtilGadgetNewsCard from '~/utils/util-gadget-news-card';
import UtilTheme from '~/utils/util-theme';

const { t } = useI18n();
const route = useRoute();
const api = useGadgetPageApi();
const { user } = useAuth();
const { theme } = useTheme();
const { localizedName } = useLocalizedName();
const { ensureLoaded: ensureDisplay } = useBoardDisplay();
void ensureDisplay();

/** PC 에서도 모바일 모양(운영자가 페이지에 켠 것 — 받기 전엔 꺼짐). 아래 `raw` 가 정해지면 바뀐다 */
const mobileLook = ref(false);
// 이 방문에서 가젯들이 나눠 쓰는 것 — 폭(lg)·지금 시각. 모바일 모양 페이지는 넓은 화면이어도 좁은 화면으로 친다(모바일 노출·순서·카드)
const { wide } = provideGadgetShared(mobileLook);

const key = computed(() => String(route.params.key ?? ''));
/** 지금 테마의 홈 템플릿(없으면 기본 테마 것) — 가젯 페이지도 홈과 같은 겉모양 */
const template = computed(() => UtilTheme.resolve(theme.value, 'home'));

const status = ref<'loading' | 'ready' | 'error' | 'missing'>('loading');
const raw = ref<{ res: GadgetsResponse; head: GadgetPageHead; extra: Gadget[] } | null>(null);
const errorMessage = ref('');

const preview = useAdminPreview();

/** 그릴 머리 — 관리자 미리보기면 관리자의 저장 전 값 */
const head = computed(() => {
    const h = raw.value?.head;
    if (!h) return null;
    const p = preview.page.value;
    return p ? { name: p.name, description: p.description, writeButton: p.writeButton } : { name: localizedName(h.name, h.nameEn), description: h.description, writeButton: h.writeButton };
});
const writeBoard = computed(() => raw.value?.head.writeBoard ?? null);
/** 떠 있는 글쓰기 단추가 갈 곳 — 기준 폴더의 첫 게시판을 골라 둔 글쓰기(없으면 글쓰기 화면이 고르게 한다) */
const writeTarget = computed(() => (writeBoard.value ? { path: '/write', query: { board: writeBoard.value } } : { path: '/write' }));

/** 그릴 배치·가젯 — 관리자 미리보기면 관리자의 저장 전 구성을 덮는다 */
const data = computed(() => {
    const r = raw.value;
    if (!r) return null;
    return UtilGadget.sanitize(preview.home.value && preview.apply.value ? preview.apply.value.applyHome(r.res, preview.home.value, r.extra) : r.res);
});
const shown = useAdGadgets(data, 'PAGE');

/**
 * 제목 카드에 넣을 가젯 — ⚙ 「페이지 제목 카드에 넣기」를 켠 가젯 중 이 폭에서 보이는 첫 가젯(읽는 순서 y·x). 한 페이지에 하나(관리자 편집기가 하나만 켜게 한다 — 여럿이면 첫 것).
 * 관리자 미리보기 **편집 중**에는 넣지 않는다(격자 손잡이로 옮기고 ⚙ 를 열 수 있게 격자에 그대로 둔다).
 * 모바일(좁은 폭)에서 뉴스형 카드(`cardStyle`)를 켠 가젯도 넣지 않는다 — 한 열 차례(모바일 순서)대로 카드로 그린다(사용자 2026-12-10 「라운지 — 인기글은 최신글 밑으로」).
 */
const headGadget = computed(() => {
    const s = shown.value;
    if (!s || preview.editing.value) return null;
    const byId = new Map(s.gadgets.map((g) => [g.id, g]));
    const order = [...s.layout.items].sort((a, b) => a.y - b.y || a.x - b.x);
    for (const item of order) {
        const g = byId.get(item.gadgetId);
        if (g && UtilGadget.pageHeadOn(g.type, g.config) && UtilGadget.isVisible(g, wide.value) && (wide.value || !UtilGadgetNewsCard.on(g.config))) return g;
    }
    return null;
});
/** 격자에 그릴 배치·가젯 — 제목 카드에 넣은 가젯은 뺀다(자리는 아래 가젯이 당겨 메운다) */
const grid = computed(() => {
    const s = shown.value;
    const h = headGadget.value;
    if (!s || !h) return s;
    return { ...s, layout: { ...s.layout, items: s.layout.items.filter((i) => i.gadgetId !== h.id) }, gadgets: s.gadgets.filter((g) => g.id !== h.id) };
});

useSeoMeta({ title: () => head.value?.name ?? t('gadgetPage.loading') });

let seq = 0;
let abort: AbortController | null = null;

async function load(): Promise<void> {
    const mine = ++seq;
    abort?.abort();
    const controller = new AbortController();
    abort = controller;
    status.value = 'loading';
    try {
        const { res, extra } = await api.page(key.value, { signal: controller.signal, preview: preview.active.value });
        if (mine !== seq) return;
        const { page, ...rest } = res;
        if (!UtilGadget.sanitize(rest)) throw new Error('bad page response');
        raw.value = { res: rest, head: page, extra };
        mobileLook.value = page.mobileLook === true;
        status.value = 'ready';
    } catch (e) {
        if (mine !== seq) return;
        if (e instanceof ApiError && e.code === 'ABORTED') return;
        if (e instanceof ApiError && e.status === 404) {
            raw.value = null;
            mobileLook.value = false;
            status.value = 'missing';
            return;
        }
        errorMessage.value = UtilBoardMessages.of(t, e);
        status.value = 'error';
    }
}

// 들어올 때 · 다른 페이지로 갈 때 · 보는 사람이 바뀔 때(로그인·로그아웃) — 다시 받는 동안은 앞 화면을 그대로 둔다
watch([key, () => user.value?.id ?? null], () => void load(), { immediate: true });
// 관리자 미리보기 — 테마를 바꿔 보내면 다시 받는다(배치·머리는 받은 값 위에 덮어 그린다)
watch(theme, () => {
    if (preview.active.value) void load();
});
onBeforeUnmount(() => abort?.abort());
</script>
