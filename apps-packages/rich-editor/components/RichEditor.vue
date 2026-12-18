<template>
    <!--
        서식 에디터(TipTap) — community `frontend/app/components/write/RichEditor.vue` 를 레이어로 옮겼다. HTML 을 주고받는다(`v-model`) — 서버가 받은 HTML 을 다시 정화해 저장한다.
        수준(`level`)이 도구 모음과 확장을 정한다(`RichEditor.types.ts`). 수준은 만들 때 한 번 정해진다 — 바꾸려면 부르는 쪽이 `:key` 로 새로 만든다.
        고급 수준: 이미지(`imageUpload` + 올리기 함수 `upload` 가 있을 때 — 올리기 단추·드롭존·붙여넣기·끌어놓기)·유튜브·블록 끌기 손잡이.
        투표는 아이로빗에 없어 뺐다(「없는 기능은 감춘다」). 이모티콘은 쓰는 앱이 `emoticons`(그림 찾기)를 줄 때만 켜진다 — 그림 노드로 보이고 저장(`v-model`)은 토큰 글자 `:emo-ID:`
        (이모티콘 계약 가정 7). 고르기 단추는 앱이 `#tools` 칸으로 도구 모음 끝에 넣고, 고른 것은 노출한 `insertEmoticon`·`insertText` 로 넣는다.
        이미지는 올리기가 **끝난 뒤에** 문서에 들어간다(올리는 중·실패는 아래 목록에 남는다 — 문서는 늘 깨끗하다). 올리는 중이거나 실패가 남아 있으면 `media` 로 알려 부모가 저장을 막는다.
        빈 에디터는 `''` 를 낸다(`<p></p>` 가 아니다) — 부모의 「고쳤는가」·「비었는가」 판정이 평문과 같아진다.
    -->
    <div
        class="rounded-lg border bg-surface-0 dark:bg-surface-900"
        :class="invalid ? 'border-red-500 dark:border-red-400' : 'border-surface focus-within:border-primary'"
        :data-level="level"
        data-testid="rich-editor"
    >
        <RichEditorToolbar
            :editor="editor ?? undefined"
            :level="level"
            :disabled="disabled"
            :image-upload="imageOn"
            :link-active="linkOpen"
            :youtube-active="youtubeOpen"
            @link="openLink"
            @image="pickImages"
            @youtube="openYoutube"
        >
            <template v-if="$slots.tools" #extra>
                <slot name="tools" />
            </template>
        </RichEditorToolbar>
        <input v-if="imageOn" ref="fileInput" type="file" class="sr-only" multiple :accept="UtilRichMedia.ACCEPT" tabindex="-1" aria-hidden="true" data-testid="image-input" @change="onFilesPicked" />

        <!-- 이미지 올리기 띠 — 끌어다 놓거나 눌러서 고른다 -->
        <RichEditorDropZone v-if="imageOn" :disabled="disabled || !editor" @pick="pickImages" @files="onZoneFiles" />

        <div ref="contentWrap" class="relative" :style="placeholderMinH ? { minHeight: `${placeholderMinH}px` } : undefined" @click="onWrapClick" @mousedown="onEditorMouseDown">
            <!-- 비어 있을 때 안내 글(에디터 안 글자가 아니다) — 줄바꿈은 그대로(게시판 글쓰기 안내문), 편집 칸보다 길면 칸을 그만큼 늘린다 -->
            <p
                v-if="isEmpty && placeholder"
                ref="placeholderEl"
                class="pointer-events-none absolute left-3 right-3 top-2.5 m-0 whitespace-pre-line text-[0.9375rem] text-muted-color"
                :class="advanced ? 'md:left-8' : ''"
                aria-hidden="true"
            >{{ placeholder }}</p>
            <EditorContent :editor="editor" />
            <RichEditorDragHandle v-if="advanced && editor && !disabled" :editor="editor" />

            <!-- 넣기 메뉴로 연 고르기 창(로보티콘·짤)이 붙을 커서 자리 — 보이지 않는 점 -->
            <span ref="caretAnchor" class="pointer-events-none absolute w-px" :style="caretStyle" aria-hidden="true" />

            <!--
                「/」 넣기 메뉴 · 「:」 최근 로보티콘 줄(계약 editor-quick-insert) — 데스크톱은 커서 아래 작은 상자, 모바일(터치·좁은 화면)은 키보드 바로 위 가로 줄(body 로 옮겨 화면에 고정).
                초점은 에디터에 남긴다(mousedown 을 막는다) — 키보드는 에디터가 받는다(↑↓·Enter·Esc).
            -->
            <Teleport to="body" :disabled="!quickMobile">
                <div
                    v-if="quickTrigger"
                    ref="quickBox"
                    :class="
                        quickMobile
                            ? 'fixed inset-x-0 z-[1000] border-t border-surface bg-surface-0 shadow-[0_-6px_16px_rgb(0_0_0/0.06)] dark:bg-surface-900'
                            : 'absolute z-30 overflow-hidden rounded-lg border border-surface bg-surface-0 shadow-lg dark:bg-surface-900'
                    "
                    :style="quickMobile ? { bottom: `${keyboardInset}px` } : { left: `${quickPos.left}px`, top: `${quickPos.top}px` }"
                    data-testid="rich-quick"
                    @mousedown.prevent
                >
                    <RichEditorSlashMenu
                        v-if="quickTrigger.kind === 'slash'"
                        :list-id="quickListId"
                        :items="quickItems"
                        :active="quickActive"
                        :query="quickTrigger.query"
                        :mobile="quickMobile"
                        @pick="pickQuick"
                        @hover="quickActive = $event"
                    />
                    <div v-else :class="quickMobile ? '' : 'w-[22rem]'" :aria-label="t('richEditor.quick.emoticonBar')" role="group">
                        <slot name="quickEmoticons" v-bind="colonSlot" />
                    </div>
                </div>
            </Teleport>

            <!--
                떠 있는 서식 띠 — 글자를 고르면 그 위(휴대폰은 고른 글자 아래 — 휴대폰 기본 복사 메뉴가 위에 뜬다), 사용자 2026-12-18 시안. 마우스로 끄는 동안은 숨긴다.
                단추는 mousedown 을 막아 초점·선택이 에디터에 남는다(위 도구 모음과 같은 부품).
            -->
            <div
                v-if="floatOn"
                ref="floatBox"
                class="absolute z-20"
                :style="{ left: `${floatPos.left}px`, top: `${floatPos.top}px`, visibility: floatPlaced ? 'visible' : 'hidden' }"
                @mousedown.prevent
            >
                <RichEditorToolbar floating :editor="editor ?? undefined" :level="level" :disabled="disabled" :link-active="linkOpen" @link="openLink" />
            </div>

            <!-- 주소를 카드로 바꾼 직후 잠깐 — 그 변환만 되돌린다(Ctrl+Z 한 번과 같다) -->
            <div
                v-if="cardToast"
                class="absolute z-20 inline-flex items-center gap-2.5 rounded-lg bg-surface-900 px-2.5 py-1.5 text-xs text-white shadow-md dark:bg-surface-700"
                :style="{ left: `${cardToast.left}px`, top: `${cardToast.top}px` }"
                role="status"
                data-testid="link-card-toast"
            >
                {{ t('richEditor.linkCardConverted') }}
                <button type="button" class="border-0 bg-transparent p-0 text-xs font-semibold text-primary-300 underline-offset-2 hover:underline focus-visible:outline-2 focus-visible:outline-white" data-testid="link-card-revert" @mousedown.prevent @click="revertCard">
                    {{ t('richEditor.linkCardRevert') }}
                </button>
                <span class="hidden text-surface-400 md:inline" aria-hidden="true">Ctrl+Z</span>
            </div>
        </div>

        <!-- 올리는 중·올리지 못한 이미지 -->
        <RichEditorUploadList v-if="uploadItems.length" :items="uploadItems" @retry="retryUpload" @remove="removeUpload" />

        <!-- 첨부 수 — 고급(글)만. 댓글의 붙여 넣은 유튜브 카드는 1개뿐이라 세지 않는다 -->
        <p v-if="advanced && (counts.images > 0 || counts.videos > 0)" class="m-0 border-t border-surface px-3 py-1.5 text-xs text-muted-color" data-testid="media-count">
            {{ t('richEditor.mediaCount', { images: counts.images, videos: counts.videos }) }}
        </p>
        <!-- 이미지를 받지 않는 에디터에 파일을 놓거나 붙여넣었다 — 잠깐 한 줄 -->
        <p v-if="notice" class="m-0 border-t border-surface px-3 py-1.5 text-xs text-amber-700 dark:text-amber-400" role="status" data-testid="editor-notice">{{ notice }}</p>
        <p class="sr-only" role="status" aria-live="polite">{{ announce }}</p>

        <RichEditorLinkDialog v-model:visible="linkOpen" :initial-url="linkInitial" :has-link="hasLink" :error="linkError" @apply="applyLink" @remove="removeLink" />
        <RichEditorYoutubeDialog v-if="advanced" v-model:visible="youtubeOpen" @insert="insertYoutube" />
    </div>
