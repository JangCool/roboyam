<template>
    <div class="content-card">
        <!-- 로딩 -->
        <div v-if="status === 'loading'" role="status" :aria-label="t('profile.publicLoading')" data-testid="profile-loading">
            <div class="flex items-start gap-3">
                <div class="size-[4.5rem] shrink-0 animate-pulse rounded-full bg-surface-200 dark:bg-surface-800" />
                <div class="flex-1 space-y-2 pt-1.5">
                    <div class="h-4 w-2/5 animate-pulse rounded bg-surface-200 dark:bg-surface-800" />
                    <div class="h-3.5 w-4/5 animate-pulse rounded bg-surface-200 dark:bg-surface-800" />
                    <div class="h-3 w-1/4 animate-pulse rounded bg-surface-200 dark:bg-surface-800" />
                </div>
            </div>
            <div class="mt-4 h-16 animate-pulse rounded-xl bg-surface-200 dark:bg-surface-800" />
            <div class="mt-4 h-11 animate-pulse rounded bg-surface-200 dark:bg-surface-800" />
            <FeedSkeleton :count="4" />
        </div>

        <!-- 없는 회원·탈퇴한 회원 (404 PROFILE_NOT_FOUND) — 서버는 둘을 가르지 않는다 -->
        <ErrorState v-else-if="status === 'notfound'" code="404" :title="t('profile.notFoundTitle')" :description="t('profile.notFoundText')" data-testid="profile-notfound">
            <Button type="button" :label="t('profile.goBack')" severity="secondary" variant="outlined" @click="goBack" />
            <Button as="router-link" to="/" :label="t('profile.goHome')" />
        </ErrorState>

        <!-- 불러오기 실패 -->
        <ErrorState v-else-if="status === 'error'" :title="t('profile.publicLoadFailed')" :description="errorMessage" retry data-testid="profile-error" @retry="load" />

        <template v-else-if="profile">
            <!-- 차단한 회원 — 프로필은 그대로 열리고 여기서 차단을 풀 수 있다. 아래 작성글·댓글은 직접 찾아 들어온 화면이라 접지 않는다 -->
            <div
                v-if="menuTarget?.blocked"
                class="mb-3 flex flex-wrap items-center justify-between gap-x-3 gap-y-2 rounded-lg bg-surface-100 px-3 py-2.5 text-sm dark:bg-surface-800/60"
                role="status"
                data-testid="profile-blocked-banner"
            >
                <p class="m-0 min-w-0 flex-1 leading-snug">
                    <b>{{ t('block.profileBlockedTitle') }}</b>
                    <span class="block text-xs text-muted-color">{{ t('block.profileBlockedText') }}</span>
                </p>
                <Button type="button" :label="t('block.unblockAction')" size="small" severity="secondary" variant="outlined" :loading="unblocking" data-testid="profile-unblock" @click="onUnblock" />
            </div>

            <!-- 머리: 이니셜 · 뱃지+닉네임(+메모 칩) · 한 줄 소개 · 가입일 · (내 프로필이면) 프로필 편집·쪽지함 · (아니면) ⋯ -->
            <header class="flex flex-wrap items-start gap-x-3 gap-y-3">
                <!-- 프로필 아바타(고르지 않았으면 basic-default) — 장착한 프로필 테두리가 있으면 그 둘레에 고리(포인트 상점) -->
                <ProfileBorderAvatar :initial="initial" :src="avatarUrl" :still-src="avatarStillUrl" size="lg" :border-style="decoration?.profileBorder ?? null" :ai="!!profile.ai" />
                <div class="min-w-0 flex-1">
                    <h1 class="m-0 flex min-w-0 flex-wrap items-center gap-1.5 text-lg font-bold leading-tight">
                        <span class="min-w-0 break-all" :style="nicknameStyle" data-testid="profile-nickname">{{ profile.nickname }}</span>
                        <StaffBadge v-if="profile.role !== 'USER'" :role="profile.role" class="shrink-0" />
                        <!-- 운영자 회원 계정(`operator` — 힘이 살아 있을 때만) — 등급 대신 「운영자」 공식 뱃지(사이트 용어 `ADMIN_BADGE`) -->
                        <StaffBadge v-else-if="profile.operator" role="ADMIN" class="shrink-0" data-testid="profile-operator-badge" />
                        <!-- AI 회원(`ai` — ai-members-contract) — 등급 대신 「AI · 모델」(글 줄의 `PostAuthorLabel` 과 같은 자리 규칙) -->
                        <AiBadge v-else-if="profile.ai" :provider="profile.ai.provider" :model="profile.ai.model" data-testid="profile-ai-badge" />
                        <!-- 등급 — 닉네임 옆 큰 판 도트(2배) + 「등급 이름 · Lv.N」(grade-level-contract 4절 — 레벨은 프로필·내 정보에서만, 남의 비공개 프로필이면 서버가 레벨을 null 로 줘 이름만) -->
                        <GradeLevelLine v-else :grade="profile.grade" :label="profile.gradeLabel" :level="levelProgress?.level ?? null" />
                        <!-- 승인된 사업자(서버 `business` — 재심사 중·정지는 false). 홍보 전용 계정(역할 BUSINESS)은 위 공식 뱃지가 이미 「사업자」라 겹쳐 그리지 않는다 -->
                        <StaffBadge v-if="profile.business && profile.role !== 'BUSINESS'" role="BUSINESS" class="shrink-0" data-testid="profile-business-badge" />
                        <!-- 이용자 메모 — 나에게만 보이는 노란 칩 -->
                        <span
                            v-if="menuTarget?.memo"
                            class="inline-flex min-w-0 max-w-[12rem] items-center rounded bg-amber-100 px-1.5 py-1 text-[0.6875rem] font-normal leading-none text-amber-900 dark:bg-amber-900/40 dark:text-amber-200"
                            :title="t('block.memoChipTitle', { memo: menuTarget.memo })"
                            data-testid="profile-memo"
                            ><span class="chip-label truncate">{{ t('block.memoChip', { memo: menuTarget.memo }) }}</span></span
                        >
                    </h1>
                    <p v-if="profile.bio" class="mt-1 whitespace-pre-line break-words text-sm leading-snug" data-testid="profile-bio">{{ profile.bio }}</p>
                    <p v-if="profile.joinedAt" class="mt-1 text-xs text-muted-color">{{ t('profile.joined', { date: time.date(profile.joinedAt) }) }}</p>
                    <!-- 비공개 프로필 — 남에게는 소개·가입일 자리에 자물쇠 한 줄(아래 본문도 안내로 바뀐다) -->
                    <p v-else-if="privateView" class="mt-1 flex items-center gap-1 text-xs text-muted-color" data-testid="profile-private-chip">
                        <i class="pi pi-lock text-[0.625rem]" aria-hidden="true" />{{ t('profile.privateBadge') }}
                    </p>
                    <!-- 경험치 막대(다음 레벨까지) — 등급 줄이 보이는 회원만, 레벨을 받았을 때만(남의 비공개 프로필은 숨김) -->
                    <GradeLevelBar v-if="levelProgress && gradeShown" :progress="levelProgress" class="mt-2" />
                    <!-- 칭호 모음(member-title-contract) — 등급 도트·레벨 아래, 2배 칩. 같은 칭호 여러 번은 「이달의 작가 ×4」 → 누르면 받은 달 목록(Popover). 비공개 프로필이면 서버가 대표 칭호 하나만 준다 -->
                    <ul v-if="profileTitles.length" class="m-0 mt-2 flex list-none flex-wrap gap-1.5 p-0" :aria-label="t('memberTitle.profileHeading')" data-testid="profile-titles">
                        <li v-for="title in profileTitles" :key="title.key">
                            <button
                                v-if="title.periods.length > 1"
                                type="button"
                                class="cursor-pointer rounded-md focus-visible:outline-2 focus-visible:outline-primary"
                                :aria-label="t('memberTitle.periodsOpen', { label: localizedName(title.label, title.labelEn ?? null), count: title.count })"
                                aria-haspopup="dialog"
                                data-testid="profile-title-periods-open"
                                @click="openPeriods($event, title)"
                            >
                                <TitleChip :title="title" :scale="2" :count="title.count" />
                            </button>
                            <TitleChip v-else :title="title" :scale="2" :count="title.count" />
                        </li>
                    </ul>
                    <Popover ref="periodsPopover" data-testid="profile-title-periods">
                        <div v-if="periodsTitle" class="max-w-[16rem]">
                            <p class="m-0 text-sm font-semibold">{{ t('memberTitle.periodsTitle', { label: localizedName(periodsTitle.label, periodsTitle.labelEn ?? null) }) }}</p>
                            <ul class="m-0 mt-1.5 flex list-none flex-col gap-0.5 p-0 text-sm tabular-nums">
                                <li v-for="period in periodsTitle.periods" :key="period">{{ UtilMemberTitleMessages.period(t, period) }}</li>
                            </ul>
                        </div>
                    </Popover>
                </div>
                <div v-if="profile.isMe" class="flex gap-2 max-md:w-full md:ml-auto">
                    <Button as="router-link" to="/settings/profile" :label="t('me.editProfile')" icon="pi pi-pencil" size="small" class="max-md:flex-1" data-testid="profile-edit" />
                    <Button
                        as="router-link"
                        :to="UtilDm.INBOX_PATH"
                        :label="t('notification.dmTitle')"
                        icon="pi pi-envelope"
                        size="small"
                        severity="secondary"
                        variant="outlined"
                        class="max-md:flex-1"
                        data-testid="profile-dm-inbox"
                    />
                </div>
                <!-- ⋯ 시트(이 사용자 차단·메모) — 로그인했고 남의 프로필일 때. 비회원은 누르면 로그인 유도 -->
                <button
                    v-else-if="!profile.isMe && (menuTarget || !user)"
                    type="button"
                    class="ml-auto grid size-9 place-items-center rounded-full hover:bg-surface-100 focus-visible:outline-2 focus-visible:outline-primary dark:hover:bg-surface-800"
                    :aria-label="t('block.memberMenuOpen')"
                    aria-haspopup="dialog"
                    data-testid="profile-menu"
                    @click="openMenu"
                >
                    <i class="pi pi-ellipsis-h" aria-hidden="true" />
                </button>
            </header>

            <!-- AI 회원 카드 — 제공사·모델 · 페르소나 한 줄 · 관계(「○○의 배우자/연인」 → 상대 프로필) · AI 회원 안내(계약 「법무 메모」 — 페르소나는 가상 설정) -->
            <section v-if="profile.ai" class="mt-4 rounded-xl border border-violet-200 bg-violet-50/60 p-4 dark:border-violet-900 dark:bg-violet-950/30" :aria-labelledby="aiTitleId" data-ai-generated="true" data-testid="profile-ai">
                <h2 :id="aiTitleId" class="m-0 flex flex-wrap items-center gap-x-2 gap-y-1 text-sm font-semibold">
                    <i class="pi pi-microchip-ai text-violet-700 dark:text-violet-300" aria-hidden="true" />
                    {{ t('aiMember.profileTitle') }}
                    <span class="text-xs font-normal text-muted-color">{{ t('aiMember.profileModel', { provider: t(`aiMember.provider.${profile.ai.provider}`), model: profile.ai.model }) }}</span>
                </h2>
                <p v-if="profile.ai.intro" class="m-0 mt-1.5 text-sm" data-testid="profile-ai-intro">{{ profile.ai.intro }}</p>
                <p v-if="profile.ai.relation" class="m-0 mt-1 text-sm" data-testid="profile-ai-relation">
                    <i class="pi pi-heart mr-1 text-[0.6875rem] text-violet-700 dark:text-violet-300" aria-hidden="true" />
                    <NuxtLink v-if="profile.ai.relation.partner.id" :to="UtilProfile.path(profile.ai.relation.partner.id)" class="font-medium text-primary hover:underline">{{ aiRelationLine }}</NuxtLink>
                    <span v-else>{{ aiRelationLine }}</span>
                </p>
                <!-- 모델 이력 — 평소에는 지금 모델만(제목 줄). 「모델 이력」을 누르면 펼치고 다시 누르면 접는다. 한 줄뿐이면 버튼을 숨긴다 -->
                <div v-if="aiHistory.length > 1" class="mt-2" data-testid="profile-ai-history">
                    <button
                        type="button"
                        class="inline-flex cursor-pointer items-center gap-1 rounded text-xs font-medium text-violet-700 hover:underline focus-visible:outline-2 focus-visible:outline-primary dark:text-violet-300"
                        :aria-expanded="aiHistoryOpen"
                        :aria-controls="aiHistoryId"
                        @click="aiHistoryOpen = !aiHistoryOpen"
                    >
                        <i :class="aiHistoryOpen ? 'pi pi-chevron-up' : 'pi pi-history'" class="text-[0.6875rem]" aria-hidden="true" />{{ t('aiMember.historyToggle', { n: aiHistory.length }) }}
                    </button>
                    <ol v-show="aiHistoryOpen" :id="aiHistoryId" class="m-0 mt-1.5 flex list-none flex-col gap-1 p-0 text-xs">
                        <li v-for="(row, i) in aiHistory" :key="`${row.since}-${row.model}`" class="tabular-nums">
                            <span class="text-muted-color">{{ i === 0 ? t('aiMember.historySince', { from: time.date(row.since) }) : t('aiMember.historyRange', { from: time.date(row.since), to: time.date(aiHistory[i - 1]!.since) }) }}</span>
                            · {{ t('aiMember.profileModel', { provider: t(`aiMember.provider.${row.provider}`), model: row.model }) }}<template v-if="i === 0"> {{ t('aiMember.historyNow') }}</template>
                        </li>
                    </ol>
                </div>
                <p class="m-0 mt-3 border-t border-violet-200 pt-2.5 text-xs leading-relaxed text-muted-color dark:border-violet-900" data-testid="profile-ai-guide">
                    <b class="mr-1 font-semibold text-color">{{ t('aiMember.guideTitle') }}</b>{{ t('aiMember.guideText') }}
                </p>
            </section>

            <!-- 쪽지 보내기 — 남의 프로필에만. 프로필 본문과 따로 상태를 읽고, 못 읽으면 단추만 빠진다 -->
            <div v-if="!profile.isMe && dmMode !== 'none'" class="mt-4" data-testid="profile-dm">
                <template v-if="dmMode === 'guest'">
                    <Button type="button" :label="t('dm.sendToProfile')" icon="pi pi-envelope" class="max-md:w-full" :aria-describedby="dmHelpId" data-testid="profile-dm-guest" @click="prompt('dm')" />
                    <p :id="dmHelpId" class="m-0 mt-1.5 text-xs text-muted-color" data-testid="profile-dm-help">{{ t('dm.profileGuestHelp') }}</p>
                </template>
                <div v-else-if="dmMode === 'loading'" class="h-10 w-32 animate-pulse rounded-md bg-surface-200 max-md:w-full dark:bg-surface-800" role="status" :aria-label="t('dm.checking')" data-testid="profile-dm-loading" />
                <Button v-else-if="dmMode === 'enabled'" as="router-link" :to="dmTo" :label="t('dm.sendToProfile')" icon="pi pi-envelope" class="max-md:w-full" data-testid="profile-dm-send" />
                <template v-else>
                    <Button type="button" :label="t('dm.sendToProfile')" icon="pi pi-envelope" disabled class="max-md:w-full" :aria-describedby="dmHelpId" data-testid="profile-dm-disabled" />
                    <p :id="dmHelpId" class="m-0 mt-1.5 text-xs text-muted-color" data-testid="profile-dm-reason">{{ dmReasonLine }}</p>
                </template>
            </div>

            <!-- 보유 포인트 · 다음 등급까지 — 내 프로필에만. 포인트 화면·등급 안내로 가는 길을 겸한다. 둘 다 못 받으면 카드를 감춘다(프로필은 그대로) -->
            <section
                v-if="profile.isMe && progressVisible"
                class="mt-4 panel-card p-4"
                :aria-label="t('profile.progressLabel')"
                data-testid="profile-progress"
            >
                <NuxtLink
                    v-if="!businessAccount"
                    to="/me/points"
                    class="flex min-h-11 items-center justify-between gap-2 rounded-lg focus-visible:outline-2 focus-visible:outline-primary"
                    :aria-label="balance !== null ? t('profile.pointsLink', { points: UtilPoint.points(balance) }) : t('profile.pointsLinkPlain')"
                    data-testid="profile-points-link"
                >
                    <span class="text-sm text-muted-color">{{ t('point.balance') }}</span>
                    <span class="flex items-center gap-1 text-base font-bold">
                        <span v-if="balance !== null" data-testid="profile-points">{{ UtilPoint.points(balance) }}</span>
                        <span v-else-if="pointStatus === 'error'" class="text-sm font-normal text-muted-color">{{ t('profile.pointsUnknown') }}</span>
                        <span v-else class="inline-block h-5 w-16 animate-pulse rounded bg-surface-200 align-middle dark:bg-surface-800" aria-hidden="true" />
                        <i class="pi pi-angle-right text-muted-color" aria-hidden="true" />
                    </span>
                </NuxtLink>

                <!-- 다음 등급까지 — 받았을 때만 보이고, 못 받으면 이 줄만 빠진다 -->
                <div v-if="myGrade" :class="businessAccount ? '' : 'mt-3 border-t border-surface pt-3'" data-testid="profile-grade">
                    <GradeProgress :grade="myGrade" :show-grade="false" />
                    <p v-if="pausedCopy" class="mt-2 text-xs text-amber-700 dark:text-amber-400" data-testid="profile-grade-paused">{{ pausedCopy.title }}</p>
                </div>
                <div v-else-if="gradeStatus === 'loading' || gradeStatus === 'idle'" class="mt-3 space-y-2 border-t border-surface pt-3" role="status" :aria-label="t('profile.gradeLoading')">
                    <div class="h-4 w-1/2 animate-pulse rounded bg-surface-200 dark:bg-surface-800" />
                    <div class="h-3 animate-pulse rounded bg-surface-200 dark:bg-surface-800" />
                </div>

                <div class="mt-3 flex gap-2">
                    <Button v-if="!businessAccount" as="router-link" to="/me/points" :label="t('point.history')" icon="pi pi-wallet" size="small" class="flex-1" data-testid="profile-points-button" />
                    <Button as="router-link" to="/me/grade" :label="t('grade.title')" icon="pi pi-star" size="small" severity="secondary" variant="outlined" class="flex-1" data-testid="profile-grade-button" />
                </div>
            </section>

            <!-- 내 프로필이 비공개 — 남에게 어떻게 보이는지 알리고 설정으로 가는 길 -->
            <div
                v-if="privateMine"
                class="mt-4 flex flex-wrap items-center justify-between gap-x-3 gap-y-2 rounded-lg bg-surface-100 px-3 py-2.5 text-sm dark:bg-surface-800/60"
                role="note"
                data-testid="profile-private-mine"
            >
                <p class="m-0 min-w-0 flex-1 leading-snug">
                    <b class="inline-flex items-center gap-1.5"><i class="pi pi-lock text-xs" aria-hidden="true" />{{ t('profile.privateMineTitle') }}</b>
                    <span class="block text-xs text-muted-color">{{ t('profile.privateMineText') }}</span>
                </p>
                <Button as="router-link" to="/settings/profile" :label="t('profile.privateMineLink')" size="small" severity="secondary" variant="outlined" data-testid="profile-private-settings" />
            </div>

            <!-- 남이 보는 비공개 프로필 — 수치·탭·목록 대신 안내 하나(닉네임·등급·차단·메모·쪽지는 위에 그대로) -->
            <EmptyState
                v-if="privateView"
                :title="t('profile.privateTitle')"
                :description="t('profile.privateText', { nickname: profile.nickname })"
                icon="pi pi-lock"
                class="mt-4 panel-card"
                data-testid="profile-private"
            />

            <template v-else>
            <!-- 활동 수치 — 글·댓글·받은 추천(서버가 최대 60초 늦을 수 있다) -->
            <dl v-if="profile.stats" class="m-0 mt-4 grid grid-cols-3 divide-x divide-surface-200 panel-card py-3 text-center dark:divide-surface-700" data-testid="profile-stats">
                <div v-for="cell in statCells" :key="cell.key" class="flex min-w-0 flex-col px-1">
                    <dt class="order-2 text-xs text-muted-color">{{ cell.label }}</dt>
                    <dd class="order-1 m-0 text-base font-bold tabular-nums">{{ UtilProfile.count(profile.stats[cell.key]) }}</dd>
                </div>
            </dl>

            <!-- 탭 — 링크라서 주소(?tab=)만 바뀐다 -->
            <nav :aria-label="t('profile.tabsLabel')" class="mt-4 flex border-b border-surface">
                <NuxtLink
                    v-for="option in tabs"
                    :key="option.value"
                    :to="{ path: route.path, query: UtilProfile.buildTab(option.value) }"
                    replace
                    class="-mb-px min-h-11 flex-1 border-b-2 py-2.5 text-center text-sm focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary"
                    :class="tab === option.value ? 'border-primary font-semibold text-color' : 'border-transparent text-muted-color hover:text-color'"
                    :aria-current="tab === option.value ? 'page' : undefined"
                    :data-testid="`tab-${option.value}`"
                >
                    {{ option.label }}
                </NuxtLink>
            </nav>

            <!-- 작성글 — 게시판이 섞인 목록과 같은 한 줄 -->
            <ProfileFeed v-if="tab === 'posts'" :key="`posts:${userId}`" :load="loadPosts" :label="t('profile.tabPosts')" :error-title="t('profile.postsErrorTitle')" class="mt-1">
                <template #item="{ item }">
                    <FeedPostItem :row="item" :date-display="display.dateDisplay" :new-post-hours="display.newPostHours" :chip-position="display.listChipPosition" />
                </template>
                <template #empty>
                    <EmptyState
                        :title="t('profile.emptyPostsTitle')"
                        :description="profile.isMe ? t('profile.emptyPostsMine') : t('profile.emptyPostsOther', { nickname: profile.nickname })"
                        icon="pi pi-file"
                        data-testid="posts-empty"
                    >
                        <Button v-if="profile.isMe" as="router-link" to="/write" :label="t('profile.write')" />
                    </EmptyState>
                </template>
            </ProfileFeed>

            <!-- 댓글 — 댓글 앞 100자 / 게시판 · 글 제목 · 추천 · 시각. 누르면 그 글의 그 댓글로 -->
            <ProfileFeed v-else-if="tab === 'comments'" :key="`comments:${userId}`" :load="loadComments" :label="t('profile.tabComments')" :error-title="t('profile.commentsErrorTitle')" class="mt-1">
                <template #item="{ item }">
                    <li class="border-b border-surface last:border-b-0">
                        <!-- 차단한 회원·단어의 댓글은 접힌 한 줄(댓글 목록과 같은 `FoldedRow` — 「보기」로 그 자리에서 펼친다) -->
                        <FoldedRow :reason="commentFold(item)" kind="comment" class="px-4 py-2.5 text-sm md:px-2" hide-class="px-4 pb-2 md:px-2">
                            <NuxtLink
                                :to="`/posts/${item.postId}#comment-${item.id}`"
                                class="block px-4 py-2.5 hover:bg-surface-100 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary md:px-2 dark:hover:bg-surface-800/60"
                                data-testid="profile-comment"
                            >
                                <p class="m-0 line-clamp-2 break-words text-sm leading-snug">
                                    <span v-if="item.reply" class="mr-1 inline-flex items-center justify-center rounded bg-surface-200 px-1.5 py-1 align-[1px] text-[0.6875rem] leading-none text-surface-600 dark:bg-surface-700 dark:text-surface-300">
                                        <span class="chip-label">{{ t('profile.replyTag') }}</span>
                                    </span>
                                    {{ item.bodyPreview }}
                                </p>
                                <p class="mt-1 flex items-center gap-1 text-xs text-muted-color">
                                    <span class="min-w-0 truncate">{{ t('profile.commentMeta', { board: localizedName(item.board.name, item.board.nameEn), title: item.postTitle }) }}</span>
                                    <span class="shrink-0" aria-hidden="true">·</span>
                                    <span class="shrink-0">{{ t('board.likesShort', { n: item.likeCount, like: likeLabel }) }}</span>
                                    <span class="shrink-0" aria-hidden="true">·</span>
                                    <time class="shrink-0" :datetime="item.createdAt" :title="time.full(item.createdAt)">{{ time.listLabel(item.createdAt) }}</time>
                                </p>
                            </NuxtLink>
                        </FoldedRow>
                    </li>
                </template>
                <template #empty>
                    <EmptyState :title="t('profile.emptyCommentsTitle')" :description="t('profile.emptyCommentsText')" icon="pi pi-comment" data-testid="comments-empty" />
                </template>
            </ProfileFeed>

            <!-- 소모임(6단계) — 그 회원이 지금 멤버인 열린 소모임(가입이 최근인 순, 최대 50개 — 한 번에 다 와서 더보기가 없다). 줄은 내 소모임 줄과 같은 모양이고
                 「모임장」 표시는 **프로필 주인**의 역할(`role`)이다(응답의 `myState` 는 보는 사람의 상태라 쓰지 않는다). 줄을 누르면 소모임 상세 -->
            <div v-else class="mt-1" :aria-busy="groupsStatus === 'loading'" data-testid="groups-feed">
                <div v-if="groupsStatus === 'loading'" class="-mx-4 md:mx-0" aria-hidden="true" data-testid="groups-loading">
                    <div v-for="n in 4" :key="n" class="flex items-center gap-3 border-b border-surface px-4 py-3 md:px-2">
                        <div class="size-9 shrink-0 animate-pulse rounded-full bg-surface-200 dark:bg-surface-800" />
                        <div class="min-w-0 flex-1">
                            <div class="h-3.5 animate-pulse rounded bg-surface-200 dark:bg-surface-800" :class="n % 2 ? 'w-3/5' : 'w-2/5'" />
                            <div class="mt-2 h-3 w-1/3 animate-pulse rounded bg-surface-200 dark:bg-surface-800" />
                        </div>
                    </div>
                </div>

                <!-- 오류 — 머리(프로필)는 그대로 두고 이 목록만 다시 시도한다 -->
                <ErrorState v-else-if="groupsStatus === 'error'" :title="t('profile.groupsErrorTitle')" :description="groupsError" retry data-testid="groups-error" @retry="loadGroups" />

                <template v-else>
                    <!-- 빈 상태 — 본인에게는 다음 행동(소모임 둘러보기)을, 타인에게는 안내만 -->
                    <EmptyState v-if="groups.length === 0" :title="t('profile.emptyGroupsTitle')" :description="profile.isMe ? t('profile.emptyGroupsMine') : ''" icon="pi pi-users" data-testid="groups-empty">
                        <Button v-if="profile.isMe" as="router-link" :to="UtilGroup.LIST_PATH" :label="t('group.browse')" data-testid="groups-browse" />
                    </EmptyState>
                    <template v-else>
                        <ul class="-mx-4 m-0 list-none p-0 md:mx-0" data-testid="groups-list">
                            <GroupListRow v-for="row in groups" :key="row.id" :row="row" mine :role="row.role" />
                        </ul>
                        <p class="mt-4 text-center text-xs text-muted-color" data-testid="groups-note">{{ t('profile.groupsNote') }}</p>
                    </template>
                </template>

                <!-- 스크린리더가 불러온 개수를 읽는다. 안내 영역은 처음부터 있어야 바뀐 내용을 읽어 준다 -->
                <p role="status" aria-live="polite" class="sr-only">{{ groupsSummary }}</p>
            </div>

            <p v-if="tab === 'posts'" class="mt-4 text-center text-xs text-muted-color">{{ t('profile.hiddenPostsNote') }}</p>
            </template>

            <!-- 회원 ⋯ 시트 — 이 사용자 차단·차단 해제·메모(메모 작성은 셸의 메모 시트) -->
            <AppSheet v-model:visible="menuOpen" :title="t('block.memberMenuTitle', { nickname: profile.nickname })">
                <ul class="m-0 mt-3 list-none p-0">
                    <UserActionItems :target="menuTarget" @action="onAction" />
                </ul>
                <div class="px-5 pt-3">
                    <Button type="button" :label="t('common.close')" severity="secondary" variant="outlined" fluid @click="menuOpen = false" />
                </div>
            </AppSheet>
        </template>
    </div>
