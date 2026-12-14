package com.community.home.service;

import com.community.board.service.BoardFields;
import com.community.highlight.service.HighlightPlaces;
import com.community.irobittalk.service.IrobitTalk;
import com.community.menu.service.MenuRules;
import com.community.post.service.PostTags;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * 관리자 ⚙ 설정 창(「내용」)이 고치는 가젯 내용 설정 — 8종 전부의 칸·범위·처음 값(docs/features/gadget-page-contract.md 「가젯 설정」 표, admin-web {@code UtilGadgetConfig} ·
 * 공개 읽기 user-web {@code UtilGadget} 과 같은 값). 검사는 관리자 서버 {@code GadgetPatches}, 공개 데이터는 {@code GadgetService} 가 같은 범위로 읽는다.
 *
 * <ul>
 *   <li>{@code GROUP_BUY} {@code count} 1~10(5) · {@code sort} · {@code shape} CAROUSEL(한 장씩 넘기기 — 기본)·SPREAD(여러 장 나란히 — 넓은 칸은 1개 가로 카드·2개 가로 두 장·3개 3등분·4개 이상 앞 4장, 알뜰구매 페이지 2026-12-04) · {@code dates} 줄 날짜 보이기(기본 켬 — 가격 줄 오른쪽 끝, 2026-12-04) · {@code POST_LIST} 대상 게시판 · {@code count} 1~30(10) · {@code sort} · {@code periodTabs} · 보기 모양
 *       {@code rowStyle}(+ {@code LINE} 뉴스형 한 줄)·{@code columns} 1·2·{@code thumbnail}·{@code titleLines} 0·1·2·{@code lead} NONE·HERO·THUMB(첫 글 작은 사진 줄)·{@code meta}·{@code dividers}·
 *       {@code newBadgeHours} 0~72·{@code hotBadgeLikes} 0~1000 · {@code likes} TEXT·ICON·LEAD(TEXT) · {@code rowSpacing} NORMAL·TIGHT(NORMAL) · {@code thumbShape} WIDE·SQUARE(WIDE) · {@code prefixPlace} TITLE·META(TITLE) · {@code prefixShape} DEFAULT·OUTLINE(DEFAULT) · {@code mobilePages} 1~3(1) ·
 *       {@code mobilePageSize} 3~10(5) · {@code excludeBoardIds} 뺄 게시판 slug 0~20(대상 {@code ALL} 일 때만 쓴다) — home-news-contract 「가젯 레이아웃 유형 옵션」 ·
 *       {@code tagTabs} 태그 탭 0~8(태그 글자 규칙 {@link PostTags}, 차례대로 — 공개 데이터가 탭마다 글 줄 {@code tagged} 를 싣는다, post-tags-contract) ·
 *       {@code prefixNames} 말머리로 거르기 — 말머리 이름 0~10개(각 1~20자, 앞뒤 공백 정리, 같은 이름(대소문자 무시)은 하나 — 비면 거르지 않음). 게시판마다 말머리 id 가 달라
 *       이름으로 맞춘다(대상 게시판의 말머리 중 이름이 같은 것 — 꺼진 말머리도, AI·로봇 연구소 2026-12-12) ·
 *       {@code GALLERY} 대상 게시판 · {@code count} 1~24(6) · {@code BOARD_CARDS} 대상 게시판 · {@code perBoard} 1~10(4) · {@code cardHead} · {@code columns} AUTO·2·3 · {@code outline}·{@code dividers}(카드 외곽선·줄 구분선, 기본 끔 — 2026-11-06) · {@code leadPlaceholder}(사진 없는 대표 글에 「이미지 없음」 자리, 기본 켬) ·
 *       {@code HIGHLIGHT} {@code count} 1~6(5) · {@code lead} NONE·HERO · {@code thumbs} · {@code place} 놓일 곳 키(home — tips-contract) · {@code showAuthor} 작성자 보이기(기본 켬) ·
 *       {@code narrow} DEFAULT·LIST(좁은 칸 모양 — home-news-contract) · {@code GROUPS} {@code count} 1~6(3) · {@code QUICK_LINKS} {@code shape} · {@code items} 0~12 ·
 *       {@code NOTICE_TEXT} {@code text} 0~300 · {@code format} · {@code AD} {@code adType} 배너 넷(WIDE_BANNER) · {@code whenEmpty} HIDE·KEEP·FALLBACK(HIDE) · {@code fallback}({@link #adFallback} — ad-gadget-fallback-contract) · {@code AD_TEXT_LINE} {@code count} 1~5(3) · {@code look} BAND(글 보기 한 줄 광고처럼 — 기본)·CARD(가젯 카드) ·
 *       {@code HOT_DEALS} {@code count} 1~10(5) · {@code sort} LATEST·POPULAR·ENDING_SOON · {@code boards} 핫딜 게시판 slug 0~20(비면 모두 — 종류만의 칸) · {@code thumbnails} 줄 사진 보이기(기본 켬 — 2026-11-15 홈 핫딜 칸) · {@code newBadge} 새 글 N 보이기(기본 켬 — 기준 시간은 사이트 「새 글」 설정, 2026-12-03) · {@code adTop} 광고 핫딜 위에 보이기(기본 끔 — 핫딜 게시판 상단 광고를 같은 개수(최대 2)로 맨 위에, 광고 줄도 {@code count} 에 든다, 알뜰구매 페이지 2026-12-04) ·
 *       {@code ADULT_POSTS}(19금 전용 가젯 — adult-board-contract) {@code count} 1~30(10) · {@code boards} 성인 전용 게시판 slug 0~20(비면 모두 — 종류만의 칸).</li>
 *   <li>공통 {@code cardStyle} 가젯 유형 BASIC(기본형 — 기본, 저장 값에 키를 두지 않는다)·EACH(카드형: 글·항목마다 카드)·ONE(카드형: 가젯 하나를 카드 한 장), PC·모바일 모두 — {@link #CARD_STYLE_KINDS} 만.</li>
 *   <li>공통 {@code hover} 마우스 올림 효과(누르면 가는 항목에 옅은 바탕 — 기본 켬, 칸이 없는 옛 가젯도 켬, 사용자 2026-11-10) — 항목이 있는 종류({@link #HOVER_KINDS})만. 안내 글·광고 2종에는 없다.</li>
 *   <li>공통 {@code pageHead} 가젯 페이지 제목 카드에 넣기(켜면 격자에서 빠지고 페이지 제목 아래 굵은 밑줄 뒤에 붙는다 — 기본 끔, 가젯 페이지 가젯만, 사용자 2026-11-10) — {@link #HOVER_KINDS} 와 같은 종류.</li>
 *   <li>대상 게시판 {@code boardScope}: {@code ALL} 전체 · {@code FOLDER} 가젯 페이지의 기준 폴더 게시판 전체(페이지에서만) · {@code BOARD} 지금 보는 게시판(게시판 레이아웃에서만) ·
 *       {@code PICK} {@code boardIds}(게시판 slug). 저장 설정에 {@code boardScope} 가 없으면(옛 시드) {@code boardIds} 가 있으면 PICK, 없으면 ALL 로 읽는다.</li>
 * </ul>
 */
public final class GadgetConfigs {

    public static final String ALL = "ALL";
    public static final String FOLDER = "FOLDER";
    public static final String PICK = "PICK";
    public static final String BOARD = "BOARD";
    public static final List<String> SCOPES = List.of(ALL, FOLDER, PICK, BOARD);
    /** 직접 고를 수 있는 게시판 수 */
    public static final int BOARD_PICK_MAX = 20;
    /** 글 목록 가젯이 전체 게시판({@code ALL})에서 뺄 수 있는 게시판 수({@code excludeBoardIds} — home-news-contract) */
    public static final int EXCLUDE_BOARDS_MAX = 20;
    /** 글 목록 가젯의 태그 탭 수({@code tagTabs} — post-tags-contract) */
    public static final int TAG_TABS_MAX = 8;
    /** 글 목록 가젯의 말머리로 거르기 이름 수({@code prefixNames}) · 이름 하나의 글자 수 한도 */
    public static final int PREFIX_NAMES_MAX = 10;
    public static final int PREFIX_NAME_MAX = 20;
    public static final List<String> POST_LIST_SORTS = List.of("LATEST", "POPULAR", "VIEWS", "LIKES", "COMMENTS");
    public static final List<String> ROW_STYLES = List.of("HEADLINE", "RANK", "ARTICLE", "COMPACT", "LINE");
    public static final List<String> THUMBNAILS = List.of("AUTO", "NONE", "RIGHT", "LEFT");
    public static final List<String> META = List.of("BOARD", "PREFIX", "COMMENTS", "TIME", "AUTHOR", "LIKES");
    /** 글 줄 정보 처음 값 — user-web {@code DEFAULT_META} */
    public static final List<String> DEFAULT_META = List.of("BOARD", "PREFIX", "COMMENTS", "TIME");
    /** 글 목록 첫 글 모양 — 처음 NONE · HERO 큰 글 · THUMB 첫 글 작은 사진 줄(공개 데이터가 첫 글에 {@code excerpt} 를 싣는다 — home-news-contract) */
    public static final String LEAD_THUMB = "THUMB";
    public static final List<String> POST_LIST_LEADS = List.of("NONE", "HERO", LEAD_THUMB);
    /** 하이라이트 큰 글(처음 HERO) */
    public static final List<String> HIGHLIGHT_LEADS = List.of("NONE", "HERO");
    /** 글 목록 추천 표시(줄 정보 LIKES 를 켰을 때) — 처음 TEXT 「추천 n」 · ICON 엄지 + 숫자 · LEAD 제목 앞 고정 칸(COMPACT·LINE 만) */
    public static final List<String> LIKES_STYLES = List.of("TEXT", "ICON", "LEAD");
    /** 글 목록 두 줄 줄(HEADLINE·ARTICLE)의 위아래 여백 — 처음 NORMAL */
    public static final List<String> ROW_SPACINGS = List.of("NORMAL", "TIGHT");
    /** 글 목록 줄 사진 모양 — 처음 WIDE(16:10) · SQUARE 정사각형(핫딜 목록처럼 — 알뜰구매 회원장터 2026-12-04) */
    public static final List<String> THUMB_SHAPES = List.of("WIDE", "SQUARE");
    /** 글 목록 말머리 자리 — 처음 TITLE(제목 앞) · META(제목 아래 줄 정보 맨 앞 — 알뜰구매 회원장터 2026-12-04) */
    public static final List<String> PREFIX_PLACES = List.of("TITLE", "META");
    /** 글 목록 가젯의 말머리 모양 — DEFAULT 게시판 말머리 모양 그대로 · OUTLINE 말머리 색 테두리 칩(연구소 뉴스 가젯, 2026-12-12) */
    public static final List<String> PREFIX_SHAPES = List.of("DEFAULT", "OUTLINE");
    /** 글 목록 모바일 쪽 넘기기 쪽 수(1 이면 끔) · 한 쪽 글 수 */
    public static final int MOBILE_PAGES_MAX = 3;
    public static final int MOBILE_PAGE_SIZE_MIN = 3;
    public static final int MOBILE_PAGE_SIZE_MAX = 10;
    public static final int MOBILE_PAGE_SIZE_DEFAULT = 5;
    /** 하이라이트 좁은 칸(카드 폭 40rem 미만) 모양 — 처음 DEFAULT · LIST 큰 글 + 글자 줄 */
    public static final List<String> HIGHLIGHT_NARROWS = List.of("DEFAULT", "LIST");
    public static final List<String> HIGHLIGHT_THUMBS = List.of("ALL", "FIRST", "NONE");
    public static final List<String> QUICK_SHAPES = List.of("PILL", "TAB");
    public static final List<String> QUICK_KINDS = List.of("ALL", "POPULAR", "LATEST", "GROUPS", "GROUP_BUY", "BOARD", "PATH");
    public static final List<String> NOTICE_FORMATS = List.of("PLAIN", "BULLETS");
    /** 광고 배너 가젯의 배너 유형(상품 이름 — 날개 배너는 가젯에 없다) — admin-web {@code AD_BANNER_TYPES} 와 같은 차례 */
    public static final List<String> AD_TYPES = List.of("WIDE_BANNER", "STRIP_BANNER", "SQUARE_BANNER", "SMALL_BANNER", "HALF_BANNER");
    public static final String AD_TYPE_DEFAULT = "WIDE_BANNER";
    /** 광고 가젯의 「광고가 없을 때」 {@code whenEmpty}(ad-gadget-fallback-contract) — HIDE 숨김(처음 값 · 칸이 없는 옛 가젯) · KEEP 자리 비워 두기 · FALLBACK 대신 보일 내용 */
    public static final String WHEN_EMPTY_HIDE = "HIDE";
    public static final String WHEN_EMPTY_KEEP = "KEEP";
    public static final String WHEN_EMPTY_FALLBACK = "FALLBACK";
    public static final List<String> WHEN_EMPTY = List.of(WHEN_EMPTY_HIDE, WHEN_EMPTY_KEEP, WHEN_EMPTY_FALLBACK);
    /** 대신 보일 내용 {@code fallback.kind} — ABOUT 사이트 소개 배너 · QUIET 차분한 자리 채움 배너(흰 바탕·옅은 로봇·이름, 누를 수 없음) · IMAGE 올린 그림 · TEXT 안내 문구 · POST 글 하나 자동 */
    public static final String FALLBACK_ABOUT = "ABOUT";
    public static final String FALLBACK_QUIET = "QUIET";
    public static final String FALLBACK_IMAGE = "IMAGE";
    public static final String FALLBACK_TEXT = "TEXT";
    public static final String FALLBACK_POST = "POST";
    public static final List<String> FALLBACK_KINDS = List.of(FALLBACK_ABOUT, FALLBACK_QUIET, FALLBACK_IMAGE, FALLBACK_TEXT, FALLBACK_POST);
    /** 글 하나 자동의 출처 {@code fallback.source} — HIGHLIGHT 그 화면 하이라이트 · NOTICE 최신 공지 */
    public static final String FALLBACK_SOURCE_HIGHLIGHT = "HIGHLIGHT";
    public static final String FALLBACK_SOURCE_NOTICE = "NOTICE";
    public static final List<String> FALLBACK_SOURCES = List.of(FALLBACK_SOURCE_HIGHLIGHT, FALLBACK_SOURCE_NOTICE);
    /** 안내 문구 {@code fallback.text} 글자 수 한도(1~40) */
    public static final int FALLBACK_TEXT_MAX = 40;
    /** 한 줄 광고 가젯 모양 — BAND 글 보기 한 줄 광고처럼(카드·안 여백 없이 옅은 선 띠, 기본 — 사용자 2026-11-06) · CARD 가젯 카드 */
    public static final List<String> TEXT_LINE_LOOKS = List.of("BAND", "CARD");
    /** 공동구매 가젯 모양 — 한 장씩 넘기기(기본) · 여러 장 나란히 */
    public static final List<String> GROUP_BUY_SHAPES = List.of("CAROUSEL", "SPREAD");
    public static final int NEW_BADGE_MAX = 72;
    public static final int HOT_BADGE_MAX = 1000;
    public static final int QUICK_LINK_MAX = 12;
    public static final int QUICK_LABEL_MAX = 12;
    public static final int NOTICE_MAX = 300;
    /** 가젯 유형 — 기본형(기본, 저장 값에 키가 없다) */
    public static final String CARD_STYLE_BASIC = "BASIC";
    /** 가젯 유형 값 — 기본형 · 카드형(글·항목마다 카드) · 카드형(가젯 하나를 카드 한 장). PC·모바일 모두에 쓴다 */
    public static final List<String> CARD_STYLES = List.of(CARD_STYLE_BASIC, "EACH", "ONE");
    /** 가젯 유형 칸({@code cardStyle})이 있는 종류 */
    public static final List<String> CARD_STYLE_KINDS = List.of("POST_LIST", "HIGHLIGHT", "GALLERY", GadgetKinds.POINT_GAMES, "GROUPS", GadgetKinds.HOT_DEALS,
            GadgetKinds.LAB_SCHEDULE, GadgetKinds.AI_VERIFY, GadgetKinds.ECONOMY_SCHEDULE);

    /** 마우스 올림 효과 칸({@code hover})이 있는 종류 — 누르면 가는 항목(글 줄·카드·바로가기)이 있는 것. admin-web {@code UtilGadgetConfig}·user-web {@code UtilGadget.hoverOn} 과 같은 종류 */
    public static final List<String> HOVER_KINDS = List.of("HIGHLIGHT", "POST_LIST", "BOARD_CARDS", "GALLERY", "GROUPS", "GROUP_BUY", GadgetKinds.HOT_DEALS, "QUICK_LINKS",
            GadgetKinds.ADULT_POSTS);
    /** 사이트 안 경로 글자 수 한도 — user-web {@code safePath} */
    public static final int PATH_MAX = 300;

    private static final Pattern SCHEME = Pattern.compile("^/[a-zA-Z][a-zA-Z0-9+.-]*:.*", Pattern.DOTALL);

    /** 종류 → 개수 칸 {이름, 최소, 최대, 처음} — 공개 {@code GadgetService} 가 읽는 범위와 같다 */
    private static final Map<String, Count> COUNTS = Map.ofEntries(
            Map.entry("GROUP_BUY", new Count("count", 1, GadgetKinds.GROUP_BUY_COUNT_MAX, GadgetKinds.GROUP_BUY_COUNT_DEFAULT)),
            Map.entry(GadgetKinds.ADULT_POSTS, new Count("count", 1, GadgetKinds.ADULT_POSTS_COUNT_MAX, GadgetKinds.ADULT_POSTS_COUNT_DEFAULT)),
            Map.entry(GadgetKinds.HOT_DEALS, new Count("count", 1, GadgetKinds.HOT_DEALS_COUNT_MAX, GadgetKinds.HOT_DEALS_COUNT_DEFAULT)),
            Map.entry("POST_LIST", new Count("count", 1, 30, 10)),
            Map.entry("GALLERY", new Count("count", 1, 24, 6)),
            Map.entry("BOARD_CARDS", new Count("perBoard", 1, 10, 4)),
            Map.entry("HIGHLIGHT", new Count("count", 1, 6, 5)),
            Map.entry("GROUPS", new Count("count", 1, 6, 3)),
            Map.entry(GadgetKinds.AD_TEXT_LINE, new Count("count", 1, 5, 3)),
            Map.entry(GadgetKinds.LAB_SCHEDULE, new Count("count", 1, 5, 5)), // AI·로봇 일정(옛 「마감 다가오는 일정」) 줄 수 — 홈도 5(사용자 2026-12-14)
            Map.entry(GadgetKinds.ECONOMY_SCHEDULE, new Count("count", 1, 5, 5)), // 경제 일정 줄 수(사용자 2026-12-14)
            Map.entry(GadgetKinds.PIONEER_RECRUIT, new Count("count", 1, 10, 6))); // 개척자 모집 중 게시판 수(pioneer-history-contract)

    private GadgetConfigs() {
    }

    /** 개수 칸 하나 */
    public record Count(String field, int min, int max, int initial) {
    }

    /** 가젯이 놓인 자리 — 고를 수 있는 대상 게시판 범위가 다르다({@code FOLDER} 는 가젯 페이지에서만, {@code BOARD} 는 게시판 레이아웃에서만) */
    public enum Place {
        HOME, PAGE, BOARD;

        /** 이 자리에서 고를 수 있는 범위인가 */
        public boolean allows(String scope) {
            if (FOLDER.equals(scope)) {
                return this == PAGE;
            }
            if (GadgetConfigs.BOARD.equals(scope)) {
                return this == BOARD;
            }
            return ALL.equals(scope) || PICK.equals(scope);
        }

        /** 새로 넣은 게시판 가젯의 처음 범위 — admin-web {@code UtilGadgetConfig.scopes(place)[0]} */
        public String initialScope() {
            return switch (this) {
                case PAGE -> FOLDER;
                case BOARD -> GadgetConfigs.BOARD;
                default -> ALL;
            };
        }
    }

    /** ⚙ 설정을 고칠 수 있는 종류인가 — 8종 + 광고 2종 전부(게시판 본문은 아니다) */
    public static boolean settable(String type) {
        return GadgetKinds.isKnown(type);
    }

    /** 대상 게시판을 고르는 종류인가 */
    public static boolean boards(String type) {
        return "POST_LIST".equals(type) || "GALLERY".equals(type) || "BOARD_CARDS".equals(type);
    }

    /** 마우스 올림 효과 칸({@code hover})이 있는 종류인가 */
    public static boolean hover(String type) {
        return type != null && HOVER_KINDS.contains(type);
    }

    /** 가젯 유형 칸({@code cardStyle})이 있는 종류인가 */
    public static boolean cardStyle(String type) {
        return type != null && CARD_STYLE_KINDS.contains(type);
    }

    /** 개수 칸(없는 종류 — 바로가기 · 안내 글 — 는 null) */
    public static Count count(String type) {
        return type == null ? null : COUNTS.get(type);
    }

    /** 정렬 목록(정렬 칸이 없는 종류는 빈 목록) */
    public static List<String> sorts(String type) {
        return switch (type) {
            case "GROUP_BUY" -> GadgetKinds.GROUP_BUY_SORTS;
            case GadgetKinds.HOT_DEALS -> GadgetKinds.HOT_DEALS_SORTS;
            case "POST_LIST" -> POST_LIST_SORTS;
            default -> List.of();
        };
    }

    /** 저장 설정의 대상 게시판 범위 */
    public static String scope(JsonNode config) {
        String scope = HomeLayoutJson.text(config, "boardScope", null);
        if (scope != null && SCOPES.contains(scope)) {
            return scope;
        }
        return HomeLayoutJson.texts(config, "boardIds").isEmpty() ? ALL : PICK;
    }

    /**
     * 관리자 편집기가 보는 설정 — 이 종류의 표 칸 전부(저장 값, 없거나 모르는 값이면 처음 값 — admin-web {@code UtilGadgetConfig.normalize} 와 같은 읽기). 고칠 수 없는 종류(게시판 본문)는 null.
     * 매거진 4종({@link GadgetKinds#isTips})은 내용 설정이 없어 빈 객체다(저장 요청의 {@code config} 는 버린다 — {@link #settable} 거짓).
     */
    public static ObjectNode view(String type, JsonNode config) {
        if (GadgetKinds.isTips(type)) {
            return HomeLayoutJson.object();
        }
        if (!settable(type)) {
            return null;
        }
        ObjectNode out = HomeLayoutJson.object();
        Count count = COUNTS.get(type);
        if (count != null) {
            out.put(count.field(), HomeLayoutJson.number(config, count.field(), count.initial(), count.min(), count.max()));
        }
        List<String> sorts = sorts(type);
        if (!sorts.isEmpty()) {
            String fallback = "GROUP_BUY".equals(type) ? GadgetKinds.GROUP_BUY_SORT_DEFAULT : "LATEST";
            out.put("sort", oneOf(config, "sort", sorts, fallback));
        }
        if (boards(type)) {
            String scope = scope(config);
            out.put("boardScope", scope);
            ArrayNode ids = out.putArray("boardIds");
            if (PICK.equals(scope)) {
                HomeLayoutJson.texts(config, "boardIds").stream().distinct().limit(BOARD_PICK_MAX).forEach(ids::add);
            }
        }
        if (hover(type)) {
            out.put("hover", bool(config, "hover", true)); // 마우스 올림 효과 — 칸이 없는 옛 가젯도 켬
            if (HomeLayoutJson.flag(config, "pageHead")) {
                out.put("pageHead", true); // 가젯 페이지 제목 카드에 넣기(켠 가젯만 칸을 둔다 — 사용자 2026-11-10)
            }
        }
        if (cardStyle(type)) {
            out.put("cardStyle", oneOf(config, "cardStyle", CARD_STYLES, CARD_STYLE_BASIC)); // 가젯 유형 — 키가 없으면 기본형
        }
        switch (type) {
            case "POST_LIST" -> {
                out.put("periodTabs", "POPULAR".equals(out.path("sort").asString()) && HomeLayoutJson.flag(config, "periodTabs"));
                out.put("rowStyle", oneOf(config, "rowStyle", ROW_STYLES, "HEADLINE"));
                out.put("columns", intOrDigit(config, "columns") == 2 ? 2 : 1);
                out.put("thumbnail", oneOf(config, "thumbnail", THUMBNAILS, "AUTO"));
                int lines = intOrDigit(config, "titleLines");
                out.put("titleLines", lines == 1 || lines == 2 ? lines : 0);
                out.put("lead", oneOf(config, "lead", POST_LIST_LEADS, "NONE"));
                ArrayNode meta = out.putArray("meta");
                JsonNode rawMeta = config == null ? null : config.get("meta");
                if (rawMeta != null && rawMeta.isArray()) {
                    List<String> sent = HomeLayoutJson.texts(config, "meta");
                    META.stream().filter(sent::contains).forEach(meta::add);
                } else {
                    DEFAULT_META.forEach(meta::add);
                }
                out.put("dividers", bool(config, "dividers", false)); // 구분선은 켠 가젯만(기본 끔 — 2026-11-06 사용자)
                out.put("newBadgeHours", HomeLayoutJson.number(config, "newBadgeHours", 0, 0, NEW_BADGE_MAX));
                out.put("hotBadgeLikes", HomeLayoutJson.number(config, "hotBadgeLikes", 0, 0, HOT_BADGE_MAX));
                out.put("likes", oneOf(config, "likes", LIKES_STYLES, "TEXT"));
                out.put("rowSpacing", oneOf(config, "rowSpacing", ROW_SPACINGS, "NORMAL"));
                out.put("thumbShape", oneOf(config, "thumbShape", THUMB_SHAPES, "WIDE"));
                out.put("prefixPlace", oneOf(config, "prefixPlace", PREFIX_PLACES, "TITLE"));
                out.put("prefixShape", oneOf(config, "prefixShape", PREFIX_SHAPES, "DEFAULT"));
                out.put("mobilePages", HomeLayoutJson.number(config, "mobilePages", 1, 1, MOBILE_PAGES_MAX));
                out.put("mobilePageSize", HomeLayoutJson.number(config, "mobilePageSize", MOBILE_PAGE_SIZE_DEFAULT, MOBILE_PAGE_SIZE_MIN, MOBILE_PAGE_SIZE_MAX));
                ArrayNode exclude = out.putArray("excludeBoardIds"); // 대상이 ALL 이 아니어도 저장 값은 그대로 보인다(다른 범위면 공개 읽기가 무시)
                excludeBoards(config).forEach(exclude::add);
                ArrayNode tabs = out.putArray("tagTabs"); // 태그 탭(post-tags-contract) — 비면 탭 없음
                tagTabs(config).forEach(tabs::add);
                ArrayNode prefixes = out.putArray("prefixNames"); // 말머리로 거르기 — 비면 거르지 않음
                prefixNames(config).forEach(prefixes::add);
            }
            case "BOARD_CARDS" -> {
                out.put("cardHead", cardHead(config));
                out.put("outline", bool(config, "outline", false));
                out.put("dividers", bool(config, "dividers", false));
                out.put("leadPlaceholder", bool(config, "leadPlaceholder", true)); // 대표 글 사진 자리를 늘 둔다(사진 없으면 「이미지 없음」 — 2026-11-06 사용자)
                int columns = intOrDigit(config, "columns");
                if (columns == 2 || columns == 3) {
                    out.put("columns", columns);
                } else {
                    out.put("columns", "AUTO");
                }
            }
            case "HIGHLIGHT" -> {
                out.put("lead", oneOf(config, "lead", HIGHLIGHT_LEADS, "HERO"));
                out.put("thumbs", oneOf(config, "thumbs", HIGHLIGHT_THUMBS, "ALL"));
                out.put("place", highlightPlace(config));
                out.put("showAuthor", bool(config, "showAuthor", true)); // 작성자(아바타·닉네임) 보이기 — 칸이 없는 옛 가젯도 켬(feed-debate-counts-contract)
                out.put("narrow", oneOf(config, "narrow", HIGHLIGHT_NARROWS, "DEFAULT")); // 좁은 칸 모양(home-news-contract)
            }
            case "QUICK_LINKS" -> {
                out.put("shape", oneOf(config, "shape", QUICK_SHAPES, "PILL"));
                ArrayNode items = out.putArray("items");
                JsonNode raw = config == null ? null : config.get("items");
                if (raw != null && raw.isArray()) {
                    for (JsonNode it : raw) {
                        String kind = HomeLayoutJson.text(it, "kind", null);
                        if (kind == null || !QUICK_KINDS.contains(kind) || items.size() >= QUICK_LINK_MAX) {
                            continue;
                        }
                        ObjectNode item = items.addObject().put("label", cut(HomeLayoutJson.text(it, "label", ""), QUICK_LABEL_MAX)).put("kind", kind);
                        if ("BOARD".equals(kind) || "PATH".equals(kind)) {
                            item.put("value", HomeLayoutJson.text(it, "value", ""));
                        } else {
                            item.putNull("value");
                        }
                    }
                }
            }
            case "NOTICE_TEXT" -> {
                out.put("text", cut(HomeLayoutJson.text(config, "text", ""), NOTICE_MAX));
                out.put("format", oneOf(config, "format", NOTICE_FORMATS, "PLAIN"));
            }
            case GadgetKinds.AD -> {
                out.put("adType", oneOf(config, "adType", AD_TYPES, AD_TYPE_DEFAULT));
                out.put("whenEmpty", adWhenEmpty(config)); // 광고가 없을 때(칸이 없는 옛 가젯은 HIDE — ad-gadget-fallback-contract)
                ObjectNode fallback = adFallback(config);
                if (fallback == null) {
                    out.putNull("fallback");
                } else {
                    out.set("fallback", fallback);
                }
            }
            case GadgetKinds.AD_TEXT_LINE -> out.put("look", oneOf(config, "look", TEXT_LINE_LOOKS, "BAND"));
            case "GROUP_BUY" -> out.put("shape", oneOf(config, "shape", GROUP_BUY_SHAPES, "CAROUSEL"));
            case GadgetKinds.HOT_DEALS -> {
                ArrayNode boards = out.putArray("boards");
                GadgetKinds.hotDealsBoards(config).forEach(boards::add);
                out.put("thumbnails", bool(config, "thumbnails", true)); // 줄 사진 — 칸이 없는 옛 가젯도 켬
                out.put("newBadge", bool(config, "newBadge", true)); // 새 글 N — 칸이 없는 옛 가젯도 켬
                out.put("adTop", bool(config, "adTop", false)); // 광고 핫딜 위에 보이기 — 기본 끔
                out.put("dates", bool(config, "dates", true)); // 줄 날짜 보이기 — 기본 켬(홈·알뜰구매 모두, 사용자 2026-12-04)
            }
            case GadgetKinds.ADULT_POSTS -> {
                ArrayNode boards = out.putArray("boards"); // 성인 전용 게시판 slug(비면 모두 — adult-board-contract)
                GadgetKinds.adultPostsBoards(config).forEach(boards::add);
            }
            case GadgetKinds.IROBIT_TALK -> {
                // 주제마다 볼 게시판 ID(irobit-talk-contract) — 적힌 주제 줄만 주제 차례로. topics 가 없으면 칸도 없다(기본 게시판 — IrobitTalk.DEFAULT_SLUGS)
                Map<String, List<Long>> topics = IrobitTalk.configuredTopics(config);
                if (config != null && config.has("topics")) {
                    ArrayNode arr = out.putArray("topics");
                    IrobitTalk.TOPICS.stream().filter(topics::containsKey).forEach(key -> {
                        ArrayNode ids = arr.addObject().put("key", key).putArray("boardIds");
                        topics.get(key).forEach(id -> ids.add(Long.toString(id)));
                    });
                }
            }
            default -> {
            }
        }
        return out;
    }

    /**
     * 글 목록 가젯의 뺄 게시판({@code excludeBoardIds}, home-news-contract) — slug 모양({@link #isBoardSlug})인 것만, 겹치면 하나로(적은 차례), 최대 {@value #EXCLUDE_BOARDS_MAX}개.
     * 칸이 없거나 배열이 아니면 빈 목록. 있는 게시판인지는 보지 않는다(없는 게시판은 뺄 글이 없다). 대상 {@code ALL} 일 때만 쓰는 것은 읽는 쪽이 정한다.
     */
    public static List<String> excludeBoards(JsonNode config) {
        JsonNode raw = config == null ? null : config.get("excludeBoardIds");
        if (raw == null || !raw.isArray()) {
            return List.of();
        }
        Set<String> out = new LinkedHashSet<>();
        for (JsonNode v : raw) {
            String slug = v.isString() ? v.asString().strip() : null;
            if (isBoardSlug(slug) && out.size() < EXCLUDE_BOARDS_MAX) {
                out.add(slug);
            }
        }
        return List.copyOf(out);
    }

    /**
     * 글 목록 가젯의 태그 탭({@code tagTabs}, post-tags-contract) — 글자는 {@link PostTags} 로 정리하고 모양이 틀린 것·글자가 아닌 것은 버리며, 같은 태그(대소문자 무시)는 처음 것 하나(적은 차례),
     * 최대 {@value #TAG_TABS_MAX}개. 칸이 없거나 배열이 아니면 빈 목록(탭 없음).
     */
    public static List<String> tagTabs(JsonNode config) {
        JsonNode raw = config == null ? null : config.get("tagTabs");
        if (raw == null || !raw.isArray()) {
            return List.of();
        }
        Map<String, String> out = new LinkedHashMap<>();
        for (JsonNode v : raw) {
            String cleaned = v.isString() ? PostTags.clean(v.asString()) : "";
            if (PostTags.valid(cleaned) && out.size() < TAG_TABS_MAX) {
                out.putIfAbsent(PostTags.key(cleaned), cleaned);
            }
        }
        return new ArrayList<>(out.values());
    }

    /**
     * 글 목록 가젯의 말머리로 거르기({@code prefixNames}) — 글자 값만, 앞뒤 공백을 떼고 빈 것·{@value #PREFIX_NAME_MAX}자를 넘는 것은 버리며, 같은 이름({@link #prefixKey})은 처음 것 하나(적은 차례),
     * 최대 {@value #PREFIX_NAMES_MAX}개. 칸이 없거나 배열이 아니면 빈 목록(거르지 않음).
     */
    public static List<String> prefixNames(JsonNode config) {
        JsonNode raw = config == null ? null : config.get("prefixNames");
        if (raw == null || !raw.isArray()) {
            return List.of();
        }
        Map<String, String> out = new LinkedHashMap<>();
        for (JsonNode v : raw) {
            String name = v.isString() ? v.asString().strip() : "";
            if (!name.isEmpty() && name.length() <= PREFIX_NAME_MAX && out.size() < PREFIX_NAMES_MAX) {
                out.putIfAbsent(prefixKey(name), name);
            }
        }
        return new ArrayList<>(out.values());
    }

    /** 말머리 이름 비교 열쇠 — 앞뒤 공백을 떼고 소문자(「AI」·「ai」 를 같게). null 이면 빈 글자 */
    public static String prefixKey(String name) {
        return name == null ? "" : name.strip().toLowerCase(Locale.ROOT);
    }

    /** 광고 가젯의 「광고가 없을 때」 — 칸이 없거나 모르는 값이면 {@value #WHEN_EMPTY_HIDE} */
    public static String adWhenEmpty(JsonNode config) {
        return oneOf(config, "whenEmpty", WHEN_EMPTY, WHEN_EMPTY_HIDE);
    }

    /**
     * 광고 가젯의 저장된 대신 보일 내용({@code fallback}) — 종류별 칸만 다듬어 돌려준다. 칸이 없거나 모양이 틀리면 null(대신 보일 내용 없음 = 숨김처럼).
     * {@code {kind: ABOUT}} · {@code {kind: QUIET}} · {@code {kind: IMAGE, imageFileId, imageUrl, href}} · {@code {kind: TEXT, text, href}} · {@code {kind: POST, source}} — {@code href} 는 비었거나 틀리면 null(누를 수 없음).
     * {@code imageUrl} 은 관리자 저장이 파일에서 채운 공개 주소다(보낸 값은 믿지 않는다 — 제목 아이콘 {@code iconUpload} 와 같다).
     */
    public static ObjectNode adFallback(JsonNode config) {
        JsonNode raw = config == null ? null : config.get("fallback");
        if (raw == null || !raw.isObject()) {
            return null;
        }
        String kind = HomeLayoutJson.text(raw, "kind", null);
        if (kind == null || !FALLBACK_KINDS.contains(kind)) {
            return null;
        }
        ObjectNode out = HomeLayoutJson.object().put("kind", kind);
        switch (kind) {
            case FALLBACK_IMAGE -> {
                String fileId = HomeLayoutJson.text(raw, "imageFileId", null);
                String url = HomeLayoutJson.text(raw, "imageUrl", null);
                if (fileId == null || !GadgetStyles.FILE_ID.matcher(fileId).matches() || !GadgetStyles.publicUrl(url)) {
                    return null;
                }
                out.put("imageFileId", fileId).put("imageUrl", url).put("href", fallbackHref(HomeLayoutJson.text(raw, "href", null)));
            }
            case FALLBACK_TEXT -> {
                String text = HomeLayoutJson.text(raw, "text", "").strip();
                int length = text.codePointCount(0, text.length());
                if (length < 1 || length > FALLBACK_TEXT_MAX || text.chars().anyMatch(Character::isISOControl)) {
                    return null;
                }
                out.put("text", text).put("href", fallbackHref(HomeLayoutJson.text(raw, "href", null)));
            }
            case FALLBACK_POST -> {
                String source = HomeLayoutJson.text(raw, "source", null);
                if (source == null || !FALLBACK_SOURCES.contains(source)) {
                    return null;
                }
                out.put("source", source);
            }
            default -> {
            }
        }
        return out;
    }

    /** 대신 보일 내용의 누르면 갈 곳 — 비었거나 사이트 안 주소({@code /…})·{@code https://} 주소가 아니면 null(메뉴 외부 링크와 같은 규칙 {@link MenuRules#hrefProblem}) */
    public static String fallbackHref(String raw) {
        String href = raw == null ? "" : raw.strip();
        return href.isEmpty() || MenuRules.hrefProblem(href) != null ? null : href;
    }

    /** 게시판 slug 모양인가 — {@link BoardFields#SLUG} · {@value BoardFields#SLUG_MIN}~{@value BoardFields#SLUG_MAX}자(관리자 게시판 저장과 같은 규칙) */
    public static boolean isBoardSlug(String slug) {
        return slug != null && slug.length() >= BoardFields.SLUG_MIN && slug.length() <= BoardFields.SLUG_MAX && BoardFields.SLUG.matcher(slug).matches();
    }

    /**
     * 하이라이트 가젯이 쓸 곳({@code place} — {@code home}·{@code tips}·가젯 페이지 키, tips-contract 「결정」) — 칸이 없거나 모양이 틀리면 {@code home}.
     * 있는 곳인지는 보지 않는다(공개 읽기 {@code GadgetService} 가 없는 곳을 {@code home} 으로 읽는다). 시스템 페이지 TIPS 의 키는 {@code tips} 로 읽는다({@link HighlightPlaces#canonical}).
     */
    public static String highlightPlace(JsonNode config) {
        String raw = HomeLayoutJson.text(config, "place", null);
        return raw != null && HighlightPlaces.wellFormed(raw) ? HighlightPlaces.canonical(raw) : HighlightPlaces.HOME;
    }

    /** 게시판 카드의 카드 머리(로고·이름·「게시판 가기」)를 보이는가 — 칸이 없거나 불리언이 아니면 보인다 */
    public static boolean cardHead(JsonNode config) {
        JsonNode value = config == null ? null : config.get("cardHead");
        return value == null || !value.isBoolean() || value.asBoolean();
    }

    /** 이 사이트 안 경로인가 — {@code /} 로 시작하고 {@code //}·스킴·공백·제어 문자·역슬래시가 없고 {@value #PATH_MAX}자 이하(user-web {@code safePath} 와 같다) */
    public static boolean isSitePath(String value) {
        if (value == null || !value.startsWith("/") || value.startsWith("//") || value.length() > PATH_MAX) {
            return false;
        }
        if (value.chars().anyMatch(c -> Character.isWhitespace(c) || c == '\\' || c < 0x20)) {
            return false;
        }
        return !SCHEME.matcher(value).matches();
    }

    private static String oneOf(JsonNode config, String field, List<String> values, String fallback) {
        String v = HomeLayoutJson.text(config, field, null);
        return v != null && values.contains(v) ? v : fallback;
    }

    private static boolean bool(JsonNode config, String field, boolean fallback) {
        JsonNode value = config == null ? null : config.get(field);
        return value != null && value.isBoolean() ? value.asBoolean() : fallback;
    }

    /** 정수 또는 숫자 한 글자 칸(user-web 이 {@code 2}·{@code '2'} 를 같이 읽는다) — 아니면 -1 */
    private static int intOrDigit(JsonNode config, String field) {
        JsonNode value = config == null ? null : config.get(field);
        if (value == null) {
            return -1;
        }
        if (value.isIntegralNumber() && value.canConvertToInt()) {
            return value.asInt();
        }
        if (value.isString() && value.asString().matches("[0-9]")) {
            return Integer.parseInt(value.asString());
        }
        return -1;
    }

    private static String cut(String value, int max) {
        return value.codePointCount(0, value.length()) > max ? value.substring(0, value.offsetByCodePoints(0, max)) : value;
    }
}
