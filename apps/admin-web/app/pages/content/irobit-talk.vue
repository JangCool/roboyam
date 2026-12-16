<template>
    <!--
        IROBIT 한 줄 토크 — 홈 가젯 「IROBIT 한 줄 토크」에 걸 질문을 한곳에서 관리한다(계약 `docs/features/irobit-talk-contract.md` 「관리자」·「구현 계약」 › 관리자, 시안 `admin-irobit-talk.png`).
        질문은 각 게시판의 운영자 글(말머리 「IROBIT 한 줄 토크」)이고 답은 댓글이다. 올리면 로그인한 운영자에 연결된 운영자 회원 계정(아이로빗) 이름으로 바로 게시된다. 게시판 스탭이 직접 올린 질문도 ①·지난 질문에 함께 보인다.
        머리: 로봇(사이트 로고 심볼) + 제목·설명 + [질문 직접 쓰기](`irobit-talk.manage`) · [가젯 설정](홈 배치 편집기 `/settings/theme` — ⚙ 에서 주제마다 볼 게시판, `layout.read`) · [새로 고침].
        왼쪽: 전체 후보 / 주제별(커뮤니티 · AI·로봇 · 주식 — 아래 줄은 ①의 게시판 이름) / 지난 질문 · 숨긴 후보. 고른 보기는 주소 `?view=`(전체 후보는 뺀다). 개수는 들어올 때·처리 뒤 한꺼번에 받는다(`Promise.allSettled` — 하나가 막혀도 나머지).
        ① 지금 홈에 걸린 질문(`GET /current`) — 칸마다 주제 칩 · 게시판 · 상태(오늘 올림 · N일째, 올린 지 3일 이상이면 주황 테두리 + 「⚠ N일째 그대로」) · 질문 · 「며칠부터 · 답 N · 올린 사람」 · [글 보기](공개 사이트 새 탭 — `useUserWebOrigin`) · [새 질문 올리기](그 주제·게시판으로 직접 쓰기 창).
           질문에 붙인 「아바타 줄」(홈 가젯 질문 제목 오른쪽 — 사용자 2026-12-17) 작은 미리보기 + [아바타 줄] → `IrobitTalkAvatarDialog`(단계 더하기·빼기 · 고르기 · 미리보기 · 저장 `PUT /questions/{postId}/avatars` · 모두 지우기), 저장 뒤 ① 을 새로 받는다.
        ② 질문 후보함(`GET /candidates`) — 탭 전체 · AI 초안 · 회원 제안(개수는 응답 `counts`). 줄 = 출처 · 주제 칩 · 질문 · 근거(AI: 근거 글 제목·조회수·만든 시각 / 제안: 회원·시각) · 올릴 게시판 · [올리기](확인 후 그대로 게시) · [고쳐서 올리기](문장·게시판 고치는 창) · [숨기기].
           「숨긴 후보」 보기에서는 [다시 보이기]만. 주제 보기에서는 그 주제의 후보만.
        ③ AI 초안 만들기(`POST /ai-drafts`) — 주제 · 게시판 · 기간(기본 어제 하루, 최대 7일) · 근거 글 수(조회수 순 상위 N, 기본 5) · 만들 질문 수(기본 3). 만든 것은 후보함 「AI 초안」 탭에 보이고(새 줄 옅은 강조) 자동으로 올라가지 않는다.
           AI 규칙 안내 문단 · 「매일 아침 자동으로 초안 만들기」 스위치는 잠김(1차 — 나중에).
        「지난 질문」 보기(`GET /history`)는 ②·③ 대신 지난 IROBIT_TALK 글 목록.
        권한: 보기 `irobit-talk.read`(메뉴), 쓰기 `irobit-talk.manage` — 없으면 처리 단추·③ 이 없고 안내 한 줄. 게시판 고르개 목록은 `board.read` 가 있으면 켜진 게시판 전체, 없으면 ①·후보에 나온 게시판만.
        주황 `#d97706` 은 주제 칩과 경고에만 쓴다. 서버가 아직 없어 계약 모양 그대로 부른다(지금은 오류 화면이 보인다).
    -->
    <div class="flex min-w-0 flex-col gap-4">
        <div class="flex min-w-0 items-start gap-3">
            <img src="/brand/irobit-logo-ko-light.svg#symbol" alt="" width="36" height="32" class="mt-0.5 h-8 w-9 shrink-0 dark:hidden" />
            <img src="/brand/irobit-logo-ko-dark.svg#symbol" alt="" width="36" height="32" class="mt-0.5 hidden h-8 w-9 shrink-0 dark:block" />
            <PageTitle class="min-w-0 flex-1" :title="t('irobitTalk.title')" :subtitle="t('irobitTalk.subtitle')">
                <template #actions>
                    <Button v-if="canManage" type="button" :label="t('irobitTalk.write')" icon="pi pi-pencil" size="small" data-testid="irobit-talk-write" @click="openWrite(viewTopic, null)" />
                    <Button v-if="canLayout" type="button" :label="t('irobitTalk.gadgetSettings')" icon="pi pi-cog" size="small" severity="secondary" variant="outlined" @click="navigateTo('/settings/theme')" />
                    <Button type="button" icon="pi pi-refresh" :aria-label="t('irobitTalk.refresh')" :title="t('irobitTalk.refresh')" size="small" severity="secondary" variant="text" :loading="currentBusy || candidatesBusy || historyBusy" @click="reloadAll" />
                </template>
            </PageTitle>
        </div>

        <div class="flex min-w-0 flex-col gap-4 lg:flex-row lg:items-start">
            <!-- 왼쪽 목록 — 넓으면 왼쪽 좁은 칸(위에 붙음), 좁으면 본문 위 가로로 넘기는 줄 -->
            <nav :aria-label="t('irobitTalk.navLabel')" class="w-full shrink-0 rounded-xl border border-(--line) bg-(--p-content-background) p-3 lg:sticky lg:top-18 lg:w-56" data-testid="irobit-talk-nav">
                <ul class="m-0 flex list-none gap-1 overflow-x-auto p-0 [scrollbar-width:none] lg:flex-col lg:gap-0.5 lg:overflow-visible">
                    <template v-for="item in navItems" :key="item.key">
                        <li v-if="item.group" class="mt-2 mb-0.5 hidden px-2.5 text-[11px] font-medium text-muted-color first:mt-0 lg:block" role="presentation">{{ item.group }}</li>
                        <li class="shrink-0">
                            <button
                                type="button"
                                class="flex min-h-9 w-full cursor-pointer items-center gap-2 whitespace-nowrap rounded-lg border-0 bg-transparent px-2.5 py-1 text-left text-sm focus-visible:outline-2 focus-visible:outline-primary"
                                :class="item.key === view ? 'bg-primary-50! font-medium text-primary-700 dark:bg-primary-950! dark:text-primary-300' : 'hover:bg-(--p-content-hover-background)'"
                                :aria-current="item.key === view ? 'page' : undefined"
                                :data-testid="`irobit-talk-view-${item.key}`"
                                @click="changeView(item.key)"
                            >
                                <i :class="item.icon" class="shrink-0 text-sm" aria-hidden="true" />
                                <span class="flex min-w-0 flex-col">
                                    <span class="truncate">{{ item.label }}</span>
                                    <span v-if="item.sub" class="hidden truncate text-[11px] font-normal text-muted-color lg:block">{{ item.sub }}</span>
                                </span>
                                <span class="ml-auto pl-1 text-xs tabular-nums" :class="item.key === view ? '' : 'text-muted-color'">{{ navCount(item.key) }}</span>
                            </button>
                        </li>
                    </template>
                </ul>
            </nav>

            <div class="flex min-w-0 flex-1 flex-col gap-4">
                <p v-if="!canManage" class="m-0 flex items-center gap-1.5 text-xs text-muted-color">
                    <i class="pi pi-lock" aria-hidden="true" />{{ t('irobitTalk.readOnlyHint') }}
                </p>

                <!-- ① 지금 홈에 걸린 질문 -->
                <AppGadget :title="t('irobitTalk.currentTitle')">
                    <p class="mb-3 text-xs leading-relaxed text-muted-color">{{ t('irobitTalk.currentLead') }}</p>
                    <div v-if="currentBusy && !current" class="grid gap-3 sm:grid-cols-2 xl:grid-cols-3" role="status" :aria-label="t('common.loading')">
                        <Skeleton v-for="n in 3" :key="n" height="8.5rem" />
                    </div>
                    <ErrorState v-else-if="currentError && !current" :title="t('irobitTalk.currentFailed')" :description="currentError" retry :retrying="currentBusy" @retry="loadCurrent" />
                    <EmptyState v-else-if="current && current.length === 0" icon="pi pi-comment" :title="t('irobitTalk.currentEmpty')" :description="t('irobitTalk.currentEmptyHint')">
                        <Button v-if="canLayout" type="button" :label="t('irobitTalk.gadgetSettings')" icon="pi pi-cog" size="small" severity="secondary" variant="outlined" @click="navigateTo('/settings/theme')" />
                    </EmptyState>
                    <ul v-else-if="current" class="m-0 grid list-none gap-3 p-0 sm:grid-cols-2 xl:grid-cols-3">
                        <li
                            v-for="row in current"
                            :key="`${row.topic}-${row.board.id}`"
                            class="flex min-w-0 flex-col gap-2 rounded-lg border p-3.5"
                            :class="UtilIrobitTalk.stale(row) ? 'border-[#d97706] bg-[#d97706]/5' : 'border-(--line)'"
                            :data-testid="`irobit-talk-current-${row.topic}`"
                        >
                            <div class="flex min-w-0 items-center gap-1.5">
                                <IrobitTalkTopicChip :topic="row.topic" />
                                <span class="min-w-0 truncate text-xs text-muted-color">{{ row.board.name }}</span>
                                <span
                                    v-if="row.post"
                                    class="ml-auto inline-flex shrink-0 items-center gap-1 text-[11px] font-semibold"
                                    :class="UtilIrobitTalk.stale(row) ? 'text-[#d97706]' : 'text-green-600 dark:text-green-400'"
                                >
                                    <i v-if="UtilIrobitTalk.stale(row)" class="pi pi-exclamation-triangle text-[10px]" aria-hidden="true" />
                                    <span v-else class="inline-block size-1.5 rounded-full bg-current" aria-hidden="true" />
                                    {{ UtilIrobitTalkMessages.status(t, row) }}
                                </span>
                            </div>
                            <template v-if="row.post">
                                <p class="m-0 text-sm font-semibold break-words [overflow-wrap:anywhere]">{{ row.post.title }}</p>
                                <p class="m-0 text-xs tabular-nums text-muted-color">
                                    {{ t('irobitTalk.currentMeta', { date: time.date(row.post.createdAt), n: row.commentCount, author: row.post.authorNickname ?? '—' }) }}
                                </p>
                                <!-- 지금 붙은 아바타 줄(홈 가젯 질문 제목 오른쪽) 작은 미리보기 -->
                                <div v-if="row.post.avatarGroups.length" class="flex min-w-0 items-center gap-2" :data-testid="`irobit-talk-current-avatars-${row.topic}`">
                                    <span class="shrink-0 text-[11px] text-muted-color">{{ t('irobitTalk.avatarTitle') }}</span>
                                    <IrobitTalkAvatarLine :groups="row.post.avatarGroups" :size="20" :label="avatarLabel(row.post.avatarGroups)" />
                                </div>
                            </template>
                            <p v-else class="m-0 text-xs leading-relaxed text-muted-color">{{ t('irobitTalk.currentNone') }}</p>
                            <div class="mt-auto flex flex-wrap gap-1.5 pt-1">
                                <Button
                                    v-if="row.post && postUrl(row.post.id)"
                                    as="a"
                                    :href="postUrl(row.post.id)"
                                    target="_blank"
                                    rel="noopener noreferrer"
                                    :label="t('irobitTalk.viewPost')"
                                    icon="pi pi-external-link"
                                    size="small"
                                    severity="secondary"
                                    variant="outlined"
                                />
                                <Button
                                    v-if="canManage"
                                    type="button"
                                    :label="t('irobitTalk.newQuestion')"
                                    icon="pi pi-plus"
                                    size="small"
                                    :variant="UtilIrobitTalk.stale(row) || !row.post ? undefined : 'outlined'"
                                    @click="openWrite(row.topic, row.board.id)"
                                />
                                <Button
                                    v-if="canManage && row.post"
                                    type="button"
                                    :label="t('irobitTalk.avatarTitle')"
                                    icon="pi pi-users"
                                    size="small"
                                    severity="secondary"
                                    variant="outlined"
                                    :data-testid="`irobit-talk-avatars-${row.topic}`"
                                    @click="openAvatars(row)"
                                />
                            </div>
                        </li>
                    </ul>
                </AppGadget>

                <!-- 지난 질문 — 「지난 질문」 보기에서만(②·③ 대신) -->
                <AppGadget v-if="view === 'HISTORY'" :title="t('irobitTalk.historyTitle')">
                    <template #title-extra>
                        <span v-if="history" class="text-xs tabular-nums text-muted-color">{{ t('irobitTalk.countN', { n: history.total }) }}</span>
                    </template>
                    <div v-if="historyBusy && !history" class="flex flex-col gap-2" role="status" :aria-label="t('common.loading')">
                        <Skeleton v-for="n in 4" :key="n" height="3rem" />
                    </div>
                    <ErrorState v-else-if="historyError && !history" :title="t('irobitTalk.historyFailed')" :description="historyError" retry :retrying="historyBusy" @retry="loadHistory" />
                    <EmptyState v-else-if="history && history.items.length === 0" icon="pi pi-history" :title="t('irobitTalk.historyEmpty')" />
                    <template v-else-if="history">
                        <ul class="m-0 flex list-none flex-col divide-y divide-(--line) p-0" :aria-busy="historyBusy">
                            <li v-for="item in history.items" :key="item.post.id" class="flex min-w-0 flex-wrap items-center gap-x-3 gap-y-1 py-2.5">
                                <IrobitTalkTopicChip :topic="item.topic" soft />
                                <a
                                    v-if="postUrl(item.post.id)"
                                    :href="postUrl(item.post.id)"
                                    target="_blank"
                                    rel="noopener noreferrer"
                                    class="min-w-0 flex-1 text-sm font-medium break-words text-color [overflow-wrap:anywhere] hover:text-primary hover:underline focus-visible:outline-2 focus-visible:outline-primary"
                                >
                                    {{ item.post.title }}
                                </a>
                                <span v-else class="min-w-0 flex-1 text-sm font-medium break-words [overflow-wrap:anywhere]">{{ item.post.title }}</span>
                                <span class="shrink-0 text-xs tabular-nums text-muted-color">{{ t('irobitTalk.historyMeta', { board: item.board.name, date: time.date(item.post.createdAt), n: item.commentCount }) }}</span>
                            </li>
                        </ul>
                        <Paginator
                            v-if="history.total > UtilIrobitTalk.PAGE_SIZE"
                            :first="historyPage * UtilIrobitTalk.PAGE_SIZE"
                            :rows="UtilIrobitTalk.PAGE_SIZE"
                            :total-records="history.total"
                            template="PrevPageLink PageLinks NextPageLink"
                            class="mt-2"
                            @page="(e: { page: number }) => changeHistoryPage(e.page)"
                        />
                    </template>
                </AppGadget>

                <!-- ② 질문 후보함 -->
                <AppGadget v-else :title="view === 'HIDDEN' ? t('irobitTalk.hiddenTitle') : t('irobitTalk.candidatesTitle')">
                    <p class="mb-3 text-xs leading-relaxed text-muted-color">{{ view === 'HIDDEN' ? t('irobitTalk.hiddenLead') : t('irobitTalk.candidatesLead') }}</p>

                    <!-- 탭 — 전체 · AI 초안 · 회원 제안 -->
                    <div class="mb-2 flex flex-wrap gap-1.5" role="group" :aria-label="t('irobitTalk.sourceLabel')">
                        <button
                            v-for="tab in sourceTabs"
                            :key="tab.value"
                            type="button"
                            class="inline-flex min-h-8 cursor-pointer items-center gap-1.5 rounded-full border px-3 text-xs font-medium focus-visible:outline-2 focus-visible:outline-primary"
                            :class="source === tab.value ? 'border-surface-800 bg-surface-800 text-white dark:border-surface-100 dark:bg-surface-100 dark:text-surface-900' : 'border-(--line) bg-transparent hover:bg-(--p-content-hover-background)'"
                            :aria-pressed="source === tab.value"
                            :data-testid="`irobit-talk-source-${tab.value}`"
                            @click="changeSource(tab.value)"
                        >
                            <i v-if="tab.icon" :class="tab.icon" class="text-xs" aria-hidden="true" />
                            <span>{{ tab.label }}</span>
                            <span v-if="candidates" class="tabular-nums" :class="source === tab.value ? '' : 'text-muted-color'">{{ tab.count }}</span>
                        </button>
                    </div>

                    <div v-if="candidatesBusy && !candidates" class="flex flex-col gap-2" role="status" :aria-label="t('common.loading')">
                        <Skeleton v-for="n in 4" :key="n" height="3.5rem" />
                    </div>
                    <ErrorState v-else-if="candidatesError && !candidates" :title="t('irobitTalk.candidatesFailed')" :description="candidatesError" retry :retrying="candidatesBusy" @retry="loadCandidates" />
                    <EmptyState
                        v-else-if="candidates && candidates.items.length === 0"
                        :icon="view === 'HIDDEN' ? 'pi pi-eye-slash' : 'pi pi-inbox'"
                        :title="view === 'HIDDEN' ? t('irobitTalk.hiddenEmpty') : t('irobitTalk.candidatesEmpty')"
                        :description="view === 'HIDDEN' ? '' : t('irobitTalk.candidatesEmptyHint')"
                    />
                    <template v-else-if="candidates">
                        <ul class="m-0 flex list-none flex-col divide-y divide-(--line) p-0" :aria-busy="candidatesBusy">
                            <li
                                v-for="item in candidates.items"
                                :key="item.id"
                                class="flex min-w-0 flex-col gap-2 py-3 lg:flex-row lg:items-center lg:gap-3"
                                :class="freshIds.has(item.id) ? '-mx-2 rounded-lg bg-(--p-highlight-background) px-2' : ''"
                                :data-testid="`irobit-talk-candidate-${item.id}`"
                            >
                                <!-- 출처 -->
                                <span class="inline-flex w-24 shrink-0 items-center gap-1 text-xs font-medium" :class="item.source === 'AI' ? 'text-primary' : 'text-muted-color'">
                                    <i :class="item.source === 'AI' ? 'pi pi-microchip-ai' : 'pi pi-lightbulb'" class="text-xs" aria-hidden="true" />
                                    {{ item.source === 'AI' ? t('irobitTalk.sourceAi') : t('irobitTalk.sourceMember') }}
                                </span>
                                <!-- 질문 · 근거 -->
                                <div class="flex min-w-0 flex-1 flex-col gap-1">
                                    <div class="flex min-w-0 items-center gap-2">
                                        <IrobitTalkTopicChip :topic="item.topic" soft />
                                        <span class="min-w-0 text-sm font-semibold break-words [overflow-wrap:anywhere]">{{ item.body }}</span>
                                    </div>
                                    <p class="m-0 text-xs break-words text-muted-color [overflow-wrap:anywhere]">{{ UtilIrobitTalkMessages.basis(t, time, item) }}</p>
                                </div>
                                <!-- 동작 -->
                                <div v-if="canManage" class="flex shrink-0 flex-wrap items-center gap-1.5">
                                    <template v-if="view !== 'HIDDEN'">
                                        <Select
                                            :model-value="rowBoards[item.id] ?? null"
                                            :options="boardsFor(item)"
                                            option-label="label"
                                            option-value="value"
                                            filter
                                            :placeholder="t('irobitTalk.boardPlaceholder')"
                                            :empty-message="t('irobitTalk.boardEmpty')"
                                            :aria-label="t('irobitTalk.boardFor', { body: item.body })"
                                            size="small"
                                            class="w-40"
                                            :disabled="actingId === item.id"
                                            @update:model-value="(v: string | null) => (rowBoards[item.id] = v)"
                                        />
                                        <Button type="button" :label="t('irobitTalk.publish')" icon="pi pi-send" size="small" :loading="actingId === item.id && acting === 'publish'" :disabled="actingId !== null" @click="publishRow(item)" />
                                        <Button type="button" :label="t('irobitTalk.editPublish')" icon="pi pi-pencil" size="small" severity="secondary" variant="outlined" :disabled="actingId !== null" @click="openEditPublish(item)" />
                                        <Button type="button" :label="t('irobitTalk.hide')" icon="pi pi-eye-slash" size="small" severity="secondary" variant="text" :loading="actingId === item.id && acting === 'hide'" :disabled="actingId !== null" @click="hideRow(item)" />
                                    </template>
                                    <Button v-else type="button" :label="t('irobitTalk.unhide')" icon="pi pi-eye" size="small" severity="secondary" variant="outlined" :loading="actingId === item.id" :disabled="actingId !== null" @click="unhideRow(item)" />
                                </div>
                                <span v-else-if="item.board" class="shrink-0 text-xs text-muted-color">{{ item.board.name }}</span>
                            </li>
                        </ul>
                        <Paginator
                            v-if="candidates.total > UtilIrobitTalk.PAGE_SIZE"
                            :first="candidatePage * UtilIrobitTalk.PAGE_SIZE"
                            :rows="UtilIrobitTalk.PAGE_SIZE"
                            :total-records="candidates.total"
                            template="PrevPageLink PageLinks NextPageLink"
                            class="mt-2"
                            @page="(e: { page: number }) => changeCandidatePage(e.page)"
                        />
                    </template>
                </AppGadget>

                <!-- ③ AI 초안 만들기 — 쓰기 권한이 있을 때, 지난 질문·숨긴 후보 보기에서는 감춘다 -->
                <AppGadget v-if="canManage && view !== 'HISTORY' && view !== 'HIDDEN'" :title="t('irobitTalk.aiTitle')">
                    <p class="mb-3 text-xs leading-relaxed text-muted-color">{{ t('irobitTalk.aiLead') }}</p>
                    <form class="flex flex-wrap items-end gap-3" novalidate @submit.prevent="runAi">
                        <div class="flex flex-col gap-1">
                            <label :for="ids.aiTopic" class="text-xs text-muted-color">{{ t('irobitTalk.topicLabel') }}</label>
                            <Select v-model="ai.topic" :input-id="ids.aiTopic" :options="topicOptions" option-label="label" option-value="value" class="w-32" :disabled="aiBusy" @update:model-value="onAiTopic" />
                        </div>
                        <div class="flex flex-col gap-1">
                            <label :for="ids.aiBoard" class="text-xs text-muted-color">{{ t('irobitTalk.boardLabel') }}</label>
                            <Select
                                v-model="ai.boardId"
                                :input-id="ids.aiBoard"
                                :options="aiBoardOptions"
                                option-label="label"
                                option-value="value"
                                filter
                                :placeholder="t('irobitTalk.boardPlaceholder')"
                                :empty-message="t('irobitTalk.boardEmpty')"
                                :invalid="Boolean(aiBoardShown)"
                                class="w-44"
                                :disabled="aiBusy"
                            />
                        </div>
                        <div class="flex flex-col gap-1">
                            <label :for="ids.aiDays" class="text-xs text-muted-color">{{ t('irobitTalk.aiDays') }}</label>
                            <Select v-model="ai.days" :input-id="ids.aiDays" :options="dayOptions" option-label="label" option-value="value" class="w-32" :disabled="aiBusy" />
                        </div>
                        <div class="flex flex-col gap-1">
                            <label :for="ids.aiSources" class="text-xs text-muted-color">{{ t('irobitTalk.aiSources') }}</label>
                            <Select v-model="ai.sourceCount" :input-id="ids.aiSources" :options="sourceOptions" option-label="label" option-value="value" class="w-32" :disabled="aiBusy" />
                        </div>
                        <div class="flex flex-col gap-1">
                            <label :for="ids.aiCount" class="text-xs text-muted-color">{{ t('irobitTalk.aiCount') }}</label>
                            <Select v-model="ai.count" :input-id="ids.aiCount" :options="countOptions" option-label="label" option-value="value" class="w-24" :disabled="aiBusy" />
                        </div>
                        <Button type="submit" :label="aiBusy ? t('irobitTalk.aiRunning') : t('irobitTalk.aiRun')" icon="pi pi-sparkles" size="small" :loading="aiBusy" data-testid="irobit-talk-ai-run" />
                    </form>
                    <p v-if="aiBoardShown" role="alert" class="m-0 mt-2 text-xs text-red-600 dark:text-red-400">{{ aiBoardShown }}</p>
                    <Message v-if="aiError" severity="error" variant="simple" size="small" class="mt-2" role="alert">{{ aiError }}</Message>
                    <p v-if="aiBusy" class="m-0 mt-2 flex items-center gap-1.5 text-xs text-muted-color" role="status">
                        <i class="pi pi-spin pi-spinner text-xs" aria-hidden="true" />{{ t('irobitTalk.aiRunningHint') }}
                    </p>

                    <!-- AI 규칙 안내 · 자동 초안 스위치(잠김 — 나중에) -->
                    <div class="mt-4 flex flex-col gap-3 rounded-lg bg-surface-50 p-3.5 sm:flex-row sm:items-end sm:justify-between dark:bg-surface-900">
                        <div class="flex min-w-0 flex-col gap-1">
                            <p class="m-0 text-xs font-semibold">{{ t('irobitTalk.aiRulesTitle') }}</p>
                            <ul class="m-0 flex list-none flex-wrap gap-x-3 gap-y-0.5 p-0 text-xs text-muted-color">
                                <li v-for="key in AI_RULE_KEYS" :key="key">· {{ t(`irobitTalk.aiRule.${key}`) }}</li>
                            </ul>
                            <p class="m-0 text-[11px] text-muted-color">{{ t('irobitTalk.aiRulesExclude') }}</p>
                        </div>
                        <div class="flex shrink-0 flex-col items-start gap-1 sm:items-end">
                            <span v-if="lastMade" class="text-xs tabular-nums text-muted-color">{{ t('irobitTalk.aiLastMade', { at: time.listLabel(lastMade.at), n: lastMade.n }) }}</span>
                            <div class="flex items-center gap-2">
                                <label :for="ids.aiAuto" class="text-xs text-muted-color">{{ t('irobitTalk.aiAuto') }}</label>
                                <ToggleSwitch :model-value="false" :input-id="ids.aiAuto" disabled />
                                <span class="text-xs text-muted-color">{{ t('irobitTalk.aiAutoLater') }}</span>
                            </div>
                        </div>
                    </div>
                </AppGadget>
            </div>
        </div>

        <IrobitTalkPublishDialog
            v-model:visible="dialogOpen"
            :candidate="dialogCandidate"
            :topic="dialogTopic"
            :board-id="dialogBoardId"
            :boards="boardOptions"
            :saving="dialogSaving"
            :server-errors="dialogFieldErrors"
            :form-error="dialogFormError"
            @submit="onDialogSubmit"
        />

        <IrobitTalkAvatarDialog
            v-model:visible="avatarOpen"
            :question="avatarRow?.post?.title ?? ''"
            :groups="avatarRow?.post?.avatarGroups ?? []"
            :choices="avatarChoices"
            :choices-loading="avatarChoicesLoading"
            :choices-unavailable="avatarChoicesUnavailable"
            :saving="avatarSaving"
            :form-error="avatarFormError"
            @load-choices="loadAvatarChoices"
            @submit="onAvatarSubmit"
        />
    </div>
