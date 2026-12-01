<template>
    <!--
        에디터 「:」 최근 로보티콘 줄(계약 editor-quick-insert) — `RichEditor` 의 `#quickEmoticons` 칸에 들어간다(위치·열고 닫기는 에디터가 맡는다).
        위 탭: 최근 · 이모지 · 짤(회원 + 그 자리가 짤을 받을 때) · 받은 팩마다 하나 · 「전체 ›」(= 툴바 로보티콘과 같은 고르기 창). 아래: 고른 탭의 그림 한 줄(옆으로 민다).
        최근 = 고르기 창과 같이 쌓는 이 기기의 최근 기록(`useRecentEmoji().mixed`). 글자로 찾기(`:웃`)는 하지 않는다(사용자 결정 2026-12-01 — 후속 과제).
        고르면 `emoji`·`emoticon`·`jjal` 를 낸다 — 부르는 쪽이 `:` 를 지우고(`take`) 기존 넣기 함수로 넣는다. 단추는 mousedown 을 막아 에디터 초점을 그대로 둔다.
    -->
    <div :class="mobile ? 'px-2.5 pt-2 pb-2.5' : 'p-2'" data-testid="emoticon-quick-bar">
        <div role="tablist" :aria-label="t('emoticon.pickerTabs')" class="no-scrollbar mb-2 flex gap-1.5 overflow-x-auto">
            <button
                v-for="item in tabs"
                :key="item.id"
                type="button"
                role="tab"
                tabindex="-1"
                :aria-selected="tab === item.id"
                class="inline-flex h-7 shrink-0 items-center justify-center rounded-full px-2.5 text-xs leading-none"
                :class="tab === item.id ? 'bg-primary text-primary-contrast' : 'bg-surface-100 text-color hover:bg-surface-200 dark:bg-surface-800 dark:hover:bg-surface-700'"
                :data-testid="`quick-tab-${item.id}`"
                @mousedown.prevent
                @click="tab = item.id"
            >
                <span class="chip-label max-w-24 truncate">{{ item.label }}</span>
            </button>
            <button
                type="button"
                tabindex="-1"
                class="inline-flex h-7 shrink-0 items-center justify-center rounded-full bg-surface-100 px-2.5 text-xs leading-none text-color hover:bg-surface-200 dark:bg-surface-800 dark:hover:bg-surface-700"
                :aria-label="t('emoticon.quickAllAria')"
                data-testid="quick-all"
                @mousedown.prevent
                @click="emit('all')"
            >
                <span class="chip-label">{{ t('emoticon.quickAll') }}</span>
            </button>
        </div>

        <div role="tabpanel" class="no-scrollbar flex gap-1.5 overflow-x-auto" :class="mobile ? '' : 'pb-0.5'">
            <template v-for="cell in cells" :key="cell.key">
                <button
                    v-if="cell.kind === 'emoji'"
                    type="button"
                    tabindex="-1"
                    :class="[CELL, 'text-2xl leading-none']"
                    :aria-label="cell.value"
                    @mousedown.prevent
                    @click="pickEmoji(cell.value)"
                >
                    {{ cell.value }}
                </button>
                <button
                    v-else-if="cell.kind === 'emoticon'"
                    type="button"
                    tabindex="-1"
                    :class="CELL"
                    :aria-label="cell.item.label"
                    :title="cell.item.label"
                    data-testid="quick-emoticon"
                    @mousedown.prevent
                    @click="pickEmoticon(cell.item)"
                >
                    <img :src="cell.item.url" alt="" class="size-10 object-contain" loading="lazy" decoding="async" />
                </button>
                <button
                    v-else
                    type="button"
                    tabindex="-1"
                    :class="CELL"
                    :aria-label="t('jjal.pickAria')"
                    :title="t('jjal.pickAria')"
                    data-testid="quick-jjal"
                    @mousedown.prevent
                    @click="pickJjal(cell.item)"
                >
                    <img :src="cell.item.url ?? undefined" alt="" class="size-10 object-contain" loading="lazy" decoding="async" />
                </button>
            </template>
            <p v-if="cells.length === 0" class="m-0 flex h-12 items-center px-1 text-xs text-muted-color" role="status">
                {{ tab === RECENT ? t('emoticon.quickRecentEmpty') : t('emoticon.quickEmpty') }}
            </p>
        </div>
        <p v-if="!mobile" class="m-0 px-0.5 pt-1.5 text-[0.6875rem] text-muted-color">{{ t('emoticon.quickHint') }}</p>
    </div>