</template>

<script setup lang="ts">
import { EditorContent, useEditor } from '@tiptap/vue-3';
import type { Editor, Extensions } from '@tiptap/vue-3';
import type { EditorView } from '@tiptap/pm/view';
import { TextSelection } from '@tiptap/pm/state';
import type { Transaction } from '@tiptap/pm/state';
import { closeHistory } from '@tiptap/pm/history';
import type {
    RichEditorLevel,
    RichEditorMediaState,
    RichEmoticonSource,
    RichImageUploader,
    RichImageUploadResult,
    RichJjalSource,
    RichLinkPreview,
    RichLinkPreviewFetcher,
    RichQuickEmoticonSlotProps,
    RichQuickInsert,
    RichQuickPickerTab,
} from '#layers/rich-editor/components/RichEditor.types';
import type { RichSlashMenuItem } from '#layers/rich-editor/components/RichEditorSlashMenu.types';
import { LinkCardBlock, LinkCardPending, addLinkCardPending, findLinkCardPending, removeLinkCardPending } from '#layers/rich-editor/editor/linkCardBlock';
import UtilRichLinkCard from '#layers/rich-editor/utils/util-rich-link-card';
import UtilRichQuick, { RICH_QUICK_ICONS, RICH_QUICK_ITEMS } from '#layers/rich-editor/utils/util-rich-quick';
import type { RichQuickItemKey } from '#layers/rich-editor/utils/util-rich-quick';
import { richFormatExtensions } from '#layers/rich-editor/editor/richExtensions';
import { IMAGE_TEXT_MAX, ImageBlock } from '#layers/rich-editor/editor/imageBlock';
import { ImageGallery } from '#layers/rich-editor/editor/imageGallery';
import { YoutubeBlock } from '#layers/rich-editor/editor/youtubeBlock';
import { EmbedBlock } from '#layers/rich-editor/editor/embedBlock';
import type { EmbedBlockLabels } from '#layers/rich-editor/editor/embedBlock';
import type { RichEmbed, RichEmbedProvider } from '#layers/rich-editor/utils/util-rich-media';
import { EmoticonInline } from '#layers/rich-editor/editor/emoticonInline';
import { redrawCatalogNodes } from '#layers/rich-editor/editor/catalogNodeRedraw';
import UtilRichEmoticon from '#layers/rich-editor/utils/util-rich-emoticon';
import { JjalInline } from '#layers/rich-editor/editor/jjalInline';
import UtilRichJjal from '#layers/rich-editor/utils/util-rich-jjal';
import { UploadSlots, releaseSlot, reserveSlot, takeSlot } from '#layers/rich-editor/editor/uploadSlots';
import { countMedia } from '#layers/rich-editor/editor/mediaCount';
import UtilRichFormats from '#layers/rich-editor/utils/util-rich-formats';
import UtilRichMedia from '#layers/rich-editor/utils/util-rich-media';
import type { RichPasteSource } from '#layers/rich-editor/utils/util-rich-paste-source';
import { takePasteSource } from '#layers/rich-editor/editor/pasteSource';

interface Props {
    level?: RichEditorLevel;
    /** 이미지 올리기를 허용한다(게시판 `imageUploadAllowed` · 회원 글쓰기) — 고급 수준이고 `upload` 가 있을 때만 켜진다. 막는 것은 서버(`422 IMAGE_UPLOAD_NOT_ALLOWED`)이고 이것은 편의다 */
    imageUpload?: boolean;
    /** 이미지 한 장을 올리는 함수 — 앱의 API 컴포저블로 만든다(레이어는 서버를 부르지 않는다) */
    upload?: RichImageUploader | null;
    placeholder?: string;
    disabled?: boolean;
    invalid?: boolean;
    /** 라벨(보이는 글) 요소의 id — 스크린리더가 에디터 이름을 읽는다. 없으면 `ariaLabel` */
    labelledby?: string;
    describedby?: string;
    ariaLabel?: string;
    /** 낮은 높이(댓글) */
    compact?: boolean;
    /** 이모티콘 그림 찾기 — 주면 이모티콘 노드가 켜진다(user-web 만). 켜고 끄는 것은 만들 때 정해진다(그림은 `version` 이 바뀌면 다시 찾는다) */
    emoticons?: RichEmoticonSource | null;
    /** 내 짤 그림 찾기 — 주면 짤 노드가 켜진다(user-web 만, 계약 my-jjal-contract). 이모티콘과 같이 만들 때 정해진다(그림은 `version` 이 바뀌면 다시 찾는다) */
    jjals?: RichJjalSource | null;
    /**
     * 간단 수준에서 영상 주소(유튜브·치지직 클립·SOOP 다시보기·틱톡·인스타그램)를 붙여 넣으면 영상 카드로 바꾸는 최대 수(0 = 끔, 댓글 — 사용자 결정 2026-11-06).
     * 넘으면 링크로 붙는다. 고급 수준은 도구 모음의 유튜브 넣기를 쓴다
     */
    videoLinks?: number;
    /**
     * 붙여 넣은 글 끝의 출처 줄(기사 사이트가 복사 때 덧붙인 「출처: 매체 + 주소」)을 찾아 `pasteSource` 로 알리고 본문에서 뺀다(user-web 출처 칸 게시판, 사용자 2026-11-26).
     * 규칙은 `editor/pasteSource.ts`
     */
    pasteSources?: boolean;
    /**
     * 링크 미리보기를 받는 함수(user-web — 계약 editor-quick-insert). 주면 링크 카드 노드가 켜지고, 주소 하나만 붙여 넣으면 받는 동안 자리 표시 → 제목이 있으면 카드, 아니면 링크 글자.
     * 만들 때 한 번 정해진다
     */
    linkPreview?: RichLinkPreviewFetcher | null;
    /** 「/」 넣기 메뉴·「:」 최근 로보티콘 줄(user-web 글쓰기·댓글). 로보티콘·짤 항목은 앱의 고르기 창을 `quickPicker` 로 연다 */
    quickInsert?: RichQuickInsert | null;
}

