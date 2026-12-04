<template>
    <!--
        핫딜 › 주소로 핫딜 쓰기(`/hotdeals/url-drafts`) — 운영자가 쇼핑몰 주소·쿠팡 파트너스 링크를 붙여 넣으면 그림·제목·가격을 채운 초안을 만들고([AI 초안 만들기]면 소개까지 AI), 검수해 운영자 회원 계정(설정 「글쓴이」) 이름으로 기존 핫딜 게시판에 게시한다.
        서버 호출은 `useHotdealUrlDraftApi`(`/api/admin/hotdeal-url-drafts…`). 회원 화면(핫딜 목록·글 보기)은 바뀌지 않는다.
        - 위: 여러 줄 주소(한 줄에 하나 — 주소가 아닌 줄은 번호로 알림, 겹친 주소는 한 번) + 올릴 게시판 + [AI 초안 만들기](보조 — `ai: true`, 소개까지 AI) · [초안 만들기 (N건)](주 단추 — `ai: false`, 소개는 비움). 둘 다 같은 검사. 만들면 「만드는 중」 줄이 생기고(서버가 비동기로 읽는다),
          만드는 중이 있는 동안 목록을 2.5초마다 다시 받는다. 서버 칸 오류(`urls`·`urls[i]`·`snippets[i].*`·`boardId`)는 주소 칸·게시판 칸 아래(그 값을 고치면 사라진다).
          쿠팡은 페이지 읽기를 막아(403) 파트너스 「블로그형」(HTML) 코드를 같은 칸에 붙인다 — 화면이 `<a href>`·`<img alt src>`·`<iframe src>` 를 풀어 `snippets` 로 보낸다(주소 줄과 합쳐 최대 10건, 미리 보기는 이름만).
          iframe 코드로만 풀린 건(이름·그림 없음)이 있으면 블로그형 코드를 붙이라고 amber 로 알린다. `FETCH_FAILED` 실패 줄(목록·서랍)에는 [페이지 소스] 탭 안내를 덧붙인다(쿠팡이면 블로그형 HTML 코드도).
          입력 묶음 위 탭 [주소·코드](위 칸) · [페이지 소스]: 상품 페이지 소스(Ctrl+U 전체)를 붙이면 화면에서만 풀어(`UtilHotdealPageSource` — JSON-LD Product → og·메타) 미리 보기(이름·딜가·정상가·재고·상품 주소 호스트·그림 찾음)를 보이고,
          [초안 만들기]·[AI 초안 만들기]는 풀어낸 칸만 `snippets` 한 건(`url` = 제휴 링크(선택) 또는 소스의 상품 주소 + 딜가·정상가·재고)으로 보낸다 — 원본 소스는 보내지도 저장하지도 않고 성공하면 비운다.
          아무것도 못 찾았거나 보낼 주소가 없으면 막는다. 몰을 가리지 않는다(쿠팡에 맞춘 것은 가격을 채웠을 때의 와우 회원가 안내 하나뿐 — 사용자 2026-12-03).
        - 목록: 최근 200건 · 상태 탭(검수 대기 — 만드는 중 포함 · 게시됨 · 실패 + 건수 — 건수는 전체 기준) · 오른쪽 「오늘 게시 N / 상한」. 줄 = 그림 · 상품(제목, 없으면 주소)·쇼핑몰·호스트 · 딜가(없으면 「가격 입력」) · 상태 · 만든 때
          · (`hotdeal.manage`) 검수 대기·실패 줄 오른쪽 끝 휴지통 단추 = [삭제](서랍의 [삭제]와 같다 — 확인 창 뒤 `DELETE`, 줄을 빼고 그 초안 서랍이 열려 있으면 닫는다).
          · (`hotdeal.manage`) 여러 개 고르기(관리자 글 관리와 같은 방식): 검수 대기·실패 줄 왼쪽 체크칸 · 머리에 전체 고르기(지금 탭의 고를 수 있는 줄만, 일부 고름 표시).
            고르면 아래 일괄 줄 「N개 선택 · [선택 삭제 (N)] · [선택 해제]」 → 확인 창 → `bulk`(DELETE, 최대 50 — 넘으면 단추 옆 안내, 누르면 알림) → 지운 줄 빼기 + 결과 토스트(못 지운 게 있으면 까닭 + 목록 다시 받기).
            탭을 바꾸면 선택을 비우고, 목록을 다시 받으면 없어졌거나 더는 고를 수 없는 줄을 선택에서 뺀다.
          글쓴이가 정해지지 않았으면(검수 대기 줄의 `author` 가 null) 목록 위에 안내 + 핫딜 설정 링크.
          좁은 화면에서는 딜가·상태·만든 때가 상품 아래 한 줄로 내려간다.
        - 서랍(`HotdealUrlDraftDrawer`): 줄을 누르면 연다. 고친 딜 칸은 초안마다 이 화면이 들고 있다가 서랍을 닫거나 다른 줄로 옮길 때 저장한다(`update` — 검수 대기만).
          게시됨은 [수정 저장](`savePost` → `editPost`)을 눌러야 실제 글에 저장한다 — 저장하지 않고 닫으면 고친 칸은 버리고 다음에 열 때 서버 값으로 다시 보인다.
          [게시]는 막지 않는다 — 누르면 칸 문제·빠진 체크를 칸 옆 빨간 글로 알리고 멈춘다(그 뒤로는 고칠 때마다 다시 본다). 하루 상한이면 안내하고 멈춘다.
          서버 칸 오류(`deal.*`)는 그 칸 아래(그 칸을 고치면 사라진다), 칸이 없는 것(`checks`·`boardId`·링크 판정 `deal.productUrl`)과 그 밖의 서버 오류(금칙어·게시판 제재 등)는 서랍 바닥 한 줄에 서버 문구 그대로.
          그 사이 처리됨·없어짐(`HOTDEAL_DRAFT_STATE_CHANGED`·`NOT_FOUND`)은 토스트 + 목록 다시 받기, 글쓴이 없음(화면이 아는 `author` null 이면 서버를 부르기 전에, 또는 `HOTDEAL_DRAFT_AUTHOR_UNAVAILABLE`)은 서랍 위 안내 + 설정 링크 + 토스트(문구만) + 서랍을 맨 위로.
          소개 「AI 초안」 꼬리표는 AI 가 쓴 소개 그대로일 때만(`aiBodies` — AI 초안의 서버 소개 또는 AI 다시 쓰기 결과와 같을 때).
          게시 성공 → 상태 「게시됨」 + 토스트(글 번호 — 「글 보기」는 서랍. 관리자 토스트에 행동 단추가 없다). [AI 다시 쓰기](소개가 비었으면 「AI 소개 쓰기」)는 소개만 새 문장(못 쓰면 토스트), [삭제]는 확인 뒤(되돌릴 수 없다).
        - 권한: 보기 `hotdeal.read`(메뉴), 만들기·게시·삭제·다시 시도 `hotdeal.manage`(없으면 입력 묶음 대신 읽기 전용 안내 · 서랍 단추 없음). 감추는 것은 편의이고 막는 것은 서버다.
    -->
    <div class="flex min-w-0 flex-col gap-4">
        <PageTitle :title="t('hotdealDraft.title')" :subtitle="t('hotdealDraft.subtitle')" />

        <!-- 주소 붙여 넣기 -->
        <AppGadget v-if="canManage" :title="t('hotdealDraft.inputTitle')">
            <!-- 넣는 방법 탭 — [주소·코드](주소 줄 + 파트너스 HTML 코드) · [페이지 소스](소스를 화면에서만 풀어 한 건). 게시판·단추 줄은 함께 쓴다 -->
            <Tabs :value="inputTab" class="mb-3 min-w-0" @update:value="(v: string | number) => (inputTab = v === 'source' ? 'source' : 'links')">
                <TabList :aria-label="t('hotdealDraft.inputTabs')">
                    <Tab value="links"><span class="inline-flex items-center gap-1.5"><i class="pi pi-link text-xs" aria-hidden="true" />{{ t('hotdealDraft.tabLinks') }}</span></Tab>
                    <Tab value="source"><span class="inline-flex items-center gap-1.5"><i class="pi pi-code text-xs" aria-hidden="true" />{{ t('hotdealDraft.tabSource') }}</span></Tab>
                </TabList>
            </Tabs>
            <form class="flex flex-col gap-3" novalidate @submit.prevent="submit(false)">
                <div v-if="inputTab === 'links'" class="flex flex-col gap-1">
                    <div class="flex items-baseline justify-between gap-2">
                        <label :for="`${uid}-urls`" class="text-sm font-medium">{{ t('hotdealDraft.urlsLabel') }}</label>
                        <span class="text-xs tabular-nums" :class="lines.tooMany ? 'text-red-600 dark:text-red-400' : 'text-muted-color'">{{ t('hotdealDraft.urlsCount', { n: lines.total, max: UtilHotdealUrlDraft.LINES_MAX }) }}</span>
                    </div>
                    <Textarea
                        :id="`${uid}-urls`"
                        v-model="urlsText"
                        rows="4"
                        auto-resize
                        fluid
                        spellcheck="false"
                        autocomplete="off"
                        inputmode="url"
                        :placeholder="t('hotdealDraft.urlsPlaceholder')"
                        :invalid="Boolean(urlsError)"
                        :aria-describedby="`${uid}-urls-msg`"
                        class="font-mono text-[13px]!"
                    />
                    <div :id="`${uid}-urls-msg`" class="flex flex-col gap-0.5 text-xs" aria-live="polite">
                        <p v-if="urlsError" role="alert" class="m-0 text-red-600 dark:text-red-400">{{ urlsError }}</p>
                        <p v-else-if="lines.duplicates > 0" class="m-0 text-amber-700 dark:text-amber-400">{{ t('hotdealDraft.urlsDuplicates', { n: lines.duplicates }) }}</p>
                        <p v-if="lines.ignoredLinks > 0" class="m-0 text-amber-700 dark:text-amber-400">{{ t('hotdealDraft.snippetsIgnored', { n: lines.ignoredLinks }) }}</p>
                        <!-- 파트너스 iframe 코드는 이름·그림이 없다 — 블로그형(`<a><img alt></a>`) 코드를 붙이라고 -->
                        <p v-if="lines.frameOnly > 0" class="m-0 text-amber-700 dark:text-amber-400">{{ t('hotdealDraft.snippetsFrameOnly') }}</p>
                        <!-- HTML 코드에서 풀어낸 건 — 이름만(외부 그림은 직접 보이지 않는다) -->
                        <p v-if="snippetsPreview" class="m-0 line-clamp-2 break-all"><i class="pi pi-code mr-1 text-[10px] text-muted-color" aria-hidden="true" />{{ snippetsPreview }}</p>
                        <p class="m-0 leading-relaxed text-muted-color">{{ t('hotdealDraft.urlsHelp', { max: UtilHotdealUrlDraft.LINES_MAX }) }}</p>
                        <p class="m-0 leading-relaxed text-muted-color">{{ t('hotdealDraft.urlsHelpHtml') }}</p>
                    </div>
                </div>
                <!-- 페이지 소스 — 수백 KB 가 들어온다: 높이 고정(자동 늘리기 없음)·줄바꿈 없음·글자 수만, 푸는 일은 입력이 멈춘 뒤 한 번(`onSourceInput`) -->
                <template v-else>
                    <div class="flex flex-col gap-1">
                        <div class="flex items-baseline justify-between gap-2">
                            <label :for="`${uid}-source`" class="text-sm font-medium">{{ t('hotdealDraft.sourceLabel') }}</label>
                            <span class="text-xs tabular-nums text-muted-color">{{ t('hotdealDraft.sourceChars', { n: sourceText.length.toLocaleString(locale) }) }}</span>
                        </div>
                        <Textarea
                            :id="`${uid}-source`"
                            :model-value="sourceText"
                            rows="6"
                            wrap="off"
                            fluid
                            spellcheck="false"
                            autocomplete="off"
                            :placeholder="t('hotdealDraft.sourcePlaceholder')"
                            :invalid="Boolean(sourceError)"
                            :aria-describedby="`${uid}-source-msg`"
                            class="resize-y font-mono text-[12px]!"
                            @update:model-value="onSourceInput"
                        />
                        <div :id="`${uid}-source-msg`" class="flex flex-col gap-1.5 text-xs" aria-live="polite">
                            <p v-if="sourceParsing" class="m-0 text-muted-color">{{ t('hotdealDraft.sourceReading') }}</p>
                            <p v-else-if="sourceError" role="alert" class="m-0 text-red-600 dark:text-red-400">{{ sourceError }}</p>
                            <!-- 풀린 결과 — 그림은 외부 주소라 직접 보이지 않는다(찾았는지만) -->
                            <div v-if="sourceParsed && !sourceParsing" class="flex flex-col gap-1 rounded-md border border-(--line) px-3 py-2">
                                <b class="text-[13px]">{{ t('hotdealDraft.sourcePreview') }}</b>
                                <dl class="m-0 grid grid-cols-[auto_minmax(0,1fr)] gap-x-3 gap-y-0.5">
                                    <dt class="text-muted-color">{{ t('hotdealDraft.field.titleLabel') }}</dt>
                                    <dd class="m-0 break-words">{{ sourceParsed.title ?? '—' }}</dd>
                                    <dt class="text-muted-color">{{ t('hotdealDraft.field.dealPriceLabel') }}</dt>
                                    <dd class="m-0 tabular-nums">{{ UtilHotdealMessages.won(t, locale, sourceParsed.dealPrice) }}</dd>
                                    <dt class="text-muted-color">{{ t('hotdealDraft.field.normalPriceLabel') }}</dt>
                                    <dd class="m-0 tabular-nums">{{ UtilHotdealMessages.won(t, locale, sourceParsed.normalPrice) }}</dd>
                                    <dt class="text-muted-color">{{ t('hotdealDraft.field.stockLabel') }}</dt>
                                    <dd class="m-0">{{ sourceParsed.stockState ? t(`hotdeal.stockState.${sourceParsed.stockState}`) : '—' }}</dd>
                                    <dt class="text-muted-color">{{ t('hotdealDraft.sourceHost') }}</dt>
                                    <dd class="m-0 break-all font-mono">{{ UtilHotdealPageSource.host(sourceParsed.productUrl) || '—' }}</dd>
                                    <dt class="text-muted-color">{{ t('hotdealDraft.sourceImage') }}</dt>
                                    <dd class="m-0">{{ sourceParsed.imageUrl ? t('hotdealDraft.sourceImageFound') : t('hotdealDraft.sourceImageNone') }}</dd>
                                </dl>
                                <p v-if="sourceWowHint" class="m-0 text-amber-700 dark:text-amber-400">{{ t('hotdealDraft.sourceCoupangWow') }}</p>
                            </div>
                            <p class="m-0 leading-relaxed text-muted-color">{{ t('hotdealDraft.sourceHelp') }}</p>
                        </div>
                    </div>
                    <div class="flex flex-col gap-1">
                        <label :for="`${uid}-partner`" class="text-sm font-medium">{{ t('hotdealDraft.partnerLabel') }}</label>
                        <InputText
                            :id="`${uid}-partner`"
                            :model-value="partnerLink"
                            inputmode="url"
                            autocomplete="off"
                            spellcheck="false"
                            :placeholder="t('hotdealDraft.partnerPlaceholder')"
                            :invalid="Boolean(partnerError)"
                            :aria-describedby="`${uid}-partner-msg`"
                            class="w-full max-w-2xl font-mono text-[13px]!"
                            @update:model-value="onPartnerInput"
                        />
                        <p v-if="partnerError" :id="`${uid}-partner-msg`" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ partnerError }}</p>
                        <p v-else :id="`${uid}-partner-msg`" class="m-0 text-xs text-muted-color">{{ t('hotdealDraft.partnerHelp') }}</p>
                    </div>
                </template>
                <div class="flex flex-wrap items-end gap-x-3 gap-y-2">
                    <div class="flex min-w-0 flex-1 basis-56 flex-col gap-1">
                        <label :for="`${uid}-board`" class="text-sm font-medium">{{ t('hotdealDraft.boardLabel') }}</label>
                        <Select
                            v-model="boardId"
                            :input-id="`${uid}-board`"
                            :options="boardOptions"
                            option-label="label"
                            option-value="value"
                            :loading="boardsLoading"
                            :invalid="Boolean(boardServerError)"
                            :aria-describedby="boardServerError ? `${uid}-board-msg` : undefined"
                            class="w-full sm:w-64"
                        />
                        <p v-if="boardServerError" :id="`${uid}-board-msg`" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ boardServerError }}</p>
                        <p v-if="boardsError" class="m-0 flex flex-wrap items-center gap-2 text-xs text-red-600 dark:text-red-400" role="alert">
                            {{ t('hotdealDraft.boardsFailed') }} {{ boardsError }}
                            <Button type="button" :label="t('common.retry')" size="small" severity="secondary" variant="text" @click="loadBoards" />
                        </p>
                    </div>
                    <!-- 기본 = [초안 만들기](AI 없이 — 소개는 비운다) · 보조 = [AI 초안 만들기](소개까지 AI). 같은 검사·같은 건수 -->
                    <div class="flex w-full flex-wrap gap-2 sm:w-auto">
                        <Button
                            v-tooltip.bottom="t('hotdealDraft.createAiHelp', { n: inputTab === 'source' ? 1 : lines.total })"
                            type="button"
                            icon="pi pi-sparkles"
                            :label="t('hotdealDraft.createAi')"
                            severity="secondary"
                            variant="outlined"
                            :disabled="!canSubmit"
                            :loading="creatingMode === 'ai'"
                            class="flex-1 sm:flex-none"
                            @click="submit(true)"
                        />
                        <Button
                            type="submit"
                            icon="pi pi-file-edit"
                            :label="inputTab === 'source' ? t('hotdealDraft.sourceCreate') : t('hotdealDraft.create', { n: lines.total })"
                            :disabled="!canSubmit"
                            :loading="creatingMode === 'plain'"
                            class="flex-1 sm:flex-none"
                        />
                    </div>
                </div>
            </form>
        </AppGadget>
        <p v-else class="m-0 flex items-center gap-1.5 text-xs text-muted-color"><i class="pi pi-lock" aria-hidden="true" />{{ t('hotdealDraft.readOnly') }}</p>

        <!-- 목록 -->
        <AppGadget :title="t('hotdealDraft.listTitle')">
            <template #title-extra>
                <Button v-tooltip.bottom="t('hotdealDraft.refresh')" type="button" icon="pi pi-refresh" size="small" severity="secondary" variant="text" rounded :aria-label="t('hotdealDraft.refresh')" :loading="refreshing" @click="load(true)" />
            </template>

            <div class="flex flex-col gap-3">
                <Message v-if="authorMissing" severity="warn" size="small" :closable="false" icon="pi pi-user">
                    <span class="flex flex-wrap items-center gap-x-2 gap-y-1">
                        <span>{{ t('hotdealDraft.authorMissing') }}</span>
                        <NuxtLink v-if="canManage" :to="UtilHotdealUrlDraft.SETTINGS_PATH" class="font-medium underline-offset-2 hover:underline focus-visible:outline-2 focus-visible:outline-primary">{{ t('hotdealDraft.authorSettingsLink') }}</NuxtLink>
                    </span>
                </Message>
                <div class="flex flex-wrap items-center justify-between gap-x-3 gap-y-2">
                    <SelectButton :model-value="tab" :options="tabOptions" option-label="label" option-value="value" :allow-empty="false" size="small" class="flex-wrap" :aria-label="t('hotdealDraft.listTitle')" @update:model-value="setTab" />
                    <p v-if="view" v-tooltip.top="t('hotdealDraft.todayHelp')" class="m-0 text-[13px] font-medium tabular-nums" :class="limitReached ? 'text-red-600 dark:text-red-400' : ''" aria-live="polite">
                        {{ t('hotdealDraft.todayCount', { n: view.todayPublished, max: view.dailyLimit }) }}
                    </p>
                </div>

                <div v-if="!view && !loadError" class="flex flex-col gap-2" role="status" :aria-label="t('common.loading')" aria-busy="true">
                    <Skeleton v-for="n in 4" :key="n" height="3.5rem" />
                </div>
                <ErrorState v-else-if="!view" :title="t('hotdealDraft.loadFailed')" :description="loadError?.message" retry :retrying="loading" @retry="load()" />
                <EmptyState v-else-if="items.length === 0" icon="pi pi-inbox" :title="t(`hotdealDraft.empty.${tab}`)" :description="tab === 'PENDING' && canManage ? t('hotdealDraft.emptyHint') : ''" />
                <div v-else class="min-w-0 overflow-hidden rounded-lg border border-(--line)">
                    <!-- 머리 줄 — 칸 이름은 넓은 화면만. 권한이 있으면 좁은 화면에도 전체 고르기 체크칸(지금 탭의 고를 수 있는 줄만, 일부 고름 표시)으로 남는다 -->
                    <div class="items-center gap-3 border-b border-(--line) bg-(--p-content-hover-background) px-3 py-2 text-xs font-medium text-muted-color" :class="canManage ? 'flex' : 'hidden sm:flex'">
                        <span v-if="canManage" class="flex w-5 shrink-0 items-center" data-url-draft-row>
                            <Checkbox
                                :input-id="`${uid}-select-all`"
                                binary
                                :model-value="allSelected"
                                :indeterminate="selection.length > 0 && !allSelected"
                                :disabled="selectableIds.length === 0 || acting !== null"
                                :aria-label="t('hotdealDraft.selectAll')"
                                @update:model-value="toggleAll"
                            />
                        </span>
                        <label v-if="canManage" :for="`${uid}-select-all`" class="cursor-pointer sm:hidden" data-url-draft-row>{{ t('hotdealDraft.selectAll') }}</label>
                        <span class="hidden w-10 shrink-0 sm:block" aria-hidden="true" />
                        <span class="hidden min-w-0 flex-1 sm:block" aria-hidden="true">{{ t('hotdealDraft.col.product') }}</span>
                        <span class="hidden w-28 shrink-0 text-right sm:block" aria-hidden="true">{{ t('hotdealDraft.col.price') }}</span>
                        <span class="hidden w-24 shrink-0 text-center sm:block" aria-hidden="true">{{ t('hotdealDraft.col.status') }}</span>
                        <span class="hidden w-20 shrink-0 text-right sm:block" aria-hidden="true">{{ t('hotdealDraft.col.createdAt') }}</span>
                        <!-- 줄 오른쪽 삭제 칸(단추 w-9 + 줄 오른쪽 여백 pr-2) 자리 -->
                        <span v-if="canManage" class="hidden w-11 shrink-0 sm:block" aria-hidden="true" />
                    </div>
                    <ul class="m-0 list-none divide-y divide-(--line) p-0" :aria-busy="loading">
                        <!-- 줄 = (권한 있으면) 왼쪽 체크칸 + 여는 단추 + 오른쪽 삭제 칸 — 단추 안에 단추를 넣지 않으려고 나란히 둔다 -->
                        <li v-for="d in items" :key="d.id" class="flex items-center transition-colors hover:bg-(--p-content-hover-background)" :class="[drawerOpen && openId === d.id ? 'bg-(--p-highlight-background)' : '', canManage ? 'pr-2' : '']">
                            <!-- 체크칸(검수 대기·실패만 — 만드는 중·게시됨은 자리만) — 줄을 열지 않게 클릭을 막고, 서랍의 바깥 누르기로도 보지 않는다(`data-url-draft-row`). 너비 = 왼쪽 여백 pl-3 + 체크칸 w-5(머리 줄과 맞춤) -->
                            <span v-if="canManage" class="flex w-8 shrink-0 items-center justify-end" data-url-draft-row @click.stop>
                                <Checkbox
                                    v-if="canDelete(d)"
                                    binary
                                    :model-value="selection.includes(d.id)"
                                    :disabled="acting !== null"
                                    :aria-label="t('hotdealDraft.selectRow', { title: d.deal.title || d.productHost })"
                                    @update:model-value="toggle(d.id)"
                                />
                            </span>
                            <button
                                type="button"
                                data-url-draft-row
                                class="flex min-w-0 flex-1 items-center gap-3 px-3 py-2.5 text-left focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary"
                                :aria-current="drawerOpen && openId === d.id ? 'true' : undefined"
                                @click="openDraft(d)"
                            >
                                <HotdealThumb :url="d.deal.image?.url ?? null" :alt="t('hotdealDraft.imageAlt', { title: d.deal.title || d.productHost })" />
                                <span class="flex min-w-0 flex-1 flex-col gap-0.5">
                                    <span class="flex min-w-0 items-center gap-1.5">
                                        <Tag v-if="d.affiliate" :value="t('hotdealDraft.affiliateTag')" severity="info" class="shrink-0 text-[11px]!" />
                                        <span class="min-w-0 truncate text-[13px] font-medium" :class="d.deal.title ? '' : 'font-mono text-xs text-muted-color'">{{ d.deal.title || d.sourceUrl }}</span>
                                    </span>
                                    <span class="truncate text-xs text-muted-color">{{ storeLine(d) }}</span>
                                    <span v-if="UtilHotdealUrlDraft.fetchFailed(d)" class="text-xs text-amber-700 dark:text-amber-400">{{ t(UtilHotdealUrlDraft.coupangFetchFailed(d) ? 'hotdealDraft.coupangFetchHint' : 'hotdealDraft.fetchFailedHint') }}</span>
                                    <!-- 좁은 화면 — 딜가 · 상태 · 만든 때 -->
                                    <span class="mt-1 flex flex-wrap items-center gap-x-2 gap-y-1 sm:hidden">
                                        <HotdealUrlDraftStatusTag :status="d.status" />
                                        <span v-if="priceMissing(d)" :class="PRICE_MISSING"><span class="chip-label">{{ t('hotdealDraft.priceMissing') }}</span></span>
                                        <b v-else-if="d.deal.dealPrice !== null" class="text-[13px] tabular-nums">{{ UtilHotdealMessages.won(t, locale, d.deal.dealPrice) }}</b>
                                        <time :datetime="d.createdAt" class="text-[11px] tabular-nums text-muted-color">{{ time.listLabel(d.createdAt) }}</time>
                                    </span>
                                </span>
                                <span class="hidden w-28 shrink-0 justify-end sm:flex">
                                    <span v-if="priceMissing(d)" :class="PRICE_MISSING"><span class="chip-label">{{ t('hotdealDraft.priceMissing') }}</span></span>
                                    <b v-else-if="d.deal.dealPrice !== null" class="text-[13px] tabular-nums">{{ UtilHotdealMessages.won(t, locale, d.deal.dealPrice) }}</b>
                                    <span v-else class="text-xs text-muted-color">—</span>
                                </span>
                                <span class="hidden w-24 shrink-0 justify-center sm:flex"><HotdealUrlDraftStatusTag :status="d.status" /></span>
                                <time :datetime="d.createdAt" :title="time.full(d.createdAt)" class="hidden w-20 shrink-0 text-right text-xs tabular-nums text-muted-color sm:block">{{ time.listLabel(d.createdAt) }}</time>
                            </button>
                            <!-- 삭제(검수 대기·실패만) — 줄을 열지 않게 클릭을 막고, 서랍의 바깥 누르기로도 보지 않는다(`data-url-draft-row`) -->
                            <span v-if="canManage" class="flex w-9 shrink-0 justify-center">
                                <Button
                                    v-if="canDelete(d)"
                                    v-tooltip.left="t('hotdealDraft.delete')"
                                    type="button"
                                    data-url-draft-row
                                    icon="pi pi-trash"
                                    size="small"
                                    severity="danger"
                                    variant="text"
                                    rounded
                                    :aria-label="t('hotdealDraft.deleteRowAria', { title: d.deal.title || d.productHost })"
                                    :disabled="acting !== null"
                                    :loading="deletingId === d.id"
                                    @click.stop="remove(d)"
                                />
                            </span>
                        </li>
                    </ul>
                </div>
                <!-- 목록은 최근 200건이고 탭 건수는 전체 — 덜 보이면 알린다 -->
                <p v-if="view && view.counts[tab] > items.length" class="m-0 text-xs text-muted-color">{{ t('hotdealDraft.listCapped', { n: items.length, total: view.counts[tab] }) }}</p>
            </div>
        </AppGadget>

        <!-- 일괄 줄 — 목록 아래, 화면 바닥에 붙는다(관리자 글 관리와 같은 모양). 서랍의 바깥 누르기로 보지 않는다(`data-url-draft-row`) -->
        <div
            v-if="canManage && selection.length > 0"
            class="sticky bottom-3 z-20 flex flex-wrap items-center gap-x-3 gap-y-2 rounded-lg border border-primary-200 bg-primary-50 px-3 py-2 shadow-lg dark:border-primary-800 dark:bg-primary-950"
            role="region"
            :aria-label="t('hotdealDraft.bulkRegion')"
            data-url-draft-row
        >
            <b class="text-sm">{{ t('hotdealDraft.selected', { n: selection.length }) }}</b>
            <!-- 한 번에 지울 수 있는 수를 넘었다 — 막지 않고 알린다(누르면 토스트) -->
            <span v-if="overBulkMax" class="min-w-0 flex-1 basis-48 text-xs text-amber-700 dark:text-amber-400" aria-live="polite">{{ t('hotdealDraft.bulkMaxHint', { max: UtilHotdealUrlDraft.BULK_MAX }) }}</span>
            <span class="ml-auto flex flex-wrap gap-2">
                <Button type="button" icon="pi pi-trash" :label="t('hotdealDraft.bulkDelete', { n: selection.length })" size="small" severity="danger" :disabled="acting !== null" :loading="acting === 'bulk'" @click="removeSelected" />
                <Button type="button" :label="t('hotdealDraft.bulkClear')" size="small" severity="secondary" variant="outlined" :disabled="acting !== null" @click="selection = []" />
            </span>
        </div>

        <HotdealUrlDraftDrawer
            ref="drawer"
            v-model:visible="drawerOpen"
            v-model:form="drawerForm"
            v-model:checks="drawerChecks"
            :draft="openDraftRow"
            :errors="errors"
            :form-error="formError"
            :author-notice="authorNotice"
            :settings-link="canManage"
            :prefixes="prefixesOf(openDraftRow)"
            :discount-warn-percent="view?.discountWarnPercent ?? 90"
            :auto-expire-days="view?.autoExpireDays ?? 30"
            :limit-reached="limitReached"
            :daily-limit="view?.dailyLimit ?? UtilHotdealUrlDraft.DAILY_LIMIT_DEFAULT"
            :can-manage="canManage"
            :busy="acting !== null || linkSaving"
            :publishing="acting === 'publish'"
            :rewriting="acting === 'rewrite'"
            :deleting="acting === 'delete' && deletingId === openId"
            :retrying="acting === 'retry'"
            :uploading="uploading"
            :upload-error="uploadError"
            :has-prev="neighbors.prev !== null"
            :has-next="neighbors.next !== null"
            :body-by-ai="bodyByAi"
            :link-saving="linkSaving"
            :link-error="linkError"
            :saving-post="acting === 'savePost'"
            :post-dirty="postDirty"
            @publish="publish"
            @save-post="savePost()"
            @delete="openDraftRow && remove(openDraftRow)"
            @retry="retry"
            @rewrite="rewrite"
            @pick-image="uploadImage"
            @relink="relink"
            @prev="neighbors.prev && openDraft(neighbors.prev)"
            @next="neighbors.next && openDraft(neighbors.next)"
            @closed="onDrawerClosed"
        />
    </div>
