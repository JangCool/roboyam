<template>
    <!--
        게시판 설정(게시판 하나) — 기본 정보 · 글쓰기·댓글 · 말머리 · 안내문 · 노출 · 보호·공개 시간·포인트 · 댓글 추천·의견 고정 요청 · 게시판 매니저·스텝 · 위험 구역. community 관리자 앱 `boards/[slug].vue` + `BoardSettingsDrawer` 를 한 화면으로 옮겼다.
        **저장 단위 둘**:
          · 기본 정보 + 정책 + 말머리(+ 안내문·한도 칸)는 **화면 하나로 한 번 저장**(`PUT /api/admin/boards/{id}`, 한 트랜잭션) → 하단 떠 있는 줄(`StickySaveBar`). 투자 고지를 새로 켜면 저장 전에 「다시 끌 수 없어요」를 묻는다.
          · 매니저·스텝 지정/해제, 게시판 켜고 끄기, 삭제는 **누르면 바로**(확인창 + 토스트) — 저장 줄과 무관하다.
        「글쓰기·댓글」의 비밀글(secretMode — 끔·글쓴이가 고름·모든 글 비밀)과 처리 상태 쓰기(statusEnabled)도 기본값이 없는 게시판 전용 칸이다(`diffCount` 에 세지 않는다, 권한 `board.settings`, 저장 요청에 싣는다).
          일반·소모임 게시판에서만 보인다(핫딜·직접홍보는 숨기고 저장 요청에 null — 그대로).
        정책 칸은 모두 「기본값 따름」(null)을 고를 수 있고 그때 지금 기본값을 흐리게 보인다(`BoardSettingField`, 칸 정의는 `UtilBoard.SPECS` — 기본 설정 화면과 같은 부품). 읽기 전용 잠금(writeLock)은 기본값이 없는 게시판 전용 칸이다.
        「노출」의 가젯 노출 금지(gadgetExclusions)도 기본값이 없는 게시판 전용 칸이다(서버가 준 `gadgets` 순서의 체크 목록, 권한 `board.settings`). 이 칸이 「홈·인기·최신 포함」(inHome)을 대신해 inHome 은 화면에서 다루지 않는다(받은 값 그대로 저장 요청에 돌아간다).
        「노출」의 광고 숨김(adsHidden, 기본 끔)도 게시판 전용 칸이다(권한 `board.settings` — 서버가 정책 묶음으로 본다). 켜면 목록 한 줄·글 보기·핫딜 노출·날개 배너 광고가 없다. 19금 게시판은 광고 자리 설정의 19금 옵션(`adult.enabled`)을 따르고, 소모임 게시판은 이 칸과 상관없이 늘 없다(안내 문구).
        community 와 다른 점:
          · 최소 자격은 등급 목록(`useGradeAppearance`)의 등급 또는 운영진만(댓글은 끔도). 「지킴이」 → 매니저·스텝(정책 `docs/domain/operator-permissions.md`): 매니저 기본 3·최대 10, 스텝 최대 10, 한 회원 최대 5개 게시판. 핫딜·직접홍보·소모임 게시판은 지정 불가.
          · 말머리를 따로 저장하지 않고 게시판 저장에 함께 보낸다(서버가 목록을 diff — 빠진 말머리는 지우고, 쓰는 글이 있으면 409 `PREFIX_IN_USE`). 화면은 글이 있는 말머리의 삭제 단추를 잠그고 끄기를 안내한다. 사용 중 고유 말머리는 최대 15개(`UtilBoard.PREFIX_ACTIVE_MAX`). 19금 허용을 켠 게시판에서만 말머리에 「성인 전용」 체크가 보인다(고른 글은 서버가 19금으로 저장, 켜고 저장하면 그 말머리의 기존 글도 19금 — adult-content-contract).
            공통 말머리도 지우기·다시 넣기를 같은 저장에 보낸다(board-lineup-contract — 지우기는 저장 전까지 「되돌리기」, 글이 있으면 휴지통 잠금, 체험단 `TRIAL` 은 자물쇠, 빠진 공통 4개는 「+ 이름」으로 다시 넣기. 잘못된 키는 400 `fields.commonPrefixes` 를 카드 아래에).
          · 안내문은 지금 평문 textarea(보이는 글자 500자 카운터, 서버도 평문 500자)다 — 원본은 정화된 HTML·이미지 5장이고 에디터는 후속이다.
          · **글 없는 게시판은 지울 수 있다**(irobit 카탈로그의 `board.delete` — 가정). community 는 끄기만 있었다. 글이 있으면 삭제 대신 끄기를 안내하고, 삭제는 이름을 입력해 확인한다.
          · 공개 사이트에서 보기 링크는 두지 않는다(공개 주소가 아직 없다). 신고 누적 자동 숨김은 없다(읽기 전용 한 줄).
        권한: 조회 `board.read` · 기본 정보·말머리·켜고 끄기 `board.manage` · 정책(잠금·안내문 포함) `board.settings` · 한도 칸 `board.staff.limit` · 매니저·스텝 지정 `board.staff.manage` · 삭제 `board.delete`.
        없는 권한의 단추는 숨기고 칸은 readonly(서버 값 그대로). 없는 slug 는 404 오류 상태. 저장하지 않은 변경이 있는 채 나가면 확인을 묻는다.
        서버 연결됨(`useBoardApi`): 저장 오류는 400 `VALIDATION` 과 409(`BOARD_NAME_DUPLICATE` `fields.name` · `PREFIX_LIMIT` `fields.prefixes` · `PREFIX_IN_USE` · `BOARD_INVESTMENT_NOTICE_LOCKED`) 모두 `fields` 를 칸 아래에 붙이고, 409 는 서버 문구를 저장 줄에 그대로 보인다.
        핫딜 게시판은 글쓰기 최소 자격에 첫 등급을 고를 수 없다(선택지에서 빼고 화면 검사도 같다). 카드형은 서버가 보기 전환을 늘 끈다.
        커머스 1-3: 「보호·공개 시간·포인트」의 포인트 지급(`pointMode`) 옆에 「적립 최소 글자 수 적용」(`pointMinLengthApplied`, 기본값 따름 가능 — 끄면 글 본문 최소 글자 수만 빠진다). 포인트 지급 안 함이면 비활성 + 안내.
        글 양식 여러 개(write-templates-contract): 「안내문」의 글 양식 칸이 양식 목록(이름 20자 + 평문 2,000자, 최대 8, 추가·삭제·위/아래, 맨 위 = 새 글 기본) — 저장 요청 `writeTemplates`(바뀌었을 때만, 새 양식 key 는 `t-` + 무작위).
          말머리 카드마다 「기본 양식」 고르기(`prefixes[].templateKey`·`commonPrefixes[].templateKey`, 지운 양식을 고른 말머리는 없음으로), 「찬반 토론·댓글 추천」의 태그 쓰기 옆에 운영자 추천 태그(`suggestedTags`, 최대 10, 글 태그 규칙 `UtilTag`).
          호환 칸 `writeTemplate` 은 보내지 않는다(서버가 첫 양식 본문으로 맞춘다). 서버 오류 칸 `writeTemplates[i].name|content` · `writeTemplates` · `suggestedTags(…)` · `prefixes[i].templateKey` · `commonPrefixes[i].templateKey` 는 그 칸 아래에 붙인다.
        게시판 등급(point-board-tier-contract): 포인트 칸 `pointMode` 가 끔·일반·정보·핵심 글(`OFF|NORMAL|INFO|CORE`) 넷 중 하나(기본값 따름 가능). 칸 아래에 그 등급(유효값)의 금액·조건 한 줄
          (포인트 정책 `boardTiers` 에서 읽는다 — `point.read` 가 없거나 못 읽으면 등급 이름만, `usePointBoardTiers`).
    -->
    <div class="flex flex-col gap-4">
        <!-- 읽는 중 -->
        <template v-if="loading && !saved">
            <PageTitle :title="t('board.settingsTitle')" />
            <AppGadget :title="t('board.section.basic')">
                <div class="flex flex-col gap-3" role="status" :aria-label="t('common.loading')">
                    <Skeleton v-for="n in 4" :key="n" height="3rem" />
                </div>
            </AppGadget>
        </template>

        <!-- 없는 게시판 · 읽기 실패 -->
        <template v-else-if="!saved || !form">
            <PageTitle :title="t('board.settingsTitle')" />
            <AppGadget :title="t('board.settingsTitle')">
                <ErrorState v-if="notFound" code="404" :title="t('board.notFoundTitle')" :description="loadError">
                    <Button :label="t('board.backToList')" icon="pi pi-arrow-left" severity="secondary" variant="outlined" @click="router.push('/boards')" />
                </ErrorState>
                <ErrorState v-else :title="t('board.detailLoadFailed')" :description="loadError" retry :retrying="loading" @retry="load" />
            </AppGadget>
        </template>

        <template v-else>
            <PageTitle :title="localizedName(saved.name, saved.nameEn)">
                <template #actions>
                    <Button :label="t('board.backToList')" icon="pi pi-arrow-left" size="small" severity="secondary" variant="outlined" @click="router.push('/boards')" />
                </template>
            </PageTitle>
            <!-- 머리 — 종류 · 꺼짐 · 기본값과 다른 설정 수 · 주소 -->
            <div class="-mt-2 flex flex-wrap items-center gap-2">
                <BoardKindTag :kind="saved.kind" />
                <Tag v-if="!saved.active" class="board-tag" :value="t('board.inactive')" severity="secondary" icon="pi pi-eye-slash" />
                <Tag v-if="diffNow" class="board-tag" :value="t('board.diffCount', { n: diffNow })" severity="warn" />
                <span v-else class="text-xs text-muted-color">{{ t('board.followsDefaults') }}</span>
                <code class="text-xs text-muted-color">/{{ saved.slug }}</code>
            </div>

            <form class="flex flex-col gap-4" novalidate @submit.prevent="save">
                <!-- 1. 기본 정보 -->
                <AppGadget :title="t('board.section.basic')" anchor="board-basic" :changes="changes.basic" :invalid="invalidOf(['name', 'nameEn', 'description', 'viewToggle', 'investmentNotice', 'color', 'listEmoji', 'layout', 'chipPosition', 'prefixStyle', 'detailList', 'authorMode', 'adultOnly', ...DETAIL_FEED_FIELDS])">
                    <div class="grid gap-x-8 gap-y-4 md:grid-cols-2">
                        <LabeledField :label="t('board.field.name')" :hint="t('board.nameHint', { max: UtilBoard.NAME_MAX })" :error="textErrorOf('name')">
                            <template #default="{ id, describedBy, invalid }">
                                <InputText :id="id" v-model="form.name" name="name" :readonly="!canManage || saving" :invalid="invalid" :aria-describedby="describedBy" :aria-required="true" autocomplete="off" fluid />
                            </template>
                        </LabeledField>
                        <LabeledField :label="t('board.field.nameEn')" :hint="t('board.optional')" :help="t('board.nameEnHelp')" :error="textErrorOf('nameEn')">
                            <template #default="{ id, describedBy, invalid }">
                                <InputText :id="id" v-model="form.nameEn" name="nameEn" lang="en" :readonly="!canManage || saving" :invalid="invalid" :aria-describedby="describedBy" autocomplete="off" fluid />
                            </template>
                        </LabeledField>
                        <LabeledField :label="t('board.field.slug')" :help="t('board.slugLocked')">
                            <template #default="{ id, describedBy }">
                                <InputText :id="id" :model-value="saved.slug" name="slug" readonly :aria-describedby="describedBy" fluid class="font-mono" />
                            </template>
                        </LabeledField>
                        <LabeledField :label="t('board.field.description')" :hint="t('board.descHint', { max: UtilBoard.DESC_MAX })" :error="textErrorOf('description')">
                            <template #default="{ id, describedBy, invalid }">
                                <Textarea :id="id" v-model="form.description" name="description" rows="2" auto-resize :readonly="!canManage || saving" :invalid="invalid" :aria-describedby="describedBy" fluid />
                            </template>
                        </LabeledField>

                        <!-- 목록 모양 + 보기 전환 -->
                        <div class="flex flex-col gap-1.5">
                            <span :id="`${idBase}-layout`" class="text-sm font-medium">{{ t('board.field.layout') }}</span>
                            <SelectButton v-model="form.layout" :options="layoutOptions" option-label="label" option-value="value" :allow-empty="false" size="small" :disabled="!canManage || saving" :aria-labelledby="`${idBase}-layout`" class="self-start" />
                            <div class="mt-2 flex items-center gap-2">
                                <ToggleSwitch v-model="form.viewToggle" :input-id="`${idBase}-view`" :disabled="!canManage || saving || ((form.layout === 'CARD' || form.layout === 'NEWS' || form.layout === 'QA') && !form.viewToggle)" />
                                <label :for="`${idBase}-view`" class="text-sm">{{ t('board.field.viewToggle') }}</label>
                            </div>
                            <p class="m-0 text-xs leading-relaxed" :class="serverFields.viewToggle ? 'text-red-600 dark:text-red-400' : 'text-muted-color'">{{ serverFields.viewToggle || t(form.layout === 'CARD' ? 'board.viewToggleCard' : form.layout === 'NEWS' ? 'board.viewToggleNews' : form.layout === 'QA' ? 'board.viewToggleQa' : 'board.viewToggleHelp') }}</p>
                            <!-- 뉴스형 목록 카드의 「링크 복사」 단추(`newsCopyLink`, V323 — 기본 끔). 뉴스형일 때만 보인다 -->
                            <template v-if="form.layout === 'NEWS'">
                                <div class="mt-2 flex items-center gap-2">
                                    <ToggleSwitch v-model="form.newsCopyLink" :input-id="`${idBase}-news-copy`" :disabled="!canManage || saving" data-testid="board-news-copy-link" />
                                    <label :for="`${idBase}-news-copy`" class="text-sm">{{ t('board.field.newsCopyLink') }}</label>
                                </div>
                                <p class="m-0 text-xs leading-relaxed text-muted-color">{{ t('board.fieldHelp.newsCopyLink') }}</p>
                            </template>
                        </div>

                        <!-- 종류(읽기 전용) · 19금 · 투자 고지 -->
                        <div class="flex flex-col gap-3">
                            <div class="flex flex-col gap-1">
                                <span class="text-sm font-medium">{{ t('board.field.kind') }}</span>
                                <div class="flex items-center gap-2">
                                    <BoardKindTag :kind="saved.kind" />
                                    <span class="text-xs text-muted-color">{{ t('board.kindLocked') }}</span>
                                </div>
                            </div>
                            <div class="flex items-start gap-2">
                                <ToggleSwitch v-model="form.allowAdult" :input-id="`${idBase}-adult`" :disabled="!canManage || saving || (saved.kind === 'DEAL' && !form.allowAdult)" class="shrink-0" />
                                <label :for="`${idBase}-adult`" class="flex flex-col gap-0.5">
                                    <span class="text-sm">{{ t('board.field.allowAdult') }}</span>
                                    <span class="text-xs" :class="serverFields.allowAdult ? 'text-red-600 dark:text-red-400' : 'text-muted-color'" :role="serverFields.allowAdult ? 'alert' : undefined">
                                        {{ serverFields.allowAdult || t(saved.kind === 'DEAL' ? 'board.allowAdultDeal' : 'board.allowAdultHelp') }}
                                    </span>
                                </label>
                            </div>
                            <!-- 성인 전용 게시판(adult-board-contract) — 본인인증 성인만 메뉴에서 보고 들어간다(아니면 「없는 게시판」). 일반 게시판만, 저장은 기본 정보 칸과 같은 `board.manage` -->
                            <div v-if="adultOnlyAllowed" class="flex items-start gap-2" data-field="adultOnly">
                                <ToggleSwitch v-model="adultOnlyModel" :input-id="`${idBase}-adult-only`" :disabled="!canManage || saving" class="shrink-0" data-testid="board-adult-only" />
                                <label :for="`${idBase}-adult-only`" class="flex flex-col gap-0.5">
                                    <span class="text-sm">{{ t('board.field.adultOnly') }}</span>
                                    <span class="text-xs" :class="serverFields.adultOnly ? 'text-red-600 dark:text-red-400' : form.adultOnly ? 'text-amber-700 dark:text-amber-400' : 'text-muted-color'" :role="serverFields.adultOnly ? 'alert' : undefined">
                                        {{ serverFields.adultOnly || t(form.adultOnly ? 'board.adultOnlyOn' : 'board.adultOnlyBoardHelp') }}
                                    </span>
                                </label>
                            </div>
                            <div class="flex items-start gap-2">
                                <ToggleSwitch v-model="form.investmentNotice" :input-id="`${idBase}-invest`" :disabled="!canManage || saving || saved.investmentNotice" class="shrink-0" />
                                <label :for="`${idBase}-invest`" class="flex flex-col gap-0.5">
                                    <span class="text-sm">{{ t('board.field.investmentNotice') }}</span>
                                    <span class="text-xs" :class="serverFields.investmentNotice ? 'text-red-600 dark:text-red-400' : saved.investmentNotice || form.investmentNotice ? 'text-amber-700 dark:text-amber-400' : 'text-muted-color'">
                                        {{ serverFields.investmentNotice || t(saved.investmentNotice ? 'board.investmentLocked' : form.investmentNotice ? 'board.investmentOnce' : 'board.investmentHelp') }}
                                    </span>
                                </label>
                            </div>
                        </div>

                        <!--
                            작성자 표시(anonymous-board-contract) — 닉네임(기본) · 익명. 일반 게시판만 보인다(핫딜·직접홍보·소모임은 고를 수 없고 저장 때 null 로 보낸다).
                            익명은 쓸 때 글·댓글에 저장된다 — 나중에 꺼도 이미 쓴 글은 익명으로 남는다(도움말). 저장은 기본 정보 칸과 같은 `board.manage`
                        -->
                        <div v-if="anonymousAllowed" class="flex flex-col gap-1.5 md:col-span-2" data-field="authorMode">
                            <span :id="`${idBase}-author-mode`" class="text-sm font-medium">{{ t('board.field.authorMode') }}</span>
                            <div role="radiogroup" :aria-labelledby="`${idBase}-author-mode`" class="grid gap-2 sm:grid-cols-2">
                                <label
                                    v-for="mode in UtilBoard.AUTHOR_MODES"
                                    :key="mode"
                                    :for="`${idBase}-author-mode-${mode}`"
                                    class="flex cursor-pointer items-start gap-2.5 rounded-lg border px-3 py-2.5"
                                    :class="[form.authorMode === mode ? 'border-primary bg-primary-50/40 dark:bg-primary-950/30' : 'border-(--line)', !canManage || saving || (mode === 'NICKNAME' && nicknameLocked) ? 'cursor-not-allowed opacity-70' : '']"
                                >
                                    <RadioButton v-model="authorModeModel" :input-id="`${idBase}-author-mode-${mode}`" :name="`${idBase}-author-mode`" :value="mode" :disabled="!canManage || saving || (mode === 'NICKNAME' && nicknameLocked)" class="mt-0.5 shrink-0" />
                                    <span class="flex min-w-0 flex-col gap-0.5">
                                        <span class="text-sm">{{ t(`board.authorMode.${mode}`) }}</span>
                                        <span class="text-xs leading-relaxed text-muted-color">{{ t(`board.authorModeDesc.${mode}`) }}</span>
                                    </span>
                                </label>
                            </div>
                            <p class="m-0 text-xs leading-relaxed" :class="serverFields.authorMode ? 'text-red-600 dark:text-red-400' : 'text-muted-color'" :role="serverFields.authorMode ? 'alert' : undefined">
                                {{ serverFields.authorMode || t('board.authorModeHelp') }}
                            </p>
                            <!-- 익명 → 닉네임(사용자 2026-11-11): 최고 관리자만 — 아니면 닉네임 칸을 막고 까닭, 최고 관리자가 고르면 저장 전 경고 -->
                            <p v-if="nicknameLocked" class="m-0 flex items-start gap-1.5 text-xs leading-relaxed text-muted-color" data-testid="board-author-mode-root-only">
                                <i class="pi pi-lock mt-0.5 text-[0.7rem]" aria-hidden="true" />{{ t('board.authorModeRootOnly') }}
                            </p>
                            <p v-else-if="revealingNicknames" class="m-0 flex items-start gap-1.5 rounded-lg bg-orange-50 px-2.5 py-1.5 text-xs leading-relaxed text-orange-800 dark:bg-orange-950/40 dark:text-orange-200" role="alert" data-testid="board-author-mode-reveal-warning">
                                <i class="pi pi-exclamation-triangle mt-0.5 text-[0.7rem]" aria-hidden="true" />{{ t('board.authorModeToNickname') }}
                            </p>
                        </div>

                        <!-- 말머리·상태 칩 위치(목록 모양 묶음 — post-chip-position-contract) — 사이트 기본 따르기(null)·제목 위·제목 앞·닉네임 아래, 카드마다 작은 미리보기. 저장은 `board.manage` -->
                        <div class="flex flex-col gap-1.5 md:col-span-2" data-field="chipPosition">
                            <span class="text-sm font-medium">{{ t('board.field.chipPosition') }}</span>
                            <BoardChipPositionPicker
                                v-model="form.chipPosition"
                                :label="t('board.field.chipPosition')"
                                inherit
                                :inherit-value="saved.defaults.listChipPosition ?? 'ABOVE'"
                                :disabled="!canManage || saving"
                            />
                            <p class="m-0 text-xs leading-relaxed" :class="serverFields.chipPosition ? 'text-red-600 dark:text-red-400' : 'text-muted-color'" :role="serverFields.chipPosition ? 'alert' : undefined">
                                {{ serverFields.chipPosition || t('board.chipPositionScope') }}
                            </p>
                        </div>

                        <!-- 말머리 모양(목록 모양 묶음 — mobile-nav-prefix-style-contract 1절) — 사이트 기본 따르기(null)·글자·회색 칩·색상 칩, 카드마다 작은 미리보기. 저장은 `board.manage` -->
                        <div class="flex flex-col gap-1.5 md:col-span-2" data-field="prefixStyle">
                            <span class="text-sm font-medium">{{ t('board.field.prefixStyle') }}</span>
                            <BoardPrefixStylePicker
                                v-model="prefixStyleModel"
                                :label="t('board.field.prefixStyle')"
                                inherit
                                :inherit-value="UtilBoard.prefixStyle(saved.defaults.listPrefixStyle)"
                                :disabled="!canManage || saving"
                            />
                            <p class="m-0 text-xs leading-relaxed" :class="serverFields.prefixStyle ? 'text-red-600 dark:text-red-400' : 'text-muted-color'" :role="serverFields.prefixStyle ? 'alert' : undefined">
                                {{ serverFields.prefixStyle || t('board.prefixStyleScope') }}
                            </p>
                        </div>

                        <!-- 글 상세 아래 목록(목록 모양 묶음 — post-detail-board-list-contract) — 끄기 · 게시판 목록과 같은 모양(기본) · 휴대폰은 촘촘한 줄. 게시판마다의 값(사이트 기본 없음). 저장은 `board.manage` -->
                        <div class="flex flex-col gap-1.5 md:col-span-2" data-field="detailList">
                            <span :id="`${idBase}-detail-list`" class="text-sm font-medium">{{ t('board.field.detailList') }}</span>
                            <SelectButton
                                v-model="detailListModel"
                                :options="detailListOptions"
                                option-label="label"
                                option-value="value"
                                :allow-empty="false"
                                size="small"
                                :disabled="!canManage || saving"
                                :aria-labelledby="`${idBase}-detail-list`"
                                :invalid="Boolean(serverFields.detailList)"
                                class="self-start"
                                data-testid="board-detail-list"
                            />
                            <p class="m-0 text-xs leading-relaxed" :class="serverFields.detailList ? 'text-red-600 dark:text-red-400' : 'text-muted-color'" :role="serverFields.detailList ? 'alert' : undefined">
                                {{ serverFields.detailList || t('board.detailListHelp') }}
                            </p>
                        </div>

                        <!-- 글 상세 맨 아래 [인기글]·[최신글] 탭 — PC·휴대폰 각각(post-detail-board-list-contract 「2차」). 정책 칸이라 사이트 기본 따르기·켬·끔, 저장은 `board.settings` -->
                        <BoardSettingField v-for="field in DETAIL_FEED_FIELDS" :key="field" v-bind="policyBind(field)" @update:model-value="(value: BoardFieldValue) => onPolicy(field, value)" />

                        <!-- 표시색 — 자동 · 프리셋 13색 · 직접 고르기 #RRGGBB(shared V188 — 메뉴 글자 색과 같은 부품 `PresetColorPicker`·규칙) -->
                        <div class="flex flex-col gap-1.5 md:col-span-2">
                            <span :id="`${idBase}-color`" class="text-sm font-medium">{{ t('board.field.color') }}</span>
                            <PresetColorPicker
                                v-model="colorModel"
                                :labelledby="`${idBase}-color`"
                                :default-label="t('board.color.AUTO')"
                                :custom-label="t('board.colorCustom')"
                                :pick-label="t('board.colorCustomPick')"
                                :input-label="t('board.colorCustomInput')"
                                :disabled="!canManage || saving"
                                testid-prefix="board-color"
                            />
                            <p class="m-0 text-xs leading-relaxed" :class="textErrorOf('color') ? 'text-red-600 dark:text-red-400' : 'text-muted-color'" :role="textErrorOf('color') ? 'alert' : undefined">
                                {{ textErrorOf('color') || t('board.colorHelp', { name: colorName }) }}
                            </p>
                        </div>

                        <!-- 목록 이모지(mobile-home-list-contract) — 사진 없는 글 줄의 썸네일 자리(홈 최신글·아추! 줄 등). 비우면 게시판 이름 첫 글자. 저장은 `board.manage` -->
                        <LabeledField :label="t('board.field.listEmoji')" :hint="t('board.optional')" :help="t('board.listEmojiHelp')" :error="textErrorOf('listEmoji')">
                            <template #default="{ id, describedBy, invalid }">
                                <InputText
                                    :id="id"
                                    v-model="form.listEmoji"
                                    name="listEmoji"
                                    maxlength="16"
                                    :readonly="!canManage || saving"
                                    :invalid="invalid"
                                    :aria-describedby="describedBy"
                                    autocomplete="off"
                                    class="w-24 text-center text-xl"
                                    data-testid="board-list-emoji"
                                    @update:model-value="clearServer('listEmoji')"
                                />
                            </template>
                        </LabeledField>
                    </div>
                </AppGadget>

                <!-- 2. 글쓰기·댓글 -->
                <AppGadget :title="t('board.section.boardWrite')" anchor="board-write" :changes="changes.write" :invalid="invalidOf(['writeMin', 'commentMin', 'postEditor', 'imageUploadAllowed', 'postJjalAllowed', 'commentEditor', 'commentJjalAllowed', ...RULE_FIELDS, 'writeLock', 'secretMode', 'statusEnabled'])">
                    <div class="grid gap-x-8 gap-y-5 md:grid-cols-2">
                        <BoardSettingField v-for="field in WRITE_FIELDS" :key="field" v-bind="policyBind(field)" :allow-guest="UtilBoard.guestAllowed(saved.kind)" :exclude-grades="field === 'writeMin' && saved.kind === 'DEAL' && firstGradeKey ? [firstGradeKey] : []" :inactive="writeInactive(field)" :note="writeNote(field)" @update:model-value="(value: BoardFieldValue) => onPolicy(field, value)" />
                        <!-- 글 규칙 — 말머리 필수·태그 필수(ai-news-reporter-contract 「뉴스 게시판 글 규칙」, 회원·AI 공통). 정책 칸이라 사이트 기본 따르기·켬·끔 -->
                        <BoardSettingField v-for="field in RULE_FIELDS" :key="field" v-bind="policyBind(field)" :inactive="ruleInactive(field)" :note="ruleInactive(field) ? t('board.inactiveNote.tagsOff') : ''" @update:model-value="(value: BoardFieldValue) => onPolicy(field, value)" />

                        <div class="flex flex-col gap-1.5">
                            <span :id="`${idBase}-lock`" class="text-sm font-medium">{{ t('board.field.writeLock') }}</span>
                            <SelectButton v-model="writeLockModel" :options="writeLockOptions" option-label="label" option-value="value" :allow-empty="false" size="small" :disabled="!canSettings || saving" :aria-labelledby="`${idBase}-lock`" class="self-start" />
                            <p class="m-0 text-xs leading-relaxed" :class="serverFields.writeLock ? 'text-red-600 dark:text-red-400' : 'text-muted-color'">{{ serverFields.writeLock || t('board.writeLockHelp') }}</p>
                        </div>

                        <!-- 비밀글 — 게시판마다의 값(기본 설정에서 물려받지 않는다). 바꿔도 이미 쓴 글의 비밀 여부는 그대로. 일반·소모임 게시판만(핫딜·직접홍보는 숨김 — 서버도 400) -->
                        <div v-if="opsAllowed" class="flex flex-col gap-1.5" data-testid="board-secret-mode">
                            <span :id="`${idBase}-secret`" class="text-sm font-medium">{{ t('board.field.secretMode') }}</span>
                            <SelectButton v-model="secretModeModel" :options="secretModeOptions" option-label="label" option-value="value" :allow-empty="false" size="small" :disabled="!canSettings || saving" :aria-labelledby="`${idBase}-secret`" class="self-start" />
                            <p class="m-0 text-xs leading-relaxed" :class="serverFields.secretMode ? 'text-red-600 dark:text-red-400' : 'text-muted-color'" :role="serverFields.secretMode ? 'alert' : undefined">{{ serverFields.secretMode || t(saved.kind === 'GROUP' ? 'board.secretModeHelpGroup' : 'board.secretModeHelp') }}</p>
                        </div>

                        <!-- 처리 상태 쓰기 — 게시판마다의 값(기본 꺼짐). 일반·소모임 게시판만 -->
                        <div v-if="opsAllowed" class="flex flex-col gap-1.5" data-testid="board-status-enabled">
                            <label class="flex items-center gap-3">
                                <ToggleSwitch v-model="statusEnabledModel" :input-id="`${idBase}-status`" :disabled="!canSettings || saving" class="shrink-0" :aria-describedby="`${idBase}-status-help`" />
                                <span class="text-sm font-medium">{{ t('board.field.statusEnabled') }}</span>
                            </label>
                            <p :id="`${idBase}-status-help`" class="m-0 text-xs leading-relaxed" :class="serverFields.statusEnabled ? 'text-red-600 dark:text-red-400' : 'text-muted-color'" :role="serverFields.statusEnabled ? 'alert' : undefined">
                                {{ serverFields.statusEnabled || t(saved.kind === 'GROUP' ? 'board.statusEnabledHelpGroup' : 'board.statusEnabledHelp') }}
                            </p>
                        </div>
                    </div>
                    <p class="mt-4 flex items-start gap-2 border-t border-(--line) pt-3 text-xs leading-relaxed text-muted-color">
                        <i class="pi pi-info-circle mt-0.5 text-[11px]" aria-hidden="true" />
                        <span>{{ t(UtilBoard.guestAllowed(saved.kind) ? 'board.guestBoardNote' : 'board.guestKindBlocked') }}</span>
                    </p>
                </AppGadget>

                <!-- 3. 말머리 -->
                <AppGadget :title="t('board.section.prefix')" anchor="board-prefix" :changes="changes.prefix" :invalid="prefixErrorCount">
                    <p class="mb-3 text-xs leading-relaxed text-muted-color">{{ t('board.prefixLead') }}</p>
                    <!-- 말머리 자동 고르기(`prefixAuto`, V344 — prefix-auto-contract): 새 글에서 말머리를 안 골랐으면 제목·본문의 「찾는 말」로 골라 둔다. 말머리마다 찾는 말은 아래 카드·행에 -->
                    <div class="mb-4 flex items-start gap-2 rounded-lg border border-(--line) px-3 py-2.5">
                        <ToggleSwitch v-model="form.prefixAuto" :input-id="`${idBase}-prefix-auto`" :disabled="!canManage || saving" class="shrink-0" data-testid="board-prefix-auto" />
                        <label :for="`${idBase}-prefix-auto`" class="flex flex-col gap-0.5">
                            <span class="text-sm">{{ t('board.prefixAuto') }}</span>
                            <span class="text-xs leading-relaxed text-muted-color">{{ t('board.prefixAutoHelp') }}</span>
                        </label>
                    </div>
                    <!-- 말머리 기본 양식 안내 — 양식이 있을 때만 -->
                    <p v-if="form.writeTemplates.length" class="-mt-1 mb-3 text-xs leading-relaxed text-muted-color">{{ t('board.prefixTemplateHelp') }}</p>

                    <h3 class="mb-2 text-[13px] font-medium">{{ t('board.commonPrefixTitle') }}</h3>
                    <!-- 공통 말머리 — 켜기·끄기 · 지우기(저장 전까지 되돌리기) · 다시 넣기(board-lineup-contract 「공통 말머리 지우기·다시 넣기」). 글이 있는 말머리는 휴지통이 잠기고, 체험단은 자물쇠 -->
                    <div class="mb-5">
                        <ul class="m-0 grid list-none gap-2 p-0 sm:grid-cols-2" data-testid="board-common-prefixes">
                            <li
                                v-for="p in form.commonPrefixes"
                                :key="p.common"
                                class="flex min-h-11 flex-wrap items-center gap-2 rounded-lg border px-3 py-2"
                                :class="p.removed ? 'border-dashed border-red-400 bg-red-50 dark:border-red-500/60 dark:bg-red-500/10' : 'border-(--line)'"
                                :data-testid="`common-prefix-${p.common}`"
                            >
                                <span class="min-w-0 flex-1 truncate text-[13px] font-medium" :class="{ 'text-muted-color line-through': p.removed }">{{ t(`board.commonPrefix.${p.common}`) }}</span>
                                <template v-if="p.removed">
                                    <span class="text-[11px] text-red-600 dark:text-red-400">{{ t('board.commonPrefixRemoving') }}</span>
                                    <Button type="button" :label="t('board.commonPrefixUndo')" size="small" variant="link" class="p-0! text-xs" :disabled="!canManage || saving" :aria-label="t('board.commonPrefixUndoName', { name: t(`board.commonPrefix.${p.common}`) })" @click="p.removed = false" />
                                </template>
                                <template v-else>
                                    <Tag v-if="p.staffOnly" class="board-tag" :value="t('board.staffOnly')" severity="secondary" />
                                    <span class="text-[11px] tabular-nums text-muted-color">{{ p.id ? t('board.usageCount', { n: p.usageCount }) : t('board.commonPrefixReadded') }}</span>
                                    <ToggleSwitch v-model="p.active" :disabled="!canManage || saving" :aria-label="t('board.prefixActive', { name: t(`board.commonPrefix.${p.common}`) })" />
                                    <span v-if="p.common === 'TRIAL'" v-tooltip.top="t('board.commonPrefixTrialLocked', { name: t('board.commonPrefix.TRIAL') })" class="inline-flex size-8 items-center justify-center text-muted-color" role="img" :aria-label="t('board.commonPrefixLocked', { name: t('board.commonPrefix.TRIAL') })">
                                        <i class="pi pi-lock text-[13px]" aria-hidden="true" />
                                    </span>
                                    <span v-else v-tooltip.top="UtilBoard.commonRemovable(p) ? undefined : t('board.prefixInUse', { n: p.usageCount })" class="inline-flex">
                                        <Button
                                            type="button"
                                            icon="pi pi-trash"
                                            size="small"
                                            severity="danger"
                                            variant="text"
                                            rounded
                                            :aria-label="t('board.commonPrefixRemove', { name: t(`board.commonPrefix.${p.common}`) })"
                                            :aria-description="UtilBoard.commonRemovable(p) ? undefined : t('board.prefixInUse', { n: p.usageCount })"
                                            :disabled="!canManage || saving || !UtilBoard.commonRemovable(p)"
                                            @click="removeCommonPrefix(p.common)"
                                        />
                                    </span>
                                    <!-- 기본 양식 — 고르면 글쓰기에서 이 말머리를 고를 때 본문이 비었으면 이 양식으로 채운다. 카드 아래 줄 -->
                                    <div v-if="form.writeTemplates.length" class="order-last flex basis-full flex-col gap-1">
                                        <Select
                                            :model-value="p.templateKey"
                                            :options="prefixTemplateOptions"
                                            option-label="label"
                                            option-value="value"
                                            size="small"
                                            :invalid="Boolean(commonTemplateErrorOf(p.common))"
                                            :disabled="!canManage || saving"
                                            :aria-label="t('board.prefixTemplate', { name: t(`board.commonPrefix.${p.common}`) })"
                                            :data-testid="`common-prefix-template-${p.common}`"
                                            @update:model-value="setCommonPrefixTemplate(p, $event)"
                                        />
                                        <p v-if="commonTemplateErrorOf(p.common)" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ commonTemplateErrorOf(p.common) }}</p>
                                    </div>
                                    <!-- 찾는 말(말머리 자동 고르기) — 체험단은 자동 대상이 아니라 감춘다 -->
                                    <BoardPrefixKeywords
                                        v-if="p.common !== 'TRIAL' && p.common !== 'NOTICE'"
                                        v-model="p.keywords"
                                        class="order-last basis-full"
                                        :name="t(`board.commonPrefix.${p.common}`)"
                                        :disabled="!canManage || saving"
                                        :error="commonKeywordErrorOf(p.common)"
                                        :testid="`common-prefix-keywords-${p.common}`"
                                    />
                                </template>
                            </li>
                        </ul>
                        <!-- 지울 수 없는 까닭 — 글이 있는 말머리 · 체험단 -->
                        <ul v-if="commonLockedNotes.length" class="m-0 mt-2 flex list-none flex-col gap-1 p-0">
                            <li v-for="note in commonLockedNotes" :key="note.key" class="flex items-start gap-1.5 text-xs leading-relaxed text-muted-color">
                                <i class="pi mt-0.5 text-[11px]" :class="note.icon" aria-hidden="true" />
                                <span>{{ note.text }}</span>
                            </li>
                        </ul>
                        <p v-if="serverFields.commonPrefixes" role="alert" class="m-0 mt-2 text-xs text-red-600 dark:text-red-400">{{ serverFields.commonPrefixes }}</p>
                        <!-- 지운 공통 말머리 다시 넣기 — 공통 4개 중 이 게시판에 없는 것(빠진 게 없으면 줄을 그리지 않는다) -->
                        <div v-if="missingCommon.length" class="mt-3 flex flex-wrap items-center gap-2" data-testid="board-common-prefix-readd">
                            <span class="text-xs text-muted-color">{{ t('board.commonPrefixReaddTitle') }}</span>
                            <Button
                                v-for="key in missingCommon"
                                :key="key"
                                type="button"
                                :label="t(`board.commonPrefix.${key}`)"
                                icon="pi pi-plus"
                                size="small"
                                severity="secondary"
                                variant="outlined"
                                :disabled="!canManage || saving"
                                :aria-label="t('board.commonPrefixReadd', { name: t(`board.commonPrefix.${key}`) })"
                                :data-testid="`common-prefix-readd-${key}`"
                                @click="readdCommonPrefix(key)"
                            />
                        </div>
                    </div>

                    <div class="mb-2 flex flex-wrap items-center gap-2">
                        <h3 class="text-[13px] font-medium">{{ t('board.ownPrefixTitle') }}</h3>
                        <span class="text-xs tabular-nums" :class="activeOwn > UtilBoard.PREFIX_ACTIVE_MAX ? 'text-red-600 dark:text-red-400' : 'text-muted-color'">{{ t('board.prefixActiveCount', { n: activeOwn, max: UtilBoard.PREFIX_ACTIVE_MAX }) }}</span>
                    </div>
                    <p v-if="serverFields.prefixes" role="alert" class="mb-2 text-xs text-red-600 dark:text-red-400">{{ serverFields.prefixes }}</p>

                    <ul v-if="form.prefixes.length" class="m-0 flex list-none flex-col divide-y divide-(--line) border-y border-(--line) p-0">
                        <li v-for="(p, i) in form.prefixes" :key="p.key" class="flex flex-col gap-2 py-3">
                            <div class="flex flex-wrap items-start gap-x-3 gap-y-2">
                                <div class="flex min-w-0 flex-1 basis-48 flex-col gap-1">
                                    <InputText
                                        v-model="p.name"
                                        :name="`prefix-${p.key}`"
                                        size="small"
                                        :readonly="!canManage || saving"
                                        :invalid="Boolean(prefixErrorOf(p, i))"
                                        :placeholder="t('board.prefixNamePlaceholder')"
                                        :aria-label="t('board.prefixName', { n: i + 1 })"
                                        :aria-describedby="prefixErrorOf(p, i) ? `${idBase}-pe-${p.key}` : undefined"
                                        autocomplete="off"
                                        fluid
                                    />
                                    <p v-if="prefixErrorOf(p, i)" :id="`${idBase}-pe-${p.key}`" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ prefixErrorOf(p, i) }}</p>
                                </div>
                                <!-- 말머리 색 — 단추(지금 색 점 + 이름)를 누르면 게시판 표시색과 같은 고르기 줄(`PresetColorPicker` — 자동 · 13색 · 직접 고르기 #RRGGBB)이 팝오버로 뜬다(mobile-nav-prefix-style-contract 2절) -->
                                <Button
                                    type="button"
                                    size="small"
                                    severity="secondary"
                                    variant="outlined"
                                    class="w-36 justify-start!"
                                    :disabled="!canManage || saving"
                                    :aria-label="t('board.prefixColor', { name: p.name || t('board.prefixUnnamed') })"
                                    aria-haspopup="dialog"
                                    :aria-expanded="prefixColorKey === p.key"
                                    :data-testid="`prefix-color-${p.key}`"
                                    @click="(event: Event) => openPrefixColor(event, p.key)"
                                >
                                    <span class="inline-flex min-w-0 items-center gap-1.5 text-sm">
                                        <span class="size-2.5 shrink-0 rounded-full" :class="p.color ? '' : 'border border-dashed border-(--line-strong)'" :style="p.color ? { background: UtilBoard.colorVar(p.color) ?? undefined } : undefined" aria-hidden="true" />
                                        <span class="truncate" :class="{ 'font-mono': p.color && !(UtilBoard.COLORS as readonly string[]).includes(p.color) }">{{ prefixColorName(p.color) }}</span>
                                    </span>
                                </Button>
                                <!-- 기본 양식 — 「안내문」의 양식 이름 중 하나 또는 없음(오류는 말머리 이름 칸 아래 — `prefixErrorOf`) -->
                                <Select
                                    v-if="form.writeTemplates.length"
                                    v-model="p.templateKey"
                                    :options="prefixTemplateOptions"
                                    option-label="label"
                                    option-value="value"
                                    size="small"
                                    class="w-44"
                                    :disabled="!canManage || saving"
                                    :aria-label="t('board.prefixTemplate', { name: p.name || t('board.prefixUnnamed') })"
                                    :data-testid="`prefix-template-${p.key}`"
                                />
                                <div class="flex h-8 items-center gap-1.5">
                                    <Checkbox v-model="p.staffOnly" binary :input-id="`${idBase}-so-${p.key}`" :disabled="!canManage || saving" />
                                    <label :for="`${idBase}-so-${p.key}`" class="text-[13px]">{{ t('board.staffOnly') }}</label>
                                </div>
                                <div v-if="form.allowAdult" v-tooltip.top="t('board.adultOnlyHelp')" class="flex h-8 items-center gap-1.5" data-testid="board-prefix-adult-only">
                                    <Checkbox v-model="p.adultOnly" binary :input-id="`${idBase}-ao-${p.key}`" :disabled="!canManage || saving" :aria-describedby="`${idBase}-aoh-${p.key}`" />
                                    <label :for="`${idBase}-ao-${p.key}`" class="text-[13px]">{{ t('board.adultOnly') }}</label>
                                    <span :id="`${idBase}-aoh-${p.key}`" class="sr-only">{{ t('board.adultOnlyHelp') }}</span>
                                </div>
                                <div class="flex h-8 items-center gap-1.5">
                                    <span v-tooltip.top="!p.active && activeOwn >= UtilBoard.PREFIX_ACTIVE_MAX ? t('board.prefixActiveLimit', { max: UtilBoard.PREFIX_ACTIVE_MAX }) : undefined" class="inline-flex">
                                        <ToggleSwitch v-model="p.active" :input-id="`${idBase}-pa-${p.key}`" :disabled="!canManage || saving || (!p.active && activeOwn >= UtilBoard.PREFIX_ACTIVE_MAX)" />
                                    </span>
                                    <label :for="`${idBase}-pa-${p.key}`" class="text-[13px]">{{ t('board.inUse') }}</label>
                                </div>
                                <div v-if="canManage" class="ml-auto flex h-8 items-center gap-0.5">
                                    <Button type="button" icon="pi pi-arrow-up" size="small" severity="secondary" variant="text" rounded :aria-label="t('board.moveUp', { name: p.name || t('board.prefixUnnamed') })" :disabled="saving || i === 0" @click="movePrefix(i, -1)" />
                                    <Button type="button" icon="pi pi-arrow-down" size="small" severity="secondary" variant="text" rounded :aria-label="t('board.moveDown', { name: p.name || t('board.prefixUnnamed') })" :disabled="saving || i === form.prefixes.length - 1" @click="movePrefix(i, 1)" />
                                    <span v-tooltip.top="p.usageCount > 0 ? t('board.prefixInUse', { n: p.usageCount }) : undefined" class="inline-flex">
                                        <Button type="button" icon="pi pi-trash" size="small" severity="danger" variant="text" rounded :aria-label="t('board.prefixRemove', { name: p.name || t('board.prefixUnnamed') })" :aria-description="p.usageCount > 0 ? t('board.prefixInUse', { n: p.usageCount }) : undefined" :disabled="saving || p.usageCount > 0" @click="removePrefix(i)" />
                                    </span>
                                </div>
                            </div>
                            <BoardPrefixKeywords v-model="p.keywords" :name="p.name || t('board.prefixUnnamed')" :disabled="!canManage || saving" :error="prefixKeywordErrorOf(p, i)" :testid="`prefix-keywords-${p.key}`" />
                            <p class="m-0 text-[11px] text-muted-color">
                                {{ p.id ? t('board.usageCount', { n: p.usageCount }) : t('board.newPrefix') }}<template v-if="p.usageCount > 0"> · {{ t('board.prefixInUseShort') }}</template>
                            </p>
                        </li>
                    </ul>
                    <p v-else class="m-0 rounded-lg border border-dashed border-(--line) py-4 text-center text-xs text-muted-color">{{ t('board.noOwnPrefix') }}</p>

                    <!-- 말머리 색 팝오버 — 행마다 단추가 같은 팝오버 하나를 연다(연 행은 `prefixColorKey`). Esc 로 닫고 초점은 단추로 돌아간다(PrimeVue Popover) -->
                    <Popover ref="prefixColorPanel" :aria-labelledby="`${idBase}-pc-title`" @hide="prefixColorKey = null">
                        <div class="flex w-80 max-w-[calc(100vw-2rem)] flex-col gap-2" data-testid="prefix-color-panel">
                            <h3 :id="`${idBase}-pc-title`" class="m-0 text-sm font-semibold">{{ t('board.prefixColor', { name: prefixColorRow?.name || t('board.prefixUnnamed') }) }}</h3>
                            <PresetColorPicker
                                v-if="prefixColorRow"
                                v-model="prefixColorModel"
                                :labelledby="`${idBase}-pc-title`"
                                :default-label="t('board.color.AUTO')"
                                :custom-label="t('board.colorCustom')"
                                :pick-label="t('board.prefixColorCustomPick')"
                                :input-label="t('board.prefixColorCustomInput')"
                                :disabled="!canManage || saving"
                                testid-prefix="prefix-color"
                            />
                            <p class="m-0 text-xs leading-relaxed text-muted-color">{{ t('board.prefixColorHelp') }}</p>
                        </div>
                    </Popover>

                    <div v-if="canManage" class="mt-3 flex flex-wrap items-center gap-3">
                        <span v-tooltip.top="activeOwn >= UtilBoard.PREFIX_ACTIVE_MAX ? t('board.prefixActiveLimit', { max: UtilBoard.PREFIX_ACTIVE_MAX }) : undefined" class="inline-flex">
                            <Button type="button" :label="t('board.addPrefix')" icon="pi pi-plus" size="small" severity="secondary" variant="outlined" :disabled="saving || activeOwn >= UtilBoard.PREFIX_ACTIVE_MAX" @click="addPrefix" />
                        </span>
                        <span v-if="activeOwn >= UtilBoard.PREFIX_ACTIVE_MAX" class="text-xs text-muted-color">{{ t('board.prefixActiveLimit', { max: UtilBoard.PREFIX_ACTIVE_MAX }) }}</span>
                    </div>
                </AppGadget>

                <!-- 4. 안내문 — 평문 textarea(원본은 정화된 HTML·이미지 5장, 에디터는 후속). 글 양식은 새 글 본문에 미리 채우는 평문(2,000자, 2026-11-06) -->
                <AppGadget :title="t('board.section.guide')" anchor="board-guide" :changes="changes.guide" :invalid="invalidOf(['introText', 'writeGuideText']) + templateErrorCount + serverTemplateErrorCount">
                    <div class="grid gap-x-8 gap-y-4 md:grid-cols-2">
                        <LabeledField v-for="field in GUIDE_FIELDS" :key="field" :label="t(`board.field.${field}`)" :help="t(`board.fieldHelp.${field}`)" :error="textErrorOf(field)">
                            <template #aside>
                                <span class="text-xs tabular-nums" :class="UtilBoard.textLength(form[field]) > guideMax(field) ? 'text-red-600 dark:text-red-400' : 'text-muted-color'">{{ UtilBoard.textLength(form[field]) }} / {{ guideMax(field) }}</span>
                            </template>
                            <template #default="{ id, describedBy, invalid }">
                                <Textarea :id="id" v-model="form[field]" :name="field" rows="4" auto-resize :readonly="!canSettings || saving" :invalid="invalid" :aria-describedby="describedBy" fluid />
                            </template>
                        </LabeledField>

                        <!-- 글쓰기 안내문 자리(`writeGuideInBody`, V318) — 켜면 새 글 빈 본문의 안내 글자로(본문을 누르면 사라짐), 끄면 글쓰기 화면 맨 위 상자 -->
                        <div class="flex items-start gap-2 md:col-span-2">
                            <ToggleSwitch v-model="form.writeGuideInBody" :input-id="`${idBase}-guide-body`" :disabled="!canSettings || saving" class="shrink-0" data-testid="board-guide-in-body" />
                            <label :for="`${idBase}-guide-body`" class="flex flex-col gap-0.5">
                                <span class="text-sm">{{ t('board.field.writeGuideInBody') }}</span>
                                <span class="text-xs text-muted-color">{{ t('board.fieldHelp.writeGuideInBody') }}</span>
                            </label>
                        </div>

                        <!-- 글 양식 목록(`writeTemplates`): 이름 + 평문 본문, 최대 8. 맨 위 양식이 새 글 본문에 미리 채워진다, 나머지는 글쓰기의 「양식」 단추로 고른다 -->
                        <div class="flex flex-col gap-2 md:col-span-2" data-testid="board-write-templates">
                            <div class="flex flex-wrap items-center gap-2">
                                <h3 :id="`${idBase}-tpl-title`" class="m-0 text-sm font-medium">{{ t('board.field.writeTemplate') }}</h3>
                                <span class="text-xs tabular-nums text-muted-color">{{ t('board.templateCount', { n: form.writeTemplates.length, max: UtilBoard.TEMPLATES_MAX }) }}</span>
                            </div>
                            <p class="m-0 text-xs leading-relaxed text-muted-color">{{ t('board.fieldHelp.writeTemplates') }}</p>
                            <ul v-if="form.writeTemplates.length" class="m-0 flex list-none flex-col gap-3 p-0" :aria-labelledby="`${idBase}-tpl-title`">
                                <li v-for="(item, i) in form.writeTemplates" :key="item.key" class="flex flex-col gap-2 rounded-lg border border-(--line) p-3" :data-testid="`board-template-${i}`">
                                    <div class="flex flex-wrap items-start gap-x-3 gap-y-2">
                                        <div class="flex min-w-0 flex-1 basis-48 flex-col gap-1">
                                            <InputText
                                                :model-value="item.name"
                                                :name="`template-name-${item.key}`"
                                                size="small"
                                                :maxlength="UtilBoard.TEMPLATE_NAME_MAX"
                                                :readonly="!canSettings || saving"
                                                :invalid="Boolean(templateErrorOf(item.key, 'name'))"
                                                :placeholder="t('board.templateNamePlaceholder')"
                                                :aria-label="t('board.templateName', { n: i + 1 })"
                                                :aria-describedby="templateErrorOf(item.key, 'name') ? `${idBase}-tn-${item.key}` : undefined"
                                                autocomplete="off"
                                                fluid
                                                @update:model-value="setTemplate(i, { name: String($event ?? '') })"
                                            />
                                            <p v-if="templateErrorOf(item.key, 'name')" :id="`${idBase}-tn-${item.key}`" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ templateErrorOf(item.key, 'name') }}</p>
                                        </div>
                                        <Tag v-if="i === 0" class="board-tag" :value="t('board.templateFirst')" severity="info" />
                                        <div v-if="canSettings" class="ml-auto flex h-8 items-center gap-0.5">
                                            <Button type="button" icon="pi pi-arrow-up" size="small" severity="secondary" variant="text" rounded :aria-label="t('board.moveUp', { name: item.name || t('board.templateUnnamed') })" :disabled="saving || i === 0" @click="moveTemplate(i, -1)" />
                                            <Button type="button" icon="pi pi-arrow-down" size="small" severity="secondary" variant="text" rounded :aria-label="t('board.moveDown', { name: item.name || t('board.templateUnnamed') })" :disabled="saving || i === form.writeTemplates.length - 1" @click="moveTemplate(i, 1)" />
                                            <Button type="button" icon="pi pi-trash" size="small" severity="danger" variant="text" rounded :aria-label="t('board.templateRemove', { name: item.name || t('board.templateUnnamed') })" :disabled="saving" @click="removeTemplate(i)" />
                                        </div>
                                    </div>
                                    <Textarea
                                        :model-value="item.content"
                                        :name="`template-content-${item.key}`"
                                        rows="6"
                                        auto-resize
                                        :readonly="!canSettings || saving"
                                        :invalid="Boolean(templateErrorOf(item.key, 'content'))"
                                        :aria-label="t('board.templateContent', { name: item.name || t('board.templateUnnamed') })"
                                        :placeholder="t('board.templateContentPlaceholder')"
                                        fluid
                                        @update:model-value="setTemplate(i, { content: String($event ?? '') })"
                                    />
                                    <div class="flex items-start justify-between gap-2 text-xs">
                                        <p class="m-0" :class="templateErrorOf(item.key, 'content') ? 'text-red-600 dark:text-red-400' : 'text-muted-color'" :role="templateErrorOf(item.key, 'content') ? 'alert' : undefined">{{ templateErrorOf(item.key, 'content') || templatePrefixNote(item.key) }}</p>
                                        <span class="shrink-0 tabular-nums" :class="UtilBoard.textLength(item.content) > UtilBoard.TEMPLATE_MAX ? 'text-red-600 dark:text-red-400' : 'text-muted-color'">{{ UtilBoard.textLength(item.content) }} / {{ UtilBoard.TEMPLATE_MAX }}</span>
                                    </div>
                                </li>
                            </ul>
                            <p v-else class="m-0 rounded-lg border border-dashed border-(--line) py-4 text-center text-xs text-muted-color">{{ t('board.noTemplate') }}</p>
                            <p v-if="serverFields.writeTemplates" role="alert" class="m-0 text-xs text-red-600 dark:text-red-400">{{ serverFields.writeTemplates }}</p>
                            <div v-if="canSettings" class="flex flex-wrap items-center gap-3">
                                <Button type="button" :label="t('board.addTemplate')" icon="pi pi-plus" size="small" severity="secondary" variant="outlined" :disabled="saving || form.writeTemplates.length >= UtilBoard.TEMPLATES_MAX" data-testid="board-template-add" @click="addTemplate" />
                                <span v-if="form.writeTemplates.length >= UtilBoard.TEMPLATES_MAX" class="text-xs text-muted-color">{{ t('board.templateLimit', { max: UtilBoard.TEMPLATES_MAX }) }}</span>
                            </div>
                        </div>
                    </div>
                </AppGadget>

                <!-- 5. 노출 -->
                <AppGadget :title="t('board.section.exposure')" anchor="board-exposure" :changes="changes.exposure" :invalid="invalidOf([...EXPOSURE_FIELDS, 'gadgetExclusions', 'adsHidden'])">
                    <div class="grid gap-x-8 gap-y-5 md:grid-cols-2">
                        <BoardSettingField v-for="field in EXPOSURE_FIELDS" :key="field" v-bind="policyBind(field)" @update:model-value="(value: BoardFieldValue) => onPolicy(field, value)" />

                        <!-- 가젯 노출 금지 — 게시판마다의 값(기본값 따름 없음). 고른 가젯에 이 게시판 글을 내지 않는다. 가젯 목록·이름은 서버가 준다 -->
                        <div class="flex flex-col gap-1.5" role="group" :aria-labelledby="`${idBase}-gadget`" :aria-describedby="`${idBase}-gadget-help`">
                            <span :id="`${idBase}-gadget`" class="text-sm font-medium">{{ t('board.field.gadgetExclusions') }}</span>
                            <ul v-if="saved.gadgets?.length" class="m-0 flex min-h-8 list-none flex-wrap items-center gap-x-5 gap-y-2 p-0">
                                <li v-for="g in saved.gadgets" :key="g.key" class="flex items-center gap-1.5">
                                    <Checkbox v-model="gadgetModel" :value="g.key" :input-id="`${idBase}-gadget-${g.key}`" :disabled="!canSettings || saving" />
                                    <label :for="`${idBase}-gadget-${g.key}`" class="text-[13px]">{{ g.label }}</label>
                                </li>
                            </ul>
                            <p :id="`${idBase}-gadget-help`" class="m-0 text-xs leading-relaxed" :class="serverFields.gadgetExclusions ? 'text-red-600 dark:text-red-400' : 'text-muted-color'" :role="serverFields.gadgetExclusions ? 'alert' : undefined">
                                {{ serverFields.gadgetExclusions || t('board.fieldHelp.gadgetExclusions') }}
                            </p>
                        </div>

                        <!-- 광고 숨김 — 게시판마다의 값(기본값 따름 없음). 목록 한 줄·글 보기·핫딜 노출·날개 배너 광고를 내지 않는다 -->
                        <div class="flex items-start gap-2">
                            <ToggleSwitch v-model="adsHiddenModel" :input-id="`${idBase}-ads-hidden`" :disabled="!canSettings || saving" class="shrink-0" :aria-describedby="`${idBase}-ads-hidden-help`" />
                            <label :for="`${idBase}-ads-hidden`" class="flex flex-col gap-0.5">
                                <span class="text-sm">{{ t('board.field.adsHidden') }}</span>
                                <span :id="`${idBase}-ads-hidden-help`" class="text-xs leading-relaxed" :class="serverFields.adsHidden ? 'text-red-600 dark:text-red-400' : 'text-muted-color'" :role="serverFields.adsHidden ? 'alert' : undefined">
                                    {{ serverFields.adsHidden || t(saved.kind === 'GROUP' ? 'board.fieldHelp.adsHiddenGroup' : 'board.fieldHelp.adsHidden') }}
                                </span>
                            </label>
                        </div>
                    </div>
                </AppGadget>

                <!-- 6. 보호 · 댓글 공개 시간 · 포인트 · 신고 -->
                <AppGadget :title="t('board.section.boardProtect')" anchor="board-protect" :changes="changes.protect" :invalid="invalidOf([...PROTECT_FIELDS])">
                    <div class="grid gap-x-8 gap-y-5 md:grid-cols-2">
                        <BoardSettingField
                            v-for="field in PROTECT_FIELDS"
                            :key="field"
                            v-bind="policyBind(field)"
                            :inactive="protectInactive(field)"
                            :note="protectNote(field)"
                            :detail="field === 'pointMode' ? pointTierLine : ''"
                            @update:model-value="(value: BoardFieldValue) => onPolicy(field, value)"
                        />
                    </div>
                    <p class="mt-4 flex items-start gap-2 border-t border-(--line) pt-3 text-xs leading-relaxed text-muted-color">
                        <i class="pi pi-lock mt-0.5 text-[11px]" aria-hidden="true" />
                        <span>{{ t('board.reportFixed') }}</span>
                    </p>
                </AppGadget>

                <!-- 7. 찬반 토론·댓글 추천 — 글쓴이 토론(`debateEnabled`) · 글쓴이 투표(`pollEnabled`) · 글쓴이 대표 이미지 고르기(`authorThumbnailEnabled`) · 태그 쓰기(`tagsEnabled` — post-tags-contract) · 비추천 켬 · 추천/비추천 이름(비우면 기본 설정 따름) · 고정 요청 확인자. 토론 의견도 이 게시판 설정을 따른다 -->
                <AppGadget :title="t('board.section.reaction')" anchor="board-reaction" :changes="changes.reaction" :invalid="invalidOf([...REACTION_FIELDS]) + serverSuggestedTagErrorCount">
                    <div class="grid gap-x-8 gap-y-5 md:grid-cols-2">
                        <BoardSettingField
                            v-for="field in REACTION_FIELDS"
                            :key="field"
                            v-bind="policyBind(field)"
                            :inactive="reactionInactive(field)"
                            :note="reactionNote(field)"
                            :help="UtilBoard.isLabel(field) ? t(`board.fieldHelpBoard.${field}`) : ''"
                            @update:model-value="(value: BoardFieldValue) => onPolicy(field, value)"
                        />

                        <!-- 추천 태그(`suggestedTags`): 운영자가 미리 정하는 태그(최대 10, 글 태그 규칙 `UtilTag`). 쓴 태그가 쌓이기 전까지 글쓰기 추천 칩에 보인다. 태그 쓰기(유효값)가 꺼져 있으면 흐리게 -->
                        <div class="flex flex-col gap-1.5 md:col-span-2" :class="{ 'opacity-60': !tagsOn }" data-testid="board-suggested-tags">
                            <div class="flex items-baseline justify-between gap-2">
                                <label :for="`${idBase}-stags`" class="text-sm font-medium">{{ t('board.field.suggestedTags') }}</label>
                                <span class="text-xs tabular-nums text-muted-color">{{ form.suggestedTags.length }} / {{ UtilBoard.SUGGESTED_TAGS_MAX }}</span>
                            </div>
                            <div class="flex flex-wrap items-center gap-1.5">
                                <span v-for="(tag, i) in form.suggestedTags" :key="tag" class="inline-flex min-h-7 items-center gap-0.5 rounded-full border border-(--line) pl-2.5 pr-0.5 text-xs leading-none">
                                    <span><span class="text-muted-color" aria-hidden="true">#</span>{{ tag }}</span>
                                    <Button type="button" icon="pi pi-times" size="small" severity="secondary" variant="text" rounded class="size-6! p-0!" :aria-label="t('board.suggestedTagRemove', { name: tag })" :disabled="!canSettings || saving" @click="removeSuggestedTag(i)" />
                                </span>
                                <InputText
                                    v-if="canSettings"
                                    :id="`${idBase}-stags`"
                                    v-model="suggestedTagText"
                                    size="small"
                                    class="w-48"
                                    maxlength="40"
                                    :placeholder="t('board.suggestedTagPlaceholder')"
                                    :invalid="Boolean(suggestedTagProblemText)"
                                    :disabled="saving || form.suggestedTags.length >= UtilBoard.SUGGESTED_TAGS_MAX"
                                    :aria-describedby="`${idBase}-stags-help`"
                                    autocomplete="off"
                                    enterkeyhint="done"
                                    @keydown="onSuggestedTagKey"
                                    @blur="addSuggestedTag(suggestedTagText)"
                                />
                            </div>
                            <p :id="`${idBase}-stags-help`" class="m-0 text-xs leading-relaxed" :class="suggestedTagProblemText ? 'text-red-600 dark:text-red-400' : 'text-muted-color'" :role="suggestedTagProblemText ? 'alert' : undefined">
                                {{ suggestedTagProblemText || (tagsOn ? t('board.suggestedTagsHelp', { max: UtilBoard.SUGGESTED_TAGS_MAX, len: UtilTag.LEN_MAX }) : t('board.suggestedTagsOff')) }}
                            </p>
                        </div>
                    </div>
                    <p class="mt-4 flex items-start gap-2 border-t border-(--line) pt-3 text-xs leading-relaxed text-muted-color">
                        <i class="pi pi-info-circle mt-0.5 text-[11px]" aria-hidden="true" />
                        <span>{{ t('board.note.reactionDebate') }}</span>
                    </p>
                </AppGadget>

                <!-- 8. 게시판 매니저·스텝 — 지정/해제는 바로, 한도 칸은 저장 줄로 -->
                <AppGadget :title="t('board.section.staff')" anchor="board-staff" :changes="changes.staff" :invalid="invalidOf([...STAFF_LIMIT_FIELDS])">
                    <Message v-if="!UtilBoard.staffAssignable(saved.kind)" severity="warn" :closable="false" size="small" class="mb-4">{{ t('board.staffKindBlocked') }}</Message>
                    <p class="mb-4 text-xs leading-relaxed text-muted-color">{{ t('board.staffLead') }}</p>

                    <div v-if="staffLoading && !staff" class="flex flex-col gap-2" role="status" :aria-label="t('common.loading')">
                        <Skeleton v-for="n in 2" :key="n" height="2.75rem" />
                    </div>
                    <div v-else-if="!staff" class="flex flex-wrap items-center gap-3 rounded-lg border border-(--line) px-3 py-3 text-sm">
                        <span class="text-red-600 dark:text-red-400" role="alert">{{ t('board.staffLoadFailed') }} — {{ staffError }}</span>
                        <Button type="button" :label="t('common.retry')" icon="pi pi-refresh" size="small" severity="secondary" variant="outlined" :loading="staffLoading" @click="loadStaff" />
                    </div>
                    <div v-else class="grid gap-6 lg:grid-cols-2">
                        <section v-for="role in ROLES" :key="role" :aria-labelledby="`${idBase}-role-${role}`" class="flex flex-col gap-2">
                            <div class="flex flex-wrap items-center gap-2">
                                <h3 :id="`${idBase}-role-${role}`" class="text-[13px] font-medium">{{ t(`board.role.${role}`) }}</h3>
                                <span class="text-xs tabular-nums text-muted-color">{{ t('board.staffCap', { n: staffOfRole(role).length, max: capOf(role) }) }}</span>
                                <span v-if="canStaffManage" v-tooltip.top="appointBlockedReason(role) || undefined" class="ml-auto inline-flex">
                                    <Button type="button" :label="t('board.appoint')" icon="pi pi-user-plus" size="small" severity="secondary" variant="outlined" :disabled="Boolean(appointBlockedReason(role)) || staffBusy" :aria-description="appointBlockedReason(role) || undefined" @click="openAppoint(role)" />
                                </span>
                            </div>
                            <ul v-if="staffOfRole(role).length" class="m-0 flex list-none flex-col divide-y divide-(--line) border-y border-(--line) p-0">
                                <li v-for="m in staffOfRole(role)" :key="m.memberId" class="flex items-center gap-3 py-2">
                                    <div class="min-w-0 flex-1">
                                        <div class="flex items-center gap-2">
                                            <span class="truncate text-[13px] font-medium">{{ m.nickname }}</span>
                                            <GradeBadge v-bind="appearance.badgeOf(m.gradeKey)" size="small" />
                                        </div>
                                        <p class="m-0 text-[11px] text-muted-color">{{ t('board.appointedLine', { at: time.date(m.appointedAt), by: m.appointedBy || '—' }) }}</p>
                                    </div>
                                    <Button v-if="canStaffManage" type="button" :label="t('board.release')" size="small" severity="danger" variant="text" :disabled="staffBusy" :aria-label="t('board.releaseOf', { name: m.nickname })" @click="release(m)" />
                                </li>
                            </ul>
                            <p v-else class="m-0 rounded-lg border border-dashed border-(--line) py-3 text-center text-xs text-muted-color">{{ t('board.noStaff') }}</p>
                        </section>
                    </div>

                    <h3 class="mt-6 mb-1 text-[13px] font-medium">{{ t('board.staffLimitTitle') }}</h3>
                    <p class="mb-3 text-xs leading-relaxed text-muted-color">{{ t('board.staffLimitLead') }}</p>
                    <div class="grid gap-x-8 gap-y-5 md:grid-cols-2">
                        <BoardSettingField v-for="field in STAFF_LIMIT_FIELDS" :key="field" v-bind="policyBind(field)" @update:model-value="(value: BoardFieldValue) => onPolicy(field, value)" />
                    </div>
                </AppGadget>

                <!-- 9. 위험 구역 — 바로 동작 -->
                <AppGadget v-if="canManage || canDelete" :title="t('board.section.danger')" anchor="board-danger">
                    <ul class="m-0 flex list-none flex-col divide-y divide-(--line) p-0">
                        <li v-if="canManage" class="flex flex-wrap items-center gap-3 py-3 first:pt-0">
                            <div class="min-w-0 flex-1 basis-64">
                                <p class="m-0 text-sm font-medium">{{ t(saved.active ? 'board.deactivateTitleShort' : 'board.activateTitleShort') }}</p>
                                <p class="m-0 text-xs leading-relaxed text-muted-color">{{ t(saved.active ? 'board.deactivateMessage' : 'board.activateHelp') }}</p>
                            </div>
                            <Button type="button" :label="t(saved.active ? 'board.deactivateConfirm' : 'board.activateConfirm')" :icon="saved.active ? 'pi pi-eye-slash' : 'pi pi-eye'" size="small" :severity="saved.active ? 'warn' : 'secondary'" variant="outlined" :loading="activeBusy" @click="toggleActive" />
                        </li>
                        <li v-if="canDelete" class="flex flex-wrap items-center gap-3 py-3 last:pb-0">
                            <div class="min-w-0 flex-1 basis-64">
                                <p class="m-0 text-sm font-medium">{{ t('board.deleteTitle') }}</p>
                                <p class="m-0 text-xs leading-relaxed" :class="saved.postCount > 0 ? 'text-amber-700 dark:text-amber-400' : 'text-muted-color'">
                                    {{ saved.postCount > 0 ? t('board.deleteBlocked', { n: saved.postCount.toLocaleString(locale) }) : t(saved.kind === 'GROUP' ? 'board.deleteHelpGroup' : 'board.deleteHelp') }}
                                </p>
                            </div>
                            <Button type="button" :label="t('board.delete')" icon="pi pi-trash" size="small" severity="danger" :disabled="saved.postCount > 0" @click="openDelete" />
                        </li>
                    </ul>
                </AppGadget>

                <!-- 저장 줄 — 구획 밖, 모든 구획 아래. 기본 정보 + 정책 + 말머리를 한 번에 저장한다 -->
                <StickySaveBar v-if="canManage || canSettings || canStaffLimit" submit revertable :dirty="dirty" :saving="saving" :disabled="!canSave" :count="changeCount" :error-count="errorCount" :error="formError" @revert="revert" />
                <p v-else class="text-xs text-muted-color">{{ t('board.readOnlyNote') }}</p>
            </form>
        </template>

        <!-- 매니저·스텝 지정 — 회원 검색 -->
        <Dialog v-model:visible="appointOpen" modal :draggable="false" :header="t('board.appointTitle', { role: t(`board.role.${appointRole}`) })" :style="{ width: 'min(34rem, calc(100vw - 2rem))' }">
            <div class="flex flex-col gap-3">
                <IconField>
                    <InputIcon class="pi pi-search" />
                    <InputText v-model="candidateQuery" size="small" fluid :placeholder="t('board.candidateSearch')" :aria-label="t('board.candidateSearch')" autocomplete="off" />
                </IconField>
                <p class="m-0 text-xs leading-relaxed text-muted-color">{{ t('board.candidateRule') }}</p>

                <div v-if="candidatesLoading && !candidates" class="flex flex-col gap-2" role="status" :aria-label="t('common.loading')">
                    <Skeleton v-for="n in 3" :key="n" height="2.75rem" />
                </div>
                <p v-else-if="candidatesError" role="alert" class="m-0 text-sm text-red-600 dark:text-red-400">{{ candidatesError }}</p>
                <ul v-else-if="candidates && candidates.length" class="m-0 flex max-h-80 list-none flex-col divide-y divide-(--line) overflow-y-auto p-0">
                    <li v-for="c in candidates" :key="c.memberId" class="flex items-center gap-3 py-2" :class="c.ineligible ? 'opacity-70' : ''">
                        <div class="min-w-0 flex-1">
                            <div class="flex items-center gap-2">
                                <span class="truncate text-[13px] font-medium">{{ c.nickname }}</span>
                                <GradeBadge v-bind="appearance.badgeOf(c.gradeKey)" size="small" />
                            </div>
                            <p class="m-0 text-[11px] text-muted-color">{{ c.email }} · {{ t('board.candidateBoards', { n: c.boardCount, max: UtilBoard.MEMBER_BOARD_MAX }) }}</p>
                            <p v-if="c.ineligible" class="m-0 text-[11px] text-amber-700 dark:text-amber-400">{{ UtilBoardMessages.ineligible(t, c.ineligible) }}</p>
                        </div>
                        <Button type="button" :label="t('board.appoint')" size="small" :disabled="Boolean(c.ineligible) || staffBusy" :loading="appointingId === c.memberId" :aria-label="t('board.appointOf', { name: c.nickname, role: t(`board.role.${appointRole}`) })" @click="appoint(c)" />
                    </li>
                </ul>
                <EmptyState v-else icon="pi pi-users" :title="t('board.noCandidate')" />
            </div>
            <template #footer>
                <Button type="button" :label="t('common.close')" severity="secondary" variant="text" @click="appointOpen = false" />
            </template>
        </Dialog>

        <!-- 게시판 삭제 — 이름을 입력해 확인 -->
        <Dialog v-model:visible="deleteOpen" modal :draggable="false" :header="t('board.deleteTitle')" :style="{ width: 'min(28rem, calc(100vw - 2rem))' }">
            <form v-if="saved" :id="`${idBase}-delete`" class="flex flex-col gap-3" novalidate @submit.prevent="remove">
                <p class="m-0 text-sm leading-relaxed">{{ t('board.deleteConfirmMessage', { name: saved.name }) }}</p>
                <LabeledField :label="t('board.deleteTypeName')">
                    <template #default="{ id, describedBy }">
                        <InputText :id="id" v-model="deleteName" :placeholder="saved.name" :aria-describedby="describedBy" autocomplete="off" fluid :disabled="deleting" />
                    </template>
                </LabeledField>
                <Message v-if="deleteError" severity="error" size="small" variant="simple" :closable="false" role="alert">{{ deleteError }}</Message>
            </form>
            <template #footer>
                <Button type="button" :label="t('common.cancel')" severity="secondary" variant="text" :disabled="deleting" @click="deleteOpen = false" />
                <Button type="submit" :form="`${idBase}-delete`" :label="t('board.delete')" severity="danger" :loading="deleting" :disabled="deleteName.trim() !== saved?.name" />
            </template>
        </Dialog>
    </div>
