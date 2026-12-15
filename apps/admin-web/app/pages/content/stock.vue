<template>
    <!--
        주식 페이지 관리(`/content/stock`, docs/features/stock-page-contract.md) — 공개 사이트 `/stock` 의 운영 설정. 탭 셋(주소 `?tab=`):
          ① 설정(`settings`) — 실시간 수집 출처 켜기(하이퍼리퀴드 — 바이낸스·업비트는 약관 때문에 뺐다) · 가격 튐 기준(±N%) ·오늘의 투표 질문(비우면 기본 문구) ·
             휴게소 게시판(고른 차례)·보기 조건. PUT 한 번으로 저장 → 떠 있는 저장 줄(`StickySaveBar`). 바꾼 값은 다음 수집 바퀴(몇 초)부터 쓰인다.
             그 아래 공시(DART) 인증키 — 따로 바로 저장(PUT/DELETE `dart-key`), 값은 돌려받지 않고 「등록됨/없음」·바꾼 시각·사람만. 암호화 키가 없으면 입력을 막는다.
          ② 시세 항목(`items`) — 묶음별 항목 표 + 지금 수집된 값(확인 중 여부·기준값). 줄마다 「고치기」 창: 켜기 · 하이퍼리퀴드 기호(필수) · 배수(1계약 = 몇 주).
             거래소가 상품을 닫거나 값이 계속 「확인 중」이면 여기서 끄거나 배수를 맞춘다.
          ③ 경제 일정(`events`) — 30일 전부터 목록, 더하기·고치기·지우기(날짜 · 시각(선택) · 제목 · 나라 · 중요도).
          ④ 채팅 제한(`chat`) — 공개 채팅 「불장연구소」에서 운영진 · 주식 게시판 스텝이 건 강퇴 · 영구 차단 중 지금 유효한 것(대상 · 종류 · 끝 시각 · 누른 사람 · 시각), 줄마다 「풀기」(확인 뒤).
          ⑤ 채팅 스티커(`stickers`) — 상품 표 · 더하기/고치기(그림 올리기) · 순서 · 설정(보내기 간격 · 위 띠 머무는 시간). `StockChatStickerAdminSection`(stock-chat-sticker-contract 「관리자」).
        권한: 조회 `site.read`(메뉴가 거른다), 바꾸기 `site.manage` — 없으면 저장 줄·고치기·더하기·풀기·순서·켜기가 사라지고 읽기 전용 안내. 감추는 것은 편의이고 막는 것은 서버다.
        서버 API: `useStockAdminApi`.
    -->
    <div class="flex min-w-0 flex-col gap-4">
        <PageTitle :title="t('stock.title')" :subtitle="t('stock.subtitle')" />

        <Message v-if="!canManage" severity="info" :closable="false" size="small">{{ t('stock.readOnly') }}</Message>

        <Tabs :value="tab" class="min-w-0" @update:value="(v: string | number) => setTab(String(v))">
            <TabList>
                <Tab value="settings">{{ t('stock.tabSettings') }}</Tab>
                <Tab value="items">{{ t('stock.tabItems') }}</Tab>
                <Tab value="events">{{ t('stock.tabEvents') }}</Tab>
                <Tab value="chat">{{ t('stock.tabChat') }}</Tab>
                <Tab value="stickers">{{ t('stock.tabStickers') }}</Tab>
            </TabList>
            <TabPanels class="px-0!">
                <!-- ① 설정 -->
                <TabPanel value="settings">
                    <div v-if="settingsState === 'loading'" class="h-80 animate-pulse rounded-xl bg-surface-100 dark:bg-surface-800" role="status" :aria-label="t('common.loading')" />
                    <ErrorState v-else-if="settingsState === 'error' || !form" :title="t('stock.loadFailed')" :description="settingsError" retry @retry="loadSettings" />
                    <form v-else class="flex flex-col gap-4" novalidate @submit.prevent="saveSettings">
                        <AppGadget :title="t('stock.sourceSection')" anchor="stock-sources">
                            <div class="flex max-w-2xl flex-col gap-3">
                                <p class="m-0 text-xs leading-relaxed text-muted-color">{{ t('stock.sourceLead') }}</p>
                                <label v-for="s in SOURCES" :key="s" class="flex items-center justify-between gap-3 rounded-lg border border-(--line) px-3 py-2">
                                    <span class="flex flex-col">
                                        <span class="text-sm font-semibold">{{ t(`stock.source.${s}`) }}</span>
                                        <span class="text-xs text-muted-color">{{ t(`stock.sourceHint.${s}`) }}</span>
                                    </span>
                                    <ToggleSwitch v-model="form[s]" :disabled="!canManage" :aria-label="t(`stock.source.${s}`)" />
                                </label>
                            </div>
                        </AppGadget>

                        <AppGadget :title="t('stock.filterSection')" anchor="stock-filter">
                            <div class="grid max-w-2xl gap-3 sm:grid-cols-2">
                                <LabeledField :label="t('stock.jumpPct')" :help="t('stock.jumpPctHelp')" :error="settingsFieldError('jumpPct')">
                                    <template #default="{ id, describedBy, invalid }">
                                        <InputNumber v-model="form.jumpPct" :input-id="id" :min="0.01" :max="100" :min-fraction-digits="0" :max-fraction-digits="2" suffix=" %" :allow-empty="false" fluid :readonly="!canManage" :invalid="invalid" :aria-describedby="describedBy" />
                                    </template>
                                </LabeledField>
                            </div>
                        </AppGadget>

                        <AppGadget :title="t('stock.voteSection')" anchor="stock-vote">
                            <div class="flex max-w-2xl flex-col gap-3">
                                <LabeledField :label="t('stock.voteQuestion')" :help="t('stock.voteQuestionHelp')" :error="settingsFieldError('voteQuestion')">
                                    <template #default="{ id, describedBy, invalid }">
                                        <InputText :id="id" v-model="form.voteQuestion" :maxlength="QUESTION_MAX" :placeholder="t('stock.voteQuestionPlaceholder')" autocomplete="off" fluid :readonly="!canManage" :invalid="invalid" :aria-describedby="describedBy" />
                                    </template>
                                </LabeledField>
                            </div>
                        </AppGadget>

                        <AppGadget :title="t('stock.infoSection')" anchor="stock-info">
                            <div class="grid max-w-2xl gap-3 sm:grid-cols-2">
                                <LabeledField :label="t('stock.infoBoard')" :help="t('stock.infoBoardHelp')" :error="settingsFieldError('infoBoardSlug')">
                                    <template #default="{ id, describedBy, invalid }">
                                        <Select
                                            v-model="form.infoBoardSlug"
                                            :input-id="id"
                                            :options="infoBoardOptions"
                                            option-label="label"
                                            option-value="value"
                                            :loading="boardsLoading"
                                            filter
                                            :placeholder="t('stock.infoBoardPlaceholder')"
                                            fluid
                                            :disabled="!canManage"
                                            :invalid="invalid"
                                            :aria-describedby="describedBy"
                                        />
                                    </template>
                                </LabeledField>
                            </div>
                        </AppGadget>

                        <AppGadget :title="t('stock.restSection')" anchor="stock-rest">
                            <div class="grid max-w-2xl gap-3 sm:grid-cols-2">
                                <LabeledField :label="t('stock.restBoards')" :help="t('stock.restBoardsHelp')" :error="settingsFieldError('restBoardSlugs')">
                                    <template #default="{ id, describedBy, invalid }">
                                        <MultiSelect
                                            v-model="form.restBoardSlugs"
                                            :input-id="id"
                                            :options="boardOptions"
                                            option-label="label"
                                            option-value="value"
                                            :selection-limit="SLUGS_MAX"
                                            :loading="boardsLoading"
                                            filter
                                            display="chip"
                                            :placeholder="t('stock.restBoardsPlaceholder')"
                                            fluid
                                            :disabled="!canManage"
                                            :invalid="invalid"
                                            :aria-describedby="describedBy"
                                        />
                                    </template>
                                </LabeledField>
                                <LabeledField :label="t('stock.restFloor2')" :help="t('stock.restFloor2Help')" :error="settingsFieldError('restFloor2Slugs')">
                                    <template #default="{ id, describedBy, invalid }">
                                        <MultiSelect
                                            v-model="form.restFloor2Slugs"
                                            :input-id="id"
                                            :options="floor2BoardOptions"
                                            option-label="label"
                                            option-value="value"
                                            :selection-limit="SLUGS_MAX"
                                            :loading="boardsLoading"
                                            filter
                                            display="chip"
                                            :placeholder="t('stock.restFloor2Placeholder')"
                                            fluid
                                            :disabled="!canManage"
                                            :invalid="invalid"
                                            :aria-describedby="describedBy"
                                        />
                                    </template>
                                </LabeledField>
                                <LabeledField :label="t('stock.restAccess')" :help="t('stock.restAccessHelp')" :error="settingsFieldError('restAccess')">
                                    <template #default="{ id, describedBy, invalid }">
                                        <Select v-model="form.restAccess" :input-id="id" :options="accessOptions" option-label="label" option-value="value" fluid :disabled="!canManage" :invalid="invalid" :aria-describedby="describedBy" />
                                    </template>
                                </LabeledField>
                            </div>
                        </AppGadget>

                        <StickySaveBar v-if="canManage" :dirty="dirty" :saving="savingSettings" :count="changedCount" :error="settingsSaveError" revertable submit @revert="revertSettings" />
                    </form>

                    <!-- 공시(DART) 인증키 — 설정 저장 줄과 따로 바로 저장(값은 다시 보이지 않는다). 택배 조회 키(`CommerceTrackingSection`)와 같은 모양 -->
                    <AppGadget v-if="settingsState === 'ready' && saved" class="mt-4" :title="t('stock.dartSection')" anchor="stock-dart">
                        <section class="flex max-w-2xl flex-col gap-2" :aria-labelledby="`${uid}-dart-title`">
                            <p class="m-0 text-xs leading-relaxed text-muted-color">
                                {{ t('stock.dartLead') }}
                                <a :href="DART_SIGNUP_URL" target="_blank" rel="noopener noreferrer" class="font-medium text-primary underline">{{ t('stock.dartSignupLink') }}<span class="sr-only"> {{ t('stock.dartNewWindow') }}</span> <i class="pi pi-external-link text-[10px]" aria-hidden="true" /></a>
                            </p>
                            <div class="flex flex-wrap items-center gap-2">
                                <h3 :id="`${uid}-dart-title`" class="m-0 text-sm font-medium">{{ t('stock.dartKey') }}</h3>
                                <Tag v-if="saved.dartKeyConfigured" :value="t('stock.dartKeySet')" severity="success" icon="pi pi-check" />
                                <Tag v-else :value="t('stock.dartKeyNone')" severity="secondary" />
                                <div v-if="canManage && !dartEditing" class="ml-auto flex gap-1">
                                    <Button type="button" :label="saved.dartKeyConfigured ? t('stock.dartKeyChange') : t('stock.dartKeyAdd')" icon="pi pi-key" size="small" severity="secondary" variant="outlined" :disabled="!saved.cryptoConfigured || dartBusy" @click="startDartEdit" />
                                    <Button v-if="saved.dartKeyConfigured" type="button" :label="t('stock.dartKeyDelete')" icon="pi pi-trash" size="small" severity="danger" variant="text" :loading="dartBusy && !dartEditing" :disabled="dartBusy" @click="deleteDartKey" />
                                </div>
                            </div>
                            <p class="m-0 text-xs text-muted-color">
                                {{ saved.dartKeyUpdatedAt ? t('stock.dartKeyUpdated', { at: time.full(saved.dartKeyUpdatedAt), by: saved.dartKeyUpdatedBy ?? '—' }) : t('stock.dartKeyHelp') }}
                            </p>
                            <Message v-if="!saved.cryptoConfigured" severity="warn" :closable="false" size="small">{{ t('stock.dartCryptoMissing') }}</Message>

                            <form v-if="dartEditing" class="flex flex-col gap-1" novalidate @submit.prevent="saveDartKey">
                                <label :for="`${uid}-dart-key`" class="text-xs text-muted-color">{{ t('stock.dartKeyInput') }}</label>
                                <div class="flex flex-wrap items-center gap-2">
                                    <InputText :id="`${uid}-dart-key`" v-model="dartInput" type="password" autocomplete="off" spellcheck="false" maxlength="200" :readonly="dartBusy" :invalid="!!dartError" :aria-describedby="`${uid}-dart-msg`" class="min-w-0 flex-1 font-mono text-[12px]" />
                                    <Button type="submit" :label="t('common.save')" size="small" :loading="dartBusy" :disabled="!dartInput.trim()" />
                                    <Button type="button" :label="t('common.cancel')" size="small" severity="secondary" variant="text" :disabled="dartBusy" @click="cancelDartEdit" />
                                </div>
                                <p :id="`${uid}-dart-msg`" aria-live="polite" class="m-0 text-xs" :class="dartError ? 'text-red-600 dark:text-red-400' : 'text-muted-color'">{{ dartError || t('stock.dartKeyInputHelp') }}</p>
                            </form>
                        </section>
                    </AppGadget>
                </TabPanel>

                <!-- ② 시세 항목 -->
                <TabPanel value="items">
                    <AppGadget :title="t('stock.itemsSection')" anchor="stock-items">
                        <template #actions>
                            <Button type="button" :label="t('stock.refresh')" icon="pi pi-refresh" size="small" severity="secondary" variant="text" :loading="itemsLoading" @click="loadItems" />
                        </template>
                        <p class="m-0 mb-3 text-xs leading-relaxed text-muted-color">{{ t('stock.itemsLead') }}</p>
                        <ErrorState v-if="itemsError" :title="t('stock.loadFailed')" :description="itemsError" retry :retrying="itemsLoading" @retry="loadItems" />
                        <DataTable v-else :value="items" data-key="key" :loading="itemsLoading" row-group-mode="subheader" group-rows-by="group" :size="prefs.density === 'compact' ? 'small' : undefined" scrollable class="min-w-0" data-testid="stock-items">
                            <template #groupheader="{ data }">
                                <span class="text-xs font-semibold text-muted-color">{{ t(`stock.group.${data.group}`) }}</span>
                            </template>
                            <template #empty>
                                <EmptyState icon="pi pi-chart-line" :title="t('stock.itemsEmpty')" />
                            </template>
                            <Column :header="t('stock.colItem')" style="min-width: 12rem">
                                <template #body="{ data }">
                                    <span class="flex flex-col">
                                        <span class="flex items-center gap-1.5" :class="data.enabled ? '' : 'text-muted-color line-through'">
                                            {{ localizedName(data.name, data.nameEn) }}
                                            <Tag v-if="data.estimate" class="stock-tag" :value="t('stock.estimate')" severity="info" />
                                        </span>
                                        <span class="text-xs text-muted-color tabular-nums">{{ data.key }}{{ data.code ? ` · ${data.code}` : '' }}</span>
                                    </span>
                                </template>
                            </Column>
                            <Column :header="t('stock.colSymbols')" style="min-width: 11rem">
                                <template #body="{ data }">
                                    <span class="flex flex-col gap-0.5 text-xs tabular-nums">
                                        <span v-if="data.hlSymbol"><span class="text-muted-color">HL</span> {{ data.hlSymbol }}</span>
                                        <span v-else class="text-muted-color">{{ t(`stock.sourceName.${data.source}`) }}</span>
                                    </span>
                                </template>
                            </Column>
                            <Column :header="t('stock.colMultiplier')" style="width: 6rem" body-class="text-right tabular-nums">
                                <template #body="{ data }">{{ formatNumber(data.multiplier, 8) }}</template>
                            </Column>
                            <Column :header="t('stock.colQuote')" style="min-width: 13rem" body-class="tabular-nums">
                                <template #body="{ data }">
                                    <span v-if="!data.quote" class="text-xs text-muted-color">{{ t('stock.noQuote') }}</span>
                                    <span v-else class="flex flex-col">
                                        <span class="flex items-center gap-1.5">
                                            {{ formatNumber(data.quote.value, 2) }}
                                            <span :class="data.quote.changePct > 0 ? 'text-red-600 dark:text-red-400' : data.quote.changePct < 0 ? 'text-blue-600 dark:text-blue-400' : 'text-muted-color'" class="text-xs">{{ formatPct(data.quote.changePct) }}</span>
                                            <Tag v-if="data.quote.checking" v-tooltip.top="t('stock.checkingHint')" class="stock-tag" :value="t('stock.checking')" severity="warn" />
                                        </span>
                                        <span class="text-xs text-muted-color">
                                            {{ data.quote.refValue != null ? t('stock.refValue', { value: formatNumber(data.quote.refValue, 2) }) : t('stock.noRef') }} · {{ time.shortDateTime(data.quote.updatedAt) }}
                                        </span>
                                    </span>
                                </template>
                            </Column>
                            <Column :header="t('stock.colEnabled')" style="width: 5rem">
                                <template #body="{ data }">
                                    <Tag class="stock-tag" :value="data.enabled ? t('stock.on') : t('stock.off')" :severity="data.enabled ? 'success' : 'secondary'" />
                                </template>
                            </Column>
                            <Column v-if="canManage" style="width: 6rem" body-class="text-right">
                                <template #body="{ data }">
                                    <Button type="button" :label="t('stock.edit')" icon="pi pi-pencil" size="small" severity="secondary" variant="text" :aria-label="t('stock.editItemAria', { name: data.name })" @click="openItem(data)" />
                                </template>
                            </Column>
                        </DataTable>
                    </AppGadget>
                </TabPanel>

                <!-- ③ 경제 일정 -->
                <TabPanel value="events">
                    <AppGadget :title="t('stock.eventsSection')" anchor="stock-events">
                        <template #actions>
                            <Button v-if="canManage" type="button" :label="t('stock.eventAdd')" icon="pi pi-plus" size="small" @click="openEvent(null)" />
                        </template>
                        <p class="m-0 mb-3 text-xs leading-relaxed text-muted-color">{{ t('stock.eventsLead') }}</p>
                        <ErrorState v-if="eventsError" :title="t('stock.loadFailed')" :description="eventsError" retry :retrying="eventsLoading" @retry="loadEvents" />
                        <DataTable v-else :value="events" data-key="id" :loading="eventsLoading" :size="prefs.density === 'compact' ? 'small' : undefined" class="min-w-0" data-testid="stock-events">
                            <template #empty>
                                <EmptyState icon="pi pi-calendar" :title="t('stock.eventsEmpty')" :description="canManage ? t('stock.eventsEmptyHint') : undefined" />
                            </template>
                            <Column :header="t('stock.colDate')" style="width: 12rem">
                                <template #body="{ data }">
                                    <span class="tabular-nums">{{ time.serviceDate(data.date) }}</span>
                                    <span class="ml-1 text-xs text-muted-color tabular-nums">{{ data.at ? time.clock(data.at) : t('stock.allDay') }}</span>
                                </template>
                            </Column>
                            <Column :header="t('stock.colCountry')" style="width: 6rem">
                                <template #body="{ data }">{{ data.country }}</template>
                            </Column>
                            <Column :header="t('stock.colTitle')" style="min-width: 14rem">
                                <template #body="{ data }">
                                    {{ data.title }}
                                    <Tag v-if="data.source === 'AUTO'" class="stock-tag ml-1.5" severity="info" :value="t('stock.sourceAuto')" v-tooltip.top="t('stock.sourceAutoHelp')" />
                                </template>
                            </Column>
                            <Column :header="t('stock.colImportance')" style="width: 8rem">
                                <template #body="{ data }">
                                    <Tag class="stock-tag" :value="t(`stock.importance.${data.importance}`)" :severity="IMPORTANCE_SEVERITY[data.importance as StockEventImportance]" />
                                </template>
                            </Column>
                            <Column v-if="canManage" style="width: 10rem" body-class="text-right">
                                <template #body="{ data }">
                                    <Button type="button" icon="pi pi-pencil" size="small" severity="secondary" variant="text" :aria-label="t('stock.edit')" :disabled="working !== null" @click="openEvent(data)" />
                                    <Button type="button" icon="pi pi-trash" size="small" severity="danger" variant="text" :aria-label="t('stock.eventRemove')" :loading="working === `remove:${data.id}`" :disabled="working !== null" @click="removeEvent(data)" />
                                </template>
                            </Column>
                        </DataTable>
                    </AppGadget>
                </TabPanel>

                <!-- ④ 채팅 제한(강퇴 · 영구 차단) -->
                <TabPanel value="chat">
                    <AppGadget :title="t('stock.chatRestrictSection')" anchor="stock-chat-restrictions">
                        <template #actions>
                            <Button type="button" :label="t('stock.refresh')" icon="pi pi-refresh" size="small" severity="secondary" variant="text" :loading="restrictionsLoading" @click="loadRestrictions" />
                        </template>
                        <p class="m-0 mb-3 text-xs leading-relaxed text-muted-color">{{ t('stock.chatRestrictLead') }}</p>
                        <ErrorState v-if="restrictionsError" :title="t('stock.loadFailed')" :description="restrictionsError" retry :retrying="restrictionsLoading" @retry="loadRestrictions" />
                        <DataTable v-else :value="restrictions" data-key="id" :loading="restrictionsLoading" :size="prefs.density === 'compact' ? 'small' : undefined" scrollable class="min-w-0" data-testid="stock-chat-restrictions">
                            <template #empty>
                                <EmptyState icon="pi pi-lock-open" :title="t('stock.chatRestrictEmpty')" />
                            </template>
                            <Column :header="t('stock.colTarget')" style="min-width: 12rem">
                                <template #body="{ data }">
                                    <span class="flex flex-col">
                                        <span class="font-medium">{{ targetName(data) }}</span>
                                        <span class="text-xs text-muted-color tabular-nums">
                                            {{ data.target === 'GUEST' ? (data.guestIp ? t('stock.chatRestrictGuestIp', { ip: data.guestIp }) : t('stock.chatRestrictGuestNoIp')) : t('stock.chatRestrictMember') }}
                                        </span>
                                    </span>
                                </template>
                            </Column>
                            <Column :header="t('stock.colKind')" style="width: 8rem">
                                <template #body="{ data }">
                                    <Tag class="stock-tag" :value="t(`stock.restrictKind.${data.kind}`)" :severity="data.kind === 'BAN' ? 'danger' : 'warn'" />
                                </template>
                            </Column>
                            <Column :header="t('stock.colUntil')" style="width: 11rem" body-class="tabular-nums">
                                <template #body="{ data }">{{ data.until ? time.full(data.until) : t('stock.restrictForever') }}</template>
                            </Column>
                            <Column :header="t('stock.colRestrictedBy')" style="min-width: 9rem">
                                <template #body="{ data }">
                                    <span class="flex flex-col">
                                        <span>{{ data.createdByNickname ?? '—' }}</span>
                                        <span class="text-xs text-muted-color tabular-nums">{{ time.full(data.createdAt) }}</span>
                                    </span>
                                </template>
                            </Column>
                            <Column v-if="canManage" style="width: 6rem" body-class="text-right">
                                <template #body="{ data }">
                                    <Button
                                        type="button"
                                        :label="t('stock.restrictLift')"
                                        icon="pi pi-lock-open"
                                        size="small"
                                        severity="secondary"
                                        variant="text"
                                        :aria-label="t('stock.restrictLiftAria', { name: targetName(data) })"
                                        :loading="working === `lift:${data.id}`"
                                        :disabled="working !== null"
                                        @click="liftRestriction(data)"
                                    />
                                </template>
                            </Column>
                        </DataTable>
                    </AppGadget>
                </TabPanel>

                <!-- ⑤ 채팅 스티커 -->
                <TabPanel value="stickers">
                    <StockChatStickerAdminSection :active="tab === 'stickers'" :can-manage="canManage" @dirty="(v: boolean) => (stickerDirty = v)" />
                </TabPanel>
            </TabPanels>
        </Tabs>

        <!-- 항목 고치기 창 -->
        <Dialog v-model:visible="itemOpen" modal :header="itemDraft ? t('stock.itemDialogTitle', { name: itemDraft.name }) : ''" :style="{ width: 'min(28rem, 95vw)' }">
            <form v-if="itemDraft" class="flex flex-col gap-4" novalidate @submit.prevent="saveItem">
                <label class="flex items-center justify-between gap-3">
                    <span class="text-sm font-semibold">{{ t('stock.itemEnabled') }}</span>
                    <ToggleSwitch v-model="itemDraft.enabled" :aria-label="t('stock.itemEnabled')" />
                </label>
                <LabeledField :label="t('stock.hlSymbol')" :help="t('stock.hlSymbolHelp')" :error="itemErrors.hlSymbol">
                    <template #default="{ id, describedBy, invalid }">
                        <InputText :id="id" v-model="itemDraft.hlSymbol" maxlength="40" autocomplete="off" placeholder="xyz:SMSN" fluid :invalid="invalid" :aria-describedby="describedBy" />
                    </template>
                </LabeledField>
                <LabeledField :label="t('stock.multiplier')" :help="t('stock.multiplierHelp')" :error="itemErrors.multiplier">
                    <template #default="{ id, describedBy, invalid }">
                        <InputNumber v-model="itemDraft.multiplier" :input-id="id" :min="0.00000001" :max="1000000" :min-fraction-digits="0" :max-fraction-digits="8" :allow-empty="false" fluid :invalid="invalid" :aria-describedby="describedBy" />
                    </template>
                </LabeledField>
                <Message v-if="itemFormError" severity="error" variant="simple" size="small">{{ itemFormError }}</Message>
                <div class="flex justify-end gap-2">
                    <Button type="button" :label="t('common.cancel')" severity="secondary" variant="text" :disabled="working === 'item'" @click="itemOpen = false" />
                    <Button type="submit" :label="t('common.save')" icon="pi pi-check" :loading="working === 'item'" />
                </div>
            </form>
        </Dialog>

        <!-- 일정 더하기·고치기 창 -->
        <Dialog v-model:visible="eventOpen" modal :header="eventEditing ? t('stock.eventEditTitle') : t('stock.eventAddTitle')" :style="{ width: 'min(30rem, 95vw)' }">
            <form class="flex flex-col gap-4" novalidate @submit.prevent="saveEvent">
                <div class="grid gap-4 sm:grid-cols-2">
                    <LabeledField :label="t('stock.eventDate')" :error="eventFieldError('date')">
                        <template #default="{ id, describedBy, invalid }">
                            <AppDatePicker v-model="eventDraft.date" :input-id="id" :invalid="invalid" :described-by="describedBy" @update:model-value="clearEventField('date')" />
                        </template>
                    </LabeledField>
                    <LabeledField :label="t('stock.eventAt')" :hint="t('stock.eventAtHint')" :error="eventFieldError('at')">
                        <template #default="{ id, describedBy, invalid }">
                            <AppDateTimePicker v-model="eventDraft.at" :input-id="id" :minute-step="5" :invalid="invalid" :described-by="describedBy" show-button-bar @update:model-value="clearEventField('at')" />
                        </template>
                    </LabeledField>
                </div>
                <LabeledField :label="t('stock.eventTitle')" :error="eventFieldError('title')">
                    <template #default="{ id, describedBy, invalid }">
                        <InputText :id="id" v-model="eventDraft.title" :maxlength="TITLE_MAX" autocomplete="off" :placeholder="t('stock.eventTitlePlaceholder')" fluid :invalid="invalid" :aria-describedby="describedBy" aria-required="true" @update:model-value="clearEventField('title')" />
                    </template>
                </LabeledField>
                <div class="grid gap-4 sm:grid-cols-2">
                    <LabeledField :label="t('stock.eventCountry')" :error="eventFieldError('country')">
                        <template #default="{ id, describedBy, invalid }">
                            <Select v-model="eventDraft.country" :input-id="id" :options="countryOptions" option-label="label" option-value="value" editable fluid :invalid="invalid" :aria-describedby="describedBy" @update:model-value="clearEventField('country')" />
                        </template>
                    </LabeledField>
                    <LabeledField :label="t('stock.eventImportance')" :error="eventFieldError('importance')">
                        <template #default="{ id, describedBy, invalid }">
                            <Select v-model="eventDraft.importance" :input-id="id" :options="importanceOptions" option-label="label" option-value="value" fluid :invalid="invalid" :aria-describedby="describedBy" />
                        </template>
                    </LabeledField>
                </div>
                <Message v-if="eventFormError" severity="error" variant="simple" size="small">{{ eventFormError }}</Message>
                <div class="flex justify-end gap-2">
                    <Button type="button" :label="t('common.cancel')" severity="secondary" variant="text" :disabled="working === 'event'" @click="eventOpen = false" />
                    <Button type="submit" :label="t('common.save')" icon="pi pi-check" :loading="working === 'event'" />
                </div>
            </form>
        </Dialog>
    </div>
