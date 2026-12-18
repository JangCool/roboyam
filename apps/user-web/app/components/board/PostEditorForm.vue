<template>
    <!--
        글쓰기·고치기 폼 — 글쓰기(`/write`)와 고치기(`/posts/[id]/edit`)가 같이 쓴다. 그리기·화면 검사만 하고 저장(서버 호출)은 페이지가 한다.
        칸: 게시판(글쓰기만) · 말머리(운영진 전용은 운영진만) · 제목 1~100 · 본문 10~200,000(게시판 글 에디터 — 평문 Textarea / 간단·고급 서식 에디터, 에디터 글은 보이는 글자 수) · 19금(허용 게시판만 — 성인 전용 말머리를 고르면 켜고 잠근다, 19금 글은 본인인증한 만 19세 이상만 쓴다: 판정은 서버) · 비밀글(게시판 `secretMode` — `OPTIONAL` 체크 · `ALWAYS` 고정 안내 · 비회원도 같다 — 비회원 비밀글은 글 비밀번호로 연다) · (`belowContent` 자리 — 본문 바로 아래, 대표 이미지) · (`extra` 자리 — 찬반 토론 설정) · 비회원 이름·비밀번호·자동입력 방지.
        이미지는 고급 에디터 안에서 올린다(게시판이 허용하고 회원일 때만 — 비회원 글쓰기·비회원 글 고치기는 감춘다). 올리기 함수(`upload`)는 페이지가 API 컴포저블로 만들어 넘긴다.
        화면 검사는 미리 알려 주는 용도이고 판정은 서버다(서버 `fields` 가 있으면 그것을 칸 아래에 먼저 보인다).
        말머리 필수 게시판(`prefixRequired` — 뉴스 게시판 글 규칙)은 말머리 칸에 「필수」, 「말머리 없음」 없이 고르게 하고 비었으면 [등록]을 막는다(서버 400 `fields.prefix`). 태그 필수(`tagRequired`)는 태그 칸을 그리는 페이지가 막는다.
        `lead` 자리(제목 위 — 핫딜 딜 칸)와 단계 입력(`step` — 모바일 핫딜: 1 = 게시판·말머리·`lead` + [다음], 2 = 나머지 + [이전]·[등록], 0 = 한 번에)을 둔다.
          단계를 오가도 칸 상태가 남게 숨기기만 한다(`v-show`). [등록]을 누르면 검사 전에 `attempt` 를 올린다(화면이 덧붙인 칸의 검사 문구도 함께 보이게).
        링크·이미지 규칙 고지(사용자 2026-11-16 — 아래쪽은 잘 안 보여 위로): 새싹 등급(`newMemberRules.applies`)·비회원(`guestRules`)이면 제목 칸 바로 아래(본문 편집기 위)에 안내 상자(info, 닫기 없음),
          본문 빈 자리 안내 글자(placeholder)에도 같은 규칙을 한 줄로 덧붙인다(글을 쓰기 시작하면 사라진다 — 본문 값에는 넣지 않는다). 넘었을 때의 경고는 본문 아래 그대로.
    -->
    <form class="flex flex-col gap-4" novalidate @submit.prevent="submit">
        <!-- 글쓰기 안내문(운영자가 적은 평문 — 줄바꿈 유지, HTML 로 해석하지 않는다).
             게시판이 「본문 빈칸에」를 켰으면(`writeGuideInBody` — 지금은 멘탈회복센터) 본문이 비어 있을 때 본문 빈 자리 안내 글자로 보이고 본문을 누르면 사라진다
             (사용자 2026-12-09 「상세 내용은 본문 적을 때, 클릭하면 사라지게 · 빈 내용으로 첫 시작할 때만」 · 「멘탈회복센터만」). 본문이 이미 채워져 있으면(글 양식 · 글 고치기) 여기 상자로.
             끈 게시판은 늘 여기 상자 -->
        <Message v-if="guideOnTop" severity="info" :closable="false" size="small" data-testid="post-write-guide">
            <span class="whitespace-pre-line">{{ board.writeGuideText }}</span>
        </Message>

        <!-- 게시판·말머리 — 휴대폰도 한 줄 두 칸 5:5(사용자 2026-12-14 「한줄씩 하는건 영역 낭비」), PC 는 게시판 넓게 -->
        <div class="grid grid-cols-2 gap-3 md:grid-cols-[1fr_12rem] [&>*]:min-w-0">
            <LabeledField v-if="boardOptions.length" :label="t('post.boardLabel')" :error="fieldErrors.boardSlug ?? ''">
                <template #default="{ id, describedBy, invalid }">
                    <!-- 묶음(`boardGroups`)이 있으면 그룹 머리 아래 게시판들(PrimeVue 그룹 옵션), 없으면 납작한 목록. 검색은 게시판 이름 기준 — 그룹은 맞는 게시판이 있는 머리만 남는다 -->
                    <Select
                        :input-id="id"
                        :model-value="boardSlug"
                        :options="boardGroups.length ? boardGroups : boardOptions"
                        option-label="label"
                        option-value="slug"
                        :option-group-label="boardGroups.length ? 'label' : undefined"
                        :option-group-children="boardGroups.length ? 'options' : undefined"
                        filter
                        :filter-placeholder="t('post.boardSearch')"
                        :invalid="invalid"
                        :aria-describedby="describedBy"
                        fluid
                        data-cache-area="board.catalog"
                        @update:model-value="$emit('update:boardSlug', String($event ?? ''))"
                    />
                </template>
            </LabeledField>
            <div v-else class="flex flex-col gap-1.5">
                <span class="text-sm font-medium">{{ fixedTarget ? fixedTarget.label : t('post.boardLabel') }}</span>
                <span class="text-sm">{{ fixedTarget ? fixedTarget.value : localizedName(board.name, board.nameEn) }}</span>
            </div>
            <LabeledField :label="t('post.prefixLabel')" :hint="prefixRequired ? t('post.prefixRequiredHint') : ''" :error="prefixError">
                <template #default="{ id, describedBy, invalid }">
                    <Select
                        :input-id="id"
                        :model-value="modelValue.prefixId"
                        :options="prefixOptions"
                        option-label="label"
                        option-value="value"
                        :placeholder="prefixRequired ? t('post.prefixPlaceholder') : undefined"
                        :invalid="invalid"
                        :aria-describedby="describedBy"
                        :aria-required="prefixRequired ? 'true' : undefined"
                        fluid
                        data-testid="post-prefix-select"
                        @update:model-value="pickPrefix(($event as string | null) ?? null)"
                    >
                        <!-- 자동으로 고른 말머리면 이름 옆에 「✨자동」(prefix-auto-contract) -->
                        <template #value="{ value, placeholder }">
                            <span v-if="prefixLabelOf(value) !== null" class="flex min-w-0 items-center gap-1.5">
                                <span class="truncate">{{ prefixLabelOf(value) }}</span>
                                <span v-if="autoShown" class="shrink-0 rounded bg-(--p-primary-50) px-1 py-px text-[11px] font-medium leading-4 text-(--p-primary-700) dark:bg-(--p-primary-900) dark:text-(--p-primary-200)" data-testid="post-prefix-auto-badge">✨{{ t('post.prefixAutoBadge') }}</span>
                            </span>
                            <span v-else class="text-muted-color">{{ placeholder || '\u00a0' }}</span>
                        </template>
                    </Select>
                </template>
            </LabeledField>
        </div>

        <!-- 말머리 자동 고르기 설명 한 줄 — 무엇을 보고 골랐는지(맞은 찾는 말 최대 3개). 「말머리 없이 쓰기」 단추는 두지 않는다(말머리 칸의 「말머리 없음」이 같은 일 — 사용자 2026-12-14) -->
        <p v-if="autoShown && autoPick" class="-mt-2 mb-0 truncate text-xs text-muted-color" data-testid="post-prefix-auto-hint">✨ {{ t('post.prefixAutoHint') }} · {{ autoPick.words.join(', ') }}</p>

        <!-- AI 연애상담소 말머리(`prefix.counsel` — ai-love-counsel-contract)를 골랐다 — 사연이 해외 AI 제공사로 가니 이름·연락처를 적지 말라는 경고(닫지 않는다) -->
        <AiCommentWarning v-if="counselPrefix" counsel class="mb-0!" />

        <!-- 화면이 제목 위에 덧붙이는 칸(핫딜 딜 칸) — 단계 입력의 1단계 -->
        <div v-if="$slots.lead" v-show="step !== 2" class="contents">
            <slot name="lead" />
        </div>

        <div v-show="step !== 1" class="flex flex-col gap-4">
        <!-- 2단계로 넘어온 뒤 1단계 칸에 문제가 있으면 화면이 알린다 -->
        <slot name="stepNotice" />
        <LabeledField :label="t('post.titleLabel')" :error="titleError">
            <template #default="{ id, describedBy, invalid }">
                <InputText
                    :id="id"
                    :model-value="modelValue.title"
                    :maxlength="UtilPost.TITLE_MAX"
                    :invalid="invalid"
                    :aria-describedby="describedBy"
                    :placeholder="t('post.titlePlaceholder')"
                    fluid
                    @update:model-value="patch({ title: String($event ?? '') })"
                />
            </template>
            <template #aside>
                <span class="text-xs text-muted-color tabular-nums">{{ modelValue.title.trim().length }} / {{ UtilPost.TITLE_MAX }}</span>
            </template>
        </LabeledField>
        <!-- 화면이 제목 칸 바로 아래에 덧붙이는 안내(핫딜 제목 안내) -->
        <slot name="titleHint" />
        <!-- 링크·이미지 규칙 고지(비회원 링크 · 새싹 등급 링크·이미지) — 제목과 본문 사이, 판정은 서버 -->
        <Message v-if="ruleHint" severity="info" :closable="false" size="small" data-testid="post-rule-notice">{{ ruleHint }}</Message>

        <!-- 본문 — 게시판 글 에디터 설정(`postEditor` 유효값)을 따른다: 평문은 Textarea, 간단·고급은 서식 에디터(`@irobit/rich-editor`).
             수준이 바뀌면(글쓰기에서 게시판을 바꿈) 에디터를 새로 만든다(`:key`) — 확장은 만들 때 정해진다 -->
        <LabeledField :label="t('post.contentLabel')" :error="contentError">
            <template #default="{ id, describedBy, invalid }">
                <div class="contents" @focusin="onContentFocus">
                <RichEditor
                    v-if="editorLevel !== 'NONE'"
                    :key="editorLevel"
                    ref="editorRef"
                    :model-value="modelValue.content"
                    :emoticons="emoticonSource"
                    :jjals="jjalSource"
                    :level="editorLevel"
                    :image-upload="imageOn"
                    :upload="upload"
                    :invalid="invalid"
                    :describedby="describedBy ?? ''"
                    :aria-label="t('post.contentLabel')"
                    :placeholder="contentPlaceholder"
                    :disabled="submitting"
                    :paste-sources="pasteSources"
                    :link-preview="editorLevel === 'ADVANCED' ? linkPreview : null"
                    :quick-insert="{ emoticon: true, jjal: jjalAllowed }"
                    @quick-picker="(tab, anchor) => pickerRef?.show(tab, anchor)"
                    @update:model-value="patch({ content: $event })"
                    @ready="$emit('editorReady', $event)"
                    @paste-source="$emit('pasteSource', $event)"
                    @media="media = $event"
                >
                    <!-- 이모티콘 고르기(이모지 탭 + 짤 탭 + 받은 팩) — 이모티콘·짤은 그림 노드, 저장은 토큰 글자 `:emo-ID:`·`:jjal-ID:`. 짤 탭은 게시판 `postJjalAllowed` 일 때만 -->
                    <template #tools>
                        <EmoticonPicker ref="pickerRef" icon :jjal="jjalAllowed" :disabled="submitting" @emoji="editorRef?.insertText($event)" @emoticon="editorRef?.insertEmoticon($event)" @jjal="insertJjal" />
                    </template>
                    <!-- 「:」 최근 로보티콘 줄 — 고르면 `:` 를 지우고(take) 툴바 고르기와 같은 함수로 넣는다(계약 editor-quick-insert) -->
                    <template #quickEmoticons="{ take, openAll, mobile }">
                        <EmoticonQuickBar
                            :jjal="jjalAllowed"
                            :mobile="mobile"
                            @emoji="
                                (v) => {
                                    take();
                                    editorRef?.insertText(v);
                                }
                            "
                            @emoticon="
                                (id) => {
                                    take();
                                    editorRef?.insertEmoticon(id);
                                }
                            "
                            @jjal="
                                (id) => {
                                    take();
                                    insertJjal(id);
                                }
                            "
                            @all="openAll"
                        />
                    </template>
                </RichEditor>
                <Textarea
                    v-else
                    :id="id"
                    :model-value="modelValue.content"
                    :maxlength="UtilPost.CONTENT_MAX"
                    rows="12"
                    :invalid="invalid"
                    :aria-describedby="describedBy"
                    :placeholder="contentPlaceholder"
                    fluid
                    auto-resize
                    @update:model-value="patch({ content: String($event ?? '') })"
                />
                </div>
            </template>
            <template #aside>
                <!-- 화면이 본문 라벨 줄에 덧붙이는 도구(글쓰기의 「양식」 단추) — 글자 수 왼쪽 -->
                <span class="flex items-center gap-2">
                    <slot name="contentTools" />
                    <span class="text-xs text-muted-color tabular-nums">{{ contentLength.toLocaleString() }} / {{ UtilPost.CONTENT_MAX.toLocaleString() }}</span>
                </span>
            </template>
        </LabeledField>

        <!-- 링크·이미지 규칙을 넘었다(비회원 링크 · 새싹 등급 링크·이미지) — 규칙 고지는 제목 아래 상자, 판정은 서버 -->
        <Message v-if="linkWarning" severity="warn" :closable="false" size="small">{{ linkWarning }}</Message>
        <!-- 이미지 올리기가 끝나지 않았다 — 등록을 막는다(올리는 중·실패한 것은 에디터 아래 목록에 있다) -->
        <Message v-if="tried && mediaProblem" severity="error" variant="simple" size="small" role="alert">{{ mediaProblem }}</Message>

        <!-- 화면이 본문 바로 아래에 덧붙이는 칸(대표 이미지 고르기) — `imageUpload` = 이 폼에서 이미지를 올릴 수 있나(게시판 허용·회원·올리기 함수) -->
        <slot name="belowContent" :image-upload="imageOn" />

        <div v-if="board.allowAdult" class="flex flex-col gap-1">
            <label class="inline-flex cursor-pointer items-center gap-2 self-start text-sm" :class="{ 'cursor-not-allowed': adultLocked }">
                <Checkbox :model-value="modelValue.adult || adultLocked" binary :input-id="adultId" :disabled="adultLocked" :aria-describedby="adultHintId" @update:model-value="patch({ adult: Boolean($event) })" />
                <span>{{ t('post.adultLabel') }}</span>
            </label>
            <p :id="adultHintId" class="m-0 text-xs text-muted-color" data-testid="post-adult-hint">{{ adultLocked ? t('post.adultByPrefix') : t('post.adultWriterHint') }}</p>
        </div>
        <p v-if="fieldErrors.adult" role="alert" class="-mt-2 text-xs text-red-600 dark:text-red-400">{{ fieldErrors.adult }}</p>

        <!-- 비밀글(게시판 `secretMode` — 운영 게시판) — 글쓴이가 고르면 체크, 모든 글 비밀이면 고정 안내, 끔이면 없음. 비회원도 같다(안내만 「글 비밀번호로 열어요」) -->
        <div v-if="secretMode === 'OPTIONAL'" class="flex flex-col gap-1" data-testid="post-secret">
            <label class="inline-flex cursor-pointer items-center gap-2 self-start text-sm">
                <Checkbox :model-value="modelValue.secret" binary :input-id="secretId" :aria-describedby="secretHintId" @update:model-value="patch({ secret: Boolean($event) })" />
                <span><i class="pi pi-lock mr-1 text-xs text-muted-color" aria-hidden="true" />{{ t('post.secretLabel') }}</span>
            </label>
            <p :id="secretHintId" class="m-0 text-xs text-muted-color">{{ guestSecret ? t('post.secretGuestHint') : t('post.secretHint') }}</p>
        </div>
        <p v-else-if="secretMode === 'ALWAYS'" class="m-0 flex flex-wrap items-center gap-x-1.5 text-sm text-muted-color" data-testid="post-secret-always">
            <i class="pi pi-lock text-xs" aria-hidden="true" />{{ t('post.secretAlways') }}
            <span v-if="guestSecret" class="text-xs">· {{ t('post.secretGuestHint') }}</span>
        </p>
        <p v-if="fieldErrors.secret" role="alert" class="-mt-2 text-xs text-red-600 dark:text-red-400">{{ fieldErrors.secret }}</p>

        <!-- 화면이 덧붙이는 칸(찬반 토론 설정 등) — 값·저장은 그 화면이 갖는다 -->
        <slot name="extra" />

        <BoardGuestFields
            v-if="guestMode"
            :rules="board.guestRules"
            :name="modelValue.guestName"
            :password="modelValue.guestPassword"
            :captcha-token="modelValue.captchaToken"
            :name-error="guestNameError"
            :password-error="guestPasswordError"
            :captcha-error="captchaError"
            :submitting="submitting"
            @update:name="patch({ guestName: $event })"
            @update:password="patch({ guestPassword: $event })"
            @update:captcha-token="patch({ captchaToken: $event })"
            @update:captcha-problem="captchaProblem = $event"
        />

        </div>

        <Message v-if="formError" severity="error" variant="simple" role="alert">{{ formError }}</Message>

        <div class="flex justify-end gap-2 border-t border-surface pt-4">
            <Button v-if="step === 2" type="button" :label="t('common.prev')" icon="pi pi-chevron-left" severity="secondary" variant="text" class="mr-auto" @click="$emit('prev')" />
            <Button type="button" :label="t('common.cancel')" severity="secondary" variant="text" @click="$emit('cancel')" />
            <Button v-if="step === 1" type="button" :label="t('common.next')" icon="pi pi-chevron-right" icon-pos="right" data-testid="post-step-next" @click="$emit('next')" />
            <Button v-else type="submit" :label="submitLabel" icon="pi pi-check" :loading="submitting" />
        </div>
    </form>
