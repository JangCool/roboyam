package com.community.qa.service;

import com.community.board.dto.BoardCatalogSnapshot;
import com.community.board.dto.EffectiveBoard;
import com.community.counsel.service.CounselRules;
import com.community.qa.entity.QaPostEntity;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

/**
 * 질문·답변 고정 규칙(ai-robot-lab-contract 「질문·답변」, 사용자 2026-12-12) — 공개 서버(질문 칸 · 채택 · 「해 봤더니」 · 글 목록)와 관리자 서버(실행기 · 설정)가 같이 본다.
 */
public final class QaRules {

    /** 답 목표 — 질문 등록 + 10분(공개 응답 {@code answerDueAt}) */
    public static final Duration ANSWER_DUE = Duration.ofMinutes(10);
    /** 이만큼 지나도 답하지 못하면 그만둔다(달지 않음 {@code FAILED}) */
    public static final Duration GIVE_UP = Duration.ofMinutes(60);
    /** 실행기가 새 질문을 찾는 범위(글을 쓴 뒤) — 이보다 오래된 질문은 판정하지 않는다(공개 칸은 {@code EXPIRED}) */
    public static final Duration TRIAGE_LOOKBACK = Duration.ofHours(24);
    /** 한 질문에 답을 만들어 보는 횟수 상한(실패 포함) */
    public static final int ANSWER_ATTEMPTS = 3;
    /** 처음 채택한 뒤 한 번 취소하거나 바꿀 수 있는 시간 */
    public static final Duration CHANGE_WINDOW = Duration.ofHours(24);
    /** 하루 상한 범위(V329 CHECK) */
    public static final int MEMBER_DAILY_MAX = 20;
    public static final int SITE_DAILY_MAX = 5000;

    /** 공개 상태 — 채택한 답이 있으면 해결됨 */
    public static final String SOLVED = "SOLVED";
    public static final String UNSOLVED = "UNSOLVED";

    private QaRules() {
    }

    /** 「질문·답변 쓰기」가 켜진 게시판 ID(꺼진 게시판도 — 켜짐 여부와 상관없이 질문이다. 소모임 게시판은 처음부터 false) */
    public static Set<Long> qaBoardIds(BoardCatalogSnapshot s) {
        Set<Long> out = new LinkedHashSet<>();
        for (EffectiveBoard b : s.boards()) {
            if (b.qaEnabled()) {
                out.add(b.id());
            }
        }
        return out;
    }

    /** 1차 위험 낱말 — AI 연애상담소와 같은 목록({@link CounselRules#riskWord} — 자해·폭력·불법 촬영 등). 걸리면 AI 답을 달지 않는다 */
    public static Optional<String> riskWord(String... texts) {
        return CounselRules.riskWord(texts);
    }

    /** 공개 상태 — 줄이 없거나 채택이 없으면 미해결 */
    public static String status(QaPostEntity row) {
        return row != null && row.getPickedCommentId() != null ? SOLVED : UNSOLVED;
    }

    /** 오늘(한국 날짜) 0시 */
    public static Instant startOfDay(Instant now) {
        return CounselRules.startOfDay(now);
    }

    /**
     * 지금 채택을 취소하거나 다른 답으로 바꿀 수 있는가 — 채택이 있고, 그 한 번을 아직 쓰지 않았고, 처음 채택한 뒤 {@link #CHANGE_WINDOW} 안.
     * (취소한 뒤 다시 고르는 것은 이 판정과 상관없이 된다 — 그 한 번 안의 일이다.)
     */
    public static boolean changeable(QaPostEntity row, Instant now) {
        return row != null && row.getPickedCommentId() != null && !row.isPickChanged() && row.getFirstPickedAt() != null
                && now.isBefore(row.getFirstPickedAt().plus(CHANGE_WINDOW));
    }

    /** 바꾸기·취소 마감(처음 채택 + 24시간) — 채택한 적이 없으면 null */
    public static Instant changeUntil(QaPostEntity row) {
        return row == null || row.getFirstPickedAt() == null ? null : row.getFirstPickedAt().plus(CHANGE_WINDOW);
    }
}
