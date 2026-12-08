<template>
    <!--
        채팅 한 줄 서식 입력 칸(contenteditable) — 허용 서식은 굵게 · 팔레트 글자색뿐(단추는 부르는 쪽 도구 줄이 노출한 `toggleBold`·`applyColor` 를 부른다).
        값(`v-model`)은 허용 목록으로 정리한 HTML(`UtilStockChat.sanitize` — strong · span style="color:팔레트값"). DOM 은 고치지 않고 내보낼 때만 정리한다(커서가 튀지 않게).
        붙여 넣기는 서식 없이 글자만(줄바꿈은 띄어쓰기), 클립보드에 이미지 파일이 있으면 글자 대신 `paste-image`. 끌어 놓기 · 기울임·밑줄 단축키는 막는다.
        Enter = 보내기(`enter` — 한글 조합 중 Enter 는 조합 끝내기라 빼고), Shift+Enter 줄바꿈은 넣지 않는다(한 줄 채팅). 비면 placeholder.
    -->
    <div
        :id="inputId || undefined"
        ref="el"
        :contenteditable="disabled ? 'false' : 'true'"
        role="textbox"
        aria-multiline="false"
        :aria-label="label"
        :aria-placeholder="placeholder"
        :aria-describedby="describedBy || undefined"
        :aria-disabled="disabled || undefined"
        :data-placeholder="placeholder"
        enterkeyhint="send"
        class="stock-chat-input min-w-0 flex-1 cursor-text overflow-x-auto overflow-y-hidden whitespace-nowrap px-2.5 py-2 text-[0.8125rem] leading-5 text-color outline-none [scrollbar-width:none] max-md:py-3 max-md:text-sm"
        data-testid="stock-chat-input"
        @input="onInput"
        @keydown="onKeydown"
        @paste="onPaste"
        @drop.prevent
        @dragover.prevent
        @focus="emit('focus')"
        @blur="saveRange"
        @keyup="saveRange"
        @mouseup="saveRange"
    />
</template>

<script setup lang="ts">
import UtilStockChat from '~/utils/util-stock-chat';
import UtilRichEmoticon from '#layers/rich-editor/utils/util-rich-emoticon';

interface Props {
    /** 정리한 HTML */
    modelValue?: string;
    inputId?: string;
    label?: string;
    placeholder?: string;
    describedBy?: string;
    disabled?: boolean;
    /** 이미지 붙여 넣기를 받는다(회원) — 아니면 클립보드 이미지는 `paste-image-denied` */
    imagePaste?: boolean;
}

const props = withDefaults(defineProps<Props>(), {
    modelValue: '',
    inputId: '',
    label: '',
    placeholder: '',
    describedBy: '',
    disabled: false,
    imagePaste: false,
});

const emit = defineEmits<{
    'update:modelValue': [value: string];
    /** Enter — 보내기 */
    enter: [];
    'paste-image': [file: File];
    'paste-image-denied': [];
    focus: [];
    /** 커서 자리의 굵게 상태가 바뀜(도구 줄 B 의 눌림 표시) */
    'bold-change': [value: boolean];
}>();

const el = ref<HTMLDivElement | null>(null);
/** 마지막으로 내보낸 값 — 바깥에서 같은 값이 돌아오면 DOM 을 건드리지 않는다 */
let emitted = props.modelValue;
/** 칸을 떠날 때의 선택 — 고르기 창(이모지)을 다녀온 뒤 그 자리에 넣는다 */
let savedRange: Range | null = null;

/** 로보티콘 그림 정보(아는 ID 만 그림 — 모르면 토큰 글자 그대로, 카탈로그가 오면 다시 바꾼다) */
const catalog = useEmoticonCatalog();

/** 칸 안의 토큰 글자(`:emo-ID:`)를 그림으로 — 글자 노드만 훑으므로 여러 번 불러도 안전하다 */
function drawEmoticons(): void {
    const node = el.value;
    if (!node || !UtilRichEmoticon.has(node.textContent)) return;
    void catalog.ensureLoaded();
    UtilRichEmoticon.replaceIn(node, catalog.resolve);
}

function render(html: string): void {
    const node = el.value;
    if (!node) return;
    // 허용 목록으로 정리한 HTML 만 넣는다(strong · span style="color:#rrggbb" · 이스케이프한 글자) — 토큰 글자는 그 뒤 그림 요소로 바꾼다
    node.innerHTML = UtilStockChat.sanitize(html);
    drawEmoticons();
}

watch(catalog.version, drawEmoticons);

function emitValue(): void {
    const node = el.value;
    if (!node) return;
    // 다 지우면 브라우저가 남기는 <br> 을 걷어 placeholder 가 보이게(로보티콘 그림만 있으면 비지 않은 것)
    if (!node.textContent && !node.querySelector('img') && node.innerHTML !== '') node.innerHTML = '';
    emitted = UtilStockChat.sanitize(node.innerHTML);
    emit('update:modelValue', emitted);
}

function onInput(): void {
    emitValue();
    saveRange();
}

watch(
    () => props.modelValue,
    (value) => {
        if (value === emitted) return;
        emitted = value;
        render(value);
    },
);

onMounted(() => {
    render(props.modelValue);
    document.addEventListener('selectionchange', onSelectionChange);
});
onBeforeUnmount(() => document.removeEventListener('selectionchange', onSelectionChange));

function inside(range: Range): boolean {
    return !!el.value && el.value.contains(range.commonAncestorContainer);
}

