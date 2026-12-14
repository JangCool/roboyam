/**
 * 글 API 가 주고받는 모양 — 목록 한 줄(`PostRow`)·글 하나(`PostDetail`)·쓰기/수정/삭제 요청. 서버 `server/api/.../post/dto`·`board/dto/request` 와 같다(2026-10-22 연결).
 * community `docs/api-board.md` 의 글 모양에서 irobit 개념(비회원 글·비밀번호·IP 마스킹, 문자열 Snowflake ID)으로 옮겼다.
 * ⚠ ID 는 모두 문자열이다(Snowflake 64비트). 숫자로 바꾸지 않는다. 시각은 UTC ISO 글자.
 */
import type { Role } from '~/composables/auth/api/useAuthApi.types';
import type { AuthorPioneer } from '~/composables/pioneer/api/usePioneerApi.types';
import type { BoardProtectDelete, PrefixView } from '~/composables/board/api/useBoardApi.types';
import type { BlockedBy } from '~/composables/block/api/useBlockApi.types';
import type { DebateSummary, PostDebateOpen } from '~/composables/board/api/useDebateApi.types';
import type { PollInput, PollView } from '~/composables/board/api/usePollApi.types';
import type { DealInput, DealModeration, DealSort, DealStoreChip, DealWarning, PostDeal } from '~/composables/hotdeal/api/useHotdealApi.types';
import type { AuthorDecoration } from '~/composables/pointshop/api/usePointShopApi.types';
import type { AuthorTitle } from '~/composables/title/api/useTitleApi.types';

/**
 * 본문 형식 — `TEXT` 평문(Textarea, 글자로 그린다) · `HTML` 에디터 HTML(서버가 정화한 것만 돌려준다 — 글 보기·댓글 보기만 `v-html` 로 그린다).
 * 쓰기 요청의 형식은 게시판 에디터 설정을 따른다(`UtilBoard.postFormat`·`commentFormat`). 응답에 없으면(옛 응답) `TEXT` 로 본다.
 */
export type ContentFormat = 'TEXT' | 'HTML';

/**
 * 사용기 구입 경로(trial-group-contract 「구입 경로」·「구현 결정」 5) — 체험단 · 내 돈으로 샀어요 · 업체에서 받았어요(협찬) · 빌려서 써 봤어요.
 * 게시판 `purchaseSourceMode` 가 끔이 아닐 때만 쓴다. 체험단(`TRIAL`)은 뽑힌 체험단 줄(`trialParticipantId`)과 함께만 — 연결하면 서버가 TRIAL 로 고정한다
 */
export type PurchaseSource = 'TRIAL' | 'SELF' | 'SPONSORED' | 'BORROWED';

/** 구매 인증 상태 — 없음 · 확인 대기 · 승인(「구매 인증」 칩). 거절되면 `NONE` 으로 돌아가 다시 올릴 수 있다 */
export type PurchaseProofState = 'NONE' | 'PENDING' | 'APPROVED';

/** 목록 구입 경로 거르기(`purchase` — 구입 경로 받는 게시판에서만) — 구매 인증만 · 체험단 빼고. 빈 글자 = 전체 */
export type PurchaseFilter = 'PROOF' | 'NO_TRIAL';

/** 글 보기의 구입 경로(서버 `purchase` — 「구현 결정」 5). `disclosure` = 본문 맨 위 표시 상자 문구(체험단·협찬이면 채움 — 글쓴이가 못 지운다) */
export interface PostPurchaseView {
    source: PurchaseSource | null;
    proof: PurchaseProofState;
    disclosure: string | null;
    /**
     * 글쓴이가 구입 경로를 바꿀 수 없다(점검 D2 — 체험단 연결 글 · 운영자가 협찬 숨김을 확인해 협찬으로 고정한 글). 고치기에서 다른 값을 보내면
     * `400 fields.purchaseSource`(`trial.purchase.sponsorLocked`). 옛 응답엔 없을 수 있다
     */
    locked?: boolean;
}

/**
 * 작성자 종류 — 회원 · 비회원 · 익명(익명 게시판에 쓴 글·댓글 — anonymous-board-contract).
 * 익명이면 `memberId`·`name`·`grade`·`avatarUrl`·`bio`·`profile`·`ai` 등은 모두 null 이고 `anonymous` 만 온다(작성자는 봉인). 그리기는 `PostAuthorLabel` 한 곳
 */
export type PostAuthorKind = 'MEMBER' | 'GUEST' | 'ANONYMOUS';

/**
 * 익명 작성자의 글 안 표시(서버 `PostAuthorView.anonymous`) — 글 작성자는 `number: null, op: true` · 댓글 작성자가 글쓴이면 `op: true` · 그 밖은 글 안 번호(익명1, 익명2 …).
 * 같은 모양을 댓글 목록의 `viewerAnonymous`(보는 내가 이 글에서 받은 표시 — 받기 전이면 `number: null, op: false`)도 쓴다
 */
export interface AnonymousMark {
    number: number | null;
    op: boolean;
}

/** 글·댓글의 작성자 */
/** AI 제공사 — 서버 열거형(`OPENAI`·`GOOGLE`·`ANTHROPIC` …, 나중에 늘 수 있다). 코파일럿은 뺀다(ai-members-contract) */
export type AiProvider = 'OPENAI' | 'GOOGLE' | 'ANTHROPIC';

/** AI 회원 작성자의 모델 — 배지·글 아래 고지에 그대로 보인다(표시하는 모델명 = 실제로 부른 모델) */
export interface AuthorAi {
    provider: AiProvider;
    model: string;
}

