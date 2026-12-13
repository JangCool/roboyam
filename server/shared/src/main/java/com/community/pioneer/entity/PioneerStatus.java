package com.community.pioneer.entity;

import java.util.EnumSet;
import java.util.Set;

/** 개척자 줄 상태(V342 {@code ck_pioneer_entries_status}) */
public enum PioneerStatus {
    /** 확정 대기 — 글 뒤 holdDays 동안 */
    PENDING,
    /** 확정 */
    CONFIRMED,
    /** 무효 — 확정 전 지움·숨김·짧음·탈퇴(다시 설 수 있다) */
    VOID,
    /** 회원이 내려놓음(그 게시판에 다시 서지 못한다) */
    STEPPED_DOWN,
    /** 운영자 박탈(사유 필수 · 되돌리지 않는다) */
    DISQUALIFIED,
    /** 전설 — 확정 자리 주인의 탈퇴(자리를 그대로 두고 닉네임 박제) */
    DEAD;

    /** 순위를 세는 살아 있는 줄 */
    public static final Set<PioneerStatus> RANKED = EnumSet.of(PENDING, CONFIRMED, DEAD);
    /** 아직 진행 중인 줄(회원이 내려놓거나 운영자가 박탈할 수 있다) */
    public static final Set<PioneerStatus> OPEN = EnumSet.of(PENDING, CONFIRMED);

    public boolean ranked() {
        return RANKED.contains(this);
    }

    public boolean open() {
        return OPEN.contains(this);
    }
}
