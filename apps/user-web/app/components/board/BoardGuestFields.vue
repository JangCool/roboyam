<template>
    <!-- 비회원 작성 칸 — 이름 · 비밀번호(수정·삭제용) · 자동입력 방지. 글쓰기와 댓글이 같이 쓴다. 비밀번호는 부르는 화면의 메모리에만 둔다(forms.md 2-1) -->
    <!-- 배치 `form`(글쓰기, 사용자 2026-12-01): PC 는 왼쪽에 이름·비밀번호를 위아래로, 오른쪽에 자동입력 방지(이름 칸과 위를 맞춤). 모바일은 모두 한 줄씩
         배치 `comment`(비회원 댓글 A안, guest-text-captcha-contract): 이 칸은 상자를 만들지 않고(`contents`) 두 조각을 부르는 쪽 격자의 `cred`·`captcha` 자리에 놓는다.
         좁은 칸이라 라벨은 화면에 안 보이고 placeholder + aria-label, 오류는 그 칸 아래 -->
    <component
        :is="comment ? 'div' : 'fieldset'"
        :role="comment ? 'group' : undefined"
        :aria-label="comment ? t('post.guestLegend') : undefined"
        :class="comment ? 'contents' : ['m-0 grid gap-3 border-0 p-0', rules.captchaRequired ? 'md:grid-cols-2' : '']"
    >
        <legend v-if="!comment" class="sr-only">{{ t('post.guestLegend') }}</legend>

        <!-- 댓글: 모바일은 이름 | 비밀번호 한 줄, md 이상은 오른쪽 칸에 위아래 -->
        <div v-if="comment" class="flex gap-1.5 [grid-area:cred] md:flex-col">
            <!-- 익명 게시판 비회원 댓글은 이름을 받지 않는다(서버가 「익명」으로 저장 — anonymous-board-contract 정책 1-1) -->
            <div v-if="!hideName" class="flex min-w-0 flex-1 flex-col gap-1">
                <InputText
                    :model-value="name"
                    :maxlength="rules.nameMax"
                    autocomplete="nickname"
                    :placeholder="t('post.guestName')"
                    :aria-label="t('post.guestName')"
                    :invalid="Boolean(nameError)"
                    :aria-describedby="nameError ? `${uid}-name-error` : undefined"
                    fluid
                    @update:model-value="$emit('update:name', String($event ?? ''))"
                />
                <p v-if="nameError" :id="`${uid}-name-error`" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ nameError }}</p>
            </div>
            <div class="flex min-w-0 flex-1 flex-col gap-1">
                <InputText
                    :model-value="password"
                    type="password"
                    name="guest-password"
                    :maxlength="rules.passwordMax"
                    autocomplete="off"
                    :placeholder="t('post.guestPassword')"
                    :aria-label="t('post.guestPassword')"
                    :invalid="Boolean(passwordError)"
                    :aria-describedby="passwordError ? `${uid}-password-error` : undefined"
                    fluid
                    @update:model-value="$emit('update:password', String($event ?? ''))"
                />
                <p v-if="passwordError" :id="`${uid}-password-error`" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ passwordError }}</p>
            </div>
        </div>
        <div v-else class="flex flex-col gap-3">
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
                :help="t('post.guestPasswordHelp')"
                :error="passwordError"
                autocomplete="off"
                name="guest-password"
                @update:model-value="$emit('update:password', String($event ?? ''))"
            />
        </div>

        <!-- 자동입력 방지 — 보이는 글자 확인(그림 · ↻ · 입력) + 뒤에서 작업 증명(ALTCHA v1, 누를 것 없음). guest-captcha-contract · guest-text-captcha-contract.
             서버 거절 문구는 아래(captchaError = fields.guest.captchaToken). 글쓰기의 `md:pt-[1.625rem]` = 라벨 한 줄(1.25rem) + 라벨 아래 간격(0.375rem) — 이름 입력칸과 위가 맞는다 -->
        <div v-if="rules.captchaRequired" :class="comment ? 'flex min-w-0 flex-col gap-1 [grid-area:captcha]' : 'md:pt-[1.625rem]'">
            <!-- 글자 확인 켜짐(아직 모르면 켜짐으로 보고 자리를 잡아 둔다): 댓글 md 이상은 [그림 · ↻] 아래 입력, 그 밖은 한 줄 -->
            <div v-if="textOn" class="flex items-center gap-x-1 gap-y-1.5" :class="comment ? 'md:flex-wrap' : ''" data-testid="guest-captcha">
                <div class="grid h-10 w-[8.75rem] shrink-0 place-items-center overflow-hidden rounded-md border border-surface bg-surface-50 dark:bg-surface-800" :aria-busy="!text && status === 'checking'">
                    <img v-if="text" :src="text.image" :alt="t('post.captchaTextImage')" width="140" height="40" draggable="false" class="block h-10 w-[8.75rem] select-none" data-testid="guest-captcha-image" />
                    <!-- 문제 받기(또는 풀기) 실패 — 그림 자리에 [다시] -->
                    <Button v-else-if="status === 'failed'" type="button" :label="t('post.captchaTextReload')" icon="pi pi-refresh" size="small" variant="text" @click="changeText" />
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
                    @click="changeText"
                />
                <InputText
                    :model-value="textInput"
                    :maxlength="TEXT_MAX"
                    autocomplete="off"
                    autocapitalize="characters"
                    spellcheck="false"
                    :placeholder="comment && isDesktop ? t('post.captchaTextPlaceholder') : t('post.captchaTextPlaceholderShort')"
                    :aria-label="t('post.captchaTextLabel')"
                    :invalid="Boolean(captchaError)"
                    :aria-describedby="captchaError ? `${uid}-captcha-error` : undefined"
                    class="h-10 min-w-0 flex-1 tracking-[0.1em]"
                    :class="comment ? 'md:basis-full' : 'md:max-w-[12rem]'"
                    data-testid="guest-captcha-text"
                    @update:model-value="textInput = UtilCaptcha.textInput(String($event ?? ''))"
                />
            </div>
            <!-- 글자 확인 꺼짐(`text:null`): 작업 증명 상태만 작게 — 확인 중 → 확인됨 · 실패면 [다시 확인] -->
            <div v-else class="flex min-h-10 items-center gap-1.5 text-xs text-muted-color" data-testid="guest-captcha">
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
                <Button v-if="status === 'failed'" type="button" :label="t('post.captchaRetry')" icon="pi pi-refresh" size="small" variant="text" @click="changeText" />
            </div>
            <p v-if="captchaError" :id="`${uid}-captcha-error`" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400" :class="comment ? '' : 'mt-1'">{{ captchaError }}</p>
            <!-- 함정 칸 — 사람에게는 보이지 않고(화면 밖·보조기기 숨김·탭 이동 없음) 칸을 다 채우는 봇만 채운다. 값은 토큰의 `hp`(서버가 비어 있지 않으면 거절) -->
            <div class="pointer-events-none absolute -left-[10000px] h-px w-px overflow-hidden" aria-hidden="true">
                <input v-model="honeypot" type="text" name="website" tabindex="-1" autocomplete="off" />
            </div>
        </div>
    </component>
