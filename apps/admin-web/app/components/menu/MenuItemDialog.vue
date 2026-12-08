<template>
    <!--
        공개 사이트 메뉴의 항목 추가·수정 시트. 추가는 ① 연결 종류 고르기(준비 중 유형은 흐린 줄로만) → ② 대상 고르기 + 칸, 수정은 ②에서 시작한다.
        종류는 게시판 · 사이트 화면(목록에서 고르기 `BUILTIN` / 주소 직접 입력 `PATH` — 화면에서만 하나로 합쳤다) · 외부 링크(`UtilMenu.TARGET_KINDS`).
        수정할 때도 [종류 바꾸기]로 ①에 돌아가 다른 종류를 고를 수 있다 — 대상 칸만 비우고 이름·보이는 대상·탭·구분선은 그대로 둔다(`UtilMenu.retarget`). 같은 종류를 다시 고르면 고친 값 그대로 ②로 돌아간다.
        대상 고르기는 `MenuTargetPicker`(이 그룹에 이미 있는 게시판·앱 화면은 비활성 + 「○○ 폴더에 있음」).
        칸: 이름(게시판·목록의 사이트 화면은 비우면 대상 이름을 따라간다) · 영문명 · 글자 색·강조(`MenuTextStyleField`) · 넣을 곳(추가만) · 표시 여부 · 보이는 대상 · 모바일 탭(SIDE 그룹만) · 구분선.
        로그인이 필요한 앱 화면을 고르면 보이는 대상을 「로그인」으로 바꿔 준다(모두·비로그인으로는 저장할 수 없다).
        목록에서 고른 화면을 「주소 직접 입력」으로 바꾸면 이름이 필수가 되므로, 이름이 비었으면 그 화면 이름을 채운다. [적용]은 트리(저장 전)에만 반영한다.
        바로가기(`shortcut`)는 연결 게시판을 바꿀 수 없다 — 종류 바꾸기·대상 고르기 대신 게시판과 원래 자리만 보이고, 모바일 탭 칸이 없다(이름·영문명·보이기·보이는 대상·구분선은 고친다).
        로고 옆에 두기(SIDE 그룹, 바로가기 제외 — menu-logo-side-contract): 최상위 항목(넣을 곳 「맨 위」)일 때만 켤 수 있고, 그룹 안이면 안내 한 줄. 켜면 로고 옆 줄의 맨 뒤에 붙는다
          (순서는 트리 위 「로고 옆 메뉴」 목록에서 바꾼다). 한 그룹에 `LIMITS.logoSideMax` 개까지 — 다 찼으면 꺼진 항목은 켤 수 없다.
    -->
    <Dialog :visible="visible" modal :draggable="false" :header="header" :style="{ width: 'min(36rem, calc(100vw - 2rem))' }" @update:visible="(v: boolean) => emit('update:visible', v)">
        <!-- ① 연결 종류 -->
        <div v-if="step === 'TYPE'" class="flex flex-col gap-2">
            <p class="m-0 text-sm text-muted-color">{{ t('menuConfig.pickType') }}</p>
            <ul class="m-0 flex list-none flex-col gap-1.5 p-0">
                <li v-for="def in UtilMenu.TARGET_KINDS" :key="def.kind">
                    <button
                        type="button"
                        class="flex w-full items-start gap-3 rounded-lg border px-3 py-2.5 text-left hover:bg-surface-50 focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800"
                        :class="currentKind === def.kind ? 'border-primary' : 'border-(--line)'"
                        :aria-current="currentKind === def.kind ? 'true' : undefined"
                        @click="pickKind(def.kind)"
                    >
                        <i :class="def.icon" class="mt-0.5 text-sm text-primary" aria-hidden="true" />
                        <span class="min-w-0 flex-1">
                            <span class="block text-sm font-medium">{{ t(def.labelKey) }}</span>
                            <span class="block text-xs text-muted-color">{{ t(def.descKey) }}</span>
                        </span>
                        <MenuTag v-if="currentKind === def.kind" :value="t('menuConfig.currentKind')" />
                    </button>
                </li>
                <li v-for="def in UtilMenu.SOON_TYPES" :key="def.type" class="flex items-start gap-3 rounded-lg border border-dashed border-(--line) px-3 py-2.5 opacity-55" aria-disabled="true">
                    <i :class="def.icon" class="mt-0.5 text-sm text-muted-color" aria-hidden="true" />
                    <span class="min-w-0 flex-1">
                        <span class="flex items-center gap-2 text-sm font-medium">{{ t(def.labelKey) }} <MenuTag :value="t('menuConfig.soon')" /></span>
                        <span class="block text-xs text-muted-color">{{ t(def.descKey) }}</span>
                    </span>
                </li>
            </ul>
            <p v-if="item" class="m-0 text-xs text-muted-color">{{ t('menuConfig.changeKindHelp') }}</p>
        </div>

        <!-- ② 대상 + 칸 -->
        <form v-else-if="form" :id="formId" class="flex flex-col gap-4" novalidate @submit.prevent="apply">
            <!-- 바로가기 — 연결 게시판은 고정 -->
            <div v-if="form.shortcut" class="flex flex-col gap-1.5 rounded-lg border border-(--line) bg-surface-50 px-3 py-2.5 dark:bg-surface-900">
                <div class="flex min-w-0 flex-wrap items-center gap-2">
                    <MenuTag :value="t('menuConfig.shortcutTag')" severity="info" icon="pi pi-clone" />
                    <span class="min-w-0 truncate text-sm font-medium">{{ targetName }}</span>
                    <code class="text-[11px] text-muted-color">{{ UtilMenu.targetText(form, ctx) }}</code>
                </div>
                <p v-if="shortcutOrigin" class="m-0 text-xs text-muted-color">{{ shortcutOrigin }}</p>
                <p class="m-0 text-xs text-muted-color">{{ t('menuConfig.shortcutBoardLocked') }}</p>
            </div>

            <div v-if="!form.shortcut" class="flex items-center gap-2">
                <i :class="typeDef?.icon" class="text-sm text-primary" aria-hidden="true" />
                <span class="text-sm font-medium">{{ typeDef ? t(typeDef.labelKey) : form.targetType }}</span>
                <Button type="button" :label="t('menuConfig.changeType')" size="small" severity="secondary" variant="text" class="ml-auto" @click="step = 'TYPE'" />
            </div>

            <MenuTargetPicker
                v-if="!form.shortcut"
                v-model:target-type="form.targetType"
                v-model:target-id="form.targetId"
                v-model:target-key="form.targetKey"
                v-model:path="form.path"
                v-model:href="form.href"
                v-model:new-tab="form.newTab"
                :ctx="ctx"
                :linked-note="linkedNote"
                :errors="pickerErrors"
                @builtin="pickBuiltin"
            />

            <div v-if="!item" class="flex flex-col gap-1.5">
                <label :for="`${formId}-parent`" class="text-sm font-medium">{{ t('menuConfig.field.parent') }}</label>
                <Select :input-id="`${formId}-parent`" v-model="parentValue" :options="parents" option-label="label" option-value="value" fluid />
            </div>

            <LabeledField :label="t('menuConfig.field.label')" :hint="needsLabel ? t('menuConfig.labelHint', { max: UtilMenu.LIMITS.labelMax }) : t('menuConfig.optional')" :help="followHelp" :error="errorOf('label')">
                <template #default="{ id, describedBy, invalid }">
                    <InputText :id="id" v-model="form.label" :invalid="invalid" :aria-describedby="describedBy" :aria-required="needsLabel" :placeholder="targetName" autocomplete="off" fluid />
                </template>
            </LabeledField>

            <LabeledField :label="t('menuConfig.field.nameEn')" :hint="t('menuConfig.optional')" :error="errorOf('nameEn')">
                <template #default="{ id, describedBy, invalid }">
                    <InputText :id="id" v-model="form.nameEn" :invalid="invalid" :aria-describedby="describedBy" autocomplete="off" fluid />
                </template>
            </LabeledField>

            <!--
                이름 모양 — 보통 글자 · 로고 글꼴 그림(achu-page-contract). 그림을 고르면 이 창이 이름(비었으면 따라가는 대상 이름)을 아이로빗 캐릭터 로고 글꼴(개구체)로 굳힌 그림을 만들어
                [적용] 때 항목에 싣는다 — 공개 메뉴는 글꼴 없이 그 그림을 그린다. 영어 화면에서 영문명을 보일 때는 보통 글자. 글꼴에 없는 글자가 있으면 그림을 만들 수 없다(적용을 막는다)
            -->
            <div class="flex flex-col gap-1.5">
                <span :id="`${formId}-name-style`" class="text-sm font-medium">{{ t('menuConfig.field.nameStyle') }}</span>
                <SelectButton v-model="form.nameStyle" :options="nameStyleOptions" option-label="label" option-value="value" :allow-empty="false" size="small" :aria-labelledby="`${formId}-name-style`" data-testid="menu-name-style" />
                <p class="m-0 text-xs leading-relaxed" :class="artError ? 'text-red-600 dark:text-red-400' : 'text-muted-color'" :role="artError ? 'alert' : undefined">{{ artError || nameStyleHelp }}</p>
            </div>

            <!-- 글자 색 · 강조(굵게 · 배지) — 서버 칸 오류(`…textColor`·`…badge`)도 칸 아래 -->
            <MenuTextStyleField
                v-model:text-color="form.textColor"
                v-model:bold="form.bold"
                v-model:badge="form.badge"
                :sample-name="form.label.trim() ? localizedName(form.label.trim(), form.nameEn.trim() || null) : targetName"
                :text-color-error="errorOf('textColor') || (serverErrors.textColor ?? '')"
                :badge-error="errorOf('badge') || (serverErrors.badge ?? '')"
                :name-art="sampleArt"
                :dot-note="form.targetType === 'BOARD'"
            />

            <!-- 점 색 — 게시판이 아닌 항목(사이트 화면 · 외부 링크)의 이름 앞 점(●). 게시판 항목은 게시판 표시색을 따르므로 칸이 없다(shared V303) -->
            <div v-if="form.targetType !== 'BOARD'" class="flex flex-col gap-1.5" data-testid="menu-dot-color-field">
                <span :id="`${formId}-dot-color`" class="text-sm font-medium">{{ t('menuConfig.field.dotColor') }}</span>
                <PresetColorPicker
                    v-model="form.dotColor"
                    :labelledby="`${formId}-dot-color`"
                    :default-label="t('menuConfig.dotColorNone')"
                    :custom-label="t('menuConfig.textColorCustom')"
                    :pick-label="t('menuConfig.dotColorCustomPick')"
                    :input-label="t('menuConfig.dotColorCustomInput')"
                    testid-prefix="menu-dot-color"
                />
                <p class="m-0 text-xs leading-relaxed" :class="dotColorError ? 'text-red-600 dark:text-red-400' : 'text-muted-color'" :role="dotColorError ? 'alert' : undefined">
                    {{ dotColorError || t('menuConfig.dotColorHelp') }}
                </p>
            </div>

            <!-- 아이콘 — 이름 앞 점(●) 대신 그릴 선 아이콘(게시판 항목도, 색은 점과 같은 색 · 서버 칸 오류 `…icon` 도 칸 아래) -->
            <MenuIconField v-model="form.icon" :error="props.serverErrors.icon ?? ''" />

            <div class="flex items-center gap-2">
                <ToggleSwitch v-model="form.visible" :input-id="`${formId}-visible`" />
                <label :for="`${formId}-visible`" class="cursor-pointer text-sm">{{ t('menuConfig.field.visible') }}</label>
            </div>

            <MenuAudienceField v-model:audience="form.audience" v-model:min-grade="form.minGrade" :grades="ctx.grades" :audience-error="errorOf('audience')" :grade-error="errorOf('minGrade')" :help="audienceNote" />

            <div v-if="side && !form.shortcut" class="flex flex-col gap-1">
                <div class="flex items-center gap-2">
                    <ToggleSwitch v-model="form.mobileTab" :input-id="`${formId}-tab`" :disabled="tabsFull && !form.mobileTab" />
                    <label :for="`${formId}-tab`" class="cursor-pointer text-sm">{{ t('menuConfig.field.mobileTab') }}</label>
                </div>
                <p class="m-0 text-xs text-muted-color">{{ t('menuConfig.mobileTabHelp', { n: tabCount + (form.mobileTab ? 1 : 0), max: UtilMenu.LIMITS.mobileTabs }) }}</p>
            </div>

            <div v-if="side && !form.shortcut" class="flex flex-col gap-1">
                <div class="flex items-center gap-2">
                    <ToggleSwitch v-model="logoSide" :input-id="`${formId}-logo`" :disabled="!topLevel || (logoSideFull && !logoSide)" data-testid="menu-logo-side" />
                    <label :for="`${formId}-logo`" class="text-sm" :class="topLevel ? 'cursor-pointer' : 'text-muted-color'">{{ t('menuConfig.field.logoSide') }}</label>
                </div>
                <p class="m-0 text-xs text-muted-color">{{ logoSideHelp }}</p>
            </div>

            <MenuDividerField v-if="side" v-model="form.divider" :top-level="topLevel" />
        </form>

        <template #footer>
            <Button type="button" :label="t('common.cancel')" severity="secondary" variant="text" @click="emit('update:visible', false)" />
            <Button v-if="step === 'FORM'" type="submit" :form="formId" :label="t('menuConfig.apply')" />
        </template>
    </Dialog>