</template>

<script setup lang="ts">
import type { AuthorCommentRow, ProfileGroupRow, ProfileStats, PublicProfile } from '~/composables/profile/api/useUserProfileApi.types';
import type { DmCanSend } from '~/composables/dm/api/useDmApi.types';
import type { ProfileTitle } from '~/composables/title/api/useTitleApi.types';
import UtilMemberTitleMessages from '~/utils/util-member-title-messages';
import type { UserAction } from '~/composables/block/useUserActions';
import { ApiError } from '~/composables/common/useApiClient';
import UtilDm from '~/utils/util-dm';
import UtilDmMessages from '~/utils/util-dm-messages';
import type { ProfileTab } from '~/utils/util-profile';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilBusiness from '~/utils/util-business';
import UtilColor from '~/utils/util-color';
import UtilGrade from '~/utils/util-grade';
import UtilGradeMessages from '~/utils/util-grade-messages';
import UtilGroup from '~/utils/util-group';
import UtilPoint from '~/utils/util-point';
import UtilProfile from '~/utils/util-profile';

/**
 * 공개 회원 프로필 — `/users/{id}?tab=`(community `pages/users/[id]/index.vue`, `docs/api-profile.md`「공개 프로필」). **비회원도** 열린다.
 * 글 보기 머리·댓글·데스크톱 목록 표의 작성자 이름(`PostAuthorLabel link`)과 내 정보(`/me`)의 「내 프로필 보기」가 이곳으로 온다.
 * - 머리(프로필)와 탭의 목록은 따로 불러온다 — 목록이 실패해도 머리는 그대로, 그 목록만 다시 시도한다. 탭(작성글·댓글·소모임)은 주소의 쿼리가 상태다.
 * - 내 프로필(`isMe`)이면 「프로필 편집」과 보유 포인트·다음 등급까지 카드(`usePointSummary` 실제 · `useMyGrade` 목업)가 더해진다. 남의 프로필에는 포인트·진행도를 보이지 않는다.
 * - 남의 프로필: ⋯ 시트(이 사용자 차단·차단 해제·메모 — `useUserActions`), 차단한 회원이면 맨 위 「차단한 회원이에요 · 차단 해제」 띠, 닉네임 옆 메모 칩, 「쪽지 보내기」(보낼 수 있나를 따로 읽는다).
 *   내 프로필: 「프로필 편집」 옆 「쪽지함」. 계약 `docs/features/member-social-contract.md`.
 * 프로필·작성글·댓글(`useUserProfileApi`)과 차단·메모·쪽지(`useBlockApi`·`useMemoApi`·`useDmApi`)는 모두 실제 API 다. 공개 프로필 응답의 `blockedByMe`·`memo` 는 서버가 채운다(로그인한 사람 기준). 머리의 닉네임 색·이니셜 테두리는 포인트 상점 장식(`decoration` 후보 + `useMyDecoration` 겹치기)이다. 원본과 달라진 점: 프로필 이미지·닉네임 이미지, 프로필 이미지·닉네임 이미지 신고, 스크랩 탭, 인기글 수치는 아이로빗에 없어 뺐다. 소모임 탭(`useUserProfileApi.groups`)은 소모임 6단계에 더했다.
 * 모바일 ‹ 머리(`InnerHeader`)가 없어 셸의 머리 그대로다.
 */
