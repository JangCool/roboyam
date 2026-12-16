<template>
    <!--
        게시판 목록 `/boards/{slug}?prefix=&tag=&purchase=&sort=&q=&page=` — 주소의 쿼리가 화면 상태다. 구입 경로 받는 게시판(trial-group-contract)은 말머리 아래 「전체 · 구매 인증만 · 체험단 빼고」(`?purchase=PROOF|NO_TRIAL`). 태그(`tag` — post-tags-contract)면 그 태그 글만 + 정렬 줄 아래 「#태그 ✕」.
        머리(이름·설명·안내문·투자 고지·쓰기 잠금·19금 안내·글쓰기) → 말머리 탭(전체 + 사용 중 말머리) → 정렬·보기 전환·게시판 안 검색 → 목록(LIST·CARD·GALLERY) → 쪽 번호.
        핫딜 게시판(`kind DEAL` — `hotdeal-contract.md`): 정렬이 최신·인기·마감 임박 `SelectButton` + 「종료 숨기기」 `ToggleSwitch`(기본 켬, 주소 `?sort=popular|ending&hideEnded=false`),
          말머리 아래 쇼핑몰 칩(전체 + 서버 `stores` 상위 8몰, 주소 `?store=`). 목록은 가격 줄 목록형(`HotdealPostList`)·카드/갤러리형(`HotdealPostGrid` — 게시판 모양·보기 전환은 그대로), 의심 글은 서버가 아래로 보낸다.
          비면 「진행 중인 핫딜이 없어요 · 종료 글 보기」(쇼핑몰을 골라 비었으면 「전체 쇼핑몰 보기」). 글쓰기가 막혔으면(새싹·비로그인·이메일 미인증) 단추를 흐리게 + 까닭 툴팁(누르면 안내·로그인).
        community 대비: 직접홍보·지킴이·한 줄 광고·커서 이어 보기·목록 캐시를 뺐다. 검색을 별도 화면 대신 게시판 안 검색칸으로 했다(`q`).
          비회원 글쓰기(`writeMin = GUEST`)가 있어 비회원도 글쓰기 단추가 켜질 수 있다. 날짜는 관리자 기본 설정의 날짜 표시 방식(표준형·유동형)을 따른다.
        가정: 게시판 정보·판정(canWrite·reason)·유효 정책은 `GET /api/boards/{slug}` 한 번에 온다. 고정 공지는 첫 쪽·말머리/검색 없음일 때만 위에(최대 pinnedMax).
          19금 글은 성인(로그인 + 본인인증 + 만 19세 이상)에게만 목록에 「19」 표시와 함께 나오고, 그 밖에는 서버가 목록에서 아예 뺀다(adult-content-contract).
          꺼진 게시판은 `403 BOARD_INACTIVE` 로 온다고 가정한다.
        게시판 제재·스텝 처리(board-sanction-contract · board-staff-action-contract): 매니저·스텝 본인에게만 머리 아래
          「게시판 운영 중 · 오늘 남은 처리 글 n · 댓글 n · 제재 n · [처리 내역]」(`viewer.staffTools` — 할 수 있는 처리만, [처리 내역] → `/boards/{slug}/actions`, 그 위 탭으로 제재 내역),
          운영자 회원 계정(`staffTools.operator` — 모든 게시판)이면 「운영자 계정으로 관리 중 · 하루 한도 없음 · [처리 내역]」,
          이 게시판에서 쓰기 제한 중이면 「…까지 글·댓글 쓰기가 제한돼요 · 사유 · [자세히]」(`viewer.writeRestriction`)이고 글쓰기 단추는 흐리게(누르면 같은 한 줄).
          매니저·스텝·운영자 회원 계정(글 삭제나 제재를 할 수 있을 때)은 정렬 줄의 [글 관리]로 「선택」 모드 — 목록 자리에 체크칸 목록(`BoardStaffSelectList`, 테마·목록 모양과 관계없이 한 모양) + 머리 [전체 선택],
            고르면 화면 바닥에 붙는 일괄 줄 「N개 선택 · [선택 삭제] · [선택 제재] · [선택 해제]」 → 확인 창(`BoardStaffBulkDialog`) → 이미 있는 단건 API 를 글마다 차례로(`useBoardStaffBulk`) → 결과(처리됨/못 함 + 까닭) → 목록 다시 받기.
            선택은 지금 쪽 안에서만이고 쪽·거르기를 바꾸면 비운다.
          이 게시판에서 받고 확인하지 않은 경고가 있으면 「이 게시판에서 경고를 받았어요 · 사유 · [자세히] · [확인했어요]」(`viewer.pendingWarnings`, 쓰기는 막지 않는다).
        운영 게시판(버그 신고·기능 요청): 처리 상태가 켜진 게시판(`statusEnabled`)은 말머리 아래 상태 거르기 칩(전체 + 7개, `?status=`)과 줄마다 상태 딱지,
          비밀글(`secret`)은 줄 제목 앞 자물쇠(제목은 그대로). 줄 모양은 `PostRowTitle` 이 그린다.
        AI 연애상담소(ai-love-counsel-contract): 「AI 상담소」 말머리(`prefix.counsel`)를 고르면 말머리 줄 아래 「이번 주 상담 순위」(`CounselRankingCard` — `GET /api/boards/{slug}/counsel/ranking`),
          글 줄은 상태 칩(채택 · AI 답변 n · 답변 기다리는 중 — `PostRowChips` 의 `PostCounselChip`, 서버 `PostRow.counsel`).
        질문·답변(ai-robot-lab-contract — 게시판 `qaEnabled`): 글쓰기 단추 「질문하기」, 말머리 줄 아래 해결 거르기(전체 · 미해결 · 해결됨, 주소 `?qa=` — 서버에 `qa` 로 보낸다),
          글 줄 제목 앞 상태 칩(`PostRowTitle` — 서버 `PostRow.qa`). 게시판 유형이 질문·답변형(layout `QA`)이면 질문 기능이 켜진 것으로 보고(`UtilBoard.isQa`)
          목록을 질문 줄(`BoardPostQa` — 시안 maker-area-mockup ②)로 그린다(보기 전환 없음 — `useBoardListView`).
    -->
    <div>
        <!-- 게시판 레이아웃(테마마다 하나 — 켜져 있으면 이 화면 내용이 격자의 「게시판 본문」 칸에 들어가고 둘레에 가젯, 아니면 그대로. 2026-10-30) -->
        <BoardLayoutFrame screen="LIST" :board="boardState === 'notfound' || boardState === 'inactive' || boardState === 'pin' ? null : slug">
            <ErrorState v-if="boardState === 'notfound'" code="404" :title="t('board.notFoundTitle')" :description="t('board.notFoundText')">
                <Button as="router-link" to="/" :label="t('board.goHome')" />
            </ErrorState>
            <ErrorState v-else-if="boardState === 'inactive'" :title="t('board.inactiveTitle')" :description="boardError">
                <Button as="router-link" to="/" :label="t('board.goHome')" />
            </ErrorState>
            <!-- 성인 전용 게시판 — 접근은 켰지만 이 기기에서 핀번호를 아직 안 넣었다(403 ADULT_BOARD_PIN_REQUIRED, adult-board-pin-contract). 맞게 넣으면 게시판·목록을 다시 받는다.
                 게시판 정보·글 목록·레이아웃·태그 가운데 어느 호출이 받아도, 보던 도중(쪽 넘기기·거르기) 받아도 이 화면으로 바뀐다(`showPin`) -->
            <AdultBoardPinGate v-else-if="boardState === 'pin'" class="content-card" :locked-until="pinLockedUntil" @unlocked="retryAll" />
            <ErrorState v-else-if="boardState === 'error' && !view":title="t('board.loadFailed')" :description="boardError" retry @retry="retryAll" />

            <!-- 게시판 머리·목록·쪽 번호를 한 흰 카드에 — 묶음 메뉴 화면(팁·강좌·사용기·소모임)과 같은 카드(`gadget-card` 머리 없음)·같은 제목 머리(`PageTitleHead`, 사용자 2026-11-08) -->
            <div v-else class="gadget-card" data-headless data-testid="board-card">
                <!-- 머리 — 화면에 보이는 동안은 떠 있는 글쓰기 단추를 숨긴다(`boardHead` 를 지켜본다) -->
                <div ref="boardHead" data-cache-area="board.catalog">
                    <PageTitleHead :title="view ? localizedName(view.name, view.nameEn) : ''" :description="view?.description" :title-style="UtilBoard.textStyle(view?.color)" title-testid="board-title" divider>
                        <template v-if="!view" #title>
                            <span class="inline-block h-5 w-28 animate-pulse rounded bg-surface-200 align-middle dark:bg-surface-800" :aria-label="t('board.loadingName')" />
                        </template>
                        <!-- 즐겨찾기 ☆ — 제목 바로 옆(비회원은 로그인 안내). 공개 메뉴에 없는 게시판은 담을 수 없어 두지 않는다 -->
                        <template v-if="view && favorites.favoritable(slug)" #title-after>
                            <BoardFavoriteStar :on="favorites.isFavorite(slug)" :name="localizedName(view.name, view.nameEn)" @toggle="favorites.toggle(slug)" />
                        </template>
                        <template v-if="writeButton !== 'hidden'" #actions>
                            <!-- 핫딜 게시판에서 막힌 글쓰기는 까닭을 툴팁으로(단추는 눌리고 누르면 안내·로그인) -->
                            <Button
                                v-tooltip.bottom="writeButton === 'disabled' && isDeal ? writeBlockedText : undefined"
                                type="button"
                                :label="writeLabel"
                                icon="pi pi-pencil"
                                size="small"
                                :severity="writeButton === 'disabled' ? 'secondary' : undefined"
                                :aria-disabled="writeButton === 'disabled' ? 'true' : undefined"
                                :class="writeButton === 'disabled' ? 'opacity-60' : ''"
                                :disabled="writeButton === 'loading'"
                                data-testid="board-write"
                                data-cache-area="board.catalog"
                                @click="onWrite"
                            />
                        </template>
                    </PageTitleHead>
                </div>

                <!-- 게시판 운영 줄 — 그 게시판 매니저·스텝 본인에게만(운영자 회원 계정은 모든 게시판). 오늘 남은 처리(글 · 댓글 · 제재 — 할 수 있는 것만, 운영자는 「하루 한도 없음」) · [처리 내역] -->
                <p v-if="staffTools" class="m-0 mt-2 flex flex-wrap items-center gap-x-2 gap-y-1 rounded-lg bg-surface-100 px-3 py-2 text-xs dark:bg-surface-800/60" data-testid="board-staff-bar">
                    <i class="pi pi-shield text-[0.6875rem] text-muted-color" aria-hidden="true" />
                    <span class="font-semibold" data-testid="board-staff-bar-role">{{ staffBarLabel }}</span>
                    <template v-if="staffRemaining">
                        <span aria-hidden="true" class="text-muted-color">·</span>
                        <span class="tabular-nums" :class="UtilBoardStaffActionMessages.anyExhausted(staffTools) ? 'font-semibold text-red-600 dark:text-red-400' : 'text-muted-color'" data-testid="board-staff-remaining">
                            {{ staffRemaining }}
                        </span>
                    </template>
                    <NuxtLink :to="UtilBoardStaffAction.listPath(slug)" class="ml-auto font-semibold text-primary underline-offset-2 hover:underline" data-testid="board-staff-actions-link">
                        {{ t('boardStaffAction.listLink') }}
                    </NuxtLink>
                </p>

                <!-- 이 게시판에서 쓰기 제한 중(게시판 제재) — 글쓰기 단추 자리의 안내(끝 시각·사유·[자세히]) -->
                <BoardWriteRestrictionNotice v-if="writeRestriction" :restriction="writeRestriction" class="mt-3" />

                <!-- 이 게시판에서 받고 확인하지 않은 경고(게시판 제재) — 사유·[자세히]·[확인했어요](전부 확인) -->
                <BoardWarningNotice v-if="pendingWarnings.length" :warnings="pendingWarnings" :busy="warningAckBusy" :error="warningAckError" class="mt-3" @acknowledge="acknowledgeWarnings" />

                <!-- 쓰기 잠금 · 글쓰기가 막힌 까닭(등급 미달 등) — 판정은 서버, 이 안내는 편의 -->
                <Message v-if="lockNotice" severity="warn" :closable="false" size="small" class="mt-3" data-testid="board-lock">{{ lockNotice }}</Message>
                <Message v-else-if="blockedNotice" severity="info" :closable="false" size="small" class="mt-3" data-testid="board-write-blocked">{{ blockedNotice }}</Message>

                <!-- 게시판 안내문(운영자가 적은 평문 — 줄바꿈 유지, HTML 로 해석하지 않는다) -->
                <p v-if="detail?.introText" class="mt-3 whitespace-pre-line rounded-lg bg-surface-100 px-3 py-2 text-xs leading-relaxed dark:bg-surface-800/60" data-testid="board-intro">{{ detail.introText }}</p>

                <!-- 개척자 띠(pioneer-history-contract 규칙 11, 시안 16) — 기능이 켜졌고 개척자 대상 게시판일 때. 빈 게시판은 띠 대신 아래 모집 안내 -->
                <div v-if="pioneerBandShown && pioneers" class="mt-3 rounded-lg bg-surface-100 px-3 py-2 dark:bg-surface-800/60">
                    <PioneerBoardBand :pioneers="pioneers" :slug="slug" :board-name="view ? localizedName(view.name, view.nameEn) : null" />
                </div>

                <BoardInvestmentNotice v-if="view?.investmentNotice" class="mt-3" />

                <!-- 19금 글을 허용하는 게시판 — 안내만(19금 글은 성인이 아니면 서버가 목록에서 뺀다, adult-content-contract) -->
                <p v-if="view?.allowAdult" class="mt-3 flex items-center gap-1.5 text-xs text-muted-color" data-testid="board-adult">
                    <i class="pi pi-info-circle" aria-hidden="true" />{{ t('board.adultNotice') }}
                </p>

                <BoardRecommendCards :items="recommended.items.value" :color="view?.color" />

                <!-- 말머리 탭 — 전체 + 사용 중 말머리(공통 말머리 포함), 서버가 준 차례. 넘치면 양끝에 그라데이션 화살표(모바일도 — 누르면 한 쪽씩 넘어간다, 손가락 밀기도 된다) -->
                <nav v-if="view && view.prefixes.length" class="-mx-4 mt-3" :aria-label="t('board.prefixNav')">
                    <AppScrollRow mode="ARROWS" touch scroller-class="px-4 py-0.5">
                        <ul class="m-0 flex list-none gap-1.5 p-0 py-1">
                            <li v-for="chip in prefixChips" :key="chip.id">
                                <NuxtLink
                                    :to="listLink({ prefix: chip.id, page: 1 })"
                                    class="inline-flex h-8 items-center whitespace-nowrap rounded-full border px-3 text-sm focus-visible:outline-2 focus-visible:outline-primary"
                                    :class="query.prefix === chip.id ? 'border-surface-900 bg-surface-900 font-semibold text-surface-0 dark:border-surface-300 dark:bg-surface-300 dark:text-surface-900' : 'border-surface text-muted-color hover:text-color'"
                                    :aria-current="query.prefix === chip.id ? 'page' : undefined"
                                >
                                    {{ chip.name }}
                                </NuxtLink>
                            </li>
                        </ul>
                    </AppScrollRow>
                </nav>

                <!-- 질문·답변(`qaEnabled`·질문·답변형 게시판) — 해결 거르기(전체 · 미해결 · 해결됨, 말머리 칩보다 한 단계 작은 알약 — 시안 maker-area-mockup ② `.pills.sm`). 주소 `?qa=`(말머리 거르기와 함께 쓴다), 서버에 `qa` 로 보낸다 -->
                <nav v-if="verifyOn" class="-mx-4 mt-1" :aria-label="t('lab.verifyStatusLabel')" data-testid="board-verify-chips">
                    <AppScrollRow mode="ARROWS" touch scroller-class="px-4 py-0.5">
                        <ul class="m-0 flex list-none gap-1.5 p-0 py-1">
                            <li v-for="chip in verifyChips" :key="chip.value || '-'">
                                <NuxtLink
                                    :to="listLink({ qa: chip.value, page: 1 })"
                                    class="inline-flex h-7 items-center whitespace-nowrap rounded-full border px-2.5 text-xs focus-visible:outline-2 focus-visible:outline-primary"
                                    :class="(query.qa ?? '') === chip.value ? 'border-surface-900 bg-surface-900 font-semibold text-surface-0 dark:border-surface-300 dark:bg-surface-300 dark:text-surface-900' : 'border-surface text-muted-color hover:text-color'"
                                    :aria-current="(query.qa ?? '') === chip.value ? 'page' : undefined"
                                    :data-verify="chip.value || undefined"
                                >
                                    {{ chip.label }}
                                </NuxtLink>
                            </li>
                        </ul>
                    </AppScrollRow>
                </nav>

                <!-- AI 연애상담소 — 「AI 상담소」 말머리를 고르면 이번 주 상담 순위(사연 쓴 사람이 고른 조언 기준, 사람 회원도 한 줄) -->
                <CounselRankingCard v-if="counselOn" :ranking="counselRanking" :state="counselRankingState" @retry="loadCounselRanking" />

                <!-- 처리 상태 거르기(상태가 켜진 운영 게시판 — `statusEnabled`) — 전체 + 7개, 주소 `?status=`(말머리 거르기와 함께 쓴다). 서버에 `status` 로 보낸다 -->
                <nav v-if="statusOn" class="-mx-4 mt-1" :aria-label="t('board.statusNav')" data-testid="board-status-chips">
                    <AppScrollRow mode="ARROWS" touch scroller-class="px-4 py-0.5">
                        <ul class="m-0 flex list-none gap-1.5 p-0 py-1">
                            <li v-for="chip in statusChips" :key="chip.value || '-'">
                                <NuxtLink
                                    :to="listLink({ status: chip.value, page: 1 })"
                                    class="inline-flex h-7 items-center whitespace-nowrap rounded-md border px-2.5 text-xs focus-visible:outline-2 focus-visible:outline-primary"
                                    :class="(query.status ?? '') === chip.value ? 'border-primary bg-primary/10 font-semibold text-primary' : 'border-surface text-muted-color hover:text-color'"
                                    :aria-current="(query.status ?? '') === chip.value ? 'page' : undefined"
                                    :data-status="chip.value || undefined"
                                >
                                    {{ chip.label }}
                                </NuxtLink>
                            </li>
                        </ul>
                    </AppScrollRow>
                </nav>

                <!-- 구입 경로 거르기(trial-group-contract 「구입 경로」) — 구입 경로 받는 게시판만. 전체 · 구매 인증만 · 체험단 빼고, 주소 `?purchase=PROOF|NO_TRIAL`(서버 `purchase`) -->
                <div v-if="purchaseOn" class="mt-1 flex flex-wrap gap-1.5 py-1" role="group" :aria-label="t('trial.filterLabel')" data-testid="board-purchase-filter">
                    <NuxtLink
                        v-for="chip in purchaseChips"
                        :key="chip.value || '-'"
                        :to="listLink({ purchase: chip.value, page: 1 })"
                        class="inline-flex h-7 items-center whitespace-nowrap rounded-md border px-2.5 text-xs focus-visible:outline-2 focus-visible:outline-primary"
                        :class="(query.purchase ?? '') === chip.value ? 'border-primary bg-primary/10 font-semibold text-primary' : 'border-surface text-muted-color hover:text-color'"
                        :aria-current="(query.purchase ?? '') === chip.value ? 'page' : undefined"
                        :data-purchase="chip.value || undefined"
                    >
                        {{ chip.label }}
                    </NuxtLink>
                </div>

                <!-- 핫딜 쇼핑몰 칩 — 말머리 아래, 전체 + 상위 8몰(서버 `stores`, 글 수 차례). 고른 몰이 상위 8에 없으면 끝에 붙인다. 주소 `?store=` -->
                <nav v-if="isDeal && storeChips.length > 1" class="no-scrollbar -mx-4 mt-1 overflow-x-auto px-4 py-0.5" :aria-label="t('hotdeal.storeNav')" data-testid="hotdeal-store-chips">
                    <ul class="m-0 flex list-none gap-1.5 p-0 py-1">
                        <li v-for="chip in storeChips" :key="chip.name || '-'">
                            <NuxtLink
                                :to="dealLink({ store: chip.name, page: 1 })"
                                class="inline-flex h-7 items-center gap-1 whitespace-nowrap rounded-md border px-2.5 text-xs focus-visible:outline-2 focus-visible:outline-primary"
                                :class="dealQuery.store === chip.name ? 'border-primary bg-primary/10 font-semibold text-primary' : 'border-surface text-muted-color hover:text-color'"
                                :aria-current="dealQuery.store === chip.name ? 'page' : undefined"
                            >
                                {{ chip.label }}<span v-if="chip.count !== null" class="tabular-nums opacity-70">{{ chip.count }}</span>
                            </NuxtLink>
                        </li>
                    </ul>
                </nav>

                <!-- 정렬 · 보기 전환 · 게시판 안 검색 — 핫딜 게시판은 정렬(최신·인기·마감 임박) + 「종료 숨기기」 -->
                <div class="mt-2 flex flex-wrap items-center gap-2 border-b border-surface pb-2">
                    <template v-if="isDeal">
                        <SelectButton
                            :model-value="dealQuery.sort"
                            :options="dealSortOptions"
                            option-label="label"
                            option-value="value"
                            :allow-empty="false"
                            size="small"
                            :aria-label="t('hotdeal.sortLabel')"
                            data-testid="hotdeal-sort"
                            @update:model-value="onDealSort"
                        />
                        <label class="inline-flex cursor-pointer items-center gap-1.5 text-xs text-muted-color">
                            <ToggleSwitch :model-value="dealQuery.hideEnded" :input-id="hideEndedId" data-testid="hotdeal-hide-ended" @update:model-value="onHideEnded(Boolean($event))" />
                            <span>{{ t('hotdeal.hideEnded') }}</span>
                        </label>
                    </template>
                    <div v-else class="flex gap-1 text-xs" role="group" :aria-label="t('board.sortLabel')">
                        <NuxtLink
                            v-for="s in SORTS"
                            :key="s"
                            :to="listLink({ sort: s, page: 1 })"
                            :class="pillClass(query.sort === s)"
                            :aria-current="query.sort === s ? 'true' : undefined"
                        >
                            {{ t(s === 'LATEST' ? 'board.sortLatest' : 'board.sortOldest') }}
                        </NuxtLink>
                    </div>
                    <div v-if="canToggleView" class="flex gap-1 text-xs" role="group" :aria-label="t('board.viewLabel')">
                        <button v-for="m in VIEW_MODES" :key="m" type="button" :class="pillClass(activeView === m)" :aria-pressed="activeView === m" @click="onView(m)">
                            <i :class="m === 'LIST' ? 'pi pi-list' : 'pi pi-th-large'" class="mr-1 text-[0.625rem]" aria-hidden="true" />{{ t(m === 'LIST' ? 'board.viewList' : 'board.viewGallery') }}
                        </button>
                    </div>
                    <!-- 다중 선택(운영진) — 누르면 목록 자리가 체크칸 목록으로 바뀐다 -->
                    <Button
                        v-if="bulkEnabled && list && !isEmpty"
                        type="button"
                        :label="selecting ? t('boardStaffAction.bulkSelectEnd') : t('boardStaffAction.bulkSelect')"
                        :icon="selecting ? 'pi pi-times' : 'pi pi-shield'"
                        size="small"
                        :severity="selecting ? undefined : 'secondary'"
                        :variant="selecting ? undefined : 'outlined'"
                        :aria-pressed="selecting"
                        data-testid="board-bulk-toggle"
                        @click="toggleSelecting"
                    />
                    <form class="ml-auto flex w-full items-center gap-1 sm:w-auto" role="search" @submit.prevent="onSearch">
                        <IconField class="min-w-0 flex-1 sm:w-56">
                            <InputIcon class="pi pi-search" />
                            <InputText v-model="searchText" type="search" size="small" :placeholder="t('board.searchPlaceholder')" :aria-label="t('board.searchLabel')" fluid />
                        </IconField>
                        <Button type="submit" :label="t('common.search')" size="small" severity="secondary" variant="outlined" />
                    </form>
                </div>
                <!-- 태그 거르기(post-tags-contract) — 「#태그 ✕」(누르면 거르기 풀고 1쪽). 쪽·정렬을 바꿔도 남는다. 핫딜 게시판은 태그를 거르지 않는다 -->
                <div v-if="query.tag && !isDeal" class="mt-2 flex items-center gap-2 text-xs" role="group" :aria-label="t('postTag.filterLabel')" data-testid="board-tag-filter">
                    <span class="inline-flex min-h-7 items-center gap-0.5 rounded-full border border-primary bg-primary/10 pl-2.5 pr-0.5 font-semibold leading-none text-primary">
                        <span class="chip-label"><span class="opacity-60" aria-hidden="true">#</span>{{ query.tag }}</span>
                        <NuxtLink
                            :to="listLink({ tag: '', page: 1 })"
                            class="grid size-6 place-items-center rounded-full hover:bg-primary/15 focus-visible:outline-2 focus-visible:outline-primary"
                            :aria-label="t('postTag.filterClear', { name: query.tag })"
                            data-testid="board-tag-clear"
                        >
                            <i class="pi pi-times text-[0.625rem]" aria-hidden="true" />
                        </NuxtLink>
                    </span>
                </div>
                <p v-if="query.q" class="mt-2 flex items-center gap-2 text-xs text-muted-color" data-testid="board-search-summary">
                    {{ t('board.searchSummary', { q: query.q, n: list?.totalCount ?? 0 }) }}
                    <NuxtLink :to="listLink({ q: '', page: 1 })" class="font-semibold text-primary underline-offset-2 hover:underline">{{ t('board.searchClear') }}</NuxtLink>
                </p>

                <AdHotdealPlacement v-if="hotdeal.placement.value" :ads="hotdeal.candidates.value" :placement="hotdeal.placement.value" :prefix-name="hotdeal.prefixName.value" />

                <!-- 목록 -->
                <div :aria-busy="listState === 'loading'">
                    <div v-if="listState === 'loading'" class="-mx-4 md:mx-0" role="status" :aria-label="t('board.loadingList')">
                        <div v-for="n in 7" :key="n" class="border-b border-surface px-4 py-3.5 md:px-0">
                            <div class="h-3.5 animate-pulse rounded bg-surface-200 dark:bg-surface-800" :class="n % 2 ? 'w-11/12' : 'w-2/3'" />
                            <div class="mt-2 h-3 w-2/5 animate-pulse rounded bg-surface-200 dark:bg-surface-800" />
                        </div>
                    </div>

                    <ErrorState v-else-if="listState === 'error'" :title="t('board.listFailed')" :description="listError" retry @retry="loadList" />

                    <template v-else-if="isEmpty">
                        <!-- 빈 게시판에도 전체 공지는 맨 위에(서버가 첫 쪽·거르기 없음일 때만 준다) -->
                        <BoardGlobalNoticeList v-if="list" :rows="list.globalPinned ?? []" :date-display="display.dateDisplay" :irobit-talk="list.irobitTalk ?? null" />
                        <EmptyState v-if="query.q" :title="t('board.searchEmptyTitle')" :description="t('board.searchEmptyText')" icon="pi pi-search">
                            <Button as="router-link" :to="listLink({ q: '', page: 1 })" :label="t('board.searchClear')" severity="secondary" variant="outlined" />
                        </EmptyState>
                        <EmptyState v-else-if="query.tag && !isDeal && query.page === 1" :title="t('postTag.filterEmptyTitle', { name: query.tag })" :description="t('postTag.filterEmptyText')" icon="pi pi-hashtag" data-testid="board-tag-empty">
                            <Button as="router-link" :to="listLink({ tag: '', page: 1 })" :label="t('postTag.filterAll')" severity="secondary" variant="outlined" />
                        </EmptyState>
                        <EmptyState v-else-if="query.page > 1" :title="t('board.pageEmptyTitle')" icon="pi pi-file">
                            <Button as="router-link" :to="listLink({ page: 1 })" :label="t('board.firstPage')" />
                        </EmptyState>
                        <EmptyState v-else-if="statusOn && query.status" :title="t('board.statusEmptyTitle', { name: t(UtilPostOps.labelKey(query.status)) })" icon="pi pi-filter" data-testid="board-status-empty">
                            <Button as="router-link" :to="listLink({ status: '', page: 1 })" :label="t('board.statusAll')" severity="secondary" variant="outlined" />
                        </EmptyState>
                        <!-- 질문·답변 해결 거르기로 비었다 -->
                        <EmptyState v-else-if="verifyOn && query.qa" :title="t('lab.verifyFilterEmpty')" icon="pi pi-filter" data-testid="board-verify-empty">
                            <Button as="router-link" :to="listLink({ qa: '', page: 1 })" :label="t('lab.verifyFilterAll')" severity="secondary" variant="outlined" />
                        </EmptyState>
                        <EmptyState v-else-if="query.prefix" :title="t('board.prefixEmptyTitle', { name: activePrefixName })" :description="t('board.prefixEmptyText')" icon="pi pi-filter">
                            <Button as="router-link" :to="listLink({ prefix: '', page: 1 })" :label="t('board.allPosts')" severity="secondary" variant="outlined" />
                        </EmptyState>
                        <!-- 핫딜 게시판 — 쇼핑몰을 골라 비었으면 「전체 쇼핑몰」, 종료 글을 숨겨서 비었으면 「종료 글 보기」 -->
                        <EmptyState v-else-if="isDeal && dealQuery.store" :title="t('hotdeal.storeEmptyTitle', { name: dealQuery.store })" icon="pi pi-shop" data-testid="hotdeal-store-empty">
                            <Button as="router-link" :to="dealLink({ store: '', page: 1 })" :label="t('hotdeal.storeAll')" severity="secondary" variant="outlined" />
                        </EmptyState>
                        <EmptyState v-else-if="isDeal && dealQuery.hideEnded" :title="t('hotdeal.emptyTitle')" icon="pi pi-tag" data-testid="hotdeal-empty">
                            <Button as="router-link" :to="dealLink({ hideEnded: false, page: 1 })" :label="t('hotdeal.emptyShowEnded')" severity="secondary" variant="outlined" />
                        </EmptyState>
                        <EmptyState v-else-if="isDeal" :title="t('hotdeal.emptyAllTitle')" :description="writeButton === 'ready' ? t('hotdeal.emptyAllText') : ''" icon="pi pi-tag">
                            <Button v-if="writeButton === 'ready'" type="button" :label="t('shell.write')" @click="onWrite" />
                        </EmptyState>
                        <!-- 개척자 모집 안내(시안 02) — 글이 하나도 없는 개척자 대상 게시판 -->
                        <PioneerRecruitEmpty v-else-if="pioneerRecruit && pioneers" :pioneers="pioneers" :board-name="view ? localizedName(view.name, view.nameEn) : ''" :can-write="writeButton === 'ready'" @write="onWrite" />
                        <EmptyState v-else :title="t('board.emptyTitle')":description="writeButton === 'ready' ? t('board.emptyText') : t('board.emptyReadOnly')" icon="pi pi-file">
                            <Button v-if="writeButton === 'ready'" type="button" :label="writeLabel" @click="onWrite" />
                        </EmptyState>
                    </template>

                    <template v-else-if="list && selecting">
                        <BoardStaffSelectList
                            v-model:selected="selection"
                            :rows="list.items"
                            :pinned="list.pinned"
                            :my-id="user?.id ?? null"
                            :date-display="display.dateDisplay"
                            :new-post-hours="display.newPostHours"
                            :disabled="bulk.running.value"
                        />
                        <BoardPager :page="list.page" :total-pages="list.totalPages" :to="pageLink" />
                    </template>
                    <template v-else-if="list">
                        <component :is="listComponent" v-bind="listExtra" :rows="list.items" :pinned="list.pinned" :global-pinned="list.globalPinned ?? []" :irobit-talk="list.irobitTalk ?? null" :date-display="display.dateDisplay" :new-post-hours="display.newPostHours" :feed-ad="feedAd" :feed-adsense="feedAdsense" :chip-position="chipPosition" :link-query="rowLinkQuery" />
                        <BoardPager :page="list.page" :total-pages="list.totalPages" :to="pageLink" />
                    </template>
                </div>

                <!-- 일괄 줄 — 화면 바닥에 붙는다(관리자 글 관리와 같은 모양) -->
                <div
                    v-if="selecting && selection.length > 0"
                    class="sticky bottom-3 z-20 mt-3 flex flex-wrap items-center gap-x-3 gap-y-2 rounded-lg border border-primary-200 bg-primary-50 px-3 py-2 shadow-lg dark:border-primary-800 dark:bg-primary-950"
                    role="region"
                    :aria-label="t('boardStaffAction.bulkRegion')"
                    data-testid="board-bulk-bar"
                >
                    <b class="text-sm">{{ t('boardStaffAction.bulkSelected', { n: selection.length }) }}</b>
                    <span v-if="overBulkMax" class="min-w-0 flex-1 basis-48 text-xs text-amber-700 dark:text-amber-400" aria-live="polite">{{ t('boardStaffAction.bulkMaxHint', { max: UtilBoardStaffBulk.BULK_MAX }) }}</span>
                    <span class="ml-auto flex flex-wrap gap-2">
                        <Button v-if="staffTools?.abilities.postDelete" type="button" icon="pi pi-trash" :label="t('boardStaffAction.bulkDelete')" size="small" severity="danger" :disabled="bulk.running.value" data-testid="board-bulk-delete" @click="openBulk('DELETE')" />
                        <Button v-if="staffTools?.abilities.sanction" type="button" icon="pi pi-ban" :label="t('boardStaffAction.bulkSanction')" size="small" severity="danger" variant="outlined" :disabled="bulk.running.value" data-testid="board-bulk-sanction" @click="openBulk('SANCTION')" />
                        <Button type="button" :label="t('boardStaffAction.bulkClear')" size="small" severity="secondary" variant="outlined" :disabled="bulk.running.value" data-testid="board-bulk-clear" @click="selection = []" />
                    </span>
                </div>
            </div>
        </BoardLayoutFrame>

        <!-- 일괄 처리 확인 창 → 처리 중 → 결과 -->
        <BoardStaffBulkDialog
            v-model:visible="bulkOpen"
            :action="bulkAction"
            :posts="bulkPosts"
            :plan="bulkPlan"
            :quota="bulkAction === 'DELETE' ? (staffTools?.post ?? null) : (staffTools?.sanction ?? null)"
            :unlimited="staffTools?.operator === true"
            :running="bulk.running.value"
            :progress="bulk.progress.value"
            :result="bulkResult"
            @delete="runBulkDelete"
            @sanction="runBulkSanction"
        />
    </div>
