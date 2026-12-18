<template>
    <!--
        글 내용 전체 화면 보기(가젯 카드 「내용 보기」 — 사용자 2026-12-11 「링크 복사 좌측에 내용 보기, 누르면 전체화면」).
        열 때 글 하나(`GET /api/posts/{id}` — 글 상세와 같은 응답, 조회수가 오른다)를 받아 제목 · 게시판 · 작성자 줄 · 본문만 보인다(댓글·추천 단추·메뉴는 글 상세에서).
        제목 아래 작성자 줄은 글 상세 머리와 같은 부품(`PostHeadMeta` — 작성자 아바타·이름·등급 · 시각 · 조회 · 추천, 사용자 2026-12-12).
        본문은 글 상세와 같은 규칙으로 그린다 — 에디터 글은 서버가 정화한 HTML(`v-html`, 글 상세 본문과 같은 값 · 같은 손질 `UtilRichBody.enhance` · 이모티콘 · 내 짤),
        평문 글은 문단 · 주소 링크 · 이모티콘 글자. 19금 · 비밀글 · 가려진 글처럼 못 읽으면 까닭만(글로 가는 단추는 아래 줄).
        아래 단추 줄은 창 바닥에 고정(본문만 스크롤 — 대화상자 `footer`, 휴대폰·PC 같음): 왼쪽 「게시판 가기」(그 글의 게시판, 소모임 글이면 소모임 — 글을 받은 뒤, 해산한 소모임은 없음) ·
          오른쪽 「글 보러 가기」(주 단추, 글 상세) · 「닫기」. 이동 단추는 누르면 창을 닫고 간다.
        닫기: 아래 「닫기」 · 오른쪽 위 X · Esc · 뒤로(대화상자 기본).
    -->
    <Dialog
        :visible="visible"
        modal
        :draggable="false"
        :header="post?.title ?? title"
        :style="{ width: '100vw', height: '100dvh', maxHeight: '100dvh' }"
        :pt="{
            root: { class: 'm-0! rounded-none! border-0!' },
            header: { class: 'gap-3' },
            title: { class: 'line-clamp-2 text-base! font-bold' },
            content: { class: 'grow' },
            footer: { class: 'border-t border-surface pt-3! pb-[calc(0.75rem+env(safe-area-inset-bottom))]!' },
        }"
        data-testid="gadget-post-quick-view"
        @update:visible="emit('update:visible', $event)"
    >
        <p v-if="state === 'loading'" class="m-0 flex items-center gap-1.5 py-6 text-sm text-muted-color"><i class="pi pi-spin pi-spinner text-xs" aria-hidden="true" />{{ t('home.quickViewLoading') }}</p>
        <p v-else-if="state === 'error'" class="m-0 py-6 text-sm text-muted-color">{{ errorMessage }}</p>
        <article v-else-if="post" class="pb-4">
            <!-- 머리 — 게시판 이름 · 작성자 줄(글 상세 머리와 같은 부품) -->
            <header class="border-b border-surface pb-3">
                <p class="m-0 text-xs font-semibold text-color">{{ localizedName(post.board.name, post.board.nameEn) }}</p>
                <PostHeadMeta :post="post" class="mt-1.5" />
            </header>
            <!-- 핵심 포인트 — 글 상세와 같은 상자·같은 규칙(AI 기자 뉴스 글 `keyPoints` · 속보 「· 」 요약 · 회원 글의 「핵심 포인트」 양식 머리, 사용자 2026-12-15 「똑같이 보여줘야」) -->
            <PostKeyPoints :points="post.keyPoints?.length ? post.keyPoints : (worldSummary?.points ?? templatePoints?.points)" class="mt-4" />
            <!-- 본문 사진 크게 보기(body 로 옮겨 그린다) -->
            <PostImageViewer v-model:index="bodyImageIndex" :images="bodyImageList" />
            <!-- 서버가 정화한 HTML — 글 상세 본문(`pages/posts/[id]`)과 같은 값을 같은 방식으로 그린다(핵심 포인트 양식 머리는 뺀다) -->
            <!-- eslint-disable-next-line vue/no-v-html -->
            <div v-if="post.contentFormat === 'HTML'" ref="htmlBody" class="rich-text py-4 text-[0.9375rem]" data-testid="gadget-post-quick-view-body" @click="bodyImages.onClick" @keydown="bodyImages.onKeydown" v-html="bodyHtml" />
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
        </article>

        <!-- 바닥 고정 단추 줄 — 왼쪽 게시판 가기 · 오른쪽 글 보러 가기(주) · 닫기 -->
        <template #footer>
            <div class="flex w-full items-center gap-2">
                <Button
                    v-if="boardTo"
                    as="router-link"
                    :to="boardTo"
                    :label="t('home.quickViewGoBoard')"
                    icon="pi pi-list"
                    severity="secondary"
                    variant="outlined"
                    data-testid="gadget-post-quick-view-board"
                    @click="close"
                />
                <div class="ml-auto flex items-center gap-2">
                    <Button as="router-link" :to="`/posts/${postId}`" :label="t('home.quickViewOpenPost')" data-testid="gadget-post-quick-view-open" @click="close" />
                    <Button type="button" :label="t('common.close')" severity="secondary" variant="outlined" data-testid="gadget-post-quick-view-close" @click="close" />
                </div>
            </div>
        </template>
    </Dialog>