</template>

<script setup lang="ts">
import type { RichEditorMediaState, RichImageUploader, RichQuickPickerTab } from '#layers/rich-editor/components/RichEditor.types';
import type { RichPasteSource } from '#layers/rich-editor/utils/util-rich-paste-source';
import type { BoardDetail } from '~/composables/board/api/useBoardApi.types';
import type { GuestCaptchaProblem } from '~/composables/board/useGuestCaptcha.types';
import type { PostBoardGroup, PostBoardOption, PostFixedTarget, PostFormValues } from '~/components/board/PostEditorForm.types';
import UtilBoard from '~/utils/util-board';
import UtilIrobitTalk from '~/utils/util-irobit-talk';
import UtilPrefixAuto, { type PrefixAutoPick } from '~/utils/util-prefix-auto';
import UtilPost from '~/utils/util-post';
import UtilPostMessages from '~/utils/util-post-messages';
import UtilPostOps from '~/utils/util-post-ops';
import UtilRichEmoticon from '#layers/rich-editor/utils/util-rich-emoticon';
import UtilRichJjal from '#layers/rich-editor/utils/util-rich-jjal';
import UtilJjal from '~/utils/util-jjal';
import UtilEmoticonMessages from '~/utils/util-emoticon-messages';

interface Props {
    board: BoardDetail;
    modelValue: PostFormValues;
    submitLabel: string;
    /** 게시판 고르기(글쓰기만) — 비면 게시판 이름만 보인다 */
    boardOptions?: PostBoardOption[];
    /** 게시판 고르기를 묶어 보일 때(글쓰기 — 메뉴 맨 위 그룹별, 사용자 결정 2026-12-03)의 묶음. 비면 `boardOptions` 를 납작하게 보인다(보일지는 `boardOptions` 로 정한다) */
    boardGroups?: PostBoardGroup[];
    boardSlug?: string;
    /** 게시판 고르기가 없을 때 게시판 이름 대신 보일 자리(소모임 글쓰기 — 「소모임: 이름」) */
    fixedTarget?: PostFixedTarget | null;
    /** 비회원 이름·비밀번호·자동입력 방지 칸을 보인다(비회원 글쓰기) */
    guestMode?: boolean;
    /** 비회원 규칙(링크 0개·이미지 불가)을 적용한다 — 비회원 글쓰기와 비회원 글 고치기 */
    guestRules?: boolean;
    /** 서버 `400 VALIDATION` 의 `fields` */
    fieldErrors?: Record<string, string>;
    /** 칸에 붙지 않는 서버 문구 */
    formError?: string;
    submitting?: boolean;
    /** 에디터 이미지 한 장을 올리는 함수(페이지가 `useImageApi` 로 만든다) — 없으면 이미지 단추를 감춘다 */
    upload?: RichImageUploader | null;
    /** 단계 입력 — 0 한 번에 · 1 `lead` 단계(게시판·말머리·`lead`) · 2 나머지 단계 */
    step?: 0 | 1 | 2;
    /** 붙여 넣은 글 끝의 출처 줄을 찾아 `pasteSource` 로 알린다 — 화면에 출처 칸이 있을 때만(글쓰기·고치기) */
    pasteSources?: boolean;
    /** 말머리 자동 고르기(새 글만 — 글쓰기 화면이 켠다). 게시판 `prefixAuto` 가 꺼져 있으면 하지 않는다 */
    autoPrefix?: boolean;
}

