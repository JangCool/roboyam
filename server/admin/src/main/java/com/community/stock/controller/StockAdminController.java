package com.community.stock.controller;

import com.community.permission.annotation.RequirePermission;
import com.community.permission.dto.AdminActor;
import com.community.permission.entity.Permission;
import com.community.stock.dto.StockAdminView;
import com.community.stock.service.StockAdminService;
import com.community.stock.service.StockChatAdminService;
import com.community.zconfiguration.response.ApiResponse;
import java.util.List;
import org.springframework.http.CacheControl;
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

/**
 * 주식 페이지 관리 API(stock-page-contract 「서버 1차」) — 보기 {@code site.read}, 고치기 {@code site.manage}(새 권한 없음 — 사이트 설정 권한). 응답은 {@code Cache-Control: no-store}.
 * 관리 화면(admin-web)은 아직 없다 — 다음 단계.
 *
 * <ul>
 *   <li>{@code GET/PUT /settings} — 출처 켜기 · 가격 튐 기준 · 투표 질문 · 휴게소 게시판·보기 조건</li>
 *   <li>{@code GET /items} · {@code PUT /items/{key}} {@code {enabled, hlSymbol, multiplier}}</li>
 *   <li>{@code GET /events?from} · {@code POST /events} · {@code PUT/DELETE /events/{id}} — 경제 일정</li>
 *   <li>{@code GET /chat?before&size} · {@code POST /chat/{id}/hide} — 실시간 채팅 최근 메시지 · 가리기(3차)</li>
 *   <li>{@code GET /chat/restrictions} · {@code POST /chat/restrictions/{id}/lift} — 채팅 강퇴 · 차단 목록 · 풀기</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/admin/stock")
public class StockAdminController {

    private final StockAdminService service;
    private final StockChatAdminService chats;

    public StockAdminController(StockAdminService service, StockChatAdminService chats) {
        this.service = service;
        this.chats = chats;
    }

    @RequirePermission(Permission.SITE_READ)
    @GetMapping("/settings")
    public ResponseEntity<ApiResponse<StockAdminView.Settings>> settings() {
        return noStore(service.settings());
    }

    @RequirePermission(Permission.SITE_MANAGE)
    @PutMapping("/settings")
    public ResponseEntity<ApiResponse<StockAdminView.Settings>> updateSettings(@RequestBody(required = false) StockAdminView.SettingsRequest body, AdminActor actor) {
        return noStore(service.updateSettings(body, actor.operatorId(), actor.ip()));
    }

    /** DART 인증키 저장(공시 소식) — 값은 응답에 없다. 틀린 키는 400 {@code fields.apiKey}, 암호화 키가 없으면 503 {@code CRYPTO_KEY_MISSING} */
    @RequirePermission(Permission.SITE_MANAGE)
    @PutMapping("/dart-key")
    public ResponseEntity<ApiResponse<StockAdminView.Settings>> saveDartKey(@RequestBody(required = false) StockAdminView.DartKeyRequest body, AdminActor actor) {
        return noStore(service.saveDartKey(body, actor.operatorId(), actor.ip()));
    }

    /** DART 인증키 지우기 — 없으면 그대로 */
    @RequirePermission(Permission.SITE_MANAGE)
    @DeleteMapping("/dart-key")
    public ResponseEntity<ApiResponse<StockAdminView.Settings>> deleteDartKey(AdminActor actor) {
        return noStore(service.deleteDartKey(actor.operatorId(), actor.ip()));
    }

    @RequirePermission(Permission.SITE_READ)
    @GetMapping("/items")
    public ResponseEntity<ApiResponse<List<StockAdminView.Item>>> items() {
        return noStore(service.items());
    }

    @RequirePermission(Permission.SITE_MANAGE)
    @PutMapping("/items/{key}")
    public ResponseEntity<ApiResponse<StockAdminView.Item>> updateItem(@PathVariable String key, @RequestBody(required = false) StockAdminView.ItemRequest body,
                                                                      AdminActor actor) {
        return noStore(service.updateItem(key, body, actor.operatorId(), actor.ip()));
    }

    @RequirePermission(Permission.SITE_READ)
    @GetMapping("/events")
    public ResponseEntity<ApiResponse<List<StockAdminView.Event>>> events(@RequestParam(required = false) String from) {
        return noStore(service.events(from));
    }

    @RequirePermission(Permission.SITE_MANAGE)
    @PostMapping("/events")
    public ResponseEntity<ApiResponse<StockAdminView.Event>> createEvent(@RequestBody(required = false) StockAdminView.EventRequest body, AdminActor actor) {
        return noStore(service.createEvent(body, actor.operatorId(), actor.ip()));
    }

    @RequirePermission(Permission.SITE_MANAGE)
    @PutMapping("/events/{id}")
    public ResponseEntity<ApiResponse<StockAdminView.Event>> updateEvent(@PathVariable long id, @RequestBody(required = false) StockAdminView.EventRequest body,
                                                                        AdminActor actor) {
        return noStore(service.updateEvent(id, body, actor.operatorId(), actor.ip()));
    }

    @RequirePermission(Permission.SITE_MANAGE)
    @DeleteMapping("/events/{id}")
    public ResponseEntity<Void> deleteEvent(@PathVariable long id, AdminActor actor) {
        service.deleteEvent(id, actor.operatorId(), actor.ip());
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    /** 채팅 최근 메시지 — {@code before} 앞 쪽의 {@code nextBefore} · {@code size} 기본 50 · 최대 100(숫자가 아니면 기본) */
    @RequirePermission(Permission.SITE_READ)
    @GetMapping("/chat")
    public ResponseEntity<ApiResponse<StockAdminView.ChatPage>> chat(@RequestParam(required = false) String before, @RequestParam(required = false) String size) {
        return noStore(chats.list(before, size != null && size.matches("\\d{1,3}") ? Integer.valueOf(size) : null));
    }

    /** 채팅 메시지 가리기 — 본문 {@code {reason?}}. 없는 메시지 404 {@code STOCK_CHAT_NOT_FOUND}, 이미 가렸으면 그대로 */
    @RequirePermission(Permission.SITE_MANAGE)
    @PostMapping("/chat/{id}/hide")
    public ResponseEntity<ApiResponse<StockAdminView.ChatMessage>> hideChat(@PathVariable long id, @RequestBody(required = false) StockAdminView.ChatHideRequest body,
                                                                           AdminActor actor) {
        return noStore(chats.hide(id, body, actor.operatorId(), actor.ip()));
    }

    /** 채팅 강퇴 · 차단 — 지금 유효한 것만, 새것부터(최대 500) */
    @RequirePermission(Permission.SITE_READ)
    @GetMapping("/chat/restrictions")
    public ResponseEntity<ApiResponse<StockAdminView.ChatRestrictionList>> chatRestrictions() {
        return noStore(chats.restrictions());
    }

    /** 채팅 강퇴 · 차단 풀기 — 없는 ID 404 {@code STOCK_CHAT_RESTRICTION_NOT_FOUND}, 이미 풀렸으면 그대로 */
    @RequirePermission(Permission.SITE_MANAGE)
    @PostMapping("/chat/restrictions/{id}/lift")
    public ResponseEntity<ApiResponse<StockAdminView.ChatRestriction>> liftChatRestriction(@PathVariable long id, AdminActor actor) {
        return noStore(chats.lift(id, actor.operatorId(), actor.ip()));
    }

    private static <T> ResponseEntity<ApiResponse<T>> noStore(T data) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(data));
    }
}
