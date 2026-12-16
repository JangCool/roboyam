/**
 * 게시판 관리 API 가 주고받는 모양 — 서버(`server/admin` `board/dto/response`·`request`, shared `board/dto/*Values`)와 맞춘 계약이다(2026-10-22 서버 연결). 시각은 UTC ISO 글자(`Instant`), 정책 칸의 `null` 은 응답에 그대로 온다. community `docs/api-board-settings.md`(정책 열·`board_defaults`)와 `docs/api-content.md` 3절(게시판·말머리)을 irobit 에 맞게 옮겼다.
 *
 * community 와 다른 점:
 *  · 글쓰기·댓글 최소 자격은 고정 enum(SEEDLING..VETERAN)이 아니라 `'GUEST'`(비회원 포함 모두 — 게시판별로만) · **등급 목록의 `gradeKey`** · `'STAFF'`(운영진·그 게시판 매니저/스텝만), 댓글은 `'OFF'` 도 받는다.
 *  · 「지킴이」 → **게시판 매니저·스텝**(`docs/domain/operator-permissions.md` "게시판 매니저 · 스텝"). 한도 칸 이름은 `staff*`.
 *  · 기본 설정에 그누보드 항목(날짜 표시 방식·목록 글 수·삭제 첨부 정리)과 댓글 공개 시간·베스트 댓글 기준을 한 화면 한 번 저장으로 합쳤다.
 *  · 게시판 순서는 이 화면이 정한다(irobit 관리자 앱에 메뉴 구성 화면이 없다 — 가정). 글 없는 게시판은 지울 수 있다(가정, 권한 `board.delete`).
 */

import type { GradeKey } from '~/composables/grade/api/useGradeApi.types';
import type { PointBoardTier } from '~/composables/point/api/usePointApi.types';

/** 최소 자격의 「비회원 포함 모두」 값 — 게시판별로만 고른다(기본 설정은 회원부터). 핫딜·직접홍보 게시판은 받지 않는다 */
export const BOARD_MIN_GUEST = 'GUEST';
/** 최소 자격의 「운영진만」 값 — 운영진과 그 게시판의 매니저·스텝만 */
export const BOARD_MIN_STAFF = 'STAFF';
/** 댓글 최소 자격의 「끔」 값 — 새 댓글을 받지 않는다(기존 댓글은 보인다) */
export const BOARD_MIN_OFF = 'OFF';

/** 글쓰기 최소 자격 — 등급 키 또는 `STAFF` */
export type BoardWriteMin = typeof BOARD_MIN_GUEST | GradeKey | typeof BOARD_MIN_STAFF;
/** 댓글 최소 자격 — 등급 키 · `STAFF` · `OFF` */
export type BoardCommentMin = typeof BOARD_MIN_GUEST | GradeKey | typeof BOARD_MIN_STAFF | typeof BOARD_MIN_OFF;

/** 목록 모양 — 목록형 · 카드형 · 갤러리형 · 뉴스형 · 질문·답변형(QA — 고르면 서버가 질문 기능 `qa_enabled` 를 켠다) */
export type BoardLayout = 'LIST' | 'CARD' | 'GALLERY' | 'NEWS' | 'QA';
/** 게시판 종류(읽기 전용) — 일반 · 핫딜 · 직접홍보 · 소모임. 만든 뒤 바꿀 수 없다. 게시판 만들기는 일반·핫딜·소모임만 고른다(`BoardCreateKind`) */
export type BoardKind = 'GENERAL' | 'DEAL' | 'PROMO' | 'GROUP';
/** 게시판 만들기에서 고르는 종류 — 일반(메뉴·게시판 페이지가 있다) · 핫딜(글마다 딜 정보. 19금 끔·쓰기 첫 등급 아님·비회원 글쓰기 끔은 서버가 설치 프리셋과 같게 정한다) · 소모임(메뉴·게시판 페이지가 없고 소모임 글을 담는다) */
export type BoardCreateKind = Extract<BoardKind, 'GENERAL' | 'DEAL' | 'GROUP'>;
/** 표시색 프리셋 13색 — `null` 은 색 없음(자동). 이름 → 색 값은 `UtilBoard.colorVar` 한 곳. 말머리 색은 이것 + 직접 고른 `#rrggbb` 를 받는다(V195 — `BoardDisplayColor`) */
export type BoardColor = 'BLUE' | 'TEAL' | 'AMBER' | 'PURPLE' | 'GREEN' | 'ORANGE' | 'SLATE' | 'RED' | 'PINK' | 'INDIGO' | 'SKY' | 'BROWN' | 'EMERALD';
/** 게시판 표시색(이름 옆 점) — 13색 이름 또는 직접 고른 `#RRGGBB`(서버가 대문자로 정리, shared V188 · 메뉴 글자 색과 같은 규칙). 입력 중에는 틀린 글자일 수 있다 */
export type BoardDisplayColor = BoardColor | string;
/** 글 에디터 수준 — 평문(Textarea) · 간단(굵게·기울임·밑줄·취소선·링크·목록·인용) · 고급(+ 제목·구분선·코드·글자색/배경색·이미지·유튜브). 공개 게시판 계약 「에디터 화면」 */
export type BoardPostEditor = 'NONE' | 'SIMPLE' | 'ADVANCED';
/** 댓글 에디터 수준 — 평문 · 간단 */
export type BoardCommentEditor = 'NONE' | 'SIMPLE';
/** 날짜 표시 방식 — 표준형(최근은 상대 시간, 올해는 월-일, 오래된 글은 연-월-일) · 유동형(모두 상대 시간) */
export type BoardDateDisplay = 'STANDARD' | 'RELATIVE';
/** 글 목록 줄의 말머리·상태 칩 위치 — 제목 위(기본) · 제목 앞 · 닉네임 아래. 값 목록 원천은 서버 `BoardFields.CHIP_POSITIONS` */
export type BoardChipPosition = 'ABOVE' | 'BEFORE' | 'BELOW';
/**
 * 글 목록·글 보기의 말머리 모양(mobile-nav-prefix-style-contract 1절) — 글자(사이트 기본 — 칩 없이 12px 회색 글자, 지정 색은 그 색) · 회색 칩(한 가지 회색) · 색상 칩(표시색).
 * 값 목록 원천은 서버 `BoardFields`(칩 위치와 같은 틀). 처리 상태·19·투표·광고 같은 기능 표시는 이 값과 상관없다
 */
export type BoardPrefixStyle = 'TEXT' | 'MUTED' | 'COLOR';
/**
 * 포인트 — 끔 · 일반 · 정보 · 핵심 글(point-board-tier-contract — 등급마다 금액·조건은 포인트 정책 「게시판 등급별 지급」). 서버 값 그대로 주고받는다(`ON` 은 서버가 400).
 */