const props = withDefaults(defineProps<Props>(), {
    boardOptions: () => [],
    boardGroups: () => [],
    boardSlug: '',
    fixedTarget: null,
    guestMode: false,
    guestRules: false,
    fieldErrors: () => ({}),
    formError: '',
    submitting: false,
    upload: null,
    step: 0,
    pasteSources: false,
    autoPrefix: false,
});

const emit = defineEmits<{
    /** `meta.auto` — 말머리 자동 고르기가 바꾼 값(화면이 말머리 기본 양식을 채우지 않게) */
    'update:modelValue': [value: PostFormValues, meta?: { auto: boolean }];
    'update:boardSlug': [value: string];
    /** 에디터가 처음 만들어졌을 때의 정규화된 HTML — 고치기 화면이 「고쳤는가」의 기준으로 쓴다 */
    editorReady: [html: string];
    /** 붙여 넣은 글 끝에서 출처를 찾았다(`pasteSources` 일 때만) — 출처 칸에 넣는 것은 화면이 한다 */
    pasteSource: [source: RichPasteSource];
    submit: [];
    cancel: [];
    /** [등록]을 눌렀다(검사 전) — 화면이 덧붙인 칸의 검사 문구를 함께 보이려고 */
    attempt: [];
    /** 단계 입력의 [다음]·[이전] */
    next: [];
    prev: [];
}>();

