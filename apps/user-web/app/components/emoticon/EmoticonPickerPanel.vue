<template>
    <!--
        이모티콘 고르기 창의 내용 — 데스크톱 팝오버·모바일 하단 시트(`EmoticonPicker`)가 같이 넣는다.
        탭: 「이모지」(유니코드 글자 — 최근 사용 + 묶음, 누구나) + 「짤」(내 짤 — 회원이고 그 자리가 짤을 받을 때만, `jjal`) + 받은 팩마다 한 탭(대표 그림, 64px 격자 — 누르면 토큰).
        운영자 회원 계정(`useMyEmoticons().allPacks`)이면 가진 팩 뒤에 나머지 판매 중 팩을 더하고 작은 「운영자」 표시를 붙인다(판매 중단 팩은 가진 것만).
        `leadPack`(그림 경로 앞부분)이 맞는 팩은 팩 탭 맨 앞 — 「이모지」 바로 옆(주식 채팅 = 불장콘, 사용자 2026-12-13).
        받은 팩이 없으면 상점 링크, 로그인하지 않았으면 이모지 탭만 + 로그인 안내 한 줄.
    -->
    <div class="flex flex-col" data-testid="emoticon-picker-panel">
        <!-- 탭 줄 — 넘치면 옆으로 민다 -->
        <div v-if="!emojiOnly" role="tablist" :aria-label="t('emoticon.pickerTabs')" class="no-scrollbar flex shrink-0 gap-1 overflow-x-auto border-b border-surface px-2 py-1.5">
            <button
                :id="`${uid}-tab-emoji`"
                type="button"
                role="tab"
                :aria-selected="tab === EMOJI"
                :aria-controls="`${uid}-panel`"
                class="grid size-10 shrink-0 place-items-center rounded-lg text-xl focus-visible:outline-2 focus-visible:outline-primary"
                :class="tab === EMOJI ? 'bg-surface-200 dark:bg-surface-700' : 'hover:bg-surface-100 dark:hover:bg-surface-800'"
                :title="t('emoticon.emojiTab')"
                data-testid="picker-tab-emoji"
                @click="tab = EMOJI"
            >
                <span aria-hidden="true">😀</span><span class="sr-only">{{ t('emoticon.emojiTab') }}</span>
            </button>
            <!-- 내 짤(my-jjal-contract) — 😀 다음, 받은 팩 앞. 비회원·짤을 받지 않는 자리(게시판 설정)는 탭 없음 -->
            <button
                v-if="jjalShown"
                :id="`${uid}-tab-jjal`"
                type="button"
                role="tab"
                :aria-selected="tab === JJAL"
                :aria-controls="`${uid}-panel`"
                class="grid h-10 shrink-0 place-items-center rounded-lg px-2.5 text-sm font-bold focus-visible:outline-2 focus-visible:outline-primary"
                :class="tab === JJAL ? 'bg-surface-200 dark:bg-surface-700' : 'hover:bg-surface-100 dark:hover:bg-surface-800'"
                :title="t('jjal.tabTitle')"
                data-testid="picker-tab-jjal"
                @click="tab = JJAL"
            >
                {{ t('jjal.tab') }}
            </button>
            <button
                v-for="pack in packList"
                :id="`${uid}-tab-${pack.id}`"
                :key="pack.id"
                type="button"
                role="tab"
                :aria-selected="tab === pack.id"
                :aria-controls="`${uid}-panel`"
                class="relative grid size-10 shrink-0 place-items-center overflow-hidden rounded-lg p-0.5 focus-visible:outline-2 focus-visible:outline-primary"
                :class="tab === pack.id ? 'bg-surface-200 dark:bg-surface-700' : 'hover:bg-surface-100 dark:hover:bg-surface-800'"
                :title="pack.operator ? t('emoticon.pickerOperatorPack', { name: pack.name }) : pack.name"
                :data-testid="`picker-tab-${pack.id}`"
                @click="tab = pack.id"
            >
                <img :src="pack.coverUrl" :alt="pack.operator ? t('emoticon.pickerOperatorPack', { name: pack.name }) : pack.name" class="size-full object-contain" loading="lazy" />
                <!-- 운영자 회원 계정이라 쓸 수 있는 팩(가지지 않은 판매 중 팩) — 오른쪽 아래 작은 방패 -->
                <span
                    v-if="pack.operator"
                    class="absolute bottom-0 right-0 grid size-3.5 place-items-center rounded-full bg-primary text-primary-contrast"
                    aria-hidden="true"
                    data-testid="picker-tab-operator"
                >
                    <i class="pi pi-shield text-[0.5rem]" />
                </span>
            </button>
            <NuxtLink
                v-if="loggedIn"
                :to="UtilEmoticon.PATH"
                class="ml-auto grid size-10 shrink-0 place-items-center rounded-lg text-muted-color hover:bg-surface-100 hover:text-color focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800"
                :title="t('emoticon.shopTitle')"
                :aria-label="t('emoticon.shopTitle')"
                @click="$emit('navigate')"
            >
                <i class="pi pi-plus text-sm" aria-hidden="true" />
            </NuxtLink>
        </div>

        <div :id="`${uid}-panel`" :role="emojiOnly ? undefined : 'tabpanel'" :aria-labelledby="emojiOnly ? undefined : `${uid}-tab-${tab === EMOJI ? 'emoji' : tab === JJAL ? 'jjal' : tab}`" class="h-72 overflow-y-auto px-2 py-2">
            <!-- 이모지 -->
            <template v-if="tab === EMOJI">
                <section v-if="recentList.length" class="mb-2" :aria-labelledby="`${uid}-recent`">
                    <h4 :id="`${uid}-recent`" class="m-0 px-1 pb-1 text-[0.6875rem] font-semibold text-muted-color">{{ t('emoticon.emojiRecent') }}</h4>
                    <div class="grid grid-cols-8 gap-0.5">
                        <button v-for="e in recentList" :key="`r-${e}`" type="button" :class="EMOJI_CELL" :aria-label="e" @click="pickEmoji(e)">{{ e }}</button>
                    </div>
                </section>
                <section v-for="group in groups" :key="group.key" class="mb-2" :aria-labelledby="`${uid}-${group.key}`">
                    <h4 :id="`${uid}-${group.key}`" class="m-0 px-1 pb-1 text-[0.6875rem] font-semibold text-muted-color">{{ t(group.labelKey) }}</h4>
                    <div class="grid grid-cols-8 gap-0.5">
                        <button v-for="e in group.items" :key="`${group.key}-${e}`" type="button" :class="EMOJI_CELL" :aria-label="e" @click="pickEmoji(e)">{{ e }}</button>
                    </div>
                </section>
                <p v-if="!emojiOnly && !loggedIn" class="m-0 px-1 pt-1 text-xs text-muted-color" data-testid="picker-login-hint">{{ t('emoticon.pickerLoginHint') }}</p>
                <p v-else-if="!emojiOnly && packList.length === 0 && loaded" class="m-0 px-1 pt-1 text-xs text-muted-color" data-testid="picker-empty">
                    {{ t('emoticon.pickerEmpty') }}
                    <NuxtLink :to="UtilEmoticon.PATH" class="font-semibold text-primary underline-offset-2 hover:underline focus-visible:outline-2 focus-visible:outline-primary" @click="$emit('navigate')">{{ t('emoticon.pickerEmptyLink') }}</NuxtLink>
                </p>
            </template>

            <!-- 내 짤 — 첫 칸 올리기 + 최근 쓴 차례 -->
            <JjalPickerGrid v-else-if="tab === JJAL && jjalShown" @pick="$emit('jjal', $event)" @upload="startUpload" />

            <!-- 받은 팩 — 64px 격자 -->
            <template v-else-if="currentPack">
                <p class="m-0 flex min-w-0 items-center gap-1.5 px-1 pb-1.5">
                    <span class="min-w-0 truncate text-xs font-semibold">{{ currentPack.name }}</span>
                    <PointShopTag v-if="currentPack.operator" tone="primary" data-testid="picker-operator-tag">{{ t('emoticon.operatorTag') }}</PointShopTag>
                </p>
                <div class="grid grid-cols-[repeat(auto-fill,minmax(4rem,1fr))] gap-1">
                    <button
                        v-for="e in currentPack.emoticons"
                        :key="e.id"
                        type="button"
                        class="grid aspect-square place-items-center rounded-lg p-0.5 hover:bg-surface-100 focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800"
                        :title="e.label"
                        :aria-label="e.label"
                        data-testid="picker-emoticon"
                        @click="pickEmoticon(e)"
                    >
                        <img :src="e.url" alt="" class="size-16 object-contain" loading="lazy" decoding="async" />
                    </button>
                </div>
            </template>
        </div>
    </div>
