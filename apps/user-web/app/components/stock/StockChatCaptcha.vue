<template>
    <!--
        비회원 채팅 자동입력 방지 — 처음 보낼 때 한 번(통과하면 1시간 다시 묻지 않는다 — 서버가 정하는 끝 시각). 입력 줄 위에 한 줄로 붙는다.
        게시판 비회원 칸(`BoardGuestFields`)의 자동입력 방지와 같은 동작이다: `useGuestCaptcha`(작업 증명 ALTCHA v1 + 보이는 글자 확인) → `UtilCaptcha.token`, 함정 칸 포함.
        채팅은 이름·비밀번호를 받지 않아 그 부품 대신 자동입력 방지 부분만 둔다. 토큰은 한 번 쓰면 끝 — 보내기 응답 뒤(`submitting` 이 끝나면) 새 문제를 받는다.
    -->
    <div class="flex flex-col gap-1" role="group" :aria-label="t('stock.chatCaptchaLabel')" data-testid="stock-chat-captcha">
        <div v-if="textOn" class="flex items-center gap-1">
            <div class="grid h-10 w-[8.75rem] shrink-0 place-items-center overflow-hidden rounded-md border border-surface bg-surface-50 dark:bg-surface-800" :aria-busy="!text && status === 'checking'">
                <img v-if="text" :src="text.image" :alt="t('post.captchaTextImage')" width="140" height="40" draggable="false" class="block h-10 w-[8.75rem] select-none" />
                <Button v-else-if="status === 'failed'" type="button" :label="t('post.captchaTextReload')" icon="pi pi-refresh" size="small" variant="text" @click="refresh" />
                <i v-else class="pi pi-spin pi-spinner text-sm text-muted-color" aria-hidden="true" />
            </div>
            <Button
                type="button"
                icon="pi pi-refresh"
                severity="secondary"
                variant="outlined"
                class="h-10! w-9! shrink-0 p-0!"
                :aria-label="t('post.captchaTextChange')"
                :title="t('post.captchaTextChange')"
                :disabled="status === 'checking' && !text"
                @click="refresh"
            />
            <InputText
                :model-value="textInput"
                :maxlength="TEXT_MAX"
                autocomplete="off"
                autocapitalize="characters"
                spellcheck="false"
                :placeholder="t('post.captchaTextPlaceholderShort')"
                :aria-label="t('post.captchaTextLabel')"
                class="h-10 min-w-0 flex-1 tracking-[0.1em]"
                data-testid="stock-chat-captcha-text"
                @update:model-value="textInput = UtilCaptcha.textInput(String($event ?? ''))"
                @keydown.enter.prevent="emit('enter')"
            />
        </div>
        <div v-else class="flex min-h-9 items-center gap-1.5 text-xs text-muted-color">
            <span role="status" aria-live="polite" class="inline-flex items-center gap-1.5">
                <template v-if="status === 'verified'">
                    <i class="pi pi-shield text-green-600 dark:text-green-400" aria-hidden="true" />
                    <span>{{ t('post.captchaVerified') }}</span>
                </template>
                <template v-else-if="status === 'failed'">
                    <i class="pi pi-exclamation-triangle text-amber-600 dark:text-amber-400" aria-hidden="true" />
                    <span>{{ t('post.captchaFailed') }}</span>
                </template>
                <template v-else>
                    <i class="pi pi-spin pi-spinner" aria-hidden="true" />
                    <span>{{ t('post.captchaChecking') }}</span>
                </template>
            </span>
            <Button v-if="status === 'failed'" type="button" :label="t('post.captchaRetry')" icon="pi pi-refresh" size="small" variant="text" @click="refresh" />
        </div>
        <p class="m-0 text-[0.6875rem] text-muted-color">{{ t('stock.chatCaptchaNote') }}</p>
        <!-- 함정 칸 — 사람에게는 보이지 않고 칸을 다 채우는 봇만 채운다(토큰의 `hp`) -->
        <div class="pointer-events-none absolute -left-[10000px] h-px w-px overflow-hidden" aria-hidden="true">
            <input v-model="honeypot" type="text" name="website" tabindex="-1" autocomplete="off" />
        </div>
    </div>
</template>

<script setup lang="ts">
import type { GuestCaptchaProblem } from '~/composables/board/useGuestCaptcha.types';
import UtilCaptcha from '~/utils/util-captcha';

interface Props {
    /** 이 토큰을 실은 보내기가 가는 중 — 끝나면(성공·실패 모두) 새 문제를 받는다 */
    submitting?: boolean;
}

const props = withDefaults(defineProps<Props>(), { submitting: false });

const emit = defineEmits<{
    /** 보낼 토큰(확인 전·글자 입력 전은 빈 글자) */
    'update:token': [value: string];
    /** 보내기 전에 막을 문제(`UtilPostMessages.guestCaptcha` 문구) */
    'update:problem': [value: GuestCaptchaProblem | null];
    /** 글자 칸에서 Enter — 보내기 */
    enter: [];
}>();

/** 글자 입력 최대 길이(비교는 서버) — `BoardGuestFields` 와 같다 */
const TEXT_MAX = 12;

const { t } = useI18n();
const { status, solution, text, textEnabled, refresh: refreshChallenge } = useGuestCaptcha(true);
const textOn = computed(() => textEnabled.value !== false);
const textInput = ref('');
const honeypot = ref('');

const token = computed(() => {
    const s = solution.value;
    if (!s) return '';
    const typed = textInput.value.trim();
    if (s.text && !typed) return '';
    return UtilCaptcha.token({
        algorithm: s.algorithm,
        challenge: s.challenge,
        number: s.number,
        salt: s.salt,
        signature: s.signature,
        hp: honeypot.value,
        ...(s.text ? { text: typed, textHash: s.text.hash } : {}),
    });
});
const problem = computed<GuestCaptchaProblem | null>(() => {
    if (text.value && !textInput.value.trim()) return 'TEXT_REQUIRED';
    if (!solution.value) return 'PENDING';
    return null;
});
watch(token, (value) => emit('update:token', value), { immediate: true });
watch(problem, (value) => emit('update:problem', value), { immediate: true });
// 그림이 바뀌면 앞 그림에 맞춰 넣은 글자는 비운다
watch(
    () => text.value?.hash,
    () => {
        textInput.value = '';
    },
);
// 한 번 쓰면 끝 — 보내기 응답 뒤 새 문제
watch(
    () => props.submitting,
    (now, before) => {
        if (before && !now) void refreshChallenge();
    },
);

function refresh(): void {
    void refreshChallenge();
}
</script>
