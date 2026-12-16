package com.community.title.batch;

import com.community.batch.core.BatchParameters;
import com.community.batch.core.BatchStep;
import com.community.batch.core.ChunkProcessor;
import com.community.batch.core.ChunkSource;
import com.community.board.dto.BoardCatalogSnapshot;
import com.community.board.service.BoardCatalog;
import com.community.title.dto.TitleCondition;
import com.community.title.entity.TitleConditionType;
import com.community.title.entity.TitleEntity;
import com.community.title.entity.TitleMethod;
import com.community.title.entity.TitleMetric;
import com.community.title.repository.master.TitleQueries;
import com.community.title.repository.master.TitleQueries.Counted;
import com.community.title.repository.master.TitleRepository;
import com.community.title.service.BuiltinTitles;
import com.community.title.service.TitleConditions;
import com.community.title.service.TitleEligibility;
import com.community.title.service.TitleGrantService;
import com.community.title.service.TitleSettingsReader;
import com.community.zconfiguration.message.MessageRef;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * 회원 칭호 자동 판정 — 배치 {@code point-popular-reward}(인기글 보상·칭호 자동 판정, {@code PointPopularRewardJob})의 단계 {@code title}(member-title-contract 「구현 결정」 1).
 * 예전에는 따로 도는 Java 배치 {@code title-auto-grant}(매일 00:10)였고 인기글 목록을 자기도 뽑았다 — 2026-12-16 배치 합치기로 같은 실행의 단계가 되어 <b>뽑기는 그 배치가 한 번만</b> 하고
 * 이 단계는 포인트 지급 단계 뒤에 남은 날짜별 목록({@code point_popular_rewards})을 읽기만 한다.
 *
 * <ul>
 *   <li><b>판정</b>: 받는 방법이 자동이고 켜진 칭호마다(파라미터 {@code title} 이 있으면 그 칭호만 — 칭호 저장 때의 소급) 세는 수의 문턱(단계 칭호는 동 문턱)을 넘은 회원을 회원 ID 차례 덩어리로
 *       고르고 {@link TitleGrantService#autoGrant} 로 나머지 조건을 확인해 주거나 단계를 올린다. AI 회원·운영팀 계정·탈퇴 회원은 후보에서 빠진다. 두 번 돌아도 같은 결과다(유일 색인·이미 가진 단계).</li>
 *   <li>명예 작가 후보 = 이달의 작가 살아 있는 줄이 설정 횟수 이상인 회원(평소에는 수여 트랜잭션이 바로 준다 — 배치는 놓친 것을 잇는다).</li>
 * </ul>
 */
@Component
public class TitleAutoGrantStep {


    /** 실패 건의 대상 종류 — 칭호 키:회원 ID */
    public static final String TARGET = "TITLE_AUTO";
    public static final String PARAM_TITLE = "title";

    private final TitleRepository titles;
    private final TitleQueries queries;
    private final TitleGrantService grants;
    private final TitleEligibility eligibility;
    private final TitleSettingsReader settings;
    private final BoardCatalog catalog;

    public TitleAutoGrantStep(TitleRepository titles, TitleQueries queries, TitleGrantService grants, TitleEligibility eligibility, TitleSettingsReader settings,
                              BoardCatalog catalog) {
        this.titles = titles;
        this.queries = queries;
        this.grants = grants;
        this.eligibility = eligibility;
        this.settings = settings;
        this.catalog = catalog;
    }

    /** 파라미터 {@code title} 검사 — 받는 방법이 자동인 칭호의 키만(없으면 검사하지 않는다) */
    public Map<String, MessageRef> validate(BatchParameters parameters) {
        Map<String, MessageRef> out = new HashMap<>();
        parameters.string(PARAM_TITLE).filter(key -> titles.findByTitleKey(key).filter(t -> t.getMethod() == TitleMethod.AUTO).isEmpty())
                .ifPresent(key -> out.put(PARAM_TITLE, new MessageRef("title.batch.notAuto")));
        return out;
    }

    /** 단계 결과 — 판정한 칭호 수 · 살펴본 후보 수 · 주거나 단계를 올린 수 */
    public record Result(int titles, long candidates, long changed) {

        public static final Result NONE = new Result(0, 0, 0);
    }

    /**
     * 단계에서 판정한다 — 이번 실행에서 이 단계가 돌지 않으면({@link BatchStep#active()} false) 아무것도 하지 않는다. 켜진 자동 칭호가 없으면 건수 0 으로 끝난다.
     *
     * @param only 파라미터 {@code title}(그 칭호만), 없으면 켜진 자동 칭호 모두
     */
    public Result grant(BatchStep step, Optional<String> only) {
        if (!step.active()) {
            return Result.NONE;
        }
        List<TitleEntity> targets = titles.findAllByOrderBySortOrderAscIdAsc().stream()
                .filter(t -> t.isEnabled() && t.getMethod() == TitleMethod.AUTO && only.map(key -> key.equals(t.getTitleKey())).orElse(true)).toList();
        if (targets.isEmpty()) {
            step.record(0, 0, 0);
            return Result.NONE;
        }
        step.chunks(source(targets), processor(targets));
        return new Result(targets.size(), step.readCount(), step.processedCount());
    }

    /** 판정 대상 한 건 — 칭호 차례({@code index})·회원·센 수 */
    public record Item(int index, long titleId, long userId, long count) {
    }

    ChunkSource<Item> source(List<TitleEntity> targets) {
        return new ChunkSource<>() {
            @Override
            public String targetType() {
                return TARGET;
            }

            @Override
            public List<Item> next(String afterKey, int size) {
                int index = 0;
                long afterUser = 0;
                if (afterKey != null) {
                    int colon = afterKey.indexOf(':');
                    index = Integer.parseInt(afterKey.substring(0, colon));
                    afterUser = Long.parseLong(afterKey.substring(colon + 1));
                }
                List<Item> out = new ArrayList<>();
                BoardCatalogSnapshot s = catalog.snapshot();
                while (index < targets.size() && out.size() < size) {
                    TitleEntity title = targets.get(index);
                    for (Counted c : candidates(title, afterUser, size - out.size(), s)) {
                        out.add(new Item(index, title.getId(), c.userId(), c.count()));
                    }
                    if (out.size() < size) {
                        index++;
                        afterUser = 0;
                    }
                }
                return out;
            }

            @Override
            public List<Item> byIds(List<String> targetIds) {
                List<Item> out = new ArrayList<>();
                for (String id : targetIds) {
                    int colon = id.lastIndexOf(':');
                    String key = id.substring(0, colon);
                    long userId = Long.parseLong(id.substring(colon + 1));
                    for (int i = 0; i < targets.size(); i++) {
                        TitleEntity title = targets.get(i);
                        if (title.getTitleKey().equals(key)) {
                            out.add(new Item(i, title.getId(), userId, eligibility.metric(title, userId)));
                        }
                    }
                }
                return out;
            }

            @Override
            public String keyOf(Item item) {
                return item.index() + ":" + item.userId();
            }

            @Override
            public String targetIdOf(Item item) {
                return targets.get(item.index()).getTitleKey() + ":" + item.userId();
            }
        };
    }

    ChunkProcessor<Item> processor(List<TitleEntity> targets) {
        return items -> {
            long changed = 0;
            for (Item item : items) {
                if (grants.autoGrant(targets.get(item.index()), item.userId(), item.count())) {
                    changed++;
                }
            }
            return changed;
        };
    }

    /** 칭호 하나의 후보 — 세는 수의 문턱(단계 칭호는 동)을 넘은 회원, 회원 ID 차례 */
    List<Counted> candidates(TitleEntity title, long afterUser, int limit, BoardCatalogSnapshot s) {
        if (BuiltinTitles.HONORARY_WRITER.equals(title.getTitleKey())) {
            return titles.findByTitleKey(BuiltinTitles.MONTHLY_WRITER)
                    .map(m -> queries.titleCountCandidates(m.getId(), afterUser, settings.current().honoraryCount(), limit)).orElse(List.of());
        }
        TitleMetric metric = TitleEligibility.driver(title);
        Integer target = title.isTiered() ? title.getTierBronze() : TitleEligibility.driverTarget(title);
        long min = target == null ? 1 : target;
        if (metric == null) {
            return gradeOnly(title, afterUser, limit, s);
        }
        return switch (metric) {
            case POPULAR_DAYS -> queries.popularDayCandidates(afterUser, min, limit);
            case ATTENDANCE_DAYS -> queries.attendanceCandidates(afterUser, min, limit);
            case POSTS -> {
                TitleCondition posts = TitleEligibility.firstPosts(title).orElse(null);
                Optional<Long> board = posts == null ? Optional.empty() : TitleEligibility.board(posts, s);
                yield board == null ? List.of() : queries.postCandidates(board.orElse(null), afterUser, min, limit);
            }
            case TRIAL_KEPT -> queries.trialKeptCandidates(afterUser, min, limit); // 체험단 약속 지킴(V241)
        };
    }

    /** 세는 조건이 없는 칭호 — 등급 조건이 있으면 그 등급 이상 회원, 없으면 후보 없음(조건 없는 자동 칭호는 아무에게도 주지 않는다) */
    private List<Counted> gradeOnly(TitleEntity title, long afterUser, int limit, BoardCatalogSnapshot s) {
        TitleCondition grade = TitleConditions.read(title.getConditions()).stream().filter(c -> c.type() == TitleConditionType.GRADE_AT_LEAST).findFirst().orElse(null);
        Integer need = grade == null ? null : s.gradeLevel(grade.gradeKey());
        if (need == null) {
            return List.of();
        }
        List<String> keys = s.grades().values().stream().filter(g -> g.level() >= need).map(BoardCatalogSnapshot.GradeInfo::key).toList();
        return queries.gradeCandidates(keys, afterUser, limit);
    }
}
