package com.community.stock.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.community.stock.dto.response.StockChatStockOptionsView.Item;
import com.community.stock.repository.master.StockCorpStore.CorpName;
import com.community.stock.service.StockChatStockService.Quoted;
import com.community.stock.service.StockCorpDirectory.Entry;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 채팅 「/」 종목 후보 차례({@link StockChatStockService#rank}) — 시세 항목 먼저(이름·영문명·코드 포함, 대소문자 무시) → 상장사(이름 시작 → 이름 포함 → 종목코드 시작,
 * 묶음 안은 이름 짧은 차례) · 시세 항목과 같은 국내 코드의 상장사는 뺀다 · 최대 개수 · 빈 글자는 시세 항목만 · 상장사 키 꼴.
 */
class StockChatStockServiceRankTest {

    private static final List<Quoted> QUOTED = List.of(
            new Quoted("k200-est", "코스피200", "KOSPI 200", "KPI200", "KR"),
            new Quoted("005930-est", "삼성전자", "Samsung Electronics", "005930", "KR"),
            new Quoted("nvda-est", "엔비디아", "NVIDIA", "NVDA", "US"),
            new Quoted("btc", "비트코인", "Bitcoin", "BTC", "KR"));

    private static Entry corp(String code, String name) {
        return Entry.of(new CorpName(code, name, null));
    }

    private static final List<Entry> LISTED = List.of(
            corp("005930", "삼성전자"),
            corp("028260", "삼성물산"),
            corp("006400", "삼성SDI"),
            corp("207940", "삼성바이오로직스"),
            corp("032830", "삼성생명"),
            corp("000810", "삼성화재해상보험"),
            corp("009150", "삼성전기"),
            corp("010140", "삼성중공업"),
            corp("016360", "삼성증권"),
            corp("029780", "삼성카드"),
            corp("000660", "SK하이닉스"),
            corp("012450", "한화에어로스페이스"),
            corp("088350", "한화생명"),
            corp("001230", "동국홀딩스"),
            corp("123456", "에이삼성"));

    @Test
    void 빈_글자면_시세_항목만_시세_목록_차례() {
        assertThat(StockChatStockService.rank("", QUOTED, LISTED, 12)).extracting(Item::key).containsExactly("k200-est", "005930-est", "nvda-est", "btc");
        assertThat(StockChatStockService.rank("", QUOTED, LISTED, 2)).extracting(Item::key).containsExactly("k200-est", "005930-est");
    }

    @Test
    void 시세_항목_먼저_그다음_상장사_이름_시작_포함_차례_같은_코드는_뺀다() {
        List<Item> items = StockChatStockService.rank("삼성", QUOTED, LISTED, 12);
        assertThat(items.get(0).key()).isEqualTo("005930-est");
        assertThat(items.get(0).quoted()).isTrue();
        assertThat(items).extracting(Item::key).doesNotContain("kr:005930");
        // 이름이 「삼성」으로 시작하는 줄(이름 짧은 차례 → 이름) 다음에 「삼성」을 포함하는 줄
        assertThat(items).extracting(Item::name).containsExactly("삼성전자", "삼성물산", "삼성생명", "삼성전기", "삼성증권", "삼성카드", "삼성SDI", "삼성중공업",
                "삼성바이오로직스", "삼성화재해상보험", "에이삼성");
        assertThat(items.get(1).key()).isEqualTo("kr:028260");
        assertThat(items.get(1).code()).isEqualTo("028260");
        assertThat(items.get(1).quoted()).isFalse();
    }

    @Test
    void 최대_개수까지만() {
        List<Entry> many = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            many.add(corp(String.format("1%05d", i), "가나" + i));
        }
        assertThat(StockChatStockService.rank("가나", QUOTED, many, 12)).hasSize(12);
    }

    @Test
    void 영문명_코드_대소문자_무시와_종목코드_시작() {
        assertThat(StockChatStockService.rank("nvidia", QUOTED, LISTED, 12)).extracting(Item::key).containsExactly("nvda-est");
        assertThat(StockChatStockService.rank("btc", QUOTED, LISTED, 12)).extracting(Item::key).containsExactly("btc");
        assertThat(StockChatStockService.rank("sk", QUOTED, LISTED, 12)).extracting(Item::key).containsExactly("kr:000660");
        // 종목코드 시작은 이름 묶음 뒤 — 시세 항목 코드(005930)는 시세 항목 포함으로 먼저
        assertThat(StockChatStockService.rank("0091", QUOTED, LISTED, 12)).extracting(Item::key).containsExactly("kr:009150");
        assertThat(StockChatStockService.rank("00593", QUOTED, LISTED, 12)).extracting(Item::key).containsExactly("005930-est");
        assertThat(StockChatStockService.rank("한화", QUOTED, LISTED, 12)).extracting(Item::name).containsExactly("한화생명", "한화에어로스페이스");
        assertThat(StockChatStockService.rank("없는회사", QUOTED, LISTED, 12)).isEmpty();
    }

    @Test
    void 글자는_앞뒤_공백을_지우고_20자까지() {
        assertThat(StockChatStockService.normalize(null)).isEmpty();
        assertThat(StockChatStockService.normalize("  삼성 ")).isEqualTo("삼성");
        assertThat(StockChatStockService.normalize("가".repeat(30))).hasSize(20);
    }

    @Test
    void 상장사_키_꼴() {
        assertThat(StockCorpDirectory.code("kr:005930")).isEqualTo("005930");
        assertThat(StockCorpDirectory.code("kr:5930")).isNull();
        assertThat(StockCorpDirectory.code("kr:00593a")).isNull();
        assertThat(StockCorpDirectory.code("005930-est")).isNull();
        assertThat(StockCorpDirectory.code(null)).isNull();
        assertThat(StockCorpDirectory.key("000660")).isEqualTo("kr:000660");
    }
}
