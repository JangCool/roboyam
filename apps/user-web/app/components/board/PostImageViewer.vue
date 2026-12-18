<template>
    <!--
        글 본문 사진 크게 보기(사용자 2026-12-18 「클릭하면 전체 원본그림보이고」) — 본문 사진(`img[data-image-id]`, 크기 설정과 상관없이)을 누르면 원본 그림을 화면 위에 띄운다.
        원본이 화면보다 작으면 원본 크기 그대로, 크면 화면에 맞춘다(비율 그대로). 같은 글의 사진이 여럿이면 좌우 단추 · ←→ 키 · 휴대폰 옆으로 밀기로 넘기고 아래에 「3 / 15」.
        닫기: 닫기 단추 · Esc · 그림 바깥 누르기 · 휴대폰 뒤로 가기(주식 채팅 사진 보기 `StockChatImageViewer` 와 같은 방식 — 열 때 history 에 한 칸을 얹고, 다른 방법으로 닫으면 그 칸을 걷는다).
        접근성: role="dialog" · aria-modal · 열면 닫기 단추로 초점, 닫으면 연 사진으로 돌려준다. 뒤 화면은 스크롤이 멈춘다.
    -->
    <Teleport to="body">
        <div
            v-if="current"
            class="fixed inset-0 z-[1200] flex items-center justify-center bg-black/90 px-2 py-14 md:px-16"
            role="dialog"
            aria-modal="true"
            :aria-label="t('post.imageViewer.title')"
            data-testid="post-image-viewer"
            @click.self="close"
            @touchstart.passive="onTouchStart"
            @touchend="onTouchEnd"
        >
            <img
                :key="current.src"
                :src="current.src"
                :width="current.width || undefined"
                :height="current.height || undefined"
                :alt="current.alt"
                class="block h-auto max-h-full w-auto max-w-full select-none object-contain"
                draggable="false"
                data-testid="post-image-viewer-image"
            />

            <template v-if="images.length > 1">
                <button
                    type="button"
                    class="absolute left-2 top-1/2 grid size-11 -translate-y-1/2 cursor-pointer place-items-center rounded-full bg-black/55 text-white hover:bg-black/80 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-white disabled:cursor-default disabled:opacity-30 md:left-4"
                    :aria-label="t('post.imageViewer.prev')"
                    :title="t('post.imageViewer.prev')"
                    :disabled="index === 0"
                    data-testid="post-image-viewer-prev"
                    @click="go(-1)"
                >
                    <i class="pi pi-chevron-left text-lg" aria-hidden="true" />
                </button>
                <button
                    type="button"
                    class="absolute right-2 top-1/2 grid size-11 -translate-y-1/2 cursor-pointer place-items-center rounded-full bg-black/55 text-white hover:bg-black/80 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-white disabled:cursor-default disabled:opacity-30 md:right-4"
                    :aria-label="t('post.imageViewer.next')"
                    :title="t('post.imageViewer.next')"
                    :disabled="index === images.length - 1"
                    data-testid="post-image-viewer-next"
                    @click="go(1)"
                >
                    <i class="pi pi-chevron-right text-lg" aria-hidden="true" />
                </button>
                <p class="absolute bottom-[calc(env(safe-area-inset-bottom)+1rem)] left-1/2 m-0 -translate-x-1/2 rounded-full bg-black/55 px-3 py-1 text-sm tabular-nums text-white" aria-live="polite" data-testid="post-image-viewer-count">
                    {{ (index ?? 0) + 1 }} / {{ images.length }}
                </p>
            </template>

            <button
                ref="closeEl"
                type="button"
                class="absolute right-3 top-[calc(env(safe-area-inset-top)+0.75rem)] grid size-11 cursor-pointer place-items-center rounded-full bg-black/55 text-white hover:bg-black/80 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-white"
                :aria-label="t('common.close')"
                :title="t('common.close')"
                data-testid="post-image-viewer-close"
                @click="close"
            >
                <i class="pi pi-times text-lg" aria-hidden="true" />
            </button>
        </div>
    </Teleport>
</template>

<script setup lang="ts">
import type { PostBodyImage } from '~/composables/board/usePostImageViewer';

interface Props {
    /** 같은 글의 본문 사진(본문 순서) */
    images: PostBodyImage[];
    /** 지금 보는 사진 차례 — null 이면 닫힘 */
    index: number | null;
}

