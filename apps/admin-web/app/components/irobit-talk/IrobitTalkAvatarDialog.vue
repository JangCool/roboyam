<template>
    <!--
        IROBIT 한 줄 토크 질문의 「아바타 줄」 창 — 「지금 홈에 걸린 질문」 칸의 [아바타 줄] 단추가 연다(사용자 2026-12-17 시안 확정 — 홈 가젯 질문 제목 오른쪽에 [청년 남·여] › [중년 남·여] › [노년 남·여]).
          · 미리보기: 가젯처럼 질문 제목 한 줄 + 오른쪽 아바타 줄(26px · 「›」 — `IrobitTalkAvatarLine`).
          · 단계(묶음): 더하기 · 빼기, 단계마다 고른 아바타(누르면 뺀다) + [고르기] → 아래에 카테고리 거르기 + 격자(누르면 넣고 다시 누르면 뺀다 — `AiAvatarPicker` 와 같은 격자 모양 · `PointShopAvatarThumb`).
          · 규칙(서버와 같다 — `UtilIrobitTalk.avatarProblem`): 단계 1~4 · 단계마다 1~3 · 합쳐 6 이하. 어기면 저장 단추를 막고 짧게 안내한다. [모두 지우기]는 이 창의 줄을 비우고, 그대로 저장하면 지운다(`[]`).
        고를 거리(`choices` — 카탈로그 정지 아바타, 올린 그림·움직이는 아바타 없음)는 페이지가 처음 고르기를 열 때 받아 내려 준다(`load-choices`). 받을 권한이 없으면(`choicesUnavailable`) 고르기만 막고 빼기·지우기는 된다.
        서버 호출은 페이지가 `submit` 을 받아 한다. 열 때마다 받은 줄로 새로 채운다.
    -->
    <Dialog
        :visible="visible"
        modal
        :draggable="false"
        :header="t('irobitTalk.avatarTitle')"
        :style="{ width: 'min(44rem, calc(100vw - 2rem))' }"
        @update:visible="(v: boolean) => emit('update:visible', v)"
    >
        <div class="flex flex-col gap-4">
            <p class="m-0 text-xs leading-relaxed text-muted-color">{{ t('irobitTalk.avatarLead', { groups: limit.groups, per: limit.perGroup, total: limit.total }) }}</p>

            <!-- 미리보기 — 홈 가젯 질문 줄과 같은 모양 -->
            <div class="flex flex-col gap-1.5">
                <span class="text-sm font-medium">{{ t('irobitTalk.avatarPreview') }}</span>
                <div class="flex min-w-0 items-center gap-2 rounded-lg border border-(--line) px-3.5 py-3" data-testid="irobit-talk-avatar-preview">
                    <span class="line-clamp-1 min-w-0 flex-1 text-base font-bold leading-snug tracking-[-0.01em]">{{ question }}</span>
                    <IrobitTalkAvatarLine v-if="filledGroups.length" class="-my-0.5" :groups="filledGroups" />
                </div>
                <small v-if="!filledGroups.length" class="text-xs text-muted-color">{{ t('irobitTalk.avatarNone') }}</small>
            </div>

            <!-- 단계(묶음) -->
            <div class="flex flex-col gap-2">
                <div class="flex items-center justify-between gap-2">
                    <span class="text-sm font-medium">{{ t('irobitTalk.avatarSteps') }}</span>
                    <span class="text-xs tabular-nums text-muted-color">{{ t('irobitTalk.avatarCount', { n: total, max: limit.total }) }}</span>
                </div>
                <ol v-if="draft.length" class="m-0 flex list-none flex-col gap-2 p-0">
                    <li
                        v-for="(group, gi) in draft"
                        :key="gi"
                        class="flex min-w-0 flex-wrap items-center gap-2 rounded-lg border px-3 py-2"
                        :class="active === gi ? 'border-primary bg-(--p-highlight-background)' : 'border-(--line)'"
                        :data-testid="`irobit-talk-avatar-step-${gi}`"
                    >
                        <span class="w-12 shrink-0 text-xs font-semibold">{{ t('irobitTalk.avatarStep', { n: gi + 1 }) }}</span>
                        <span v-if="group.length === 0" class="text-xs text-muted-color">{{ t('irobitTalk.avatarStepEmpty') }}</span>
                        <span v-else class="flex flex-wrap items-center gap-1">
                            <button
                                v-for="(id, i) in group"
                                :key="`${id}-${i}`"
                                type="button"
                                class="group relative inline-flex cursor-pointer rounded-full border-0 bg-transparent p-0 focus-visible:outline-2 focus-visible:outline-primary"
                                :aria-label="t('irobitTalk.avatarRemove', { name: nameOf(id) })"
                                :title="t('irobitTalk.avatarRemove', { name: nameOf(id) })"
                                :disabled="saving"
                                @click="removeAvatar(gi, i)"
                            >
                                <PointShopAvatarThumb :avatar-id="id" size="sm" />
                                <span class="absolute -top-1 -right-1 inline-grid size-3.5 place-items-center rounded-full bg-surface-700 text-white dark:bg-surface-200 dark:text-surface-900" aria-hidden="true">
                                    <i class="pi pi-times text-[8px]" />
                                </span>
                            </button>
                        </span>
                        <span class="ml-auto flex shrink-0 items-center gap-1">
                            <Button
                                type="button"
                                icon="pi pi-images"
                                :label="t('irobitTalk.avatarPick')"
                                size="small"
                                severity="secondary"
                                :variant="active === gi ? undefined : 'outlined'"
                                :disabled="saving || choicesUnavailable"
                                :aria-pressed="active === gi"
                                @click="openPicker(gi)"
                            />
                            <Button
                                type="button"
                                icon="pi pi-trash"
                                :aria-label="t('irobitTalk.avatarRemoveStep', { n: gi + 1 })"
                                :title="t('irobitTalk.avatarRemoveStep', { n: gi + 1 })"
                                size="small"
                                severity="secondary"
                                variant="text"
                                :disabled="saving"
                                @click="removeGroup(gi)"
                            />
                        </span>
                    </li>
                </ol>
                <Button
                    type="button"
                    icon="pi pi-plus"
                    :label="t('irobitTalk.avatarAddStep')"
                    size="small"
                    severity="secondary"
                    variant="outlined"
                    class="self-start"
                    :disabled="saving || !canAddGroup"
                    data-testid="irobit-talk-avatar-add-step"
                    @click="addGroup"
                />
                <p v-if="choicesUnavailable" class="m-0 text-xs text-muted-color">{{ t('irobitTalk.avatarUnavailable') }}</p>
            </div>

            <!-- 고르기 — 고른 단계에 넣는다(다시 누르면 뺀다) -->
            <div v-if="active !== null && !choicesUnavailable" class="flex flex-col gap-2 rounded-lg bg-surface-50 p-3 dark:bg-surface-900" data-testid="irobit-talk-avatar-picker">
                <div class="flex flex-wrap items-end justify-between gap-2">
                    <div class="flex min-w-0 flex-col gap-0.5">
                        <span class="text-sm font-medium">{{ t('irobitTalk.avatarPickTitle', { n: active + 1 }) }}</span>
                        <span class="text-xs text-muted-color">{{ t('irobitTalk.avatarPickHint', { per: limit.perGroup }) }}</span>
                    </div>
                    <div class="flex items-end gap-2">
                        <div class="flex flex-col gap-1">
                            <label :for="categoryId" class="text-xs text-muted-color">{{ t('aiMember.avatarCategory') }}</label>
                            <Select v-model="category" :input-id="categoryId" :options="categoryOptions" option-label="label" option-value="value" size="small" class="w-44" />
                        </div>
                        <Button type="button" :label="t('irobitTalk.avatarPickDone')" size="small" @click="active = null" />
                    </div>
                </div>
                <div v-if="choicesLoading && !choices" class="grid grid-cols-[repeat(auto-fill,minmax(5.5rem,1fr))] gap-2" role="status" :aria-label="t('common.loading')">
                    <Skeleton v-for="n in 12" :key="n" height="5.5rem" />
                </div>
                <ul v-else class="m-0 grid max-h-[40vh] list-none grid-cols-[repeat(auto-fill,minmax(5.5rem,1fr))] gap-2 overflow-y-auto p-0">
                    <li v-for="item in visibleChoices" :key="item.avatarId">
                        <button
                            type="button"
                            class="flex w-full cursor-pointer flex-col items-center gap-1 rounded-lg border bg-(--p-content-background) px-1 py-2 text-center hover:bg-surface-50 focus-visible:outline-2 focus-visible:outline-primary disabled:cursor-not-allowed disabled:opacity-50 dark:hover:bg-surface-900"
                            :class="inActive(item.avatarId) ? 'border-primary' : 'border-(--line)'"
                            :aria-pressed="inActive(item.avatarId)"
                            :disabled="saving || (!inActive(item.avatarId) && !canAddTo(active))"
                            @click="toggle(item.avatarId)"
                        >
                            <PointShopAvatarThumb :avatar-id="item.avatarId" size="md" />
                            <span class="line-clamp-2 text-[11px] leading-tight">{{ item.name }}</span>
                        </button>
                    </li>
                </ul>
            </div>

            <p v-if="problem" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400" data-testid="irobit-talk-avatar-problem">{{ UtilIrobitTalkMessages.avatarProblem(t, problem) }}</p>
            <p v-else-if="clearing" class="m-0 text-xs text-muted-color">{{ t('irobitTalk.avatarClearHint') }}</p>
            <Message v-if="formError" severity="error" variant="simple" size="small" role="alert">{{ formError }}</Message>
        </div>
        <template #footer>
            <Button type="button" icon="pi pi-eraser" :label="t('irobitTalk.avatarClearAll')" severity="danger" variant="text" class="mr-auto" :disabled="saving || draft.length === 0" @click="clearAll" />
            <Button type="button" :label="t('common.cancel')" severity="secondary" variant="text" :disabled="saving" @click="emit('update:visible', false)" />
            <Button type="button" icon="pi pi-check" :label="t('common.save')" :loading="saving" :disabled="problem !== null" data-testid="irobit-talk-avatar-save" @click="submit" />
        </template>
    </Dialog>
