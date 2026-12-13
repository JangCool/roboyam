package com.community.board.service;

import com.community.board.entity.BoardGadget;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 게시판 관리의 칸 정의·값 목록 — admin-web {@code util-board.ts} 의 {@code SPECS}·{@code TAB_SPECS}·상수와 <b>같아야 한다</b>(화면이 같은 범위로 미리 검사한다).
 * DB CHECK(V42__boards.sql)도 같은 범위다. 한쪽을 고치면 셋을 함께 고친다.
 */
public final class BoardFields {

    /** 칸 종류 */
    public enum Kind {
        NUMBER,
        BOOL,
        CHOICE,
        /** 글쓰기 최소 자격 — GUEST · 등급 키 · STAFF */
        WRITE_MIN,
        /** 댓글 최소 자격 — GUEST · 등급 키 · STAFF · OFF */
        COMMENT_MIN,
        /** 등급 키 */
        GRADE,
        /** 짧은 이름(댓글 추천·비추천 단추 이름) — 1~{@code max}자, 제어 문자 없음. 기본 설정에서도 null(= 화면 기본 이름)을 받는다 */
        LABEL,
        /** 여러 개 고르기(값 목록 안, 겹치지 않게 — 빈 목록 허용) — 고정 요청 확인자 */
        MULTI,
        /** 색 {@code #rrggbb}(V170 목록 숫자 강조 색) — 저장 전에 소문자로 맞춘다 */
        COLOR
    }

    /** 색 칸 모양 — {@code #} + 16진수 6자리(대소문자 무관, 저장은 소문자) */
    public static final Pattern HEX_COLOR = Pattern.compile("^#[0-9A-Fa-f]{6}$");

    /**
     * 칸 하나.
     *
     * @param overridable 게시판별로 덮어쓸 수 있다(정책 칸)
     * @param staffLimit  고치는 데 {@code board.staff.limit} 이 필요하다(아니면 {@code board.settings})
     */
    public record Spec(String field, Kind kind, int min, int max, List<Object> choices, boolean overridable, boolean staffLimit) {

        /** 값이 칸 범위·값 목록에 맞는가(최소 자격·등급 칸은 여기서 보지 않는다) */
        public boolean accepts(Object value) {
            return switch (kind) {
                case NUMBER -> value instanceof Integer number && number >= min && number <= max;
                case BOOL -> value instanceof Boolean;
                case CHOICE -> value != null && choices.contains(value);
                case COLOR -> value instanceof String text && HEX_COLOR.matcher(text).matches();
                case MULTI -> value instanceof List<?> list && list.stream().allMatch(choices::contains) && list.stream().distinct().count() == list.size();
                case LABEL -> value instanceof String text && text.codePointCount(0, text.length()) >= min && text.codePointCount(0, text.length()) <= max
                        && text.chars().noneMatch(Character::isISOControl);
                default -> value instanceof String;
            };
        }
    }

    public static final String GUEST = "GUEST";
    public static final String STAFF = "STAFF";
    public static final String OFF = "OFF";

    /** 「구입 경로 받기」(V241 — trial-group-contract): 끔 · 고를 수 있음 · 꼭 골라야 함 */
    public static final String PURCHASE_OFF = "OFF";
    public static final String PURCHASE_OPTIONAL = "OPTIONAL";
    public static final String PURCHASE_REQUIRED = "REQUIRED";
    /** 체험단 사용기에 서버가 다는 공통 말머리 키(V241 — 「체험단」, 스텝 전용 아님). 게시판 만들기의 공통 말머리 목록에는 넣지 않는다(필요할 때 만든다) */
    public static final String TRIAL_PREFIX = "TRIAL";