</template>

<script setup lang="ts">
import type { StockChatRestriction, StockEvent, StockEventImportance, StockEventRequest, StockItem, StockItemRequest, StockRestAccess, StockSettings, StockSettingsRequest } from '~/composables/stock/api/useStockAdminApi.types';

type Severity = 'success' | 'info' | 'warn' | 'danger' | 'secondary' | 'contrast';
type Tab = 'settings' | 'items' | 'events' | 'chat' | 'stickers';

const { t, locale } = useI18n();
useSeoMeta({ title: () => t('stock.title') });

const api = useStockAdminApi();
const boardApi = useBoardApi();
const toast = useAppToast();
const toApiError = useApiErrorOf();
const time = useDisplayTime();
const { can } = useAdminPermission();
const { confirm } = useConfirmDialog();
const { localizedName } = useLocalizedName();
const { prefs } = useLayoutPrefs();
const route = useRoute();
const router = useRouter();

/** 바꾸기 권한 — 숨기는 것은 편의이고 막는 것은 서버다 */
const canManage = computed(() => can('site.manage'));

/** 서버 규칙과 같은 길이·개수 */
const QUESTION_MAX = 100;
const SLUGS_MAX = 10;
const TITLE_MAX = 100;
const SOURCES = ['hyperliquid'] as const;
const ACCESS: readonly StockRestAccess[] = ['ALL', 'MEMBER', 'ADULT'];
const IMPORTANCES: readonly StockEventImportance[] = ['HIGH', 'NORMAL', 'HOLIDAY'];
const COUNTRIES = ['KR', 'US', 'CN', 'JP', 'EU', 'GB'] as const;
const IMPORTANCE_SEVERITY: Record<StockEventImportance, Severity> = { HIGH: 'danger', NORMAL: 'secondary', HOLIDAY: 'info' };