</template>

<script setup lang="ts">
import type { MenuNameArt } from '~/composables/menu/api/useMenuApi.types';
import type { MenuContext, MenuEditItem, MenuLinkedTarget, MenuProblemField, MenuTargetKind } from '~/utils/util-menu';
import UtilMenu from '~/utils/util-menu';
import UtilMenuMessages from '~/utils/util-menu-messages';
import UtilMenuTree from '~/utils/util-menu-tree';

interface Props {
    visible: boolean;
    /** 고칠 항목 — null 이면 새 항목 */
    item?: MenuEditItem | null;
    /** 넣을 곳 선택지(추가할 때만) — 값 `''` 은 최상위 */
    parents?: { value: string; label: string }[];
    /** 처음 고른 넣을 곳 */
    parentKey?: string;
    ctx: MenuContext;
    /** 이 그룹에 이미 연결된 게시판·앱 화면(`UtilMenu.linkedTargets`) */
    linked: Map<string, MenuLinkedTarget>;
    /** 이 항목을 뺀 모바일 탭 수 */
    tabCount?: number;
    /** 이 항목을 뺀 로고 옆 항목 수 */
    logoSideCount?: number;
    /** 고칠 항목이 최상위인가(구분선은 최상위만) — 추가할 때는 넣을 곳으로 정한다 */
    editTopLevel?: boolean;
    /** 바로가기를 고칠 때 원래 자리 안내(「원래 자리: 커뮤니티」) — 그 밖에는 빈 글자 */
    shortcutOrigin?: string;
    /** 지난 저장에서 서버가 이 항목에 준 칸 오류(칸 이름 → 문구, `UtilMenuTree.splitFieldErrors`) — 글자 색·배지 칸 아래에 보인다 */
    serverErrors?: Record<string, string>;
}