const { t } = useI18n();
const { localizedName } = useLocalizedName();
const adultId = useId();
/** 한 번 [등록]을 누른 뒤부터 화면 검사 문구를 보인다 */
const tried = ref(false);

function patch(change: Partial<PostFormValues>): void {
    emit('update:modelValue', { ...props.modelValue, ...change });
}

/**
 * 말머리 필수(게시판 유효 정책 `prefixRequired` — ai-news-reporter-contract 「뉴스 게시판 글 규칙」). 고를 말머리가 하나도 없으면 막지 않는다(서버 판정에 맡긴다 — 고를 수 없는 칸으로 등록을 막지 않게).
 * 켜져 있으면 「말머리 없음」을 빼고 자리 글자 「말머리 고르기」, [등록] 때 비었으면 칸 아래 「말머리를 골라 주세요」
 */
const prefixRequired = computed(() => props.board.prefixRequired === true && writablePrefixes.value.length > 0);

/**
 * 글쓰기에서 고를 말머리 — 운영진 전용은 운영진에게만. 「IROBIT 한 줄 토크」(공통 키 IROBIT_TALK)는 운영 말머리라 보이지 않는다(질문 글은 관리자에서 올린다, 사용자 2026-12-18).
 * 다만 이미 그 말머리인 글을 고칠 때는 그대로 둔다(빈 칸으로 바뀌지 않게).
 */