</template>

<script setup lang="ts">
import type { EmoticonItem } from '~/composables/emoticon/api/useEmoticonApi.types';
import UtilEmoji from '~/utils/util-emoji';
import UtilEmoticon from '~/utils/util-emoticon';

/** 탭 하나 — 가진 팩, 또는 운영자 회원 계정이 쓰는 판매 중 팩(`operator`) */
interface PickerPack {
    id: string;
    name: string;
    coverUrl: string;
    emoticons: EmoticonItem[];
    /** 가지지 않았지만 운영자 회원 계정이라 쓰는 판매 중 팩 — 「운영자」 표시 */
    operator: boolean;
}

interface Props {
    /** 「짤」 탭을 보인다 — 글 본문은 게시판 `postJjalAllowed`, 댓글은 `commentJjalAllowed`(부르는 쪽이 정한다). 비회원은 늘 없다 */
    jjal?: boolean;
    /** 처음 열 탭 — 「짤」 이면 짤 탭(넣기 메뉴 「짤」), 없으면 받은 첫 팩·이모지 */
    initialTab?: 'jjal' | null;
    /** 팩 탭 맨 앞에 둘 팩 — 대표 그림이나 로보티콘 그림 경로가 이 글자로 시작하면(팩 ID 는 설치마다 달라 경로로 찾는다) */
    leadPack?: string;
    /** 이모지만(탭 줄·팩·짤·상점 없음) — 글자만 받는 칸(IROBIT 한 줄 토크 답, irobit-talk-contract) */
    emojiOnly?: boolean;
}

