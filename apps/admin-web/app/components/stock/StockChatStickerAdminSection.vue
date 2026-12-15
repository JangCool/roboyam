<template>
    <!--
        주식 페이지 관리 「채팅 스티커」 탭(`/content/stock?tab=stickers`, docs/features/stock-chat-sticker-contract.md 「관리자」).
          ① 상품 표 — 순서(위 · 아래) · 그림 · 상품명 · 가격(지금 0, 읽기 전용) · 켜기(바로 저장) · 보낸 수 · 고치기 / 지우기.
             지우기는 확인 뒤 — 보낸 적이 있으면 서버가 지우지 않고 끄기만 한다(확인 문구도 그렇게).
          ② 더하기 · 고치기 창 — 상품명(필수 1~12자, 아무 글자 — 「5,000P」 가능) · 그림 올리기(GIF · PNG · WEBP · SVG, 1MB — 올린 즉시 파일 번호를 받아 저장 때 보낸다) · 켜기 · 가격(읽기 전용).
          ③ 설정 — 보내기 간격(초, 10~600) · 위 띠 머무는 시간(초, 30~3600). 떠 있는 저장 줄(`StickySaveBar`).
        권한: 보기 `site.read`(메뉴가 거른다), 바꾸기 `site.manage`(`canManage`) — 없으면 고치기 · 더하기 · 순서 · 켜기 · 저장 줄이 사라진다. 막는 것은 서버.
        처음 받기는 탭을 처음 열 때(`active`). 서버 API: `useStockAdminApi`(`/api/admin/stock/stickers`).
    -->
    <div class="flex min-w-0 flex-col gap-4">
        <!-- ① 상품 표 -->
        <AppGadget :title="t('stock.sticker.section')" anchor="stock-stickers">
            <template #actions>
                <Button type="button" :label="t('stock.refresh')" icon="pi pi-refresh" size="small" severity="secondary" variant="text" :loading="loading" @click="load" />
                <Button v-if="canManage && page" type="button" :label="t('stock.sticker.add')" icon="pi pi-plus" size="small" @click="openEdit(null)" />
            </template>
            <p class="m-0 mb-3 text-xs leading-relaxed text-muted-color">{{ t('stock.sticker.lead') }}</p>
            <ErrorState v-if="loadError && !page" :title="t('stock.loadFailed')" :description="loadError" retry :retrying="loading" @retry="load" />
            <DataTable v-else :value="page?.stickers ?? []" data-key="id" :loading="loading && !page" :size="prefs.density === 'compact' ? 'small' : undefined" scrollable class="min-w-0" data-testid="stock-chat-stickers">
                <template #empty>
                    <EmptyState icon="pi pi-gift" :title="t('stock.sticker.empty')" :description="canManage ? t('stock.sticker.emptyHint') : undefined" />
                </template>
                <Column :header="t('stock.sticker.colOrder')" style="width: 6rem">
                    <template #body="{ data, index }">
                        <span class="flex items-center gap-0.5">
                            <span class="w-5 text-center text-xs tabular-nums text-muted-color">{{ index + 1 }}</span>
                            <template v-if="canManage">
                                <Button type="button" icon="pi pi-angle-up" size="small" severity="secondary" variant="text" :aria-label="t('stock.sticker.moveUp', { name: data.name })" :disabled="index === 0 || working !== null" @click="move(data, 'UP')" />
                                <Button type="button" icon="pi pi-angle-down" size="small" severity="secondary" variant="text" :aria-label="t('stock.sticker.moveDown', { name: data.name })" :disabled="index === (page?.stickers.length ?? 0) - 1 || working !== null" @click="move(data, 'DOWN')" />
                            </template>
                        </span>
                    </template>
                </Column>
                <Column :header="t('stock.sticker.colImage')" style="width: 5rem">
                    <template #body="{ data }">
                        <span class="sticker-thumb flex size-12 items-center justify-center rounded-md">
                            <img :src="data.imageUrl" alt="" class="size-11 object-contain" loading="lazy" decoding="async" />
                        </span>
                    </template>
                </Column>
                <Column :header="t('stock.sticker.colName')" style="min-width: 9rem">
                    <template #body="{ data }">
                        <span class="font-medium">{{ data.name }}</span>
                    </template>
                </Column>
                <Column :header="t('stock.sticker.colPrice')" style="width: 7rem" body-class="tabular-nums">
                    <template #body="{ data }">{{ priceText(data.pricePoints) }}</template>
                </Column>
                <Column :header="t('stock.sticker.colEnabled')" style="width: 6rem">
                    <template #body="{ data }">
                        <ToggleSwitch v-if="canManage" :model-value="data.enabled" :aria-label="t('stock.sticker.enabledAria', { name: data.name })" :disabled="working !== null" @update:model-value="(v: boolean) => toggle(data, v)" />
                        <Tag v-else class="stock-tag" :value="data.enabled ? t('stock.sticker.on') : t('stock.sticker.off')" :severity="data.enabled ? 'success' : 'secondary'" />
                    </template>
                </Column>
                <Column :header="t('stock.sticker.colSent')" style="width: 7rem" body-class="tabular-nums">
                    <template #body="{ data }">{{ formatNumber(data.sentCount) }}</template>
                </Column>
                <Column v-if="canManage" style="width: 11rem" body-class="text-right">
                    <template #body="{ data }">
                        <span class="inline-flex gap-1">
                            <Button type="button" :label="t('stock.sticker.edit')" icon="pi pi-pencil" size="small" severity="secondary" variant="text" :aria-label="t('stock.sticker.editAria', { name: data.name })" :disabled="working !== null" @click="openEdit(data)" />
                            <Button type="button" :label="t('stock.sticker.remove')" icon="pi pi-trash" size="small" severity="danger" variant="text" :aria-label="t('stock.sticker.removeAria', { name: data.name })" :loading="working === `remove:${data.id}`" :disabled="working !== null" @click="remove(data)" />
                        </span>
                    </template>
                </Column>
            </DataTable>
        </AppGadget>

        <!-- ③ 설정 -->
        <form v-if="page && form" novalidate @submit.prevent="saveSettings">
            <AppGadget :title="t('stock.sticker.settingsSection')" anchor="stock-sticker-settings" :changes="settingsChanged" :invalid="Object.keys(settingsProblems).length">
                <div class="grid gap-4 sm:grid-cols-2">
                    <LabeledField :label="t('stock.sticker.interval')" :hint="t('stock.sticker.rangeHint', { min: INTERVAL_MIN, max: INTERVAL_MAX })" :help="t('stock.sticker.intervalHelp')" :error="settingsProblems.sendIntervalSec">
                        <template #default="{ id, describedBy, invalid }">
                            <InputNumber v-model="form.sendIntervalSec" :input-id="id" :min="INTERVAL_MIN" :max="INTERVAL_MAX" :suffix="t('stock.sticker.secSuffix')" :allow-empty="false" fluid :readonly="!canManage" :invalid="invalid" :aria-describedby="describedBy" />
                        </template>
                    </LabeledField>
                    <LabeledField :label="t('stock.sticker.pin')" :hint="t('stock.sticker.rangeHint', { min: PIN_MIN, max: PIN_MAX })" :help="t('stock.sticker.pinHelp')" :error="settingsProblems.pinSec">
                        <template #default="{ id, describedBy, invalid }">
                            <InputNumber v-model="form.pinSec" :input-id="id" :min="PIN_MIN" :max="PIN_MAX" :suffix="t('stock.sticker.secSuffix')" :allow-empty="false" fluid :readonly="!canManage" :invalid="invalid" :aria-describedby="describedBy" />
                        </template>
                    </LabeledField>
                </div>
            </AppGadget>
            <StickySaveBar
                v-if="canManage"
                :dirty="settingsChanged > 0"
                :saving="working === 'settings'"
                :count="settingsChanged"
                :error-count="Object.keys(settingsProblems).length"
                :error="settingsSaveError"
                revertable
                submit
                @revert="revertSettings"
            />
        </form>

        <!-- ② 더하기 · 고치기 창 -->
        <Dialog v-model:visible="editOpen" modal :header="editing ? t('stock.sticker.editTitle', { name: editing.name }) : t('stock.sticker.addTitle')" :style="{ width: 'min(28rem, 95vw)' }">
            <form class="flex flex-col gap-4" novalidate @submit.prevent="saveEdit">
                <LabeledField :label="t('stock.sticker.name')" :hint="t('stock.sticker.nameHint', { max: NAME_MAX })" :help="t('stock.sticker.nameHelp')" :error="editErrors.name">
                    <template #default="{ id, describedBy, invalid }">
                        <InputText :id="id" v-model="draft.name" :maxlength="NAME_MAX" autocomplete="off" :placeholder="t('stock.sticker.namePlaceholder')" fluid :invalid="invalid" :aria-describedby="describedBy" aria-required="true" @update:model-value="clearEdit('name')" />
                    </template>
                </LabeledField>

                <div class="flex flex-col gap-1.5">
                    <span class="text-sm font-semibold">{{ t('stock.sticker.image') }}</span>
                    <div class="flex items-center gap-3">
                        <span class="sticker-thumb flex size-20 shrink-0 items-center justify-center rounded-lg border border-surface-200 dark:border-surface-700">
                            <img v-if="draft.imageUrl" :src="draft.imageUrl" alt="" class="size-[4.5rem] object-contain" decoding="async" />
                            <i v-else class="pi pi-image text-2xl text-muted-color" aria-hidden="true" />
                        </span>
                        <div class="flex min-w-0 flex-col items-start gap-1">
                            <Button type="button" :label="draft.imageUrl ? t('stock.sticker.imageChange') : t('stock.sticker.imageUpload')" icon="pi pi-upload" size="small" variant="outlined" :loading="uploading" :disabled="working === 'edit'" @click="pickFile" />
                            <span class="text-xs text-muted-color">{{ t('stock.sticker.imageHint') }}</span>
                        </div>
                    </div>
                    <input ref="fileInput" type="file" :accept="IMAGE_ACCEPT" class="hidden" tabindex="-1" :aria-label="t('stock.sticker.imageUpload')" @change="onFileChange" />
                    <Message v-if="editErrors.image" severity="error" variant="simple" size="small">{{ editErrors.image }}</Message>
                </div>

                <label class="flex items-center justify-between gap-3">
                    <span class="text-sm font-semibold">{{ t('stock.sticker.enabled') }}</span>
                    <ToggleSwitch v-model="draft.enabled" :aria-label="t('stock.sticker.enabled')" />
                </label>

                <LabeledField :label="t('stock.sticker.price')" :help="t('stock.sticker.priceHelp')">
                    <template #default="{ id, describedBy }">
                        <InputText :id="id" :model-value="priceText(editing?.pricePoints ?? 0)" readonly fluid :aria-describedby="describedBy" />
                    </template>
                </LabeledField>

                <Message v-if="editFormError" severity="error" variant="simple" size="small">{{ editFormError }}</Message>
                <div class="flex justify-end gap-2">
                    <Button type="button" :label="t('common.cancel')" severity="secondary" variant="text" :disabled="working === 'edit'" @click="editOpen = false" />
                    <Button type="submit" :label="editing ? t('common.save') : t('stock.sticker.create')" icon="pi pi-check" :loading="working === 'edit'" :disabled="uploading" />
                </div>
            </form>
        </Dialog>
    </div>
