<template>
    <!--
        글 내용 전체 화면 보기(가젯 카드 「내용 보기」 — 사용자 2026-12-11 「링크 복사 좌측에 내용 보기, 누르면 전체화면」).
        열 때 글 하나(`GET /api/posts/{id}` — 글 상세와 같은 응답, 조회수가 오른다)를 받아 제목 · 게시판 · 날짜 · 본문만 보인다(댓글·추천·메뉴는 글 상세에서).
        본문은 글 상세와 같은 규칙으로 그린다 — 에디터 글은 서버가 정화한 HTML(`v-html`, 글 상세 본문과 같은 값 · 같은 손질 `UtilRichBody.enhance` · 이모티콘 · 내 짤),
        평문 글은 문단 · 주소 링크 · 이모티콘 글자. 19금 · 비밀글 · 가려진 글처럼 못 읽으면 까닭과 「글로 가기」. 맨 아래 「글로 가기 ›」 가 글 상세로 간다.
        닫기: 오른쪽 위 X · Esc · 뒤로(대화상자 기본).
    -->
    <Dialog
        :visible="visible"
        modal
        :draggable="false"
        :header="post?.title ?? title"
        :style="{ width: '100vw', height: '100dvh', maxHeight: '100dvh' }"
        :pt="{ root: { class: 'm-0! rounded-none! border-0!' }, header: { class: 'gap-3' }, title: { class: 'line-clamp-2 text-base! font-bold' }, content: { class: 'grow' } }"
        data-testid="gadget-post-quick-view"
        @update:visible="emit('update:visible', $event)"
    >
        <p v-if="state === 'loading'" class="m-0 flex items-center gap-1.5 py-6 text-sm text-muted-color"><i class="pi pi-spin pi-spinner text-xs" aria-hidden="true" />{{ t('home.quickViewLoading') }}</p>
        <div v-else-if="state === 'error'" class="flex flex-col items-start gap-3 py-6 text-sm text-muted-color">
            <p class="m-0">{{ errorMessage }}</p>
            <NuxtLink :to="`/posts/${postId}`" class="font-semibold text-primary underline underline-offset-2">{{ t('home.quickViewOpenPost') }} ›</NuxtLink>
        </div>
        <article v-else-if="post" class="pb-4">
            <p class="m-0 flex flex-wrap items-center gap-x-1.5 text-xs text-muted-color">
                <span class="font-semibold text-color">{{ localizedName(post.board.name, post.board.nameEn) }}</span>
                <span aria-hidden="true">·</span>
                <PostListDate :iso="post.createdAt" :mode="display.dateDisplay" class="tabular-nums" />
            </p>
            <!-- 서버가 정화한 HTML — 글 상세 본문(`pages/posts/[id]`)과 같은 값을 같은 방식으로 그린다 -->
            <!-- eslint-disable-next-line vue/no-v-html -->
            <div v-if="post.contentFormat === 'HTML'" ref="htmlBody" class="rich-text py-4 text-[0.9375rem]" data-testid="gadget-post-quick-view-body" v-html="post.content" />
            <div v-else class="py-4 text-[0.9375rem] leading-relaxed" data-testid="gadget-post-quick-view-body">
                <p v-for="(lines, i) in paragraphs" :key="i" class="mb-4 break-words last:mb-0">
                    <template v-for="(line, j) in lines" :key="j">
                        <br v-if="j > 0" />
                        <template v-for="(seg, k) in UtilPost.segments(line, siteOrigin)" :key="k">
                            <a
                                v-if="seg.kind === 'link'"
                                :href="seg.href"
                                :target="seg.external ? '_blank' : undefined"
                                :rel="UtilPost.linkRel(seg.external, post.externalLinkNofollow)"
                                class="break-all text-primary underline underline-offset-2"
                            >{{ seg.text }}</a>
                            <EmoticonText v-else :text="seg.text" />
                        </template>
                    </template>
                </p>
            </div>
            <NuxtLink
                :to="`/posts/${post.id}`"
                class="mt-2 flex items-center justify-center gap-1 rounded-lg border border-surface py-3 text-sm font-semibold hover:bg-emphasis focus-visible:outline-2 focus-visible:outline-primary"
                data-testid="gadget-post-quick-view-open"
                @click="emit('update:visible', false)"
            >
                {{ t('home.quickViewOpenPost') }} <i class="pi pi-angle-right text-xs" aria-hidden="true" />
            </NuxtLink>
        </article>
    </Dialog>
</template>

<script setup lang="ts">
import type { PostDetail } from '~/composables/board/api/usePostApi.types';
import UtilRichBody from '#layers/rich-editor/utils/util-rich-body';
import UtilRichEmoticon from '#layers/rich-editor/utils/util-rich-emoticon';
import UtilRichJjal from '#layers/rich-editor/utils/util-rich-jjal';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilPost from '~/utils/util-post';

interface Props {
    visible: boolean;
    postId: string;
    /** 받기 전 머리에 보일 제목(카드의 제목) */
    title: string;
}

const props = defineProps<Props>();
const emit = defineEmits<{ 'update:visible': [value: boolean] }>();

const { t } = useI18n();
const api = usePostApi();
const { localizedName } = useLocalizedName();
const { display } = useBoardDisplay();
const siteOrigin = typeof window === 'undefined' ? '' : window.location.origin;

const post = ref<PostDetail | null>(null);
const state = ref<'idle' | 'loading' | 'ready' | 'error'>('idle');
const errorMessage = ref('');

/** 처음 열 때 한 번 받는다(다시 열면 받은 글 그대로) */
async function load(): Promise<void> {
    state.value = 'loading';
    try {
        post.value = await api.post(props.postId);
        state.value = 'ready';
    } catch (e) {
        errorMessage.value = UtilBoardMessages.of(t, e);
        state.value = 'error';
    }
}
watch(
    () => props.visible,
    (open) => {
        if (open && state.value !== 'ready' && state.value !== 'loading') void load();
    },
    { immediate: true },
);

const paragraphs = computed(() => (post.value ? UtilPost.paragraphs(post.value.content) : []));

/** 에디터 글 본문 손질 — 글 상세와 같다(유튜브 · 이미지 실패 자리 · 이모티콘 · 내 짤) */
const htmlBody = ref<HTMLElement | null>(null);
watch(
    [htmlBody, () => post.value?.content],
    () => {
        if (htmlBody.value) UtilRichBody.enhance(t, htmlBody.value);
    },
    { flush: 'post' },
);
const emoticonCatalog = useEmoticonCatalog();
watch(
    [htmlBody, () => post.value?.content, emoticonCatalog.version],
    () => {
        const el = htmlBody.value;
        if (!el || !UtilRichEmoticon.has(post.value?.content)) return;
        void emoticonCatalog.ensureLoaded();
        UtilRichEmoticon.replaceIn(el, emoticonCatalog.resolve);
    },
    { flush: 'post' },
);
const jjalCatalog = useJjalCatalog();
watch(
    [htmlBody, () => post.value?.content, jjalCatalog.version],
    () => {
        const el = htmlBody.value;
        const content = post.value?.content;
        if (!el || !UtilRichJjal.has(content)) return;
        void jjalCatalog.ensure(UtilRichJjal.ids(content), post.value?.id);
        UtilRichJjal.replaceIn(el, jjalCatalog.image, t('jjal.blockedLabel'));
    },
    { flush: 'post' },
);
</script>
