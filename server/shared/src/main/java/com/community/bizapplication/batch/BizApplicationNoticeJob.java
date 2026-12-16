package com.community.bizapplication.batch;

import com.community.batch.core.BatchCatalog;
import com.community.batch.core.BatchContext;
import com.community.batch.core.BatchJob;
import com.community.batch.core.BatchResult;
import com.community.batch.core.BatchStep;
import com.community.batch.core.BatchStepDefinition;
import com.community.bizapplication.entity.BizApplicationStatus;
import com.community.bizapplication.repository.master.BizApplicationStore;
import com.community.bizapplication.service.BizApplicationSchedules;
import com.community.zconfiguration.message.MessageRef;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * 사업자 신청 건 임박 알림 Java 배치 {@code biz-payment-due-notice}(F9, 기본 매시 05분) — 예전 두 배치(결제 기한 임박 {@code biz-payment-due-notice} 매시 05분 ·
 * 시작·종료 임박 {@code biz-schedule-notice} 매시 15분)를 한 배치의 세 단계로 합쳤다(배치 합치기 2026-12-16 — 키는 앞의 것을 이어 쓴다). 단계마다 따로 고르고·실패하고·이어 받는다.
 *
 * <ol>
 *   <li>단계 {@code payment-due}: 결제 기한이 24시간 안이고 아직 알리지 않은 결제 대기({@code payment_due_notified_at}).</li>
 *   <li>단계 {@code start}: 시작이 24시간 안인 예약({@code start_notified_at}).</li>
 *   <li>단계 {@code end}: 끝이 24시간 안인 진행 중 예약({@code end_notified_at}).</li>
 * </ol>
 * 알림·표시는 {@link BizApplicationSchedules} 가 조건부로 적어 겹쳐 돌아도 한 번이다(합치기 전과 같다).
 */
@Component
public class BizApplicationNoticeJob implements BatchJob {

    static final Duration WINDOW = Duration.ofHours(24);
    public static final String STEP_PAYMENT_DUE = "payment-due";
    public static final String STEP_START = "start";
    public static final String STEP_END = "end";

    private final BizApplicationStore store;
    private final BizApplicationSchedules schedules;
    private final Clock clock;

    public BizApplicationNoticeJob(BizApplicationStore store, BizApplicationSchedules schedules, ObjectProvider<Clock> clocks) {
        this.store = store;
        this.schedules = schedules;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    @Override
    public BatchCatalog definition() {
        return BatchCatalog.BIZ_PAYMENT_DUE_NOTICE;
    }

    @Override
    public List<BatchStepDefinition> steps() {
        return List.of(new BatchStepDefinition(STEP_PAYMENT_DUE, true), new BatchStepDefinition(STEP_START, true), new BatchStepDefinition(STEP_END, true));
    }

    /** 세 단계가 같은 일(임박 알림)을 다른 대상에 한다 — 실행 줄의 건수는 단계 합 */
    @Override
    public boolean countsAllSteps() {
        return true;
    }

    @Override
    public boolean resumable() {
        return true;
    }

    @Override
    public BatchResult run(BatchContext context) {
        Instant now = clock.instant();
        Instant until = now.plus(WINDOW);
        BatchStep due = context.step(STEP_PAYMENT_DUE);
        due.chunks(BizChunks.byId((after, size) -> store.paymentDueSoon(now, until, after, size),
                ids -> store.findAll(ids).stream().filter(a -> a.status() == BizApplicationStatus.AWAITING_PAYMENT).toList()), items -> {
            long done = 0;
            for (var app : items) {
                done += schedules.noticePaymentDue(app) ? 1 : 0;
            }
            return done;
        });
        BatchStep start = context.step(STEP_START);
        start.chunks(BizChunks.byId((after, size) -> store.startingSoon(now, until, after, size),
                ids -> store.findAll(ids).stream().filter(a -> a.status() == BizApplicationStatus.SCHEDULED).toList()), items -> {
            long done = 0;
            for (var app : items) {
                done += schedules.noticeStart(app) ? 1 : 0;
            }
            return done;
        });
        BatchStep end = context.step(STEP_END);
        end.chunks(BizChunks.byId((after, size) -> store.endingSoon(now, until, after, size),
                ids -> store.findAll(ids).stream().filter(a -> a.status() == BizApplicationStatus.SCHEDULED).toList()), items -> {
            long done = 0;
            for (var app : items) {
                done += schedules.noticeEnd(app) ? 1 : 0;
            }
            return done;
        });
        long dueCount = due.processedCount();
        long started = start.processedCount();
        long ending = end.processedCount();
        return BatchResult.of(dueCount + started + ending == 0 ? new MessageRef("batch.result.bizApplicationNotice.none")
                : new MessageRef("batch.result.bizApplicationNotice", String.valueOf(dueCount), String.valueOf(started), String.valueOf(ending)));
    }
}