</template>

<script setup lang="ts">
import type { EmoticonItem } from '~/composables/emoticon/api/useEmoticonApi.types';
import type { MyJjalItem } from '~/composables/jjal/api/useJjalApi.types';
import UtilEmoji from '~/utils/util-emoji';
import UtilJjal from '~/utils/util-jjal';

/** 그림 한 칸 */
type QuickCell = { key: string; kind: 'emoji'; value: string } | { key: string; kind: 'emoticon'; item: EmoticonItem } | { key: string; kind: 'jjal'; item: MyJjalItem };

interface Props {
    /** 「짤」 탭 — 글 본문 `postJjalAllowed` · 댓글 `commentJjalAllowed`(부르는 쪽이 정한다). 비회원은 늘 없다 */
    jjal?: boolean;
    /** 모바일(키보드 위 가로 줄) — 칸을 조금 크게 */
    mobile?: boolean;
}

const props = withDefaults(defineProps<Props>(), {
    jjal: false,
    mobile: false,
});

const emit = defineEmits<{
    emoji: [value: string];
    emoticon: [id: string];
    jjal: [id: string];
    /** 「전체 ›」 — 툴바 로보티콘과 같은 고르기 창 */
    all: [];
}>();

const { t } = useI18n();
const { user } = useAuth();
const recent = useRecentEmoji();
const mine = useMyEmoticons();
const jjals = useMyJjals();
const catalog = useEmoticonCatalog();
const jjalCatalog = useJjalCatalog();

const RECENT = '__recent__';
const EMOJI = '__emoji__';
const JJAL = '__jjal__';
const CELL = 'grid size-12 shrink-0 place-items-center rounded-xl border border-surface bg-surface-0 hover:bg-surface-100 dark:bg-surface-900 dark:hover:bg-surface-800';

const jjalShown = computed(() => Boolean(user.value) && props.jjal);
const packs = computed(() => mine.packs.value ?? []);

const tabs = computed(() => [
    { id: RECENT, label: t('emoticon.quickRecent') },
    { id: EMOJI, label: t('emoticon.emojiTab') },
    ...(jjalShown.value ? [{ id: JJAL, label: t('jjal.tab') }] : []),
    ...packs.value.map((p) => ({ id: p.id, label: p.name })),
]);

recent.ensureLoaded();
/** 처음 탭 — 최근 쓴 것이 있으면 최근, 없으면 이모지 */
const tab = ref<string>((recent.mixed.value ?? []).length > 0 ? RECENT : EMOJI);

const cells = computed<QuickCell[]>(() => {
    if (tab.value === RECENT) {
        return (recent.mixed.value ?? []).map((entry, i) =>
            entry.kind === 'emoji' ? { key: `r${i}`, kind: 'emoji', value: entry.value } : { key: `r${i}`, kind: 'emoticon', item: entry.item },
        );
    }
    if (tab.value === EMOJI) {
        const seen = new Set<string>();
        const out: QuickCell[] = [];
        for (const group of UtilEmoji.groups()) {
            for (const e of group.items) {
                if (seen.has(e)) continue;
                seen.add(e);
                out.push({ key: `e${e}`, kind: 'emoji', value: e });
            }
        }
        return out;
    }
    if (tab.value === JJAL) {
        return (jjals.list.value ? UtilJjal.forPicker(jjals.list.value.items) : []).map((item) => ({ key: `j${item.id}`, kind: 'jjal', item }));
    }
    const pack = packs.value.find((p) => p.id === tab.value);
    return (pack?.emoticons ?? []).map((item) => ({ key: `m${item.id}`, kind: 'emoticon', item }));
});

onMounted(() => {
    void mine.ensureLoaded();
    if (jjalShown.value) void jjals.ensureLoaded();
});

function pickEmoji(value: string): void {
    recent.push(value);
    emit('emoji', value);
}

/** 로보티콘 — 그림을 카탈로그에 기억시켜 넣자마자 그림으로 보이게(고르기 창과 같다) */
function pickEmoticon(item: EmoticonItem): void {
    catalog.remember(item);
    recent.pushEmoticon(item);
    emit('emoticon', item.id);
}

function pickJjal(item: MyJjalItem): void {
    jjalCatalog.remember({ id: item.id, url: item.url, width: item.width, height: item.height, animated: item.animated, blocked: item.blocked, collectable: !item.blocked });
    emit('jjal', item.id);
}
</script>
