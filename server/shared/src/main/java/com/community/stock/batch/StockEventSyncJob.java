package com.community.stock.batch;

import com.community.batch.core.BatchCatalog;
import com.community.batch.core.BatchContext;
import com.community.batch.core.BatchJob;
import com.community.batch.core.BatchResult;
import com.community.batch.core.BatchStep;
import com.community.batch.core.BatchStepDefinition;
import com.community.stock.service.StockEventSync;
import com.community.stock.service.StockEventSync.Result;
import com.community.stock.service.StockEventSync.Source;
import com.community.zconfiguration.message.MessageRef;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * 경제 일정 자동 채우기 Java 배치 {@code stock-event-sync}(사용자 2026-12-08) — 기본 매일 05:20 KST. 단계 = 출처 하나씩:
 * FOMC → 미국 PCE(BEA) → ECB → 일본은행 → 한국은행 금통위 → 한국 증시 휴장·코스피200 동시만기(규칙) → 뉴욕증시 휴장·조기폐장(규칙). 일은 {@link StockEventSync}(멱등).
 * 단계 건수 = 받은 수 · 처리(추가 + 수정) · 건너뜀(씨앗·운영자 줄과 겹침). 한 출처가 실패해도 나머지 단계는 돌고, 하나라도 실패했으면 모든 단계를 마친 뒤 실패로 끝난다
 * (배치 실패 알림 — 사유는 출처 이름과 코드뿐). 결과 문구에는 출처별 받음/추가/수정/건너뜀/사라짐을 남긴다.
 */
@Component
public class StockEventSyncJob implements BatchJob {

    private final StockEventSync sync;

    public StockEventSyncJob(StockEventSync sync) {
        this.sync = sync;
    }

    @Override
    public BatchCatalog definition() {
        return BatchCatalog.STOCK_EVENT_SYNC;
    }

    @Override
    public List<BatchStepDefinition> steps() {
        return StockEventSync.sources().stream().map(s -> new BatchStepDefinition(s.step(), true)).toList();
    }

    /** 모든 단계가 같은 일(출처 하나 맞추기)을 다른 출처에 한다 — 실행 줄 건수는 단계 합 */
    @Override
    public boolean countsAllSteps() {
        return true;
    }

    @Override
    public BatchResult run(BatchContext context) {
        List<Result> results = new ArrayList<>();
        for (Source source : StockEventSync.sources()) {
            BatchStep step = context.step(source.step());
            if (!step.active()) {
                continue;
            }
            Result r = sync.run(source);
            step.record(r.fetched(), r.added() + r.updated(), r.skipped());
            results.add(r);
        }
        String summary = results.stream().map(StockEventSyncJob::line).collect(Collectors.joining(", "));
        String failed = results.stream().filter(r -> r.failure() != null).map(r -> r.source() + "(" + r.failure() + ")").collect(Collectors.joining(", "));
        if (!failed.isEmpty()) {
            throw new IllegalStateException("경제 일정 받기 실패: " + failed + " — 출처별 받음/추가/수정/건너뜀/사라짐: " + summary);
        }
        return BatchResult.of(new MessageRef("batch.result.stockEventSync", summary.isEmpty() ? "-" : summary));
    }

    private static String line(Result r) {
        if (r.failure() != null) {
            return r.source() + " " + r.failure();
        }
        return r.source() + " " + r.fetched() + "/" + r.added() + "/" + r.updated() + "/" + r.skipped() + "/" + r.missing();
    }
}
