<template>
    <!--
        사이트 › 역사관(`/settings/history`, pioneer-history-contract 「역사관 — 규칙」·「API › admin」). 서버 호출은 `useHistoryAdminApi`.
        · 기록 목록(최근 것부터, 숨긴 기록 포함) — 날짜 · 종류 · 게시판 · 제목(영어 제목) · 회원 · 글 · 정정 · 숨김 여부. 종류·게시판으로 거르고 [더 보기]로 다음 쪽.
        · [운영 기록 쓰기] — 날짜 · 제목 · 영어 제목 · 게시판(선택) → 종류 OPS.
        · 줄마다 [정정 덧붙이기](원문은 그대로) · [숨기기]/[다시 보이기](사유 필수, 감사 기록). 기록은 지우지 않는다(실록 원칙 — 지우기 단추가 없다).
        권한: 화면 `history.read`(메뉴) · 쓰기·정정·숨김 `history.manage`. 게시판 고르기 목록은 `board.read` 가 있을 때만 받는다(없으면 게시판 거르기·고르기를 숨긴다).
    -->
    <div class="flex min-w-0 flex-col gap-4">
        <PageTitle :title="t('history.title')" :subtitle="t('history.subtitle')">
            <template v-if="canManage" #actions>
                <Button type="button" :label="t('history.create.action')" icon="pi pi-plus" size="small" data-testid="history-create" @click="openCreate" />
            </template>
        </PageTitle>

        <Message severity="info" variant="outlined" size="small" icon="pi pi-book">{{ t('history.neverDeleted') }}</Message>

        <!-- 거르기 -->
        <div class="flex flex-wrap items-center gap-3">
            <label :for="kindId" class="text-[13px] font-medium">{{ t('history.filter.kind') }}</label>
            <Select :input-id="kindId" v-model="kind" :options="kindOptions" option-label="label" option-value="value" size="small" class="w-48" @update:model-value="reload" />
            <template v-if="boardOptions.length">
                <label :for="boardFilterId" class="text-[13px] font-medium">{{ t('history.filter.board') }}</label>
                <Select
                    :input-id="boardFilterId"
                    v-model="boardSlug"
                    :options="boardOptions"
                    option-label="label"
                    option-value="slug"
                    :placeholder="t('history.filter.allBoards')"
                    show-clear
                    filter
                    size="small"
                    class="w-56"
                    @update:model-value="reload"
                />
            </template>
        </div>

        <!-- 기록 표 -->
        <div class="min-w-0 overflow-hidden rounded-xl border border-(--line) bg-(--p-content-background)">
            <DataTable :value="items" data-key="id" :loading="loading && items.length === 0" :size="prefs.density === 'compact' ? 'small' : undefined" scrollable :row-class="(row: AdminHistoryEntry) => (row.hidden ? 'opacity-60' : '')">
                <template #empty>
                    <ErrorState v-if="loadError" :title="t('history.loadFailed')" :description="loadError" retry :retrying="loading" @retry="reload" />
                    <div v-else-if="loading" class="h-32" aria-hidden="true" />
                    <EmptyState v-else icon="pi pi-book" :title="t('history.empty')" />
                </template>
                <Column :header="t('history.col.date')" style="min-width: 9rem">
                    <template #body="{ data }"><span class="text-[13px] tabular-nums">{{ time.full(data.occurredAt) }}</span></template>
                </Column>
                <Column :header="t('history.col.kind')" style="min-width: 8rem">
                    <template #body="{ data }">
                        <Tag :value="t(`history.kind.${data.kind}`)" :severity="kindSeverity(data.kind)" class="text-[11px]!" />
                    </template>
                </Column>
                <Column :header="t('history.col.board')" style="min-width: 8rem">
                    <template #body="{ data }">
                        <span v-if="data.board" class="text-[13px]" :class="data.board.gone ? 'text-muted-color' : ''">{{ data.board.name }}<template v-if="data.board.gone"> ({{ t('history.boardGone') }})</template></span>
                        <span v-else class="text-[13px] text-muted-color">—</span>
                    </template>
                </Column>
                <Column :header="t('history.col.title')" style="min-width: 18rem">
                    <template #body="{ data }">
                        <div class="flex min-w-0 flex-col gap-1">
                            <span class="text-[13px] font-medium">{{ data.title }}</span>
                            <span v-if="data.titleEn" class="text-[12px] text-muted-color">{{ data.titleEn }}</span>
                            <span v-if="data.members.length" class="text-[12px] text-muted-color">{{ membersText(data) }}</span>
                            <span v-if="data.post" class="text-[12px]">
                                <span v-if="data.post.deleted" class="text-muted-color">{{ data.post.title }} ({{ t('history.postDeleted') }})</span>
                                <NuxtLink v-else :to="{ path: '/posts', query: { post: data.post.id } }" class="text-(--p-primary-color) hover:underline">{{ data.post.title }}</NuxtLink>
                            </span>
                            <ul v-if="data.corrections.length" class="m-0 mt-1 flex list-none flex-col gap-1 border-l-2 border-amber-400 p-0 pl-2">
                                <li v-for="(c, i) in data.corrections" :key="i" class="text-[12px]">
                                    <span class="font-semibold">{{ t('history.correction.label') }}</span>
                                    <span class="ml-1 text-muted-color tabular-nums">{{ time.full(c.createdAt) }}</span>
                                    <p class="m-0 whitespace-pre-line">{{ c.body }}</p>
                                </li>
                            </ul>
                        </div>
                    </template>
                </Column>
                <Column :header="t('history.col.hidden')" style="min-width: 9rem">
                    <template #body="{ data }">
                        <div v-if="data.hidden" class="flex flex-col gap-0.5">
                            <Tag :value="t('history.hidden')" severity="warn" icon="pi pi-eye-slash" class="w-fit text-[11px]!" />
                            <span v-if="data.hiddenReason" class="text-[11px] text-muted-color">{{ data.hiddenReason }}</span>
                        </div>
                        <span v-else class="text-[12px] text-muted-color">{{ t('history.shown') }}</span>
                    </template>
                </Column>
                <Column v-if="canManage" style="width: 6rem">
                    <template #body="{ data }">
                        <div class="flex justify-end gap-1">
                            <Button type="button" icon="pi pi-pencil" severity="secondary" variant="text" size="small" rounded :aria-label="t('history.correction.action')" v-tooltip.top="t('history.correction.action')" @click="openCorrection(data)" />
                            <Button
                                type="button"
                                :icon="data.hidden ? 'pi pi-eye' : 'pi pi-eye-slash'"
                                severity="secondary"
                                variant="text"
                                size="small"
                                rounded
                                :aria-label="data.hidden ? t('history.unhide.action') : t('history.hide.action')"
                                v-tooltip.top="data.hidden ? t('history.unhide.action') : t('history.hide.action')"
                                @click="openHidden(data)"
                            />
                        </div>
                    </template>
                </Column>
            </DataTable>
        </div>

        <div v-if="nextCursor" class="flex justify-center">
            <Button type="button" :label="t('history.more')" icon="pi pi-angle-down" severity="secondary" variant="outlined" size="small" :loading="loading" :disabled="loading" @click="loadMore" />
        </div>

        <!-- 운영 기록 쓰기 -->
        <Dialog v-model:visible="createOpen" modal :draggable="false" :closable="!busy" :header="t('history.create.title')" :style="{ width: 'min(32rem, calc(100vw - 2rem))' }">
            <form :id="createFormId" class="flex flex-col gap-4" novalidate @submit.prevent="submitCreate">
                <LabeledField :label="t('history.create.occurredAt')" :error="createErrors.occurredAt ?? ''">
                    <template #default="{ id, describedBy, invalid }">
                        <AppDateTimePicker v-model="createForm.occurredAt" :input-id="id" :minute-step="10" :invalid="invalid" :described-by="describedBy" :disabled="busy" />
                    </template>
                </LabeledField>
                <LabeledField :label="t('history.create.titleLabel')" :hint="t('history.create.lengthHint', { n: createForm.title.trim().length, max: TITLE_MAX })" :error="createErrors.title ?? ''">
                    <template #default="{ id, describedBy, invalid }">
                        <InputText :id="id" v-model="createForm.title" :maxlength="TITLE_MAX" fluid :invalid="invalid" :aria-describedby="describedBy" :disabled="busy" autocomplete="off" aria-required="true" />
                    </template>
                </LabeledField>
                <LabeledField :label="t('history.create.titleEn')" :help="t('history.create.titleEnHelp')" :error="createErrors.titleEn ?? ''">
                    <template #default="{ id, describedBy, invalid }">
                        <InputText :id="id" v-model="createForm.titleEn" :maxlength="TITLE_MAX" fluid :invalid="invalid" :aria-describedby="describedBy" :disabled="busy" autocomplete="off" />
                    </template>
                </LabeledField>
                <LabeledField v-if="boardOptions.length" :label="t('history.create.board')" :help="t('history.create.boardHelp')" :error="createErrors.boardId ?? ''">
                    <template #default="{ id, describedBy, invalid }">
                        <Select
                            v-model="createForm.boardId"
                            :input-id="id"
                            :options="boardOptions"
                            option-label="label"
                            option-value="id"
                            :placeholder="t('history.create.noBoard')"
                            show-clear
                            filter
                            fluid
                            :invalid="invalid"
                            :aria-describedby="describedBy"
                            :disabled="busy"
                        />
                    </template>
                </LabeledField>
                <p class="m-0 flex items-start gap-2 text-xs leading-relaxed text-muted-color">
                    <i class="pi pi-info-circle mt-0.5" aria-hidden="true" />
                    <span>{{ t('history.create.notice') }}</span>
                </p>
                <Message v-if="createError" severity="error" variant="simple" size="small">{{ createError }}</Message>
            </form>
            <template #footer>
                <Button type="button" :label="t('common.cancel')" severity="secondary" variant="text" :disabled="busy" @click="createOpen = false" />
                <Button type="submit" :form="createFormId" :label="t('history.create.submit')" icon="pi pi-check" :loading="busy" :disabled="busy" />
            </template>
        </Dialog>

        <!-- 정정 덧붙이기 -->
        <MemberReasonDialog
            v-model:visible="correctionOpen"
            :title="t('history.correction.title')"
            :label="t('history.correction.body')"
            :submit-label="t('history.correction.submit')"
            submit-icon="pi pi-pencil"
            :notice="t('history.correction.notice')"
            :min="CORRECTION_MIN"
            :max="CORRECTION_MAX"
            :busy="busy"
            :error="actionError"
            :field-error="actionFieldError"
            @submit="submitCorrection"
        >
            <p v-if="target" class="m-0 rounded-lg bg-(--p-content-hover-background) px-3 py-2 text-sm">{{ target.title }}</p>
        </MemberReasonDialog>

        <!-- 숨기기·다시 보이기 -->
        <MemberReasonDialog
            v-model:visible="hiddenOpen"
            :title="target?.hidden ? t('history.unhide.title') : t('history.hide.title')"
            :label="t('history.hide.reason')"
            :submit-label="target?.hidden ? t('history.unhide.action') : t('history.hide.action')"
            :submit-icon="target?.hidden ? 'pi pi-eye' : 'pi pi-eye-slash'"
            :danger="!target?.hidden"
            :notice="target?.hidden ? t('history.unhide.notice') : t('history.hide.notice')"
            :min="REASON_MIN"
            :max="REASON_MAX"
            :busy="busy"
            :error="actionError"
            :field-error="actionFieldError"
            @submit="submitHidden"
        >
            <p v-if="target" class="m-0 rounded-lg bg-(--p-content-hover-background) px-3 py-2 text-sm">{{ target.title }}</p>
        </MemberReasonDialog>
    </div>
