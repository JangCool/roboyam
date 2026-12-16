package com.community.hotdeal.service;

import com.community.batch.config.BatchProperties;
import com.community.batch.core.BatchLockService;
import com.community.batch.core.WorkerHeartbeats;
import com.community.batch.service.WorkerSwitches;
import com.community.hotdeal.entity.HotdealUrlDraftEntity;
import com.community.hotdeal.entity.HotdealUrlDraftStatus;
import com.community.hotdeal.repository.master.HotdealUrlDraftQueries;
import com.community.hotdeal.repository.master.HotdealUrlDraftRepository;
import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 주소로 핫딜 쓰기의 만드는 일(비동기 — hotdeal-url-draft-contract 「필드·검증」) — 관리자 서버만 돈다(api 에는 없다, 세션 정리 결정 「배치는 admin 또는 pg_cron 에서만」).
 *
 * <ul>
 *   <li><b>바로 시작</b>: 만들기·다시 시도가 커밋되면 받은 서버가 자기 풀(스레드 {@value #THREADS}개, 대기 {@value #QUEUE}개 — 차면 버리고 주기 훑기가 집는다)에 넣는다.</li>
 *   <li><b>주기 훑기</b>({@code irobit.hotdeal.url-draft-poll-millis}, 기본 15초): 배치를 켠 서버({@code irobit.batch.enabled})만, DB 어드바이저리 잠금({@link BatchLockService},
 *       키 {@value #LOCK_KEY} — AI 회원 실행기와 같은 방식)을 잡은 한 곳이 아무도 집지 않았거나 집은 지 {@link #STALE} 지난 만드는 중 줄을 집는다(서버가 죽었거나 풀이 찼다).</li>
 *   <li><b>집기</b>: 줄마다 조건부 UPDATE({@link HotdealUrlDraftQueries#claim}) — 바로 시작과 훑기, 서버 여러 대가 겹쳐도 한 곳만 집는다. 집을 때마다 횟수를 세고
 *       {@value #MAX_ATTEMPTS}번을 넘기면 {@code FETCH_FAILED} 로 끝낸다(읽다 서버가 죽는 줄이 끝없이 돌지 않게).</li>
 *   <li><b>일</b>: 트랜잭션 밖에서 링크 판정·페이지 읽기·그림 사본({@link HotdealUrlDraftReader}) → AI 소개({@link HotdealDraftIntroWriter}, 줄의 {@code use_ai} 가 참일 때만 —
 *       거짓이면 소개를 비운다. 실패해도 검수 대기) → 짧은 트랜잭션에서
 *       줄을 잠그고 <b>아직 만드는 중이고 내가 집은 그대로일 때만</b> 결과를 쓴다(그사이 다시 시도로 새로 집혔으면 버린다).</li>
 *   <li>일 도중 예외는 로그만 남기고 집은 채로 둔다 — {@link #STALE} 뒤 훑기가 다시 집는다.</li>
 *   <li><b>상시 작업 스위치</b>({@link WorkerSwitches}, 배치 화면 — 키 {@value #LOCK_KEY})가 꺼진 동안은 바로 시작도 주기 훑기도 하지 않는다. 만들기·다시 시도한 줄은
 *       아무도 집지 않은 만드는 중({@code claimed_at} 빈 칸)으로 남고, 켜면 훑기가 오래된 차례로 집는다(꺼지기 전에 집어 둔 줄은 {@link #STALE} 뒤 다시 집힌다).</li>
 *   <li>훑기 바퀴마다 워커 기록({@code worker_heartbeats}, 키 {@value #LOCK_KEY}) — 일이 없으면 간격마다 한 번만, 실패하면 가린 오류 한 줄. 잠금을 못 잡아 건너뛴 바퀴는 남기지 않는다.</li>
 * </ul>
 */
@Component
public class HotdealUrlDraftWorker {

    private static final Logger log = LoggerFactory.getLogger(HotdealUrlDraftWorker.class);

    public static final String LOCK_KEY = "hotdeal-url-draft";
    /** 집은 뒤 이만큼 지나도 결과가 없으면 다른 서버가 다시 집는다 — 링크(6초)·그림(6초)·AI(응답 제한 60초)보다 넉넉히 */
    static final Duration STALE = Duration.ofMinutes(3);
    static final int MAX_ATTEMPTS = 3;
    static final int SWEEP_BATCH = 10;
    static final int THREADS = 2;
    static final int QUEUE = 50;

    private final HotdealUrlDraftQueries queries;
    private final HotdealUrlDraftRepository drafts;
    private final HotdealUrlDraftReader reader;
    private final HotdealDraftIntroWriter intro;
    private final BatchProperties batch;
    private final BatchLockService locks;
    private final WorkerHeartbeats heartbeats;
    private final WorkerSwitches switches;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final ThreadPoolExecutor pool;

    public HotdealUrlDraftWorker(HotdealUrlDraftQueries queries, HotdealUrlDraftRepository drafts, HotdealUrlDraftReader reader, HotdealDraftIntroWriter intro,
                                 BatchProperties batch, BatchLockService locks, WorkerHeartbeats heartbeats, WorkerSwitches switches, PlatformTransactionManager transactions,
                                 ObjectProvider<Clock> clocks) {
        this.heartbeats = heartbeats;
        this.switches = switches;
        this.queries = queries;
        this.drafts = drafts;
        this.reader = reader;
        this.intro = intro;
        this.batch = batch;
        this.locks = locks;
        this.tx = new TransactionTemplate(transactions);
        this.clock = clocks.getIfUnique(Clock::systemUTC);
        AtomicInteger seq = new AtomicInteger();
        this.pool = new ThreadPoolExecutor(THREADS, THREADS, 60, TimeUnit.SECONDS, new ArrayBlockingQueue<>(QUEUE), r -> {
            Thread t = new Thread(r, "hotdeal-url-draft-" + seq.incrementAndGet());
            t.setDaemon(true);
            return t;
        }, new ThreadPoolExecutor.AbortPolicy());
        this.pool.allowCoreThreadTimeOut(true);
    }

    @PreDestroy
    void shutdown() {
        pool.shutdownNow();
    }

    Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    /** 부르는 트랜잭션이 커밋되면 이 서버의 풀에서 만든다(트랜잭션 밖이면 바로) */
    public void startAfterCommit(List<Long> ids) {
        if (ids.isEmpty()) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    submit(ids);
                }
            });
        } else {
            submit(ids);
        }
    }

    private void submit(List<Long> ids) {
        if (!switches.isOn(LOCK_KEY)) {
            log.info("주소로 핫딜 쓰기 — 상시 작업이 꺼져 있어 켜진 뒤 주기 훑기에 맡긴다 count={}", ids.size());
            return;
        }
        for (Long id : ids) {
            try {
                pool.execute(() -> runQuietly(id));
            } catch (RejectedExecutionException e) {
                log.info("주소로 핫딜 쓰기 — 풀이 차서 주기 훑기에 맡긴다 id={}", id);
            }
        }
    }

    /** @return 이번 훑기에 집어 끝낸 수(배치를 끈 서버·상시 작업 스위치가 꺼졌거나 다른 서버가 훑는 중이면 -1) */
    @Scheduled(initialDelayString = "${irobit.hotdeal.url-draft-poll-millis:15000}", fixedDelayString = "${irobit.hotdeal.url-draft-poll-millis:15000}")
    public int sweep() {
        if (!batch.enabled() || !switches.isOn(LOCK_KEY)) {
            return -1;
        }
        try (BatchLockService.BatchLock lock = locks.tryAcquire(LOCK_KEY).orElse(null)) {
            if (lock == null) {
                return -1; // 다른 관리자 서버가 훑고 있다
            }
            Instant staleBefore = now().minus(STALE);
            List<Long> ids = tx.execute(status -> queries.claimable(staleBefore, SWEEP_BATCH));
            int done = 0;
            for (Long id : ids == null ? List.<Long>of() : ids) {
                if (runQuietly(id)) {
                    done++;
                }
            }
            heartbeats.success(LOCK_KEY, done);
            return done;
        } catch (RuntimeException e) {
            log.error("주소로 핫딜 쓰기 훑기가 실패했다 원인={}", e.getClass().getSimpleName(), e);
            heartbeats.failure(LOCK_KEY, e);
            return 0;
        }
    }

    private boolean runQuietly(long id) {
        try {
            return process(id);
        } catch (RuntimeException e) {
            log.warn("주소로 핫딜 쓰기 — 만들다 실패했다(집은 채로 두어 다시 집힌다) id={} 원인={}", id, e.getClass().getSimpleName(), e);
            return false;
        }
    }

    /** 한 건 — 집고 읽고 쓴다. 집지 못했으면 false */
    boolean process(long id) {
        Instant claimAt = now();
        Boolean claimed = tx.execute(status -> queries.claim(id, claimAt, claimAt.minus(STALE)));
        if (!Boolean.TRUE.equals(claimed)) {
            return false;
        }
        HotdealUrlDraftEntity draft = tx.execute(status -> drafts.findById(id).orElse(null));
        if (draft == null || draft.getStatus() != HotdealUrlDraftStatus.GENERATING) {
            return false;
        }
        Instant mine = draft.getClaimedAt();
        if (draft.getAttempts() > MAX_ATTEMPTS) {
            save(id, mine, row -> row.fail(HotdealUrlDraftEntity.FETCH_FAILED, null, row.getFinalHost(), row.getChainHosts(), row.isAffiliate(), now()));
            log.warn("주소로 핫딜 쓰기 — {}번 집어도 끝나지 않아 실패로 둔다 id={}", MAX_ATTEMPTS, id);
            return true;
        }
        // 쿠팡 파트너스 HTML 코드 줄은 페이지를 읽지 않고 체인 판정 + 코드의 제목·그림만(HotdealUrlDraftReader#readSnippet)
        HotdealUrlDraftEntity.Snippet snippet = draft.snippet();
        HotdealUrlDraftReader.Read read = snippet == null ? reader.read(draft.getSourceUrl(), now())
                : reader.readSnippet(draft.getSourceUrl(), snippet.title(), snippet.imageUrl(), now());
        if (read.failed()) {
            save(id, mine, row -> row.fail(read.failureCode(), read.productHost(), read.finalHost(), read.hosts(), read.affiliate(), now()));
            log.info("주소로 핫딜 쓰기 — 실패 id={} 코드줄={} 까닭={}", id, snippet != null, read.failureCode());
            return true;
        }
        // AI 없이 만드는 줄(use_ai 거짓 — 기본)은 AI 를 부르지 않고 소개를 비운다(운영자가 쓰거나 서랍의 AI 소개 쓰기로). 다시 시도도 이 줄의 값을 따른다.
        // 제목 없는 코드 줄(그림만)은 AI 에 줄 사실이 없다 — 소개는 비운다(일반 주소 줄은 지금 그대로)
        // 가격: 일반 주소 줄은 페이지에서 읽은 딜가(가격 기준 「정가」). 코드 줄은 화면이 페이지 소스에서 읽어 보낸 딜가·정상가·재고(없으면 비움) — 가격 기준은 비워 두고 운영자가 고른다
        Long dealPrice = snippet == null ? read.price() : snippet.dealPrice();
        Long normalPrice = snippet == null ? null : snippet.normalPrice();
        String stock = snippet == null ? null : snippet.stockState();
        String basisKind = snippet == null && read.price() != null ? "LISTED" : null;
        String body = !draft.isUseAi() || (snippet != null && read.title() == null) ? ""
                : intro.write(new HotdealDraftIntroWriter.Facts(read.title(), read.storeName(), dealPrice, normalPrice, null, null), now()).orElse("");
        HotdealUrlDraftEntity.Deal deal = new HotdealUrlDraftEntity.Deal(read.title(), read.imageUrl(), read.ogImageId(), read.storeName(), dealPrice, normalPrice,
                null, null, stock, basisKind, false, null, null, null, body);
        save(id, mine, row -> row.resolve(new HotdealUrlDraftEntity.Resolved(read.productHost(), read.finalHost(), read.hosts(), read.affiliate(), deal), now()));
        log.info("주소로 핫딜 쓰기 — 검수 대기 id={} 코드줄={} AI={} 가격읽음={} 그림={} 소개={}", id, snippet != null, draft.isUseAi(), dealPrice != null,
                read.ogImageId() != null, !body.isEmpty());
        return true;
    }

    /** 줄을 잠그고 아직 만드는 중이고 내가 집은 그대로일 때만 쓴다 */
    private void save(long id, Instant mine, java.util.function.Consumer<HotdealUrlDraftEntity> change) {
        tx.executeWithoutResult(status -> drafts.findWithLockById(id)
                .filter(row -> row.getStatus() == HotdealUrlDraftStatus.GENERATING && Objects.equals(row.getClaimedAt(), mine))
                .ifPresent(change));
    }
}
