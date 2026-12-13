package com.community.batch.core;

import com.community.batch.entity.BatchSource;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 배치 카탈로그 — <b>배치 정의의 원천은 코드</b>다(권한 카탈로그와 같은 방식). 두 종류가 한 목록에 있다.
 *
 * <ul>
 *   <li>{@link BatchSource#JAVA} — 서버가 뜰 때 {@code batch_jobs} 표와 맞춘다(없는 배치만 기본값으로 넣는다). 새 배치는 <b>① 여기에 한 줄 ② {@code BatchJob} 구현 하나(빈)
 *       ③ 메시지 번들 두 곳에 이름·설명</b>으로 더한다. 카탈로그와 구현이 짝이 맞지 않으면 서버가 뜨지 않는다({@code BatchRegistry}). cron 은 Spring 6칸 식(초 분 시 일 월 요일),
 *       시간대는 {@code irobit.batch.zone}(Asia/Seoul)이다.</li>
 *   <li>{@link BatchSource#POSTGRESQL} — DB 의 저장 프로시저를 pg_cron 이 부른다. 새 배치는 <b>① 여기에 한 줄(이름·분류) ② 반복 마이그레이션
 *       {@code R__batch_<번호>_<이름>.sql}(프로시저 {@code batch_<키의 하이픈을 밑줄로>} 정의 + {@code batch_define} 로 기본 cron 등록) ③ 메시지 번들 두 곳</b>이다.
 *       사용 여부·현재 cron 은 pg_cron({@code cron.job})이 원천이고, 기본 cron 은 마이그레이션이 {@code batch_db_jobs} 에 둔다 — 그래서 여기에는 cron 이 없다.
 *       카탈로그에는 있는데 DB 에 정의·cron 이 없으면 목록에 「등록되지 않음」으로 보인다.</li>
 * </ul>
 * 키({@link #key()})는 한 번 정하면 바꾸지 않는다 — 설정 행·실행 로그·화면이 이 값으로 배치를 가리킨다. 이름·설명의 문구는 {@code batch.job.<키>.name} ·
 * {@code batch.job.<키>.desc} 번들 키다. Java 배치의 단계·파라미터 이름은 {@code batch.job.<키>.step.<단계>} · {@code batch.job.<키>.param.<이름>}(+ {@code .help}) 이고
 * 없으면 공통 이름({@code batch.step.<단계>})이나 키 그대로 보인다. 실행 요청·재실행·단계·건별 실패는 {@code BatchRunner}·{@code BatchRequestExecutor} 가 맡는다.
 */
public enum BatchCatalog implements BatchDefinition {

    /**
     * 가입 일수 조건 등급 승급 — <b>DB 배치</b>, 기본 매일 04:30 KST(정책 문서 미확정 11 의 가정, 기본 cron 은 {@code R__batch_15_grade_promotion.sql} 이 가진다). 예전에는 Java 배치였다(키를 이어 쓴다).
     * 같은 판정이 Java({@code GradePromotionService.promoteAll} — 등급 저장 직후 소급 승급)에도 있다 — 한쪽을 고치면 다른 쪽도 고친다. <b>업무 배치</b>라 pg_cron 이 없으면 승급이 멈춘다({@link #isBusinessCritical}).
     */
    GRADE_PROMOTION("grade-promotion", BatchCategory.MEMBER, BatchSource.POSTGRESQL, null, true),

    /** 만료된 이메일 인증·비밀번호 재설정 토큰 삭제 — DB 배치, 기본 매일 03:00 KST */
    AUTH_TOKEN_CLEANUP("auth-token-cleanup", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /** 오래된 로그인 실패 기록 삭제(공개·관리자) — DB 배치, 기본 매일 03:10 KST */
    LOGIN_ATTEMPT_CLEANUP("login-attempt-cleanup", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /** 만료·수락된 운영자 초대 삭제 — DB 배치, 기본 매일 03:20 KST */
    OPERATOR_INVITATION_CLEANUP("operator-invitation-cleanup", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /** 보관 분류별 기간(일반 1년 · 개인정보 열람 2년 · 돈 관련 5년, 하한 있음 — commerce.md 13-4)이 지난 감사 로그 삭제 — DB 배치, 기본 매일 03:30 KST */
    AUDIT_LOG_RETENTION("audit-log-retention", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /** 보관 기간(기본 90일)이 지난 배치 실행 로그 삭제 — DB 배치, 기본 매일 03:40 KST. 예전에는 Java 배치였다(키를 이어 쓴다) */
    BATCH_LOG_CLEANUP("batch-log-cleanup", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /** 관리자 알림 정리(읽은 지 30일 · 안 읽은 채 90일 · 운영자당 500건 초과) — DB 배치, 기본 매일 03:50 KST. 보관 값은 {@code batch_params} (docs/features/notification-contract.md) */
    NOTIFICATION_CLEANUP("notification-cleanup", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 회원 알림 정리(탈퇴 회원의 알림 · 읽은 지 30일 · 만든 지 보관 일수(게시판 기본 설정 「알림」, 기본 90일) · 회원당 500건 초과) — DB 배치, 기본 매일 04:00 KST
     * ({@code R__batch_20_member_notification_cleanup.sql}, docs/features/member-notification-contract.md).
     */
    MEMBER_NOTIFICATION_CLEANUP("member-notification-cleanup", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 관리자 2차 인증 기록 정리(기간이 끝난 신뢰 기기 · 10분 안에 끝내지 않은 OTP 등록 중 비밀키) — DB 배치, 기본 매일 04:10 KST.
     * 표가 admin 스트림(V3)이라 프로시저도 admin 스트림의 {@code R__batch_30_admin_mfa_cleanup.sql} 에 있다(docs/features/commerce-foundation-contract.md 「0-3」).
     */
    ADMIN_MFA_CLEANUP("admin-mfa-cleanup", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 글 표(posts) 월 조각 유지 — DB 배치, 기본 매일 00:20 KST({@code R__batch_17_board_post_partitions.sql}). 지난달~6개월 뒤 조각이 없으면 만든다.
     * 앱이 뜰 때도 같은 함수를 부르므로({@code BoardPartitionBootstrap}) pg_cron 이 없어도 서버를 다시 띄우면 채워진다 — 그래서 정리(SYSTEM) 분류로 둔다.
     */
    BOARD_POST_PARTITIONS("board-post-partitions", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 게시판 개인정보 보유기간 적용(작성 IP·비회원 정보·삭제된 원문) — DB 배치, 기본 매일 03:30 KST({@code R__batch_18_board_privacy_retention.sql}).
     * 설정은 관리자 화면(board_privacy_settings)이 원천이고 전체 스위치가 꺼져 있으면 SKIP. 관리자 화면의 축별 「지금 실행」도 같은 DB 함수를 부른다.
     */
    BOARD_PRIVACY_RETENTION("board-privacy-retention", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 공개 게시판 글 정리 — DB 배치, 기본 매일 00:40 KST({@code R__batch_19_board_post_upkeep.sql}). 예약 삭제 시각이 지난 글의 삭제 확정 + 조회수 중복 방지 기록 정리.
     * 공개 서버는 시각이 지난 예약 삭제 글을 이미 지운 글로 보고 거르므로 늦게 돌아도 화면은 같다 — 그래서 정리(SYSTEM) 분류로 둔다.
     */
    BOARD_POST_UPKEEP("board-post-upkeep", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /** 24시간이 지난 멱등 키(idempotency_requests) 삭제 — DB 배치, 기본 매일 04:20 KST({@code R__batch_25_idempotency_request_cleanup.sql}, commerce-foundation-contract 「0-5」) */
    IDEMPOTENCY_REQUEST_CLEANUP("idempotency-request-cleanup", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /** 요청 속도 카운터(request_rate_counters)의 지난 1분 창 삭제 — DB 배치, 기본 <b>매시</b> 05분 KST({@code R__batch_26_request_rate_counter_cleanup.sql}) */
    REQUEST_RATE_COUNTER_CLEANUP("request-rate-counter-cleanup", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /** 끝난 지 보관 기간(기본 365일)이 지난 커머스 메일 대기열 줄 삭제 — DB 배치, 기본 매일 04:40 KST({@code R__batch_27_mail_outbox_cleanup.sql}) */
    MAIL_OUTBOX_CLEANUP("mail-outbox-cleanup", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),
    /**
     * 인기글 기간 탭(실시간·어제·이번 주) 순위 계산 — DB 배치, 기본 5분마다({@code R__batch_24_popular_rank.sql}). 순위 스냅샷({@code post_rank_snapshots})을 기간마다 통째로 바꿔 쓰고
     * 공개 서버({@code GET /api/home/popular})가 읽는다. <b>업무 배치</b>(분류 MEMBER)라 pg_cron 이 없으면 순위가 계산되지 않는다({@link #isBusinessCritical} — 기동 WARN).
     */
    POPULAR_RANK("popular-rank", BatchCategory.MEMBER, BatchSource.POSTGRESQL, null, true),

    /**
     * 회원 제재 만료 — 끝난 기간 정지를 끝내고(ENDED) 다른 진행 중 정지가 없는 회원을 정상(ACTIVE)으로, 어긋난 상태(막혔는데 진행 중 정지가 없음)도 바로잡는다. DB 배치, 기본 1분마다
     * ({@code R__batch_39_sanction_expire.sql}, docs/features/member-sanction-contract.md 정책 7). <b>업무 배치</b>(분류 MEMBER) — pg_cron 이 없으면 기동 WARN.
     * 회원이 로그인 정보·내 제재를 읽을 때도 지난 정지를 먼저 끝낸다({@code MemberSanctionService#settle} — 같은 판정의 Java 쪽).
     */
    SANCTION_EXPIRE("sanction-expire", BatchCategory.MEMBER, BatchSource.POSTGRESQL, null, true),

    /**
     * 게시판 제재 만료 — 끝난 쓰기 제한을 ENDED 로 정리하고 지난 매니저·스텝 하루 사용량을 지운다. DB 배치, 기본 1분마다
     * ({@code R__batch_40_board_sanction_expire.sql}, docs/features/board-sanction-contract.md). <b>업무 배치</b>(분류 MEMBER) — pg_cron 이 없으면 기동 WARN.
     * 쓰기 막힘·목록은 읽을 때 {@code ends_at > 지금} 으로 판정하므로 크론이 늦어도 동작은 같다({@code BoardSanctionStore#endDue} — 같은 판정의 Java 쪽).
     */
    BOARD_SANCTION_EXPIRE("board-sanction-expire", BatchCategory.MEMBER, BatchSource.POSTGRESQL, null, true),

    /**
     * 탈퇴 대비·본인인증 개인정보 정리(기간이 끝난 재가입 제한 해시 · 파기 예정일이 지난 탈퇴 회원 연락처 · 30일 지난 본인인증 시도) — DB 배치, 기본 매일 04:25 KST
     * ({@code R__batch_28_member_privacy_retention.sql}, docs/features/commerce-foundation-contract.md 「0-4」).
     */
    MEMBER_PRIVACY_RETENTION("member-privacy-retention", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 데이터 키 교체 — 예전 데이터 키로 잠긴 개인정보 칸을 지금 키로 다시 암호화한다(Java 배치 {@code DataKeyRotationJob}, 칸마다 한 단계, docs/features/commerce-foundation-contract.md 「0-1」·「0-4」).
     * 키를 바꾼 뒤 수동으로 「지금 실행」하는 배치라 <b>예약은 기본 꺼짐</b>(켜면 매일 05:00).
     */
    DATA_KEY_ROTATION("data-key-rotation", BatchCategory.SYSTEM, BatchSource.JAVA, "0 0 5 * * *", false),

    /**
     * 탈퇴 예약 자동 완료 — 탈퇴 진행 중(WITHDRAWING) 회원의 남은 일(주문·환불·광고 등)이 모두 끝났으면 익명화해 완료하고, 신청 뒤 10일(설정값)이 지나도 남아 있으면 진행 상태 메일을 한 번
     * 보낸다(Java 배치 {@code WithdrawalAutoCompleteJob}, 30분마다 — docs/features/member-withdrawal-contract.md, commerce.md 17-1).
     */
    MEMBER_WITHDRAWAL_COMPLETE("member-withdrawal-complete", BatchCategory.MEMBER, BatchSource.JAVA, "0 */30 * * * *", true),

    /**
     * 탈퇴 회원 개인정보 뒷정리 — 탈퇴 회원 글·댓글의 접속 IP(작성 90일 지난 것) · 탈퇴·반려 사업자 신원의 암호문·등록증 사본(90일 지난 것) 파기 — DB 배치, 기본 매일 04:30 KST
     * ({@code R__batch_36_member_withdrawal_cleanup.sql}, docs/plans/member-withdrawal/00-analysis.md 4절).
     */
    MEMBER_WITHDRAWAL_CLEANUP("member-withdrawal-cleanup", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 탈퇴한 로보티콘 작가의 정산 정보(계좌·예금주·사업자 번호 암호문) 파기 — 그 작가의 정산이 모두 끝나고(남은 예정·확정·보류·넘긴 금액 없음) 30일(설정값) 지난 줄. 정산 기록은 남긴다.
     * DB 배치, 기본 매일 04:35 KST({@code R__batch_41_emoticon_payout_account_cleanup.sql} — 가번호, docs/features/emoticon-contract.md 「후속 결정 반영(2026-11-05)」 5).
     */
    EMOTICON_PAYOUT_ACCOUNT_CLEANUP("emoticon-payout-account-cleanup", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 캐시 관리 기록 정리 — 갱신 기록 90일 · 설정 변경 이력 365일(설정값)이 지난 줄과 7일 넘게 보고가 없는 서버의 상태 줄 삭제(캐시 설정은 그대로). DB 배치, 기본 매일 03:25 KST
     * ({@code R__batch_42_cache_log_cleanup.sql}, docs/features/cache-admin-contract.md).
     */
    CACHE_LOG_CLEANUP("cache-log-cleanup", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 알림 발송 실패 기록({@code notification_send_failures}, V133) 정리 — 30일 지난 줄 삭제(일별 합은 그대로). DB 배치, 기본 매일 04:20 KST
     * ({@code R__batch_37_notification_send_failure_cleanup.sql}, site-analytics-contract 「주기 작업」)
     */
    NOTIFICATION_SEND_FAILURE_CLEANUP("notification-send-failure-cleanup", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 게시판 활동 일별 집계({@code board_activity_daily}·{@code site_activity_daily}, V133) — 오늘·어제를 원천에서 다시 센다(설정 「게시판 활동 집계」가 꺼지면 SKIP). DB 배치, 기본 10분마다
     * ({@code R__batch_38_board_activity_daily.sql}, site-analytics-contract 「주기 작업」)
     */
    BOARD_ACTIVITY_DAILY("board-activity-daily", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 방문 원본({@code analytics_page_views}) 월 조각 만들기(원본 기록이 켜졌을 때) + 보관 개월 수(이번 달 포함, 기본 2)가 지난 달 조각 통째로 지우기. DB 배치(analytics 스트림),
     * 기본 매일 00:25 KST({@code R__analytics_10_page_view_partitions.sql}, site-analytics-contract 「주기 작업」·「3단계 결정 ①」)
     */
    ANALYTICS_PAGE_VIEW_PARTITIONS("analytics-page-view-partitions", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 방문자 「그 날 셌다」 표시({@code analytics_visit_marks} — analytics V6 부터 하루 파티션) — 어제~모레 조각 만들기 + 어제보다 앞선 조각 DROP(오늘·어제만 남긴다).
     * DB 배치(analytics 스트림), 기본 매일 00:35 KST({@code R__analytics_11_visit_mark_cleanup.sql}, 「3단계 결정 ⑥」). 키는 1단계 정리 배치를 이어 쓴다
     */
    ANALYTICS_VISIT_MARK_CLEANUP("analytics-visit-mark-cleanup", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 방문 집계 월별 합치기 + 13개월 정리 — 끝난 달의 일별·시간별 집계를 월별 표(analytics V7)에 덮어써 합치고(매달 1·2일, 빠진 달은 따라잡기), 「이번 달 + 지난 12개월」보다 오래된
     * 일별·시간별 줄을 지운다(합친 달만). DB 배치(analytics 스트림), 기본 매일 00:30 KST — 할 일이 없는 날은 SKIP({@code R__analytics_15_monthly_rollup.sql}, 「3단계 결정 ③」)
     */
    ANALYTICS_MONTHLY_ROLLUP("analytics-monthly-rollup", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 주·월 순방문자 표시(analytics V8 — 방문자·회원 × 주·달, 기간 파티션) — 이번·다음 주와 이번·다음 달 조각 만들기 + 기간이 끝나고 3일 지난 조각 DROP(끝난 기간은 숫자 표만 남긴다).
     * DB 배치(analytics 스트림), 기본 매일 00:55 KST — 할 일이 없는 날은 SKIP({@code R__analytics_16_period_mark_partitions.sql}, 「3단계 결정 ④⑥」)
     */
    ANALYTICS_PERIOD_MARK_PARTITIONS("analytics-period-mark-partitions", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /** 「지금 접속」 표({@code analytics_visit_active}) 정리 — 10분 넘게 신호 없는 줄 삭제. DB 배치(analytics 스트림), 기본 10분마다({@code R__analytics_12_visit_active_cleanup.sql}) */
    ANALYTICS_VISIT_ACTIVE_CLEANUP("analytics-visit-active-cleanup", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 방문 기록 삭제 요청({@code analytics_forget_requests}, analytics V4) 처리 — 대기 요청의 방문자 해시로 원본·「그 날 셌다」 표시·지금 접속 줄을 지우고 해시를 비운다(합산 표는 남김).
     * DB 배치(analytics 스트림), 기본 5분마다({@code R__analytics_13_forget_requests.sql}, site-analytics-contract 「2단계」)
     */
    ANALYTICS_FORGET_REQUESTS("analytics-forget-requests", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 방문 수집 진단 기록·처리 끝난 삭제 요청 정리 — 기록 실패·서버별 시간 기록·멈춘 서버 7일, 처리 끝난 삭제 요청 1년. DB 배치(analytics 스트림), 기본 매일 00:45 KST
     * ({@code R__analytics_14_log_cleanup.sql}, site-analytics-contract 「2단계」)
     */
    ANALYTICS_LOG_CLEANUP("analytics-log-cleanup", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /** 올리기만 하고 어디에도 지정하지 않은 채 오래된 파일(files.status = PENDING) 삭제 — Java 배치(저장소 파일을 지우므로 DB 만으로 끝나지 않는다), 하루 한 번(새벽 03:45). 기준 시간은 {@code irobit.media.orphan-retention-hours} */
    FILE_ORPHAN_CLEANUP("file-orphan-cleanup", BatchCategory.SYSTEM, BatchSource.JAVA, "0 45 3 * * *", true),

    /**
     * 내 짤 정리 — 지운 글·댓글의 짤 쓰임 줄, 보관함 줄도 쓰임도 없이 하루가 지난 짤 파일(저장소·장부), 2일 지난 올리기 속도 기록을 지운다(Java 배치 {@code JjalCleanupJob} —
     * 저장소 파일을 지우므로 DB 배치가 아니다, my-jjal-contract 정책 4). 하루 한 번(새벽 03:55). 내려간 짤 파일은 지우지 않는다
     */
    JJAL_CLEANUP("jjal-cleanup", BatchCategory.SYSTEM, BatchSource.JAVA, "0 55 3 * * *", true),

    /**
     * 짤 저장 위치 맞추기 — 내려간 짤을 비공개 위치로, 다시 보일 짤(임시조치 끝 포함)을 새 무작위 공개 키로, 불법촬영물로 확정한 짤 파일은 지운다(Java 배치 {@code JjalStorageSyncJob} —
     * 업무가 커밋 뒤 바로 옮기고 이 배치는 놓친 것·시각이 지나 바뀐 것을 맞춘다). 10분마다
     */
    JJAL_STORAGE_SYNC("jjal-storage-sync", BatchCategory.SYSTEM, BatchSource.JAVA, "0 */10 * * * *", true),

    /**
     * 글 이미지 썸네일 만들기 — 이미 올라간(쓰는 중) 글 이미지·대표 썸네일 그림 중 목록 썸네일이 없는 것을 id 순으로 만든다(Java 배치 {@code PostImageThumbnailBackfillJob} —
     * 그림을 디코딩하므로 DB 배치가 아니다, docs/features/list-thumbnail-contract.md). 사람이 적은 시간에 「지금 실행」하는 배치라 <b>예약은 기본 꺼짐</b>(켜면 매일 04:15).
     */
    POST_IMAGE_THUMBNAIL_BACKFILL("post-image-thumbnail-backfill", BatchCategory.SYSTEM, BatchSource.JAVA, "0 15 4 * * *", false),

    /**
     * 쪽지 1년 보관 정리 — DB 배치, 기본 매일 04:25 KST({@code R__batch_21_dm_retention.sql}, docs/features/member-social-contract.md 「쪽지」). 마지막 쪽지가 1년보다 오래된 대화는 통째로,
     * 남는 대화는 1년 지난 쪽지만 지운다. 신고된 대화의 보관은 신고 대상에 쪽지가 생길 때 더한다.
     */
    DM_RETENTION("dm-retention", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 포인트 소멸 — 소멸일이 지난 무상 묶음 전부를 {@code PointService#expireLot} 로 소멸(Java 배치 {@code PointExpireJob}, 덩어리·체크포인트·「실패 지점부터 다시」, commerce.md 15-5).
     * 기본 매일 00:10 KST. 회원 포인트가 바뀌는 업무라 분류는 회원(MEMBER).
     */
    POINT_EXPIRE("point-expire", BatchCategory.MEMBER, BatchSource.JAVA, "0 10 0 * * *", true),

    /**
     * 포인트 소멸 예정 알림 — 소멸일이 {@code point_settings.expiry_notice_days}(기본 30일) 안인 무상 묶음이 있는 회원에게 회원 알림 {@code POINTS_EXPIRING} 한 건(Java 배치
     * {@code PointExpiryNoticeJob}, commerce.md 14). 낮에 받게 기본 매일 11:00 KST. 분류는 회원(MEMBER).
     */
    POINT_EXPIRY_NOTICE("point-expiry-notice", BatchCategory.MEMBER, BatchSource.JAVA, "0 0 11 * * *", true),

    /**
     * 포인트 불변식 검사(읽기만) — 회원별·종류별 원장 합 = 잔액 = 남은 묶음 합, 묶음 추적 뒤 원장 줄의 묶음 반영 합 = delta(commerce.md 5-5). 어긋나면 FAIL 로 끝나 기존 배치 실패 알림이
     * 알린다. DB 배치, 기본 매일 05:30 KST({@code R__batch_29_point_invariant_check.sql}). 고치지 않고 알리기만 하므로 정리(SYSTEM) 분류.
     */
    POINT_INVARIANT_CHECK("point-invariant-check", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 포인트 보류 확정 — 보류 시간이 지난 추천 문턱 보너스·우수 글 보상({@code point_pending_grants} PENDING)을 {@code SKIP LOCKED} 로 하나씩 잠가 {@code PointService#releaseHeld} 로
     * 지급하거나(대상이 사라짐·숨김·선정 취소·회원 비정상·동결이면) 취소한다(Java 배치 {@code PointPendingReleaseJob}, point-board-tier-contract 「보류 확정 방식」). 지급이 묶음·미회수 상계·
     * 경험치·등급 승급으로 이어지는 자바 로직이라 pg_cron 이 아니라 관리자 서버 배치다. 기본 5분마다. 회원 포인트가 바뀌는 업무라 분류는 회원(MEMBER).
     */
    POINT_PENDING_RELEASE("point-pending-release", BatchCategory.MEMBER, BatchSource.JAVA, "0 */5 * * * *", true),

    /**
     * 인기글 보상 — 전날(한국 시간) 인기글 상위 {@code popularRewardTopN} 개 글쓴이에게 {@code popularRewardPoints}(원장 {@code POPULAR}, 대상 글 — 원장 유일). 순위는 인기글 「어제」 탭과
     * 같은 기준(DB 함수 {@code popular_rank_candidates})이고 날짜마다 뽑은 목록을 남겨 다시 돌려도 한 번만 준다(Java 배치 {@code PointPopularRewardJob}). 기본 매일 00:00 KST.
     * 정책 둘 중 0 이면 꺼짐. 분류는 회원(MEMBER).
     */
    POINT_POPULAR_REWARD("point-popular-reward", BatchCategory.MEMBER, BatchSource.JAVA, "0 0 0 * * *", true),

    /**
     * 미확정(READY) 결제 정리 — 유효 시각 + 여유 시간({@code batch_params} {@code grace_minutes}, 기본 10분)이 지난 READY 를 포트원에 조회해 결제됐으면 확정 코드로, 아니면 EXPIRED
     * (Java 배치 {@code PaymentReadyCleanupJob}, commerce.md 8-2 의 7·15-5, docs/features/commerce-payment-contract.md). 기본 10분마다. 결제가 확정되는 업무라 분류는 회원(MEMBER).
     */
    PAYMENT_READY_CLEANUP("payment-ready-cleanup", BatchCategory.MEMBER, BatchSource.JAVA, "0 */10 * * * *", true),

    /**
     * PG 대사 — 아직 끝나지 않은 날(처음 결제가 생긴 날 ~ 어제, KST)마다 포트원 다건 조회와 우리 결제 주문을 맞춰 불일치 5종을 이슈로 남긴다(자동 보정 없음 — Java 배치
     * {@code PaymentReconciliationJob}, 파라미터 {@code day} 로 그 날만 다시, commerce.md 16-1·15-5, docs/features/commerce-payment-contract.md 결정 16). 기본 매일 04:50 KST.
     * 돈을 움직이지 않고 알리기만 하므로 정리(SYSTEM) 분류(포인트 불변식 검사와 같다).
     */
    PAYMENT_RECONCILIATION("payment-reconciliation", BatchCategory.SYSTEM, BatchSource.JAVA, "0 50 4 * * *", true),

    /** 받은 지 보관 기간(기본 90일)이 지난 결제 웹훅 수신 기록 삭제 — DB 배치, 기본 매일 04:45 KST({@code R__batch_31_payment_webhook_log_cleanup.sql}, commerce.md 8-1·15-5) */
    PAYMENT_WEBHOOK_LOG_CLEANUP("payment-webhook-log-cleanup", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 공구 개인정보 보관 정리 — 배송지(배송완료·취소 뒤 180일, 만료 주문 30일 — 공구 설정) · 다음 판이 생긴 지 180일 지난 수정 이력 · 끝난 지 3년 지난 요청의 회원 사유 글·사진.
     * DB 배치, 기본 매일 04:35 KST({@code R__batch_32_groupbuy_privacy_cleanup.sql}, commerce.md 10-9, 공구 계약 결정 34)
     */
    GROUPBUY_PRIVACY_CLEANUP("groupbuy-privacy-cleanup", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 공개 광고 하루 1번 판정 표({@code ad_view_marks} — V194 부터 한국 날짜 하루 파티션) 조각 유지 — 오늘·내일·모레 조각을 미리 만들고 한국 날짜가 보관 일수(기본 2 — 오늘·어제를
     * 남김)를 넘긴 조각을 통째로 DROP(집계는 그대로). DB 배치, 기본 매일 04:15 KST
     * ({@code R__batch_33_ad_view_mark_cleanup.sql}, ad-contract 「공개 노출 목업」 확정 2026-11-01, site-analytics-contract 3단계 결정 ⑥ 2026-11-11)
     */
    AD_VIEW_MARK_CLEANUP("ad-view-mark-cleanup", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 사업자 국세청 진위확인 하루 횟수 표({@code business_nts_daily_counts}, V126) 정리 — 한국 날짜가 보관 일수(기본 2 — 오늘·어제를 남김)를 넘긴 줄 삭제. DB 배치, 기본 매일 04:55 KST
     * ({@code R__batch_34_business_nts_count_cleanup.sql}, business-contract 「국세청 진위확인 · 공공데이터 설정」 2026-11-02)
     */
    BUSINESS_NTS_COUNT_CLEANUP("business-nts-count-cleanup", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 직접 등록 광고주({@code ad_advertisers}, V131)의 연락처 파기 — 진행 중·예약된 광고가 없고 마지막 광고 끝(건이 없으면 보관 시각, 그것도 없으면 만든 시각) + 보관 연수(기본 5년)가
     * 지나면 보관 처리 여부와 상관없이 담당자·연락처·이메일 암호문·가린 값을 비우고 {@code contact_purged_at} 을 찍는다(2026-11-24 넓힘). DB 배치, 기본 매일 04:10 KST
     * ({@code R__batch_35_ad_advertiser_contact_purge.sql}, ad-advertiser-contract 규칙 9)
     */
    AD_ADVERTISER_CONTACT_PURGE("ad-advertiser-contact-purge", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 반려·탈퇴한 사업자 신원 기록 삭제·익명화 — 그 상태가 된 지 보관 연수(기본 5년)가 지난 신원과 등록증 사본·국세청 조회·처리·열람 기록·서비스 권한·등록증 종이 접수 기록. 신청 건(거래 기록)이
     * 가리키는 신원은 그 건들도 끝나고 같은 기간이 지나면 줄을 남기고 상호·끝 4자리·개업일을 지워 익명화한다(V265 anonymized_at). DB 배치, 기본 매일 05:00 KST
     * ({@code R__batch_45_business_profile_purge.sql}, 2026-11-24 사용자·메인 세션 결정)
     */
    BUSINESS_PROFILE_PURGE("business-profile-purge", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 광고·사업자 핫딜 신청 건의 계약서 사본 내용·입금자명·불일치 사유·환불 송금 메모 파기 — 게재가 끝난 날(환불·입금 확인이 더 늦으면 그때)부터 보관 연수(기본 5년) 뒤, 건에 붙지 않은 사본은
     * 올린 지 같은 기간 뒤. 입금액·입금일·신청 건은 남긴다.
     * DB 배치, 기본 매일 05:05 KST({@code R__batch_46_biz_payment_record_purge.sql}, 2026-11-24 사용자 결정)
     */
    BIZ_PAYMENT_RECORD_PURGE("biz-payment-record-purge", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 공동구매 거래 기록의 개인 칸 파기 — 끝난 주문의 마지막 거래 시각 + 보관 연수(기본 5년) 뒤 배송지·현금영수증 번호·운영 메모와 송장 번호·거절 메모·PG 영수증 주소를 비우고
     * {@code privacy_purged_at} 을 찍는다. 주문 번호·금액·
     * 상품·상태·날짜는 남긴다. DB 배치, 기본 매일 05:10 KST({@code R__batch_47_commerce_record_privacy_purge.sql}, commerce.md 17-3, 2026-11-24 사용자 결정)
     */
    COMMERCE_RECORD_PRIVACY_PURGE("commerce-record-privacy-purge", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 사업자 신청 건 결제 기한 만료 — 결제 기한이 지난 결제 대기 전부를 열린 결제부터 닫고 EXPIRED(자리 반납) + 사업자 알림(Java 배치 {@code BizPaymentExpireJob},
     * biz-application-contract 「기한」·F2). 기본 10분마다. 자리·돈이 걸린 업무라 분류는 회원(MEMBER).
     */
    BIZ_PAYMENT_EXPIRE("biz-payment-expire", BatchCategory.MEMBER, BatchSource.JAVA, "0 */10 * * * *", true),

    /** 사업자 신청 건 결제 기한 임박 알림(24시간 전 한 번 — F9, Java 배치 {@code BizPaymentDueNoticeJob}). 기본 매시 05분 */
    BIZ_PAYMENT_DUE_NOTICE("biz-payment-due-notice", BatchCategory.MEMBER, BatchSource.JAVA, "0 5 * * * *", true),

    /** 사업자 신청 건 시작·종료 임박 알림(24시간 전 한 번씩 — F9, Java 배치 {@code BizScheduleNoticeJob}, 단계 start·end). 기본 매시 15분 */
    BIZ_SCHEDULE_NOTICE("biz-schedule-notice", BatchCategory.MEMBER, BatchSource.JAVA, "0 15 * * * *", true),

    /**
     * 사업자 핫딜 글 게시 — 시작 시각이 지난 예약 HOTDEAL_POST 건 중 게시 결과가 없는 것을 글로 올리거나(게시 직전 재판정) 게시 실패로 남긴다(Java 배치 {@code BizHotdealPublishJob},
     * biz-hotdeal-contract 규칙 1~3). 기본 1분마다. 돈을 받은 서비스라 분류는 회원(MEMBER).
     */
    BIZ_HOTDEAL_PUBLISH("biz-hotdeal-publish", BatchCategory.MEMBER, BatchSource.JAVA, "0 * * * * *", true),

    /**
     * 의심 핫딜 자동 종료 — 의심이 된 지 유예({@code deal_settings.end_grace_hours}, 0 = 안 함)가 지난 딜을 자동 종료 + 의심 구간 요청자 보상 + 작성자 알림(Java 배치 {@code DealAutoEndJob},
     * hotdeal-contract 「배치」). 기본 10분마다. 포인트가 걸린 업무라 분류는 회원(MEMBER).
     */
    HOTDEAL_AUTO_END("hotdeal-auto-end", BatchCategory.MEMBER, BatchSource.JAVA, "0 */10 * * * *", true),

    /** 마감 없는 핫딜의 기간 종료 알림(한 번 — Java 배치 {@code DealExpiryNoticeJob}). 기본 매시 20분. 분류는 회원(MEMBER) */
    HOTDEAL_EXPIRY_NOTICE("hotdeal-expiry-notice", BatchCategory.MEMBER, BatchSource.JAVA, "0 20 * * * *", true),

    /**
     * 핫딜 구매 링크 클릭 판정 표({@code deal_click_daily} — V193 부터 하루 파티션) 조각 유지 — 어제~모레 조각 만들기 + 어제보다 앞선 조각 DROP(오늘·어제만 남긴다, 클릭 수는
     * {@code post_deals.click_count}). DB 배치, 기본 매일 00:50 KST({@code R__batch_43_deal_click_partitions.sql}, site-analytics-contract 「3단계 결정 ⑤⑥」)
     */
    DEAL_CLICK_PARTITIONS("deal-click-partitions", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /**
     * 글 태그 일별 집계({@code post_tag_daily}, V216) — 어제·오늘 + 지난 계산 뒤로 바뀐 글(지움·숨김·숨김 풀림·고치기·이동·공개 범위)이 쓰인 날(최근 31일 안)을
     * 원천({@code post_tags} × 보이는 글)에서 다시 센다. DB 배치, 기본 10분마다({@code R__batch_44_post_tag_daily.sql}, post-tags-contract 「집계」).
     * 관리자 태그 추천·매거진 태그 칩({@code PostTagQueries#popular})이 이 표를 읽는다.
     */
    POST_TAG_DAILY("post-tag-daily", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /** 글 태그 집계 새벽 보정 — 최근 7일(recent_days)을 통째로 다시 센다(10분 배치가 신호로 못 잡는 틀어짐의 안전망 — 사용자 2026-11-15). DB 배치, 매일 04:50 KST */
    POST_TAG_DAILY_RECENT("post-tag-daily-recent", BatchCategory.SYSTEM, BatchSource.POSTGRESQL, null, true),

    /** 핫딜 정리 — OG 사본(딜 종료·글 삭제 90일 뒤)·딜 칸 수정 이력(6개월). Java 배치 {@code DealCleanupJob}(저장소 파일을 지운다), 기본 매일 04:05 KST */
    HOTDEAL_CLEANUP("hotdeal-cleanup", BatchCategory.SYSTEM, BatchSource.JAVA, "0 5 4 * * *", true),

    /** 위장 홍보 의심 후보 계산(회원·판매처 — 자동 제재 없음, 관리자 알림). Java 배치 {@code DealSuspicionJob}, 기본 매시 40분. 알리기만 하므로 정리(SYSTEM) 분류 */
    HOTDEAL_SUSPICION("hotdeal-suspicion", BatchCategory.SYSTEM, BatchSource.JAVA, "0 40 * * * *", true),

    /**
     * 공공데이터 공휴일 받기 — 한국천문연구원 특일 정보에서 올해·내년 공휴일을 받아 사이트 쉬는 날 표({@code site_holidays})의 공공데이터 줄을 응답과 같게 맞춘다(회사 휴무일은 건드리지 않음,
     * 빈 해는 그대로, 실패한 해만 그대로 — Java 배치 {@code HolidaySyncJob}, 사용자 지시 2026-11-05). 기본 <b>매월 1일 03:15</b> KST, 휴일 관리 화면 「지금 받기」도 같은 서비스.
     * 인증키가 없으면 건너뜀. 영업일 판정이 바뀌는 일이지만 늦어도 표가 그대로일 뿐이라 정리(SYSTEM) 분류.
     */
    HOLIDAY_SYNC("holiday-sync", BatchCategory.SYSTEM, BatchSource.JAVA, "0 15 3 1 * *", true),

    /**
     * AI 기자 뉴스 소재 수집 — 관리자 「뉴스 출처」(RSS · 유튜브 채널 · 구글 뉴스 검색어)의 피드에서 제목·링크·짧은 요약만 받아 {@code ai_news_items} 에 넣고 7일 지난 항목을 지운다
     * (Java 배치 {@code AiNewsCollectJob} → {@code AiNewsCollector}, ai-news-reporter-contract 「소재 수집」). 기본 <b>30분마다</b>(배치 화면에서 cron 을 바꾼다 — 30~60분 권장).
     * 관리자 「지금 수집」도 같은 서비스. 늦어도 AI 기자 글이 줄 뿐이라 정리(SYSTEM) 분류.
     */
    AI_NEWS_COLLECT("ai-news-collect", BatchCategory.SYSTEM, BatchSource.JAVA, "0 */30 * * * *", true),

    /**
     * AI 기자 속보 수집 — 관리자 「뉴스 출처」의 속보 RSS({@code BREAKING}, V315)만 받아 {@code ai_news_items} 에 넣는다(Java 배치 {@code AiNewsBreakingCollectJob} →
     * {@code AiNewsCollector#collectBreaking}, ai-news-reporter-contract 「속보」). 기본 <b>5분마다</b>. 글은 AI 회원 실행기가 쓴다({@code AiNewsBreakingWriter} — 「속보 계정」을 고른 때만).
     */
    AI_NEWS_BREAKING("ai-news-breaking", BatchCategory.SYSTEM, BatchSource.JAVA, "0 */5 * * * *", true),

    /**
     * 회원 칭호 자동 판정 — 받는 방법이 자동(AUTO)인 켜진 칭호마다 조건을 채운 회원에게 칭호를 주고 단계 칭호는 단계를 올린다(Java 배치 {@code TitleAutoGrantJob},
     * member-title-contract 「구현 결정」 1). 인기글 일수는 인기글 보상과 같은 날짜별 목록({@code point_popular_rewards})을 쓰고, 포인트 보상이 꺼져 있어도 이 배치가 그날 목록을 뽑아 둔다
     * (상위 {@code popularRewardTopN}, 0 이면 10). 기본 매일 00:10 KST(인기글 보상 00:00 뒤). 칭호 저장(조건 바꿈) 때는 그 칭호만 「지금 실행」한다. 분류는 회원(MEMBER).
     */
    TITLE_AUTO_GRANT("title-auto-grant", BatchCategory.MEMBER, BatchSource.JAVA, "0 10 0 * * *", true),

    /**
     * 체험단 하루 정리(Java 배치 {@code TrialDailyJob}, trial-group-contract 「구현 결정」 11) — 신청 마감 · 받음 자동(송장 뒤 7일) · 사용기 기한 넘김(신청 금지·리뷰어 정지) · 반납 독촉 · 미반납 확정 ·
     * 파손 이의 기한 · 구매 인증 사진 파기 · 입고 보관 기한 알림 · 주소 사본 파기 · 붙지 않은 사진 정리 · 다 끝난 모집 끝내기. 기본 매일 00:20 KST(칭호 자동 판정 뒤). 분류는 회원(MEMBER).
     */
    TRIAL_DAILY("trial-daily", BatchCategory.MEMBER, BatchSource.JAVA, "0 20 0 * * *", true),

    /**
     * 개척자·역사관 정리(Java 배치 {@code PioneerDailyJob}, pioneer-history-contract 규칙 15) — 대기 줄 확정·무효(확정이면 보너스 지급·알림·역사관) · 탈퇴 회원의 남은 줄(전설·무효) ·
     * 끝난 강조 정리 · 게시판 이름 사본 · 역사관 자동 기록(첫 글·이정표). 멱등이라 매시 5분. 분류는 회원(MEMBER).
     */
    PIONEER_DAILY("pioneer-daily", BatchCategory.MEMBER, BatchSource.JAVA, "0 5 * * * *", true),

    /**
     * 주식 페이지 하루 단위 수집 — 원/달러(ECB) · 지난 흐름·빠진 마감 스냅샷(하이퍼리퀴드 캔들) · 오늘의 투표 판정(코스피200 추정 15:30 스냅샷 등락) · 코인 공포·탐욕(alternative.me) ·
     * 14일 지난 5분 칸 정리(Java 배치 {@code StockDailyJob}, stock-page-contract 「서버 1차」). 모두 키 없는 공개 API. 외부 호출이라 DB 배치가 아니다. 멱등이라 매시 30분.
     */
    STOCK_DAILY("stock-daily", BatchCategory.SYSTEM, BatchSource.JAVA, "0 30 * * * *", true),

    /**
     * 주식 페이지 공시 소식 — DART 오픈API 공시검색(무료 인증키 — 관리자 화면에서 넣어 암호화해 stock_settings 에 둔다, 없으면 아무것도 부르지 않는다)에서 유가·코스닥 「주요」 공시를 받고 7일 지난 줄을 지운다
     * (Java 배치 {@code StockDisclosureJob}, stock-page-contract 「공시 소식」). 10분마다 — 07:00~20:00(한국) 밖에서는 수집기가 한 시간에 한 번만 받는다.
     */
    STOCK_DISCLOSURE("stock-disclosure", BatchCategory.SYSTEM, BatchSource.JAVA, "0 */10 * * * *", true),

    /**
     * 주식 페이지 경제 일정 자동 채우기 — 공식 일정 페이지(FOMC · BEA PCE · ECB · 일본은행 · 한국은행 금통위, 키 없는 공개 HTML)와 규칙 계산(한국 증시 휴장 · 코스피200 동시만기 ·
     * 뉴욕증시 휴장·조기폐장)으로 올해·내년 일정을 {@code stock_events} 에 자동 줄(AUTO)로 넣고 고친다 — 운영자·씨앗 줄은 건드리지 않는다(Java 배치 {@code StockEventSyncJob},
     * 사용자 지시 2026-12-08). 출처마다 실패해도 나머지는 계속. 기본 <b>매일 05:20</b> KST. 늦어도 일정이 늦게 보일 뿐이라 정리(SYSTEM) 분류.
     */
    STOCK_EVENT_SYNC("stock-event-sync", BatchCategory.SYSTEM, BatchSource.JAVA, "0 20 5 * * *", true),

    /**
     * 주식 채팅 「/」 종목 고르기의 국내 상장사 목록 — DART 오픈API 회사 목록(corpCode.xml zip)에서 종목코드가 있는 회사를 {@code stock_corps} 에 넣고 고치며,
     * 기업개황(company.json)의 법인구분으로 상장 여부를 정한다(Java 배치 {@code StockCorpSyncJob}, 사용자 2026-12-08). 인증키는 공시 배치와 같은 DART 키(없으면 아무것도 부르지 않는다).
     * 기본 <b>매일 05:40</b> KST. 늦어도 새 상장사가 늦게 고를 수 있을 뿐이라 정리(SYSTEM) 분류.
     */
    STOCK_CORP_SYNC("stock-corp-sync", BatchCategory.SYSTEM, BatchSource.JAVA, "0 40 5 * * *", true);

    private static final Pattern PROCEDURE_NAME = Pattern.compile("[a-z][a-z0-9_]{0,62}");

    private final String key;
    private final BatchCategory category;
    private final BatchSource source;
    private final String defaultCron;
    private final boolean defaultEnabled;

    BatchCatalog(String key, BatchCategory category, BatchSource source, String defaultCron, boolean defaultEnabled) {
        this.key = key;
        this.category = category;
        this.source = source;
        this.defaultCron = defaultCron;
        this.defaultEnabled = defaultEnabled;
    }

    public String key() {
        return key;
    }

    public BatchCategory category() {
        return category;
    }

    public BatchSource source() {
        return source;
    }

    public boolean isJava() {
        return source == BatchSource.JAVA;
    }

    /**
     * 업무가 걸린 배치인가 — 정리(SYSTEM) 배치는 하루 늦어도 쌓일 뿐이지만, 이 배치는 멈추면 회원 등급 같은 서비스 동작이 멈춘다. DB 배치인데 pg_cron 을 쓸 수 없으면 기동 때 WARN 으로 알린다
     * ({@code DbBatchGateway#prepare}). Java 폴백은 두지 않는다 — DB 배치로 하기로 한 배치다.
     */
    public boolean isBusinessCritical() {
        return source == BatchSource.POSTGRESQL && category != BatchCategory.SYSTEM;
    }

    /** Java 배치의 기본 cron(Spring 6칸). DB 배치는 null — 기본 cron 은 마이그레이션이 정한다({@code batch_db_jobs}) */
    public String defaultCron() {
        return defaultCron;
    }

    public boolean defaultEnabled() {
        return defaultEnabled;
    }

    /** 이름의 메시지 번들 키 */
    public String nameKey() {
        return "batch.job." + key + ".name";
    }

    /** 설명의 메시지 번들 키 */
    public String descriptionKey() {
        return "batch.job." + key + ".desc";
    }

    /**
     * DB 배치가 부르는 저장 프로시저 이름 — {@code batch_} + 키의 하이픈을 밑줄로 바꾼 것(예: {@code audit-log-retention} → {@code batch_audit_log_retention}).
     * 카탈로그 상수에서만 만들어지고 식별자 규칙을 지키므로 SQL 에 그대로 쓸 수 있다. Java 배치에는 없다.
     */
    public String procedureName() {
        if (source != BatchSource.POSTGRESQL) {
            throw new IllegalStateException("DB 배치가 아니다: " + key);
        }
        String name = "batch_" + key.replace('-', '_');
        if (!PROCEDURE_NAME.matcher(name).matches()) {
            throw new IllegalStateException("프로시저 이름 규칙에 맞지 않는다: " + name);
        }
        return name;
    }

    /** 키로 찾는다. 카탈로그에 없으면 null */
    public static BatchCatalog ofKey(String key) {
        for (BatchCatalog definition : values()) {
            if (definition.key.equals(key)) {
                return definition;
            }
        }
        return null;
    }

    /** Java 배치만 (카탈로그 순서) */
    public static List<BatchCatalog> javaJobs() {
        return Arrays.stream(values()).filter(BatchCatalog::isJava).toList();
    }

    /** DB 배치만 (카탈로그 순서) */
    public static List<BatchCatalog> databaseJobs() {
        return Arrays.stream(values()).filter(definition -> !definition.isJava()).toList();
    }
}