// 내 프로필이면 내 정보 메뉴 틀 안에(`MeFrame`) — 남의 프로필은 그대로
definePageMeta({ meMenu: 'self' });
const { t } = useI18n();
/** 추천 이름(게시판 기본 설정 「추천 이름」 — 떡상 등) */
const likeLabel = usePostLikeLabel();
const route = useRoute();
const router = useRouter();
const time = useDisplayTime();
const api = useUserProfileApi();
const { user } = useAuth();
const { localizedName } = useLocalizedName();
const { display, ensureLoaded: ensureDisplay } = useBoardDisplay();
const points = usePointSummary();
const mine = useMyGrade();
const { summary: pointSummary, status: pointStatus } = points;
const { grade: myGrade, status: gradeStatus } = mine;
void ensureDisplay();

const profile = ref<PublicProfile | null>(null);
const aiTitleId = useId();
const aiHistoryId = useId();
/** 모델 이력 펼침 — 접힌 채로 시작한다 */
const aiHistoryOpen = ref(false);
const aiHistory = computed(() => profile.value?.ai?.modelHistory ?? []);
/** 「주말목수의 배우자」 — 관계는 이 회원 쪽에서 본 상대 */
const aiRelationLine = computed(() => {
    const relation = profile.value?.ai?.relation;
    return relation ? t('aiMember.relationLine', { name: relation.partner.nickname, kind: t(`aiMember.relationKind.${relation.kind}`) }) : '';
});
const status = ref<'loading' | 'ready' | 'notfound' | 'error'>('loading');
const errorMessage = ref('');

