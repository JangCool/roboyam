<template>
    <!--
        운영자 직접 개설 대화상자(아이로빗 추가 2026-11-30) — 소모임 목록(`/groups`)의 [소모임 만들기]. 승인 없이 바로 열린다.
        위에서 아래로: 모임장(회원 찾기 + 후보 목록 — 고른 회원이 모임장·첫 멤버) · 이름 · 소개 · 대표 이미지(선택) · 분류 → 게시판(켜진 게시판이 둘 이상일 때만) ·
        가입 방식 · 공개 범위(공개 범위 기능이 켜져 있을 때만, 기본 비공개) · 정원(운영 한도 범위) · 오프라인 모임.
        회원 개설 신청과 같은 칸이지만 동의 칸(규칙·오프라인·투자 고지)은 없다. 회원 개설 규칙(등급·1인 상한·해산 패널티·`group.create`)은 보지 않는다 — 후보의 「모임장 N곳」은 참고.
        탈퇴 회원은 후보에 없고, 정지·이메일 미인증·홍보 전용 회원은 보이지만 고를 수 없다(서버 `blocked` — 소모임 쓰기 자격과 같은 차례).
        서버 호출은 하지 않는다(`components.md`) — 부모가 `useGroupAdminCreate` 로 찾기(`search`)·올리기(`upload`)·만들기(`submit`)를 한다. 서버 칸 오류는 `fieldErrors.<칸>` 으로 칸 아래에.
    -->
    <Dialog :visible="visible" modal :draggable="false" :header="t('group.create.title')" :style="{ width: 'min(38rem, calc(100vw - 2rem))' }" @update:visible="(v: boolean) => emit('update:visible', v)">
        <div v-if="preparing" class="flex flex-col gap-3" role="status" :aria-label="t('common.loading')">
            <Skeleton v-for="n in 4" :key="n" height="2.5rem" />
        </div>

        <ErrorState v-else-if="!categories" :title="t('group.create.prepareFailed')" :description="prepareError" retry @retry="emit('retry')" />

        <EmptyState v-else-if="!categoryOptions.length" icon="pi pi-tags" :title="t('group.create.noBoardTitle')" :description="t('group.create.noBoardBody')">
            <Button as="router-link" :to="UtilGroup.CATEGORIES_PATH" :label="t('group.categoriesLink')" icon="pi pi-tags" size="small" />
        </EmptyState>

        <form v-else :id="formId" class="flex flex-col gap-4" novalidate @submit.prevent="submit">
            <p class="m-0 text-xs leading-relaxed text-muted-color">{{ t('group.create.lead') }}</p>

            <!-- 모임장 -->
            <div class="flex flex-col gap-1.5">
                <label :for="searchId" class="text-sm font-medium">{{ t('group.create.leader') }}</label>
                <IconField>
                    <InputIcon class="pi pi-search" aria-hidden="true" />
                    <InputText :id="searchId" v-model="query" type="search" maxlength="100" autocomplete="off" :placeholder="t('group.create.leaderSearch')" :disabled="busy" fluid @keydown.enter.prevent="emitSearch(true)" />
                </IconField>

                <div v-if="candidates !== null || searching || searchError" role="radiogroup" :aria-label="t('group.create.leaderList')" :aria-busy="searching" class="max-h-48 overflow-y-auto rounded-lg border border-(--line)">
                    <div v-if="searching && !candidates?.length" class="flex flex-col gap-2 p-3" role="status" :aria-label="t('common.loading')">
                        <Skeleton v-for="n in 3" :key="n" height="2rem" />
                    </div>
                    <p v-else-if="searchError" role="alert" class="m-0 px-3 py-4 text-center text-sm text-red-600 dark:text-red-400">{{ searchError }}</p>
                    <p v-else-if="!candidates?.length" class="m-0 px-3 py-4 text-center text-sm text-muted-color">{{ t('group.create.leaderEmpty') }}</p>
                    <template v-else>
                        <label
                            v-for="c in candidates"
                            :key="c.memberId"
                            class="flex items-center gap-3 border-b border-(--line) px-3 py-2 last:border-b-0"
                            :class="c.blocked || busy ? 'cursor-not-allowed opacity-60' : ['cursor-pointer hover:bg-(--p-content-hover-background)', leader?.memberId === c.memberId ? 'bg-(--p-content-hover-background)' : '']"
                        >
                            <RadioButton :model-value="leader?.memberId" :value="c.memberId" :name="`${formId}-leader`" :disabled="busy || Boolean(c.blocked)" @update:model-value="selectLeader(c)" />
                            <span class="flex min-w-0 flex-1 flex-col">
                                <span class="flex min-w-0 items-center gap-1.5">
                                    <span class="truncate text-sm font-medium">{{ c.nickname }}</span>
                                    <GradeBadge v-if="c.grade" :label="c.grade.label" :color="c.grade.color" :icon="c.grade.icon" size="small" />
                                </span>
                                <span class="truncate text-[11px] text-muted-color">
                                    <code class="tabular-nums">{{ c.memberId }}</code>
                                    <template v-if="c.email"> · {{ c.email }}</template>
                                </span>
                            </span>
                            <GroupTag v-if="c.blocked" :value="t(`group.create.blocked.${c.blocked}`)" severity="danger" />
                            <span v-else class="shrink-0 text-xs tabular-nums text-muted-color">{{ t('group.create.ledCount', { n: c.ledCount }) }}</span>
                        </label>
                    </template>
                </div>
                <p v-else class="m-0 text-xs text-muted-color">{{ t('group.create.leaderHint') }}</p>
                <p v-if="errors.leaderId" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ errors.leaderId }}</p>
                <!-- 고른 회원 — 찾기 결과가 바뀌어도 선택은 남는다 -->
                <p v-if="leader" class="m-0 flex flex-wrap items-center gap-x-2 text-xs">
                    <span class="text-muted-color">{{ t('group.create.leaderSelected') }}</span>
                    <span class="font-medium">{{ leader.nickname }}</span>
                    <span class="tabular-nums text-muted-color">{{ t('group.create.ledCount', { n: leader.ledCount }) }}</span>
                </p>
            </div>

            <!-- 이름 -->
            <LabeledField :label="t('group.create.name')" :hint="t('group.create.counter', { n: nameLength, max: NAME_MAX })" :error="errors.name">
                <template #default="{ id, describedBy, invalid }">
                    <InputText :id="id" v-model="form.name" autocomplete="off" :placeholder="t('group.create.namePlaceholder')" :disabled="busy" :invalid="invalid" :aria-describedby="describedBy" fluid />
                </template>
            </LabeledField>

            <!-- 소개 -->
            <LabeledField :label="t('group.create.description')" :hint="t('group.create.counter', { n: descriptionLength, max: DESCRIPTION_MAX })" :error="errors.description">
                <template #default="{ id, describedBy, invalid }">
                    <Textarea :id="id" v-model="form.description" rows="4" auto-resize :placeholder="t('group.create.descriptionPlaceholder')" :disabled="busy" :invalid="invalid" :aria-describedby="describedBy" fluid />
                </template>
            </LabeledField>

            <!-- 대표 이미지(선택) — 고르면 바로 올린다 -->
            <div class="flex flex-col gap-1.5">
                <span class="text-sm font-medium">{{ t('group.create.image') }} <small class="font-normal text-muted-color">· {{ t('group.create.optional') }}</small></span>
                <div class="flex items-center gap-3">
                    <button
                        type="button"
                        class="flex size-16 shrink-0 items-center justify-center overflow-hidden rounded-lg border border-(--line) focus-visible:outline-2 focus-visible:outline-primary disabled:opacity-60"
                        :class="image ? '' : 'border-dashed text-muted-color'"
                        :disabled="busy || uploading"
                        :aria-label="image ? t('group.create.imageChange') : t('group.create.imageUpload')"
                        @click="pickImage"
                    >
                        <img v-if="image" :src="image.url" alt="" class="size-full object-cover" />
                        <i v-else-if="uploading" class="pi pi-spin pi-spinner" aria-hidden="true" />
                        <i v-else class="pi pi-image text-xl" aria-hidden="true" />
                    </button>
                    <div class="flex min-w-0 flex-col gap-1">
                        <div class="flex flex-wrap gap-2">
                            <Button type="button" :label="image ? t('group.create.imageChange') : t('group.create.imageUpload')" size="small" severity="secondary" variant="outlined" :loading="uploading" :disabled="busy" @click="pickImage" />
                            <Button v-if="image" type="button" :label="t('group.create.imageClear')" size="small" severity="secondary" variant="text" :disabled="busy || uploading" @click="emit('clearImage')" />
                        </div>
                        <small class="text-xs text-muted-color">{{ t('group.create.imageHelp') }}</small>
                    </div>
                    <input ref="fileInput" type="file" accept="image/jpeg,image/png,image/webp,image/gif" class="hidden" @change="onFile" />
                </div>
                <p v-if="imageError || errors.imageFileId" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ imageError || errors.imageFileId }}</p>
            </div>

            <!-- 분류 → 게시판 -->
            <div class="grid gap-4 sm:grid-cols-2">
                <LabeledField :label="t('group.create.category')" :error="errors.boardId && !showBoardChoice ? errors.boardId : ''">
                    <template #default="{ id, describedBy, invalid }">
                        <Select :input-id="id" v-model="form.categoryId" :options="categoryOptions" option-label="name" option-value="id" :placeholder="t('group.create.categoryPlaceholder')" :disabled="busy" :invalid="invalid" :aria-describedby="describedBy" fluid />
                    </template>
                </LabeledField>
                <LabeledField v-if="showBoardChoice" :label="t('group.create.board')" :error="errors.boardId">
                    <template #default="{ id, describedBy, invalid }">
                        <Select :input-id="id" v-model="form.boardId" :options="boardOptions" option-label="name" option-value="boardId" :placeholder="t('group.create.boardPlaceholder')" :disabled="busy" :invalid="invalid" :aria-describedby="describedBy" fluid />
                    </template>
                </LabeledField>
            </div>
            <Message v-if="selectedBoard?.investmentNotice" severity="warn" variant="simple" size="small">{{ t('group.create.stockNote') }}</Message>

            <!-- 가입 방식 · 공개 범위 -->
            <div class="grid gap-4 sm:grid-cols-2">
                <fieldset class="m-0 min-w-0 border-0 p-0">
                    <legend class="mb-1.5 p-0 text-sm font-medium">{{ t('group.create.joinType') }}</legend>
                    <div class="flex flex-col gap-1.5">
                        <label v-for="option in JOIN_TYPES" :key="option" class="flex cursor-pointer items-center gap-2 text-sm">
                            <RadioButton v-model="form.joinType" :value="option" :name="`${formId}-join`" :disabled="busy" />
                            {{ t(`group.join.${option}`) }}
                        </label>
                    </div>
                </fieldset>
                <fieldset v-if="visibilityChoice" class="m-0 min-w-0 border-0 p-0">
                    <legend class="mb-1.5 p-0 text-sm font-medium">{{ t('group.create.visibility') }}</legend>
                    <div class="flex flex-col gap-1.5">
                        <label v-for="option in VISIBILITIES" :key="option" class="flex cursor-pointer items-center gap-2 text-sm">
                            <RadioButton v-model="form.visibility" :value="option" :name="`${formId}-visibility`" :disabled="busy" />
                            {{ t(`group.visibility.${option}`) }}
                        </label>
                    </div>
                </fieldset>
            </div>

            <!-- 정원 · 오프라인 -->
            <div class="grid gap-4 sm:grid-cols-2">
                <LabeledField :label="t('group.create.capacity')" :hint="t('group.create.capacityHint', { min: capacity.min, max: capacity.max })" :error="errors.capacity">
                    <template #default="{ id, describedBy, invalid }">
                        <div class="flex items-center gap-2">
                            <InputText :id="id" :model-value="form.capacity" inputmode="numeric" maxlength="3" autocomplete="off" class="w-24 text-right tabular-nums" :disabled="busy" :invalid="invalid" :aria-describedby="describedBy" @update:model-value="(v: string | undefined) => (form.capacity = (v ?? '').replace(/\D/g, ''))" />
                            <span class="text-sm text-muted-color">{{ t('group.unit.people') }}</span>
                        </div>
                    </template>
                </LabeledField>
                <fieldset class="m-0 min-w-0 border-0 p-0">
                    <legend class="mb-1.5 p-0 text-sm font-medium">{{ t('group.create.offline') }}</legend>
                    <div class="flex flex-col gap-1.5">
                        <label v-for="option in [false, true]" :key="String(option)" class="flex cursor-pointer items-center gap-2 text-sm">
                            <RadioButton v-model="form.offline" :value="option" :name="`${formId}-offline`" :disabled="busy" />
                            {{ option ? t('group.create.offlineYes') : t('group.create.offlineNo') }}
                        </label>
                    </div>
                </fieldset>
            </div>

            <Message severity="info" variant="simple" size="small">{{ t('group.create.notifyNote') }}</Message>
            <Message v-if="error" severity="error" size="small" role="alert">{{ error }}</Message>
        </form>

        <template #footer>
            <Button type="button" :label="t('common.cancel')" severity="secondary" variant="text" :disabled="busy" @click="emit('update:visible', false)" />
            <Button v-if="categories && categoryOptions.length" type="submit" :form="formId" :label="t('group.create.submit')" icon="pi pi-check" :loading="busy" :disabled="uploading || preparing" />
        </template>
    </Dialog>
