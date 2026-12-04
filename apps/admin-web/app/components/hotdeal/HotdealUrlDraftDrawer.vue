<template>
    <!--
        주소로 핫딜 쓰기 서랍 — 목록 줄을 누르면 연다. 핫딜 글 서랍(`HotdealDetailDrawer`)과 같은 손놀림: 열리는 쪽은 `prefs.drawerPosition`, 목록을 가리지 않고(`modal=false`)
        열린 채 다른 줄을 누르면 그 초안으로 바뀐다. 서랍·목록 줄·떠 있는 창 밖을 누르면 닫는다(고친 칸은 부른 화면이 닫힐 때 저장한다).
        머리: 제목(없으면 주소의 호스트) · 이전/다음. 본문 맨 위 요약(`DrawerSummary`): 글쓴이 · 게시판 · 쇼핑몰 → 최종 호스트 · 제휴 링크 · 상태 · 만든 때 + 붙여 넣은 주소 열기.
        검수 대기·게시됨이면 주소 옆 [링크 바꾸기] — 처음에 빠뜨린 제휴 링크를 넣는다(`relink` — 서버가 링크를 다시 판정, 딜 칸은 그대로).
        상태별 본문:
          · 만드는 중 — 안내(AI 초안이면 「소개를 쓰는 중」까지) + 자리표시
          · 검수 대기 — (제휴 링크면 제휴 고지 안내) (하루 상한이면 안내) → 딜 칸(`HotdealDraftDealFields`) → 게시 전 확인 셋(① 평소 판매가보다 쌈(정가 대비 아님) — 참고용 다나와·폴센트 새 창 ② 실제 결제가 ③ 마감)
          · 실패 — 실패 이유(서버 문구) · 게시됨 — 언제 글 몇 번 + 「글 보기」(새 탭 — 사이트 공개 주소가 없으면 글 번호만).
            게시됨은 권한(`hotdeal.manage`)이 있으면 딜 칸·링크를 고쳐 바닥 [수정 저장]으로 실제 글에 반영한다(`save-post` · 링크 바꾸기도 고친 딜 칸과 함께 바로 저장 — 2026-12-04).
            제목·말머리·소개는 막는다(글 쪽 칸 — 여기서 고치지 않는다). 권한이 없으면 모든 칸을 막은 채 보인다.
          · 검수 대기인데 글쓴이가 없으면(설정이 비었거나 게시가 `409 HOTDEAL_DRAFT_AUTHOR_UNAVAILABLE`) 맨 위에 안내 + 핫딜 설정 링크. [게시]가 그 까닭으로 멈추면 부른 화면이 토스트를 띄우고 `scrollToTop()` 으로 이 안내를 보인다.
        바닥: 검수 대기 [삭제] [AI 다시 쓰기 — 소개가 비어 있으면 「AI 소개 쓰기」] [게시] · 게시됨 [수정 저장](바뀐 칸이 있을 때만) · 실패 [삭제] [다시 시도] — 권한(`hotdeal.manage`)이 없으면 단추 없이 읽기 전용 안내. [삭제]의 확인 창·호출은 부른 화면이 한다.
        [게시]는 막지 않는다 — 누르면 부른 화면이 칸 문제·빠진 체크를 칸 옆 빨간 글로 알리고 멈춘다. 서버 호출은 하지 않는다(부른 화면이 한다).
    -->
    <Drawer
        :visible="open"
        class="hotdeal-url-draft-drawer"
        :modal="false"
        :dismissable="false"
        :position="prefs.drawerPosition"
        :aria-labelledby="titleId"
        :style="{ width: '40rem', maxWidth: '100vw' }"
        :pt="{ content: { class: 'pt-0!' } }"
        @update:visible="(v: boolean) => (open = v)"
        @after-hide="emit('closed')"
    >
        <template #header>
            <div class="flex min-w-0 flex-1 items-start gap-2">
                <h2 :id="titleId" class="min-w-0 flex-1 text-base font-semibold break-words [overflow-wrap:anywhere]">{{ heading }}</h2>
                <div class="flex shrink-0 items-center gap-0.5">
                    <Button v-tooltip.bottom="t('hotdealDraft.prev')" type="button" icon="pi pi-chevron-up" size="small" severity="secondary" variant="text" rounded :aria-label="t('hotdealDraft.prev')" :disabled="!hasPrev" @click="emit('prev')" />
                    <Button v-tooltip.bottom="t('hotdealDraft.next')" type="button" icon="pi pi-chevron-down" size="small" severity="secondary" variant="text" rounded :aria-label="t('hotdealDraft.next')" :disabled="!hasNext" @click="emit('next')" />
                </div>
            </div>
        </template>

        <template v-if="draft">
            <DrawerSummary class="mt-2" :label="t('hotdealDraft.summary.label')" :items="summaryItems" :columns="2">
                <template #item-state>
                    <HotdealUrlDraftStatusTag :status="draft.status" />
                </template>
                <template #item-affiliate>
                    <span class="flex items-center gap-1.5">
                        <Tag v-if="draft.affiliate" :value="t('hotdealDraft.affiliateTag')" severity="info" class="text-[11px]!" />
                        <span :class="draft.affiliate ? '' : 'text-muted-color'">{{ draft.affiliate ? t('hotdealDraft.summary.affiliateYes') : t('hotdealDraft.summary.affiliateNo') }}</span>
                    </span>
                </template>
                <template #links>
                    <a :href="draft.sourceUrl" target="_blank" rel="nofollow sponsored noopener noreferrer" class="inline-flex min-w-0 items-center gap-1 font-medium text-primary hover:underline focus-visible:outline-2 focus-visible:outline-primary">
                        <i class="pi pi-external-link text-[10px]" aria-hidden="true" />{{ t('hotdealDraft.openSource') }}
                    </a>
                    <Button
                        v-if="editable && !linkEditing"
                        type="button"
                        :label="t('hotdealDraft.linkEdit')"
                        icon="pi pi-pencil"
                        size="small"
                        variant="text"
                        class="px-1.5! py-0.5! text-xs!"
                        :disabled="busy"
                        @click="startLinkEdit"
                    />
                    <span v-if="!linkEditing" class="min-w-0 basis-full text-[11px] break-all text-muted-color">{{ draft.sourceUrl }}</span>
                    <!-- 링크 바꾸기 — 처음에 제휴 링크를 빠뜨렸을 때. 서버가 링크 규칙으로 다시 판정한다(딜 칸은 그대로) -->
                    <form v-else class="flex min-w-0 basis-full flex-col gap-1" @submit.prevent="submitLink">
                        <label :for="`${titleId}-link`" class="text-xs font-medium">{{ t('hotdealDraft.linkLabel') }}</label>
                        <div class="flex min-w-0 gap-2">
                            <InputText
                                :id="`${titleId}-link`"
                                v-model="linkInput"
                                size="small"
                                type="url"
                                inputmode="url"
                                autocomplete="off"
                                spellcheck="false"
                                class="min-w-0 flex-1 text-xs!"
                                :invalid="Boolean(linkMessage)"
                                :aria-describedby="`${titleId}-link-msg`"
                                @keydown.esc.stop.prevent="linkEditing = false"
                            />
                            <Button type="submit" :label="t('hotdealDraft.linkSave')" size="small" :loading="linkSaving" :disabled="(busy && !linkSaving) || !linkChanged" />
                            <Button type="button" :label="t('hotdealDraft.linkCancel')" size="small" severity="secondary" variant="text" :disabled="linkSaving" @click="linkEditing = false" />
                        </div>
                        <p v-if="linkMessage" :id="`${titleId}-link-msg`" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ linkMessage }}</p>
                        <p v-else :id="`${titleId}-link-msg`" class="m-0 text-xs text-muted-color">{{ t(published ? 'hotdealDraft.linkHelpPublished' : 'hotdealDraft.linkHelp') }}</p>
                    </form>
                </template>
            </DrawerSummary>

            <!-- 만드는 중 -->
            <div v-if="draft.status === 'GENERATING'" class="flex flex-col gap-3 py-2" role="status" aria-busy="true">
                <p class="m-0 flex items-center gap-2 text-sm text-muted-color"><i class="pi pi-spin pi-spinner" aria-hidden="true" />{{ draft.useAi ? t('hotdealDraft.generating') : t('hotdealDraft.generatingPlain') }}</p>
                <div class="flex gap-3">
                    <Skeleton width="7rem" height="7rem" />
                    <div class="flex flex-1 flex-col gap-2">
                        <Skeleton height="1.5rem" width="70%" />
                        <Skeleton v-for="n in 3" :key="n" height="1rem" />
                    </div>
                </div>
            </div>

            <!-- 실패 -->
            <Message v-else-if="draft.status === 'FAILED'" severity="error" :closable="false" icon="pi pi-exclamation-circle">
                <span class="flex flex-col gap-0.5">
                    <b class="font-semibold">{{ t('hotdealDraft.failedTitle') }}</b>
                    <span>{{ draft.failure?.message }}</span>
                    <!-- 페이지를 못 읽음 — 어느 몰이든 [페이지 소스] 탭 안내, 쿠팡(봇 차단 403)은 파트너스 HTML 코드도 함께 -->
                    <span v-if="UtilHotdealUrlDraft.fetchFailed(draft)">{{ t(UtilHotdealUrlDraft.coupangFetchFailed(draft) ? 'hotdealDraft.coupangFetchHint' : 'hotdealDraft.fetchFailedHint') }}</span>
                </span>
            </Message>

            <div v-else-if="form" class="flex flex-col gap-4 pt-1">
                <Message v-if="draft.status === 'PUBLISHED' && draft.published" severity="success" size="small" :closable="false" icon="pi pi-check-circle">
                    <span class="flex flex-wrap items-center gap-x-3 gap-y-1">
                        <span>{{ t('hotdealDraft.publishedNote', { at: time.full(draft.published.at), postId: draft.published.postId }) }}</span>
                        <a v-if="draft.published.publicUrl" :href="draft.published.publicUrl" target="_blank" rel="noopener noreferrer" class="inline-flex items-center gap-1 font-medium underline-offset-2 hover:underline focus-visible:outline-2 focus-visible:outline-primary">
                            <i class="pi pi-external-link text-[10px]" aria-hidden="true" />{{ t('hotdealDraft.viewPost') }}
                        </a>
                    </span>
                </Message>
                <p v-if="published && canManage" class="m-0 text-xs leading-relaxed text-muted-color">{{ t('hotdealDraft.publishedEditNote') }}</p>

                <template v-if="pending">
                    <Message v-if="authorNotice" severity="warn" size="small" :closable="false" icon="pi pi-user" role="alert">
                        <span class="flex flex-wrap items-center gap-x-2 gap-y-1">
                            <span>{{ authorNotice }}</span>
                            <NuxtLink v-if="settingsLink" :to="UtilHotdealUrlDraft.SETTINGS_PATH" class="font-medium underline-offset-2 hover:underline focus-visible:outline-2 focus-visible:outline-primary">{{ t('hotdealDraft.authorSettingsLink') }}</NuxtLink>
                        </span>
                    </Message>
                    <Message v-if="draft.affiliate" severity="info" size="small" :closable="false" icon="pi pi-info-circle">{{ t('hotdealDraft.affiliateNote') }}</Message>
                    <Message v-if="limitReached" severity="warn" size="small" :closable="false" icon="pi pi-exclamation-triangle">{{ t('hotdealDraft.limitReached', { max: dailyLimit }) }}</Message>
                </template>

                <HotdealDraftDealFields
                    v-model="form"
                    :errors="errors"
                    :locked="!editable"
                    :lock-post="published"
                    :prefixes="prefixes"
                    :discount-warn-percent="discountWarnPercent"
                    :auto-expire-days="autoExpireDays"
                    :uploading="uploading"
                    :upload-error="uploadError"
                    :rewriting="rewriting"
                    :body-by-ai="bodyByAi"
                    @pick-image="(file: File) => emit('pick-image', file)"
                />

                <!-- 게시 전 확인 — 셋 다 체크해야 게시 -->
                <section v-if="pending && canManage" class="flex flex-col gap-3 rounded-lg border border-(--line) p-3.5" :aria-labelledby="`${titleId}-checks`">
                    <div class="flex flex-col gap-0.5">
                        <h3 :id="`${titleId}-checks`" class="m-0 text-sm font-semibold">{{ t('hotdealDraft.checks.title') }}</h3>
                        <p class="m-0 text-xs text-muted-color">{{ t('hotdealDraft.checks.lead') }}</p>
                    </div>
                    <div v-for="item in checkRows" :key="item.key" class="flex flex-col gap-1">
                        <label class="flex cursor-pointer items-start gap-2.5">
                            <Checkbox :model-value="checks[item.key]" binary :input-id="`${titleId}-${item.key}`" :invalid="Boolean(errors[item.errorKey])" class="mt-0.5 shrink-0" @update:model-value="setCheck(item.key, Boolean($event))" />
                            <span class="flex min-w-0 flex-col gap-0.5">
                                <span class="text-sm font-medium">{{ t(item.label) }}</span>
                                <span class="text-xs leading-relaxed text-muted-color">{{ item.key === 'endsAt' ? t(item.help, { days: autoExpireDays }) : t(item.help) }}</span>
                            </span>
                        </label>
                        <!-- 참고용 가격 그래프(헷갈릴 때만) — 상품 이름으로 새 창(폴센트는 검색 주소 형식이 확실하지 않아 첫 화면) -->
                        <p v-if="item.key === 'lowestPrice'" class="m-0 ml-7 flex flex-wrap gap-x-3 gap-y-1 text-xs">
                            <a :href="danawaUrl" target="_blank" rel="noopener noreferrer" class="inline-flex items-center gap-1 font-medium text-primary hover:underline focus-visible:outline-2 focus-visible:outline-primary">
                                <i class="pi pi-external-link text-[10px]" aria-hidden="true" />{{ t('hotdealDraft.checks.danawa') }}
                            </a>
                            <a :href="UtilHotdealUrlDraft.FALLCENT_URL" target="_blank" rel="noopener noreferrer" class="inline-flex items-center gap-1 font-medium text-primary hover:underline focus-visible:outline-2 focus-visible:outline-primary">
                                <i class="pi pi-external-link text-[10px]" aria-hidden="true" />{{ t('hotdealDraft.checks.fallcent') }}
                            </a>
                        </p>
                        <p v-if="errors[item.errorKey]" role="alert" class="m-0 ml-7 text-xs text-red-600 dark:text-red-400">{{ errors[item.errorKey] }}</p>
                    </div>
                </section>
            </div>
        </template>

        <template v-if="draft && (pending || draft.status === 'FAILED' || (published && canManage))" #footer>
            <div class="flex w-full flex-col gap-2 border-t border-(--line) pt-3">
                <Message v-if="formError" severity="error" variant="simple" size="small" role="alert">{{ formError }}</Message>
                <p v-if="!canManage" class="m-0 flex items-center gap-1.5 text-xs text-muted-color"><i class="pi pi-lock" aria-hidden="true" />{{ t('hotdealDraft.readOnly') }}</p>
                <div v-else-if="pending" class="flex flex-wrap justify-end gap-2">
                    <Button type="button" :label="t('hotdealDraft.delete')" icon="pi pi-trash" size="small" severity="danger" variant="text" :disabled="busy && !deleting" :loading="deleting" @click="emit('delete')" />
                    <Button type="button" :label="bodyEmpty ? t('hotdealDraft.rewriteEmpty') : t('hotdealDraft.rewrite')" icon="pi pi-sparkles" size="small" severity="secondary" variant="outlined" :disabled="busy" :loading="rewriting" @click="emit('rewrite')" />
                    <Button type="button" :label="t('hotdealDraft.publish')" icon="pi pi-send" size="small" :disabled="busy && !publishing" :loading="publishing" @click="emit('publish')" />
                </div>
                <div v-else-if="published" class="flex flex-wrap justify-end gap-2">
                    <Button type="button" :label="t('hotdealDraft.savePost')" icon="pi pi-check" size="small" :disabled="(busy && !savingPost) || !postDirty" :loading="savingPost" @click="emit('save-post')" />
                </div>
                <div v-else class="flex flex-wrap justify-end gap-2">
                    <Button type="button" :label="t('hotdealDraft.delete')" icon="pi pi-trash" size="small" severity="danger" variant="text" :disabled="busy && !deleting" :loading="deleting" @click="emit('delete')" />
                    <Button type="button" :label="t('hotdealDraft.retry')" icon="pi pi-refresh" size="small" :disabled="busy && !retrying" :loading="retrying" @click="emit('retry')" />
                </div>
            </div>
        </template>
    </Drawer>