export type BoardPointMode = 'OFF' | PointBoardTier;
/** 댓글 많은 글(보호 중) 삭제 방식 — 막기 · 예약 삭제 · 바로 삭제 */
export type BoardProtectDelete = 'BLOCK' | 'DELAY' | 'ALLOW';
/**
 * 비회원에게 가려진 댓글 자리의 안내 방식(사이트 전체) — 남은 시간 알리기(기본, 「N시간 후에 볼 수 있어요 · 지금 보려면 로그인하세요」) · 로그인 안내만(「로그인하면 바로 볼 수 있어요」).
 * board-public-contract 결정 2(정정 2026-11-12), 저장 shared V199 `board_defaults.comment_delay_notice`.
 */
export type BoardCommentDelayNotice = 'TIME' | 'LOGIN';
/** 읽기 전용 잠금 — 새 글만 막기 · 새 글·댓글 막기. `null` = 잠금 없음(기본값이 없는 게시판 전용 칸) */
export type BoardWriteLock = 'POST' | 'POST_COMMENT';
/** 비밀글 방식(게시판마다의 값 — 기본 설정에서 물려받지 않는다) — 없음 · 글쓴이가 고름 · 모든 글 비밀 */
export type BoardSecretMode = 'OFF' | 'OPTIONAL' | 'ALWAYS';
/**
 * 작성자 표시(anonymous-board-contract) — 닉네임(기본) · 익명(글·댓글 모두 「익명」, 글 안에서는 「익명1·익명2」 번호). 일반 게시판(`GENERAL`)만 익명을 고를 수 있다(그 밖 종류는 서버도 거절).
 * 쓸 때의 값이 글·댓글에 저장된다 — 나중에 닉네임으로 돌려도 이미 쓴 글은 익명으로 남는다
 */
export type BoardAuthorMode = 'NICKNAME' | 'ANONYMOUS';
/** 글 상세 아래 게시판 목록(post-detail-board-list-contract) — `OFF` 안 보임 · `LIST` 게시판 목록과 같은 모양(기본) · `COMPACT` 휴대폰은 촘촘한 한 줄(PC 는 게시판 목록 그대로) */
export type BoardDetailList = 'OFF' | 'LIST' | 'COMPACT';
/** 공통 말머리 4개 — 질문 · 후기 · 잡담 · 공지(운영진 전용 고정) */
export type BoardCommonPrefix = 'QUESTION' | 'REVIEW' | 'CHAT' | 'NOTICE';
/**
 * 조회 응답의 공통 말머리 키 — 공통 4개 + 체험단(`TRIAL`, 체험단 후기에 서버가 자동으로 다는 말머리 — 지우거나 다시 넣을 수 없다, board-lineup-contract 「공통 말머리 지우기·다시 넣기」)
 */
export type BoardCommonPrefixKey = BoardCommonPrefix | 'TRIAL';
/** 의견 고정 요청을 확인하는 사람 — 글쓴이 · 그 게시판 매니저 · 운영자(`highlight.manage`). 서버 `BoardFields.PIN_REVIEWERS` 차례 */
export type BoardPinReviewer = 'POST_AUTHOR' | 'BOARD_MANAGER' | 'OPERATOR';
/** 게시판 담당 역할 — 매니저 · 스텝 */
export type BoardStaffRole = 'MANAGER' | 'STAFF';
/** 담당 지정 자격 미달 사유 — 새싹 등급 · 이메일 미인증 · 정지 · 사업자 · 이미 5개 게시판 담당 · 이미 이 게시판 담당 · 운영자 회원 계정(이어진 동안 — operator-member-account-contract 정책 4) */
export type BoardStaffIneligible = 'GRADE_TOO_LOW' | 'EMAIL_UNVERIFIED' | 'SUSPENDED' | 'BUSINESS' | 'BOARD_LIMIT' | 'ALREADY_ASSIGNED' | 'OPERATOR_ACCOUNT';

/**
 * 게시판 기본 설정(전역 한 행) — 모든 게시판에 일괄 적용되고, 게시판이 비워 둔(`null`) 정책 칸은 이 값을 따른다.
 * 범위는 `UtilBoard.SPECS` 가 원천이다(서버가 같은 범위로 다시 본다).
 */