const props = withDefaults(defineProps<Props>(), {
    level: 'SIMPLE',
    imageUpload: false,
    upload: null,
    placeholder: '',
    disabled: false,
    invalid: false,
    labelledby: '',
    describedby: '',
    ariaLabel: '',
    compact: false,
    emoticons: null,
    jjals: null,
    videoLinks: 0,
    pasteSources: false,
    linkPreview: null,
    quickInsert: null,
});

const slots = defineSlots<{
    /** 도구 모음 끝에 덧붙이는 도구(user-web 이모티콘 고르기 단추) */
    tools?: () => unknown;
    /** 「:」 최근 로보티콘 줄의 내용(user-web) — 주면 「:」 가 켜진다 */
    quickEmoticons?: (props: RichQuickEmoticonSlotProps) => unknown;
}>();

const html = defineModel<string>({ default: '' });

const emit = defineEmits<{
    /** 처음 만들어졌을 때의 정규화된 HTML — "고쳤는지"를 가르는 기준(고치기 화면) */
    ready: [html: string];
    /** 첨부 상태 — 이미지·유튜브 수, 올리는 중·실패한 이미지 수 */
    media: [state: RichEditorMediaState];
    /** 붙여 넣은 글에서 출처를 찾았다(`pasteSources` 일 때만) — 출처 칸에 넣는 것은 부모가 한다 */
    pasteSource: [source: RichPasteSource];
    /** 넣기 메뉴에서 로보티콘·짤을 골랐다 — 앱이 도구 모음과 같은 고르기 창을 `tab` 탭으로 연다(데스크톱은 `anchor` 커서 자리에 붙인다). 고른 것은 `insertEmoticon`·`insertJjal`·`insertText` 로 */
    quickPicker: [tab: RichQuickPickerTab, anchor: HTMLElement | null];
}>();

const { t } = useI18n();

const advanced = props.level === 'ADVANCED';
/** 이미지 올리기가 켜졌다 — 고급 + 허용 + 올리기 함수 */
const imageOn = computed(() => advanced && props.imageUpload && props.upload !== null);

/* ── 잠깐 보이는 안내 한 줄 ── */
const notice = ref('');
let noticeTimer: ReturnType<typeof setTimeout> | null = null;
function showNotice(text: string): void {
    notice.value = text;
    if (noticeTimer) clearTimeout(noticeTimer);
    noticeTimer = setTimeout(() => (notice.value = ''), 4000);
}

/* ── 이미지 올리기 ── */
const counts = reactive({ images: 0, videos: 0 });

const {
    items: uploadItems,
    active: activeUploads,
    failed: failedUploads,
    announce,
    add: addUploads,
    retry: retryUpload,
    remove: removeUpload,
} = useRichImageUploads({
    uploader: () => (imageOn.value ? props.upload : null),
    onUploaded: insertUploaded,
    onGone: (id) => {
        if (editor.value) releaseSlot(editor.value, id);
    },
});

const media = computed<RichEditorMediaState>(() => ({ images: counts.images, videos: counts.videos, uploading: activeUploads.value.length, failed: failedUploads.value.length }));
watch(media, (state) => emit('media', state), { immediate: true, deep: true });

function refreshCounts(): void {
    const e = editor.value;
    if (!e) return;
    const next = countMedia(e.state.doc);
    counts.images = next.images;
    counts.videos = next.videos;
}

/** 빈 문서는 `''` — 「비었는가」·「고쳤는가」가 평문과 같게. 색은 `#rrggbb` 로 되돌린다(TipTap 이 `rgb(...)` 로 직렬화한다). 이모티콘은 표식을 벗겨 토큰 글자로 */
function htmlOf(e: Pick<Editor, 'isEmpty' | 'getHTML'>): string {
    if (e.isEmpty) return '';
    const raw = emoticonOn ? UtilRichEmoticon.fromEditorHtml(e.getHTML()) : e.getHTML();
    const html = jjalOn ? UtilRichJjal.fromEditorHtml(raw) : raw;
    return advanced ? UtilRichFormats.normalizeColors(html) : html;
}

/** 링크 카드가 켜졌다 — 만들 때 한 번 정한다 */
const linkCardOn = props.linkPreview !== null;

/** 이모티콘이 켜졌다 — 만들 때 한 번 정한다(확장은 만들 때 정해진다) */
const emoticonOn = props.emoticons !== null;
/** 짤이 켜졌다 — 이모티콘과 같이 만들 때 한 번 정한다 */
const jjalOn = props.jjals !== null;

/** 에디터에 넣는 HTML — 이모티콘이 켜졌으면 토큰 글자를 노드 표식으로 바꿔 넣는다 */
function editorContent(value: string): string {
    const withEmoticons = emoticonOn ? UtilRichEmoticon.toEditorHtml(value) : value;
    return jjalOn ? UtilRichJjal.toEditorHtml(withEmoticons) : withEmoticons;
}

function extensions(): Extensions {
    const list = richFormatExtensions(props.level);
    if (emoticonOn) {
        list.push(
            EmoticonInline.configure({
                resolve: (id) => props.emoticons?.resolve(id) ?? null,
                labels: {
                    toolbar: t('richEditor.emoticonTools.toolbar'),
                    size: t('richEditor.emoticonTools.size'),
                    small: t('richEditor.emoticonTools.small'),
                    medium: t('richEditor.emoticonTools.medium'),
                    original: t('richEditor.emoticonTools.original'),
                    remove: t('richEditor.emoticonTools.remove'),
                    removeLabel: t('richEditor.emoticonTools.removeLabel'),
                },
            }),
        );
    }
    if (jjalOn) list.push(JjalInline.configure({ resolve: (id) => props.jjals?.resolve(id) ?? null, blockedLabel: props.jjals?.blockedLabel ?? '' }));
    if (linkCardOn) {
        list.push(LinkCardBlock.configure({ labels: { remove: t('richEditor.linkCardRemove') } }), LinkCardPending.configure({ loading: t('richEditor.linkCardLoading') }));
    }
    if (!advanced) return videoLinksOn ? [...list, ...videoBlocks()] : list;
    return [
        ...list,
        // 이미 글에 있는 이미지는 올리기가 꺼져 있어도 보이고 지울 수 있다
        ImageBlock.configure({
            labels: {
                image: t('richEditor.imageAlt'),
                remove: t('richEditor.imageRemove'),
                broken: t('richEditor.imageBroken'),
                tools: t('richEditor.imageTools.toolbar'),
                alignLeft: t('richEditor.imageTools.alignLeft'),
                alignCenter: t('richEditor.imageTools.alignCenter'),
                alignRight: t('richEditor.imageTools.alignRight'),
                size25: t('richEditor.imageTools.size', { n: 25 }),
                size50: t('richEditor.imageTools.size', { n: 50 }),
                size75: t('richEditor.imageTools.size', { n: 75 }),
                sizeOriginal: t('richEditor.imageTools.sizeOriginal'),
                sizeOriginalShort: t('richEditor.imageTools.sizeOriginalShort'),
                caption: t('richEditor.imageTools.caption'),
                captionPlaceholder: t('richEditor.imageTools.captionPlaceholder', { max: IMAGE_TEXT_MAX }),
                alt: t('richEditor.imageTools.alt'),
                altPlaceholder: t('richEditor.imageTools.altPlaceholder'),
                gallery: t('richEditor.gallery.make'),
                galleryHint: t('richEditor.gallery.makeHint'),
                ...captionStyleLabels(),
            },
        }),
        // 사진 모음(나란히·콜라주·슬라이드) — 사진 도구 막대의 「모아보기」로 만든다
        ImageGallery.configure({
            labels: {
                gallery: t('richEditor.gallery.label'),
                tools: t('richEditor.gallery.toolbar'),
                grid: t('richEditor.gallery.grid'),
                collage: t('richEditor.gallery.collage'),
                slide: t('richEditor.gallery.slide'),
                split: t('richEditor.gallery.split'),
                caption: t('richEditor.imageTools.caption'),
                captionPlaceholder: t('richEditor.imageTools.captionPlaceholder', { max: IMAGE_TEXT_MAX }),
                remove: t('richEditor.gallery.remove'),
                ...captionStyleLabels(),
            },
        }),
        ...videoBlocks(),
        UploadSlots,
    ];
}