</template>

<script setup lang="ts">
import type { BoardDetail, BoardView } from '~/composables/board/api/useBoardApi.types';
import type { DealPostListQuery, PostListQuery, PostListResponse, PostSort } from '~/composables/board/api/usePostApi.types';
import type { DealSort, DealStoreChip } from '~/composables/hotdeal/api/useHotdealApi.types';
import type { CounselRanking } from '~/composables/counsel/api/useCounselApi.types';
import type { BoardViewMode } from '~/composables/board/useBoardViewMode';
import type { BoardPioneers } from '~/composables/pioneer/api/usePioneerApi.types';
import type { BoardStaffBulkResult, BoardStaffBulkSanctionStep } from '~/composables/board/useBoardStaffBulk';
import type { BoardSanctionReasonCode, BoardStaffActionReasonCode } from '~/composables/board/api/useBoardStaffApi.types';
import UtilAdultBoard from '~/utils/util-adult-board';
import UtilBoard from '~/utils/util-board';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilBoardQuery from '~/utils/util-board-query';
import UtilBoardStaffAction from '~/utils/util-board-staff-action';
import UtilBoardStaffActionMessages from '~/utils/util-board-staff-action-messages';
import UtilBoardSanctionMessages from '~/utils/util-board-sanction-messages';
import UtilBoardStaffBulk from '~/utils/util-board-staff-bulk';
import UtilHotdeal from '~/utils/util-hotdeal';
import UtilHotdealMessages from '~/utils/util-hotdeal-messages';
import UtilPostOps from '~/utils/util-post-ops';
import UtilLab from '~/utils/util-lab';

