<template>
    <!--
        글 머리의 작성자 줄 — 작성자(아바타 · 이름 · 등급 등 `PostAuthorLabel`) · 쓴 시각(수정됨) · 조회 · 추천.
        글 상세(`pages/posts/[id]` 머리)와 가젯 「내용 보기」 창(`GadgetPostQuickView` 제목 아래)이 같은 모양으로 쓴다(사용자 2026-12-12 「원 게시물 본문 상단 정보 그대로」).
        회원 작성자 앞 작은 이니셜 동그라미 — 장착한 프로필 테두리가 여기 보인다(글 목록·피드·가젯 글 줄도 같은 크기 — `PostAuthorLabel avatar`, 가젯 촘촘 줄은 제외 · 댓글·쪽지는 줄이 좁아 닉네임 색만).
        사업자 핫딜 글(2차)은 회원 닉네임 대신 상호 + 「사업자」(프로필·테두리 없음). 익명 글은 회색 원 안 사람 아이콘 + 「익명」(프로필 링크·호버 없음 — `PostAuthorLabel` 이 가린다).
    -->
    <div class="flex flex-wrap items-center gap-x-2 gap-y-1 text-xs text-muted-color" data-testid="post-head-meta">
        <ProfileBorderAvatar
            v-if="post.author.kind === 'MEMBER' && !bizDeal"
            :initial="UtilPointShop.initial(post.author.name)"
            :src="avatar"
            :still-src="avatarStill"
            size="xs"
            :border-style="decoration?.profileBorder ?? null"
            :ai="!!post.author.ai"
            :seedling="!!pioneer && pioneer.first && !pioneer.dead"
            :ghost="pioneer?.dead === true"
        />
        <PostAuthorLabel :author="UtilHotdeal.authorOf(post.author, post.deal)" :avatar="post.author.kind === 'ANONYMOUS'" :official="UtilIrobitTalk.isTalk(post.prefix)" show-ip strong link menu class="text-sm" />
        <span aria-hidden="true">·</span>
        <time :datetime="post.createdAt" :title="time.full(post.createdAt)">{{ time.detail(post.createdAt) }}</time>
        <span v-if="post.updatedAt" :title="time.full(post.updatedAt)">{{ t('post.edited') }}</span>
        <span aria-hidden="true">·</span>
        <span>{{ t('post.views', { n: post.viewCount.toLocaleString() }) }}</span>
        <span aria-hidden="true">·</span>
        <span>{{ t('post.likes', { n: post.likeCount.toLocaleString(), like: likeLabel }) }}</span>
    </div>
</template>

<script setup lang="ts">
import type { PostDetail } from '~/composables/board/api/usePostApi.types';
import UtilHotdeal from '~/utils/util-hotdeal';
import UtilIrobitTalk from '~/utils/util-irobit-talk';
import UtilPointShop from '~/utils/util-point-shop';

interface Props {
    post: PostDetail;
}

const props = withDefaults(defineProps<Props>(), {});

const { t } = useI18n();

/** 추천 이름(게시판 기본 설정 「추천 이름」 — 떡상 등) */

const likeLabel = usePostLikeLabel();
const time = useDisplayTime();
const decorations = useMyDecoration();

/** 사업자 핫딜 글 — 회원 아바타 대신 상호 */
const bizDeal = computed(() => UtilHotdeal.isBusiness(props.post.deal));
/** 개척자 표시(pioneer-history-contract 규칙 11) — 1번 개척자는 아바타 위 새싹, 전설이 된 개척자(탈퇴)는 아바타 자리 유령. 깃발은 `PostAuthorLabel` 이 그린다 */
const pioneer = computed(() => (props.post.author.kind === 'MEMBER' ? (props.post.author.pioneer ?? null) : null));
/** 글쓴이 장식(테두리) — 서버 `author.decoration` 에 내가 방금 장착·해제한 것을 겹친다 */
const decoration = computed(() => decorations.decorationOf(props.post.author.memberId, props.post.author.decoration));
/** 글쓴이 아바타 — 서버 `author.avatarUrl` 에 내가 방금 고른 것을 겹친다(비회원은 null → 이니셜) */
const avatar = computed(() => decorations.avatarOf(props.post.author.memberId, props.post.author.avatarUrl));
/** 움직이는 아바타의 정지 그림(움직임 줄이기) */
const avatarStill = computed(() => decorations.avatarStillOf(props.post.author.memberId, props.post.author.avatarStillUrl));
</script>