const props = withDefaults(defineProps<Props>(), {
    jjal: false,
    initialTab: null,
    leadPack: undefined,
    emojiOnly: false,
});

const emit = defineEmits<{
    /** 유니코드 이모지 한 글자(그대로 넣는다) */
    emoji: [value: string];
    /** 이모티콘 ID(토큰으로 넣는다) */
    emoticon: [id: string];
    /** 내 짤 ID(토큰 `:jjal-ID:` 로 넣는다) */
    jjal: [id: string];
    /** 상점 링크로 나간다·올리기 창을 연다 — 창을 닫는다 */
    navigate: [];
}>();

const { t } = useI18n();
const uid = useId();
const { user } = useAuth();
const mine = useMyEmoticons();
const onSale = useOnSaleEmoticonPacks();
const catalog = useEmoticonCatalog();
const recent = useRecentEmoji();

const EMOJI = '__emoji__';
const JJAL = '__jjal__';
const EMOJI_CELL = 'grid aspect-square place-items-center rounded-lg text-[1.375rem] leading-none hover:bg-surface-100 focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800';

const loggedIn = computed(() => Boolean(user.value));
/** 짤 탭 — 회원이고 이 자리가 짤을 받을 때 */
const jjalShown = computed(() => loggedIn.value && props.jjal && !props.emojiOnly);
const jjalUi = useJjalUi();