export interface BoardDefaults {
    /** 날짜 표시 방식 */
    dateDisplay: BoardDateDisplay;
    /**
     * 글 목록 줄의 말머리·상태 칩 위치 사이트 기본(post-chip-position-contract, V169 `board_defaults.list_chip_position`) — 게시판이 따로 고르지 않으면(`BoardDetail.chipPosition` null) 이 값,
     * 섞인 목록(최신글·인기글·검색·팁 등)도 이 값. 전체 기본값 `ABOVE`. 저장 때 칸이 없거나 null 이면 서버가 그대로 둔다(옛 화면 호환)
     */
    listChipPosition: BoardChipPosition;
    /**
     * 말머리 모양 사이트 기본(mobile-nav-prefix-style-contract, V195 `board_defaults.list_prefix_style`) — 게시판이 따로 고르지 않으면(`BoardDetail.prefixStyle` null) 이 값, 섞인 목록도 이 값.
     * 전체 기본값 `TEXT`. 저장 때 칸이 없거나 null 이면 서버가 그대로 둔다. 옛 서버 응답에는 칸이 없을 수 있다(화면은 `TEXT` 로 본다)
     */
    listPrefixStyle: BoardPrefixStyle;
    /** 글 줄 추천 수 강조 기준(사이트 전체 — 게시판별 덮어쓰기 없음) — 이 수 이상이면 공개 목록 윗줄의 추천 숫자를 강조 색·굵게. 0 = 강조 안 함. 전체 기본값 10 */
    listLikeHighlight: number;
    /** 글 줄 조회 수 강조 기준 — 0 = 강조 안 함. 전체 기본값 1000 */
    listViewHighlight: number;
    /** 강조 색 `#rrggbb` — 전체 기본값 `#e5484d`(빨강). 공개 화면이 라이트·다크 바탕에서 읽히게 명도만 보정해 그린다 */
    listHighlightColor: string;
    writeMin: BoardWriteMin;
    commentMin: BoardCommentMin;
    /** 글 에디터 — 평문(Textarea) · 간단 · 고급. 전체 기본값 `SIMPLE` */
    postEditor: BoardPostEditor;
    /** 에디터 이미지 올리기 허용 — 고급 글 에디터에서만 쓰인다. 전체 기본값 `true` */
    imageUploadAllowed: boolean;
    /**
     * 본문 짤 허용(my-jjal-contract 「게시판별 사용」) — 글 고르기 창의 「짤」 탭과 서버의 새 짤 토큰 검사. 전체 기본값 `true`(`board_defaults` NOT NULL).
     * 「이미지 올리기 허용」과 따로다(이미지 칸은 고급 에디터에서만 쓰이지만 이 칸은 늘 바꿀 수 있다). 서버 V261(`board_defaults.post_jjal_allowed`·`boards.post_jjal_allowed`)
     */
    postJjalAllowed: boolean;
    /** 댓글 에디터 — 평문 · 간단. 전체 기본값 `NONE` */
    commentEditor: BoardCommentEditor;
    /**
     * 댓글 짤 허용(my-jjal-contract 「게시판별 사용」) — 댓글 고르기 창의 「짤」 탭과 서버의 새 짤 토큰 검사. 전체 기본값 `true`(`board_defaults` NOT NULL).
     * 글 본문 짤은 따로 칸 `postJjalAllowed`. 서버 V261(`comment_jjal_allowed`)
     */
    commentJjalAllowed: boolean;
    /** 글 작성 간격(초) 0~3600 */
    postGapSeconds: number;
    /** 하루 글 수 1~1000 */
    postDailyLimit: number;
    /** 댓글 작성 간격(초) 0~3600 */
    commentGapSeconds: number;
    /** 하루 댓글 수 1~1000 */
    commentDailyLimit: number;
    /** 목록 한 쪽 글 수 10~100 */
    listSize: number;
    /** 고정 공지 최대 0~5 */
    pinnedMax: number;
    indexable: boolean;
    searchable: boolean;
    inHome: boolean;
    /** 삭제된 글의 첨부를 보존 기간 뒤 영구 정리 */
    attachmentPurgeEnabled: boolean;
    /** 삭제 첨부 보존 기간(일) 1~3650 */
    attachmentRetentionDays: number;
    pointMode: BoardPointMode;
    /**
     * 적립 최소 글자 수 적용(커머스 1-3) — 끄면 이 게시판의 글은 포인트 정책의 글 최소 글자 수(`postMinLength`)와 관계없이 적립된다(사진 게시판처럼 그림 위주인 곳).
     * 댓글 최소 글자 수와 다른 적립 조건은 그대로. `pointMode` 가 `OFF` 면 쓰이지 않는다. 전체 기본값 `true`.
     */
    pointMinLengthApplied: boolean;
    /** 댓글 많은 글 보호 기준(보이는 댓글 수) 0~100, 0 = 끔 */
    commentProtectMin: number;
    /** 보호 중인 글의 수정도 막는다 */
    commentProtectEdit: boolean;
    commentProtectDelete: BoardProtectDelete;
    /** 예약 삭제까지의 시간(분) 5·10·30 */
    commentProtectDelayMinutes: number;
    /** 비회원에게 댓글을 늦게 보이는 시간(분) 0·10·30·60·180 */
    commentGuestDelayMinutes: number;
    /**
     * 비회원에게 가려진 댓글 자리의 안내 방식(사이트 전체 — 게시판별 덮어쓰기 없음). 공개 `GET /api/site/info` 의 `boardDisplay.commentDelayNotice` 로 나간다.
     * 전체 기본값 `TIME`. 옛 서버 응답에는 칸이 없을 수 있다(화면은 `TIME` 으로 본다 — `UtilBoard.commentDelayNotice`)
     */
    commentDelayNotice: BoardCommentDelayNotice;
    /** 운영자가 숨긴 댓글임을 공개 화면에 밝힌다(켜면 「운영자가 숨긴 댓글이에요」, 끄면 신고 숨김과 같은 문구). 전체 기본값 `false` */
    staffHiddenNotice: boolean;
    /** 댓글 비추천도 보인다(끄면 추천만 — 쌓인 비추천 수는 지우지 않고 감춘다). 토론 의견도 그 글의 게시판 설정을 따른다. 전체 기본값 `false` */
    commentDislikeEnabled: boolean;
    /**
     * 댓글 추천 단추 이름(1~10자, 앞뒤 공백을 떼고 비면 null). 기본 설정의 null = 화면 기본 이름 「추천」, 게시판 정책의 null = 기본 설정 따름
     * (그래서 기본 설정에 이름이 있으면 게시판에서 「추천」으로 되돌릴 수 없다 — 같은 글자를 적는다). 기본 설정 PUT 에서도 비워 둘 수 있다
     */
    commentLikeLabel: string | null;
    /** 댓글 비추천 단추 이름 — `commentLikeLabel` 과 같은 규칙(기본 이름 「비추천」) */
    commentDislikeLabel: string | null;
    /** 하이라이트 토론의 의견 고정 요청을 확인하는 사람(서버 차례 글쓴이 → 매니저 → 운영자, 겹치지 않게). 빈 배열 = 고정 요청 끔. 전체 기본값 `['OPERATOR']`, 기본 설정 PUT 에서는 필수 */
    pinRequestReviewers: BoardPinReviewer[];
    /** 글쓴이(회원)가 글쓰기·고치기에서 찬반 토론을 열 수 있다(post-debate-contract). 끄면 운영자·그 게시판 매니저만 연다 — 나중에 꺼도 이미 연 토론은 그대로. 전체 기본값 `false` */
    debateEnabled: boolean;
    /** 글쓴이(회원)가 글쓰기·고치기에서 글에 투표를 붙일 수 있다(post-poll-contract). 끄면 새로 붙일 수 없다 — 이미 붙은 투표는 그대로. 전체 기본값 `false` */
    pollEnabled: boolean;
    /**
     * 글쓴이(회원)가 글쓰기·고치기에서 대표 이미지(목록 썸네일)를 고를 수 있다(list-thumbnail-contract 「2단계」). 끄면 자동(첫 이미지) — 나중에 꺼도 이미 고른 글은 그대로.
     * 운영자 교체(게시글 관리)는 이 칸과 관계없이 늘 된다. 전체 기본값 `false`.
     * 서버 shared V206 `boards.author_thumbnail_enabled`(NULL = 기본값)·`board_defaults.author_thumbnail_enabled`
     */
    authorThumbnailEnabled: boolean;
    /**
     * 글쓴이가 글쓰기·고치기에서 태그를 달 수 있다(post-tags-contract — 게시판 「태그 쓰기」). 끄면 태그 칸이 없다 — 나중에 꺼도 이미 단 태그는 그대로. 전체 기본값 `false`.
     * 서버 shared V215 `boards.tags_enabled`(NULL = 기본값)·`board_defaults.tags_enabled`. 옛 서버 응답에는 칸이 없을 수 있다
     */
    tagsEnabled: boolean;
    /**
     * 말머리 필수(ai-news-reporter-contract 「뉴스 게시판 글 규칙」) — 켜면 말머리 없이 쓴 글을 400 `fields.prefix` 로 막는다(회원·AI 공통). 전체 기본값 `false`.
     * 옛 서버 응답에는 칸이 없을 수 있다(화면은 끔으로 본다)
     */
    prefixRequired: boolean;
    /** 태그 필수 — 켜면 태그 없이 쓴 글을 400 `fields.tags` 로 막는다. 전체 기본값 `false`. 옛 서버 응답에는 칸이 없을 수 있다 */
    tagRequired: boolean;
    /**
     * 출처 칸 쓰기 — 켜면 글쓰기·고치기에 「출처」 칸(줄마다 이름 + 주소, 최대 5)이 생기고 글 보기 본문 아래에 출처를 보인다. 끄면 서버가 `sources` 를 무시한다 — 나중에 꺼도 이미 단 출처는 그대로.
     * AI 기자 뉴스 글도 이 칸이 켜진 게시판이면 출처를 본문 대신 여기에 싣는다. 전체 기본값 `false`. 서버 shared V232 `boards.sources_enabled`(NULL = 기본값)·`board_defaults.sources_enabled`.
     * 옛 서버 응답에는 칸이 없을 수 있다(화면은 끔으로 본다)
     */
    sourcesEnabled: boolean;
    /**
     * 구입 경로 받기(trial-group-contract 「구입 경로」·shared V241) — 끔 · 고를 수 있음 · 꼭 골라야 함. 글쓰기에 「어떻게 구했나요」 칸이 생기고, 글 목록에 구입 경로 칩·거르기가 생긴다.
     * 전체 기본값 `OFF`(옛 사용기 게시판 `review` 는 꼭 골라야 함이었다 — 2026-12-02 게시판 삭제). 옛 서버 응답에는 칸이 없을 수 있다(화면은 끔으로 본다)
     */
    purchaseSourceMode: BoardPurchaseSourceMode;
    /** 체험단 사용기 받기 — 켠 게시판만 체험단 모집의 「사용기 게시판」으로 고를 수 있다. 전체 기본값 `false`. 옛 서버 응답에는 칸이 없을 수 있다 */
    trialReviewsEnabled: boolean;
    /**
     * 글 상세 맨 아래 [인기글]·[최신글] 탭을 PC(md 이상)에서 보인다(post-detail-board-list-contract 「2차」). 전체 기본값 `false`.
     * 옛 서버 응답에는 칸이 없을 수 있다(화면은 끔으로 본다)
     */
    detailFeedTabsPc: boolean;
    /** 같은 탭을 휴대폰(md 미만)에서 보인다. 전체 기본값 `true`. 옛 서버 응답에는 칸이 없을 수 있다(화면은 켬으로 본다) */
    detailFeedTabsMobile: boolean;
    /** 베스트 댓글 최소 추천 수 1~100 */
    bestCommentMinLikes: number;
    /**
     * 토론 의견에 [고정 요청]을 보낼 수 있는 최소 추천 수 0~1000(0 = 제한 없음, 전체 기본값 10 — shared V200). 사이트 전체 값 하나(게시판별 덮어쓰기 없음).
     * 공개 화면은 추천이 모자란 의견에 단추를 감추고, 서버는 409 `PIN_REQUEST_NOT_ENOUGH_LIKES`. 옛 서버 응답에는 칸이 없을 수 있다(화면은 10 으로 본다)
     */
    pinRequestMinLikes: number;
    /** 게시판당 매니저 수 1~10 */
    managerMax: number;
    /** 게시판당 스텝 수 1~10 */
    staffMax: number;
    /** 매니저·스텝 하루 한도: 글 숨기기+삭제 1~50 */
    staffPostDailyLimit: number;
    /** 매니저·스텝 하루 한도: 댓글 삭제 1~100 */
    staffCommentDailyLimit: number;
    /** 매니저·스텝 하루 한도: 제재(경고+쓰기 제한) 1~20 */
    staffSanctionDailyLimit: number;
}