</template>

<script setup lang="ts">
import type { StockChatStickerAdmin, StockChatStickerMove, StockChatStickerPage, StockChatStickerSettings } from '~/composables/stock/api/useStockAdminApi.types';

interface Props {
    /** 이 탭을 보고 있다 — 처음 열 때 한 번 받는다 */
    active?: boolean;
    /** 바꾸기 권한(`site.manage`) — 숨기는 것은 편의이고 막는 것은 서버다 */
    canManage?: boolean;
}

const props = withDefaults(defineProps<Props>(), { active: false, canManage: false });
const emit = defineEmits<{ (e: 'dirty', value: boolean): void }>();

const { t, locale } = useI18n();
const api = useStockAdminApi();
const toast = useAppToast();
const toApiError = useApiErrorOf();
const { confirm } = useConfirmDialog();
const { prefs } = useLayoutPrefs();

/** 서버 규칙과 같은 값(StockChatStickerAdminService · StockStickerImageUploadService) */
const NAME_MAX = 12;
const INTERVAL_MIN = 10;
const INTERVAL_MAX = 600;
const PIN_MIN = 30;
const PIN_MAX = 3600;
const IMAGE_MAX_BYTES = 1024 * 1024;
const IMAGE_ACCEPT = 'image/gif,image/png,image/webp,image/svg+xml,.gif,.png,.webp,.svg';
const IMAGE_EXT = /\.(gif|png|webp|svg)$/i;
const NOT_FOUND = 'STOCK_STICKER_NOT_FOUND';

