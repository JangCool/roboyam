package com.community.home.service;

import com.community.highlight.service.HighlightPlaces;
import com.community.irobittalk.service.IrobitTalk;
import com.community.post.service.PostTags;
import com.community.zconfiguration.message.MessageRef;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * 저장 요청의 가젯 칸 검사 — ⚙ 설정 창의 「내용」({@code config}) · 「모양」({@code style}) · 제목(gadget-page-contract 「가젯 설정」 2026-10-30). 칸·범위의 원천은 {@link GadgetConfigs}·{@link GadgetStyles}.
 * 보낸 칸만 본다 — 검사를 통과한 칸만 담은 덮을 조각을 돌려주고(저장 값의 다른 칸은 그대로), 틀린 칸은 경로({@code gadgets[i].config.<칸>}·{@code gadgets[i].style.<칸>})로 모은다.
 * 칸이 없거나 JSON {@code null} 이면 보내지 않은 것으로 본다. 내용 설정 조각의 맨 위 칸이 JSON {@code null} 이면 「저장 값에서 지움」이다(지금은 {@code cardStyle} BASIC 만). 표에 없는 칸(예: {@code badge}·{@code rank})은 버린다.
 * 칸 사이 규칙(기간 탭은 인기 순일 때만 · 직접 고르기는 게시판 1개 이상)은 저장 값에 덮은 결과로 본다.
 */
final class GadgetPatches {

    /** 직접 고른 게시판 slug 하나의 글자 수 한도 */
    static final int SLUG_MAX = 50;

    private GadgetPatches() {
    }

    /**
     * 제목 — 앞뒤 공백을 떼고 1~40자 · 제어 문자 없음
     * @return 다듬은 제목, 틀리면 null(경로 {@code path.title} 에 모은다)
     */
    static String title(String raw, String path, Map<String, MessageRef> fields) {
        String title = raw == null ? "" : raw.strip();
        if (title.isEmpty() || length(title) > GadgetKinds.TITLE_MAX || title.chars().anyMatch(Character::isISOControl)) {
            fields.put(path + ".title", new MessageRef("homeLayout.gadget.title", String.valueOf(GadgetKinds.TITLE_MAX)));
            return null;
        }
        return title;
    }

    /**
     * 꾸미기 조각
     *
     * @param current 지금 꾸미기(저장 값 · 시드 · 새 가젯이면 테마 기본) — {@code empty} 안쪽 칸을 합칠 때 쓴다
     * @return 덮을 칸(보낸 것이 없거나 틀렸으면 null)
     */
    static ObjectNode style(JsonNode raw, JsonNode current, String path, Map<String, MessageRef> fields) {
        return style(raw, current, id -> Optional.empty(), path, fields);
    }

    /**
     * @param iconFile 올린 제목 아이콘 파일 번호 → {@code {fileId, url, svg}}(용도 GADGET_ICON 인 파일이 있을 때) — 보낸 {@code iconUpload} 의 주소·SVG 여부는 믿지 않고 이것으로 채운다
     */
    static ObjectNode style(JsonNode raw, JsonNode current, Function<String, Optional<ObjectNode>> iconFile, String path, Map<String, MessageRef> fields) {
        if (raw == null || raw.isNull()) {
            return null;
        }
        String base = path + ".style";
        if (!raw.isObject()) {
            fields.put(base, new MessageRef("homeLayout.gadget.style.option"));
            return null;
        }
        int errors = fields.size();
        ObjectNode out = HomeLayoutJson.object();
        if (raw.has("icon")) {
            JsonNode icon = raw.get("icon");
            if (icon.isNull()) {
                out.putNull("icon");
            } else if (icon.isString() && GadgetStyles.ICON.matcher(icon.asString()).matches()) {
                out.put("icon", icon.asString());
            } else {
                fields.put(base + ".icon", new MessageRef("homeLayout.gadget.style.icon"));
            }
        }
        option(raw, out, "headerStyle", GadgetStyles.HEADER_STYLES, base, "homeLayout.gadget.style.option", fields);
        option(raw, out, "titleSize", GadgetStyles.TITLE_SIZES, base, "homeLayout.gadget.style.option", fields);
        option(raw, out, "cardLook", GadgetStyles.CARD_LOOKS, base, "homeLayout.gadget.style.option", fields);
        option(raw, out, "mobileFold", GadgetStyles.MOBILE_FOLDS, base, "homeLayout.gadget.style.option", fields);
        option(raw, out, "bottomSpace", GadgetStyles.BOTTOM_SPACES, base, "homeLayout.gadget.style.option", fields);
        color(raw, out, "titleColor", base, fields);
        color(raw, out, "cardColor", base, fields);
        // 제목 아이콘(gadget-page-contract 「가젯 제목 아이콘」) — 보이기 · 출처 · 바탕 · 색 · Tabler 한 개 · 올린 파일
        if (present(raw, "iconShow")) {
            if (raw.get("iconShow").isBoolean()) {
                out.put("iconShow", raw.get("iconShow").asBoolean());
            } else {
                fields.put(base + ".iconShow", new MessageRef("homeLayout.gadget.style.option"));
            }
        }
        option(raw, out, "iconSource", GadgetStyles.ICON_SOURCES, base, "homeLayout.gadget.style.option", fields);
        option(raw, out, "iconBg", GadgetStyles.ICON_BGS, base, "homeLayout.gadget.style.option", fields);
        color(raw, out, "iconColor", base, fields);
        if (raw.has("iconTabler")) {
            JsonNode tabler = raw.get("iconTabler");
            ObjectNode read = tabler.isNull() ? null : GadgetStyles.tabler(tabler);
            if (tabler.isNull()) {
                out.putNull("iconTabler");
            } else if (read == null) {
                fields.put(base + ".iconTabler", new MessageRef("homeLayout.gadget.style.icon"));
            } else {
                out.set("iconTabler", read);
            }
        }
        if (raw.has("iconUpload")) {
            JsonNode upload = raw.get("iconUpload");
            if (upload.isNull()) {
                out.putNull("iconUpload");
            } else {
                String fileId = upload.isObject() ? HomeLayoutJson.text(upload, "fileId", null) : null;
                Optional<ObjectNode> found = fileId != null && GadgetStyles.FILE_ID.matcher(fileId).matches() ? iconFile.apply(fileId) : Optional.empty();
                if (found.isPresent()) {
                    out.set("iconUpload", found.get());
                } else {
                    fields.put(base + ".iconUpload", new MessageRef("homeLayout.gadget.style.iconFile"));
                }
            }
        }
        if (present(raw, "subtitle")) {
            String subtitle = line(raw.get("subtitle"), GadgetStyles.SUBTITLE_MAX);
            if (subtitle == null) {
                fields.put(base + ".subtitle", new MessageRef("homeLayout.gadget.style.subtitle", String.valueOf(GadgetStyles.SUBTITLE_MAX)));
            } else {
                out.put("subtitle", subtitle);
            }
        }
        if (present(raw, "empty")) {
            JsonNode empty = raw.get("empty");
            if (!empty.isObject()) {
                fields.put(base + ".empty", new MessageRef("homeLayout.gadget.style.option"));
            } else {
                JsonNode was = current == null ? null : current.get("empty");
                ObjectNode e = was != null && was.isObject() ? (ObjectNode) was.deepCopy() : HomeLayoutJson.object();
                for (String flag : List.of("keep", "message")) {
                    if (present(empty, flag)) {
                        if (empty.get(flag).isBoolean()) {
                            e.put(flag, empty.get(flag).asBoolean());
                        } else {
                            fields.put(base + ".empty." + flag, new MessageRef("homeLayout.gadget.style.option"));
                        }
                    }
                }
                if (present(empty, "text")) {
                    String text = line(empty.get("text"), GadgetStyles.EMPTY_TEXT_MAX);
                    if (text == null) {
                        fields.put(base + ".empty.text", new MessageRef("homeLayout.gadget.style.emptyText", String.valueOf(GadgetStyles.EMPTY_TEXT_MAX)));
                    } else {
                        e.put("text", text);
                    }
                }
                out.set("empty", e);
            }
        }
        return fields.size() > errors || out.isEmpty() ? null : out;
    }

