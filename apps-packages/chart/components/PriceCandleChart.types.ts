/**
 * `PriceCandleChart` 의 계약 타입 — 앱은 `#layers/chart/components/PriceCandleChart.types` 로 import 한다.
 * 레이어는 앱의 i18n 키·숫자 규칙을 모르므로, 화면 문구는 앱이 번역한 글자(`PriceCandleLabels`)로, 숫자·날짜 글자는 앱의 함수(`PriceCandleFormat`)로 넘긴다.
 */

/** 봉 하나(오래된 차례) — `t` 는 칸 키(날짜 등). 거래량이 없는 항목은 `vol: null`(모든 봉이 null 이면 거래량 막대 칸을 그리지 않는다) */
export interface PriceCandlePoint {
    t: string;
    o: number;
    h: number;
    l: number;
    c: number;
    vol: number | null;
}

/** 앱이 번역해 넘기는 문구 묶음 */
export interface PriceCandleLabels {
    /** 차트 상자(`role="img"`)의 요약 `aria-label` */
    summary: string;
    /** 숨긴 표 제목 */
    tableCaption: string;
    /** 숨긴 표·툴팁 머리 — 날짜 · 시가 · 고가 · 저가 · 종가 · 등락률 · 거래량 */
    date: string;
    open: string;
    high: string;
    low: string;
    close: string;
    change: string;
    volume: string;
    /** 이동평균선 범례 — 5 · 20칸 */
    ma5: string;
    ma20: string;
}

/** 앱이 넘기는 글자 함수 — 빠진 것은 레이어 기본(쉼표 숫자 · 칸 키 그대로) */
export interface PriceCandleFormat {
    /** 툴팁·숨긴 표·오른쪽 축의 값 */
    value: (v: number) => string;
    /** 툴팁·숨긴 표의 거래량 */
    volume: (v: number) => string;
    /** 툴팁의 등락률(% 숫자, 부호 포함 — 예: 1.23) */
    pct: (v: number) => string;
    /** 툴팁·숨긴 표의 칸 */
    date: (t: string) => string;
    /** x 축의 짧은 칸 */
    shortDate: (t: string) => string;
}
