package com.community.stock.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.community.aimember.service.AiNewsFeeds;
import com.community.stock.service.StockIndexHeadlines.Kind;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 연합뉴스 증권 피드 제목 → 주식 채팅 지수 카드 종류(순수 함수 — 2026-12-16 실제 제목) */
class StockIndexHeadlinesTest {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    private static Instant kst(int hour, int minute, int second) {
        return ZonedDateTime.of(2026, 12, 16, hour, minute, second, 0, KST).toInstant();
    }

    @Test
    void 코스피_코스닥_개장_장종료_줄을_고른다() {
        assertThat(StockIndexHeadlines.classify("[코스피] 126.73p(2.53%) 내린 4,883.31(개장)", kst(9, 1, 20))).isEqualTo(Kind.KOSPI_OPEN);
        assertThat(StockIndexHeadlines.classify("[코스닥] 8.76p(1.18%) 내린 731.76(개장)", kst(9, 1, 34))).isEqualTo(Kind.KOSDAQ_OPEN);
        assertThat(StockIndexHeadlines.classify("[코스피] 29.65p(0.59%) 오른 5,039.69(장종료)", kst(15, 31, 3))).isEqualTo(Kind.KOSPI_CLOSE);
        assertThat(StockIndexHeadlines.classify("[코스닥] 8.00p(1.08%) 내린 732.52(장종료)", kst(15, 33, 22))).isEqualTo(Kind.KOSDAQ_CLOSE);
    }

    @Test
    void 뉴욕증시_마감은_한국_5시부터_10시_전까지만() {
        assertThat(StockIndexHeadlines.classify("뉴욕증시, 긴축 우려에 하락…엔비디아 고점 대비 반토막(종합)", kst(6, 10, 0))).isEqualTo(Kind.NY_CLOSE);
        assertThat(StockIndexHeadlines.classify("뉴욕증시, 추가 긴축 우려에 약세…엔비디아 52주 최저", kst(5, 0, 0))).isEqualTo(Kind.NY_CLOSE);
        assertThat(StockIndexHeadlines.classify("뉴욕증시, 추가 긴축 우려에 약세…엔비디아 52주 최저", kst(10, 0, 0))).isNull();
        assertThat(StockIndexHeadlines.classify("뉴욕증시, 추가 긴축 우려에 약세…엔비디아 52주 최저", kst(23, 40, 0))).isNull();
        assertThat(StockIndexHeadlines.classify("뉴욕증시, 엔비디아 약세에 하락 출발", kst(6, 0, 0))).as("출발 기사는 마감이 아니다").isNull();
        assertThat(StockIndexHeadlines.classify("뉴욕증시, 긴축 우려에 하락", null)).as("발행 시각이 없으면 고르지 않는다").isNull();
    }

    @Test
    void 속보와_그_밖의_제목은_고르지_않는다() {
        assertThat(StockIndexHeadlines.classify("[속보] 코스피, 2%대 하락 출발", kst(9, 0, 30))).isNull();
        assertThat(StockIndexHeadlines.classify("[외환] 원/달러 환율 5.6원 오른 1,350.0원(15:30 기준가)", kst(15, 30, 0))).isNull();
        assertThat(StockIndexHeadlines.classify("코스피, 간신히 반등해 5,000선 사수…코스닥 1% 하락(종합)", kst(15, 40, 0))).isNull();
        assertThat(StockIndexHeadlines.classify("[표] 코스피 지수선물·옵션 시세표(16일)-3", kst(16, 0, 0))).isNull();
        assertThat(StockIndexHeadlines.classify(null, kst(9, 0, 0))).isNull();
    }

    @Test
    void 색은_오름_RED_내림_BLUE_그_밖_GRAY() {
        assertThat(StockIndexHeadlines.tone("[코스피] 29.65p(0.59%) 오른 5,039.69(장종료)")).isEqualTo("RED");
        assertThat(StockIndexHeadlines.tone("[코스닥] 8.00p(1.08%) 내린 732.52(장종료)")).isEqualTo("BLUE");
        assertThat(StockIndexHeadlines.tone("뉴욕증시, 긴축 우려에 하락…엔비디아 고점 대비 반토막(종합)")).isEqualTo("BLUE");
        assertThat(StockIndexHeadlines.tone("뉴욕증시, 기술주 상승에 강세")).isEqualTo("RED");
        assertThat(StockIndexHeadlines.tone("뉴욕증시, 추가 긴축 우려에 약세…엔비디아 52주 최저")).isEqualTo("BLUE");
        assertThat(StockIndexHeadlines.tone("뉴욕증시, 엔비디아 실적 앞두고 혼조 마감")).isEqualTo("GRAY");
    }

    @Test
    void 후보는_30분_안_기사만_종류와_날짜마다_먼저_나온_것() {
        Instant now = kst(9, 20, 0);
        List<AiNewsFeeds.FeedItem> feed = List.of( // 피드 차례(최신부터)
                item("뉴욕증시, 추가 긴축 우려에 약세…엔비디아 52주 최저(종합)", "https://www.yna.co.kr/view/AKR3", kst(9, 5, 0)),
                item("[코스닥] 8.76p(1.18%) 내린 731.76(개장)", "https://www.yna.co.kr/view/AKR2", kst(9, 1, 34)),
                item("[코스피] 126.73p(2.53%) 내린 4,883.31(개장)", "https://www.yna.co.kr/view/AKR1", kst(9, 1, 20)),
                item("[속보] 코스피, 2%대 하락 출발", "https://www.yna.co.kr/view/AKR0", kst(9, 0, 30)),
                item("뉴욕증시, 긴축 우려에 하락…엔비디아 고점 대비 반토막", "https://www.yna.co.kr/view/AKR9", kst(6, 10, 0)));

        List<StockIndexFeed.Candidate> out = StockIndexFeed.candidates(feed, now);

        assertThat(out).extracting(StockIndexFeed.Candidate::kind).containsExactly(Kind.KOSPI_OPEN, Kind.KOSDAQ_OPEN, Kind.NY_CLOSE);
        assertThat(out).extracting(c -> c.item().link()).containsExactly("https://www.yna.co.kr/view/AKR1", "https://www.yna.co.kr/view/AKR2",
                "https://www.yna.co.kr/view/AKR3");
        assertThat(out).allSatisfy(c -> assertThat(c.tradeDate()).isEqualTo(LocalDate.of(2026, 12, 16)));
        assertThat(StockIndexFeed.candidates(feed, kst(9, 33, 0))).as("30분이 지난 개장 줄은 빠진다").extracting(StockIndexFeed.Candidate::kind)
                .containsExactly(Kind.NY_CLOSE);
    }

    private static AiNewsFeeds.FeedItem item(String title, String link, Instant at) {
        return new AiNewsFeeds.FeedItem(title, link, "", "연합뉴스", at);
    }
}
