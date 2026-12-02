<template>
    <!--
        로고 자리 — 운영자가 올린 로고 4칸(관리자 설정 「일반」: 한글·영문 × 밝은·어두운 바탕용)에서 화면 언어와 놓인 면의 바탕에 맞는 하나를 보인다. 쓸 그림이 없으면 사이트 이름 글자만.
          · 묶음: 서버가 오늘의 묶음(기념일 규칙이 걸리면 그 묶음, 아니면 평소 로고)을 `logos` 로 준다. 성별 규칙(`genderLogos`)에 로그인 회원의 성별 쪽 묶음이 있으면 그것을 대신 쓴다(`site-logo-library-contract.md` — 기념일 → 성별 → 평소).
          · 언어: 화면 언어(`useLanguage`) — `en` 이면 영문 칸, 아니면 한글 칸.
          · 바탕: 그림을 둘(밝은 바탕용·어두운 바탕용) 함께 두고 CSS 가 하나만 보인다(`main.css` 의 `.site-logo-light`·`.site-logo-dark` — 놓인 면의 역할 변수 `--brand-logo-light`·`--brand-logo-dark`).
            면의 바탕은 테마 하나로 정해지지 않는다(야간 모드 · 주 색상 바 · 흰 모바일 바 · 색상 테마의 로고 줄 색 · 모바일/데스크톱) — 그 색을 정하는 CSS 자리에서 짝 값을 같이 채운다.
            두 칸이 같은 그림으로 대체되면 하나만 둔다.
          · 대체 순서·못 불러온 그림 건너뛰기는 `UtilSiteLogo.resolve` 한 곳.
          · 이름 글자: 「로고에 사이트 이름이 들어 있음」(`nameInLogo`)이 켜져 있으면 붙이지 않고 그림의 `alt` 가 이름이다. 꺼져 있거나 쓸 그림이 없으면 글자를 붙이고 그림의 `alt` 는 비운다(스크린 리더가 이름을 두 번 읽지 않게).
          · 모바일도 데스크톱처럼 로고 전체(아이콘 포함)를 보인다. 예외: 관리자 「모바일 상단에서 로고 캐릭터 숨기기」(`mobileTextOnly`, menu-logo-side-contract)가 켜져 있으면
            **모바일 상단 바의 로고만**(`mobileHeader` — `AppHeader` 가 켠다) md 미만에서 그림의 「글자만」 보기 자리(SVG `<view id="wordmark">`)를 보인다 — 아래 `wordmark`.
            로그인·설치·사이트 소개 머리·데스크톱은 그대로 로고 전체다.
        ⚠ 그림은 `<img src>` 로만 그린다 — SVG 로 올린 것도 서버가 주소(`/api/site/logos/{칸}.svg?v=지문`, 2026-11-16)로 주므로 `v-html` 을 쓰지 않는다.
        크기: 가로로 긴 그림 로고(약 200×36)가 잘리지 않게 높이 28px(데스크톱 32px), 가로는 비율대로 최대 220px(모바일은 화면 폭의 45% 까지) — 헤더(48·56·60px)·드로어·로그인·설치 레이아웃에서 넘치지 않는다.
          `size="lg"`(사이트 소개 머리)는 높이 48px(데스크톱 64px), 가로는 놓인 자리 폭까지. 이름 글자 크기는 둘 다 부모가 정한다.
    -->
    <span class="inline-flex min-w-0 items-center gap-2" data-cache-area="site.info">
        <!-- 글자만 쓸 때는 `<picture>` 의 md 미만 `<source>` 가 `#wordmark` 주소를 준다(데스크톱은 같은 `<img>` 의 원래 주소). `contents` 라 flex 간격은 그대로, `<source>` 는 숨겨 간격이 끼지 않는다 -->
        <picture v-if="lightSrc && lightSrc === darkSrc" class="contents">
            <source v-if="textOnly" class="hidden" :media="MOBILE" :srcset="wordmark(lightSrc)" />
            <img :src="lightSrc" :alt="imgAlt" :class="[imgClass, wordmarkClass(lightSrc)]" data-testid="site-brand-logo" @error="markFailed(lightSrc)" />
        </picture>
        <template v-else>
            <picture v-if="lightSrc" class="contents">
                <source v-if="textOnly" class="hidden" :media="MOBILE" :srcset="wordmark(lightSrc)" />
                <img :src="lightSrc" :alt="imgAlt" :class="[imgClass, wordmarkClass(lightSrc), 'site-logo-light']" data-testid="site-brand-logo" @error="markFailed(lightSrc)" />
            </picture>
            <picture v-if="darkSrc" class="contents">
                <source v-if="textOnly" class="hidden" :media="MOBILE" :srcset="wordmark(darkSrc)" />
                <img :src="darkSrc" :alt="imgAlt" :class="[imgClass, wordmarkClass(darkSrc), 'site-logo-dark']" data-testid="site-brand-logo-dark" @error="markFailed(darkSrc)" />
            </picture>
        </template>
        <span v-if="showName" class="min-w-0 truncate" data-testid="site-brand-name">{{ siteLabel }}</span>
    </span>
</template>

<script setup lang="ts">
import UtilSiteLogo from '~/utils/util-site-logo';

interface Props {
    /** 그림 크기 — `md` 상단 바·로그인·설치(기본) · `lg` 사이트 소개 머리처럼 크게 보일 곳 */
    size?: 'md' | 'lg';
    /** 모바일 상단 바의 로고인가(`AppHeader` 만 켠다) — 켜져 있고 관리자 「모바일 상단에서 로고 캐릭터 숨기기」가 켜져 있으면 md 미만에서 글자 부분만 보인다 */
    mobileHeader?: boolean;
}

