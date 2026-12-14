package com.community.pioneer.service;

import com.community.audit.dto.AuditActions;
import com.community.audit.dto.AuditEvent;
import com.community.audit.entity.AuditResult;
import com.community.audit.service.AuditLogService;
import com.community.board.entity.BoardEntity;
import com.community.board.repository.master.BoardRepository;
import com.community.board.service.BoardFields;
import com.community.permission.dto.AdminActor;
import com.community.pioneer.dto.PioneerMemberView;
import com.community.pioneer.dto.PioneerSettings;
import com.community.pioneer.dto.request.AdminPioneerBoardRequest;
import com.community.pioneer.dto.request.AdminPioneerDisqualifyRequest;
import com.community.pioneer.dto.request.AdminPioneerSettingsRequest;
import com.community.pioneer.dto.response.AdminPioneerBoardView;
import com.community.pioneer.dto.response.AdminPioneerEntriesView;
import com.community.pioneer.dto.response.AdminPioneerEntryView;
import com.community.pioneer.entity.PioneerEntryEntity;
import com.community.pioneer.entity.PioneerSettingEntity;
import com.community.pioneer.exception.PioneerException;
import com.community.pioneer.repository.master.PioneerQueries;
import com.community.pioneer.repository.master.PioneerQueries.BoardCounts;
import com.community.pioneer.repository.master.PioneerSettingRepository;
import com.community.post.entity.PostEntity;
import com.community.post.repository.master.PostRepository;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.message.MessageRef;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자 개척자(pioneer-history-contract 「API — admin」) — 설정 · 게시판별 대상 켜기 · 게시판 줄 보기 · 박탈. 줄 바꾸기(박탈의 이어받음·포인트 취소·알림)는 shared {@link PioneerQueueService}.
 */
@Service
public class AdminPioneerService {

    static final int REASON_MIN = 2;
    static final int REASON_MAX = 300;

    private final PioneerSettingRepository settingRows;
    private final PioneerSettingsReader settings;
    private final PioneerQueries queries;
    private final PioneerQueueService queue;
    private final PioneerMemberResolver members;
    private final BoardRepository boards;
    private final PostRepository posts;
    private final AuditLogService audit;
    private final Clock clock;

