package com.community.pioneer.controller;

import com.community.permission.annotation.RequirePermission;
import com.community.permission.dto.AdminActor;
import com.community.permission.entity.Permission;
import com.community.pioneer.dto.PioneerSettings;
import com.community.pioneer.dto.request.AdminPioneerBoardRequest;
import com.community.pioneer.dto.request.AdminPioneerDisqualifyRequest;
import com.community.pioneer.dto.request.AdminPioneerSettingsRequest;
import com.community.pioneer.dto.response.AdminPioneerBoardView;
import com.community.pioneer.dto.response.AdminPioneerEntriesView;
import com.community.pioneer.service.AdminPioneerService;
import com.community.zconfiguration.response.ApiResponse;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** 관리자 개척자(pioneer-history-contract 「API — admin」) — 읽기 PIONEER_READ, 바꾸기 PIONEER_MANAGE */
@RestController
public class AdminPioneerController {

    private final AdminPioneerService pioneers;

    public AdminPioneerController(AdminPioneerService pioneers) {
        this.pioneers = pioneers;
    }

    @RequirePermission(Permission.PIONEER_READ)
    @GetMapping("/api/admin/pioneers/settings")
    public ResponseEntity<ApiResponse<PioneerSettings>> settings() {
        return noStore(pioneers.settings());
    }

    @RequirePermission(Permission.PIONEER_MANAGE)
    @PutMapping("/api/admin/pioneers/settings")
    public ResponseEntity<ApiResponse<PioneerSettings>> saveSettings(@RequestBody(required = false) AdminPioneerSettingsRequest body, AdminActor actor) {
        return noStore(pioneers.saveSettings(actor, body));
    }

    @RequirePermission(Permission.PIONEER_READ)
    @GetMapping("/api/admin/pioneers/boards")
    public ResponseEntity<ApiResponse<List<AdminPioneerBoardView>>> boards() {
        return noStore(pioneers.boards());
    }

    @RequirePermission(Permission.PIONEER_MANAGE)
    @PutMapping("/api/admin/pioneers/boards/{boardId}")
    public ResponseEntity<ApiResponse<AdminPioneerBoardView>> toggleBoard(@PathVariable String boardId, @RequestBody(required = false) AdminPioneerBoardRequest body,
                                                                          AdminActor actor) {
        return noStore(pioneers.toggleBoard(actor, boardId, body));
    }

    @RequirePermission(Permission.PIONEER_READ)
    @GetMapping("/api/admin/pioneers/boards/{boardId}/entries")
    public ResponseEntity<ApiResponse<AdminPioneerEntriesView>> entries(@PathVariable String boardId) {
        return noStore(pioneers.entries(boardId));
    }

    @RequirePermission(Permission.PIONEER_MANAGE)
    @PostMapping("/api/admin/pioneers/entries/{entryId}/disqualify")
    public ResponseEntity<Void> disqualify(@PathVariable String entryId, @RequestBody(required = false) AdminPioneerDisqualifyRequest body, AdminActor actor) {
        pioneers.disqualify(actor, entryId, body);
        return ResponseEntity.noContent().build();
    }

    private static <T> ResponseEntity<ApiResponse<T>> noStore(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(body));
    }
}
