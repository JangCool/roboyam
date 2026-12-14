<template>
    <!--
        회원 › 개척자(`/members/pioneers`, pioneer-history-contract 「개척자 — 규칙」·「API › admin」). 서버 호출은 `usePioneerAdminApi`.
        · 맨 위 설정 카드 — 기능 켜기 · 시작일 · 자리 수 · 확정 기간 · 최소 글자 · 강조 횟수·일수 · 한 사람 최대 게시판 · 포인트 배수. 구획 안 저장 줄(`SaveBar`, 이 구획만 저장).
        · 게시판 표 — 개척자 대상 토글(대상이 될 수 없는 게시판은 꺼진 채 비활성 + 까닭), 자리 주인 수·대기 수. 줄을 누르면 오른쪽 서랍에 그 게시판의 줄 전체.
        · 서랍 — 순위 · 회원 · 상태(PENDING/CONFIRMED/VOID/STEPPED_DOWN/DISQUALIFIED/DEAD) · 글 링크 · 끝난 사유. 살아 있는 줄은 [박탈](사유 필수, 되돌릴 수 없음).
          탈퇴한 개척자(DEAD)는 무겁지 않게 「👻 전설이 됨(탈퇴)」.
        권한: 화면 `pioneer.read`(메뉴) · 설정 저장·대상 토글·박탈 `pioneer.manage`.
    -->
    <div class="flex min-w-0 flex-col gap-4">
        <PageTitle :title="t('pioneer.title')" :subtitle="t('pioneer.subtitle')" />

        <!-- 설정 -->
        <AppGadget :title="t('pioneer.settings.title')">
            <div v-if="settingsError && !settings" class="py-2">
                <ErrorState :title="t('pioneer.settings.loadFailed')" :description="settingsError" retry @retry="loadSettings" />
            </div>
            <div v-else-if="!settings" class="grid gap-3 sm:grid-cols-3" aria-hidden="true">
                <Skeleton height="4rem" />
                <Skeleton height="4rem" />
                <Skeleton height="4rem" />
            </div>
            <form v-else class="flex flex-col gap-4" novalidate @submit.prevent="saveSettings">
                <div class="grid gap-4 sm:grid-cols-2">
                    <div class="flex items-start gap-3">
                        <ToggleSwitch v-model="form.enabled" :input-id="enabledId" :disabled="!canManage" :aria-describedby="`${enabledId}-help`" />
                        <div class="min-w-0">
                            <label :for="enabledId" class="text-sm font-medium">{{ t('pioneer.settings.enabled') }}</label>
                            <p :id="`${enabledId}-help`" class="m-0 mt-0.5 text-xs text-muted-color">{{ t('pioneer.settings.enabledHelp') }}</p>
                        </div>
                    </div>
                    <LabeledField :label="t('pioneer.settings.goLiveAt')" :help="t('pioneer.settings.goLiveAtHelp')" :error="settingsFieldErrors.goLiveAt ?? ''">
                        <template #default="{ id, describedBy, invalid }">
                            <AppDateTimePicker v-model="form.goLiveAt" :input-id="id" :minute-step="10" :readonly="!canManage" :invalid="invalid" :described-by="describedBy" />
                        </template>
                    </LabeledField>
                </div>
                <div class="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
                    <LabeledField v-for="field in numberFields" :key="field.key" :label="field.label" :help="field.help" :error="settingsFieldErrors[field.key] ?? ''">
                        <template #default="{ id, describedBy, invalid }">
                            <InputNumber
                                v-model="form[field.key]"
                                :input-id="id"
                                :min="field.range.min"
                                :max="field.range.max"
                                show-buttons
                                :suffix="field.suffix"
                                :disabled="!canManage"
                                :invalid="invalid"
                                :aria-describedby="describedBy"
                                input-class="w-24"
                            />
                        </template>
                    </LabeledField>
                </div>
                <p class="m-0 flex items-start gap-2 text-xs leading-relaxed text-muted-color">
                    <i class="pi pi-info-circle mt-0.5" aria-hidden="true" />
                    <span>{{ t('pioneer.settings.notice') }}</span>
                </p>
                <SaveBar v-if="canManage" :dirty="settingsDirty" :count="settingsChanged" :saving="settingsSaving" :error="settingsSaveError" @save="saveSettings" @revert="revertSettings" />
                <p v-else class="m-0 text-xs text-muted-color">{{ t('pioneer.readonlyNotice') }}</p>
            </form>
        </AppGadget>

        <!-- 게시판 표 -->
        <div class="min-w-0 overflow-hidden rounded-xl border border-(--line) bg-(--p-content-background)">
            <DataTable :value="boards" data-key="boardId" :loading="boardsLoading" :size="prefs.density === 'compact' ? 'small' : undefined" scrollable :row-class="() => 'cursor-pointer'" @row-click="(e) => openBoard(e.data)">
                <template #header>
                    <div class="flex flex-wrap items-center justify-between gap-2">
                        <span class="text-sm font-semibold">{{ t('pioneer.boards.title') }}</span>
                        <span class="text-xs text-muted-color">{{ t('pioneer.boards.help') }}</span>
                    </div>
                </template>
                <template #empty>
                    <ErrorState v-if="boardsError" :title="t('pioneer.boards.loadFailed')" :description="boardsError" retry :retrying="boardsLoading" @retry="loadBoards" />
                    <div v-else-if="boardsLoading" class="h-32" aria-hidden="true" />
                    <EmptyState v-else icon="pi pi-flag" :title="t('pioneer.boards.empty')" />
                </template>
                <Column :header="t('pioneer.boards.col.board')" style="min-width: 12rem">
                    <template #body="{ data }">
                        <div class="flex min-w-0 flex-col">
                            <span class="truncate text-[13px] font-medium">{{ boardName(data) }}</span>
                            <span class="truncate font-mono text-[11px] text-muted-color">{{ data.slug }} · {{ t(`board.kind.${data.kind}`) }}</span>
                        </div>
                    </template>
                </Column>
                <Column :header="t('pioneer.boards.col.enabled')" style="min-width: 14rem">
                    <template #body="{ data }">
                        <div class="flex items-center gap-2" @click.stop>
                            <ToggleSwitch
                                :model-value="data.allowed && data.pioneerEnabled"
                                :disabled="!canManage || !data.allowed || toggling === data.boardId"
                                :aria-label="t('pioneer.boards.toggleLabel', { name: boardName(data) })"
                                @update:model-value="(v: boolean) => toggleBoard(data, v)"
                            />
                            <span v-if="!data.allowed" class="text-[12px] text-muted-color">{{ blockReasonOf(data) }}</span>
                        </div>
                    </template>
                </Column>
                <Column :header="t('pioneer.boards.col.holders')" style="min-width: 7rem">
                    <template #body="{ data }">
                        <span class="text-[13px] tabular-nums">{{ t('pioneer.boards.holdersOf', { count: data.holders, slots }) }}</span>
                    </template>
                </Column>
                <Column :header="t('pioneer.boards.col.waiting')" style="min-width: 6rem">
                    <template #body="{ data }">
                        <span class="text-[13px] tabular-nums" :class="data.waiting === 0 ? 'text-muted-color' : ''">{{ data.waiting.toLocaleString(locale) }}</span>
                    </template>
                </Column>
                <Column style="width: 3.5rem">
                    <template #body="{ data }">
                        <Button type="button" icon="pi pi-angle-right" severity="secondary" variant="text" size="small" rounded :aria-label="t('pioneer.boards.open', { name: boardName(data) })" @click.stop="openBoard(data)" />
                    </template>
                </Column>
            </DataTable>
        </div>

        <!-- 게시판 한 곳의 줄 전체 -->
        <Drawer v-model:visible="drawerOpen" position="right" :aria-labelledby="drawerTitleId" :style="{ width: '52rem', maxWidth: '100vw' }">
            <template #header>
                <div class="min-w-0">
                    <h2 :id="drawerTitleId" class="m-0 truncate text-base font-semibold">{{ current ? t('pioneer.entries.title', { name: boardName(current) }) : '' }}</h2>
                    <p v-if="current" class="m-0 mt-0.5 text-xs text-muted-color">{{ t('pioneer.entries.summary', { holders: current.holders, slots, waiting: current.waiting }) }}</p>
                </div>
            </template>

            <ErrorState v-if="entriesError" :title="t('pioneer.entries.loadFailed')" :description="entriesError" retry :retrying="entriesLoading" @retry="loadEntries" />
            <div v-else-if="entriesLoading && entries.length === 0" class="flex flex-col gap-2" aria-hidden="true">
                <Skeleton v-for="n in 4" :key="n" height="3rem" />
            </div>
            <EmptyState v-else-if="entries.length === 0" icon="pi pi-flag" :title="t('pioneer.entries.empty')" :description="t('pioneer.entries.emptyHint')" />
            <ul v-else class="m-0 flex list-none flex-col p-0">
                <li v-for="entry in entries" :key="entry.entryId" class="flex flex-wrap items-start gap-3 border-b border-(--line) py-3 last:border-b-0" :class="UtilPioneer.isLive(entry.status) || entry.status === 'DEAD' ? '' : 'opacity-70'">
                    <!-- 순위 -->
                    <div class="flex w-10 shrink-0 flex-col items-center">
                        <span v-if="entry.rank != null" class="text-lg leading-none font-bold tabular-nums" :class="UtilPioneer.isHolder(entry, slots) ? 'text-amber-500' : 'text-muted-color'">{{ entry.rank }}</span>
                        <span v-else class="text-sm text-muted-color">—</span>
                    </div>

                    <div class="flex min-w-0 flex-1 flex-col gap-1">
                        <div class="flex flex-wrap items-center gap-2">
                            <span class="text-sm font-semibold">{{ memberName(entry) }}</span>
                            <Tag v-if="entry.status === 'DEAD'" :value="t('pioneer.status.DEAD')" :title="t('pioneer.deadTooltip')" severity="info" class="text-[11px]!" />
                            <Tag v-else :value="t(`pioneer.status.${entry.status}`)" :severity="UtilPioneer.severity(entry.status)" class="text-[11px]!" />
                            <Tag v-if="UtilPioneer.isHolder(entry, slots) && entry.status !== 'DEAD'" :value="entry.rank === 1 ? t('pioneer.entries.firstHolder') : t('pioneer.entries.holder')" severity="secondary" class="text-[11px]!" />
                            <Tag v-else-if="UtilPioneer.isWaiting(entry, slots)" :value="t('pioneer.entries.waiting')" severity="secondary" class="text-[11px]!" />
                        </div>

                        <!-- 글 -->
                        <div class="text-[12px]">
                            <template v-if="entry.post">
                                <span v-if="entry.post.deleted" class="text-muted-color line-through">{{ entry.post.title }}</span>
                                <NuxtLink v-else :to="{ path: '/posts', query: { post: entry.post.id } }" class="text-(--p-primary-color) hover:underline">{{ entry.post.title }}</NuxtLink>
                                <span v-if="entry.post.deleted" class="ml-1 text-muted-color">({{ t('pioneer.entries.postDeleted') }})</span>
                            </template>
                            <span v-else class="text-muted-color">{{ t('pioneer.entries.noPost') }}</span>
                        </div>

                        <!-- 시각 -->
                        <div class="flex flex-wrap gap-x-3 gap-y-0.5 text-[11px] text-muted-color tabular-nums">
                            <span>{{ t('pioneer.entries.queuedAt', { at: time.full(entry.queuedAt) }) }}</span>
                            <span v-if="entry.confirmedAt">{{ t('pioneer.entries.confirmedAt', { at: time.full(entry.confirmedAt) }) }}</span>
                            <span v-if="entry.endedAt">{{ t('pioneer.entries.endedAt', { at: time.full(entry.endedAt) }) }}</span>
                        </div>

                        <!-- 끝난 사유 -->
                        <p v-if="entry.endReason" class="m-0 text-[12px]" :class="entry.status === 'DISQUALIFIED' ? 'text-red-700 dark:text-red-400' : 'text-muted-color'">{{ t('pioneer.entries.endReason', { reason: entry.endReason }) }}</p>
                    </div>

                    <Button
                        v-if="canManage && UtilPioneer.canDisqualify(entry)"
                        type="button"
                        :label="t('pioneer.disqualify.action')"
                        icon="pi pi-ban"
                        severity="danger"
                        variant="outlined"
                        size="small"
                        :disabled="busy"
                        :data-testid="`pioneer-disqualify-${entry.entryId}`"
                        @click="openDisqualify(entry)"
                    />
                </li>
            </ul>
        </Drawer>

        <MemberReasonDialog
            v-model:visible="disqualifyOpen"
            :title="t('pioneer.disqualify.title')"
            :label="t('pioneer.disqualify.reason')"
            :submit-label="t('pioneer.disqualify.action')"
            submit-icon="pi pi-ban"
            danger
            :notice="t('pioneer.disqualify.notice')"
            :min="UtilPioneer.REASON_MIN"
            :max="UtilPioneer.REASON_MAX"
            :busy="busy"
            :error="disqualifyError"
            :field-error="disqualifyFieldError"
            @submit="submitDisqualify"
        >
            <Message severity="warn" variant="simple" size="small">{{ t('pioneer.disqualify.irreversible') }}</Message>
            <p v-if="disqualifyTarget && current" class="m-0 text-sm">
                {{ t('pioneer.disqualify.text', { name: memberName(disqualifyTarget), board: boardName(current), rank: disqualifyTarget.rank ?? '—' }) }}
            </p>
        </MemberReasonDialog>
    </div>
