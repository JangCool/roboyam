package com.community.stock.service;

import com.community.stock.dto.response.StockChatEventView;
import com.community.stock.dto.response.StockChatRestrictionView;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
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

    /** 연결을 연 사람 — 회원 ID(비회원 null) · 비회원 브라우저 ID(없으면 null) · 접속 수에서 한 사람으로 세는 열쇠({@link #viewerKey}) · 연결 번호(무작위 — 화면이 나갈 때 돌려보낸다) */
    record Viewer(Long userId, String guestId, String key, String connection, boolean active, String ipHash) {

        Viewer withActive(boolean value) {
            return value == active ? this : new Viewer(userId, guestId, key, connection, value, ipHash);
        }
    }

    private final Map<SseEmitter, Viewer> emitters = new ConcurrentHashMap<>();
    private final JsonMapper json;
    /** 내리는 중 — 새 연결은 열자마자 닫는다 */
    private volatile boolean closing;

    public StockChatHub(JsonMapper json) {
        this.json = json;
    }

    /**
     * 접속 수에서 한 사람으로 세는 열쇠 — 회원 {@code m:회원ID} · 비회원 {@code g:브라우저ID} · 둘 다 없으면 연결마다 {@code c:무작위}(사용자 2026-12-12 「실제 참여자를 세야지」).
     * 탭 여러 개 · 새로고침(끊긴 옛 연결은 하트비트에 걸릴 때까지 남는다) · 서버 여러 대에 붙어도 같은 사람은 같은 열쇠다.
     */
    public static String viewerKey(Long userId, String guestId) {
        if (userId != null) {
            return "m:" + userId;
        }
        return guestId != null ? "g:" + guestId : "c:" + UUID.randomUUID();
    }

    /** 새 연결 — 붙자마자 지금 접속 수와 이 연결 번호를 한 번 보낸다(응답 머리가 바로 나가 화면 {@code onopen} 이 늦지 않게) */
    public SseEmitter open(Long userId, String guestId, String viewerKey, boolean active, int online) {
        return open(userId, guestId, viewerKey, active, online, null);
    }

    /**
     * 새 연결 — {@code ipHash} = 요청 IP 의 해시(손님 강퇴 · 차단 알림을 IP 로 고를 때 — 회원 연결은 쓰지 않는다, 없으면 null)
     */
    public SseEmitter open(Long userId, String guestId, String viewerKey, boolean active, int online, String ipHash) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MILLIS);
        String connection = UUID.randomUUID().toString();
        emitters.put(emitter, new Viewer(userId, userId == null ? guestId : null, viewerKey, connection, active, userId == null ? ipHash : null));
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> {
            emitters.remove(emitter);
            emitter.complete();
        });
        emitter.onError(e -> emitters.remove(emitter));
        send(emitter, write(StockChatEventView.welcome(online, connection)));
        if (closing) {
            drop(emitter);
        }
        return emitter;
    }

    /** 이 서버의 연결 수 */
    public int size() {
        return emitters.size();
    }

    /**
     * 화면이 나갔다고 알린 연결을 닫는다(사용자 2026-12-12 — 하트비트를 기다리지 않고 접속 수에서 바로 빼기). 이 서버에 그 연결이 없으면 빈 값(다른 서버 것).
     *
     * @return 닫은 연결의 사람 열쇠 — 같은 사람의 다른 참여 중 연결(탭)이 이 서버에 남아 있으면 빈 값(아직 참여 중)
     */
    public Optional<String> leave(String connection) {
        for (Map.Entry<SseEmitter, Viewer> e : emitters.entrySet()) {
            if (!e.getValue().connection().equals(connection)) {
                continue;
            }
            String key = e.getValue().key();
            drop(e.getKey());
            return stillActive(key) ? Optional.empty() : Optional.of(key);
        }
        return Optional.empty();
    }

    /** 바뀐 참여 상태 — 접속 수에 그 사람을 넣을지({@code joined}) 뺄지 */
    public record ActiveChange(String key, boolean joined) {
    }

    /**
     * 연결의 참여 상태를 바꾼다(사용자 2026-12-12 「채팅방 참여할 때만 세야지」 — 채팅 창이 화면에 보이는 동안만 참여, 가젯 미리 보기 · 채팅을 안 연 모바일은 받기만).
     * 이 서버에 그 연결이 없거나 이미 그 상태면 빈 값.
     *
     * @return 넣기 = 그 사람이 이제 참여 중 · 빼기 = 같은 사람의 다른 참여 중 연결이 이 서버에 없을 때만
     */
    public Optional<ActiveChange> setActive(String connection, boolean active) {
        for (Map.Entry<SseEmitter, Viewer> e : emitters.entrySet()) {
            Viewer v = e.getValue();
            if (!v.connection().equals(connection)) {
                continue;
            }
            if (v.active() == active || !emitters.replace(e.getKey(), v, v.withActive(active))) {
                return Optional.empty();
            }
            if (active) {
                return Optional.of(new ActiveChange(v.key(), true));
            }
            return stillActive(v.key()) ? Optional.empty() : Optional.of(new ActiveChange(v.key(), false));
        }
        return Optional.empty();
    }

    private boolean stillActive(String key) {
        for (Viewer other : emitters.values()) {
            if (other.active() && other.key().equals(key)) {
                return true;
            }
        }
        return false;
    }

    /** 이 서버의 연결 번호들(붙은 차례 아님) — 시험용 */
    java.util.List<String> connections() {
        return emitters.values().stream().map(Viewer::connection).toList();
    }

    /** 이 서버에서 채팅에 참여 중인 사람들(겹침 없음) — 탭 여러 개는 한 사람, 받기만 하는 연결(가젯 미리 보기)은 빼고 */
    public Set<String> viewerKeys() {
        Set<String> keys = new HashSet<>();
        for (Viewer v : emitters.values()) {
            if (v.active()) {
                keys.add(v.key());
            }
        }
        return keys;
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

    /**
     * 강퇴 · 차단이 바뀌었다(새로 막음 · 늘림 · 관리자 해제) — 대상 연결에만 보낸다. 회원 대상은 그 회원 ID 로 연 연결, 손님 대상은 같은 IP 해시로 연 비회원 연결.
     *
     * @param restriction 지금 걸린 제한(풀렸으면 null → {@code unrestricted})
     */
    public void restriction(Long userId, String ipHash, StockChatRestrictionView restriction) {
        if (emitters.isEmpty() || (userId == null && ipHash == null)) {
            return;
        }
        String data = null;
        for (Map.Entry<SseEmitter, Viewer> e : emitters.entrySet()) {
            Viewer v = e.getValue();
            boolean target = userId != null ? userId.equals(v.userId()) : v.userId() == null && ipHash.equals(v.ipHash());
            if (!target) {
                continue;
            }
            if (data == null) {
                data = write(restriction == null ? StockChatEventView.unrestricted() : StockChatEventView.restricted(restriction));
            }
            send(e.getKey(), data);
        }
    }

    /** 가려짐 — 운영자가 가림 · 운영진이 지움({@code STAFF}) · 쓴 사람이 지움({@code AUTHOR}) */
    public void hidden(long id, String hiddenBy) {
        broadcast(write(StockChatEventView.hidden(id, hiddenBy)));
    }

    /** 속보 · 외신 글이 막 올라옴 — 모든 연결에 */
    public void breaking(long postId) {
        broadcast(write(StockChatEventView.breaking(postId)));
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
