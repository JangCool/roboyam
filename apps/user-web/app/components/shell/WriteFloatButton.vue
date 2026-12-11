<template>
    <!--
        떠 있는 글쓰기 단추 — 홈·게시판 목록·글 상세(셸의 `WriteFab`)·가젯 페이지(`/p/{key}`·`/tips`)가 같이 쓴다. 글쓰기를 보일지·어디로 갈지(`to`)는 쓰는 쪽이 정한다(사용자 결정 2026-11-05).
          · 넓은 화면(md 이상): 지금처럼 연필 단추 — 누르면 바로 `to`(쓸 수 없으면 단추 없음).
          · 좁은 화면(모바일, 사용자 2026-12-01 — 게시판 즐겨찾기 계약): 할 수 있는 일이 둘이면 「+」 단추(speed dial) — 누르면 「×」로 돌고 위로 「글쓰기」·「즐겨찾기 편집」이 쌓인다.
            모바일은 메뉴와 상관없이 같은 동작(사용자 결정 2026-12-03 — 글쓰기는 게시판을 골라서 쓰는 것): 로그인 회원(사업자 전용 계정 제외)이면 `to` 가 null 이어도(핫딜·공지처럼 그 게시판에 못 쓰거나
            가젯 페이지에서 글쓰기 단추를 껐어도) 글쓰기는 게시판을 고르는 `/write` 로 간다. 그 게시판에 쓸 수 있으면 지금처럼 `to`(`/write?board=slug`).
            보던 게시판(게시판 목록·글 상세)이 있으면 `/write?near=slug` — 글쓰기가 그 게시판이 든 메뉴 그룹의 첫 쓸 수 있는 게시판을 미리 고른다(사용자 2026-12-03).
            「즐겨찾기 편집」은 로그인 회원이고 모바일 메뉴가 「메뉴 + 즐겨찾기 두 줄」이며 담은 게시판·메뉴 링크 항목이 있을 때만 — 누르면 편집 시트(`AppSheet` + `BoardFavoriteEditList`).
            할 수 있는 일이 하나뿐이면 펼치지 않고 바로 한다(글쓰기만 = 연필로 이동, 즐겨찾기 편집만 = 별 단추로 시트). 둘 다 없으면 단추가 없다.
            펼친 동안 뒤를 살짝 어둡게 하고, 바깥 누르기·Esc·항목 고르기·주소 바뀜으로 닫힌다.
        스크롤해도 창 안에 그대로 보인다:
          · 세로: 넓은 화면은 창 세로 가운데. 모바일은 가운데보다 아래(창 높이 84% — 사용자 2026-12-11 「좀 더 아래로」·「조금 더 내려」·「살짝 더」·「더 내려」, 아래 구석까지는 내리지 않는다 — 댓글 [등록] 단추를 가린다, 사용자 결정 2026-11-05). 펼친 항목은 단추 위로 쌓인다.
          · 가로 — 넓은 화면(md 이상): 단추 가운데가 본문(`#main-content`) 오른쪽 끝 선 위.
            좁은 화면: 창 오른쪽에서 12px — 본문이 창 끝까지 닿아 선 위에 걸치면 절반이 창 밖으로 나간다.
        고정(`fixed`)은 바깥 상자가 맡는다 — PrimeVue 단추 자체는 `.p-button { position: relative }` 가 Tailwind 의 `fixed` 를 이긴다.
        본문 쪽 조상에 `transform` 이 생겨도 창 기준이 흔들리지 않게 Nuxt 의 `#teleports`(body 바로 아래)에 그린다.
    -->
    <Teleport v-if="mode !== 'none'" to="#teleports">
        <!-- 펼친 동안 뒤를 살짝 어둡게 — 누르면 닫힌다 -->
        <div v-if="dialOpen" class="fixed inset-0 z-30 bg-black/20" aria-hidden="true" data-testid="write-float-backdrop" @click="dialOpen = false" />
        <div class="fixed top-[84%] z-30 flex -translate-y-1/2 md:top-1/2" :style="{ right: `${right}px` }" data-testid="write-float" v-bind="$attrs">
            <!-- 펼친 항목 — 단추 바로 위에 쌓는 동그란 아이콘 단추. 이름은 펼친 동안 늘 왼쪽에 작은 말풍선으로(터치 화면엔 올려 보기가 없어 — 사용자 2026-12-01).
                 동그라미 가운데가 「+」 단추 가운데와 맞게 ul 의 오른쪽 여백 2px(44px 단추 − 40px 동그라미의 반) -->
            <ul v-if="dialOpen" :id="menuId" class="absolute bottom-full right-0.5 m-0 mb-3 flex list-none flex-col items-end gap-2.5 p-0" data-testid="write-float-menu">
                <!-- 즐겨찾기 편집이 위, 글쓰기가 「+」 바로 위(사용자 2026-12-11 「글쓰기를 밑에 즐겨찾기를 위로」) -->
                <li v-if="canEditFavorites" class="flex items-center gap-2">
                    <span :class="labelClass" aria-hidden="true">{{ t('menu.favEdit') }}</span>
                    <button type="button" :class="itemClass" :aria-label="t('menu.favEdit')" data-testid="write-float-favorites" @click="editFavorites">
                        <i class="pi pi-star-fill text-base text-amber-500" aria-hidden="true" />
                    </button>
                </li>
                <li v-if="canWrite" class="flex items-center gap-2">
                    <span :class="labelClass" aria-hidden="true">{{ t('shell.write') }}</span>
                    <button type="button" :class="itemClass" :aria-label="t('shell.write')" data-testid="write-float-write" @click="write">
                        <i class="pi pi-pencil text-base text-primary" aria-hidden="true" />
                    </button>
                </li>
            </ul>

            <!-- 펼치기 단추(「+」 → 펼치면 「×」) -->
            <Button
                v-if="mode === 'dial'"
                type="button"
                rounded
                :aria-label="dialOpen ? t('common.close') : t('shell.fabOpen')"
                :aria-expanded="dialOpen"
                :aria-controls="dialOpen ? menuId : undefined"
                class="size-11! shadow-lg"
                data-testid="write-float-button"
                @click="dialOpen = !dialOpen"
            >
                <i class="pi pi-plus text-base transition-transform duration-200" :class="dialOpen ? 'rotate-45' : ''" aria-hidden="true" />
            </Button>
            <!-- 할 수 있는 일이 하나 — 바로 한다 -->
            <Button
                v-else-if="mode === 'write'"
                v-tooltip.left="desktop ? t('shell.write') : undefined"
                type="button"
                icon="pi pi-pencil"
                rounded
                :aria-label="t('shell.write')"
                class="size-11! shadow-lg"
                data-testid="write-float-button"
                @click="write"
            />
            <Button v-else type="button" icon="pi pi-star-fill" rounded :aria-label="t('menu.favEdit')" class="size-11! shadow-lg" data-testid="write-float-button" @click="editFavorites" />
        </div>
    </Teleport>

    <!-- 즐겨찾기 편집 시트(모바일) — 처음 열 때 그린다 -->
    <AppSheet v-if="sheetUsed" v-model:visible="sheetOpen" :title="t('menu.favEdit')" :description="t('menu.favEditHint')">
        <BoardFavoriteEditList @done="sheetOpen = false" />
    </AppSheet>
