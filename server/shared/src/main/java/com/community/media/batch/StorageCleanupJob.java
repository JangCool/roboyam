package com.community.media.batch;

import com.community.batch.core.BatchCatalog;
import com.community.batch.core.BatchContext;
import com.community.batch.core.BatchJob;
import com.community.batch.core.BatchResult;
import com.community.batch.core.BatchStep;
import com.community.batch.core.BatchStepDefinition;
import com.community.hotdeal.service.DealCleanupService;
import com.community.jjal.batch.JjalCleanupStep;
import com.community.media.config.MediaProperties;
import com.community.media.entity.FileEntity;
import com.community.media.entity.FileStatus;
import com.community.media.repository.master.FileRepository;
import com.community.media.repository.master.FileRepositoryQDSL;
import com.community.media.service.ImageStorage;
import com.community.zconfiguration.message.MessageRef;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.function.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 저장소 파일 정리 Java 배치 {@code file-orphan-cleanup} — 저장소(파일)를 지우는 정리 셋을 한 배치의 단계로 묶었다(배치 합치기 2026-12-16 — 예전 {@code file-orphan-cleanup} 03:45 ·
 * {@code jjal-cleanup} 03:55 · {@code hotdeal-cleanup} 04:05, 키는 첫 것을 이어 쓴다). 단계는 차례대로 돌고 따로 골라 돌릴 수 있다. 일은 합치기 전과 같다.
 * <ol>
 *   <li>단계 {@code files} — 쓰이지 않는 파일: ① 올리기만 하고 어디에도 지정하지 않은 채 오래된 파일({@code files.status = PENDING}, 기준 {@code irobit.media.orphan-retention-hours}
 *       기본 24시간 — 사이트 로고 후보와 글에 넣지 않은(또는 고치면서 뺀) 글 이미지) ② 쓰던 글이 더는 보이지 않는 글 이미지(IN_USE) — 글을 지웠거나 예약 삭제 시각이 지났거나 글 행이 없어졌다
 *       (V56, {@link FileRepositoryQDSL#abandonedPostImages}). 지우기 전에 행을 쓰기 잠금으로 다시 읽어 상태를 확인한다 — 같은 이미지를 글 저장이 막 붙이고 있으면(그쪽도 같은 행을 잠근다)
 *       기다렸다가 쓰는 중이면 건너뛴다. 저장소에서 못 지운 파일은 장부 행을 남겨 다음 실행이 다시 시도한다. 한 번에 100건씩 돌며 지울 것이 없을 때까지 반복하되, 저장소 오류로 못 지운 것만
 *       남으면 거기서 멈춘다. 일 전체는 한 트랜잭션이다. 건수: 읽음 = 살펴본 후보 수, 처리 = 지운 파일 수, 건너뜀 = 나머지.</li>
 *   <li>단계 {@code jjal} — 내 짤 정리({@link JjalCleanupStep}, my-jjal-contract 정책 4).</li>
 *   <li>단계 {@code hotdeal-og} — 핫딜 OG 사본(D1 — 딜 종료·글 삭제 90일 뒤, 그 사본을 쓰는 다른 딜이 없을 때만, 글에 붙지 않은 사본은 7일 뒤, 파일은 확정 뒤 삭제 — {@link DealCleanupService}).</li>
 *   <li>단계 {@code hotdeal-revisions} — 핫딜 딜 칸 수정 이력 6개월(D3).</li>
 * </ol>
 * 덩어리 처리 도우미({@link BatchStep#chunks})를 쓰지 않는다 — 저장소 삭제는 트랜잭션으로 되돌릴 수 없어 「덩어리를 되돌리고 한 건씩 다시」가 맞지 않는다. 그래서 건별 실패를 기록하지 않고
 * 「실패 지점부터 다시」도 지원하지 않는다(다음 실행이 남은 것을 다시 집는다 — 한 단계가 통째로 실패하면 뒤 단계는 그 실행에서 돌지 않으니 「지금 실행」에서 단계를 골라 돌린다).
 * 실행 줄의 건수는 네 단계의 합이다(같은 정리를 다른 대상에 한다).
 */
@Component
public class StorageCleanupJob implements BatchJob {

    private static final Logger log = LoggerFactory.getLogger(StorageCleanupJob.class);
    private static final int CHUNK = 100;
    public static final String STEP_FILES = "files";
    public static final String STEP_JJAL = "jjal";
    public static final String STEP_HOTDEAL_OG = "hotdeal-og";
    public static final String STEP_HOTDEAL_REVISIONS = "hotdeal-revisions";

    private final FileRepository files;
    private final FileRepositoryQDSL fileQueries;
    private final ImageStorage storage;
    private final MediaProperties properties;
    private final TransactionTemplate transaction;
    private final JjalCleanupStep jjal;
    private final DealCleanupService deals;
    private final Clock clock;

    public StorageCleanupJob(FileRepository files, FileRepositoryQDSL fileQueries, ImageStorage storage, MediaProperties properties,
                             PlatformTransactionManager transactions, JjalCleanupStep jjal, DealCleanupService deals, ObjectProvider<Clock> clocks) {
        this.jjal = jjal;
        this.deals = deals;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
        this.files = files;
        this.fileQueries = fileQueries;
        this.storage = storage;
        this.properties = properties;
        this.transaction = new TransactionTemplate(transactions);
    }

    @Override
    public BatchCatalog definition() {
        return BatchCatalog.FILE_ORPHAN_CLEANUP;
    }

    @Override
    public List<BatchStepDefinition> steps() {
        return List.of(new BatchStepDefinition(STEP_FILES, true), new BatchStepDefinition(STEP_JJAL, true), new BatchStepDefinition(STEP_HOTDEAL_OG, true),
                new BatchStepDefinition(STEP_HOTDEAL_REVISIONS, true));
    }

    /** 네 단계가 같은 정리를 다른 대상에 한다 — 실행 줄의 건수는 단계 합 */
    @Override
    public boolean countsAllSteps() {
        return true;
    }

    @Override
    public BatchResult run(BatchContext context) {
        BatchStep fileStep = context.step(STEP_FILES);
        long filesDeleted = 0;
        if (fileStep.active()) {
            long[] counts = transaction.execute(status -> deleteOrphans());
            long examined = counts == null ? 0 : counts[0];
            filesDeleted = counts == null ? 0 : counts[1];
            fileStep.record(examined, filesDeleted, examined - filesDeleted);
        }
        BatchStep jjalStep = context.step(STEP_JJAL);
        long jjalDeleted = 0;
        if (jjalStep.active()) {
            JjalCleanupStep.Result result = jjal.clean();
            jjalDeleted = result.deleted();
            jjalStep.record(result.examined(), result.deleted(), result.examined() - result.deleted());
        }
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        BatchStep og = context.step(STEP_HOTDEAL_OG);
        long images = 0;
        if (og.active()) {
            DealCleanupService.OgTally tally = deals.cleanOgImages(now);
            og.record(tally.examined(), tally.removed(), tally.examined() - tally.removed());
            images = tally.removed();
        }
        BatchStep revisions = context.step(STEP_HOTDEAL_REVISIONS);
        long rows = 0;
        if (revisions.active()) {
            rows = deals.cleanRevisions(now);
            revisions.record(rows, rows, 0);
        }
        if (filesDeleted + jjalDeleted + images + rows == 0) {
            return BatchResult.of(new MessageRef("batch.result.storageCleanup.none"));
        }
        return BatchResult.of(new MessageRef("batch.result.storageCleanup", String.valueOf(filesDeleted), String.valueOf(jjalDeleted), String.valueOf(images),
                String.valueOf(rows)));
    }

    /** {살펴본 후보 수, 지운 수} */
    private long[] deleteOrphans() {
        Instant now = Instant.now();
        Instant cutoff = now.minus(Duration.ofHours(properties.orphanRetentionHours()));
        long examined = 0;
        long deleted = 0;
        while (true) {
            List<Long> orphans = fileQueries.pendingBefore(cutoff, CHUNK);
            long round = deleteAll(orphans, f -> f.getStatus() == FileStatus.PENDING && f.getCreatedAt().isBefore(cutoff));
            examined += orphans.size();
            deleted += round;
            if (orphans.size() < CHUNK || round == 0) {
                break;
            }
        }
        while (true) {
            List<Long> abandoned = fileQueries.abandonedPostImages(now, CHUNK);
            long round = deleteAll(abandoned, f -> f.getStatus() == FileStatus.IN_USE);
            examined += abandoned.size();
            deleted += round;
            if (abandoned.size() < CHUNK || round == 0) {
                break;
            }
        }
        return new long[] {examined, deleted};
    }

    /** 잠가 다시 읽고 여전히 대상이면 저장소(목록 썸네일 → 원본, V206) → 장부 순으로 지운다. 지운 수 */
    private long deleteAll(List<Long> candidates, Predicate<FileEntity> stillOrphan) {
        long count = 0;
        for (Long candidate : candidates) {
            FileEntity file = files.findWithLockById(candidate).orElse(null);
            if (file == null || !stillOrphan.test(file)) {
                continue;
            }
            try {
                if (file.getThumbnailKey() != null) {
                    storage.delete(file.getThumbnailKey()); // 멱등 — 못 지우면 장부 행이 남아 다음 실행이 둘 다 다시 시도한다
                }
                storage.delete(file.getStorageKey());
                files.delete(file);
                count++;
            } catch (RuntimeException e) {
                log.warn("쓰이지 않는 파일을 지우지 못했다(다음 실행이 다시 시도한다) fileId={}", file.getId(), e);
            }
        }
        files.flush();
        return count;
    }
}