const props = defineProps<Props>();

const emit = defineEmits<{ 'update:index': [value: number | null] }>();

/** history 에 얹은 칸 표시 */
const STATE_KEY = 'postImageViewer';
/** 옆으로 밀어 넘기는 최소 거리(px) */
const SWIPE_MIN = 50;

const { t } = useI18n();
const closeEl = ref<HTMLButtonElement | null>(null);
const current = computed(() => (props.index === null ? null : (props.images[props.index] ?? null)));
/** 열기 전에 초점이 있던 곳 — 닫으면 돌려준다 */
let returnFocus: HTMLElement | null = null;
/** 이 창이 history 에 칸을 얹었다 */
let pushed = false;
let prevOverflow = '';
let touchX: number | null = null;
let touchY = 0;

function close(): void {
    if (props.index === null) return;
    // 뒤로 가기가 아니면 얹은 칸을 걷는다 — 걷히면 popstate 가 와도 이미 닫혔으니 그대로
    if (pushed && (history.state as Record<string, unknown> | null)?.[STATE_KEY]) {
        pushed = false;
        history.back();
    }
    emit('update:index', null);
}

/** 앞뒤 사진 — 끝에서는 멈춘다 */
function go(step: number): void {
    if (props.index === null) return;
    const next = props.index + step;
    if (next >= 0 && next < props.images.length) emit('update:index', next);
}

function onPopState(): void {
    if (!pushed) return;
    pushed = false;
    emit('update:index', null);
}

/** 창이 열린 동안의 키 — 먼저 받아(capture) 뒤 화면(가젯 「내용 보기」 대화상자 등)의 Esc 가 같이 닫히지 않게 한다 */
function onKeydown(e: KeyboardEvent): void {
    if (e.key === 'Escape') {
        e.preventDefault();
        e.stopPropagation();
        close();
    } else if (e.key === 'ArrowLeft') {
        e.preventDefault();
        go(-1);
    } else if (e.key === 'ArrowRight') {
        e.preventDefault();
        go(1);
    }
}

function onTouchStart(e: TouchEvent): void {
    const touch = e.touches[0];
    touchX = e.touches.length === 1 && touch ? touch.clientX : null;
    touchY = touch?.clientY ?? 0;
}

/** 옆으로 밀면 넘긴다(세로로 더 많이 움직였으면 넘기지 않는다) */
function onTouchEnd(e: TouchEvent): void {
    const touch = e.changedTouches[0];
    if (touchX === null || !touch) return;
    const dx = touch.clientX - touchX;
    const dy = touch.clientY - touchY;
    touchX = null;
    if (Math.abs(dx) >= SWIPE_MIN && Math.abs(dx) > Math.abs(dy)) go(dx < 0 ? 1 : -1);
}

function opened(): void {
    returnFocus = document.activeElement instanceof HTMLElement ? document.activeElement : null;
    // 라우터의 history 값은 그대로 두고 표시만 더해 같은 주소로 한 칸 — 뒤로 가기는 이 칸만 걷는다
    history.pushState({ ...(history.state as Record<string, unknown> | null), [STATE_KEY]: true }, '');
    pushed = true;
    window.addEventListener('popstate', onPopState);
    window.addEventListener('keydown', onKeydown, true);
    prevOverflow = document.documentElement.style.overflow;
    document.documentElement.style.overflow = 'hidden';
    void nextTick(() => closeEl.value?.focus());
}

function closed(): void {
    window.removeEventListener('popstate', onPopState);
    window.removeEventListener('keydown', onKeydown, true);
    document.documentElement.style.overflow = prevOverflow;
    const target = returnFocus;
    returnFocus = null;
    if (target?.isConnected) target.focus();
}

watch(
    () => props.index !== null,
    (open, was) => {
        if (open && !was) opened();
        else if (!open && was) closed();
    },
);

onBeforeUnmount(() => {
    if (props.index === null) return;
    // 화면을 떠나는 중이면 얹은 칸은 그대로 둔다(라우터 이동과 겹치지 않게 history 는 건드리지 않는다)
    window.removeEventListener('popstate', onPopState);
    window.removeEventListener('keydown', onKeydown, true);
    document.documentElement.style.overflow = prevOverflow;
    pushed = false;
});
</script>