const SORTS: readonly PostSort[] = ['LATEST', 'OLDEST'];
const VIEW_MODES: readonly BoardViewMode[] = ['LIST', 'GALLERY'];

const { t } = useI18n();
const route = useRoute();
const router = useRouter();
const boardApi = useBoardApi();
const toast = useAppToast();
const { user } = useAuth();
const { bySlug } = useBoards();
const current = useCurrentBoard();
const { prompt } = useLoginPrompt();
const { localizedName } = useLocalizedName();
/** 게시판 즐겨찾기 — 제목 옆 ☆(메뉴 둘째 줄과 같은 상태, 공개 메뉴에 보이는 게시판만) */
const favorites = useBoardFavorites();
const { display, ensureLoaded: ensureDisplay } = useBoardDisplay();
const recentBoards = useRecentBoards();
const publicAds = usePublicAds();
const time = useDisplayTime();
void ensureDisplay();

const slug = computed(() => String(route.params.slug ?? ''));
const query = computed<PostListQuery>(() => UtilBoardQuery.parse(route.query));

/* ── 게시판(머리) ── */
type BoardState = 'loading' | 'ready' | 'notfound' | 'inactive' | 'pin' | 'error';
const detail = ref<BoardDetail | null>(null);
const boardState = ref<BoardState>('loading');
const boardError = ref('');
/** 「핀 필요」 오류에 실려 온 틀림 잠금의 끝 시각(없으면 null) — 핀 입력 화면이 처음부터 잠김으로 그린다 */
const pinLockedUntil = ref<string | null>(null);