</template>

<script setup lang="ts">
import { ApiError } from '~/composables/common/useApiClient';
import type { BoardCommonPrefix, BoardDetail, BoardDetailList, BoardPolicyField, BoardPrefixStyle, BoardSecretMode, BoardAuthorMode, BoardStaffCandidate, BoardStaffMember, BoardStaffRole, BoardWriteLock, BoardWriteTemplate } from '~/composables/board/api/useBoardApi.types';
import type { BoardCommonPrefixForm, BoardDetailForm, BoardFieldValue, BoardLevelProblem, BoardPrefixForm } from '~/utils/util-board';
import UtilBoard from '~/utils/util-board';
import UtilBoardMessages from '~/utils/util-board-messages';
import UtilPoint from '~/utils/util-point';
import UtilPointMessages from '~/utils/util-point-messages';
import UtilTag, { type TagProblem } from '~/utils/util-tag';

const { t, locale } = useI18n();

const api = useBoardApi();
const appearance = useGradeAppearance();
const route = useRoute();
const router = useRouter();
const toast = useAppToast();
const { confirm } = useConfirmDialog();
const { can, isSuper } = useAdminPermission();
const { localizedName } = useLocalizedName();
const time = useDisplayTime();
const idBase = useId();

/** 이 화면에서 하는 일에 필요한 권한(정의: util-permission-catalog.ts) — 숨기는 것은 편의이고 막는 것은 서버다 */
const canManage = computed(() => can('board.manage'));
const canSettings = computed(() => can('board.settings'));
const canStaffLimit = computed(() => can('board.staff.limit'));
const canStaffManage = computed(() => can('board.staff.manage'));
const canDelete = computed(() => can('board.delete'));