</template>

<script setup lang="ts">
import type { ApiError } from '~/composables/common/useApiClient';
import type { UrlDraft, UrlDraftBoardOption, UrlDraftChecks, UrlDraftListView, UrlDraftPrefix, UrlDraftSnippet, UrlDraftTab } from '~/composables/hotdeal/api/useHotdealUrlDraftApi.types';
import UtilHotdealMessages from '~/utils/util-hotdeal-messages';
import UtilHotdealPageSource, { type PageSourceProduct } from '~/utils/util-hotdeal-page-source';
import UtilHotdealUrlDraft, { type DraftDealForm, type DraftField } from '~/utils/util-hotdeal-url-draft';
import UtilHotdealUrlDraftMessages from '~/utils/util-hotdeal-url-draft-messages';

const { t, locale } = useI18n();
useSeoMeta({ title: () => t('hotdealDraft.title') });

const api = useHotdealUrlDraftApi();
const toast = useAppToast();
const errorOf = useApiErrorOf();
const time = useDisplayTime();
const { confirm } = useConfirmDialog();
const { localizedName } = useLocalizedName();
const perm = useHotdealPermission();
const canManage = perm.canManage;
const uid = useId();

/** 딜가를 못 읽은 줄 — 경고색 알약(가운데 맞춤 규칙 components.md 2-4) */
const PRICE_MISSING = 'inline-flex items-center justify-center rounded px-1.5 py-1 text-[11px] font-semibold leading-none bg-amber-100 text-amber-800 dark:bg-amber-900/50 dark:text-amber-200';

