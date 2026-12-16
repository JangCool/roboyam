package com.community.batch.service;

import com.community.audit.dto.AuditActions;
import com.community.audit.dto.AuditEvent;
import com.community.audit.entity.AuditResult;
import com.community.audit.service.AuditLogService;
import com.community.batch.dto.response.WorkerJobView;
import com.community.batch.entity.WorkerSwitchEntity;
import com.community.batch.exception.WorkerJobNotFoundException;
import com.community.batch.repository.master.WorkerSwitchRepository;
import com.community.permission.dto.AdminActor;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.message.MessageRef;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 상시 작업 켜기·끄기(docs/features/batch-workers-contract.md). 입구의 권한은 컨트롤러가 선언한다({@code batch.manage}).
 *
 * <ul>
 *   <li><b>까닭</b>: 업무·배치 기반 작업({@link WorkerCatalog.WorkerGroup#reasonRequiredToDisable})을 끌 때 비어 있으면 400 {@code fields.reason}. 200자를 넘으면 400.
 *       콘텐츠 작업은 까닭 없이 끌 수 있다(적으면 남긴다). 켤 때는 까닭을 받지 않고 지운다 — 마지막으로 끈 까닭은 꺼져 있는 동안만 보인다.</li>
 *   <li>행을 쓰기 잠금으로 읽고 바꾼다(행이 없던 작업은 새로 넣는다). 이미 그 상태면 아무것도 바꾸지 않는다(감사도 없음 — 끈 사람·시각·까닭이 그대로 남는다).</li>
 *   <li>바꾸면 감사 기록({@code WORKER_TOGGLE} — 대상 {@code WORKER}/키, {@code from}·{@code to}, 끌 때 {@code reason})을 남기고, 커밋 뒤 이 서버의 스위치 사본을 버린다
 *       ({@link WorkerSwitches#invalidate} — 다른 서버는 캐시 시간 안에 따라온다).</li>
 * </ul>
 */
@Service
public class WorkerJobAdminService {

    private static final Logger log = LoggerFactory.getLogger(WorkerJobAdminService.class);

    /** 까닭 길이 상한(표의 varchar(200)) */
    static final int REASON_MAX = 200;

    static final String AUDIT_TARGET = "WORKER";

    private final WorkerSwitchRepository switches;
    private final WorkerJobQueryService queries;
    private final WorkerSwitches cache;
    private final AuditLogService audit;
    private final ObjectProvider<Clock> clocks;

    public WorkerJobAdminService(WorkerSwitchRepository switches, WorkerJobQueryService queries, WorkerSwitches cache, AuditLogService audit, ObjectProvider<Clock> clocks) {
        this.switches = switches;
        this.queries = queries;
        this.cache = cache;
        this.audit = audit;
        this.clocks = clocks;
    }

    /** 하나 켜기·끄기 — 순서: 없는 작업 404 → 켜짐 값 없음·까닭 400. 바뀐 목록 전체를 돌려준다 */
    @Transactional
    public List<WorkerJobView> toggle(AdminActor actor, String key, Boolean enabled, String reason) {
        WorkerCatalog job = definitionOf(key);
        String cleaned = validate(List.of(job), enabled, reason);
        apply(actor, job, enabled, cleaned);
        return queries.list();
    }

    /**
     * 일괄의 한 작업 — 요청 검사({@link #validate})는 부르는 쪽이 고른 것 전체로 미리 했다. 작업마다 따로 커밋한다(프록시를 거쳐 부른다).
     *
     * @throws WorkerJobNotFoundException 카탈로그에 없는 키
     */
    @Transactional
    public void applyOne(AdminActor actor, String key, boolean enabled, String cleanedReason) {
        apply(actor, definitionOf(key), enabled, cleanedReason);
    }

    /**
     * 요청 검사 — 켜짐 값이 없으면 {@code fields.enabled}, 끄는데 업무·배치 기반 작업이 하나라도 있고 까닭이 비면 {@code fields.reason}, 200자를 넘으면 {@code fields.reason}.
     *
     * @return 저장할 까닭(앞뒤 공백을 걷고, 비었거나 켜기면 null)
     */
    static String validate(Collection<WorkerCatalog> jobs, Boolean enabled, String reason) {
        Map<String, MessageRef> invalid = new LinkedHashMap<>();
        if (enabled == null) {
            invalid.put("enabled", new MessageRef("batch.enabled.required"));
        }
        String cleaned = reason == null || reason.isBlank() ? null : reason.strip();
        if (Boolean.FALSE.equals(enabled)) {
            if (cleaned == null && jobs.stream().anyMatch(job -> job.group().reasonRequiredToDisable())) {
                invalid.put("reason", new MessageRef("worker.reason.required"));
            } else if (cleaned != null && cleaned.codePointCount(0, cleaned.length()) > REASON_MAX) {
                invalid.put("reason", new MessageRef("worker.reason.size", String.valueOf(REASON_MAX)));
            }
        }
        if (!invalid.isEmpty()) {
            throw new ValidationException(invalid);
        }
        return Boolean.TRUE.equals(enabled) ? null : cleaned;
    }

    private void apply(AdminActor actor, WorkerCatalog job, boolean enabled, String reason) {
        Instant now = clocks.getIfUnique(Clock::systemUTC).instant().truncatedTo(ChronoUnit.MICROS);
        Optional<WorkerSwitchEntity> found = switches.findWithLockByWorkerKey(job.key());
        boolean was = found.map(WorkerSwitchEntity::isEnabled).orElse(true);
        if (was == enabled) {
            return;
        }
        if (found.isPresent()) {
            found.get().change(enabled, reason, actor.operatorId(), now);
        } else {
            switches.persist(WorkerSwitchEntity.create(job.key(), enabled, reason, actor.operatorId(), now));
        }
        AuditEvent event = AuditEvent.byOperator(actor.operatorId(), actor.ip(), AuditActions.WORKER_TOGGLE, AuditResult.SUCCESS).target(AUDIT_TARGET, job.key())
                .with("from", was).with("to", enabled);
        audit.record(reason == null ? event : event.with("reason", reason));
        invalidateAfterCommit();
        log.info("상시 작업을 {} key={} operatorId={}", enabled ? "켰다" : "껐다", job.key(), actor.operatorId());
    }

    private void invalidateAfterCommit() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    cache.invalidate();
                }
            });
        } else {
            cache.invalidate();
        }
    }

    static WorkerCatalog definitionOf(String key) {
        WorkerCatalog job = WorkerCatalog.ofKey(key);
        if (job == null) {
            throw new WorkerJobNotFoundException();
        }
        return job;
    }
}