</template>

<script setup lang="ts">
import type { AiAvatarChoice } from '~/components/aimember/AiAvatarPicker.types';
import type { BoardListItem } from '~/composables/board/api/useBoardApi.types';
import type {
    IrobitTalkCandidate,
    IrobitTalkCandidatePage,
    IrobitTalkCurrent,
    IrobitTalkHistoryPage,
    IrobitTalkSourceFilter,
    IrobitTalkTopic,
} from '~/composables/content/api/useIrobitTalkApi.types';
import { IROBIT_TALK_TOPICS } from '~/composables/content/api/useIrobitTalkApi.types';
import type { IrobitTalkPublishInput } from '~/components/irobit-talk/IrobitTalkPublishDialog.types';
import UtilIrobitTalk, { type IrobitTalkBoardOption, type IrobitTalkView } from '~/utils/util-irobit-talk';
import UtilIrobitTalkMessages from '~/utils/util-irobit-talk-messages';

const { t } = useI18n();
const route = useRoute();
const router = useRouter();
useSeoMeta({ title: () => t('irobitTalk.title') });

const api = useIrobitTalkApi();
const boardApi = useBoardApi();
const toast = useAppToast();
const errorOf = useApiErrorOf();
const time = useDisplayTime();
const { confirm } = useConfirmDialog();
const { can } = useAdminPermission();
const { localizedName } = useLocalizedName();
const { origin: userWebOrigin } = useUserWebOrigin();
const ids = { aiTopic: useId(), aiBoard: useId(), aiDays: useId(), aiSources: useId(), aiCount: useId(), aiAuto: useId() };