</template>

<script setup lang="ts">
import type { AdminHistoryEntry, HistoryKind, HistoryMember } from '~/composables/history/api/useHistoryAdminApi.types';
import { HISTORY_KINDS } from '~/composables/history/api/useHistoryAdminApi.types';

/** 한 쪽 크기 */
const PAGE_SIZE = 30;
/** 제목 최대 글자(가정 — 판정은 서버) */
const TITLE_MAX = 120;
/** 정정·숨김 사유 길이(가정 — 판정은 서버) */
const CORRECTION_MIN = 2;
const CORRECTION_MAX = 1000;
const REASON_MIN = 2;
const REASON_MAX = 300;

const { t } = useI18n();
const api = useHistoryAdminApi();
const boardApi = useBoardApi();
const toast = useAppToast();
const errorOf = useApiErrorOf();
const { can } = useAdminPermission();
const { prefs } = useLayoutPrefs();
const { localizedName } = useLocalizedName();
const time = useDisplayTime();
const kindId = useId();
const boardFilterId = useId();
const createFormId = useId();

const canManage = computed(() => can('history.manage'));

/* ── 게시판 고르기 목록(권한이 있을 때만) ── */
const boards = ref<{ id: string; slug: string; name: string; nameEn: string | null }[]>([]);
const boardOptions = computed(() => boards.value.map((b) => ({ id: b.id, slug: b.slug, label: localizedName(b.name, b.nameEn) })));
async function loadBoards(): Promise<void> {
    if (!can('board.read')) return;
    try {
        boards.value = (await boardApi.list()).boards.map((b) => ({ id: b.id, slug: b.slug, name: b.name, nameEn: b.nameEn }));
    } catch {
        // 못 받아도 화면은 그대로(게시판 거르기·고르기만 숨는다)
    }
}

