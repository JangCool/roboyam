/**
 * 회원 알림 API 가 주고받는 모양 — 서버 `membernotification/dto/response`(`MemberNotificationPageView`·`MemberNotificationItemView` …)와 같다.
 * 계약: `docs/features/member-notification-contract.md`. ⚠ ID 는 문자열이다(Snowflake). 시각은 UTC ISO.
 * `title`·`body` 는 서버가 요청 언어로 푼 문장이다(묶인 댓글 「mem3님 외 1개의 댓글…」·탈퇴한 회원·임시 숨김 문구 포함) — 화면은 그대로 보인다.
 */

/**
 * 알림 종류(서버 `MemberNotificationType`). `DM` = 쪽지 받음(`link` `/messages/{threadId}`), `NICKNAME_IMAGE_REVIEWED` = 닉네임 그림 검토 결과(`link` `/settings/nickname-image`) —
 * `docs/features/member-social-contract.md`. `FEATURE_RESTRICTED` = 내 계정에 기능 제한(포인트 동결·공구 참여 제한·충전 제한)이 걸림(커머스 0-4 — 영역 SAFETY, 회원이 끌 수 없음,
 * 종류·끝·공개 사유를 서버가 `title`·`body` 로 풀어 준다. 운영 메모는 없다). `POINTS_EXPIRING` = 적립 포인트 소멸 예정(커머스 1-1 — 알림 배치 `point-expiry-notice`, 묶음 `system`,
 * 양·날짜를 서버가 `title`·`body` 로 풀고 `link` `/me/points`, `points` 는 null). 화면은 종류별 문구를 만들지 않으므로(서버 `title`/`body`) 모르는 종류가 와도 기본 아이콘으로 그린다.
 */
