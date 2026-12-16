package com.community.stock.controller;

import com.community.auth.dto.AuthUser;
import com.community.stock.dto.request.StockChatRestrictRequest;
import com.community.stock.dto.request.StockChatSendRequest;
import com.community.stock.dto.response.StockChatDeletedView;
import com.community.stock.dto.response.StockChatMessageView;
import com.community.stock.dto.response.StockChatOnlineView;
import com.community.stock.dto.response.StockChatPageView;
import com.community.stock.dto.response.StockChatRestrictResultView;
import com.community.stock.dto.response.StockChatSentView;
import com.community.stock.dto.response.StockChatStockOptionsView;
import com.community.stock.dto.response.StockChatSummaryView;
import com.community.stock.dto.response.StockChatUploadedImageView;
import com.community.stock.dto.response.StockChatView;
import com.community.stock.service.StockChatDeleteService;
import com.community.stock.service.StockChatHub;
import com.community.stock.service.StockChatImageService;
import com.community.stock.service.StockChatOnline;
import com.community.stock.service.StockChatPresence;
import com.community.stock.service.StockChatRestrictionService;
import com.community.stock.service.StockChatRules;
import com.community.stock.service.StockChatService;
import com.community.stock.service.StockChatStockService;
import com.community.stock.service.StockChatSummary;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.message.MessageRef;
import com.community.zconfiguration.response.ApiResponse;
import com.community.zconfiguration.web.ClientIpResolver;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 주식 페이지 실시간 채팅 API(stock-page-contract 「3차 실시간 채팅 서버」). 읽기 · SSE · 보내기는 비회원도(SecurityConfig, 보내기는 CSRF), 이미지 올리기는 회원만.
 * JSON 응답은 {@code Cache-Control: no-store}.
 *
 * <ul>
 *   <li>{@code GET /api/stock/chat[?guestId]} 첫 조회 · {@code ?before=ID} 이전 · {@code ?after=ID} 빠진 새 메시지(둘 다 주면 {@code before} 가 먼저)</li>
 *   <li>{@code POST /api/stock/chat} 보내기 · {@code POST /api/stock/chat/images}(multipart {@code file}) 이미지 — 강퇴 · 차단 중이면 403 {@code CHAT_RESTRICTED}</li>
 *   <li>{@code POST /api/stock/chat/{messageId}/restrict} 강퇴 · 영구 차단(회원 — 운영진 · 주식 게시판 스텝)</li>
 *   <li>{@code DELETE /api/stock/chat/{messageId}[?guestId]} 메시지 삭제(본인 1시간 · 운영진 언제든 — 비회원도, CSRF)</li>
 *   <li>{@code GET /api/stock/chat/summary[?after=ID]} 모바일 하단 「채팅」 탭 요약(참여자 수 · 마지막 ID · 새 메시지 수 — 서버 메모리 5초)</li>
 *   <li>{@code GET /api/stock/chat/online[?guestId]} 「● n명」 참여자 목록(회원 최대 50명 · 손님 수 — 서버 메모리 5초)</li>
 *   <li>{@code GET /api/stock/chat/stocks?q=} 「/」 종목 고르기 후보(최대 12개 — 빈 글자면 시세 항목만)</li>
 *   <li>{@code GET /api/stock/chat/stream[?guestId]} SSE — {@code X-Accel-Buffering: no} · 캐시 금지. {@code guestId} 는 비회원의 {@code mine} 판단에만 쓴다 · 첫 {@code online} 에 연결 번호 · {@code ?active=false} 면 받기만(접속 수에 안 넣음) · {@code POST /api/stock/chat/leave} 나감 알림(접속 수에서 바로 빼기) · {@code POST /api/stock/chat/presence} 참여 · 받기만 바꾸기</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/stock/chat")
public class StockChatController {

    private final StockChatService chat;
    private final StockChatStockService stocks;
    private final StockChatImageService images;
    private final StockChatHub hub;
    private final StockChatPresence presence;
    private final StockChatSummary summary;
    private final StockChatGuestPass guestPass;
    private final ClientIpResolver ipResolver;
    private final StockChatRestrictionService restrictions;
    private final StockChatDeleteService deletes;
    private final StockChatOnline onlineList;

    public StockChatController(StockChatService chat, StockChatStockService stocks, StockChatImageService images, StockChatHub hub, StockChatPresence presence,
                              StockChatSummary summary, StockChatGuestPass guestPass, ClientIpResolver ipResolver, StockChatRestrictionService restrictions,
                              StockChatDeleteService deletes, StockChatOnline onlineList) {
        this.onlineList = onlineList;
        this.deletes = deletes;
        this.restrictions = restrictions;
        this.chat = chat;
        this.stocks = stocks;
        this.images = images;
        this.hub = hub;
        this.presence = presence;
        this.summary = summary;
        this.guestPass = guestPass;
        this.ipResolver = ipResolver;
    }

