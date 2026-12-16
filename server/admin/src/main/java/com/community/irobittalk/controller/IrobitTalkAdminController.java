package com.community.irobittalk.controller;

import com.community.irobittalk.dto.request.IrobitTalkAiDraftRequest;
import com.community.irobittalk.dto.request.IrobitTalkAvatarsRequest;
import com.community.irobittalk.dto.request.IrobitTalkPublishRequest;
import com.community.irobittalk.dto.response.IrobitTalkAdminViews;
import com.community.irobittalk.service.IrobitTalkAdminService;
import com.community.irobittalk.service.IrobitTalkAiDraftService;
import com.community.permission.annotation.RequirePermission;
import com.community.permission.dto.AdminActor;
import com.community.permission.entity.Permission;
import com.community.zconfiguration.response.ApiResponse;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 관리자 「IROBIT 한 줄 토크」 API(docs/features/irobit-talk-contract.md 「관리자」) — 조회는 {@code irobit-talk.read}, 나머지는 {@code irobit-talk.manage}(CSRF).
 * 규칙은 {@link IrobitTalkAdminService} · {@link IrobitTalkAiDraftService}. 목록 쪽 번호는 0부터, 한 쪽 20줄. 모든 응답은 {@code Cache-Control: no-store}.
 *
 * <ul>
 *   <li>{@code GET /current} — 주제마다 지금 걸린 질문 {@code [{topic, board, post|null, commentCount, days}]}</li>
 *   <li>{@code GET /candidates?source=ALL|AI|MEMBER&topic=&status=PENDING|HIDDEN&page=} — {@code {items, total, counts{all,ai,member}}}</li>
 *   <li>{@code POST /candidates/{id}/publish {body, boardId}} · {@code POST /publish {topic, boardId, body}} — {@code {postId}}.
 *       400 {@code IROBIT_TALK_WRITER_NOT_LINKED} · 400 {@code VALIDATION}(boardId · body · topic) · 404 {@code IROBIT_TALK_CANDIDATE_NOT_FOUND} · 409 {@code IROBIT_TALK_CANDIDATE_STATE}</li>
 *   <li>{@code POST /candidates/{id}/hide} · {@code /unhide} — 204</li>
 *   <li>{@code POST /ai-drafts {topic, boardId, days, sourceCount, count}} — 만든 후보 배열(후보 목록 줄과 같은 모양). 400 {@code VALIDATION} · 400 {@code IROBIT_TALK_AI_UNAVAILABLE} ·
 *       503 {@code IROBIT_TALK_AI_FAILED}</li>
 *   <li>{@code GET /history?page=} — 지난 질문 {@code {items, total}}</li>
 *   <li>{@code PUT /questions/{postId}/avatars {groups}} — 질문 글 아바타 줄 저장(빈 배열이면 지움) → {@code {groups}}. 404 {@code POST_NOT_FOUND} · 400 {@code VALIDATION}(postId · groups)</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/admin/irobit-talk")
public class IrobitTalkAdminController {

    private final IrobitTalkAdminService service;
    private final IrobitTalkAiDraftService aiDrafts;

    public IrobitTalkAdminController(IrobitTalkAdminService service, IrobitTalkAiDraftService aiDrafts) {
        this.service = service;
        this.aiDrafts = aiDrafts;
    }

    @RequirePermission(Permission.IROBIT_TALK_READ)
    @GetMapping("/current")
    public ResponseEntity<ApiResponse<List<IrobitTalkAdminViews.Current>>> current() {
        return noStore(service.current());
    }

    @RequirePermission(Permission.IROBIT_TALK_READ)
    @GetMapping("/candidates")
    public ResponseEntity<ApiResponse<IrobitTalkAdminViews.CandidatePage>> candidates(@RequestParam(required = false) String source,
                                                                                    @RequestParam(required = false) String topic,
                                                                                    @RequestParam(required = false) String status,
                                                                                    @RequestParam(required = false) Integer page) {
        return noStore(service.candidates(source, topic, status, page));
    }

    @RequirePermission(Permission.IROBIT_TALK_MANAGE)
    @PostMapping("/candidates/{id}/publish")
    public ResponseEntity<ApiResponse<IrobitTalkAdminViews.Published>> publishCandidate(@PathVariable String id,
                                                                                      @RequestBody(required = false) IrobitTalkPublishRequest body, AdminActor actor) {
        return noStore(service.publishCandidate(actor, id, body));
    }

    @RequirePermission(Permission.IROBIT_TALK_MANAGE)
    @PostMapping("/publish")
    public ResponseEntity<ApiResponse<IrobitTalkAdminViews.Published>> publish(@RequestBody(required = false) IrobitTalkPublishRequest body, AdminActor actor) {
        return noStore(service.publish(actor, body));
    }

    @RequirePermission(Permission.IROBIT_TALK_MANAGE)
    @PostMapping("/candidates/{id}/hide")
    public ResponseEntity<Void> hide(@PathVariable String id, AdminActor actor) {
        service.hide(actor, id);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    @RequirePermission(Permission.IROBIT_TALK_MANAGE)
    @PostMapping("/candidates/{id}/unhide")
    public ResponseEntity<Void> unhide(@PathVariable String id, AdminActor actor) {
        service.unhide(actor, id);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    @RequirePermission(Permission.IROBIT_TALK_MANAGE)
    @PostMapping("/ai-drafts")
    public ResponseEntity<ApiResponse<List<IrobitTalkAdminViews.Candidate>>> aiDrafts(@RequestBody(required = false) IrobitTalkAiDraftRequest body, AdminActor actor) {
        return noStore(aiDrafts.draft(actor, body));
    }

    @RequirePermission(Permission.IROBIT_TALK_MANAGE)
    @GetMapping("/avatar-options")
    public ResponseEntity<ApiResponse<List<IrobitTalkAdminViews.AvatarOption>>> avatarOptions() {
        return noStore(service.avatarOptions());
    }

    @RequirePermission(Permission.IROBIT_TALK_MANAGE)
    @PutMapping("/questions/{postId}/avatars")
    public ResponseEntity<ApiResponse<IrobitTalkAdminViews.AvatarGroups>> saveAvatars(@PathVariable String postId,
                                                                                    @RequestBody(required = false) IrobitTalkAvatarsRequest body, AdminActor actor) {
        return noStore(service.saveAvatars(actor, postId, body));
    }

    @RequirePermission(Permission.IROBIT_TALK_READ)
    @GetMapping("/history")
    public ResponseEntity<ApiResponse<IrobitTalkAdminViews.HistoryPage>> history(@RequestParam(required = false) Integer page) {
        return noStore(service.history(page));
    }

    private static <T> ResponseEntity<ApiResponse<T>> noStore(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(body));
    }
}