</template>

<script setup lang="ts">
import type { PioneerAdminBoard, PioneerAdminEntry, PioneerSettings } from '~/composables/pioneer/api/usePioneerAdminApi.types';
import UtilPioneer, { type PioneerNumberField, type PioneerRange } from '~/utils/util-pioneer';

const { t, locale } = useI18n();
const api = usePioneerAdminApi();
const toast = useAppToast();
const errorOf = useApiErrorOf();
const { can } = useAdminPermission();
const { prefs } = useLayoutPrefs();
const { localizedName } = useLocalizedName();
const { confirm } = useConfirmDialog();
const time = useDisplayTime();
const enabledId = useId();
const drawerTitleId = useId();

const canManage = computed(() => can('pioneer.manage'));

/* ── 설정 ── */
type SettingsForm = Omit<PioneerSettings, 'goLiveAt'> & { goLiveAt: string };

const settings = ref<PioneerSettings | null>(null);
const form = reactive<SettingsForm>({ enabled: false, goLiveAt: '', slots: 3, holdDays: 7, minBodyChars: 100, highlightPerMonth: 2, highlightDays: 3, maxBoardsPerMember: 3, pointMultiplier: 3, minLevel: 1, minPosts: 3 });
const settingsError = ref('');
const settingsSaving = ref(false);
const settingsSaveError = ref('');
const settingsFieldErrors = ref<Record<string, string>>({});