</template>

<script setup lang="ts">
import type { DrawerSummaryItem } from '~/components/common/DrawerSummary.types';
import type { UrlDraft, UrlDraftChecks, UrlDraftPrefix } from '~/composables/hotdeal/api/useHotdealUrlDraftApi.types';
import UtilHotdealUrlDraft, { type DraftDealForm, type DraftField } from '~/utils/util-hotdeal-url-draft';

const open = defineModel<boolean>('visible', { required: true });
/** 서랍이 고치는 딜 칸 — 부른 화면이 초안마다 들고 있다 */
const form = defineModel<DraftDealForm | null>('form', { required: true });
const checks = defineModel<UrlDraftChecks>('checks', { required: true });

interface Props {
    draft?: UrlDraft | null;
    /** 칸 문제 문구 — [게시]를 누를 때 부른 화면이 채운다 */
    errors?: Partial<Record<DraftField, string>>;
    /** 칸에 붙지 않는 실패 한 줄(서버 문구) */
    formError?: string;
    /** 글쓴이가 없을 때(설정이 비었거나 게시가 `409 HOTDEAL_DRAFT_AUTHOR_UNAVAILABLE`) 안내 한 줄 — '' 이면 없음 */
    authorNotice?: string;
    /** 핫딜 설정으로 가는 링크를 보일까(`hotdeal.manage`) */
    settingsLink?: boolean;
    prefixes?: UrlDraftPrefix[];
    discountWarnPercent?: number;
    autoExpireDays?: number;
    /** 오늘 게시 상한에 닿았다 · 상한 */
    limitReached?: boolean;
    dailyLimit?: number;
    /** `hotdeal.manage` — 게시·삭제·다시 시도 */
    canManage?: boolean;
    busy?: boolean;
    publishing?: boolean;
    rewriting?: boolean;
    deleting?: boolean;
    retrying?: boolean;
    uploading?: boolean;
    uploadError?: string;
    hasPrev?: boolean;
    hasNext?: boolean;
    /** 지금 소개가 AI 가 쓴 글이다(손대지 않음) — 「AI 초안」 꼬리표·안내. 판단은 부른 화면 */
    bodyByAi?: boolean;
    /** 링크 바꾸는 중 · 링크 칸 문제(서버 `fields.url` 또는 실패 문구) — 호출은 부른 화면 */
    linkSaving?: boolean;
    linkError?: string;
    /** 게시한 글 고치는 중 · 고친 딜 칸이 있다(없으면 [수정 저장]을 막는다) — 판단·호출은 부른 화면 */
    savingPost?: boolean;
    postDirty?: boolean;
}

