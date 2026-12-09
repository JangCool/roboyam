package com.community.aimember.batch;

import com.community.aimember.service.AiNewsCollector;
import com.community.batch.core.BatchCatalog;
import com.community.batch.core.BatchContext;
import com.community.batch.core.BatchJob;
import com.community.batch.core.BatchResult;
import com.community.batch.core.BatchStep;
import com.community.batch.core.BatchStepDefinition;
import com.community.zconfiguration.message.MessageRef;
import org.springframework.stereotype.Component;

/**
 * AI 기자 속보 수집 Java 배치 {@code ai-news-breaking}(ai-news-reporter-contract 「속보」, V315) — 켜진 속보 출처({@code BREAKING})의 피드만 받아 새 항목을 넣는다.
 * 일은 {@link AiNewsCollector#collectBreaking}. 글은 AI 회원 실행기가 쓴다({@code AiNewsBreakingWriter}).
 *
 * <ul>
 *   <li>「지금 수집」이 속보 출처를 받고 있으면 건너뜀(문구 {@code batch.result.aiNewsBreaking.busy}).</li>
 *   <li>출처 하나가 실패해도 나머지는 받는다. 모든 출처가 실패하면 예외(FAIL — 배치 실패 알림). 켜진 속보 출처가 없으면 0곳으로 성공.</li>
 * </ul>
 */
@Component
public class AiNewsBreakingCollectJob implements BatchJob {

    private final AiNewsCollector collector;

    public AiNewsBreakingCollectJob(AiNewsCollector collector) {
        this.collector = collector;
    }

    @Override
    public BatchCatalog definition() {
        return BatchCatalog.AI_NEWS_BREAKING;
    }

    @Override
    public BatchResult run(BatchContext context) {
        BatchStep step = context.step(BatchStepDefinition.MAIN);
        AiNewsCollector.Result r = collector.collectBreaking();
        if (r.busy()) {
            step.record(0, 0, 0);
            return BatchResult.of(new MessageRef("batch.result.aiNewsBreaking.busy"));
        }
        step.record(r.sources(), r.added(), 0);
        if (r.sources() > 0 && r.failed() == r.sources()) {
            throw new IllegalStateException("속보 출처를 하나도 받지 못했다 — 출처 " + r.sources() + "개 모두 실패(사유는 AI 회원 설정 「뉴스 출처」)");
        }
        return BatchResult.of(new MessageRef("batch.result.aiNewsBreaking", String.valueOf(r.sources()), String.valueOf(r.added()), String.valueOf(r.failed())));
    }
}