function saveRange(): void {
    const sel = window.getSelection();
    if (sel && sel.rangeCount > 0 && inside(sel.getRangeAt(0))) savedRange = sel.getRangeAt(0).cloneRange();
}

/** 칸에 초점을 주고 저장한 선택(없으면 끝)을 되살린다 */
function restore(): void {
    const node = el.value;
    if (!node) return;
    const wasFocused = document.activeElement === node;
    node.focus();
    const sel = window.getSelection();
    if (!sel) return;
    // 칸에 있던 채로 누른 단추(mousedown 막음)면 지금 선택 그대로, 칸을 떠났다 오면 떠날 때의 선택
    if (wasFocused && sel.rangeCount > 0 && inside(sel.getRangeAt(0))) return;
    const range = savedRange && inside(savedRange) ? savedRange : document.createRange();
    if (range !== savedRange) {
        range.selectNodeContents(node);
        range.collapse(false);
    }
    sel.removeAllRanges();
    sel.addRange(range);
}

let boldNow = false;
function onSelectionChange(): void {
    const sel = window.getSelection();
    if (!sel || sel.rangeCount === 0 || !inside(sel.getRangeAt(0))) return;
    // queryCommandState 는 표준에서 빠졌지만 굵게 상태를 알 다른 방법이 없어 execCommand 와 짝으로 쓴다
    const now = document.queryCommandState('bold');
    if (now !== boldNow) {
        boldNow = now;
        emit('bold-change', now);
    }
}

/**
 * 굵게 켜기·끄기(고른 글자 또는 이어 쓸 글자) — 브라우저 편집 명령(`execCommand`)을 쓴다. 넣은 `b` 는 내보낼 때 `strong` 으로 정리된다.
 */
function toggleBold(): void {
    if (props.disabled) return;
    restore();
    document.execCommand('bold');
    onSelectionChange();
    emitValue();
    saveRange();
}

/**
 * 글자색 — 팔레트 값만 받는다. null 이면 기본 색(칸의 글자색을 칠해 팔레트 밖 색이 되고, 내보낼 때 색이 빠진다).
 * @param {string | null} hex - 팔레트 색(`#rrggbb`) 또는 null.
 */
function applyColor(hex: string | null): void {
    const node = el.value;
    if (props.disabled || !node) return;
    restore();
    document.execCommand('styleWithCSS', false, 'false');
    document.execCommand('foreColor', false, hex ?? getComputedStyle(node).color);
    emitValue();
    saveRange();
}

/**
 * 커서 자리에 글자 넣기(이모지 · 로보티콘 토큰).
 * @param {string} text - 넣을 글자.
 */
function insertText(text: string): void {
    if (props.disabled) return;
    restore();
    document.execCommand('insertText', false, text);
    emitValue();
    saveRange();
}

/**
 * 커서 자리에 로보티콘 넣기 — 칸에는 그림으로 보이고, 내보내는 값에는 토큰 글자(`:emo-ID:`)로 들어간다(`UtilStockChat.runs` 가 되돌린다).
 * 그림 정보를 아직 모르면 토큰 글자로 넣고 카탈로그가 오면 그림으로 바꾼다.
 * @param {string} id - 로보티콘 ID.
 */
function insertEmoticon(id: string): void {
    if (props.disabled) return;
    const image = catalog.resolve(id);
    if (!image) {
        insertText(UtilRichEmoticon.token(id));
        drawEmoticons();
        return;
    }
    restore();
    // 그림 요소는 카탈로그 값으로 DOM API 가 만든 것 — insertHTML 은 되돌리기(Ctrl+Z)에 남기려고 쓴다
    document.execCommand('insertHTML', false, UtilRichEmoticon.image(document, id, image).outerHTML);
    emitValue();
    saveRange();
}

function focus(): void {
    restore();
}

defineExpose({ toggleBold, applyColor, insertText, insertEmoticon, focus });

function onKeydown(e: KeyboardEvent): void {
    if (e.key === 'Enter') {
        // 한글 조합 중 Enter(조합 끝내기)는 보내지 않는다 — 줄바꿈도 넣지 않는다
        e.preventDefault();
        if (e.isComposing || e.keyCode === 229) return;
        if (!e.shiftKey) emit('enter');
        return;
    }
    if (e.ctrlKey || e.metaKey) {
        const key = e.key.toLowerCase();
        if (key === 'b') {
            e.preventDefault();
            toggleBold();
        } else if (key === 'i' || key === 'u') e.preventDefault();
    }
}

function onPaste(e: ClipboardEvent): void {
    e.preventDefault();
    const data = e.clipboardData;
    if (!data) return;
    const file = Array.from(data.files).find((f) => f.type.startsWith('image/')) ?? Array.from(data.items).find((i) => i.kind === 'file' && i.type.startsWith('image/'))?.getAsFile() ?? null;
    if (file) {
        if (props.imagePaste) emit('paste-image', file);
        else emit('paste-image-denied');
        return;
    }
    const text = data.getData('text/plain').replace(/[\r\n\t]+/g, ' ');
    if (text) insertText(text);
}
</script>

<style scoped>
.stock-chat-input:empty::before {
    content: attr(data-placeholder);
    color: var(--p-text-muted-color);
    pointer-events: none;
}
/* 넣은 로보티콘 — 한 줄 높이를 넘지 않게(칸 높이가 바뀌지 않게) */
.stock-chat-input :deep(img) {
    display: inline-block;
    width: auto;
    height: 1.5rem;
    margin: -0.125rem 0.0625rem;
    vertical-align: middle;
    object-fit: contain;
}
.stock-chat-input::-webkit-scrollbar {
    display: none;
}
</style>
