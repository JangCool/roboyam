package com.community.board.service;

import com.community.board.dto.request.BoardActiveRequest;
import com.community.board.dto.request.BoardBulkActiveRequest;
import com.community.board.dto.response.BoardBulkResultView;
import com.community.board.dto.response.BoardListItemView;
import com.community.permission.dto.AdminActor;
import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.message.MessageRef;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 게시판 일괄 켜기·끄기 — 트랜잭션 없이 게시판마다 {@link BoardService#setActive} 를 그대로 부른다(프록시를 거치므로 게시판마다 따로 커밋).
 * 한 개 켜고 끄기와 같은 잠금·검사·감사(BOARD_ACTIVE, 바뀐 때만)·공개 캐시 비우기를 거친다 — 일괄이 서버 규칙을 건너뛰지 않는다.
 * 하나가 실패해도(그사이 지워진 게시판 등) 나머지는 처리하고 실패 까닭을 돌려준다(게시글 일괄 {@code /api/admin/posts/bulk} 와 같은 관례).
 */
@Service
public class BoardBulkService {

    private static final Logger log = LoggerFactory.getLogger(BoardBulkService.class);

    /** 한 번에 고를 수 있는 수 */
    static final int BULK_MAX = 100;

    private final BoardService boards;

    public BoardBulkService(BoardService boards) {
        this.boards = boards;
    }

    public BoardBulkResultView setActive(AdminActor actor, BoardBulkActiveRequest body) {
        Map<String, MessageRef> invalid = new LinkedHashMap<>();
        Set<String> wanted = new LinkedHashSet<>();
        if (body != null && body.ids() != null) {
            body.ids().stream().filter(Objects::nonNull).map(String::strip).filter(s -> !s.isEmpty()).forEach(wanted::add);
        }
        if (wanted.isEmpty() || wanted.size() > BULK_MAX) {
            invalid.put("ids", new MessageRef("board.bulk.ids.size", String.valueOf(BULK_MAX)));
        }
        if (body == null || body.active() == null) {
            invalid.put("active", new MessageRef("board.field.required"));
        }
        if (!invalid.isEmpty()) {
            throw new ValidationException(invalid);
        }
        BoardActiveRequest one = new BoardActiveRequest(body.active());
        List<BoardListItemView> done = new ArrayList<>();
        List<BoardBulkResultView.Failure> failed = new ArrayList<>();
        for (String id : wanted) {
            try {
                done.add(boards.setActive(actor, id, one));
            } catch (CommonException e) {
                failed.add(new BoardBulkResultView.Failure(id, e.getErrorCode()));
            } catch (RuntimeException e) {
                log.error("게시판 일괄 켜고 끄기 중 하나를 처리하지 못했다 boardId={} 원인={}", id, e.getClass().getSimpleName(), e);
                failed.add(new BoardBulkResultView.Failure(id, "INTERNAL"));
            }
        }
        log.info("게시판 일괄 {} 처리={} 못 함={} by operatorId={}", body.active() ? "켜기" : "끄기", done.size(), failed.size(), actor.operatorId());
        return new BoardBulkResultView(done, failed);
    }
}
