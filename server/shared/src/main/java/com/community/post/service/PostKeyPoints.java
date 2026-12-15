package com.community.post.service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.web.util.HtmlUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * 뉴스 글 핵심 포인트 규칙 — 한 곳(V328 {@code posts.key_points} · {@code ai_member_drafts.key_points}, ai-news-reporter-contract 「핵심 포인트」).
 * AI 기자 뉴스 글만 채운다(같은 AI 호출의 답 「핵심:」 줄들 — {@code AiPrompts.splitNews}). 사람이 쓴 글·그 밖의 글은 null.
 *
 * <ul>
 *   <li>정리({@link #normalize}): 줄마다 앞의 글머리표(- · • * 번호)·강조 표시(**)·링크를 걷고 공백을 하나로 모은다. {@value #POINT_MIN}자보다 짧은 줄은 버리고,
 *       {@value #POINT_MAX}자를 넘으면 자르고 「…」. 앞에서부터 {@value #COUNT}개 — 정리 뒤 {@value #COUNT}개가 안 되면 빈 목록(상자를 그리지 않는다).</li>
 *   <li>저장({@link #toJson}): 문자열 JSON 배열, 비면 null. 읽기({@link #fromJson})는 없거나 틀린 값이면 null(응답 {@code keyPoints: null}).</li>
 * </ul>
 */
public final class PostKeyPoints {

    /** 글당 핵심 포인트 수(디자인 — 불릿 3개) */
    public static final int COUNT = 3;
    /** 한 줄 최대 글자 수(코드 포인트 — 지시는 30~45자 안팎, 넘치면 자른다) */
    public static final int POINT_MAX = 80;
    /** 한 줄 최소 글자 수(이보다 짧으면 문장이 아니다) */
    public static final int POINT_MIN = 5;

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<List<String>> LIST = new TypeReference<>() {
    };
    private static final Pattern BULLET = Pattern.compile("^[\\s\\-*•·●▪◦‣・+>]*(?:\\(?\\d{1,2}[.)]\\s+)?[\\s\\-*•·●▪◦‣・+>]*");
    private static final Pattern URL = Pattern.compile("(?i)\\b(?:https?://|www\\.)\\S+");
    /** 빈 문단(공백·{@code <br>}만) */
    private static final String BLANK_P = "(?:<p(?:\\s[^>]*)?>(?:\\s|&nbsp;|<br\\s*/?>)*</p>\\s*)*";
    /** 「핵심 포인트」 양식 머리 — 빈 문단 · 소제목(group h) 또는 굵은 글자 문단(group s) · 빈 문단 · 목록 · 빈 문단 · 구분선(있으면) */
    private static final Pattern TEMPLATE_HEAD = Pattern.compile(
            "\\s*" + BLANK_P
                    + "(?:<h([1-4])(?:\\s[^>]*)?>(?<h>.*?)</h\\1>|<p(?:\\s[^>]*)?>\\s*<strong(?:\\s[^>]*)?>(?<s>.*?)</strong>\\s*</p>)\\s*"
                    + BLANK_P
                    + "<(ul|ol)(?:\\s[^>]*)?>.*?</\\4>\\s*"
                    + BLANK_P
                    + "(?:<hr\\s*/?>\\s*)?" + BLANK_P,
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    /** 양식 머리로 보는 소제목 글자(그림 글자·기호·띄어쓰기를 뺀 것) — 화면 {@code UtilPost.KEY_POINTS_HEADING} 과 같다 */
    private static final Pattern HEAD_LABEL = Pattern.compile("핵심포인트|키포인트|keypoints?", Pattern.CASE_INSENSITIVE);

    private PostKeyPoints() {
    }

    /** 모델 답의 줄들 → 핵심 포인트(정확히 {@value #COUNT}개, 안 되면 빈 목록) */
    public static List<String> normalize(List<String> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (String line : raw) {
            String p = clean(line);
            if (p != null) {
                out.add(p);
            }
            if (out.size() == COUNT) {
                return List.copyOf(out);
            }
        }
        return List.of();
    }

    /** 한 줄 정리 — 쓸 수 없으면 null */
    static String clean(String line) {
        if (line == null) {
            return null;
        }
        String s = BULLET.matcher(line.strip()).replaceFirst("");
        s = s.replace("**", "");
        s = URL.matcher(s).replaceAll("");
        s = s.replaceAll("\\s+", " ").strip();
        if (s.codePointCount(0, s.length()) < POINT_MIN) {
            return null;
        }
        if (s.codePointCount(0, s.length()) > POINT_MAX) {
            s = s.substring(0, s.offsetByCodePoints(0, POINT_MAX - 1)).strip() + "…";
        }
        return s;
    }

    /**
     * 회원 글의 「핵심 포인트」 양식 머리를 뗀 본문(write-templates-contract 「핵심 포인트 양식」, 사용자 2026-12-15) — 화면 {@code UtilPost.templateKeyPoints} 와 같은 모양만:
     * 맨 앞(빈 문단 건너뜀)이 소제목({@code h1}~{@code h4}, 또는 굵은 글자만 있는 문단)이고 그림 글자·기호·띄어쓰기를 뺀 글자가 「핵심포인트」·「키포인트」·「KEYPOINTS」이며
     * 바로 다음이 목록({@code ul}·{@code ol})이면 소제목·목록·바로 뒤 구분선({@code hr})을 뗀다. 뉴스형 목록의 한 줄 요약이 그 머리가 아니라 본문 첫 문장이 되게 한다.
     * 그런 머리가 없으면 받은 그대로(같은 객체)를 돌려준다.
     *
     * @param safeHtml 서버가 정화한 글 본문(HTML)
     */
    public static String withoutTemplateHead(String safeHtml) {
        if (safeHtml == null || safeHtml.isEmpty()) {
            return safeHtml;
        }
        Matcher m = TEMPLATE_HEAD.matcher(safeHtml);
        if (!m.lookingAt()) {
            return safeHtml;
        }
        String label = m.group("h") != null ? m.group("h") : m.group("s");
        String letters = HtmlUtils.htmlUnescape(label.replaceAll("<[^>]*>", "")).replaceAll("[^\\p{L}\\p{N}]", "");
        if (!HEAD_LABEL.matcher(letters).matches()) {
            return safeHtml;
        }
        return safeHtml.substring(m.end());
    }

    /** 저장 값 — JSON 배열 문자열, 비면 null */
    public static String toJson(List<String> points) {
        if (points == null || points.isEmpty()) {
            return null;
        }
        return JSON.writeValueAsString(points);
    }

    /** 저장 값 읽기 — 없거나 틀린 값·빈 배열이면 null */
    public static List<String> fromJson(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            List<String> list = JSON.readValue(json, LIST);
            if (list == null) {
                return null;
            }
            List<String> out = list.stream().filter(s -> s != null && !s.isBlank()).toList();
            return out.isEmpty() ? null : out;
        } catch (Exception e) {
            return null;
        }
    }
}