/* ── 게시판 ── */

const boards = ref<UrlDraftBoardOption[]>([]);
const boardsLoading = ref(false);
const boardsError = ref('');
const boardId = ref('');
const boardOptions = computed(() => boards.value.map((b) => ({ value: b.id, label: localizedName(b.name, b.nameEn) })));

async function loadBoards(): Promise<void> {
    boardsLoading.value = true;
    boardsError.value = '';
    try {
        boards.value = await api.boards();
        if (!boards.value.some((b) => b.id === boardId.value)) boardId.value = boards.value[0]?.id ?? '';
    } catch (e) {
        boardsError.value = errorOf(e).message;
    } finally {
        boardsLoading.value = false;
    }
}

function prefixesOf(draft: UrlDraft | null): UrlDraftPrefix[] {
    return draft ? (boards.value.find((b) => b.id === draft.board.id)?.prefixes ?? []) : [];
}

/* ── 주소 붙여 넣기 ── */

const urlsText = ref('');
/** 주소 줄 + HTML 코드(쿠팡 파트너스 「블로그형」 — `<a href><img alt src></a>`)를 보낼 건으로 푼다 */
const lines = computed(() => UtilHotdealUrlDraft.checkLines(urlsText.value));
const snippetsPreview = computed(() => UtilHotdealUrlDraftMessages.snippetsPreview(t, lines.value.snippets));
/** 만들기 서버 칸 오류(`urls`·`urls[i]`·`snippets[i].*`·`boardId`) — 보낸 그 글자·게시판인 동안만 보인다(고치면 사라진다) */
const createRejected = ref<{ text: string; boardId: string; urls: string; board: string } | null>(null);
const urlsError = computed(() => UtilHotdealUrlDraftMessages.linesError(t, lines.value) || (createRejected.value?.text === urlsText.value ? createRejected.value.urls : ''));
const boardServerError = computed(() => (createRejected.value?.boardId === boardId.value ? createRejected.value.board : ''));
/** 만드는 중인 단추 — 기본 [초안 만들기](AI 없이) · [AI 초안 만들기] */
const creatingMode = ref<'plain' | 'ai' | null>(null);
const canCreate = computed(() => canManage.value && creatingMode.value === null && lines.value.total > 0 && !urlsError.value && Boolean(boardId.value));