/** 숫자 칸 — 이름·안내·단위 */
const numberFields = computed<{ key: PioneerNumberField; label: string; help: string; suffix: string; range: PioneerRange }[]>(() => {
    const meta: Record<PioneerNumberField, { label: string; help: string; suffix: string }> = {
        slots: { label: t('pioneer.settings.slots'), help: t('pioneer.settings.slotsHelp'), suffix: t('pioneer.settings.seatSuffix') },
        holdDays: { label: t('pioneer.settings.holdDays'), help: t('pioneer.settings.holdDaysHelp'), suffix: t('pioneer.settings.daySuffix') },
        minBodyChars: { label: t('pioneer.settings.minBodyChars'), help: t('pioneer.settings.minBodyCharsHelp'), suffix: t('pioneer.settings.charSuffix') },
        highlightPerMonth: { label: t('pioneer.settings.highlightPerMonth'), help: t('pioneer.settings.highlightPerMonthHelp'), suffix: t('pioneer.settings.timesSuffix') },
        highlightDays: { label: t('pioneer.settings.highlightDays'), help: t('pioneer.settings.highlightDaysHelp'), suffix: t('pioneer.settings.daySuffix') },
        maxBoardsPerMember: { label: t('pioneer.settings.maxBoardsPerMember'), help: t('pioneer.settings.maxBoardsPerMemberHelp'), suffix: t('pioneer.settings.boardSuffix') },
        pointMultiplier: { label: t('pioneer.settings.pointMultiplier'), help: t('pioneer.settings.pointMultiplierHelp'), suffix: t('pioneer.settings.multiplierSuffix') },
        minLevel: { label: t('pioneer.settings.minLevel'), help: t('pioneer.settings.minLevelHelp'), suffix: t('pioneer.settings.levelSuffix') },
        minPosts: { label: t('pioneer.settings.minPosts'), help: t('pioneer.settings.minPostsHelp'), suffix: t('pioneer.settings.postSuffix') },
    };
    return UtilPioneer.NUMBER_FIELDS.map((key) => ({ key, ...meta[key], range: UtilPioneer.RANGES[key] }));
});

