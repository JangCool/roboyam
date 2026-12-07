package com.community.stock.service;

import com.community.stock.dto.response.StockEventListView;
import com.community.stock.repository.master.StockEventStore;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.message.MessageRef;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 경제 일정 읽기({@code GET /api/stock/events?from&to}) — 기본 오늘부터 30일, 범위는 최대 {@value #MAX_DAYS}일 · {@value #MAX_ROWS}줄(날짜 차례) */
@Service
@Transactional(readOnly = true)
public class StockEventQueryService {

    static final int DEFAULT_DAYS = 30;
    static final int MAX_DAYS = 92;
    static final int MAX_ROWS = 100;

    private final StockEventStore store;
    private final Clock clock;

    public StockEventQueryService(StockEventStore store, ObjectProvider<Clock> clocks) {
        this.store = store;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    public StockEventListView events(String fromText, String toText) {
        LocalDate from = fromText == null || fromText.isBlank() ? StockSessions.kstDate(clock.instant()) : date("from", fromText);
        LocalDate to = toText == null || toText.isBlank() ? from.plusDays(DEFAULT_DAYS) : date("to", toText);
        if (to.isBefore(from) || ChronoUnit.DAYS.between(from, to) > MAX_DAYS) {
            throw ValidationException.of("to", new MessageRef("stock.events.range.invalid", String.valueOf(MAX_DAYS)));
        }
        return new StockEventListView(store.between(from, to, MAX_ROWS).stream()
                .map(e -> new StockEventListView.Item(String.valueOf(e.getId()), e.getEventDate().toString(), e.getEventAt(), e.getTitle(), e.getCountry(),
                        e.getImportance().name()))
                .toList());
    }

    static LocalDate date(String field, String text) {
        try {
            return LocalDate.parse(text.strip());
        } catch (DateTimeParseException e) {
            throw ValidationException.of(field, new MessageRef("stock.events.date.invalid"));
        }
    }
}