/** 초안 만들기 — `ai` 면 서버가 소개까지 AI 로 쓴다, 아니면 소개는 비운다(운영자가 쓰거나 서랍의 [AI 소개 쓰기]) */
async function create(ai: boolean): Promise<void> {
    if (!canCreate.value) return;
    creatingMode.value = ai ? 'ai' : 'plain';
    const sent = [...lines.value.urls];
    const sentSnippets = lines.value.snippets.map((s) => ({ url: s.url, title: s.title, imageUrl: s.imageUrl }));
    try {
        // HTML 코드가 없으면 `snippets` 를 보내지 않는다
        const made = await api.create({ urls: sent, ...(sentSnippets.length ? { snippets: sentSnippets } : {}), boardId: boardId.value, ai });
        urlsText.value = '';
        createRejected.value = null;
        setTab('PENDING');
        toast.success(t('hotdealDraft.created', { n: made.length }), 4000);
        await load(true);
    } catch (e) {
        const error = errorOf(e);
        const fields = error.code === 'VALIDATION' ? (error.fields ?? {}) : {};
        const urls = UtilHotdealUrlDraftMessages.createUrlsError(t, fields, sent, sentSnippets, urlsText.value);
        const board = fields.boardId ?? '';
        if (urls || board) createRejected.value = { text: urlsText.value, boardId: boardId.value, urls, board };
        else toast.error(t('hotdealDraft.createFailed', { reason: error.message }), 8000);
        // 고른 게시판이 그 사이 꺼졌을 수 있다 — 목록을 다시 받는다
        if (board) void loadBoards();
    } finally {
        creatingMode.value = null;
    }
}

