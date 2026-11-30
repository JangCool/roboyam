<template>
    <!-- 비회원 작성 칸 — 이름 · 비밀번호(수정·삭제용) · 자동입력 방지. 글쓰기와 댓글이 같이 쓴다. 비밀번호는 부르는 화면의 메모리에만 둔다(forms.md 2-1) -->
    <!-- 배치(사용자 2026-12-01): PC 는 왼쪽에 이름·비밀번호를 위아래로, 오른쪽에 자동입력 방지(이름 칸과 위를 맞춤). 모바일은 모두 한 줄씩 -->
    <fieldset class="m-0 grid gap-3 border-0 p-0" :class="rules.captchaRequired ? 'md:grid-cols-2' : ''">
        <legend class="sr-only">{{ t('post.guestLegend') }}</legend>
        <div class="flex flex-col gap-3">
            <!-- 익명 게시판 비회원 댓글은 이름을 받지 않는다(서버가 「익명」으로 저장 — anonymous-board-contract 정책 1-1) -->
            <LabeledField v-if="!hideName" :label="t('post.guestName')" :hint="t('post.lengthHint', { min: rules.nameMin, max: rules.nameMax })" :error="nameError">
                <template #default="{ id, describedBy, invalid }">
                    <InputText
                        :id="id"
                        :model-value="name"
                        :maxlength="rules.nameMax"
                        autocomplete="nickname"
                        :invalid="invalid"
                        :aria-describedby="describedBy"
                        fluid
                        @update:model-value="$emit('update:name', String($event ?? ''))"
                    />
                </template>
            </LabeledField>
            <PasswordField
                :model-value="password"
                :label="t('post.guestPassword')"
                :hint="t('post.lengthHint', { min: rules.passwordMin, max: rules.passwordMax })"
                :help="compact ? '' : t('post.guestPasswordHelp')"
                :error="passwordError"
                autocomplete="off"
                name="guest-password"
                @update:model-value="$emit('update:password', String($event ?? ''))"
            />
        </div>
        <!-- 자동입력 방지 — 작업 증명(ALTCHA v1) 자동 확인, 누를 것 없음(guest-captcha-contract). 확인 중 → 확인됨 · 실패면 [다시 확인]. 서버 거절 문구는 아래(captchaError = fields.guest.captchaToken) -->
        <!-- `md:pt-[1.625rem]` = 라벨 한 줄(1.25rem) + 라벨 아래 간격(0.375rem) — 이름 입력칸과 위가 맞는다 -->
        <div v-if="rules.captchaRequired" class="md:pt-[1.625rem]">
            <div class="inline-flex min-h-10 items-center gap-2 rounded-md border border-surface px-3 py-1.5 text-sm" :class="captchaError ? 'border-red-500' : ''" data-testid="guest-captcha">
                <span role="status" aria-live="polite" class="inline-flex items-center gap-2">
                    <template v-if="status === 'verified'">
                        <!-- 방패 + 체크 -->
                        <span class="inline-grid place-items-center text-green-600 dark:text-green-400" aria-hidden="true">
                            <i class="pi pi-shield [grid-area:1/1]" />
                            <i class="pi pi-check [grid-area:1/1] text-[0.45em] font-bold" />
                        </span>
                        <span>{{ t('post.captchaVerified') }}</span>
                    </template>
                    <template v-else-if="status === 'failed'">
                        <i class="pi pi-exclamation-triangle text-amber-600 dark:text-amber-400" aria-hidden="true" />
                        <span>{{ t('post.captchaFailed') }}</span>
                    </template>
                    <template v-else>
                        <i class="pi pi-spin pi-spinner text-muted-color" aria-hidden="true" />
                        <span>{{ t('post.captchaChecking') }}</span>
                    </template>
                </span>
                <Button v-if="status === 'failed'" type="button" :label="t('post.captchaRetry')" icon="pi pi-refresh" size="small" variant="text" @click="refresh()" />
            </div>
            <p v-if="captchaError" role="alert" class="mt-1 text-xs text-red-600 dark:text-red-400">{{ captchaError }}</p>
            <!-- 함정 칸 — 사람에게는 보이지 않고(화면 밖·보조기기 숨김·탭 이동 없음) 칸을 다 채우는 봇만 채운다. 값은 토큰의 `hp`(서버가 비어 있지 않으면 거절) -->
            <div class="pointer-events-none absolute -left-[10000px] h-px w-px overflow-hidden" aria-hidden="true">
                <input v-model="honeypot" type="text" name="website" tabindex="-1" autocomplete="off" />
            </div>
        </div>
    </fieldset>
</template>

<script setup lang="ts">
import type { BoardGuestRules } from '~/composables/board/api/useBoardApi.types';
import UtilCaptcha from '~/utils/util-captcha';

interface Props {
    rules: BoardGuestRules;
    name: string;
    password: string;
    /** 자동입력 방지 토큰(`guest.captchaToken`) — 이 칸이 만들어 올려 준다. 확인 전·꺼짐은 빈 문자열 */
    captchaToken: string;
    nameError?: string;
    passwordError?: string;
    captchaError?: string;
    /** 댓글처럼 좁은 자리 — 비밀번호 안내를 뺀다 */
    compact?: boolean;
    /** 이름 칸을 숨긴다(익명 게시판의 비회원 댓글 — 비밀번호·자동입력 방지만) */
    hideName?: boolean;
    /** 이 칸의 값을 실은 요청이 가는 중 — 끝나면(성공·실패 모두) 토큰은 쓴 것이라 새 문제를 받는다 */
    submitting?: boolean;
}

const props = withDefaults(defineProps<Props>(), {
    nameError: '',
    passwordError: '',
    captchaError: '',
    compact: false,
    hideName: false,
    submitting: false,
});

const emit = defineEmits<{
    'update:name': [value: string];
    'update:password': [value: string];
    'update:captchaToken': [value: string];
}>();

const { t } = useI18n();

/** 자동입력 방지 — 게시판이 요구할 때만 문제를 받아 푼다(`useGuestCaptcha`) */
const { status, solution, refresh } = useGuestCaptcha(() => props.rules.captchaRequired);
/** 함정 칸 값 — 사람은 늘 빈 문자열 */
const honeypot = ref('');
const token = computed(() => (props.rules.captchaRequired && solution.value ? UtilCaptcha.token({ ...solution.value, hp: honeypot.value }) : ''));
// 토큰을 부르는 쪽 값으로 올린다(확인됨·새 문제·함정 칸이 바뀔 때)
watch(
    token,
    (value) => {
        if (value !== props.captchaToken) emit('update:captchaToken', value);
    },
    { immediate: true },
);
// 한 번 쓰면 끝 — 제출 응답을 받으면(성공·실패 모두) 새 문제를 받아 다시 푼다(guest-captcha-contract 「화면 규칙」)
watch(
    () => props.submitting,
    (now, before) => {
        if (before && !now) void refresh();
    },
);
</script>