export interface PostAuthor {
    kind: PostAuthorKind;
    /** 회원 ID — 비회원은 null */
    memberId: string | null;
    /**
     * 회원은 닉네임, 비회원은 입력한 이름. 숨긴 글·지운 댓글은 빈 글자.
     * **탈퇴가 완료된 회원은 null** — 서버가 `profiles.nickname` 을 NULL 로 두고(`WithdrawalEraseStore`) `AuthorViews` 가 그대로 싣는다. 화면은 「탈퇴한 회원」(`board.authorWithdrawn`)으로 보인다
     */
    name: string | null;
    /** 회원 등급 키(등급 목록의 `gradeKey` — 고정 enum 이 아니다) — 비회원은 null */
    grade: string | null;
    /** 서버가 준 등급 이름 — 없으면 기본 이름 */
    gradeLabel: string | null;
    /**
     * 회원이면 늘 `USER`, 비회원은 null(서버 2026-10-22) — 관리자 앱 운영자 자체는 공개 사이트에 로그인하지 않고, 게시판 매니저·스텝 표시는 아직 응답에 없다.
     * 그래서 화면은 이 값으로 공식 뱃지를 고르지 않는다 — 「운영자」 공식 뱃지는 아래 `operator` 로 고른다.
     */
    role: Role | null;
    /**
     * 운영자 회원 계정(관리자 앱 운영자에게 연결된 회원 계정)의 글·댓글 — 이름 옆 「운영자」 공식 뱃지(사이트 용어 `ADMIN_BADGE`).
     * 서버 연결됨(2026-11-05, operator-member-account-contract 정책 10) — 연결이 있고 운영자·회원 모두 정상이라 힘이 살아 있을 때만 true(그 밖·비회원은 false). 칸이 없는 옛 응답이면 뱃지 없음.
     */
    operator?: boolean;
    /**
     * 비회원 글·댓글의 작성 IP 앞 두 묶음 — IPv4 `123.45.*.*` · IPv6 `2001:db8:*:*`. 서버가 가려서 준다(회원 글은 null).
     */
    ipMasked: string | null;
    /**
     * 내가 이 회원에게 남긴 이용자 메모(나에게만 오는 값) — **서버 후보**(`member-social-contract.md`). 지금 서버 응답에는 없다(칸이 없으면 메모 없음).
     * 화면은 이 기기에서 방금 바꾼 것을 겹쳐 그린다(`useBlockOverrides().memoOf`).
     */
    memo?: string | null;
    /**
     * 작성자 장식(포인트 상점에서 산 닉네임 색·프로필 테두리를 장착한 것) — 서버가 준다(칸이 없는 옛 응답이면 장식 없음).
     * 만료된 장착은 서버가 null 로 준다. 내 것은 이 기기에서 방금 바꾼 것을 겹쳐 그린다(`useMyDecoration().decorationOf`).
     */
    decoration?: AuthorDecoration | null;
    /**
     * 프로필 아바타 그림 주소 — 서버가 준다(회원은 늘 채운다 — 고르지 않았으면 `basic-default` · 비회원·숨긴 글·지운 댓글은 null → 이니셜).
     * 화면은 `useMyDecoration().avatarOf` 로 채운다(내 것은 방금 고른 것).
     */
    avatarUrl?: string | null;
    /**
     * 움직이는 아바타의 정지 그림 주소 — 서버 연결됨(움직이는 아바타만). 정지 아바타·비회원은 null(칸이 없는 옛 응답도 정지로 본다).
     * 움직임 줄이기(`prefers-reduced-motion`)면 이것을 그린다(`ProfileBorderAvatar` 의 `stillSrc`). 내 것은 `useMyDecoration().avatarStillOf`.
     */
    avatarStillUrl?: string | null;
    /** 승인된 사업자인가(사업자 신원 승인 — 재심사 중·정지는 false) — 이름 옆 「사업자」 뱃지. 로그인 정보의 `businessStatus` 와 따로다. 칸이 없는 옛 응답이면 뱃지 없음 */
    business?: boolean;
    /**
     * 작성자의 자기소개(줄바꿈 포함 최대 300자) — 서버 연결됨(글 **상세**에만, `profile-privacy-contract.md` — 목록·댓글은 null). 회원이고 프로필이 공개이고 소개가 있을 때만 값, 그 밖은 null.
     */
    bio?: string | null;
    /**
     * AI 회원이면 실제로 부른 제공사·모델 — 이름 옆 「AI · {모델명}」 배지(숨기는 옵션 없음 — ai-members-contract 정책 3). 사람 회원·비회원은 null.
     * 서버 `PostAuthorView.ai`(`AuthorViews`) — 글·댓글마다 그것을 만든 생성 줄의 모델(생성 줄이 없는 글은 계정의 지금 모델). 사람 회원·비회원·숨긴 글·지운 댓글은 null.
     */
    ai?: AuthorAi | null;
    /** 작성자 프로필 공개 범위 — 글 **상세**에만(회원이고 작성자가 있을 때 `PUBLIC`·`PRIVATE`, 그 밖·목록·댓글은 null). 글 보기 작성자 카드가 「자기소개가 없습니다」·「비공개 프로필」을 고른다 */
    profile?: 'PUBLIC' | 'PRIVATE' | null;
    /** 익명 작성자(`kind === 'ANONYMOUS'`)의 글 안 표시 — 익명이 아니면 null(칸이 없는 옛 응답도 익명 아님) */
    anonymous?: AnonymousMark | null;
    /**
     * 대표 칭호 1개(member-title-contract 「구현 결정」 7) — 기본 = 가진 작가 칭호 중 가장 높은 것(명예 작가 > 올해의 작가 > 이달의 작가, 이달의 작가는 「11월의 작가」).
     * 「안 보이기」·제재 기간·휴면·비회원·익명이면 null(칸이 없는 옛 응답도 표시 없음). 작성자 줄(`PostAuthorLabel`)이 이름 뒤에 1배 칩으로 그린다
     */
    title?: AuthorTitle | null;
    /**
     * 개척자 표시(pioneer-history-contract 규칙 11·12) — 1번 `flag-star` · 2·3번 `flag` 깃발, 1번은 아바타 위 새싹, 전설이 된 개척자(탈퇴)는 유령.
     * **그 게시판 목록 · 그 게시판 글 · 그 글의 댓글에서만** 서버가 채운다(표시 규칙 12 도 서버가 적용 — `PIONEER_ONLY` 면 `title` 이 null, `TITLE_ONLY`·안 보이기면 이 칸이 null). 그 밖·옛 응답은 null·없음
     */
    pioneer?: AuthorPioneer | null;
}

/** 말머리를 가리키는 짧은 모양 */
export type PostPrefixRef = Pick<PrefixView, 'id' | 'name' | 'staffOnly' | 'color' | 'counsel' | 'commonKey'>;

/**
 * 목록에서 가려진 까닭 — 신고 숨김(신고 누적·불법촬영물·권리침해)은 늘 `REPORTED` 로 온다.
 * 운영자 숨김은 게시판 옵션 `staffHiddenNotice` 가 켜졌으면 `STAFF`(「운영자가 숨긴 글이에요」), 꺼졌으면 `REPORTED` 로 온다(post-admin-contract 「공개 쪽 영향」).
 */
export type PostHiddenReason = 'REPORTED' | 'STAFF';

/**
 * 처리 상태(운영 게시판 — 버그 신고·기능 요청, 게시판 설정 `statusEnabled`) — 고정 7개, 이 차례로 보인다. 새 글은 `RECEIVED`.
 * 운영진(그 게시판 매니저·스텝·운영자 회원 계정 — `viewer.staff`)만 바꾼다. 응답 칸 이름은 `processStatus`(목록 줄·글 상세)·`processStatusAt`(글 상세).
 */
