package com.community.hotdeal.entity;

/**
 * 주소로 핫딜 쓰기 초안 상태(hotdeal-url-draft-contract 「상태」) — {@code GENERATING} → {@code PENDING} 또는 {@code FAILED} · {@code PENDING} → {@code PUBLISHED} 또는
 * {@code DISCARDED} · {@code FAILED} → [다시 시도] {@code GENERATING} 또는 {@code DISCARDED}.
 */
public enum HotdealUrlDraftStatus {
    /** 만드는 중 — 관리자 서버가 주소를 읽고 AI 가 쓰는 중 */
    GENERATING,
    /** 검수 대기 */
    PENDING,
    /** 게시됨 */
    PUBLISHED,
    /** 실패 */
    FAILED,
    /** 버림 */
    DISCARDED
}