// ── 탭(주소 ?tab=) ──
const TABS: readonly Tab[] = ['settings', 'items', 'events', 'chat', 'stickers'];
/** 채팅 스티커 탭의 설정을 고치다 말았다 — 떠날 때 묻는다 */
const stickerDirty = ref(false);
const tab = computed<Tab>(() => (TABS.includes(route.query.tab as Tab) ? (route.query.tab as Tab) : 'settings'));
function setTab(next: string): void {
    void router.replace({ query: { ...route.query, tab: next === 'settings' ? undefined : next } });
}

const working = ref<'item' | 'event' | `remove:${string}` | `lift:${string}` | null>(null);

function formatNumber(value: number, maxDigits: number): string {
    return new Intl.NumberFormat(locale.value, { maximumFractionDigits: maxDigits }).format(value);
}
function formatPct(value: number): string {
    return `${value > 0 ? '+' : ''}${new Intl.NumberFormat(locale.value, { minimumFractionDigits: 2, maximumFractionDigits: 2 }).format(value)}%`;
}

// ── ① 설정 ──
const saved = ref<StockSettings | null>(null);
const form = ref<StockSettingsRequest | null>(null);
const settingsState = ref<'loading' | 'ready' | 'error'>('loading');
const settingsError = ref('');
const savingSettings = ref(false);
const settingsSaveError = ref('');
const settingsFields = ref<Record<string, string>>({});
const boards = ref<{ slug: string; name: string; nameEn: string | null }[]>([]);
const boardsLoading = ref(false);