export type PostProcessStatus = 'RECEIVED' | 'CHECKING' | 'IN_PROGRESS' | 'DONE' | 'ON_HOLD' | 'REJECTED' | 'DUPLICATE';
/** 처리 상태 7개 — 보이는 차례(거르기 칩·바꾸기 목록) */
export const POST_PROCESS_STATUSES: readonly PostProcessStatus[] = ['RECEIVED', 'CHECKING', 'IN_PROGRESS', 'DONE', 'ON_HOLD', 'REJECTED', 'DUPLICATE'];

/**
 * 소모임 글의 공개 상태(비멤버에게 보이는가) — 비공개(그 소모임 멤버만 읽는다) · 공개(누구나).
 * community `docs/api-groups.md` 8절·11절 — 공개 소모임의 글은 쓰자마자 `PUBLIC`, 비공개 소모임의 글은 승인·직접 공개해야 `PUBLIC` 이다.
 */
export type PostGroupVisibility = 'PRIVATE' | 'PUBLIC';

/** 글이 모두에게 보이는 까닭(11-6·11-7) — 공개 소모임이라서 · 공개 요청 승인 · 모임장·매니저가 직접 공개. 비멤버에게 안 보이면 null */
export type PostGroupPublicBy = 'GROUP' | 'APPROVED' | 'DIRECT';

/**
 * 글 상세의 공개 요청 상태(11-7 `publishRequest`) — 작성자와 처리자(모임장·`UNPUBLISH` 매니저)에게만 온다.
 * 거절이면 `rejectReason`(있을 때)·`decidedAt`·`canRetryAt`(다시 요청할 수 있는 시각, 거절 한도에 닿았으면 null) 이 있다.
 */
export interface PostGroupPublishRequest {
    status: 'PENDING' | 'REJECTED';
    requestedAt: string;
    note?: string | null;
    rejectReason?: string | null;
    decidedAt?: string | null;
    canRetryAt?: string | null;
    rejectCount: number;
}

/**
 * 글 줄의 소모임 표시(community `GroupRef`) — 소모임 글이면 `{ id, name, visibility }`, 일반 글이면 null(옛 응답은 칸이 없다).
 * 홈·검색·프로필에 나오는 소모임 글은 모두 `PUBLIC`, 소모임 글 탭에서는 `PRIVATE` 도 나온다.
 * `dissolved`: 해산한 소모임의 공개 글(소모임 연결은 남는다) — 화면은 링크 없이 「해산한 소모임」으로 보인다.
 *   2026-10-26 부터 해산하면 소모임 글을 모두 지우므로 거의 오지 않는다(옛 응답·지우는 사이의 경합 대비로 표시는 그대로 둔다).
 */
export interface PostGroupRef {
    id: string;
    name: string;
    visibility: PostGroupVisibility;
    dissolved?: boolean;
}

/**
 * 글 상세의 소모임 칸(community `GroupPostInfo` 8절 + 11-7 의 5단계 칸).
 * **공개 범위 기능이 꺼져 있고 비공개 소모임이면 `groupVisibility` 가 null** 이다 — 그때는 옛 의미 그대로다:
 *   `canPublish` 내가 작성자·지금도 멤버·쓸 수 있고 아직 비공개 / `canUnpublish` 공개 글이고 내가 작성자·모임장·`UNPUBLISH` 매니저.
 * **기능이 켜져 있으면**(`groupVisibility` 가 있다) `canPublish` = 모임장·권한 매니저의 직접 공개(비공개 소모임·비공개 글), `canUnpublish` = 비공개 소모임의 개별 공개 글 되돌리기
 *   (공개 소모임의 글은 false — 그쪽은 `canMakeMembersOnly`). 패널 모습은 `UtilPostGroupPanel.stateOf` 가 이 칸들로만 정한다.
 * 소모임 글에는 이전·다음 글이 없다(서버가 `prev`·`next` 를 null 로 준다).
 */
export interface PostGroupInfo extends PostGroupRef {
    canPublish: boolean;
    canUnpublish: boolean;
    /** 소모임의 공개 범위 — 기능이 꺼져 있고 비공개 소모임이면 null(옛 패널) */
    groupVisibility?: 'PUBLIC' | 'PRIVATE' | null;
    publicBy?: PostGroupPublicBy | null;
    /** 공개 소모임에서 모임장·매니저가 멤버 전용으로 돌린 글 */
    membersOnly?: boolean;
    publishRequest?: PostGroupPublishRequest | null;
    /** 작성자·비공개 소모임·아직 비공개·쓸 수 있음·요청 조건 통과 */
    canRequestPublish?: boolean;
    /** 처리자이고 요청이 `PENDING` */
    canDecidePublishRequest?: boolean;
    /** 처리자·공개 소모임·지금 비멤버에게 보이는 글 */
    canMakeMembersOnly?: boolean;
    /** 처리자·멤버 전용으로 돌려 둔 글 */
    canReleaseMembersOnly?: boolean;
    /** 비멤버·비회원에게만 숫자(공개 전에 달려 가려진 댓글 수), 멤버는 null */
    membersOnlyCommentCount?: number | null;
    /** 공개 요청 한마디·거절 사유의 글자 수 한도(관리자 설정 10~100) — 칸이 없으면 100 */
    publishTextMax?: number;
}

/** 목록 한 줄 */
/** 뉴스형 게시판 목록 한 줄의 덧붙임 칸(news-board-contract) */
export interface PostNewsCard {
    /** 한 줄 요약 — 본문 첫 문장(최대 140자). 본문 글자가 없으면 null */
    summary: string | null;
    /** 원문 출처 이름(글의 출처 칸 첫 줄) — 없으면 null(화면이 원문 주소의 도메인) */
    sourceName: string | null;
    /** 원문 주소 — 없으면 null(「원문 보기」 대신 「글 보기」) */
    sourceUrl: string | null;
    /** 글 태그(앞 4개) */
    tags: string[];
}