    /**
     * 내용 설정 조각 — 그 종류의 표 칸만
     *
     * @param current     지금 설정(저장 값 · 시드 · 새 가젯의 처음 값) — 칸 사이 규칙을 볼 때 쓴다
     * @param place       가젯이 놓인 자리(고를 수 있는 대상 게시판 범위)
     * @param boardExists 바로가기 {@code BOARD} 항목의 게시판 slug 가 있는가
     * @return 덮을 칸(보낸 것이 없거나 틀렸으면 null)
     */
    static ObjectNode config(String type, JsonNode raw, JsonNode current, GadgetConfigs.Place place, Predicate<String> boardExists, String path,
                             Map<String, MessageRef> fields) {
        return config(type, raw, current, place, boardExists, boardExists, path, fields);
    }

    /**
     * @param dealBoard 종류만의 게시판 칸 {@code boards} 의 slug 가 맞는 게시판인가 — 핫딜 가젯이면 핫딜 게시판(kind DEAL), 19금 전용 가젯({@code ADULT_POSTS})이면
     *                  성인 전용 게시판(V226). 부르는 쪽이 종류에 맞는 판정을 넘긴다
     */
    static ObjectNode config(String type, JsonNode raw, JsonNode current, GadgetConfigs.Place place, Predicate<String> boardExists, Predicate<String> dealBoard,
                             String path, Map<String, MessageRef> fields) {
        return config(type, raw, current, place, boardExists, dealBoard, id -> Optional.empty(), path, fields);
    }