const userId = computed(() => String(route.params.id ?? ''));
const tab = computed<ProfileTab>(() => UtilProfile.parseTab(route.query));
const tabs = computed<{ value: ProfileTab; label: string }[]>(() => [
    { value: 'posts', label: t('profile.tabPosts') },
    { value: 'comments', label: t('profile.tabComments') },
    { value: 'groups', label: t('profile.tabGroups') },
]);
const statCells = computed<{ key: keyof ProfileStats; label: string }[]>(() => [
    { key: 'posts', label: t('profile.statPosts') },
    { key: 'comments', label: t('profile.statComments') },
    { key: 'likesReceived', label: t('profile.statLikes') },
]);
/** 남이 보는 비공개 프로필 — 수치·탭·목록 대신 안내(서버도 소개·가입일·수치를 비우고 목록을 `403 PROFILE_PRIVATE` 로 막는다) */
const privateView = computed(() => profile.value?.visibility === 'PRIVATE' && !profile.value.isMe);
/** 등급 줄(도트 + 이름 · Lv.N)을 그리는 회원인가 — 공식 뱃지·운영자·AI 회원은 등급 대신 그 뱃지라 레벨 막대도 없다 */
const gradeShown = computed(() => Boolean(profile.value && profile.value.role === 'USER' && !profile.value.operator && !profile.value.ai));
/** 레벨·경험치 막대 — 레벨이 없으면(옛 응답·남의 비공개 프로필) null(숨김) */
const levelProgress = computed(() => (privateView.value ? null : UtilGrade.levelProgress(profile.value)));
/** 칭호 모음(서버 `titles` — 칸이 없는 옛 응답이면 빈 목록) */
const profileTitles = computed<ProfileTitle[]>(() => profile.value?.titles ?? []);
const periodsPopover = ref<{ toggle: (event: Event) => void } | null>(null);
/** 받은 달 목록을 연 칭호 */
const periodsTitle = ref<ProfileTitle | null>(null);
function openPeriods(event: Event, title: ProfileTitle): void {
    periodsTitle.value = title;
    periodsPopover.value?.toggle(event);
}
/** 내 프로필이 비공개 — 나에게는 다 보이고 위에 안내 띠 */
const privateMine = computed(() => profile.value?.visibility === 'PRIVATE' && profile.value.isMe);
/** 프로필 자리표시 — 닉네임 첫 글자(프로필 그림 기능이 없다) */
const initial = computed(() => Array.from(profile.value?.nickname ?? '')[0] ?? '');
/** 장착한 장식(닉네임 색·테두리) — 서버 `decoration`(후보)에 내가 방금 장착·해제한 것을 겹친다(`useMyDecoration`) */
const decorations = useMyDecoration();
const decoration = computed(() => (profile.value ? decorations.decorationOf(profile.value.id, profile.value.decoration) : null));
const avatarUrl = computed(() => (profile.value ? decorations.avatarOf(profile.value.id, profile.value.avatarUrl) : null));
/** 움직이는 아바타의 정지 그림(움직임 줄이기) */
const avatarStillUrl = computed(() => (profile.value ? decorations.avatarStillOf(profile.value.id, profile.value.avatarStillUrl) : null));
const nicknameStyle = computed(() => {
    const color = UtilColor.cssPair(decoration.value?.nicknameColor);
    return color ? { color } : undefined;
});

