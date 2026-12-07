package com.community.stock.service;

import java.util.List;

/**
 * 공시 「주요」 기준과 종류 — 공시 이름({@code report_nm})으로, 위에서부터 먼저 맞는 것(stock-page-contract 「공시 소식」).
 *
 * <ol>
 *   <li>이름이 대괄호로 시작하면 제외 — {@code [기재정정]}·{@code [첨부정정]}·{@code [첨부추가]}·{@code [변경등록]} 같은 정정 소음</li>
 *   <li>{@code EARNINGS} — 영업(잠정)실적 · 매출액또는손익구조 · 사업보고서 · 반기보고서 · 분기보고서</li>
 *   <li>{@code ISSUE} — 유상증자 · 무상증자 · 전환사채 · 신주인수권부사채 · 교환사채</li>
 *   <li>{@code BUYBACK} — 자기주식</li>
 *   <li>{@code CONTRACT} — 단일판매 · 공급계약</li>
 *   <li>{@code ETC} — 위에 안 걸린 것 중 공시 유형이 B(주요사항보고)인 것만</li>
 *   <li>나머지는 저장하지 않는다(null)</li>
 * </ol>
 */
public final class StockDisclosureKinds {

    public static final String EARNINGS = "EARNINGS";
    public static final String ISSUE = "ISSUE";
    public static final String BUYBACK = "BUYBACK";
    public static final String CONTRACT = "CONTRACT";
    public static final String ETC = "ETC";

    /** 주요사항보고 공시 유형 */
    public static final String MAJOR_REPORT = "B";

    private record Rule(String kind, List<String> words) {
    }

    private static final List<Rule> RULES = List.of(
            new Rule(EARNINGS, List.of("영업(잠정)실적", "매출액또는손익구조", "사업보고서", "반기보고서", "분기보고서")),
            new Rule(ISSUE, List.of("유상증자", "무상증자", "전환사채", "신주인수권부사채", "교환사채")),
            new Rule(BUYBACK, List.of("자기주식")),
            new Rule(CONTRACT, List.of("단일판매", "공급계약")));

    private StockDisclosureKinds() {
    }

    /** 종류 — 저장하지 않을 공시면 null */
    public static String classify(String reportNm, String pblntfTy) {
        String name = reportNm == null ? "" : reportNm.strip();
        if (name.isEmpty() || name.startsWith("[")) {
            return null;
        }
        for (Rule r : RULES) {
            if (r.words().stream().anyMatch(name::contains)) {
                return r.kind();
            }
        }
        return MAJOR_REPORT.equals(pblntfTy) ? ETC : null;
    }
}
