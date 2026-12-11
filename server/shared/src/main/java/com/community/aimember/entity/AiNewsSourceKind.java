package com.community.aimember.entity;

/**
 * 뉴스 출처 종류(V228) — RSS 피드 주소 · 유튜브 채널 ID · 구글 뉴스 RSS 검색어 ·
 * {@code BREAKING} 속보 RSS(V315 — 피드 주소는 RSS 와 같고, 항목은 기사가 아니라 속보 글(한국어 제목 + 한 줄 요약 + 원문 링크)이 된다 — ai-news-reporter-contract 「속보」) ·
 * {@code WORLD} 외신 속보 RSS(V322 — 미국 경제지 등 영어 피드. 속보 계정이 중요한 기사만 골라 한국어 제목 + 5줄 요약(번역) + 원문 링크로 쓴다 — 같은 계약 「외신 속보」)
 */
public enum AiNewsSourceKind {
    RSS, YOUTUBE, KEYWORD, BREAKING, WORLD;

    /** 속보 출처인가(공식 발표 속보 · 외신 속보) — 수집 배치({@code ai-news-breaking})·글 쓰기({@code AiNewsBreakingWriter})가 따로 다루고 기사 소재 고르기에서는 빠진다 */
    public boolean breaking() {
        return this == BREAKING || this == WORLD;
    }

    /** 외신 속보 출처인가 — 고르기(중요한 것만)·5줄 번역 요약으로 쓴다 */
    public boolean world() {
        return this == WORLD;
    }
}
