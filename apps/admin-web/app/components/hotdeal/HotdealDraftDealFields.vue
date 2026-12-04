<template>
    <!--
        주소로 핫딜 쓰기 서랍의 딜 칸 — user-web 회원 글쓰기 딜 칸(`HotdealDealFields`)과 같은 차례·같은 뜻(admin-web 은 user-web 컴포넌트를 쓸 수 없어 따로 둔다):
          그림(바꾸기·지우기) · 제목 · 쇼핑몰 → 딜가(쿠폰 적용 뒤 실제 결제가·배송비 제외)·정상가(할인율 미리보기 · 경고 문턱 이상 경고) → 배송비 → 마감(비우면 N일 뒤 기간 종료) → 재고
          → 가격 기준(선택지 + 메모, 해외 직구면 「관부가세 포함」 — 0원 딜·할인율 경고면 필수) → 쿠폰 → 말머리 → 소개(AI 가 쓴 소개일 때만 「AI 초안」 꼬리표 — 비어 있으면 직접 쓰거나 [AI 소개 쓰기] 도움말).
        링크 칸·제휴 체크는 없다 — 주소는 초안을 만들 때 정해지고 제휴는 링크 규칙이 정한다(서랍 요약에 보인다).
        그리기만 한다: 칸 문제 문구(`errors`)는 부르는 쪽이 [게시]를 누를 때 채우고, 그림 파일은 `pick-image` 로 넘긴다(올리기는 부르는 화면).
    -->
    <fieldset class="m-0 flex min-w-0 flex-col gap-4 rounded-lg border border-(--line) p-3.5">
        <legend class="px-1 text-sm font-semibold">{{ t('hotdealDraft.field.legend') }}</legend>

        <!-- 그림 · 제목 · 쇼핑몰 -->
        <div class="grid gap-3 sm:grid-cols-[7rem_1fr]">
            <div class="flex flex-col gap-1.5">
                <span class="text-sm font-medium">{{ t('hotdealDraft.field.imageLabel') }}</span>
                <div class="relative grid aspect-square w-28 place-items-center overflow-hidden rounded-lg border border-(--line) bg-surface-50 text-center dark:bg-surface-800/60">
                    <img v-if="modelValue.image" :src="modelValue.image.url" :alt="t('hotdealDraft.imageAlt', { title: modelValue.title })" referrerpolicy="no-referrer" class="size-full object-cover" />
                    <span v-else-if="uploading" class="px-2 text-xs text-muted-color"><i class="pi pi-spin pi-spinner mb-1 block" aria-hidden="true" />{{ t('hotdealDraft.field.imageUploading') }}</span>
                    <span v-else class="px-2 text-xs text-muted-color"><i class="pi pi-image mb-1 block" aria-hidden="true" />{{ t('hotdealDraft.field.imageEmpty') }}</span>
                </div>
                <div v-if="!locked" class="flex flex-wrap gap-x-2 gap-y-0.5">
                    <button type="button" :class="LINK_BUTTON" :disabled="uploading" @click="fileInput?.click()">{{ modelValue.image ? t('hotdealDraft.field.imageReplace') : t('hotdealDraft.field.imageUpload') }}</button>
                    <button v-if="modelValue.image" type="button" :class="LINK_BUTTON" @click="patch({ image: null })">{{ t('hotdealDraft.field.imageRemove') }}</button>
                </div>
                <input ref="fileInput" type="file" accept="image/*" class="sr-only" tabindex="-1" aria-hidden="true" @change="onFile" />
                <p v-if="uploadError || errors.image" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ uploadError || errors.image }}</p>
            </div>

            <div class="flex min-w-0 flex-col gap-3">
                <div class="flex flex-col gap-1">
                    <label :for="`${uid}-title`" class="text-sm font-medium">{{ t('hotdealDraft.field.titleLabel') }}</label>
                    <InputText :id="`${uid}-title`" :model-value="modelValue.title" :invalid="Boolean(errors.title)" :disabled="locked || lockPost" autocomplete="off" fluid @update:model-value="patch({ title: String($event ?? '') })" @keydown.enter.prevent />
                    <p v-if="errors.title" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ errors.title }}</p>
                    <p v-else class="m-0 text-xs text-muted-color">{{ t('hotdealDraft.field.titleHelp') }}</p>
                </div>
                <div class="flex flex-col gap-1">
                    <div class="flex items-baseline justify-between gap-2">
                        <label :for="`${uid}-store`" class="text-sm font-medium">{{ t('hotdealDraft.field.storeLabel') }}</label>
                        <span class="text-xs tabular-nums text-muted-color">{{ modelValue.storeName.trim().length }} / {{ UtilHotdealUrlDraft.STORE_NAME_MAX }}</span>
                    </div>
                    <InputText
                        :id="`${uid}-store`"
                        :model-value="modelValue.storeName"
                        :maxlength="UtilHotdealUrlDraft.STORE_NAME_MAX"
                        :invalid="Boolean(errors.storeName)"
                        :disabled="locked"
                        autocomplete="off"
                        fluid
                        @update:model-value="patch({ storeName: String($event ?? '') })"
                        @keydown.enter.prevent
                    />
                    <p v-if="errors.storeName" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ errors.storeName }}</p>
                </div>
            </div>
        </div>

        <!-- 가격 -->
        <div class="grid gap-3 sm:grid-cols-2">
            <div class="flex flex-col gap-1">
                <label :for="`${uid}-deal`" class="text-sm font-medium">{{ t('hotdealDraft.field.dealPriceLabel') }}</label>
                <InputNumber
                    :input-id="`${uid}-deal`"
                    :model-value="modelValue.dealPrice"
                    :min="0"
                    :max-fraction-digits="0"
                    :suffix="t('hotdealDraft.field.wonSuffix')"
                    :invalid="Boolean(errors.dealPrice)"
                    :disabled="locked"
                    :aria-describedby="`${uid}-deal-help`"
                    fluid
                    @update:model-value="patch({ dealPrice: numberOrNull($event) })"
                />
                <p v-if="errors.dealPrice" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ errors.dealPrice }}</p>
                <p :id="`${uid}-deal-help`" class="m-0 text-xs leading-relaxed text-muted-color">{{ t('hotdealDraft.field.dealPriceHelp') }}</p>
            </div>
            <div class="flex flex-col gap-1">
                <label :for="`${uid}-normal`" class="text-sm font-medium">
                    {{ t('hotdealDraft.field.normalPriceLabel') }}<small class="ml-1 text-xs font-normal text-muted-color">{{ t('hotdealDraft.field.optional') }}</small>
                </label>
                <InputNumber
                    :input-id="`${uid}-normal`"
                    :model-value="modelValue.normalPrice"
                    :min="0"
                    :max-fraction-digits="0"
                    :suffix="t('hotdealDraft.field.wonSuffix')"
                    :invalid="Boolean(errors.normalPrice)"
                    :disabled="locked"
                    fluid
                    @update:model-value="patch({ normalPrice: numberOrNull($event) })"
                />
                <p v-if="errors.normalPrice" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ errors.normalPrice }}</p>
                <p v-else-if="discount !== null" class="m-0 text-xs font-semibold text-red-600 dark:text-red-400">{{ t('hotdealDraft.field.discountPreview', { n: discount }) }}</p>
            </div>
        </div>
        <Message v-if="discountWarn && !locked" severity="warn" :closable="false" size="small">{{ t('hotdealDraft.field.discountWarn', { n: discountWarnPercent }) }}</Message>

        <!-- 배송비 -->
        <div class="flex flex-col gap-1">
            <span :id="`${uid}-ship`" class="text-sm font-medium">{{ t('hotdealDraft.field.shippingLabel') }}</span>
            <div class="flex flex-wrap items-center gap-2">
                <SelectButton
                    :model-value="modelValue.shippingMode"
                    :options="shippingOptions"
                    option-label="label"
                    option-value="value"
                    :allow-empty="false"
                    :disabled="locked"
                    size="small"
                    :aria-labelledby="`${uid}-ship`"
                    @update:model-value="patch({ shippingMode: $event ?? modelValue.shippingMode })"
                />
                <InputNumber
                    v-if="modelValue.shippingMode === 'PAID'"
                    :model-value="modelValue.shippingFee"
                    :min="0"
                    :max-fraction-digits="0"
                    :suffix="t('hotdealDraft.field.wonSuffix')"
                    :invalid="Boolean(errors.shippingFee)"
                    :disabled="locked"
                    :aria-label="t('hotdealDraft.field.shippingFeeAria')"
                    size="small"
                    class="w-36"
                    @update:model-value="patch({ shippingFee: numberOrNull($event) })"
                />
            </div>
            <p v-if="errors.shippingFee" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ errors.shippingFee }}</p>
        </div>

        <!-- 마감(선택) -->
        <div class="flex flex-col gap-1">
            <div class="flex items-baseline justify-between gap-2">
                <label :for="`${uid}-ends`" class="text-sm font-medium">{{ t('hotdealDraft.field.endsLabel') }}</label>
                <button v-if="modelValue.endsAt && !locked" type="button" :class="LINK_BUTTON" @click="patch({ endsAt: '' })">{{ t('hotdealDraft.field.endsClear') }}</button>
            </div>
            <AppDateTimePicker
                :model-value="modelValue.endsAt"
                :input-id="`${uid}-ends`"
                :min="range.min"
                :max="range.max"
                :disabled="locked"
                :invalid="Boolean(errors.endsAt)"
                :placeholder="t('hotdealDraft.field.endsNone')"
                :described-by="`${uid}-ends-help`"
                :show-zone="false"
                class="max-w-xs"
                @update:model-value="patch({ endsAt: $event })"
            />
            <p v-if="errors.endsAt" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ errors.endsAt }}</p>
            <p :id="`${uid}-ends-help`" class="m-0 text-xs text-muted-color">{{ t('hotdealDraft.field.endsHelp', { days: autoExpireDays }) }}</p>
        </div>

        <!-- 재고 -->
        <div class="flex flex-col gap-1">
            <span :id="`${uid}-stock`" class="text-sm font-medium">{{ t('hotdealDraft.field.stockLabel') }}</span>
            <SelectButton
                :model-value="modelValue.stockState"
                :options="stockOptions"
                option-label="label"
                option-value="value"
                :allow-empty="false"
                :disabled="locked"
                size="small"
                :aria-labelledby="`${uid}-stock`"
                class="flex-wrap"
                @update:model-value="patch({ stockState: $event ?? modelValue.stockState })"
            />
            <p v-if="errors.stockState" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ errors.stockState }}</p>
        </div>

        <!-- 가격 기준(선택지 + 메모) -->
        <div class="flex flex-col gap-1.5">
            <span :id="`${uid}-basis`" class="text-sm font-medium">
                {{ t('hotdealDraft.field.priceBasisLabel') }}<small class="ml-1 text-xs font-normal" :class="basisRequired ? 'text-red-600 dark:text-red-400' : 'text-muted-color'">{{ basisRequired ? t('hotdealDraft.field.basisRequiredMark') : t('hotdealDraft.field.optional') }}</small>
            </span>
            <SelectButton
                :model-value="modelValue.priceBasisKind"
                :options="basisOptions"
                option-label="label"
                option-value="value"
                :allow-empty="true"
                :disabled="locked"
                :invalid="Boolean(errors.priceBasisKind)"
                size="small"
                :aria-labelledby="`${uid}-basis`"
                class="flex-wrap"
                @update:model-value="patch({ priceBasisKind: $event ?? null })"
            />
            <p v-if="errors.priceBasisKind" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ errors.priceBasisKind }}</p>
            <label v-if="modelValue.priceBasisKind === 'OVERSEAS'" class="inline-flex cursor-pointer items-center gap-2 text-sm">
                <Checkbox :model-value="modelValue.dutyIncluded" binary :input-id="`${uid}-duty`" :disabled="locked" @update:model-value="patch({ dutyIncluded: Boolean($event) })" />
                <span>{{ t('hotdealDraft.field.dutyIncluded') }}</span>
            </label>
            <InputText
                :model-value="modelValue.priceBasis"
                :maxlength="UtilHotdealUrlDraft.NOTE_MAX"
                :placeholder="t('hotdealDraft.field.priceBasisPlaceholder')"
                :invalid="Boolean(errors.priceBasis)"
                :disabled="locked"
                :aria-label="t('hotdealDraft.field.priceBasisMemoAria')"
                autocomplete="off"
                fluid
                @update:model-value="patch({ priceBasis: String($event ?? '') })"
                @keydown.enter.prevent
            />
            <p v-if="errors.priceBasis" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ errors.priceBasis }}</p>
            <p class="m-0 text-xs leading-relaxed text-muted-color">{{ t('hotdealDraft.field.priceBasisHelp') }}</p>
        </div>

        <!-- 쿠폰·적용 방법(선택) -->
        <div class="flex flex-col gap-1">
            <label :for="`${uid}-coupon`" class="text-sm font-medium">
                {{ t('hotdealDraft.field.couponLabel') }}<small class="ml-1 text-xs font-normal text-muted-color">{{ t('hotdealDraft.field.optional') }}</small>
            </label>
            <!-- 여러 줄 — 쿠폰·적립·카드 조건을 줄마다(사용자 2026-12-03, 빈 줄은 서버가 버린다) -->
            <Textarea
                :id="`${uid}-coupon`"
                :model-value="modelValue.couponNote"
                :maxlength="UtilHotdealUrlDraft.NOTE_MAX"
                :placeholder="t('hotdealDraft.field.couponPlaceholder')"
                :invalid="Boolean(errors.couponNote)"
                :disabled="locked"
                rows="2"
                auto-resize
                autocomplete="off"
                fluid
                @update:model-value="patch({ couponNote: String($event ?? '') })"
            />
            <p v-if="errors.couponNote" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ errors.couponNote }}</p>
        </div>

        <!-- 말머리 — 게시판에 말머리가 있을 때만(서버가 말머리를 받지 않았으면 「없음」으로 고를 수 있게 같이 보인다) -->
        <div v-if="prefixes.length || errors.prefixId" class="flex flex-col gap-1">
            <label :for="`${uid}-prefix`" class="text-sm font-medium">{{ t('hotdealDraft.field.prefixLabel') }}</label>
            <Select
                :model-value="modelValue.prefixId ?? NONE"
                :input-id="`${uid}-prefix`"
                :options="prefixOptions"
                option-label="label"
                option-value="value"
                :invalid="Boolean(errors.prefixId)"
                :disabled="locked || lockPost"
                class="w-48"
                @update:model-value="patch({ prefixId: $event === NONE ? null : $event })"
            />
            <p v-if="errors.prefixId" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ errors.prefixId }}</p>
        </div>

        <!-- 소개 — 「AI 초안」 꼬리표·안내는 AI 가 쓴 소개일 때만(`bodyByAi`), 비어 있으면 직접 쓰거나 [AI 소개 쓰기]를 누르라는 도움말 -->
        <div class="flex flex-col gap-1">
            <div class="flex flex-wrap items-center gap-2">
                <label :for="`${uid}-body`" class="text-sm font-medium">{{ t('hotdealDraft.field.bodyLabel') }}</label>
                <span v-if="bodyByAi" class="inline-flex items-center justify-center rounded bg-violet-100 px-1.5 py-1 text-[10px] font-semibold leading-none text-violet-800 dark:bg-violet-900/50 dark:text-violet-200"><span class="chip-label">{{ t('hotdealDraft.field.bodyAiTag') }}</span></span>
                <i v-if="rewriting" class="pi pi-spin pi-spinner text-xs text-muted-color" aria-hidden="true" />
            </div>
            <Textarea :id="`${uid}-body`" :model-value="modelValue.body" rows="8" auto-resize fluid :invalid="Boolean(errors.body)" :disabled="locked || lockPost || rewriting" @update:model-value="patch({ body: String($event ?? '') })" />
            <p v-if="errors.body" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ errors.body }}</p>
            <p v-else-if="bodyByAi" class="m-0 text-xs text-muted-color">{{ t('hotdealDraft.field.bodyHelp') }}</p>
            <p v-else-if="!locked && !lockPost && !modelValue.body.trim()" class="m-0 text-xs text-muted-color">{{ t('hotdealDraft.field.bodyEmptyHelp') }}</p>
        </div>
    </fieldset>