export interface PostRow {
    id: string;
    prefix: PostPrefixRef | null;
    /** 가려진 글은 빈 글자 */
    title: string;
    commentCount: number;
    /** 본문에 이미지가 있다 */
    hasImage: boolean;
    /** 카드·갤러리용 썸네일 — 지금 서버는 늘 null(첨부·에디터가 생기면 채운다). 화면은 자리 그림을 그린다 */
    thumbnailUrl: string | null;
    author: PostAuthor;
    createdAt: string;
    viewCount: number;
    likeCount: number;
    /** 고정 공지 */
    pinned: boolean;
    /** 19금 */
    adult: boolean;
    /** 가려진 글이면 그 까닭 — 제목·작성자 자리에 「신고로 숨겨진 글이에요」 */
    hiddenReason: PostHiddenReason | null;
    /** 투표가 붙은 글 — 제목 옆 투표 칩(post-poll-contract). 옛 응답에는 없을 수 있다(없으면 없음) */
    hasPoll?: boolean;
    /**
     * 내가 차단한 회원의 글(`USER`)·차단한 단어가 제목에 든 글(`WORD`) — **서버 후보**(`member-social-contract.md`). 지금 서버 응답에는 없다.
     * 접는 것은 화면의 일이다(`FoldedRow`, `useBlockOverrides().blockedOf`).
     */
    blocked?: BlockedBy | null;
    /** 소모임 글이면 그 소모임(2단계) — 일반 글·옛 응답은 null·없음 */
    group?: PostGroupRef | null;
    /**
     * 핫딜 게시판(`kind DEAL`)의 글이면 딜(가격 줄·배지) — 일반 글·숨긴 글·옛 응답은 null·없음(`hotdeal-contract.md`).
     * 서버 2단계부터 게시판이 섞인 목록 줄(`PostFeedRow` — 가젯·최신글·인기글·검색)에도 핫딜 게시판 글이면 싣는다(숨긴 글은 null). 화면 중 딜을 그리는 곳은
     * 핫딜 게시판 목록·글 보기·가젯 `HOT_DEALS`(`HotdealRowItem`)뿐이고, 최신글·인기글·검색 등은 계약 화면 경로에 딜 표시가 없어 일반 줄로 그린다(칸은 무시)
     */
    deal?: PostDeal | null;
    /**
     * 비밀글(게시판 설정 `secretMode` — 글쓴이·그 게시판 매니저·스텝·운영자만 본문을 읽는다) — 목록은 제목을 그대로 싣고 화면은 제목 앞에 자물쇠만 그린다.
     * 섞인 목록(최신글·검색·인기·가젯·남의 프로필)에서는 서버가 뺀다. 옛 응답(칸 없음)은 비밀 아님 —
     */
    secret?: boolean;
    /** 처리 상태 — 상태가 켜진 게시판(`statusEnabled`)의 글만, 그 밖·공지는 null */
    processStatus?: PostProcessStatus | null;
    /** 찬반 토론 요약(찬·반·중 수) — 토론 글만, 그 밖·숨긴 글·옛 응답은 null·없음(아무것도 그리지 않는다). 게시판 목록·섞인 목록 모두(2026-11-12) */
    debate?: PostFeedDebate | null;
    /** 구입 경로(trial-group-contract — 목록 칩 체험단·직접 구매·협찬). 구입 경로를 받지 않는 게시판·옛 응답은 null·없음 */
    purchaseSource?: PurchaseSource | null;
    /** 뉴스형 게시판(layout NEWS) 목록의 줄이면 한 줄 요약·원문 주소·태그 — 그 밖 게시판·숨긴 글·읽을 수 없는 비밀글·섞인 목록은 없다(news-board-contract) */
    news?: PostNewsCard | null;
    /** 구매 인증 승인 — 「구매 인증」 칩(직접 구매 칩 대신). 옛 응답은 없음 */
    purchaseProofApproved?: boolean;
    /** AI 연애상담소 상태(「AI 상담소」 말머리 글만 — 칩 채택 · AI 답변 n · 답변 기다리는 중, ai-love-counsel-contract). 게시판 글 목록만 준다(섞인 목록·프로필·숨긴 글·그 밖·옛 응답은 null·없음) */
    counsel?: PostCounselRow | null;
    /** 질문·답변 상태(`qaEnabled` 게시판 글만 — ai-robot-lab-contract 「질문·답변」, 서버 `PostQaRowView`). 게시판 글 목록만 준다(섞인 목록·프로필·숨긴 글·그 밖·옛 응답은 null·없음) */
    qa?: PostQaRow | null;
    /**
     * 같은 게시판 매니저·스텝(운영자 회원 계정 포함)의 글 — **보는 사람이 그 게시판 운영진일 때만** true(그 밖·옛 응답은 false·없음, 누가 운영진인지 새지 않게).
     * 글 상세의 `staffProtected` 와 같은 판정이고, 목록 「선택」 모드가 「운영진 글」 딱지를 붙이고 고르지 못하게 한다(스텝 처리·제재가 `409 BOARD_STAFF_TARGET_PROTECTED` 로 막히는 글).
     * 서버 연결됨(2026-12-04, `PostRowView.staffProtected`) — 게시판 글 목록에 `staffView=true` 를 보냈을 때만 채운다(그 밖·섞인 목록·프로필은 늘 false).
     */
    staffProtected?: boolean;
    /** 개척자 강조 중인 글(pioneer-history-contract 규칙 10) — 그 게시판 목록에서만. 목록은 색만(옅은 호박색 배경 + 왼쪽 호박색 띠). 옛 응답은 없음 */
    pioneerHighlight?: boolean;
}

/**
 * AI 연애상담소 글의 상태(ai-love-counsel-contract) — 답변 기다리는 중(AI 답이 아직 하나도 없다) · AI 답변 있음 · 채택(사연 쓴 사람이 조언 하나를 골랐다) · 위험 사연(AI 가 답하지 않고 안내만).
 * 글 줄 칩: `WAITING` 「답변 기다리는 중」 · `ANSWERED` 「AI 답변 n」 · `PICKED` 「채택」 · `RISK` 칩 없음(목록에서 위험 사연을 드러내지 않는다). 판정 전도 `WAITING`. 상담 칸의 나머지 모양은 `useCounselApi.types.ts`
 */
export type CounselStatus = 'WAITING' | 'ANSWERED' | 'PICKED' | 'RISK';

/** 글 줄의 상담 표시(`PostRow.counsel`) */
export interface PostCounselRow {
    status: CounselStatus;
    /** 지금까지 달린 AI 상담사 답 수(0~3) */
    aiAnswerCount: number;
}

/** 질문·답변 글의 상태(ai-robot-lab-contract) — 미해결 · 해결됨(글쓴이가 답 하나를 채택했다 — AI 첫 답이어도). 질문 칸의 나머지 모양은 `~/composables/lab/api/useQaApi.types.ts` */
export type QaStatus = 'UNSOLVED' | 'SOLVED';

/** 글 줄의 질문·답변 표시(`PostRow.qa` — 서버 `PostQaRowView`) */
export interface PostQaRow {
    status: QaStatus;
}

/** 목록 정렬 — 최신순 · 오래된순 */
export type PostSort = 'LATEST' | 'OLDEST';