/* ── 페이지 소스(계약 「페이지 소스로 만들기」) ── */

/** 넣는 방법 탭 — 게시판·단추 줄은 함께 쓴다 */
const inputTab = ref<'links' | 'source'>('links');
/**
 * 붙여 넣은 소스 — 수백 KB 라 깊은 반응형으로 두지 않는다. 운영자 계정 정보가 섞여 있어 서버로 보내지도 저장하지도 않고,
 * 만들기에 성공하면·화면을 떠나면 비운다(풀어낸 칸만 `snippets` 한 건으로 보낸다).
 */
const sourceText = shallowRef('');
const sourceParsed = shallowRef<PageSourceProduct | null>(null);
/** 입력이 멈추기를 기다리는 중(이때는 막는 문구·미리 보기를 보이지 않는다) */
const sourceParsing = ref(false);
const SOURCE_PARSE_MS = 250;
let sourceTimer: ReturnType<typeof setTimeout> | null = null;
const partnerLink = ref('');
const partnerTrimmed = computed(() => partnerLink.value.trim());
/** 만들기 서버 칸 오류 — 소스 칸 아래(`snippets…`) · 파트너스 링크 아래(그 링크로 보낸 `snippets[0].url`). 그 칸을 고치면 지운다 */
const sourceRejected = ref<{ source: string; partner: string } | null>(null);

function clearSourceTimer(): void {
    if (sourceTimer) clearTimeout(sourceTimer);
    sourceTimer = null;
}

/** 소스 입력 — 멈춘 뒤 한 번만 푼다(붙여 넣기 한 번이면 한 번) */
function onSourceInput(value: string | undefined): void {
    sourceText.value = value ?? '';
    if (sourceRejected.value?.source) sourceRejected.value = { ...sourceRejected.value, source: '' };
    clearSourceTimer();
    if (!sourceText.value.trim()) {
        sourceParsed.value = null;
        sourceParsing.value = false;
        return;
    }
    sourceParsing.value = true;
    sourceTimer = setTimeout(() => {
        sourceTimer = null;
        sourceParsed.value = UtilHotdealPageSource.parse(sourceText.value);
        sourceParsing.value = false;
    }, SOURCE_PARSE_MS);
}

function onPartnerInput(value: string | undefined): void {
    partnerLink.value = value ?? '';
    if (sourceRejected.value?.partner) sourceRejected.value = { ...sourceRejected.value, partner: '' };
}

/** 소스·풀린 값을 메모리에서 지운다 */
function clearSource(): void {
    clearSourceTimer();
    sourceText.value = '';
    sourceParsed.value = null;
    sourceParsing.value = false;
}

/** 보낼 주소 — 파트너스 링크가 있으면 그것, 없으면 소스의 상품 주소 */
const sourceUrl = computed(() => partnerTrimmed.value || sourceParsed.value?.productUrl || '');
const partnerError = computed(() => (partnerTrimmed.value && !UtilHotdealUrlDraft.isHttpUrl(partnerTrimmed.value) ? t('hotdealDraft.partnerInvalid') : (sourceRejected.value?.partner ?? '')));
/** 소스 칸 아래 막는 글 — 아무것도 못 찾음 · 보낼 주소 없음 · 서버 칸 오류 */
const sourceError = computed(() => {
    if (!sourceText.value.trim() || sourceParsing.value) return '';
    if (!sourceParsed.value) return t('hotdealDraft.sourceNotFound');
    if (!sourceUrl.value) return t('hotdealDraft.sourceUrlMissing');
    return sourceRejected.value?.source ?? '';
});
/** 쿠팡 소스·링크 — 가격이 채워졌으면 와우 회원가 안내(쿠팡만의 사정 — 나머지 안내는 몰을 가리지 않는다) */
const sourceCoupang = computed(() => Boolean(sourceParsed.value) && (UtilHotdealPageSource.isCoupang(sourceParsed.value?.productUrl) || UtilHotdealPageSource.isCoupang(partnerTrimmed.value)));
const sourceWowHint = computed(() => sourceCoupang.value && (sourceParsed.value?.dealPrice != null || sourceParsed.value?.normalPrice != null));
const canCreateSource = computed(() => canManage.value && creatingMode.value === null && !sourceParsing.value && Boolean(sourceParsed.value) && Boolean(sourceUrl.value) && !sourceError.value && !partnerError.value && Boolean(boardId.value));

const canSubmit = computed(() => (inputTab.value === 'source' ? canCreateSource.value : canCreate.value));
function submit(ai: boolean): void {
    void (inputTab.value === 'source' ? createFromSource(ai) : create(ai));
}

/** 페이지 소스로 초안 한 건 — 풀어낸 칸만 `snippets` 한 건으로(원본 소스는 보내지 않는다). 성공하면 소스·파트너스 링크를 비운다 */
async function createFromSource(ai: boolean): Promise<void> {
    const found = sourceParsed.value;
    if (!canCreateSource.value || !found) return;
    creatingMode.value = ai ? 'ai' : 'plain';
    const viaPartner = Boolean(partnerTrimmed.value);
    const snippet: UrlDraftSnippet = {
        url: sourceUrl.value,
        title: found.title,
        imageUrl: found.imageUrl,
        dealPrice: found.dealPrice,
        normalPrice: found.normalPrice,
        stockState: found.stockState,
    };
    try {
        const made = await api.create({ urls: [], snippets: [snippet], boardId: boardId.value, ai });
        clearSource();
        partnerLink.value = '';
        sourceRejected.value = null;
        createRejected.value = null;
        setTab('PENDING');
        toast.success(t('hotdealDraft.created', { n: made.length }), 4000);
        await load(true);
    } catch (e) {
        const error = errorOf(e);
        const fields = error.code === 'VALIDATION' ? (error.fields ?? {}) : {};
        const partner = viaPartner ? (fields['snippets[0].url'] ?? '') : '';
        const source = Object.entries(fields)
            .filter(([path]) => path !== 'boardId' && !(viaPartner && path === 'snippets[0].url'))
            .map(([, message]) => message)
            .join(' ');
        const board = fields.boardId ?? '';
        if (source || partner) sourceRejected.value = { source, partner };
        if (board) createRejected.value = { text: urlsText.value, boardId: boardId.value, urls: '', board };
        if (!source && !partner && !board) toast.error(t('hotdealDraft.createFailed', { reason: error.message }), 8000);
        if (board) void loadBoards();
    } finally {
        creatingMode.value = null;
    }
}

/* ── 목록 ── */

const view = ref<UrlDraftListView | null>(null);
const loading = ref(false);
const refreshing = ref(false);
const loadError = ref<ApiError | null>(null);
const tab = ref<UrlDraftTab>('PENDING');

const items = computed(() => (view.value?.items ?? []).filter((d) => UtilHotdealUrlDraft.tabOf(d) === tab.value));
const tabOptions = computed(() => UtilHotdealUrlDraft.TABS.map((value) => ({ value, label: view.value ? t('hotdealDraft.tabCount', { name: t(`hotdealDraft.tab.${value}`), n: view.value.counts[value] }) : t(`hotdealDraft.tab.${value}`) })));
const limitReached = computed(() => !!view.value && view.value.todayPublished >= view.value.dailyLimit);
/** 글쓴이가 정해지지 않았다 — 게시되지 않은 줄의 `author` 는 지금 설정의 글쓴이라 null 이면 설정이 비었다 */
const authorMissing = computed(() => view.value?.items.some((d) => d.status !== 'PUBLISHED' && d.author === null) ?? false);

/* ── 여러 개 고르기(관리자 글 관리 `/posts` 와 같은 방식) ── */

/** 고른 초안 ID — 지금 탭의 검수 대기·실패 줄만(권한 `hotdeal.manage`) */
const selection = ref<string[]>([]);
const selectableIds = computed(() => (canManage.value ? items.value.filter((d) => canDelete(d)).map((d) => d.id) : []));
const allSelected = computed(() => selectableIds.value.length > 0 && selectableIds.value.every((id) => selection.value.includes(id)));
/** 한 번에 지울 수 있는 수를 넘게 골랐다 — 고르기는 막지 않고, 단추 옆 안내 + 누를 때 알림 */
const overBulkMax = computed(() => selection.value.length > UtilHotdealUrlDraft.BULK_MAX);

