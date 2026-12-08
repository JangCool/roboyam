package com.community.stock.controller;

import com.community.stock.service.StockChatRules;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.Instant;
import org.springframework.stereotype.Component;

/**
 * 주식 채팅 비회원의 자동입력 방지 통과 기록 — 서버 세션(Spring Session JDBC)에 끝 시각만 둔다(1시간). 웹 계층의 도우미다(서비스는 세션을 모른다).
 * 비로그인 상태에서 새로 만든 세션은 기한을 통과 시간에 맞춰 짧게 둔다(기본 세션 기한을 쓰지 않는다). 세션이 먼저 끝나면 다시 묻는다.
 */
@Component
public class StockChatGuestPass {

    static final String ATTRIBUTE = "irobit.stock.chat.guestPassUntil";

    /** 살아 있는 통과 기록의 끝 시각 — 없거나 지났으면 null(세션을 만들지 않는다) */
    public Instant until(HttpServletRequest request, Instant now) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(ATTRIBUTE);
        if (!(value instanceof Long millis)) {
            return null;
        }
        Instant until = Instant.ofEpochMilli(millis);
        return until.isAfter(now) ? until : null;
    }

    /** 방금 통과했다 — 끝 시각(지금 + 1시간)을 두고 돌려준다 */
    public Instant remember(HttpServletRequest request, Instant now) {
        boolean created = request.getSession(false) == null;
        HttpSession session = request.getSession(true);
        if (created) {
            session.setMaxInactiveInterval((int) StockChatRules.GUEST_PASS.toSeconds());
        }
        Instant until = now.plus(StockChatRules.GUEST_PASS);
        session.setAttribute(ATTRIBUTE, until.toEpochMilli());
        return until;
    }
}