/** 캡션 모양 이름(사진·사진 모음이 같이 쓴다) */
function captionStyleLabels() {
    const c = (key: string) => t(`richEditor.captionStyle.${key}`);
    return { captionStyle: c('label'), card: c('card'), plain: c('plain'), overlay: c('overlay'), chip: c('chip'), note: c('note') };
}

/** 간단 수준의 영상 주소 붙여넣기가 켜졌다 — 만들 때 한 번 정한다 */
const videoLinksOn = !advanced && props.videoLinks > 0;

/** 영상 노드 — 유튜브 + 그 밖의 플랫폼 */
function videoBlocks(): Extensions {
    const providers: RichEmbedProvider[] = ['chzzk', 'soop', 'tiktok', 'instagram'];
    const names = Object.fromEntries(providers.map((p) => [p, t(`richEditor.embedNames.${p}`)])) as EmbedBlockLabels['names'];
    const remove = Object.fromEntries(providers.map((p) => [p, t('richEditor.embedRemove', { name: names[p] })])) as EmbedBlockLabels['remove'];
    return [
        YoutubeBlock.configure({ labels: { video: t('richEditor.youtubeLabel'), remove: t('richEditor.youtubeRemove') } }),
        EmbedBlock.configure({ labels: { names, remove } }),
    ];
}

/**
 * 붙여 넣은 글자가 주소 하나뿐이면 바꾼다(계약 editor-quick-insert) — 영상 주소는 영상 카드(`pasteVideo`), 그 밖의 http(s) 주소는 링크 카드(`pasteLinkCard`).
 * 영상 주소는 영상 카드로 못 넣어도(한도·간단 수준) 링크 카드로 만들지 않는다(링크 글자 그대로). 문장 속 주소·여러 줄은 여기 오지 않는다(주소 하나뿐일 때만).
 * @returns {boolean} 바꿔 넣었으면 true.
 */
function pasteUrl(view: EditorView, text: string): boolean {
    if (!/^https?:\/\/\S+$/i.test(text)) return false;
    const videoId = UtilRichMedia.youtubeIdOf(text);
    const embed = videoId ? null : UtilRichMedia.embedOf(text);
    if (videoId || embed) return pasteVideo(view, videoId, embed);
    return pasteLinkCard(view, text);
}

/**
 * 영상 주소를 영상 카드로 넣는다 — 고급 수준은 늘(유튜브 블록·embed 블록), 간단 수준은 `videoLinks` 가 켜졌을 때 한도까지. 한도가 차면 안내하고 링크로 붙게 둔다.
 * @returns {boolean} 카드로 넣었으면 true.
 */
function pasteVideo(view: EditorView, videoId: string | null, embed: RichEmbed | null): boolean {
    if (!advanced && !videoLinksOn) return false;
    if (!advanced && countMedia(view.state.doc).videos >= props.videoLinks) {
        showNotice(t('richEditor.videoLinkLimit', { max: props.videoLinks }));
        return false;
    }
    const e = editor.value;
    if (!e) return false;
    const node = videoId ? { type: 'youtube', attrs: { videoId } } : { type: 'embed', attrs: { marker: UtilRichMedia.embedMarker(embed as RichEmbed) } };
    e.chain().focus().insertContentAt(view.state.selection.to, node).run();
    return true;
}

/* ── 링크 카드(붙여넣기 → 자리 표시 → 카드 또는 링크 글자) ── */

/** 붙여넣기 번호 — 받는 중 자리 표시를 찾는 열쇠 */
let pendingSeq = 0;
/** 카드로 바꾸는 트랜잭션 표시 — 「되돌리기」 안내가 이 변화로는 닫히지 않게 */
const LINK_CARD_META = 'richLinkCardConvert';

/**
 * 주소를 링크 글자로 넣고(보통 붙여넣기와 같은 모양) 받는 동안 「불러오는 중」을 옆에 단다 — 받으면 `applyPreview` 가 카드로 바꾼다.
 * 글자를 골라 둔 채 붙이면 지금처럼 그 글자에 링크를 건다(Link 확장). 코드 안은 바꾸지 않는다.
 * @returns {boolean} 넣었으면 true.
 */
function pasteLinkCard(view: EditorView, url: string): boolean {
    const fetcher = props.linkPreview;
    if (!linkCardOn || !fetcher || !UtilRichLinkCard.isSingleUrl(url)) return false;
    const { state } = view;
    const linkType = state.schema.marks.link;
    if (!state.selection.empty || !linkType) return false;
    const $from = state.selection.$from;
    if (!$from.parent.isTextblock || $from.parent.type.spec.code) return false;

    const id = ++pendingSeq;
    const from = state.selection.from;
    const to = from + url.length;
    const tr = state.tr.insertText(url, from);
    tr.addMark(from, to, linkType.create({ href: url }));
    addLinkCardPending(tr, id, from, to);
    view.dispatch(tr.scrollIntoView());

    fetcher(url)
        .catch((): RichLinkPreview | null => null)
        .then((preview) => applyPreview(id, url, preview));
    return true;
}

/** 카드를 넣은 뒤 그 카드의 위치 — `replaceRangeWith` 가 문단을 통째로 바꿨는지에 따라 한 칸 차이가 난다 */
function cardPosNear(tr: Transaction, from: number): number | null {
    const mapped = tr.mapping.map(from, -1);
    for (const pos of [mapped, mapped + 1, mapped - 1, mapped + 2]) {
        if (pos >= 0 && pos <= tr.doc.content.size && tr.doc.nodeAt(pos)?.type.name === 'linkCard') return pos;
    }
    return null;
}

/**
 * 미리보기를 받았다 — 제목이 있고 주소 글자가 그대로면 카드로 바꾼다(되돌리기 한 번에 링크 글자로 돌아가게 따로 기록한다). 아니면 자리 표시만 뗀다.
 * 받는 동안 에디터가 사라졌거나 주소 글자를 고쳤으면 아무것도 바꾸지 않는다.
 */
