/**
 * `SessionLineChart` 의 계약 타입 — 앱은 `#layers/chart/components/SessionLineChart.types` 로 import 한다.
 * 레이어는 앱의 i18n 키·숫자 규칙을 모르므로, 화면 문구는 앱이 번역한 글자(`SessionLineLabels`)로, 숫자·시각 글자는 앱의 함수(`SessionLineFormat`)로 넘긴다.
 */

/** 흐름 한 점(오래된 차례) — `t` 는 칸 키(시각 ISO 등) */
export interface SessionLinePoint {
    t: string;
    v: number;
}

/** 가로 기준선 — `tone` 은 색(`up` 오름 색 · `down` 내림 색 · `base` 흐린 글자색, 기준값) */
export interface SessionLineLevel {
    value: number;
    /** 선 오른쪽 끝 이름(짧게) */
    label: string;
    tone: 'up' | 'down' | 'base';
}

/** 앱이 번역해 넘기는 문구 묶음 */
export interface SessionLineLabels {
    /** 차트 상자(`role="img"`)의 요약 `aria-label` */
    summary: string;
    /** 숨긴 표 제목 · 머리(시각 · 값) */
    tableCaption: string;
    time: string;
    value: string;
}

/** 앱이 넘기는 글자 함수 — 빠진 것은 레이어 기본(쉼표 숫자 · 칸 키 그대로) */
export interface SessionLineFormat {
    /** 툴팁·숨긴 표·오른쪽 축의 값 */
    value: (v: number) => string;
    /** 툴팁·숨긴 표의 칸 */
    time: (t: string) => string;
    /** x 축의 짧은 칸 */
    shortTime: (t: string) => string;
}
