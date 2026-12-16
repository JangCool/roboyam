package com.community.stock.service;

import com.community.stock.repository.master.StockChatStore;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;
import org.postgresql.PGConnection;
import org.postgresql.PGNotification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * 주식 채팅 실시간 알림 받기(stock-page-contract 「3차 실시간 채팅 서버」) — api 서버마다 DB 연결 하나를 따로 열어(커넥션 풀 밖) {@code LISTEN stock_chat} 한다.
 * 보내기·가리기 트랜잭션이 {@code pg_notify} 한 알림은 커밋될 때만 오고, 페이로드는 {@code m:<ID>}(새 메시지) · {@code h:<ID>}(가림 · 삭제) · {@code n:<글 ID>}(속보·외신 글) · {@code r:<제한 ID>}(강퇴 · 차단 바뀜) 등이다 — 받은 서버가 표를 읽어
 * 자기 SSE 연결({@link StockChatHub})에 보낸다.
 *
 * <p>연결이 끊기면 1초부터 30초까지 늘려 가며 다시 붙는다. 다시 붙으면(처음 붙을 때 말고) 그사이 알림을 놓쳤을 수 있으니 이 서버의 SSE 연결을 모두 닫는다 — 화면이 다시
 * 붙고 빠진 것을 {@code after} 로 받는다. 끊김을 늦지 않게 알도록 30초마다 {@code SELECT 1} 을 보낸다.
 * 연결을 가진 서버만 할 수 있는 일이라 「api 에 배치 금지」 규칙의 예외다(계약에 적음).
 */
@Component
public class StockChatListener implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(StockChatListener.class);

    private static final int WAIT_MILLIS = 5_000;
    private static final long PING_MILLIS = 30_000;
    private static final long BACKOFF_MIN = 1_000;
    private static final long BACKOFF_MAX = 30_000;

    private final StockChatService chat;
    private final StockChatHub hub;
    private final StockChatPresence presence;
    private final StockChatRestrictionService restrictions;
    private final Environment env;
    private volatile boolean running;
    private volatile Connection connection;
    private Thread thread;

    public StockChatListener(StockChatService chat, StockChatHub hub, StockChatPresence presence, StockChatRestrictionService restrictions, Environment env) {
        this.restrictions = restrictions;
        this.chat = chat;
        this.hub = hub;
        this.presence = presence;
        this.env = env;
    }

    @Override
    public void start() {
        running = true;
        thread = new Thread(this::loop, "stock-chat-listen");
        thread.setDaemon(true);
        thread.start();
    }

    @Override
    public void stop() {
        running = false;
        Connection c = connection;
        if (c != null) {
            try {
                c.close();
            } catch (SQLException ignored) {
                // 내리는 중
            }
        }
        if (thread != null) {
            thread.interrupt();
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    private void loop() {
        boolean first = true;
        long backoff = BACKOFF_MIN;
        while (running) {
            try (Connection c = open()) {
                connection = c;
                try (Statement st = c.createStatement()) {
                    st.execute("LISTEN " + StockChatStore.CHANNEL);
                }
                PGConnection pg = c.unwrap(PGConnection.class);
                if (!first) {
                    log.info("주식 채팅 알림 연결을 다시 붙였다 — 이 서버의 SSE 연결 {}개를 닫아 다시 붙게 한다", hub.size());
                    hub.closeAll();
                }
                first = false;
                backoff = BACKOFF_MIN;
                long lastPing = System.currentTimeMillis();
                while (running) {
                    PGNotification[] notes = pg.getNotifications(WAIT_MILLIS);
                    if (notes != null) {
                        for (PGNotification n : notes) {
                            handle(n.getParameter());
                        }
                    }
                    if (System.currentTimeMillis() - lastPing >= PING_MILLIS) {
                        try (Statement st = c.createStatement()) {
                            st.execute("SELECT 1");
                        }
                        lastPing = System.currentTimeMillis();
                    }
                }
            } catch (SQLException | RuntimeException e) {
                if (!running) {
                    return;
                }
                log.warn("주식 채팅 알림 연결이 끊겼다 — {}ms 뒤 다시 붙는다 사유={}", backoff, e.getClass().getSimpleName());
                try {
                    Thread.sleep(backoff);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return;
                }
                backoff = Math.min(backoff * 2, BACKOFF_MAX);
            } finally {
                connection = null;
            }
        }
    }

    /** 알림 하나 — 실패해도 다음 알림은 받는다 */
    void handle(String payload) {
        if (payload == null || payload.length() < 3 || payload.charAt(1) != ':') {
            return;
        }
        if (payload.charAt(0) == 'a' || payload.charAt(0) == 'p') {
            // 참여 알림 'a:<연결 번호>'(채팅 창이 보임) · 'p:<연결 번호>'(가려짐 — 받기만) — 그 연결을 가진 서버만 상태를 바꾸고 접속 수에 넣거나 뺀다
            try {
                hub.setActive(payload.substring(2), payload.charAt(0) == 'a')
                        .ifPresent(c -> {
                            if (c.joined()) {
                                presence.joined(c.key());
                            } else {
                                presence.left(c.key());
                            }
                        });
            } catch (RuntimeException e) {
                log.warn("주식 채팅 참여 알림을 처리하지 못했다 사유={}", e.getClass().getSimpleName());
            }
            return;
        }
        if (payload.charAt(0) == 'l') {
            // 나감 알림 'l:<연결 번호>' — 그 연결을 가진 서버만 닫고, 그 사람의 마지막 연결이었으면 접속 줄을 지운다
            try {
                hub.leave(payload.substring(2)).ifPresent(presence::left);
            } catch (RuntimeException e) {
                log.warn("주식 채팅 나감 알림을 처리하지 못했다 사유={}", e.getClass().getSimpleName());
            }
            return;
        }
        long id;
        try {
            id = Long.parseLong(payload.substring(2));
        } catch (NumberFormatException e) {
            return;
        }
        try {
            switch (payload.charAt(0)) {
                case 'm' -> chat.broadcast(id).ifPresent(hub::message);
                case 'h' -> hub.hidden(id, chat.hiddenBy(id));
                // 뉴스 게시판 속보·외신 글(StockBreakingSignal) — 읽을 표 없이 글 ID 만 모든 연결에
                case 'n' -> hub.breaking(id);
                // 강퇴 · 차단이 바뀜(새로 막음 · 늘림 · 관리자 해제) — 대상의 지금 상태를 읽어 대상 연결에만
                case 'r' -> restrictions.notice(id).ifPresent(n -> hub.restriction(n.userId(), n.ipHash(), n.restriction()));
                default -> {
                }
            }
        } catch (RuntimeException e) {
            log.warn("주식 채팅 알림을 보내지 못했다 payload={} 사유={}", payload, e.getClass().getSimpleName());
        }
    }

    /** 풀 밖의 전용 연결 — 앱 데이터소스와 같은 주소·계정(비밀번호는 기동 때 ENC 를 푼 값) */
    private Connection open() throws SQLException {
        Properties props = new Properties();
        String user = env.getProperty("spring.datasource.username");
        String password = env.getProperty("spring.datasource.password");
        if (user != null) {
            props.setProperty("user", user);
        }
        if (password != null) {
            props.setProperty("password", password);
        }
        props.setProperty("tcpKeepAlive", "true");
        props.setProperty("ApplicationName", "irobit-stock-chat-listen");
        return DriverManager.getConnection(env.getRequiredProperty("spring.datasource.url"), props);
    }
}