const props = withDefaults(defineProps<Props>(), {
    draft: null,
    errors: () => ({}),
    formError: '',
    authorNotice: '',
    settingsLink: false,
    prefixes: () => [],
    discountWarnPercent: 90,
    autoExpireDays: 30,
    limitReached: false,
    dailyLimit: 50,
    canManage: false,
    busy: false,
    publishing: false,
    rewriting: false,
    deleting: false,
    retrying: false,
    uploading: false,
    uploadError: '',
    hasPrev: false,
    hasNext: false,
    bodyByAi: false,
    linkSaving: false,
    linkError: '',
    savingPost: false,
    postDirty: false,
});
const emit = defineEmits<{
    publish: [];
    delete: [];
    retry: [];
    rewrite: [];
    'pick-image': [file: File];
    relink: [url: string];
    'save-post': [];
    prev: [];
    next: [];
    closed: [];
}>();

const { t } = useI18n();
const { prefs } = useLayoutPrefs();
const { localizedName } = useLocalizedName();
const time = useDisplayTime();
const titleId = useId();

const pending = computed(() => props.draft?.status === 'PENDING');
const published = computed(() => props.draft?.status === 'PUBLISHED');
/** 딜 칸·링크를 고칠 수 있다 — 검수 대기(게시 전) · 게시됨(게시한 글 고치기), 권한이 있을 때 */
const editable = computed(() => (pending.value || published.value) && props.canManage);
/** 소개가 비었다 — [AI 다시 쓰기] 단추 이름을 「AI 소개 쓰기」로(누르면 같은 rewrite) */
const bodyEmpty = computed(() => !form.value?.body.trim());
const heading = computed(() => form.value?.title.trim() || props.draft?.deal.title || props.draft?.productHost || t('hotdealDraft.drawerTitle'));
const danawaUrl = computed(() => UtilHotdealUrlDraft.danawaUrl(form.value?.title || props.draft?.deal.title || ''));

