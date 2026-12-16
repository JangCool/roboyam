package com.community.batch.service;

import com.community.groupbuy.service.GroupBuyDeadlineWatch;
import com.community.groupbuy.service.GroupBuyFulfillmentWorker;
import com.community.groupbuy.service.GroupBuyRefundWorker;
import com.community.groupbuy.service.GroupBuyStateWorker;
import com.community.groupbuy.service.ParcelTrackingService;
import com.community.hotdeal.service.HotdealUrlDraftWorker;
import com.community.mail.outbox.service.MailOutboxWorker;
import com.community.notification.service.BatchRunWatcher;
import com.community.payment.service.PaymentCancelWorker;
import com.community.rewardevent.service.RewardRunWorker;
import com.community.stock.service.StockIndexFeed;
import com.community.stock.service.StockLiveCollector;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 상시 작업 카탈로그 — 관리자 서버에서 몇 초~몇 분마다 계속 도는 {@code @Scheduled} 작업(배치 카탈로그 {@code BatchCatalog} 밖, docs/features/batch-workers-contract.md).
 * 선언 차례가 화면 차례다(묶음 업무 → 콘텐츠 → 배치 기반). 키는 {@code worker_heartbeats}·{@code worker_switches} 의 {@code worker_key} 이고 각 스케줄러의 워커 키 상수를 그대로 쓴다.
 * 주기는 각 {@code @Scheduled(fixedDelayString = "${설정 키:기본값}")} 과 <b>같은 설정 키·기본값</b>이다 — 목록은 그 설정의 실제 값을 보낸다(스케줄러를 바꾸면 여기도 바꾼다).
 * 이름·하는 일·끄면 어떻게 되는지는 메시지 번들 {@code worker.job.<키>.name/.desc/.warn}(두 언어).
 */
public enum WorkerCatalog {

    MAIL_OUTBOX(MailOutboxWorker.WORKER_KEY, WorkerGroup.BUSINESS, "irobit.mail-outbox.poll-millis", 30_000),
    PAYMENT_CANCEL(PaymentCancelWorker.WORKER_KEY, WorkerGroup.BUSINESS, "irobit.payment.cancel-poll-millis", 60_000),
    REWARD_EVENT_RUNS(RewardRunWorker.WORKER_KEY, WorkerGroup.BUSINESS, "irobit.reward-event.run-poll-millis", 5_000),
    GROUPBUY_STATE(GroupBuyStateWorker.WORKER_KEY, WorkerGroup.BUSINESS, "irobit.groupbuy.state-poll-millis", 60_000),
    GROUPBUY_REFUND(GroupBuyRefundWorker.WORKER_KEY, WorkerGroup.BUSINESS, "irobit.groupbuy.refund-poll-millis", 60_000),
    GROUPBUY_FULFILLMENT(GroupBuyFulfillmentWorker.WORKER_KEY, WorkerGroup.BUSINESS, "irobit.groupbuy.fulfillment-poll-millis", 60_000),
    GROUPBUY_DEADLINE(GroupBuyDeadlineWatch.WORKER_KEY, WorkerGroup.BUSINESS, "irobit.groupbuy.deadline-poll-millis", 3_600_000),
    GROUPBUY_TRACKING(ParcelTrackingService.WORKER_KEY, WorkerGroup.BUSINESS, "irobit.groupbuy.tracking-poll-millis", 300_000),
    STOCK_LIVE(StockLiveCollector.WORKER_KEY, WorkerGroup.CONTENT, "irobit.stock.live-poll-millis", 30_000),
    STOCK_INDEX_FEED(StockIndexFeed.WORKER_KEY, WorkerGroup.CONTENT, "irobit.stock.index-feed-millis", 60_000),
    AI_MEMBER_RUNNER(AiMemberScheduler.LOCK_KEY, WorkerGroup.CONTENT, "irobit.ai-member.poll-millis", 60_000),
    HOTDEAL_URL_DRAFT(HotdealUrlDraftWorker.LOCK_KEY, WorkerGroup.CONTENT, "irobit.hotdeal.url-draft-poll-millis", 15_000),
    BATCH_REQUEST_POLLER(BatchRequestPoller.WORKER_KEY, WorkerGroup.INFRA, "irobit.batch.request-poll-millis", 2_000),
    BATCH_RUN_WATCHER(BatchRunWatcher.WORKER_KEY, WorkerGroup.INFRA, "irobit.notification.batch-watch-seconds", 30, TimeUnit.SECONDS);

    private static final Map<String, WorkerCatalog> BY_KEY = Arrays.stream(values()).collect(Collectors.toUnmodifiableMap(WorkerCatalog::key, Function.identity()));

    private final String key;
    private final WorkerGroup group;
    private final String intervalProperty;
    private final long intervalDefault;
    private final TimeUnit intervalUnit;

    WorkerCatalog(String key, WorkerGroup group, String intervalProperty, long intervalDefaultMillis) {
        this(key, group, intervalProperty, intervalDefaultMillis, TimeUnit.MILLISECONDS);
    }

    WorkerCatalog(String key, WorkerGroup group, String intervalProperty, long intervalDefault, TimeUnit intervalUnit) {
        this.key = key;
        this.group = group;
        this.intervalProperty = intervalProperty;
        this.intervalDefault = intervalDefault;
        this.intervalUnit = intervalUnit;
    }

    /** 키로 찾는다 — 없으면 null */
    public static WorkerCatalog ofKey(String key) {
        return key == null ? null : BY_KEY.get(key);
    }

    public String key() {
        return key;
    }

    public WorkerGroup group() {
        return group;
    }

    /** 주기 설정 키(스케줄러의 {@code fixedDelayString} 과 같다) */
    public String intervalProperty() {
        return intervalProperty;
    }

    /** 설정이 없을 때의 주기(설정 단위) */
    public long intervalDefault() {
        return intervalDefault;
    }

    /** 설정 값의 단위(대부분 밀리초, 배치 결과 알림만 초) */
    public TimeUnit intervalUnit() {
        return intervalUnit;
    }

    public String nameKey() {
        return "worker.job." + key + ".name";
    }

    public String descKey() {
        return "worker.job." + key + ".desc";
    }

    public String warnKey() {
        return "worker.job." + key + ".warn";
    }

    /** 상시 작업의 묶음 — 업무·배치 기반 작업을 끌 때는 까닭이 필요하다 */
    public enum WorkerGroup {
        /** 업무 — 끄면 메일·결제·공동구매 처리가 쌓였다가 켜면 이어서 처리한다 */
        BUSINESS(true),
        /** 콘텐츠 — 꺼도 다른 업무는 그대로다 */
        CONTENT(false),
        /** 배치 기반 — 배치 화면의 지금 실행·실패 알림을 받친다 */
        INFRA(true);

        private final boolean reasonRequiredToDisable;

        WorkerGroup(boolean reasonRequiredToDisable) {
            this.reasonRequiredToDisable = reasonRequiredToDisable;
        }

        public boolean reasonRequiredToDisable() {
            return reasonRequiredToDisable;
        }
    }
}