    /** 게시판 pointMode 「끔」 — 그 밖의 값은 포인트 등급 NORMAL · INFO · CORE(V238) */
    public static final String POINT_OFF = "OFF";
    public static final String KIND_GENERAL = "GENERAL";
    public static final String KIND_DEAL = "DEAL";
    public static final String KIND_PROMO = "PROMO";
    public static final String KIND_GROUP = "GROUP";
    public static final List<String> KINDS = List.of(KIND_GENERAL, KIND_DEAL, KIND_PROMO, KIND_GROUP);

    /** 뉴스 게시판 slug(home-news-contract — 홈 새소식 가젯 대상 · AI 회원 뉴스 소재, shared V211) */
    public static final String NEWS_SLUG = "news";
    /** 영상·짤 게시판 slug(홈 갤러리 가젯 기본 대상 · AI 기자 유튜브 소재 글 — ai-news-reporter-contract 「유튜브 영상 글」, 2026-11-24) */
    public static final String VIDEO_SLUG = "video";
    /** 뉴스형 목록 — [말머리·시각] → 제목 → 한 줄 요약 → [원문 보기 · 링크 복사 · 댓글] 카드(news-board-contract, shared V316) */
    public static final String LAYOUT_NEWS = "NEWS";
    /** 질문·답변형(V330, ai-robot-lab-contract) — 이 모양이면 질문·답변 쓰기(qa_enabled)가 켜진다 */
    public static final String LAYOUT_QA = "QA";
    public static final List<String> LAYOUTS = List.of("LIST", "CARD", "GALLERY", LAYOUT_NEWS, LAYOUT_QA);
    public static final List<String> COLORS = List.of("BLUE", "TEAL", "AMBER", "PURPLE", "GREEN", "ORANGE", "SLATE", "RED", "PINK", "INDIGO", "SKY", "BROWN", "EMERALD"); // EMERALD — shared V186(사용자 2026-11-11)
    public static final List<String> WRITE_LOCKS = List.of("POST", "POST_COMMENT");
    /** 공통 말머리 4개(표시 순서) */
    public static final List<String> COMMON_PREFIXES = List.of("QUESTION", "REVIEW", "CHAT", "NOTICE");
    /** 공통 말머리 이름(고정, 기본 언어) — 고유 말머리 이름 중복 검사에 영문 이름과 함께 쓴다 */
    public static final Map<String, String> COMMON_PREFIX_NAMES = orderedMap("QUESTION", "질문", "REVIEW", "후기", "CHAT", "잡담", "NOTICE", "공지");
    public static final Map<String, String> COMMON_PREFIX_NAMES_EN = orderedMap("QUESTION", "Question", "REVIEW", "Review", "CHAT", "Chat", "NOTICE", "Notice");
    /**
     * 새 핫딜 게시판의 고유 말머리(표시 순서) — 상품 분류(docs/plans/biz-ad-hotdeal/03-hotdeal.md 1-1, 사용자 지시 2026-11-02). 핫딜 게시판은 공통 말머리를 켜지 않고 이것으로 시작한다.
     * 만든 뒤에는 게시판 설정에서 바꾼다. {@link BoardCreator} 가 말머리를 받지 않은 핫딜 게시판에 쓴다
     */
    public static final List<String> DEAL_PREFIXES = List.of("로봇", "AI", "메이킹", "기타");
    public static final List<String> STAFF_ROLES = List.of("MANAGER", "STAFF");
    /** 글 에디터 — 평문(에디터 없음) · 간단 · 고급. 고급만 이미지·제목·코드·글자색·YouTube 를 받는다 */
    public static final String EDITOR_NONE = "NONE";
    public static final String EDITOR_SIMPLE = "SIMPLE";
    public static final String EDITOR_ADVANCED = "ADVANCED";
    /** 비밀글 방식(V166 — 게시판마다의 값, 일반 게시판만) — 없음 · 글쓴이가 고름 · 모든 글 비밀 */
    public static final String SECRET_OFF = "OFF";
    public static final String SECRET_OPTIONAL = "OPTIONAL";
    public static final String SECRET_ALWAYS = "ALWAYS";
    public static final List<String> SECRET_MODES = List.of(SECRET_OFF, SECRET_OPTIONAL, SECRET_ALWAYS);
    /** 작성자 표시(V184 — 게시판마다의 값, 일반 게시판만 익명) — 닉네임(기본) · 익명(anonymous-board-contract) */
    public static final String AUTHOR_NICKNAME = "NICKNAME";
    public static final String AUTHOR_ANONYMOUS = "ANONYMOUS";
    public static final List<String> AUTHOR_MODES = List.of(AUTHOR_NICKNAME, AUTHOR_ANONYMOUS);
    /** 글 목록 말머리·상태 칩 위치(V169 — post-chip-position-contract) — 제목 위(기본) · 제목 앞 · 닉네임 아래 */
    public static final String CHIP_ABOVE = "ABOVE";
    public static final String CHIP_BEFORE = "BEFORE";
    public static final String CHIP_BELOW = "BELOW";
    public static final List<String> CHIP_POSITIONS = List.of(CHIP_ABOVE, CHIP_BEFORE, CHIP_BELOW);
    /** 글 목록 말머리 모양(V195 — mobile-nav-prefix-style-contract 1절) — 글자(사이트 기본) · 회색 칩 · 색상 칩 */
    public static final String PREFIX_STYLE_TEXT = "TEXT";
    public static final String PREFIX_STYLE_MUTED = "MUTED";
    public static final String PREFIX_STYLE_COLOR = "COLOR";
    public static final List<String> PREFIX_STYLES = List.of(PREFIX_STYLE_TEXT, PREFIX_STYLE_MUTED, PREFIX_STYLE_COLOR);
    /** 글 상세 아래 게시판 목록(V224 — post-detail-board-list-contract, 게시판마다의 값·사이트 기본 없음) — 끔 · 목록 모양(기본) · 휴대폰 촘촘한 한 줄 */
    public static final String DETAIL_LIST_OFF = "OFF";
    public static final String DETAIL_LIST_LIST = "LIST";
    public static final String DETAIL_LIST_COMPACT = "COMPACT";
    public static final List<String> DETAIL_LISTS = List.of(DETAIL_LIST_OFF, DETAIL_LIST_LIST, DETAIL_LIST_COMPACT);
    /** 비회원 댓글 공개 지연 안내 문구 방식(V199 — board-public-contract 결정 2) — 남은 시간(기본) · 로그인 안내. 사이트 전체 값 하나 */
    public static final String DELAY_NOTICE_TIME = "TIME";
    public static final String DELAY_NOTICE_LOGIN = "LOGIN";
    public static final List<String> COMMENT_DELAY_NOTICES = List.of(DELAY_NOTICE_TIME, DELAY_NOTICE_LOGIN);
    /** 고정 요청 최소 추천 수 상한(V200 CHECK 와 같다) */
    public static final int PIN_REQUEST_MIN_LIKES_MAX = 1000;
    /** 목록 숫자 강조 기준 상한(V170 CHECK 와 같다) · 처음 값 */
    public static final int LIKE_HIGHLIGHT_MAX = 100_000;
    public static final int VIEW_HIGHLIGHT_MAX = 10_000_000;
    public static final int LIKE_HIGHLIGHT_DEFAULT = 10;
    public static final int VIEW_HIGHLIGHT_DEFAULT = 1000;
    public static final String HIGHLIGHT_COLOR_DEFAULT = "#e5484d";