const summaryItems = computed<DrawerSummaryItem[]>(() => {
    const d = props.draft;
    if (!d) return [];
    const store = form.value?.storeName.trim() || d.deal.storeName || '—';
    const hosts = d.finalHost && d.finalHost !== d.productHost ? `${d.productHost} → ${d.finalHost}` : d.productHost;
    return [
        { key: 'author', label: t('hotdealDraft.summary.author'), value: d.author ? (d.author.nickname ?? '—') : t('hotdealDraft.summary.authorNone') },
        { key: 'board', label: t('hotdealDraft.summary.board'), value: localizedName(d.board.name, d.board.nameEn) || '—' },
        { key: 'store', label: t('hotdealDraft.summary.store'), value: `${store} · ${hosts}`, wide: true },
        { key: 'affiliate', label: t('hotdealDraft.summary.affiliate') },
        { key: 'state', label: t('hotdealDraft.summary.state') },
        { key: 'createdAt', label: t('hotdealDraft.summary.createdAt'), value: time.value.full(d.createdAt), title: time.value.full(d.createdAt) },
    ];
});

const checkRows: readonly { key: keyof UrlDraftChecks; errorKey: DraftField; label: string; help: string }[] = [
    { key: 'lowestPrice', errorKey: 'lowestPrice', label: 'hotdealDraft.checks.lowestPrice', help: 'hotdealDraft.checks.lowestPriceHelp' },
    { key: 'finalPrice', errorKey: 'finalPrice', label: 'hotdealDraft.checks.finalPrice', help: 'hotdealDraft.checks.finalPriceHelp' },
    { key: 'endsAt', errorKey: 'checkEnds', label: 'hotdealDraft.checks.endsAt', help: 'hotdealDraft.checks.endsAtHelp' },
];

