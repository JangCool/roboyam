package com.community.history.service;

import com.community.board.entity.BoardEntity;
import com.community.board.repository.master.BoardRepository;
import com.community.history.dto.HistoryItemView;
import com.community.history.dto.HistoryMemberView;
import com.community.history.dto.HistoryPageView;
import com.community.history.entity.HistoryCorrectionEntity;
import com.community.history.entity.HistoryEntryEntity;
import com.community.history.entity.HistoryKind;
import com.community.history.repository.master.HistoryQueries;
import com.community.pioneer.dto.PioneerBoardRef;
import com.community.pioneer.dto.PioneerMemberView;
import com.community.pioneer.service.PioneerMemberResolver;
import com.community.post.entity.PostEntity;
import com.community.post.repository.master.PostRepository;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.message.MessageRef;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

/**
 * 역사관 읽기(pioneer-history-contract 「API」) — 공개 연표(숨긴 기록 빼고)와 관리자 목록(숨긴 기록 포함 + hidden·hiddenReason)이 같은 모양을 쓴다. 회원은 읽을 때 가린다(비공개 → 「비공개 회원」,
 * 탈퇴 → 「탈퇴한 회원」, 개척자 사망 → 박제 닉네임). 지워진 글은 남긴 제목 + {@code deleted}.
 *
 * <p>커서 = {@code <occurredAt 에포크 마이크로초>:<id>}(정렬 키 그대로 — 화면은 불투명한 글자로 다룬다).
 */
@Service
public class HistoryReader {

    public static final int DEFAULT_SIZE = 30;
    public static final int MAX_SIZE = 100;

    private final HistoryQueries queries;
    private final BoardRepository boards;
    private final PostRepository posts;
    private final PioneerMemberResolver members;
    private final Clock clock;

