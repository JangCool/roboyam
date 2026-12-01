package com.community.board.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.community.board.dto.BoardSecurityValues;
import com.community.board.dto.ContentBody;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 링크 카드 표식(editor-quick-insert-contract 「저장 표식」) — 정화가 표식·속성만 남기고 값을 검사하는지, 금지어가 제목·요약·사이트 이름도 가리는지. 순수 함수, DB 없음.
 */
class RichTextLinkCardTest {

    private static final String CARD = "<div data-link-card=\"\" data-url=\"https://ex.com/a?b=1&amp;c=2\" data-title=\"  제목  바보 \" data-description=\"요약\""
            + " data-image=\"https://ex.com/x.png\" data-site=\"예시\" onclick=\"x\" style=\"color:red\"></div>";

    private static BoardSecurityValues security(String action, List<String> words) {
        return new BoardSecurityValues(24, true, action, words, 0, 0, 0, false, false, false, 2, 20, 4, 0, false);
    }

    @Test
    void 고급과_댓글은_표식과_정한_속성만_정한_차례로_남긴다() {
        String expected = "<div data-link-card=\"\" data-url=\"https://ex.com/a?b=1&amp;c=2\" data-title=\"제목 바보\" data-description=\"요약\""
                + " data-image=\"https://ex.com/x.png\" data-site=\"예시\"></div>";
        assertThat(RichText.sanitize("<p>앞</p>" + CARD, RichText.Level.COMMENT)).isEqualTo("<p>앞</p>" + expected);
        assertThat(RichText.sanitize("<p>앞</p>" + CARD, RichText.Level.ADVANCED)).isEqualTo("<p>앞</p>" + expected);
        assertThat(RichText.sanitize("<p>앞</p>" + CARD, RichText.Level.SIMPLE)).isEqualTo("<p>앞</p>");
    }

    @Test
    void 다시_정화해도_같다() {
        String safe = RichText.sanitize(CARD, RichText.Level.COMMENT);
        assertThat(RichText.sanitize(safe, RichText.Level.COMMENT)).isEqualTo(safe);
    }

    @Test
    void 주소가_http_s_가_아니면_카드를_버린다() {
        assertThat(RichText.sanitize("<div data-link-card=\"\" data-url=\"javascript:alert(1)\" data-title=\"t\"></div><p>x</p>", RichText.Level.COMMENT))
                .isEqualTo("<p>x</p>");
        assertThat(RichText.sanitize("<div data-link-card=\"\" data-title=\"t\"></div><p>x</p>", RichText.Level.COMMENT)).isEqualTo("<p>x</p>");
        assertThat(RichText.sanitize("<div data-link-card=\"\" data-url=\"https://a.com/" + "a".repeat(2000) + "\"></div><p>x</p>", RichText.Level.COMMENT))
                .isEqualTo("<p>x</p>");
    }

    @Test
    void 사진이_https_가_아니면_그_속성만_뺀다() {
        String safe = RichText.sanitize("<div data-link-card=\"\" data-url=\"http://a.com\" data-image=\"http://a.com/x.png\"></div>", RichText.Level.COMMENT);
        assertThat(safe).isEqualTo("<div data-link-card=\"\" data-url=\"http://a.com\"></div>");
    }

    @Test
    void 글자는_한도까지_자른다() {
        String safe = RichText.sanitize("<div data-link-card=\"\" data-url=\"https://a.com\" data-title=\"" + "가".repeat(250) + "\" data-description=\""
                + "나".repeat(350) + "\" data-site=\"" + "다".repeat(150) + "\"></div>", RichText.Level.COMMENT);
        assertThat(safe).contains("data-title=\"" + "가".repeat(200) + "\"").contains("data-description=\"" + "나".repeat(300) + "\"")
                .contains("data-site=\"" + "다".repeat(100) + "\"");
    }

    @Test
    void 영상_속성이_같이_있으면_영상이_남는다() {
        assertThat(RichText.sanitize("<div data-youtube-id=\"abcdefghijk\" data-link-card=\"\" data-url=\"https://a.com\"></div>", RichText.Level.COMMENT))
                .isEqualTo("<div data-youtube-id=\"abcdefghijk\"></div>");
    }

    @Test
    void 영상_수에는_세지_않고_링크_수에는_하나로_세며_보이는_글자에_들지_않는다() {
        ContentBody body = ContentBody.html("<p>안녕</p>" + CARD, RichText.Level.COMMENT);
        assertThat(body.videos()).isZero();
        assertThat(body.linkCards()).isEqualTo(1);
        assertThat(body.links()).isEqualTo(1);
        assertThat(body.plain()).isEqualTo("안녕");
    }

    @Test
    void 거부_방식은_카드_글자의_금지어도_찾는다() {
        ContentBody body = ContentBody.html(CARD, RichText.Level.COMMENT);
        assertThat(ContentRules.blockedWord(security("BLOCK", List.of("바보")), body.wordsHaystack())).contains("바보");
    }

    @Test
    void 저장_때_가림은_제목_요약_사이트를_가리고_주소는_그대로() {
        ContentBody body = ContentBody.html(CARD, RichText.Level.COMMENT).masked(security("MASK", List.of("바보", "ex")));
        assertThat(body.content()).contains("data-title=\"제목 **\"").contains("data-url=\"https://ex.com/a?b=1&amp;c=2\"")
                .contains("data-image=\"https://ex.com/x.png\"");
    }

    @Test
    void 보여_줄_때도_카드_글자를_가린다() {
        String safe = RichText.sanitize(CARD, RichText.Level.COMMENT);
        String shown = BlockedWordMask.of(List.of("바보", "예시")).html(safe);
        assertThat(shown).contains("data-title=\"제목 **\"").contains("data-site=\"**\"").contains("data-url=\"https://ex.com/a?b=1&amp;c=2\"");
    }
}