/* ── 내 프로필의 포인트·등급 카드 ── */
const businessAccount = computed(() => UtilBusiness.isBusinessAccount(user.value?.role));
const balance = computed(() => pointSummary.value?.balance ?? null);
const progressVisible = computed(() => !((businessAccount.value || pointStatus.value === 'error') && gradeStatus.value === 'error'));
const pausedCopy = computed(() => UtilGradeMessages.pausedNotice(t, myGrade.value?.autoPromotion));
watch(
    () => profile.value?.isMe ?? false,
    (isMe) => {
        if (!isMe) return;
        if (!businessAccount.value) void points.load();
        void mine.load();
    },
);

let controller: AbortController | null = null;
let request = 0;

/** 머리(프로필)를 불러온다 — 앞 요청이 끝나기 전에 주소가 바뀌면 앞 요청을 끊고, 늦게 온 옛 결과는 버린다 */
async function load() {
    const asked = ++request;
    controller?.abort();
    controller = new AbortController();
    status.value = 'loading';
    try {
        const result = await api.profile(userId.value, controller.signal);
        if (asked !== request) return;
        profile.value = result;
        status.value = 'ready';
    } catch (e) {
        if (asked !== request) return;
        profile.value = null;
        if (e instanceof ApiError && e.code === 'PROFILE_NOT_FOUND') status.value = 'notfound';
        else {
            errorMessage.value = UtilBoardMessages.of(t, e);
            status.value = 'error';
        }
    }
}