function applyPreview(id: number, url: string, preview: RichLinkPreview | null): void {
    const e = editor.value;
    if (!e || e.isDestroyed) return;
    const { state } = e;
    const range = findLinkCardPending(state, id);
    const tr = removeLinkCardPending(state.tr, id);
    const data = range && state.doc.textBetween(range.from, range.to) === url ? UtilRichLinkCard.fromPreview(preview, url) : null;
    const cardType = state.schema.nodes.linkCard;
    if (!range || !data || !cardType) {
        e.view.dispatch(tr.setMeta('addToHistory', false));
        return;
    }

    const cursorAtEnd = state.selection.empty && state.selection.from === range.to;
    closeHistory(tr);
    tr.replaceRangeWith(range.from, range.to, cardType.create(data));
    const pos = cardPosNear(tr, range.from);
    if (pos !== null && cursorAtEnd) {
        // 주소 끝에서 기다리던 커서는 카드 바로 뒤 줄로 — 카드가 "고른 노드"가 되면 다음 글자가 카드를 지워 버린다
        const after = pos + (tr.doc.nodeAt(pos)?.nodeSize ?? 1);
        const paragraph = state.schema.nodes.paragraph;
        if (!tr.doc.nodeAt(after)?.isTextblock && paragraph) tr.insert(after, paragraph.create());
        if (tr.doc.nodeAt(after)?.isTextblock) tr.setSelection(TextSelection.create(tr.doc, after + 1));
    }
    tr.setMeta(LINK_CARD_META, true);
    e.view.dispatch(tr);
    if (pos !== null) showCardToast(pos);
    // 출처 칸이 있는 글쓰기면 카드로 바꾼 주소를 출처로도 알린다(사용자 2026-12-02 — 기사 주소만 붙여 넣어도 출처가 자동으로). 이름은 사이트 이름, 없으면 주소의 호스트.
    // 넣을지·겹치는지는 부모(`UtilPostSource.addFound`)가 정한다 — 출처 줄 자동 등록과 같은 이벤트
    if (props.pasteSources && !props.disabled) emit('pasteSource', { url: data.url, name: data.site || hostOf(data.url) });
}

/** 주소의 호스트(`www.` 뗌) — 출처 이름이 없을 때 */
function hostOf(url: string): string {
    try {
        return new URL(url).hostname.replace(/^www\./, '');
    } catch {
        return '';
    }
}

/** 「카드로 바꿨어요 · 링크 글자로 되돌리기」 — 카드 바로 아래, 6초 또는 다음에 글을 고칠 때까지 */
const contentWrap = ref<HTMLElement | null>(null);
/** 빈 자리 안내 글이 여러 줄로 편집 칸보다 길면 감싸개 최소 높이를 그만큼(위아래 여백 포함) — 아래 칸을 덮지 않게 */
const placeholderEl = ref<HTMLElement | null>(null);
const placeholderMinH = ref(0);
let placeholderObserver: ResizeObserver | null = null;
watch(placeholderEl, (el) => {
    placeholderObserver?.disconnect();
    placeholderObserver = null;
    placeholderMinH.value = 0;
    if (!el || typeof ResizeObserver === 'undefined') return;
    placeholderObserver = new ResizeObserver(() => (placeholderMinH.value = Math.ceil(el.offsetHeight + el.offsetTop * 2)));
    placeholderObserver.observe(el);
});
onBeforeUnmount(() => placeholderObserver?.disconnect());
/** 늘어난 안내 글 자리(편집 칸 아래)를 눌러도 편집 칸으로 — 감싸개 자체를 누른 때만 */
function onWrapClick(e: MouseEvent): void {
    if (e.target === contentWrap.value && isEmpty.value) editor.value?.commands.focus('end');
}
const cardToast = ref<{ pos: number; left: number; top: number } | null>(null);
let cardToastTimer: ReturnType<typeof setTimeout> | null = null;

function hideCardToast(): void {
    cardToast.value = null;
    if (cardToastTimer) clearTimeout(cardToastTimer);
    cardToastTimer = null;
}

function showCardToast(pos: number): void {
    nextTick(() => {
        const e = editor.value;
        const wrap = contentWrap.value;
        const dom = e && !e.isDestroyed ? (e.view.nodeDOM(pos) as HTMLElement | null) : null;
        if (!dom || !wrap || !(dom instanceof HTMLElement)) return;
        const box = dom.querySelector('.rt-link-card') ?? dom;
        const rect = box.getBoundingClientRect();
        const base = wrap.getBoundingClientRect();
        hideCardToast();
        cardToast.value = { pos, left: Math.max(0, rect.left - base.left), top: rect.bottom - base.top + 6 };
        cardToastTimer = setTimeout(hideCardToast, 6000);
    });
}

/** 되돌리기 — 그 카드만 링크 글자 한 줄로 바꾼다 */
function revertCard(): void {
    const e = editor.value;
    const toast = cardToast.value;
    hideCardToast();
    if (!e || !toast) return;
    const { state } = e;
    const node = state.doc.nodeAt(toast.pos);
    const paragraph = state.schema.nodes.paragraph;
    if (!node || node.type.name !== 'linkCard' || !paragraph) return;
    const url = String(node.attrs.url ?? '');
    const link = state.schema.marks.link;
    const line = paragraph.create(null, url ? state.schema.text(url, link ? [link.create({ href: url })] : []) : null);
    const tr = state.tr.replaceWith(toast.pos, toast.pos + node.nodeSize, line);
    tr.setSelection(TextSelection.create(tr.doc, toast.pos + 1 + url.length));
    e.view.dispatch(tr.scrollIntoView());
    e.commands.focus();
}

/* ── 「/」 넣기 메뉴 · 「:」 최근 로보티콘 줄 ── */

const quickOn = props.quickInsert !== null;
/** 「:」 줄 — 로보티콘을 켰고 앱이 줄 내용(`#quickEmoticons`)을 줄 때 */
const colonOn = computed(() => quickOn && Boolean(props.quickInsert?.emoticon) && Boolean(slots.quickEmoticons));
/** 구분선을 쓸 수 있는 수준(StarterKit `horizontalRule`) */
const dividerOn = advanced || props.level === 'DOCUMENT';

const quick = useRichQuickTrigger({ allowed: (kind) => quickOn && !props.disabled && (kind === 'slash' || colonOn.value) });
const quickTrigger = quick.trigger;
const quickActive = ref(0);
const quickMobile = ref(false);
const quickPos = ref({ left: 0, top: 0 });
const keyboardInset = ref(0);
const quickBox = ref<HTMLElement | null>(null);
const quickListId = `${useId()}-quick`;

/** 지금 쓸 수 있는 항목 — 그 자리에서 못 쓰는 것(짤을 받지 않는 게시판·사진 올리기 불가·간단 수준의 유튜브·구분선)은 숨긴다 */
const quickAvailable = computed<Record<RichQuickItemKey, boolean>>(() => ({
    emoticon: Boolean(props.quickInsert?.emoticon),
    jjal: Boolean(props.quickInsert?.jjal) && jjalOn,
    image: imageOn.value,
    youtube: advanced,
    link: true,
    divider: dividerOn,
}));

const quickItems = computed<RichSlashMenuItem[]>(() => {
    const current = quickTrigger.value;
    if (current?.kind !== 'slash') return [];
    return RICH_QUICK_ITEMS.filter((key) => quickAvailable.value[key])
        .map((key) => ({
            key,
            label: t(`richEditor.quick.${key}`),
            icon: RICH_QUICK_ICONS[key],
            hint: key === 'emoticon' ? t('richEditor.quick.emoticonHint') : key === 'jjal' ? t('richEditor.quick.jjalHint') : undefined,
        }))
        .filter((item) => UtilRichQuick.matches(item.key, item.label, current.query));
});

/** 모바일(터치·좁은 화면)이면 키보드 위 가로 줄 */
function isMobileLayout(): boolean {
    return typeof window !== 'undefined' && typeof window.matchMedia === 'function' && window.matchMedia('(max-width: 767px), (pointer: coarse)').matches;
}

/** 문서 위치의 화면 좌표를 에디터 본문 상자 기준으로 */
function coordsInWrap(pos: number): { left: number; top: number; bottom: number; width: number } | null {
    const e = editor.value;
    const wrap = contentWrap.value;
    if (!e || e.isDestroyed || !wrap) return null;
    try {
        const at = e.view.coordsAtPos(pos);
        const base = wrap.getBoundingClientRect();
        return { left: at.left - base.left, top: at.top - base.top, bottom: at.bottom - base.top, width: base.width };
    } catch {
        return null;
    }
}

