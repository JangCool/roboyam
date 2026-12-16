package com.community.batch.service;

import com.community.batch.dto.request.WorkerBulkToggleRequest;
import com.community.batch.dto.response.WorkerBulkResultView;
import com.community.permission.dto.AdminActor;
import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.message.MessageRef;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 상시 작업 일괄 켜기·끄기 — 배치 일괄({@link BatchBulkService})과 같은 모양. 요청 전체를 먼저 검사하고(고른 수 · 켜짐 값 · 까닭 — 끄는데 업무·배치 기반 작업이 하나라도 있으면
 * 까닭 필수), 트랜잭션 없이 작업마다 {@link WorkerJobAdminService#applyOne} 을 부른다(프록시를 거치므로 작업마다 따로 커밋 — 하나 켜고 끄기와 같은 잠금·감사·캐시 버림).
 * 하나가 실패해도 나머지는 처리하고 까닭을 돌려준다(없는 키 {@code WORKER_JOB_NOT_FOUND}). 끝에 목록 전체를 한 번 읽어 함께 돌려준다.
 */
@Service
public class WorkerJobBulkService {

    private static final Logger log = LoggerFactory.getLogger(WorkerJobBulkService.class);

    /** 한 번에 고를 수 있는 수(배치 일괄과 같다 — 상시 작업은 지금 13개) */
    static final int BULK_MAX = 100;

    private final WorkerJobAdminService workers;
    private final WorkerJobQueryService queries;

    public WorkerJobBulkService(WorkerJobAdminService workers, WorkerJobQueryService queries) {
        this.workers = workers;
        this.queries = queries;
    }

    public WorkerBulkResultView toggle(AdminActor actor, WorkerBulkToggleRequest body) {
        Set<String> wanted = new LinkedHashSet<>();
        if (body != null && body.keys() != null) {
            body.keys().stream().filter(Objects::nonNull).map(String::strip).filter(s -> !s.isEmpty()).forEach(wanted::add);
        }
        if (wanted.isEmpty() || wanted.size() > BULK_MAX) {
            throw ValidationException.of("keys", new MessageRef("worker.bulk.keys.size", String.valueOf(BULK_MAX)));
        }
        // 까닭 검사는 카탈로그에 있는 것만으로 — 없는 키는 아래에서 건별 실패로 돌려준다
        List<WorkerCatalog> known = wanted.stream().map(WorkerCatalog::ofKey).filter(Objects::nonNull).toList();
        String reason = WorkerJobAdminService.validate(known, body.enabled(), body.reason());
        boolean enabled = body.enabled();

        List<String> done = new ArrayList<>();
        List<WorkerBulkResultView.Failure> failed = new ArrayList<>();
        for (String key : wanted) {
            try {
                workers.applyOne(actor, key, enabled, reason);
                done.add(key);
            } catch (CommonException e) {
                failed.add(new WorkerBulkResultView.Failure(key, e.getErrorCode()));
            } catch (RuntimeException e) {
                log.error("상시 작업 일괄 켜고 끄기 중 하나를 처리하지 못했다 key={} 원인={}", key, e.getClass().getSimpleName(), e);
                failed.add(new WorkerBulkResultView.Failure(key, "INTERNAL"));
            }
        }
        log.info("상시 작업 일괄 {} 처리={} 못 함={} by operatorId={}", enabled ? "켜기" : "끄기", done.size(), failed.size(), actor.operatorId());
        return new WorkerBulkResultView(done, failed, queries.list());
    }
}