function requestOf(s: StockSettings): StockSettingsRequest {
    return { hyperliquid: s.hyperliquid, jumpPct: s.jumpPct, voteQuestion:s.voteQuestion ?? '', restBoardSlugs: [...s.restBoardSlugs], restFloor2Slugs: [...s.restFloor2Slugs], restAccess: s.restAccess, infoBoardSlug: s.infoBoardSlug };
}

async function loadSettings(): Promise<void> {
    settingsState.value = 'loading';
    try {
        saved.value = await api.settings();
        form.value = requestOf(saved.value);
        settingsState.value = 'ready';
    } catch (e) {
        settingsError.value = toApiError(e).message;
        settingsState.value = 'error';
    }
}

async function loadBoards(): Promise<void> {
    boardsLoading.value = true;
    try {
        boards.value = (await boardApi.list()).boards.map((b) => ({ slug: b.slug, name: b.name, nameEn: b.nameEn }));
    } catch {
        boards.value = [];
    } finally {
        boardsLoading.value = false;
    }
}

/** 게시판 고르기 목록 — 저장된 주소가 목록에 없어도(지운 게시판) 칩으로 보이게 넣는다 */
function slugOptions(selected: readonly string[]): { value: string; label: string }[] {
    const known = boards.value.map((b) => ({ value: b.slug, label: `${localizedName(b.name, b.nameEn)} (${b.slug})` }));
    const missing = selected.filter((slug) => !boards.value.some((b) => b.slug === slug)).map((slug) => ({ value: slug, label: slug }));
    return [...known, ...missing];
}
/** 멘탈회복센터 1층 · 2층 게시판 고르기 목록 */
const boardOptions = computed(() => slugOptions(form.value?.restBoardSlugs ?? []));
const floor2BoardOptions = computed(() => slugOptions(form.value?.restFloor2Slugs ?? []));
/** 정보 게시판 고르기 목록 — 저장된 주소가 목록에 없어도(지운 게시판) 보이게 넣는다 */
const infoBoardOptions = computed(() => {
    const known = boards.value.map((b) => ({ value: b.slug, label: `${localizedName(b.name, b.nameEn)} (${b.slug})` }));
    const slug = form.value?.infoBoardSlug;
    return slug && !boards.value.some((b) => b.slug === slug) ? [...known, { value: slug, label: slug }] : known;
});
const accessOptions = computed(() => ACCESS.map((value) => ({ value, label: t(`stock.access.${value}`) })));