/* ── 거르기 ── */
const kind = ref<HistoryKind | ''>('');
const boardSlug = ref<string | null>(null);
const kindOptions = computed(() => [{ value: '', label: t('history.filter.allKinds') }, ...HISTORY_KINDS.map((k) => ({ value: k, label: t(`history.kind.${k}`) }))]);

function kindSeverity(value: HistoryKind): 'success' | 'warn' | 'info' | 'secondary' | 'contrast' {
    switch (value) {
        case 'PIONEER_CONFIRMED':
        case 'PIONEER_PASSED':
            return 'warn';
        case 'PIONEER_DEAD':
            return 'info';
        case 'MILESTONE':
            return 'success';
        case 'OPS':
            return 'contrast';
        default:
            return 'secondary';
    }
}

/* ── 목록 ── */
const items = ref<AdminHistoryEntry[]>([]);
const nextCursor = ref<string | null>(null);
const loading = ref(true);
const loadError = ref('');

let seq = 0;
async function fetchPage(cursor: string | null): Promise<void> {
    const mine = ++seq;
    loading.value = true;
    loadError.value = '';
    try {
        const page = await api.list({ kind: kind.value || null, board: boardSlug.value, cursor, size: PAGE_SIZE });
        if (mine !== seq) return;
        items.value = cursor ? [...items.value, ...page.items] : page.items;
        nextCursor.value = page.nextCursor;
    } catch (e) {
        if (mine !== seq) return;
        if (cursor) toast.error(errorOf(e).message, 8000);
        else loadError.value = errorOf(e).message;
    } finally {
        if (mine === seq) loading.value = false;
    }
}