const page = ref<StockChatStickerPage | null>(null);
const loading = ref(false);
const loadError = ref('');
let loaded = false;
const working = ref<'edit' | 'settings' | `remove:${string}` | `move:${string}` | `toggle:${string}` | null>(null);

function formatNumber(value: number): string {
    return new Intl.NumberFormat(locale.value).format(value);
}
function priceText(points: number): string {
    return t('stock.sticker.points', { n: formatNumber(points) });
}

async function load(): Promise<void> {
    loading.value = true;
    try {
        const next = await api.chatStickers();
        page.value = next;
        // 고치던 설정은 그대로 둔다
        if (!form.value || settingsChanged.value === 0) form.value = { ...next.settings };
        loadError.value = '';
        loaded = true;
    } catch (e) {
        loadError.value = toApiError(e).message;
        if (page.value) toast.error(loadError.value);
    } finally {
        loading.value = false;
    }
}

/** 한 줄 바꾸기(고치기 · 켜기 · 지우기에서 끈 것) */
function putRow(row: StockChatStickerAdmin): void {
    if (!page.value) return;
    const has = page.value.stickers.some((s) => s.id === row.id);
    const stickers = has ? page.value.stickers.map((s) => (s.id === row.id ? row : s)) : [...page.value.stickers, row];
    page.value = { ...page.value, stickers: [...stickers].sort((a, b) => a.sortOrder - b.sortOrder) };
}