function toggle(id: string): void {
    if (selection.value.includes(id)) selection.value = selection.value.filter((x) => x !== id);
    else if (selectableIds.value.includes(id)) selection.value = [...selection.value, id];
}
function toggleAll(): void {
    selection.value = allSelected.value ? [] : [...selectableIds.value];
}
function pruneSelection(): void {
    const keep = new Set(selectableIds.value);
    if (selection.value.some((id) => !keep.has(id))) selection.value = selection.value.filter((id) => keep.has(id));
}

/** 탭을 바꾸면 선택을 비운다(고른 줄은 지금 탭 안에서만) */
function setTab(value: UrlDraftTab): void {
    if (tab.value !== value) selection.value = [];
    tab.value = value;
}

function storeLine(d: UrlDraft): string {
    const hosts = d.finalHost && d.finalHost !== d.productHost ? `${d.productHost} → ${d.finalHost}` : d.productHost;
    return d.deal.storeName ? `${d.deal.storeName} · ${hosts}` : hosts;
}

function priceMissing(d: UrlDraft): boolean {
    return d.status === 'PENDING' && d.deal.dealPrice === null;
}

let seq = 0;
async function load(silent = false): Promise<void> {
    const mine = ++seq;
    loading.value = true;
    refreshing.value = silent;
    if (!silent) loadError.value = null;
    try {
        const found = await api.list();
        if (mine !== seq) return;
        view.value = found;
        loadError.value = null;
        // 없어졌거나 더는 고를 수 없는 줄(만드는 중·게시됨으로 바뀜)은 선택에서 뺀다
        pruneSelection();
        const open = openDraftRow.value;
        if (open) ensureForm(open);
    } catch (e) {
        if (mine !== seq) return;
        const error = errorOf(e);
        if (view.value) toast.error(t('hotdealDraft.refreshFailed', { reason: error.message }), 8000);
        else loadError.value = error;
    } finally {
        if (mine === seq) {
            loading.value = false;
            refreshing.value = false;
        }
    }
}

/** 받은 줄 하나를 목록에서 바꾼다(다시 받기 전에 바로 보이게) */
function replaceRow(row: UrlDraft): void {
    if (!view.value) return;
    view.value = { ...view.value, items: view.value.items.map((d) => (d.id === row.id ? row : d)) };
}

// 만드는 중이 있는 동안 목록을 다시 받는다 — 서버가 커밋 뒤 비동기로 주소를 읽고 AI 소개를 쓴다(몇 초, 놓친 줄은 서버가 15초마다 다시 집는다)
const POLL_MS = 2500;
const hasGenerating = computed(() => view.value?.items.some((d) => d.status === 'GENERATING') ?? false);
let poll: ReturnType<typeof setInterval> | null = null;
function stopPoll(): void {
    if (poll) clearInterval(poll);
    poll = null;
}
watch(hasGenerating, (on) => {
    stopPoll();
    if (on) poll = setInterval(() => void load(true), POLL_MS);
});
onBeforeUnmount(() => {
    seq++;
    stopPoll();
    // 붙여 넣은 소스(운영자 계정 정보가 섞여 있다)를 메모리에 남기지 않는다
    clearSource();
});

onMounted(() => {
    void loadBoards();
    void load();
});

/* ── 서랍 ── */

const drawerOpen = ref(false);
const openId = ref<string | null>(null);
/** 초안마다 고치는 딜 칸 · 마지막으로 저장된 칸(고친 것이 있는지) · 게시 전 확인 */
const forms = ref<Record<string, DraftDealForm>>({});
const savedForms = ref<Record<string, DraftDealForm>>({});
const checksById = ref<Record<string, UrlDraftChecks>>({});
/**
 * 초안마다 AI 가 마지막으로 쓴 소개 — [AI 초안 만들기]로 만든 초안의 서버 소개(칸을 처음 만들 때) 또는 [AI 다시 쓰기·AI 소개 쓰기] 결과.
 * 지금 소개가 이 글 그대로면 「AI 초안」 꼬리표·안내를 보인다(운영자가 고치면 사라진다).
 */
const aiBodies = ref<Record<string, string>>({});
const bodyByAi = computed(() => {
    const id = openId.value;
    const body = drawerForm.value?.body ?? '';
    return Boolean(id) && body.trim() !== '' && aiBodies.value[id ?? ''] === body;
});
/** [게시]를 한 번 누른 뒤로는 고칠 때마다 칸 문제를 다시 본다 */
const triedPublish = ref(false);
/** 칸 문제로 [게시]가 멈춘 상태 — 바닥 한 줄을 남은 문제 수로 고쳐 쓴다 */
const blocked = ref(false);
/** 칸 문제 — 화면 검사(`clientErrors`)와 게시·고치기의 서버 칸 오류(`serverErrors` — 그 칸을 고치면 지운다). 같은 칸이면 서버 문구 */
const clientErrors = ref<Partial<Record<DraftField, string>>>({});
const serverErrors = ref<Partial<Record<DraftField, string>>>({});
const errors = computed<Partial<Record<DraftField, string>>>(() => ({ ...clientErrors.value, ...serverErrors.value }));
const formError = ref('');
/** 게시가 글쓴이 없음(`409 HOTDEAL_DRAFT_AUTHOR_UNAVAILABLE`)으로 막힌 초안과 서버 문구 */
const authorRejected = ref<{ id: string; message: string } | null>(null);
const acting = ref<'publish' | 'savePost' | 'delete' | 'retry' | 'rewrite' | 'bulk' | null>(null);
/** 지우는 중인 초안(목록 줄 단추·서랍 단추의 도는 표시) */
const deletingId = ref<string | null>(null);
const uploading = ref(false);
const uploadError = ref('');
/** 서랍의 링크 바꾸기 — 도는 표시 · 칸 문제(서버 `fields.url` 또는 실패 문구) */
const linkSaving = ref(false);
const linkError = ref('');

const openDraftRow = computed(() => (openId.value ? (view.value?.items.find((d) => d.id === openId.value) ?? null) : null));
const neighbors = computed(() => {
    const list = items.value;
    const i = list.findIndex((d) => d.id === openId.value);
    return { prev: i > 0 ? (list[i - 1] ?? null) : null, next: i >= 0 && i < list.length - 1 ? (list[i + 1] ?? null) : null };
});

/** 서랍 위 글쓴이 안내 — 게시가 409 로 막혔으면 서버 문구, 아니면 검수 대기인데 글쓴이가 비었을 때 */
const authorNotice = computed(() => {
    const row = openDraftRow.value;
    if (!row || row.status !== 'PENDING') return '';
    if (authorRejected.value?.id === row.id) return authorRejected.value.message;
    return row.author === null ? t('hotdealDraft.authorMissing') : '';
});

const NO_CHECKS: UrlDraftChecks = { lowestPrice: false, finalPrice: false, endsAt: false };
/** 게시한 글 고치기는 게시 전 확인 셋을 보지 않는다(이미 게시하며 확인했다) */
const ALL_CHECKS: UrlDraftChecks = { lowestPrice: true, finalPrice: true, endsAt: true };
const editingPost = computed(() => openDraftRow.value?.status === 'PUBLISHED');
/** 게시됨 서랍에서 딜 칸을 고쳤다 — [수정 저장]을 연다 */
const postDirty = computed(() => {
    const id = openId.value;
    const form = id ? forms.value[id] : undefined;
    const saved = id ? savedForms.value[id] : undefined;
    if (!editingPost.value || !form || !saved) return false;
    return !UtilHotdealUrlDraft.sameDeal(form, saved);
});

const drawerForm = computed<DraftDealForm | null>({
    get: () => (openId.value ? (forms.value[openId.value] ?? null) : null),
    set: (value) => {
        if (!openId.value || !value) return;
        const before = forms.value[openId.value];
        forms.value = { ...forms.value, [openId.value]: value };
        if (before) clearServerErrors(UtilHotdealUrlDraft.changedFields(before, value));
        revalidate();
    },
});

/** 고친 칸의 서버 칸 오류를 지운다 */
function clearServerErrors(names: readonly DraftField[]): void {
    if (!names.some((name) => serverErrors.value[name])) return;
    const next = { ...serverErrors.value };
    for (const name of names) delete next[name];
    serverErrors.value = next;
}
const drawerChecks = computed<UrlDraftChecks>({
    get: () => (openId.value ? (checksById.value[openId.value] ?? NO_CHECKS) : NO_CHECKS),
    set: (value) => {
        if (!openId.value) return;
        checksById.value = { ...checksById.value, [openId.value]: { ...value } };
        revalidate();
    },
});