    /**
     * @param imageFile 광고 가젯 대신 보일 그림의 파일 번호 → {@code {imageFileId, imageUrl}}(용도 GADGET_IMAGE 인 파일이 있을 때) — 보낸 주소는 믿지 않고 이것으로 채운다
     */
    static ObjectNode config(String type, JsonNode raw, JsonNode current, GadgetConfigs.Place place, Predicate<String> boardExists, Predicate<String> dealBoard,
                             Function<String, Optional<ObjectNode>> imageFile, String path, Map<String, MessageRef> fields) {
        if (!GadgetConfigs.settable(type) || raw == null || raw.isNull()) {
            return null;
        }
        String base = path + ".config.";
        if (!raw.isObject()) {
            fields.put(path + ".config", new MessageRef("homeLayout.gadget.config.option"));
            return null;
        }
        int errors = fields.size();
        ObjectNode out = HomeLayoutJson.object();
        GadgetConfigs.Count count = GadgetConfigs.count(type);
        if (count != null && present(raw, count.field())) {
            Integer n = integer(raw.get(count.field()));
            if (n == null || n < count.min() || n > count.max()) {
                fields.put(base + count.field(), new MessageRef("perBoard".equals(count.field()) ? "homeLayout.gadget.config.perBoard" : "homeLayout.gadget.config.count",
                        String.valueOf(count.min()), String.valueOf(count.max())));
            } else {
                out.put(count.field(), n);
            }
        }
        List<String> sorts = GadgetConfigs.sorts(type);
        if (!sorts.isEmpty()) {
            String sortMessage = switch (type) {
                case "GROUP_BUY" -> "homeLayout.gadget.config.sort";
                case GadgetKinds.HOT_DEALS -> "homeLayout.gadget.config.hotDealSort";
                default -> "homeLayout.gadget.config.postSort";
            };
            option(raw, out, "sort", sorts, base.substring(0, base.length() - 1), sortMessage, fields);
        }
        if (GadgetConfigs.boards(type)) {
            boards(raw, current, place, base, out, fields);
        }
        String opt = "homeLayout.gadget.config.option";
        String at = base.substring(0, base.length() - 1);
        if (GadgetConfigs.hover(type)) {
            bool(raw, out, "hover", base, fields); // 마우스 올림 효과(항목이 있는 종류 공통 — 표에 없는 종류는 버린다)
            if (place == GadgetConfigs.Place.PAGE) {
                bool(raw, out, "pageHead", base, fields); // 제목 카드에 넣기 — 가젯 페이지만(홈·게시판 레이아웃에서 온 값은 버린다)
            }
        }
        if (GadgetConfigs.cardStyle(type) && present(raw, "cardStyle")) {
            // 가젯 유형(기본형·카드형) — BASIC 은 저장 값에서 키를 지운다(조각에 JSON null — 덮는 쪽이 지운다), 목록 밖은 칸 오류(config.cardStyle)
            option(raw, out, "cardStyle", GadgetConfigs.CARD_STYLES, at, opt, fields);
            if (GadgetConfigs.CARD_STYLE_BASIC.equals(out.path("cardStyle").asString(""))) {
                out.putNull("cardStyle");
            }
        }
        switch (type) {
            case "POST_LIST" -> {
                String sort = out.has("sort") ? out.get("sort").asString() : HomeLayoutJson.text(current, "sort", "LATEST");
                if (present(raw, "periodTabs")) {
                    JsonNode tabs = raw.get("periodTabs");
                    if (!tabs.isBoolean()) {
                        fields.put(base + "periodTabs", new MessageRef(opt));
                    } else if (tabs.asBoolean() && !"POPULAR".equals(sort)) {
                        fields.put(base + "periodTabs", new MessageRef("homeLayout.gadget.config.periodTabs"));
                    } else {
                        out.put("periodTabs", tabs.asBoolean());
                    }
                } else if (out.has("sort") && !"POPULAR".equals(sort)) {
                    out.put("periodTabs", false);
                }
                option(raw, out, "rowStyle", GadgetConfigs.ROW_STYLES, at, opt, fields);
                intOption(raw, out, "columns", List.of(1, 2), base, fields);
                option(raw, out, "thumbnail", GadgetConfigs.THUMBNAILS, at, opt, fields);
                intOption(raw, out, "titleLines", List.of(0, 1, 2), base, fields);
                option(raw, out, "lead", GadgetConfigs.POST_LIST_LEADS, at, opt, fields);
                // 레이아웃 유형 옵션(home-news-contract) — 추천 표시 · 줄 여백 · 모바일 쪽 넘기기
                option(raw, out, "likes", GadgetConfigs.LIKES_STYLES, at, opt, fields);
                option(raw, out, "rowSpacing", GadgetConfigs.ROW_SPACINGS, at, opt, fields);
                option(raw, out, "thumbShape", GadgetConfigs.THUMB_SHAPES, at, opt, fields); // 줄 사진 모양(처음 WIDE)
                option(raw, out, "prefixPlace", GadgetConfigs.PREFIX_PLACES, at, opt, fields); // 말머리 자리(처음 TITLE)
                option(raw, out, "prefixShape", GadgetConfigs.PREFIX_SHAPES, at, opt, fields); // 말머리 모양(처음 DEFAULT)
                range(raw, out, "mobilePages", 1, GadgetConfigs.MOBILE_PAGES_MAX, base, fields);
                range(raw, out, "mobilePageSize", GadgetConfigs.MOBILE_PAGE_SIZE_MIN, GadgetConfigs.MOBILE_PAGE_SIZE_MAX, base, fields);
                if (present(raw, "excludeBoardIds")) {
                    excludeBoards(raw.get("excludeBoardIds"), base, out, fields);
                }
                if (present(raw, "tagTabs")) {
                    tagTabs(raw.get("tagTabs"), base, out, fields);
                }
                if (present(raw, "prefixNames")) {
                    prefixNames(raw.get("prefixNames"), base, out, fields);
                }
                if (present(raw, "meta")) {
                    JsonNode meta = raw.get("meta");
                    Set<String> keys = new LinkedHashSet<>();
                    boolean bad = !meta.isArray();
                    if (!bad) {
                        for (JsonNode m : meta) {
                            if (!m.isString() || !GadgetConfigs.META.contains(m.asString())) {
                                bad = true;
                            } else {
                                keys.add(m.asString());
                            }
                        }
                    }
                    if (bad) {
                        fields.put(base + "meta", new MessageRef(opt));
                    } else {
                        ArrayNode arr = out.putArray("meta");
                        GadgetConfigs.META.stream().filter(keys::contains).forEach(arr::add);
                    }
                }
                bool(raw, out, "dividers", base, fields);
                range(raw, out, "newBadgeHours", 0, GadgetConfigs.NEW_BADGE_MAX, base, fields);
                range(raw, out, "hotBadgeLikes", 0, GadgetConfigs.HOT_BADGE_MAX, base, fields);
            }
            case "BOARD_CARDS" -> {
                bool(raw, out, "cardHead", base, fields);
                bool(raw, out, "outline", base, fields);
                bool(raw, out, "dividers", base, fields);
                bool(raw, out, "leadPlaceholder", base, fields);
                if (present(raw, "columns")) {
                    JsonNode c = raw.get("columns");
                    Integer n = integer(c);
                    if (c.isString() && "AUTO".equals(c.asString())) {
                        out.put("columns", "AUTO");
                    } else if (n != null && (n == 2 || n == 3)) {
                        out.put("columns", n);
                    } else {
                        fields.put(base + "columns", new MessageRef(opt));
                    }
                }
            }
            case "HIGHLIGHT" -> {
                option(raw, out, "lead", GadgetConfigs.HIGHLIGHT_LEADS, at, opt, fields);
                option(raw, out, "thumbs", GadgetConfigs.HIGHLIGHT_THUMBS, at, opt, fields);
                option(raw, out, "narrow", GadgetConfigs.HIGHLIGHT_NARROWS, at, opt, fields); // 좁은 칸 모양(home-news-contract)
                bool(raw, out, "showAuthor", base, fields); // 작성자(아바타·닉네임) 보이기 — 끄면 날짜만 남는다(feed-debate-counts-contract)
                // 놓일 곳 키(tips-contract 「결정」) — 모양만 본다. 없는 곳(지운 가젯 페이지 등)은 공개 읽기가 home 으로 읽는다
                if (present(raw, "place")) {
                    JsonNode key = raw.get("place");
                    if (key.isString() && HighlightPlaces.wellFormed(key.asString())) {
                        out.put("place", HighlightPlaces.canonical(key.asString())); // 시스템 페이지 TIPS 의 키는 tips 곳으로 저장
                    } else {
                        fields.put(base + "place", new MessageRef(opt));
                    }
                }
            }
            case "QUICK_LINKS" -> {
                option(raw, out, "shape", GadgetConfigs.QUICK_SHAPES, at, opt, fields);
                if (present(raw, "items")) {
                    quickLinks(raw.get("items"), boardExists, base, out, fields);
                }
            }
            case "NOTICE_TEXT" -> {
                if (present(raw, "text")) {
                    String text = raw.get("text").isString() ? raw.get("text").asString().strip() : null;
                    if (text == null || length(text) > GadgetConfigs.NOTICE_MAX
                            || text.chars().anyMatch(c -> Character.isISOControl(c) && c != '\n' && c != '\r' && c != '\t')) {
                        fields.put(base + "text", new MessageRef("homeLayout.gadget.config.text", String.valueOf(GadgetConfigs.NOTICE_MAX)));
                    } else {
                        out.put("text", text);
                    }
                }
                option(raw, out, "format", GadgetConfigs.NOTICE_FORMATS, at, opt, fields);
            }
            case GadgetKinds.AD -> {
                option(raw, out, "adType", GadgetConfigs.AD_TYPES, at, opt, fields);
                adWhenEmpty(raw, current, imageFile, base, out, fields);
            }
            case GadgetKinds.ADULT_POSTS -> {
                // 19금 전용 가젯(adult-board-contract) — 성인 전용 게시판 slug 0~20(비면 모두)
                if (present(raw, "boards")) {
                    kindBoards(raw.get("boards"), dealBoard, base, "homeLayout.gadget.config.adultBoards", out, fields);
                }
            }
            case GadgetKinds.HOT_DEALS -> {
                if (present(raw, "boards")) {
                    hotDealBoards(raw.get("boards"), dealBoard, base, out, fields);
                }
                bool(raw, out, "thumbnails", base, fields); // 줄 사진 보이기(기본 켬)
                bool(raw, out, "newBadge", base, fields); // 새 글 N 보이기(기본 켬)
                bool(raw, out, "adTop", base, fields); // 광고 핫딜 위에 보이기(기본 끔)
                bool(raw, out, "dates", base, fields); // 줄 날짜 보이기(기본 켬)
            }
            case "GROUP_BUY" -> {
                option(raw, out, "shape", GadgetConfigs.GROUP_BUY_SHAPES, at, opt, fields); // 한 장씩 넘기기 · 여러 장 나란히
            }
            case GadgetKinds.IROBIT_TALK -> {
                // IROBIT 한 줄 토크(irobit-talk-contract) — 주제마다 볼 게시판(통째로 바꾼다). dealBoard = 질문을 둘 수 있는 게시판인가(게시판 ID 글자)
                // 빈 배열은 「보내지 않음」과 같다 — 저장 값(처음엔 기본 게시판)을 그대로 둔다(편집기에서 새로 넣은 가젯)
                if (present(raw, "topics") && !(raw.get("topics").isArray() && raw.get("topics").isEmpty())) {
                    irobitTalkTopics(raw.get("topics"), dealBoard, base, out, fields);
                }
            }
            default -> {
            }
        }
        return fields.size() > errors || out.isEmpty() ? null : out;
    }