const changedCount = computed(() => {
    if (!form.value || !saved.value) return 0;
    const base = requestOf(saved.value);
    const now = form.value;
    return (Object.keys(now) as (keyof StockSettingsRequest)[]).filter((k) => JSON.stringify(now[k] ?? '') !== JSON.stringify(base[k] ?? '')).length;
});
const dirty = computed(() => changedCount.value > 0);

function settingsFieldError(field: keyof StockSettingsRequest): string {
    return settingsFields.value[field] ?? '';
}

function revertSettings(): void {
    if (saved.value) form.value = requestOf(saved.value);
    settingsFields.value = {};
    settingsSaveError.value = '';
}

async function saveSettings(): Promise<void> {
    if (!form.value || !canManage.value || savingSettings.value) return;
    savingSettings.value = true;
    settingsSaveError.value = '';
    settingsFields.value = {};
    try {
        const raw = toRaw(form.value);
        const question = (raw.voteQuestion ?? '').trim();
        saved.value = await api.saveSettings({ ...raw, voteQuestion: question || null, restBoardSlugs: [...raw.restBoardSlugs], restFloor2Slugs: [...raw.restFloor2Slugs] });
        form.value = requestOf(saved.value);
        toast.success(t('stock.saved'));
    } catch (e) {
        const error = toApiError(e);
        if (error.fields && Object.keys(error.fields).length) settingsFields.value = { ...error.fields };
        else settingsSaveError.value = error.message;
    } finally {
        savingSettings.value = false;
    }
}

