<template>
    <!--
        질문·답변형(QA) 게시판 목록 — 시안 `design/maker-area-mockup` ② 그대로(사용자 2026-12-12 「목록은 똑같이」). 글마다 두 줄:
          1) [미해결](빨강 테두리 칩) · [해결됨](초록 테두리 칩) + 굵은 제목(한 줄 말줄임 — 비밀글이면 앞에 자물쇠)
          2) 왼쪽 「말머리  작성자」(흐린 글자, 사이 간격만) …… 오른쪽 「답 n · 3분 전」(답 = 원댓글 수 — AI 첫 답 포함, 서버 `commentCount`. 시각은 늘 지난 시간 글자)
        줄 사이 가는 구분선. 썸네일·새 글 N·추천·조회는 그리지 않는다. 고정 공지는 위에 한 줄씩(다른 모양과 같다 — `BoardPinnedList`).
        칩 위치 설정(`chipPosition`)은 따르지 않는다(상태 칩은 늘 제목 앞, 말머리는 둘째 줄 글자). 상태가 없는 줄(옛 응답)은 칩 없이 제목만.
    -->
    <div>
        <BoardPinnedList :rows="pinned" :global="globalPinned" :irobit-talk="irobitTalk" :date-display="dateDisplay" :new-post-hours="newPostHours" :link-query="linkQuery" :active-id="activeId" />
        <ul class="m-0 list-none p-0" data-testid="board-qa-list">
            <template v-for="(row, i) in rows" :key="row.id">
                <li class="border-b border-surface" :class="row.id === activeId ? 'post-row-current' : ''">
                    <p v-if="row.hiddenReason" class="m-0 flex items-center gap-1.5 px-1 py-2.5 text-sm text-muted-color">
                        <i class="pi pi-eye-slash text-xs" aria-hidden="true" />{{ t(row.hiddenReason === 'STAFF' ? 'board.hiddenPostStaff' : 'board.hiddenPost') }}
                    </p>
                    <!-- 차단한 회원·단어의 글은 접힌 한 줄(「보기」로 그 자리에서 펼친다) -->
                    <FoldedRow v-else :reason="overrides.blockedOf(row.author.memberId, row.blocked)" kind="post" class="px-1 py-2.5 text-sm" hide-class="px-1 pb-2">
                        <NuxtLink
                            :to="UtilPost.link(row.id, linkQuery)"
                            :aria-current="row.id === activeId ? 'page' : undefined"
                            class="block px-1 py-2.5 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary"
                            data-testid="board-qa-row"
                        >
                            <!-- 첫 줄 — 상태 칩 + 굵은 제목(14px · 600, 칩과 6px) -->
                            <span class="flex min-w-0 items-center gap-1.5 text-sm font-semibold text-color">
                                <span
                                    v-if="row.qa"
                                    class="shrink-0 whitespace-nowrap rounded border px-1.5 py-px text-[0.6875rem] font-bold"
                                    :class="CHIP[row.qa.status]"
                                    :data-verify="row.qa.status"
                                    data-testid="lab-verify-status"
                                >
                                    <span class="sr-only">{{ t('lab.verifyStatusLabel') }}: </span>{{ t(`lab.verifyStatus.${row.qa.status}`) }}
                                </span>
                                <i v-if="row.secret" class="pi pi-lock shrink-0 text-xs text-muted-color" :title="t('post.secretMark')" aria-hidden="true" data-testid="post-row-secret" />
                                <span v-if="row.secret" class="sr-only">{{ t('post.secretMark') }}</span>
                                <span class="min-w-0 flex-1 truncate">{{ row.title }}</span>
                            </span>
                            <!-- 둘째 줄 — 말머리 · 작성자(흐린 12px, 사이 8px) …… 답 n · 시각 -->
                            <span class="mt-1 flex min-w-0 items-center gap-2 text-xs text-muted-color">
                                <span v-if="row.prefix" class="shrink-0" data-testid="board-qa-prefix">{{ row.prefix.name }}</span>
                                <PostAuthorLabel :author="row.author" menu :blocked="row.blocked === 'USER'" class="min-w-0" />
                                <span class="ml-auto shrink-0 whitespace-nowrap tabular-nums" data-testid="board-qa-meta">
                                    {{ t('lab.verifyAnswers', { n: row.commentCount }) }} · <PostListDate :iso="row.createdAt" mode="RELATIVE" />
                                </span>
                            </span>
                        </NuxtLink>
                    </FoldedRow>
                </li>
                <li v-if="UtilAd.feedAdAt(feedAd, i)" class="border-b border-surface"><AdFeedRow :ad="UtilAd.feedAdAt(feedAd, i)!" variant="compact" /></li>
            </template>
        </ul>
    </div>
</template>

<script setup lang="ts">
import type { QaStatus } from '~/composables/board/api/usePostApi.types';
import UtilAd from '~/utils/util-ad';
import UtilPost from '~/utils/util-post';
import type { BoardPostListProps } from '~/components/board/BoardPostList.types';

interface Props extends BoardPostListProps {}

withDefaults(defineProps<Props>(), { globalPinned: () => [], feedAd: null, feedAdsense: null, chipPosition: 'ABOVE', linkQuery: null, activeId: null, irobitTalk: null });

/**
 * 상태 칩 색 — 시안 ② `.chip.wait`(빨강 글자 + 45% 테두리) · `.chip.ok`(초록). 어두운 화면은 시안 값 그대로(red-400 · emerald-400),
 * 밝은 화면은 흰 바탕에서 읽히는 한 단계 진한 색(시안 밝은 값 `--ok #059669` = emerald-600)
 */
const CHIP: Readonly<Record<QaStatus, string>> = {
    UNSOLVED: 'border-red-500/45 text-red-500 dark:border-red-400/45 dark:text-red-400',
    SOLVED: 'border-emerald-600/45 text-emerald-600 dark:border-emerald-400/45 dark:text-emerald-400',
};

const { t } = useI18n();
/** 차단한 회원·단어의 글은 접힌 칸 — 서버의 `blocked` 에 이 기기에서 방금 바꾼 것을 겹친다 */
const overrides = useBlockOverrides();
</script>
