package com.community.history.service;

import com.community.board.entity.BoardEntity;
import com.community.board.repository.master.BoardRepository;
import com.community.board.service.BoardFields;
import com.community.history.entity.HistoryEntryBoardEntity;
import com.community.history.entity.HistoryEntryEntity;
import com.community.history.entity.HistoryKind;
import com.community.history.repository.master.HistoryEntryBoardRepository;
import com.community.history.repository.master.HistoryEntryRepository;
import com.community.history.repository.master.HistoryQueries;
import com.community.pioneer.entity.PioneerEntryEntity;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import com.community.zconfiguration.time.ServiceTime;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 역사관 자동 기록(pioneer-history-contract 「아이로빗 역사관」) — 개척자 확정·이어받음·사망은 그 순간(줄 트랜잭션 안), 첫 글·이정표는 배치, 게시판 열림은 게시판 만들 때. 문장에는 회원 이름을
 * 넣지 않고 회원은 {@code data.members}(userId·rank·first·사망이면 nickname)로 둔다. 한 번만 남길 기록은 {@code milestone_key} 로 막는다. 모두 부르는 쪽 트랜잭션 안(MANDATORY).
 */
@Service
public class HistoryRecorder {

    static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final HistoryEntryRepository entries;
    private final HistoryEntryBoardRepository links;
    private final BoardRepository boards;
    private final SnowflakeIdGenerator ids;
    private final HistoryQueries queries;

    public HistoryRecorder(HistoryEntryRepository entries, HistoryEntryBoardRepository links, BoardRepository boards, SnowflakeIdGenerator ids,
                           HistoryQueries queries) {
        this.entries = entries;
        this.links = links;
        this.boards = boards;
        this.ids = ids;
        this.queries = queries;
    }

    /** 그 열쇠의 기록 */
    public Optional<HistoryEntryEntity> byKey(String key) {
        return queries.byKey(key);
    }