/** 쓰기 칸 — 본문 짤 허용(`postJjalAllowed`)은 이미지 올리기 옆, 댓글 짤 허용(`commentJjalAllowed`)은 댓글 에디터 옆(my-jjal-contract). 짤 칸은 에디터 수준과 상관없이 늘 바꿀 수 있다 */
const WRITE_FIELDS = ['writeMin', 'commentMin', 'postEditor', 'imageUploadAllowed', 'postJjalAllowed', 'commentEditor', 'commentJjalAllowed'] as const;
/** 글 규칙 — 말머리 필수·태그 필수(쓰기 구획) */
const RULE_FIELDS = ['prefixRequired', 'tagRequired', 'sourcesEnabled', 'purchaseSourceMode', 'trialReviewsEnabled'] as const;
/** 글 상세 맨 아래 탭의 PC·휴대폰 표시(기본 정보 구획 — 글 상세 아래 목록 옆) */
const DETAIL_FEED_FIELDS = ['detailFeedTabsPc', 'detailFeedTabsMobile'] as const;
/** 「홈·인기·최신 포함」(inHome)은 두지 않는다 — 가젯 노출 금지가 대신한다(서버 칸은 받은 값 그대로 저장 요청에 돌아간다) */
const EXPOSURE_FIELDS = ['listSize', 'pinnedMax', 'indexable', 'searchable'] as const;
const PROTECT_FIELDS = ['commentProtectMin', 'commentProtectEdit', 'commentProtectDelete', 'commentProtectDelayMinutes', 'commentGuestDelayMinutes', 'staffHiddenNotice', 'pointMode', 'pointMinLengthApplied'] as const;
const REACTION_FIELDS = ['debateEnabled', 'pollEnabled', 'authorThumbnailEnabled', 'tagsEnabled', 'commentDislikeEnabled', 'commentLikeLabel', 'commentDislikeLabel', 'pinRequestReviewers'] as const;
const STAFF_LIMIT_FIELDS = ['managerMax', 'staffPostDailyLimit', 'staffCommentDailyLimit', 'staffSanctionDailyLimit'] as const;
/** 안내문 칸 — 글 양식은 아래 양식 목록(`writeTemplates`)이 따로 그린다 */
const GUIDE_FIELDS = ['introText', 'writeGuideText'] as const;
/** 안내문 칸의 글자 수 상한 */
function guideMax(_field: (typeof GUIDE_FIELDS)[number]): number {
    return UtilBoard.TEXT_MAX;
}
const ROLES: readonly BoardStaffRole[] = ['MANAGER', 'STAFF'];