/** 줄 일이 실패 — 없어진 상품이면 표를 다시 받는다 */
async function failRow(e: unknown): Promise<void> {
    const error = toApiError(e);
    toast.error(error.message);
    if (error.code === NOT_FOUND) await load();
}

// ── ① 순서 · 켜기 · 지우기 ──
async function move(row: StockChatStickerAdmin, direction: StockChatStickerMove): Promise<void> {
    if (!props.canManage || working.value) return;
    working.value = `move:${row.id}`;
    try {
        const next = await api.moveChatSticker(row.id, direction);
        if (page.value) page.value = { ...page.value, stickers: next.stickers };
    } catch (e) {
        await failRow(e);
    } finally {
        working.value = null;
    }
}

async function toggle(row: StockChatStickerAdmin, enabled: boolean): Promise<void> {
    if (!props.canManage || working.value) return;
    working.value = `toggle:${row.id}`;
    try {
        putRow(await api.updateChatSticker(row.id, { name: row.name, imageFileId: null, enabled }));
        toast.success(t(enabled ? 'stock.sticker.turnedOn' : 'stock.sticker.turnedOff', { name: row.name }));
    } catch (e) {
        await failRow(e);
    } finally {
        working.value = null;
    }
}

async function remove(row: StockChatStickerAdmin): Promise<void> {
    if (!props.canManage || working.value) return;
    const used = row.sentCount > 0;
    const ok = await confirm({
        title: t('stock.sticker.removeTitle', { name: row.name }),
        message: used ? t('stock.sticker.removeUsedMessage', { n: formatNumber(row.sentCount) }) : t('stock.sticker.removeMessage'),
        confirmLabel: used ? t('stock.sticker.turnOff') : t('stock.sticker.remove'),
        tone: 'danger',
    });
    if (!ok || working.value) return;
    working.value = `remove:${row.id}`;
    try {
        const res = await api.removeChatSticker(row.id);
        if (res.deleted) {
            if (page.value) page.value = { ...page.value, stickers: page.value.stickers.filter((s) => s.id !== row.id) };
            toast.success(t('stock.sticker.removed', { name: row.name }));
        } else {
            if (res.sticker) putRow(res.sticker);
            toast.success(t('stock.sticker.turnedOffKept', { name: row.name }));
        }
    } catch (e) {
        await failRow(e);
    } finally {
        working.value = null;
    }
}

