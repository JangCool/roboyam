package com.community.audit.dto;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 감사 행위 → 보관 분류 표(docs/domain/commerce.md 13-4). {@link AuditActions} 의 <b>모든 행위가 이 표에 있어야 한다</b> — 새 행위를 더하면 여기에도 한 줄 더한다
 * (테스트 {@code AuditRetentionTest} 가 빠진 행위를 막는다). 표에 없는 행위(과거 기록의 옛 이름 등)는 일반 운영으로 남긴다.
 *
 * <ul>
 *   <li>돈 관련(5년): 돈이나 포인트가 움직이는 일 — 지금은 포인트 수동 조정·포인트 상점 예외 환불. 감사 보관 기간을 바꾼 기록도 같이 오래 남긴다(기록을 지우는 범위를 정한 일이라).
 *       환불 실행·대사 불일치 처리·판매 켜기/끄기·충전 환불 승인·송금 완료는 그 기능(1~3단계)이 행위를 더할 때 여기에 넣는다.</li>
 *   <li>개인정보 열람·내려받기(2년): 개인정보가 보이는 화면을 연 일 — 지금은 회원 상세 열람({@code MEMBER_VIEW}, 이메일 전체 보기 포함).
 *       탈퇴 회원 연락처 열람({@code WITHDRAWN_CONTACT_REVEAL}, 0-4)도 여기다. 배송지 열람·배송 명단 내려받기는 그 기능이 더할 때 넣는다.</li>
 *   <li>나머지는 일반 운영(1년).</li>
 * </ul>
 */
public final class AuditRetention {

