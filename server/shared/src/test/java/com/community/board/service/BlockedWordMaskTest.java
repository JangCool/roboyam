package com.community.board.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.community.board.dto.BoardSecurityValues;
import com.community.post.dto.PostSource;
import com.community.post.dto.response.TagCountView;
import com.community.post.entity.ContentFormat;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 보여 줄 때의 금지어 가림({@link BlockedWordMask}, board-contract 「금지어」 2026-12-01) — 순수 함수, DB 없음.
 * 켜져 있으면 방식(거부·가림)과 상관없이 가리고, 모양은 저장 때 가림({@link ContentRules#mask})과 같다. HTML 은 태그 밖 글자만.
 */
class BlockedWordMaskTest {

    private static BoardSecurityValues security(boolean enabled, String action, List<String> words) {
        return new BoardSecurityValues(24, enabled, action, words, 0, 0, 0, false, false, false, 2, 20, 4, 0, false);
    }

    @Test
    void 꺼져_있거나_단어가_없으면_그대로() {
        assertThat(BlockedWordMask.of(security(false, "MASK", List.of("바보"))).active()).isFalse();
        assertThat(BlockedWordMask.of(security(true, "MASK", List.of())).active()).isFalse();
        assertThat(BlockedWordMask.of(security(false, "MASK", List.of("바보"))).text("바보야")).isEqualTo("바보야");
    }

    @Test
    void 거부_방식이어도_보여_줄_때는_가린다() {
        BlockedWordMask mask = BlockedWordMask.of(security(true, "BLOCK", List.of("바보")));
        assertThat(mask.text("이 바보야")).isEqualTo("이 **야");
    }

    @Test
    void 대소문자를_무시하고_글자_수만큼_가린다() {
        BlockedWordMask mask = BlockedWordMask.of(security(true, "MASK", List.of("Spam")));
        assertThat(mask.text("SPAM spam sPaM ok")).isEqualTo("**** **** **** ok");
    }

    @Test
    void 저장_때_가림과_같은_결과() {
        BoardSecurityValues s = security(true, "MASK", List.of("ab", "bc", "나쁜말", "X"));
        BlockedWordMask mask = BlockedWordMask.of(s);
        for (String text : List.of("abc", "xabcx", "나쁜말과 나쁜 말", "AbCbc", "없음", "")) {
            assertThat(mask.text(text)).isEqualTo(ContentRules.mask(s, text));
        }
    }

    @Test
    void HTML_은_태그_밖_글자만_가리고_속성은_그대로() {
        BlockedWordMask mask = BlockedWordMask.of(security(true, "MASK", List.of("spam")));
        String html = "<p>buy <a href=\"https://spam.example/spam\">SPAM here</a></p><img src=\"/media/spam.png\" data-image-id=\"1\" alt=\"spam\" />";
        assertThat(mask.html(html))
                .isEqualTo("<p>buy <a href=\"https://spam.example/spam\">**** here</a></p><img src=\"/media/spam.png\" data-image-id=\"1\" alt=\"spam\" />");
        assertThat(mask.content(ContentFormat.HTML, "<p>no hit</p>")).isEqualTo("<p>no hit</p>");
    }

    @Test
    void HTML_엔티티가_섞인_글자도_가린다() {
        BlockedWordMask mask = BlockedWordMask.of(security(true, "MASK", List.of("a&b")));
        assertThat(mask.html("<p>x a&amp;b y</p>")).isEqualTo("<p>x *** y</p>");
    }

    @Test
    void 평문_본문은_꺾쇠를_태그로_보지_않는다() {
        BlockedWordMask mask = BlockedWordMask.of(security(true, "MASK", List.of("bad")));
        assertThat(mask.content(ContentFormat.TEXT, "<b>bad</b> & co")).isEqualTo("<b>***</b> & co");
    }

    @Test
    void 태그_출처_태그칩() {
        BlockedWordMask mask = BlockedWordMask.of(security(true, "MASK", List.of("bad")));
        assertThat(mask.tags(List.of("bad", "BAD", "good"))).containsExactly("***", "good");
        assertThat(mask.sources(List.of(new PostSource("bad news", "https://bad.example")))).containsExactly(new PostSource("*** news", "https://bad.example"));
        assertThat(mask.tagCounts(List.of(new TagCountView("bad", 3), new TagCountView("good", 2), new TagCountView("Bad", 1))))
                .containsExactly(new TagCountView("***", 4), new TagCountView("good", 2));
    }
}