/** 보낼 값 — 시작일을 비우면 null(처음 켤 때 서버가 켠 시각으로 채운다) */
function toRequest(): PioneerSettings {
    return { ...toRaw(form), goLiveAt: form.goLiveAt || null };
}

const settingsChanged = computed(() => (settings.value ? UtilPioneer.changedCount(settings.value, toRequest()) : 0));
const settingsDirty = computed(() => settingsChanged.value > 0);
/** 자리 수 — 서랍·표의 「자리 주인 / 자리」. 저장한 값 기준 */
const slots = computed(() => settings.value?.slots ?? UtilPioneer.DEFAULT_SLOTS);

function assignSettings(value: PioneerSettings): void {
    Object.assign(form, { ...value, goLiveAt: value.goLiveAt ?? '' });
}

async function loadSettings(): Promise<void> {
    settingsError.value = '';
    try {
        const value = await api.settings();
        settings.value = value;
        assignSettings(value);
    } catch (e) {
        settingsError.value = errorOf(e).message;
    }
}

function revertSettings(): void {
    if (settings.value) assignSettings(settings.value);
    settingsSaveError.value = '';
    settingsFieldErrors.value = {};
}

async function saveSettings(): Promise<void> {
    if (!canManage.value || !settingsDirty.value || settingsSaving.value) return;
    settingsSaving.value = true;
    settingsSaveError.value = '';
    settingsFieldErrors.value = {};
    try {
        const saved = await api.saveSettings(toRequest());
        settings.value = saved;
        assignSettings(saved);
        toast.success(t('common.saved'));
    } catch (e) {
        const error = errorOf(e);
        if (error.fields) settingsFieldErrors.value = { ...error.fields };
        settingsSaveError.value = error.fields && Object.keys(error.fields).length ? '' : error.message;
    } finally {
        settingsSaving.value = false;
    }
}

