package com.community.history.service;

import com.community.board.entity.BoardEntity;
import com.community.board.repository.master.BoardRepository;
import com.community.board.service.BoardFields;
import com.community.history.dto.HistoryPageView;
import com.community.history.dto.response.BoardHistoryView;
import com.community.history.exception.HistoryException;
import com.community.history.repository.master.HistoryQueries;
import com.community.pioneer.dto.PioneerSettings;
import com.community.pioneer.service.PioneerSettingsReader;
import com.community.pioneer.service.PublicPioneerService;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 공개 역사관(pioneer-history-contract 「API」) — 연대기 목록 · 게시판 연혁 카드. 숨긴 기록은 빠진다 */
@Service
public class PublicHistoryService {

    private final HistoryReader reader;
    private final HistoryQueries queries;
    private final BoardRepository boards;
    private final PioneerSettingsReader settings;
    private final PublicPioneerService pioneers;

    public PublicHistoryService(HistoryReader reader, HistoryQueries queries, BoardRepository boards, PioneerSettingsReader settings, PublicPioneerService pioneers) {
        this.reader = reader;
        this.queries = queries;
        this.boards = boards;
        this.settings = settings;
        this.pioneers = pioneers;
    }

    /** 연대기 — {@code kind} 쉼표로 여러 값, {@code order} DESC(기본)·ASC */
    @Transactional(readOnly = true)
    public HistoryPageView page(String kind, String board, String cursor, Integer size, String order) {
        return reader.page(kind, board, cursor, size, order, false);
    }

    /** 게시판 연혁 카드 — 켜진 공개 게시판만(소모임 제외), 없으면 404 HISTORY_BOARD_NOT_FOUND */
    @Transactional(readOnly = true)
    public BoardHistoryView board(String slug) {
        BoardEntity b = boards.findBySlug(slug == null ? "" : slug.strip()).filter(x -> x.isActive() && !BoardFields.KIND_GROUP.equals(x.getKind()))
                .orElseThrow(HistoryException::boardNotFound);
        PioneerSettings s = settings.current();
        return new BoardHistoryView(HistoryReader.boardRef(b, null), queries.openedAt(b.getId()).orElse(b.getCreatedAt()), queries.postCount(b.getId()),
                queries.countForBoard(b.getId()), s.enabled() ? pioneers.holders(b.getId(), s, false) : List.of());
    }
}