const props = withDefaults(defineProps<Props>(), { item: null, parents: () => [], parentKey: '', tabCount: 0, logoSideCount: 0, editTopLevel: true, shortcutOrigin: '', serverErrors: () => ({}) });
const emit = defineEmits<{ (e: 'update:visible', value: boolean): void; (e: 'save', item: MenuEditItem, parentKey: string | null): void }>();

const { t } = useI18n();
const { localizedName } = useLocalizedName();
const formId = useId();

const step = ref<'TYPE' | 'FORM'>('TYPE');
const form = ref<MenuEditItem | null>(null);
const parentValue = ref('');
const submitted = ref(false);
/** 로그인 필요 화면을 골라 보이는 대상을 바꿔 줬다 */
const audienceChanged = ref(false);

watch(
    () => props.visible,
    (open) => {
        if (!open) return;
        form.value = props.item ? UtilMenuTree.clone(props.item) : null;
        step.value = props.item ? 'FORM' : 'TYPE';
        parentValue.value = props.parentKey;
        submitted.value = false;
        audienceChanged.value = false;
    },
    { immediate: true },
);

// 목록에서 고른 화면을 「주소 직접 입력」으로 바꾸면 이름이 필수가 된다 — 비었으면 그 화면 이름을 채운다
watch(
    () => form.value?.targetType,
    (type, before) => {
        const value = form.value;
        if (!value || type !== 'PATH' || before !== 'BUILTIN' || value.label.trim()) return;
        const def = UtilMenu.builtinOf(value.targetKey);
        if (def) value.label = t(def.labelKey);
    },
);

