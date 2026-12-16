package com.community.batch.service;

import com.community.batch.dto.request.BatchBulkToggleRequest;
import com.community.batch.dto.response.BatchBulkResultView;
import com.community.permission.dto.AdminActor;
import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.message.MessageRef;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 배치 일괄 켜기·끄기 — 트랜잭션 없이 배치마다 {@link BatchAdminService#toggle} 을 그대로 부른다(프록시를 거치므로 배치마다 따로 커밋).
 * 한 개 켜고 끄기와 같은 검사(없는 배치 404 · 쓸 수 없는 DB 배치 409 등)·감사·설정 바뀜 알림(Java 배치) / pg_cron 반영(DB 배치)을 거친다.
 * 하나가 실패해도 나머지는 처리하고 까닭을 돌려준다(게시글·하이라이트·게시판·인기글 일괄과 같은 관례). 끝에 목록 전체를 한 번 읽어 함께 돌려준다.
 * 일괄에 넣지 않은 것(지금 실행·파라미터 실행·주기 변경)은 docs/features/batch-contract.md 「여러 개 고르기」.
 */
@Service
public class BatchBulkService {

    private static final Logger log = LoggerFactory.getLogger(BatchBulkService.class);

    /** 한 번에 고를 수 있는 수 */
    static final int BULK_MAX = 100;

    private final BatchAdminService batches;
    private final BatchQueryService queries;

    public BatchBulkService(BatchAdminService batches, BatchQueryService queries) {
        this.batches = batches;
        this.queries = queries;
    }

    public BatchBulkResultView toggle(AdminActor actor, BatchBulkToggleRequest body) {
        Map<String, MessageRef> invalid = new LinkedHashMap<>();
        Set<String> wanted = new LinkedHashSet<>();
        if (body != null && body.jobNames() != null) {
            body.jobNames().stream().filter(Objects::nonNull).map(String::strip).filter(s -> !s.isEmpty()).forEach(wanted::add);
        }
        if (wanted.isEmpty() || wanted.size() > BULK_MAX) {
            invalid.put("jobNames", new MessageRef("batch.bulk.jobNames.size", String.valueOf(BULK_MAX)));
        }
        if (body == null || body.enabled() == null) {
            invalid.put("enabled", new MessageRef("batch.enabled.required"));
        }
        if (!invalid.isEmpty()) {
            throw new ValidationException(invalid);
        }
        boolean enabled = body.enabled();
        List<String> done = new ArrayList<>();
        List<BatchBulkResultView.Failure> failed = new ArrayList<>();
        for (String jobName : wanted) {
            try {
                batches.toggle(actor, jobName, enabled);
                done.add(jobName);
            } catch (CommonException e) {
                failed.add(new BatchBulkResultView.Failure(jobName, e.getErrorCode()));
            } catch (RuntimeException e) {
                log.error("배치 일괄 켜고 끄기 중 하나를 처리하지 못했다 jobKey={} 원인={}", jobName, e.getClass().getSimpleName(), e);
                failed.add(new BatchBulkResultView.Failure(jobName, "INTERNAL"));
            }
        }
        log.info("배치 일괄 {} 처리={} 못 함={} by operatorId={}", enabled ? "켜기" : "끄기", done.size(), failed.size(), actor.operatorId());
        return new BatchBulkResultView(done, failed, queries.list());
    }
}