export type BoardDefaultsField = keyof BoardDefaults;

/** 구입 경로 받기(trial-group-contract) — 끔 · 고를 수 있음 · 꼭 골라야 함 */
export type BoardPurchaseSourceMode = 'OFF' | 'OPTIONAL' | 'REQUIRED';

/** 게시판마다 덮어쓸 수 있는 정책 칸 — 나머지(날짜 표시·작성 속도·첨부 정리·베스트 댓글·스텝 수)는 기본 설정에만 있다 */
export const BOARD_POLICY_FIELDS = [
    'writeMin',
    'commentMin',
    'postEditor',
    'imageUploadAllowed',
    'postJjalAllowed',
    'commentEditor',
    'commentJjalAllowed',
    'listSize',
    'pinnedMax',
    'indexable',
    'searchable',
    'inHome',
    'pointMode',
    'pointMinLengthApplied',
    'commentProtectMin',
    'commentProtectEdit',
    'commentProtectDelete',
    'commentProtectDelayMinutes',
    'commentGuestDelayMinutes',
    'staffHiddenNotice',
    'commentDislikeEnabled',
    'commentLikeLabel',
    'commentDislikeLabel',
    'pinRequestReviewers',
    'debateEnabled',
    'pollEnabled',
    'authorThumbnailEnabled',
    'tagsEnabled',
    'prefixRequired',
    'tagRequired',
    'sourcesEnabled',
    'purchaseSourceMode',
    'trialReviewsEnabled',
    'detailFeedTabsPc',
    'detailFeedTabsMobile',
    'managerMax',
    'staffPostDailyLimit',
    'staffCommentDailyLimit',
    'staffSanctionDailyLimit',
] as const satisfies readonly BoardDefaultsField[];

export type BoardPolicyField = (typeof BOARD_POLICY_FIELDS)[number];

/** 게시판별 정책 — 칸마다 `null` = 기본값을 따름. 유효값 = 게시판 값 ?? 기본값 */
export type BoardPolicy = { [K in BoardPolicyField]: BoardDefaults[K] | null };

/** 게시판을 가리키는 짧은 모양 — 이름·영문명은 `useLocalizedName` 으로 그린다 */
export interface BoardRef {
    id: string;
    slug: string;
    name: string;
    nameEn: string | null;
}

/** `GET /api/admin/boards/defaults` */
export interface BoardDefaultsResponse {
    defaults: BoardDefaults;
    /** 게시판 수(꺼진 것 포함) */
    boardCount: number;
    /** 정책을 하나도 따로 정하지 않은(모두 기본값을 따르는) 게시판 수 */
    followingCount: number;
    /** 칸마다 그 칸을 따로 정한 게시판들 — 없으면 칸이 빠진다 */
    overrides: Partial<Record<BoardPolicyField | 'listChipPosition' | 'listPrefixStyle', BoardRef[]>>;
    /** 마지막 저장 시각(UTC ISO) · 저장한 운영자 이름 — 저장한 적 없으면 null */
    updatedAt: string | null;
    updatedBy: string | null;
}

/** `PUT /api/admin/boards/defaults` — 칸 전부를 한 번에 보낸다. 응답은 `BoardDefaultsResponse` */
export type BoardDefaultsSaveRequest = BoardDefaults;