const header = computed(() => (props.item?.shortcut ? t('menuConfig.shortcutEditTitle') : props.item ? t('menuConfig.itemEditTitle') : t('menuConfig.itemAddTitle')));
const side = computed(() => UtilMenu.isSide(props.ctx.placement));
const topLevel = computed(() => (props.item ? props.editTopLevel : parentValue.value === ''));
const typeDef = computed(() => (form.value ? UtilMenu.typeOf(form.value.targetType) : undefined));
const currentKind = computed(() => (form.value ? UtilMenu.kindOf(form.value.targetType) : undefined));
const needsLabel = computed(() => form.value?.targetType === 'PATH' || form.value?.targetType === 'URL');
const tabsFull = computed(() => props.tabCount >= UtilMenu.LIMITS.mobileTabs);
const logoSideFull = computed(() => props.logoSideCount >= UtilMenu.LIMITS.logoSideMax);
/** 로고 옆에 두기 — 켜면 원래 순서(이미 로고 옆이던 항목) 또는 맨 뒤, 끄면 null */
const logoSide = computed<boolean>({
    get: () => topLevel.value && form.value?.logoOrder != null,
    set: (on) => {
        if (form.value) form.value.logoOrder = on ? (props.item?.logoOrder ?? UtilMenu.LOGO_ORDER_LAST) : null;
    },
});
const logoSideHelp = computed(() => {
    if (!topLevel.value) return t('menuConfig.logoSideTopOnly');
    const max = UtilMenu.LIMITS.logoSideMax;
    if (logoSideFull.value && !logoSide.value) return t('menuConfig.logoSideFull', { max });
    return t('menuConfig.logoSideHelp', { n: props.logoSideCount + (logoSide.value ? 1 : 0), max });
});
const targetName = computed(() => (form.value ? UtilMenuMessages.targetName(t, form.value, props.ctx, localizedName) : ''));
const followHelp = computed(() => (needsLabel.value ? '' : targetName.value ? t('menuConfig.followHelp', { name: targetName.value }) : t('menuConfig.followHelpEmpty')));
const audienceNote = computed(() => (audienceChanged.value ? t('menuConfig.audienceAuto') : ''));
const nameStyleOptions = computed(() => [
    { value: 'TEXT', label: t('menuConfig.nameStyle.TEXT') },
    { value: 'LOGO', label: t('menuConfig.nameStyle.LOGO') },
]);
/** 견본에 그릴 이름 — 비었으면 따라가는 대상 이름 */
const sampleLabel = computed(() => (form.value?.label.trim() ? form.value.label.trim() : targetName.value));
const nameStyleHelp = computed(() => {
    if (form.value?.nameStyle !== 'LOGO') return t('menuConfig.nameStyleTextHelp');
    return artState.value === 'loading' ? t('menuConfig.nameArtLoading') : t('menuConfig.nameStyleLogoHelp');
});