</template>

<script setup lang="ts">
import type { GroupAdminCreateRequest, GroupImageUpload, GroupJoinType, GroupLeaderCandidate, GroupVisibility } from '~/composables/group/api/useGroupAdminApi.types';
import type { GroupCategoryItem } from '~/composables/group/api/useGroupCategoryApi.types';
import type { GroupRuleRange } from '~/composables/group/api/useGroupSettingsApi.types';
import UtilGroup from '~/utils/util-group';

interface Props {
    visible: boolean;
    /** 분류(켜진 게시판만 쓴다) — null 이면 못 받았다 */
    categories: GroupCategoryItem[] | null;
    capacity: GroupRuleRange;
    /** 공개 범위 기능이 켜져 있다 — 꺼져 있으면 비공개로 열린다 */
    visibilityChoice: boolean;
    preparing: boolean;
    prepareError: string;
    candidates: GroupLeaderCandidate[] | null;
    searching: boolean;
    searchError: string;
    image: GroupImageUpload | null;
    uploading: boolean;
    imageError: string;
    busy: boolean;
    error: string;
    /** 서버 칸 오류(`fields.<칸>`) */
    fieldErrors: Record<string, string>;
}

const props = defineProps<Props>();
const emit = defineEmits<{
    'update:visible': [value: boolean];
    retry: [];
    search: [q: string];
    upload: [file: File];
    clearImage: [];
    submit: [body: GroupAdminCreateRequest];
}>();

