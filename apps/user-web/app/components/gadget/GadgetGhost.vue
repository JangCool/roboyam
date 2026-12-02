<template>
    <!--
        자리 줄 감싸개 — 요소를 만들지 않고 내용만 그린다. `on` 이면 안의 사진 칸(`GadgetThumb`)이 그림을 받지 않고 같은 크기 빈 상자만 그린다(`provideGadgetGhost`).
        목록 가젯이 꽉 찬 높이를 지키려고 그리는 보이지 않는 자리 줄(`UtilGadgetGhost` — 사용자 2026-12-02)에 쓴다. 보이지 않게·포커스 없이는 줄 요소의 `UtilGadgetGhost.attrs` 가 한다.
    -->
    <slot />
</template>

<script setup lang="ts">
interface Props {
    /** 자리 줄인가 */
    on?: boolean;
}

const props = withDefaults(defineProps<Props>(), { on: false });

provideGadgetGhost(() => props.on);
</script>
