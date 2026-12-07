package com.community.stock.dto.response;

import java.time.Instant;
import java.util.List;

/**
 * {@code GET /api/stock/disclosures} — 공시 소식(DART 공시검색에서 「주요」로 나눈 유가·코스닥 공시), 최근 순.
 *
 * @param configured 공시 수집이 켜져 있는가 — 한 번이라도 수집에 성공했으면 true(관리자가 DART 키를 지우면 다시 false). false 면 화면은 카드를 숨긴다(키 없는 서버에서 틀린 「공시 없음」을 막는다)
 * @param items      공시 — {@code configured} 가 false 면 늘 빈 목록
 */
public record StockDisclosureListView(boolean configured, List<Item> items) {

    /**
     * @param rcpNo    DART 접수번호(14자리 — 원문 주소 {@code https://dart.fss.or.kr/dsaf001/main.do?rcpNo=…})
     * @param at       처음 본 시각(목록이 접수 날짜만 주므로 수집 시각 — 빈 표를 처음 채울 때는 지난 공시도 그 수집 시각)
     * @param stockKey 종목 코드가 시세 항목의 코드와 같으면 그 항목 키(예: 005930 → {@code 005930-est}), 아니면 null
     * @param title    공시 이름(DART report_nm 그대로)
     * @param kind     {@code EARNINGS} 실적 · {@code ISSUE} 증자·사채 · {@code BUYBACK} 자기주식 · {@code CONTRACT} 공급계약 · {@code ETC} 그 밖의 주요사항보고
     */
    public record Item(String rcpNo, Instant at, String corpName, String stockKey, String title, String kind) {
    }
}