    /**
     * IROBIT 한 줄 토크 가젯의 {@code topics} — 배열(최대 3줄), 줄마다 {@code key}(COMMUNITY · AI_ROBOT · STOCK, 겹치지 않음) · {@code boardIds}(게시판 ID 글자 또는 정수 0~20개,
     * 있고 질문을 둘 수 있는 게시판 — 켜진 일반 게시판 · 성인 전용·익명·모든 글 비밀 아님). 틀리면 {@code config.topics}. 저장은 주제 차례 · 겹침 없이 · ID 는 글자로.
     * 빠진 주제는 기본 게시판({@link IrobitTalk#DEFAULT_SLUGS})을 읽고, {@code boardIds} 를 비운 주제는 질문을 보이지 않는다.
     */
    private static void irobitTalkTopics(JsonNode raw, Predicate<String> talkBoard, String base, ObjectNode out, Map<String, MessageRef> fields) {
        MessageRef bad = new MessageRef("homeLayout.gadget.config.irobitTalkTopics", String.valueOf(IrobitTalk.TOPIC_BOARDS_MAX));
        if (!raw.isArray() || raw.size() > IrobitTalk.TOPICS.size()) {
            fields.put(base + "topics", bad);
            return;
        }
        Map<String, List<String>> picked = new LinkedHashMap<>();
        for (JsonNode t : raw) {
            JsonNode keyNode = t == null || !t.isObject() ? null : t.get("key");
            String key = keyNode != null && keyNode.isString() ? keyNode.asString().strip() : null;
            if (!IrobitTalk.isTopic(key) || picked.containsKey(key)) {
                fields.put(base + "topics", bad);
                return;
            }
            JsonNode ids = t.get("boardIds");
            Set<String> set = new LinkedHashSet<>();
            if (ids != null && !ids.isNull()) {
                if (!ids.isArray()) {
                    fields.put(base + "topics", bad);
                    return;
                }
                for (JsonNode v : ids) {
                    Long id = IrobitTalk.boardId(v);
                    if (id == null || !talkBoard.test(Long.toString(id))) {
                        fields.put(base + "topics", bad);
                        return;
                    }
                    set.add(Long.toString(id));
                }
            }
            if (set.size() > IrobitTalk.TOPIC_BOARDS_MAX) {
                fields.put(base + "topics", bad);
                return;
            }
            picked.put(key, List.copyOf(set));
        }
        ArrayNode arr = out.putArray("topics");
        IrobitTalk.TOPICS.stream().filter(picked::containsKey).forEach(key -> {
            ArrayNode boardIds = arr.addObject().put("key", key).putArray("boardIds");
            picked.get(key).forEach(boardIds::add);
        });
    }

