package com.community.permission.entity;

import static com.community.permission.entity.PermissionType.*;
import static com.community.permission.entity.PermissionUnit.*;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 운영자 권한 카탈로그 — <b>코드가 원천</b>이다(서버가 뜰 때 {@code permissions} 표와 맞춘다). 코드는 {@code 영역.행위}(또는 {@code 영역.대상.행위})이고
 * 행위는 {@code read}(조회) · {@code manage}(처리) · {@code settings}(설정) · 그 밖의 동사(민감 조치)다.
 * 목록·분류·{@code featureReady} 는 admin-web 의 {@code util-permission-catalog.ts} {@code PERMISSIONS} 와 같다(서로 어긋나면 화면이 모르는 코드를 받는다).
 *
 * <p>{@code featureReady} 는 그 권한이 하는 일의 화면(기능)이 이미 있는가 — 표시용("기능 준비 중")이고 false 여도 역할에 줄 수 있다.
 * 최고 관리자(루트 계정)는 역할이 아니라 계정의 속성이라 이 목록에 없고, 모든 권한을 가진다.
 */
public enum Permission {

    NOTICE_READ("notice.read", NOTICE, READ, false),
    NOTICE_MANAGE("notice.manage", NOTICE, MANAGE, false),
    NOTICE_SETTINGS("notice.settings", NOTICE, CONFIG, false),
    /** 하이라이트 목록·글 찾기·후보·의견 목록 조회 — docs/features/popular-highlight-contract.md */
    HIGHLIGHT_READ("highlight.read", NOTICE, READ, true),
    /** 하이라이트 만들기·고치기·순서·노출·지우기·대표 이미지 올리기(폼의 토론 칸은 글의 토론을 연다·바꾼다·닫는다) */
    HIGHLIGHT_MANAGE("highlight.manage", NOTICE, MANAGE, true),
    /** IROBIT 한 줄 토크 — 지금 걸린 질문 · 질문 후보 · 지난 질문 조회(docs/features/irobit-talk-contract.md, 하이라이트와 같은 묶음 — V348 이 highlight.read 역할에 준다) */
    IROBIT_TALK_READ("irobit-talk.read", NOTICE, READ, true),
    /** IROBIT 한 줄 토크 — 질문 올리기(운영자 회원 계정 이름) · 후보 숨기기·되살리기 · AI 초안 만들기(V348 이 highlight.manage 역할에 준다) */
    IROBIT_TALK_MANAGE("irobit-talk.manage", NOTICE, MANAGE, true),
    /** 인기글 관리(기간별 순위·뺀 글) 조회, 인기글 설정 조회 */
    POPULAR_READ("popular.read", NOTICE, READ, true),
    /** 인기글에서 빼기·다시 넣기 */
    POPULAR_MANAGE("popular.manage", NOTICE, MANAGE, true),
    /** 인기글 설정(점수식·조건·주 시작 요일) 저장 */
    POPULAR_SETTINGS("popular.settings", NOTICE, CONFIG, true),
    // 권한 분리(2026-11-23 사용자 확정 — docs/domain/operator-permissions.md 「site.* 나누기」): 팝업은 site.* 에서 떼어 공지·주요글 유형에 둔다(V262 가 site.* 역할에 함께 준다)
    /** 팝업 목록 조회(관리자 /content/popups — docs/features/site-popup-contract.md) */
    POPUP_READ("popup.read", NOTICE, READ, true),
    /** 팝업 만들기·고치기·차례·노출·지우기·팝업 그림 올리기 */
    POPUP_MANAGE("popup.manage", NOTICE, MANAGE, true),
    /** 게시글 관리 조회 — 글 목록·글 상세(본문·조치 기록)·게시판 고르기, 글의 찬반 토론 단건·토론 의견 목록·대기 고정 요청(docs/features/post-admin-contract.md·post-debate-contract.md) */
    POST_READ("post.read", POST, READ, true),
    /** 게시글 관리 처리 — 숨기기·숨김 해제·삭제·이동·공지 지정·고정·고정 해제·일괄 숨김/해제, 글의 토론 열기·설정·닫기, 토론 의견 고정·숨김, 의견 고정 요청 승인·거절 */
    POST_MANAGE("post.manage", POST, MANAGE, true),
    /** 지운 글 복구(파기 전) — 회수한 포인트를 되돌린다 */
    POST_RESTORE("post.restore", POST, SENSITIVE, true),
    /** 일괄 삭제({@code post.manage} 와 함께) */
    POST_BULK_DELETE("post.bulk-delete", POST, SENSITIVE, true),
    /** 우수 글 선정·취소(point-board-tier-contract) — 글쓴이에게 그 게시판 등급의 우수 글 포인트(보류 지급)를 준다. 운영자만(게시판 매니저에게 주지 않는다) */
    POST_FEATURE("post.feature", POST, MANAGE, true),
    // AI 회원(docs/features/ai-members-contract.md) — 관리자 /ai-members 네 화면. 글·댓글을 만드는 계정이라 게시글 유형에 둔다
    /** AI 회원 목록·상세·검수 대기함·설정·활동 기록 조회 */
    AI_MEMBER_READ("ai-member.read", POST, READ, true),
    /** AI 회원 만들기·고치기·켜고 끄기 · 대기함 게시·수정 후 게시·버림 · 설정 저장 · 전체 정지 · AI 전용 소모임 지정 */
    AI_MEMBER_MANAGE("ai-member.manage", POST, MANAGE, true),
    /** 제공사 API 키 저장(값은 다시 내려 주지 않는다 — 정책 12) */
    AI_MEMBER_SECRET("ai-member.secret", POST, SENSITIVE, true),
    BOARD_READ("board.read", BOARD, READ, true),
    BOARD_MANAGE("board.manage", BOARD, MANAGE, true),
    BOARD_SETTINGS("board.settings", BOARD, CONFIG, true),
    BOARD_STAFF_MANAGE("board.staff.manage", BOARD, MANAGE, true),
    BOARD_STAFF_LIMIT("board.staff.limit", BOARD, CONFIG, true),
    BOARD_DELETE("board.delete", BOARD, SENSITIVE, true),
    LAYOUT_READ("layout.read", SITE_LAYOUT, READ, true),
    LAYOUT_SETTINGS("layout.settings", SITE_LAYOUT, CONFIG, true),
    /** 관리자 사이트 메뉴 구성 저장 — 모든 운영자의 작업 화면을 바꾸므로 공개 사이트 메뉴 저장({@code layout.settings})과 따로 둔다 */
    ADMIN_MENU_MANAGE("admin-menu.manage", SITE_LAYOUT, CONFIG, true),
    /** 신고 관리 조회 — 사건 목록·요약·상세(대상 원문·신고 당시 스냅샷·신고자·작성자 카드·처리 기록). 상세를 열어도 검토 시작은 {@code report.manage} 가 있을 때만(docs/features/report-admin-contract.md) */
    REPORT_READ("report.read", REPORT, READ, true),
    /** 신고 처리 — 조치(숨기기·삭제·자동 숨김 확정)·무시(허위 표시)·일괄 무시·다시 열기 */
    REPORT_MANAGE("report.manage", REPORT, MANAGE, true),
    /** 제재·이의제기 조회 — 제재 목록·현황(preview)·회원 찾기·이의제기 목록·상세(docs/features/member-sanction-contract.md 정책 3) */
    SANCTION_READ("sanction.read", SANCTION, READ, true),
    /** 경고·기간 정지 부여 · 기간 정지 해제(기능 제한 관리도 이 권한) */
    SANCTION_MANAGE("sanction.manage", SANCTION, MANAGE, true),
    /** 이의제기 인용·기각 */
    APPEAL_MANAGE("appeal.manage", SANCTION, MANAGE, true),
    /** 민감 조치 — 영구 정지 · 단계 건너뛰기 · 영구 정지 해제 */
    SANCTION_BAN("sanction.ban", SANCTION, SENSITIVE, true),
    /**
     * 민감 조치 — 익명 글·댓글 작성자 열람(사유 + 메모 + 감사 ANONYMOUS_AUTHOR_REVEAL + 다른 운영자 알림 — docs/features/anonymous-board-contract.md 정책 10).
     * 역할 기본 묶음에 넣지 않는다(처음에는 최고 관리자만 — 역할에 줄 수 있다). 게시판 매니저(회원 권한 {@code MemberPermission})에는 없다
     */
    ANONYMOUS_AUTHOR_REVEAL("anonymous-author.reveal", SANCTION, SENSITIVE, true),
    /** 스텝 처리 감독 조회 — 모든 게시판의 매니저·스텝 글 숨기기·삭제·댓글 삭제(docs/features/board-staff-action-contract.md 정책 9) */
    KEEPER_ACTION_READ("keeper-action.read", STAFF_AUDIT, READ, true),
    /** 민감 조치 — 스텝 처리 되돌리기(숨김 해제 · 글 복구 · 댓글 복구, 감사 BOARD_STAFF_ACTION_RESTORE) */
    KEEPER_ACTION_RESTORE("keeper-action.restore", STAFF_AUDIT, SENSITIVE, true),
    MEMBER_READ("member.read", MEMBER_VIEW, READ, true),
    MEMBER_PII("member.pii", MEMBER_VIEW, SENSITIVE, true),
    /** 탈퇴 회원 연락용 이메일(분리 보관) 열람 — 사유 + 감사(commerce.md 17-2, 커머스 0-4) */
    MEMBER_WITHDRAWN_CONTACT("member.withdrawn.contact", MEMBER_VIEW, SENSITIVE, true),
    /** 회원 강제 탈퇴·탈퇴 대리 취소(member-withdrawal-contract 「관리자」 — 탈퇴 관리 화면 보기는 {@code member.read}). 기본은 최고 관리자만 */
    MEMBER_WITHDRAW("member.withdraw", MEMBER_VIEW, SENSITIVE, true),
    /** 회원 닉네임 바꾸기(관리자 회원 상세 — 변경권 미적용·오류 등 사연 처리). 형식만 보고 예약어는 보지 않는다, 무료 횟수·변경권은 쓰지 않는다, 감사 MEMBER_NICKNAME_CHANGE */
    MEMBER_NICKNAME("member.nickname", MEMBER_VIEW, MANAGE, true),
    NICKNAME_IMAGE_READ("nickname-image.read", NICKNAME_IMAGE, READ, true),
    NICKNAME_IMAGE_MANAGE("nickname-image.manage", NICKNAME_IMAGE, MANAGE, true),
    GRADE_READ("grade.read", GRADE_POINT, READ, true),
    GRADE_MANAGE("grade.manage", GRADE_POINT, CONFIG, true),
    GRADE_OVERRIDE("grade.override", GRADE_POINT, SENSITIVE, false),
    // 회원 칭호(docs/features/member-title-contract.md 「권한」) — 등급과 섞지 않는 별도 표시, 관리자 /members/titles. 게시판 매니저 심사는 회원 쪽(자기 게시판 칭호만)이라 여기에 없다
    /** 칭호 목록·설정·신청 목록·이달의 작가 후보·주고 뺀 기록·회원 칭호 조회 */
    TITLE_READ("title.read", GRADE_POINT, READ, true),
    /** 칭호 만들기·고치기·작가 칭호 설정·수여·회수·이달의 작가 후보 넣기/빼기 */
    TITLE_MANAGE("title.manage", GRADE_POINT, MANAGE, true),
    /** 칭호 신청 승인·거절 */
    TITLE_REVIEW("title.review", GRADE_POINT, MANAGE, true),
    // 개척자 칭호(docs/features/pioneer-history-contract.md) — 관리자 회원 › 개척자 /members/pioneers
    /** 개척자 설정·게시판별 대상·줄 조회 */
    PIONEER_READ("pioneer.read", GRADE_POINT, READ, true),
    /** 개척자 설정 저장·게시판 대상 켜고 끄기·박탈(감사 PIONEER_DISQUALIFY) */
    PIONEER_MANAGE("pioneer.manage", GRADE_POINT, MANAGE, true),
    POINT_READ("point.read", GRADE_POINT, READ, true),
    POINT_SETTINGS("point.settings", GRADE_POINT, CONFIG, true),
    POINT_ADJUST("point.adjust", GRADE_POINT, SENSITIVE, true),
    /** 문턱({@code point_settings.adjust_large_threshold}, 기본 ±10,000P)을 넘는 수동 조정(최대 ±100,000P) — commerce.md 13-2, 커머스 1-1 에서 기능이 생겼다 */
    POINT_ADJUST_LARGE("point.adjust.large", GRADE_POINT, SENSITIVE, true),
    /** 유상(충전) 포인트 환불 승인 */
    POINT_REFUND_APPROVE("point.refund.approve", GRADE_POINT, SENSITIVE, false),
    /** 고액 충전 포인트 환불(1회 100,000원 이상) */
    POINT_REFUND_LARGE("point.refund.large", GRADE_POINT, SENSITIVE, false),
    /** 포인트 상점 품목·구매 내역·설정 조회(충전 상품은 3단계) — 커머스 1-2 에서 기능이 생겼다(0-5 의 shop.read 를 V86 이 옮겼다) */
    POINTSHOP_READ("pointshop.read", GRADE_POINT, READ, true),
    /** 포인트 상점 품목 만들기·고치기·아바타 묶음 가격·판매·설정 저장 */
    POINTSHOP_MANAGE("pointshop.manage", GRADE_POINT, MANAGE, true),
    /** 포인트 상점 구매 예외 환불(셀프 환불 조건 밖 — 사유·감사 돈 관련 5년) */
    POINTSHOP_REFUND("pointshop.refund", GRADE_POINT, SENSITIVE, true),
    // 로보티콘(docs/features/emoticon-contract.md) — admin-web 카탈로그와 같은 차례·featureReady. 판매(S3)·정산·정산 계좌(S4 — 원문 보기는 정산 화면 안) 세 줄은
    // 그 화면 API 가 생긴 단계에서 켰다(권한 판정은 featureReady 와 상관없이 늘 한다)
    /** 로보티콘 심사·팩·설정 조회(관리자 /robotikon/reviews·packs·settings — S1) */
    EMOTICON_READ("emoticon.read", GRADE_POINT, READ, true),
    /** 로보티콘 심사 승인(가격 단계 고르기)·반려 · 판매 중단·다시 판매 · 판매 중 팩 가격 바꾸기(S2) · 운영 팩 만들기·고치기·그림 올리기 */
    EMOTICON_REVIEW("emoticon.review", GRADE_POINT, MANAGE, true),
    /** 로보티콘 설정 저장(받기 보상 · 하루 상한 · 팩당 개수 · 심사 대기 상한 · 유료 판매 켜기 · 수수료율 · 가격 단계 · 정산일 · 최소 지급액 · 환불 기간) */
    EMOTICON_SETTINGS("emoticon.settings", GRADE_POINT, CONFIG, true),
    /** 로보티콘 판매 내역 조회·운영자 예외 환불(/robotikon/sales — S3 서버 API 가 생겨 켰다, admin-web 카탈로그도 같이 켠다) */
    EMOTICON_SALES("emoticon.sales", GRADE_POINT, SENSITIVE, true),
    /** 로보티콘 작가 정산 조회·확정·보류·지급 기록(/robotikon/settlements — S4 서버 API 가 생겨 켰다, admin-web 카탈로그도 같이 켠다) */
    EMOTICON_SETTLEMENT("emoticon.settlement", GRADE_POINT, SENSITIVE, true),
    /** 로보티콘 작가 정산 계좌 원문 보기(사유 · 감사 EMOTICON_PAYOUT_REVEAL · 10분 뒤 화면이 다시 가린다 — S2 작가 단위 · S4 정산 줄 주소. 정산 화면 API 가 생겨 켰다) */
    EMOTICON_PAYOUT_PII("emoticon.payout.pii", GRADE_POINT, SENSITIVE, true),
    // 보상 이벤트(docs/features/event-admin-contract.md 「권한」) — 로보티콘 다음, 관리자 /reward-events. 1인 고액·일괄 포인트 지급은 point.adjust.large 도 본다(서비스)
    /** 보상 이벤트 목록·상세·대상·추첨 기록·지급 내역·기록 조회 */
    REWARD_EVENT_READ("reward-event.read", GRADE_POINT, READ, true),
    /** 보상 이벤트 만들기·고치기·시작·마감·취소 · 후보 미리 보기 · 당첨자 추가·빼기 · 댓글 추첨 */
    REWARD_EVENT_MANAGE("reward-event.manage", GRADE_POINT, MANAGE, true),
    /** 보상 지급 실행·실패만 다시 지급·회수·직접 전달 완료 — 포인트·아이템이 움직인다(감사 돈 관련 5년) */
    REWARD_EVENT_GRANT("reward-event.grant", GRADE_POINT, SENSITIVE, true),
    DORMANCY_READ("dormancy.read", GRADE_POINT, READ, false),
    DORMANCY_SETTINGS("dormancy.settings", GRADE_POINT, CONFIG, false),
    GROUP_READ("group.read", CLUB, READ, true),
    GROUP_MANAGE("group.manage", CLUB, MANAGE, true),
    GROUP_SETTINGS("group.settings", CLUB, CONFIG, true),
    /** 핫딜 심사(사업자 핫딜 신청 건) 조회 — 04-ia-review S4 */
    HOTDEAL_READ("hotdeal.read", HOTDEAL, READ, true),
    /** 사업자 핫딜 신청 건 심사·승인·반려·수동 전환·계약서·입금 확인·예약 확정·취소 */
    HOTDEAL_MANAGE("hotdeal.manage", HOTDEAL, MANAGE, true),
    /** 회원 핫딜 링크 규칙(차단·제휴·대형몰·쇼핑몰 이름) 편집 — 회원 핫딜 1차(hotdeal-contract) 서버 1단계에서 켰다 */
    HOTDEAL_DOMAIN_MANAGE("hotdeal.domain.manage", HOTDEAL, CONFIG, true),
    COMMERCE_PRODUCT_READ("commerce.product.read", GB_PLAN, READ, true),
    COMMERCE_PRODUCT_MANAGE("commerce.product.manage", GB_PLAN, MANAGE, true),
    COMMERCE_PRODUCT_SETTINGS("commerce.product.settings", GB_PLAN, CONFIG, false),
    COMMERCE_PRODUCT_PRICE("commerce.product.price", GB_PLAN, SENSITIVE, true),
    COMMERCE_STOCK_ADJUST("commerce.stock.adjust", GB_PLAN, SENSITIVE, true),
    COMMERCE_ORDER_READ("commerce.order.read", GB_ORDER, READ, true),
    COMMERCE_ORDER_MANAGE("commerce.order.manage", GB_ORDER, MANAGE, true),
    COMMERCE_REFUND_APPROVE("commerce.refund.approve", GB_ORDER, SENSITIVE, true),
    COMMERCE_ADDRESS_REVEAL("commerce.address.reveal", GB_ORDER, SENSITIVE, true),
    /** 공구 중단(참여자 전원 전액 환불) — commerce.md 13-2, 2b-4 에서 준비됨 */
    COMMERCE_GROUPBUY_CANCEL("commerce.groupbuy.cancel", GB_ORDER, SENSITIVE, true),
    /** 고액 공구 환불(1회 100,000원 이상) */
    COMMERCE_REFUND_LARGE("commerce.refund.large", GB_ORDER, SENSITIVE, true),
    COMMERCE_SETTLEMENT_READ("commerce.settlement.read", GB_SETTLE, READ, false),
    COMMERCE_EXPORT("commerce.export", GB_SETTLE, SENSITIVE, true),
    /** 결제 주문 조회(결제 다섯 화면) — commerce.md 13-2, 2a-3 에서 준비됨 */
    COMMERCE_PAYMENT_READ("commerce.payment.read", GB_SETTLE, READ, true),
    /** 결제 이상·대사 처리(다시 시도·수동 처리 완료·포트원에서 다시 확인·이슈 처리·다시 대사) — 2a-3 에서 준비됨 */
    COMMERCE_RECONCILE_MANAGE("commerce.reconcile.manage", GB_SETTLE, SENSITIVE, true),
    COMMERCE_SETTINGS("commerce.settings", GB_CONFIG, CONFIG, true),
    /** 사업자 심사 조회 — 목록·상세(가린 값만)·처리 기록(docs/features/business-contract.md) */
    BUSINESS_READ("business.read", BIZ_REVIEW, READ, true),
    /** 사업자 심사 처리 — 국세청 다시 조회·승인·반려·정지(진행 건 처리 선택)·사업자등록증 사본 열람(기록) */
    BUSINESS_MANAGE("business.manage", BIZ_REVIEW, MANAGE, true),
    /** 사업자 신원 평문 열람(등록번호·대표자·연락처·이메일·주소) — 사유 필수 · 열람 기록 · 화면은 10분 뒤 가린다(B3) */
    BUSINESS_REVEAL("business.reveal", BIZ_REVIEW, SENSITIVE, true),
    /** 사업자 정지 해제 — 정지로 내려간 진행 중 건을 연장 후 되돌리기 · 환불 유지(B3·H2) */
    BUSINESS_UNSUSPEND("business.unsuspend", BIZ_REVIEW, SENSITIVE, true),
    /** 사업자 삭제 — 사유 5~200자 · 감사. 광고·핫딜 신청 건이 한 줄이라도 있으면 409 {@code BUSINESS_HAS_DEALINGS}(정지·탈퇴로 정리) */
    BUSINESS_DELETE("business.delete", BIZ_REVIEW, SENSITIVE, true),
    DEAL_ORDER_READ("deal-order.read", BIZ_PRODUCT, READ, false),
    DEAL_ORDER_MANAGE("deal-order.manage", BIZ_PRODUCT, MANAGE, false),
    DEAL_ORDER_SETTINGS("deal-order.settings", BIZ_PRODUCT, CONFIG, false),
    /** 사업자 신청 건 환불 승인·거절·수동 송금 완료 표시(biz-application-contract — 이름은 기존 키 재사용) */
    DEAL_ORDER_REFUND("deal-order.refund", BIZ_PRODUCT, SENSITIVE, true),
    /** 광고 심사(사업자 광고 신청 건)·광고 일정표 조회 — 04-ia-review S4 */
    AD_READ("ad.read", AD_PROMO, READ, true),
    /** 사업자 광고 신청 건 심사·승인·반려·수동 전환·계약서·입금 확인·예약 확정·취소(biz-application-contract) */
    AD_MANAGE("ad.manage", AD_PROMO, MANAGE, true),
    PROMO_MANAGE("promo.manage", AD_PROMO, MANAGE, false),
    /** 광고 노출 자리 설정 저장(글 보기 중간 · 날개 배너 · 게시판 목록 한 줄 — `/ads/placements`, 조회는 ad.read) */
    AD_SETTINGS("ad.settings", AD_PROMO, CONFIG, true),
    /** 광고 긴급 내림(광고 일정표 — 사유 필수 · 광고주 메일 선택, ad-contract) */
    AD_TAKEDOWN("ad.takedown", AD_PROMO, SENSITIVE, true),
    /** 긴급 내린 광고 되돌리기 — 보상 「끝 시각 연장」(자리가 비었을 때만) 또는 「일할 환불」(F5) */
    AD_RESTORE("ad.restore", AD_PROMO, SENSITIVE, true),
    /** 계정 없는 광고주의 담당자·연락처·이메일 평문 열람 — 사유 5~200자 · 열람 기록 · 화면은 10분 뒤 가린다(사업자 평문 열람과 같다) */
    AD_CONTACT_REVEAL("ad.contact.reveal", AD_PROMO, SENSITIVE, true),
    // 체험단(docs/features/trial-group-contract.md 「권한」·「구현 결정」 10) — 광고 상품 TRIAL. 역할 부여는 V241 이 광고 권한 가진 운영자 역할에 함께 준다
    /** 체험단 모집 목록·만들기·고치기·뽑기·입고·발송·반납·파손 신고(광고주 대신)·광고주 반송 */
    /** 체험단 보기 — 모집 목록·상세·신청자·사진·설정 조회(권한 분리 2026-11-23, V262 가 trial.manage·trial.review 역할에 함께 준다). 처리는 trial.manage */
    TRIAL_READ("trial.read", AD_PROMO, READ, true),
    TRIAL_MANAGE("trial.manage", AD_PROMO, MANAGE, true),
    /** 체험단 설정(제공형 상한·표시 문구·반납 독촉·사용기 기한 불이익·구매 인증 보너스·사진 보관) */
    TRIAL_SETTINGS("trial.settings", AD_PROMO, CONFIG, true),
    /** 확인할 일 — 구매 인증 승인·거절 · 반납 확인 · 파손 판정 · 협찬 숨김 신고 확인 */
    TRIAL_REVIEW("trial.review", AD_PROMO, MANAGE, true),
    /** 체험단 운영자 주소 평문 열람(점검 결정 D4) — 사유 5~200자 · 열람 기록 · 화면은 10분 뒤 다시 가린다. 역할 부여는 V243(commerce.address.reveal 또는 trial.manage 가진 역할) */
    TRIAL_ADDRESS_REVEAL("trial.address.reveal", AD_PROMO, SENSITIVE, true),
    OPERATOR_READ("operator.read", OPERATOR_ROLE, READ, true),
    ROLE_READ("role.read", OPERATOR_ROLE, READ, true),
    OPERATOR_MANAGE("operator.manage", OPERATOR_ROLE, MANAGE, true),
    ROLE_MANAGE("role.manage", OPERATOR_ROLE, CONFIG, true),
    OPERATOR_LOCK("operator.lock", OPERATOR_ROLE, SENSITIVE, true),
    ROLE_GRANT("role.grant", OPERATOR_ROLE, SENSITIVE, true),
    TEAM_READ("team.read", OPERATOR_ROLE, READ, true),
    TEAM_MANAGE("team.manage", OPERATOR_ROLE, MANAGE, true),
    AUDIT_READ("audit.read", AUDIT_BATCH, READ, true),
    BATCH_READ("batch.read", AUDIT_BATCH, READ, true),
    BATCH_MANAGE("batch.manage", AUDIT_BATCH, MANAGE, true),
    BATCH_RUN("batch.run", AUDIT_BATCH, SENSITIVE, true),
    /** 캐시 관리(`/settings/caches`, docs/features/cache-admin-contract.md) 보기 — 캐시 목록·서버별 상태·갱신 기록 */
    CACHE_READ("cache.read", AUDIT_BATCH, READ, true),
    /** 캐시 TTL 변경 · 켜기/끄기 · 지금 갱신 · 전체 갱신(세션 정리 결정 5 — MANAGE 단계) */
    CACHE_MANAGE("cache.manage", AUDIT_BATCH, MANAGE, true),
    SITE_READ("site.read", SITE_INTEGRATION, READ, true),
    SITE_MANAGE("site.manage", SITE_INTEGRATION, CONFIG, true),
    SITE_SECRET("site.secret", SITE_INTEGRATION, SENSITIVE, true),
    // 아이로빗 역사관(docs/features/pioneer-history-contract.md) — 관리자 사이트 › 역사관 /settings/history
    /** 역사관 기록 조회(숨긴 기록 포함) */
    HISTORY_READ("history.read", SITE_INTEGRATION, READ, true),
    /** 운영 기록 쓰기·정정 덧붙이기·숨기기(감사) */
    HISTORY_MANAGE("history.manage", SITE_INTEGRATION, MANAGE, true),
    // 방문자 통계(docs/features/site-analytics-contract.md) — 권한 분리(2026-11-23)로 site.* 에서 뗐다(V262 가 site.read → analytics.read, site.manage → analytics.settings 로 함께 준다)
    /** 방문자 통계 화면 전부(수집 진단·정보주체 요청 포함) · 대시보드 방문 가젯 · 통계 수집 설정 조회 */
    ANALYTICS_READ("analytics.read", SITE_INTEGRATION, READ, true),
    /** 통계 수집 설정 저장 */
    ANALYTICS_SETTINGS("analytics.settings", SITE_INTEGRATION, CONFIG, true),
    NOTIFICATION_READ("notification.read", SITE_INTEGRATION, READ, true),
    NOTIFICATION_MANAGE("notification.manage", SITE_INTEGRATION, CONFIG, true),
    /** 알림 템플릿(메일·Slack·Mattermost·카카오톡 겉모양)·문구(대상 × 채널 × 언어별 내용)·대상별 선택/규칙 조회 */
    TEMPLATE_READ("template.read", SITE_INTEGRATION, READ, true),
    /** 알림 템플릿·문구 만들기·고치기·지우기, 대상별 선택/규칙 저장, 시험 발송 */
    TEMPLATE_MANAGE("template.manage", SITE_INTEGRATION, CONFIG, true),
    /** 약관(이용약관·개인정보처리방침) 게시본·초안·「보기」 링크 옵션 조회 — docs/features/terms-contract.md */
    TERMS_READ("terms.read", SITE_INTEGRATION, READ, true),
    /** 약관 초안 저장·삭제, 새 버전 게시, 「보기」 링크 옵션 저장 */
    TERMS_MANAGE("terms.manage", SITE_INTEGRATION, CONFIG, true);