/** 데스크톱 메뉴 자리 — 여는 글자 바로 아래, 본문 상자 밖으로 넘치지 않게 */
function placeQuick(): void {
    const current = quickTrigger.value;
    if (!current) return;
    quickMobile.value = isMobileLayout();
    if (quickMobile.value) {
        updateKeyboardInset();
        return;
    }
    const at = coordsInWrap(current.from);
    if (!at) return;
    const width = current.kind === 'slash' ? 256 : 352;
    quickPos.value = { left: Math.max(0, Math.min(at.left, at.width - width)), top: at.bottom + 4 };
}

/** 휴대폰 키보드 높이 — 보이는 화면(visualViewport)이 줄어든 만큼 줄을 올린다 */
function updateKeyboardInset(): void {
    const vv = typeof window !== 'undefined' ? window.visualViewport : null;
    keyboardInset.value = vv ? Math.max(0, Math.round(window.innerHeight - vv.height - vv.offsetTop)) : 0;
}

/* 모바일 줄이 열린 동안만 키보드 높이를 따라간다(외부 브라우저 상태 동기화) */
watch(
    () => Boolean(quickTrigger.value) && quickMobile.value,
    (on, _was, onCleanup) => {
        const vv = typeof window !== 'undefined' ? window.visualViewport : null;
        if (!on || !vv) return;
        vv.addEventListener('resize', updateKeyboardInset);
        vv.addEventListener('scroll', updateKeyboardInset);
        onCleanup(() => {
            vv.removeEventListener('resize', updateKeyboardInset);
            vv.removeEventListener('scroll', updateKeyboardInset);
        });
    },
);

/* 고른 항목을 에디터(초점은 에디터에 있다)의 화면 읽기 속성으로 알린다(외부 DOM 동기화) */
watch(
    () => (quickTrigger.value?.kind === 'slash' && quickItems.value[quickActive.value] ? `${quickListId}-${quickItems.value[quickActive.value]?.key}` : null),
    (activeId) => {
        const dom = editor.value?.view.dom;
        if (!dom) return;
        if (activeId) {
            dom.setAttribute('aria-controls', quickListId);
            dom.setAttribute('aria-activedescendant', activeId);
        } else {
            dom.removeAttribute('aria-controls');
            dom.removeAttribute('aria-activedescendant');
        }
    },
);

/* ── 떠 있는 서식 띠(고른 글자 위 — 휴대폰은 아래) ── */
const floatBox = ref<HTMLElement | null>(null);
const floatOn = ref(false);
/** 자리를 잡은 뒤에만 보인다(처음 한 번 그릴 때 옛 자리에 번쩍이지 않게) */
const floatPlaced = ref(false);
const floatPos = ref({ left: 0, top: 0 });
const editorFocused = ref(false);
/** 마우스로 글자를 끄는 중 — 놓을 때 띠를 띄운다 */
const selecting = ref(false);

/** 띠를 보일지 정하고 자리를 잡는다 — 글자를 고른 동안(빈 선택·그림 고르기·코드 블록·넣기 메뉴가 열린 동안은 아니다) */
function updateFloat(): void {
    const e = editor.value;
    const sel = e && !e.isDestroyed ? e.state.selection : null;
    const show = Boolean(
        e && sel && editorFocused.value && !selecting.value && !props.disabled && e.isEditable && sel instanceof TextSelection && !sel.empty && !quickTrigger.value && !e.isActive('codeBlock'),
    );
    if (!show) {
        floatOn.value = false;
        floatPlaced.value = false;
        return;
    }
    floatOn.value = true;
    nextTick(placeFloat);
}

/** 띠 자리 — 데스크톱은 고른 글자 위 가운데(위가 화면 밖이면 아래), 휴대폰은 고른 글자 아래. 본문 상자 밖으로 넘치지 않게 */
function placeFloat(): void {
    const e = editor.value;
    const box = floatBox.value;
    const wrap = contentWrap.value;
    if (!e || !box || !wrap || !floatOn.value) return;
    const { from, to } = e.state.selection;
    const start = coordsInWrap(from);
    const end = coordsInWrap(to);
    if (!start || !end) return;
    const width = box.offsetWidth;
    const height = box.offsetHeight;
    // 한 줄 안이면 고른 글자 가운데, 여러 줄이면 첫 줄 시작에 맞춘다
    const anchor = Math.abs(start.top - end.top) < 2 ? (start.left + end.left) / 2 : start.left;
    const left = Math.max(0, Math.min(anchor - width / 2, start.width - width));
    const above = start.top - height - 8;
    const below = end.bottom + 10;
    const offscreenAbove = wrap.getBoundingClientRect().top + above < 8;
    floatPos.value = { left, top: isMobileLayout() || offscreenAbove ? below : above };
    floatPlaced.value = true;
}

/* 마우스로 글자를 끄는 동안은 띠를 숨기고, 놓으면 띄운다(외부 브라우저 이벤트 동기화) */
function onEditorMouseDown(event: MouseEvent): void {
    // 띠 단추를 누른 것은 끌기가 아니다
    if (event.button === 0 && !(event.target instanceof Node && floatBox.value?.contains(event.target))) selecting.value = true;
}
function onWindowMouseUp(): void {
    if (!selecting.value) return;
    selecting.value = false;
    updateFloat();
}
onMounted(() => window.addEventListener('mouseup', onWindowMouseUp));
onBeforeUnmount(() => window.removeEventListener('mouseup', onWindowMouseUp));

/** 에디터 트랜잭션마다 — 여는 글자를 따라가고, 「되돌리기」 안내를 닫거나 옮긴다 */
function onEditorTransaction(tr: Transaction): void {
    updateFloat();
    const before = quickTrigger.value;
    quick.onTransaction(tr);
    const after = quickTrigger.value;
    if (after && !before) quickMobile.value = isMobileLayout(); // 처음 그릴 때부터 모바일 줄/데스크톱 상자를 맞게
    if (after && (after.kind !== before?.kind || after.from !== before?.from)) nextTick(placeQuick);
    if (after?.query !== before?.query) quickActive.value = 0;

    if (cardToast.value && tr.docChanged) {
        if (tr.getMeta(LINK_CARD_META)) cardToast.value = { ...cardToast.value, pos: tr.mapping.map(cardToast.value.pos) };
        else hideCardToast();
    }
}

/** 넣기 메뉴·「:」 줄이 열린 동안의 키 — ↑↓ 고르기 · Enter/Tab 넣기 · Esc 닫기(조합 중인 한글 입력은 건드리지 않는다) */
function quickKeyDown(event: KeyboardEvent): boolean {
    const current = quickTrigger.value;
    if (!current || event.isComposing) return false;
    if (event.key === 'Escape') {
        event.stopPropagation(); // 에디터를 담은 대화상자까지 닫히지 않게
        quick.close();
        return true;
    }
    if (current.kind !== 'slash') return false;
    const items = quickItems.value;
    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
        if (!items.length) return false;
        const step = event.key === 'ArrowDown' ? 1 : -1;
        quickActive.value = (quickActive.value + step + items.length) % items.length;
        return true;
    }
    if (event.key === 'Enter' || event.key === 'Tab') {
        const item = items[quickActive.value];
        if (!item) {
            quick.close();
            return false;
        }
        pickQuick(item.key);
        return true;
    }
    return false;
}