function reload(): void {
    items.value = [];
    nextCursor.value = null;
    void fetchPage(null);
}
function loadMore(): void {
    if (nextCursor.value && !loading.value) void fetchPage(nextCursor.value);
}

/** 회원 줄 — 사망은 박제 닉네임 + 👻, 비공개는 「비공개 회원」, 탈퇴는 「탈퇴한 회원」 */
function memberLabel(m: HistoryMember): string {
    const name = m.private ? t('history.member.private') : (m.nickname ?? t('history.member.withdrawn'));
    const rank = m.rank != null ? t('history.member.rank', { rank: m.rank }) : '';
    return `${m.dead ? '👻 ' : ''}${name}${rank}`;
}
function membersText(entry: AdminHistoryEntry): string {
    return entry.members.map(memberLabel).join(', ');
}

void loadBoards();
reload();

/* ── 운영 기록 쓰기 ── */
const busy = ref(false);
const createOpen = ref(false);
const createForm = reactive({ occurredAt: '', title: '', titleEn: '', boardId: null as string | null });
const createErrors = ref<Record<string, string>>({});
const createError = ref('');

function openCreate(): void {
    Object.assign(createForm, { occurredAt: new Date().toISOString(), title: '', titleEn: '', boardId: null });
    createErrors.value = {};
    createError.value = '';
    createOpen.value = true;
}

