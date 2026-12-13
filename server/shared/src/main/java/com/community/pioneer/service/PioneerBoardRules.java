package com.community.pioneer.service;

import com.community.board.entity.BoardEntity;
import com.community.board.service.BoardFields;
import com.community.board.service.OpsBoardPreset;
import com.community.site.service.SiteNoticeBars;

/**
 * 개척자 대상으로 켤 수 있는 게시판인가(pioneer-history-contract 규칙 2 — 일반 게시판만, 공지·운영·비밀·익명·19금은 켤 수 없다).
 */
public final class PioneerBoardRules {

    public static final String NOTICE = "NOTICE";
    public static final String OPS = "OPS";
    public static final String SECRET = "SECRET";
    public static final String ANONYMOUS = "ANONYMOUS";
    public static final String ADULT = "ADULT";
    /** 일반 게시판이 아님(핫딜·홍보·소모임) — 관리자 목록에는 일반 게시판만 나오므로 화면에는 오지 않는다 */
    public static final String KIND = "KIND";

    private PioneerBoardRules() {
    }

    /** 켤 수 없는 까닭(NOTICE · OPS · SECRET · ANONYMOUS · ADULT · KIND) — 켤 수 있으면 null */
    public static String blockReason(BoardEntity b) {
        if (!BoardFields.KIND_GENERAL.equals(b.getKind())) {
            return KIND;
        }
        if (SiteNoticeBars.NOTICE_BOARD_SLUG.equals(b.getSlug())) {
            return NOTICE;
        }
        if (OpsBoardPreset.BOARDS.stream().anyMatch(o -> o.slug().equals(b.getSlug()))) {
            return OPS;
        }
        if (b.getSecretMode() != null && !BoardFields.SECRET_OFF.equals(b.getSecretMode())) {
            return SECRET;
        }
        if (BoardFields.AUTHOR_ANONYMOUS.equals(b.getAuthorMode())) {
            return ANONYMOUS;
        }
        if (b.isAdultOnly()) {
            return ADULT;
        }
        return null;
    }

    /** 지금 줄을 세우는 게시판인가 — 켜져 있고(활성) 켤 수 있는 게시판 */
    public static boolean queues(BoardEntity b) {
        return b.isActive() && b.isPioneerEnabled() && blockReason(b) == null;
    }
}