    /**
     * 운영 게시판 설정(비밀글 · 처리 상태)을 켤 수 있는 게시판 종류인가 — 일반·소모임(V168). 핫딜·직접홍보는 공개 홍보가 목적이라 비밀글이 맞지 않고,
     * 진행 상태는 딜 마감 상태가 이미 있어 받지 않는다(정리 결정 — ops-boards-contract).
     */
    public static boolean opsAllowed(String kind) {
        return KIND_GENERAL.equals(kind) || KIND_GROUP.equals(kind);
    }

    /** 익명 게시판을 고를 수 있는 게시판 종류인가 — 일반 게시판만(핫딜·소모임·운영 게시판 거절 — anonymous-board-contract 정책 1) */
    public static boolean anonymousAllowed(String kind) {
        return KIND_GENERAL.equals(kind);
    }

    public static final Pattern SLUG = Pattern.compile("^[a-z][a-z0-9-]*$");
    public static final int SLUG_MIN = 2;
    public static final int SLUG_MAX = 40;
    public static final List<String> SLUG_RESERVED = List.of("defaults", "order", "new", "writable");
    public static final int NAME_MAX = 40;
    public static final int NAME_EN_MAX = 40;
    /** 목록 이모지 최대 글자 수(코드 포인트 — {@code boards.list_emoji varchar(16)}, V257) */
    public static final int LIST_EMOJI_MAX = 16;
    public static final int DESCRIPTION_MAX = 200;
    public static final int TEXT_MAX = 500;
    /** 글 양식(`boards.write_template`)의 보이는 글자 수 상한(V153) */
    public static final int TEMPLATE_MAX = 2000;
    /** 게시판 글 양식 최대 수(V297 {@code boards.write_templates}) */
    public static final int WRITE_TEMPLATES_MAX = 8;
    /** 글 양식 이름 최대 글자 수(코드 포인트) */
    public static final int TEMPLATE_NAME_MAX = 20;
    /** 글 양식 열쇠 — 영숫자·{@code -}·{@code _} 1~40자(V297 {@code ck_board_prefixes_template_key} 와 같다) */
    public static final Pattern TEMPLATE_KEY = Pattern.compile("^[A-Za-z0-9_-]{1,40}$");
    /** 추천 태그 최대 수(V297 {@code boards.suggested_tags}) */
    public static final int SUGGESTED_TAGS_MAX = 10;
    public static final int PREFIX_NAME_MAX = 20;
    /** 말머리 찾는 말 하나의 최대 글자 수(코드 포인트 — V344, prefix-auto-contract) */
    public static final int PREFIX_KEYWORD_MAX = 20;
    /** 말머리 하나의 찾는 말 최대 수(V344 {@code ck_board_prefixes_keywords}) */
    public static final int PREFIX_KEYWORDS_MAX = 20;
    /** 사용 중인 고유 말머리 최대 수 */
    public static final int PREFIX_ACTIVE_MAX = 15;
    /** 한 회원이 맡을 수 있는 게시판 수(매니저·스텝 합산) */
    public static final int MEMBER_BOARD_MAX = 5;
    public static final int BLOCKED_WORDS_MAX = 500;
    public static final int BLOCKED_WORD_LENGTH_MAX = 30;

