package com.community.stock.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 주식 채팅 금지어({@link StockChatWords}) — 줄마다 한 낱말, 비교는 NFKC · 소문자 · 공백과 보이지 않는 글자를 뺀 모양. */
class StockChatWordsTest {

    @Test
    void 줄마다_낱말_빈_줄과_같은_낱말은_뺀다() {
        assertThat(StockChatWords.parse(" 리딩방 \n\n카톡\r\n리 딩 방\nKAKAO\nkakao")).containsExactly("리딩방", "카톡", "KAKAO");
        assertThat(StockChatWords.parse(null)).isEmpty();
        assertThat(StockChatWords.parse("   ")).isEmpty();
    }

    @Test
    void 띄어쓰기_대소문자_전각_보이지_않는_글자로_피해가지_못한다() {
        List<String> words = StockChatWords.parse("리딩방\nkakao");
        assertThat(StockChatWords.find("무료 리 딩 방 오세요", words)).contains("리딩방");
        assertThat(StockChatWords.find("리​딩­방", words)).contains("리딩방");
        assertThat(StockChatWords.find("ＫＡＫＡＯ 문의", words)).contains("kakao");
        assertThat(StockChatWords.find("오늘 장 좋네요", words)).isEmpty();
        assertThat(StockChatWords.find("아무거나", List.of())).isEmpty();
    }
}