/** 칸 값이 아직 없으면 서버 값으로 만든다(만드는 중·실패는 칸이 없다). 게시됨은 늘 서버 값 */
function ensureForm(d: UrlDraft): void {
    if (d.status === 'GENERATING' || d.status === 'FAILED') return;
    if (d.status === 'PENDING' && forms.value[d.id]) return;
    const form = UtilHotdealUrlDraft.toForm(d.deal);
    forms.value = { ...forms.value, [d.id]: form };
    // AI 초안으로 만든 초안의 소개는 AI 가 쓴 글이다(AI 가 실패해 비었으면 아님)
    if (d.useAi && form.body.trim()) aiBodies.value = { ...aiBodies.value, [d.id]: form.body };
    savedForms.value = { ...savedForms.value, [d.id]: UtilHotdealUrlDraft.toForm(d.deal) };
}

function resetDrawerState(): void {
    triedPublish.value = false;
    blocked.value = false;
    clientErrors.value = {};
    serverErrors.value = {};
    formError.value = '';
    authorRejected.value = null;
    uploadError.value = '';
    linkError.value = '';
}

function openDraft(d: UrlDraft): void {
    if (openId.value && openId.value !== d.id) void saveIfDirty(openId.value);
    if (openId.value !== d.id) resetDrawerState();
    ensureForm(d);
    openId.value = d.id;
    drawerOpen.value = true;
}

function onDrawerClosed(): void {
    if (drawerOpen.value) return;
    if (openId.value) void saveIfDirty(openId.value);
    openId.value = null;
    resetDrawerState();
}

/** 고친 칸이 있으면 저장(검수 대기만) — 서랍을 닫거나 다른 줄로 옮길 때 */
async function saveIfDirty(id: string): Promise<void> {
    const row = view.value?.items.find((d) => d.id === id);
    const form = forms.value[id];
    const saved = savedForms.value[id];
    if (!row || row.status !== 'PENDING' || !form || !saved || UtilHotdealUrlDraft.sameDeal(form, saved)) return;
    const snapshot = UtilHotdealUrlDraft.toForm(UtilHotdealUrlDraft.toDeal(form));
    try {
        const updated = await api.update(id, UtilHotdealUrlDraft.toDeal(form));
        savedForms.value = { ...savedForms.value, [id]: snapshot };
        replaceRow(updated);
    } catch (e) {
        const error = errorOf(e);
        // 서랍은 이미 닫혔거나 다른 초안이다 — 칸 오류(`deal.*`)는 칸 이름을 붙여 토스트로
        const reason = error.code === 'VALIDATION' && error.fields ? UtilHotdealUrlDraftMessages.serverFieldsLine(t, UtilHotdealUrlDraft.splitServerFields(error.fields)) || error.message : error.message;
        toast.error(t('hotdealDraft.saveFailed', { reason }), 8000);
        if (STALE_CODES.has(error.code)) void load(true);
    }
}

function problemsNow(): Partial<Record<DraftField, string>> {
    const form = drawerForm.value;
    if (!form) return {};
    const warn = view.value?.discountWarnPercent ?? 90;
    return UtilHotdealUrlDraftMessages.problems(t, UtilHotdealUrlDraft.problems(form, editingPost.value ? ALL_CHECKS : drawerChecks.value, warn), warn);
}

function revalidate(): void {
    if (!triedPublish.value) return;
    clientErrors.value = problemsNow();
    if (!blocked.value) return;
    const n = Object.keys(errors.value).length;
    formError.value = n > 0 ? blockedLine(n) : '';
    blocked.value = n > 0;
}

/** 칸 문제로 멈췄을 때 바닥 한 줄 — 게시 전이면 「게시 전에」, 게시한 글 고치기면 「저장하기 전에」 */
function blockedLine(n: number): string {
    return editingPost.value ? t('hotdealDraft.editBlocked', { n }) : t('hotdealDraft.publishBlocked', { n });
}

const drawer = useTemplateRef<{ scrollToTop: () => Promise<void> }>('drawer');

/**
 * [게시]가 글쓴이 없음으로 멈췄다 — 목록 위·서랍 위 안내만으로는 눈에 띄지 않아 토스트로도 알리고(관리자 토스트에는 링크 단추가 없어 문구만),
 * 서랍을 맨 위로 올려 안내·설정 링크를 보인다. 토스트에 경고 톤이 없어 눈에 띄는 오류 톤을 쓴다.
 */
function warnAuthorMissing(): void {
    toast.error(t('hotdealDraft.authorMissing'), 8000);
    void drawer.value?.scrollToTop();
}

/** 그 사이 다른 운영자가 처리했거나 초안이 없어졌다 — 알리고 새로 받는다 */
const STALE_CODES = new Set(['HOTDEAL_DRAFT_STATE_CHANGED', 'HOTDEAL_DRAFT_NOT_FOUND']);

async function publish(): Promise<void> {
    const row = openDraftRow.value;
    const form = drawerForm.value;
    if (!row || !form || acting.value || !canManage.value) return;
    triedPublish.value = true;
    formError.value = '';
    authorRejected.value = null;
    serverErrors.value = {};
    clientErrors.value = problemsNow();
    const n = Object.keys(errors.value).length;
    blocked.value = n > 0;
    if (n > 0) formError.value = t('hotdealDraft.publishBlocked', { n });
    // 글쓴이가 없으면(화면이 이미 안다) 서버를 부르지 않고 알린다 — 칸 문제가 있으면 그것도 위에서 함께 표시
    if (row.author === null) {
        warnAuthorMissing();
        return;
    }
    if (n > 0) return;
    if (limitReached.value) {
        formError.value = t('hotdealDraft.limitReached', { max: view.value?.dailyLimit ?? UtilHotdealUrlDraft.DAILY_LIMIT_DEFAULT });
        return;
    }
    acting.value = 'publish';
    try {
        const result = await api.publish(row.id, { deal: UtilHotdealUrlDraft.toDeal(form), checks: { ...drawerChecks.value } });
        replaceRow(result.draft);
        if (view.value) view.value = { ...view.value, todayPublished: result.todayPublished };
        forms.value = { ...forms.value, [row.id]: UtilHotdealUrlDraft.toForm(result.draft.deal) };
        savedForms.value = { ...savedForms.value, [row.id]: UtilHotdealUrlDraft.toForm(result.draft.deal) };
        resetDrawerState();
        const postId = result.draft.published?.postId ?? '';
        toast.success(result.draft.published?.publicUrl ? t('hotdealDraft.published', { postId }) : t('hotdealDraft.publishedNoLink', { postId }), 6000);
        void load(true);
    } catch (e) {
        const error = errorOf(e);
        if (STALE_CODES.has(error.code)) {
            toast.error(t('hotdealDraft.actionFailed', { reason: error.message }), 8000);
            void load(true);
        } else if (error.code === 'HOTDEAL_DRAFT_AUTHOR_UNAVAILABLE') {
            authorRejected.value = { id: row.id, message: error.message };
            warnAuthorMissing();
        } else if (error.code === 'VALIDATION' && error.fields) {
            // `deal.*` 은 그 칸 아래, 칸이 없는 것(`checks`·`boardId`·`deal.productUrl` 등)은 바닥 한 줄
            const split = UtilHotdealUrlDraft.splitServerFields(error.fields);
            serverErrors.value = split.fields;
            blocked.value = split.loose.length === 0 && Object.keys(split.fields).length > 0;
            formError.value = split.loose.length ? split.loose.join(' ') : error.message;
        } else {
            formError.value = error.message;
            if (error.code === 'HOTDEAL_DRAFT_DAILY_LIMIT') void load(true);
        }
    } finally {
        acting.value = null;
    }
}

/** 지울 수 있는 줄 — 검수 대기·실패(만드는 중은 서버가 쓰는 중, 게시됨은 기록으로 남긴다) */
function canDelete(d: UrlDraft): boolean {
    return canManage.value && (d.status === 'PENDING' || d.status === 'FAILED');
}

/** 지운 줄들을 목록·탭 건수·선택·초안별 칸에서 뺀다 — 그 초안 서랍이 열려 있으면 닫는다(목록에 없으니 닫을 때 저장하지 않는다) */
function dropRows(ids: readonly string[]): void {
    const gone = new Set(ids);
    if (gone.size === 0) return;
    if (view.value) {
        const counts = { ...view.value.counts };
        for (const d of view.value.items) {
            if (!gone.has(d.id)) continue;
            const tabKey = UtilHotdealUrlDraft.tabOf(d);
            counts[tabKey] = Math.max(0, counts[tabKey] - 1);
        }
        view.value = { ...view.value, items: view.value.items.filter((d) => !gone.has(d.id)), counts };
    }
    const without = <T>(record: Record<string, T>): Record<string, T> => Object.fromEntries(Object.entries(record).filter(([id]) => !gone.has(id)));
    forms.value = without(forms.value);
    savedForms.value = without(savedForms.value);
    checksById.value = without(checksById.value);
    aiBodies.value = without(aiBodies.value);
    if (selection.value.some((id) => gone.has(id))) selection.value = selection.value.filter((id) => !gone.has(id));
    if (openId.value && gone.has(openId.value)) drawerOpen.value = false;
}