/** 메뉴가 받아 둔 게시판 요약으로 먼저 그리고, 자세한 정보가 오면 그것으로 바꾼다 */
const view = computed<BoardView | BoardDetail | null>(() => (detail.value?.slug === slug.value ? detail.value : (bySlug(slug.value) ?? null)));

/* ── 목록 부품 고르기(테마·layout·보기 전환·핫딜 — 글 상세 아래 목록과 같은 규칙, `useBoardListView`) ── */
const { isDeal, canToggleView, activeView, listKind, listComponent, listExtra, chipPosition, chooseView } = useBoardListView(view);

/* ── 핫딜 게시판(`kind DEAL`) ── */
const dealQuery = computed<DealPostListQuery>(() => UtilHotdeal.parseQuery(route.query));
const hideEndedId = useId();
const dealSortOptions = computed(() =>
    UtilHotdeal.SORTS.map((value) => ({ value, label: t(value === 'LATEST' ? 'hotdeal.sortLatest' : value === 'POPULAR' ? 'hotdeal.sortPopular' : 'hotdeal.sortEnding') })),
);
function dealLink(change: Partial<DealPostListQuery>) {
    return { path: `/boards/${slug.value}`, query: UtilHotdeal.buildQuery({ ...dealQuery.value, ...change }) };
}
function onDealSort(value: DealSort | null): void {
    if (value) void router.push(dealLink({ sort: value, page: 1 }));
}
function onHideEnded(value: boolean): void {
    void router.push(dealLink({ hideEnded: value, page: 1 }));
}
/** 쇼핑몰 칩 — 마지막으로 받은 목록의 `stores`(목록을 다시 받는 동안에도 칩은 그대로). 고른 몰이 상위 8에 없으면 끝에 붙인다 */
const dealStores = ref<DealStoreChip[]>([]);
const storeChips = computed(() => {
    const chips: { name: string; label: string; count: number | null }[] = [{ name: '', label: t('common.all'), count: null }, ...dealStores.value.map((s) => ({ name: s.name, label: s.name, count: s.count }))];
    const picked = dealQuery.value.store;
    if (picked && !chips.some((c) => c.name === picked)) chips.push({ name: picked, label: picked, count: null });
    return chips;
});