const slug = computed(() => String(route.params.slug ?? ''));

const saved = ref<BoardDetail | null>(null);
useSeoMeta({ title: () => (saved.value ? localizedName(saved.value.name, saved.value.nameEn) : t('board.settingsTitle')) });
const form = ref<BoardDetailForm | null>(null);
const loading = ref(false);
const loadError = ref('');
const notFound = ref(false);
const saving = ref(false);
const formError = ref('');
/** 서버가 거절한 칸 — 정책은 `policy.` 를 뗀 이름, 말머리는 `prefixes[i].name`. 그 칸을 고치면 지운다 */
const serverFields = ref<Record<string, string>>({});
/** 저장 요청을 보낼 때의 고유 말머리 행 — 서버 `prefixes[i]` 오류를 행에 붙인다 */
let sentPrefixes: BoardPrefixForm[] = [];
/** 저장 요청을 보낼 때의 공통 말머리 차례(요청 배열 차례 — 다시 넣는 체험단은 빠진다) — 서버 `commonPrefixes[i]` 오류를 카드에 붙인다 */
let sentCommons: BoardCommonPrefixForm['common'][] = [];
/** 저장 요청을 보낼 때의 글 양식 key 차례 — 서버 `writeTemplates[i]` 오류를 카드에 붙인다 */
let sentTemplateKeys: string[] = [];
let prefixSeq = 0;

