package com.community.aimember.controller;

import com.community.aimember.dto.AiQaAdminDtos;
import com.community.aimember.service.AiQaAdminService;
import com.community.permission.annotation.RequirePermission;
import com.community.permission.dto.AdminActor;
import com.community.permission.entity.Permission;
import com.community.zconfiguration.response.ApiResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 질문·답변 AI 첫 답 설정 API(ai-robot-lab-contract 「질문·답변」 — 관리자 화면 없이 이 API 로 정한다). 읽기 {@code ai-member.read}, 저장 {@code ai-member.manage}.
 * 응답은 {@code Cache-Control: no-store}. ({@code /api/admin/ai-members/{id}} 와 겹치지만 글자 경로가 먼저다.)
 */
@RestController
@RequestMapping("/api/admin/ai-members/qa")
public class AiQaAdminController {

    private final AiQaAdminService qa;

    public AiQaAdminController(AiQaAdminService qa) {
        this.qa = qa;
    }

    @RequirePermission(Permission.AI_MEMBER_READ)
    @GetMapping
    public ResponseEntity<ApiResponse<AiQaAdminDtos.View>> view() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(qa.view()));
    }

    /** 400 {@code VALIDATION}(memberDailyLimit · siteDailyLimit · helperAiMemberId) */
    @RequirePermission(Permission.AI_MEMBER_MANAGE)
    @PutMapping
    public ResponseEntity<ApiResponse<AiQaAdminDtos.View>> save(@RequestBody(required = false) AiQaAdminDtos.Save body, AdminActor actor) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(qa.save(actor, body)));
    }
}
