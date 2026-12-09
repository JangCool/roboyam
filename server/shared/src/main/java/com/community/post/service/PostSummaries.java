package com.community.post.service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 글의 한 줄 요약(news-board-contract — 뉴스형 게시판 목록의 [제목 → 한 줄 요약]) — 본문 글자의 <b>첫 문장</b>. 순수 함수.
 * AI 기자 글은 첫 문장을 기사 전체를 한 문장으로 줄인 리드로 쓰게 하고(ai-news-reporter-contract), 속보 글은 본문이 곧 한 줄 요약이라
 * 따로 저장하는 요약 칸 없이 회원 글·AI 글 모두 같은 규칙으로 뽑는다.
 *
 * <ul>
 *   <li>공백·줄바꿈을 한 칸으로 정리한다. 글자가 없으면 null.</li>
 *   <li>첫 문장 = 앞에서 {@value #MIN}자가 지난 뒤 처음 나오는 마침표·물음표·느낌표(뒤가 공백이거나 글 끝) 까지 — 「3.5%」·「U.S」처럼 바로 글자가 붙으면 문장 끝으로 보지 않는다.</li>
 *   <li>그런 끝이 없거나 {@value #MAX}자를 넘으면 {@value #MAX}자에서 자르고 「…」.</li>
 * </ul>
 */
public final class PostSummaries {

    /** 한 줄 요약 최대 글자 수(코드 포인트) — 화면은 한 줄 말줄임으로 더 자른다 */
    public static final int MAX = 140;
    /** 이 글자 수 안의 마침표는 문장 끝으로 보지 않는다(「Q.」·「1.」 같은 머리) */
    static final int MIN = 8;
    /** 뉴스형 목록 줄에 싣는 태그 최대 수 */
    public static final int TAGS_MAX = 4;

    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final Pattern SENTENCE_END = Pattern.compile("[.!?。！？](?=\\s|$)");

    private PostSummaries() {
    }

    /** 본문 글자(평문 — HTML 글은 글자만 뽑은 것)의 첫 문장 — 없으면 null */
    public static String firstSentence(String plain) {
        if (plain == null) {
            return null;
        }
        String text = SPACES.matcher(plain).replaceAll(" ").strip();
        if (text.isEmpty()) {
            return null;
        }
        Matcher m = SENTENCE_END.matcher(text);
        while (m.find()) {
            int end = m.end();
            if (text.codePointCount(0, end) < MIN) {
                continue;
            }
            String first = text.substring(0, end).strip();
            return first.codePointCount(0, first.length()) <= MAX ? first : cut(first);
        }
        return text.codePointCount(0, text.length()) <= MAX ? text : cut(text);
    }

    private static String cut(String text) {
        return text.substring(0, text.offsetByCodePoints(0, MAX)).stripTrailing() + "…";
    }
}
