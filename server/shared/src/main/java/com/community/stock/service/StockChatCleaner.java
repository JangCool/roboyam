package com.community.stock.service;

import com.community.media.service.ImageStorage;
import com.community.stock.repository.master.StockChatStore;
import com.community.stock.service.StockDailyCollector.StepResult;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 주식 채팅 보관 정리(stock-page-contract 「3차 실시간 채팅 서버」 — 관리자 배치 {@code stock-daily} 의 {@code chat-cleanup} 단계, 매시). 저장소 파일을 함께 지워야 해서
 * DB 배치(pg_cron)가 아니라 Java 단계다.
 *
 * <ol>
 *   <li>이미지: 메시지에 안 붙은 채 {@value #ORPHAN_HOURS}시간 지난 것 · 붙은 메시지가 {@value #RETENTION_DAYS}일 지난 것 — 파일을 지우고(실패하면 로그만, 줄은 남겨 다음 바퀴가 다시 본다) 줄을 지운다.</li>
 *   <li>메시지: {@value #RETENTION_DAYS}일 지난 것(스티커 메시지는 {@value #STICKER_RETENTION_DAYS}일).</li>
 *   <li>접속자 줄: {@value #PRESENCE_HOURS}시간 넘게 안 적힌 것(내려간 서버가 못 지운 사람 줄).</li>
 * </ol>
 * 덩어리({@value #CHUNK}) + 한 번 실행 상한({@value #MAX_PER_RUN}) — 남은 것은 다음 바퀴가 잇는다. 멱등.
 */
@Component
public class StockChatCleaner {

    private static final Logger log = LoggerFactory.getLogger(StockChatCleaner.class);

    static final int RETENTION_DAYS = 30;
    /** 스티커 메시지 — 「이번 달」 순위(1일부터)가 31일에도 1일 것을 세도록 이틀 더(사용자 2026-12-16 — 따로 통계 표를 두지 않는다) */
    static final int STICKER_RETENTION_DAYS = 32;
    static final int ORPHAN_HOURS = 24;
    static final int PRESENCE_HOURS = 1;
    static final int CHUNK = 500;
    static final int MAX_PER_RUN = 100_000;

    private final StockChatStore store;
    private final ImageStorage storage;
    private final Clock clock;
    private final TransactionTemplate tx;

    public StockChatCleaner(StockChatStore store, ImageStorage storage, ObjectProvider<Clock> clocks, PlatformTransactionManager transactions) {
        this.store = store;
        this.storage = storage;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
        this.tx = new TransactionTemplate(transactions);
    }

    /** 단계 결과 — 읽음 = 본 줄, 씀 = 지운 메시지 + 이미지 + 접속 수 줄 */
    public StepResult cleanup() {
        Instant now = clock.instant();
        Instant messageBefore = now.minus(Duration.ofDays(RETENTION_DAYS));
        Instant stickerBefore = now.minus(Duration.ofDays(STICKER_RETENTION_DAYS));
        Instant orphanBefore = now.minus(Duration.ofHours(ORPHAN_HOURS));
        long read = 0;
        long removed = 0;
        long fileFailures = 0;
        while (read < MAX_PER_RUN) {
            List<StockChatStore.ImageFile> files = store.expiredImages(orphanBefore, messageBefore, CHUNK);
            if (files.isEmpty()) {
                break;
            }
            read += files.size();
            List<Long> done = new ArrayList<>();
            for (StockChatStore.ImageFile f : files) {
                try {
                    storage.delete(f.storageKey());
                    done.add(f.id());
                } catch (RuntimeException e) {
                    fileFailures++;
                    log.warn("주식 채팅 이미지 파일을 지우지 못했다 imageId={} 사유={}", f.id(), e.getClass().getSimpleName());
                }
            }
            Long n = tx.execute(st -> store.deleteImages(done));
            removed += n == null ? 0 : n;
            if (done.size() < files.size()) {
                break; // 지우지 못한 파일이 있으면 같은 줄을 다시 집지 않게 이번 바퀴는 멈춘다
            }
        }
        while (read < MAX_PER_RUN) {
            List<Long> ids = store.oldMessageIds(messageBefore, stickerBefore, CHUNK * 10);
            if (ids.isEmpty()) {
                break;
            }
            read += ids.size();
            Long n = tx.execute(st -> store.deleteMessages(ids));
            removed += n == null ? 0 : n;
        }
        Long presence = tx.execute(st -> store.deletePresenceBefore(now.minus(Duration.ofHours(PRESENCE_HOURS))));
        removed += presence == null ? 0 : presence;
        if (fileFailures > 0) {
            log.warn("주식 채팅 정리 — 지우지 못한 이미지 파일 {}개(다음 바퀴에 다시)", fileFailures);
        }
        return new StepResult(read, removed, null);
    }
}
