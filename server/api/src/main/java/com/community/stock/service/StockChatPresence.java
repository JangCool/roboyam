package com.community.stock.service;

import com.community.stock.repository.master.StockChatStore;
import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 주식 채팅 SSE 의 서버별 주기 일(stock-page-contract 「3차 실시간 채팅 서버」) — 연결을 가진 api 서버만 할 수 있는 일이라 「api 에 배치 금지」 규칙의 예외다(계약에 적음).
 * 데이터 정리는 여기서 하지 않는다(관리자 배치 stock-daily 의 chat-cleanup 단계).
 *
 * <ul>
 *   <li>하트비트: {@value #HEARTBEAT_MILLIS}ms 마다 연결마다 주석 한 줄(Cloudflare 100초 · ALB 유휴 끊김 막기).</li>
 *   <li>접속 수: {@value #PRESENCE_MILLIS}ms 마다 이 서버(프로세스 — 기동 때 정한 무작위 ID)의 연결 수를 DB 에 덮어쓰고, 최근 60초 안에 적힌 줄의 합이 바뀌었으면
 *       {@code online} 이벤트를 보낸다. 연결이 0 이고 지난번에도 0 이면 쓰지 않는다. 내릴 때 자기 줄을 지운다.</li>
 * </ul>
 */
@Component
public class StockChatPresence {

    private static final Logger log = LoggerFactory.getLogger(StockChatPresence.class);

    static final long HEARTBEAT_MILLIS = 25_000;
    static final long PRESENCE_MILLIS = 15_000;

    private final StockChatHub hub;
    private final StockChatStore store;
    private final StockChatService chat;
    private final Clock clock;
    private final String instanceId = UUID.randomUUID().toString();
    private int lastWritten;
    private int lastOnline = -1;

    public StockChatPresence(StockChatHub hub, StockChatStore store, StockChatService chat, ObjectProvider<Clock> clocks) {
        this.hub = hub;
        this.store = store;
        this.chat = chat;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    @Scheduled(fixedDelay = HEARTBEAT_MILLIS, initialDelay = HEARTBEAT_MILLIS)
    public void heartbeat() {
        hub.heartbeat();
    }

    @Scheduled(fixedDelay = PRESENCE_MILLIS, initialDelay = 5_000)
    public void presence() {
        int connections = hub.size();
        try {
            if (connections > 0 || lastWritten != 0) {
                store.writePresence(instanceId, connections, clock.instant());
                lastWritten = connections;
            }
            if (connections == 0) {
                lastOnline = -1;
                return;
            }
            int online = chat.online();
            if (online != lastOnline) {
                lastOnline = online;
                hub.online(online);
            }
        } catch (RuntimeException e) {
            log.warn("주식 채팅 접속 수를 적지 못했다 사유={}", e.getClass().getSimpleName());
        }
    }

    @PreDestroy
    public void shutdown() {
        try {
            store.deletePresence(instanceId);
        } catch (RuntimeException e) {
            log.debug("주식 채팅 접속 수 줄을 지우지 못했다(60초 뒤 합에서 빠진다)");
        }
    }
}
