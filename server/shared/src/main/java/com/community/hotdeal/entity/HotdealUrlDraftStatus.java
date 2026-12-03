package com.community.hotdeal.entity;

/**
 * 주소로 핫딜 쓰기 초안 상태(hotdeal-url-draft-contract 「상태」) — {@code GENERATING} → {@code PENDING} 또는 {@code FAILED} · {@code PENDING} → {@code PUBLISHED} ·
 * {@code FAILED} → [다시 시도] {@code GENERATING}. 검수 대기·실패는 삭제(줄을 지운다)할 수 있다.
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
    /** 버림 — 더 쓰지 않는다(삭제로 바뀜, 있던 줄은 shared V297 이 지웠다). CHECK 제약(V295)에 남아 값만 둔다 */
    DISCARDED
}