</template>

<script setup lang="ts">
import type { RouteLocationRaw } from 'vue-router';
import UtilBusiness from '~/utils/util-business';

interface Props {
    /** 글쓰기로 갈 곳 — null 이면 여기서는 쓸 수 없다(넓은 화면은 연필 없음, 모바일 로그인 회원은 게시판 고르는 `/write` — 사용자 결정 2026-12-03) */
    to?: RouteLocationRaw | null;
}

const props = withDefaults(defineProps<Props>(), { to: null });

// 뿌리가 둘(떠 있는 단추 · 시트)이라 받은 속성(`data-testid` 등)은 단추 상자에 붙인다
defineOptions({ inheritAttrs: false });

const { t } = useI18n();
const route = useRoute();
const desktop = useIsDesktop();
const { isLoggedIn, user } = useAuth();
/** 모바일 메뉴가 「메뉴 + 즐겨찾기 두 줄」인가 — 아니면 모바일에 즐겨찾기 줄이 없어 편집도 두지 않는다 */
const { mobileMenuRows } = useMenuStyle();
const favorites = useBoardFavorites();
const menuId = useId();

/** 사업자 전용 계정(H-2)은 일반 게시판에 글을 쓸 수 없다 — 모바일 대체 글쓰기(`/write`)도 두지 않는다(`WriteFab` 과 같은 판정) */
const businessAccount = computed(() => UtilBusiness.isBusinessAccount(user.value?.role));
/** 지금 보는 게시판(게시판 목록·글 상세가 알리고 다른 화면에선 지운다) — 대체 글쓰기가 `?near=` 로 넘겨 그 게시판이 든 그룹의 첫 게시판을 미리 고르게 한다 */
const { slug: currentSlug } = useCurrentBoard();
/** 글쓰기 목적지 — 쓰는 쪽이 준 `to`, 없으면 모바일 로그인 회원(사업자 전용 제외)은 게시판 고르는 `/write`(사용자 결정 2026-12-03 — 모바일은 메뉴와 상관없이 같은 동작) */
const writeTarget = computed<RouteLocationRaw | null>(() => {
    if (props.to != null) return props.to;
    if (desktop.value || !isLoggedIn.value || businessAccount.value) return null;
    return currentSlug.value ? { path: '/write', query: { near: currentSlug.value } } : { path: '/write' };
});
const canWrite = computed(() => writeTarget.value !== null);
/** 즐겨찾기 편집 — 모바일 · 로그인 회원 · 즐겨찾기 줄이 있는 메뉴 · 담은 게시판이 있을 때(없으면 편집할 것이 없어 숨긴다 — 담기는 게시판 제목 옆 ☆) */
const canEditFavorites = computed(() => !desktop.value && isLoggedIn.value && mobileMenuRows.value && favorites.hasFavorites.value);

