package com.community.report.entity;

import java.util.List;

/**
 * 신고 사유 코드 — admin-web {@code BoardReportReason}·user-web {@code ReportReason} 과 같고 DB CHECK(V46 · V95 {@code ck_reports_reason})와 같다.
 * 글·댓글 사유({@link #ALL})와 소모임 사유({@link #GROUP_ALL}, V95)는 섞어 쓰지 않는다 — {@link #forTarget}.
 * 숨김 까닭({@code posts.hidden_reason}·{@code comments.hidden_reason})도 여기 둔다.
 */
public final class ReportReasons {

    public static final String SPAM_AD = "SPAM_AD";
    public static final String ABUSE = "ABUSE";
    public static final String OBSCENE = "OBSCENE";
    /** 불법촬영물·아동성착취물 — 1건으로 즉시 숨김(끌 수 없음, 전기통신사업법 제22조의5) */
    public static final String ILLEGAL_FILMING = "ILLEGAL_FILMING";
    /** 개인정보 노출·명예훼손(권리침해) — 임시조치 기간 동안 숨김(정보통신망법 제44조의2) */
    public static final String RIGHTS = "RIGHTS";
    /** 기타 — 설명 필수 */
    public static final String OTHER = "OTHER";

    /** 글·댓글 신고의 사유 */
    public static final List<String> ALL = List.of(SPAM_AD, ABUSE, OBSCENE, ILLEGAL_FILMING, RIGHTS, OTHER);

    /** 소모임 사유: 홍보·영업 목적(V95) */
    public static final String PROMOTION = "PROMOTION";
    /** 소모임 사유: 오프라인 모임 위험(V95) */
    public static final String OFFLINE_RISK = "OFFLINE_RISK";
    /** 소모임 사유: 종목 추천·유료 모집 — 투자 고지 게시판의 소모임만(V95) */
    public static final String STOCK_RECOMMENDATION = "STOCK_RECOMMENDATION";

    /** 소모임 신고의 사유(community docs/api-report.md 1절) — 기타는 설명 필수 */
    public static final List<String> GROUP_ALL = List.of(PROMOTION, OFFLINE_RISK, STOCK_RECOMMENDATION, OTHER);

    /**
     * 핫딜 사유: 가격·정보가 사실과 달라요(D4 — 종료 요청 PRICE_CHANGED 1건으로 접수, <b>자동 숨김 셈 제외</b>). 핫딜 글에서만 받는다(V122 CHECK, 신고 API 는
     * {@link #forPost} — 일반 글·댓글이면 400 {@code fields.reason}).
     */
    public static final String DEAL_FALSE_PRICE = "DEAL_FALSE_PRICE";
    /** 핫딜 사유: 광고·홍보를 숨겼어요(자동 숨김 셈 포함). 핫딜 글에서만 */
    public static final String DEAL_HIDDEN_AD = "DEAL_HIDDEN_AD";
    /** 핫딜 글에서만 더 받는 사유 */
    public static final List<String> DEAL_ONLY = List.of(DEAL_FALSE_PRICE, DEAL_HIDDEN_AD);
    /** 핫딜 글 신고의 사유 — 글·댓글 사유 + 핫딜 사유 */
    public static final List<String> DEAL_POST = java.util.stream.Stream.concat(ALL.stream(), DEAL_ONLY.stream()).toList();

    /**
     * 협찬 숨김: 업체에서 받고 「내 돈으로 샀어요」라고 썼어요(V241 — trial-group-contract 「협찬 숨김」). 구입 경로를 받는 게시판 글에서만(신고 API 가 대상 게시판을 보고
     * 거른다 — 아니면 400 {@code fields.reason}). <b>자동 숨김 셈 제외</b> — 운영자가 확인할 일 목록에서 보고 협찬 표시를 강제로 붙인다.
     */
    public static final String SPONSOR_HIDDEN = "SPONSOR_HIDDEN";
    /** 구입 경로를 받는 게시판 글에서만 더 받는 사유 */
    public static final List<String> SPONSOR_ONLY = List.of(SPONSOR_HIDDEN);
    /** 글 신고에서 받아 두는 사유 전부 — 대상 게시판을 본 뒤 핫딜·구입 경로 사유를 다시 거른다 */
    public static final List<String> POST_ANY = java.util.stream.Stream.of(ALL, DEAL_ONLY, SPONSOR_ONLY).flatMap(List::stream).toList();

    /** 글 신고의 사유 — 핫딜 게시판 글이면 핫딜 사유까지 */
    public static List<String> forPost(boolean dealBoard) {
        return dealBoard ? DEAL_POST : ALL;
    }

    /** 자동 숨김 기준(서로 다른 회원 수)에 들지 않는 사유 — 가격 허위(D4, 종료 요청으로 접수) · 협찬 숨김(체험단, 확인할 일로 접수) */
    public static final List<String> NOT_HIDE_COUNTED = List.of(DEAL_FALSE_PRICE, SPONSOR_HIDDEN);

    /** 모든 사유 — 보이는 차례(관리자 목록의 사유별 수·사유 거르기) */
    public static final List<String> EVERY = List.of(SPAM_AD, ABUSE, OBSCENE, ILLEGAL_FILMING, RIGHTS, PROMOTION, OFFLINE_RISK, STOCK_RECOMMENDATION, DEAL_FALSE_PRICE,
            DEAL_HIDDEN_AD, SPONSOR_HIDDEN, OTHER);

    /** 대상 종류의 사유 — 소모임이면 {@link #GROUP_ALL}, 그 밖(글·댓글)은 {@link #ALL} */
    public static List<String> forTarget(String targetType) {
        return ReportEntity.GROUP.equals(targetType) ? GROUP_ALL : ALL;
    }

    /** 사건 조치·무시의 사유 — 핫딜 글 사건이면 핫딜 사유까지({@link #DEAL_POST}), 그 밖은 {@link #forTarget} */
    public static List<String> forCase(String targetType, boolean dealPost) {
        return ReportEntity.POST.equals(targetType) && dealPost ? DEAL_POST : forTarget(targetType);
    }

    /** 숨김 까닭: 신고 누적(서로 다른 회원 수) */
    public static final String HIDDEN_REPORTED = "REPORTED";
    /** 숨김 까닭: 불법촬영물 등 1건 즉시 */
    public static final String HIDDEN_ILLEGAL = "ILLEGAL";
    /** 숨김 까닭: 권리침해 임시조치(기간이 끝나면 다시 보인다) */
    public static final String HIDDEN_RIGHTS = "RIGHTS";
    /** 숨김 까닭: 운영자가 숨김(관리자 게시글 관리 — V80). 공개 목록에는 게시판 옵션 staffHiddenNotice 가 켜졌을 때만 이 값으로 밝힌다 */
    public static final String HIDDEN_STAFF = "STAFF";

    /** 신고 자동 숨김 까닭 — 관리자 신고 관리에서 「무시」하면 풀고(복구), 「자동 숨김 확정」은 이 까닭일 때만 한다. 운영자 숨김({@link #HIDDEN_STAFF})은 들지 않는다 */
    public static final List<String> AUTO_HIDDEN = List.of(HIDDEN_REPORTED, HIDDEN_ILLEGAL, HIDDEN_RIGHTS);

    /** 신고 자동 숨김 까닭인가 */
    public static boolean isAutoHidden(String hiddenReason) {
        return hiddenReason != null && AUTO_HIDDEN.contains(hiddenReason);
    }

    private ReportReasons() {
    }
}