/** 쓰기 권한(정의: util-permission-catalog.ts) — 숨기는 것은 편의이고 막는 것은 서버다 */
const canManage = computed(() => can('irobit-talk.manage'));
const canReadBoards = computed(() => can('board.read'));
/** 「가젯 설정」 — 홈 배치 편집기(테마 › 레이아웃)를 볼 수 있을 때만 */
const canLayout = computed(() => can('layout.read'));

/** AI 규칙 안내(계약 「관리자」 ③) — 문구 키 `irobitTalk.aiRule.<키>` */
const AI_RULE_KEYS = ['experience', 'noPolitics', 'oneLine', 'noRepeat', 'noSource'] as const;
const TOPIC_ICONS: Record<IrobitTalkTopic, string> = { COMMUNITY: 'pi pi-users', AI_ROBOT: 'pi pi-microchip-ai', STOCK: 'pi pi-chart-line' };

/* ── 보기(왼쪽 목록) ── */

const view = computed(() => UtilIrobitTalk.viewOf(route.query));
const viewTopic = computed(() => UtilIrobitTalk.topicOf(view.value));

function changeView(next: IrobitTalkView): void {
    if (next === view.value) return;
    void router.replace({ query: { ...route.query, view: UtilIrobitTalk.viewQuery(next) } });
}