/** 고르기 창이 붙을 커서 자리(보이지 않는 점) */
const caretAnchor = ref<HTMLElement | null>(null);
const caretStyle = ref<Record<string, string>>({ left: '0px', top: '0px', height: '1px' });

function placeCaretAnchor(pos: number): void {
    const at = coordsInWrap(pos);
    if (!at) return;
    caretStyle.value = { left: `${at.left}px`, top: `${at.top}px`, height: `${Math.max(1, at.bottom - at.top)}px` };
}

/** 고르기 창을 열어 달라고 한다 — 커서 자리를 먼저 옮겨 두고(데스크톱 팝오버가 거기 붙는다) 그려진 뒤 알린다 */
function requestPicker(tab: RichQuickPickerTab, pos: number): void {
    placeCaretAnchor(pos);
    nextTick(() => emit('quickPicker', tab, caretAnchor.value));
}

/** 넣기 메뉴 항목을 골랐다 — `/거르기글자` 를 지우고 그 동작 */
function pickQuick(key: RichQuickItemKey): void {
    const e = editor.value;
    const current = quickTrigger.value;
    if (!e || !current) return;
    quick.take(e);
    switch (key) {
        case 'emoticon':
        case 'jjal':
            requestPicker(key, current.from);
            break;
        case 'image':
            pickImages();
            break;
        case 'youtube':
            openYoutube();
            break;
        case 'link':
            openLink();
            break;
        case 'divider':
            e.chain().focus().setHorizontalRule().run();
            break;
    }
}

/** 「:」 줄에 주는 값 */
const colonSlot = computed<RichQuickEmoticonSlotProps>(() => ({
    take: () => {
        const e = editor.value;
        if (e) quick.take(e);
    },
    openAll: () => {
        const e = editor.value;
        const current = quickTrigger.value;
        if (!e || !current) return;
        quick.take(e);
        requestPicker('emoticon', current.from);
    },
    close: quick.close,
    mobile: quickMobile.value,
}));

/** 이번 붙여넣기 HTML 의 `<!--SourceURL:-->`(브라우저가 넣어 주면) — `transformPastedHTML` 이 적고 바로 뒤 `transformPasted` 가 쓴다 */
let pastedSourceUrl: string | null = null;

/**
 * 클립보드 HTML 머리말의 원문 주소 — 이 사이트 안에서 복사한 것은 출처로 보지 않는다
 * @returns {string | null} 주소, 없으면 null.
 */
function sourceUrlComment(pasted: string): string | null {
    const url = pasted.match(/<!--\s*SourceURL:\s*(\S+?)\s*-->/i)?.[1] ?? null;
    if (!url) return null;
    try {
        return new URL(url).origin === window.location.origin ? null : url;
    } catch {
        return null;
    }
}

/** 이미지를 받지 않는 에디터에 파일이 왔다 */
function refuseFiles(): void {
    showNotice(t('richEditor.imageNotAllowed'));
}

const editor = useEditor({
    content: editorContent(html.value),
    extensions: extensions(),
    editable: !props.disabled,
    editorProps: {
        attributes: {
            class: [
                'rich-text py-2.5 pl-3 pr-3 text-[0.9375rem]',
                props.compact ? 'min-h-[5.5rem]' : 'min-h-[14rem] md:min-h-[20rem]',
                advanced ? 'md:pl-8' : '',
            ].join(' '),
            role: 'textbox',
            'aria-multiline': 'true',
            spellcheck: 'false',
            ...(props.labelledby ? { 'aria-labelledby': props.labelledby } : { 'aria-label': props.ariaLabel || t('richEditor.body') }),
            ...(props.describedby ? { 'aria-describedby': props.describedby } : {}),
        },
        // 다른 곳에서 복사한 글의 팔레트 밖 색·다른 style 은 지운다(저장하면 어차피 사라지므로 에디터에서도 미리 없앤다)
        transformPastedHTML: (pasted) => {
            pastedSourceUrl = props.pasteSources ? sourceUrlComment(pasted) : null;
            return advanced ? UtilRichFormats.cleanPastedStyles(pasted) : pasted;
        },
        // 붙여 넣은 글 끝의 출처 줄 — 찾으면 부모에 알리고 출처 줄은 본문에서 뺀다(`pasteSources`)
        transformPasted: (slice) => {
            const fallback = pastedSourceUrl;
            pastedSourceUrl = null;
            if (!props.pasteSources || props.disabled) return slice;
            const found = takePasteSource(slice, fallback);
            if (!found) return slice;
            emit('pasteSource', found.source);
            return found.slice;
        },
        // 이미지 파일 붙여넣기 — 글자가 함께 들어 있으면(워드·엑셀 복사) 글자 붙여넣기를 그대로 둔다
        handlePaste: (view, event) => {
            const data = event.clipboardData;
            if (!data || props.disabled) return false;
            const images = Array.from(data.files).filter((f) => f.type.startsWith('image/'));
            const text = data.getData('text/plain').trim();
            if (!images.length && text && pasteUrl(view, text)) return true;
            if (!images.length || text) return false;
            if (!imageOn.value) {
                refuseFiles();
                return true;
            }
            queueFiles(images, view.state.selection.to);
            return true;
        },
        // 넣기 메뉴·「:」 줄이 열린 동안의 키(↑↓·Enter·Esc)
        handleKeyDown: (_view, event) => quickKeyDown(event),
        // 파일 끌어다 놓기 — 에디터 안에서 노드를 옮기는 끌기(`moved`)는 건드리지 않는다.
        // 파일이면 종류와 상관없이 가로챈다(놓친 파일을 브라우저가 열어 버려 쓰던 글이 사라지는 것을 막는다)
        handleDrop: (view, event, _slice, moved) => {
            if (moved || props.disabled) return false;
            const dropped = Array.from(event.dataTransfer?.files ?? []);
            if (!dropped.length) return false;
            if (!imageOn.value) {
                refuseFiles();
                return true;
            }
            const at = view.posAtCoords({ left: event.clientX, top: event.clientY });
            queueFiles(dropped, at?.pos ?? view.state.selection.to);
            return true;
        },
    },
    onCreate: ({ editor: e }) => {
        refreshCounts();
        emit('ready', htmlOf(e));
    },
    onUpdate: ({ editor: e }) => {
        refreshCounts();
        html.value = htmlOf(e);
    },
    onTransaction: ({ transaction }) => onEditorTransaction(transaction),
    onFocus: () => {
        editorFocused.value = true;
        updateFloat();
    },
    // 초점이 나가면 넣기 메뉴·서식 띠를 닫는다(메뉴 단추는 mousedown 을 막아 초점을 가져가지 않는다)
    onBlur: ({ event }) => {
        editorFocused.value = false;
        updateFloat();
        const next = event.relatedTarget;
        if (next instanceof Node && quickBox.value?.contains(next)) return;
        quick.close();
    },
});

const isEmpty = computed(() => editor.value?.isEmpty ?? true);

/**
 * 이미지는 블록이라 문단 글자 끝에 넣으면 ProseMirror 가 그 문단 **뒤**로 옮겨 넣는다. 예약한 자리가 문단 안쪽이면 여러 장의 순서가 뒤집히므로
 * 자리를 처음부터 "그 문단 바로 뒤"(블록 경계)로 정해 둔다 — 여러 장이 같은 경계에 예약되면 먼저 들어간 이미지 뒤로 밀린다(community 와 같다).
 */