    private static final Map<String, Permission> BY_CODE = Arrays.stream(values())
            .collect(Collectors.toUnmodifiableMap(Permission::code, Function.identity()));

    private final String code;
    private final PermissionType type;
    private final PermissionUnit unit;
    private final boolean featureReady;

    Permission(String code, PermissionType type, PermissionUnit unit, boolean featureReady) {
        this.code = code;
        this.type = type;
        this.unit = unit;
        this.featureReady = featureReady;
    }

    /** 화면·DB 와 주고받는 권한 코드({@code 영역.행위}) */
    public String code() {
        return code;
    }

    public PermissionType type() {
        return type;
    }

    public PermissionUnit unit() {
        return unit;
    }

    public boolean featureReady() {
        return featureReady;
    }

    /** 코드로 찾는다. 모르는 코드면 비어 있다 */
    public static Optional<Permission> ofCode(String code) {
        return Optional.ofNullable(BY_CODE.get(code));
    }

    /** 모든 운영자 권한 코드 — 최고 관리자가 받는 목록 */
    public static List<String> allCodes() {
        return Arrays.stream(values()).map(Permission::code).toList();
    }

    /** 짝 조회 권한을 이름·유형으로 정할 수 없는 예외 — 값이 null 이면 짝이 없다(그 화면의 조회가 다른 유형에 있거나, 화면이 쓰기 권한으로 열린다) */
    private static final Map<String, String> READ_OVERRIDES = new java.util.HashMap<>();