export type MemberNotificationType = 'COMMENT' | 'REPLY' | 'POINTS_REVOKED' | 'POST_HIDDEN' | 'COMMENT_HIDDEN' | 'DM' | 'NICKNAME_IMAGE_REVIEWED'
    /** 아바타 올리기 심사 결과(승인·반려·운영자 해제 — 사유는 `body`, 묶음 `system`, 끌 수 없다). `link` `/settings/avatar-upload` — commerce-motion-avatar-contract */
    | 'AVATAR_UPLOAD_REVIEWED'
    | 'OPINION_PIN_REQUESTED' | 'OPINION_PIN_REVIEWED' | 'POST_REMOVED'
    /** 운영자가 내 댓글을 지움 · 내 신고의 처리 결과(조치됨 / 위반이 확인되지 않음) — `docs/features/report-admin-contract.md` */
    | 'COMMENT_REMOVED' | 'REPORT_RESULT'
    /** 내 계정에 기능 제한이 걸림(커머스 0-4) */
    | 'FEATURE_RESTRICTED'
    /** 적립 포인트 소멸 예정(커머스 1-1) */
    | 'POINTS_EXPIRING'
    /** 정지 중 포인트 상점 환불 신청의 결과 — 수락(돌려준 포인트) · 거절(본문 = 사유). `link` `/me/items`(커머스 1-2 「정지 중 환불 신청」) */
    | 'POINT_SHOP_REFUND_APPROVED'
    | 'POINT_SHOP_REFUND_REJECTED'
    /** 소모임(community api-groups 7절 — 서버가 `title`·`body`·`link` 를 준다): 개설 승인·반려 · 가입 신청 받음(모임장) · 가입 승인·거절 · 강퇴 · 해산 · 모임장 넘겨받음 · 운영 비활성화·다시 열림 · 운영자가 만들고 모임장으로 지정(V275) */
    | 'GROUP_APPROVED' | 'GROUP_REJECTED' | 'GROUP_JOIN_REQUEST' | 'GROUP_JOIN_APPROVED' | 'GROUP_JOIN_REJECTED'
    | 'GROUP_KICKED' | 'GROUP_DISSOLVED' | 'GROUP_LEADER_TRANSFERRED' | 'GROUP_DEACTIVATED' | 'GROUP_REACTIVATED' | 'GROUP_CREATED_BY_OPERATOR'
    /** 소모임 글(api-groups 8절): 모임장·`UNPUBLISH` 매니저가 내 공개 글을 비공개로 되돌림 — 끌 수 없다, `link` 는 글 상세, `post` 에 글 */
    | 'GROUP_POST_UNPUBLISHED'
    /**
     * 소모임 매니저(api-groups 5-1·7절 — 3단계, 묶음 `system`, 끌 수 없다): 임명됨 · 맡은 일이 바뀜(`link` `/groups/{id}/manage`) · 해임됨(`/groups/{id}`) ·
     * 매니저가 물러남(모임장에게) · 매니저가 멤버를 강퇴함(모임장에게 — 둘 다 `/groups/{id}/manage/members`). 문구·맡은 일은 서버가 `title`·`body` 로 푼다
     */
    | 'GROUP_MANAGER_APPOINTED' | 'GROUP_MANAGER_PERMISSIONS_CHANGED' | 'GROUP_MANAGER_REMOVED' | 'GROUP_MANAGER_RESIGNED' | 'GROUP_KICKED_BY_MANAGER'
    /**
     * 소모임 일정(api-groups 9절 — 4단계, 묶음 `system`): 내가 멤버인 소모임의 일정이 등록·수정·취소됨(덧붙임 `eventAction` CREATED · UPDATED · CANCELED — 문구는 서버 `title`·`body`).
     * 소모임 알림 중 유일하게 회원이 끌 수 있다(설정 「소모임 일정」 — 서버 `MemberEvent.GROUP_EVENT`, 잠금 없음). `link` `/groups/{groupId}/events/{eventId}`
     */
    | 'GROUP_EVENT'
    /**
     * 소모임 공개 범위·공개 요청(api-groups 11-8 — 5단계, 묶음 `system`, 모두 끌 수 없다. 문구·`link` 는 서버 `title`·`body`·`link` — 화면은 아이콘만 고른다):
     * 공개 요청 받음(모임장·`UNPUBLISH` 매니저, `link` `/groups/{id}/manage/publish-requests`) · 내 요청 승인 · 내 요청 거절(사유는 `body`) · 남이 내 글을 직접 공개 ·
     * 소모임 공개 범위가 바뀜(멤버 전원, `link` `/groups/{id}`) · 내 글이 멤버 전용으로 돌려짐 · 내 글이 다시 공개됨(글을 가리키는 것은 `link` 가 글 상세)
     */
    | 'GROUP_PUBLISH_REQUESTED'
    | 'GROUP_PUBLISH_APPROVED'
    | 'GROUP_PUBLISH_REJECTED'
    | 'GROUP_POST_PUBLISHED'
    | 'GROUP_VISIBILITY_CHANGED'
    | 'GROUP_POST_MEMBERS_ONLY'
    | 'GROUP_POST_RELEASED'
    // 공동구매(커머스 2b-4) — 주문 확인·관심 알림·환불 완료 등(서버가 제목·본문을 그린다)
    | 'GROUP_BUY'
    // 사업자 신원(V111) — 접수·승인·반려·정지·해제·재심사(서버가 제목·본문을 그린다, `link` 는 `/business`)
    | 'BUSINESS'
    // 사업자 신청 건(V112) — 접수·승인(결제 요청)·반려·결제·기한 임박·시작·종료 임박·중단·환불 등(끌 수 없는 거래 알림, 서버가 제목·본문을 그린다, `link` 는 `/business/applications/{id}`)
    | 'BIZ_APPLICATION'
    /**
     * 회원 핫딜(V122 — `docs/features/hotdeal-contract.md`, 묶음 `system`, 받는 사람 = 그 딜의 작성자, 모두 끌 수 없는 처리 알림. 문구는 서버 `title`·`body`, `link` `/posts/{postId}`):
     * 종료 요청이 문턱만큼 모여 의심이 됨 · 의심 유예가 지나 자동 종료 · 운영진 종료(사유는 `body`) · 마감 없는 딜의 기간 종료(한 번) · 재개됐는데 기간이 이미 지남(「마감을 고쳐 주세요」)
     */
    | 'DEAL_FLAGGED'
    | 'DEAL_AUTO_ENDED'
    | 'DEAL_MANAGER_ENDED'
    | 'DEAL_EXPIRED'
    | 'DEAL_REOPENED_FIX_ENDS'
    /**
     * 사이트 제재(`docs/features/member-sanction-contract.md` 정책 8 — 묶음 `system`, 끌 수 없는 계정 알림, 문구는 서버 `title`·`body`, `link` `/sanction`):
     * 제재를 받음(경고·정지·영구 정지) · 운영자가 정지를 풀어 줌 · 이의제기 답변이 옴(인용·기각)
     */
    | 'SANCTION_ISSUED'
    | 'SANCTION_LIFTED'
    | 'APPEAL_ANSWERED'
    /**
     * 게시판 제재를 받음(`docs/features/board-sanction-contract.md` 결정 6 — 묶음 `system`, 끌 수 없음, 메일 없음): 그 게시판 매니저·스텝이 경고·쓰기 제한을 줬다.
     * 문구(게시판 이름·단계·사유)는 서버 `title`·`body`, **처리자는 없다**(결정 7). `link` `/sanction`. 이의제기 답변은 `APPEAL_ANSWERED` 를 같이 쓴다
     */
    | 'BOARD_SANCTION_ISSUED'
    /**
     * 로보티콘 팩 처리(`docs/features/emoticon-contract.md` S1 — 묶음 `system`, 받는 사람 = 그 팩의 작가, 끌 수 없는 처리 알림). 종류 6가지(승인 · 반려 · 새 판 승인 · 새 판 반려 ·
     * 판매 중단 · 다시 판매)는 서버가 `title`·`body` 로 풀어 준다(사유도 문장에). `link` 는 스튜디오의 그 팩 `/robotikon/studio/{packId}`(팩 번호가 없으면 `/robotikon/studio`)
     */
    | 'EMOTICON_PACK'
    /**
     * 로보티콘 구매·환불(`docs/features/emoticon-contract.md` 「후속 결정 반영」 2 — 묶음 `system`, 받는 사람 = 산 회원, 끌 수 없는 거래 알림 `lockReason: ACTION`).
     * kind 네 가지(구매 완료 `PAID` · 결제 자동 취소 `AUTO_CANCELED` · 셀프 환불 접수 `REFUNDED_SELF` · 운영자 예외 환불 `REFUNDED_EXCEPTION`)는 서버가 `title`·`body` 로 풀어 준다(kind 는 응답에 따로 오지 않는다).
     * `link` 는 서버 값 그대로 — 구매 완료·환불 `/me/robotikon`, 자동 취소 `/robotikon/{packId}`
     */
    | 'EMOTICON_PURCHASE'
    /**
     * 보상 이벤트(`docs/features/event-admin-contract.md` 「알림·감사」 — 묶음 `system`, 끌 수 없는 처리 알림): 보상을 받음(이벤트 이름 + 보상 요약 — 직접 전달만 있어도 온다) ·
     * 보상이 회수됨(사유). 문구는 서버 `title`·`body`(읽을 때 언어), `link` `/me/points`
     */
    | 'REWARD_EVENT_GRANTED'
    | 'REWARD_EVENT_REVOKED'
    /**
     * 내 글의 처리 상태가 바뀜(운영 게시판 — 버그 신고·기능 요청 등 `statusEnabled` 게시판, shared V166). 묶음 `system`, 회원이 끌 수 있다.
     * 문구는 서버 `title`·`body`(「{게시판} 글이 「{상태}」 상태가 됐어요」 · 글 제목), `link` `/posts/{id}`. 바꾼 사람이 글쓴이 본인이면 오지 않는다
     */
    | 'POST_STATUS_CHANGED'
    /**
     * 칭호를 받음(member-title-contract 「구현 결정」 4 — 자동·신청 승인·운영자 수여). 문구는 서버 `title`·`body`, 이동은 서버 `link`(내 칭호 `/me/titles` 후보).
     * 다음 접속 때 축하 창은 알림과 따로 `GET /api/me/titles` 의 `unseen` 으로 뜬다
     */
    | 'TITLE_GRANTED'
    /**
     * 체험단(trial-group-contract 「구현 결정」 14) — 뽑힘 · 안 뽑힘 · 발송(송장) · 사용기 기한 · 반납 기한 · 미반납 확정 · 파손 신고 받음(사진 — 7일 안 이의) · 파손 판정.
     * 문장·이동(`/me/trials`·모집 상세)은 서버가 준다
     */
    | 'TRIAL_SELECTED'
    | 'TRIAL_NOT_SELECTED'
    | 'TRIAL_SHIPPED'
    | 'TRIAL_REVIEW_DUE'
    | 'TRIAL_RETURN_DUE'
    | 'TRIAL_UNRETURNED'
    | 'TRIAL_DAMAGE_REPORTED'
    | 'TRIAL_DAMAGE_DECIDED'
    /** 뽑힌 체험단을 운영자가 보내기 전에 취소함(뽑힌 줄 취소·모집 취소 — V242). 사유는 서버 `body`, 이동 `/me/trials` */
    | 'TRIAL_CANCELLED_BY_OPERATOR'
    /** 운영자 입고 수량이 뽑힌 인원보다 적다(점검 D10 — 광고주 회원에게, 받은 수·뽑힌 수는 서버 `body`). 이동 `/business/trials/{id}` 은 서버가 준다 */
    | 'TRIAL_STOCK_SHORT'
    /** 구매 인증 승인(보너스 포인트) · 거절(사유 — 다시 올릴 수 있다). 이동은 그 글 */
    | 'PURCHASE_PROOF_APPROVED'
    | 'PURCHASE_PROOF_REJECTED'
    /**
     * 개척자 칭호(pioneer-history-contract 규칙 14) — 확정 · 앞 순번이 내려놓거나 박탈돼 이어받음 · 박탈(사유는 `body`) · 강조 끝. 문구·이동은 서버 `title`·`body`·`link`(내 칭호 `/me/titles`·그 글 후보)
     */
    | 'PIONEER_CONFIRMED'
    | 'PIONEER_INHERITED'
    | 'PIONEER_DISQUALIFIED'
    | 'PIONEER_HIGHLIGHT_ENDED';