const props = withDefaults(defineProps<Props>(), { size: 'md', mobileHeader: false });

/** 상단 로고 자리(헤더·모바일 메뉴·로그인·설치 레이아웃). 이름을 모르면 기본 이름(`UtilSiteName.DEFAULT`)이다. */
const { siteLabel, siteLogos: todayLogos, nameInLogo: todayNameInLogo, genderLogos, mobileTextOnly } = useSiteName();
const { language } = useLanguage();
const { user } = useAuth();

/**
 * 보일 묶음 — 성별 규칙(`genderLogos` — 서버가 기념일이 안 걸린 날에만 준다)에 로그인 회원의 성별(남성·여성) 쪽 묶음이 있으면 그것, 아니면 오늘의 묶음(기념일 또는 평소 로고).
 * 로그인 정보의 `gender` 를 읽으므로 내 정보에서 성별을 바꾸면(저장 뒤 `auth.refresh()`) 새로 고침 없이 바뀐다.
 */
const genderBundle = computed(() => {
    const gender = user.value?.gender;
    if (gender === 'MALE') return genderLogos.value?.male ?? null;
    if (gender === 'FEMALE') return genderLogos.value?.female ?? null;
    return null;
});
const siteLogos = computed(() => genderBundle.value?.logos ?? todayLogos.value);
const nameInLogo = computed(() => (genderBundle.value ? genderBundle.value.nameIncluded : todayNameInLogo.value));

/** 못 불러온 그림 주소 — 대체 순서에서 건너뛴다. 로고 값이 바뀌면 다시 시도한다 */
const failed = ref<string[]>([]);
watch(siteLogos, () => (failed.value = []));

function markFailed(url: string): void {
    if (!failed.value.includes(url)) failed.value = [...failed.value, url];
}

/** 밝은 면·어두운 면에 둘 그림(지금 언어 기준) — 없으면 null */
const lightSrc = computed(() => UtilSiteLogo.resolve(siteLogos.value, UtilSiteLogo.variantOf(language.value, 'light'), failed.value)?.url ?? null);
const darkSrc = computed(() => UtilSiteLogo.resolve(siteLogos.value, UtilSiteLogo.variantOf(language.value, 'dark'), failed.value)?.url ?? null);

/** 이름 글자를 붙이나 — 「이름 포함」이 꺼져 있거나, 어느 바탕이든 쓸 그림이 없을 때 */
const showName = computed(() => !nameInLogo.value || !lightSrc.value || !darkSrc.value);
/** 그림의 대체 텍스트 — 이름 글자가 옆에 없을 때만 이름 */
const imgAlt = computed(() => (showName.value ? '' : siteLabel.value));

/** md 미만에서 글자 부분만 보이나 — 모바일 상단 바 로고이고 관리자 설정이 켜져 있을 때 */
const textOnly = computed(() => props.mobileHeader && mobileTextOnly.value);

/**
 * 「글자만」 보기 자리 주소 — 그림 주소 맨 끝에 `#wordmark`(서버 로고 주소의 `?b=…&v=…` 쿼리 뒤, 이미 붙은 조각은 바꾼다).
 * 기본 캐릭터 로고는 SVG 안 `<view id="wordmark" viewBox="…">` 가 「아이로빗」 글자 폭에 맞춰져 있다. 그 보기 자리가 없는 그림(올린 SVG·PNG)은 조각이 무시되어 전체가 그대로 보인다.
 * ⚠ SVG 루트에 width·height 가 있으면 Chrome 이 보기 자리를 무시한다(viewBox 만 둘 것).
 */
const MOBILE = '(max-width: 767.98px)';
function wordmark(url: string): string {
    return `${url.split('#')[0]}#wordmark`;
}

/**
 * 글자만 쓸 때 SVG 그림의 md 미만 폭 — `<img>` 의 고유 비율은 브라우저에 따라 보기 자리가 아니라 루트 viewBox(로고 전체 210:40)로 잡혀 글자 오른쪽에 빈 폭이 남을 수 있다.
 * 그래서 폭을 「아이로빗」 보기 자리(높이 40 에 폭 약 101)에 맞춰 높이 1.75rem(28px) → 약 4.42rem(71px)으로 정하고, `object-fill` 로 그 상자 전체를 SVG 에 넘긴다
 * (SVG 는 자기 `preserveAspectRatio` 로 그려 찌그러지지 않는다 — 보기 자리가 없는 올린 SVG 는 이 폭 안에 전체가 작게 보인다).
 * PNG 등 그림 파일은 조각이 무시되고 늘이면 찌그러지므로 폭을 건드리지 않는다(`w-auto` 그대로 전체).
 * ⚠ 보기 자리의 폭이 바뀌면(기본 로고 다시 뽑기) 이 값도 같이 맞춘다.
 */
function wordmarkClass(url: string): string {
    if (!textOnly.value) return '';
    const path = url.split(/[?#]/)[0] ?? '';
    const svg = path.toLowerCase().endsWith('.svg') || url.startsWith('data:image/svg+xml');
    return svg ? 'max-md:w-[4.42rem] max-md:object-fill' : '';
}

const imgClass = computed(() =>
    props.size === 'lg'
        ? 'block h-12 w-auto max-w-full shrink-0 object-contain md:h-16'
        : 'block h-7 w-auto max-w-[min(13.75rem,45vw)] shrink-0 object-contain md:h-8 md:max-w-[13.75rem]',
);
</script>
