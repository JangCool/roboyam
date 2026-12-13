package com.community.history.service;

import com.community.audit.dto.AuditActions;
import com.community.audit.dto.AuditEvent;
import com.community.audit.entity.AuditResult;
import com.community.audit.service.AuditLogService;
import com.community.board.entity.BoardEntity;
import com.community.board.repository.master.BoardRepository;
import com.community.history.dto.HistoryItemView;
import com.community.history.dto.HistoryPageView;
import com.community.history.dto.request.AdminHistoryCorrectionRequest;
import com.community.history.dto.request.AdminHistoryCreateRequest;
import com.community.history.dto.request.AdminHistoryHiddenRequest;
import com.community.history.entity.HistoryCorrectionEntity;
import com.community.history.entity.HistoryEntryEntity;
import com.community.history.exception.HistoryException;
import com.community.history.repository.master.HistoryCorrectionRepository;
import com.community.history.repository.master.HistoryEntryRepository;
import com.community.permission.dto.AdminActor;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import com.community.zconfiguration.message.MessageRef;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자 역사관(pioneer-history-contract 「API — admin」) — 목록(숨긴 기록 포함) · 운영 기록(OPS) 남기기 · 정정 덧붙이기 · 숨김. 기록은 지우지 않는다(실록 원칙).
 */
@Service
public class AdminHistoryService {

    static final int TITLE_MAX = 120;
    static final int CORRECTION_MIN = 2;
    static final int CORRECTION_MAX = 1000;
    static final int REASON_MIN = 2;
    static final int REASON_MAX = 300;

    private final HistoryReader reader;
    private final HistoryRecorder recorder;
    private final HistoryEntryRepository entries;
    private final HistoryCorrectionRepository corrections;
    private final BoardRepository boards;
    private final SnowflakeIdGenerator ids;
    private final AuditLogService audit;
    private final Clock clock;