</template>

<script setup lang="ts">
import type { AiAvatarChoice } from '~/components/aimember/AiAvatarPicker.types';
import UtilIrobitTalk from '~/utils/util-irobit-talk';
import UtilIrobitTalkMessages from '~/utils/util-irobit-talk-messages';

interface Props {
    visible: boolean;
    /** 질문 제목(미리보기) */
    question?: string;
    /** 지금 저장된 아바타 줄(묶음마다 카탈로그 ID) */
    groups?: readonly (readonly string[])[];
    /** 고를 거리 — 아직 안 받았으면 null */
    choices?: AiAvatarChoice[] | null;
    choicesLoading?: boolean;
    /** 고를 거리를 받을 수 없다(권한 없음) */
    choicesUnavailable?: boolean;
    saving?: boolean;
    /** 서버 오류 한 줄 */
    formError?: string;
}

const props = withDefaults(defineProps<Props>(), { question: '', groups: () => [], choices: null, choicesLoading: false, choicesUnavailable: false, saving: false, formError: '' });
const emit = defineEmits<{ (e: 'update:visible', value: boolean): void; (e: 'load-choices'): void; (e: 'submit', groups: string[][]): void }>();

const { t, te } = useI18n();
const categoryId = useId();
const limit = UtilIrobitTalk.AVATAR_LIMIT;