/** 링크 바꾸기 칸 — 다른 초안으로 바뀌거나 주소가 바뀌면(저장 성공) 닫는다 */
const linkEditing = ref(false);
const linkInput = ref('');
const linkTrimmed = computed(() => linkInput.value.trim());
const linkChanged = computed(() => Boolean(linkTrimmed.value) && linkTrimmed.value !== props.draft?.sourceUrl);
/** 화면 검사(http(s) 주소) → 서버 문구 */
const linkMessage = computed(() => (linkTrimmed.value && !UtilHotdealUrlDraft.isHttpUrl(linkTrimmed.value) ? t('hotdealDraft.partnerInvalid') : props.linkError));
watch(
    () => [props.draft?.id, props.draft?.sourceUrl],
    () => (linkEditing.value = false),
);

function startLinkEdit(): void {
    linkInput.value = props.draft?.sourceUrl ?? '';
    linkEditing.value = true;
    void nextTick(() => document.getElementById(`${titleId}-link`)?.focus());
}

function submitLink(): void {
    if (!linkChanged.value || linkMessage.value || props.linkSaving) return;
    emit('relink', linkTrimmed.value);
}

function setCheck(key: keyof UrlDraftChecks, value: boolean): void {
    checks.value = { ...checks.value, [key]: value };
}

