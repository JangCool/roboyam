package com.community.stock.controller;

import com.community.auth.dto.AuthUser;
import com.community.stock.dto.request.StockChatStickerSendRequest;
import com.community.stock.dto.response.StockChatSentView;
import com.community.stock.dto.response.StockChatStickerPinnedView;
import com.community.stock.dto.response.StockChatStickerRankView;
import com.community.stock.dto.response.StockChatStickersView;
import com.community.stock.service.StockChatStickerService;
import com.community.zconfiguration.response.ApiResponse;
import com.community.zconfiguration.web.ClientIpResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 채팅 스티커 API(stock-chat-sticker-contract). 읽기는 비회원도(SecurityConfig), 보내기는 회원만(CSRF). JSON 응답은 {@code Cache-Control: no-store}.
 *
 * <ul>
 *   <li>{@code GET /api/stock/chat/stickers} 켠 상품 + 설정({@code sendIntervalSec} · {@code pinSec}) + 로그인 회원의 {@code nextSendAt}</li>
 *   <li>{@code POST /api/stock/chat/stickers/send} {@code {stickerId, qty, message?}} → 201 {@code {message, guestVerifiedUntil: null}}(보통 보내기 응답과 같은 모양) —
 *       실시간은 기존 SSE {@code message} 이벤트에 같은 모양으로 실린다</li>
 *   <li>{@code GET /api/stock/chat/stickers/pinned} 지금 위 띠에 머무는 것(새것부터, 최대 20)</li>
 *   <li>{@code GET /api/stock/chat/stickers/rank?period=DAY|WEEK|MONTH} 순위</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/stock/chat/stickers")
public class StockChatStickerController {

    private final StockChatStickerService stickers;
    private final ClientIpResolver ipResolver;

    public StockChatStickerController(StockChatStickerService stickers, ClientIpResolver ipResolver) {
        this.stickers = stickers;
        this.ipResolver = ipResolver;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<StockChatStickersView>> list(Authentication authentication) {
        return noStore(stickers.list(userId(authentication)));
    }

    /**
     * 보내기 — 로그인 필요(401) · 회원 쓰기 자격 403 · 강퇴 · 차단 403 {@code CHAT_RESTRICTED} · 내용 400 {@code fields.stickerId|qty|message} · 링크 400 {@code CHAT_LINK} ·
     * 로보티콘 409 {@code EMOTICON_NOT_OWNED} · 홍보 낱말 400 {@code CHAT_BLOCKED_WORD} · 간격 429 {@code CHAT_STICKER_TOO_FAST}({@code retryAfterSeconds} + {@code Retry-After})
     */
    @PostMapping("/send")
    public ResponseEntity<ApiResponse<StockChatSentView>> send(@RequestBody(required = false) StockChatStickerSendRequest body, Authentication authentication,
                                                               HttpServletRequest request) {
        StockChatSentView sent = stickers.send(userId(authentication), body, ipResolver.resolve(request));
        return ResponseEntity.status(201).cacheControl(CacheControl.noStore()).body(ApiResponse.success(sent));
    }

    @GetMapping("/pinned")
    public ResponseEntity<ApiResponse<StockChatStickerPinnedView>> pinned() {
        return noStore(stickers.pinned());
    }

    /** 순위 — {@code period} 없으면 DAY, 그 밖의 값 400 {@code fields.period} */
    @GetMapping("/rank")
    public ResponseEntity<ApiResponse<StockChatStickerRankView>> rank(@RequestParam(required = false) String period, Authentication authentication) {
        return noStore(stickers.rank(period, userId(authentication)));
    }

    private static <T> ResponseEntity<ApiResponse<T>> noStore(T data) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(data));
    }

    private static Long userId(Authentication authentication) {
        return authentication != null && authentication.getPrincipal() instanceof AuthUser principal ? principal.id() : null;
    }
}
