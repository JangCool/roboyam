package com.community.stock.service;

import com.community.stock.repository.master.StockChatStore;
import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.util.List;
import java.util.Set;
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
 *   <li>하트비트: {@value #HEARTBEAT_MILLIS}ms 마다 연결마다 주석 한 줄(Cloudflare 100초 · ALB 유휴 끊김 막기 · 끊긴 연결을 빨리 알아채기 — 쓰기가 실패해야 끊긴 줄 안다, 사용자 2026-12-12 25→10초).</li>
 *   <li>접속 수(사용자 2026-12-12 「실제 참여자를 세야지」 — 탭·연결 수가 아니라 사람 수, shared V324): {@value #PRESENCE_MILLIS}ms 마다 이 서버(프로세스 — 기동 때
 *       정한 무작위 ID)에 붙은 사람들({@link StockChatHub#viewerKey})을 DB 에 덮어쓰고, 이제 없는 자기 줄은 지운다. 접속 수 = 최근 60초 안에 적힌 사람 수 — 바뀌었으면
 *       {@code online} 이벤트. 사람이 0 이고 지난번에도 0 이면 쓰지 않는다. 새 연결은 {@link #join} 이 바로 적는다(들어오자마자 자기를 포함한 수). 내릴 때 자기 줄을 지운다.</li>
 * </ul>
 */
@Component
public class StockChatPresence {

    private static final Logger log = LoggerFactory.getLogger(StockChatPresence.class);

    static final long HEARTBEAT_MILLIS = 10_000;
    static final long PRESENCE_MILLIS = 15_000;
    /** 방금 붙어 {@link #join} 이 적었지만 아직 연결 목록에 오르기 전인 사람을 지우지 않게 남겨 두는 시간 */
    static final long JOIN_GRACE_MILLIS = 5_000;

    private final StockChatHub hub;
    private final StockChatStore store;
    private final StockChatService chat;
    private final Clock clock;
    private final String instanceId = UUID.randomUUID().toString();
    private boolean hadViewers;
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
    public synchronized void presence() {
        Set<String> viewers = hub.viewerKeys();
        try {
            if (!viewers.isEmpty() || hadViewers) {
                store.writePresence(instanceId, viewers, clock.instant());
                store.deletePresenceExcept(instanceId, viewers, clock.instant().minusMillis(JOIN_GRACE_MILLIS));
                hadViewers = !viewers.isEmpty();
            }
            if (viewers.isEmpty()) {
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

    /** 사람이 나갔다(마지막 연결을 닫았다고 화면이 알림 — {@link StockChatHub#leave}) — 줄을 바로 지우고 바뀐 접속 수를 곧바로 보낸다 */
    public synchronized void left(String viewerKey) {
        try {
            store.deletePresenceKey(instanceId, viewerKey);
            int online = chat.online();
            if (online != lastOnline) {
                lastOnline = online;
                hub.online(online);
            }
        } catch (RuntimeException e) {
            log.warn("주식 채팅 나간 사람을 지우지 못했다(다음 바퀴에 빠진다) 사유={}", e.getClass().getSimpleName());
        }
    }

    /** 사람이 채팅에 들어왔다(받기만 하던 연결이 참여로 — {@link StockChatHub#setActive}) — 줄을 바로 적고 바뀐 접속 수를 곧바로 보낸다 */
    public synchronized void joined(String viewerKey) {
        try {
            store.writePresence(instanceId, List.of(viewerKey), clock.instant());
            int online = chat.online();
            if (online != lastOnline) {
                lastOnline = online;
                hub.online(online);
            }
        } catch (RuntimeException e) {
            log.warn("주식 채팅 들어온 사람을 적지 못했다(다음 바퀴에 적힌다) 사유={}", e.getClass().getSimpleName());
        }
    }

    /** 새 연결의 사람을 바로 적고 지금 접속 수를 돌려준다 — 같은 사람이 다시 붙어도(새로고침 · 탭 여러 개) 한 줄이라 수가 늘지 않는다 */
    public int join(String viewerKey) {
        try {
            store.writePresence(instanceId, List.of(viewerKey), clock.instant());
        } catch (RuntimeException e) {
            log.debug("주식 채팅 접속자를 바로 적지 못했다(다음 바퀴에 적힌다) 사유={}", e.getClass().getSimpleName());
        }
        return chat.online();
    }

    @PreDestroy
    public void shutdown() {
        try {
            store.deletePresence(instanceId);
        } catch (RuntimeException e) {
            log.debug("주식 채팅 접속 줄을 지우지 못했다(60초 뒤 수에서 빠진다)");
        }
    }
}
