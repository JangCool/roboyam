<template>
    <!--
        말머리 「찾는 말」 칩 입력(말머리 자동 고르기 — prefix-auto-contract). 글쓰기에서 제목·본문에 이 말이 있으면 그 말머리를 골라 둔다.
        엔터·쉼표·칸을 떠날 때 넣는다(한글 조합 중 엔터는 넣지 않는다). 대소문자만 다른 말은 조용히 무시, 최대 20개·각 1~20자(서버와 같은 규칙 — 판정은 서버).
    -->
    <div class="flex flex-col gap-1" :data-testid="testid">
        <div class="flex flex-wrap items-center gap-1">
            <span class="mr-0.5 text-[11px] text-muted-color">{{ t('board.prefixKeywords') }}</span>
            <span v-for="(word, i) in modelValue" :key="word" class="inline-flex min-h-6 items-center gap-0.5 rounded-full border border-(--line) bg-(--p-content-hover-background) pl-2 pr-0.5 text-[11px] leading-none">
                <span>{{ word }}</span>
                <Button v-if="!disabled" type="button" icon="pi pi-times" size="small" severity="secondary" variant="text" rounded class="size-5! p-0! text-[9px]!" :aria-label="t('board.prefixKeywordRemove', { word, name })" @click="remove(i)" />
            </span>
            <span v-if="!modelValue.length" class="text-[11px] text-muted-color">{{ t('board.prefixKeywordsEmpty') }}</span>
            <InputText
                v-if="!disabled"
                v-model="text"
                size="small"
                class="h-6! w-28 px-2! py-0! text-[11px]!"
                :maxlength="40"
                :placeholder="t('board.prefixKeywordPlaceholder')"
                :invalid="Boolean(problemText || error)"
                :disabled="modelValue.length >= UtilBoard.PREFIX_KEYWORDS_MAX"
                :aria-label="t('board.prefixKeywordAdd', { name })"
                autocomplete="off"
                enterkeyhint="done"
                @keydown="onKey"
                @blur="add(text)"
            />
        </div>
        <p v-if="problemText || error" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ problemText || error }}</p>
    </div>
</template>

<script setup lang="ts">
import UtilBoard from '~/utils/util-board';

const props = withDefaults(
    defineProps<{
        modelValue: string[];
        /** 말머리 이름(읽어 주기용) */
        name: string;
        disabled?: boolean;
        /** 서버 오류(`prefixes[i].keywords` · `commonPrefixes[i].keywords`) */
        error?: string;
        testid?: string;
    }>(),
    { disabled: false, error: '', testid: undefined },
);
const emit = defineEmits<{ 'update:modelValue': [value: string[]] }>();

const { t } = useI18n();
const text = ref('');
const problem = ref<'LENGTH' | 'CONTROL' | 'TOO_MANY' | null>(null);
const problemText = computed(() => {
    if (problem.value === 'LENGTH') return t('board.prefixKeywordTooLong', { len: UtilBoard.PREFIX_KEYWORD_LEN });
    if (problem.value === 'CONTROL') return t('board.prefixKeywordInvalid');
    if (problem.value === 'TOO_MANY') return t('board.prefixKeywordsFull', { max: UtilBoard.PREFIX_KEYWORDS_MAX });
    return '';
});

function add(raw: string): void {
    // 쉼표로 여러 말을 한 번에 붙여 넣어도 하나씩 넣는다
    let list = props.modelValue;
    problem.value = null;
    for (const part of raw.split(',')) {
        const r = UtilBoard.addPrefixKeyword(list, part);
        if (r.problem) {
            problem.value = r.problem;
            break;
        }
        list = r.list;
    }
    if (list !== props.modelValue) emit('update:modelValue', list);
    if (!problem.value) text.value = '';
}
function onKey(event: KeyboardEvent): void {
    if ((event.key !== 'Enter' && event.key !== ',') || event.isComposing) return;
    event.preventDefault();
    add(text.value);
}
function remove(index: number): void {
    problem.value = null;
    emit(
        'update:modelValue',
        props.modelValue.filter((_, at) => at !== index),
    );
}
</script>