const NAME_MIN = 2;
const NAME_MAX = 20;
const DESCRIPTION_MAX = 500;
const DEFAULT_CAPACITY = 30;
const JOIN_TYPES: readonly GroupJoinType[] = ['OPEN', 'APPROVAL'];
const VISIBILITIES: readonly GroupVisibility[] = ['PRIVATE', 'PUBLIC'];

const { t } = useI18n();
const formId = useId();
const searchId = useId();

interface Form {
    name: string;
    description: string;
    categoryId: string | null;
    boardId: string | null;
    joinType: GroupJoinType;
    visibility: GroupVisibility;
    capacity: string;
    offline: boolean;
}

function emptyForm(): Form {
    return { name: '', description: '', categoryId: null, boardId: null, joinType: 'OPEN', visibility: 'PRIVATE', capacity: String(DEFAULT_CAPACITY), offline: false };
}

const form = reactive<Form>(emptyForm());
const query = ref('');
const leader = ref<GroupLeaderCandidate | null>(null);
/** 만들기를 한 번 눌렀다 — 그 뒤로 칸 아래에 화면 검사 문구를 보인다 */
const tried = ref(false);

// 열 때마다 빈 폼으로
watch(
    () => props.visible,
    (open) => {
        if (!open) return;
        Object.assign(form, emptyForm());
        query.value = '';
        leader.value = null;
        tried.value = false;
    },
);