    private static final Set<String> MONEY = Set.of(
            AuditActions.POINT_ADJUST,
            AuditActions.AUDIT_RETENTION_UPDATE,
            // 포트원(결제·본인인증 PG) 설정 저장·삭제 — 결제를 받는 경로를 바꾸는 일이라 돈 관련(사용자 확정 2026-10-26, commerce-foundation-contract 「0-5」)
            AuditActions.PORTONE_SETTINGS_UPDATE, AuditActions.PORTONE_SETTINGS_DELETE,
            // 포인트 상점 구매 예외 환불 — 포인트가 움직이는 일(commerce-stage1-contract 「B」·「패키지」)
            AuditActions.POINT_SHOP_REFUND,
            // 정지 중 환불 신청 거절 — 돈을 돌려주지 않기로 한 결정이라 돈 관련(commerce-stage1-contract 「1-2 정지 중 환불 신청」)
            AuditActions.POINT_SHOP_REFUND_REJECT,
            // 결제 이상·대사 처리 — 돈이 움직이거나 돈의 기록을 바로잡는 일(commerce-payment-contract 결정 12)
            AuditActions.RECONCILE_ISSUE_RESOLVE, AuditActions.PAYMENT_CANCEL_RETRY, AuditActions.PAYMENT_CANCEL_MANUAL, AuditActions.PAYMENT_RECHECK,
            // 공구 중단(환불)·수량 조정·추가 차수·배송비 정책 — 돈이 움직이거나 판매 조건(값)을 바꾸는 일(commerce-groupbuy-contract 「감사·오류 코드 후보」)
            AuditActions.GROUPBUY_CANCEL, AuditActions.GROUPBUY_SUPPLY_PRICE, AuditActions.GROUPBUY_STOCK_ADD, AuditActions.GROUPBUY_STOCK_REDUCE, AuditActions.GROUPBUY_ROUND_CREATE,
            AuditActions.COMMERCE_SHIPPING_POLICY_CREATE,
            // 공구 환불·요청 승인·거절·반품 처리·공급 불가·계좌 송금 — 돈이 움직이거나 청약철회 기록(commerce-groupbuy-contract 결정 55·70)
            AuditActions.GROUPBUY_REFUND, AuditActions.GROUPBUY_REQUEST_APPROVE, AuditActions.GROUPBUY_REQUEST_REJECT, AuditActions.GROUPBUY_RETURN_DISPOSE,
            AuditActions.GROUPBUY_SUPPLY_FAILURE, AuditActions.GROUPBUY_BANK_TRANSFER,
            // 광고·핫딜 상품 가격 예약·신청 받기 — 판매 조건(값)을 바꾸거나 판매를 열고 닫는 일(ad-price-rules-contract)
            AuditActions.AD_PRICE_SCHEDULE_CREATE, AuditActions.AD_PRICE_SCHEDULE_UPDATE, AuditActions.AD_PRICE_SCHEDULE_CANCEL, AuditActions.AD_PRICE_ACCEPTING_UPDATE,
            // 판매 스위치·공구 설정(문턱·보상 상한)·배송비 정책 줄 지우기 — 판매를 열고 닫거나 돈의 기준을 바꾸는 일(2b-4)
            AuditActions.COMMERCE_SALES_TOGGLE, AuditActions.GROUPBUY_SETTINGS_UPDATE, AuditActions.COMMERCE_SHIPPING_POLICY_DELETE,
            // 사업자 신청 건 — 금액 확정(승인·조정)·계약서 사본·입금 확인·예약 확정·취소·환불 승인·거절·송금 — 계약·대금 기록(5년, biz-application-contract)
            AuditActions.BIZ_APP_APPROVE, AuditActions.BIZ_APP_PRICE_ADJUST, AuditActions.BIZ_APP_CONTRACT_UPLOAD, AuditActions.BIZ_DEPOSIT_CONFIRM, AuditActions.BIZ_APP_CONFIRM,
            AuditActions.BIZ_APP_CANCEL, AuditActions.BIZ_APP_REFUND_APPROVE, AuditActions.BIZ_APP_REFUND_DENY, AuditActions.BIZ_APP_REFUND_TRANSFER,
            // 계약서 종이 접수 기록 — 수동 결제 근거(계약 기록 5년, biz-doc-intake-contract)
            AuditActions.BIZ_APP_PAPER_RECEIVE, AuditActions.BIZ_APP_PAPER_HANDLING, AuditActions.BIZ_APP_PAPER_DISPOSE, AuditActions.BIZ_APP_PAPER_VOID,
            // 광고 일정표 — 운영자 등록(계약 시작)·긴급 내림 되돌리기(연장·일할 환불, F5)
            AuditActions.BIZ_APP_OPERATOR_CREATE, AuditActions.AD_RESTORE,
            // 광고주 요청 중단(운영자 대신 — 일할 환불·중도 해지 수수료, biz-pause-contract)
            AuditActions.BIZ_APP_STOP,
            // 운영자 추가 환불(클레임 — 닫힌·끝난 건의 남은 금액, biz-pause-contract 「추가 환불」)
            AuditActions.BIZ_APP_REFUND_CLAIM,
            // 회원 탈퇴 완료 — 충전 포인트·광고 남은 기간 포기 동의의 증빙(member-withdrawal-contract, 5년)
            AuditActions.MEMBER_WITHDRAW,
            // 운영자 강제 탈퇴 — 회원 동의 없이 포인트 소멸·계정 종료를 일으킨 결정(사유 종류·운영 메모). 완료 기록(금액)과 같은 기간 남겨 증빙 사슬을 끊지 않는다
            AuditActions.MEMBER_WITHDRAW_FORCE,
            // 로보티콘 S2 — 판매 중 팩 가격 바꾸기(유료↔무료) · 설정(유료 판매 켜기·수수료율·가격 단계·정산·환불 기간) — 판매 조건·돈의 기준을 바꾸는 일
            AuditActions.EMOTICON_PACK_PRICE, AuditActions.EMOTICON_SETTINGS_UPDATE,
            // 로보티콘 S3 — 유료 팩 판매 예외 환불(결제 취소 · 보유 해제)
            AuditActions.EMOTICON_SALE_REFUND,
            // 로보티콘 S4 — 작가 정산 확정(금액 굳힘)·보류·보류 풀기·지급 완료 기록 · 포기(탈퇴 작가 — 회원 동의·운영자 포기 처리, V148) · 수동 지급 기록(탈퇴 작가, V149)
            AuditActions.EMOTICON_SETTLEMENT_CONFIRM, AuditActions.EMOTICON_SETTLEMENT_HOLD, AuditActions.EMOTICON_SETTLEMENT_UNHOLD, AuditActions.EMOTICON_SETTLEMENT_PAID,
            AuditActions.EMOTICON_SETTLEMENT_WAIVE, AuditActions.EMOTICON_SETTLEMENT_MANUAL_PAID,
            // 보상 이벤트 지급·재시도·회수 — 포인트·아이템이 움직이는 일(event-admin-contract 「알림·감사」)
            AuditActions.REWARD_EVENT_GRANT, AuditActions.REWARD_EVENT_RETRY, AuditActions.REWARD_EVENT_REVOKE,
            // 체험단 뽑기 확정 — 광고 상품(TRIAL) 금액을 굳히는 일(trial-group-contract 「구현 결정」 1)
            AuditActions.TRIAL_SELECT,
            // 체험단 모집 취소(광고 결제 취소·전액 환불과 함께) · 뽑힌 줄 취소(결제 전 금액 다시 셈) — V242
            AuditActions.TRIAL_CANCEL, AuditActions.TRIAL_PARTICIPANT_CANCEL,
            // 선결제 결제 다시 요청(새 광고 신청 건 · 견적) — V244
            AuditActions.TRIAL_PAYMENT_REQUEST);