// ── ① 설정 — 공시(DART) 인증키(바로 저장 · 값은 응답에 없다) ──
/** DART 오픈API 인증키 신청(새 창) */
const DART_SIGNUP_URL = 'https://opendart.fss.or.kr/uss/umt/EgovMberInsertView.do';
const uid = useId();
const dartEditing = ref(false);
const dartInput = ref('');
const dartError = ref('');
const dartBusy = ref(false);

function startDartEdit(): void {
    dartInput.value = '';
    dartError.value = '';
    dartEditing.value = true;
}

function cancelDartEdit(): void {
    dartInput.value = '';
    dartError.value = '';
    dartEditing.value = false;
}

/** 키 저장·지우기 뒤 — 설정 칸에 저장하지 않은 값이 있으면 입력은 그대로 두고 응답(키 상태)만 받는다 */
function applyDartState(view: StockSettings): void {
    const keep = dirty.value;
    saved.value = view;
    if (!keep) form.value = requestOf(view);
}

async function saveDartKey(): Promise<void> {
    const value = dartInput.value.trim();
    if (dartBusy.value || !value) return;
    dartBusy.value = true;
    dartError.value = '';
    try {
        applyDartState(await api.saveDartKey(value));
        cancelDartEdit();
        toast.success(t('stock.dartKeySaved'));
    } catch (e) {
        const failure = toApiError(e);
        dartError.value = failure.field('apiKey') ?? failure.message;
    } finally {
        dartBusy.value = false;
    }
}