/** 서랍 본문(`.p-drawer-content` — 스크롤 영역)을 맨 위로 — 부른 화면이 글쓴이 없음 안내(맨 위)를 보이게 할 때 부른다. 안내가 막 생겼을 수 있어 그린 뒤에 */
async function scrollToTop(): Promise<void> {
    await nextTick();
    document.querySelector<HTMLElement>('.hotdeal-url-draft-drawer .p-drawer-content')?.scrollTo({ top: 0, behavior: 'smooth' });
}
defineExpose({ scrollToTop });

/** 바깥 누르기 — 서랍·목록 줄·떠 있는 창 안이면 무시하고, 그 밖이면 닫는다(핫딜 글 서랍과 같은 방식) */
const INSIDE =
    '.p-drawer, .p-drawer-mask, [data-url-draft-row], .p-dialog, .p-dialog-mask, .p-overlay, .p-select-overlay, .p-datepicker-panel, .p-menu, .p-popover, .p-tooltip, .p-toast, [role="alertdialog"], [role="listbox"]';
function onPointerDown(e: PointerEvent): void {
    const target = e.target as Element | null;
    if (!target || target.closest(INSIDE)) return;
    open.value = false;
}
watch(
    open,
    (isOpen) => {
        if (isOpen) document.addEventListener('pointerdown', onPointerDown, true);
        else document.removeEventListener('pointerdown', onPointerDown, true);
    },
    { immediate: true },
);
onBeforeUnmount(() => document.removeEventListener('pointerdown', onPointerDown, true));
</script>
