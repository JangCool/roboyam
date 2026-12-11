package com.community.post.service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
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