    /**
     * 광고 가젯의 「광고가 없을 때」(ad-gadget-fallback-contract) — {@code whenEmpty} HIDE·KEEP·FALLBACK, {@code fallback} 은 덮은 결과가 FALLBACK 일 때만 보고 저장한다
     * (다른 값이면 보낸 {@code fallback} 은 버린다 — 저장된 것은 그대로 남아 FALLBACK 으로 돌아오면 다시 쓴다). FALLBACK 인데 보낸 것도 저장된 것도 없으면 {@code config.fallback}.
     * 보낸 {@code fallback} 은 통째로 바꾼다(안쪽 칸을 합치지 않는다).
     *
     * <ul>
     *   <li>{@code kind} ABOUT·QUIET·IMAGE·TEXT·POST(틀리면 {@code config.fallback.kind})</li>
     *   <li>IMAGE: {@code imageFileId} 올린 GADGET_IMAGE 파일(틀리면 {@code config.fallback.imageFileId}) · {@code href} 선택</li>
     *   <li>TEXT: {@code text} 앞뒤 공백을 떼고 1~{@value GadgetConfigs#FALLBACK_TEXT_MAX}자 · 제어 문자 없음(틀리면 {@code config.fallback.text}) · {@code href} 선택</li>
     *   <li>POST: {@code source} HIGHLIGHT·NOTICE(틀리면 {@code config.fallback.source})</li>
     *   <li>{@code href}: 비우면(없음 · null · 빈 글자) 누를 수 없음, 있으면 사이트 안 주소({@code /…}, {@code //} 금지) 또는 {@code https://}(틀리면 {@code config.fallback.href})</li>
     * </ul>
     */
    private static void adWhenEmpty(JsonNode raw, JsonNode current, Function<String, Optional<ObjectNode>> imageFile, String base, ObjectNode out,
                                    Map<String, MessageRef> fields) {
        String opt = "homeLayout.gadget.config.option";
        option(raw, out, "whenEmpty", GadgetConfigs.WHEN_EMPTY, base.substring(0, base.length() - 1), opt, fields);
        if (fields.containsKey(base + "whenEmpty")) {
            return;
        }
        String whenEmpty = out.has("whenEmpty") ? out.get("whenEmpty").asString() : GadgetConfigs.adWhenEmpty(current);
        if (!GadgetConfigs.WHEN_EMPTY_FALLBACK.equals(whenEmpty)) {
            return;
        }
        if (!present(raw, "fallback")) {
            if (GadgetConfigs.adFallback(current) == null) {
                fields.put(base + "fallback", new MessageRef("homeLayout.gadget.config.fallback"));
            }
            return;
        }
        JsonNode sent = raw.get("fallback");
        String at = base + "fallback.";
        String kind = sent.isObject() ? HomeLayoutJson.text(sent, "kind", null) : null;
        if (kind == null || !GadgetConfigs.FALLBACK_KINDS.contains(kind)) {
            fields.put(at + "kind", new MessageRef(opt));
            return;
        }
        int errors = fields.size();
        ObjectNode fb = HomeLayoutJson.object().put("kind", kind);
        switch (kind) {
            case GadgetConfigs.FALLBACK_IMAGE -> {
                String fileId = HomeLayoutJson.text(sent, "imageFileId", null);
                Optional<ObjectNode> found = fileId != null && GadgetStyles.FILE_ID.matcher(fileId).matches() ? imageFile.apply(fileId) : Optional.empty();
                if (found.isPresent()) {
                    fb.setAll(found.get());
                } else {
                    fields.put(at + "imageFileId", new MessageRef("homeLayout.gadget.config.fallbackImage"));
                }
                fallbackHref(sent, fb, at, fields);
            }
            case GadgetConfigs.FALLBACK_TEXT -> {
                String text = sent.path("text").isString() ? sent.get("text").asString().strip() : "";
                if (text.isEmpty() || length(text) > GadgetConfigs.FALLBACK_TEXT_MAX || text.chars().anyMatch(Character::isISOControl)) {
                    fields.put(at + "text", new MessageRef("homeLayout.gadget.config.fallbackText", String.valueOf(GadgetConfigs.FALLBACK_TEXT_MAX)));
                } else {
                    fb.put("text", text);
                }
                fallbackHref(sent, fb, at, fields);
            }
            case GadgetConfigs.FALLBACK_POST -> {
                String source = HomeLayoutJson.text(sent, "source", null);
                if (source == null || !GadgetConfigs.FALLBACK_SOURCES.contains(source)) {
                    fields.put(at + "source", new MessageRef(opt));
                } else {
                    fb.put("source", source);
                }
            }
            default -> {
            }
        }
        if (fields.size() == errors) {
            out.set("fallback", fb);
        }
    }

