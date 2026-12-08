package com.community.stock.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 주식 채팅 숫자 규칙({@link StockChatRules}) — 보내기 간격 · 이미지 한도(user-web {@code UtilStockChat.imageWaitMs} 와 같은 계산) · 비회원 ID.
 */
class StockChatRulesTest {

    private static final Instant NOW = Instant.parse("2026-12-08T03:00:00Z");

    @Test
    void 보내기_간격_안이면_남은_시간_지났으면_0() {
        assertThat(StockChatRules.sendWaitMillis(null, NOW, 3)).isZero();
        assertThat(StockChatRules.sendWaitMillis(NOW.minusMillis(1200), NOW, 3)).isEqualTo(1800);
        assertThat(StockChatRules.sendWaitMillis(NOW.minusSeconds(3), NOW, 3)).isZero();
        assertThat(StockChatRules.sendWaitMillis(NOW.minusSeconds(4), NOW, 10)).isEqualTo(6000);
        assertThat(StockChatRules.sendWaitMillis(NOW.minusSeconds(10), NOW, 10)).isZero();
    }

    @Test
    void 기다릴_초는_올림하고_최소_1초() {
        assertThat(StockChatRules.ceilSeconds(1)).isEqualTo(1);
        assertThat(StockChatRules.ceilSeconds(1000)).isEqualTo(1);
        assertThat(StockChatRules.ceilSeconds(1001)).isEqualTo(2);
        assertThat(StockChatRules.ceilSeconds(0)).isEqualTo(1);
    }

    @Test
    void 이미지_한도_안이면_올릴_수_있다() {
        List<Instant> used = List.of(NOW.minusSeconds(60));
        assertThat(StockChatRules.imageWaitMillis(used, true, 5, 2, NOW)).isZero();
        assertThat(StockChatRules.imageWaitMillis(List.of(), true, 5, 2, NOW)).isZero();
    }

    @Test
    void 이미지_한도를_채우면_가장_오래된_것이_빠질_때까지_기다린다() {
        // 5분에 2장 — 4분 전 · 1분 전에 올렸으면 4분 전 것이 빠지는 1분 뒤
        List<Instant> used = List.of(NOW.minusSeconds(60), NOW.minusSeconds(240));
        assertThat(StockChatRules.imageWaitMillis(used, true, 5, 2, NOW)).isEqualTo(60_000);
        // 3장이 창 안에 있어도 count 번째로 새로운 것 기준
        List<Instant> three = List.of(NOW.minusSeconds(30), NOW.minusSeconds(120), NOW.minusSeconds(200));
        assertThat(StockChatRules.imageWaitMillis(three, true, 5, 2, NOW)).isEqualTo(180_000);
    }

    @Test
    void 창_밖의_업로드는_세지_않고_한도를_끄면_0() {
        List<Instant> used = List.of(NOW.minusSeconds(300), NOW.minusSeconds(400), NOW.minusSeconds(10));
        assertThat(StockChatRules.imageWaitMillis(used, true, 5, 2, NOW)).isZero();
        List<Instant> full = List.of(NOW.minusSeconds(10), NOW.minusSeconds(20));
        assertThat(StockChatRules.imageWaitMillis(full, false, 5, 2, NOW)).isZero();
        assertThat(StockChatRules.imageWaitMillis(full, true, 5, 2, NOW)).isEqualTo(280_000);
    }

    @Test
    void 비회원_ID는_영숫자_12자_표시는_앞_4자() {
        assertThat(StockChatRules.validGuestId("Ab3dEf7hIj9K")).isTrue();
        assertThat(StockChatRules.validGuestId("Ab3dEf7hIj9")).isFalse();
        assertThat(StockChatRules.validGuestId("Ab3dEf7hIj9K1")).isFalse();
        assertThat(StockChatRules.validGuestId("Ab3dEf7h-j9K")).isFalse();
        assertThat(StockChatRules.validGuestId(null)).isFalse();
        assertThat(StockChatRules.guestCode("Ab3dEf7hIj9K")).isEqualTo("Ab3d");
    }
}