</template>

<script setup lang="ts">
import type { BoardGuestRules } from '~/composables/board/api/useBoardApi.types';
import type { GuestCaptchaProblem } from '~/composables/board/useGuestCaptcha.types';
import UtilCaptcha from '~/utils/util-captcha';

interface Props {
    rules: BoardGuestRules;
    name: string;
    password: string;
    /** 자동입력 방지 토큰(`guest.captchaToken`) — 이 칸이 만들어 올려 준다. 확인 전·글자 입력 전·꺼짐은 빈 문자열 */
    captchaToken: string;
    nameError?: string;
    passwordError?: string;
    captchaError?: string;
    /** 배치 — `form`(글쓰기: 라벨 있는 칸) · `comment`(비회원 댓글 A안: 부르는 쪽 격자의 `cred`·`captcha` 자리에 놓는 좁은 칸) */
    layout?: 'form' | 'comment';
    /** 이름 칸을 숨긴다(익명 게시판의 비회원 댓글 — 비밀번호·자동입력 방지만) */
    hideName?: boolean;
    /** 이 칸의 값을 실은 요청이 가는 중 — 끝나면(성공·실패 모두) 토큰은 쓴 것이라 새 문제를 받는다 */
    submitting?: boolean;
}

const props = withDefaults(defineProps<Props>(), {
    nameError: '',
    passwordError: '',
    captchaError: '',
    layout: 'form',
    hideName: false,
    submitting: false,
});