    private static final Set<String> PERSONAL_DATA = Set.of(
            AuditActions.MEMBER_VIEW,
            // 체험단 개인정보 제공(광고주에게 이름·연락처·주소)·구매 인증 비공개 사진 열람(trial-group-contract 「구현 결정」 14)
            AuditActions.TRIAL_PII_PROVIDE, AuditActions.PURCHASE_PROOF_VIEW,
            // 체험단 운영자 주소 평문 열람(점검 D4 — 사유·열람 기록)
            AuditActions.TRIAL_ADDRESS_REVEAL,
            AuditActions.WITHDRAWN_CONTACT_REVEAL,
            // 익명 글·댓글 작성자 열람(anonymous-board-contract 정책 10) — 봉인된 신원을 연 일
            AuditActions.ANONYMOUS_AUTHOR_REVEAL,
            // 내려간 짤 원본 열람 — 불법촬영물 의심 등으로 내린 그림을 운영자가 본 일(post-admin-contract 「본문 로보티콘·짤 그림」)
            AuditActions.JJAL_ORIGINAL_VIEW,
            // 결제 주문 상세(회원 번호·닉네임 — commerce-payment-contract 결정 17)
            AuditActions.PAYMENT_ORDER_VIEW,
            // 공구 배송지 열람·배송 명단 내보내기(commerce.md 10-9)
            AuditActions.GROUPBUY_ADDRESS_REVEAL, AuditActions.GROUPBUY_SHIPPING_EXPORT,
            // 관리자 공구 주문 상세(회원 번호·닉네임 — 2b-4)
            AuditActions.GROUPBUY_ORDER_VIEW,
            // 관리자 공구 문의 목록·상세(비밀글 본문 — 2b-6)
            AuditActions.GROUPBUY_QNA_VIEW,
            // 사업자 신원 평문·등록증 열람 · 신청 건 계약서 사본 열람
            AuditActions.BUSINESS_REVEAL, AuditActions.BUSINESS_CERT_VIEW, AuditActions.BIZ_APP_CONTRACT_VIEW,
            // 광고주 연락처 평문 열람(ad-contract)
            AuditActions.AD_CONTACT_REVEAL,
            // 로보티콘 작가 정산 계좌 원문 보기(emoticon.payout.pii — 사유, emoticon-contract S2)
            AuditActions.EMOTICON_PAYOUT_REVEAL);

