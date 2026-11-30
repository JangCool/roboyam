package com.community.member.controller;

import com.community.member.dto.request.MemberBulkRequests;
import com.community.member.dto.response.MemberBulkViews;
import com.community.member.service.MemberBulkActionService;
import com.community.permission.annotation.RequirePermission;
import com.community.permission.dto.AdminActor;
import com.community.permission.entity.Permission;
import com.community.zconfiguration.response.ApiResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 회원 여러 명 한 번에 처리(docs/features/member-bulk-actions-contract.md) — 제재 미리보기·제재는 {@code sanction.manage} 또는 {@code sanction.ban}(단계별 권한은 서비스가 회원마다 본다),
 * 강제 탈퇴는 {@code member.withdraw}. 쓰기는 CSRF, 응답은 {@code Cache-Control: no-store}. 결과는 회원별(한 명이 거절돼도 200).
 */
@RestController
@RequestMapping("/api/admin/members/bulk")
public class MemberBulkController {

    private final MemberBulkActionService service;

    public MemberBulkController(MemberBulkActionService service) {
        this.service = service;
    }

    @RequirePermission(anyOf = {Permission.SANCTION_MANAGE, Permission.SANCTION_BAN})
    @PostMapping("/sanctions/preview")
    public ResponseEntity<ApiResponse<MemberBulkViews.Plan>> sanctionPreview(@RequestBody(required = false) MemberBulkRequests.SanctionPreview body, AdminActor actor) {
        return ok(service.sanctionPlan(actor, body));
    }

    @RequirePermission(anyOf = {Permission.SANCTION_MANAGE, Permission.SANCTION_BAN})
    @PostMapping("/sanctions")
    public ResponseEntity<ApiResponse<MemberBulkViews.Result>> sanction(@RequestBody(required = false) MemberBulkRequests.Sanction body, AdminActor actor) {
        return ok(service.sanction(actor, body));
    }

    @RequirePermission(Permission.MEMBER_WITHDRAW)
    @PostMapping("/withdrawals")
    public ResponseEntity<ApiResponse<MemberBulkViews.Result>> withdraw(@RequestBody(required = false) MemberBulkRequests.Withdraw body, AdminActor actor) {
        return ok(service.withdraw(actor, body));
    }

    private static <T> ResponseEntity<ApiResponse<T>> ok(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(body));
    }
}