async function submitCreate(): Promise<void> {
    if (busy.value) return;
    const errors: Record<string, string> = {};
    if (!createForm.occurredAt) errors.occurredAt = t('history.create.occurredAtRequired');
    if (!createForm.title.trim()) errors.title = t('history.create.titleRequired');
    createErrors.value = errors;
    createError.value = '';
    if (Object.keys(errors).length) return;
    busy.value = true;
    try {
        await api.create({ occurredAt: createForm.occurredAt, title: createForm.title.trim(), titleEn: createForm.titleEn.trim() || null, boardId: createForm.boardId });
        createOpen.value = false;
        toast.success(t('history.create.done'));
        reload();
    } catch (e) {
        const error = errorOf(e);
        if (error.fields && Object.keys(error.fields).length) createErrors.value = { ...error.fields };
        else createError.value = error.message;
    } finally {
        busy.value = false;
    }
}

/* ── 정정·숨김 ── */
const target = ref<AdminHistoryEntry | null>(null);
const correctionOpen = ref(false);
const hiddenOpen = ref(false);
const actionError = ref('');
const actionFieldError = ref('');

function resetAction(entry: AdminHistoryEntry): void {
    target.value = entry;
    actionError.value = '';
    actionFieldError.value = '';
}
function openCorrection(entry: AdminHistoryEntry): void {
    resetAction(entry);
    correctionOpen.value = true;
}
function openHidden(entry: AdminHistoryEntry): void {
    resetAction(entry);
    hiddenOpen.value = true;
}

async function submitCorrection(body: string): Promise<void> {
    const entry = target.value;
    if (!entry || busy.value) return;
    busy.value = true;
    try {
        await api.addCorrection(entry.id, { body });
        correctionOpen.value = false;
        // 다시 받지 않고 그 줄에만 덧붙인다(목록 위치를 지키려고)
        entry.corrections = [...entry.corrections, { body, createdAt: new Date().toISOString() }];
        toast.success(t('history.correction.done'));
    } catch (e) {
        const error = errorOf(e);
        if (error.fields?.body) actionFieldError.value = error.fields.body;
        else actionError.value = error.message;
    } finally {
        busy.value = false;
    }
}

async function submitHidden(reason: string): Promise<void> {
    const entry = target.value;
    if (!entry || busy.value) return;
    const hidden = !entry.hidden;
    busy.value = true;
    try {
        await api.setHidden(entry.id, { hidden, reason });
        hiddenOpen.value = false;
        entry.hidden = hidden;
        entry.hiddenReason = hidden ? reason : null;
        toast.success(hidden ? t('history.hide.done') : t('history.unhide.done'));
    } catch (e) {
        const error = errorOf(e);
        if (error.fields?.reason) actionFieldError.value = error.fields.reason;
        else actionError.value = error.message;
    } finally {
        busy.value = false;
    }
}

useSeoMeta({ title: () => t('history.title') });
</script>
