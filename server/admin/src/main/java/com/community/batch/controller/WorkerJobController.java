package com.community.batch.controller;

import com.community.batch.dto.request.WorkerBulkToggleRequest;
import com.community.batch.dto.request.WorkerToggleRequest;
import com.community.batch.dto.response.WorkerBulkResultView;
import com.community.batch.dto.response.WorkerJobView;
import com.community.batch.service.WorkerJobAdminService;
import com.community.batch.service.WorkerJobBulkService;
import com.community.batch.service.WorkerJobQueryService;
import com.community.permission.annotation.RequirePermission;
import com.community.permission.dto.AdminActor;
import com.community.permission.entity.Permission;
import com.community.zconfiguration.response.ApiResponse;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 상시 작업 API — 배치 화면의 「상시 작업」 탭(docs/features/batch-workers-contract.md). 관리자 서버에서 몇 초~몇 분마다 계속 도는 작업을 보고 켜고 끈다(지금 실행·주기 변경·로그는 없다).
 * 권한: 조회 {@code batch.read}, 켜기·끄기(하나·일괄) {@code batch.manage}.
 */
@RestController
@RequestMapping("/api/admin")
public class WorkerJobController {

    private final WorkerJobQueryService queries;
    private final WorkerJobAdminService service;
    private final WorkerJobBulkService bulk;

    public WorkerJobController(WorkerJobQueryService queries, WorkerJobAdminService service, WorkerJobBulkService bulk) {
        this.queries = queries;
        this.service = service;
        this.bulk = bulk;
    }

    /** 상시 작업 목록(카탈로그 차례 — 정의 + 실제 주기 + 스위치 + 워커 기록 + 상태) */
    @RequirePermission(Permission.BATCH_READ)
    @GetMapping("/worker-jobs")
    public ApiResponse<List<WorkerJobView>> jobs() {
        return ApiResponse.success(queries.list());
    }

    /** 하나 켜기·끄기 — 바뀐 목록 전체. 없는 키 404 {@code WORKER_JOB_NOT_FOUND}, 업무·배치 기반 작업을 까닭 없이 끄면 400 {@code fields.reason} */
    @RequirePermission(Permission.BATCH_MANAGE)
    @PutMapping("/worker-jobs/{key}")
    public ApiResponse<List<WorkerJobView>> toggle(@PathVariable String key, @RequestBody(required = false) WorkerToggleRequest body, AdminActor actor) {
        return ApiResponse.success(service.toggle(actor, key, body == null ? null : body.enabled(), body == null ? null : body.reason()));
    }

    /** 고른 작업 한 번에 켜기·끄기 — 작업마다 위와 같은 잠금·감사로 따로(200 {@code { done, failed, jobs }}) */
    @RequirePermission(Permission.BATCH_MANAGE)
    @PostMapping("/worker-jobs/bulk-toggle")
    public ApiResponse<WorkerBulkResultView> bulkToggle(@RequestBody(required = false) WorkerBulkToggleRequest body, AdminActor actor) {
        return ApiResponse.success(bulk.toggle(actor, body));
    }
}
