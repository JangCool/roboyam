<template>
    <!--
        채팅방 위 속보 알림(사용자 2026-12-14 「속보를 최대 3개까지 채팅방 상단에, 30초 유지, 클릭하면 채팅에 인용, 옵션으로 끄기」).
          · 대상: 뉴스 게시판 「속보」 태그 글(라이브 뉴스와 같은 목록 — 부르는 쪽이 1분마다 다시 받는다). 채팅에 들어올 때 이미 있던 속보는 띄우지 않고, 그 뒤 새로 올라온 것만.
          · 쌓기: 위에서부터 오래된 순 — 새 속보는 맨 아래(세 번째)에 붙고, 넷째가 오면 맨 위(가장 오래된 것)가 빠진다. 하나마다 30초 뒤 사라진다(아래 빨간 줄이 줄어든다).
            마우스를 올리거나 키보드로 들어가면 모두 멈춘다(읽는 중에 사라지지 않게 — 흔한 토스트 동작).
          · 누르면 그 글을 채팅 입력 줄에 인용으로 붙이고 그 알림은 닫는다. ✕ 로 닫기. 채팅 설정 「속보 알림」을 끄면 띄우지 않는다(`useStockChatPrefs`).
        모양: 어두운 유리 카드(라이트·다크 같음) · 왼쪽 빨간 「속보」 꼬리표(숨 쉬는 흰 점, 외신은 하늘색 「외신」) · 제목 두 줄 · 「n분 전 · 눌러서 채팅에 인용」.
        PrimeVue Toast 는 화면(body) 기준 고정 위치라 채팅 카드 안에 둘 수 없어, 같은 동작(최대 3개 · 시간 · 멈춤 · 닫기)을 카드 안 목록으로 그린다.
    -->
    <TransitionGroup v-if="enabled" tag="ol" name="breaking-toast" class="pointer-events-none absolute inset-x-2 top-2 z-20 m-0 flex list-none flex-col gap-1.5 p-0" :aria-label="t('stock.chatBreakingLabel')" aria-live="polite" data-testid="stock-chat-breaking">
        <li
            v-for="item in items"
            :key="item.post.id"
            class="breaking-toast pointer-events-auto relative overflow-hidden rounded-xl text-white ring-1 ring-white/10"
            :class="{ 'breaking-toast--paused': paused }"
            data-testid="stock-chat-breaking-item"
            @mouseenter="pause"
            @mouseleave="resume"
            @focusin="pause"
            @focusout="resume"
        >
            <button
                type="button"
                class="flex w-full cursor-pointer items-start gap-2.5 py-2 pl-2.5 pr-9 text-left focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-white/70"
                :aria-label="t('stock.chatBreakingQuote', { title: item.post.title })"
                @click="pick(item)"
            >
                <span class="mt-px inline-flex shrink-0 items-center gap-1 rounded-md px-1.5 py-[3px] text-[10px] font-extrabold leading-none tracking-wide" :class="item.world ? 'bg-sky-500' : 'bg-red-500'">
                    <span class="breaking-dot size-1.5 rounded-full bg-white" aria-hidden="true" />
                    {{ item.world ? t('stock.breakingChipWorld') : t('stock.breakingChip') }}
                </span>
                <span class="min-w-0 flex-1">
                    <span class="line-clamp-2 text-[13px] font-semibold leading-snug [overflow-wrap:anywhere]">{{ titleOf(item.post) }}</span>
                    <span class="mt-0.5 flex min-w-0 items-center gap-1 text-[11px] leading-4 text-white/55">
                        <time :datetime="item.post.createdAt" class="shrink-0">{{ time.ago(item.post.createdAt, now) }}</time>
                        <span aria-hidden="true">·</span>
                        <TablerIcon name="message-forward" class="size-3 shrink-0" />
                        <span class="truncate">{{ t('stock.chatBreakingHint') }}</span>
                    </span>
                </span>
            </button>
            <button
                type="button"
                class="absolute right-1 top-1 grid size-7 cursor-pointer place-items-center rounded-md text-white/45 hover:bg-white/10 hover:text-white focus-visible:outline-2 focus-visible:outline-white/70"
                :aria-label="t('stock.chatBreakingClose')"
                :title="t('stock.chatBreakingClose')"
                @click="dismiss(item.post.id)"
            >
                <i class="pi pi-times text-[11px]" aria-hidden="true" />
            </button>
            <span class="absolute inset-x-0 bottom-0 h-0.5 bg-white/10" aria-hidden="true">
                <span class="breaking-bar block h-full bg-red-500" :class="{ 'bg-sky-400!': item.world }" :style="{ animationDuration: `${UtilStock.CHAT_BREAKING_LIFE_MS}ms` }" />
            </span>
        </li>
    </TransitionGroup>
