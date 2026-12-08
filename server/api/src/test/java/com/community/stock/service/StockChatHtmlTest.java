package com.community.stock.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * 주식 채팅 정화({@link StockChatHtml}) — user-web {@code util-stock-chat} 과 같은 허용 목록(굵게 · 팔레트 글자색 · 로보티콘)과 글자 수 · 링크 감지.
 */
class StockChatHtmlTest {

    @Test
    void 허용_서식만_남기고_나머지_태그는_글자만_남긴다() {
        assertThat(StockChatHtml.sanitize("<p>안녕 <strong>굵게</strong> <em>기울임</em></p>")).isEqualTo("안녕 <strong>굵게</strong> 기울임");
        assertThat(StockChatHtml.sanitize("<b>b태그</b><span style=\"font-weight:700\">숫자굵기</span>")).isEqualTo("<strong>b태그숫자굵기</strong>");
        assertThat(StockChatHtml.sanitize("<span style=\"font-weight:500\">보통</span>")).isEqualTo("보통");
    }

    @Test
    void 위험한_태그는_내용까지_버리고_속성은_남기지_않는다() {
        assertThat(StockChatHtml.sanitize("가<script>alert(1)</script>나<style>p{}</style>다<iframe src=x>속</iframe>")).isEqualTo("가나다");
        assertThat(StockChatHtml.sanitize("<a href=\"javascript:alert(1)\" onclick=\"x()\">눌러</a>")).isEqualTo("눌러");
        assertThat(StockChatHtml.sanitize("<img src=x onerror=alert(1)>")).isEmpty();
        assertThat(StockChatHtml.sanitize("1 &lt; 2 &amp; \"따옴\"")).isEqualTo("1 &lt; 2 &amp; &quot;따옴&quot;");
    }

    @Test
    void 글자색은_팔레트_안의_것만_소문자_hex_로() {
        assertThat(StockChatHtml.sanitize("<span style=\"color:#DC2626\">빨강</span>")).isEqualTo("<span style=\"color:#dc2626\">빨강</span>");
        assertThat(StockChatHtml.sanitize("<span style=\"color: rgb(37, 99, 235)\">파랑</span>")).isEqualTo("<span style=\"color:#2563eb\">파랑</span>");
        assertThat(StockChatHtml.sanitize("<font color=\"#16a34a\">초록</font>")).isEqualTo("<span style=\"color:#16a34a\">초록</span>");
        assertThat(StockChatHtml.sanitize("<span style=\"color:#123456\">팔레트밖</span>")).isEqualTo("팔레트밖");
        assertThat(StockChatHtml.sanitize("<span style=\"color:red;background:url(x)\">이름색</span>")).isEqualTo("이름색");
        assertThat(StockChatHtml.colorToHex("rgb(300, 0, 0)")).isNull();
    }

    @Test
    void 굵게와_색이_겹치면_strong_이_바깥() {
        assertThat(StockChatHtml.sanitize("<strong><span style=\"color:#9333ea\">보라굵게</span></strong>"))
                .isEqualTo("<strong><span style=\"color:#9333ea\">보라굵게</span></strong>");
    }

    @Test
    void 로보티콘_그림은_토큰으로_다른_그림은_버린다() {
        assertThat(StockChatHtml.sanitize("좋아<img data-emoticon-id=\"42\" src=\"/e/42.png\">")).isEqualTo("좋아:emo-42:");
        assertThat(StockChatHtml.sanitize("<img data-emoticon-id=\"4a\" src=x>")).isEmpty();
    }

    @Test
    void 줄바꿈과_블록은_공백_하나로_앞뒤_공백은_뗀다() {
        assertThat(StockChatHtml.sanitize("<p> 첫줄 </p><p>둘째<br><br>셋째</p>  ")).isEqualTo("첫줄 둘째 셋째");
        assertThat(StockChatHtml.sanitize("<p>   </p><br>")).isEmpty();
        assertThat(StockChatHtml.sanitize("가 　나")).isEqualTo("가 나");
    }

    @Test
    void 글자_수는_코드_포인트로_로보티콘_토큰은_1자() {
        assertThat(StockChatHtml.length("가나다")).isEqualTo(3);
        assertThat(StockChatHtml.length("😀😀")).isEqualTo(2);
        assertThat(StockChatHtml.length("가:emo-123456789:나")).isEqualTo(3);
        assertThat(StockChatHtml.length("")).isZero();
        assertThat(StockChatHtml.length("가".repeat(StockChatHtml.TEXT_MAX))).isEqualTo(200);
    }

    @Test
    void 링크와_도메인_모양을_잡는다() {
        assertThat(StockChatHtml.hasLink("여기 https://example.com 보세요")).isTrue();
        assertThat(StockChatHtml.hasLink("naver.com 들어가")).isTrue();
        assertThat(StockChatHtml.hasLink("www.example.co.kr")).isTrue();
        assertThat(StockChatHtml.hasLink("삼성전자 오늘 3.5% 올랐네요")).isFalse();
        assertThat(StockChatHtml.hasLink("코스피 2,650.12 마감")).isFalse();
    }
}