// ── ② 더하기 · 고치기 창 ──
interface Draft {
    name: string;
    /** 올린 그림 파일 번호 — 고치기에서 null 이면 그림을 그대로 둔다 */
    imageFileId: string | null;
    /** 미리보기(저장된 주소 · 방금 올린 그림의 서버 주소) */
    imageUrl: string;
    enabled: boolean;
}

const editOpen = ref(false);
const editing = ref<StockChatStickerAdmin | null>(null);
const draft = ref<Draft>({ name: '', imageFileId: null, imageUrl: '', enabled: true });
const editErrors = ref<{ name?: string; image?: string }>({});
const editFormError = ref('');
const uploading = ref(false);
const fileInput = useTemplateRef<HTMLInputElement>('fileInput');

function openEdit(row: StockChatStickerAdmin | null): void {
    if (!props.canManage || working.value) return;
    editing.value = row;
    draft.value = row ? { name: row.name, imageFileId: null, imageUrl: row.imageUrl, enabled: row.enabled } : { name: '', imageFileId: null, imageUrl: '', enabled: true };
    editErrors.value = {};
    editFormError.value = '';
    editOpen.value = true;
}

function clearEdit(key: 'name' | 'image'): void {
    if (editErrors.value[key]) editErrors.value = { ...editErrors.value, [key]: undefined };
}

function pickFile(): void {
    if (uploading.value || working.value === 'edit') return;
    fileInput.value?.click();
}

async function onFileChange(event: Event): Promise<void> {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    // 같은 파일을 다시 고를 수 있게 비운다
    input.value = '';
    if (!file) return;
    clearEdit('image');
    if (!IMAGE_EXT.test(file.name)) {
        editErrors.value = { ...editErrors.value, image: t('stock.sticker.imageType') };
        return;
    }
    if (file.size > IMAGE_MAX_BYTES) {
        editErrors.value = { ...editErrors.value, image: t('stock.sticker.imageTooBig') };
        return;
    }
    uploading.value = true;
    try {
        const res = await api.uploadChatStickerImage(file);
        draft.value = { ...draft.value, imageFileId: res.fileId, imageUrl: res.url };
    } catch (e) {
        const error = toApiError(e);
        editErrors.value = { ...editErrors.value, image: error.fields?.file ?? error.message };
    } finally {
        uploading.value = false;
    }
}

/** 화면에서 먼저 보는 것 — 상품명 1~12자 · 더하기는 그림 필수(서버가 다시 본다) */
function draftProblems(): { name?: string; image?: string } {
    const out: { name?: string; image?: string } = {};
    const length = [...draft.value.name.trim()].length;
    if (length < 1 || length > NAME_MAX) out.name = t('stock.sticker.nameInvalid', { max: NAME_MAX });
    if (!editing.value && !draft.value.imageFileId) out.image = t('stock.sticker.imageRequired');
    return out;
}

async function saveEdit(): Promise<void> {
    if (!props.canManage || working.value || uploading.value) return;
    editFormError.value = '';
    const problems = draftProblems();
    editErrors.value = problems;
    if (problems.name || problems.image) return;
    working.value = 'edit';
    const body = { name: draft.value.name.trim(), imageFileId: draft.value.imageFileId, enabled: draft.value.enabled };
    try {
        const row = editing.value ? await api.updateChatSticker(editing.value.id, body) : await api.createChatSticker(body);
        putRow(row);
        editOpen.value = false;
        toast.success(t(editing.value ? 'stock.sticker.updated' : 'stock.sticker.added', { name: row.name }));
    } catch (e) {
        const error = toApiError(e);
        const name = error.fields?.name;
        const image = error.fields?.imageFileId ?? error.fields?.file;
        if (name || image) editErrors.value = { name, image };
        else editFormError.value = error.message;
        if (error.code === NOT_FOUND) {
            editOpen.value = false;
            toast.error(error.message);
            await load();
        }
    } finally {
        working.value = null;
    }
}

// ── ③ 설정 ──
const form = ref<StockChatStickerSettings | null>(null);
const settingsSaveError = ref('');
const settingsFields = ref<Record<string, string>>({});

