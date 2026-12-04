package com.community.hotdeal.controller;

import com.community.hotdeal.dto.request.HotdealUrlDraftRequest;
import com.community.hotdeal.dto.response.HotdealUrlDraftView;
import com.community.hotdeal.service.HotdealUrlDraftAdminService;
import com.community.permission.annotation.RequirePermission;
import com.community.permission.dto.AdminActor;
import com.community.permission.entity.Permission;
import com.community.zconfiguration.response.ApiResponse;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 관리자 › 핫딜 › 주소로 핫딜 쓰기(admin-web {@code useHotdealUrlDraftApi} — docs/features/hotdeal-url-draft-contract.md). 조회 {@code hotdeal.read}, 나머지 {@code hotdeal.manage}.
 * 설정({@code /settings})은 핫딜 설정 화면의 「주소로 핫딜 쓰기」 묶음이 따로 저장한다.
 */
@RestController
@RequestMapping("/api/admin/hotdeal-url-drafts")
public class HotdealUrlDraftAdminController {

    private final HotdealUrlDraftAdminService service;

    public HotdealUrlDraftAdminController(HotdealUrlDraftAdminService service) {
        this.service = service;
    }

    @RequirePermission(Permission.HOTDEAL_READ)
    @GetMapping("/boards")
    public ResponseEntity<ApiResponse<List<HotdealUrlDraftView.BoardOption>>> boards() {
        return HotdealAdminController.ok(service.boards());
    }

    @RequirePermission(Permission.HOTDEAL_READ)
    @GetMapping
    public ResponseEntity<ApiResponse<HotdealUrlDraftView.ListView>> list() {
        return HotdealAdminController.ok(service.list());
    }

    /** 만들기 — 만드는 중 줄들(서버가 비동기로 읽고 PENDING/FAILED 로 바꾼다), 201 */
    @RequirePermission(Permission.HOTDEAL_MANAGE)
    @PostMapping
    public ResponseEntity<ApiResponse<List<HotdealUrlDraftView.Draft>>> create(@RequestBody(required = false) HotdealUrlDraftRequest.Create body, AdminActor actor) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(ApiResponse.success(service.create(actor, body)));
    }

    @RequirePermission(Permission.HOTDEAL_MANAGE)
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<HotdealUrlDraftView.Draft>> update(@PathVariable String id, @RequestBody(required = false) HotdealUrlDraftRequest.Deal body) {
        return HotdealAdminController.ok(service.update(id, body));
    }

    /** 게시한 글 고치기 — 이 화면으로 게시한 글의 딜 칸·링크(회원 고치기와 같은 검사·저장, 감사 HOTDEAL_DRAFT_POST_EDIT) */
    @RequirePermission(Permission.HOTDEAL_MANAGE)
    @PutMapping("/{id}/post")
    public ResponseEntity<ApiResponse<HotdealUrlDraftView.Draft>> editPost(@PathVariable String id, @RequestBody(required = false) HotdealUrlDraftRequest.PostEdit body,
                                                                         AdminActor actor) {
        return HotdealAdminController.ok(service.editPost(actor, id, body));
    }

    /** 링크 바꾸기 — 검수 대기 초안의 주소(처음에 빠뜨린 제휴 링크 등). 링크를 다시 판정해 호스트·체인·제휴를 바꾼다 */
    @RequirePermission(Permission.HOTDEAL_MANAGE)
    @PutMapping("/{id}/link")
    public ResponseEntity<ApiResponse<HotdealUrlDraftView.Draft>> relink(@PathVariable String id, @RequestBody(required = false) HotdealUrlDraftRequest.Link body) {
        return HotdealAdminController.ok(service.relink(id, body));
    }

    @RequirePermission(Permission.HOTDEAL_MANAGE)
    @PostMapping("/{id}/publish")
    public ResponseEntity<ApiResponse<HotdealUrlDraftView.PublishResult>> publish(@PathVariable String id,
                                                                                 @RequestBody(required = false) HotdealUrlDraftRequest.Publish body, AdminActor actor) {
        return HotdealAdminController.ok(service.publish(actor, id, body));
    }

    /** 삭제 — 검수 대기·실패만(만드는 중·게시됨은 409 {@code HOTDEAL_DRAFT_STATE_CHANGED}, 없으면 404 {@code HOTDEAL_DRAFT_NOT_FOUND}), 204 */
    @RequirePermission(Permission.HOTDEAL_MANAGE)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id, AdminActor actor) {
        service.delete(actor, id);
        return ResponseEntity.noContent().build();
    }

    /** 일괄 삭제 — 초안마다 따로(200 {@code { done, failed }}). action 은 DELETE 만(400 {@code fields.action}), ids 1~50개(400 {@code fields.ids}) */
    @RequirePermission(Permission.HOTDEAL_MANAGE)
    @PostMapping("/bulk")
    public ResponseEntity<ApiResponse<HotdealUrlDraftView.BulkResult>> bulk(@RequestBody(required = false) HotdealUrlDraftRequest.Bulk body, AdminActor actor) {
        return HotdealAdminController.ok(service.bulk(actor, body));
    }

    @RequirePermission(Permission.HOTDEAL_MANAGE)
    @PostMapping("/{id}/retry")
    public ResponseEntity<ApiResponse<HotdealUrlDraftView.Draft>> retry(@PathVariable String id) {
        return HotdealAdminController.ok(service.retry(id));
    }

    /** AI 다시 쓰기 — 소개만 새로(저장하지 않는다) */
    @RequirePermission(Permission.HOTDEAL_MANAGE)
    @PostMapping("/{id}/rewrite")
    public ResponseEntity<ApiResponse<HotdealUrlDraftView.Rewrite>> rewrite(@PathVariable String id, @RequestBody(required = false) HotdealUrlDraftRequest.Deal body) {
        return HotdealAdminController.ok(service.rewrite(id, body));
    }

    /** 그림 바꾸기 — multipart {@code file}, 우리 서버 OG 사본 주소 */
    @RequirePermission(Permission.HOTDEAL_MANAGE)
    @PostMapping("/images")
    public ResponseEntity<ApiResponse<HotdealUrlDraftView.Upload>> image(@RequestParam(value = "file", required = false) MultipartFile file) {
        return HotdealAdminController.ok(service.uploadImage(file));
    }

    @RequirePermission(Permission.HOTDEAL_READ)
    @GetMapping("/settings")
    public ResponseEntity<ApiResponse<HotdealUrlDraftView.Settings>> settings() {
        return HotdealAdminController.ok(service.settings());
    }

    @RequirePermission(Permission.HOTDEAL_MANAGE)
    @PutMapping("/settings")
    public ResponseEntity<ApiResponse<HotdealUrlDraftView.Settings>> saveSettings(@RequestBody(required = false) HotdealUrlDraftRequest.Settings body, AdminActor actor) {
        return HotdealAdminController.ok(service.saveSettings(actor, body));
    }
}
