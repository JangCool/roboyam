package com.community.stock.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * 주식 채팅 속도 한도(429, {@code retryAfterSeconds} + {@code Retry-After}) — {@code CHAT_TOO_FAST}(보내기 간격 — 문구 인자 = 간격 초) ·
 * {@code CHAT_IMAGE_LIMIT}(이미지 한도 — 문구 인자 = 분 · 번) · {@code CHAT_STICKER_TOO_FAST}(스티커 보내기 간격 — 문구 인자 = 남은 초).
 */
public class StockChatRateLimitException extends CommonException {

    private StockChatRateLimitException(String code, MessageRef message, long retryAfterSeconds) {
        super(HttpStatus.TOO_MANY_REQUESTS, code, message, Map.of(), Math.max(1, retryAfterSeconds));
    }

    public static StockChatRateLimitException tooFast(int gapSeconds, long retryAfterSeconds) {
        return new StockChatRateLimitException("CHAT_TOO_FAST", new MessageRef("error.CHAT_TOO_FAST", String.valueOf(gapSeconds)), retryAfterSeconds);
    }

    /** 스티커 보내기 간격(stock-chat-sticker-contract) — {@code CHAT_STICKER_TOO_FAST}, 문구 인자 = 남은 초 */
    public static StockChatRateLimitException stickerTooFast(long retryAfterSeconds) {
        long wait = Math.max(1, retryAfterSeconds);
        return new StockChatRateLimitException("CHAT_STICKER_TOO_FAST", new MessageRef("error.CHAT_STICKER_TOO_FAST", String.valueOf(wait)), wait);
    }

    public static StockChatRateLimitException imageLimit(int windowMinutes, int count, long retryAfterSeconds) {
        return new StockChatRateLimitException("CHAT_IMAGE_LIMIT", new MessageRef("error.CHAT_IMAGE_LIMIT", String.valueOf(windowMinutes), String.valueOf(count)),
                retryAfterSeconds);
    }
}