const emit = defineEmits<{
    'update:name': [value: string];
    'update:password': [value: string];
    'update:captchaToken': [value: string];
    /** 제출 전에 막을 자동입력 방지 문제 — 부르는 쪽이 제출을 막고 `UtilPostMessages.guestCaptcha` 문구를 보인다 */
    'update:captchaProblem': [value: GuestCaptchaProblem | null];
}>();

/** 글자 입력 최대 길이 — 글자 수(지금 5)는 서버가 정한다. 넉넉히 받고 비교는 서버 */
const TEXT_MAX = 12;

const { t } = useI18n();
const uid = useId();
const comment = computed(() => props.layout === 'comment');
/** 댓글 md 이상은 입력칸이 그림 아래라 「위 글자 입력」, 그 밖은 한 줄이라 「글자 입력」 */
const isDesktop = useIsDesktop();

/** 자동입력 방지 — 게시판이 요구할 때만 문제를 받아 푼다(`useGuestCaptcha`) */
const { status, solution, text, textEnabled, refresh } = useGuestCaptcha(() => props.rules.captchaRequired);
/** 글자 그림 칸을 그리는가 — 서버가 끈 것을 확인했을 때(`text:null`)만 안 그린다 */
const textOn = computed(() => textEnabled.value !== false);
/** 글자 입력값 — 대문자로 받는다(서버도 대문자로 바꿔 비교) */
const textInput = ref('');
/** 함정 칸 값 — 사람은 늘 빈 문자열 */
const honeypot = ref('');

/** 토큰 — 작업 증명을 풀었고, 글자 확인이 켜졌으면 글자도 넣었을 때만 */
const token = computed(() => {
    const s = solution.value;
    if (!props.rules.captchaRequired || !s) return '';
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
/** 제출 전에 막을 문제 — 글자 그림이 보이는데 입력이 비었으면 글자 먼저, 그다음 작업 증명 기다리기 */
const problem = computed<GuestCaptchaProblem | null>(() => {
    if (!props.rules.captchaRequired) return null;
    if (text.value && !textInput.value.trim()) return 'TEXT_REQUIRED';
    if (!solution.value) return 'PENDING';
    return null;
});
// 토큰을 부르는 쪽 값으로 올린다(확인됨·새 문제·글자 입력·함정 칸이 바뀔 때)
watch(
    token,
    (value) => {
        if (value !== props.captchaToken) emit('update:captchaToken', value);
    },
    { immediate: true },
);
watch(problem, (value) => emit('update:captchaProblem', value), { immediate: true });
// 그림이 바뀌면(↻·제출 응답 뒤·만료 전 새로 받기) 앞 그림에 맞춰 넣은 글자는 비운다
watch(
    () => text.value?.hash,
    () => {
        textInput.value = '';
    },
);
// 한 번 쓰면 끝 — 제출 응답을 받으면(성공·실패 모두) 새 문제를 받아 다시 푼다(guest-captcha-contract 「화면 규칙」)
watch(
    () => props.submitting,
    (now, before) => {
        if (before && !now) void refresh();
    },
);

/** ↻ 다른 글자 · [다시] — 새 그림과 새 작업 증명 */
function changeText(): void {
    void refresh();
}
</script>