</template>

<script setup lang="ts">
import type { DealPriceBasis, DealStock } from '~/composables/hotdeal/api/useHotdealApi.types';
import type { UrlDraftPrefix } from '~/composables/hotdeal/api/useHotdealUrlDraftApi.types';
import UtilHotdealUrlDraft, { type DraftDealForm, type DraftShippingMode } from '~/utils/util-hotdeal-url-draft';

interface Props {
    modelValue: DraftDealForm;
    /** 칸 문제 문구(칸 이름 → 한 줄) — [게시] 때 부르는 쪽이 채운다 */
    errors?: Partial<Record<string, string>>;
    /** 모든 칸을 막는다(권한 없음 등) */
    locked?: boolean;
    /** 게시한 글 고치기 — 글 쪽 칸(제목·말머리·소개)만 막고 딜 칸은 연다 */
    lockPost?: boolean;
    /** 게시판의 말머리 */
    prefixes?: UrlDraftPrefix[];
    /** 할인율 경고 문턱 %(핫딜 설정) */
    discountWarnPercent?: number;
    /** 마감 없는 딜의 기간 종료 일수(핫딜 설정) */
    autoExpireDays?: number;
    /** 그림 올리는 중 · 올리기 실패 문구 */
    uploading?: boolean;
    uploadError?: string;
    /** AI 다시 쓰기 중 — 소개 칸을 막는다 */
    rewriting?: boolean;
    /** 지금 소개가 AI 가 쓴 글이다(손대지 않음) — 「AI 초안」 꼬리표·안내를 보인다. 판단은 부르는 화면 */
    bodyByAi?: boolean;
}

