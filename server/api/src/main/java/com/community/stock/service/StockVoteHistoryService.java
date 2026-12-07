package com.community.stock.service;

import com.community.stock.dto.response.StockVoteHistoryView;
import com.community.stock.entity.StockVoteChoice;
import com.community.stock.entity.StockVoteEntity;
import com.community.stock.repository.master.StockVoteStore;
import com.community.stock.repository.master.StockVoteStore.BallotRow;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.message.MessageRef;
import com.community.zconfiguration.message.Messages;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 오늘의 투표 기록({@code GET /api/stock/vote/history}) — 판정은 지금과 같다(관리자 배치 {@code stock-daily} 가 남긴 결과를 읽기만 한다).
 *
 * <ul>
 *   <li>{@code DAY} — 하루 한 줄, 판정 전 날(오늘 포함)도 {@code PENDING} 으로. {@code before} 앞의 날만.</li>
 *   <li>{@code WEEK}(월요일~일요일 — 주말에 연 투표도 그 주) · {@code MONTH} — 한 사람 이상 투표한 날만 모아 묶는다. 아무도 투표하지 않은 주·달은 없다.
 *       {@code before} 는 그 날이 든 묶음의 첫날로 맞춘다(다음 쪽 {@code nextBefore} 가 늘 묶음 첫날이라 쪽이 묶음 가운데서 끊기지 않는다).</li>
 *   <li>묶기는 Java 에서 한다 — 주(월요일 시작)·달로 자르려면 DB 날짜 함수({@code date_trunc})가 필요한데, 투표는 하루 한 줄이라 몇백 줄을 읽어 나누는 편이 단순하다.
 *       하루 한 줄이므로 (쪽 크기 + 1) × 7(달은 31) 줄을 읽으면 다음 쪽이 있는지까지 안다. 참여 회원 수는 묶음마다 한 번 센다(서로 다른 회원 수 — 한 주에 여러 날 투표해도 한 명).</li>
 * </ul>
 */
@Service
public class StockVoteHistoryService {

    static final int DEFAULT_SIZE = 10;
    static final int MAX_DAYS = 60;
    static final int MAX_PERIODS = 24;

    private final StockVoteStore votes;
    private final Messages messages;

    public StockVoteHistoryService(StockVoteStore votes, Messages messages) {
        this.votes = votes;
        this.messages = messages;
    }