const grades = computed(() => appearance.grades.value);
const layoutOptions = computed(() => UtilBoard.LAYOUTS.map((value) => ({ value, label: t(`board.layout.${value}`) })));
const writeLockOptions = computed(() => UtilBoard.WRITE_LOCKS.map((value) => ({ value: value ?? 'NONE', label: t(`board.writeLock.${value ?? 'NONE'}`) })));
/** 말머리 색 팝오버 — 연 행의 key(닫혀 있으면 null)와 그 행 */
const prefixColorPanel = ref<{ show: (event: Event, target?: HTMLElement) => void; hide: () => void } | null>(null);
const prefixColorKey = ref<string | null>(null);
const prefixColorRow = computed(() => form.value?.prefixes.find((p) => p.key === prefixColorKey.value) ?? null);
/** 연 행의 말머리 색 — null 자동 · 13색 이름 · `#RRGGBB`(입력 중이면 틀린 글자일 수 있다 — `prefixProblems` 가 막는다) */
const prefixColorModel = computed<string | null>({
    get: () => prefixColorRow.value?.color ?? null,
    set: (value) => {
        if (prefixColorRow.value) prefixColorRow.value.color = value;
    },
});

/** 행의 색 단추를 누르면 그 행으로 팝오버를 연다 — 같은 행이면 닫는다 */
function openPrefixColor(event: Event, key: string): void {
    const panel = prefixColorPanel.value;
    if (!panel) return;
    if (prefixColorKey.value === key) {
        panel.hide();
        return;
    }
    const target = event.currentTarget as HTMLElement;
    if (prefixColorKey.value === null) {
        prefixColorKey.value = key;
        panel.show(event, target);
        return;
    }
    // 다른 행에서 열려 있었으면 닫은 뒤(@hide 가 key 를 지운다) 이 단추 아래로 다시 연다 — 늦게 열 때 `event.currentTarget` 은 비어 있을 수 있어
    // 단추를 잡아 둔 모양으로 넘긴다(Popover 가 바깥 클릭 판정에 쓰는 값이라 비면 같은 클릭에 다시 닫힌다)
    panel.hide();
    void nextTick(() => {
        prefixColorKey.value = key;
        panel.show({ currentTarget: target } as unknown as Event, target);
    });
}