let boardRequest = 0;
async function loadBoard(): Promise<void> {
    const mine = ++boardRequest;
    const wanted = slug.value;
    if (detail.value?.slug !== wanted) detail.value = null;
    boardState.value = 'loading';
    try {
        const result = await boardApi.board(wanted);
        if (mine !== boardRequest) return;
        detail.value = result;
        boardState.value = 'ready';
        current.setWrite({ slug: wanted, canWrite: result.viewer.canWrite, reason: result.viewer.writeBlockedReason });
        // 날개 배너 — 광고 숨김·19금(옵션 꺼짐) 게시판이면 그리지 않는다(받기 전에는 `board` 판정을 서버에 맡긴다)
        if (slug.value === wanted) publicAds.setWingContext({ path: route.path, board: wanted, adsHidden: result.adsHidden === true, adult: result.allowAdult === true, group: result.kind === 'GROUP' });
        // 게시판 모음(`/boards`)의 「최근 방문」 — 열린 게시판만 이 기기에 남긴다
        recentBoards.record(wanted);
    } catch (e) {
        if (mine !== boardRequest) return;
        boardError.value = UtilBoardMessages.of(t, e);
        const code = e instanceof ApiError ? e.code : '';
        const pin = UtilAdultBoard.pinRequired(e);
        pinLockedUntil.value = pin?.lockedUntil ?? null;
        boardState.value = pin ? 'pin' : code === 'BOARD_NOT_FOUND' ? 'notfound' : code === 'BOARD_INACTIVE' ? 'inactive' : 'error';
    }
}