interface NavItem {
    key: IrobitTalkView;
    icon: string;
    label: string;
    /** 넓을 때 이름 아래 작은 줄(주제의 게시판 이름) */
    sub: string;
    /** 이 항목 앞에 넓을 때만 보일 묶음 소제목 */
    group: string;
}

const navItems = computed<NavItem[]>(() => [
    { key: 'ALL', icon: 'pi pi-inbox', label: t('irobitTalk.navAll'), sub: '', group: t('irobitTalk.navGroupTopic') },
    ...IROBIT_TALK_TOPICS.map((topic, i) => ({
        key: topic,
        icon: TOPIC_ICONS[topic],
        label: t(`irobitTalk.topic.${topic}`),
        sub: topicBoardNames(topic),
        group: i === 0 ? t('irobitTalk.navGroupByTopic') : '',
    })),
    { key: 'HISTORY', icon: 'pi pi-history', label: t('irobitTalk.navHistory'), sub: '', group: t('irobitTalk.navGroupView') },
    { key: 'HIDDEN', icon: 'pi pi-eye-slash', label: t('irobitTalk.navHidden'), sub: '', group: '' },
]);

/** 주제에 묶인 게시판 이름(①의 칸 기준) */
function topicBoardNames(topic: IrobitTalkTopic): string {
    const names = (current.value ?? []).filter((row) => row.topic === topic).map((row) => row.board.name);
    return [...new Set(names)].join(' · ');
}