const settingsChanged = computed(() => {
    const saved = page.value?.settings;
    const now = form.value;
    if (!saved || !now) return 0;
    return (['sendIntervalSec', 'pinSec'] as const).filter((k) => now[k] !== saved[k]).length;
});

/** 칸 오류 — 화면 범위 검사 먼저, 없으면 서버가 돌려준 칸 오류 */
const settingsProblems = computed<Record<string, string>>(() => {
    const now = form.value;
    const out: Record<string, string> = {};
    if (!now) return out;
    const inRange = (v: number, min: number, max: number) => Number.isInteger(v) && v >= min && v <= max;
    if (!inRange(now.sendIntervalSec, INTERVAL_MIN, INTERVAL_MAX)) out.sendIntervalSec = t('stock.sticker.rangeInvalid', { min: INTERVAL_MIN, max: INTERVAL_MAX });
    else if (settingsFields.value.sendIntervalSec) out.sendIntervalSec = settingsFields.value.sendIntervalSec;
    if (!inRange(now.pinSec, PIN_MIN, PIN_MAX)) out.pinSec = t('stock.sticker.rangeInvalid', { min: PIN_MIN, max: PIN_MAX });
    else if (settingsFields.value.pinSec) out.pinSec = settingsFields.value.pinSec;
    return out;
});

watch(
    () => form.value && { ...form.value },
    () => {
        settingsFields.value = {};
        settingsSaveError.value = '';
    },
);

function revertSettings(): void {
    if (page.value) form.value = { ...page.value.settings };
}

async function saveSettings(): Promise<void> {
    if (!props.canManage || !form.value || !page.value || working.value || settingsChanged.value === 0) return;
    if (Object.keys(settingsProblems.value).length) return;
    working.value = 'settings';
    settingsSaveError.value = '';
    try {
        const saved = await api.saveChatStickerSettings({ ...form.value });
        page.value = { ...page.value, settings: saved };
        form.value = { ...saved };
        toast.success(t('stock.sticker.settingsSaved'));
    } catch (e) {
        const error = toApiError(e);
        const fields = { ...(error.fields ?? {}) };
        if (fields.sendIntervalSec || fields.pinSec) {
            // 칸 오류는 입력값 감시가 비우기 전에 넣는다
            await nextTick();
            settingsFields.value = fields;
        } else {
            settingsSaveError.value = error.message;
        }
    } finally {
        working.value = null;
    }
}

watch(
    () => settingsChanged.value > 0,
    (dirty) => emit('dirty', dirty),
    { immediate: true },
);

watch(
    () => props.active,
    (active) => {
        if (active && !loaded && !loading.value) void load();
    },
    { immediate: true },
);
</script>

<style scoped>
/* 투명한 그림이 보이게 옅은 체크 바탕 */
.sticker-thumb {
    background-color: var(--p-surface-50);
    background-image: linear-gradient(45deg, var(--p-surface-100) 25%, transparent 25%), linear-gradient(-45deg, var(--p-surface-100) 25%, transparent 25%),
        linear-gradient(45deg, transparent 75%, var(--p-surface-100) 75%), linear-gradient(-45deg, transparent 75%, var(--p-surface-100) 75%);
    background-size: 12px 12px;
    background-position:
        0 0,
        0 6px,
        6px -6px,
        -6px 0;
}
:global(html[data-theme='dark']) .sticker-thumb {
    background-color: var(--p-surface-900);
    background-image: linear-gradient(45deg, var(--p-surface-800) 25%, transparent 25%), linear-gradient(-45deg, var(--p-surface-800) 25%, transparent 25%),
        linear-gradient(45deg, transparent 75%, var(--p-surface-800) 75%), linear-gradient(-45deg, transparent 75%, var(--p-surface-800) 75%);
}

/* 한글 글꼴 보정 — 알약 안에서 글자가 아래로 붙어 보이지 않게 글자만 올린다(components.md 2-4) */
.stock-tag :deep(.p-tag-label) {
    text-box: trim-both cap alphabetic;
    padding-block: var(--chip-label-pad);
    white-space: nowrap;
}
</style>