/** `GET /api/boards/{slug}/posts?prefix&status&sort&q&page` */
export interface PostListQuery {
    /** 말머리 ID — 없으면 전체 */
    prefix: string;
    sort: PostSort;
    /** 게시판 안 검색어(제목·내용·작성자) — 비면 검색하지 않는다 */
    q: string;
    /** 1부터 */
    page: number;
    /** 처리 상태 거르기(`status` — 상태가 켜진 게시판만, 말머리 거르기와 함께 쓴다) — 없거나 빈 글자면 전체(보내지 않는다) */
    status?: PostProcessStatus | '';
    /** 태그 거르기(`tag` — 정확히 같은 태그, 대소문자 무시 — post-tags-contract) — 없거나 빈 글자면 전체(보내지 않는다) */
    tag?: string;
    /** 구입 경로 거르기(`purchase=PROOF|NO_TRIAL` — trial-group-contract, 구입 경로 받는 게시판에서만) — 없거나 빈 글자면 전체(보내지 않는다) */
    purchase?: PurchaseFilter | '';
    /** 질문·답변 해결 거르기(`qa=UNSOLVED|SOLVED` — `qaEnabled` 게시판에서만) — 없거나 빈 글자면 전체(보내지 않는다) */
    qa?: QaStatus | '';
    /**
     * 이 글이 들어 있는 쪽을 서버가 정한다(`around={postId}` — post-detail-board-list-contract, 글 상세 아래 목록). 있으면 `page` 를 보내지 않는다(서버는 `page` 가 없을 때만 쓴다).
     * 응답 `page` 가 계산된 쪽. 주소(`UtilBoardQuery`)에는 쓰지 않는다
     */
    around?: string;
    /**
     * 보는 내가 이 게시판 운영진이다(게시판 응답의 `viewer.staffTools` 가 있다) — 그때만 보내 줄마다 운영진 글 표시(`PostRow.staffProtected`)를 받는다.
     * 일반 회원은 보내지 않아 서버가 운영진 판정을 하지 않는다(보내도 운영진이 아니면 늘 false). 주소(`UtilBoardQuery`)에는 쓰지 않는다
     */
    staffView?: boolean;
}

/**
 * 핫딜 게시판 목록 `GET /api/boards/{slug}/posts?prefix&sort=latest|popular|ending&hideEnded=true&store&q&page` (`hotdeal-contract.md` 「API 후보」).
 * 차례는 진행 중 → 의심(FLAGGED) → 끝남(종료·기간 종료), 그 안에서 정렬 키. `ending` 은 마감 있는 글이 마감 빠른 차례, 마감 없는 글은 그 뒤(`autoExpireAt` 차례).
 * 종료·기간 지난 글은 `hideEnded` 가 켜져 있으면 빠진다(서버 판정, 빠지면 켬). `store` 는 쇼핑몰 이름 정확히 일치. 응답은 `PostListResponse` 그대로(줄에 `deal`).
 */
export interface DealPostListQuery {
    prefix: string;
    sort: DealSort;
    /** 종료·기간 지난 글 숨기기 — 기본 켬 */
    hideEnded: boolean;
    /** 쇼핑몰 이름(칩) — 비면 전체 */
    store: string;
    q: string;
    page: number;
    /** 이 글이 들어 있는 쪽을 서버가 정한다(`PostListQuery.around` 와 같다) — 있으면 `page` 를 보내지 않는다 */
    around?: string;
    /** `PostListQuery.staffView` 와 같다 */
    staffView?: boolean;
}

/**
 * 전체 공지 한 줄 — 공지 게시판 고정글 중 모든 게시판 맨 위에도 건 것(서버 `GlobalNoticeView`, notice-admin-contract 「전체 공지」). 누르면 `/posts/{id}`.
 */
export interface GlobalNoticeRow {
    id: string;
    title: string;
    /** 공지 글 등록 시각 */
    createdAt: string;
}

/**
 * 게시판 목록의 한 줄 토크 고정 줄(irobit-talk-contract 「구현 계약」 「글 응답」) — 그 게시판의 가장 최근 `IROBIT_TALK` 말머리 글(지금 걸린 질문).
 * 공지 아래 주황 줄(로봇 그림 + 「한 줄 토크」 칩 · 제목 · 「답 N」 · 오늘/날짜)로 그린다 — `BoardIrobitTalkRow`
 */
export interface IrobitTalkPin {
    postId: string;
    title: string;
    commentCount: number;
    createdAt: string;
}

export interface PostListResponse {
    /** 한 줄 토크 고정 줄 — 그 게시판에 한 줄 토크 질문이 없거나 옛 응답이면 null·없음 */
    irobitTalk?: IrobitTalkPin | null;
    /** 전체 공지 — `pinned` 와 같은 조건(첫 쪽·거르기 없음)일 때만, 최대 3개, 공지 게시판 자신에는 없다. 옛 응답에는 없다 */
    globalPinned?: GlobalNoticeRow[];
    /** 고정 공지 — 첫 쪽·말머리/검색 없음일 때만, 최대 `pinnedMax` */
    pinned: PostRow[];
    items: PostRow[];
    page: number;
    totalPages: number;
    totalCount: number;
    /**
     * 핫딜 게시판만 — 쇼핑몰 칩(상위 8몰, 글 수 많은 차례). 말머리·종료 숨기기를 적용하고 쇼핑몰 거르기는 적용하지 않은 공개 글 수. 일반 게시판은 null·옛 응답은 없음
     */
    stores?: DealStoreChip[] | null;
}

/**
 * 게시판이 섞인 목록(최신글·인기글·검색·회원 프로필 작성글)의 게시판 표시 — 글 줄 앞에 게시판 이름 태그로 그린다.
 * community `PostRow.board` 와 같은 자리다(`docs/features/member-activity-contract.md`). `nameEn` 은 영문 화면에서 이름 대신 쓴다.
 */
export interface PostBoardRef {
    slug: string;
    name: string;
    nameEn: string | null;
    /** 운영자가 고른 게시판 표시색의 프리셋 이름 또는 null(자동) */
    color: string | null;
    /** 게시판 목록 이모지(관리자 게시판 기본 정보, mobile-home-list-contract) — 사진 없는 글 줄의 썸네일 자리. 없으면 null(게시판 이름 첫 글자). 옛 응답에는 칸이 없다 */
    emoji?: string | null;
}

/**
 * 섞인 목록 줄의 찬반 토론 요약(서버 `PostFeedDebateView`, feed-debate-counts-contract) — 입장을 고른 사람 수(글 상세 `debate.votes` 와 같은 기준).
 * 토론이 열렸거나 이미 표가 있는 글만 온다. `neutral` 이 null 이면 그 토론이 중립을 받지 않는다(찬·반만 그린다).
 */
export interface PostFeedDebate {
    pro: number;
    con: number;
    neutral: number | null;
}