</template>

<script setup lang="ts">
import type { PostRow } from '~/composables/board/api/usePostApi.types';
import UtilStock from '~/utils/util-stock';

interface Props {
    /** 「속보」 태그 글(최신 순) — 아직 받지 못했으면 null(받은 첫 목록은 「이미 있던 것」으로 두고 띄우지 않는다) */
    posts: PostRow[] | null;
    /** 그중 외신(「외신」 태그) — 꼬리표를 하늘색 「외신」으로 */
    world?: PostRow[];
    /** 「n분 전」 기준 시각(ms) */
    now?: number;
}

const props = withDefaults(defineProps<Props>(), { world: () => [], now: () => Date.now() });
const emit = defineEmits<{ quote: [ref: string] }>();

const { t } = useI18n();
const time = useDisplayTime();
const { prefs } = useStockChatPrefs();
/** 채팅 설정 「속보 알림」 */
const enabled = computed(() => prefs.value.breakingToast);

interface Item {
    post: PostRow;
    world: boolean;
    /** 남은 시간(ms) — 멈췄다 다시 갈 때 이어서 */
    left: number;
    /** 지금 시계를 건 시각(ms) */
    startedAt: number;
    timer: ReturnType<typeof setTimeout> | null;
}

const items = ref<Item[]>([]);
const paused = ref(false);
/** 이미 본(띄웠거나 들어올 때 있던) 속보 ID */
const seen = new Set<string>();
let primed = false;

/** 제목 앞 「[속보]」·「속보:」 머리는 꼬리표와 겹쳐 뗀다 */
function titleOf(p: PostRow): string {
    return p.title.replace(/^\s*(?:\[\s*속보\s*\]|【\s*속보\s*】|속보\s*[:：])\s*/, '') || p.title;
}

function arm(item: Item): void {
    if (item.timer) clearTimeout(item.timer);
    item.startedAt = Date.now();
    item.timer = paused.value ? null : setTimeout(() => close(item.post.id), item.left);
}

function close(id: string): void {
    const at = items.value.findIndex((v) => v.post.id === id);
    if (at < 0) return;
    const [gone] = items.value.splice(at, 1);
    if (gone?.timer) clearTimeout(gone.timer);
    if (items.value.length === 0) paused.value = false;
}

function push(post: PostRow): void {
    const worldIds = new Set(props.world.map((p) => p.id));
    const item: Item = { post, world: worldIds.has(post.id), left: UtilStock.CHAT_BREAKING_LIFE_MS, startedAt: Date.now(), timer: null };
    items.value.push(item);
    arm(items.value[items.value.length - 1]!);
    // 넷째가 오면 가장 오래된(맨 위) 것부터 뺀다
    while (items.value.length > UtilStock.CHAT_BREAKING_MAX) close(items.value[0]!.post.id);
}

function pause(): void {
    if (paused.value) return;
    paused.value = true;
    const now = Date.now();
    for (const item of items.value) {
        if (item.timer) clearTimeout(item.timer);
        item.timer = null;
        item.left = Math.max(0, item.left - (now - item.startedAt));
    }
}