    /**
     * 게시판이 열렸다 — 소모임 게시판은 남기지 않는다. 같은 날(한국 시간) 이미 열림 기록이 있으면 그 줄에 게시판을 더해 문장을 새로 쓰고, 없으면 새 줄(열쇠 {@code board-open:YYYY-MM-DD}).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void boardOpened(BoardEntity board, Instant now) {
        if (BoardFields.KIND_GROUP.equals(board.getKind())) {
            return;
        }
        Instant at = board.getCreatedAt() == null ? now : board.getCreatedAt();
        String key = "board-open:" + LocalDate.ofInstant(at, ServiceTime.ZONE);
        Optional<HistoryEntryEntity> found = byKey(key);
        if (found.isEmpty()) {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("boardIds", List.of(board.getId().toString()));
            HistoryEntryEntity e = HistoryEntryEntity.create(ids.nextId(), HistoryKind.BOARD_OPEN, at, board.getId(), board.getName(),
                    "「" + board.getName() + "」 게시판이 열렸어요", "The \"" + nameEn(board) + "\" board opened", write(data), key, null, now);
            entries.persist(e);
            links.persist(HistoryEntryBoardEntity.of(e.getId(), board.getId()));
            return;
        }
        HistoryEntryEntity e = found.get();
        List<Long> boardIds = new ArrayList<>(boardIds(e));
        if (boardIds.contains(board.getId())) {
            return;
        }
        boardIds.add(board.getId());
        Map<Long, BoardEntity> byId = boards.findAllById(boardIds).stream().collect(Collectors.toMap(BoardEntity::getId, Function.identity()));
        List<String> names = new ArrayList<>();
        List<String> namesEn = new ArrayList<>();
        for (Long id : boardIds) {
            BoardEntity b = byId.get(id);
            names.add(b == null ? "?" : b.getName());
            namesEn.add(b == null ? "?" : nameEn(b));
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("boardIds", boardIds.stream().map(String::valueOf).toList());
        e.regroup("게시판 " + boardIds.size() + "곳이 열렸어요: " + String.join(" · ", names), boardIds.size() + " boards opened: " + String.join(" · ", namesEn), write(data));
        entries.update(e);
        links.persist(HistoryEntryBoardEntity.of(e.getId(), board.getId()));
    }

    /** 개척자 확정 · 이어받음 · 전설이 됨 — 그 줄의 자리(지금 순위)로 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void pioneer(HistoryKind kind, PioneerEntryEntity entry, String boardName, Instant at) {
        int rank = entry.getRank() == null ? 0 : entry.getRank();
        Map<String, Object> member = new LinkedHashMap<>();
        member.put("userId", entry.getUserId().toString());
        member.put("rank", rank);
        member.put("first", rank == 1);
        if (kind == HistoryKind.PIONEER_DEAD && entry.getNicknameSnapshot() != null) {
            member.put("nickname", entry.getNicknameSnapshot());
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("members", List.of(member));
        data.put("postId", entry.getPostId().toString());
        data.put("entryId", entry.getId().toString());
        String name = boardName == null ? entry.getBoardNameSnapshot() : boardName;
        String[] text = switch (kind) {
            case PIONEER_CONFIRMED -> new String[] {"「" + name + "」 게시판의 " + rank + "번째 개척자가 정해졌어요", "Pioneer #" + rank + " of \"" + name + "\" was confirmed"};
            case PIONEER_PASSED -> new String[] {"「" + name + "」 게시판의 " + rank + "번째 개척자 자리를 이어받았어요", "Pioneer seat #" + rank + " of \"" + name + "\" was passed on"};
            case PIONEER_DEAD -> new String[] {"「" + name + "」 게시판의 " + rank + "번째 개척자가 전설이 되었어요 — 개척하다 장렬히 승천했어요",
                    "Pioneer #" + rank + " of \"" + name + "\" became a legend — ascended gloriously while pioneering"};
            default -> throw new IllegalArgumentException("개척자 기록이 아니다: " + kind);
        };
        HistoryEntryEntity e = HistoryEntryEntity.create(ids.nextId(), kind, at, entry.getBoardId(), name, text[0], text[1], write(data), null, null, at);
        entries.persist(e);
        links.persist(HistoryEntryBoardEntity.of(e.getId(), entry.getBoardId()));
    }

    /** 게시판 첫 글 — 열쇠 {@code first-post:{boardId}}, 이미 있으면 남기지 않는다. 글쓴이가 없으면(비회원·익명) 회원 없이 */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean firstPost(long boardId, String boardName, long postId, String postTitle, Long authorId, Instant at, Instant now) {
        String key = "first-post:" + boardId;
        if (byKey(key).isPresent()) {
            return false;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        if (authorId != null) {
            Map<String, Object> member = new LinkedHashMap<>();
            member.put("userId", authorId.toString());
            data.put("members", List.of(member));
        }
        data.put("postId", Long.toString(postId));
        data.put("postTitle", postTitle);
        HistoryEntryEntity e = HistoryEntryEntity.create(ids.nextId(), HistoryKind.FIRST_POST, at, boardId, boardName, "「" + boardName + "」 게시판에 첫 글이 올라왔어요",
                "The first post went up on \"" + boardName + "\"", write(data), key, null, now);
        entries.persist(e);
        links.persist(HistoryEntryBoardEntity.of(e.getId(), boardId));
        return true;
    }

    /** 이정표 — 열쇠 {@code milestone:<키>}, 이미 있으면 남기지 않는다 */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean milestone(String key, Instant at, String title, String titleEn, Instant now) {
        String full = "milestone:" + key;
        if (byKey(full).isPresent()) {
            return false;
        }
        entries.persist(HistoryEntryEntity.create(ids.nextId(), HistoryKind.MILESTONE, at, null, null, title, titleEn, "{}", full, null, now));
        return true;
    }

    /** 운영자가 직접 남기는 기록(OPS) — 게시판을 고르면 그 게시판 연혁에도 걸린다. 감사는 부르는 쪽 */
    @Transactional(propagation = Propagation.MANDATORY)
    public HistoryEntryEntity ops(Instant occurredAt, BoardEntity board, String title, String titleEn, long operatorId, Instant now) {
        HistoryEntryEntity e = HistoryEntryEntity.create(ids.nextId(), HistoryKind.OPS, occurredAt, board == null ? null : board.getId(), board == null ? null : board.getName(),
                title, titleEn, "{}", null, operatorId, now);
        entries.persist(e);
        if (board != null) {
            links.persist(HistoryEntryBoardEntity.of(e.getId(), board.getId()));
        }
        return e;
    }

    /** 기록의 게시판 ID 목록(data.boardIds — 없으면 대표 게시판) */
    static List<Long> boardIds(HistoryEntryEntity e) {
        List<Long> out = new ArrayList<>();
        JsonNode node = read(e.getData()).get("boardIds");
        if (node != null && node.isArray()) {
            for (JsonNode x : node) {
                try {
                    out.add(Long.parseLong(x.asString()));
                } catch (NumberFormatException ignored) {
                    // 깨진 값은 건너뛴다
                }
            }
        }
        if (out.isEmpty() && e.getBoardId() != null) {
            out.add(e.getBoardId());
        }
        return out;
    }

    static JsonNode read(String data) {
        if (data == null || data.isBlank()) {
            return MAPPER.createObjectNode();
        }
        return MAPPER.readTree(data);
    }

    static String write(Map<String, Object> data) {
        return MAPPER.writeValueAsString(data);
    }

    private static String nameEn(BoardEntity b) {
        return b.getNameEn() == null || b.getNameEn().isBlank() ? b.getName() : b.getNameEn();
    }
}