/** 삭제 — 목록 줄 휴지통 단추와 서랍 [삭제]가 같이 쓴다. 확인 창 뒤 지우고, 그 사이 처리됨·없어짐이면 토스트 + 목록 다시 받기 */
async function remove(row: UrlDraft): Promise<void> {
    if (acting.value || !canDelete(row)) return;
    const ok = await confirm({ title: t('hotdealDraft.deleteTitle'), message: t('hotdealDraft.deleteMessage'), confirmLabel: t('hotdealDraft.delete'), tone: 'danger' });
    if (!ok || acting.value) return;
    acting.value = 'delete';
    deletingId.value = row.id;
    try {
        await api.remove(row.id);
        dropRows([row.id]);
        toast.success(t('hotdealDraft.deleted'));
    } catch (e) {
        const error = errorOf(e);
        toast.error(t('hotdealDraft.deleteFailed', { reason: error.message }), 8000);
        if (STALE_CODES.has(error.code) || error.status === 404) void load(true);
    } finally {
        acting.value = null;
        deletingId.value = null;
    }
}

/**
 * 선택 삭제 — 확인 창 뒤 `bulk`(줄마다 따로). 지운 줄은 목록·탭 건수에서 빼고(열린 서랍이 그 초안이면 닫는다) 선택을 비운다.
 * 모두 지웠으면 토스트, 못 지운 게 있으면 「N개 지움 · M개 못 지움 — 까닭(서버 문구)」 토스트 후 목록 다시 받기. 한 번에 `BULK_MAX` 를 넘으면 알리고 멈춘다.
 */
async function removeSelected(): Promise<void> {
    if (acting.value || !canManage.value) return;
    const ids = selection.value.filter((id) => selectableIds.value.includes(id));
    if (ids.length === 0) return;
    if (ids.length > UtilHotdealUrlDraft.BULK_MAX) {
        toast.error(t('hotdealDraft.bulkTooMany', { max: UtilHotdealUrlDraft.BULK_MAX, n: ids.length }), 6000);
        return;
    }
    const ok = await confirm({ title: t('hotdealDraft.bulkDeleteTitle', { n: ids.length }), message: t('hotdealDraft.bulkDeleteMessage'), confirmLabel: t('hotdealDraft.bulkDelete', { n: ids.length }), tone: 'danger' });
    if (!ok || acting.value) return;
    acting.value = 'bulk';
    try {
        const result = await api.bulk({ action: 'DELETE', ids: [...ids] });
        const summary = { done: result.done ?? [], failed: result.failed ?? [] };
        dropRows(summary.done);
        selection.value = [];
        const message = UtilHotdealUrlDraftMessages.bulkDeleteSummary(t, summary);
        if (summary.failed.length === 0) toast.success(message, 4000);
        else {
            toast.show(message, { tone: summary.done.length > 0 ? 'default' : 'error', life: 10000 });
            void load(true);
        }
    } catch (e) {
        // 고른 줄은 그대로 둔다
        const error = errorOf(e);
        toast.error(t('hotdealDraft.bulkDeleteFailed', { reason: error.fields?.ids ?? error.fields?.action ?? error.message }), 8000);
    } finally {
        acting.value = null;
    }
}

async function retry(): Promise<void> {
    const row = openDraftRow.value;
    if (!row || acting.value || !canManage.value) return;
    acting.value = 'retry';
    try {
        replaceRow(await api.retry(row.id));
        resetDrawerState();
        toast.success(t('hotdealDraft.retried'));
    } catch (e) {
        const error = errorOf(e);
        toast.error(t('hotdealDraft.actionFailed', { reason: error.message }), 8000);
        if (STALE_CODES.has(error.code)) void load(true);
    } finally {
        acting.value = null;
    }
}

/**
 * 게시한 글 고치기 — 게시됨 서랍에서 고친 딜 칸(+ 링크 바꾸기면 새 링크)을 실제 글에 저장한다(서버가 회원 고치기와 같은 검사). 칸 문제는 [게시]와 같은 화면 검사(확인 셋은 보지 않는다).
 * 서버 칸 오류는 칸 아래, 바꾼 링크의 판정 오류(`deal.productUrl`)는 링크 칸 아래. 종료된 딜(`409 DEAL_ENDED`)은 바닥 한 줄.
 */
async function savePost(url?: string): Promise<void> {
    const row = openDraftRow.value;
    const form = drawerForm.value;
    if (!row || row.status !== 'PUBLISHED' || !form || acting.value || !canManage.value) return;
    triedPublish.value = true;
    formError.value = '';
    serverErrors.value = {};
    clientErrors.value = problemsNow();
    const n = Object.keys(errors.value).length;
    blocked.value = n > 0;
    if (n > 0) {
        formError.value = blockedLine(n);
        return;
    }
    acting.value = 'savePost';
    try {
        const updated = await api.editPost(row.id, UtilHotdealUrlDraft.toDeal(form), url);
        replaceRow(updated);
        forms.value = { ...forms.value, [row.id]: UtilHotdealUrlDraft.toForm(updated.deal) };
        savedForms.value = { ...savedForms.value, [row.id]: UtilHotdealUrlDraft.toForm(updated.deal) };
        resetDrawerState();
        toast.success(t('hotdealDraft.postSaved', { postId: updated.published?.postId ?? '' }));
    } catch (e) {
        const error = errorOf(e);
        if (STALE_CODES.has(error.code)) {
            toast.error(t('hotdealDraft.postSaveFailed', { reason: error.message }), 8000);
            void load(true);
        } else if (error.code === 'VALIDATION' && error.fields) {
            const linkProblem = url ? error.fields['deal.productUrl'] : undefined;
            if (linkProblem) linkError.value = linkProblem;
            const split = UtilHotdealUrlDraft.splitServerFields(error.fields);
            const loose = split.loose.filter((m) => m !== linkProblem);
            serverErrors.value = split.fields;
            blocked.value = loose.length === 0 && Object.keys(split.fields).length > 0;
            formError.value = loose.length ? loose.join(' ') : linkProblem ? '' : error.message;
        } else {
            formError.value = error.message;
        }
    } finally {
        acting.value = null;
    }
}

/**
 * 링크 바꾸기 — 검수 대기(처음에 빠뜨린 제휴 링크 등)는 서버가 링크를 다시 판정해 호스트·제휴를 바꾸고 고친 딜 칸(`forms`)은 그대로 둔다.
 * 게시됨은 게시한 글 고치기(`savePost`)로 고친 딜 칸과 함께 바로 글에 저장한다.
 */
async function relink(url: string): Promise<void> {
    const row = openDraftRow.value;
    if (!row || acting.value || linkSaving.value || !canManage.value) return;
    linkSaving.value = true;
    linkError.value = '';
    if (row.status === 'PUBLISHED') {
        try {
            await savePost(url);
        } finally {
            linkSaving.value = false;
        }
        return;
    }
    try {
        replaceRow(await api.relink(row.id, url));
        toast.success(t('hotdealDraft.linkChanged'));
    } catch (e) {
        const error = errorOf(e);
        if (error.fields?.url) linkError.value = error.fields.url;
        else toast.error(t('hotdealDraft.linkFailed', { reason: error.message }), 8000);
        if (STALE_CODES.has(error.code)) void load(true);
    } finally {
        linkSaving.value = false;
    }
}

/** AI 다시 쓰기(소개가 비었으면 단추 이름 「AI 소개 쓰기」) — 소개만 바꾼다(저장은 서랍을 닫거나 게시할 때). 쓴 소개는 「AI 초안」 꼬리표를 단다 */
async function rewrite(): Promise<void> {
    const row = openDraftRow.value;
    const form = drawerForm.value;
    if (!row || !form || acting.value || !canManage.value) return;
    acting.value = 'rewrite';
    try {
        const { body } = await api.rewrite(row.id, UtilHotdealUrlDraft.toDeal(form));
        const current = forms.value[row.id];
        if (current) forms.value = { ...forms.value, [row.id]: { ...current, body } };
        aiBodies.value = { ...aiBodies.value, [row.id]: body };
        if (openId.value === row.id) clearServerErrors(['body']);
        revalidate();
        toast.success(t('hotdealDraft.rewritten'));
    } catch (e) {
        const error = errorOf(e);
        toast.error(t('hotdealDraft.rewriteFailed', { reason: error.message }), 8000);
        if (STALE_CODES.has(error.code)) void load(true);
    } finally {
        acting.value = null;
    }
}

async function uploadImage(file: File): Promise<void> {
    const id = openId.value;
    if (!id || uploading.value) return;
    uploading.value = true;
    uploadError.value = '';
    try {
        const image = await api.uploadImage(file);
        const current = forms.value[id];
        if (current) forms.value = { ...forms.value, [id]: { ...current, image: { url: image.url } } };
        if (openId.value === id) clearServerErrors(['image']);
    } catch (e) {
        const error = errorOf(e);
        uploadError.value = error.fields?.file ?? error.message;
    } finally {
        uploading.value = false;
    }
}

// 다른 화면으로 가기 전에 열린 초안의 고친 칸을 저장한다
onBeforeRouteLeave(async () => {
    if (openId.value) await saveIfDirty(openId.value);
    return true;
});
</script>