    /** 일반 기본 설정의 칸(화면 순서) */
    public static final Map<String, Spec> DEFAULTS;
    /** 게시판별로 덮어쓸 수 있는 칸(admin-web {@code BOARD_POLICY_FIELDS} 순서) */
    public static final List<String> POLICY_FIELDS = List.of("writeMin", "commentMin", "postEditor", "imageUploadAllowed", "postJjalAllowed", "commentEditor",
            "commentJjalAllowed", "listSize", "pinnedMax", "indexable", "searchable",
            "inHome", "pointMode", "pointMinLengthApplied", "commentProtectMin", "commentProtectEdit", "commentProtectDelete", "commentProtectDelayMinutes", "commentGuestDelayMinutes",
            "staffHiddenNotice", "commentDislikeEnabled", "commentLikeLabel", "commentDislikeLabel", "pinRequestReviewers", "debateEnabled", "pollEnabled", "authorThumbnailEnabled", "tagsEnabled", "detailFeedTabsPc", "detailFeedTabsMobile", "prefixRequired", "tagRequired", "sourcesEnabled", "purchaseSourceMode", "trialReviewsEnabled", "managerMax", "staffPostDailyLimit", "staffCommentDailyLimit",
            "staffSanctionDailyLimit");
    /** 댓글 추천·비추천 단추 이름 최대 글자 수(V78 varchar(10)) */
    public static final int REACTION_LABEL_MAX = 10;
    /** 의견 고정 요청을 확인하는 사람 — 글쓴이 · 그 게시판 매니저 · 운영자({@code post.manage}). 화면·저장 차례 */
    public static final String PIN_REVIEWER_POST_AUTHOR = "POST_AUTHOR";
    public static final String PIN_REVIEWER_BOARD_MANAGER = "BOARD_MANAGER";
    public static final String PIN_REVIEWER_OPERATOR = "OPERATOR";
    public static final List<String> PIN_REVIEWERS = List.of(PIN_REVIEWER_POST_AUTHOR, PIN_REVIEWER_BOARD_MANAGER, PIN_REVIEWER_OPERATOR);