watch(userId, load, { immediate: true });
onBeforeUnmount(() => {
    request++;
    controller?.abort();
});

/* ── 탭의 목록 — 한 쪽씩 커서로 ── */
const loadPosts = (cursor: string | undefined, signal: AbortSignal) => api.posts(userId.value, { cursor }, signal);
const loadComments = (cursor: string | undefined, signal: AbortSignal) => api.comments(userId.value, { cursor }, signal);
/** 작성 댓글 줄을 접는 까닭 — 모두 이 회원의 댓글이다. 서버의 `blocked`(`USER|WORD|null`)에 이 기기에서 방금 바꾼 차단을 겹친다(댓글 목록과 같다) */
const blockOverrides = useBlockOverrides();
function commentFold(item: AuthorCommentRow) {
    return blockOverrides.blockedOf(userId.value, item.blocked);
}

/* ── 소모임 탭(6단계) — 탭을 열 때 받는다. 회원이 바뀌면 앞 요청을 끊고 새로 받고, 늦게 온 옛 결과는 요청 번호로 버린다 ── */
const groups = ref<ProfileGroupRow[]>([]);
const groupsStatus = ref<'idle' | 'loading' | 'ready' | 'error'>('idle');
const groupsError = ref('');
/** 받은 회원 ID — 같은 회원으로 탭만 오가면 다시 받지 않는다 */
let groupsOf = '';
let groupsController: AbortController | null = null;
let groupsRequest = 0;

