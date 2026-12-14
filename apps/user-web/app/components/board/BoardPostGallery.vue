<template>
    <!-- 갤러리형(GALLERY) — 정사각 썸네일 격자(모바일 2열 · 데스크톱 4열) + 제목·작성자·날짜. 고정 공지는 위에 한 줄씩. 한 줄 광고(`feedAd`)는 그리지 않는다(이미지 격자에서 튄다) -->
    <div>
        <BoardPinnedList :rows="pinned" :global="globalPinned" :irobit-talk="irobitTalk" :date-display="dateDisplay" :new-post-hours="newPostHours" :link-query="linkQuery" :active-id="activeId" />
        <ul class="m-0 mt-3 grid list-none grid-cols-2 gap-x-3 gap-y-4 p-0 md:grid-cols-4">
            <li v-for="row in rows" :key="row.id" class="min-w-0 rounded-lg" :class="row.id === activeId ? 'post-row-current outline-2 outline-offset-2 outline-primary' : ''">
                <div v-if="row.hiddenReason" class="grid aspect-square place-items-center rounded-lg bg-surface-100 px-2 text-center text-xs text-muted-color dark:bg-surface-800">
                    <span><i class="pi pi-eye-slash mb-1 block text-sm" aria-hidden="true" />{{ t(row.hiddenReason === 'STAFF' ? 'board.hiddenPostStaff' : 'board.hiddenPost') }}</span>
                </div>
                <FoldedRow
                    v-else
                    :reason="overrides.blockedOf(row.author.memberId, row.blocked)"
                    kind="post"
                    class="aspect-square content-center justify-center rounded-lg bg-surface-100 px-2 text-center text-xs dark:bg-surface-800"
                    hide-class="pt-1 text-center"
                >
                    <NuxtLink :to="UtilPost.link(row.id, linkQuery)" :aria-current="row.id === activeId ? 'page' : undefined" class="group block rounded-lg focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary">
                        <div class="aspect-square overflow-hidden rounded-lg bg-surface-100 dark:bg-surface-800">
                            <img v-if="row.thumbnailUrl" :src="row.thumbnailUrl" alt="" class="size-full object-cover transition-transform group-hover:scale-[1.03]" loading="lazy" />
                            <div v-else class="grid size-full place-items-center text-muted-color" aria-hidden="true"><i class="pi pi-image text-xl" /></div>
                        </div>
                        <!-- 칩(처리 상태·소모임 공개 라벨·19 — 갤러리는 말머리를 보이지 않는다)은 칩 위치를 따른다: 제목 위 칩 줄 · 제목 앞 · 글쓴이 줄 아래 칩 줄. 칩이 없으면 칩 줄이 없다.
                             갤러리는 원래 조회·추천을 보이지 않아 「제목 위」 윗줄의 숫자·「일반」 자리 칩도 두지 않는다 -->
                        <PostRowChips v-if="chipPosition === 'ABOVE'" :row="row" :show-prefix="false" class="mt-1.5" />
                        <p class="line-clamp-2 text-sm leading-snug" :class="chipPosition === 'ABOVE' ? 'mt-1' : 'mt-1.5'"><PostRowTitle :row="row" :new-post-hours="newPostHours" :show-prefix="false" :chips="chipPosition === 'BEFORE'" /></p>
                        <p class="mt-0.5 flex flex-wrap items-center gap-x-1 text-xs text-muted-color">
                            <PostAuthorLabel :author="row.author" avatar menu :blocked="row.blocked === 'USER'" />
                            <span aria-hidden="true">·</span>
                            <PostListDate :iso="row.createdAt" :mode="dateDisplay" />
                        </p>
                        <PostRowChips v-if="chipPosition === 'BELOW'" :row="row" :show-prefix="false" class="mt-1" />
                    </NuxtLink>
                </FoldedRow>
            </li>
        </ul>
    </div>
</template>

<script setup lang="ts">
import type { BoardPostListProps } from '~/components/board/BoardPostList.types';
import UtilPost from '~/utils/util-post';

interface Props extends BoardPostListProps {}

const props = withDefaults(defineProps<Props>(), { feedAd: null, chipPosition: 'ABOVE', linkQuery: null, activeId: null, irobitTalk: null });

const { t } = useI18n();
/** 차단한 회원·단어의 글은 접힌 칸 — 서버의 `blocked`(서버 후보)에 이 기기에서 방금 바꾼 것을 겹친다 */
const overrides = useBlockOverrides();
</script>