/** 게시판이 섞인 목록의 한 줄 — 목록 한 줄 + 그 글의 게시판 */
export interface PostFeedRow extends PostRow {
    board: PostBoardRef;
    /** 본문 글자 앞부분(태그·줄바꿈 정리, 최대 120자) — 홈 글 목록 가젯 `lead: THUMB` 의 첫 글에만 서버가 준다(그 밖은 없거나 null, home-news-contract) */
    excerpt?: string | null;
}

/** 커서로 이어 받는 목록 한 쪽(최신글 전체·회원 작성글) — `nextCursor` 를 다음 요청의 `cursor` 로 보낸다 */
export interface PostFeedPage {
    items: PostFeedRow[];
    hasNext: boolean;
    nextCursor: string | null;
}

/** 이전·다음 글 */
export interface PostNeighbor {
    id: string;
    title: string;
}

/** 댓글 많은 글 보호 — 서버가 지금 상태로 정해 준다 */
export interface PostProtection {
    /** 보이는 댓글 수가 기준 이상이라 보호 중 */
    active: boolean;
    /** 보호 중이라 수정을 막는다 */
    editBlocked: boolean;
    /** 보호 중일 때 삭제 방식 */
    deleteMode: BoardProtectDelete;
    /** 예약 삭제까지의 시간(분) */
    delayMinutes: number;
    /** 보호 기준(댓글 수) */
    threshold: number;
}

/** `GET /api/posts/{id}` — 볼 때 조회수가 오른다(중복 방지는 서버). 가려진 글은 `403 POST_HIDDEN`, 없거나 지운 글은 `404 POST_NOT_FOUND`(가정) */
export interface PostDetail {
    id: string;
    board: { id: string; slug: string; name: string; nameEn: string | null };
    prefix: PostPrefixRef | null;
    title: string;
    /** 본문 — `contentFormat` 이 `TEXT` 면 평문(빈 줄로 문단을 나눈다), `HTML` 이면 서버가 정화한 HTML */
    content: string;
    /** 본문 형식 — 없으면(옛 응답) `TEXT` */
    contentFormat?: ContentFormat;
    author: PostAuthor;
    createdAt: string;
    /** 수정했으면 그 시각 */
    updatedAt: string | null;
    viewCount: number;
    likeCount: number;
    /** 내가 이미 추천했다(추천은 취소할 수 없다) */
    liked: boolean;
    commentCount: number;
    adult: boolean;
    /** 로그인한 내 글 — 수정·삭제를 바로 한다 */
    mine: boolean;
    protection: PostProtection;
    /** 예약 삭제된 글이면 지워질 시각 */
    deleteScheduledAt: string | null;
    /** 이전 글(더 오래된 글) · 다음 글(더 새 글) — 같은 게시판, 없으면 null */
    prev: PostNeighbor | null;
    next: PostNeighbor | null;
    /** 본문 외부 링크에 `rel="nofollow ugc noopener"` 를 단다(관리자 보안 `externalLinkNofollow`) */
    externalLinkNofollow: boolean;
    /**
     * 내가 차단한 회원의 글(`USER`)·차단한 단어가 제목에 든 글(`WORD`) — 게시판 글 목록 줄과 같은 판정(2026-10-24). 비로그인·내 글·수정 응답은 null.
     * 서버는 본문을 그대로 싣는다 — 접는 것은 화면의 일이다(`FoldedRow`, `useBlockOverrides().blockedOf`).
     */
    blocked?: BlockedBy | null;
    /** 지금 하이라이트로 노출 중인 글(노출 켬 + 기간 안) — 제목 위에 「하이라이트」 표시. 찬반 토론과 무관(토론은 글의 기능) */
    highlighted?: boolean;
    /** 찬반 토론 요약 — 늘 있다(토론이 없으면 `enabled false`). 옛 응답에는 없을 수 있다 */
    debate?: DebateSummary;
    /** 글에 붙은 투표(post-poll-contract) — 없으면 null. 옛 응답에는 없을 수 있다 */
    poll?: PollView | null;
    /**
     * 소모임 글이면 그 소모임과 공개 전환 권한(2단계) — 일반 글·옛 응답은 null·없음.
     * 소모임 글의 게시판은 공개 게시판 API(`GET /api/boards/{slug}`)에 없으므로 화면은 `GET /api/groups/{id}/board` 로 게시판 정보를 받는다(`useGroupApi.board`).
     */
    group?: PostGroupInfo | null;
    /** 핫딜 글이면 딜 — 본문 위 딜 카드(`hotdeal-contract.md`). 일반 글·옛 응답은 null·없음 */
    deal?: PostDeal | null;
    /**
     * 게시판 관리(핫딜 종료·재개) — 보는 사람이 그 게시판 매니저·스텝(정지 아님)이고 핫딜 글이면 객체, 아니면 null·없음(옛 응답).
     * 작성자 본인이 매니저여도 작성자 조치와 별개로 실린다(딜 카드가 「게시판 관리」 영역을 따로 그린다)
     */
    dealModeration?: DealModeration | null;
    /** 고치기 응답(`PUT`)에만 — 저장은 됐지만 알릴 것(예 `DEAL_LINK_BLOCKED`). 글 보기(`GET`)는 null */
    warnings?: DealWarning[] | null;
    /**
     * 매니저·스텝의 글 숨기기·삭제가 막힌 글 — 공지 말머리·고정 글, 보는 사람이 그 게시판 매니저·스텝이면 같은 게시판 매니저·스텝의 글도(board-staff-action-contract 정책 4).
     * 옛 응답에는 없다(없으면 막히지 않은 것으로 본다)
     */
    staffProtected?: boolean;
    /** 보는 사람이 그 게시판 매니저·스텝이고 작성자가 같은 게시판 매니저·스텝 — 「작성자 제재」가 막힌다. 그 밖의 보는 사람은 늘 false */
    sanctionProtected?: boolean;
    /** 비밀글 — 제목 옆 자물쇠 딱지. 읽을 수 없는 사람은 이 응답 대신 `403 SECRET_POST` 를 받는다 */
    secret?: boolean;
    /** 처리 상태 — 상태가 켜진 게시판의 글만(그 밖은 null) */
    processStatus?: PostProcessStatus | null;
    /** 처리 상태를 마지막으로 바꾼 시각(UTC ISO) — 바꾼 적이 없으면 null */
    processStatusAt?: string | null;
    /** 마지막으로 상태를 바꿀 때 운영진이 남긴 메모 — 없으면 null·없음(상태 딱지 아래 「운영진 메모: …」 한 줄) */
    processStatusNote?: string | null;
    /** 보는 사람이 이 글에서 할 수 있는 일(서버 판정) — 옛 응답에는 없다 */
    viewer?: PostViewer | null;
    /**
     * 대표 썸네일(list-thumbnail-contract 「2단계」 — 서버 `PostThumbnailView`) — 글쓴이 본인(회원 글·소모임 글 아님)에게만, 그 밖의 보는 사람·옛 응답은 null·없음(고치기 화면이 쓴다).
     */
    thumbnail?: PostThumbnailView | null;
    /** 글 태그(post-tags-contract — 처음 쓴 모양, 최대 5개). 옛 응답에는 없다(없으면 빈 목록으로 본다) */
    tags?: string[];
    /** 글 출처(shared V232 — 적은 차례, 최대 5개). 게시판 「출처 칸 쓰기」를 꺼도 이미 단 출처는 온다. 옛 응답에는 없다(없으면 빈 목록으로 본다) */
    sources?: PostSource[];
    /** 구입 경로·구매 인증·표시 상자(trial-group-contract 「구현 결정」 5). 구입 경로를 받지 않는 게시판·옛 응답은 null·없음 */
    purchase?: PostPurchaseView | null;
    /**
     * 뉴스 글 핵심 포인트(shared V328 — ai-news-reporter-contract 「핵심 포인트」) — 한 문장짜리 3개(해라체, 30~45자 안팎, 최대 80자). AI 기자 뉴스 글만 오고,
     * 사람이 쓴 글·그 밖의 글·V328 전에 올라간 뉴스 글·옛 응답은 null·없음 → 제목 아래·본문 위 「KEY POINTS / 핵심 포인트」 상자를 숨긴다. 목록 응답에는 없다
     */
    keyPoints?: string[] | null;
}

