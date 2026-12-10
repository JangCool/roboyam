<template>
    <!--
        사진 전체 화면 보기(가젯 카드 썸네일을 누르면 — 사용자 2026-12-11 「섬네일 누르면 전체화면, 클릭하거나 X 누르면 닫게」).
        검은 바탕에 사진을 화면에 맞춰(비율 그대로) 가운데. 목록 썸네일(`…/{32자}-t.{jpg|png}`)이면 같은 자리 원본(`…/{32자}.{확장자}` — 확장자는 원본마다 달라 차례로 시도)을 먼저 보이고, 없으면 썸네일 그대로. 아무 데나 누르거나 오른쪽 위 X · Esc 로 닫는다. 열리면 닫기 단추에 초점, 닫으면 연 단추로 돌려준다. 뒤 화면은 스크롤이 멈춘다.
    -->
    <Teleport to="body">
        <div
            v-if="src"
            class="fixed inset-0 z-[1200] flex cursor-zoom-out items-center justify-center bg-black/90 p-2"
            role="dialog"
            aria-modal="true"
            :aria-label="alt || t('home.imageViewerLabel')"
            data-testid="gadget-image-viewer"
            @click="close"
        >
            <img :key="shown" :src="shown" :alt="alt" class="max-h-full max-w-full select-none object-contain" draggable="false" @error="next" />
            <button
                ref="closeButton"
                type="button"
                class="absolute right-3 top-[calc(env(safe-area-inset-top)+0.75rem)] grid size-10 cursor-pointer place-items-center rounded-full bg-black/55 text-white hover:bg-black/75 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-white"
                :aria-label="t('common.close')"
                data-testid="gadget-image-viewer-close"
                @click.stop="close"
            >
                <i class="pi pi-times text-lg" aria-hidden="true" />
            </button>
        </div>
    </Teleport>
</template>

<script setup lang="ts">
interface Props {
    /** 보일 사진 주소 — null 이면 닫힘 */
    src: string | null;
    /** 사진 설명(글 제목) */
    alt?: string;
}

const props = withDefaults(defineProps<Props>(), { alt: '' });
const emit = defineEmits<{ close: [] }>();

const { t } = useI18n();
const closeButton = ref<HTMLButtonElement | null>(null);

/** 보일 주소 후보 — 썸네일이면 원본 후보들(같은 확장자 먼저) 다음에 썸네일 */
const THUMB = /-t\.(jpg|png)(\?.*)?$/i;
const candidates = computed<string[]>(() => {
    const src = props.src;
    if (!src) return [];
    const m = THUMB.exec(src);
    if (!m) return [src];
    const base = src.slice(0, m.index);
    const exts = [m[1]!.toLowerCase(), 'webp', 'jpg', 'jpeg', 'png', 'gif'].filter((ext, i, all) => all.indexOf(ext) === i);
    return [...exts.map((ext) => `${base}.${ext}`), src];
});
const tried = ref(0);
const shown = computed(() => candidates.value[tried.value] ?? props.src ?? '');
/** 못 받으면 다음 후보(마지막은 썸네일) */
function next(): void {
    if (tried.value < candidates.value.length - 1) tried.value += 1;
}
/** 열기 전 초점 — 닫으면 돌려준다 */
let returnFocus: HTMLElement | null = null;

function close(): void {
    emit('close');
}

function onKey(e: KeyboardEvent): void {
    if (e.key === 'Escape') close();
}

watch(
    () => props.src,
    async (src) => {
        if (!import.meta.client) return;
        tried.value = 0;
        if (src) {
            returnFocus = document.activeElement as HTMLElement | null;
            document.documentElement.style.overflow = 'hidden';
            window.addEventListener('keydown', onKey);
            await nextTick();
            closeButton.value?.focus();
        } else {
            document.documentElement.style.overflow = '';
            window.removeEventListener('keydown', onKey);
            returnFocus?.focus?.();
            returnFocus = null;
        }
    },
);

onBeforeUnmount(() => {
    if (!import.meta.client) return;
    window.removeEventListener('keydown', onKey);
    if (props.src) document.documentElement.style.overflow = '';
});
</script>