/**
 * 핀 입력 화면으로 바꾼다 — 게시판 정보 말고 다른 호출(글 목록·레이아웃·태그)이 「핀 필요」를 받았거나, 보던 도중 핀 확인이 끝났을 때.
 * 오고 있던 게시판 정보 응답은 버린다(핀 화면을 덮지 않게). 맞게 넣으면 `retryAll` 이 게시판·목록을 다시 받는다.
 */
function showPin(lockedUntil: string | null): void {
    boardRequest++;
    pinLockedUntil.value = lockedUntil;
    boardState.value = 'pin';
}
// 어느 호출이든 「핀 필요」를 받았다 — 게시판을 이미 그린 뒤(보던 도중)면 핀 화면으로. 처음 읽는 중이면 `loadBoard`·`loadList` 의 오류 처리가 바꾼다
useAdultBoardPinDemand((lockedUntil) => {
    if (boardState.value === 'ready') showPin(lockedUntil);
});

/** 목록 위 추천 글 카드(board-recommend-contract) — 게시판 정보와 함께 받는다. 핀 입력 중에는 쉬고, 핀을 넣으면 다시 받는다 */
const recommended = useBoardRecommended(() => (boardState.value === 'pin' ? null : slug.value));

const lockNotice = computed(() => UtilBoardMessages.lockNotice(t, detail.value?.writeLock));
/** 게시판 제재(board-sanction-contract) — 매니저·스텝 본인의 운영 도구 · 보는 나의 이 게시판 쓰기 제한 */
const staffTools = computed(() => detail.value?.viewer.staffTools ?? null);
/** 게시판 운영 줄 앞머리 — 운영자 회원 계정 · 매니저 · 스텝 */
const staffBarLabel = computed(() => {
    const tools = staffTools.value;
    if (tools?.operator) return t('boardStaffAction.barOperator');
    return tools?.manager ? t('boardSanction.staffBarManager') : t('boardSanction.staffBarStaff');
});
/** 게시판 운영 줄의 오늘 남은 처리 — 할 수 있는 것만(비면 줄에서 뺀다). 운영자 회원 계정이면 「하루 한도 없음」 */
const staffRemaining = computed(() => (staffTools.value ? UtilBoardStaffActionMessages.remainingLine(t, staffTools.value) : ''));

/* ── 다중 선택·일괄 처리(매니저·스텝·운영자 회원 계정 — 글 삭제나 제재를 할 수 있을 때) ── */
const bulkEnabled = computed(() => UtilBoardStaffBulk.enabled(staffTools.value));
/** 「선택」 모드 — 목록 자리에 체크칸 목록 */
const selecting = ref(false);
/** 고른 글 ID(고른 차례) — 지금 쪽 안에서만 */
const selection = ref<string[]>([]);
const overBulkMax = computed(() => selection.value.length > UtilBoardStaffBulk.BULK_MAX);
const bulk = useBoardStaffBulk(() => detail.value);
const bulkOpen = ref(false);
const bulkAction = ref<'DELETE' | 'SANCTION'>('DELETE');
const bulkResult = ref<BoardStaffBulkResult | null>(null);
/** 고른 글(고른 차례) — 확인 창을 연 때의 목록에서 */
const bulkPosts = computed(() => {
    const rows = new Map([...(list.value?.pinned ?? []), ...(list.value?.items ?? [])].map((row) => [row.id, row]));
    return selection.value.map((id) => rows.get(id)).filter((row) => row !== undefined);
});
const bulkPlan = computed(() => UtilBoardStaffBulk.sanctionPlan(bulkPosts.value));

function toggleSelecting(): void {
    selecting.value = !selecting.value;
    selection.value = [];
    // 게시판 정보보다 목록이 먼저 와 운영진 글 표시 없이 받은 첫 쪽이면 그때만 다시 받는다(보통은 이미 받은 목록을 그대로 쓴다)
    if (selecting.value && !listStaffView.value) void loadList();
}

function openBulk(action: 'DELETE' | 'SANCTION'): void {
    if (overBulkMax.value) {
        toast.error(t('boardStaffAction.bulkTooMany', { max: UtilBoardStaffBulk.BULK_MAX, n: selection.value.length }), 6000);
        return;
    }
    bulkAction.value = action;
    bulkResult.value = null;
    bulkOpen.value = true;
}

/** 다 돌면 결과를 창에 보이고 선택을 비운 뒤 목록을 다시 받는다(지운 글·숨김 자리가 바뀐다) */
function finishBulk(result: BoardStaffBulkResult): void {
    bulkResult.value = result;
    selection.value = [];
    void loadList();
}

async function runBulkDelete(reasonCode: BoardStaffActionReasonCode): Promise<void> {
    finishBulk(await bulk.deletePosts(bulkPosts.value, reasonCode));
}

async function runBulkSanction(payload: { step: BoardStaffBulkSanctionStep; reasonCode: BoardSanctionReasonCode; reasonText: string | null }): Promise<void> {
    finishBulk(await bulk.sanction(bulkPlan.value.targets, payload.step, payload.reasonCode, payload.reasonText));
}

// 운영 도구가 없어지면(로그아웃·다른 게시판) 선택 모드를 끈다
watch(bulkEnabled, (on) => {
    if (on) return;
    selecting.value = false;
    selection.value = [];
});
const writeRestriction = computed(() => detail.value?.viewer.writeRestriction ?? null);
const pendingWarnings = computed(() => detail.value?.viewer.pendingWarnings ?? []);
const sanctionApi = useSanctionApi();
const warningAckBusy = ref(false);
const warningAckError = ref('');
/** [확인했어요] — 안내에 실린 경고를 모두 확인한다(멱등). 그새 없어진 제재(404)는 확인할 것이 없으니 넘긴다. 다 되면 안내를 뺀다 */
async function acknowledgeWarnings(): Promise<void> {
    const viewer = detail.value?.viewer;
    if (!viewer || warningAckBusy.value) return;
    warningAckBusy.value = true;
    warningAckError.value = '';
    try {
        for (const w of pendingWarnings.value) {
            try {
                await sanctionApi.acknowledgeBoard(w.boardSanctionId);
            } catch (e) {
                if (!(e instanceof ApiError && e.code === 'BOARD_SANCTION_NOT_FOUND')) throw e;
            }
        }
        viewer.pendingWarnings = [];
    } catch (e) {
        warningAckError.value = e instanceof ApiError && e.message ? e.message : t('sanction.ackFailed');
    } finally {
        warningAckBusy.value = false;
    }
}
/** 단추가 꺼진 까닭 중 머리에 미리 알릴 것 — 등급 미달·정지·이메일 미인증(로그인 필요·운영진 전용은 단추가 말한다) */
const blockedNotice = computed(() => {
    const reason = detail.value?.viewer.writeBlockedReason ?? null;
    return reason === 'GRADE_TOO_LOW' || reason === 'ACCOUNT_RESTRICTED' || reason === 'EMAIL_NOT_VERIFIED' ? writeBlockedText.value : '';
});
/** 글쓰기가 막힌 까닭 한 줄 — 핫딜 게시판은 핫딜 문구(「일반 등급부터 핫딜을 올릴 수 있어요」 등) */
const writeBlockedText = computed(() => {
    const reason = detail.value?.viewer.writeBlockedReason ?? null;
    const grade = detail.value?.writeMinGradeLabel ?? null;
    return isDeal.value ? UtilHotdealMessages.writeBlocked(t, reason, grade) : UtilBoardMessages.writeBlocked(t, reason, grade);
});