    @GetMapping(params = {"!before", "!after"})
    public ResponseEntity<ApiResponse<StockChatView>> first(@RequestParam(required = false) String guestId, Authentication authentication, HttpServletRequest request) {
        Long userId = userId(authentication);
        Instant pass = userId == null ? guestPass.until(request, Instant.now()) : null;
        return noStore(chat.first(userId, guestId, pass, ipResolver.resolve(request)));
    }

    /** 이전 한 쪽 — 틀린 ID 400 {@code fields.before}, 모르는 ID 는 빈 쪽 */
    @GetMapping(params = "before")
    public ResponseEntity<ApiResponse<StockChatPageView>> before(@RequestParam String before, @RequestParam(required = false) String guestId, Authentication authentication) {
        return noStore(chat.before(before, userId(authentication), guestId));
    }

    /** 빠진 새 메시지 — 틀린 ID 400 {@code fields.after}, 모르는 ID 는 빈 쪽 + {@code hasMore} */
    @GetMapping(params = {"after", "!before"})
    public ResponseEntity<ApiResponse<StockChatPageView>> after(@RequestParam String after, @RequestParam(required = false) String guestId, Authentication authentication) {
        return noStore(chat.after(after, userId(authentication), guestId));
    }

    /** 모바일 하단 「채팅」 탭 요약 — 인증 불필요 · {@code after} 꼴이 틀려도 200({@code newCount} null) */
    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<StockChatSummaryView>> summary(@RequestParam(required = false) String after) {
        return noStore(summary.summary(after));
    }

    /**
     * 「● n명」 참여자 목록 — 인증 불필요. 회원 목록(운영자 먼저 → 닉네임)과 손님 수. {@code guestId} 는 다른 채팅 조회와 같은 꼴로 받기만 한다(손님은 목록에 없어 {@code me} 가 늘 false).
     */
    @GetMapping("/online")
    public ResponseEntity<ApiResponse<StockChatOnlineView>> online(@RequestParam(required = false) String guestId, Authentication authentication) {
        return noStore(onlineList.online(userId(authentication)));
    }

    /** 나감 알림 — 화면이 채팅을 떠날 때(창 닫기 · 다른 화면 · 가려짐) 붙을 때 받은 연결 번호를 돌려보낸다(keepalive 요청). 답은 늘 204 */
    @PostMapping("/leave")
    public ResponseEntity<Void> leave(@RequestBody(required = false) LeaveRequest body) {
        chat.leave(body == null ? null : body.connection());
        return ResponseEntity.noContent().build();
    }

    /** 참여 알림 — 채팅 창이 화면에 보이기 시작함(active=true) · 가려짐(false). 연결은 그대로 두고 접속 수에만 넣고 뺀다. 답은 늘 204 */
    @PostMapping("/presence")
    public ResponseEntity<Void> presence(@RequestBody(required = false) PresenceRequest body) {
        if (body != null && body.active() != null) {
            chat.setActive(body.connection(), body.active());
        }
        return ResponseEntity.noContent().build();
    }

    /** 참여 알림 본문 */
    public record PresenceRequest(String connection, Boolean active) {
    }

    /** 나감 알림 본문 — {@code connection} = SSE 첫 {@code online} 이벤트의 연결 번호 */
    public record LeaveRequest(String connection) {
    }

    @PostMapping
    public ResponseEntity<ApiResponse<StockChatSentView>> send(@RequestBody(required = false) StockChatSendRequest body, Authentication authentication,
                                                               HttpServletRequest request) {
        Long userId = userId(authentication);
        Instant now = Instant.now();
        Instant pass = userId == null ? guestPass.until(request, now) : null;
        StockChatService.Sent sent = chat.send(userId, body, pass != null, ipResolver.resolve(request));
        Instant until = null;
        if (userId == null) {
            until = sent.guestVerifiedNow() ? guestPass.remember(request, Instant.now()) : pass;
        }
        return ResponseEntity.status(201).cacheControl(CacheControl.noStore()).body(ApiResponse.success(new StockChatSentView(sent.message(), until)));
    }