/** 게시판 목록의 한 줄 — `GET /api/admin/boards` */
export interface BoardListItem extends BoardRef {
    description: string;
    kind: BoardKind;
    layout: BoardLayout;
    color: BoardDisplayColor | null;
    active: boolean;
    /** 1부터 세는 자리 */
    sortOrder: number;
    /** 삭제되지 않은 글 수(숨김 포함) */
    postCount: number;
    managerCount: number;
    staffCount: number;
    /** 기본값과 다르게 정한 정책 칸 수(`null` 이 아닌 칸) */
    diffCount: number;
    /** 유효 글쓰기·댓글 최소 자격 — 목록이 「비회원 글쓰기·댓글」 딱지를 그린다 */
    writeMin: BoardWriteMin;
    commentMin: BoardCommentMin;
    /** 소모임 분류(소모임 게시판만) — 분류에 안 들었거나 일반 게시판이면 null */
    groupCategoryId: string | null;
    groupCategoryName: string | null;
    /** 「체험단 사용기 받기」를 켰나(서버 `BoardListItemView.trialReviewsEnabled` — 체험단 모집 서랍의 사용기 게시판 후보) */
    trialReviewsEnabled?: boolean;
}

export interface BoardListResponse {
    boards: BoardListItem[];
}

/**
 * `POST /api/admin/boards` — 공통 말머리 4개는 서버가 함께 만든다. 응답 `BoardListItem`(201).
 * 종류(`kind`)는 빼면 일반. 소모임 분류(`groupCategoryId`)는 소모임일 때만 싣고(아니면 빼거나 null), 보내려면 `board.manage` + `group.settings`. 오류 `400 fields.kind` · `fields.groupCategoryId`.
 */
export interface BoardCreateRequest {
    name: string;
    slug: string;
    description: string;
    layout: BoardLayout;
    kind?: BoardCreateKind;
    groupCategoryId?: string | null;
}

/** `PATCH /api/admin/boards/{id}/active` */
export interface BoardActiveRequest {
    active: boolean;
}

/** `PUT /api/admin/boards/order` — 모든 게시판 ID 의 새 순서(집합이 같아야 한다). 응답 `BoardListResponse` */
export interface BoardOrderRequest {
    ids: string[];
}

/** 말머리 하나 */
export interface BoardPrefix {
    id: string;
    name: string;
    /** 공통 말머리면 그 종류(이름·운영진 전용은 고정), 고유 말머리면 null */
    common: BoardCommonPrefixKey | null;
    /** 운영진 전용 — 운영진·매니저·스텝만 고른다 */
    staffOnly: boolean;
    /** 성인 전용 — 고른 글은 19금으로 저장된다(19금 허용 게시판에서만, 고유 말머리만) */
    adultOnly: boolean;
    /** 표시색 — null = 자동 · 13색 이름 · 직접 고른 `#rrggbb`(mobile-nav-prefix-style-contract 2절 — 게시판 표시색과 같은 규칙) */
    color: BoardDisplayColor | null;
    active: boolean;
    /** 쓰는 글(삭제 포함)·임시저장 수 — 0 이어야 지울 수 있다 */
    usageCount: number;
    /** 기본 글 양식(`BoardDetail.writeTemplates[].key`) — 글쓰기에서 이 말머리를 고르면 본문이 비었거나 양식 그대로일 때 이 양식으로 채운다. null = 없음(write-templates-contract) */
    templateKey: string | null;
    /** 찾는 말(말머리 자동 고르기 — prefix-auto-contract) — 글쓰기에서 제목·본문에 이 말이 있으면 이 말머리를 골라 둔다. 최대 20개·각 1~20자. 옛 서버면 없음 */
    keywords?: string[];
}

/** 게시판 글 양식 하나(write-templates-contract) — `key` 는 영숫자·`-`·`_` 1~40자(게시판 안에서 유일, 새 양식은 화면이 만든다), 이름 1~20자, 평문 본문 1~2,000자 */
export interface BoardWriteTemplate {
    key: string;
    name: string;
    content: string;
}

/** `GET /api/admin/boards/by-slug/{slug}` · `GET /api/admin/boards/{id}` — 게시판 설정 화면 한 번에 */
export interface BoardDetail extends BoardRef {
    description: string;
    kind: BoardKind;
    layout: BoardLayout;
    /** 읽는 사람의 보기 전환 단추(목록·카드) — 카드형은 끌 수만 있다 */
    viewToggle: boolean;
    /**
     * 말머리·상태 칩 위치(게시판마다의 값 — `diffCount` 에 세지 않는다, post-chip-position-contract). `null` = 사이트 기본(같은 응답 `defaults.listChipPosition`).
     * 옛 서버 응답에는 칸이 없을 수 있다
     */
    chipPosition?: BoardChipPosition | null;
    /**
     * 말머리 모양(게시판마다의 값 — `diffCount` 에 세지 않는다, mobile-nav-prefix-style-contract). `null` = 사이트 기본(같은 응답 `defaults.listPrefixStyle`).
     * 옛 서버 응답에는 칸이 없을 수 있다
     */
    prefixStyle?: BoardPrefixStyle | null;
    /** 글 상세 아래 게시판 목록(게시판마다의 값 — 사이트 기본 없음, post-detail-board-list-contract). 옛 서버 응답에는 칸이 없을 수 있다(없으면 `LIST`) */
    detailList?: BoardDetailList;
    color: BoardDisplayColor | null;
    /** 목록 이모지(mobile-home-list-contract) — 사진 없는 글 줄의 썸네일 자리. null = 없음(게시판 이름 첫 글자). 옛 서버 응답에는 칸이 없을 수 있다 */
    listEmoji?: string | null;
    allowAdult: boolean;
    /**
     * 성인 전용 게시판(adult-board-contract) — 본인인증 성인만 메뉴에서 보고 들어간다(아니면 서버가 「없는 게시판」 404). 켜면 글은 모두 19금, `allowAdult` 도 켠 것으로 본다.
     * 옛 서버 응답에는 칸이 없을 수 있다(없으면 끔)
     */
    adultOnly?: boolean;
    /** 「이 게시판에 광고 숨김」(기본 false) — 켜면 목록 한 줄·글 보기·핫딜 노출 광고가 없다. 19금 게시판은 이 칸과 상관없이 늘 없다 */
    adsHidden: boolean;
    /** 투자 고지 — 켜기만 된다(켠 뒤 끄면 409 `BOARD_INVESTMENT_NOTICE_LOCKED`) */
    investmentNotice: boolean;
    active: boolean;
    postCount: number;
    /** 읽기 전용 잠금 — 기본값이 없는 칸, null = 잠금 없음 */
    writeLock: BoardWriteLock | null;
    /** 게시판 안내문 — 평문 500자(원본은 정화된 HTML·이미지 5장, 에디터는 후속). null = 없음 */
    introText: string | null;
    /** 글쓰기 안내문 — 위와 같다 */
    writeGuideText: string | null;
    /** 글쓰기 안내문을 본문 빈 자리 안내 글자로(V318). 거짓 = 글쓰기 화면 맨 위 상자 */
    writeGuideInBody: boolean;
    /** 말머리 자동 고르기(V344, 기본 켬 — prefix-auto-contract) — 옛 서버면 없음(켬으로 본다) */
    prefixAuto?: boolean;
    /** 뉴스형 목록 카드에 「링크 복사」 단추 보이기(V323, 기본 끔) — 옛 서버면 없음 */
    newsCopyLink?: boolean;
    /** 글 양식(V153) — 호환용, 서버가 `writeTemplates[0].content`(없으면 null)로 맞춘다. 정본은 `writeTemplates` */
    writeTemplate?: string | null;
    /** 글 양식 여러 개(최대 8, 순서 = 배열 순서 — 맨 위가 새 글 기본). 없으면 빈 배열 */
    writeTemplates: BoardWriteTemplate[];
    /** 운영자 추천 태그(최대 10, 글 태그 규칙으로 정리됨) — 쓴 태그가 쌓이기 전까지 글쓰기 추천 칩에 보인다. 없으면 빈 배열 */
    suggestedTags: string[];
    /** 「가젯 노출 금지」로 고른 가젯 키(`gadgets[].key`, 목록 순서) — 게시판마다의 값(기본 설정에서 물려받지 않고 `diffCount` 에 세지 않는다) */
    gadgetExclusions: string[];
    /** 비밀글(게시판마다의 값 — `diffCount` 에 세지 않는다). 설정을 바꿔도 이미 쓴 글의 비밀 여부는 그대로다 */
    secretMode?: BoardSecretMode;
    /** 처리 상태 쓰기(게시판마다의 값, 기본 꺼짐 — `diffCount` 에 세지 않는다) */
    statusEnabled?: boolean;
    /** 작성자 표시(게시판마다의 값 — `diffCount` 에 세지 않는다). 옛 응답(칸 없음)은 `NICKNAME` */
    authorMode?: BoardAuthorMode;
    policy: BoardPolicy;
    /** 공통 4개 + 고유, 표시 순서대로 */
    prefixes: BoardPrefix[];
    /** 지금 기본 설정 — 「기본값 따름」 칸에 흐리게 보인다 */
    defaults: BoardDefaults;
    diffCount: number;
    /** 「가젯 노출 금지」에 고를 수 있는 가젯 전부(목록 순서) — 가젯 종류가 생기면 늘어난다 */
    gadgets: BoardGadgetOption[];
    /** 소모임 분류(소모임 게시판만) — 분류에 안 들었거나 일반 게시판이면 null */
    groupCategoryId: string | null;
    groupCategoryName: string | null;
}

