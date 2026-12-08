package com.community.stock.batch;

import com.community.batch.core.BatchCatalog;
import com.community.batch.core.BatchContext;
import com.community.batch.core.BatchJob;
import com.community.batch.core.BatchResult;
import com.community.batch.core.BatchStep;
import com.community.batch.core.BatchStepDefinition;
import com.community.stock.client.StockFetchException;
import com.community.stock.service.StockCorpSync;
import com.community.stock.service.StockCorpSync.CheckResult;
import com.community.stock.service.StockCorpSync.ListResult;
import com.community.stock.service.StockCorpSync.Target;
import com.community.stock.service.StockDartKeys;
import com.community.zconfiguration.message.MessageRef;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 국내 상장사 목록 Java 배치 {@code stock-corp-sync}(채팅 「/」 종목 고르기, 사용자 2026-12-08) — 기본 매일 05:40 KST. 단계: 회사 목록(DART corpCode.xml) → 상장 확인(기업개황 company.json).
 * 일은 {@link StockCorpSync}(멱등). 키({@link StockDartKeys})가 없으면 아무것도 부르지 않고 그 사유로 끝난다.
 * 단계 건수 — 목록: 받은 수 · 처리(추가 + 바뀜 + 빠짐) · 0, 상장 확인: 대상 · 확인 · 건너뜀(실패한 줄).
 * 목록 받기가 실패하거나 상장 확인이 멈추면(키·한도 문제, 연속 실패) 그때까지 저장한 뒤 실패로 끝난다(배치 실패 알림 — 사유는 출처 이름과 코드뿐, 키는 싣지 않는다).
 * 첫 실행은 확인이 약 3,900번이라 10분 안팎 걸린다 — 끊겨도 다음 실행이 확인 안 된 줄부터 이어 간다.
 */
@Component
public class StockCorpSyncJob implements BatchJob {

    static final String STEP_CORPS = "corps";
    static final String STEP_LISTING = "listing";

    private final StockCorpSync sync;
    private final StockDartKeys keys;

    public StockCorpSyncJob(StockCorpSync sync, StockDartKeys keys) {
        this.sync = sync;
        this.keys = keys;
    }

    @Override
    public BatchCatalog definition() {
        return BatchCatalog.STOCK_CORP_SYNC;
    }

    @Override
    public List<BatchStepDefinition> steps() {
        return List.of(new BatchStepDefinition(STEP_CORPS, true), new BatchStepDefinition(STEP_LISTING, true));
    }

    /** 실행 상태·건수의 기준 단계 = 회사 목록 */
    @Override
    public String mainStep() {
        return STEP_CORPS;
    }

    @Override
    public BatchResult run(BatchContext context) {
        String key = keys.key().orElse(null);
        if (key == null) {
            context.step(STEP_CORPS).record(0, 0, 1);
            return BatchResult.of(new MessageRef("batch.result.stockCorpSync.noKey"));
        }
        ListResult list = null;
        BatchStep corps = context.step(STEP_CORPS);
        if (corps.active()) {
            try {
                list = sync.syncList(key);
            } catch (StockFetchException e) {
                corps.record(0, 0, 0);
                throw new IllegalStateException("상장사 목록 받기 실패: " + e.source() + " " + e.reason());
            }
            corps.record(list.fetched(), list.added() + list.updated() + list.droppedOut(), 0);
        }
        CheckResult check = null;
        BatchStep listing = context.step(STEP_LISTING);
        if (listing.active() && list != null) {
            List<Target> targets = list.targets();
            check = sync.check(key, targets);
            listing.record(targets.size(), check.checked(), check.failed());
        }
        long listed = sync.countListed();
        String summary = summary(list, check, listed);
        if (check != null && check.stopped() != null) {
            throw new IllegalStateException("상장사 확인을 멈췄다: " + check.stopped() + " — " + summary);
        }
        return BatchResult.of(new MessageRef("batch.result.stockCorpSync", n(list == null ? 0 : list.fetched()), n(list == null ? 0 : list.added()),
                n(list == null ? 0 : list.updated()), n(check == null ? 0 : check.checked()), n(listed), n(check == null ? 0 : check.failed())));
    }

    private static String summary(ListResult list, CheckResult check, long listed) {
        return "받음 " + (list == null ? 0 : list.fetched()) + " · 추가 " + (list == null ? 0 : list.added()) + " · 바뀜 " + (list == null ? 0 : list.updated())
                + " · 확인 " + (check == null ? 0 : check.checked()) + " · 상장 " + listed + " · 실패 " + (check == null ? 0 : check.failed());
    }

    private static String n(long v) {
        return String.valueOf(v);
    }
}
