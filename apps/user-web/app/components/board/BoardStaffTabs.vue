<template>
    <!--
        게시판 운영 내역 탭 머리 — 「처리 내역」(`/boards/{slug}/actions`) · 「제재 내역」(`/boards/{slug}/sanctions`) · 「칭호 신청」(`/boards/{slug}/titles` — member-title-contract 「구현 결정」 5, 매니저 심사) · 「구매 인증」(`/boards/{slug}/purchase-proofs` — trial-group-contract, 구입 경로 받는 게시판만) 화면 위에 같이 선다(board-staff-action-contract 「화면 > user-web」).
        게시판 이름(→ 게시판 — 게시판 목록과 같은 제목 머리 `PageTitleHead`, 사용자 2026-12-04 「타이틀이 너무 작게 붙어 있다」) + 탭(주소 링크 — 지금 화면은 `aria-current="page"`). 운영진 판정은 각 화면의 목록 응답이 한다.
        화면 제목은 게시판 이름(h1)이고 각 화면의 「처리 내역」 등은 그 아래 구획 제목(h2)이다. 감싸는 카드는 게시판 목록과 같은 `gadget-card`(머리 없음).
    -->
    <div>
        <PageTitleHead :title="boardName" title-testid="board-staff-board-name">
            <template #title>
                <NuxtLink :to="`/boards/${encodeURIComponent(slug)}`" class="hover:underline">{{ boardName }}</NuxtLink>
            </template>
        </PageTitleHead>
        <nav class="mt-3 flex gap-1 border-b border-surface" :aria-label="t('boardStaffAction.tabsLabel')" data-testid="board-staff-tabs">
            <NuxtLink
                v-for="tab in tabs"
                :key="tab.key"
                :to="tab.to"
                :aria-current="tab.key === active ? 'page' : undefined"
                class="-mb-px border-b-2 px-3 py-2 text-sm"
                :class="tab.key === active ? 'border-primary font-semibold text-color' : 'border-transparent text-muted-color hover:text-color'"
                :data-testid="`board-staff-tab-${tab.key}`"
            >
                {{ tab.label }}
            </NuxtLink>
        </nav>
    </div>
</template>

<script setup lang="ts">
import UtilBoardSanction from '~/utils/util-board-sanction';
import UtilBoardStaffAction from '~/utils/util-board-staff-action';
import UtilMemberTitle from '~/utils/util-member-title';
import UtilTrial from '~/utils/util-trial';

interface Props {
    /** 게시판 slug */
    slug: string;
    /** 화면 언어의 게시판 이름 */
    boardName: string;
    /** 지금 화면 */
    active: 'actions' | 'sanctions' | 'titles' | 'purchaseProofs';
    /** 구입 경로를 받는 게시판(`purchaseSourceMode` 끔 아님) — 「구매 인증」 탭을 보인다 */
    purchaseProofs?: boolean;
}

const props = withDefaults(defineProps<Props>(), { purchaseProofs: false });

const { t } = useI18n();

const tabs = computed(() => [
    { key: 'actions' as const, label: t('boardStaffAction.tabActions'), to: UtilBoardStaffAction.listPath(props.slug) },
    { key: 'sanctions' as const, label: t('boardStaffAction.tabSanctions'), to: UtilBoardSanction.listPath(props.slug) },
    // 칭호 신청 심사(그 게시판에 연결된 칭호만 — 매니저가 아니거나 연결된 칭호가 없으면 그 화면이 안내한다)
    { key: 'titles' as const, label: t('memberTitle.staffTab'), to: UtilMemberTitle.staffPath(props.slug) },
    // 구매 인증 확인(trial-group-contract 「구현 결정」 7) — 구입 경로를 받는 게시판만(지금 화면이 그 탭이면 늘)
    ...(props.purchaseProofs || props.active === 'purchaseProofs' ? [{ key: 'purchaseProofs' as const, label: t('trial.staffTab'), to: UtilTrial.staffPath(props.slug) }] : []),
]);
</script>
