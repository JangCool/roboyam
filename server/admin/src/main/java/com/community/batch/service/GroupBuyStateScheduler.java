package com.community.batch.service;

import com.community.batch.config.BatchProperties;
import com.community.batch.core.BatchLockService;
import com.community.batch.core.WorkerHeartbeats;
import com.community.groupbuy.service.GroupBuyRefundWorker;
import com.community.groupbuy.service.GroupBuyDeadlineWatch;
import com.community.groupbuy.service.GroupBuyFulfillmentWorker;
import com.community.groupbuy.service.GroupBuyStateWorker;
import java.util.function.IntSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 공구 워커 둘의 「언제 돌릴지」(관리자 서버 쪽, docs/domain/commerce.md 15-4·15-5 「공구 상태 전이·선점 만료 — 1분」, commerce-groupbuy-contract 결정 61) —
 * 상태 워커({@value GroupBuyStateWorker#WORKER_KEY} — 선점 만료·모집 시작·마감·연장·판정·완료)와 불발·중단 환불 워커({@value GroupBuyRefundWorker#WORKER_KEY})를 따로 돈다
 * (대량 환불이 마감·만료를 막지 않게). 한 바퀴의 일은 shared 의 워커가 한다 — 배치 서버로 뗄 때 이 클래스만 옮긴다(15-2). {@code PaymentCancelScheduler} 와 같은 모양이다.
 *
 * <ul>
 *   <li>상시 작업 스위치({@link WorkerSwitches}, 배치 화면)가 꺼진 워커는 그 바퀴를 건너뛴다 — 워커마다 따로(상태·환불·발송·요청·기한 점검). 대상은 「시각이 지난 것」이라
 *       켜면 지난 것부터 처리한다(마감 임박 알림만 이미 마감된 공구는 건너뛴다).</li>
 *   <li>{@code irobit.batch.enabled=false} 인 서버는 돌지 않는다(선점 만료는 회원이 주문할 때 본인 것을 그 자리에서 정리하므로 워커가 잠시 멈춰도 판매가 틀어지지 않는다 — 15-4).</li>
 *   <li>관리자 서버를 여러 대(배치를 켠 서버가 둘 이상) 띄워도 워커마다 DB 어드바이저리 잠금({@link BatchLockService}, 키 = 워커 키)으로 한 바퀴는 한 곳에서만 돈다 — 잡지 못한
 *       서버는 그 바퀴를 건너뛰고 -1({@code AiMemberScheduler} 와 같은 방식, 배치 합치기 2026-12-16). 워커는 조건부 전이라 겹쳐 돌아도 결과는 같지만 같은 일을 두 곳에서 훑지 않게 한다.
 *       워커마다 잠금이 따로라 대량 환불이 상태 워커를 막지 않는다.</li>
 *   <li>바퀴마다 워커 기록({@code worker_heartbeats}) — 일이 없으면 간격마다 한 번만, 실패하면 가린 오류 한 줄. 잠금을 못 잡아 건너뛴 바퀴는 남기지 않는다(돈 서버가 남긴다).</li>
 * </ul>
 */
@Component
public class GroupBuyStateScheduler {

    private static final Logger log = LoggerFactory.getLogger(GroupBuyStateScheduler.class);

    private final BatchProperties properties;
    private final GroupBuyStateWorker stateWorker;
    private final GroupBuyRefundWorker refundWorker;
    private final GroupBuyFulfillmentWorker fulfillmentWorker;
    private final GroupBuyDeadlineWatch deadlineWatch;
    private final WorkerHeartbeats heartbeats;
    private final BatchLockService locks;
    private final WorkerSwitches switches;

    public GroupBuyStateScheduler(BatchProperties properties, GroupBuyStateWorker stateWorker, GroupBuyRefundWorker refundWorker, GroupBuyFulfillmentWorker fulfillmentWorker,
                                  GroupBuyDeadlineWatch deadlineWatch, WorkerHeartbeats heartbeats, BatchLockService locks, WorkerSwitches switches) {
        this.switches = switches;
        this.properties = properties;
        this.stateWorker = stateWorker;
        this.refundWorker = refundWorker;
        this.fulfillmentWorker = fulfillmentWorker;
        this.deadlineWatch = deadlineWatch;
        this.heartbeats = heartbeats;
        this.locks = locks;
    }

    /** @return 이번 바퀴에 다룬 건수(배치를 끈 서버·다른 서버가 도는 중이면 -1) */
    @Scheduled(initialDelayString = "${irobit.groupbuy.state-poll-millis:60000}", fixedDelayString = "${irobit.groupbuy.state-poll-millis:60000}")
    public int stateTick() {
        return tick(GroupBuyStateWorker.WORKER_KEY, stateWorker::runOnce, "공구 상태 워커 한 바퀴가 실패했다 원인={}");
    }

    /** @return 이번 바퀴에 다룬 주문 수(배치를 끈 서버·다른 서버가 도는 중이면 -1) */
    @Scheduled(initialDelayString = "${irobit.groupbuy.refund-poll-millis:60000}", fixedDelayString = "${irobit.groupbuy.refund-poll-millis:60000}")
    public int refundTick() {
        return tick(GroupBuyRefundWorker.WORKER_KEY, refundWorker::runOnce, "공구 환불 워커 한 바퀴가 실패했다 원인={}");
    }

    /** 발송·요청 워커(에스크로 대기열·부족분 미결제 요청 닫기·공급 불가 기본 선택 — 2b-3). @return 다룬 건수(배치를 끈 서버·다른 서버가 도는 중이면 -1) */
    @Scheduled(initialDelayString = "${irobit.groupbuy.fulfillment-poll-millis:60000}", fixedDelayString = "${irobit.groupbuy.fulfillment-poll-millis:60000}")
    public int fulfillmentTick() {
        return tick(GroupBuyFulfillmentWorker.WORKER_KEY, fulfillmentWorker::runOnce, "공구 발송·요청 워커 한 바퀴가 실패했다 원인={}");
    }

    /** 기한 점검(1시간 — P35 요청 처리 기한 · 결정 51 발송 기한 · 마감 임박 알림, 2b-4) */
    @Scheduled(initialDelayString = "${irobit.groupbuy.deadline-poll-millis:3600000}", fixedDelayString = "${irobit.groupbuy.deadline-poll-millis:3600000}")
    public int deadlineTick() {
        return tick(GroupBuyDeadlineWatch.WORKER_KEY, () -> deadlineWatch.runOnce().total(), "공구 기한 점검 한 바퀴가 실패했다 원인={}");
    }

    /**
     * 한 바퀴 — 배치를 끈 서버·그 워커의 상시 작업 스위치가 꺼졌으면 -1, 다른 관리자 서버가 그 워커의 잠금을 쥐고 있으면 건너뛰고 -1. 돌았으면 워커 기록을 남기고 다룬 건수(실패면 가린 오류 한 줄 + 0).
     */
    private int tick(String workerKey, IntSupplier work, String failureLog) {
        if (!properties.enabled() || !switches.isOn(workerKey)) {
            return -1;
        }
        try (BatchLockService.BatchLock lock = locks.tryAcquire(workerKey).orElse(null)) {
            if (lock == null) {
                return -1; // 다른 관리자 서버가 돌고 있다
            }
            int handled = work.getAsInt();
            heartbeats.success(workerKey, handled);
            return handled;
        } catch (RuntimeException e) {
            log.error(failureLog, e.getClass().getSimpleName());
            heartbeats.failure(workerKey, e);
            return 0;
        }
    }
}