    static {
        READ_OVERRIDES.put("commerce.reconcile.manage", "commerce.payment.read"); // 결제·대사 화면(/payments/*)
        READ_OVERRIDES.put("commerce.export", null); // 공구 주문 화면(commerce.order.read — 다른 유형)
        READ_OVERRIDES.put("commerce.settings", null); // 공구 설정 화면은 commerce.settings 로 열린다
    }

    /**
     * 이 권한을 쓰는 화면에 들어가려면 필요한 같은 유형의 조회 권한 — 처리·설정·민감 조치만 가진 역할은 메뉴가 안 보여 그 화면에 못 들어가므로,
     * 역할 권한을 저장할 때 함께 채운다(2026-11-16 사용자 결정 「쓰기 고르면 읽기 자동 체크」). 규칙: ① 예외 표 ② 코드 앞부분 + {@code .read}
     * ({@code board.staff.manage} → {@code board.read}) ③ 같은 유형의 조회 권한이 하나뿐이면 그것. 조회 권한 자신이거나 찾지 못하면 비어 있다.
     * admin-web {@code UtilPermissionCatalog.requiredRead} 와 같은 규칙이다.
     */
    public Optional<Permission> requiredRead() {
        if (unit == READ) {
            return Optional.empty();
        }
        if (READ_OVERRIDES.containsKey(code)) {
            return Optional.ofNullable(READ_OVERRIDES.get(code)).flatMap(Permission::ofCode);
        }
        String[] parts = code.split("\\.");
        for (int i = parts.length - 1; i >= 1; i--) {
            Optional<Permission> read = ofCode(String.join(".", Arrays.copyOfRange(parts, 0, i)) + ".read");
            if (read.isPresent() && read.get().type == type) {
                return read;
            }
        }
        List<Permission> reads = Arrays.stream(values()).filter(p -> p.type == type && p.unit == READ).toList();
        return reads.size() == 1 ? Optional.of(reads.get(0)) : Optional.empty();
    }

    /** 세부 유형의 운영자 역할이 고를 수 있는 권한 후보 — 그 유형에 속한 권한 전부. 종합 관리 유형은 유형 제한 없이 모든 권한이다 */
    public static List<Permission> candidatesOf(PermissionType type) {
        if (type.isGeneral()) {
            return List.of(values());
        }
        return Arrays.stream(values()).filter(p -> p.type == type).toList();
    }
}