    /** 고정 요청 확인자 목록 → 저장 값(쉼표로 이음, 빈 목록은 빈 글자). null 은 null */
    public static String joinReviewers(List<String> reviewers) {
        return reviewers == null ? null : String.join(",", reviewers);
    }

    /** 저장 값 → 목록(빈 글자는 빈 목록). null 은 null */
    public static List<String> splitReviewers(String stored) {
        if (stored == null) {
            return null;
        }
        return stored.isBlank() ? List.of() : List.of(stored.split(","));
    }

    /** 확인자 목록을 정해진 차례로(값이 모두 목록 안이고 겹치지 않을 때만 — 아니면 그대로 두어 검사가 잡게) */
    public static List<String> canonicalReviewers(List<String> reviewers) {
        if (reviewers == null || !reviewers.stream().allMatch(PIN_REVIEWERS::contains) || reviewers.stream().distinct().count() != reviewers.size()) {
            return reviewers;
        }
        return PIN_REVIEWERS.stream().filter(reviewers::contains).toList();
    }
    /** 하위 화면(신고·보안·알림·개인정보)의 숫자·고르기 칸 — 모두 {@code board.settings} */
    public static final Map<String, Spec> TABS;

    static {
        Map<String, Spec> d = new LinkedHashMap<>();
        choice(d, "dateDisplay", false, false, "STANDARD", "RELATIVE");
        // 목록 칩 위치의 사이트 기본(V169) — 게시판별 값은 정책 칸이 아니라 게시판 칸 chipPosition(null = 이 값)이다
        choice(d, "listChipPosition", false, false, CHIP_ABOVE, CHIP_BEFORE, CHIP_BELOW);
        // 목록 말머리 모양의 사이트 기본(V195) — 게시판별 값은 게시판 칸 prefixStyle(null = 이 값)이다
        choice(d, "listPrefixStyle", false, false, PREFIX_STYLE_TEXT, PREFIX_STYLE_MUTED, PREFIX_STYLE_COLOR);
        // 목록 윗줄 추천·조회 숫자 강조(V170) — 사이트 기본만(게시판별 덮어쓰기 없음), 0 = 강조 안 함
        number(d, "listLikeHighlight", 0, LIKE_HIGHLIGHT_MAX, false, false);
        number(d, "listViewHighlight", 0, VIEW_HIGHLIGHT_MAX, false, false);
        put(d, new Spec("listHighlightColor", Kind.COLOR, 0, 0, List.of(), false, false));
        put(d, new Spec("writeMin", Kind.WRITE_MIN, 0, 0, List.of(), true, false));
        put(d, new Spec("commentMin", Kind.COMMENT_MIN, 0, 0, List.of(), true, false));
        choice(d, "postEditor", true, false, EDITOR_NONE, EDITOR_SIMPLE, EDITOR_ADVANCED);
        bool(d, "imageUploadAllowed", true);
        // 본문 짤 허용 · 댓글 짤 허용(V261 — my-jjal-contract 「게시판별 사용」, 기본 켬). 이미지 칸과 따로다
        bool(d, "postJjalAllowed", true);
        choice(d, "commentEditor", true, false, EDITOR_NONE, EDITOR_SIMPLE);
        bool(d, "commentJjalAllowed", true);
        number(d, "postGapSeconds", 0, 3600, false, false);
        number(d, "postDailyLimit", 1, 1000, false, false);
        number(d, "commentGapSeconds", 0, 3600, false, false);
        number(d, "commentDailyLimit", 1, 1000, false, false);
        number(d, "listSize", 10, 100, true, false);
        number(d, "pinnedMax", 0, 10, true, false); // 0~10(사용자 2026-11-08 — 5에서 늘림, V173)
        bool(d, "indexable", true);
        bool(d, "searchable", true);
        bool(d, "inHome", true);
        bool(d, "attachmentPurgeEnabled", false);
        number(d, "attachmentRetentionDays", 1, 3650, false, false);
        choice(d, "pointMode", true, false, POINT_OFF, "NORMAL", "INFO", "CORE"); // 게시판 포인트 등급(V238 — point-board-tier-contract, 예전 ON = NORMAL)
        bool(d, "pointMinLengthApplied", true);
        number(d, "commentProtectMin", 0, 100, true, false);
        bool(d, "commentProtectEdit", true);
        choice(d, "commentProtectDelete", true, false, "BLOCK", "DELAY", "ALLOW");
        choice(d, "commentProtectDelayMinutes", true, false, 5, 10, 30);
        choice(d, "commentGuestDelayMinutes", true, false, 0, 10, 30, 60, 180);
        // 비회원 댓글 공개 지연 안내 문구 방식(V199) — 사이트 전체 값 하나(게시판별 덮어쓰기 없음)
        choice(d, "commentDelayNotice", false, false, DELAY_NOTICE_TIME, DELAY_NOTICE_LOGIN);
        bool(d, "staffHiddenNotice", true);
        bool(d, "commentDislikeEnabled", true);
        put(d, new Spec("commentLikeLabel", Kind.LABEL, 1, REACTION_LABEL_MAX, List.of(), true, false));
        put(d, new Spec("commentDislikeLabel", Kind.LABEL, 1, REACTION_LABEL_MAX, List.of(), true, false));
        put(d, new Spec("pinRequestReviewers", Kind.MULTI, 0, 0, List.of(PIN_REVIEWER_POST_AUTHOR, PIN_REVIEWER_BOARD_MANAGER, PIN_REVIEWER_OPERATOR), true, false));
        bool(d, "debateEnabled", true);
        bool(d, "pollEnabled", true);
        // 글쓴이가 대표 이미지(목록 썸네일) 고르기(V206 — list-thumbnail-contract 「2단계」, 기본 끔)
        bool(d, "authorThumbnailEnabled", true);
        // 글 태그 쓰기(V215 — post-tags-contract, 기본 끔)
        bool(d, "tagsEnabled", true);
        // 글 상세 아래 [인기글]·[최신글] 탭 PC·모바일(V226 — post-detail-board-list-contract 「2차」, 기본 PC 끔·모바일 켬)
        bool(d, "detailFeedTabsPc", true);
        bool(d, "detailFeedTabsMobile", true);
        // 말머리 필수 · 태그 필수(V226 — ai-news-reporter-contract 「뉴스 게시판 글 규칙」, 기본 끔)
        bool(d, "prefixRequired", true);
        bool(d, "tagRequired", true);
        // 출처 칸 쓰기(V232 — 글에 출처 목록, 기본 끔)
        bool(d, "sourcesEnabled", true);
        // 구입 경로 받기 · 체험단 사용기 받기(V241 — trial-group-contract, 기본 끔)
        choice(d, "purchaseSourceMode", true, false, PURCHASE_OFF, PURCHASE_OPTIONAL, PURCHASE_REQUIRED);
        bool(d, "trialReviewsEnabled", true);
        number(d, "bestCommentMinLikes", 1, 100, false, false);
        // 토론 의견 [고정 요청]의 최소 추천 수(V200 — 0 = 제한 없음) — 사이트 전체 값 하나(게시판별 덮어쓰기 없음)
        number(d, "pinRequestMinLikes", 0, PIN_REQUEST_MIN_LIKES_MAX, false, false);
        number(d, "managerMax", 1, 10, true, true);
        number(d, "staffMax", 1, 10, false, true);
        number(d, "staffPostDailyLimit", 1, 50, true, true);
        number(d, "staffCommentDailyLimit", 1, 100, true, true);
        number(d, "staffSanctionDailyLimit", 1, 20, true, true);
        DEFAULTS = Collections.unmodifiableMap(d);

        Map<String, Spec> t = new LinkedHashMap<>();
        // 신고 정책
        bool(t, "reportEnabled", false);
        number(t, "autoHideThreshold", 0, 100, false, false);
        choice(t, "autoHideTarget", false, false, "POST", "COMMENT", "BOTH");
        put(t, new Spec("autoHideMinGrade", Kind.GRADE, 0, 0, List.of(), false, false));
        bool(t, "autoHideExemptStaffPosts", false);
        number(t, "rightsTempMeasureDays", 1, 30, false, false);
        number(t, "dailyReportLimit", 0, 100, false, false);
        number(t, "reportCooldownSeconds", 0, 3600, false, false);
        number(t, "rejectionLimitCount", 0, 50, false, false);
        number(t, "rejectionLimitDays", 1, 365, false, false);
        number(t, "rejectionBlockDays", 1, 90, false, false);
        choice(t, "notifyOperatorScope", false, false, "PER_CASE", "PER_REPORT");
        bool(t, "notifyAuthorOnAction", false);
        bool(t, "notifyReporterOnResult", false);
        // 보안
        number(t, "viewCountDedupHours", 1, 168, false, false);
        bool(t, "blockedWordsEnabled", false);
        choice(t, "blockedWordsAction", false, false, "BLOCK", "MASK");
        number(t, "newMemberLinkLimit", 0, 20, false, false);
        number(t, "newMemberImageLimit", 0, 20, false, false);
        number(t, "duplicatePostWindowMinutes", 0, 1440, false, false);
        bool(t, "externalLinkNofollow", false);
        bool(t, "externalLinkWarn", false);
        bool(t, "guestCaptchaRequired", false);
        number(t, "guestNameMin", 1, 20, false, false);
        number(t, "guestNameMax", 1, 20, false, false);
        number(t, "guestPasswordMin", 4, 20, false, false);
        number(t, "guestLinkLimit", 0, 20, false, false);
        bool(t, "guestImageUploadAllowed", false);
        // 알림
        number(t, "groupWindowMinutes", 0, 60, false, false);
        bool(t, "emailQuietHoursEnabled", false);
        number(t, "memberNotificationRetentionDays", 7, 365, false, false);
        // 개인정보 보유기간
        bool(t, "retentionEnabled", false);
        number(t, "ipRetentionDays", 90, 3650, false, false);
        number(t, "guestRetentionDays", 0, 3650, false, false);
        choice(t, "guestMode", false, false, "ANONYMIZE", "DELETE");
        number(t, "deletedContentRetentionDays", 1, 365, false, false);
        number(t, "reportRecordRetentionDays", 90, 1825, false, false);
        number(t, "staffActionRetentionDays", 90, 1825, false, false);
        TABS = Collections.unmodifiableMap(t);
    }

