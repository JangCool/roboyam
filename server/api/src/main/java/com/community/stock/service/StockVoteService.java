package com.community.stock.service;

import com.community.stock.dto.request.StockVoteRequest;
import com.community.stock.dto.response.StockVoteResultView;
import com.community.stock.dto.response.StockVoteView;
import com.community.stock.entity.StockSettingsEntity;
import com.community.stock.entity.StockVoteChoice;
import com.community.stock.entity.StockVoteEntity;
import com.community.stock.exception.StockAlreadyVotedException;
import com.community.stock.exception.StockVoteClosedException;
import com.community.stock.repository.master.StockSettingsRepository;
import com.community.stock.repository.master.StockVoteStore;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import com.community.zconfiguration.message.MessageRef;
import com.community.zconfiguration.message.Messages;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 오늘의 투표({@code GET·POST /api/stock/vote}) · 결과·적중왕({@code GET /api/stock/vote/result}) — stock-page-contract 「서버 1차」 정책(사용자 2026-12-07 확인).
 *
 * <ul>
 *   <li>투표는 한국 날짜 하루에 하나 — 그날 처음 읽을 때 만든다(질문 = 그때의 운영자 문구, 없으면 기본 문구 {@code stock.vote.question} 「내일 코스피 오를까?」).</li>
 *   <li>판정할 날 = 투표한 날 다음 국내 거래일(쉬는 날 표). 판정 = 그날 코스피 종가 등락의 부호, 0 이면 무효(관리자 배치 {@code stock-daily} 의 판정 단계).</li>
 *   <li>회원만, 하루 한 번 — 같은 쪽을 다시 보내면 그대로(200), 다른 쪽이면 409 {@code STOCK_ALREADY_VOTED}. 오늘 투표가 아닌 ID 면 409 {@code STOCK_VOTE_CLOSED}.</li>
 *   <li>적중왕 = 이번 주(월요일부터, 투표한 날 기준) 맞힌 수 상위 5명(무효 판정은 맞힘·투표 수에 세지 않는다). 내 연속 적중 = 최근 판정된 투표부터 연달아 맞힌 수.</li>
 * </ul>
 */
@Service
public class StockVoteService {

    static final int LEADERS = 5;
    static final int STREAK_LOOKBACK = 60;

    private final StockVoteStore votes;
    private final StockSettingsRepository settings;
    private final StockCalendar calendar;
    private final SnowflakeIdGenerator ids;
    private final Messages messages;
    private final Clock clock;

    public StockVoteService(StockVoteStore votes, StockSettingsRepository settings, StockCalendar calendar, SnowflakeIdGenerator ids, Messages messages,
                            ObjectProvider<Clock> clocks) {
        this.votes = votes;
        this.settings = settings;
        this.calendar = calendar;
        this.ids = ids;
        this.messages = messages;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    /** 오늘의 투표(없으면 만든다) */
    @Transactional
    public StockVoteView today(Long userId) {
        StockVoteEntity vote = ensureToday(clock.instant());
        return view(vote, userId == null ? null : votes.ballotChoice(vote.getId(), userId).orElse(null));
    }

    @Transactional
    public StockVoteView cast(long userId, StockVoteRequest body) {
        StockVoteChoice choice = parse(body == null ? null : body.choice());
        StockVoteEntity vote = ensureToday(clock.instant());
        if (body.voteId() == null || !body.voteId().equals(String.valueOf(vote.getId()))) {
            throw new StockVoteClosedException();
        }
        if (votes.insertBallot(vote.getId(), userId, choice, clock.instant())) {
            votes.increment(vote.getId(), choice);
        } else if (votes.ballotChoice(vote.getId(), userId).orElse(choice) != choice) {
            throw new StockAlreadyVotedException();
        }
        StockVoteEntity fresh = votes.byDate(vote.getVoteDate()).orElse(vote);
        return view(fresh, choice);
    }

    @Transactional(readOnly = true)
    public StockVoteResultView result(Long userId) {
        LocalDate today = StockSessions.kstDate(clock.instant());
        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate sunday = monday.plusDays(6);
        StockVoteResultView.Yesterday yesterday = votes.lastSettled().map(StockVoteService::yesterday).orElse(null);
        List<StockVoteResultView.Leader> leaders = votes.leaders(monday, sunday, LEADERS).stream()
                .map(l -> new StockVoteResultView.Leader(String.valueOf(l.userId()), l.nickname(), l.hits(), l.total())).toList();
        StockVoteResultView.Mine me = null;
        if (userId != null) {
            StockVoteStore.Tally t = votes.tally(userId, monday, sunday);
            me = new StockVoteResultView.Mine(t.hits(), t.total(), streak(votes.recentHits(userId, STREAK_LOOKBACK)));
        }
        return new StockVoteResultView(yesterday, leaders, me);
    }

    private StockVoteEntity ensureToday(Instant now) {
        LocalDate today = StockSessions.kstDate(now);
        return votes.byDate(today).orElseGet(() -> {
            String question = settings.findById(StockSettingsEntity.ID).map(StockSettingsEntity::getVoteQuestion).filter(q -> !q.isBlank()).orElse(null);
            votes.createIfAbsent(ids.nextId(), today, StockSessions.nextTradingDay(today, calendar.get()), question, now);
            return votes.byDate(today).orElseThrow();
        });
    }

    private StockVoteView view(StockVoteEntity vote, StockVoteChoice mine) {
        String question = vote.getQuestion() == null ? messages.get(new MessageRef("stock.vote.question")) : vote.getQuestion();
        return new StockVoteView(String.valueOf(vote.getId()), question, vote.getVoteDate().toString(), vote.getUpCount(), vote.getDownCount(),
                mine == null ? null : mine.name());
    }

    static StockVoteResultView.Yesterday yesterday(StockVoteEntity v) {
        int total = v.getUpCount() + v.getDownCount();
        int upPct = total == 0 ? 0 : (int) Math.round(v.getUpCount() * 100.0 / total);
        StockVoteChoice majority = v.getUpCount() > v.getDownCount() ? StockVoteChoice.UP : v.getDownCount() > v.getUpCount() ? StockVoteChoice.DOWN : null;
        boolean hit = majority != null && majority == v.getResult();
        Double actual = v.getActualChangePct() == null ? null : v.getActualChangePct().doubleValue();
        return new StockVoteResultView.Yesterday(v.getVoteDate().toString(), upPct, total == 0 ? 0 : 100 - upPct, total, actual, hit);
    }

    static int streak(List<Boolean> recent) {
        int n = 0;
        for (Boolean hit : recent) {
            if (!Boolean.TRUE.equals(hit)) {
                break;
            }
            n++;
        }
        return n;
    }

    private static StockVoteChoice parse(String choice) {
        if ("UP".equals(choice)) {
            return StockVoteChoice.UP;
        }
        if ("DOWN".equals(choice)) {
            return StockVoteChoice.DOWN;
        }
        throw ValidationException.of("choice", new MessageRef("stock.vote.choice.invalid"));
    }
}