async function deleteDartKey(): Promise<void> {
    if (dartBusy.value) return;
    const ok = await confirm({ title: t('stock.dartKeyDeleteTitle'), message: t('stock.dartKeyDeleteMessage'), confirmLabel: t('stock.dartKeyDelete'), tone: 'danger' });
    if (!ok) return;
    dartBusy.value = true;
    try {
        applyDartState(await api.deleteDartKey());
        toast.success(t('stock.dartKeyDeleted'));
    } catch (e) {
        toast.error(toApiError(e).message, 8000);
    } finally {
        dartBusy.value = false;
    }
}

// ── ② 시세 항목 ──
const items = ref<StockItem[]>([]);
const itemsLoading = ref(false);
const itemsError = ref('');
let itemsLoaded = false;

async function loadItems(): Promise<void> {
    itemsLoading.value = true;
    itemsError.value = '';
    try {
        items.value = await api.items();
        itemsLoaded = true;
    } catch (e) {
        itemsError.value = toApiError(e).message;
    } finally {
        itemsLoading.value = false;
    }
}

const itemOpen = ref(false);
const itemDraft = ref<(StockItemRequest & { key: string; name: string }) | null>(null);
const itemErrors = ref<Record<string, string>>({});
const itemFormError = ref('');

function openItem(item: StockItem): void {
    itemDraft.value = { key: item.key, name: item.name, enabled: item.enabled, hlSymbol: item.hlSymbol,multiplier: item.multiplier };
    itemErrors.value = {};
    itemFormError.value = '';
    itemOpen.value = true;
}

async function saveItem(): Promise<void> {
    const draft = itemDraft.value;
    if (!draft || working.value) return;
    working.value = 'item';
    itemErrors.value = {};
    itemFormError.value = '';
    try {
        const updated = await api.saveItem(draft.key, { enabled: draft.enabled, hlSymbol: draft.hlSymbol.trim(),multiplier: draft.multiplier });
        items.value = items.value.map((i) => (i.key === updated.key ? updated : i));
        itemOpen.value = false;
        toast.success(t('stock.itemSaved'));
    } catch (e) {
        const error = toApiError(e);
        if (error.fields && Object.keys(error.fields).length) itemErrors.value = { ...error.fields };
        else itemFormError.value = error.message;
    } finally {
        working.value = null;
    }
}

// ── ③ 경제 일정 ──
const events = ref<StockEvent[]>([]);
const eventsLoading = ref(false);
const eventsError = ref('');
let eventsLoaded = false;

async function loadEvents(): Promise<void> {
    eventsLoading.value = true;
    eventsError.value = '';
    try {
        events.value = await api.events();
        eventsLoaded = true;
    } catch (e) {
        eventsError.value = toApiError(e).message;
    } finally {
        eventsLoading.value = false;
    }
}

const countryOptions = computed(() => COUNTRIES.map((value) => ({ value, label: `${value} · ${t(`stock.country.${value}`)}` })));
const importanceOptions = computed(() => IMPORTANCES.map((value) => ({ value, label: t(`stock.importance.${value}`) })));

const eventOpen = ref(false);
const eventEditing = ref<string | null>(null);
const eventDraft = ref<{ date: string; at: string; title: string; country: string; importance: StockEventImportance }>({ date: '', at: '', title: '', country: 'KR', importance: 'NORMAL' });
const eventSubmitted = ref(false);
const eventFields = ref<Record<string, string>>({});
const eventFormError = ref('');

function openEvent(event: StockEvent | null): void {
    eventEditing.value = event?.id ?? null;
    eventDraft.value = event
        ? { date: event.date, at: event.at ?? '', title: event.title, country: event.country, importance: event.importance }
        : { date: '', at: '', title: '', country: 'KR', importance: 'NORMAL' };
    eventSubmitted.value = false;
    eventFields.value = {};
    eventFormError.value = '';
    eventOpen.value = true;
}

