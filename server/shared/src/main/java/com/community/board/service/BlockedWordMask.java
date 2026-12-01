package com.community.board.service;

import com.community.board.dto.BoardSecurityValues;
import com.community.post.dto.PostSource;
import com.community.post.dto.response.TagCountView;
import com.community.post.entity.ContentFormat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.web.util.HtmlUtils;

/**
 * 보여 줄 때의 금지어 가림(2026-12-01 사용자 결정 — board-contract 「금지어」) — 금지어 목록을 한 번 컴파일해 두고 응답의 글자를 가린다. 원문(DB)은 그대로다.
 *
 * <ul>
 *   <li>켜짐 판정: 검사가 켜져 있고 단어가 있으면 가린다. 저장 때와 달리 「저장 거부」·「***로 가림」 방식과 상관없다(거부 방식 게시판의 예전 글도 가려 보이게).</li>
 *   <li>가리는 모양은 저장 때 가림({@link ContentRules#mask})과 같다 — 단어마다 차례로, 대소문자 무시(유니코드), 걸린 글자 수만큼 {@code *}.
 *       단어마다 정규식을 미리 만들어 두고, 소문자로 바꾼 글자에 그 단어가 없으면 정규식을 돌리지 않는다(목록 제목 수십 개를 가리는 비용이 작게).</li>
 *   <li>HTML 본문은 태그 밖 글자만 가린다({@link RichText#maskText} — 저장 때와 같은 함수). 태그·속성(링크·이미지 주소, 로보티콘 표식 등)은 건드리지 않는다.
 *       저장된 본문의 이미지는 이미 채운 태그라 대체 텍스트(속성)도 그대로 둔다. 예외로 링크 카드 표식의 제목·요약·사이트 이름(화면에 글자로 보이는 속성)은
 *       가린다({@link RichText#maskLinkCards} — 저장 때와 같은 함수, 주소·사진은 그대로).</li>
 * </ul>
 */
public final class BlockedWordMask {

    /** 가리지 않는다(검사 꺼짐 · 단어 없음) */
    public static final BlockedWordMask NONE = new BlockedWordMask(List.of());

    private record Word(String lower, Pattern pattern) {
    }

    private final List<Word> words;

    private BlockedWordMask(List<Word> words) {
        this.words = words;
    }

    /** 보안 설정의 금지어로 만든다 — 꺼져 있거나 단어가 없으면 {@link #NONE} */
    public static BlockedWordMask of(BoardSecurityValues s) {
        if (s == null || !Boolean.TRUE.equals(s.blockedWordsEnabled()) || s.blockedWords() == null || s.blockedWords().isEmpty()) {
            return NONE;
        }
        return of(s.blockedWords());
    }

    /** 단어 목록으로 만든다(빈 단어는 건너뛴다) — 순서는 저장 때 가림과 같게 목록 순서 그대로 */
    public static BlockedWordMask of(List<String> list) {
        List<Word> out = new ArrayList<>();
        for (String word : list) {
            if (word == null || word.isBlank()) {
                continue;
            }
            out.add(new Word(word.toLowerCase(Locale.ROOT), Pattern.compile(Pattern.quote(word), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)));
        }
        return out.isEmpty() ? NONE : new BlockedWordMask(List.copyOf(out));
    }

    public boolean active() {
        return !words.isEmpty();
    }

    /** 평문(제목·태그·출처 이름·비회원 이름·미리보기 글자 등) — 걸린 금지어를 같은 길이의 {@code *} 로. null·빈 값은 그대로 */
    public String text(String text) {
        if (text == null || text.isEmpty() || words.isEmpty()) {
            return text;
        }
        String out = text;
        String lower = text.toLowerCase(Locale.ROOT);
        for (Word w : words) {
            if (!lower.contains(w.lower())) {
                continue;
            }
            Matcher m = w.pattern().matcher(out);
            StringBuilder sb = new StringBuilder(out.length());
            boolean found = false;
            while (m.find()) {
                m.appendReplacement(sb, "*".repeat(m.group().length()));
                found = true;
            }
            if (found) {
                m.appendTail(sb);
                out = sb.toString();
                lower = out.toLowerCase(Locale.ROOT);
            }
        }
        return out;
    }

    /** 정화해 저장한 HTML — 태그 밖 글자만 가린다. 문서 전체(엔티티를 푼 것)에 걸린 단어가 없으면 그대로 돌려준다 */
    public String html(String safeHtml) {
        if (safeHtml == null || safeHtml.isEmpty() || words.isEmpty()) {
            return safeHtml;
        }
        String lower = HtmlUtils.htmlUnescape(safeHtml).toLowerCase(Locale.ROOT);
        List<Word> hit = new ArrayList<>();
        for (Word w : words) {
            if (lower.contains(w.lower())) {
                hit.add(w);
            }
        }
        if (hit.isEmpty()) {
            return safeHtml;
        }
        BlockedWordMask narrowed = hit.size() == words.size() ? this : new BlockedWordMask(List.copyOf(hit));
        return RichText.maskLinkCards(RichText.maskText(safeHtml, narrowed::text), narrowed::text);
    }

    /** 저장된 본문 — HTML 이면 {@link #html}, 평문이면 {@link #text} */
    public String content(ContentFormat format, String content) {
        return format == ContentFormat.HTML ? html(content) : text(content);
    }

    /** 태그 — 하나씩 가리고, 가린 뒤 같아진 것은 하나로(순서 유지). null 은 null */
    public List<String> tags(List<String> tags) {
        if (tags == null || tags.isEmpty() || words.isEmpty()) {
            return tags;
        }
        LinkedHashSet<String> out = new LinkedHashSet<>();
        tags.forEach(t -> out.add(text(t)));
        return List.copyOf(out);
    }

    /** 태그 칩(이름 + 글 수) — 이름을 가리고, 가린 뒤 같아진 것은 글 수를 더해 하나로(먼저 나온 자리). null 은 null */
    public List<TagCountView> tagCounts(List<TagCountView> chips) {
        if (chips == null || chips.isEmpty() || words.isEmpty()) {
            return chips;
        }
        Map<String, Long> merged = new LinkedHashMap<>();
        chips.forEach(c -> merged.merge(text(c.name()), c.count(), Long::sum));
        return merged.entrySet().stream().map(e -> new TagCountView(e.getKey(), e.getValue())).toList();
    }

    /** 출처 — 이름만 가린다(주소는 그대로). null 은 null */
    public List<PostSource> sources(List<PostSource> sources) {
        if (sources == null || sources.isEmpty() || words.isEmpty()) {
            return sources;
        }
        return sources.stream().map(s -> s.name() == null ? s : new PostSource(text(s.name()), s.url())).toList();
    }
}
