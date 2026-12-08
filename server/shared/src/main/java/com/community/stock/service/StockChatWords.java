package com.community.stock.service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 주식 채팅 홍보 낱말(관리자 설정 {@code stock_settings.chat_blocked_words}, 줄바꿈 목록 — 기본 「리딩방」) — 저장 모양 정리(관리자 서버)와 찾기(공개 사이트 서버)를 한 곳에 둔다.
 * 찾기는 NFKC → 소문자 → 공백·보이지 않는 글자 지우기를 낱말과 내용 양쪽에 한 뒤 「들어 있는가」다(「리 딩 방」·「ＲＥＡＤ」도 걸린다).
 */
public final class StockChatWords {

    /** 낱말 수 · 한 낱말 글자 수 · 저장 글자 수(표 칸 varchar(2000)) */
    public static final int MAX_WORDS = 100;
    public static final int WORD_MAX = 50;
    public static final int STORE_MAX = 2000;

    private static final Pattern GAPS = Pattern.compile("[\\s\\u00A0\\u00AD\\u1680\\u180E\\u2000-\\u200F\\u2028-\\u202F\\u205F-\\u206F\\u3000\\uFEFF]+");

    private StockChatWords() {
    }

    /** 저장 글자를 낱말 목록으로 — 줄마다 앞뒤 공백을 떼고, 빈 줄·같은 낱말(정리한 모양 기준)은 뺀다 */
    public static List<String> parse(String raw) {
        List<String> out = new ArrayList<>();
        if (raw == null || raw.isBlank()) {
            return out;
        }
        List<String> seen = new ArrayList<>();
        for (String line : raw.split("\\R")) {
            String word = line.strip();
            String key = normalize(word);
            if (key.isEmpty() || seen.contains(key)) {
                continue;
            }
            seen.add(key);
            out.add(word);
        }
        return out;
    }

    /** 내용에 든 첫 낱말(원래 모양) — 없으면 빈 값 */
    public static Optional<String> find(String text, List<String> words) {
        if (text == null || text.isEmpty() || words.isEmpty()) {
            return Optional.empty();
        }
        String haystack = normalize(text);
        for (String word : words) {
            String needle = normalize(word);
            if (!needle.isEmpty() && haystack.contains(needle)) {
                return Optional.of(word);
            }
        }
        return Optional.empty();
    }

    /** 비교 모양 — NFKC · 소문자 · 공백과 보이지 않는 글자 없음 */
    static String normalize(String s) {
        if (s == null) {
            return "";
        }
        return GAPS.matcher(Normalizer.normalize(s, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)).replaceAll("");
    }
}
