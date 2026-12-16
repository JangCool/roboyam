package com.community.batch.service;

import com.community.batch.entity.WorkerSwitchEntity;
import com.community.batch.repository.master.WorkerSwitchRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 상시 작업의 켜짐 확인(docs/features/batch-workers-contract.md) — 각 스케줄러가 바퀴 시작에 {@link #isOn} 을 묻고, 꺼져 있으면 그 바퀴를 건너뛴다(일도 워커 기록도 하지 않는다).
 *
 * <ul>
 *   <li>원천은 DB 의 {@code worker_switches} — 관리자 서버가 여러 대여도, 다시 띄워도 같은 값을 본다. <b>줄이 없으면 켜짐</b>.</li>
 *   <li>DB 를 바퀴마다 치지 않게 표 전체를 {@value #TTL_SECONDS}초 캐시한다(2초마다 도는 작업까지 13개가 같은 사본을 본다). 이 서버에서 켜고 끄면 커밋 뒤 바로 버리고
 *       ({@link #invalidate}), 다른 서버는 길어야 캐시 시간 뒤에 따라온다.</li>
 *   <li>읽기가 실패하면(DB 가 잠시 끊김) 마지막 사본을 그대로 쓰고, 사본이 없으면 모두 켜짐으로 본다 — 스위치 표를 못 읽어 업무가 멈추지 않게(어차피 DB 가 끊기면 작업도 실패한다).</li>
 * </ul>
 */
@Component
public class WorkerSwitches {

    private static final Logger log = LoggerFactory.getLogger(WorkerSwitches.class);

    static final long TTL_SECONDS = 5;

    private final Supplier<Map<String, Boolean>> loader;
    private final Duration ttl;
    private final Clock clock;
    private volatile Snapshot snapshot;

    private record Snapshot(Map<String, Boolean> enabled, Instant loadedAt) {
    }

    @Autowired
    public WorkerSwitches(WorkerSwitchRepository switches) {
        this(() -> load(switches), Duration.ofSeconds(TTL_SECONDS), Clock.systemUTC());
    }

    /**
     * 시험·조립용 — 표 대신 읽는 길을 준다. 예: 모두 켜짐 {@code new WorkerSwitches(Map::of, Duration.ZERO, Clock.systemUTC())}.
     *
     * @param loader 작업 키 → 켜짐(줄이 있는 것만)
     * @param ttl    사본을 다시 읽기까지의 시간(0 이면 매번 읽는다)
     */
    public WorkerSwitches(Supplier<Map<String, Boolean>> loader, Duration ttl, Clock clock) {
        this.loader = loader;
        this.ttl = ttl;
        this.clock = clock;
    }

    private static Map<String, Boolean> load(WorkerSwitchRepository switches) {
        Map<String, Boolean> enabled = new HashMap<>();
        for (WorkerSwitchEntity row : switches.findAll()) {
            enabled.put(row.getWorkerKey(), row.isEnabled());
        }
        return enabled;
    }

    /** 이 작업이 켜져 있는가 — 줄이 없으면 켜짐 */
    public boolean isOn(String workerKey) {
        return current().getOrDefault(workerKey, Boolean.TRUE);
    }

    /** 사본을 버린다 — 다음 {@link #isOn} 이 표를 다시 읽는다(이 서버에서 켜고 끈 커밋 뒤) */
    public void invalidate() {
        snapshot = null;
    }

    private Map<String, Boolean> current() {
        Instant now = clock.instant();
        Snapshot held = snapshot;
        if (held != null && now.isBefore(held.loadedAt().plus(ttl))) {
            return held.enabled();
        }
        synchronized (this) {
            held = snapshot;
            if (held != null && now.isBefore(held.loadedAt().plus(ttl))) {
                return held.enabled();
            }
            try {
                Snapshot fresh = new Snapshot(Map.copyOf(loader.get()), now);
                snapshot = fresh;
                return fresh.enabled();
            } catch (RuntimeException e) {
                log.warn("상시 작업 스위치를 읽지 못했다 — 마지막 사본(없으면 모두 켜짐)으로 돈다 원인={}", e.getClass().getSimpleName());
                Map<String, Boolean> fallback = held == null ? Map.of() : held.enabled();
                snapshot = new Snapshot(fallback, now); // 실패한 읽기를 바퀴마다 되풀이하지 않게 캐시 시간만큼 쉰다
                return fallback;
            }
        }
    }
}
