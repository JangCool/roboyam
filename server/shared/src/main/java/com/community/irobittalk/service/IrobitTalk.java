package com.community.irobittalk.service;

import com.community.board.dto.BoardCatalogSnapshot;
import com.community.board.dto.BoardPrefixInfo;
import com.community.board.dto.EffectiveBoard;
import com.community.board.service.BoardFields;
import com.community.home.service.HomeLayoutJson;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * IROBIT 한 줄 토크(docs/features/irobit-talk-contract.md 「구현 계약」) — 공통 값과 가젯 설정 읽기. api(홈 가젯·게시판 목록·댓글 100자·질문 제안)와 admin(지금 걸린 질문·후보·올리기)이 같이 쓴다.
 *
 * <ul>
 *   <li>질문 = 게시판의 공통 말머리 {@value #PREFIX}(운영진 전용, shared V348) 글, 답 = 댓글({@value #COMMENT_MAX}자).</li>
 *   <li>가젯 설정 {@code { topics: [{ key, boardIds: ["<게시판 ID>"] }] }} — 주제는 {@link #TOPICS}. 설정에 {@code topics} 가 없거나 그 주제 줄이 없으면 기본 게시판(slug {@link #DEFAULT_SLUGS})이다.
 *       게시판 ID 는 글자(Snowflake)로 저장하고 숫자도 읽는다.</li>
 * </ul>
 */
public final class IrobitTalk {

    /** 공통 말머리 키 — {@code board_prefixes.common_key}(V348 이 칸을 20자로 넓혔다) */
    public static final String PREFIX = "IROBIT_TALK";
    /** 말머리 이름(V348 · 설치 프리셋과 같은 값) */
    public static final String PREFIX_NAME = "IROBIT 한 줄 토크";
    /** 이 말머리 글의 댓글(답) 한도 — 쓰기·고치기 */
    public static final int COMMENT_MAX = 100;
    /** 질문·질문 제안 글자 수 */
    public static final int BODY_MIN = 1;
    public static final int BODY_MAX = 100;
    /** 질문 글의 본문(안내 문단 — 화면은 로봇 아바타 + 말풍선으로 그린다) */
    public static final String POST_BODY = "한 줄로 답을 남겨 주세요. 답은 댓글로 달리고 100자까지 쓸 수 있어요.";

    public static final String COMMUNITY = "COMMUNITY";
    public static final String AI_ROBOT = "AI_ROBOT";
    public static final String STOCK = "STOCK";
    /** 주제(칩) 차례 — 커뮤니티 · AI·로봇 · 주식 */
    public static final List<String> TOPICS = List.of(COMMUNITY, AI_ROBOT, STOCK);
    /** 주제마다 기본 게시판 slug — 자유 게시판 · AI·로봇 게시판 · 개미 광장 */
    public static final Map<String, List<String>> DEFAULT_SLUGS = defaults();
    /** 주제 하나에 고를 수 있는 게시판 수 */
    public static final int TOPIC_BOARDS_MAX = 20;
    /** 가젯 최근 답한 회원 아바타 수 */
    public static final int AVATARS_MAX = 3;
    /** 가젯 최근 답 한 줄 글자 수 */
    public static final int LATEST_COMMENT_MAX = 80;
    /** 질문 글 아바타 줄(shared V358) — 묶음(단계) 수 · 묶음 하나의 아바타 수 · 모두 합친 아바타 수 */
    public static final int QUESTION_AVATAR_GROUPS_MAX = 4;
    public static final int QUESTION_AVATAR_GROUP_SIZE_MAX = 3;
    public static final int QUESTION_AVATARS_TOTAL_MAX = 6;

    private IrobitTalk() {
    }

    /** 이 게시판의 한 줄 토크 말머리(꺼진 것도 — 예전 글을 알아본다) */
    public static Optional<BoardPrefixInfo> prefixOf(EffectiveBoard b) {
        return b == null ? Optional.empty() : b.prefixes().stream().filter(p -> PREFIX.equals(p.commonKey())).findFirst();
    }

    /** 그 말머리가 한 줄 토크 말머리인가 */
    public static boolean isTalkPrefix(EffectiveBoard b, Long prefixId) {
        return b != null && prefixId != null && b.prefix(prefixId).map(p -> PREFIX.equals(p.commonKey())).orElse(false);
    }

    /** 질문을 둘 수 있는 게시판인가 — 켜진 일반 게시판이고 성인 전용·익명·모든 글 비밀이 아니다 */
    public static boolean topicBoard(EffectiveBoard b) {
        return b != null && b.active() && BoardFields.KIND_GENERAL.equals(b.kind()) && !b.adultOnly() && !b.anonymous() && !b.secretAlways();
    }

    /** 주제 키인가 */
    public static boolean isTopic(String key) {
        return key != null && TOPICS.contains(key);
    }

    /** 주제와 그 주제의 게시판(질문을 둘 수 있는 것만, 설정 차례) */
    public record Topic(String key, List<EffectiveBoard> boards) {
    }

    /**
     * 가젯 설정의 주제 셋(차례 {@link #TOPICS}) — 그 주제 줄이 있으면 그 게시판 ID(없는 게시판·둘 수 없는 게시판은 뺀다, 비면 게시판 없음), 줄이 없으면 기본 slug 의 게시판.
     */
    public static List<Topic> topics(JsonNode config, BoardCatalogSnapshot s) {
        Map<String, List<Long>> configured = configuredTopics(config);
        List<Topic> out = new ArrayList<>();
        for (String key : TOPICS) {
            List<EffectiveBoard> boards = new ArrayList<>();
            List<Long> ids = configured.get(key);
            if (ids != null) {
                ids.forEach(id -> s.board(id).filter(IrobitTalk::topicBoard).ifPresent(boards::add));
            } else {
                DEFAULT_SLUGS.get(key).forEach(slug -> s.board(slug).filter(IrobitTalk::topicBoard).ifPresent(boards::add));
            }
            out.add(new Topic(key, List.copyOf(boards)));
        }
        return out;
    }

    /** 주제 셋을 설정 모양 {@code [{key, boardIds: ["<ID>"]}]} 으로 — 새 가젯·처음 저장에 기본 게시판을 적어 둘 때 */
    public static ArrayNode topicsJson(List<Topic> topics) {
        ArrayNode out = HomeLayoutJson.array();
        for (Topic t : topics) {
            ObjectNode node = out.addObject().put("key", t.key());
            ArrayNode ids = node.putArray("boardIds");
            t.boards().forEach(b -> ids.add(Long.toString(b.id())));
        }
        return out;
    }

    /** 앞 {@code max} 글자(코드 포인트 기준, 공백·줄바꿈은 한 칸으로) — 가젯의 최근 답 · AI 초안 근거 글 */
    public static String cut(String text, int max) {
        if (text == null) {
            return "";
        }
        String t = text.replaceAll("\\s+", " ").strip();
        return t.codePointCount(0, t.length()) <= max ? t : t.substring(0, t.offsetByCodePoints(0, max));
    }

    /** 그 게시판이 든 첫 주제(없으면 빈 값) */
    public static Optional<String> topicOfBoard(List<Topic> topics, long boardId) {
        return topics.stream().filter(t -> t.boards().stream().anyMatch(b -> b.id() == boardId)).map(Topic::key).findFirst();
    }

    /** 설정에 적힌 주제 줄 — 주제 키 → 게시판 ID(겹침 없이 적은 차례, 최대 {@value #TOPIC_BOARDS_MAX}). {@code topics} 가 배열이 아니면 빈 맵(모두 기본) */
    public static Map<String, List<Long>> configuredTopics(JsonNode config) {
        Map<String, List<Long>> out = new LinkedHashMap<>();
        JsonNode raw = config == null ? null : config.get("topics");
        if (raw == null || !raw.isArray()) {
            return out;
        }
        for (JsonNode t : raw) {
            JsonNode keyNode = t == null ? null : t.get("key");
            String key = keyNode != null && keyNode.isString() ? keyNode.asString() : null;
            if (!isTopic(key) || out.containsKey(key)) {
                continue;
            }
            Set<Long> ids = new LinkedHashSet<>();
            JsonNode boardIds = t.get("boardIds");
            if (boardIds != null && boardIds.isArray()) {
                for (JsonNode v : boardIds) {
                    Long id = boardId(v);
                    if (id != null && ids.size() < TOPIC_BOARDS_MAX) {
                        ids.add(id);
                    }
                }
            }
            out.put(key, List.copyOf(ids));
        }
        return out;
    }

    /** 게시판 ID 한 칸 — 숫자 글자(1~19자리) 또는 정수, 아니면 null */
    public static Long boardId(JsonNode v) {
        if (v == null || v.isNull()) {
            return null;
        }
        if (v.isIntegralNumber() && v.canConvertToLong()) {
            long n = v.asLong();
            return n > 0 ? n : null;
        }
        if (v.isString()) {
            String s = v.asString().strip();
            if (s.isEmpty() || s.length() > 19 || !s.chars().allMatch(Character::isDigit)) {
                return null;
            }
            try {
                long n = Long.parseLong(s);
                return n > 0 ? n : null;
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    /** 질문 글 아바타 줄 JSON({@code irobit_talk_question_avatars.avatar_groups}) → 묶음 목록. 글자가 아닌 칸·빈 묶음은 뺀다(배열이 아니거나 비면 빈 목록) */
    public static List<List<String>> avatarGroupsOf(String json) {
        JsonNode root = HomeLayoutJson.read(json);
        if (root == null || !root.isArray()) {
            return List.of();
        }
        List<List<String>> out = new ArrayList<>();
        for (JsonNode g : root) {
            if (g == null || !g.isArray()) {
                continue;
            }
            List<String> ids = new ArrayList<>();
            for (JsonNode v : g) {
                if (v != null && v.isString() && !v.asString().isBlank()) {
                    ids.add(v.asString());
                }
            }
            if (!ids.isEmpty()) {
                out.add(List.copyOf(ids));
            }
        }
        return List.copyOf(out);
    }

    /** 묶음 목록 → 아바타 줄 JSON */
    public static String avatarGroupsJson(List<List<String>> groups) {
        ArrayNode out = HomeLayoutJson.array();
        for (List<String> g : groups) {
            ArrayNode ids = out.addArray();
            g.forEach(ids::add);
        }
        return HomeLayoutJson.write(out);
    }

    private static Map<String, List<String>> defaults() {
        Map<String, List<String>> m = new LinkedHashMap<>();
        m.put(COMMUNITY, List.of("free"));
        m.put(AI_ROBOT, List.of("ai", "robot"));
        m.put(STOCK, List.of("stock"));
        return java.util.Collections.unmodifiableMap(m);
    }
}
