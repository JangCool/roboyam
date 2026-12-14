<template>
    <!--
        한 줄 토크 「질문 제안」 창(irobit-talk-contract 「질문 제안」) — 한 줄 입력(1~100자) + 「제안하기」. 보내기(서버 호출)는 페이지가 한다(`submit` 이벤트 → `useIrobitTalkPost().sendSuggest`).
        서버 오류는 받은 문구 그대로(하루 5개 넘음 등). 닫으면 입력을 지운다. 1차에는 추천(투표) 없음.
    -->
    <Dialog :visible="visible" modal :header="t('irobitTalk.suggestTitle')" :style="{ width: 'min(26rem, calc(100vw - 2rem))' }" :draggable="false" @update:visible="onVisible">
        <form class="flex flex-col gap-2" novalidate @submit.prevent="submit">
            <p class="m-0 text-sm text-muted-color">{{ t('irobitTalk.suggestHint') }}</p>
            <label :for="inputId" class="sr-only">{{ t('irobitTalk.suggestTitle') }}</label>
            <InputText
                :id="inputId"
                v-model="body"
                :maxlength="UtilIrobitTalk.SUGGEST_MAX"
                :placeholder="t('irobitTalk.suggestPlaceholder')"
                :invalid="Boolean(error)"
                autocomplete="off"
                fluid
                autofocus
                data-testid="irobit-talk-suggest-input"
            />
            <div class="flex items-center justify-between gap-2">
                <span class="text-xs tabular-nums text-muted-color">{{ t('irobitTalk.counter', { n: length, max: UtilIrobitTalk.SUGGEST_MAX }) }}</span>
            </div>
            <p v-if="error" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ error }}</p>
            <div class="mt-1 flex justify-end gap-2">
                <Button type="button" :label="t('common.cancel')" severity="secondary" variant="text" @click="onVisible(false)" />
                <Button type="submit" :label="t('irobitTalk.suggestSubmit')" :loading="loading" :disabled="!sendable" class="talk-suggest-submit" data-testid="irobit-talk-suggest-submit" />
            </div>
        </form>
    </Dialog>
</template>

<script setup lang="ts">
import UtilIrobitTalk from '~/utils/util-irobit-talk';

interface Props {
    visible: boolean;
    /** 보내는 중 */
    loading?: boolean;
    /** 서버 문구 — 없으면 빈 글자 */
    error?: string;
}

const props = withDefaults(defineProps<Props>(), { loading: false, error: '' });

const emit = defineEmits<{
    'update:visible': [value: boolean];
    submit: [body: string];
}>();

const { t } = useI18n();
const inputId = useId();
const body = ref('');
const length = computed(() => UtilIrobitTalk.length(body.value.trim()));
const sendable = computed(() => UtilIrobitTalk.sendable(body.value, UtilIrobitTalk.SUGGEST_MAX));

function onVisible(value: boolean): void {
    if (!value) body.value = '';
    emit('update:visible', value);
}

function submit(): void {
    if (!sendable.value || props.loading) return;
    emit('submit', body.value.trim());
}

// 닫히면(부르는 쪽이 성공 후 닫아도) 입력을 지운다
watch(
    () => props.visible,
    (open) => {
        if (!open) body.value = '';
    },
);
</script>

<style scoped>
/* 「제안하기」 — 한 줄 토크 주황 */
.talk-suggest-submit {
    --p-button-primary-background: #d97706;
    --p-button-primary-border-color: #d97706;
    --p-button-primary-color: #fff;
    --p-button-primary-hover-background: #b45309;
    --p-button-primary-hover-border-color: #b45309;
    --p-button-primary-hover-color: #fff;
    --p-button-primary-active-background: #92400e;
    --p-button-primary-active-border-color: #92400e;
    --p-button-primary-active-color: #fff;
}
</style>
