package com.community.board.service;

import com.community.zconfiguration.message.MessageRef;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 말머리 「찾는 말」 정리·검사(V344 — prefix-auto-contract).
 * 앞뒤 공백을 떼고 빈 것은 버린다 → 하나에 1~{@link BoardFields#PREFIX_KEYWORD_MAX}자(코드 포인트), 제어 문자 금지 →
 * 대소문자만 다른 것은 처음 것 하나(적은 차례) → 말머리마다 {@link BoardFields#PREFIX_KEYWORDS_MAX}개까지.
 */
public final class PrefixKeywords {

    private PrefixKeywords() {
    }

    /**
     * 정리 결과 — 맞으면 {@code keywords}(정리한 값), 틀리면 {@code problem}(메시지 키 {@code board.prefix.keywords.length}·{@code board.prefix.keywords.tooMany})
     */
    public record Result(List<String> keywords, MessageRef problem) {

        public boolean ok() {
            return problem == null;
        }
    }

    /** 찾는 말을 정리한다 — null 이면 빈 목록(부르는 쪽이 「그대로」를 먼저 가른다) */
    public static Result normalize(List<String> raw) {
        if (raw == null) {
            return new Result(List.of(), null);
        }
        List<String> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String value : raw) {
            if (value == null) {
                continue;
            }
            String word = value.strip();
            if (word.isEmpty()) {
                continue;
            }
            if (word.codePointCount(0, word.length()) > BoardFields.PREFIX_KEYWORD_MAX || word.chars().anyMatch(Character::isISOControl)) {
                return new Result(List.of(), new MessageRef("board.prefix.keywords.length", String.valueOf(BoardFields.PREFIX_KEYWORD_MAX)));
            }
            if (seen.add(word.toLowerCase(Locale.ROOT))) {
                out.add(word);
            }
        }
        if (out.size() > BoardFields.PREFIX_KEYWORDS_MAX) {
            return new Result(List.of(), new MessageRef("board.prefix.keywords.tooMany", String.valueOf(BoardFields.PREFIX_KEYWORDS_MAX)));
        }
        return new Result(List.copyOf(out), null);
    }
}
