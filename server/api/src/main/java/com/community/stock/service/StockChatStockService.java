package com.community.stock.service;

import com.community.stock.dto.response.StockBuzzView;
import com.community.stock.dto.response.StockChatStockOptionsView;
import com.community.stock.dto.response.StockChatStockView;
import com.community.stock.entity.StockItemEntity;
import com.community.stock.repository.master.StockChatStore;
import com.community.stock.repository.master.StockChatStore.Mention;
import com.community.stock.repository.master.StockCorpStore;
import com.community.stock.repository.master.StockMarketStore;
import com.community.stock.service.StockCorpDirectory.Entry;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 채팅 종목(사용자 2026-12-08 「/」 종목 고르기) — 후보 찾기 · 보낼 때 종목 키 검사 · 화제 종목.
 * 고를 수 있는 것 = 켜진 시세 항목({@code stock_items}) + 상장 중인 국내 상장사({@code stock_corps}, 키 {@code kr:종목코드}). 시세 항목에 같은 국내 종목코드가 있으면
 * 그 상장사는 빼서(예: 삼성전자는 시세 항목 {@code 005930-est} 만) 한 종목이 두 키로 갈리지 않게 한다.
 */
@Service
public class StockChatStockService {

    static final int OPTIONS_MAX = 12;
    static final int QUERY_MAX = 20;
    static final int BUZZ_MAX = 10;
    static final Duration BUZZ_WINDOW = Duration.ofHours(24);
    /** 화제 종목 후보를 넉넉히 읽는다(이름을 찾지 못한 키 — 꺼진 항목 — 를 빼고도 10개가 되게) */
    static final int BUZZ_READ = 30;
    private static final String KR = "KR";

    /** 찾기용 시세 항목 한 줄(시세 목록 차례로 넘긴다) */
    record Quoted(String key, String name, String nameEn, String code, String market) {

        static Quoted of(StockItemEntity i) {
            return new Quoted(i.getItemKey(), i.getName(), i.getNameEn(), i.getCode(), i.getMarket());
        }

        /** 국내 6자리 종목코드(아니면 null) — 같은 코드의 상장사를 뺄 때 */
        String krCode() {
            return KR.equals(market) && code != null && code.matches("\\d{6}") ? code : null;
        }
    }

    private final StockMarketStore market;
    private final StockCorpStore corps;
    private final StockCorpDirectory directory;
    private final StockChatStore chat;
    private final StockChatViews views;
    private final Clock clock;

