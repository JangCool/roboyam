<template>
    <!--
        뉴스 글 핵심 포인트 상자(ai-news-reporter-contract 「핵심 포인트」 — 서버 `PostDetail.keyPoints`, AI 기자 뉴스 글 3문장 · 속보 「· 」 요약 `UtilPost.worldSummary`
        · 회원 글의 「핵심 포인트」 양식 머리 `UtilPost.templateKeyPoints`). 글 상세 제목(머리) 아래·본문 위, 데스크톱·모바일 같은 모양.
        맨 위 작은 영문 머리 「KEY POINTS」(primary) · 큰 제목 「핵심 포인트」 · 파란 점 불릿. 문장은 평문이라 글자로만 그린다(v-html 금지). 쓸 문장이 없으면 상자를 그리지 않는다.
    -->
    <section v-if="items.length" class="rounded-xl border border-surface bg-surface-50 px-5 py-5 sm:px-6 dark:bg-surface-800/60" :aria-labelledby="headingId" data-testid="post-key-points">
        <p class="m-0 text-[0.6875rem] font-bold uppercase leading-none tracking-[0.12em] text-primary" aria-hidden="true">{{ t('post.keyPointsEyebrow') }}</p>
        <h2 :id="headingId" class="m-0 mt-2 text-[1.125rem] font-bold leading-snug">{{ t('post.keyPointsTitle') }}</h2>
        <ul class="m-0 mt-4 flex list-none flex-col gap-3 p-0">
            <li v-for="(line, i) in items" :key="i" class="flex items-start gap-2.5 text-[0.9375rem] leading-relaxed">
                <span class="mt-[0.6em] size-1.5 shrink-0 rounded-full bg-primary" aria-hidden="true" />
                <span class="min-w-0 break-words">{{ line }}</span>
            </li>
        </ul>
    </section>
</template>

<script setup lang="ts">
interface Props {
    /** 서버 `PostDetail.keyPoints` — null·없음·빈 배열이면 상자를 숨긴다 */
    points?: string[] | null;
}

const props = withDefaults(defineProps<Props>(), { points: null });

const { t } = useI18n();

const headingId = useId();
/** 빈 문장은 빼고 */
const items = computed(() => (props.points ?? []).map((p) => (typeof p === 'string' ? p.trim() : '')).filter((p) => p.length > 0));
</script>