/** 고를 수 있는 가젯 하나 — `key` 는 서버 `BoardGadget` 이름(지금 `POPULAR` 인기글 · `LATEST` 최신글), `label` 은 서버가 요청 언어로 푼 이름 */
export interface BoardGadgetOption {
    key: string;
    label: string;
}

/** 저장할 고유 말머리 — `id` 가 null 이면 새로 만든다. 목록 순서가 표시 순서이고, 빠진 기존 말머리는 지운다(쓰는 글이 있으면 409 `PREFIX_IN_USE`) */
export interface BoardPrefixSaveItem {
    id: string | null;
    name: string;
    staffOnly: boolean;
    /** 성인 전용 — 새로 켜면 그 말머리의 기존 글도 19금이 된다 */
    adultOnly: boolean;
    /** 표시색 — null 자동 · 13색 이름 · `#RRGGBB`(서버가 정리한다) */
    color: BoardDisplayColor | null;
    active: boolean;
    /** 기본 글 양식 key — 저장 뒤 `writeTemplates` 의 key 만(없는 key 면 400 `prefixes[i].templateKey`). null = 없음 */
    templateKey: string | null;
    /** 찾는 말 — null 이면 기존 말머리는 그대로, 새 말머리는 이름별 기본 사전 값. 오류 칸 `prefixes[i].keywords` */
    keywords: string[] | null;
}

/**
 * 저장할 공통 말머리(이름·운영진 전용은 고정 — 공지는 운영진 전용). 빠진 항목은 그대로 둔다(지우라는 뜻 아님).
 * - 켜기·끄기 `{id, active}`
 * - 지우기 `{id, remove: true}` — 쓰는 글이 있으면 409 `PREFIX_IN_USE`, 체험단(`TRIAL`)이면 400 `fields.commonPrefixes`
 * - 다시 넣기 `{id: null, common, active}` — 그 게시판에 없을 때만. 이미 있거나 `TRIAL`·모르는 키면 400 `fields.commonPrefixes`
 */
export type BoardCommonPrefixSaveItem =
    | { id: string; active: boolean; templateKey: string | null; keywords?: string[] | null }
    | { id: string; remove: true }
    | { id: null; common: BoardCommonPrefix; active: boolean; templateKey: string | null; keywords?: string[] | null };

/**
 * `PUT /api/admin/boards/{id}` — 기본 정보 + 정책 + 말머리를 **한 트랜잭션**으로 저장한다. 응답은 `BoardDetail`.
 * 권한: 기본 정보·말머리 `board.manage`, 정책(잠금·안내문·가젯 노출 금지 포함) `board.settings`, 매니저·스텝 한도 칸 `board.staff.limit` — 바뀐 부분의 권한이 없으면 서버가 403.
 */