    /** 대신 보일 내용의 {@code href} — 비우면 null(누를 수 없음), 있으면 사이트 안 주소 또는 https 주소 */
    private static void fallbackHref(JsonNode sent, ObjectNode fb, String at, Map<String, MessageRef> fields) {
        JsonNode v = sent.get("href");
        if (v == null || v.isNull() || v.isString() && v.asString().isBlank()) {
            fb.putNull("href");
            return;
        }
        String href = v.isString() ? GadgetConfigs.fallbackHref(v.asString()) : null;
        if (href == null) {
            fields.put(at + "href", new MessageRef("homeLayout.gadget.config.fallbackHref"));
        } else {
            fb.put("href", href);
        }
    }

    /** 대상 게시판 {@code boardScope}·{@code boardIds} — 범위는 그 자리에서 고를 수 있는 것만, 직접 고르기(PICK)는 덮은 결과에 게시판이 1~20개 */
    private static void boards(JsonNode raw, JsonNode current, GadgetConfigs.Place place, String base, ObjectNode out, Map<String, MessageRef> fields) {
        boolean scopeSent = present(raw, "boardScope");
        String scope = null;
        boolean bad = false;
        if (scopeSent) {
            JsonNode s = raw.get("boardScope");
            scope = s.isString() ? s.asString() : null;
            if (scope == null || !GadgetConfigs.SCOPES.contains(scope) || !place.allows(scope)) {
                fields.put(base + "boardScope", new MessageRef("homeLayout.gadget.config.boardScope"));
                bad = true;
            }
        }
        List<String> slugs = null;
        String idsMessage = "homeLayout.gadget.config.boardIds";
        if (present(raw, "boardIds")) {
            JsonNode ids = raw.get("boardIds");
            Set<String> picked = new LinkedHashSet<>();
            boolean badIds = !ids.isArray();
            if (!badIds) {
                for (JsonNode v : ids) {
                    String slug = v.isString() ? v.asString().strip() : "";
                    if (slug.isEmpty() || slug.length() > SLUG_MAX) {
                        badIds = true;
                    } else {
                        picked.add(slug);
                    }
                }
            }
            if (badIds || picked.size() > GadgetConfigs.BOARD_PICK_MAX) {
                fields.put(base + "boardIds", new MessageRef(idsMessage, String.valueOf(GadgetConfigs.BOARD_PICK_MAX)));
                bad = true;
            } else {
                slugs = List.copyOf(picked);
            }
        }
        if (bad) {
            return;
        }
        String effective = scopeSent ? scope : GadgetConfigs.scope(current);
        if (GadgetConfigs.PICK.equals(effective)) {
            List<String> ids = slugs != null ? slugs : HomeLayoutJson.texts(current, "boardIds");
            if (ids.isEmpty()) {
                fields.put(base + "boardIds", new MessageRef(idsMessage, String.valueOf(GadgetConfigs.BOARD_PICK_MAX)));
                return;
            }
            if (scopeSent) {
                out.put("boardScope", scope);
            }
            if (slugs != null || scopeSent) {
                ArrayNode arr = out.putArray("boardIds");
                ids.forEach(arr::add);
            }
        } else if (scopeSent || slugs != null) {
            if (scopeSent) {
                out.put("boardScope", scope);
            }
            out.putArray("boardIds");
        }
    }

    /**
     * 글 목록 가젯의 뺄 게시판 {@code excludeBoardIds}(home-news-contract) — 게시판 slug 모양({@link GadgetConfigs#isBoardSlug}) 0~20개, 겹치면 하나로(적은 차례).
     * 있는 게시판인지는 보지 않는다(대상 게시판 {@code boardIds} 와 같다 — 없는 게시판은 뺄 글이 없다). 대상 범위가 {@code ALL} 이 아니어도 저장한다(공개 읽기가 무시).
     */
    private static void excludeBoards(JsonNode raw, String base, ObjectNode out, Map<String, MessageRef> fields) {
        MessageRef bad = new MessageRef("homeLayout.gadget.config.excludeBoardIds", String.valueOf(GadgetConfigs.EXCLUDE_BOARDS_MAX));
        if (!raw.isArray()) {
            fields.put(base + "excludeBoardIds", bad);
            return;
        }
        Set<String> picked = new LinkedHashSet<>();
        for (JsonNode v : raw) {
            String slug = v.isString() ? v.asString().strip() : null;
            if (!GadgetConfigs.isBoardSlug(slug)) {
                fields.put(base + "excludeBoardIds", bad);
                return;
            }
            picked.add(slug);
        }
        if (picked.size() > GadgetConfigs.EXCLUDE_BOARDS_MAX) {
            fields.put(base + "excludeBoardIds", bad);
            return;
        }
        ArrayNode arr = out.putArray("excludeBoardIds");
        picked.forEach(arr::add);
    }