/**
 * 알림 묶음 — 댓글·답글 · 계정(포인트 회수·소멸 예정·신고 숨김·닉네임 그림 검토·기능 제한 · 소모임 `GROUP_*` 전부 — 서버 `MemberNotificationType` 이 `system` 으로 묶는다) ·
 * 쪽지(`DM` — 거르기 없이 「전체」에만 보인다)
 */
export type MemberNotificationCategory = 'comment' | 'system' | 'dm';

/** 목록 거르기(`filter`) — 쪽지 묶음(`dm`)은 거르기에 없다 */
export type MemberNotificationFilter = 'all' | 'comment' | 'system';

/** 알림을 일으킨 사람 — 댓글·답글만. 읽을 때의 현재 값(탈퇴면 `withdrawn` + 「탈퇴한 회원」) */
export interface NotificationActor {
    /** `ANONYMOUS` — 익명 게시판 글·댓글(서버가 이름을 「익명」으로 준다, memberId null — anonymous-board-contract) */
    kind: 'MEMBER' | 'GUEST' | 'ANONYMOUS';
    memberId: string | null;
    name: string;
    withdrawn: boolean;
}

/** 알림이 가리키는 글 — 지웠거나 숨겼거나 게시판이 꺼졌으면 `available=false`, `title=null` */
export interface NotificationPostRef {
    id: string;
    title: string | null;
    available: boolean;
}

