package com.community.point.batch;

import com.community.batch.core.BatchCatalog;
import com.community.batch.core.BatchContext;
import com.community.batch.core.BatchJob;
import com.community.batch.core.BatchParamDefinition;
import com.community.batch.core.BatchParamType;
import com.community.batch.core.BatchParameters;
import com.community.batch.core.BatchResult;
import com.community.batch.core.BatchStep;
import com.community.batch.core.BatchStepDefinition;
import com.community.batch.core.ChunkProcessor;
import com.community.batch.core.ChunkSource;
import com.community.point.dto.PointRules;
import com.community.point.repository.master.PointPopularRewardStore;
import com.community.point.repository.master.PointPopularRewardStore.Pick;
import com.community.point.service.PointPolicy;
import com.community.point.service.PointService;
import com.community.title.batch.TitleAutoGrantStep;
import com.community.zconfiguration.message.MessageRef;
import com.community.zconfiguration.time.ServiceTime;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 인기글 보상·칭호 자동 판정 Java 배치 {@code point-popular-reward}(point-board-tier-contract 「인기글 보상」, member-title-contract 「구현 결정」 1) — 관리자 서버가 매일 0시(한국 시간)에 돈다.
 * 예전에는 인기글 보상(00:00)과 칭호 자동 판정({@code title-auto-grant}, 00:10)이 따로 돌며 같은 인기글 뽑기를 두 번 계산했다 — 2026-12-16 배치 합치기로 한 배치의 세 단계가 됐다
 * (키는 인기글 보상의 것을 이어 쓴다). 단계는 차례대로 돌고, 단계마다 건수·실패 건이 따로 남는다(실패 지점부터 다시 · 실패 건만 다시 · 단계 골라 실행).
 *
 * <ol>
 *   <li>단계 {@code pick}(고를 수 없음 — 늘 돈다): 대상 날짜(파라미터 {@code day} — 오늘보다 앞선 날, 없으면 어제 · 한국 시간)의 인기글 상위 목록이 아직 없으면 한 트랜잭션에서
 *       <b>한 번</b> 뽑아 {@code point_popular_rewards} 에 남긴다({@link PointPopularRewardStore#pick} — 인기글 「어제」 탭과 같은 기준). 상위 개수는 {@code popularRewardTopN}, 0 이면
 *       {@value #DEFAULT_POPULAR_TOP_N}(칭호의 인기글 일수가 포인트와 상관없이 쓴다). 이미 뽑았으면 다시 뽑지 않는다 — 점수가 바뀌어도 다른 글이 새로 받지 않는다.</li>
 *   <li>단계 {@code reward}: 남긴 목록을 순위 차례 덩어리로 {@link PointService#popularReward}(원장 {@code POPULAR}, 대상 글 — 원장 유일). 정책 {@code popularRewardPoints}·
 *       {@code popularRewardTopN} 둘 중 0 이면 꺼짐(건수 0). 비회원 글·AI·운영팀 계정(스위치)·정상 회원 아님·동결은 건너뛴다. 두 번 돌아도, 서버 둘이 돌아도 글마다 한 번이다.</li>
 *   <li>단계 {@code title}: 자동 칭호 판정({@link TitleAutoGrantStep}) — <b>지급 뒤</b>에 돈다. 파라미터 {@code title} 이 있으면 그 칭호만(칭호 저장 때의 소급은 이 단계만 골라 요청한다).</li>
 * </ol>
 * 실행 줄의 건수는 세 단계의 합이다(뽑은 줄 + 보상한 글쓴이 + 주거나 올린 칭호 — 셋 다 0 이면 SKIP). 결과 요약에 단계별 건수가 있다.
 */
@Component
public class PointPopularRewardJob implements BatchJob {

    /** 실패 건의 대상 종류 — 보상 대상 글(순위) */
    public static final String TARGET = "POPULAR_REWARD";
    public static final String PARAM_DAY = "day";
    public static final String PARAM_TITLE = TitleAutoGrantStep.PARAM_TITLE;
    public static final String STEP_PICK = "pick";
    public static final String STEP_REWARD = "reward";
    public static final String STEP_TITLE = "title";
    /** 포인트 정책의 상위 개수가 0 일 때 뽑는 개수 — 칭호의 인기글 일수가 쓴다(member-title-contract 「구현 결정」 1) */
    static final int DEFAULT_POPULAR_TOP_N = 10;

    private final PointPopularRewardStore store;
    private final PointService points;
    private final PointPolicy policy;
    private final Clock clock;
    private final TransactionTemplate transaction;
    private final TitleAutoGrantStep titles;

    public PointPopularRewardJob(PointPopularRewardStore store, PointService points, PointPolicy policy, ObjectProvider<Clock> clocks,
                                 PlatformTransactionManager transactions, TitleAutoGrantStep titles) {
        this.titles = titles;
        this.store = store;
        this.points = points;
        this.policy = policy;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
        this.transaction = new TransactionTemplate(transactions);
    }

    @Override
    public BatchCatalog definition() {
        return BatchCatalog.POINT_POPULAR_REWARD;
    }

    @Override
    public List<BatchStepDefinition> steps() {
        return List.of(new BatchStepDefinition(STEP_PICK, false), new BatchStepDefinition(STEP_REWARD, true), new BatchStepDefinition(STEP_TITLE, true));
    }

    /** 단계마다 다른 일이지만 주 단계 하나로 세면 지급 없이 칭호만 준 날이 SKIP 으로 보인다 — 실행 줄의 건수는 단계 합 */
    @Override
    public boolean countsAllSteps() {
        return true;
    }

    @Override
    public List<BatchParamDefinition> params() {
        return List.of(new BatchParamDefinition(PARAM_DAY, BatchParamType.DATE, false), new BatchParamDefinition(PARAM_TITLE, BatchParamType.STRING, false));
    }

    @Override
    public boolean resumable() {
        return true;
    }

    @Override
    public Map<String, MessageRef> validate(BatchParameters parameters) {
        LocalDate today = LocalDate.ofInstant(clock.instant(), ServiceTime.ZONE);
        Map<String, MessageRef> out = new HashMap<>(titles.validate(parameters));
        parameters.date(PARAM_DAY).filter(day -> !day.isBefore(today)).ifPresent(day -> out.put(PARAM_DAY, new MessageRef("point.popularReward.day.notPast")));
        return out;
    }

    @Override
    public BatchResult run(BatchContext context) {
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        LocalDate day = context.parameters().date(PARAM_DAY).orElse(LocalDate.ofInstant(now, ServiceTime.ZONE).minusDays(1));
        PointRules rules = policy.current();

        // ① 뽑기 — 한 번(이미 뽑은 날짜면 0). 다시 실행(이어 받기·실패 건만)에서 이 단계가 돌지 않으면 남은 목록을 그대로 쓴다
        BatchStep pick = context.step(STEP_PICK);
        long picked = 0;
        if (pick.active()) {
            int topN = rules.popularRewardTopN() > 0 ? rules.popularRewardTopN() : DEFAULT_POPULAR_TOP_N;
            Instant from = day.atStartOfDay(ServiceTime.ZONE).toInstant();
            Instant to = day.plusDays(1).atStartOfDay(ServiceTime.ZONE).toInstant();
            Integer inserted = transaction.execute(status -> store.picked(day) ? 0 : store.pick(day, from, to, now, topN));
            picked = inserted == null ? 0 : inserted;
            pick.record(picked, picked, 0);
        }

        // ② 포인트 지급 — 정책이 꺼져 있으면 건수 0
        BatchStep reward = context.step(STEP_REWARD);
        boolean rewardOn = rules.popularRewardPoints() > 0 && rules.popularRewardTopN() > 0;
        if (rewardOn) {
            reward.chunks(source(day), processor(rules.popularRewardPoints()));
        } else {
            reward.record(0, 0, 0);
        }
        long rewarded = reward.processedCount();
        long listed = Math.max(reward.readCount(), picked);

        // ③ 칭호 자동 판정 — 지급 뒤
        TitleAutoGrantStep.Result granted = titles.grant(context.step(STEP_TITLE), context.parameters().string(PARAM_TITLE));

        if (picked + rewarded + granted.changed() == 0) {
            return BatchResult.of(new MessageRef("batch.result.popularRewardTitles.none", day.toString()));
        }
        String[] args = {day.toString(), String.valueOf(listed), String.valueOf(rewarded), String.valueOf(granted.titles()), String.valueOf(granted.candidates()),
                String.valueOf(granted.changed())};
        return BatchResult.of(new MessageRef(rewardOn && reward.active() ? "batch.result.popularRewardTitles" : "batch.result.popularRewardTitles.noReward", (Object[]) args));
    }

    ChunkSource<Pick> source(LocalDate day) {
        return new ChunkSource<>() {
            @Override
            public String targetType() {
                return TARGET;
            }

            @Override
            public List<Pick> next(String afterKey, int size) {
                return store.picks(day, afterKey == null ? 0 : Integer.parseInt(afterKey), size);
            }

            @Override
            public List<Pick> byIds(List<String> targetIds) {
                return store.picks(day, targetIds.stream().map(id -> Integer.valueOf(id.substring(id.indexOf(':') + 1))).toList());
            }

            @Override
            public String keyOf(Pick item) {
                return Integer.toString(item.rank());
            }

            @Override
            public String targetIdOf(Pick item) {
                return day + ":" + item.rank();
            }
        };
    }

    /** 글쓴이마다 보상 — 실제로 준 건수(비회원 글·받을 수 없는 계정·이미 받은 글은 건너뜀) */
    ChunkProcessor<Pick> processor(int amount) {
        return items -> {
            long given = 0;
            for (Pick pick : items) {
                if (pick.authorId() != null && points.popularReward(pick.authorId(), pick.postId(), amount) > 0) {
                    given++;
                }
            }
            return given;
        };
    }
}