    /**
     * 글 목록 가젯의 태그 탭 {@code tagTabs}(post-tags-contract) — 글자 목록 0~{@value GadgetConfigs#TAG_TABS_MAX}개, 태그마다 {@link PostTags} 규칙(앞의 # 떼기 · 1~20자 · #·쉼표·줄바꿈 금지)으로
     * 정리해 저장한다. 빈 칸은 버리고 같은 태그(대소문자 무시)는 하나로(적은 차례). 배열이 아니거나 글자가 아닌 값·모양이 틀린 태그가 있거나 개수를 넘으면 {@code fields.<base>tagTabs}.
     * 빈 목록 = 탭 없음.
     */
    static void tagTabs(JsonNode raw, String base, ObjectNode out, Map<String, MessageRef> fields) {
        MessageRef bad = new MessageRef("homeLayout.gadget.config.tagTabs", String.valueOf(GadgetConfigs.TAG_TABS_MAX), String.valueOf(PostTags.NAME_MAX));
        if (!raw.isArray()) {
            fields.put(base + "tagTabs", bad);
            return;
        }
        List<String> texts = new ArrayList<>();
        for (JsonNode v : raw) {
            if (!v.isString()) {
                fields.put(base + "tagTabs", bad);
                return;
            }
            texts.add(v.asString());
        }
        PostTags.Result r = PostTags.normalize(texts, GadgetConfigs.TAG_TABS_MAX);
        if (!r.ok()) {
            fields.put(base + "tagTabs", bad);
            return;
        }
        ArrayNode arr = out.putArray("tagTabs");
        r.tags().forEach(arr::add);
    }

    /**
     * 글 목록 가젯의 말머리로 거르기 {@code prefixNames} — 말머리 이름 목록 0~{@value GadgetConfigs#PREFIX_NAMES_MAX}개, 이름마다 앞뒤 공백을 떼고 1~{@value GadgetConfigs#PREFIX_NAME_MAX}자.
     * 빈 칸은 버리고 같은 이름(대소문자 무시 — {@link GadgetConfigs#prefixKey})은 하나로(적은 차례). 배열이 아니거나 글자가 아닌 값·글자 수를 넘는 이름이 있거나 개수를 넘으면
     * {@code fields.<base>prefixNames}. 있는 말머리인지는 보지 않는다(게시판마다 말머리가 달라 이름으로 맞춘다 — 맞는 말머리가 없으면 글이 없다). 빈 목록 = 거르지 않음.
     */
    static void prefixNames(JsonNode raw, String base, ObjectNode out, Map<String, MessageRef> fields) {
        MessageRef bad = new MessageRef("homeLayout.gadget.config.prefixNames", String.valueOf(GadgetConfigs.PREFIX_NAMES_MAX), String.valueOf(GadgetConfigs.PREFIX_NAME_MAX));
        if (!raw.isArray()) {
            fields.put(base + "prefixNames", bad);
            return;
        }
        Map<String, String> picked = new LinkedHashMap<>();
        for (JsonNode v : raw) {
            if (!v.isString()) {
                fields.put(base + "prefixNames", bad);
                return;
            }
            String name = v.asString().strip();
            if (name.isEmpty()) {
                continue;
            }
            if (name.length() > GadgetConfigs.PREFIX_NAME_MAX) {
                fields.put(base + "prefixNames", bad);
                return;
            }
            picked.putIfAbsent(GadgetConfigs.prefixKey(name), name);
        }
        if (picked.size() > GadgetConfigs.PREFIX_NAMES_MAX) {
            fields.put(base + "prefixNames", bad);
            return;
        }
        ArrayNode arr = out.putArray("prefixNames");
        picked.values().forEach(arr::add);
    }

    /** 핫딜 가젯의 핫딜 게시판 slug 0~20개(비면 모든 핫딜 게시판) — 있는 핫딜 게시판(kind DEAL)만, 겹치면 하나로(고른 차례) */
    private static void hotDealBoards(JsonNode raw, Predicate<String> dealBoard, String base, ObjectNode out, Map<String, MessageRef> fields) {
        kindBoards(raw, dealBoard, base, "homeLayout.gadget.config.hotDealBoards", out, fields);
    }

    /** 종류만의 게시판 칸 {@code boards} — 맞는 게시판({@code allowed}) slug 0~20개, 겹치면 하나로(고른 차례). 틀리면 {@code fields.<base>boards} 에 {@code messageKey} */
    private static void kindBoards(JsonNode raw, Predicate<String> dealBoard, String base, String messageKey, ObjectNode out, Map<String, MessageRef> fields) {
        MessageRef bad = new MessageRef(messageKey, String.valueOf(GadgetConfigs.BOARD_PICK_MAX));
        if (!raw.isArray()) {
            fields.put(base + "boards", bad);
            return;
        }
        Set<String> picked = new LinkedHashSet<>();
        for (JsonNode v : raw) {
            String slug = v.isString() ? v.asString().strip() : "";
            if (slug.isEmpty() || slug.length() > SLUG_MAX || !dealBoard.test(slug)) {
                fields.put(base + "boards", bad);
                return;
            }
            picked.add(slug);
        }
        if (picked.size() > GadgetConfigs.BOARD_PICK_MAX) {
            fields.put(base + "boards", bad);
            return;
        }
        ArrayNode arr = out.putArray("boards");
        picked.forEach(arr::add);
    }

