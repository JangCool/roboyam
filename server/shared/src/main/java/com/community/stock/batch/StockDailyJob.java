package com.community.stock.batch;

import com.community.batch.core.BatchCatalog;
import com.community.batch.core.BatchContext;
import com.community.batch.core.BatchJob;
import com.community.batch.core.BatchResult;
import com.community.batch.core.BatchStep;
import com.community.batch.core.BatchStepDefinition;
import com.community.stock.service.StockChatCleaner;
import com.community.stock.service.StockDailyCollector;
import com.community.stock.service.StockDailyCollector.StepResult;
import com.community.stock.service.StockKospiFgiCollector;
import com.community.zconfiguration.message.MessageRef;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/**
 * 주식 페이지 하루 단위 수집 Java 배치 {@code stock-daily}(stock-page-contract 「수집기 · 하루 단위」) — 매시 30분. 단계: 원/달러(ECB) → 지난 흐름(거래소 캔들) →
 * 빠진 마감 스냅샷(5분 캔들) → 투표 판정 → 코인 공포·탐욕(alternative.me) →
 * 코스피 공포·탐욕 자체 지수(하이퍼리퀴드 코스피200 선물 · {@link StockKospiFgiCollector}) → 5분 칸 정리 → 채팅 보관 정리({@link StockChatCleaner} — 메시지 30일 · 안 붙은 이미지 1일, 파일 포함). 모두 키 없는 공개 API 다. 일은 {@link StockDailyCollector}(멱등).
 * 한 단계라도 받기에 실패하면 나머지 단계를 마친 뒤 실패로 끝난다(배치 실패 알림 — 사유는 출처 이름과 코드뿐).
 */
@Component
public class StockDailyJob implements BatchJob {

    static final String STEP_FX = "fx";
    static final String STEP_HISTORY = "history";
    static final String STEP_SNAPSHOT = "snapshot";
    static final String STEP_SETTLE = "settle";
    static final String STEP_SENTIMENT = "sentiment";
    static final String STEP_KOSPI_FGI = "kospi-fgi";
    static final String STEP_CLEANUP = "cleanup";
    static final String STEP_CHAT_CLEANUP = "chat-cleanup";

    private final StockDailyCollector collector;
    private final StockKospiFgiCollector kospiFgi;
    private final StockChatCleaner chatCleaner;

    public StockDailyJob(StockDailyCollector collector, StockKospiFgiCollector kospiFgi, StockChatCleaner chatCleaner) {
        this.collector = collector;
        this.kospiFgi = kospiFgi;
        this.chatCleaner = chatCleaner;
    }

    @Override
    public BatchCatalog definition() {
        return BatchCatalog.STOCK_DAILY;
    }

    @Override
    public List<BatchStepDefinition> steps() {
        return List.of(new BatchStepDefinition(STEP_FX, true), new BatchStepDefinition(STEP_HISTORY, true), new BatchStepDefinition(STEP_SNAPSHOT, true),
                new BatchStepDefinition(STEP_SETTLE, true), new BatchStepDefinition(STEP_SENTIMENT, true), new BatchStepDefinition(STEP_KOSPI_FGI, true),
                new BatchStepDefinition(STEP_CLEANUP, true), new BatchStepDefinition(STEP_CHAT_CLEANUP, true));
    }

    /** 실행 상태·건수의 기준 단계 = 지난 흐름(매번 최근 일봉을 다시 받아 늘 건수가 있다) */
    @Override
    public String mainStep() {
        return STEP_HISTORY;
    }

    @Override
    public BatchResult run(BatchContext context) {
        List<String> failures = new ArrayList<>();
        long fx = step(context, STEP_FX, collector::fx, failures);
        long bars = step(context, STEP_HISTORY, collector::history, failures);
        long snaps = step(context, STEP_SNAPSHOT, collector::snapshots, failures);
        long settled = step(context, STEP_SETTLE, collector::settleVotes, failures);
        step(context, STEP_SENTIMENT, collector::sentiment, failures);
        step(context, STEP_KOSPI_FGI, kospiFgi::compute, failures);
        step(context, STEP_CLEANUP, collector::cleanup, failures);
        step(context, STEP_CHAT_CLEANUP, chatCleaner::cleanup, failures);
        if (!failures.isEmpty()) {
            throw new IllegalStateException("주식 하루 수집 실패 단계: " + String.join(", ", failures));
        }
        return BatchResult.of(new MessageRef("batch.result.stockDaily", String.valueOf(fx), String.valueOf(bars), String.valueOf(snaps), String.valueOf(settled)));
    }

    private static long step(BatchContext context, String name, Supplier<StepResult> work, List<String> failures) {
        BatchStep step = context.step(name);
        if (!step.active()) {
            return 0;
        }
        try {
            StepResult r = work.get();
            step.record(r.read(), r.written(), r.skipped() == null ? 0 : 1);
            return r.written();
        } catch (RuntimeException e) {
            failures.add(name + "(" + (e instanceof com.community.stock.client.StockFetchException f ? f.source() + " " + f.reason() : e.getClass().getSimpleName()) + ")");
            step.record(0, 0, 0);
            return 0;
        }
    }
}