/** 보기별 개수 — 들어올 때·처리 뒤 한꺼번에 받은 값, 지금 보기는 방금 받은 목록의 수 */
const navTotals = ref<Partial<Record<IrobitTalkView, number>>>({});
function navCount(key: IrobitTalkView): string {
    if (key === view.value) {
        if (key === 'HISTORY' && history.value) return String(history.value.total);
        if (key !== 'HISTORY' && candidates.value && source.value === 'ALL') return String(candidates.value.counts.all);
    }
    const n = navTotals.value[key];
    return n === undefined ? '' : String(n);
}

async function loadNavTotals(): Promise<void> {
    const pending = (topic: IrobitTalkTopic | null) => api.candidates({ source: 'ALL', topic, status: 'PENDING', page: 0 }).then((r) => r.counts.all);
    const keys: IrobitTalkView[] = ['ALL', ...IROBIT_TALK_TOPICS, 'HIDDEN', 'HISTORY'];
    const results = await Promise.allSettled([
        pending(null),
        ...IROBIT_TALK_TOPICS.map((topic) => pending(topic)),
        api.candidates({ source: 'ALL', topic: null, status: 'HIDDEN', page: 0 }).then((r) => r.counts.all),
        api.history(0).then((r) => r.total),
    ]);
    const next: Partial<Record<IrobitTalkView, number>> = {};
    results.forEach((r, i) => {
        if (r.status === 'fulfilled') next[keys[i]!] = r.value;
    });
    navTotals.value = next;
}