</template>

<script setup lang="ts">
import type { PostDetail } from '~/composables/board/api/usePostApi.types';
import UtilRichBody from '#layers/rich-editor/utils/util-rich-body';
import UtilRichEmoticon from '#layers/rich-editor/utils/util-rich-emoticon';
import UtilRichJjal from '#layers/rich-editor/utils/util-rich-jjal';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilGroup from '~/utils/util-group';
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

/** 창을 닫는다(이동 단추도 닫고 간다) */
function close(): void {
    emit('update:visible', false);
}

/** 「게시판 가기」 — 그 글의 게시판, 소모임 글이면 소모임(해산했으면 없음). 글을 받기 전·못 받았으면 없음 */
const boardTo = computed<string | null>(() => {
    const p = post.value;
    if (!p) return null;
    if (p.group) return p.group.dissolved ? null : UtilGroup.detailPath(p.group.id);
    return `/boards/${p.board.slug}`;
});

/** 속보 글의 「· 」 요약(글 상세와 같다) — 상자로 옮기고 본문에는 남은 것만 */
const worldSummary = computed(() => (post.value ? UtilPost.worldSummary(post.value) : null));
/** 회원 글의 「핵심 포인트」 양식 머리(글 상세와 같다) — 상자로 옮기고 본문에서 뺀다 */
const templatePoints = computed(() => (post.value ? UtilPost.templateKeyPoints(post.value) : null));
/** 그릴 에디터 본문 — 양식 머리를 뺀 나머지, 그 밖은 서버 본문 그대로 */
const bodyHtml = computed(() => templatePoints.value?.rest ?? post.value?.content ?? '');
const paragraphs = computed(() => (post.value ? UtilPost.paragraphs(worldSummary.value ? worldSummary.value.rest : post.value.content) : []));

/** 본문 사진을 누르면 원본을 크게 — 글 상세와 같다(`PostImageViewer`) */
const bodyImages = usePostImageViewer();
const { images: bodyImageList, index: bodyImageIndex } = bodyImages;
/** 에디터 글 본문 손질 — 글 상세와 같다(유튜브 · 이미지 실패 자리 · 이모티콘 · 내 짤) */
const htmlBody = ref<HTMLElement | null>(null);
watch(
    [htmlBody, bodyHtml],
    () => {
        if (!htmlBody.value) return;
        UtilRichBody.enhance(t, htmlBody.value);
        bodyImages.prepare(htmlBody.value);
    },
    { flush: 'post' },
);
const emoticonCatalog = useEmoticonCatalog();
watch(
    [htmlBody, bodyHtml, emoticonCatalog.version],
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
    [htmlBody, bodyHtml, jjalCatalog.version],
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