/** 말머리 색 단추 글자 — 자동·13색은 이름, 직접 고른 색은 그 값 */
function prefixColorName(color: string | null): string {
    if (color === null) return t('board.color.AUTO');
    return (UtilBoard.COLORS as readonly string[]).includes(color) ? t(`board.color.${color}`) : color;
}

/** 읽기 전용 잠금 — SelectButton 은 null 값을 「안 고름」으로 보므로 `NONE` 으로 주고받는다 */
const writeLockModel = computed<string>({
    get: () => form.value?.writeLock ?? 'NONE',
    set: (value) => {
        if (form.value) form.value.writeLock = value === 'NONE' ? null : (value as BoardWriteLock);
    },
});
/** 운영 설정(비밀글·처리 상태) 칸을 보이는가 — 일반·소모임 게시판만(핫딜·직접홍보는 숨기고 저장 때 null 로 보낸다) */
const opsAllowed = computed(() => Boolean(saved.value && UtilBoard.opsAllowed(saved.value.kind)));
/** 비밀글 방식 — 끔 · 글쓴이가 고름 · 모든 글 비밀. 고치면 그 칸의 서버 오류를 지운다 */
const secretModeOptions = computed(() => UtilBoard.SECRET_MODES.map((value) => ({ value, label: t(`board.secretMode.${value}`) })));
const secretModeModel = computed<BoardSecretMode>({
    get: () => form.value?.secretMode ?? 'OFF',
    set: (value) => {
        if (!form.value) return;
        form.value.secretMode = value;
        clearServer('secretMode');
    },
});
/** 작성자 표시를 고를 수 있는 게시판 — 일반 게시판만(anonymous-board-contract 정책 1) */
const anonymousAllowed = computed(() => Boolean(saved.value && UtilBoard.anonymousAllowed(saved.value.kind)));
/** 성인 전용 게시판 스위치를 보일지 — 일반 게시판만(`UtilBoard.adultOnlyAllowed`) */
const adultOnlyAllowed = computed(() => Boolean(saved.value && UtilBoard.adultOnlyAllowed(saved.value.kind)));
/** 성인 전용 게시판 — 고치면 서버 오류를 지운다 */
const adultOnlyModel = computed<boolean>({
    get: () => form.value?.adultOnly === true,
    set: (value) => {
        if (!form.value) return;
        form.value.adultOnly = value;
        clearServer('adultOnly');
    },
});
/** 저장된 값이 익명이면 닉네임으로 되돌리기는 최고 관리자만(서버도 400 fields.authorMode) */
const nicknameLocked = computed(() => saved.value?.authorMode === 'ANONYMOUS' && !isSuper.value);
/** 최고 관리자가 익명 → 닉네임으로 고른 상태(저장 전 경고) */
const revealingNicknames = computed(() => saved.value?.authorMode === 'ANONYMOUS' && form.value?.authorMode === 'NICKNAME');
/** 작성자 표시 — 닉네임 · 익명. 고치면 그 칸의 서버 오류를 지운다 */
const authorModeModel = computed<BoardAuthorMode>({
    get: () => form.value?.authorMode ?? 'NICKNAME',
    set: (value) => {
        if (!form.value) return;
        form.value.authorMode = value;
        clearServer('authorMode');
    },
});
/** 처리 상태 쓰기 — 고치면 그 칸의 서버 오류를 지운다 */
const statusEnabledModel = computed<boolean>({
    get: () => form.value?.statusEnabled ?? false,
    set: (value) => {
        if (!form.value) return;
        form.value.statusEnabled = value;
        clearServer('statusEnabled');
    },
});
/** 표시색 — null 자동 · 13색 이름 · `#RRGGBB`(직접 고르기 입력 중이면 틀린 글자일 수 있다 — `textProblems.color` 가 막는다). 고치면 서버 오류를 지운다 */
const colorModel = computed<string | null>({
    get: () => form.value?.color ?? null,
    set: (value) => {
        if (!form.value) return;
        form.value.color = value;
        clearServer('color');
    },
});
/** 말머리 모양 — null 사이트 기본 따르기 · 글자 · 회색 칩 · 색상 칩. 고치면 서버 오류를 지운다 */
const prefixStyleModel = computed<BoardPrefixStyle | null>({
    get: () => form.value?.prefixStyle ?? null,
    set: (value) => {
        if (!form.value) return;
        form.value.prefixStyle = value;
        clearServer('prefixStyle');
    },
});
/** 글 상세 아래 게시판 목록 — 끄기 · 게시판 목록과 같은 모양(기본) · 휴대폰은 촘촘한 줄(post-detail-board-list-contract). 고치면 서버 오류를 지운다 */
const detailListOptions = computed(() => UtilBoard.DETAIL_LISTS.map((value) => ({ value, label: t(`board.detailList.${value}`) })));
const detailListModel = computed<BoardDetailList>({
    get: () => form.value?.detailList ?? 'LIST',
    set: (value) => {
        if (!form.value) return;
        form.value.detailList = value;
        clearServer('detailList');
    },
});
/** 도움말의 「지금: …」 — 자동·13색은 이름, 직접 고른 색은 그 값 */
const colorName = computed(() => {
    const color = form.value?.color ?? null;
    if (color === null) return t('board.color.AUTO');
    return (UtilBoard.COLORS as readonly string[]).includes(color) ? t(`board.color.${color}`) : color;
});

/** 가젯 노출 금지 — 체크 목록이 고른 키 배열을 주고받는다. 고치면 그 칸의 서버 오류를 지운다 */
const gadgetModel = computed<string[]>({
    get: () => form.value?.gadgetExclusions ?? [],
    set: (value) => {
        if (!form.value) return;
        form.value.gadgetExclusions = value;
        clearServer('gadgetExclusions');
    },
});

/** 광고 숨김 — 고치면 그 칸의 서버 오류를 지운다 */
const adsHiddenModel = computed<boolean>({
    get: () => form.value?.adsHidden ?? false,
    set: (value) => {
        if (!form.value) return;
        form.value.adsHidden = value;
        clearServer('adsHidden');
    },
});

// ── 바뀐 칸 · 오류 ─

/** 구획별 바뀐 수 — 양식 목록은 안내문(차례마다) · 말머리 기본 양식은 말머리(말머리마다) · 추천 태그는 찬반 토론·댓글 추천(묶음 하나) */
const changes = computed(() => (form.value && saved.value ? UtilBoard.detailChanges(form.value, saved.value) : { basic: 0, write: 0, prefix: 0, guide: 0, exposure: 0, protect: 0, reaction: 0, staff: 0 }));
const changeCount = computed(() => Object.values(changes.value).reduce((a, b) => a + b, 0));
const dirty = computed(() => changeCount.value > 0);
const diffNow = computed(() => (form.value ? UtilBoard.diffCount(form.value.policy, form.value.writeLock) : 0));
const activeOwn = computed(() => (form.value ? UtilBoard.activePrefixCount(form.value.prefixes) : 0));