    /** 일반 운영으로 <b>정한</b> 행위 — 빠뜨린 것과 구별하려고 나열한다 */
    private static final Set<String> GENERAL = Set.of(
            AuditActions.LOGIN_SUCCESS, AuditActions.LOGIN_FAILURE, AuditActions.LOGOUT, AuditActions.PERMISSION_DENIED,
            AuditActions.REWARD_EVENT_CREATE, AuditActions.REWARD_EVENT_UPDATE, AuditActions.REWARD_EVENT_START, AuditActions.REWARD_EVENT_CLOSE,
            AuditActions.REWARD_EVENT_AUTO_CLOSE, AuditActions.REWARD_EVENT_DRAW, AuditActions.REWARD_EVENT_RECIPIENT_ADD, AuditActions.REWARD_EVENT_RECIPIENT_REMOVE,
            AuditActions.REWARD_EVENT_DELIVERED, AuditActions.REWARD_EVENT_CANCEL,
            AuditActions.ROLE_CREATE, AuditActions.ROLE_UPDATE, AuditActions.ROLE_DELETE, AuditActions.ROLE_PERMISSIONS_CHANGE,
            AuditActions.OPERATOR_CREATE, AuditActions.OPERATOR_UPDATE, AuditActions.OPERATOR_STATUS_CHANGE, AuditActions.OPERATOR_REJECT,
            AuditActions.INVITATION_CREATE, AuditActions.INVITATION_CANCEL, AuditActions.GRADE_UPDATE,
            AuditActions.BATCH_TOGGLE, AuditActions.BATCH_SCHEDULE_CHANGE, AuditActions.BATCH_RUN, AuditActions.WORKER_TOGGLE,
            AuditActions.SITE_BASIC_UPDATE, AuditActions.SITE_LOGO_CHANGE, AuditActions.SITE_LOGO_REMOVE, AuditActions.SITE_LOGO_NAME_CHANGE, AuditActions.SITE_LOGO_BUNDLE_CREATE,
            AuditActions.SITE_LOGO_BUNDLE_UPDATE, AuditActions.SITE_LOGO_RULES_UPDATE, AuditActions.SITE_ICON_CHANGE, AuditActions.SITE_ICON_RESET,
            AuditActions.SITE_OG_CHANGE, AuditActions.SITE_OG_RESET, AuditActions.SITE_DISPLAY_UPDATE, AuditActions.SITE_THEME_UPDATE,
            AuditActions.SITE_THEME_MENU_UPDATE, AuditActions.SITE_NOTICE_BAR_UPDATE, AuditActions.SITE_ABOUT_UPDATE, AuditActions.SITE_SEARCH_VERIFICATION_UPDATE, AuditActions.HOME_LAYOUT_UPDATE,
            // 팝업 관리(site-popup-contract) — 공지 띠와 같은 사이트 운영 일
            AuditActions.SITE_POPUP_CREATE, AuditActions.SITE_POPUP_UPDATE, AuditActions.SITE_POPUP_DELETE, AuditActions.SITE_POPUP_ORDER, AuditActions.SITE_POPUP_VISIBLE, AuditActions.SITE_POPUP_LAYOUT,
            // 오픈소스 라이선스 고지(oss-licenses-contract) — 안내 문구·직접 추가 항목, 약관 게시와 같은 사이트 운영 일
            AuditActions.OSS_NOTICE_INTRO_UPDATE, AuditActions.OSS_NOTICE_ENTRY_CREATE, AuditActions.OSS_NOTICE_ENTRY_UPDATE, AuditActions.OSS_NOTICE_ENTRY_HIDDEN,
            AuditActions.OSS_NOTICE_ENTRY_DELETE,
            // AI 회원(ai-members-contract 정책 14) — 계정·대기함 검수·설정·전체 정지·제공사 키 저장·AI 전용 소모임, 사이트 운영 일
            AuditActions.AI_MEMBER_CREATE, AuditActions.AI_MEMBER_UPDATE, AuditActions.AI_MEMBER_ENABLE, AuditActions.AI_DRAFT_PUBLISH, AuditActions.AI_DRAFT_DISCARD,
            AuditActions.AI_MEMBER_SETTINGS_UPDATE, AuditActions.AI_MEMBER_STOP, AuditActions.AI_PROVIDER_KEY_UPDATE, AuditActions.AI_GROUP_AI_ONLY,
            AuditActions.AI_MODEL_CREATE, AuditActions.AI_MODEL_UPDATE, AuditActions.AI_MODEL_DELETE, AuditActions.AI_PROMPT_UPDATE,
            AuditActions.SITE_OPERATOR_UPDATE, AuditActions.SITE_OPERATOR_STAGE_CHANGE,
            // 캐시 관리(cache-admin-contract) — 사본 새로 고침·유지 시간·켜고 끄기, 사이트 운영 일
            AuditActions.CACHE_REFRESH, AuditActions.CACHE_REFRESH_ALL, AuditActions.CACHE_TTL_CHANGE, AuditActions.CACHE_ENABLED_CHANGE, AuditActions.CACHE_GLOBAL_ENABLED_CHANGE,
            AuditActions.GADGET_PAGE_CREATE, AuditActions.GADGET_PAGE_UPDATE, AuditActions.GADGET_PAGE_DELETE, AuditActions.GADGET_PAGE_LAYOUT_UPDATE,
            AuditActions.BOARD_LAYOUT_UPDATE,
            AuditActions.MAIL_SETTINGS_UPDATE, AuditActions.MAIL_SETTINGS_TEST,
            AuditActions.PROFILE_UPDATE, AuditActions.PROFILE_DISPLAY_UPDATE, AuditActions.PROFILE_NOTIFICATION_UPDATE,
            AuditActions.INVITATION_ACCEPT, AuditActions.PASSWORD_RESET_REQUEST, AuditActions.PASSWORD_RESET, AuditActions.PASSWORD_CHANGE,
            AuditActions.OPERATOR_NAME_DEDUP, AuditActions.NOTIFICATION_EVENT_UPDATE, AuditActions.MEMBER_EVENT_UPDATE,
            AuditActions.TEAM_CREATE, AuditActions.TEAM_UPDATE, AuditActions.TEAM_DELETE, AuditActions.TEAM_MOVE, AuditActions.TEAM_MEMBERS_UPDATE,
            AuditActions.NOTIFICATION_CHANNEL_CREATE, AuditActions.NOTIFICATION_CHANNEL_UPDATE, AuditActions.NOTIFICATION_CHANNEL_DELETE,
            AuditActions.NOTIFICATION_CHANNEL_TOGGLE, AuditActions.NOTIFICATION_CHANNEL_TEST,
            AuditActions.NOTIFICATION_MESSAGE_CREATE, AuditActions.NOTIFICATION_MESSAGE_UPDATE, AuditActions.NOTIFICATION_MESSAGE_DELETE,
            AuditActions.NOTIFICATION_MESSAGE_TARGET_UPDATE, AuditActions.NOTIFICATION_MESSAGE_TEST,
            AuditActions.NOTIFICATION_TEMPLATE_CREATE, AuditActions.NOTIFICATION_TEMPLATE_UPDATE, AuditActions.NOTIFICATION_TEMPLATE_DELETE,
            AuditActions.BOARD_DEFAULTS_UPDATE, AuditActions.BOARD_CREATE, AuditActions.BOARD_UPDATE, AuditActions.BOARD_ACTIVE, AuditActions.BOARD_ORDER,
            AuditActions.BOARD_DELETE, AuditActions.BOARD_STAFF_APPOINT, AuditActions.BOARD_STAFF_REMOVE,
            AuditActions.BOARD_PRIVACY_RETENTION_UPDATE, AuditActions.BOARD_PRIVACY_RUN,
            AuditActions.MENU_SET_CREATE, AuditActions.MENU_SET_UPDATE, AuditActions.MENU_SET_DELETE, AuditActions.MENU_TREE_UPDATE, AuditActions.ADMIN_MENU_UPDATE,
            AuditActions.POINT_SETTINGS_UPDATE, AuditActions.SOCIAL_PROVIDER_UPDATE, AuditActions.SOCIAL_PROVIDER_DELETE,
            AuditActions.MFA_ENROLL, AuditActions.MFA_REENROLL, AuditActions.MFA_RECOVERY_CODES_REGENERATE, AuditActions.MFA_FAILURE,
            AuditActions.MFA_RECOVERY_CODE_USED, AuditActions.MFA_TRUSTED_DEVICE_REVOKE, AuditActions.MFA_RESET, AuditActions.MFA_SETTINGS_UPDATE,
            AuditActions.COMMERCE_REQUEST_LIMIT_UPDATE,
            // 0-4 회원 기능 제한·해제 — 제재와 같은 운영 일(사용자 확정 2026-10-26)
            AuditActions.MEMBER_RESTRICTION_GRANT, AuditActions.MEMBER_RESTRICTION_LIFT,
            // 운영자 회원 닉네임 변경(관리자 회원 상세) — 계정 정보를 바로잡는 운영 일
            AuditActions.MEMBER_NICKNAME_CHANGE,
            // 사이트 제재·이의제기(member-sanction-contract) — 기능 제한과 같은 운영 일
            AuditActions.SANCTION_ISSUE, AuditActions.SANCTION_LIFT, AuditActions.APPEAL_ACCEPT, AuditActions.APPEAL_REJECT,
            // 게시판 제재(board-sanction-contract) — 운영자의 해제·무효·반복 검토 닫기, 사이트 제재와 같은 운영 일
            AuditActions.BOARD_SANCTION_LIFT, AuditActions.BOARD_SANCTION_VOID, AuditActions.BOARD_SANCTION_REVIEW_CLOSE,
            // 게시판 스텝 처리 되돌리기(board-staff-action-contract) — 운영자 게시글 관리 복구와 같은 콘텐츠 관리
            AuditActions.BOARD_STAFF_ACTION_RESTORE,
            // 운영자 회원 계정(operator-member-account-contract) — 연결·해제는 운영자 관리, 사이트 처리·제재·되돌리기는 운영자 게시글 관리·게시판 제재와 같은 콘텐츠 관리
            AuditActions.OPERATOR_MEMBER_LINK, AuditActions.OPERATOR_MEMBER_UNLINK, AuditActions.OPERATOR_MEMBER_CREATE, AuditActions.SITE_POST_HIDE, AuditActions.SITE_POST_DELETE,
            AuditActions.SITE_COMMENT_DELETE, AuditActions.SITE_BOARD_SANCTION, AuditActions.SITE_BOARD_SANCTION_LIFT, AuditActions.SITE_ACTION_RESTORE,
            // 회원 탈퇴 신청·취소 — 계정 상태 변경(완료는 포기 동의 증빙이라 돈 관련)
            AuditActions.MEMBER_WITHDRAW_REQUEST, AuditActions.MEMBER_WITHDRAW_CANCEL,
            // develop(2026-10-26)의 새 행위 — 약관·닉네임 그림·인기글·하이라이트·토론·게시글·신고 관리. 글 삭제·복구가 포인트를 회수·되돌리지만 목적은 콘텐츠 관리이고
            // 포인트 이동의 기록은 포인트 원장이 가진다 — 일반 운영(commerce-foundation-contract 「0-5」 세션 정리 결정)
            AuditActions.TERMS_PUBLISH, AuditActions.TERMS_LINKS_UPDATE,
            AuditActions.NICKNAME_IMAGE_APPROVE, AuditActions.NICKNAME_IMAGE_REJECT, AuditActions.NICKNAME_IMAGE_REVOKE, AuditActions.NICKNAME_IMAGE_SETTINGS_UPDATE,
            // 아바타 올리기 심사(commerce-motion-avatar-contract) — 닉네임 이미지 심사와 같은 콘텐츠 심사. 변경권 사용·반환은 포인트가 오가지 않는 아이템 상태 변경이라 일반 운영
            AuditActions.AVATAR_UPLOAD_APPROVE, AuditActions.AVATAR_UPLOAD_REJECT, AuditActions.AVATAR_UPLOAD_REVOKE,
            AuditActions.POPULAR_SETTINGS_UPDATE, AuditActions.POPULAR_EXCLUDE, AuditActions.POPULAR_RESTORE,
            AuditActions.HIGHLIGHT_CREATE, AuditActions.HIGHLIGHT_UPDATE, AuditActions.HIGHLIGHT_DELETE, AuditActions.HIGHLIGHT_ORDER, AuditActions.HIGHLIGHT_VISIBLE,
            AuditActions.HIGHLIGHT_AUTO_FILL,
            AuditActions.HIGHLIGHT_OPINION_PIN, AuditActions.HIGHLIGHT_OPINION_UNPIN, AuditActions.HIGHLIGHT_OPINION_HIDE, AuditActions.HIGHLIGHT_OPINION_UNHIDE,
            AuditActions.HIGHLIGHT_PIN_REQUEST_APPROVE, AuditActions.HIGHLIGHT_PIN_REQUEST_REJECT,
            AuditActions.DEBATE_OPEN, AuditActions.DEBATE_UPDATE, AuditActions.DEBATE_CLOSE,
            AuditActions.POST_HIDE, AuditActions.POST_UNHIDE, AuditActions.POST_DELETE, AuditActions.POST_RESTORE, AuditActions.POST_MOVE, AuditActions.POST_NOTICE,
            AuditActions.POST_PIN, AuditActions.POST_UNPIN, AuditActions.POST_BULK, AuditActions.POST_POLL_DELETE, AuditActions.POST_PROCESS_STATUS,
            AuditActions.POST_THUMBNAIL,
            // 우수 글 선정·취소(point-board-tier-contract) — 글 삭제(포인트 회수가 따름)와 같은 콘텐츠 관리로 둔다
            AuditActions.POST_FEATURE, AuditActions.POST_UNFEATURE,
            // 회원 칭호(member-title-contract) — 포인트·돈이 오가지 않는 표시 관리라 일반 운영
            AuditActions.TITLE_CREATE, AuditActions.TITLE_UPDATE, AuditActions.TITLE_SETTINGS_UPDATE, AuditActions.TITLE_GRANT, AuditActions.TITLE_REVOKE,
            AuditActions.TITLE_APPLICATION_APPROVE, AuditActions.TITLE_APPLICATION_REJECT, AuditActions.TITLE_CANDIDATE_ADD, AuditActions.TITLE_CANDIDATE_REMOVE,
            // 개척자·역사관(pioneer-history-contract) — 표시·기록 관리라 일반 운영
            AuditActions.PIONEER_SETTINGS_UPDATE, AuditActions.PIONEER_BOARD_TOGGLE, AuditActions.PIONEER_DISQUALIFY,
            AuditActions.HISTORY_CREATE, AuditActions.HISTORY_CORRECT, AuditActions.HISTORY_HIDE,
            // 체험단(trial-group-contract) — 모집·입고·발송·반납·파손·미반납·설정·구매 인증·협찬 숨김 확인(돈이 오가지 않는 운영 기록)
            AuditActions.TRIAL_CREATE, AuditActions.TRIAL_UPDATE, AuditActions.TRIAL_STOCK_RECEIVE, AuditActions.TRIAL_SHIP, AuditActions.TRIAL_RETURN_CONFIRM,
            AuditActions.TRIAL_RETURN_SHIPMENT, AuditActions.TRIAL_DAMAGE_REPORT, AuditActions.TRIAL_DAMAGE_DECIDE, AuditActions.TRIAL_UNRETURNED, AuditActions.TRIAL_SETTINGS_UPDATE,
            AuditActions.PURCHASE_PROOF_APPROVE, AuditActions.PURCHASE_PROOF_REJECT, AuditActions.SPONSOR_HIDDEN_CONFIRM, AuditActions.SPONSOR_HIDDEN_DISMISS,
            // 공지 관리(notice-admin-contract) — 게시글 관리와 같은 콘텐츠 관리(포인트가 오가지 않는다)
            AuditActions.NOTICE_CREATE, AuditActions.NOTICE_UPDATE, AuditActions.NOTICE_DELETE, AuditActions.NOTICE_PIN, AuditActions.NOTICE_UNPIN,
            AuditActions.REPORT_RESOLVE, AuditActions.REPORT_DISMISS, AuditActions.REPORT_BULK_DISMISS, AuditActions.REPORT_REOPEN, AuditActions.REPORT_JJAL_RESTORE,
            // 1-2 포인트 상점 품목 만들기·고치기·아바타 묶음 변경·설정 — 일반 운영(가격을 바꿔도 이미 산 구매는 사본 그대로라 돈이 움직이지 않는다)
            AuditActions.POINT_SHOP_ITEM_CREATE, AuditActions.POINT_SHOP_ITEM_UPDATE, AuditActions.POINT_SHOP_AVATAR_PRICE, AuditActions.POINT_SHOP_AVATAR_SALE,
            AuditActions.POINT_SHOP_SETTINGS_UPDATE,
            // 포인트 게임 설정(당첨 확인 링크) — 일반 운영(돈·포인트가 움직이지 않는다)
            AuditActions.POINT_GAME_SETTINGS_UPDATE,
            // 로보티콘 심사·판매 중단·운영 팩 — 콘텐츠 운영 일(승인 가격은 승인 감사의 price 칸 — 판매 뒤 가격 바꾸기·설정 저장은 돈 관련, 받기 보상은 감사가 아니라 원장)
            AuditActions.EMOTICON_REVIEW_APPROVE, AuditActions.EMOTICON_REVIEW_REJECT, AuditActions.EMOTICON_PACK_SUSPEND, AuditActions.EMOTICON_PACK_RESUME,
            AuditActions.EMOTICON_PACK_CREATE, AuditActions.EMOTICON_PACK_UPDATE,
            // 작가 탈퇴로 새 판매 멈춤(시스템) — 판매 중단과 같은 콘텐츠 운영 일(돈은 정산이 움직인다, 후속 결정 6)
            AuditActions.EMOTICON_PACK_CREATOR_WITHDRAWN,
            // 소모임 분류(이름·게시판 할당·순서) — 게시판 구성과 같은 운영 일
            AuditActions.GROUP_CATEGORY_CREATE, AuditActions.GROUP_CATEGORY_UPDATE, AuditActions.GROUP_CATEGORY_ORDER, AuditActions.GROUP_CATEGORY_DELETE,
            // 소모임 개설 승인·반려·비활성화·다시 열기 · 소모임 설정 네 구획 — 콘텐츠·커뮤니티 운영 일(분류와 같다, 돈·개인정보가 움직이지 않는다)
            AuditActions.GROUP_CREATE, AuditActions.GROUP_APPROVE, AuditActions.GROUP_REJECT, AuditActions.GROUP_DEACTIVATE, AuditActions.GROUP_REACTIVATE,
            AuditActions.GROUP_CREATION_RULE_UPDATE, AuditActions.GROUP_MANAGER_RULE_UPDATE, AuditActions.GROUP_VISIBILITY_RULE_UPDATE,
            AuditActions.GROUP_POLICY_RULE_UPDATE,
            // 이 날 다시 대사 — 대사 배치를 다시 돌릴 뿐 돈·기록을 바꾸지 않는다(commerce-payment-contract 확정한 목업 가정 3 — 사유 없이 확인창만)
            AuditActions.PAYMENT_RECONCILE_RERUN,
            // 공구 등록·수정·모집 시작·조기 마감·발송 지연 공지 — 일반 운영(commerce-groupbuy-contract 「감사·오류 코드 후보」 — 돈은 중단·환불이 움직인다)
            AuditActions.GROUPBUY_CREATE, AuditActions.GROUPBUY_UPDATE, AuditActions.GROUPBUY_START, AuditActions.GROUPBUY_CLOSE_EARLY, AuditActions.GROUPBUY_DELAY_NOTICE,
            AuditActions.GROUPBUY_PRODUCT_SAVE, AuditActions.GROUPBUY_CATEGORY_SAVE, AuditActions.GROUPBUY_OPTION_TYPE_SAVE,
            // 발주·발송·배송완료·택배사 — 일반 운영(돈은 환불이 움직인다)
            AuditActions.GROUPBUY_FULFILLMENT, AuditActions.COMMERCE_CARRIER_SAVE,
            // 배송 조회 설정·스마트택배 API 키 저장·지우기(결정 90) — 일반 운영(배송완료와 같은 분류, 키는 공공데이터포털 키와 같은 조회 키)
            AuditActions.COMMERCE_TRACKING_SETTINGS_UPDATE, AuditActions.COMMERCE_TRACKING_KEY_UPDATE, AuditActions.COMMERCE_TRACKING_KEY_DELETE,
            // 운영 체크 항목·사업자 정보·주문 메모 — 일반 운영(판매를 켜는 일은 스위치가 돈 관련으로 남긴다)
            AuditActions.COMMERCE_SALES_CHECKLIST, AuditActions.COMMERCE_BUSINESS_INFO_UPDATE, AuditActions.GROUPBUY_ORDER_MEMO,
            // 공구 문의·리뷰 숨김·답변(답글) 수정(2b-6)
            AuditActions.GROUPBUY_QNA_HIDE, AuditActions.GROUPBUY_QNA_ANSWER_EDIT, AuditActions.GROUPBUY_REVIEW_HIDE, AuditActions.GROUPBUY_REVIEW_REPLY_EDIT,
            // 주소 검색 설정·주소 DB 적재(address-search-contract) — 일반 운영(표에 빠져 있던 것을 더함)
            AuditActions.ADDRESS_SEARCH_SETTINGS_UPDATE, AuditActions.ADDRESS_DB_IMPORT,
            // 공공데이터포털 서비스 키 저장·지우기(business-contract) — 일반 운영(돈이 움직이지 않는 조회 키)
            AuditActions.PUBLIC_DATA_SETTINGS_UPDATE, AuditActions.PUBLIC_DATA_SETTINGS_DELETE,
            // 공공데이터 API 주소 · 사이트 쉬는 날(회사 휴무일 더하기·지우기 · 공휴일 지금 받기) — 일반 운영(돈이 움직이지 않는다 — 이미 정한 기한·굳힌 지급일은 다시 계산하지 않는다)
            AuditActions.PUBLIC_DATA_ENDPOINT_UPDATE, AuditActions.PUBLIC_DATA_ENDPOINT_RESET, AuditActions.SITE_HOLIDAY_CREATE, AuditActions.SITE_HOLIDAY_DELETE,
            AuditActions.SITE_HOLIDAY_SYNC,
            // 주식 페이지 설정·항목·경제 일정(stock-page-contract) — 일반 운영(돈이 움직이지 않는 표시 설정)
            AuditActions.STOCK_SETTINGS_UPDATE, AuditActions.STOCK_ITEM_UPDATE, AuditActions.STOCK_EVENT_CREATE, AuditActions.STOCK_EVENT_UPDATE, AuditActions.STOCK_EVENT_DELETE,
            AuditActions.STOCK_DART_KEY_UPDATE, AuditActions.STOCK_DART_KEY_DELETE, AuditActions.STOCK_CHAT_HIDE,
            AuditActions.STOCK_CHAT_RESTRICT, AuditActions.STOCK_CHAT_UNRESTRICT, AuditActions.STOCK_CHAT_DELETE,
            // 채팅 스티커 상품 · 설정(stock-chat-sticker-contract) — 일반 운영(지금은 무료 — 가격은 읽기 전용)
            AuditActions.STOCK_STICKER_CREATE, AuditActions.STOCK_STICKER_UPDATE, AuditActions.STOCK_STICKER_DELETE, AuditActions.STOCK_STICKER_SETTINGS_UPDATE,
            // AI 상담소·AI 문답 설정 · IROBIT 한 줄 토크 발행·후보 숨김·AI 초안(irobit-talk-contract) — 일반 운영(돈·개인정보가 움직이지 않는 운영 설정·콘텐츠 관리)
            AuditActions.AI_COUNSEL_SETTINGS_UPDATE, AuditActions.AI_QA_SETTINGS_UPDATE,
            AuditActions.IROBIT_TALK_PUBLISH, AuditActions.IROBIT_TALK_CANDIDATE_HIDE, AuditActions.IROBIT_TALK_CANDIDATE_UNHIDE, AuditActions.IROBIT_TALK_AI_DRAFTS,
            AuditActions.IROBIT_TALK_QUESTION_AVATARS_UPDATE,
            // 사업자 신원 심사(business-contract) — 승인·반려·정지·해제·국세청 조회(표에 빠져 있던 것을 더함)
            AuditActions.BUSINESS_APPROVE, AuditActions.BUSINESS_REJECT, AuditActions.BUSINESS_SUSPEND, AuditActions.BUSINESS_UNSUSPEND, AuditActions.BUSINESS_SERVICE_SUSPEND, AuditActions.BUSINESS_SERVICE_RESUME, AuditActions.BUSINESS_NTS_CHECK,
            AuditActions.BUSINESS_NTS_OVERRIDE, AuditActions.BUSINESS_DELETE,
            // 사업자등록증 종이 접수 기록·운영자의 등록증 사본 올리기(biz-doc-intake-contract) — 심사 서류 받기(열람은 BUSINESS_CERT_VIEW 가 개인정보 열람으로 남긴다)
            AuditActions.BUSINESS_PAPER_RECEIVE, AuditActions.BUSINESS_PAPER_HANDLING, AuditActions.BUSINESS_PAPER_DISPOSE, AuditActions.BUSINESS_PAPER_VOID,
            AuditActions.BUSINESS_CERT_UPLOAD,
            // 사업자 신청 건 반려·수동 전환·입금 기한 — 돈이 움직이지 않는 심사 일(biz-application-contract)
            AuditActions.BIZ_APP_REJECT, AuditActions.BIZ_APP_MANUAL_SWITCH, AuditActions.BIZ_APP_DEPOSIT_DEADLINE,
            // 광고주 요청 일시 정지·다시 켜기(운영자 대신 — 돈은 중단이 움직인다, biz-pause-contract)
            AuditActions.BIZ_APP_PAUSE, AuditActions.BIZ_APP_RESUME,
            // 광고 일정표 — 광고주 만들기·긴급 내림(돈은 되돌리기가 움직인다) · 노출 자리 설정
            AuditActions.AD_ADVERTISER_CREATE, AuditActions.AD_TAKEDOWN, AuditActions.AD_PLACEMENT_UPDATE,
            // 통계 수집 설정(site-analytics-contract) — 일반 운영
            AuditActions.STATS_COLLECTION_UPDATE,
            // 광고주 관리(ad-advertiser-contract) — 고치기·보관·보관 풀기·삭제(연락처 값은 남기지 않는다)
            AuditActions.AD_ADVERTISER_UPDATE, AuditActions.AD_ADVERTISER_ARCHIVE, AuditActions.AD_ADVERTISER_UNARCHIVE, AuditActions.AD_ADVERTISER_DELETE,
            // 회원 핫딜 1차 관리(hotdeal-contract 「권한·정책」 — 모두 일반 분류). 운영진 종료의 보상 포인트 이동은 포인트 원장이 기록한다
            AuditActions.HOTDEAL_END, AuditActions.HOTDEAL_REOPEN, AuditActions.HOTDEAL_KEEP, AuditActions.HOTDEAL_DOMAIN_CREATE, AuditActions.HOTDEAL_DOMAIN_UPDATE,
            AuditActions.HOTDEAL_DOMAIN_DELETE, AuditActions.HOTDEAL_SUSPICION_DISMISS, AuditActions.HOTDEAL_SETTINGS_UPDATE,
            AuditActions.HOTDEAL_SITE_AFFILIATE_CREATE, AuditActions.HOTDEAL_SITE_AFFILIATE_UPDATE, AuditActions.HOTDEAL_SITE_AFFILIATE_DELETE,
            // 주소로 핫딜 쓰기(hotdeal-url-draft-contract) — 게시·삭제·설정(버림은 지난 기록), 일반 운영
            AuditActions.HOTDEAL_DRAFT_PUBLISH, AuditActions.HOTDEAL_DRAFT_POST_EDIT, AuditActions.HOTDEAL_DRAFT_DELETE, AuditActions.HOTDEAL_DRAFT_DISCARD, AuditActions.HOTDEAL_DRAFT_SETTINGS_UPDATE);