    /**
     * 강퇴 · 영구 차단 — 본문 {@code {kind: KICK|BAN, minutes: 10|60|1440}}(BAN 이면 minutes 는 보지 않는다). 대상 = 그 메시지를 쓴 회원 · 손님 IP.
     * 로그인 필요(401) · 권한 없음 403 {@code FORBIDDEN} · 메시지 없음 404 {@code STOCK_CHAT_NOT_FOUND} · 운영진 · 주식 게시판 스텝 403 {@code CHAT_RESTRICT_PROTECTED} ·
     * 손님 IP 해시 없음 409 {@code CHAT_RESTRICT_NO_IP}. 이미 막혀 있으면 더 긴 쪽으로만 고친다({@code changed}).
     */
    @PostMapping("/{messageId}/restrict")
    public ResponseEntity<ApiResponse<StockChatRestrictResultView>> restrict(@PathVariable String messageId, @RequestBody(required = false) StockChatRestrictRequest body,
                                                                              Authentication authentication, HttpServletRequest request) {
        return noStore(restrictions.restrict(userId(authentication), messageId, body, ipResolver.resolve(request)));
    }

    /**
     * 메시지 삭제(stock-page-contract 「채팅 메시지 삭제」) — 본인(회원 ID · 손님은 {@code ?guestId=} 브라우저 ID — 보내기 때의 값)은 보낸 지 1시간 안에, 운영진은 언제든 누구 것이든.
     * 답 {@code {id, hiddenBy: AUTHOR|STAFF}} · 이미 지워졌으면 그대로 200. 메시지 없음 404 {@code STOCK_CHAT_NOT_FOUND} · 본인도 운영진도 아님 403 {@code FORBIDDEN} ·
     * 본인인데 1시간 지남 403 {@code CHAT_DELETE_EXPIRED}. 비회원도 부른다(CSRF 그대로).
     */
    @DeleteMapping("/{messageId}")
    public ResponseEntity<ApiResponse<StockChatDeletedView>> delete(@PathVariable String messageId, @RequestParam(required = false) String guestId,
                                                                    Authentication authentication, HttpServletRequest request) {
        return noStore(deletes.delete(userId(authentication), guestId, messageId, ipResolver.resolve(request)));
    }

    /** 「/」 종목 고르기 후보 — 시세 항목 먼저, 그다음 국내 상장사(키 {@code kr:종목코드}). 글자는 20자까지 */
    @GetMapping("/stocks")
    public ResponseEntity<ApiResponse<StockChatStockOptionsView>> stocks(@RequestParam(required = false) String q) {
        return noStore(stocks.search(q));
    }

    /** 「채팅에 인용」 미리 보기 — {@code ref} = {@code post:글ID} · {@code dart:접수번호}. 볼 수 없거나 없으면 400 {@code fields.quote} */
    @GetMapping("/quote")
    public ResponseEntity<ApiResponse<StockChatMessageView.Quote>> quote(@RequestParam(required = false) String ref) {
        return noStore(chat.quote(ref).orElseThrow(() -> ValidationException.of("quote", new MessageRef("stock.chat.quote.invalid"))));
    }

    @PostMapping(path = "/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<StockChatUploadedImageView>> upload(@RequestPart(name = "file", required = false) MultipartFile file, Authentication authentication) {
        return ResponseEntity.status(201).cacheControl(CacheControl.noStore()).body(ApiResponse.success(images.upload(userId(authentication), file)));
    }

    /** SSE — 붙자마자 {@code online} 이벤트 하나, 그 뒤 {@code message} · {@code hidden} · {@code online} 과 10초 하트비트 주석 */
    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> stream(@RequestParam(required = false) String guestId, @RequestParam(defaultValue = "true") boolean active,
                                             Authentication authentication, HttpServletRequest request) {
        Long userId = userId(authentication);
        String guest = userId == null && StockChatRules.validGuestId(guestId) ? guestId : null;
        // 접속 수 = 사람 수(사용자 2026-12-12) — 붙자마자 이 사람을 적어, 새로고침·탭 여러 개여도 한 사람으로 센다
        String viewerKey = StockChatHub.viewerKey(userId, guest);
        // active=false = 받기만(가젯 미리 보기 · 채팅을 안 연 모바일) — 접속 수에 넣지 않는다(사용자 2026-12-12 「채팅방 참여할 때만 세야지」)
        // 손님 연결은 IP 해시도 적어 둔다 — 강퇴 · 차단 알림(restricted · unrestricted)을 IP 로 고른다
        String ipHash = userId == null ? restrictions.ipHash(ipResolver.resolve(request)) : null;
        SseEmitter emitter = hub.open(userId, guest, viewerKey, active, active ? presence.join(viewerKey) : chat.online(), ipHash);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("X-Accel-Buffering", "no")
                .contentType(MediaType.TEXT_EVENT_STREAM)
                .body(emitter);
    }

    private static <T> ResponseEntity<ApiResponse<T>> noStore(T data) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(data));
    }

    private static Long userId(Authentication authentication) {
        return authentication != null && authentication.getPrincipal() instanceof AuthUser principal ? principal.id() : null;
    }
}