/** 이 창에서 고치는 줄 */
const draft = ref<string[][]>([]);
/** 고르고 있는 단계(없으면 null — 격자를 감춘다) */
const active = ref<number | null>(null);
const category = ref<string>('ALL');

// 열 때마다 저장된 줄로 새로 채운다
watch(
    () => props.visible,
    (open) => {
        if (!open) return;
        draft.value = props.groups.map((g) => [...g]);
        active.value = null;
        category.value = 'ALL';
    },
    { immediate: true },
);

const total = computed(() => draft.value.reduce((n, g) => n + g.length, 0));
/** 미리보기 — 빈 단계는 빼고 */
const filledGroups = computed(() => draft.value.filter((g) => g.length > 0));
const problem = computed(() => UtilIrobitTalk.avatarProblem(draft.value));
/** 저장된 줄이 있는데 이 창에서 다 비웠다 — 저장하면 지운다 */
const clearing = computed(() => draft.value.length === 0 && props.groups.length > 0);
const canAddGroup = computed(() => draft.value.length < limit.groups && total.value < limit.total);

function canAddTo(gi: number | null): boolean {
    if (gi === null) return false;
    const group = draft.value[gi];
    return !!group && group.length < limit.perGroup && total.value < limit.total;
}

function inActive(id: string): boolean {
    return active.value !== null && (draft.value[active.value]?.includes(id) ?? false);
}

function nameOf(id: string): string {
    return props.choices?.find((c) => c.avatarId === id)?.name ?? id;
}

function openPicker(gi: number): void {
    if (active.value === gi) {
        active.value = null;
        return;
    }
    active.value = gi;
    // 고를 거리는 처음 열 때 페이지가 받는다
    if (!props.choices) emit('load-choices');
}

function addGroup(): void {
    if (!canAddGroup.value) return;
    draft.value = [...draft.value, []];
    if (!props.choicesUnavailable) openPicker(draft.value.length - 1);
}

function removeGroup(gi: number): void {
    draft.value = draft.value.filter((_, i) => i !== gi);
    if (active.value === gi) active.value = null;
    else if (active.value !== null && active.value > gi) active.value -= 1;
}

function removeAvatar(gi: number, index: number): void {
    draft.value = draft.value.map((g, i) => (i === gi ? g.filter((_, j) => j !== index) : g));
}

function toggle(id: string): void {
    const gi = active.value;
    if (gi === null) return;
    const group = draft.value[gi] ?? [];
    if (group.includes(id)) draft.value = draft.value.map((g, i) => (i === gi ? g.filter((v) => v !== id) : g));
    else if (canAddTo(gi)) draft.value = draft.value.map((g, i) => (i === gi ? [...g, id] : g));
}

function clearAll(): void {
    draft.value = [];
    active.value = null;
}

function categoryLabel(id: string): string {
    const key = `pointShop.avatarCategory.${id}`;
    return te(key) ? t(key) : id;
}

const categoryOptions = computed(() => {
    const ids: string[] = [];
    for (const c of props.choices ?? []) if (c.category && !ids.includes(c.category)) ids.push(c.category);
    return [{ value: 'ALL', label: t('aiMember.avatarCategoryAll') }, ...ids.map((value) => ({ value, label: categoryLabel(value) }))];
});

const visibleChoices = computed(() => (props.choices ?? []).filter((c) => category.value === 'ALL' || c.category === category.value));

function submit(): void {
    if (problem.value || props.saving) return;
    // 서버에 넘길 값은 평범한 배열로
    emit(
        'submit',
        draft.value.map((g) => [...g]),
    );
}
</script>
