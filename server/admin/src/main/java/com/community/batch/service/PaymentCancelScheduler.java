package com.community.batch.service;

import com.community.batch.config.BatchProperties;
import com.community.batch.core.WorkerHeartbeats;
import com.community.payment.service.PaymentCancelWorker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * PG 취소 재시도 워커의 「언제 돌릴지」(관리자 서버 쪽, docs/domain/commerce.md 15-4·15-5 「PG 취소 재시도 — 1분」, docs/features/commerce-payment-contract.md) —
 * {@code irobit.payment.cancel-poll-millis}(기본 1분)마다 한 바퀴. 한 바퀴의 일(되살리기·집기·보내기·재시도)은 shared 의 {@link PaymentCancelWorker} 가 한다 —
 * 배치를 별도 서버로 뗄 때 이 클래스만 옮기면 된다(15-2). {@code MailOutboxScheduler} 와 같은 모양이다.
 *
 * <ul>
 *   <li>{@code irobit.batch.enabled=false} 인 서버는 돌지 않는다(관리자 서버가 꺼지면 재시도가 늦어질 뿐 대기열에 남는다 — 즉시 시도는 확정한 서버가 한다).</li>
 *   <li>상시 작업 스위치({@link WorkerSwitches}, 배치 화면)가 꺼져 있으면 그 바퀴를 건너뛴다 — 취소는 대기열에 남았다가 켜면 이어서 시도한다.</li>
 *   <li>바퀴마다 워커 기록({@code worker_heartbeats}, 키 {@value PaymentCancelWorker#WORKER_KEY}) — 일이 없으면 간격마다 한 번만, 실패하면 가린 오류 한 줄.</li>
 * </ul>
 */
@Component
public class PaymentCancelScheduler {

    private static final Logger log = LoggerFactory.getLogger(PaymentCancelScheduler.class);

    private final BatchProperties properties;
    private final PaymentCancelWorker worker;
    private final WorkerHeartbeats heartbeats;
    private final WorkerSwitches switches;

    public PaymentCancelScheduler(BatchProperties properties, PaymentCancelWorker worker, WorkerHeartbeats heartbeats, WorkerSwitches switches) {
        this.properties = properties;
        this.worker = worker;
        this.heartbeats = heartbeats;
        this.switches = switches;
    }

    /** @return 이번 바퀴에 다룬 취소 수(배치를 끈 서버·상시 작업 스위치가 꺼졌으면 아무것도 읽지 않고 -1) */
    @Scheduled(initialDelayString = "${irobit.payment.cancel-poll-millis:60000}", fixedDelayString = "${irobit.payment.cancel-poll-millis:60000}")
    public int tick() {
        if (!properties.enabled() || !switches.isOn(PaymentCancelWorker.WORKER_KEY)) {
            return -1;
        }
        try {
            int handled = worker.runOnce();
            heartbeats.success(PaymentCancelWorker.WORKER_KEY, handled);
            return handled;
        } catch (RuntimeException e) {
            log.error("결제 취소 워커 한 바퀴가 실패했다 원인={}", e.getClass().getSimpleName());
            heartbeats.failure(PaymentCancelWorker.WORKER_KEY, e);
            return 0;
        }
    }
}
