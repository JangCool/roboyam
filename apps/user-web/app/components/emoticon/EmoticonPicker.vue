<template>
    <!--
        이모티콘 단추 + 고르기 창 — 댓글 평문 입력(아래 줄)·글/댓글 에디터 도구 모음(`RichEditor` 의 `#tools` 칸)이 같이 쓴다.
        데스크톱은 단추 아래 팝오버, 모바일은 아래에서 올라오는 시트(`AppSheet`). 이모지·이모티콘 모두 하나 넣으면 창을 닫는다(넣은 모습을 바로 보이게).
        넣는 일은 부르는 쪽이 한다(`emoji`·`emoticon`·`jjal` 이벤트) — 입력칸마다 커서 다루는 법이 달라서.
        에디터 넣기 메뉴(「/」 로보티콘·짤, 「:」 줄의 「전체 ›」)는 노출한 `show(tab, anchor)` 로 같은 창을 연다 — 데스크톱은 커서 자리(`anchor`)에 붙는다(계약 editor-quick-insert).
    -->
    <Button
        ref="button"
        type="button"
        icon="pi pi-face-smile"
        :label="icon ? undefined : t('emoticon.pickerButton')"
        :aria-label="t('emoticon.pickerButton')"
        :title="t('emoticon.pickerButton')"
        aria-haspopup="dialog"
        :aria-expanded="open"
        size="small"
        severity="secondary"
        variant="text"
        :disabled="disabled"
        :class="icon ? (buttonClass ?? 'size-8! p-0!') : ''"
        data-testid="emoticon-picker-button"
        @click="toggle"
    >
        <!-- 고른 그림을 단추 자리에(한 줄 토크 답 칸) — 누르면 같은 창이 열려 바꾼다 -->
        <template v-if="image" #default>
            <img :src="image.url" alt="" class="size-7 object-contain" data-testid="emoticon-picker-picked" />
        </template>
    </Button>

    <Popover v-if="desktop" ref="popover" :pt="{ content: { class: 'p-0!' } }" @show="open = true" @hide="open = false">
        <div class="w-[22rem]" role="dialog" :aria-label="t('emoticon.pickerTitle')">
            <EmoticonPickerPanel :jjal="jjal" :lead-pack="leadPack" :initial-tab="initialTab" @emoji="onEmoji" @emoticon="onEmoticon" @jjal="onJjal" @navigate="close" />
        </div>
    </Popover>
    <AppSheet v-else v-model:visible="open" :title="t('emoticon.pickerTitle')">
        <EmoticonPickerPanel :jjal="jjal" :lead-pack="leadPack" :initial-tab="initialTab" @emoji="onEmoji" @emoticon="onEmoticon" @jjal="onJjal" @navigate="close" />
    </AppSheet>
</template>

<script setup lang="ts">
import type { RichEmoticonImage } from '#layers/rich-editor/utils/util-rich-emoticon';

interface Props {
    /** 아이콘만(도구 모음) — 아니면 아이콘 + 「이모티콘」 글자 */
    icon?: boolean;
    disabled?: boolean;
    /** 「짤」 탭을 보인다(내 짤 — 글 본문 `postJjalAllowed` · 댓글 `commentJjalAllowed`). 고른 짤은 `jjal` 이벤트 */
    jjal?: boolean;
    /** 아이콘 단추 모양을 부르는 쪽 칸에 맞출 때(예: 주식 채팅 — 위 굵게 단추와 같은 크기). 없으면 `size-8` */
    buttonClass?: string;
    /** 이 팩을 「이모지」 탭 바로 옆(팩 탭 맨 앞)에 — 그림 경로 앞부분(예: 주식 채팅 = 불장콘 `UtilEmoticon.STOCK_PACK_PATH`). 고르기 창도 이 팩부터 연다 */
    leadPack?: string;
    /** 고른 그림 — 주면 단추에 이모지 얼굴 대신 이 그림을 보인다(아이콘 단추일 때). 한 줄 토크 답 칸이 고른 로보티콘을 칸 밖에 보일 때 쓴다 */
    image?: RichEmoticonImage | null;
}

const props = withDefaults(defineProps<Props>(), {
    icon: false,
    disabled: false,
    jjal: false,
    buttonClass: undefined,
    leadPack: undefined,
    image: null,
});

const emit = defineEmits<{
    emoji: [value: string];
    emoticon: [id: string];
    jjal: [id: string];
}>();

const { t } = useI18n();
const desktop = useIsDesktop();
const open = ref(false);
const popover = ref<{ toggle: (event: Event) => void; show: (event: Event, target?: HTMLElement) => void; hide: () => void } | null>(null);
const button = ref<{ $el?: HTMLElement } | null>(null);
/** 처음 열 탭 — 넣기 메뉴 「짤」 만 짤 탭, 그 밖에는 고르기 창의 기본(받은 첫 팩·이모지) */
const initialTab = ref<'jjal' | null>(null);

function toggle(event: Event): void {
    initialTab.value = null;
    if (desktop.value) popover.value?.toggle(event);
    else open.value = !open.value;
}

/**
 * 에디터 넣기 메뉴가 연다 — 툴바 단추와 같은 창. 데스크톱 팝오버는 `anchor`(커서 자리), 없으면 이 단추에 붙는다.
 * @param tab - 넣기 메뉴 항목(로보티콘 · 짤)
 * @param anchor - 팝오버가 붙을 요소
 */
function show(tab: 'emoticon' | 'jjal', anchor: HTMLElement | null = null): void {
    if (props.disabled) return;
    initialTab.value = tab === 'jjal' ? 'jjal' : null;
    if (!desktop.value) {
        open.value = true;
        return;
    }
    const target = anchor ?? button.value?.$el;
    if (!target) return;
    popover.value?.show({ currentTarget: target } as unknown as Event, target);
}

defineExpose({ show });

function close(): void {
    if (desktop.value) popover.value?.hide();
    open.value = false;
}

function onEmoji(value: string): void {
    emit('emoji', value);
    close();
}

function onEmoticon(id: string): void {
    emit('emoticon', id);
    close();
}

function onJjal(id: string): void {
    emit('jjal', id);
    close();
}
</script>