    public AdminHistoryService(HistoryReader reader, HistoryRecorder recorder, HistoryEntryRepository entries, HistoryCorrectionRepository corrections,
                               BoardRepository boards, SnowflakeIdGenerator ids, AuditLogService audit, ObjectProvider<Clock> clocks) {
        this.reader = reader;
        this.recorder = recorder;
        this.entries = entries;
        this.corrections = corrections;
        this.boards = boards;
        this.ids = ids;
        this.audit = audit;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    /** 목록 — 숨긴 기록 포함(줄에 hidden · hiddenReason). {@code kind} 쉼표로 여러 값, {@code board} slug */
    @Transactional(readOnly = true)
    public HistoryPageView page(String kind, String board, String cursor, Integer size, String order) {
        return reader.page(kind, board, cursor, size, order, true);
    }

    /** 운영 기록 남기기 — 400 {@code fields.occurredAt|title|titleEn|boardId}. 감사 HISTORY_CREATE */
    @Transactional
    public HistoryItemView create(AdminActor actor, AdminHistoryCreateRequest body) {
        Map<String, MessageRef> errors = new LinkedHashMap<>();
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        Instant occurredAt = body == null ? null : body.occurredAt();
        if (occurredAt == null) {
            errors.put("occurredAt", new MessageRef("history.admin.occurredAt.required"));
        }
        String title = body == null || body.title() == null ? "" : body.title().strip();
        if (title.isEmpty()) {
            errors.put("title", new MessageRef("history.admin.title.required"));
        } else if (length(title) > TITLE_MAX) {
            errors.put("title", new MessageRef("history.admin.title.max", String.valueOf(TITLE_MAX)));
        }
        String titleEn = body == null || body.titleEn() == null || body.titleEn().isBlank() ? null : body.titleEn().strip();
        if (titleEn != null && length(titleEn) > TITLE_MAX) {
            errors.put("titleEn", new MessageRef("history.admin.title.max", String.valueOf(TITLE_MAX)));
        }
        BoardEntity board = null;
        if (body != null && body.boardId() != null && !body.boardId().isBlank()) {
            try {
                board = boards.findById(Long.parseLong(body.boardId().strip())).orElse(null);
            } catch (NumberFormatException ignored) {
                board = null;
            }
            if (board == null) {
                errors.put("boardId", new MessageRef("history.admin.board.invalid"));
            }
        }
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        HistoryEntryEntity e = recorder.ops(occurredAt.truncatedTo(ChronoUnit.MICROS), board, title, titleEn, actor.operatorId(), now);
        entries.flush();
        audit.record(AuditEvent.byOperator(actor.operatorId(), actor.ip(), AuditActions.HISTORY_CREATE, AuditResult.SUCCESS)
                .target("HISTORY_ENTRY", e.getId().toString()).with("title", title).with("boardId", board == null ? null : board.getId().toString()));
        return one(e);
    }

    /** 정정 덧붙이기 — 2~1000자, 400 {@code fields.body}. 감사 HISTORY_CORRECT */
    @Transactional
    public HistoryItemView correct(AdminActor actor, String idText, AdminHistoryCorrectionRequest body) {
        HistoryEntryEntity e = entries.findById(parseId(idText)).orElseThrow(HistoryException::notFound);
        String text = body == null || body.body() == null ? "" : body.body().strip();
        if (length(text) < CORRECTION_MIN || length(text) > CORRECTION_MAX) {
            throw ValidationException.of("body", new MessageRef("history.admin.correction.length", String.valueOf(CORRECTION_MIN), String.valueOf(CORRECTION_MAX)));
        }
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        corrections.persist(HistoryCorrectionEntity.create(ids.nextId(), e.getId(), text, actor.operatorId(), now));
        corrections.flush();
        audit.record(AuditEvent.byOperator(actor.operatorId(), actor.ip(), AuditActions.HISTORY_CORRECT, AuditResult.SUCCESS)
                .target("HISTORY_ENTRY", e.getId().toString()).with("length", length(text)));
        return one(e);
    }

    /** 숨기기·드러내기 — 숨길 때 사유 2~300자, 400 {@code fields.reason}. 바뀔 때만 감사 HISTORY_HIDE */
    @Transactional
    public HistoryItemView hide(AdminActor actor, String idText, AdminHistoryHiddenRequest body) {
        HistoryEntryEntity e = entries.findById(parseId(idText)).orElseThrow(HistoryException::notFound);
        if (body == null || body.hidden() == null) {
            throw ValidationException.of("hidden", new MessageRef("history.admin.hidden.required"));
        }
        boolean hidden = body.hidden();
        String reason = body.reason() == null ? "" : body.reason().strip();
        if (hidden && (length(reason) < REASON_MIN || length(reason) > REASON_MAX)) {
            throw ValidationException.of("reason", new MessageRef("history.admin.reason.length", String.valueOf(REASON_MIN), String.valueOf(REASON_MAX)));
        }
        if (e.isHidden() != hidden || (hidden && !reason.equals(e.getHiddenReason()))) {
            boolean before = e.isHidden();
            e.changeHidden(hidden, hidden ? reason : null, actor.operatorId(), clock.instant().truncatedTo(ChronoUnit.MICROS));
            entries.flush();
            AuditEvent event = AuditEvent.byOperator(actor.operatorId(), actor.ip(), AuditActions.HISTORY_HIDE, AuditResult.SUCCESS)
                    .target("HISTORY_ENTRY", e.getId().toString()).with("from", before).with("to", hidden);
            audit.record(hidden ? event.with("reason", reason) : event);
        }
        return one(e);
    }

    private HistoryItemView one(HistoryEntryEntity e) {
        List<HistoryItemView> rendered = reader.render(List.of(e), true);
        return rendered.isEmpty() ? null : rendered.get(0);
    }

    private static int length(String s) {
        return s.codePointCount(0, s.length());
    }

    private static long parseId(String text) {
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException | NullPointerException e) {
            throw HistoryException.notFound();
        }
    }
}