/** 짤 탭의 「올리기」 — 고르기 창을 닫고 올리기 창(처음이면 안내 창 먼저)을 연다 */
function startUpload(): void {
    emit('navigate');
    jjalUi.openUpload();
}
const loaded = computed(() => mine.packs.value !== undefined);

/** 운영자 회원 계정의 나머지 판매 중 팩 — 그림은 카탈로그에서 팩 ID 로 묶는다(카탈로그에 그림이 없는 팩은 뺀다) */
const operatorPacks = computed<PickerPack[]>(() => {
    if (!mine.allPacks.value) return [];
    const cards = onSale.packs.value;
    const items = catalog.items.value;
    if (!cards || !items) return [];
    const owned = new Set((mine.packs.value ?? []).map((p) => p.id));
    const byPack = new Map<string, EmoticonItem[]>();
    for (const item of Object.values(items)) {
        if (owned.has(item.packId)) continue;
        const list = byPack.get(item.packId) ?? [];
        list.push({ id: item.id, label: item.label, url: item.url, animated: item.animated });
        byPack.set(item.packId, list);
    }
    return cards
        .filter((card) => !owned.has(card.id) && (byPack.get(card.id)?.length ?? 0) > 0)
        .map((card) => ({ id: card.id, name: card.name, coverUrl: card.coverUrl, emoticons: byPack.get(card.id) ?? [], operator: true }));
});

/** 가진 팩 먼저(받은·산·내가 만든), 그다음 운영자 회원 계정의 나머지 판매 중 팩 — `leadPack` 이 맞는 팩은 맨 앞으로 */
const packList = computed<PickerPack[]>(() => {
    if (props.emojiOnly) return [];
    const list = [
        ...(mine.packs.value ?? []).map((p) => ({ id: p.id, name: p.name, coverUrl: p.coverUrl, emoticons: p.emoticons, operator: false })),
        ...operatorPacks.value,
    ];
    const lead = props.leadPack;
    if (!lead) return list;
    const hit = (p: PickerPack): boolean => UtilEmoticon.pathStarts(p.coverUrl, lead) || p.emoticons.some((e) => UtilEmoticon.pathStarts(e.url, lead));
    return [...list.filter(hit), ...list.filter((p) => !hit(p))];
});
const groups = UtilEmoji.groups();
const recentList = computed(() => recent.recent.value ?? []);

/** 처음 열 때 — 받은 팩이 있으면 첫 팩, 없으면 이모지 */
const tab = ref<string>(props.initialTab === 'jjal' && jjalShown.value ? JJAL : EMOJI);
const currentPack = computed(() => packList.value.find((p) => p.id === tab.value) ?? null);

onMounted(() => {
    recent.ensureLoaded();
    if (props.emojiOnly) return;
    void mine.ensureLoaded().then(() => {
        if (tab.value === EMOJI && packList.value[0]) tab.value = packList.value[0].id;
        // 운영자 회원 계정 — 판매 중 팩 목록과 그림(카탈로그)을 받아 가진 팩 뒤에 더한다
        if (mine.allPacks.value) {
            void Promise.all([onSale.ensureLoaded(), catalog.ensureLoaded()]).then(() => {
                if (tab.value === EMOJI && packList.value[0]) tab.value = packList.value[0].id;
            });
        }
    });
});

/**
 * 팩의 로보티콘을 넣는다 — 넣기만 해서는 「사용함」이 되지 않는다(글·댓글을 저장해야 서버가 찍는다).
 * 넣기 전에 그림을 카탈로그에 기억시킨다 — 카탈로그를 아직 안 받았거나 사본이 낡아도 에디터가 토큰 글자(`:emo-ID:`)가 아니라 그림으로 그린다.
 */
function pickEmoticon(item: EmoticonItem): void {
    catalog.remember(item);
    recent.pushEmoticon(item);
    emit('emoticon', item.id);
}

function pickEmoji(value: string): void {
    recent.push(value);
    emit('emoji', value);
}
</script>