const writablePrefixes = computed(() =>
    UtilBoard.selectablePrefixes(props.board, props.board.viewer.staff).filter((p) => !UtilIrobitTalk.isTalk(p) || p.id === props.modelValue.prefixId),
);
const prefixMissing = computed(() => prefixRequired.value && !props.modelValue.prefixId);
/** 말머리 칸 오류 — 서버 `fields.prefix`(·옛 `fields.prefixId`)가 먼저, 아니면 [등록] 뒤 화면 검사 */
const prefixError = computed(() => props.fieldErrors.prefix || props.fieldErrors.prefixId || (tried.value && prefixMissing.value ? t('post.prefixRequired') : ''));

/** 고를 수 있는 말머리 — 운영진 전용은 운영진에게만. 성인 전용 말머리는 이름 뒤에 19금 표시. 말머리 필수면 「말머리 없음」을 뺀다 */
const prefixOptions = computed(() => [
    ...(prefixRequired.value ? [] : [{ value: null as string | null, label: t('post.prefixNone') }]),
    ...writablePrefixes.value.map((p) => ({
        value: p.id as string | null,
        label: p.adultOnly && props.board.allowAdult ? t('post.prefixAdultOnly', { name: p.name }) : p.name,
    })),
]);

const adultHintId = useId();
const secretId = useId();
const secretHintId = useId();
/** 비밀글 칸의 모습 — 회원·비회원 글쓰기와 고치기가 같다(비회원 비밀글은 글 비밀번호로 연다) */
const secretMode = computed(() => UtilPostOps.secretMode(props.board));
/** 비회원 글(쓰기·고치기) — 비밀글 안내를 「글 비밀번호로 열어요」로 */
const guestSecret = computed(() => props.guestMode || props.guestRules);
/** 성인 전용 말머리인가(19금 허용 게시판에서만 뜻이 있다 — 서버도 같다) */
function adultOnlyPrefix(prefixId: string | null): boolean {
    return props.board.allowAdult && prefixId !== null && props.board.prefixes.some((p) => p.id === prefixId && p.adultOnly === true);
}
/** 고른 말머리가 성인 전용이라 19금 체크가 켜진 채 잠겼다 */
const adultLocked = computed(() => adultOnlyPrefix(props.modelValue.prefixId));
/** AI 연애상담소 말머리를 골랐다 — 글쓰기 화면에도 상담 경고 한 줄(ai-love-counsel-contract) */
const counselPrefix = computed(() => props.modelValue.prefixId !== null && props.board.prefixes.some((p) => p.id === props.modelValue.prefixId && p.counsel === true));