const props = withDefaults(defineProps<Props>(), {
    errors: () => ({}),
    locked: false,
    lockPost: false,
    prefixes: () => [],
    discountWarnPercent: 90,
    autoExpireDays: 30,
    uploading: false,
    uploadError: '',
    rewriting: false,
    bodyByAi: false,
});
const emit = defineEmits<{
    'update:modelValue': [value: DraftDealForm];
    /** 그림 파일을 골랐다 — 부르는 화면이 올리고 칸 값을 바꾼다 */
    'pick-image': [file: File];
}>();

const LINK_BUTTON = 'rounded px-0.5 text-xs font-semibold text-primary underline-offset-2 hover:underline focus-visible:outline-2 focus-visible:outline-primary disabled:opacity-50';
const NONE = '__none__';

const { t } = useI18n();
const uid = useId();
/** 마감으로 고를 수 있는 범위 — 칸을 연 때 기준(판정은 서버) */
const range = UtilHotdealUrlDraft.endsRange(Date.now());
const fileInput = ref<HTMLInputElement | null>(null);

const discount = computed(() => UtilHotdealUrlDraft.discountRate(props.modelValue));
const discountWarn = computed(() => UtilHotdealUrlDraft.discountWarn(props.modelValue, props.discountWarnPercent));
const basisRequired = computed(() => UtilHotdealUrlDraft.basisRequired(props.modelValue, props.discountWarnPercent));

const shippingOptions = computed(() =>
    UtilHotdealUrlDraft.SHIPPING_MODES.map((value: DraftShippingMode) => ({ value, label: t(value === 'FREE' ? 'hotdealDraft.field.shipFree' : value === 'UNKNOWN' ? 'hotdealDraft.field.shipUnknown' : 'hotdealDraft.field.shipPaid') })),
);
const stockOptions = computed(() => UtilHotdealUrlDraft.STOCKS.map((value: DealStock) => ({ value, label: t(`hotdeal.stockState.${value}`) })));
const basisOptions = computed(() => UtilHotdealUrlDraft.PRICE_BASES.map((value: DealPriceBasis) => ({ value, label: t(`hotdeal.priceBasisKind.${value}`) })));
const prefixOptions = computed(() => [{ value: NONE, label: t('hotdealDraft.field.prefixNone') }, ...props.prefixes.map((p) => ({ value: p.id, label: p.name }))]);

function patch(change: Partial<DraftDealForm>): void {
    emit('update:modelValue', { ...props.modelValue, ...change });
}

function numberOrNull(value: unknown): number | null {
    return typeof value === 'number' && Number.isFinite(value) ? value : null;
}

function onFile(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (file) emit('pick-image', file);
}
</script>
