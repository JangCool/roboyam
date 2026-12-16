<template>
    <!--
        IROBIT 한 줄 토크 질문의 「아바타 줄」 미리보기 — 홈 가젯 질문 제목 줄 오른쪽과 같은 모양(사용자 2026-12-17 시안: [청년 남·여] › [중년 남·여] › [노년 남·여]).
        둥근 원 · 흰색 92% 바탕(다크에서도 그림이 보이게) · `object-cover` · 같은 묶음 안 2px · 묶음 사이 작은 회색 「›」. 크기는 가젯과 같은 26px 가 기본(칸 안 작은 미리보기는 작게).
        그림은 배포 자산 `/avatars/irobit/<id>.svg`(`UtilPointShop.avatarUrl`) — 못 읽으면 기본 아바타로. `label` 이 있으면 그림 하나로 읽히고, 없으면 꾸밈으로 감춘다.
        ⚠ user-web `GadgetIrobitTalk.vue` 의 아바타 줄과 모양을 맞춘다.
    -->
    <span class="inline-flex shrink-0 items-center" :role="label ? 'img' : undefined" :aria-label="label || undefined" :aria-hidden="label ? undefined : 'true'">
        <template v-for="(group, gi) in groups" :key="gi">
            <span v-if="gi > 0" class="mx-[3px] text-xs leading-none text-muted-color">›</span>
            <span class="inline-flex items-center gap-0.5">
                <img
                    v-for="(id, i) in group"
                    :key="`${gi}-${i}-${id}`"
                    :src="srcOf(id)"
                    alt=""
                    class="shrink-0 rounded-full bg-white/92 object-cover"
                    :style="{ width: `${size}px`, height: `${size}px` }"
                    loading="lazy"
                    decoding="async"
                    @error="failed.add(id)"
                />
            </span>
        </template>
    </span>
</template>

<script setup lang="ts">
import UtilPointShop from '~/utils/util-point-shop';

interface Props {
    /** 묶음(단계)마다 아바타 카탈로그 ID */
    groups: readonly (readonly string[])[];
    /** 동그라미 지름(px) — 가젯과 같은 26 이 기본 */
    size?: number;
    /** 읽기 도구 이름(비우면 꾸밈) */
    label?: string;
}

withDefaults(defineProps<Props>(), { size: 26, label: '' });

/** 못 읽은 그림 ID — 기본 아바타로 바꿔 그린다 */
const failed = reactive(new Set<string>());

function srcOf(id: string): string {
    return UtilPointShop.avatarUrl(failed.has(id) ? 'basic-default' : id);
}
</script>
