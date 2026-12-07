package com.community.stock.batch;

import com.community.batch.core.BatchCatalog;
import com.community.batch.core.BatchContext;
import com.community.batch.core.BatchJob;
import com.community.batch.core.BatchResult;
import com.community.batch.core.BatchStep;
import com.community.batch.core.BatchStepDefinition;
import com.community.stock.client.StockFetchException;
import com.community.stock.service.StockDailyCollector.StepResult;
import com.community.stock.service.StockDisclosureCollector;
import com.community.zconfiguration.message.MessageRef;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 공시 소식 수집 Java 배치 {@code stock-disclosure}(stock-page-contract 「공시 소식」) — 10분마다. 단계: 새 공시(DART 공시검색) → 7일 지난 공시 정리.
 * 일은 {@link StockDisclosureCollector}(멱등 — 같은 접수번호는 다시 넣지 않는다). 키가 없거나 한가한 시간이면 받기 단계는 건너뛴다(정리는 돈다).
 * 받기가 실패하면 정리를 마친 뒤 실패로 끝난다(배치 실패 알림 — 사유는 출처 이름과 코드뿐, 키는 싣지 않는다).
 */
@Component
public class StockDisclosureJob implements BatchJob {

    static final String STEP_COLLECT = "collect";
    static final String STEP_CLEANUP = "cleanup";

    private final StockDisclosureCollector collector;

    public StockDisclosureJob(StockDisclosureCollector collector) {
        this.collector = collector;
    }

    @Override
    public BatchCatalog definition() {
        return BatchCatalog.STOCK_DISCLOSURE;
    }

    @Override
    public List<BatchStepDefinition> steps() {
        return List.of(new BatchStepDefinition(STEP_COLLECT, true), new BatchStepDefinition(STEP_CLEANUP, true));
    }

    /** 실행 상태·건수의 기준 단계 = 새 공시 받기(키가 없거나 건너뛰면 「건너뜀」) */
    @Override
    public String mainStep() {
        return STEP_COLLECT;
    }

    @Override
    public BatchResult run(BatchContext context) {
        String failure = null;
        StepResult collected = null;
        BatchStep collect = context.step(STEP_COLLECT);
        if (collect.active()) {
            try {
                collected = collector.collect();
                collect.record(collected.read(), collected.written(), collected.skipped() == null ? 0 : 1);
            } catch (RuntimeException e) {
                failure = e instanceof StockFetchException f ? f.source() + " " + f.reason() : e.getClass().getSimpleName();
                collect.record(0, 0, 0);
            }
        }
        long deleted = 0;
        BatchStep cleanup = context.step(STEP_CLEANUP);
        if (cleanup.active()) {
            StepResult r = collector.cleanup();
            cleanup.record(r.read(), r.written(), 0);
            deleted = r.written();
        }
        if (failure != null) {
            throw new IllegalStateException("공시 소식 받기 실패: " + failure);
        }
        if (collected != null && "NO_KEY".equals(collected.skipped())) {
            return BatchResult.of(new MessageRef("batch.result.stockDisclosure.noKey"));
        }
        long added = collected == null ? 0 : collected.written();
        return BatchResult.of(added == 0 && deleted == 0 ? new MessageRef("batch.result.stockDisclosure.none")
                : new MessageRef("batch.result.stockDisclosure", String.valueOf(added), String.valueOf(deleted)));
    }
}