/** 말머리 고르기 — 성인 전용 말머리면 19금을 켜고, 성인 전용 말머리에서 다른 말머리로 옮기면 그 말머리가 켰던 19금을 끈다 */
function pickPrefix(prefixId: string | null): void {
    // 직접 골랐다(「말머리 없음」 포함) — 이 게시판에서는 더 자동으로 바꾸지 않는다
    prefixTouched.value = true;
    const locked = adultOnlyPrefix(prefixId);
    patch({ prefixId, ...(locked ? { adult: true } : adultLocked.value ? { adult: false } : {}) });
}

/* ── 말머리 자동 고르기(prefix-auto-contract) — 새 글에서 말머리를 직접 고르지 않았으면 제목·본문이 멈춘 뒤 찾는 말로 다시 고른다 ── */
const prefixTouched = ref(false);
const autoPick = ref<PrefixAutoPick | null>(null);
const autoOn = computed(() => props.autoPrefix && props.board.prefixAuto !== false);
/** 지금 말머리가 자동으로 고른 그 말머리인가 — 「✨자동」·설명 한 줄 */
const autoShown = computed(() => autoOn.value && !prefixTouched.value && autoPick.value !== null && props.modelValue.prefixId === autoPick.value.prefixId);
let autoTimer: ReturnType<typeof setTimeout> | null = null;

function prefixLabelOf(value: unknown): string | null {
    return prefixOptions.value.find((o) => o.value === (value ?? null))?.label ?? null;
}
function runAutoPrefix(): void {
    autoTimer = null;
    if (!autoOn.value || prefixTouched.value) return;
    const current = props.modelValue.prefixId;
    // 다른 곳에서 정한 말머리(주소로 넘어온 말머리 등)는 건드리지 않는다
    if (current !== null && current !== autoPick.value?.prefixId) return;
    const next = UtilPrefixAuto.pick(UtilPrefixAuto.candidates(props.board.prefixes), props.modelValue.title, props.modelValue.content);
    autoPick.value = next;
    const nextId = next?.prefixId ?? null;
    if (nextId !== current) emit('update:modelValue', { ...props.modelValue, prefixId: nextId }, { auto: true });
}
function scheduleAutoPrefix(): void {
    if (!autoOn.value || prefixTouched.value) return;
    if (autoTimer) clearTimeout(autoTimer);
    autoTimer = setTimeout(runAutoPrefix, UtilPrefixAuto.DEBOUNCE_MS);
}
watch(() => [props.modelValue.title, props.modelValue.content], scheduleAutoPrefix);
// 게시판을 바꾸면 처음부터(말머리는 게시판마다 다르다)
watch(
    () => props.board.id,
    () => {
        prefixTouched.value = false;
        autoPick.value = null;
        scheduleAutoPrefix();
    },
);
onBeforeUnmount(() => {
    if (autoTimer) clearTimeout(autoTimer);
});

