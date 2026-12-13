package com.community.history.controller;

import com.community.history.dto.HistoryItemView;
import com.community.history.dto.HistoryPageView;
import com.community.history.dto.request.AdminHistoryCorrectionRequest;
import com.community.history.dto.request.AdminHistoryCreateRequest;
import com.community.history.dto.request.AdminHistoryHiddenRequest;
import com.community.history.service.AdminHistoryService;
import com.community.permission.annotation.RequirePermission;
import com.community.permission.dto.AdminActor;
import com.community.permission.entity.Permission;
import com.community.zconfiguration.response.ApiResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 관리자 역사관(pioneer-history-contract 「API — admin」) — 읽기 HISTORY_READ, 바꾸기 HISTORY_MANAGE */
@RestController
public class AdminHistoryController {

    private final AdminHistoryService history;

    public AdminHistoryController(AdminHistoryService history) {
        this.history = history;
    }

    @RequirePermission(Permission.HISTORY_READ)
    @GetMapping("/api/admin/history")
    public ResponseEntity<ApiResponse<HistoryPageView>> page(@RequestParam(required = false) String kind, @RequestParam(required = false) String board,
                                                             @RequestParam(required = false) String cursor, @RequestParam(required = false) Integer size,
                                                             @RequestParam(required = false) String order) {
        return noStore(history.page(kind, board, cursor, size, order));
    }

    @RequirePermission(Permission.HISTORY_MANAGE)
    @PostMapping("/api/admin/history")
    public ResponseEntity<ApiResponse<HistoryItemView>> create(@RequestBody(required = false) AdminHistoryCreateRequest body, AdminActor actor) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(ApiResponse.success(history.create(actor, body)));
    }

    @RequirePermission(Permission.HISTORY_MANAGE)
    @PostMapping("/api/admin/history/{id}/corrections")
    public ResponseEntity<ApiResponse<HistoryItemView>> correct(@PathVariable String id, @RequestBody(required = false) AdminHistoryCorrectionRequest body,
                                                                AdminActor actor) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(ApiResponse.success(history.correct(actor, id, body)));
    }

    @RequirePermission(Permission.HISTORY_MANAGE)
    @PutMapping("/api/admin/history/{id}/hidden")
    public ResponseEntity<ApiResponse<HistoryItemView>> hide(@PathVariable String id, @RequestBody(required = false) AdminHistoryHiddenRequest body, AdminActor actor) {
        return noStore(history.hide(actor, id, body));
    }

    private static <T> ResponseEntity<ApiResponse<T>> noStore(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(body));
    }
}