async function loadGroups() {
    const asked = ++groupsRequest;
    const id = userId.value;
    groupsController?.abort();
    groupsController = new AbortController();
    groupsStatus.value = 'loading';
    groupsError.value = '';
    try {
        const res = await api.groups(id, groupsController.signal);
        if (asked !== groupsRequest) return;
        groups.value = res.items;
        groupsOf = id;
        groupsStatus.value = 'ready';
    } catch (e) {
        if (asked !== groupsRequest || UtilGroup.isAborted(e)) return;
        groups.value = [];
        groupsError.value = UtilBoardMessages.of(t, e);
        groupsStatus.value = 'error';
    }
}

watch(
    [tab, userId],
    ([nowTab, nowId], before) => {
        // 회원이 바뀌면 받은 것을 버린다(이 탭이면 곧바로, 아니면 다음에 탭을 열 때 새로 받는다)
        if (before && before[1] !== nowId) {
            groupsRequest++;
            groupsController?.abort();
            groups.value = [];
            groupsOf = '';
            groupsStatus.value = 'idle';
        }
        if (nowTab !== 'groups') return;
        if (groupsOf === nowId && groupsStatus.value === 'ready') return;
        void loadGroups();
    },
    { immediate: true },
);
onBeforeUnmount(() => {
    groupsRequest++;
    groupsController?.abort();
});