/**
 * 글 출처 한 줄(서버 `PostSource` — shared V232). 규칙: 최대 5개 · 이름 0~40자(비면 화면이 주소의 도메인) · 주소 필수 http(s) 500자 · 같은 주소는 하나.
 * 틀리면 `400 VALIDATION fields.sources`.
 */
export interface PostSource {
    /** 출처 이름(예: 전자신문) — 없으면 null */
    name: string | null;
    /** 원문 주소(http·https) */
    url: string;
}

/**
 * 대표 썸네일을 무엇으로 정했나 — `AUTO` 자동(본문 첫 이미지, 없으면 첫 YouTube 영상 — 지금 동작) · `IMAGE` 본문 이미지 하나 · `UPLOAD` 따로 올린 그림 · `NONE` 대표 이미지 없음(목록에 그림을 안 보임).
 */
export type PostThumbnailMode = 'AUTO' | 'IMAGE' | 'UPLOAD' | 'NONE';
/** 누가 정했나 — 운영자가 정하면 글쓴이 것보다 우선하고, 그동안 글쓴이는 바꿀 수 없다 */
export type PostThumbnailSetBy = 'AUTHOR' | 'OPERATOR';

/** 글 보기 응답의 대표 썸네일 — 고른 이미지를 본문에서 빼면 `mode AUTO` 로 보인다 */
export interface PostThumbnailView {
    mode: PostThumbnailMode;
    /** 누가 정했나 — 자동이면 null. `OPERATOR` 면 글쓴이는 바꿀 수 없다(저장하면 `409 THUMBNAIL_LOCKED`) */
    setBy: PostThumbnailSetBy | null;
    /** `IMAGE` — 고른 본문 이미지 ID(`<img data-image-id>`) */
    imageId: string | null;
    /** `UPLOAD` — 올린 그림 ID */
    fileId: string | null;
    /** 지금 목록에 보이는 썸네일 주소 — 없으면 null */
    url: string | null;
}

/**
 * 글쓰기·고치기 저장 요청의 대표 썸네일(서버 `PostThumbnailInput`) — 게시판 `authorThumbnailEnabled` 가 켜진 게시판의 회원 글에서만 보고, 아니면 서버가 무시한다.
 * 글쓰기: 칸을 빼면 자동. 고치기: 칸을 빼면 그대로(바꿨을 때만 싣는다). 운영자가 정한 글이면 `409 THUMBNAIL_LOCKED`(고치기 전체가 저장되지 않는다).
 * 모르는 방식·본문에 없는 이미지·쓸 수 없는 올린 그림은 `400 VALIDATION fields.thumbnail`.
 */
export interface PostThumbnailInput {
    mode: PostThumbnailMode;
    /** `IMAGE` 일 때 — 본문 이미지 ID */
    imageId?: string;
    /** `UPLOAD` 일 때 — `POST /api/images/thumbnails` 로 올린 그림 ID(또는 이 글이 이미 쓰는 그 그림) */
    fileId?: string;
}

/** 글 상세의 보는 사람 판정 — 칸이 없으면 화면은 게시판 `viewer.staff` 로 판단한다 */
export interface PostViewer {
    /** 처리 상태를 바꿀 수 있다(그 게시판 매니저·스텝 · 소모임 운영진 · 운영자 회원 계정) */
    canChangeStatus?: boolean;
}

/** 비회원 작성 정보 — 이름·비밀번호(수정·삭제용, 서버는 해시로만 저장)·자동입력 방지 토큰 */
export interface GuestCredentials {
    name: string;
    password: string;
    /**
     * 자동입력 방지 결과 — 작업 증명 토큰 base64(JSON `{ algorithm, challenge, number, salt, signature, hp }`)(`UtilCaptcha.token`, guest-captcha-contract).
     * 게시판이 요구하지 않으면 빈 문자열. 한 번만 쓴다 — 거절은 `400 VALIDATION fields['guest.captchaToken']`
     */
    captchaToken: string;
}

/** `POST /api/posts` — 응답 `PostWriteResult`(201) */
export interface PostWriteRequest {
    boardSlug: string;
    prefixId: string | null;
    title: string;
    content: string;
    /** 게시판 글 에디터가 `NONE` 이면 `TEXT`, 에디터면 `HTML` */
    contentFormat: ContentFormat;
    adult: boolean;
    /** 비회원이면 필수, 회원이면 null */
    guest: GuestCredentials | null;
    /** 글과 함께 찬반 토론을 연다(회원이고 게시판 `debateEnabled` 일 때만 — 아니면 `400 fields.debate`). 열지 않으면 null */
    debate?: PostDebateOpen | null;
    /** 글과 함께 투표를 붙인다(회원이고 게시판 `pollEnabled` 일 때만 — 아니면 `400 fields.poll`). 붙이지 않으면 null */
    poll?: PollInput | null;
    /** 핫딜 게시판이면 필수 — 딜 정보(오류는 `400 VALIDATION fields."deal.*"` 로 다른 칸 오류와 함께). 그 밖 게시판은 보내지 않는다 */
    deal?: DealInput | null;
    /**
     * 비밀글로 쓴다 — 게시판 `secretMode` 가 `OPTIONAL` 이면 글쓴이가 고른 값, `ALWAYS` 면 true(서버도 늘 비밀로 저장), `OFF` 면 싣지 않는다(비회원도 같다 — 비회원 비밀글은 글 비밀번호로 연다)
     * (null·없음 = 서버가 게시판 방식대로)
     */
    secret?: boolean | null;
    /** 대표 썸네일 — 빼면 자동 */
    thumbnail?: PostThumbnailInput;
    /** 태그(post-tags-contract — 최대 5개, `#` 뗀 모양) — 게시판 `tagsEnabled` 일 때만 싣는다(꺼진 게시판은 서버가 무시) */
    tags?: string[];
    /** 출처(V232 — 최대 5개) — 게시판 `sourcesEnabled` 일 때만 싣는다(꺼진 게시판은 서버가 무시) */
    sources?: PostSource[];
    /**
     * 구입 경로(trial-group-contract) — 게시판 `purchaseSourceMode` 가 끔이 아닐 때만 싣는다(꼭 골라야 함인데 비면 `400 fields.purchaseSource`).
     * 체험단 연결(`trialParticipantId`)이면 서버가 `TRIAL` 로 고정하고 말머리 [체험단]을 단다
     */
    purchaseSource?: PurchaseSource | null;
    /** 뽑힌 내 체험단 줄 — 이 글을 그 체험단 사용기로 연결한다(내 것만 — 아니면 `400 fields.trialParticipantId`) */
    trialParticipantId?: string | null;
}