/** 포인트 회수 알림의 칸 */
export interface NotificationPoints {
    kind: 'ADMIN_ADJUST';
    /** 실제로 회수된 포인트(양수) */
    amount: number;
    note: string | null;
}

/** 알림 한 건 */
export interface MemberNotificationItem {
    id: string;
    type: MemberNotificationType;
    category: MemberNotificationCategory;
    read: boolean;
    createdAt: string;
    /** 한 줄 문장(서버가 요청 언어로 푼다) */
    title: string;
    /** 둘째 줄 — 댓글 앞부분 · 숨겨진 글 제목/댓글 발췌 · 회수 사유. 없으면 null */
    body: string | null;
    /** 누르면 갈 공개 사이트 경로(`/posts/{id}`). 갈 곳이 없으면 null(읽음 처리만) */
    link: string | null;
    actor: NotificationActor | null;
    post: NotificationPostRef | null;
    commentId: string | null;
    commentPreview: string | null;
    /** 묶인 댓글 수(1 = 묶이지 않음) */
    groupCount: number;
    points: NotificationPoints | null;
    /** 권리침해 임시조치로 숨겨졌으면 다시 보이는 시각, 그 밖은 null */
    hiddenUntil: string | null;
}

/** `GET /api/notifications` — 최신이 위, 커서 쪽 */
export interface MemberNotificationPage {
    items: MemberNotificationItem[];
    hasNext: boolean;
    nextCursor: string | null;
    /** 거르기와 상관없는 전체 안 읽은 수(상한 100) */
    unreadCount: number;
    /** 회원 알림 보관 일수 */
    retentionDays: number;
}

/** `GET /api/notifications` 의 조건 — 빈 값은 보내지 않는다 */
export interface MemberNotificationQuery {
    filter?: MemberNotificationFilter;
    /** 1~50(기본 20) */
    size?: number;
    cursor?: string;
}

/** `GET /api/notifications/unread-count` */
export interface UnreadCountResponse {
    /** 상한 100 */
    count: number;
}

/** `POST /api/notifications/read-all` */
export interface ReadAllResponse {
    /** 읽음으로 바꾼 개수 */
    updated: number;
}