/** 게시판 글 에디터 수준 — `NONE` 이면 Textarea */
const editorLevel = computed(() => UtilBoard.postEditor(props.board));
/** 에디터 이미지 올리기 — 고급 + 게시판 허용 + 회원(비회원 글쓰기·비회원 글 고치기는 감춘다) + 올리기 함수 */
const imageOn = computed(() => props.upload !== null && UtilBoard.imageUploadOn(props.board, props.guestMode || props.guestRules || props.board.viewer.guest));
/** 에디터 — 이모티콘 고르기 창이 커서 자리에 넣는다 */
const editorRef = ref<{ insertText: (text: string) => void; insertEmoticon: (id: string) => void; insertJjal: (id: string) => void } | null>(null);
/** 에디터 넣기 메뉴(「/」 로보티콘·짤 · 「:」 전체)가 여는 고르기 창 — 툴바 단추와 같은 창 */
const pickerRef = ref<{ show: (tab: RichQuickPickerTab, anchor?: HTMLElement | null) => void } | null>(null);
/** 붙여 넣은 주소의 링크 카드 미리보기 — 고급 수준만(서버 정화가 간단 수준 글의 카드를 버린다). 비회원은 묻지 않고 링크 글자 */
const linkPreview = useEditorLinkPreview();
/** 에디터의 이모티콘 그림 찾기(카탈로그) — 고치는 글에 토큰이 있으면 그림으로 보이게 미리 받는다(늦게 오면 에디터가 다시 그린다) */
const catalog = useEmoticonCatalog();
const emoticonSource = catalog.editorSource;
watch(
    () => UtilRichEmoticon.has(props.modelValue.content),
    (has) => {
        if (has) void catalog.ensureLoaded();
    },
    { immediate: true },
);
/** 에디터의 짤 그림 찾기 — 고치는 글에 짤 토큰이 있으면 정보를 미리 받는다(늦게 오면 에디터가 다시 그린다) */
const jjalCatalog = useJjalCatalog();
const jjalSource = jjalCatalog.editorSource;
watch(
    () => UtilRichJjal.ids(props.modelValue.content).join(','),
    (ids) => {
        if (ids) void jjalCatalog.ensure(ids.split(','));
    },
    { immediate: true },
);
/** 짤 탭 — 게시판 본문 짤 허용(`postJjalAllowed` — 이미지 올리기 허용과 따로) */
const jjalAllowed = computed(() => UtilJjal.postAllowed(props.board));
const jjalToast = useAppToast();

/** 고른 짤을 넣는다 — 글은 5개까지(서버 규칙 — 넘으면 넣지 않고 알린다) */
function insertJjal(id: string): void {
    if (UtilRichJjal.count(props.modelValue.content) >= UtilJjal.MAX_PER_POST) {
        jjalToast.show(t('jjal.tooManyPost', { max: UtilJjal.MAX_PER_POST }));
        return;
    }
    editorRef.value?.insertJjal(id);
}
/** 에디터의 첨부 상태 — 올리는 중·실패한 이미지가 있으면 등록을 막는다 */
const media = ref<RichEditorMediaState>({ images: 0, videos: 0, uploading: 0, failed: 0 });
const mediaProblem = computed(() => (media.value.uploading > 0 ? t('post.imagesUploading') : media.value.failed > 0 ? t('post.imagesFailed') : ''));

const contentLength = computed(() => UtilPost.contentLength(props.modelValue.content, props.modelValue.contentFormat));

const titleProblem = computed(() => UtilPost.titleProblem(props.modelValue.title));
const contentProblem = computed(() => UtilPost.contentProblem(props.modelValue.content, props.modelValue.contentFormat));
const nameProblem = computed(() => (props.guestMode ? UtilPost.guestNameProblem(props.modelValue.guestName, props.board.guestRules) : null));
const passwordProblem = computed(() => (props.guestMode ? UtilPost.guestPasswordProblem(props.modelValue.guestPassword, props.board.guestRules) : null));
/** 자동입력 방지 문제(작업 증명 기다리기 · 글자 입력 비었음) — `BoardGuestFields` 가 올려 준다 */
const captchaProblem = ref<GuestCaptchaProblem | null>(props.guestMode && props.board.guestRules.captchaRequired ? 'PENDING' : null);
const captchaMissing = computed(() => props.guestMode && props.board.guestRules.captchaRequired && (captchaProblem.value !== null || !props.modelValue.captchaToken));

const titleError = computed(() => props.fieldErrors.title || (tried.value ? UtilPostMessages.title(t, titleProblem.value) : ''));
/** 이모티콘 토큰이 한 본문 한도(20개)를 넘었다 — 판정은 서버(`400 VALIDATION`), 화면은 미리 막는다 */
/** 본문 로보티콘 — 저장 직전 서버 검사와 같은 규칙(개수 21개부터 · 가지지 않은 팩)으로 미리 막는다(`useEmoticonBodyCheck` → `UtilEmoticonRule.check`) */
const emoticonCheck = useEmoticonBodyCheck(() => props.modelValue.content);
const emoticonOver = computed(() => emoticonCheck.problem.value !== null);
watch(
    () => UtilRichEmoticon.has(props.modelValue.content),
    (has) => {
        if (has) emoticonCheck.prepare();
    },
    { immediate: true },
);
const contentError = computed(
    () =>
        props.fieldErrors.content ||
        (tried.value ? UtilPostMessages.content(t, contentProblem.value) : '') ||
        (tried.value ? UtilEmoticonMessages.bodyProblem(t, emoticonCheck.problem.value, emoticonCheck.labelOf) : ''),
);
const guestNameError = computed(() => props.fieldErrors['guest.name'] || (tried.value ? UtilPostMessages.guestName(t, nameProblem.value, props.board.guestRules) : ''));
const guestPasswordError = computed(() => props.fieldErrors['guest.password'] || (tried.value ? UtilPostMessages.guestPassword(t, passwordProblem.value, props.board.guestRules) : ''));
const captchaError = computed(() => props.fieldErrors['guest.captchaToken'] || (tried.value && captchaMissing.value ? UtilPostMessages.guestCaptcha(t, captchaProblem.value ?? 'PENDING') : ''));