/* ── ① 지금 홈에 걸린 질문 ── */

const current = ref<IrobitTalkCurrent[] | null>(null);
const currentBusy = ref(false);
const currentError = ref('');

async function loadCurrent(): Promise<void> {
    currentBusy.value = true;
    currentError.value = '';
    try {
        // 주제에 게시판이 없으면 서버가 board null 을 준다 — 칸을 그리지 않는다. 아바타 줄이 빠진 응답은 빈 줄로
        current.value = (await api.current())
            .filter((row) => row.board != null)
            .map((row) => (row.post ? { ...row, post: { ...row.post, avatarGroups: Array.isArray(row.post.avatarGroups) ? row.post.avatarGroups : [] } } : row));
    } catch (e) {
        currentError.value = errorOf(e).message;
        if (current.value) toast.error(currentError.value, 8000);
    } finally {
        currentBusy.value = false;
    }
}

/** 공개 사이트의 글 주소(공개 주소를 모르면 빈 글자 — 단추를 감춘다) */
function postUrl(postId: string): string {
    return userWebOrigin.value ? `${userWebOrigin.value}/posts/${encodeURIComponent(postId)}` : '';
}

/* ── ② 질문 후보함 ── */

const source = ref<IrobitTalkSourceFilter>('ALL');
const candidatePage = ref(0);
const candidates = ref<IrobitTalkCandidatePage | null>(null);
const candidatesBusy = ref(false);
const candidatesError = ref('');
/** 줄마다 고른 올릴 게시판 */
const rowBoards = ref<Record<string, string | null>>({});
/** 방금 AI 가 만든 후보(옅은 강조) */
const freshIds = ref<Set<string>>(new Set());
const actingId = ref<string | null>(null);
const acting = ref<'publish' | 'hide' | null>(null);

const sourceTabs = computed(() => {
    const counts = candidates.value?.counts;
    return [
        { value: 'ALL' as const, icon: '', label: t('irobitTalk.sourceAll'), count: counts?.all ?? 0 },
        { value: 'AI' as const, icon: 'pi pi-microchip-ai', label: t('irobitTalk.sourceAi'), count: counts?.ai ?? 0 },
        { value: 'MEMBER' as const, icon: 'pi pi-lightbulb', label: t('irobitTalk.sourceMember'), count: counts?.member ?? 0 },
    ];
});

let candidateRequest = 0;
async function loadCandidates(): Promise<void> {
    const mine = ++candidateRequest;
    candidatesBusy.value = true;
    candidatesError.value = '';
    try {
        const found = await api.candidates({ source: source.value, topic: viewTopic.value, status: view.value === 'HIDDEN' ? 'HIDDEN' : 'PENDING', page: candidatePage.value });
        if (mine !== candidateRequest) return;
        candidates.value = found;
        // 올릴 게시판 — 이미 고른 값은 두고, 새 줄은 후보의 게시판 · 그 주제의 첫 게시판
        const next: Record<string, string | null> = {};
        for (const item of found.items) next[item.id] = rowBoards.value[item.id] ?? item.board?.id ?? UtilIrobitTalk.firstBoard(boardOptions.value, item.topic);
        rowBoards.value = next;
    } catch (e) {
        if (mine !== candidateRequest) return;
        candidatesError.value = errorOf(e).message;
        if (candidates.value) toast.error(candidatesError.value, 8000);
    } finally {
        if (mine === candidateRequest) candidatesBusy.value = false;
    }
}

function changeSource(next: IrobitTalkSourceFilter): void {
    if (next === source.value) return;
    source.value = next;
    candidatePage.value = 0;
    void loadCandidates();
}

function changeCandidatePage(page: number): void {
    candidatePage.value = page;
    void loadCandidates();
}

/** 줄의 게시판 선택지 — 그 후보 주제의 게시판을 앞에, 후보의 게시판이 목록에 없으면 그 이름으로 */
function boardsFor(item: IrobitTalkCandidate): IrobitTalkBoardOption[] {
    const list = UtilIrobitTalk.boardsFor(boardOptions.value, item.topic);
    if (item.board && !list.some((o) => o.value === item.board!.id)) list.unshift({ value: item.board.id, label: item.board.name, topics: [] });
    return list;
}

function boardName(boardId: string): string {
    return boardOptions.value.find((o) => o.value === boardId)?.label ?? '';
}

/** 처리 뒤 — 걸린 질문·후보·개수를 새로 받는다 */
function afterChange(): void {
    void loadCurrent();
    void loadCandidates();
    void loadNavTotals();
}