export interface BoardSaveRequest {
    name: string;
    nameEn: string | null;
    description: string;
    layout: BoardLayout;
    viewToggle: boolean;
    /** 말머리·상태 칩 위치 — 빈 글자 `""` = 사이트 기본 따르기(null 저장), `null` 이면 바꾸지 않는다. 목록 모양 칸이라 `board.manage`. 모르는 값 400 `fields.chipPosition` */
    chipPosition: BoardChipPosition | '' | null;
    /** 말머리 모양 — 빈 글자 `""` = 사이트 기본 따르기(null 저장), `null` 이면 바꾸지 않는다. 목록 모양 칸이라 `board.manage`. 모르는 값 400 `fields.prefixStyle` */
    prefixStyle: BoardPrefixStyle | '' | null;
    /** 글 상세 아래 게시판 목록 — `null` 이면 바꾸지 않는다. 목록 모양 칸이라 `board.manage`. 모르는 값 400 `fields.detailList` */
    detailList: BoardDetailList | null;
    color: BoardDisplayColor | null;
    /** 목록 이모지 — 빈 글자 `""` = 지우기(null 저장), `null` 이면 바꾸지 않는다. 최대 16자(코드 포인트), 넘으면 400 `fields.listEmoji`. 기본 정보 칸이라 `board.manage` */
    listEmoji: string | null;
    allowAdult: boolean;
    /** 성인 전용 게시판 — `null` 이면 바꾸지 않는다(종류가 받지 않는 게시판). 기본 정보 칸이라 `board.manage` */
    adultOnly: boolean | null;
    investmentNotice: boolean;
    writeLock: BoardWriteLock | null;
    introText: string | null;
    writeGuideText: string | null;
    /** 글쓰기 안내문 자리(V318) — null 이면 그대로 */
    writeGuideInBody?: boolean | null;
    /** 말머리 자동 고르기(V344) — null 이면 그대로. 말머리 칸이라 `board.manage` */
    prefixAuto?: boolean | null;
    /** 뉴스형 목록 카드의 링크 복사(V323) — null 이면 그대로. 바꾸려면 `board.manage` */
    newsCopyLink?: boolean | null;
    /**
     * 글 양식 여러 개 — `null` 이면 그대로, 배열이면 전체 교체(최대 8). 서버가 `writeTemplate`(호환 칸)을 첫 양식 본문으로 맞추므로 `writeTemplate` 은 보내지 않는다.
     * 오류 칸 `writeTemplates` · `writeTemplates[i].name` · `writeTemplates[i].content`. 바꾸려면 `board.settings`
     */
    writeTemplates: BoardWriteTemplate[] | null;
    /** 운영자 추천 태그 — `null` 이면 그대로(최대 10, 서버가 글 태그 규칙으로 정리·중복 제거·금칙어 검사). 오류 칸 `suggestedTags` · `suggestedTags[i]`. 바꾸려면 `board.settings` */
    suggestedTags: string[] | null;
    policy: BoardPolicy;
    commonPrefixes: BoardCommonPrefixSaveItem[];
    prefixes: BoardPrefixSaveItem[];
    /** 가젯 노출 금지 — `null` 이면 바꾸지 않는다(서버가 중복을 하나로, 목록 순서로 저장). 모르는 값은 400 `fields.gadgetExclusions`, 바꾸려면 `board.settings` */
    gadgetExclusions: string[] | null;
    /** 「이 게시판에 광고 숨김」 — `null` 이면 바꾸지 않는다. 노출 설정이라 바꾸려면 `board.settings` */
    adsHidden: boolean | null;
    /** 비밀글 방식 — `null` 이면 바꾸지 않는다(바꾸려면 `board.settings`). 바꿔도 이미 쓴 글의 비밀 여부는 그대로 */
    secretMode: BoardSecretMode | null;
    /** 처리 상태 쓰기 — `null` 이면 바꾸지 않는다(바꾸려면 `board.settings`) */
    statusEnabled: boolean | null;
    /** 작성자 표시 — `null` 이면 바꾸지 않는다(일반 게시판이 아니면 늘 null). 일반 게시판이 아닌 곳의 `ANONYMOUS` 는 400 `fields.authorMode`(가정) */
    authorMode: BoardAuthorMode | null;
}

/** 게시판 매니저·스텝 한 명 — `GET /api/admin/boards/{id}/staff` */
export interface BoardStaffMember {
    memberId: string;
    nickname: string;
    gradeKey: GradeKey;
    role: BoardStaffRole;
    /** 지정 시각(UTC ISO) */
    appointedAt: string;
    /** 지정한 운영자 이름 — 모르면 빈 글자 */
    appointedBy: string;
}

/** `POST /api/admin/boards/{id}/staff` — 응답은 담당 전체(`BoardStaffMember[]`) */
export interface BoardStaffAppointRequest {
    memberId: string;
    role: BoardStaffRole;
}

/** 담당 후보 — `GET /api/admin/boards/staff-candidates?q=&boardId=`(q = 닉네임 일부 · 이메일 전체 일치 · 회원 ID, 최대 20명. `BUSINESS` 사유는 서버가 아직 판정하지 않는다) */
export interface BoardStaffCandidate {
    memberId: string;
    nickname: string;
    /** 가린 이메일 */
    email: string;
    gradeKey: GradeKey;
    /** 지금 맡은 게시판 수(매니저·스텝 합산, 최대 5) */
    boardCount: number;
    /** 자격 미달 사유 — null 이면 지정할 수 있다 */
    ineligible: BoardStaffIneligible | null;
}

// ── 기본 설정 하위 화면(신고 정책·보안·알림·개인정보 보유기간) — 화면마다 자기 GET·PUT ─

/** 기본 설정 하위 화면 — `GET·PUT /api/admin/boards/defaults/{tab}` */
export type BoardDefaultsTab = 'report' | 'security' | 'notifications' | 'privacy';

/** 하위 화면 응답의 공통 모양 — 설정 + 마지막 저장 */
export interface BoardDefaultsTabResponse<T> {
    settings: T;
    /** 마지막 저장 시각(UTC ISO) · 저장한 운영자 이름 — 저장한 적 없으면 null */
    updatedAt: string | null;
    updatedBy: string | null;
}

/**
 * 신고 사유 — 스텝·매니저 처리 사유 코드(`docs/domain/operator-permissions.md` "처리 규칙")와 **같은 코드 체계**를 쓴다.
 * 같은 뜻은 같은 코드: `SPAM_AD`(스팸·광고) · `ABUSE`(비방·인신공격 — 신고 화면 이름은 「욕설·비방」) · `OTHER`(기타).
 * 신고에만 있는 것: `OBSCENE`(음란·선정) · `ILLEGAL_FILMING`(불법촬영물·아동성착취물 — 즉시 숨김) · `RIGHTS`(개인정보 노출·명예훼손 — 임시조치).
 * 스텝 처리에만 있는 것: 투자 권유 · 게시판 주제 불일치(신고 사유로 넣을지는 미확정).
 */
export type BoardReportReason = 'SPAM_AD' | 'ABUSE' | 'OBSCENE' | 'ILLEGAL_FILMING' | 'RIGHTS' | 'OTHER';
/** 자동 숨김 대상 */
export type BoardAutoHideTarget = 'POST' | 'COMMENT' | 'BOTH';
/** 운영자에게 신고 접수를 알리는 단위 — 글·댓글당 최초 1회 · 신고마다 */
export type BoardReportNotifyScope = 'PER_CASE' | 'PER_REPORT';

/**
 * 신고 정책 — `GET·PUT /api/admin/boards/defaults/report`.
 * 화면에 읽기 전용으로만 보이는 고정 규칙(요청에 없다): 자동 숨김은 서로 다른 회원 수로 센다 · 불법촬영물 등 사유는 1건으로 즉시 숨김(끌 수 없음, 전기통신사업법 제22조의5).
 */