function resume(e: Event): void {
    // 목록 안에서 옮겨 다니는 초점·마우스는 그대로 멈춤
    const next = (e as FocusEvent | MouseEvent).relatedTarget as Node | null;
    if (next && (e.currentTarget as HTMLElement | null)?.parentElement?.contains(next)) return;
    if (!paused.value) return;
    paused.value = false;
    for (const item of items.value) arm(item);
}

/** 사람이 닫았다 — 누른 줄이 빠져 마우스가 떠나는 신호가 오지 않으니 멈춤을 푼다 */
function dismiss(id: string): void {
    close(id);
    if (!paused.value) return;
    paused.value = false;
    for (const item of items.value) arm(item);
}

function pick(item: Item): void {
    emit('quote', `post:${item.post.id}`);
    dismiss(item.post.id);
}

watch(
    () => props.posts,
    (list) => {
        if (!list) return;
        if (!primed) {
            primed = true;
            for (const p of list) seen.add(p.id);
            return;
        }
        const now = Date.now();
        const fresh = list
            .filter((p) => !seen.has(p.id))
            .filter((p) => now - Date.parse(p.createdAt) < UtilStock.CHAT_BREAKING_FRESH_MS)
            .sort((a, b) => a.createdAt.localeCompare(b.createdAt));
        for (const p of list) seen.add(p.id);
        if (!enabled.value) return;
        for (const p of fresh.slice(-UtilStock.CHAT_BREAKING_MAX)) push(p);
    },
    { immediate: true },
);

/** 설정에서 끄면 떠 있던 것도 닫는다 */
watch(enabled, (on) => {
    if (!on) for (const item of [...items.value]) close(item.post.id);
});

onBeforeUnmount(() => {
    for (const item of items.value) if (item.timer) clearTimeout(item.timer);
});
</script>

<style scoped>
/* 어두운 유리 카드 — 라이트·다크 같은 모양 */
.breaking-toast {
    background: color-mix(in srgb, #0b1220 90%, transparent);
    box-shadow:
        0 10px 28px -10px rgb(0 0 0 / 0.55),
        0 2px 6px -2px rgb(0 0 0 / 0.25);
    backdrop-filter: blur(10px) saturate(140%);
    -webkit-backdrop-filter: blur(10px) saturate(140%);
}
/* 남은 시간 줄 — 30초 동안 오른쪽에서 줄어든다, 멈추면 같이 멈춘다 */
.breaking-bar {
    transform-origin: left;
    animation-name: breaking-bar;
    animation-timing-function: linear;
    animation-fill-mode: forwards;
}
.breaking-toast--paused .breaking-bar,
.breaking-toast--paused .breaking-dot {
    animation-play-state: paused;
}
@keyframes breaking-bar {
    from {
        transform: scaleX(1);
    }
    to {
        transform: scaleX(0);
    }
}
/* 꼬리표 점 — 천천히 숨 쉰다 */
.breaking-dot {
    animation: breaking-dot 1.6s ease-in-out infinite;
}
@keyframes breaking-dot {
    50% {
        opacity: 0.35;
    }
}
/* 들어오기: 위에서 살짝 내려오며 · 나가기: 옅어지며 줄어든다 · 남은 것은 부드럽게 자리 옮김 */
.breaking-toast-enter-active {
    transition:
        opacity 0.22s ease-out,
        transform 0.22s ease-out;
}
.breaking-toast-leave-active {
    position: absolute;
    left: 0;
    right: 0;
    transition:
        opacity 0.18s ease-in,
        transform 0.18s ease-in;
}
.breaking-toast-enter-from {
    opacity: 0;
    transform: translateY(-8px) scale(0.98);
}
.breaking-toast-leave-to {
    opacity: 0;
    transform: scale(0.96);
}
.breaking-toast-move {
    transition: transform 0.22s ease;
}
@media (prefers-reduced-motion: reduce) {
    .breaking-toast-enter-active,
    .breaking-toast-leave-active,
    .breaking-toast-move,
    .breaking-dot {
        transition: none;
        animation: none;
    }
}
</style>