    public HistoryReader(HistoryQueries queries, BoardRepository boards, PostRepository posts, PioneerMemberResolver members, ObjectProvider<Clock> clocks) {
        this.queries = queries;
        this.boards = boards;
        this.posts = posts;
        this.members = members;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    /**
     * 연표 한 쪽.
     *
     * @param kind  종류(쉼표로 여럿 · 묶음 별칭 PIONEER·BOARD · 비면 전체)
     * @param board 게시판 slug(없는 게시판이면 빈 목록)
     * @param order {@code asc} 면 오래된 것부터(기본 최신부터)
     * @param admin 숨긴 기록 포함 + hidden·hiddenReason 칸
     */
    @Transactional(readOnly = true)
    public HistoryPageView page(String kind, String board, String cursor, Integer size, String order, boolean admin) {
        Set<HistoryKind> kinds = HistoryKind.filter(kind).orElseThrow(() -> ValidationException.of("kind", new MessageRef("history.kind.invalid")));
        Long boardId = null;
        if (board != null && !board.isBlank()) {
            Optional<BoardEntity> b = boards.findBySlug(board.strip());
            if (b.isEmpty()) {
                return new HistoryPageView(List.of(), null);
            }
            boardId = b.get().getId();
        }
        int n = size == null ? DEFAULT_SIZE : Math.max(1, Math.min(MAX_SIZE, size));
        Instant cursorAt = null;
        Long cursorId = null;
        if (cursor != null && !cursor.isBlank()) {
            int colon = cursor.indexOf(':');
            try {
                long micros = Long.parseLong(cursor.substring(0, colon));
                cursorAt = Instant.EPOCH.plus(micros, ChronoUnit.MICROS);
                cursorId = Long.parseLong(cursor.substring(colon + 1));
            } catch (RuntimeException e) {
                throw ValidationException.of("cursor", new MessageRef("history.cursor.invalid"));
            }
        }
        boolean asc = "asc".equalsIgnoreCase(order);
        List<HistoryEntryEntity> rows = queries.page(kinds, boardId, admin, cursorAt, cursorId, n + 1, asc);
        boolean more = rows.size() > n;
        if (more) {
            rows = rows.subList(0, n);
        }
        String next = null;
        if (more) {
            HistoryEntryEntity last = rows.get(rows.size() - 1);
            next = ChronoUnit.MICROS.between(Instant.EPOCH, last.getOccurredAt()) + ":" + last.getId();
        }
        return new HistoryPageView(render(rows, admin), next);
    }

    /** 기록들을 응답 모양으로(묶어 읽기) */
    @Transactional(readOnly = true)
    public List<HistoryItemView> render(List<HistoryEntryEntity> rows, boolean admin) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Instant now = clock.instant();
        Set<Long> boardIds = new LinkedHashSet<>();
        Set<Long> postIds = new HashSet<>();
        Set<Long> userIds = new LinkedHashSet<>();
        Map<Long, JsonNode> data = new HashMap<>();
        for (HistoryEntryEntity e : rows) {
            JsonNode d = HistoryRecorder.read(e.getData());
            data.put(e.getId(), d);
            boardIds.addAll(HistoryRecorder.boardIds(e));
            if (e.getBoardId() != null) {
                boardIds.add(e.getBoardId());
            }
            Long postId = longOf(d.get("postId"));
            if (postId != null) {
                postIds.add(postId);
            }
            JsonNode ms = d.get("members");
            if (ms != null && ms.isArray()) {
                for (JsonNode m : ms) {
                    Long uid = longOf(m.get("userId"));
                    if (uid != null) {
                        userIds.add(uid);
                    }
                }
            }
        }
        Map<Long, BoardEntity> boardMap = boards.findAllById(boardIds).stream().collect(Collectors.toMap(BoardEntity::getId, Function.identity()));
        Map<Long, PostEntity> postMap = posts.findAllById(postIds).stream().collect(Collectors.toMap(PostEntity::getId, Function.identity()));
        Map<Long, PioneerMemberView> memberMap = members.resolve(userIds);
        Map<Long, List<HistoryItemView.Correction>> corrections = new HashMap<>();
        for (HistoryCorrectionEntity c : queries.corrections(rows.stream().map(HistoryEntryEntity::getId).toList())) {
            corrections.computeIfAbsent(c.getEntryId(), k -> new ArrayList<>()).add(new HistoryItemView.Correction(c.getBody(), c.getCreatedAt()));
        }
        List<HistoryItemView> out = new ArrayList<>();
        for (HistoryEntryEntity e : rows) {
            JsonNode d = data.get(e.getId());
            PioneerBoardRef board = e.getBoardId() == null ? null : boardRef(boardMap.get(e.getBoardId()), e.getBoardNameSnapshot());
            List<PioneerBoardRef> grouped = new ArrayList<>();
            for (Long id : HistoryRecorder.boardIds(e)) {
                BoardEntity b = boardMap.get(id);
                grouped.add(boardRef(b, b == null && id.equals(e.getBoardId()) ? e.getBoardNameSnapshot() : null));
            }
            List<HistoryMemberView> ms = new ArrayList<>();
            JsonNode mn = d.get("members");
            if (mn != null && mn.isArray()) {
                for (JsonNode m : mn) {
                    Long uid = longOf(m.get("userId"));
                    if (uid == null) {
                        continue;
                    }
                    PioneerMemberView view = memberMap.getOrDefault(uid, PioneerMemberView.gone(uid));
                    JsonNode nick = m.get("nickname");
                    if (e.getKind() == HistoryKind.PIONEER_DEAD && nick != null && !nick.isNull()) {
                        view = PioneerMemberView.legend(uid, nick.asString());
                    }
                    Integer rank = m.has("rank") ? m.get("rank").asInt() : null;
                    Boolean first = m.has("first") ? m.get("first").asBoolean() : null;
                    ms.add(HistoryMemberView.of(view, rank, first));
                }
            }
            HistoryItemView.Post post = null;
            Long postId = longOf(d.get("postId"));
            if (postId != null) {
                PostEntity p = postMap.get(postId);
                JsonNode t = d.get("postTitle");
                String snapshot = t == null || t.isNull() ? null : t.asString();
                post = new HistoryItemView.Post(postId.toString(), p != null ? p.getTitle() : snapshot, p == null || p.isGoneAt(now));
            }
            out.add(new HistoryItemView(e.getId().toString(), e.getKind().name(), e.getOccurredAt(), board, grouped, e.getTitle(), e.getTitleEn(), ms, post,
                    corrections.getOrDefault(e.getId(), List.of()), admin ? e.isHidden() : null, admin ? e.getHiddenReason() : null));
        }
        return out;
    }

    /** 게시판 표시 — 지워졌으면 사본 이름 + gone */
    public static PioneerBoardRef boardRef(BoardEntity b, String snapshotName) {
        if (b == null) {
            return new PioneerBoardRef(null, snapshotName, null, null, null, true);
        }
        return new PioneerBoardRef(b.getSlug(), b.getName(), b.getNameEn(), b.getListEmoji(), b.getColor(), false);
    }

    private static Long longOf(JsonNode n) {
        if (n == null || n.isNull()) {
            return null;
        }
        try {
            return n.isNumber() ? n.asLong() : Long.parseLong(n.asString());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