export interface PostWriteResult {
    id: string;
    /** 저장은 됐지만 알릴 것(핫딜 — `hotdeal-contract.md`). 없으면 빈 목록 */
    warnings?: DealWarning[];
}

/** `PUT /api/posts/{id}` — 비회원 글은 `password` 필수 */
export interface PostUpdateRequest {
    prefixId: string | null;
    title: string;
    content: string;
    contentFormat: ContentFormat;
    adult: boolean;
    password: string | null;
    /**
     * 투표 — 보내면 만들기·고치기, `null` 이면 빼기(첫 표 뒤면 `409 POLL_LOCKED`, 지금과 같은 내용은 그대로). **칸을 아예 빼면 그대로 둔다**
     * (화면은 투표 칸을 바꾸지 않았거나 표가 있어 고칠 수 없을 때 칸을 뺀다)
     */
    poll?: PollInput | null;
    /**
     * 핫딜 글의 딜 — 바꿨을 때만 싣는다. **칸을 빼면 그대로**(그래도 서버가 저장된 링크를 지금 규칙으로 다시 판정해 `warnings` 로 알린다), JSON null 은 거절(`fields.deal`).
     * 종료된 딜은 고칠 수 없어(`409 DEAL_ENDED`) 늘 뺀다
     */
    deal?: DealInput;
    /** 비밀글 여부 — 게시판 `secretMode` 가 `OPTIONAL` 일 때만 싣는다(칸을 빼거나 null 이면 그대로) */
    secret?: boolean | null;
    /** 대표 썸네일 — 바꿨을 때만 싣는다(빼면 그대로) */
    thumbnail?: PostThumbnailInput;
    /** 태그 — 바꿨을 때만 싣는다(빼면 그대로, 빈 목록이면 모두 지움 — post-tags-contract) */
    tags?: string[];
    /** 출처(V232) — 게시판 `sourcesEnabled` 일 때만 싣는다(빼면 그대로, 빈 목록이면 모두 지움) */
    sources?: PostSource[];
    /**
     * 구입 경로(trial-group-contract 「구현 결정」 9, 서버 `PostUpdateRequest.purchaseSource`) — 바꿨을 때만 싣는다. **빼면 그대로**, 빈 글자면 지우기(꼭 골라야 하는 게시판이면 `400 fields.purchaseSource`),
     * 값은 SELF·SPONSORED·BORROWED 만(TRIAL 은 `400` — 체험단 연결은 글쓰기에서만). 체험단 연결 글은 서버가 TRIAL 로 고정(칸 무시)
     */
    purchaseSource?: Exclude<PurchaseSource, 'TRIAL'> | '';
}

/**
 * `PUT /api/posts/{id}/process-status` — 처리 상태 바꾸기(그 게시판 매니저·스텝·운영자 회원 계정만).
 * 오류: 상태가 꺼진 게시판 `409 POST_STATUS_DISABLED` · 모르는 값 `400 VALIDATION fields.status` · 권한 없음 `403`
 */
export interface PostProcessStatusRequest {
    status: PostProcessStatus;
    /** 운영진 메모(선택, 0~200자) — 비면 칸을 뺀다. 길이 초과는 `400 VALIDATION fields.note` */
    note?: string;
}

/** 처리 상태 바꾸기 응답 — 바뀐 상태와 시각(글쓴이에게 「처리 상태가 '완료'로 바뀌었어요」 알림은 서버 몫) */
export interface PostProcessStatusResult {
    processStatus: PostProcessStatus;
    processStatusAt: string;
    /** 이번에 남긴 메모 — 응답에 칸이 없으면 화면이 보낸 메모를 쓴다 */
    processStatusNote?: string | null;
}

/** 처리 상태를 바꾼 쪽 — 운영자(관리자 앱·운영자 회원 계정) · 게시판 운영진(매니저·스텝) · 소모임 운영진 */
export type PostProcessStatusActor = 'OPERATOR' | 'BOARD_STAFF' | 'GROUP_STAFF';

/** 처리 상태 이력 한 줄 — `fromStatus` 가 null 이면 처음 정해진 상태(켜기 전 글) */
export interface PostProcessStatusHistoryItem {
    fromStatus: PostProcessStatus | null;
    toStatus: PostProcessStatus;
    note: string | null;
    /** 바꾼 시각(UTC ISO) */
    changedAt: string;
    actor: PostProcessStatusActor;
}

/** `GET /api/posts/{id}/process-status/history` — 서버 차례 그대로 그린다 */
export interface PostProcessStatusHistory {
    items: PostProcessStatusHistoryItem[];
}

/** `POST /api/posts/{id}/secret-unlock` — 비회원 비밀글을 글 비밀번호로 연다(204 — 열람 기억은 서버 몫) */
export interface PostSecretUnlockRequest {
    password: string;
}

/** `DELETE /api/posts/{id}` 본문 — 비회원 글은 `password` 필수 */
export interface PostDeleteRequest {
    password: string | null;
}

/** 삭제 결과 — 보호 중이고 예약 삭제면 `scheduledAt` 이 있다 */
export interface PostDeleteResult {
    scheduledAt: string | null;
}

/** `POST /api/posts/{id}/verify-password` */
export interface PostPasswordRequest {
    password: string;
}

/** `POST /api/posts/{id}/like` — 추천은 한 번만, 취소 없음 */
export interface PostLikeResult {
    likeCount: number;
    liked: boolean;
}