    /** 개인정보 보유기간의 축 */
    public static final List<String> PRIVACY_AXES = List.of("ip", "guest", "deletedContent", "reportRecord", "staffAction");

    private BoardFields() {
    }

    /** 이 종류의 게시판이 「비회원 포함 모두」(GUEST)를 받는가 — 핫딜·직접홍보는 받지 않는다 */
    public static boolean guestAllowed(String kind) {
        return KIND_GENERAL.equals(kind) || KIND_GROUP.equals(kind);
    }

    /** 새 게시판의 가젯 노출 금지 시작값 — 핫딜·직접홍보는 인기글에서 뺀다(사용자 결정 2026-10-24), 그 밖은 없음. 만든 뒤에는 게시판 설정에서 바꾼다 */
    public static List<BoardGadget> defaultGadgetExclusions(String kind) {
        return KIND_DEAL.equals(kind) || KIND_PROMO.equals(kind) ? List.of(BoardGadget.POPULAR) : List.of();
    }

    private static void put(Map<String, Spec> map, Spec spec) {
        map.put(spec.field(), spec);
    }

    private static void number(Map<String, Spec> map, String field, int min, int max, boolean overridable, boolean staffLimit) {
        put(map, new Spec(field, Kind.NUMBER, min, max, List.of(), overridable, staffLimit));
    }