// ── 이름 그림(로고 글꼴 그림) — 이름이 바뀌면 잠깐 기다렸다 다시 만든다. 만든 이름을 기억해 [적용] 때 같은 이름이면 그대로 쓴다 ──
const nameArt = useMenuNameArt();
const artState = ref<'idle' | 'loading' | 'ready' | 'unsupported' | 'failed'>('idle');
/** 지금 견본 그림과 그 그림을 만든 이름 */
const art = ref<{ name: string; value: MenuNameArt } | null>(null);
let artSeq = 0;
let artTimer: ReturnType<typeof setTimeout> | null = null;

/** 견본 그림 — 로고 글꼴 그림이고 지금 이름으로 만든 것이 있을 때만 */
const sampleArt = computed(() => (form.value?.nameStyle === 'LOGO' && art.value?.name === sampleLabel.value ? art.value.value : null));
const artError = computed(() => {
    if (form.value?.nameStyle !== 'LOGO') return '';
    if (artState.value === 'unsupported') return t('menuConfig.nameArtUnsupported');
    if (artState.value === 'failed') return t('menuConfig.nameArtFailed');
    return '';
});

/** 이 이름의 그림을 만든다(이미 만든 이름이면 그대로). 글꼴에 없는 글자면 null */
async function makeArt(name: string): Promise<MenuNameArt | null> {
    if (art.value?.name === name) return art.value.value;
    const mine = ++artSeq;
    artState.value = 'loading';
    try {
        const value = await nameArt.make(name);
        if (mine === artSeq) {
            art.value = value ? { name, value } : null;
            artState.value = value ? 'ready' : 'unsupported';
        }
        return value;
    } catch {
        if (mine === artSeq) artState.value = 'failed';
        return null;
    }
}

// 창을 열면(폼이 바뀌면) 저장된 그림을 그 이름의 그림으로 기억한다 — 이름을 고치지 않았으면 다시 만들지 않는다
watch(
    form,
    (value) => {
        art.value = value?.nameArt ? { name: sampleLabel.value, value: value.nameArt } : null;
        artState.value = 'idle';
    },
    { immediate: true },
);

