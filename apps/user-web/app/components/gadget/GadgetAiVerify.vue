<template>
    <!--
        AI 답 검증소 가젯(`AI_VERIFY` — AI·로봇 연구소, 사용자 2026-12-12). 설정은 가젯 유형(`cardStyle`)만, 서버 `data` 는 늘 null — 서버 API 가 없어 줄은 목업(`// MOCK:`)이고 **개발 서버에서만** 그린다. 운영 빌드는 줄 없이 틀의 빈 안내(「아직 검증할 질문이 없어요」 + 「질문하기 ›」).
        줄 모양은 홈 「뉴스」 가젯의 뉴스형 한 줄(`GadgetPostRow` `LINE`)과 같은 글자·줄 높이·구분선: [상태 색 굵은 글자 — 약 3.6em 칸, 말줄임 없이] 제목(한 줄 말줄임) …… [해 봄 n · 틀림이면 고친 답 n].
        상태 색: 검증 중 주황 · 맞음 초록 · 틀림 빨강(`UtilLab.STATUS_TEXT`).
        가젯 유형(`cardStyle`): 카드형이면(`ONE`, `EACH` 도 같게 — 글마다 나눌 카드가 없다) 한 열에서 머리는 카드 밖, 줄 목록은 둥근 카드 한 장 안(가젯 틀 `GadgetFrame` `boxed` — 글 목록 「따라 해 보기」와 같은 줄 글자·여백·구분선).
        「더보기」: 운영자가 정한 `more` 가 없으면 「질문하기 ›」(검증소 글쓰기 `/write?board=verify`). 줄은 검증소 목록(`/boards/verify`)으로 — 목업 줄은 글 ID 가 없어서(실데이터면 그 글).
    -->
    <GadgetFrame :gadget="frameGadget" empty-icon="pi pi-check-square" :empty="rows.length === 0">
        <ul class="m-0 list-none p-0" data-testid="home-ai-verify">
            <li v-for="row in rows" :key="row.id" :class="listRows ? 'border-b border-surface last:border-b-0' : ''" data-testid="home-ai-verify-row">
                <NuxtLink
                    :to="UtilLab.VERIFY_PATH"
                    class="gadget-hover flex items-center gap-2 rounded focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary"
                    :class="listRows ? 'py-2' : 'py-1'"
                >
                    <span class="inline-block min-w-[3.6em] shrink-0 whitespace-nowrap text-xs font-bold" :class="UtilLab.STATUS_TEXT[row.status]">{{ t(`lab.verifyStatus.${row.status}`) }}</span>
                    <span class="min-w-0 truncate leading-snug" :class="look === 'card' ? 'text-[0.9375rem]' : 'text-sm'">{{ row.title }}</span>
                    <span class="ml-auto shrink-0 text-xs tabular-nums text-muted-color">{{ row.status === 'WRONG' ? t('lab.verifyFixed', { n: row.fixedCount }) : t('lab.verifyTried', { n: row.triedCount }) }}</span>
                </NuxtLink>
            </li>
        </ul>
    </GadgetFrame>
</template>

<script setup lang="ts">
import type { Gadget } from '~/composables/gadget/api/useGadgetApi.types';
import { mockAiVerify } from '~/composables/gadget/api/mock/gadget-lab-mock';
import UtilGadgetNewsCard from '~/utils/util-gadget-news-card';
import UtilLab from '~/utils/util-lab';

interface Props {
    gadget: Gadget;
}

const props = withDefaults(defineProps<Props>(), {});

const { t } = useI18n();
const look = useGadgetLook();
/** 모바일 목록형(한 열) — 뉴스형 한 줄처럼 위아래 8px + 줄마다 구분선 */
const listRows = useGadgetListRows();

/** 틀의 「더보기」 — 운영자가 정한 것이 없으면 「질문하기」(검증소 글쓰기) */
const frameGadget = computed<Gadget>(() => ({ ...props.gadget, config: UtilGadgetNewsCard.oneBox(props.gadget.config), more: props.gadget.more ?? { to: UtilLab.VERIFY_WRITE_PATH, label: t('lab.verifyAsk') } }));

// MOCK: 서버 `data` 가 null 인 동안 목업 줄 — 운영에 가짜 질문이 나가지 않게 개발 서버에서만. 서버 API 생기면 실제 줄로 바꾸고 이 한정을 푼다
const rows = import.meta.dev ? mockAiVerify() : [];
</script>