/** 고유 말머리 이름 중복 검사 기준 — 있는 공통(지우기 표시 제외) + 다시 넣을 공통 */
const commonNames = computed(() => (form.value?.commonPrefixes ?? []).filter((p) => !p.removed).map((p) => t(`board.commonPrefix.${p.common}`)));
/** 다시 넣을 수 있는 공통 말머리(공통 4개 중 목록에 없는 것) */
const missingCommon = computed(() => (form.value ? UtilBoard.missingCommonPrefixes(form.value.commonPrefixes) : []));
/** 지울 수 없는 공통 말머리의 까닭 한 줄씩 — 글이 있는 말머리 · 체험단(지우기 표시한 카드는 빼고) */
const commonLockedNotes = computed(() =>
    (form.value?.commonPrefixes ?? []).flatMap((p): { key: string; icon: string; text: string }[] => {
        if (p.removed || UtilBoard.commonRemovable(p)) return [];
        const name = t(`board.commonPrefix.${p.common}`);
        if (p.common === 'TRIAL') return [{ key: p.common, icon: 'pi-lock', text: t('board.commonPrefixTrialLocked', { name }) }];
        return [{ key: p.common, icon: 'pi-info-circle', text: t('board.commonPrefixInUse', { name, n: p.usageCount }) }];
    }),
);
const prefixProblems = computed(() => (form.value ? UtilBoard.prefixProblems(form.value.prefixes, commonNames.value) : {}));
const policyProblems = computed(() => (form.value ? UtilBoard.policyProblems(form.value.policy) : {}));
/** 최소 자격 칸 문제 — 비회원을 받지 않는 종류의 GUEST · 핫딜 글쓰기의 첫 등급 */
const firstGradeKey = computed(() => grades.value[0]?.gradeKey ?? null);
const levelProblems = computed<Record<string, BoardLevelProblem | undefined>>(() => (form.value && saved.value ? UtilBoard.levelProblems(saved.value.kind, form.value.policy, firstGradeKey.value) : {}));
/** 기본 정보·안내문의 화면 검사 문제 */
const textProblems = computed(() => {
    const f = form.value;
    if (!f) return {};
    const out: Record<string, ReturnType<typeof UtilBoard.nameProblem>> = {
        name: UtilBoard.nameProblem(f.name),
        nameEn: UtilBoard.nameEnProblem(f.nameEn),
        description: UtilBoard.descProblem(f.description),
        introText: UtilBoard.textProblem(f.introText),
        writeGuideText: UtilBoard.textProblem(f.writeGuideText),
        // 글 양식은 양식 카드마다 검사한다(`templateProblems`)
        color: UtilBoard.colorProblem(f.color),
    };
    return Object.fromEntries(Object.entries(out).filter(([, v]) => v));
});
const localErrorCount = computed(() => templateErrorCount.value + Object.keys(textProblems.value).length + Object.keys(prefixProblems.value).length + Object.keys(policyProblems.value).length + Object.keys(levelProblems.value).length + (activeOwn.value > UtilBoard.PREFIX_ACTIVE_MAX ? 1 : 0));
const errorCount = computed(() => localErrorCount.value + Object.keys(serverFields.value).filter((k) => !textProblems.value[k] && !(policyProblems.value as Record<string, unknown>)[k]).length);
const prefixErrorCount = computed(() => Object.keys(prefixProblems.value).length + Object.keys(serverFields.value).filter((k) => k.startsWith('prefixes') || k.startsWith('commonPrefixes')).length + (activeOwn.value > UtilBoard.PREFIX_ACTIVE_MAX ? 1 : 0));
const canSave = computed(() => (canManage.value || canSettings.value || canStaffLimit.value) && dirty.value && localErrorCount.value === 0);

function invalidOf(fields: readonly string[]): number {
    return fields.filter((f) => Boolean(serverFields.value[f]) || Boolean(textProblems.value[f]) || Boolean((policyProblems.value as Record<string, unknown>)[f]) || Boolean((levelProblems.value as Record<string, unknown>)[f])).length;
}

function textErrorOf(field: string): string {
    const problem = textProblems.value[field];
    if (problem) return UtilBoardMessages.problem(t, problem);
    return serverFields.value[field] ?? '';
}

function prefixErrorOf(p: BoardPrefixForm, index: number): string {
    const problem = prefixProblems.value[p.key];
    if (problem) return UtilBoardMessages.problem(t, problem);
    const sentAt = sentPrefixes.findIndex((s) => s.key === p.key);
    const at = sentAt >= 0 ? sentAt : index;
    return serverFields.value[`prefixes[${at}].name`] ?? serverFields.value[`prefixes[${at}].adultOnly`] ?? serverFields.value[`prefixes[${at}].color`] ?? serverFields.value[`prefixes[${at}].templateKey`] ?? '';
}

/** 공통 말머리 기본 양식의 서버 오류(`commonPrefixes[i].templateKey` — 보낸 요청 차례로 찾는다) */
/** 고유 말머리 찾는 말의 서버 오류(`prefixes[i].keywords` — 보낸 요청 차례로 찾는다) */
function prefixKeywordErrorOf(p: BoardPrefixForm, index: number): string {
    const sentAt = sentPrefixes.findIndex((s) => s.key === p.key);
    return serverFields.value[`prefixes[${sentAt >= 0 ? sentAt : index}].keywords`] ?? '';
}
/** 공통 말머리 찾는 말의 서버 오류(`commonPrefixes[i].keywords`) */
function commonKeywordErrorOf(common: BoardCommonPrefixForm['common']): string {
    const at = sentCommons.indexOf(common);
    return at >= 0 ? (serverFields.value[`commonPrefixes[${at}].keywords`] ?? '') : '';
}
function commonTemplateErrorOf(common: BoardCommonPrefixForm['common']): string {
    const at = sentCommons.indexOf(common);
    return at >= 0 ? (serverFields.value[`commonPrefixes[${at}].templateKey`] ?? '') : '';
}

// ── 정책 칸 ─

function editableOf(field: BoardPolicyField): boolean {
    return can(UtilBoard.SPECS[field].permission) && !saving.value;
}

/** 정책 칸 하나에 넘길 값 */
function policyBind(field: BoardPolicyField) {
    const f = form.value!;
    const d = saved.value!.defaults;
    const problem = policyProblems.value[field];
    return {
        field,
        modelValue: f.policy[field] as BoardFieldValue,
        inheritable: true,
        defaultValue: d[field] as BoardFieldValue,
        grades: grades.value,
        editable: editableOf(field),
        error: problem ? UtilBoardMessages.numProblem(t, field, problem) : levelProblems.value[field] ? t(levelProblems.value[field] === 'DEAL_FIRST_GRADE' ? 'board.problemDealFirstGrade' : 'board.problemGuestKind') : (serverFields.value[field] ?? ''),
    };
}

function onPolicy(field: BoardPolicyField, value: BoardFieldValue) {
    if (!form.value) return;
    (form.value.policy as Record<BoardPolicyField, BoardFieldValue>)[field] = value;
    clearServer(field);
}

function clearServer(field: string) {
    if (!serverFields.value[field]) return;
    const { [field]: _removed, ...rest } = serverFields.value;
    serverFields.value = rest;
}

/** 이미지 올리기는 고급 글 에디터에서만 쓰인다 — 유효 글 에디터가 평문·간단이면 칸을 끄고 까닭을 보인다(값은 그대로 저장된다) */
function writeInactive(field: (typeof WRITE_FIELDS)[number]): boolean {
    if (field !== 'imageUploadAllowed' || !form.value || !saved.value) return false;
    return UtilBoard.imageUploadIdle(UtilBoard.effective(form.value.policy, saved.value.defaults, 'postEditor'));
}

/** 태그 필수는 「태그 쓰기」(유효값)가 켜졌을 때만 쓰인다(서버도 같다 — 값은 그대로 저장된다) */
function ruleInactive(field: (typeof RULE_FIELDS)[number]): boolean {
    if (field !== 'tagRequired' || !form.value || !saved.value) return false;
    return !UtilBoard.effective(form.value.policy, saved.value.defaults, 'tagsEnabled');
}

/** 잠금이 걸리면 최소 자격 칸은 지금 쓰이지 않는다 · 이미지 올리기는 고급 에디터가 아니면 쓰이지 않는다 */
function writeNote(field: (typeof WRITE_FIELDS)[number]): string {
    if (writeInactive(field)) return t('board.inactiveNote.imageEditor');
    const lock = form.value?.writeLock;
    if (!lock) return '';
    if (field === 'writeMin' || (field === 'commentMin' && lock === 'POST_COMMENT')) return t('board.lockedNote');
    if (field === 'commentMin' && lock === 'POST') return '';
    return '';
}

/** 예약 삭제 시간은 예약 삭제일 때만 · 적립 최소 글자 수 적용은 포인트를 주는 게시판일 때만 쓰인다(유효값 기준 — 값은 그대로 저장된다) */
function protectInactive(field: (typeof PROTECT_FIELDS)[number]): boolean {
    if (!form.value || !saved.value) return false;
    if (field === 'pointMinLengthApplied') return UtilBoard.effective(form.value.policy, saved.value.defaults, 'pointMode') === 'OFF';
    if (field !== 'commentProtectDelayMinutes') return false;
    return UtilBoard.effective(form.value.policy, saved.value.defaults, 'commentProtectDelete') !== 'DELAY';
}

function protectNote(field: (typeof PROTECT_FIELDS)[number]): string {
    if (!form.value || !saved.value) return '';
    if (protectInactive(field)) return t(field === 'pointMinLengthApplied' ? 'board.inactiveNote.pointOff' : 'board.inactiveNote.delay');
    const off = UtilBoard.effective(form.value.policy, saved.value.defaults, 'commentProtectMin') === 0;
    if (off && (field === 'commentProtectEdit' || field === 'commentProtectDelete')) return t('board.inactiveNote.protectOff');
    return '';
}

/** 비추천 이름은 비추천을 보일 때만 쓰인다(유효값 기준 — 값은 그대로 저장된다) */
function reactionInactive(field: (typeof REACTION_FIELDS)[number]): boolean {
    if (field !== 'commentDislikeLabel' || !form.value || !saved.value) return false;
    return !UtilBoard.effective(form.value.policy, saved.value.defaults, 'commentDislikeEnabled');
}

function reactionNote(field: (typeof REACTION_FIELDS)[number]): string {
    if (!form.value || !saved.value) return '';
    if (reactionInactive(field)) return t('board.inactiveNote.dislikeOff');
    if (field === 'pinRequestReviewers' && UtilBoard.effective(form.value.policy, saved.value.defaults, 'pinRequestReviewers').length === 0) return t('board.inactiveNote.pinRequestOff');
    return '';
}

// ── 읽기 · 저장 ─

watch(slug, () => void load());
onMounted(() => {
    void appearance.ensureLoaded();
    void pointTiers.ensure();
    void load();
});

/* ── 포인트 등급 안내 한 줄(point-board-tier-contract) — 유효값(게시판 값 ?? 기본값)의 금액·조건. 정책을 못 읽으면 등급 이름만 ── */
const pointTiers = usePointBoardTiers();
const pointTierLine = computed(() => {
    if (!form.value || !saved.value) return '';
    const mode = UtilBoard.effective(form.value.policy, saved.value.defaults, 'pointMode');
    return UtilPointMessages.boardTierLine(t, UtilPoint.tierOfMode(String(mode)), pointTiers.info.value, locale.value);
});

async function load() {
    if (!slug.value) return;
    loading.value = true;
    loadError.value = '';
    notFound.value = false;
    saved.value = null;
    staff.value = null;
    try {
        apply(await api.bySlug(slug.value));
        void loadStaff();
    } catch (e) {
        notFound.value = e instanceof ApiError && e.status === 404;
        loadError.value = UtilBoardMessages.of(t, e);
    } finally {
        loading.value = false;
    }
}

function apply(detail: BoardDetail) {
    saved.value = detail;
    form.value = UtilBoard.detailFormOf(detail);
    serverFields.value = {};
    sentPrefixes = [];
    sentCommons = [];
    sentTemplateKeys = [];
    suggestedTagText.value = '';
    suggestedTagProblem.value = null;
}

function revert() {
    if (!saved.value) return;
    form.value = UtilBoard.detailFormOf(saved.value);
    serverFields.value = {};
    formError.value = '';
    suggestedTagText.value = '';
    suggestedTagProblem.value = null;
}

async function save() {
    if (saving.value || !canSave.value || !form.value || !saved.value) return;
    const body = UtilBoard.toSaveRequest(form.value, saved.value.kind, saved.value);
    if (!body) return;
    // 투자 고지는 켜기만 된다 — 새로 켜면 먼저 묻는다
    if (body.investmentNotice && !saved.value.investmentNotice) {
        const ok = await confirm({ title: t('board.investmentConfirmTitle'), message: t('board.investmentConfirmMessage'), confirmLabel: t('board.investmentConfirm'), cancelLabel: t('common.cancel') });
        if (!ok) return;
    }
    formError.value = '';
    serverFields.value = {};
    sentPrefixes = [...form.value.prefixes];
    sentCommons = form.value.commonPrefixes.filter((p) => !(p.id === null && p.common === 'TRIAL')).map((p) => p.common);
    sentTemplateKeys = form.value.writeTemplates.map((x) => x.key);
    saving.value = true;
    const previousSlug = saved.value.slug;
    try {
        apply(await api.save(saved.value.id, body));
        toast.success(t('board.saved'));
        if (saved.value && saved.value.slug !== previousSlug) await router.replace(`/boards/${saved.value.slug}`);
    } catch (e) {
        const rejected = UtilBoard.fieldErrorsOf(e);
        if (rejected) {
            serverFields.value = rejected.fields;
            formError.value = e instanceof ApiError && e.status === 409 ? e.message : t('board.saveFieldsRejected');
        } else {
            formError.value = `${t('board.saveFailed')} — ${UtilBoardMessages.of(t, e)}`;
        }
    } finally {
        saving.value = false;
    }
}

// ── 글 양식 여러 개 · 말머리 기본 양식 · 추천 태그(write-templates-contract) ─

/** 양식 칸 문제 — `{key}.name`·`{key}.content` → 문구(서버 규칙: 이름 1~20자·겹치지 않게, 본문 1~2,000자) */
const templateProblems = computed(() => {
    const out: Record<string, string> = {};
    const list = form.value?.writeTemplates ?? [];
    const names = new Map<string, number>();
    for (const x of list) names.set(x.name.trim(), (names.get(x.name.trim()) ?? 0) + 1);
    for (const x of list) {
        const name = x.name.trim();
        if (!name) out[`${x.key}.name`] = t('board.templateNameRequired');
        else if ([...name].length > UtilBoard.TEMPLATE_NAME_MAX) out[`${x.key}.name`] = t('board.templateNameLength', { max: UtilBoard.TEMPLATE_NAME_MAX });
        else if ((names.get(name) ?? 0) > 1) out[`${x.key}.name`] = t('board.templateNameDuplicate');
        if (!x.content.trim()) out[`${x.key}.content`] = t('board.templateContentRequired');
        else if (UtilBoard.templateProblem(x.content)) out[`${x.key}.content`] = UtilBoardMessages.problem(t, 'TEMPLATE_LENGTH');
    }
    return out;
});
const templateErrorCount = computed(() => Object.keys(templateProblems.value).length);
/** 서버가 거절한 양식 칸 수(`writeTemplates` · `writeTemplates[i].…`) — 안내문 구획의 오류 수에 더한다 */
const serverTemplateErrorCount = computed(() => Object.keys(serverFields.value).filter((k) => k === 'writeTemplates' || k.startsWith('writeTemplates[')).length);
/** 양식 카드 칸의 오류 — 화면 검사 먼저, 없으면 서버 `writeTemplates[i].name|content`(보낸 요청 차례로 찾는다) */
function templateErrorOf(key: string, part: 'name' | 'content'): string {
    const local = templateProblems.value[`${key}.${part}`];
    if (local) return local;
    const at = sentTemplateKeys.indexOf(key);
    return at >= 0 ? (serverFields.value[`writeTemplates[${at}].${part}`] ?? '') : '';
}
/** 양식 칸을 고치면 서버 양식 오류는 모두 지운다(차례가 바뀌어 어느 카드의 것인지 흐려진다) */
function clearServerTemplates(): void {
    const rest = Object.fromEntries(Object.entries(serverFields.value).filter(([k]) => k !== 'writeTemplates' && !k.startsWith('writeTemplates[')));
    if (Object.keys(rest).length !== Object.keys(serverFields.value).length) serverFields.value = rest;
}