/** 단추 모양 — 둘 다면 펼치기(`dial`), 하나면 그 동작 바로, 없으면 단추 없음 */
const mode = computed<'dial' | 'write' | 'favorites' | 'none'>(() => {
    if (canWrite.value && canEditFavorites.value) return 'dial';
    if (canWrite.value) return 'write';
    if (canEditFavorites.value) return 'favorites';
    return 'none';
});

/** 펼침 */
const dialOpen = ref(false);
/** 편집 시트 — 한 번 연 뒤에는 닫는 애니메이션을 위해 그대로 둔다 */
const sheetOpen = ref(false);
const sheetUsed = ref(false);

const itemClass =
    'grid size-10 cursor-pointer place-items-center rounded-full bg-surface-0 shadow-lg focus-visible:outline-2 focus-visible:outline-primary dark:bg-surface-800';
/** 펼친 항목 이름 말풍선 — 툴팁과 같은 모양(진한 바탕·흰 글자)으로 늘 보인다 */
const labelClass = 'pointer-events-none whitespace-nowrap rounded-md bg-surface-800 px-2 py-1 text-xs font-medium text-white shadow-md dark:bg-surface-700';

function write(): void {
    dialOpen.value = false;
    const target = writeTarget.value;
    if (target !== null) void navigateTo(target);
}

function editFavorites(): void {
    dialOpen.value = false;
    sheetUsed.value = true;
    sheetOpen.value = true;
}

/** 단추 지름(px) — `size-11` */
const SIZE = 44;
/** 창 오른쪽 끝에서 최소한 띄울 거리(px) — 본문이 창 끝까지 닿을 때(모바일) */
const INSET = 12;
/** 창 오른쪽에서 단추 오른쪽 끝까지(px) — 단추 가운데가 본문 오른쪽 끝 선에 오도록. 그러면 창 밖으로 나가면 INSET */
const right = ref(INSET);

function place(): void {
    // `fixed` 의 right 는 세로 스크롤바를 뺀 폭(clientWidth) 기준이다 — innerWidth 로 재면 스크롤바만큼 어긋난다
    const width = document.documentElement.clientWidth;
    const main = document.getElementById('main-content');
    const edge = main ? main.getBoundingClientRect().right : width;
    right.value = Math.max(INSET, Math.round(width - edge - SIZE / 2));
}

/** Esc 로 닫는다(펼친 동안만) */
function onKeydown(event: KeyboardEvent): void {
    if (event.key === 'Escape' && dialOpen.value) dialOpen.value = false;
}

// 창 폭·본문 폭(메뉴 접기·테마 바뀜)이 바뀌면 다시 맞춘다
let observer: ResizeObserver | null = null;
onMounted(() => {
    place();
    window.addEventListener('resize', place, { passive: true });
    window.addEventListener('keydown', onKeydown);
    const main = document.getElementById('main-content');
    if (main) {
        observer = new ResizeObserver(place);
        observer.observe(main);
    }
});
onBeforeUnmount(() => {
    window.removeEventListener('resize', place);
    window.removeEventListener('keydown', onKeydown);
    observer?.disconnect();
});

// 다른 화면으로 가거나 펼칠 것이 없어지면(넓은 화면으로 바뀜·로그아웃) 닫는다
watch([() => route.fullPath, mode], () => (dialOpen.value = false));
</script>