function blockBoundary(e: Editor, pos: number): number {
    const $pos = e.state.doc.resolve(Math.min(Math.max(pos, 0), e.state.doc.content.size));
    return $pos.parent.isTextblock ? $pos.after() : $pos.pos;
}

/** 고른 파일들을 올리기 목록에 넣고, 다 올라오면 들어갈 자리를 정해 둔다 */
function queueFiles(files: File[], pos: number): void {
    const e = editor.value;
    if (!e || !files.length) return;
    if (!imageOn.value) {
        refuseFiles();
        return;
    }
    const ids = addUploads(files);
    const at = blockBoundary(e, pos);
    for (const id of ids) reserveSlot(e, id, at);
}

/** 한 장이 올라왔다 — 고른 자리에 이미지를 넣는다 */
function insertUploaded(id: string, result: RichImageUploadResult): void {
    const e = editor.value;
    if (!e) return;
    const pos = takeSlot(e, id) ?? blockBoundary(e, e.state.selection.to);
    // updateSelection: false — 넣은 이미지가 "선택된 노드"가 되면 다음에 치는 글자가 그 이미지를 대신해 버린다
    // 새로 넣는 이미지는 가운데 정렬·원본 크기(이미지 도구 계약) — 예전 글의 이미지는 건드리지 않으면 왼쪽 그대로
    e.chain()
        .insertContentAt(
            pos,
            { type: 'image', attrs: { imageId: result.id, src: result.url, width: result.width, height: result.height, align: 'center' } },
            { updateSelection: false },
        )
        .run();
}

/* ── 파일 고르기 ── */
const fileInput = ref<HTMLInputElement | null>(null);

function pickImages(): void {
    if (!editor.value || props.disabled || !imageOn.value) return;
    fileInput.value?.click();
}

/** 올리기 띠에 파일을 놓았다 — 커서 자리를 기준으로 넣는다 */
function onZoneFiles(files: File[]): void {
    const e = editor.value;
    if (!e || props.disabled) return;
    queueFiles(files, e.state.selection.to);
}

function onFilesPicked(event: Event): void {
    const input = event.target as HTMLInputElement;
    const picked = Array.from(input.files ?? []);
    input.value = ''; // 같은 파일을 다시 골라도 change 가 나오게
    const e = editor.value;
    if (!e || !picked.length) return;
    queueFiles(picked, e.state.selection.to);
}

/* ── 유튜브 ── */
const youtubeOpen = ref(false);

function openYoutube(): void {
    if (!editor.value || props.disabled) return;
    youtubeOpen.value = true;
}

function insertYoutube(videoId: string): void {
    const e = editor.value;
    if (!e) return;
    // 글자나 이미지가 골라져 있어도 그것을 지우지 않고 그 뒤에 넣는다
    e.chain().focus().insertContentAt(e.state.selection.to, { type: 'youtube', attrs: { videoId } }, { updateSelection: false }).run();
}

/* ── 링크 ── */
const linkOpen = ref(false);
const linkInitial = ref('');
const linkError = ref('');
const hasLink = ref(false);

function openLink(): void {
    const e = editor.value;
    if (!e || props.disabled) return;
    hasLink.value = e.isActive('link');
    linkInitial.value = (e.getAttributes('link').href as string | undefined) ?? '';
    linkError.value = '';
    linkOpen.value = true;
}

/** 주소를 검사한다 — 스킴을 빼고 쓰면 `https://` 를 붙여 주고, http·https·mailto 만 받는다 */
function normalizeUrl(raw: string): string | null {
    const value = raw.trim();
    if (!value) return null;
    const withProtocol = /^[a-z][a-z0-9+.-]*:/i.test(value) ? value : `https://${value}`;
    try {
        const url = new URL(withProtocol);
        return ['http:', 'https:', 'mailto:'].includes(url.protocol) ? url.toString() : null;
    } catch {
        return null;
    }
}

function applyLink(raw: string): void {
    const e = editor.value;
    if (!e) return;
    const href = normalizeUrl(raw);
    if (!href) {
        linkError.value = t('richEditor.linkInvalid');
        return;
    }
    const { from, to } = e.state.selection;
    if (from === to && !e.isActive('link')) {
        // 골라 둔 글자가 없으면 주소 자체를 글자로 넣고 링크를 건다
        e.chain().focus().insertContent({ type: 'text', text: href, marks: [{ type: 'link', attrs: { href } }] }).run();
    } else {
        e.chain().focus().extendMarkRange('link').setLink({ href }).run();
    }
    linkOpen.value = false;
}

function removeLink(): void {
    editor.value?.chain().focus().extendMarkRange('link').unsetLink().run();
    linkOpen.value = false;
}

/* ── 밖에서 바뀐 값·잠금 ── */
watch(html, (value) => {
    const e = editor.value;
    if (e && value !== htmlOf(e)) {
        e.commands.setContent(editorContent(value), { emitUpdate: false });
        refreshCounts();
    }
});

/* 카탈로그(이모티콘·짤)가 늦게 왔다 — 본문의 이모티콘·짤 노드를 다시 그린다(노드 화면은 만들 때 그림을 찾는다).
   같은 본문으로 `setContent` 하면 ProseMirror 가 같은 노드(`node.eq`)의 화면을 그대로 다시 써 토큰 글자로 굳으므로, 노드 화면이 스스로 그림을 다시 찾게 한다 */
watch(
    () => [props.emoticons?.version, props.jjals?.version],
    () => {
        const e = editor.value;
        if (!e || (!emoticonOn && !jjalOn)) return;
        redrawCatalogNodes(e);
    },
);

watch(
    () => props.disabled,
    // 잠글 때는 'update' 를 내지 않는다(기본값은 낸다) — 내면 저장 중에 서버 오류 표시가 지워진다
    (disabled) => editor.value?.setEditable(!disabled, false),
);

onBeforeUnmount(() => {
    if (noticeTimer) clearTimeout(noticeTimer);
    hideCardToast();
    editor.value?.destroy();
});

defineExpose({
    focus: () => editor.value?.commands.focus('end'),
    /** 커서 자리에 글자를 넣는다(고른 글자가 있으면 바꾼다) — 관리자 메일 템플릿의 「변수 넣기」(`{{이름}}`)가 쓴다. 잠겨 있으면 아무 일도 하지 않는다 */
    insertText: (text: string) => {
        if (props.disabled || !editor.value) return;
        editor.value.chain().focus().insertContent({ type: 'text', text }).run();
    },
    /** 커서 자리에 이모티콘 노드를 넣는다(이모티콘이 켜졌을 때만) — 저장 모양은 토큰 글자 */
    insertEmoticon: (id: string) => {
        if (props.disabled || !editor.value || !emoticonOn) return;
        editor.value.chain().focus().insertContent({ type: 'emoticon', attrs: { id } }).run();
    },
    /** 커서 자리에 짤 노드를 넣는다(짤이 켜졌을 때만) — 저장 모양은 토큰 글자 `:jjal-ID:` */
    insertJjal: (id: string) => {
        if (props.disabled || !editor.value || !jjalOn) return;
        editor.value.chain().focus().insertContent({ type: 'jjal', attrs: { id } }).run();
    },
    /** 커서가 있는 문단 바로 뒤에 글자 한 줄짜리 새 문단을 넣는다(메일 템플릿의 「버튼」 자리 `{{button}}`) */
    insertParagraph: (text: string) => {
        const e = editor.value;
        if (props.disabled || !e) return;
        e.chain()
            .focus()
            .insertContentAt(blockBoundary(e, e.state.selection.to), { type: 'paragraph', content: [{ type: 'text', text }] })
            .run();
    },
});
</script>