/** 양식 목록을 바꾼다 — 지운 양식을 고른 말머리(고유·공통)는 없음으로 */
function updateTemplates(next: BoardWriteTemplate[]): void {
    const f = form.value;
    if (!f) return;
    f.writeTemplates = next;
    const keys = new Set(next.map((x) => x.key));
    for (const p of f.prefixes) if (p.templateKey && !keys.has(p.templateKey)) p.templateKey = null;
    for (const p of f.commonPrefixes) if (p.templateKey && !keys.has(p.templateKey)) p.templateKey = null;
    clearServerTemplates();
}
function setTemplate(index: number, change: Partial<BoardWriteTemplate>): void {
    if (!form.value) return;
    updateTemplates(form.value.writeTemplates.map((x, at) => (at === index ? { ...x, ...change } : x)));
}
async function addTemplate(): Promise<void> {
    if (!form.value || form.value.writeTemplates.length >= UtilBoard.TEMPLATES_MAX) return;
    const row: BoardWriteTemplate = { key: UtilBoard.newTemplateKey(form.value.writeTemplates.map((x) => x.key)), name: '', content: '' };
    updateTemplates([...form.value.writeTemplates, row]);
    await nextTick();
    document.querySelector<HTMLInputElement>(`input[name="template-name-${row.key}"]`)?.focus();
}
function moveTemplate(index: number, step: -1 | 1): void {
    if (!form.value) return;
    updateTemplates(UtilBoard.moved(form.value.writeTemplates, index, step));
}
function removeTemplate(index: number): void {
    if (!form.value) return;
    updateTemplates(form.value.writeTemplates.filter((_, at) => at !== index));
}

/** 말머리 「기본 양식」 고르기 — 없음 + 양식 이름들 */
const prefixTemplateOptions = computed(() => [
    { value: null as string | null, label: t('board.prefixTemplateNone') },
    ...(form.value?.writeTemplates ?? []).map((x) => ({ value: x.key as string | null, label: t('board.prefixTemplatePicked', { name: x.name.trim() || t('board.templateUnnamed') }) })),
]);
function setCommonPrefixTemplate(p: BoardCommonPrefixForm, value: unknown): void {
    p.templateKey = typeof value === 'string' ? value : null;
    const at = sentCommons.indexOf(p.common);
    if (at >= 0) clearServer(`commonPrefixes[${at}].templateKey`);
}
/** 양식 카드 아래 안내 — 이 양식을 기본으로 쓰는 말머리 이름들 */
function templatePrefixNote(key: string): string {
    const f = form.value;
    if (!f) return '';
    const names = [
        ...f.commonPrefixes.filter((p) => !p.removed && p.templateKey === key).map((p) => t(`board.commonPrefix.${p.common}`)),
        ...f.prefixes.filter((p) => p.templateKey === key).map((p) => p.name.trim() || t('board.prefixUnnamed')),
    ];
    return names.length ? t('board.templateUsedBy', { names: names.join(', ') }) : '';
}

/** 추천 태그 — 태그 쓰기(유효값)가 꺼져 있으면 흐리게(값은 그대로 둔다) */
const tagsOn = computed(() => Boolean(form.value && saved.value && UtilBoard.effective(form.value.policy, saved.value.defaults, 'tagsEnabled')));
const suggestedTagText = ref('');
const suggestedTagProblem = ref<TagProblem | null>(null);
/** 서버가 거절한 추천 태그 칸(`suggestedTags` · `suggestedTags[i]`) */
const serverSuggestedTagErrors = computed(() => Object.entries(serverFields.value).filter(([k]) => k === 'suggestedTags' || k.startsWith('suggestedTags[')));
const serverSuggestedTagErrorCount = computed(() => serverSuggestedTagErrors.value.length);
const suggestedTagProblemText = computed(() => {
    if (suggestedTagProblem.value === 'TOO_MANY') return t('board.suggestedTagsFull', { max: UtilBoard.SUGGESTED_TAGS_MAX });
    if (suggestedTagProblem.value === 'TOO_LONG') return t('board.suggestedTagTooLong', { len: UtilTag.LEN_MAX });
    if (suggestedTagProblem.value === 'INVALID') return t('board.suggestedTagInvalid');
    return serverSuggestedTagErrors.value[0]?.[1] ?? '';
});
watch(suggestedTagText, () => {
    suggestedTagProblem.value = null;
});
/** 추천 태그 목록을 바꾼다 — 서버 추천 태그 오류는 지운다 */
function updateSuggestedTags(next: string[]): void {
    if (!form.value) return;
    form.value.suggestedTags = next;
    const rest = Object.fromEntries(Object.entries(serverFields.value).filter(([k]) => k !== 'suggestedTags' && !k.startsWith('suggestedTags[')));
    if (Object.keys(rest).length !== Object.keys(serverFields.value).length) serverFields.value = rest;
}
/** 태그 하나 넣기(앞 `#` 떼기·겹치면 조용히 무시 — `UtilTag`) */
function addSuggestedTag(raw: string): void {
    if (!raw.trim() || !form.value) return;
    const r = UtilTag.add(form.value.suggestedTags, raw, UtilBoard.SUGGESTED_TAGS_MAX);
    if (r.problem) {
        suggestedTagProblem.value = r.problem;
        return;
    }
    updateSuggestedTags(r.list);
    suggestedTagText.value = '';
}
/** 엔터·쉼표로 넣는다(한글 조합 중 엔터는 조합을 끝내는 엔터 — 넣지 않는다) */
function onSuggestedTagKey(event: KeyboardEvent): void {
    if ((event.key !== 'Enter' && event.key !== ',') || event.isComposing) return;
    event.preventDefault();
    addSuggestedTag(suggestedTagText.value);
}
function removeSuggestedTag(index: number): void {
    if (!form.value) return;
    updateSuggestedTags(form.value.suggestedTags.filter((_, at) => at !== index));
}

// ── 말머리 ─

async function addPrefix() {
    if (!form.value || activeOwn.value >= UtilBoard.PREFIX_ACTIVE_MAX) return;
    const row = UtilBoard.newPrefix(++prefixSeq);
    form.value.prefixes = [...form.value.prefixes, row];
    await nextTick();
    document.querySelector<HTMLInputElement>(`input[name="prefix-${row.key}"]`)?.focus();
}

function movePrefix(index: number, step: -1 | 1) {
    if (!form.value) return;
    form.value.prefixes = UtilBoard.moved(form.value.prefixes, index, step);
}

/** 목록에서만 뺀다(되돌리기로 복구) — 저장하면 서버가 지운다. 쓰는 글이 있는 말머리는 단추가 잠겨 있다 */
function removePrefix(index: number) {
    if (!form.value) return;
    const row = form.value.prefixes[index];
    if (!row || row.usageCount > 0) return;
    form.value.prefixes = form.value.prefixes.filter((p) => p.key !== row.key);
}

/** 공통 말머리 지우기 — 있는 말머리는 지우기 표시(저장 전까지 「되돌리기」), 다시 넣은 것은 목록에서 그냥 뺀다(「+」가 다시 나타난다). 글이 있거나 체험단이면 단추가 잠겨 있다 */
function removeCommonPrefix(common: BoardCommonPrefixForm['common']) {
    if (!form.value) return;
    const row = form.value.commonPrefixes.find((p) => p.common === common);
    if (!row || !UtilBoard.commonRemovable(row)) return;
    if (row.id === null) form.value.commonPrefixes = form.value.commonPrefixes.filter((p) => p !== row);
    else row.removed = true;
}

/** 지운 공통 말머리 다시 넣기 — 켜진 카드로 목록 끝에 붙는다(저장하면 서버가 만든다) */
function readdCommonPrefix(common: BoardCommonPrefix) {
    if (!form.value || form.value.commonPrefixes.some((p) => p.common === common)) return;
    form.value.commonPrefixes = [...form.value.commonPrefixes, UtilBoard.newCommonPrefix(common)];
}

// ── 매니저·스텝(바로 동작) ─

const staff = ref<BoardStaffMember[] | null>(null);
const staffLoading = ref(false);
const staffError = ref('');
const staffBusy = ref(false);

async function loadStaff() {
    if (!saved.value) return;
    staffLoading.value = true;
    staffError.value = '';
    try {
        staff.value = await api.staff(saved.value.id);
    } catch (e) {
        staff.value = null;
        staffError.value = UtilBoardMessages.of(t, e);
    } finally {
        staffLoading.value = false;
    }
}

function staffOfRole(role: BoardStaffRole): BoardStaffMember[] {
    return (staff.value ?? []).filter((m) => m.role === role);
}

/** 인원 상한 — 저장된 유효값(매니저: 게시판 값 ?? 기본값, 스텝: 기본값). 저장 전 입력은 반영하지 않는다 */
function capOf(role: BoardStaffRole): number {
    if (!saved.value) return 0;
    return role === 'MANAGER' ? (saved.value.policy.managerMax ?? saved.value.defaults.managerMax) : saved.value.defaults.staffMax;
}

/** 지정 단추를 막는 이유 — 종류 · 꺼짐 없음 · 인원 상한 */
function appointBlockedReason(role: BoardStaffRole): string {
    if (!saved.value) return '';
    if (!UtilBoard.staffAssignable(saved.value.kind)) return t('board.staffKindBlocked');
    if (staffOfRole(role).length >= capOf(role)) return t('board.staffCapReached', { max: capOf(role) });
    return '';
}

const appointOpen = ref(false);
const appointRole = ref<BoardStaffRole>('MANAGER');
const candidateQuery = ref('');
const candidates = ref<BoardStaffCandidate[] | null>(null);
const candidatesLoading = ref(false);
const candidatesError = ref('');
const appointingId = ref('');
let searchTimer: ReturnType<typeof setTimeout> | null = null;
let searchSeq = 0;

function openAppoint(role: BoardStaffRole) {
    appointRole.value = role;
    candidateQuery.value = '';
    candidates.value = null;
    appointOpen.value = true;
    void searchCandidates();
}

watch(candidateQuery, () => {
    if (searchTimer) clearTimeout(searchTimer);
    searchTimer = setTimeout(() => void searchCandidates(), 300);
});

async function searchCandidates() {
    if (!saved.value) return;
    const seq = ++searchSeq;
    candidatesLoading.value = true;
    candidatesError.value = '';
    try {
        const list = await api.staffCandidates(saved.value.id, candidateQuery.value);
        if (seq === searchSeq) candidates.value = list;
    } catch (e) {
        if (seq === searchSeq) candidatesError.value = UtilBoardMessages.of(t, e);
    } finally {
        if (seq === searchSeq) candidatesLoading.value = false;
    }
}

async function appoint(c: BoardStaffCandidate) {
    if (!saved.value || staffBusy.value) return;
    const role = t(`board.role.${appointRole.value}`);
    const ok = await confirm({ title: t('board.appointConfirmTitle', { name: c.nickname, role }), message: t('board.appointConfirmMessage', { board: saved.value.name, role }), confirmLabel: t('board.appoint'), cancelLabel: t('common.cancel') });
    if (!ok) return;
    staffBusy.value = true;
    appointingId.value = c.memberId;
    try {
        staff.value = await api.appointStaff(saved.value.id, { memberId: c.memberId, role: appointRole.value });
        appointOpen.value = false;
        toast.success(t('board.appointed', { name: c.nickname, role }));
    } catch (e) {
        toast.error(`${t('board.appointFailed')} — ${UtilBoardMessages.of(t, e)}`, 8000);
    } finally {
        staffBusy.value = false;
        appointingId.value = '';
    }
}

async function release(m: BoardStaffMember) {
    if (!saved.value || staffBusy.value) return;
    const role = t(`board.role.${m.role}`);
    const ok = await confirm({ title: t('board.releaseConfirmTitle', { name: m.nickname, role }), message: t('board.releaseConfirmMessage'), confirmLabel: t('board.release'), cancelLabel: t('common.cancel'), tone: 'danger' });
    if (!ok) return;
    staffBusy.value = true;
    try {
        staff.value = await api.removeStaff(saved.value.id, m.memberId);
        toast.success(t('board.released', { name: m.nickname, role }));
    } catch (e) {
        toast.error(`${t('board.releaseFailed')} — ${UtilBoardMessages.of(t, e)}`, 8000);
    } finally {
        staffBusy.value = false;
    }
}

// ── 위험 구역(바로 동작) ─

const activeBusy = ref(false);

async function toggleActive() {
    if (!saved.value || activeBusy.value) return;
    const next = !saved.value.active;
    const name = localizedName(saved.value.name, saved.value.nameEn);
    if (!next) {
        const ok = await confirm({ title: t('board.deactivateTitle', { name }), message: t('board.deactivateMessage'), confirmLabel: t('board.deactivateConfirm'), cancelLabel: t('common.cancel'), tone: 'danger' });
        if (!ok) return;
    }
    activeBusy.value = true;
    try {
        const item = await api.setActive(saved.value.id, next);
        saved.value = { ...saved.value, active: item.active };
        toast.success(t(item.active ? 'board.activated' : 'board.deactivated', { name }));
    } catch (e) {
        toast.error(`${t('board.activeFailed')} — ${UtilBoardMessages.of(t, e)}`, 8000);
    } finally {
        activeBusy.value = false;
    }
}

const deleteOpen = ref(false);
const deleteName = ref('');
const deleting = ref(false);
const deleteError = ref('');

function openDelete() {
    deleteName.value = '';
    deleteError.value = '';
    deleteOpen.value = true;
}

async function remove() {
    if (!saved.value || deleting.value || deleteName.value.trim() !== saved.value.name) return;
    deleting.value = true;
    deleteError.value = '';
    try {
        const name = saved.value.name;
        await api.remove(saved.value.id);
        deleteOpen.value = false;
        // 지웠으니 저장하지 않은 변경을 묻지 않고 떠난다
        saved.value = null;
        form.value = null;
        toast.success(t('board.deleted', { name }));
        await router.push('/boards');
    } catch (e) {
        deleteError.value = UtilBoardMessages.deleteFailure(t, e);
    } finally {
        deleting.value = false;
    }
}

// 저장하지 않은 변경이 있는 채 다른 화면으로 가려 하면 묻는다
onBeforeRouteLeave(async () => {
    if (!dirty.value) return true;
    return confirm({ title: t('board.leaveTitle'), message: t('board.leaveMessage'), confirmLabel: t('board.leaveConfirm'), cancelLabel: t('board.leaveCancel'), tone: 'danger' });
});
onBeforeRouteUpdate(async () => {
    if (!dirty.value) return true;
    return confirm({ title: t('board.leaveTitle'), message: t('board.leaveMessage'), confirmLabel: t('board.leaveConfirm'), cancelLabel: t('board.leaveCancel'), tone: 'danger' });
});
</script>

<style scoped>
/* 뱃지 글자 상하 중앙(`components.md` 2-4) */
.board-tag {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    line-height: 1;
}
.board-tag :deep(.p-tag-label) {
    text-box: trim-both cap alphabetic;
    padding-block: var(--chip-label-pad);
}
</style>