    public StockChatStockService(StockMarketStore market, StockCorpStore corps, StockCorpDirectory directory, StockChatStore chat, StockChatViews views,
                                 ObjectProvider<Clock> clocks) {
        this.market = market;
        this.corps = corps;
        this.directory = directory;
        this.chat = chat;
        this.views = views;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    /** 「/」 후보 — 글자는 앞뒤 공백을 지우고 {@value #QUERY_MAX}자까지. 비면 시세 항목만 */
    @Transactional(readOnly = true)
    public StockChatStockOptionsView search(String q) {
        String query = normalize(q);
        List<Quoted> quoted = quoted();
        List<Entry> listed = query.isEmpty() ? List.of() : directory.listed();
        return new StockChatStockOptionsView(rank(query, quoted, listed, OPTIONS_MAX));
    }

    /** 보낼 수 있는 종목 키인가 — 켜진 시세 항목 키 또는 상장 중인 상장사 키(시세 항목과 같은 국내 코드는 아니다) */
    @Transactional(readOnly = true)
    public boolean selectable(String key) {
        String code = StockCorpDirectory.code(key);
        if (code != null) {
            return corps.isListed(code) && quoted().stream().noneMatch(i -> code.equals(i.krCode()));
        }
        return quoted().stream().anyMatch(i -> i.key().equals(key));
    }

    /** 화제 종목 — 최근 24시간 가려지지 않은 메시지의 종목 태그 수 상위 {@value #BUZZ_MAX}개(가짜 값 없음 — 등락은 시세 항목의 지금 값, 상장사는 null) */
    @Transactional(readOnly = true)
    public StockBuzzView buzz() {
        List<Mention> mentions = chat.mentionsSince(clock.instant().minus(BUZZ_WINDOW), BUZZ_READ);
        Map<String, StockChatStockView> stocks = views.stocks(mentions.stream().map(Mention::stockKey).toList());
        List<StockBuzzView.Item> items = new ArrayList<>();
        for (Mention m : mentions) {
            StockChatStockView s = stocks.get(m.stockKey());
            if (s == null) {
                continue;
            }
            items.add(new StockBuzzView.Item(s.key(), s.name(), s.nameEn(), m.mentions() == null ? 0 : m.mentions(), s.changePct(), s.quoted()));
            if (items.size() >= BUZZ_MAX) {
                break;
            }
        }
        return new StockBuzzView(items);
    }

    /** 켜진 시세 항목 — 시세 목록 차례(묶음 차례 → 묶음 안 차례) */
    private List<Quoted> quoted() {
        return market.items(true).stream()
                .sorted(Comparator.comparingInt((StockItemEntity i) -> StockBoardService.rank(i.getGroupKey())).thenComparingInt(StockItemEntity::getSortOrder))
                .map(Quoted::of).toList();
    }

    static String normalize(String q) {
        if (q == null) {
            return "";
        }
        String s = q.strip();
        return s.length() <= QUERY_MAX ? s : s.substring(0, QUERY_MAX).strip();
    }

    /**
     * 후보 차례 — 시세 항목(이름·영문명·코드가 글자 포함, 대소문자 무시 · 시세 목록 차례) → 상장사(이름이 글자로 시작 → 이름에 글자 포함 → 종목코드가 글자로 시작,
     * 묶음 안은 이름 짧은 차례 → 이름 → 종목코드). 시세 항목과 같은 국내 코드의 상장사는 뺀다. 글자가 비면 시세 항목 전부(최대 {@code limit}).
     */
    static List<StockChatStockOptionsView.Item> rank(String q, List<Quoted> quoted, List<Entry> listed, int limit) {
        List<StockChatStockOptionsView.Item> out = new ArrayList<>();
        String lower = q.toLowerCase(Locale.ROOT);
        for (Quoted i : quoted) {
            if (out.size() >= limit) {
                return out;
            }
            if (q.isEmpty() || contains(i.name(), lower) || contains(i.nameEn(), lower) || contains(i.code(), lower)) {
                out.add(new StockChatStockOptionsView.Item(i.key(), i.name(), i.nameEn(), i.code(), true));
            }
        }
        if (q.isEmpty() || out.size() >= limit) {
            return out;
        }
        Set<String> taken = quoted.stream().map(Quoted::krCode).filter(c -> c != null).collect(Collectors.toSet());
        record Hit(int bucket, Entry entry) {
        }
        List<Hit> hits = new ArrayList<>();
        for (Entry e : listed) {
            if (taken.contains(e.stockCode())) {
                continue;
            }
            int bucket = e.lower().startsWith(lower) ? 0 : e.lower().contains(lower) ? 1 : e.stockCode().startsWith(q) ? 2 : -1;
            if (bucket >= 0) {
                hits.add(new Hit(bucket, e));
            }
        }
        hits.sort(Comparator.comparingInt(Hit::bucket).thenComparingInt((Hit h) -> h.entry().name().length()).thenComparing(h -> h.entry().name())
                .thenComparing(h -> h.entry().stockCode()));
        for (Hit h : hits) {
            if (out.size() >= limit) {
                break;
            }
            Entry e = h.entry();
            out.add(new StockChatStockOptionsView.Item(StockCorpDirectory.key(e.stockCode()), e.name(), e.nameEn(), e.stockCode(), false));
        }
        return out;
    }

    private static boolean contains(String value, String lower) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(lower);
    }
}