/* ── 개척자(pioneer-history-contract) — 게시판 위 띠 · 빈 게시판 모집 안내. 게시판이 바뀔 때 받는다(못 받으면 조용히 없음) ── */
const pioneerApi = usePioneerApi();
const pioneers = ref<BoardPioneers | null>(null);
let pioneersSlug = '';
let pioneerRequest = 0;
async function loadPioneers(): Promise<void> {
    const mine = ++pioneerRequest;
    const wanted = slug.value;
    if (pioneersSlug !== wanted) pioneers.value = null;
    try {
        const result = await pioneerApi.board(wanted);
        if (mine !== pioneerRequest) return;
        pioneers.value = result;
        pioneersSlug = wanted;
    } catch {
        if (mine !== pioneerRequest) return;
        pioneers.value = null;
    }
}
/** 개척자 기능이 켜졌고 이 게시판이 대상인가 */
const pioneerOn = computed(() => Boolean(pioneers.value?.enabled && pioneers.value.boardEligible) && !isDeal.value);
/** 빈 게시판(거르기 없음 · 첫 쪽)이고 자리가 남았으면 일반 빈 상태 대신 모집 안내 */
const pioneerRecruit = computed(() => {
    const q = query.value;
    const unfiltered = !q.q && !q.prefix && !q.tag && !q.status && !q.qa && !q.purchase && q.page === 1;
    return pioneerOn.value && unfiltered && (pioneers.value?.openSlots ?? 0) > 0 && isEmpty.value && listState.value === 'ready';
});
/** 머리 아래 개척자 띠 — 자리 주인이나 남은 자리가 있을 때(모집 안내가 떠 있으면 빼고) */
const pioneerBandShown = computed(() => pioneerOn.value && !pioneerRecruit.value && ((pioneers.value?.holders.length ?? 0) > 0 || (pioneers.value?.openSlots ?? 0) > 0));

/* ── 말머리·보기 ── */
const prefixChips = computed(() => [{ id: '', name: t('common.all') }, ...(view.value?.prefixes ?? []).map((p) => ({ id: p.id, name: p.name }))]);
const activePrefixName = computed(() => view.value?.prefixes.find((p) => p.id === query.value.prefix)?.name ?? '');

/* ── 질문·답변(`qaEnabled` 게시판, ai-robot-lab-contract) — 해결 거르기 줄(전체 · 미해결 · 해결됨, 주소 `?qa=`) + 글쓰기 단추 「질문하기」. 줄 상태 칩은 `PostRowTitle` 이 서버 `PostRow.qa` 로 ── */
/** 질문·답변 게시판인가 — 메뉴가 받아 둔 요약이든 자세한 정보든 `qaEnabled` 또는 질문·답변형(`QA`) 유형(`UtilBoard.isQa`, 핫딜 게시판은 아님) */
const verifyOn = computed(() => UtilBoard.isQa(view.value) && !isDeal.value);
/** 글쓰기 단추 글자 — 질문·답변 게시판만 「질문하기」 */
const writeLabel = computed(() => (verifyOn.value ? t('lab.verifyAsk') : t('shell.write')));
const verifyChips = computed(() => [{ value: '' as const, label: t('lab.verifyFilterAll') }, ...UtilLab.STATUSES.map((value) => ({ value, label: t(`lab.verifyStatus.${value}`) }))]);

/* ── AI 연애상담소(ai-love-counsel-contract) — 「AI 상담소」 말머리를 골랐을 때만 이번 주 상담 순위 ── */
const counselApi = useCounselApi();
const counselOn = computed(() => Boolean(query.value.prefix) && (view.value?.prefixes ?? []).some((p) => p.id === query.value.prefix && p.counsel === true));
const counselRanking = ref<CounselRanking | null>(null);
const counselRankingState = ref<'loading' | 'ready' | 'error'>('loading');
let counselRequest = 0;
async function loadCounselRanking(): Promise<void> {
    const mine = ++counselRequest;
    const wanted = slug.value;
    // 다른 게시판의 순위는 비우고 받는다(같은 게시판이면 받는 동안 지난 순위를 그대로 둔다)
    if (counselRanking.value && counselRankingSlug !== wanted) counselRanking.value = null;
    counselRankingState.value = 'loading';
    try {
        const result = await counselApi.ranking(wanted);
        if (mine !== counselRequest) return;
        counselRanking.value = result;
        counselRankingSlug = wanted;
        counselRankingState.value = 'ready';
    } catch {
        if (mine !== counselRequest) return;
        counselRankingState.value = 'error';
    }
}
let counselRankingSlug = '';
// 상담 말머리로 들어올 때(게시판이 바뀌어도) 한 번 받는다 — 쪽·정렬·검색만 바뀌면 다시 받지 않는다
watch(
    () => (counselOn.value ? slug.value : ''),
    (on) => {
        if (on) void loadCounselRanking();
    },
    { immediate: true },
);

/* ── 처리 상태(운영 게시판) ── */
/** 처리 상태를 쓰는 게시판인가 — 게시판 정보(`statusEnabled`)를 받은 뒤에만 */
const statusOn = computed(() => detail.value?.slug === slug.value && UtilPostOps.statusOn(detail.value));
/** 상태 거르기 칩 — 전체 + 7개(고정 차례) */
const statusChips = computed(() => [{ value: '' as const, label: t('common.all') }, ...UtilPostOps.STATUSES.map((value) => ({ value, label: t(UtilPostOps.labelKey(value)) }))]);
/** 구입 경로 거르기 — 구입 경로 받는 게시판(`purchaseSourceMode` 끔 아님)의 일반 목록만(핫딜 게시판은 아님) */
const purchaseOn = computed(() => detail.value?.slug === slug.value && (detail.value.purchaseSourceMode ?? 'OFF') !== 'OFF' && !isDeal.value);
const purchaseChips = computed(() => [
    { value: '' as const, label: t('common.all') },
    { value: 'PROOF' as const, label: t('trial.filterProof') },
    { value: 'NO_TRIAL' as const, label: t('trial.filterNoTrial') },
]);

const hotdeal = useHotdealAds(
    computed(() =>
        view.value
            ? { board: slug.value, view: view.value, dealEnabled: view.value.dealEnabled === true, prefix: query.value.prefix, prefixName: activePrefixName.value, firstPage: query.value.page === 1 && !query.value.q }
            : null,
    ),
);

/** 글 줄의 말머리 모양 — 게시판 정보의 `prefixStyle`(서버가 사이트 기본까지 푼 값), 칸이 없으면 글자(mobile-nav-prefix-style-contract 1절). 아래 글 줄 부품들이 읽는다 */
providePrefixStyle(() => view.value?.prefixStyle);

function onView(mode: BoardViewMode): void {
    chooseView(mode);
}

function pillClass(on: boolean): string {
    return [
        'inline-flex items-center rounded-full px-2.5 py-1 focus-visible:outline-2 focus-visible:outline-primary',
        on ? 'bg-surface-900 font-semibold text-surface-0 dark:bg-surface-300 dark:text-surface-900' : 'text-muted-color hover:bg-surface-100 dark:hover:bg-surface-800',
    ].join(' ');
}

function listLink(change: Partial<PostListQuery>) {
    // 핫딜 게시판은 핫딜 조건(정렬·종료 숨기기)을 지키며 말머리·검색·쪽만 바꾼다
    if (isDeal.value) {
        const next: Partial<DealPostListQuery> = {};
        if (change.prefix !== undefined) next.prefix = change.prefix;
        if (change.q !== undefined) next.q = change.q;
        if (change.page !== undefined) next.page = change.page;
        return dealLink(next);
    }
    return { path: `/boards/${slug.value}`, query: UtilBoardQuery.build({ ...query.value, ...change }) };
}

function pageLink(page: number) {
    return listLink({ page });
}

/** 글 링크에 싣는 목록 문맥(post-detail-board-list-contract) — 상세 아래 목록·[목록으로]가 같은 쪽·거르기를 잇는다. 핫딜은 핫딜 조건 */
const rowLinkQuery = computed(() => (isDeal.value ? UtilHotdeal.buildQuery(dealQuery.value) : UtilBoardQuery.build(query.value)));

