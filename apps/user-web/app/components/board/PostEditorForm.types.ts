import type { ContentFormat } from '~/composables/board/api/usePostApi.types';

/** 글쓰기·고치기 폼의 값 — `PostEditorForm` 의 `v-model`. 비밀번호는 이 값을 든 화면의 메모리에만 있다(저장소·주소에 남기지 않는다) */
export interface PostFormValues {
    prefixId: string | null;
    title: string;
    /** 본문 — `contentFormat` 이 `TEXT` 면 평문, `HTML` 이면 에디터 HTML */
    content: string;
    /** 본문 형식 — 게시판 글 에디터 설정을 따른다(`UtilBoard.postFormat`). 게시판이 바뀌면 화면이 본문을 바꿔 맞춘다(`UtilPost.convertContent`) */
    contentFormat: ContentFormat;
    adult: boolean;
    /** 「비밀글」 체크 — 게시판 `secretMode` 가 `OPTIONAL` 일 때만 보이고 뜻이 있다(`ALWAYS` 는 고정 안내, 보낼 값은 `UtilPostOps.writeSecret`·`updateSecret`) */
    secret: boolean;
    /** 비회원 글쓰기에서만 쓴다 */
    guestName: string;
    guestPassword: string;
    /** 자동입력 방지 토큰(`guest.captchaToken`) — `BoardGuestFields` 가 풀어서 올려 준다. 확인 전·꺼짐은 빈 문자열 */
    captchaToken: string;
}

/** 게시판 칸 대신 고정으로 보일 자리 — 소모임 글쓰기의 「소모임: 이름」(게시판은 소모임이 정한다) */
export interface PostFixedTarget {
    label: string;
    value: string;
}

/** 게시판 고르기 목록의 한 항목 */
export interface PostBoardOption {
    slug: string;
    label: string;
}

/** 게시판 고르기 목록의 묶음 하나(글쓰기 — 메뉴 맨 위 그룹, 사용자 결정 2026-12-03) — 머리 이름(지금 언어로 고른 것)과 그 아래 게시판들 */
export interface PostBoardGroup {
    key: string;
    label: string;
    options: PostBoardOption[];
}

/** 빈 폼 — 쓰는 곳은 `{ ...EMPTY_POST_FORM }` 로 복사해 쓴다 */
export const EMPTY_POST_FORM: Readonly<PostFormValues> = { prefixId: null, title: '', content: '', contentFormat: 'TEXT', adult: false, secret: false, guestName: '', guestPassword: '', captchaToken: '' };
