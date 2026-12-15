package com.community.stock.controller;

import com.community.permission.annotation.RequirePermission;
import com.community.permission.dto.AdminActor;
import com.community.permission.entity.Permission;
import com.community.stock.dto.StockStickerAdminView;
import com.community.stock.service.StockChatStickerAdminService;
import com.community.stock.service.StockStickerImageUploadService;
import com.community.zconfiguration.response.ApiResponse;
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
 * 채팅 스티커 관리 API(stock-chat-sticker-contract 「관리자」 — 주식 페이지 화면 {@code /content/stock?tab=stickers}). 보기 {@code site.read}, 바꾸기 {@code site.manage}.
 * 응답은 {@code Cache-Control: no-store}.
 *
 * <ul>
 *   <li>{@code GET /api/admin/stock/stickers} — 상품 표(켠 것 · 끈 것, 순서대로, 보낸 수) + 설정</li>
 *   <li>{@code POST /images}(multipart {@code file} — GIF · PNG · WEBP · SVG, 1MB) → 201 {@code {fileId, url, svg}}</li>
 *   <li>{@code POST /} {@code {name, imageFileId, enabled?}} → 201 상품 · {@code PUT /{id}} {@code {name, imageFileId?, enabled?}} → 상품(가격은 받지 않는다)</li>
 *   <li>{@code DELETE /{id}} → {@code {deleted, sticker}}(보낸 적 있으면 끄기만) · {@code POST /{id}/move} {@code {direction: UP|DOWN}} → 상품 표 전체</li>
 *   <li>{@code PUT /settings} {@code {sendIntervalSec, pinSec}} → 설정</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/admin/stock/stickers")
public class StockChatStickerAdminController {

    private final StockChatStickerAdminService service;
    private final StockStickerImageUploadService uploads;

    public StockChatStickerAdminController(StockChatStickerAdminService service, StockStickerImageUploadService uploads) {
        this.service = service;
        this.uploads = uploads;
    }

    @RequirePermission(Permission.SITE_READ)
    @GetMapping
    public ResponseEntity<ApiResponse<StockStickerAdminView.Page>> page() {
        return noStore(service.page());
    }

    /** 그림 올리기 — 규칙을 어기면 400 {@code fields.file} */
    @RequirePermission(Permission.SITE_MANAGE)
    @PostMapping("/images")
    public ResponseEntity<ApiResponse<StockStickerAdminView.UploadedImage>> upload(@RequestParam(value = "file", required = false) MultipartFile file, AdminActor actor) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(ApiResponse.success(uploads.upload(actor.operatorId(), file)));
    }

    /** 더하기 — 400 {@code fields.name|imageFileId} */
    @RequirePermission(Permission.SITE_MANAGE)
    @PostMapping
    public ResponseEntity<ApiResponse<StockStickerAdminView.Sticker>> create(@RequestBody(required = false) StockStickerAdminView.StickerRequest body, AdminActor actor) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(ApiResponse.success(service.create(body, actor.operatorId(), actor.ip())));
    }

    /** 설정 저장 — 400 {@code fields.sendIntervalSec|pinSec} */
    @RequirePermission(Permission.SITE_MANAGE)
    @PutMapping("/settings")
    public ResponseEntity<ApiResponse<StockStickerAdminView.Settings>> updateSettings(@RequestBody(required = false) StockStickerAdminView.SettingsRequest body, AdminActor actor) {
        return noStore(service.updateSettings(body, actor.operatorId(), actor.ip()));
    }

    /** 고치기 — 없는 ID 404 {@code STOCK_STICKER_NOT_FOUND} · 400 {@code fields.name|imageFileId} */
    @RequirePermission(Permission.SITE_MANAGE)
    @PutMapping("/{id:\\d+}")
    public ResponseEntity<ApiResponse<StockStickerAdminView.Sticker>> update(@PathVariable long id, @RequestBody(required = false) StockStickerAdminView.StickerRequest body,
                                                                            AdminActor actor) {
        return noStore(service.update(id, body, actor.operatorId(), actor.ip()));
    }

    /** 지우기 — 보낸 적 있으면 끄기만. 없는 ID 404 {@code STOCK_STICKER_NOT_FOUND} */
    @RequirePermission(Permission.SITE_MANAGE)
    @DeleteMapping("/{id:\\d+}")
    public ResponseEntity<ApiResponse<StockStickerAdminView.DeleteResult>> delete(@PathVariable long id, AdminActor actor) {
        return noStore(service.delete(id, actor.operatorId(), actor.ip()));
    }

    /** 순서 옮기기 — 400 {@code fields.direction} · 없는 ID 404 */
    @RequirePermission(Permission.SITE_MANAGE)
    @PostMapping("/{id:\\d+}/move")
    public ResponseEntity<ApiResponse<StockStickerAdminView.Page>> move(@PathVariable long id, @RequestBody(required = false) StockStickerAdminView.MoveRequest body,
                                                                       AdminActor actor) {
        return noStore(service.move(id, body, actor.operatorId(), actor.ip()));
    }

    private static <T> ResponseEntity<ApiResponse<T>> noStore(T data) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(data));
    }
}
