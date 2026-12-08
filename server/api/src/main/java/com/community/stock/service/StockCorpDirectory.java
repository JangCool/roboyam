package com.community.stock.service;

import com.community.stock.repository.master.StockCorpStore;
import com.community.stock.repository.master.StockCorpStore.CorpName;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * 국내 상장사 목록 메모리 보관(채팅 「/」 종목 고르기) — {@code stock_corps} 의 상장 줄(약 2,700)을 {@link #TTL} 동안 서버 메모리에 두고 찾기는 메모리에서 한다
 * (공개 사이트 서버 2~3대 전제 — 서버마다 따로 읽는다. 목록은 하루 한 번 배치가 바꾸므로 10분 늦어도 된다).
 * 채팅 종목 키는 상장사면 {@value #PREFIX} + 종목코드 6자리다(시세 항목 키와 겹치지 않는다).
 */
@Component
public class StockCorpDirectory {

    public static final String PREFIX = "kr:";
    static final Duration TTL = Duration.ofMinutes(10);

    /** 찾기용 한 줄 — {@code lower} = 소문자 이름(영문 섞인 이름의 대소문자 무시) */
    public record Entry(String stockCode, String name, String nameEn, String lower) {

        public static Entry of(CorpName c) {
            return new Entry(c.stockCode(), c.name(), c.nameEn(), c.name().toLowerCase(Locale.ROOT));
        }
    }

    private record Snapshot(Instant loadedAt, List<Entry> entries) {
    }

    private final StockCorpStore store;
    private final Clock clock;
    private volatile Snapshot snapshot;

    public StockCorpDirectory(StockCorpStore store, ObjectProvider<Clock> clocks) {
        this.store = store;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    /** 상장 중인 회사(메모리 — {@link #TTL} 지나면 다시 읽는다) */
    public List<Entry> listed() {
        Instant now = clock.instant();
        Snapshot s = snapshot;
        if (s != null && s.loadedAt().plus(TTL).isAfter(now)) {
            return s.entries();
        }
        synchronized (this) {
            s = snapshot;
            if (s == null || !s.loadedAt().plus(TTL).isAfter(now)) {
                s = new Snapshot(now, store.listed().stream().map(Entry::of).toList());
                snapshot = s;
            }
            return s.entries();
        }
    }

    /** 상장사 키의 종목코드 — 상장사 키 꼴({@value #PREFIX} + 6자리)이 아니면 null */
    public static String code(String key) {
        if (key == null || !key.startsWith(PREFIX)) {
            return null;
        }
        String code = key.substring(PREFIX.length());
        return code.matches("\\d{6}") ? code : null;
    }

    /** 종목코드 → 상장사 키 */
    public static String key(String stockCode) {
        return PREFIX + stockCode;
    }
}