    /** 바로가기 항목 0~12개 —이름 1~12자 · 종류 · 값({@code BOARD} 있는 게시판 slug, {@code PATH} 사이트 안 경로, 나머지 null) */
    private static void quickLinks(JsonNode raw, Predicate<String> boardExists, String base, ObjectNode out, Map<String, MessageRef> fields) {
        if (!raw.isArray() || raw.size() > GadgetConfigs.QUICK_LINK_MAX) {
            fields.put(base + "items", new MessageRef("homeLayout.gadget.config.items", String.valueOf(GadgetConfigs.QUICK_LINK_MAX)));
            return;
        }
        int errors = fields.size();
        ArrayNode items = HomeLayoutJson.array();
        for (int j = 0; j < raw.size(); j++) {
            JsonNode it = raw.get(j);
            String at = base + "items[" + j + "].";
            if (!it.isObject()) {
                fields.put(at + "kind", new MessageRef("homeLayout.gadget.config.option"));
                continue;
            }
            String label = it.path("label").isString() ? it.get("label").asString().strip() : "";
            if (label.isEmpty() || length(label) > GadgetConfigs.QUICK_LABEL_MAX || label.chars().anyMatch(Character::isISOControl)) {
                fields.put(at + "label", new MessageRef("homeLayout.gadget.config.linkLabel", String.valueOf(GadgetConfigs.QUICK_LABEL_MAX)));
            }
            String kind = it.path("kind").isString() ? it.get("kind").asString() : null;
            if (kind == null || !GadgetConfigs.QUICK_KINDS.contains(kind)) {
                fields.put(at + "kind", new MessageRef("homeLayout.gadget.config.option"));
                continue;
            }
            String value = null;
            if ("BOARD".equals(kind) || "PATH".equals(kind)) {
                value = it.path("value").isString() ? it.get("value").asString().strip() : "";
                boolean ok = "BOARD".equals(kind) ? !value.isEmpty() && value.length() <= SLUG_MAX && boardExists.test(value) : GadgetConfigs.isSitePath(value);
                if (!ok) {
                    fields.put(at + "value", new MessageRef("BOARD".equals(kind) ? "homeLayout.gadget.config.linkBoard" : "homeLayout.gadget.config.linkPath"));
                }
            }
            ObjectNode item = items.addObject().put("label", label).put("kind", kind);
            if (value == null) {
                item.putNull("value");
            } else {
                item.put("value", value);
            }
        }
        if (fields.size() == errors) {
            out.set("items", items);
        }
    }

    // ── 칸 하나 ─────────────────────────────────────────────────────────────

    /** 칸이 있고 JSON null 이 아닌가(보낸 칸) */
    private static boolean present(JsonNode node, String field) {
        JsonNode v = node.get(field);
        return v != null && !v.isNull();
    }

    private static void option(JsonNode raw, ObjectNode out, String field, List<String> values, String base, String message, Map<String, MessageRef> fields) {
        if (!present(raw, field)) {
            return;
        }
        JsonNode v = raw.get(field);
        if (v.isString() && values.contains(v.asString())) {
            out.put(field, v.asString());
        } else {
            fields.put(base + "." + field, new MessageRef(message));
        }
    }

    private static void intOption(JsonNode raw, ObjectNode out, String field, List<Integer> values, String base, Map<String, MessageRef> fields) {
        if (!present(raw, field)) {
            return;
        }
        Integer n = integer(raw.get(field));
        if (n != null && values.contains(n)) {
            out.put(field, n);
        } else {
            fields.put(base + field, new MessageRef("homeLayout.gadget.config.option"));
        }
    }

    private static void range(JsonNode raw, ObjectNode out, String field, int min, int max, String base, Map<String, MessageRef> fields) {
        if (!present(raw, field)) {
            return;
        }
        Integer n = integer(raw.get(field));
        if (n != null && n >= min && n <= max) {
            out.put(field, n);
        } else {
            fields.put(base + field, new MessageRef("homeLayout.gadget.config.range", String.valueOf(min), String.valueOf(max)));
        }
    }

    private static void bool(JsonNode raw, ObjectNode out, String field, String base, Map<String, MessageRef> fields) {
        if (!present(raw, field)) {
            return;
        }
        JsonNode v = raw.get(field);
        if (v.isBoolean()) {
            out.put(field, v.asBoolean());
        } else {
            fields.put(base + field, new MessageRef("homeLayout.gadget.config.option"));
        }
    }

    private static void color(JsonNode raw, ObjectNode out, String field, String base, Map<String, MessageRef> fields) {
        if (!raw.has(field)) {
            return;
        }
        JsonNode v = raw.get(field);
        if (v.isNull()) {
            out.putNull(field);
            return;
        }
        String color = v.isString() ? GadgetStyles.color(v.asString()) : null;
        if (color == null) {
            fields.put(base + "." + field, new MessageRef("homeLayout.gadget.style.color"));
        } else {
            out.put(field, color);
        }
    }

    /** 한 줄 글자 — 앞뒤 공백을 떼고 {@code max}자 이하 · 제어 문자 없음. 아니면 null */
    private static String line(JsonNode v, int max) {
        if (!v.isString()) {
            return null;
        }
        String s = v.asString().strip();
        return length(s) > max || s.chars().anyMatch(Character::isISOControl) ? null : s;
    }

    /** 정수 칸 — 정수가 아니거나 int 범위 밖이면 null */
    private static Integer integer(JsonNode v) {
        return v != null && v.isIntegralNumber() && v.canConvertToInt() ? v.asInt() : null;
    }

    private static int length(String s) {
        return s.codePointCount(0, s.length());
    }
}
