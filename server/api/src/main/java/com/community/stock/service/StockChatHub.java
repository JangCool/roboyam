package com.community.stock.service;

import com.community.stock.dto.response.StockChatEventView;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.json.JsonMapper;

/**
 * 이 api 서버가 가진 주식 채팅 SSE 연결들(stock-page-contract 「3차 실시간 채팅 서버」). 이벤트는 {@code data:} 한 줄 JSON({@link StockChatEventView}, 이벤트 이름 없음 —
 * 화면 {@code EventSource.onmessage}). 서버 여러 대 사이의 전달은 {@link StockChatListener}(PostgreSQL LISTEN)가 하고, 이 클래스는 자기 연결에만 보낸다.
 *
 * <p>{@code mine} 은 연결마다 다르다 — 연결을 연 회원 ID · 비회원 브라우저 ID(쿼리 {@code guestId})로 정한다. JSON 은 메시지마다 두 벌(남의 것 · 내 것)만 만든다.
 * 보내다 실패한 연결(끊긴 브라우저)은 목록에서 뺀다. 연결은 {@value #TIMEOUT_MILLIS}ms 뒤 서버가 닫는다(화면이 다시 붙고 빠진 것을 {@code after} 로 받는다).
 *
 * <p>서버를 내릴 때({@link ContextClosedEvent} — 웹 서버의 정상 종료 대기보다 먼저 온다) 연결을 모두 닫는다. 열린 SSE 는 끝나지 않는 요청이라 그대로 두면 정상 종료가
 * 시간 제한(30초)까지 기다린다. 닫힌 화면은 다른 서버로 다시 붙는다(내리는 서버는 새 연결을 받지 않는다).
 */
@Component
public class StockChatHub {

    private static final Logger log = LoggerFactory.getLogger(StockChatHub.class);

    /** 연결 하나의 최대 시간(30분) — 지나면 닫혀 화면이 다시 붙는다 */
    static final long TIMEOUT_MILLIS = 30L * 60 * 1000;
    private static final MediaType UTF8_TEXT = new MediaType("text", "plain", StandardCharsets.UTF_8);

    /** 연결을 연 사람 — 회원 ID(비회원 null) · 비회원 브라우저 ID(없으면 null) */
    record Viewer(Long userId, String guestId) {
    }

    private final Map<SseEmitter, Viewer> emitters = new ConcurrentHashMap<>();
    private final JsonMapper json;
    /** 내리는 중 — 새 연결은 열자마자 닫는다 */
    private volatile boolean closing;

    public StockChatHub(JsonMapper json) {
        this.json = json;
    }

    /** 새 연결 — 붙자마자 지금 접속 수를 한 번 보낸다(응답 머리가 바로 나가 화면 {@code onopen} 이 늦지 않게) */
    public SseEmitter open(Long userId, String guestId, int online) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MILLIS);
        emitters.put(emitter, new Viewer(userId, userId == null ? guestId : null));
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> {
            emitters.remove(emitter);
            emitter.complete();
        });
        emitter.onError(e -> emitters.remove(emitter));
        send(emitter, write(StockChatEventView.online(online)));
        if (closing) {
            drop(emitter);
        }
        return emitter;
    }

    /** 이 서버의 연결 수 */
    public int size() {
        return emitters.size();
    }

    /** 새 메시지 — 연결마다 {@code mine} 을 채워 보낸다 */
    public void message(StockChatService.Broadcast b) {
        if (emitters.isEmpty()) {
            return;
        }
        String others = write(StockChatEventView.message(b.message().withMine(false)));
        String mineJson = null;
        for (Map.Entry<SseEmitter, Viewer> e : emitters.entrySet()) {
            Viewer v = e.getValue();
            boolean mine = StockChatViews.mine(b.authorId(), b.guestId(), v.userId(), v.guestId());
            if (mine && mineJson == null) {
                mineJson = write(StockChatEventView.message(b.message().withMine(true)));
            }
            send(e.getKey(), mine ? mineJson : others);
        }
    }

    /** 운영자가 가림 */
    public void hidden(long id) {
        broadcast(write(StockChatEventView.hidden(id)));
    }

    /** 접속 수가 바뀜 */
    public void online(int online) {
        broadcast(write(StockChatEventView.online(online)));
    }

    /** 하트비트 주석(Cloudflare 100초 · ALB 60초 유휴 끊김 막기) */
    public void heartbeat() {
        for (SseEmitter emitter : emitters.keySet()) {
            try {
                emitter.send(SseEmitter.event().comment("hb"));
            } catch (IOException | IllegalStateException e) {
                drop(emitter);
            }
        }
    }

    /** 서버를 내린다 — 정상 종료가 열린 SSE 를 기다리지 않게 먼저 닫는다 */
    @EventListener(ContextClosedEvent.class)
    public void onShutdown() {
        closing = true;
        closeAll();
    }

    /** 모든 연결을 닫는다 — 리스너가 다시 붙었을 때(그사이 알림을 놓쳤을 수 있다 — 화면이 다시 붙어 {@code after} 로 받는다) */
    public void closeAll() {
        for (SseEmitter emitter : emitters.keySet()) {
            emitters.remove(emitter);
            try {
                emitter.complete();
            } catch (RuntimeException ignored) {
                // 이미 끝난 연결
            }
        }
    }

    private void broadcast(String data) {
        for (SseEmitter emitter : emitters.keySet()) {
            send(emitter, data);
        }
    }

    private void send(SseEmitter emitter, String data) {
        try {
            emitter.send(SseEmitter.event().data(data, UTF8_TEXT));
        } catch (IOException | IllegalStateException e) {
            drop(emitter);
        }
    }

    private void drop(SseEmitter emitter) {
        if (emitters.remove(emitter) != null) {
            try {
                emitter.complete();
            } catch (RuntimeException ignored) {
                // 이미 끝난 연결
            }
        }
    }

    private String write(StockChatEventView event) {
        try {
            return json.writeValueAsString(event);
        } catch (RuntimeException e) {
            log.warn("주식 채팅 이벤트를 JSON 으로 만들지 못했다 type={}", event.type());
            throw e;
        }
    }
}