onBeforeRouteLeave(async () => {
    if (!settingsDirty.value) return true;
    return confirm({ title: t('pioneer.settings.leaveTitle'), message: t('pioneer.settings.leaveMessage'), confirmLabel: t('pioneer.settings.leaveConfirm'), tone: 'danger' });
});

/* ── 게시판 표 ── */
const boards = ref<PioneerAdminBoard[]>([]);
const boardsLoading = ref(true);
const boardsError = ref('');
const toggling = ref<string | null>(null);

async function loadBoards(): Promise<void> {
    boardsLoading.value = true;
    boardsError.value = '';
    try {
        boards.value = await api.boards();
    } catch (e) {
        boardsError.value = errorOf(e).message;
    } finally {
        boardsLoading.value = false;
    }
}

function boardName(board: PioneerAdminBoard): string {
    return localizedName(board.name, board.nameEn ?? null);
}

/** 대상이 될 수 없는 까닭 — 서버가 코드(`blockReason`)를 주면 그것, 아니면 일반 안내 */
function blockReasonOf(board: PioneerAdminBoard): string {
    switch (board.blockReason) {
        case 'NOTICE':
            return t('pioneer.block.NOTICE');
        case 'OPS':
            return t('pioneer.block.OPS');
        case 'SECRET':
            return t('pioneer.block.SECRET');
        case 'ANONYMOUS':
            return t('pioneer.block.ANONYMOUS');
        case 'ADULT':
            return t('pioneer.block.ADULT');
        default:
            return t('pioneer.block.generic');
    }
}