watch(
    () => [form.value?.nameStyle, sampleLabel.value] as const,
    ([style, name]) => {
        if (artTimer) clearTimeout(artTimer);
        if (style !== 'LOGO' || !name) {
            artSeq++;
            artState.value = 'idle';
            return;
        }
        artTimer = setTimeout(() => void makeArt(name), 250);
    },
);
onBeforeUnmount(() => {
    if (artTimer) clearTimeout(artTimer);
});

/** 종류 고르기 — 같은 종류면 고친 값 그대로, 다른 종류면 대상 칸만 비운다(이미 만든 항목도 이름·보이는 대상 등은 그대로) */
function pickKind(kind: MenuTargetKind) {
    const def = UtilMenu.TARGET_KINDS.find((entry) => entry.kind === kind);
    if (!def) return;
    if (!form.value) form.value = UtilMenu.newItem(def.initialType);
    else if (UtilMenu.kindOf(form.value.targetType) !== kind) form.value = UtilMenu.retarget(form.value, def.initialType);
    step.value = 'FORM';
    submitted.value = false;
}

/** 이미 연결된 대상의 안내 — 「○○ 폴더에 있음」 · 「맨 위에 있음」. 이 항목 자신이면 없음 */
function linkedNote(id: string): string {
    const hit = props.linked.get(id);
    if (!hit || hit.itemKey === form.value?.key) return '';
    return hit.folderLabel ? t('menuConfig.inFolder', { name: hit.folderLabel }) : t('menuConfig.inTop');
}

function pickBuiltin(key: string | null) {
    if (!form.value) return;
    const def = UtilMenu.builtinOf(key);
    if (def?.loginRequired && !UtilMenu.isLoginAudience(form.value.audience)) {
        form.value.audience = 'MEMBER';
        audienceChanged.value = true;
    }
}

const problems = computed<Partial<Record<MenuProblemField, string>>>(() => {
    if (!form.value) return {};
    const out: Partial<Record<MenuProblemField, string>> = {};
    for (const [field, code] of Object.entries(UtilMenu.itemProblems(form.value, props.ctx.placement))) out[field as MenuProblemField] = UtilMenuMessages.problem(t, code);
    // 바로가기는 같은 게시판의 진짜 자리가 따로 있는 것이 정상이다 — 한 번 규칙은 진짜 자리끼리만
    const id = form.value.shortcut ? null : UtilMenu.linkId(form.value);
    if (id && linkedNote(id)) out.target = UtilMenuMessages.problem(t, 'TARGET_DUPLICATE');
    return out;
});

function errorOf(field: MenuProblemField): string {
    return submitted.value ? (problems.value[field] ?? '') : '';
}

const dotColorError = computed(() => errorOf('dotColor') || (props.serverErrors.dotColor ?? ''));

const pickerErrors = computed(() => ({ target: errorOf('target'), path: errorOf('path'), href: errorOf('href') }));

async function apply() {
    submitted.value = true;
    if (!form.value || Object.keys(problems.value).length) return;
    const value = form.value;
    // 로고 글꼴 그림 — 지금 이름(비었으면 대상 이름)으로 만든 그림을 싣는다. 만들 수 없으면 적용하지 않는다(칸 아래 안내)
    let built: MenuNameArt | null = null;
    if (value.nameStyle === 'LOGO') {
        if (artTimer) clearTimeout(artTimer);
        built = await makeArt(sampleLabel.value);
        if (!built || form.value !== value) return;
    }
    emit(
        'save',
        {
            ...value,
            label: value.label.trim(),
            nameEn: value.nameEn.trim(),
            path: value.path.trim(),
            href: value.href.trim(),
            textColor: UtilMenu.normalizeTextColor(value.textColor),
            dotColor: value.targetType === 'BOARD' ? null : UtilMenu.normalizeTextColor(value.dotColor),
            icon: UtilMenu.menuIcon(value.icon),
            badge: value.badge.trim(),
            minGrade: value.audience === 'GRADE_MIN' ? value.minGrade : null,
            mobileTab: side.value && value.mobileTab && !value.shortcut,
            // 로고 옆은 SIDE 그룹의 최상위 항목만(그룹 안에 넣으면 끈다)
            logoOrder: side.value && topLevel.value && !value.shortcut ? value.logoOrder : null,
            newTab: value.targetType === 'PATH' || value.targetType === 'URL' ? value.newTab : false,
            nameArt: built,
        },
        parentValue.value || null,
    );
    emit('update:visible', false);
}
</script>
