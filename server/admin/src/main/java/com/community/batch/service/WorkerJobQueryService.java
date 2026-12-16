package com.community.batch.service;

import com.community.batch.config.BatchProperties;
import com.community.batch.dto.response.WorkerJobView;
import com.community.batch.entity.WorkerHeartbeatEntity;
import com.community.batch.entity.WorkerSwitchEntity;
import com.community.batch.repository.master.WorkerHeartbeatRepository;
import com.community.batch.repository.master.WorkerSwitchRepository;
import com.community.operator.entity.OperatorEntity;
import com.community.operator.repository.master.OperatorRepository;
import com.community.zconfiguration.message.MessageRef;
import com.community.zconfiguration.message.Messages;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 상시 작업 목록(docs/features/batch-workers-contract.md) — 카탈로그({@link WorkerCatalog}) 차례로 정의(요청 언어의 이름·하는 일·끄면 어떻게 되는지) + 실제 주기 설정값 +
 * 스위치({@code worker_switches}) + 워커 기록({@code worker_heartbeats}) + 상태 판정.
 *
 * <p>상태: {@code OFF}(스위치 꺼짐) &gt; {@code NO_RECORD}(워커 기록 줄이 없거나 성공한 적이 없음) &gt; {@code STALLED}(지금 − 마지막 성공 &gt; 3 × max(주기, 일이 없을 때의 기록 간격))
 * &gt; {@code OK}. 일이 없으면 기록 간격({@code irobit.batch.heartbeat-idle-seconds}, 기본 30초)마다만 기록하므로 짧은 작업은 그 간격으로 잰다.
 */
@Service
@Transactional(readOnly = true)
public class WorkerJobQueryService {

    /** 멈춤 판정 배수 — 기대 주기의 3배 동안 성공이 없으면 멈춤(commerce.md 15-4 결정 16) */
    static final int STALL_FACTOR = 3;

    public static final String OFF = "OFF";
    public static final String NO_RECORD = "NO_RECORD";
    public static final String STALLED = "STALLED";
    public static final String OK = "OK";

    private final WorkerSwitchRepository switches;
    private final WorkerHeartbeatRepository heartbeats;
    private final OperatorRepository operators;
    private final BatchProperties properties;
    private final Environment environment;
    private final Messages messages;
    private final ObjectProvider<Clock> clocks;

    public WorkerJobQueryService(WorkerSwitchRepository switches, WorkerHeartbeatRepository heartbeats, OperatorRepository operators, BatchProperties properties,
                                 Environment environment, Messages messages, ObjectProvider<Clock> clocks) {
        this.switches = switches;
        this.heartbeats = heartbeats;
        this.operators = operators;
        this.properties = properties;
        this.environment = environment;
        this.messages = messages;
        this.clocks = clocks;
    }

    public List<WorkerJobView> list() {
        List<String> keys = Arrays.stream(WorkerCatalog.values()).map(WorkerCatalog::key).toList();
        Map<String, WorkerSwitchEntity> switchByKey = new HashMap<>();
        switches.findAllById(keys).forEach(row -> switchByKey.put(row.getWorkerKey(), row));
        Map<String, WorkerHeartbeatEntity> beatByKey = new HashMap<>();
        heartbeats.findAllById(keys).forEach(row -> beatByKey.put(row.getWorkerKey(), row));
        Map<Long, String> operatorNames = operatorNames(switchByKey.values());
        Instant now = clocks.getIfUnique(Clock::systemUTC).instant();

        List<WorkerJobView> views = new ArrayList<>(keys.size());
        for (WorkerCatalog job : WorkerCatalog.values()) {
            WorkerSwitchEntity sw = switchByKey.get(job.key());
            WorkerHeartbeatEntity beat = beatByKey.get(job.key());
            boolean enabled = sw == null || sw.isEnabled();
            long interval = intervalSeconds(job);
            views.add(new WorkerJobView(job.key(), messages.get(new MessageRef(job.nameKey())), messages.get(new MessageRef(job.descKey())),
                    messages.get(new MessageRef(job.warnKey())), job.group().name(), interval, enabled,
                    enabled ? null : sw.getUpdatedAt(),
                    enabled || sw.getUpdatedBy() == null ? null : operatorNames.get(sw.getUpdatedBy()),
                    enabled ? null : sw.getReason(),
                    beat == null ? null : beat.getLastSuccessAt(), beat == null ? null : beat.getLastCount(),
                    beat == null ? null : beat.getLastErrorAt(), beat == null ? null : beat.getLastError(), beat == null ? null : beat.getNodeId(),
                    state(enabled, beat == null ? null : beat.getLastSuccessAt(), interval, properties.heartbeatIdleSeconds(), now)));
        }
        return views;
    }

    /**
     * 상태 판정 — 꺼짐 &gt; 기록 없음 &gt; 멈춤 &gt; 정상.
     *
     * @param lastSuccessAt 마지막 성공(기록 줄이 없거나 성공한 적이 없으면 null — 기록 없음)
     */
    static String state(boolean enabled, Instant lastSuccessAt, long intervalSeconds, long idleSeconds, Instant now) {
        if (!enabled) {
            return OFF;
        }
        if (lastSuccessAt == null) {
            return NO_RECORD;
        }
        Duration allowed = Duration.ofSeconds(STALL_FACTOR * Math.max(intervalSeconds, idleSeconds));
        return Duration.between(lastSuccessAt, now).compareTo(allowed) > 0 ? STALLED : OK;
    }

    /** 이 서버의 실제 주기 설정값(초, 1초 아래는 올림) — 스케줄러의 {@code fixedDelayString} 과 같은 설정 키·기본값 */
    long intervalSeconds(WorkerCatalog job) {
        long value = Objects.requireNonNullElse(environment.getProperty(job.intervalProperty(), Long.class), job.intervalDefault());
        long millis = job.intervalUnit().toMillis(value);
        return Math.max(1, (millis + 999) / TimeUnit.SECONDS.toMillis(1));
    }

    private Map<Long, String> operatorNames(Iterable<WorkerSwitchEntity> rows) {
        Set<Long> ids = new HashSet<>();
        for (WorkerSwitchEntity row : rows) {
            if (!row.isEnabled() && row.getUpdatedBy() != null) {
                ids.add(row.getUpdatedBy());
            }
        }
        Map<Long, String> names = new HashMap<>();
        if (!ids.isEmpty()) {
            for (OperatorEntity operator : operators.findAllById(ids)) {
                names.put(operator.getId(), operator.getOperatorName());
            }
        }
        return names;
    }
}