    public AdminPioneerService(PioneerSettingRepository settingRows, PioneerSettingsReader settings, PioneerQueries queries, PioneerQueueService queue,
                               PioneerMemberResolver members, BoardRepository boards, PostRepository posts, AuditLogService audit, ObjectProvider<Clock> clocks) {
        this.settingRows = settingRows;
        this.settings = settings;
        this.queries = queries;
        this.queue = queue;
        this.members = members;
        this.boards = boards;
        this.posts = posts;
        this.audit = audit;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    @Transactional(readOnly = true)
    public PioneerSettings settings() {
        return settings.current();
    }

    /** 설정 저장 — 범위 밖이면 400 {@code fields.<칸>}. 바뀐 칸만 감사 PIONEER_SETTINGS_UPDATE */
    @Transactional
    public PioneerSettings saveSettings(AdminActor actor, AdminPioneerSettingsRequest body) {
        PioneerSettingEntity row = settingRows.findById(PioneerSettingEntity.ID).orElseThrow(PioneerException::notFound);
        PioneerSettings before = PioneerSettings.of(row);
        AdminPioneerSettingsRequest b = body == null ? new AdminPioneerSettingsRequest(null, null, null, null, null, null, null, null, null, null, null) : body;
        Map<String, MessageRef> errors = new LinkedHashMap<>();
        int slots = range(errors, "slots", b.slots(), before.slots(), 1, 10);
        int holdDays = range(errors, "holdDays", b.holdDays(), before.holdDays(), 1, 60);
        int minBody = range(errors, "minBodyChars", b.minBodyChars(), before.minBodyChars(), 0, 5000);
        int perMonth = range(errors, "highlightPerMonth", b.highlightPerMonth(), before.highlightPerMonth(), 0, 31);
        int days = range(errors, "highlightDays", b.highlightDays(), before.highlightDays(), 1, 30);
        int maxBoards = range(errors, "maxBoardsPerMember", b.maxBoardsPerMember(), before.maxBoardsPerMember(), 1, 100);
        int multiplier = range(errors, "pointMultiplier", b.pointMultiplier(), before.pointMultiplier(), 1, 10);
        int minLevel = range(errors, "minLevel", b.minLevel(), before.minLevel(), 1, 1000);
        int minPosts = range(errors, "minPosts", b.minPosts(), before.minPosts(), 0, 1000);
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        boolean enabled = b.enabled() == null ? before.enabled() : b.enabled();
        Instant goLiveAt = b.goLiveAt() == null ? null : b.goLiveAt().truncatedTo(ChronoUnit.MICROS);
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        row.change(enabled, goLiveAt, slots, holdDays, minBody, perMonth, days, maxBoards, multiplier, minLevel, minPosts, actor.operatorId(), now);
        settingRows.flush();
        PioneerSettings after = PioneerSettings.of(row);
        Map<String, Object> from = new LinkedHashMap<>();
        Map<String, Object> to = new LinkedHashMap<>();
        diff(from, to, "enabled", before.enabled(), after.enabled());
        diff(from, to, "goLiveAt", before.goLiveAt(), after.goLiveAt());
        diff(from, to, "slots", before.slots(), after.slots());
        diff(from, to, "holdDays", before.holdDays(), after.holdDays());
        diff(from, to, "minBodyChars", before.minBodyChars(), after.minBodyChars());
        diff(from, to, "highlightPerMonth", before.highlightPerMonth(), after.highlightPerMonth());
        diff(from, to, "highlightDays", before.highlightDays(), after.highlightDays());
        diff(from, to, "maxBoardsPerMember", before.maxBoardsPerMember(), after.maxBoardsPerMember());
        diff(from, to, "pointMultiplier", before.pointMultiplier(), after.pointMultiplier());
        diff(from, to, "minLevel", before.minLevel(), after.minLevel());
        diff(from, to, "minPosts", before.minPosts(), after.minPosts());
        if (!to.isEmpty()) {
            audit.record(AuditEvent.byOperator(actor.operatorId(), actor.ip(), AuditActions.PIONEER_SETTINGS_UPDATE, AuditResult.SUCCESS)
                    .target("PIONEER_SETTINGS", String.valueOf(PioneerSettingEntity.ID)).with("from", from).with("to", to));
        }
        return after;
    }

    /** 일반 게시판(소모임·핫딜·홍보 제외) — 게시판 차례 */
    @Transactional(readOnly = true)
    public List<AdminPioneerBoardView> boards() {
        PioneerSettings s = settings.current();
        List<BoardEntity> rows = boards.findAll().stream().filter(b -> BoardFields.KIND_GENERAL.equals(b.getKind()))
                .sorted(Comparator.comparingInt(BoardEntity::getSortOrder).thenComparing(BoardEntity::getId)).toList();
        Map<Long, BoardCounts> counts = queries.counts(rows.stream().map(BoardEntity::getId).toList(), s.slots());
        return rows.stream().map(b -> view(b, counts.getOrDefault(b.getId(), BoardCounts.NONE))).toList();
    }

    /** 게시판 개척자 대상 켜기·끄기 — 켤 수 없는 게시판을 켜면 409 PIONEER_BOARD_NOT_ALLOWED. 끄면 새 줄만 막고 있던 줄은 그대로 */
    @Transactional
    public AdminPioneerBoardView toggleBoard(AdminActor actor, String boardIdText, AdminPioneerBoardRequest body) {
        BoardEntity b = boards.findById(parseId(boardIdText)).filter(x -> BoardFields.KIND_GENERAL.equals(x.getKind())).orElseThrow(PioneerException::boardNotFound);
        if (body == null || body.pioneerEnabled() == null) {
            throw ValidationException.of("pioneerEnabled", new MessageRef("pioneer.admin.pioneerEnabled.required"));
        }
        boolean enabled = body.pioneerEnabled();
        if (enabled && PioneerBoardRules.blockReason(b) != null) {
            throw PioneerException.boardNotAllowed();
        }
        boolean before = b.isPioneerEnabled();
        if (before != enabled) {
            b.changePioneerEnabled(enabled, actor.operatorId(), clock.instant().truncatedTo(ChronoUnit.MICROS));
            boards.flush();
            audit.record(AuditEvent.byOperator(actor.operatorId(), actor.ip(), AuditActions.PIONEER_BOARD_TOGGLE, AuditResult.SUCCESS)
                    .target("BOARD", b.getId().toString()).with("slug", b.getSlug()).with("from", before).with("to", enabled));
        }
        PioneerSettings s = settings.current();
        return view(b, queries.counts(List.of(b.getId()), s.slots()).getOrDefault(b.getId(), BoardCounts.NONE));
    }

    /** 게시판 줄 전부(대기 명단·끝난 줄·무효 포함) — 순위 있는 줄 먼저 */
    @Transactional(readOnly = true)
    public AdminPioneerEntriesView entries(String boardIdText) {
        long boardId = parseId(boardIdText);
        if (boards.findById(boardId).isEmpty() && queries.allOfBoard(boardId).isEmpty()) {
            throw PioneerException.boardNotFound();
        }
        List<PioneerEntryEntity> rows = queries.allOfBoard(boardId);
        Map<Long, PioneerMemberView> views = members.resolve(rows.stream().map(PioneerEntryEntity::getUserId).toList(), true);
        Map<Long, PostEntity> postMap = posts.findAllById(rows.stream().map(PioneerEntryEntity::getPostId).filter(Objects::nonNull).distinct().toList()).stream()
                .collect(Collectors.toMap(PostEntity::getId, Function.identity()));
        Instant now = clock.instant();
        return new AdminPioneerEntriesView(rows.stream().map(e -> {
            PostEntity p = e.getPostId() == null ? null : postMap.get(e.getPostId());
            AdminPioneerEntryView.Post post = e.getPostId() == null ? null
                    : new AdminPioneerEntryView.Post(e.getPostId().toString(), p == null ? null : p.getTitle(), p == null || p.isGoneAt(now));
            return new AdminPioneerEntryView(e.getId().toString(), e.getStatus().ranked() ? e.getRank() : null, e.getStatus().name(), e.getQueuedAt(), e.getConfirmedAt(),
                    e.getEndedAt(), e.getEndReason(), views.get(e.getUserId()), e.getNicknameSnapshot(), post);
        }).toList());
    }

    /** 박탈 — 살아 있는 줄(PENDING·CONFIRMED)만, 아니면 409 PIONEER_STATE_INVALID. 사유 2~300자. 감사 PIONEER_DISQUALIFY */
    @Transactional
    public void disqualify(AdminActor actor, String entryIdText, AdminPioneerDisqualifyRequest body) {
        long entryId = parseId(entryIdText);
        String reason = body == null || body.reason() == null ? "" : body.reason().strip();
        if (reason.codePointCount(0, reason.length()) < REASON_MIN || reason.codePointCount(0, reason.length()) > REASON_MAX) {
            throw ValidationException.of("reason", new MessageRef("pioneer.admin.reason.length", String.valueOf(REASON_MIN), String.valueOf(REASON_MAX)));
        }
        PioneerEntryEntity e = queue.disqualify(entryId, reason, actor.operatorId());
        audit.record(AuditEvent.byOperator(actor.operatorId(), actor.ip(), AuditActions.PIONEER_DISQUALIFY, AuditResult.SUCCESS)
                .target("PIONEER_ENTRY", e.getId().toString()).with("boardId", e.getBoardId().toString()).with("memberId", e.getUserId().toString())
                .with("reason", reason));
    }

    private AdminPioneerBoardView view(BoardEntity b, BoardCounts c) {
        String block = PioneerBoardRules.blockReason(b);
        return new AdminPioneerBoardView(b.getId().toString(), b.getSlug(), b.getName(), b.getNameEn(), b.getKind(), b.isPioneerEnabled(), block == null, block,
                c.holders(), c.waiting());
    }

    private static int range(Map<String, MessageRef> errors, String field, Integer value, int current, int min, int max) {
        if (value == null) {
            return current;
        }
        if (value < min || value > max) {
            errors.put(field, new MessageRef("pioneer.admin.settings.range", String.valueOf(min), String.valueOf(max)));
            return current;
        }
        return value;
    }

    private static void diff(Map<String, Object> from, Map<String, Object> to, String key, Object before, Object after) {
        if (!Objects.equals(before, after)) {
            from.put(key, before == null ? null : before.toString());
            to.put(key, after == null ? null : after.toString());
        }
    }

    static long parseId(String text) {
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException | NullPointerException e) {
            throw PioneerException.notFound();
        }
    }
}