/* ── 모임장 찾기 — 치는 동안 0.3초 쉬었다가, Enter 는 바로 ── */
let timer: ReturnType<typeof setTimeout> | null = null;
function emitSearch(now = false): void {
    if (timer) clearTimeout(timer);
    if (now) emit('search', query.value);
    else timer = setTimeout(() => emit('search', query.value), 300);
}
watch(query, () => emitSearch());
onBeforeUnmount(() => {
    if (timer) clearTimeout(timer);
});

function selectLeader(c: GroupLeaderCandidate): void {
    if (c.blocked || props.busy) return;
    leader.value = c;
}

/* ── 분류 → 게시판(켜진 것만) ── */
const categoryOptions = computed(() => (props.categories ?? []).filter((c) => c.boards.some((b) => b.active)));
const boardOptions = computed(() => categoryOptions.value.find((c) => c.id === form.categoryId)?.boards.filter((b) => b.active) ?? []);
const showBoardChoice = computed(() => boardOptions.value.length > 1);
const selectedBoard = computed(() => boardOptions.value.find((b) => b.boardId === form.boardId) ?? null);
// 분류를 바꾸면 게시판을 맞춘다 — 하나면 자동으로
watch(
    () => form.categoryId,
    () => {
        const boards = boardOptions.value;
        form.boardId = boards.length === 1 ? (boards[0]?.boardId ?? null) : boards.some((b) => b.boardId === form.boardId) ? form.boardId : null;
    },
);