/* ── 검색 ── */
const searchText = ref('');
watch(
    () => query.value.q,
    (q) => {
        searchText.value = q;
    },
    { immediate: true },
);
function onSearch(): void {
    void router.push(listLink({ q: searchText.value.trim(), page: 1 }));
}

/* ── 글쓰기 단추 ── */
type WriteButton = 'ready' | 'loading' | 'disabled' | 'hidden';
const writeButton = computed<WriteButton>(() => {
    const d = detail.value;
    if (!d) return boardState.value === 'error' ? 'ready' : 'loading';
    if (d.viewer.canWrite) return 'ready';
    const reason = d.viewer.writeBlockedReason;
    if (reason === 'STAFF_ONLY') return 'hidden';
    // 로그인이 필요하면 단추는 켜 두고 누르면 로그인 안내 — 핫딜 게시판은 흐리게 + 까닭 툴팁(누르면 그대로 로그인 안내)
    if (reason === 'LOGIN_REQUIRED') return isDeal.value ? 'disabled' : 'ready';
    return 'disabled';
});

function onWrite(): void {
    const target = { path: '/write', query: { board: slug.value } };
    const d = detail.value;
    const reason = d ? d.viewer.writeBlockedReason : user.value ? null : 'LOGIN_REQUIRED';
    if (!reason) return void navigateTo(target);
    if (reason === 'LOGIN_REQUIRED') return prompt('write', router.resolve(target).fullPath);
    // 이 게시판에서 쓰기 제한 중 — 끝 시각을 담은 한 줄(안내 상자는 머리에 이미 있다)
    if (writeRestriction.value) return toast.show(UtilBoardSanctionMessages.restrictionTitle(t, writeRestriction.value, time.value));
    toast.show(isDeal.value ? UtilHotdealMessages.writeBlocked(t, reason, d?.writeMinGradeLabel ?? null) : UtilBoardMessages.writeBlocked(t, reason, d?.writeMinGradeLabel ?? null));
}

/* ── 글 목록 ── */
type ListState = 'loading' | 'ready' | 'error';
const list = ref<PostListResponse | null>(null);
const listState = ref<ListState>('loading');
const listError = ref('');
const isEmpty = computed(() => !list.value || (list.value.items.length === 0 && list.value.pinned.length === 0));

const feedTarget = computed(() => (view.value && list.value ? { slug: slug.value, board: view.value, firstPage: query.value.page === 1, search: Boolean(query.value.q), rows: list.value.items.length } : null));
const feedAd = useBoardFeedAd(feedTarget);
/** 장부 한 줄 광고가 비운 자리의 애드센스 인피드 — 목록형(LIST)·핫딜 아님일 때만 */
const feedAdsense = useBoardFeedAdSense(
    computed(() => (feedTarget.value ? { ...feedTarget.value, listStyle: !isDeal.value && listKind.value === 'LIST' } : null)),
    feedAd,
);

let listRequest = 0;
/** 지금 목록을 운영진 글 표시와 함께 받았나(`staffView`) */
const listStaffView = ref(false);
let listAbort: AbortController | null = null;
async function loadList(): Promise<void> {
    const mine = ++listRequest;
    listAbort?.abort();
    listAbort = new AbortController();
    listState.value = 'loading';
    // 쪽·거르기가 바뀌면 고른 글은 비운다(선택은 지금 쪽 안에서만)
    if (!bulk.running.value) selection.value = [];
    try {
        // 핫딜 게시판은 핫딜 조건(정렬·종료 숨기기)으로 — 게시판 종류를 아직 모르면 일반 목록으로 받고, 알게 되면 다시 받는다(아래 감시)
        // 운영진이면 운영진 글 표시를 같이 받는다(게시판 정보가 아직이면 없이 — 「글 관리」를 켤 때 그 경우만 다시 받는다)
        const staffView = Boolean(staffTools.value) || undefined;
        const result = isDeal.value
            ? await boardApi.dealPosts(slug.value, { ...dealQuery.value, staffView }, listAbort.signal)
            : await boardApi.posts(slug.value, { ...query.value, staffView }, listAbort.signal);
        if (mine !== listRequest) return;
        listStaffView.value = Boolean(staffView);
        list.value = result;
        dealStores.value = isDeal.value ? (result.stores ?? []) : [];
        listState.value = 'ready';
    } catch (e) {
        if (mine !== listRequest) return;
        if (e instanceof ApiError && e.code === 'ABORTED') return;
        // 성인 전용 게시판의 핀 확인이 없다(목록이 게시판 정보보다 먼저 받았거나 보던 도중 끝났다) — 핀 입력 화면으로
        const pin = UtilAdultBoard.pinRequired(e);
        if (pin) showPin(pin.lockedUntil);
        // 게시판 자체가 없거나 꺼졌으면 머리 쪽 판정(loadBoard)이 화면을 바꾼다
        listError.value = UtilBoardMessages.of(t, e);
        listState.value = 'error';
    }
}

function retryAll(): void {
    void loadBoard();
    void loadList();
}

/* ── 주소가 바뀔 때 ── */
watch(
    slug,
    (value) => {
        current.set(value);
        void loadBoard();
        void loadPioneers();
    },
    { immediate: true },
);
watch(
    () => [slug.value, query.value.prefix, query.value.status, query.value.tag, query.value.purchase, query.value.qa, query.value.sort, query.value.q, query.value.page, isDeal.value, dealQuery.value.sort, dealQuery.value.hideEnded, dealQuery.value.store] as const,
    (now, before) => {
        void loadList();
        if (before && now[0] === before[0]) window.scrollTo({ top: 0 });
    },
    { immediate: true },
);
// 로그인·로그아웃하면 글쓰기 판정이 달라진다
watch(
    () => user.value?.id,
    () => void loadBoard(),
);

/* ── 머리가 보이는가 — 창 위에 붙는 셸 막대 아래로 들어가면 안 보인다고 친다. 떠 있는 글쓰기 단추(`WriteFab`)가 이것을 본다 ── */
const boardHead = ref<HTMLElement | null>(null);
let headObserver: IntersectionObserver | null = null;

/** 창 위에 붙는 셸 막대(본문 밖 `sticky`·`fixed` 이고 위가 0)의 가장 큰 높이 — 테마마다 다르다(아이로빗은 메뉴 줄까지 붙어 `--shell-header-h` 보다 높다) */
function shellHeaderPx(): number {
    const main = document.getElementById('main-content');
    let max = 0;
    for (const el of document.querySelectorAll<HTMLElement>('header, nav, div')) {
        if (main?.contains(el)) continue;
        const style = getComputedStyle(el);
        if ((style.position === 'sticky' || style.position === 'fixed') && style.top === '0px' && el.offsetHeight < 300) max = Math.max(max, el.offsetHeight);
    }
    return max;
}

watch(boardHead, (el) => {
    headObserver?.disconnect();
    headObserver = null;
    current.setWriteInView(true);
    if (!el) return;
    headObserver = new IntersectionObserver((entries) => current.setWriteInView(Boolean(entries.at(-1)?.isIntersecting)), { rootMargin: `-${Math.round(shellHeaderPx())}px 0px 0px 0px` });
    headObserver.observe(el);
});

onBeforeUnmount(() => {
    listAbort?.abort();
    headObserver?.disconnect();
    current.clear(slug.value);
});

useSeoMeta({
    title: () => (view.value ? `${localizedName(view.value.name, view.value.nameEn)}${query.value.page > 1 ? ` (${t('board.pageN', { n: query.value.page })})` : ''}` : t('board.bundleLabel')),
    // 게시판 정책 「검색엔진 색인」을 끄면 목록도 noindex(관리자 QA 2026-11-17 F-7)
    robots: () => (boardState.value === 'notfound' || boardState.value === 'inactive' || boardState.value === 'pin' || detail.value?.indexable === false ? 'noindex' : undefined),
});
// 대표 주소 — 서버가 첫 HTML 에 넣은 canonical(색인하는 게시판의 첫 쪽)을 이어받아, 다른 게시판으로 옮기면 바뀌고 떠나면 사라지게 한다(docs/features/sitemap-contract.md)
useHead({
    link: () =>
        import.meta.client && boardState.value === 'ready' && detail.value?.indexable !== false && query.value.page <= 1
            ? [{ rel: 'canonical', href: `${window.location.origin}/boards/${encodeURIComponent(slug.value)}` }]
            : [],
});
</script>