async function publishRow(item: IrobitTalkCandidate): Promise<void> {
    const boardId = rowBoards.value[item.id] ?? null;
    if (!boardId) {
        toast.error(t('irobitTalk.boardRequired'), 8000);
        return;
    }
    const ok = await confirm({
        title: t('irobitTalk.publishConfirmTitle'),
        message: t('irobitTalk.publishConfirmMessage', { board: boardName(boardId) || item.board?.name || '—', body: item.body }),
        confirmLabel: t('irobitTalk.publish'),
        cancelLabel: t('common.cancel'),
    });
    if (!ok) return;
    actingId.value = item.id;
    acting.value = 'publish';
    try {
        await api.publishCandidate(item.id, { body: item.body, boardId });
        toast.success(t('irobitTalk.published'));
        afterChange();
    } catch (e) {
        toast.error(errorOf(e).message, 8000);
    } finally {
        actingId.value = null;
        acting.value = null;
    }
}

async function hideRow(item: IrobitTalkCandidate): Promise<void> {
    actingId.value = item.id;
    acting.value = 'hide';
    try {
        await api.hide(item.id);
        toast.success(t('irobitTalk.hidden'));
        void loadCandidates();
        void loadNavTotals();
    } catch (e) {
        toast.error(errorOf(e).message, 8000);
    } finally {
        actingId.value = null;
        acting.value = null;
    }
}

async function unhideRow(item: IrobitTalkCandidate): Promise<void> {
    actingId.value = item.id;
    try {
        await api.unhide(item.id);
        toast.success(t('irobitTalk.unhidden'));
        void loadCandidates();
        void loadNavTotals();
    } catch (e) {
        toast.error(errorOf(e).message, 8000);
    } finally {
        actingId.value = null;
    }
}

/* ── 지난 질문 ── */

const history = ref<IrobitTalkHistoryPage | null>(null);
const historyPage = ref(0);
const historyBusy = ref(false);
const historyError = ref('');

let historyRequest = 0;
async function loadHistory(): Promise<void> {
    const mine = ++historyRequest;
    historyBusy.value = true;
    historyError.value = '';
    try {
        const found = await api.history(historyPage.value);
        if (mine === historyRequest) history.value = found;
    } catch (e) {
        if (mine !== historyRequest) return;
        historyError.value = errorOf(e).message;
        if (history.value) toast.error(historyError.value, 8000);
    } finally {
        if (mine === historyRequest) historyBusy.value = false;
    }
}

function changeHistoryPage(page: number): void {
    historyPage.value = page;
    void loadHistory();
}

/* ── 게시판 선택지 ── */

const boards = ref<BoardListItem[]>([]);

async function loadBoards(): Promise<void> {
    try {
        boards.value = (await boardApi.list()).boards;
    } catch {
        // 게시판 목록을 못 받으면 ①·후보에 나온 게시판만 고른다
        boards.value = [];
    }
}

/** 고를 게시판 — 켜진 게시판 전체(`board.read`) + ①·후보에 나온 게시판. 주제는 ①의 칸(가젯 config)에서 */
const boardOptions = computed<IrobitTalkBoardOption[]>(() => {
    const topicsOf = new Map<string, IrobitTalkTopic[]>();
    for (const row of current.value ?? []) topicsOf.set(row.board.id, [...(topicsOf.get(row.board.id) ?? []), row.topic]);
    const out: IrobitTalkBoardOption[] = boards.value.filter((b) => b.active).map((b) => ({ value: b.id, label: localizedName(b.name, b.nameEn), topics: topicsOf.get(b.id) ?? [] }));
    const extra = [...(current.value ?? []).map((row) => row.board), ...(candidates.value?.items ?? []).flatMap((item) => (item.board ? [item.board] : []))];
    for (const b of extra) {
        if (!out.some((o) => o.value === b.id)) out.push({ value: b.id, label: b.name, topics: topicsOf.get(b.id) ?? [] });
    }
    return out;
});

const topicOptions = computed(() => IROBIT_TALK_TOPICS.map((value) => ({ value, label: t(`irobitTalk.topic.${value}`) })));

/* ── 올리기 창(질문 직접 쓰기 · 새 질문 올리기 · 고쳐서 올리기) ── */

const dialogOpen = ref(false);
const dialogCandidate = ref<IrobitTalkCandidate | null>(null);
const dialogTopic = ref<IrobitTalkTopic | null>(null);
const dialogBoardId = ref<string | null>(null);
const dialogSaving = ref(false);
const dialogFieldErrors = ref<Record<string, string> | null>(null);
const dialogFormError = ref('');

function resetDialogErrors(): void {
    dialogFieldErrors.value = null;
    dialogFormError.value = '';
}

function openWrite(topic: IrobitTalkTopic | null, boardId: string | null): void {
    resetDialogErrors();
    dialogCandidate.value = null;
    dialogTopic.value = topic;
    dialogBoardId.value = boardId;
    dialogOpen.value = true;
}

function openEditPublish(item: IrobitTalkCandidate): void {
    resetDialogErrors();
    dialogCandidate.value = item;
    dialogTopic.value = item.topic;
    dialogBoardId.value = rowBoards.value[item.id] ?? item.board?.id ?? null;
    dialogOpen.value = true;
}

async function onDialogSubmit(input: IrobitTalkPublishInput): Promise<void> {
    if (dialogSaving.value) return;
    resetDialogErrors();
    dialogSaving.value = true;
    try {
        const candidate = dialogCandidate.value;
        if (candidate) await api.publishCandidate(candidate.id, { body: input.body, boardId: input.boardId });
        else await api.publish({ topic: input.topic ?? 'COMMUNITY', boardId: input.boardId, body: input.body });
        dialogOpen.value = false;
        toast.success(t('irobitTalk.published'));
        afterChange();
        if (view.value === 'HISTORY') void loadHistory();
    } catch (e) {
        const error = errorOf(e);
        const fields = error.fields ?? {};
        const inline = Object.fromEntries(Object.entries(fields).filter(([k]) => k === 'body' || k === 'boardId' || k === 'topic'));
        dialogFieldErrors.value = Object.keys(inline).length ? inline : null;
        if (!Object.keys(inline).length || Object.keys(fields).length > Object.keys(inline).length) dialogFormError.value = error.message;
    } finally {
        dialogSaving.value = false;
    }
}

/* ── 아바타 줄(지금 걸린 질문의 제목 오른쪽 아바타 — 사용자 2026-12-17) ── */

const avatarOpen = ref(false);
const avatarRow = ref<IrobitTalkCurrent | null>(null);
const avatarSaving = ref(false);
const avatarFormError = ref('');

/** 칸 미리보기의 읽기 도구 이름 — 「아바타 줄 3단계 · 6개」 */
function avatarLabel(groups: readonly (readonly string[])[]): string {
    return t('irobitTalk.avatarSummary', { steps: groups.length, n: groups.reduce((n, g) => n + g.length, 0) });
}