    private static void bool(Map<String, Spec> map, String field, boolean overridable) {
        put(map, new Spec(field, Kind.BOOL, 0, 0, List.of(), overridable, false));
    }

    private static void choice(Map<String, Spec> map, String field, boolean overridable, boolean staffLimit, Object... values) {
        put(map, new Spec(field, Kind.CHOICE, 0, 0, List.of(values), overridable, staffLimit));
    }

    /**
     * 표시색 정리 — 게시판 표시색(boards.color, V188)과 메뉴 글자 색(menu_nodes.text_color, V186)이 같은 규칙을 쓴다.
     * null·빈 값은 null(자동·기본), {@link #COLORS} 키는 그대로, {@code #} + 16진 6자리는 대문자로. 그 밖의 값은 앞뒤 공백만 떼어 돌려준다({@link #isColor} 가 거절한다).
     */
    public static String normalizeColor(String value) {
        if (value == null) {
            return null;
        }
        String color = value.strip();
        if (color.isEmpty()) {
            return null;
        }
        return HEX_COLOR.matcher(color).matches() ? color.toUpperCase(Locale.ROOT) : color;
    }

    /**
     * 말머리 색 정리(V195 — mobile-nav-prefix-style-contract 2절) — null·빈 값은 null(자동), {@link #COLORS} 키는 그대로, {@code #} + 16진 6자리는 <b>소문자</b>로
     * (화면 {@code UtilColor.normalize} 와 같은 {@code #rrggbb} — 게시판 표시색 {@link #normalizeColor} 는 대문자다). 그 밖의 값은 앞뒤 공백만 뗀다({@link #isPrefixColor} 가 거절한다).
     */
    public static String normalizePrefixColor(String value) {
        String color = normalizeColor(value);
        return color != null && HEX_COLOR.matcher(color).matches() ? color.toLowerCase(Locale.ROOT) : color;
    }

    /** {@link #normalizePrefixColor} 를 거친 값이 null·{@link #COLORS} 키·{@code #rrggbb} 면 참 */
    public static boolean isPrefixColor(String normalized) {
        return normalized == null || COLORS.contains(normalized) || (HEX_COLOR.matcher(normalized).matches() && normalized.equals(normalized.toLowerCase(Locale.ROOT)));
    }

    /** {@link #normalizeColor} 를 거친 값이 null·{@link #COLORS} 키·{@code #RRGGBB} 면 참 */
    public static boolean isColor(String normalized) {
        return normalized == null || COLORS.contains(normalized) || HEX_COLOR.matcher(normalized).matches();
    }

    private static Map<String, String> orderedMap(String... pairs) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put(pairs[i], pairs[i + 1]);
        }
        return Collections.unmodifiableMap(map);
    }
}
