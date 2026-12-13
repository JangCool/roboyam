package com.community.history.controller;

import com.community.history.dto.HistoryPageView;
import com.community.history.dto.response.BoardHistoryView;
import com.community.history.service.PublicHistoryService;
import com.community.zconfiguration.response.ApiResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 아이로빗 역사관(pioneer-history-contract 「API」) — 공개, 로그인 없이 */
@RestController
public class HistoryController {

    private final PublicHistoryService history;

    public HistoryController(PublicHistoryService history) {
        this.history = history;
    }

    /**
     * @param kind  BOARD_OPEN · PIONEER_CONFIRMED · PIONEER_PASSED · PIONEER_LEGEND · FIRST_POST · MILESTONE · OPS (쉼표로 여러 값, 별칭 PIONEER · BOARD, 비거나 ALL 이면 전체)
     * @param board 게시판 slug
     * @param order DESC(기본, 최신 먼저) · ASC
     */
    @GetMapping("/api/history")
    public ResponseEntity<ApiResponse<HistoryPageView>> page(@RequestParam(required = false) String kind, @RequestParam(required = false) String board,
                                                             @RequestParam(required = false) String cursor, @RequestParam(required = false) Integer size,
                                                             @RequestParam(required = false) String order) {
        return noStore(history.page(kind, board, cursor, size, order));
    }

    @GetMapping("/api/history/boards/{slug}")
    public ResponseEntity<ApiResponse<BoardHistoryView>> board(@PathVariable String slug) {
        return noStore(history.board(slug));
    }

    private static <T> ResponseEntity<ApiResponse<T>> noStore(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(body));
    }
}