function openAvatars(row: IrobitTalkCurrent): void {
    if (!row.post) return;
    avatarRow.value = row;
    avatarFormError.value = '';
    avatarOpen.value = true;
}

/**
 * 고를 거리 — `GET /avatar-options`(카탈로그 정지 아바타 전부 — 올린 그림·움직이는 아바타 없음, 권한 irobit-talk.manage)를 처음 고르기를 열 때 한 번 받는다.
 * 권한이 없으면(403) 고르기만 막는다(빼기·지우기는 된다)
 */
const avatarChoices = ref<AiAvatarChoice[] | null>(null);
const avatarChoicesLoading = ref(false);
const avatarChoicesUnavailable = ref(false);

async function loadAvatarChoices(): Promise<void> {
    if (avatarChoices.value || avatarChoicesLoading.value || avatarChoicesUnavailable.value) return;
    avatarChoicesLoading.value = true;
    try {
        const options = await api.avatarOptions();
        avatarChoices.value = options.map((a) => ({ avatarId: a.id, name: a.name, category: a.category }));
    } catch (e) {
        const error = errorOf(e);
        if (error.status === 403) avatarChoicesUnavailable.value = true;
        else toast.error(error.message, 8000);
    } finally {
        avatarChoicesLoading.value = false;
    }
}

async function onAvatarSubmit(groups: string[][]): Promise<void> {
    const postId = avatarRow.value?.post?.id;
    if (!postId || avatarSaving.value) return;
    avatarSaving.value = true;
    avatarFormError.value = '';
    try {
        await api.saveAvatars(postId, { groups });
        avatarOpen.value = false;
        toast.success(groups.length ? t('irobitTalk.avatarSaved') : t('irobitTalk.avatarCleared'));
        void loadCurrent();
    } catch (e) {
        avatarFormError.value = errorOf(e).message;
    } finally {
        avatarSaving.value = false;
    }
}

/* ── ③ AI 초안 만들기 ── */

const ai = reactive<{ topic: IrobitTalkTopic; boardId: string | null; days: number; sourceCount: number; count: number }>({
    topic: 'COMMUNITY',
    boardId: null,
    days: UtilIrobitTalk.AI_DAYS.initial,
    sourceCount: UtilIrobitTalk.AI_SOURCES.initial,
    count: UtilIrobitTalk.AI_COUNT.initial,
});
const aiBusy = ref(false);
const aiError = ref('');
const aiSubmitted = ref(false);
/** 이 방문에서 마지막으로 만든 때 · 만든 수 */
const lastMade = ref<{ at: string; n: number } | null>(null);

function range(min: number, max: number): number[] {
    return Array.from({ length: max - min + 1 }, (_, i) => min + i);
}

const dayOptions = computed(() => range(UtilIrobitTalk.AI_DAYS.min, UtilIrobitTalk.AI_DAYS.max).map((value) => ({ value, label: value === 1 ? t('irobitTalk.aiDaysYesterday') : t('irobitTalk.aiDaysN', { n: value }) })));
const sourceOptions = computed(() => range(UtilIrobitTalk.AI_SOURCES.min, UtilIrobitTalk.AI_SOURCES.max).map((value) => ({ value, label: t('irobitTalk.aiSourcesN', { n: value }) })));
const countOptions = computed(() => range(UtilIrobitTalk.AI_COUNT.min, UtilIrobitTalk.AI_COUNT.max).map((value) => ({ value, label: t('irobitTalk.aiCountN', { n: value }) })));
const aiBoardOptions = computed(() => UtilIrobitTalk.boardsFor(boardOptions.value, ai.topic));
const aiBoardShown = computed(() => (aiSubmitted.value && !ai.boardId ? t('irobitTalk.boardRequired') : ''));

/** 주제를 바꾸면 그 주제의 첫 게시판으로(지금 게시판이 그 주제에 묶여 있으면 그대로) */
function onAiTopic(topic: IrobitTalkTopic): void {
    const now = boardOptions.value.find((o) => o.value === ai.boardId);
    if (now?.topics.includes(topic)) return;
    ai.boardId = UtilIrobitTalk.firstBoard(boardOptions.value, topic) ?? ai.boardId;
}

async function runAi(): Promise<void> {
    aiSubmitted.value = true;
    aiError.value = '';
    if (!ai.boardId || aiBusy.value) return;
    aiBusy.value = true;
    try {
        const made = await api.aiDrafts({ topic: ai.topic, boardId: ai.boardId, days: ai.days, sourceCount: ai.sourceCount, count: ai.count });
        lastMade.value = { at: new Date().toISOString(), n: made.length };
        freshIds.value = new Set(made.map((item) => item.id));
        toast.success(t('irobitTalk.aiMade', { n: made.length }));
        aiSubmitted.value = false;
        // 만든 것은 후보함 「AI 초안」 탭에서 보인다
        source.value = 'AI';
        candidatePage.value = 0;
        void loadCandidates();
        void loadNavTotals();
    } catch (e) {
        aiError.value = errorOf(e).message;
    } finally {
        aiBusy.value = false;
    }
}

/* ── 들어올 때 · 보기 바꿀 때 ── */

function loadMain(): void {
    if (view.value === 'HISTORY') void loadHistory();
    else void loadCandidates();
}

function reloadAll(): void {
    void loadCurrent();
    void loadNavTotals();
    loadMain();
}

onMounted(() => {
    if (viewTopic.value) ai.topic = viewTopic.value;
    reloadAll();
    if (canReadBoards.value) void loadBoards();
});

// 보기를 바꾸면 그 보기의 목록을 받는다(탭·쪽은 처음으로). 주제 보기면 AI 초안의 주제도 그 주제로
watch(view, (next) => {
    source.value = 'ALL';
    candidatePage.value = 0;
    historyPage.value = 0;
    candidates.value = null;
    freshIds.value = new Set();
    const topic = UtilIrobitTalk.topicOf(next);
    if (topic && topic !== ai.topic) {
        ai.topic = topic;
        onAiTopic(topic);
    }
    loadMain();
});

// 게시판 선택지가 처음 생기면(① 이나 게시판 목록이 늦게 온다) AI 초안 게시판을 그 주제의 첫 게시판으로
watch(boardOptions, (options) => {
    if (!ai.boardId) ai.boardId = UtilIrobitTalk.firstBoard(options, ai.topic);
});
</script>