function eventFieldError(field: keyof StockEventRequest): string {
    if (eventFields.value[field]) return eventFields.value[field]!;
    if (!eventSubmitted.value) return '';
    if (field === 'date' && !eventDraft.value.date) return t('stock.eventDateRequired');
    if (field === 'title' && !eventDraft.value.title.trim()) return t('stock.eventTitleRequired');
    if (field === 'country' && !/^[A-Za-z]{2}$/.test(eventDraft.value.country.trim())) return t('stock.eventCountryInvalid');
    return '';
}

function clearEventField(field: keyof StockEventRequest): void {
    eventFormError.value = '';
    if (!eventFields.value[field]) return;
    const next = { ...eventFields.value };
    delete next[field];
    eventFields.value = next;
}

async function saveEvent(): Promise<void> {
    if (working.value) return;
    eventSubmitted.value = true;
    if (eventFieldError('date') || eventFieldError('title') || eventFieldError('country')) return;
    const draft = eventDraft.value;
    const body: StockEventRequest = { date: draft.date, at: draft.at || null, title: draft.title.trim(), country: draft.country.trim().toUpperCase(), importance: draft.importance };
    working.value = 'event';
    eventFields.value = {};
    eventFormError.value = '';
    try {
        const id = eventEditing.value;
        const saved = id ? await api.updateEvent(id, body) : await api.createEvent(body);
        const rest = events.value.filter((e) => e.id !== saved.id);
        events.value = [...rest, saved].sort((a, b) => a.date.localeCompare(b.date) || (a.at ?? '').localeCompare(b.at ?? ''));
        eventOpen.value = false;
        toast.success(id ? t('stock.eventUpdated') : t('stock.eventAdded'));
    } catch (e) {
        const error = toApiError(e);
        if (error.fields && Object.keys(error.fields).length) eventFields.value = { ...error.fields };
        else eventFormError.value = error.message;
        if (error.code === 'STOCK_EVENT_NOT_FOUND') await loadEvents();
    } finally {
        working.value = null;
    }
}

async function removeEvent(event: StockEvent): Promise<void> {
    if (!canManage.value || working.value) return;
    const ok = await confirm({ title: t('stock.eventRemoveTitle'), message: t(event.source === 'AUTO' ? 'stock.eventRemoveAutoMessage' : 'stock.eventRemoveMessage', { date: time.value.serviceDate(event.date), title: event.title }), confirmLabel: t('stock.eventRemove'), tone: 'danger' });
    if (!ok || working.value) return;
    working.value = `remove:${event.id}`;
    try {
        await api.removeEvent(event.id);
        events.value = events.value.filter((e) => e.id !== event.id);
        toast.success(t('stock.eventRemoved'));
    } catch (e) {
        const error = toApiError(e);
        toast.error(error.message);
        if (error.code === 'STOCK_EVENT_NOT_FOUND') await loadEvents();
    } finally {
        working.value = null;
    }
}

// ── ④ 채팅 제한(강퇴 · 영구 차단) ──
const restrictions = ref<StockChatRestriction[]>([]);
const restrictionsLoading = ref(false);
const restrictionsError = ref('');
let restrictionsLoaded = false;

async function loadRestrictions(): Promise<void> {
    restrictionsLoading.value = true;
    restrictionsError.value = '';
    try {
        restrictions.value = (await api.chatRestrictions()).items;
        restrictionsLoaded = true;
    } catch (e) {
        restrictionsError.value = toApiError(e).message;
    } finally {
        restrictionsLoading.value = false;
    }
}

/** 대상 이름 — 회원 닉네임(없어진 회원이면 「탈퇴한 회원」) · 손님 「손님-xxxx」 */
function targetName(r: StockChatRestriction): string {
    if (r.target === 'GUEST') return r.guestCode ? t('stock.chatRestrictGuest', { code: r.guestCode }) : t('stock.chatRestrictGuestUnknown');
    return r.nickname ?? t('stock.chatRestrictMemberGone');
}

async function liftRestriction(r: StockChatRestriction): Promise<void> {
    if (!canManage.value || working.value) return;
    const name = targetName(r);
    const ok = await confirm({ title: t('stock.restrictLiftTitle', { name }), message: t('stock.restrictLiftMessage'), confirmLabel: t('stock.restrictLift') });
    if (!ok || working.value) return;
    working.value = `lift:${r.id}`;
    try {
        await api.liftChatRestriction(r.id);
        restrictions.value = restrictions.value.filter((x) => x.id !== r.id);
        toast.success(t('stock.restrictLifted', { name }));
    } catch (e) {
        const error = toApiError(e);
        toast.error(error.message);
        if (error.code === 'STOCK_CHAT_RESTRICTION_NOT_FOUND') await loadRestrictions();
    } finally {
        working.value = null;
    }
}

// 탭을 처음 열 때 그 탭 것만 받는다(설정은 첫 탭이라 바로)
watch(
    tab,
    (next) => {
        if (next === 'items' && !itemsLoaded) void loadItems();
        if (next === 'events' && !eventsLoaded) void loadEvents();
        if (next === 'chat' && !restrictionsLoaded) void loadRestrictions();
    },
    { immediate: true },
);

onMounted(() => {
    void loadSettings();
    void loadBoards();
});

onBeforeRouteLeave(async () => {
    if (!dirty.value && !stickerDirty.value) return true;
    return await confirm({ title: t('stock.leaveTitle'), message: t('stock.leaveText'), confirmLabel: t('stock.leaveConfirm') });
});
</script>

<style scoped>
/* 한글 글꼴 보정 — 알약 안에서 글자가 아래로 붙어 보이지 않게 글자만 올린다(components.md 2-4) */
.stock-tag :deep(.p-tag-label) {
    text-box: trim-both cap alphabetic;
    padding-block: var(--chip-label-pad);
    white-space: nowrap;
}
</style>
