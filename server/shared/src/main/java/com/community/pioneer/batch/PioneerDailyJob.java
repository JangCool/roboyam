package com.community.pioneer.batch;

import com.community.batch.core.BatchCatalog;
import com.community.batch.core.BatchContext;
import com.community.batch.core.BatchJob;
import com.community.batch.core.BatchResult;
import com.community.batch.core.BatchStep;
import com.community.batch.core.BatchStepDefinition;
import com.community.history.service.HistoryAutoFill;
import com.community.pioneer.entity.PioneerHighlightEntity;
import com.community.pioneer.repository.master.PioneerQueries;
import com.community.pioneer.repository.master.PioneerQueries.Ref;
import com.community.pioneer.service.PioneerMaintenance;
import com.community.pioneer.service.PioneerQueueService;
import com.community.pioneer.service.PioneerQueueService.Outcome;
import com.community.zconfiguration.message.MessageRef;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 개척자·역사관 정리 Java 배치 {@code pioneer-daily}(pioneer-history-contract 규칙 15) — 관리자 서버가 매시 5분에 돈다(api 에는 {@code @Scheduled} 없음).
 *
 * <ol>
 *   <li>대기 줄 판정 — 줄마다 한 트랜잭션({@link PioneerQueueService#settle}): 탈퇴·글 지움·신고 숨김·짧은 본문은 무효, 확정 차례면 확정(자리 주인이면 보너스 지급·알림·역사관).</li>
 *   <li>탈퇴 회원의 남은 줄 쓸어 담기(전설·무효) · 끝난 강조 정리(기간 끝·숨김 → 알림) · 게시판 이름 사본 맞추기.</li>
 *   <li>역사관 자동 기록 — 게시판 첫 글(빠진 것 채움) · 이정표.</li>
 * </ol>
 * 기능이 꺼져 있어도 이미 선 줄은 판정한다(꺼짐은 새 줄만 막는다). 모두 멱등 — 두 번 돌아도 같다(상태 검사 · 열쇠 유일). 건마다 실패는 로그만 남기고 다음 건으로 간다(다음 시간에 다시).
 */
@Component
public class PioneerDailyJob implements BatchJob {

    private static final Logger log = LoggerFactory.getLogger(PioneerDailyJob.class);
    private static final int PAGE = 200;

    private final PioneerQueries queries;
    private final PioneerQueueService queue;
    private final PioneerMaintenance maintenance;
    private final HistoryAutoFill history;
    private final Clock clock;
    private final TransactionTemplate readOnly;

    public PioneerDailyJob(PioneerQueries queries, PioneerQueueService queue, PioneerMaintenance maintenance, HistoryAutoFill history, ObjectProvider<Clock> clocks,
                           PlatformTransactionManager transactions) {
        this.queries = queries;
        this.queue = queue;
        this.maintenance = maintenance;
        this.history = history;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
        this.readOnly = new TransactionTemplate(transactions);
        this.readOnly.setReadOnly(true);
    }

    @Override
    public BatchCatalog definition() {
        return BatchCatalog.PIONEER_DAILY;
    }

    @Override
    public BatchResult run(BatchContext context) {
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        BatchStep step = context.step(BatchStepDefinition.MAIN);
        long read = 0;
        long confirmed = 0;
        long voided = 0;
        long failed = 0;

        // 1) 대기 줄
        Instant afterAt = null;
        long afterId = 0;
        while (true) {
            Instant at = afterAt;
            long id = afterId;
            List<Ref> page = readOnly.execute(s -> queries.pending(at, id, PAGE));
            if (page == null || page.isEmpty()) {
                break;
            }
            for (Ref ref : page) {
                read++;
                try {
                    Outcome outcome = queue.settle(ref.id(), ref.boardId(), now);
                    if (outcome == Outcome.CONFIRMED) {
                        confirmed++;
                    } else if (outcome == Outcome.VOIDED) {
                        voided++;
                    }
                } catch (RuntimeException e) {
                    failed++;
                    log.warn("개척자 줄 판정 실패 entryId={}", ref.id(), e);
                }
            }
            Ref last = page.get(page.size() - 1);
            afterAt = last.queuedAt();
            afterId = last.id();
            if (page.size() < PAGE) {
                break;
            }
        }

        // 2) 탈퇴 쓸어 담기 · 강조 · 게시판 이름
        long legends = 0;
        List<Long> gone = readOnly.execute(s -> queries.goneUsersWithOpenEntries(1000));
        for (Long userId : gone == null ? List.<Long>of() : gone) {
            try {
                legends += maintenance.sweepWithdrawn(userId, now);
            } catch (RuntimeException e) {
                failed++;
                log.warn("개척자 탈퇴 정리 실패 userId={}", userId, e);
            }
        }
        long highlightsEnded = 0;
        List<PioneerHighlightEntity> active = readOnly.execute(s -> queries.allActive());
        for (PioneerHighlightEntity h : active == null ? List.<PioneerHighlightEntity>of() : active) {
            try {
                if (maintenance.sweepHighlight(h.getId(), now)) {
                    highlightsEnded++;
                }
            } catch (RuntimeException e) {
                failed++;
                log.warn("개척자 강조 정리 실패 highlightId={}", h.getId(), e);
            }
        }
        try {
            maintenance.syncBoardNames();
        } catch (RuntimeException e) {
            failed++;
            log.warn("개척자 게시판 이름 맞추기 실패", e);
        }

        // 3) 역사관
        long recorded = 0;
        List<Long> boards = readOnly.execute(s -> history.boardsMissingFirstPost());
        for (Long boardId : boards == null ? List.<Long>of() : boards) {
            try {
                if (history.fillFirstPost(boardId, now)) {
                    recorded++;
                }
            } catch (RuntimeException e) {
                failed++;
                log.warn("역사관 첫 글 기록 실패 boardId={}", boardId, e);
            }
        }
        try {
            recorded += history.fillMilestones(now);
        } catch (RuntimeException e) {
            failed++;
            log.warn("역사관 이정표 기록 실패", e);
        }

        step.record(read, confirmed + voided, read - confirmed - voided);
        return BatchResult.of(new MessageRef("batch.result.pioneerDaily", String.valueOf(read), String.valueOf(confirmed), String.valueOf(voided),
                String.valueOf(legends), String.valueOf(highlightsEnded), String.valueOf(recorded), String.valueOf(failed)));
    }
}