async function toggleBoard(board: PioneerAdminBoard, value: boolean): Promise<void> {
    if (!canManage.value || !board.allowed || toggling.value) return;
    toggling.value = board.boardId;
    try {
        await api.setBoard(board.boardId, { pioneerEnabled: value });
        board.pioneerEnabled = value;
        toast.success(value ? t('pioneer.boards.turnedOn', { name: boardName(board) }) : t('pioneer.boards.turnedOff', { name: boardName(board) }));
    } catch (e) {
        toast.error(t('pioneer.boards.toggleFailed', { reason: errorOf(e).message }), 8000);
    } finally {
        toggling.value = null;
    }
}

void loadSettings();
void loadBoards();

/* ── 줄 서랍 ── */
const drawerOpen = ref(false);
const current = ref<PioneerAdminBoard | null>(null);
const entries = ref<PioneerAdminEntry[]>([]);
const entriesLoading = ref(false);
const entriesError = ref('');

let seq = 0;
async function loadEntries(): Promise<void> {
    const board = current.value;
    if (!board) return;
    const mine = ++seq;
    entriesLoading.value = true;
    entriesError.value = '';
    try {
        const list = await api.entries(board.boardId);
        if (mine !== seq) return;
        entries.value = UtilPioneer.sortEntries(list);
    } catch (e) {
        if (mine !== seq) return;
        entriesError.value = errorOf(e).message;
    } finally {
        if (mine === seq) entriesLoading.value = false;
    }
}

function openBoard(board: PioneerAdminBoard): void {
    current.value = board;
    entries.value = [];
    drawerOpen.value = true;
    void loadEntries();
}

/** 줄의 회원 이름 — 탈퇴한 개척자는 박제한 닉네임, 그 밖의 탈퇴는 「탈퇴한 회원」 */
function memberName(entry: PioneerAdminEntry): string {
    if (entry.status === 'DEAD') return entry.nicknameSnapshot ?? entry.member?.nickname ?? t('pioneer.withdrawn');
    return entry.member?.nickname ?? entry.nicknameSnapshot ?? t('pioneer.withdrawn');
}

/* ── 박탈 ── */
const busy = ref(false);
const disqualifyOpen = ref(false);
const disqualifyTarget = ref<PioneerAdminEntry | null>(null);
const disqualifyError = ref('');
const disqualifyFieldError = ref('');

function openDisqualify(entry: PioneerAdminEntry): void {
    disqualifyTarget.value = entry;
    disqualifyError.value = '';
    disqualifyFieldError.value = '';
    disqualifyOpen.value = true;
}

async function submitDisqualify(reason: string): Promise<void> {
    const entry = disqualifyTarget.value;
    if (!entry || busy.value) return;
    busy.value = true;
    try {
        await api.disqualify(entry.entryId, { reason });
        disqualifyOpen.value = false;
        toast.success(t('pioneer.disqualify.done', { name: memberName(entry) }));
        await Promise.all([loadEntries(), loadBoards()]);
        // 표를 다시 받았으니 서랍 머리의 수도 새 줄로
        const fresh = boards.value.find((b) => b.boardId === current.value?.boardId);
        if (fresh) current.value = fresh;
    } catch (e) {
        const error = errorOf(e);
        if (error.fields?.reason) disqualifyFieldError.value = error.fields.reason;
        else disqualifyError.value = error.message;
    } finally {
        busy.value = false;
    }
}

useSeoMeta({ title: () => t('pioneer.title') });
</script>
