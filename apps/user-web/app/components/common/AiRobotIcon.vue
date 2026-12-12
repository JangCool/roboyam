<template>
    <!--
        아이로빗 AI 로봇 아이콘(메뉴 아이콘 이름 `ai-robot` — 사용자 2026-12-13 시안 D2 확정, 직접 그린 색 그림).
        하늘색→파랑 둥근 머리 · 진한 파랑 귀 · 아주 짧은 목 위 분홍 안테나 구슬 · 어두운 얼굴 화면에 하늘빛 「AI」.
        선 아이콘(`TablerIcon`)과 달리 글자 색을 따르지 않는 색 그림이다 — 메뉴 이름 앞 그림 글자(🍀·🔥) 자리에 같은 크기로 들어간다. 크기는 부모가 클래스로 준다. 장식이라 읽지 않는다
    -->
    <svg viewBox="0 0 24 24" aria-hidden="true" focusable="false">
        <defs>
            <linearGradient :id="gid" x1="0" y1="0" x2="0" y2="1">
                <stop offset="0" stop-color="#7dd3fc" />
                <stop offset="1" stop-color="#3b82f6" />
            </linearGradient>
        </defs>
        <rect x="1.6" y="11" width="2.8" height="5.4" rx="1.4" fill="#2563eb" />
        <rect x="19.6" y="11" width="2.8" height="5.4" rx="1.4" fill="#2563eb" />
        <rect x="11.3" y="5.2" width="1.4" height="1.3" fill="#93c5fd" />
        <circle cx="12" cy="4.1" r="1.6" fill="#f472b6" />
        <circle cx="11.5" cy="3.6" r="0.5" fill="#fff" fill-opacity="0.8" />
        <rect x="4" y="6" width="16" height="15.2" rx="4.2" :fill="`url(#${gid})`" />
        <rect x="6.1" y="8.6" width="11.8" height="10.3" rx="2.6" fill="#0f1e3d" />
        <path d="M8.3 16.9l1.75 -5.3l1.75 5.3M8.95 15.1h2.2M15 11.6v5.3" fill="none" stroke="#67e8f9" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" />
    </svg>
</template>

<script setup lang="ts">
/** 그러데이션 ID — 한 화면에 여러 개 그려도 겹치지 않게 */
const gid = `ai-robot-${useId()}`;
</script>
