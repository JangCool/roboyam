<template>
    <!--
        개척자·역사관 회원 한 명 — 작은 아바타(1번 개척자는 새싹, 전설이 된 개척자는 유령) + 이름 + 깃발(순위가 있을 때).
        비공개 프로필은 아바타·닉네임을 가리고 「비공개 개척자」/「비공개 회원」(깃발은 보인다, 규칙 13), 탈퇴는 「탈퇴한 회원」, 전설이 된 개척자는 박제 닉네임 + 유령.
        게시판 개척자 띠 · 역사관 연표 · 게시판 연혁 카드가 같이 쓴다. `link` 면 이름이 공개 프로필 링크(가린 회원·전설·탈퇴는 링크 없음).
    -->
    <span class="inline-flex min-w-0 items-center gap-1.5" data-testid="pioneer-member">
        <ProfileBorderAvatar
            :initial="hidden ? '?' : UtilPointShop.initial(member.nickname)"
            :src="hidden || member.dead ? null : (member.avatarUrl ?? null)"
            :still-src="hidden || member.dead ? null : (member.avatarStillUrl ?? null)"
            :size="size"
            :surface="surface"
            :seedling="flagShown && first && !member.dead"
            :ghost="member.dead"
            lazy
        />
        <NuxtLink v-if="profilePath" :to="profilePath" class="min-w-0 truncate font-semibold hover:underline focus-visible:outline-2 focus-visible:outline-primary" :class="nameClass">{{ name }}</NuxtLink>
        <span v-else class="min-w-0 truncate font-semibold" :class="[nameClass, hidden ? 'text-muted-color' : '']">{{ name }}</span>
        <PioneerFlag v-if="member.dead" dead :label="deadLabel" />
        <PioneerFlag v-else-if="flagShown" :rank="rank" :first="first" :board-name="boardName" />
    </span>
</template>

<script setup lang="ts">
import type { PioneerMember } from '~/composables/pioneer/api/usePioneerApi.types';
import UtilPioneerMessages from '~/utils/util-pioneer-messages';
import UtilPointShop from '~/utils/util-point-shop';
import UtilProfile from '~/utils/util-profile';

interface Props {
    member: PioneerMember;
    /** 개척자 순위 — 있으면 깃발 */
    rank?: number | null;
    first?: boolean;
    /** 깃발 툴팁의 게시판 이름 */
    boardName?: string | null;
    /** 이름 가린 글자 — 개척자 띠는 「비공개 개척자」, 역사관은 「비공개 회원」 */
    where?: 'band' | 'history';
    /** 이름을 공개 프로필 링크로 */
    link?: boolean;
    /** 전설이 된 개척자면 유령 옆에 「전설이 된 개척자」 */
    deadLabel?: boolean;
    size?: '2xs' | 'xs' | 'sm';
    surface?: 'page' | 'card';
    nameClass?: string;
}

const props = withDefaults(defineProps<Props>(), { rank: null, first: false, boardName: null, where: 'band', link: false, deadLabel: false, size: 'xs', surface: 'card', nameClass: 'text-sm' });

const { t } = useI18n();
/** 가린 회원(비공개) — 아바타·닉네임 없음 */
const hidden = computed(() => props.member.private && !props.member.dead);
const name = computed(() => UtilPioneerMessages.memberName(t, props.member, props.where));
const flagShown = computed(() => (props.rank ?? 0) > 0 || props.first);
const profilePath = computed(() => (props.link && !hidden.value && !props.member.dead && props.member.memberId && props.member.nickname ? UtilProfile.path(props.member.memberId) : null));
</script>