/* ── 대표 이미지 ── */
const fileInput = ref<HTMLInputElement | null>(null);
function pickImage(): void {
    fileInput.value?.click();
}
function onFile(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (file) emit('upload', file);
}

/* ── 검사 ── */
const nameLength = computed(() => form.name.trim().length);
const descriptionLength = computed(() => form.description.trim().length);

const problems = computed<Partial<Record<string, string>>>(() => {
    const out: Partial<Record<string, string>> = {};
    if (!leader.value) out.leaderId = t('group.create.leaderRequired');
    if (nameLength.value < NAME_MIN || nameLength.value > NAME_MAX) out.name = t('group.create.nameRange', { min: NAME_MIN, max: NAME_MAX });
    if (descriptionLength.value < 1 || descriptionLength.value > DESCRIPTION_MAX) out.description = t('group.create.descriptionRange', { max: DESCRIPTION_MAX });
    if (!form.boardId) out.boardId = form.categoryId ? t('group.create.boardRequired') : t('group.create.categoryRequired');
    const capacity = Number(form.capacity);
    if (!form.capacity || capacity < props.capacity.min || capacity > props.capacity.max) out.capacity = t('group.create.capacityRange', { min: props.capacity.min, max: props.capacity.max });
    return out;
});

/** 칸 아래 문구 — 서버 문구가 먼저, 그다음 (한 번 눌렀으면) 화면 검사 */
const errors = computed<Partial<Record<string, string>>>(() => {
    const out: Partial<Record<string, string>> = { ...(tried.value ? problems.value : {}) };
    for (const [key, message] of Object.entries(props.fieldErrors)) out[key] = message;
    return out;
});

function submit(): void {
    tried.value = true;
    if (Object.keys(problems.value).length || !leader.value || !form.boardId || props.uploading) return;
    emit('submit', {
        leaderId: leader.value.memberId,
        name: form.name.trim(),
        description: form.description.trim(),
        boardId: form.boardId,
        joinType: form.joinType,
        visibility: props.visibilityChoice ? form.visibility : 'PRIVATE',
        capacity: Number(form.capacity),
        offline: form.offline,
        imageFileId: props.image?.fileId ?? null,
    });
}
</script>