    @Transactional(readOnly = true)
    public StockVoteHistoryView<?> history(String unit, String before, Integer size, Long userId) {
        LocalDate until = parseBefore(before);
        String u = unit == null || unit.isBlank() ? "DAY" : unit.trim().toUpperCase(java.util.Locale.ROOT);
        return switch (u) {
            case "DAY" -> days(until, clamp(size, MAX_DAYS), userId);
            case "WEEK" -> periods(until, clamp(size, MAX_PERIODS), 7, d -> d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)), d -> d.plusDays(6), userId);
            case "MONTH" -> periods(until, clamp(size, MAX_PERIODS), 31, d -> d.withDayOfMonth(1), d -> d.with(TemporalAdjusters.lastDayOfMonth()), userId);
            default -> throw ValidationException.of("unit", new MessageRef("stock.vote.history.unit.invalid"));
        };
    }

    private StockVoteHistoryView<StockVoteHistoryView.Day> days(LocalDate before, int size, Long userId) {
        List<StockVoteEntity> rows = votes.history(before, false, size + 1);
        boolean more = rows.size() > size;
        List<StockVoteEntity> page = more ? rows.subList(0, size) : rows;
        Map<Long, BallotRow> mine = mine(userId, page);
        String defaultQuestion = null;
        List<StockVoteHistoryView.Day> items = new ArrayList<>(page.size());
        for (StockVoteEntity v : page) {
            String question = v.getQuestion();
            if (question == null) {
                if (defaultQuestion == null) {
                    defaultQuestion = messages.get(new MessageRef("stock.vote.question"));
                }
                question = defaultQuestion;
            }
            int total = v.getUpCount() + v.getDownCount();
            BallotRow b = mine.get(v.getId());
            items.add(new StockVoteHistoryView.Day(v.getVoteDate().toString(), question, v.getUpCount(), v.getDownCount(),
                    total == 0 ? null : (int) Math.round(v.getUpCount() * 100.0 / total),
                    v.getActualChangePct() == null ? null : v.getActualChangePct().doubleValue(),
                    v.getResult() == null ? "PENDING" : v.getResult().name(),
                    b == null ? null : b.choice().name(), b == null ? null : b.hit()));
        }
        return new StockVoteHistoryView<>(items, more ? page.get(page.size() - 1).getVoteDate().toString() : null);
    }

    private StockVoteHistoryView<StockVoteHistoryView.Period> periods(LocalDate before, int size, int maxDaysPerPeriod, Function<LocalDate, LocalDate> start,
                                                                      Function<LocalDate, LocalDate> end, Long userId) {
        LocalDate until = before == null ? null : start.apply(before);
        int limit = (size + 1) * maxDaysPerPeriod;
        List<StockVoteEntity> rows = votes.history(until, true, limit);
        Map<LocalDate, List<StockVoteEntity>> groups = new LinkedHashMap<>();
        for (StockVoteEntity v : rows) {
            groups.computeIfAbsent(start.apply(v.getVoteDate()), k -> new ArrayList<>()).add(v);
        }
        // 하루 한 줄이라 다 읽지 못했으면(limit 를 채웠으면) 묶음이 size + 1 개 이상 — 앞의 size 개는 온전하다
        boolean more = groups.size() > size;
        Map<Long, BallotRow> mine = mine(userId, rows);
        List<StockVoteHistoryView.Period> items = new ArrayList<>(Math.min(size, groups.size()));
        for (Map.Entry<LocalDate, List<StockVoteEntity>> g : groups.entrySet()) {
            if (items.size() == size) {
                break;
            }
            LocalDate from = g.getKey();
            LocalDate to = end.apply(from);
            int judged = 0;
            int majorityHit = 0;
            int up = 0;
            int down = 0;
            int myVotes = 0;
            int myHits = 0;
            for (StockVoteEntity v : g.getValue()) {
                StockVoteChoice result = v.getResult();
                if (result == StockVoteChoice.UP || result == StockVoteChoice.DOWN) {
                    judged++;
                    if (result == StockVoteChoice.UP) {
                        up++;
                    } else {
                        down++;
                    }
                    StockVoteChoice majority = v.getUpCount() > v.getDownCount() ? StockVoteChoice.UP
                            : v.getDownCount() > v.getUpCount() ? StockVoteChoice.DOWN : null;
                    if (majority == result) {
                        majorityHit++;
                    }
                }
                BallotRow b = mine.get(v.getId());
                if (b != null) {
                    myVotes++;
                    if (Boolean.TRUE.equals(b.hit())) {
                        myHits++;
                    }
                }
            }
            items.add(new StockVoteHistoryView.Period(from.toString(), to.toString(), g.getValue().size(), judged, votes.participants(from, to), majorityHit, up,
                    down, userId == null ? null : myVotes, userId == null ? null : myHits));
        }
        return new StockVoteHistoryView<>(items, more ? items.get(items.size() - 1).from() : null);
    }

    private Map<Long, BallotRow> mine(Long userId, List<StockVoteEntity> rows) {
        if (userId == null || rows.isEmpty()) {
            return Map.of();
        }
        Map<Long, BallotRow> out = new java.util.HashMap<>();
        for (BallotRow b : votes.ballots(userId, rows.stream().map(StockVoteEntity::getId).toList())) {
            out.put(b.voteId(), b);
        }
        return out;
    }

    private static int clamp(Integer size, int max) {
        return size == null || size < 1 ? DEFAULT_SIZE : Math.min(size, max);
    }

    private static LocalDate parseBefore(String before) {
        if (before == null || before.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(before.trim());
        } catch (DateTimeParseException e) {
            throw ValidationException.of("before", new MessageRef("stock.vote.history.before.invalid"));
        }
    }
}