export interface BoardReportSettings {
    /** 신고 기능 사용 */
    reportEnabled: boolean;
    /** 자동 숨김 기준(서로 다른 회원 수) 0~100, 0 = 끔 */
    autoHideThreshold: number;
    autoHideTarget: BoardAutoHideTarget;
    /** 자동 숨김 셈에 넣을 최소 등급 — 이보다 낮은 회원의 신고는 접수만 되고 셈에서 빠진다 */
    autoHideMinGrade: string;
    /** 운영자 작성물·공지 글은 자동 숨김에서 뺀다 */
    autoHideExemptStaffPosts: boolean;
    /** 권리침해 신고 임시조치 기간(일) 1~30 — 정보통신망법 제44조의2 */
    rightsTempMeasureDays: number;
    /** 회원 한 명의 하루 신고 수(전체 게시판 합산, 한국시간 0시) 0~100, 0 = 무제한 */
    dailyReportLimit: number;
    /** 신고 간격(초) 0~3600 */
    reportCooldownSeconds: number;
    /** 기간 안 반려 누적 시 신고 차단 — 횟수 0~50(0 = 끔) · 기간(일) 1~365 · 차단 기간(일) 1~90 */
    rejectionLimitCount: number;
    rejectionLimitDays: number;
    rejectionBlockDays: number;
    notifyOperatorScope: BoardReportNotifyScope;
    /** 숨김·삭제·복구 시 작성자에게 사유와 함께 알림 */
    notifyAuthorOnAction: boolean;
    /** 처리 결과를 신고자에게 알림 */
    notifyReporterOnResult: boolean;
}

/** 금지어에 걸렸을 때 — 저장 거부(어떤 단어인지 알려 줌) · 가려서(***) 저장 */
export type BoardBlockedWordsAction = 'BLOCK' | 'MASK';

/** 보안 — `GET·PUT /api/admin/boards/defaults/security` */
export interface BoardSecuritySettings {
    /** 조회수 중복 방지 시간 1~168 — 같은 회원(비회원은 IP)이 이 시간 안에 다시 봐도 1회 */
    viewCountDedupHours: number;
    blockedWordsEnabled: boolean;
    blockedWordsAction: BoardBlockedWordsAction;
    /** 금지어 — 최대 500개, 단어당 1~30자, 중복 없음(대소문자 무시) */
    blockedWords: string[];
    /** 첫 등급 회원의 글·댓글당 외부 링크 수 0~20, 0 = 링크 금지 */
    newMemberLinkLimit: number;
    /** 첫 등급 회원의 글당 이미지 수 0~20 */
    newMemberImageLimit: number;
    /** 같은 내용 글 다시 쓰기 거절 시간(분) 0~1440, 0 = 끔 */
    duplicatePostWindowMinutes: number;
    /** 본문 외부 링크에 rel="nofollow ugc noopener" */
    externalLinkNofollow: boolean;
    /** 외부 링크를 누르면 경고 페이지 */
    externalLinkWarn: boolean;
    /** 비회원 글·댓글에 자동입력 방지 */
    guestCaptchaRequired: boolean;
    /** 비회원 작성자 이름 길이 1~20 */
    guestNameMin: number;
    guestNameMax: number;
    /** 비회원 수정·삭제 비밀번호 최소 길이 4~20 — 서버는 해시로만 저장 */
    guestPasswordMin: number;
    /** 비회원 글·댓글당 외부 링크 수 0~20, 0 = 링크 금지 */
    guestLinkLimit: number;
    /** 비회원 이미지 올리기 */
    guestImageUploadAllowed: boolean;
}

/**
 * 알림(회원 알림에 같이 쓰는 값) — `GET·PUT /api/admin/boards/defaults/notifications`.
 * 이벤트별 칸(옛 `memberDefaults` — 사이트·이메일·회원이 끌 수 있음)은 회원 이벤트(`/api/admin/member-events`, shared V58)로 옮겨져 응답에 없다(서버는 요청에 와도 무시한다).
 */
export interface BoardNotificationSettings {
    /** 같은 글의 새 댓글 알림을 묶는 시간(분) 0~60, 0 = 묶지 않음 */
    groupWindowMinutes: number;
    /** 이메일 조용한 시간(이메일만 미룬다) */
    emailQuietHoursEnabled: boolean;
    /** `HH:mm`(서비스 시간대) */
    emailQuietStart: string;
    emailQuietEnd: string;
    /** 회원 알림 보관 기간(일) 7~365 */
    memberNotificationRetentionDays: number;
}

/** 개인정보 보유기간의 축 */
export type BoardPrivacyAxis = 'ip' | 'guest' | 'deletedContent' | 'reportRecord' | 'staffAction';
/** 비회원 글 처리 방식 — 익명화(이름 ***·비밀번호·IP 파기, 글은 남김) · 삭제(글·답글·댓글 삭제 + 제목·본문·첨부 파기, 되돌릴 수 없음) */
export type BoardGuestRetentionMode = 'ANONYMIZE' | 'DELETE';

/** 개인정보 보유기간 — `GET·PUT /api/admin/boards/defaults/privacy`. 바꾸면 감사 기록 대상이다 */
export interface BoardPrivacySettings {
    /** 전체 스위치 — 파기는 되돌릴 수 없어 기본 꺼짐 */
    retentionEnabled: boolean;
    /** 작성 IP 보유(일) 90~3650 — 비회원 글의 IP 포함 */
    ipRetentionDays: number;
    /** 비회원 글 보유(일) 0~3650, 0 = 처리 안 함 */
    guestRetentionDays: number;
    guestMode: BoardGuestRetentionMode;
    /** 삭제된 글·댓글 원문(휴지통) 보유(일) 1~365 */
    deletedContentRetentionDays: number;
    /** 신고 기록 보유(일) 90~1825 — 지나면 신고자 정보 익명화 */
    reportRecordRetentionDays: number;
    /** 스텝·매니저 처리 기록 보유(일) 90~1825 — 지나면 처리자 외 개인정보 익명화 */
    staffActionRetentionDays: number;
}

/** 개인정보 보유기간 응답 — 설정 + 축별 대상 수(저장된 설정 기준) + 일반 화면의 첨부 보존 기간(같게 두라는 경고용) */
export interface BoardPrivacyResponse extends BoardDefaultsTabResponse<BoardPrivacySettings> {
    /** 축별 대상 수 — 서버가 축 이름을 키로 준다(빠진 축은 0 으로 본다) */
    targets: Partial<Record<BoardPrivacyAxis, number>>;
    attachmentRetentionDays: number;
    /** 마지막 배치 실행 시각 — 없으면 null */
    lastRunAt: string | null;
}

/** 파기 대상 한 줄 — `GET /api/admin/boards/defaults/privacy/targets?axis=`. `id` = `post-<id>`·`comment-<id>`, 댓글의 `title` 은 본문 앞 40자 */
export interface BoardPrivacyTarget {
    id: string;
    title: string;
    boardName: string;
    /** 작성(기록) 시각 UTC ISO */
    createdAt: string;
}

/** 지금 실행 결과 — `POST /api/admin/boards/defaults/privacy/run` `{ axis }` */
export interface BoardPrivacyRunResult {
    axis: BoardPrivacyAxis;
    processed: number;
}

/** `POST /api/admin/boards/bulk-active` — 게시판마다 따로 처리한 결과(못 한 것은 까닭 코드, 예: BOARD_NOT_FOUND) */
export interface BoardBulkActiveResult {
    done: BoardListItem[];
    failed: { id: string; code: string }[];
}