const linkWarning = computed(() =>
    UtilPostMessages.links(
        t,
        UtilPost.linkProblem(props.modelValue.content, { guest: props.guestRules, guestRules: props.board.guestRules, newMember: props.board.newMemberRules, allowImages: true, format: props.modelValue.contentFormat }),
        props.board.guestRules,
        props.board.newMemberRules,
    ),
);

const siteInfo = useSiteInfoState();
/** 새싹 등급 다음 등급 이름(사이트 정보 등급 목록의 서열 두 번째) — 목록이 없으면 null(「등급이 오르면」으로) */
const nextGradeLabel = computed(() => {
    const grades = [...(siteInfo.value?.grades ?? [])].sort((a, b) => a.level - b.level);
    return grades[1]?.label ?? null;
});

/** 지켜야 할 링크·이미지 규칙 고지(제목 아래 상자) — 비회원·새싹 등급에게만 */
const ruleHint = computed(() => {
    if (props.guestRules) return props.board.guestRules.linkLimit === 0 ? t('post.guestNoLink') : t('post.guestLinkLimit', { n: props.board.guestRules.linkLimit });
    const rules = props.board.newMemberRules;
    if (!rules.applies) return '';
    return nextGradeLabel.value
        ? t('post.newMemberRuleNext', { links: rules.linkLimit, images: rules.imageLimit, grade: nextGradeLabel.value })
        : t('post.newMemberRule', { links: rules.linkLimit, images: rules.imageLimit });
});

/** 본문 빈 자리 안내 글자 — 비회원·새싹 등급이면 같은 규칙을 한 줄로 덧붙인다(글 양식이 채워진 게시판은 보이지 않는다 — 상자로 충분) */
/** 글쓰기 안내문 — 「본문 빈칸에」 게시판: 본문이 비어 있고 아직 본문을 누르지 않았으면 본문 빈 자리에, 본문이 채워져 있으면 맨 위 상자에, 빈 본문을 한 번 누르면 어디에도 없다. 그 밖 게시판: 늘 맨 위 상자 */
const guideText = computed(() => props.board.writeGuideText?.trim() ?? '');
const guideSeen = ref(false);
const contentEmpty = computed(() => contentLength.value === 0);
const guideBodyMode = computed(() => props.board.writeGuideInBody === true);
const guideInBody = computed(() => guideBodyMode.value && !!guideText.value && !guideSeen.value && contentEmpty.value);
const guideOnTop = computed(() => !!guideText.value && (!guideBodyMode.value || (!guideSeen.value && !contentEmpty.value)));
function onContentFocus(): void {
    if (guideBodyMode.value && guideText.value && contentEmpty.value) guideSeen.value = true;
}

const contentPlaceholder = computed(() => {
    const base = guideInBody.value ? guideText.value : t('post.contentPlaceholder');
    let rule = '';
    if (props.guestRules) rule = props.board.guestRules.linkLimit === 0 ? t('post.guestNoLinkShort') : t('post.guestLinkLimitShort', { n: props.board.guestRules.linkLimit });
    else if (props.board.newMemberRules.applies) rule = t('post.newMemberRuleShort', { links: props.board.newMemberRules.linkLimit, images: props.board.newMemberRules.imageLimit });
    if (!rule) return base;
    return guideInBody.value ? `${base}\n\n${rule}` : t('post.contentPlaceholderWithRule', { base, rule });
});

/** 비회원 이름 — 비어 있으면 기본 「비회원」 또는 이 브라우저에 기억한 이름으로 채우고(화면이 뜬 뒤), 등록할 때 기억한다(`useGuestNameMemory`, 사용자 2026-12-01) */
const guestNameMemory = useGuestNameMemory();
onMounted(() => {
    if (props.guestMode && !props.modelValue.guestName) patch({ guestName: guestNameMemory.initial() });
});

function submit(): void {
    // 1단계에서 엔터로 제출되면 [다음]과 같게
    if (props.step === 1) return void emit('next');
    emit('attempt');
    tried.value = true;
    if (props.submitting) return;
    if (prefixMissing.value || titleProblem.value || contentProblem.value || emoticonOver.value || nameProblem.value || passwordProblem.value || captchaMissing.value || mediaProblem.value) return;
    if (props.guestMode) guestNameMemory.remember(props.modelValue.guestName);
    emit('submit');
}
</script>
