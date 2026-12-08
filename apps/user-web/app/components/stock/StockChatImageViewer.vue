<template>
    <!--
        채팅 이미지 전체 화면 보기 — 화면을 덮는 창(주소는 그대로). `body` 로 옮겨 그려 채팅 카드는 다시 그려지지 않는다(스크롤 위치 · 입력 중인 내용 그대로).
        닫기: 닫기 단추 · Esc · 그림 바깥 누르기 · 휴대폰 뒤로 가기(열 때 history 에 한 칸을 얹고, 다른 방법으로 닫으면 그 칸을 걷는다).
        접근성: role="dialog" · aria-modal · 열면 닫기 단추로 초점, 닫으면 연 자리(그 그림 단추)로 돌려준다. 창 안 초점은 닫기 단추 하나에 머문다.
    -->
    <Teleport to="body">
        <div
            v-if="image"
            class="fixed inset-0 z-[1200] flex items-center justify-center bg-black/85 p-4 md:p-8"
            role="dialog"
            aria-modal="true"
            :aria-label="t('stock.chatViewerTitle')"
            data-testid="stock-chat-viewer"
            @click.self="close"
        >
            <img :src="image.url" :width="image.width || undefined" :height="image.height || undefined" :alt="t('stock.chatImageAlt')" class="block h-auto max-h-full w-auto max-w-full select-none object-contain" draggable="false" />
            <button
                ref="closeEl"
                type="button"
                class="absolute right-3 top-3 grid size-11 cursor-pointer place-items-center rounded-full bg-black/60 text-white hover:bg-black/80 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-white"
                :aria-label="t('common.close')"
                :title="t('common.close')"
                data-testid="stock-chat-viewer-close"
                @click="close"
            >
                <i class="pi pi-times text-lg" aria-hidden="true" />
            </button>
        </div>
    </Teleport>
</template>

<script setup lang="ts">
import type { StockChatImage } from '~/composables/stock/api/useStockApi.types';

interface Props {
    /** 보일 이미지 — null 이면 닫힘 */
    image?: StockChatImage | null;
}

const props = withDefaults(defineProps<Props>(), { image: null });

const emit = defineEmits<{ close: [] }>();

/** history 에 얹은 칸 표시 */
const STATE_KEY = 'stockChatViewer';

const { t } = useI18n();
const closeEl = ref<HTMLButtonElement | null>(null);
/** 열기 전에 초점이 있던 곳 — 닫으면 돌려준다 */
let returnFocus: HTMLElement | null = null;
/** 이 창이 history 에 칸을 얹었다 */
let pushed = false;
let prevOverflow = '';

function close(): void {
    if (!props.image) return;
    // 뒤로 가기가 아니면 얹은 칸을 걷는다 — 걷히면 popstate 가 와도 이미 닫혔으니 그대로
    if (pushed && (history.state as Record<string, unknown> | null)?.[STATE_KEY]) {
        pushed = false;
        history.back();
    }
    emit('close');
}

function onPopState(): void {
    if (!pushed) return;
    pushed = false;
    emit('close');
}

function onKeydown(e: KeyboardEvent): void {
    if (e.key === 'Escape') {
        e.preventDefault();
        close();
    } else if (e.key === 'Tab') {
        // 창 안 초점은 닫기 단추 하나
        e.preventDefault();
        closeEl.value?.focus();
    }
}

function opened(): void {
    returnFocus = document.activeElement instanceof HTMLElement ? document.activeElement : null;
    // 라우터의 history 값은 그대로 두고 표시만 더해 같은 주소로 한 칸 — 뒤로 가기는 이 칸만 걷는다
    history.pushState({ ...(history.state as Record<string, unknown> | null), [STATE_KEY]: true }, '');
    pushed = true;
    window.addEventListener('popstate', onPopState);
    window.addEventListener('keydown', onKeydown);
    prevOverflow = document.documentElement.style.overflow;
    document.documentElement.style.overflow = 'hidden';
    void nextTick(() => closeEl.value?.focus());
}

function closed(): void {
    window.removeEventListener('popstate', onPopState);
    window.removeEventListener('keydown', onKeydown);
    document.documentElement.style.overflow = prevOverflow;
    const target = returnFocus;
    returnFocus = null;
    if (target?.isConnected) target.focus();
}

watch(
    () => props.image !== null,
    (open, was) => {
        if (open && !was) opened();
        else if (!open && was) closed();
    },
);

onBeforeUnmount(() => {
    if (!props.image) return;
    // 화면을 떠나는 중이면 얹은 칸은 그대로 둔다(라우터 이동과 겹치지 않게 history 는 건드리지 않는다)
    window.removeEventListener('popstate', onPopState);
    window.removeEventListener('keydown', onKeydown);
    document.documentElement.style.overflow = prevOverflow;
    pushed = false;
});
</script>