    private static final Map<String, AuditRetentionClass> TABLE = table();

    private AuditRetention() {
    }

    /** 행위의 보관 분류 — 표에 없으면 일반 운영 */
    public static AuditRetentionClass classify(String action) {
        return action == null ? AuditRetentionClass.GENERAL : TABLE.getOrDefault(action, AuditRetentionClass.GENERAL);
    }

    /** 표에 정해 둔 분류(없으면 비어 있다 — 빠진 행위 찾기용) */
    public static Optional<AuditRetentionClass> declared(String action) {
        return Optional.ofNullable(TABLE.get(action));
    }

    private static Map<String, AuditRetentionClass> table() {
        Map<String, AuditRetentionClass> out = new HashMap<>();
        for (Map.Entry<AuditRetentionClass, Set<String>> group : List.of(Map.entry(AuditRetentionClass.GENERAL, GENERAL),
                Map.entry(AuditRetentionClass.PERSONAL_DATA, PERSONAL_DATA), Map.entry(AuditRetentionClass.MONEY, MONEY))) {
            for (String action : group.getValue()) {
                if (out.put(action, group.getKey()) != null) {
                    throw new IllegalStateException("감사 행위가 보관 분류 둘에 있다: " + action);
                }
            }
        }
        return Map.copyOf(out);
    }
}
