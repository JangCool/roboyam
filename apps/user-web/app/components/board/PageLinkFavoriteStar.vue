<template>
    <!--
        화면 제목 옆 링크 즐겨찾기 ☆(`docs/features/board-favorites-contract.md` 「화면 (2026-12-12)」, 사용자 2026-12-12 「PC 에서도 링크 메뉴를 즐겨찾기에」).
        지금 주소를 정확히 가리키는 공개 메뉴 `PATH` 항목(예: 불장연구소 「공시 소식」 `/stock/disclosures`)이 있으면 게시판 제목 옆과 같은 ☆, 없으면 아무것도 그리지 않는다.
        같은 주소 항목이 여럿이면 메뉴 트리에서 먼저 나온 하나(`useBoardFavorites().linkRowAt`). 비회원이 누르면 로그인 안내(`toggleKey`).
        공통 제목 머리 `PageTitleHead` 는 `title-after` 를 받지 않았을 때 이것을 스스로 놓는다 — 그 밖의 제목(공시 소식·경제 일정·공동구매 등)은 제목 옆에 직접 둔다.
    -->
    <BoardFavoriteStar v-if="key" :on="fav.isFavoriteKey(key)" :name="name" @toggle="onToggle" />
</template>

<script setup lang="ts">
const fav = useBoardFavorites();
const route = useRoute();
// 메뉴 이름은 운영자가 만든 동적 이름이다 — `label`(한국어)과 선택 영문명 `nameEn` 을 지금 언어로 고른다
const { localizedName } = useLocalizedName();

const row = computed(() => fav.linkRowAt(route.path));
const key = computed(() => (row.value ? fav.keyOf(row.value) : null));
const name = computed(() => (row.value ? localizedName(row.value.node.label, row.value.node.nameEn) : ''));

function onToggle(): void {
    if (key.value) void fav.toggleKey(key.value);
}
</script>