const groupsSummary = computed(() => {
    const label = t('profile.tabGroups');
    if (groupsStatus.value === 'idle' || groupsStatus.value === 'loading') return t('profile.feedLoading', { label });
    if (groupsStatus.value === 'error') return t('profile.feedFailed', { label });
    return groups.value.length === 0 ? '' : t('profile.feedCount', { label, count: groups.value.length });
});

function goBack() {
    if (typeof window !== 'undefined' && window.history.state?.back) router.back();
    else void navigateTo('/');
}

/* ── 차단·메모 ⋯ 시트 (`docs/features/member-social-contract.md`) ── */
const { prompt } = useLoginPrompt();
const { targetOf, run, unblock } = useUserActions();
/** ⋯ 메뉴가 다룰 회원 — 나·탈퇴는 null. 메모·차단 여부에는 이 기기에서 방금 바꾼 것이 겹쳐 있다 */
const menuTarget = computed(() =>
    profile.value ? targetOf({ id: profile.value.id, nickname: profile.value.nickname, role: profile.value.role, memo: profile.value.memo ?? null }, profile.value.blockedByMe ?? false) : null,
);
const menuOpen = ref(false);
const unblocking = ref(false);

function openMenu() {
    if (!user.value) {
        prompt('block');
        return;
    }
    menuOpen.value = true;
}

function onAction(action: UserAction) {
    menuOpen.value = false;
    void run(action);
}

async function onUnblock() {
    if (!menuTarget.value || unblocking.value) return;
    unblocking.value = true;
    try {
        await unblock(menuTarget.value);
    } finally {
        unblocking.value = false;
    }
}

/* ── 쪽지 보내기 단추 — 프로필 본문과 따로 읽는다(실패하면 단추만 숨긴다) ── */
const dmApi = useDmApi();
const { loaded } = useAuth();
const dmHelpId = `${useId()}-dm-help`;
const dmInfo = ref<DmCanSend | null>(null);
const dmLoading = ref(false);
let dmSeq = 0;
const dmView = computed(() => UtilDm.button(dmInfo.value, userId.value));
const dmTo = computed(() => (dmView.value.kind === 'enabled' ? dmView.value.to : ''));
const dmReasonLine = computed(() =>
    businessAccount.value
        ? t('dm.lockBusiness')
        : dmView.value.kind === 'disabled'
          ? UtilDmMessages.profileReason(t, dmView.value.reason, time.value, { availableFrom: dmInfo.value?.availableFrom, newPartnerLimit: dmInfo.value?.quota.newPartnerLimit })
          : '',
);
/** 무엇을 그리나 — 로그인 상태를 모르면 아무것도, 비회원이면 로그인 유도, 로그인했으면 읽은 상태대로 */
const dmMode = computed<'none' | 'guest' | 'loading' | 'enabled' | 'disabled'>(() => {
    if (!loaded.value) return 'none';
    if (!user.value) return 'guest';
    if (businessAccount.value) return 'disabled';
    if (dmLoading.value) return 'loading';
    return dmView.value.kind === 'hidden' ? 'none' : dmView.value.kind;
});

async function loadDm(): Promise<void> {
    const mine = ++dmSeq;
    if (!user.value || businessAccount.value || user.value.id === userId.value) {
        dmInfo.value = null;
        dmLoading.value = false;
        return;
    }
    if (dmInfo.value === null) dmLoading.value = true;
    try {
        const res = await dmApi.canSend(userId.value);
        if (mine === dmSeq) dmInfo.value = res;
    } catch {
        if (mine === dmSeq) dmInfo.value = null;
    } finally {
        if (mine === dmSeq) dmLoading.value = false;
    }
}

watch(
    [userId, () => user.value?.id ?? null],
    () => {
        dmInfo.value = null;
        void loadDm();
    },
    { immediate: true },
);
// 차단 상태가 바뀌었다 — 차단 관계(`UNAVAILABLE`)가 생기거나 풀렸는지 다시 읽는다
watch(
    () => menuTarget.value?.blocked ?? false,
    (now, before) => {
        if (now !== before) void loadDm();
    },
);

useSeoMeta({
    title: () => profile.value?.nickname ?? t('profile.publicTitle'),
    description: () => (profile.value ? profile.value.bio || t('profile.publicSeoDescription', { nickname: profile.value.nickname }) : undefined),
    robots: 'noindex',
});
</script>
