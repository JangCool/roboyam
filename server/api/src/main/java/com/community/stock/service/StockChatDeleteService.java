package com.community.stock.service;

import com.community.audit.dto.AuditActions;
import com.community.audit.dto.AuditEvent;
import com.community.audit.entity.AuditResult;
import com.community.audit.service.AuditLogService;
import com.community.media.service.ImageStorage;
import com.community.stock.dto.response.StockChatDeletedView;
import com.community.stock.entity.StockChatMessageEntity;
import com.community.stock.exception.StockChatForbiddenException;
import com.community.stock.exception.StockChatRestrictException;
import com.community.stock.repository.master.StockChatMessageRepository;
import com.community.stock.repository.master.StockChatStore;
import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.exception.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 주식 채팅 메시지 삭제(stock-page-contract 「채팅 메시지 삭제」, 사용자 2026-12-13) — 공개 사이트에서 쓴 사람 · 운영진이 지운다.
 *
 * <ul>
 *   <li><b>본인</b>: 회원은 {@code author_id} 가 같으면, 손님은 메시지의 {@code guest_id} 가 요청의 손님 브라우저 ID(보내기 때의 {@code guestId} 와 같은 값)와 같으면 본인이다
 *       ({@link StockChatViews#mine} 과 같은 판정). 보낸 지 {@link StockChatRules#DELETE_WINDOW}(1시간)가 지나면 403 {@code CHAT_DELETE_EXPIRED}.</li>
 *   <li><b>운영진</b>: 시간과 상관없이 누구 메시지든 — 영구 차단과 같은 기준({@link StockChatRestrictionService#canDeleteAny}, 힘이 살아 있는 운영자 회원 계정).
 *       주식 게시판 스텝은 남의 메시지를 지울 수 없다. 운영진이 자기 메시지를 지우면 본인 삭제({@code AUTHOR})로 적는다(1시간이 지나도 된다).</li>
 *   <li><b>지우기</b> = 관리자 가리기와 같은 흐름: 행 잠금 → 내용 · 이미지 · 인용 비우기({@link StockChatMessageEntity#deleteByAuthor} · {@link StockChatMessageEntity#deleteByStaff}) →
 *       붙은 이미지 줄 지우기 → {@code pg_notify(h:<ID>)}(공개 서버들이 SSE {@code {type:'hidden', id, hiddenBy}} 를 보낸다) → 커밋 뒤 이미지 파일 지우기. 되돌리기 없음.</li>
 *   <li><b>이미 가려진 메시지</b>: 권한이 있으면 그대로 성공(멱등 — 그때의 {@code hiddenBy}, 감사 · 알림 없음).</li>
 *   <li><b>감사</b>: 운영진이 남의 메시지를 지울 때만 {@code STOCK_CHAT_DELETE}(행위자 회원, 대상 STOCK/{@code chat:<ID>}). 본인 삭제는 남기지 않는다.</li>
 * </ul>
 *
 * <p>검사 차례: 메시지 없음(틀린 ID 포함) 404 {@code STOCK_CHAT_NOT_FOUND} → 본인도 운영진도 아님 403 {@code FORBIDDEN} → (이미 가려짐이면 성공) →
 * 본인인데 1시간 지남(운영진 아님) 403 {@code CHAT_DELETE_EXPIRED}.
 */
@Service
public class StockChatDeleteService {

    private static final Logger log = LoggerFactory.getLogger(StockChatDeleteService.class);

    private final StockChatMessageRepository messages;
    private final StockChatStore store;
    private final StockChatRestrictionService restrictions;
    private final ImageStorage storage;
    private final AuditLogService audit;
    private final Clock clock;
    private final TransactionTemplate tx;

    public StockChatDeleteService(StockChatMessageRepository messages, StockChatStore store, StockChatRestrictionService restrictions, ImageStorage storage,
                                  AuditLogService audit, ObjectProvider<Clock> clocks, PlatformTransactionManager transactions) {
        this.messages = messages;
        this.store = store;
        this.restrictions = restrictions;
        this.storage = storage;
        this.audit = audit;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
        this.tx = new TransactionTemplate(transactions);
    }

    /** 커밋 결과 — 화면 답 + 커밋 뒤 지울 이미지 파일 키(없으면 null) */
    private record Done(StockChatDeletedView view, String imageKey) {
    }

    /**
     * @param userId      로그인 회원(손님이면 null)
     * @param guestId     손님 브라우저 ID(회원이면 보지 않는다 — 꼴이 틀리면 없는 것으로)
     * @param messageIdText 경로의 메시지 ID
     * @param ip          요청 IP(감사)
     */
    public StockChatDeletedView delete(Long userId, String guestId, String messageIdText, String ip) {
        Long id = parseId(messageIdText);
        if (id == null) {
            throw StockChatRestrictException.messageNotFound();
        }
        String viewerGuest = userId == null && StockChatRules.validGuestId(guestId) ? guestId : null;
        Done done = tx.execute(st -> {
            StockChatMessageEntity m = messages.findWithLockById(id).orElseThrow(StockChatRestrictException::messageNotFound);
            boolean mine = StockChatViews.mine(m.getAuthorId(), m.getGuestId(), userId, viewerGuest);
            // 운영진 판단은 필요할 때만(남의 메시지 · 본인인데 1시간 지남) — 손님은 늘 아니다
            if (!mine && !restrictions.canDeleteAny(userId)) {
                throw new CommonException(ErrorCode.FORBIDDEN);
            }
            if (m.isHidden()) {
                return new Done(new StockChatDeletedView(Long.toString(id), StockChatMessageEntity.publicHiddenBy(true, m.getHiddenKind())), null);
            }
            Instant now = clock.instant();
            if (mine && now.isAfter(m.getCreatedAt().plus(StockChatRules.DELETE_WINDOW)) && !restrictions.canDeleteAny(userId)) {
                throw new StockChatForbiddenException(StockChatForbiddenException.DELETE_EXPIRED);
            }
            Long imageId = m.getImageId();
            if (mine) {
                m.deleteByAuthor(userId, now);
            } else {
                m.deleteByStaff(userId, now);
            }
            messages.update(m);
            String key = null;
            if (imageId != null) {
                key = store.imageKey(imageId).orElse(null);
                store.deleteImage(imageId);
            }
            if (!mine) {
                audit.record(AuditEvent.byMember(userId, ip, AuditActions.STOCK_CHAT_DELETE, AuditResult.SUCCESS)
                        .target(StockChatRestrictionService.AUDIT_TARGET, "chat:" + id).with("image", imageId != null)
                        .with("target", m.getAuthorId() != null ? "member:" + m.getAuthorId() : "guest:" + m.getGuestCode())
                        .with("createdAt", m.getCreatedAt().toString()));
            }
            store.notify("h:" + id);
            return new Done(new StockChatDeletedView(Long.toString(id), StockChatMessageEntity.publicHiddenBy(true, m.getHiddenKind())), key);
        });
        if (done.imageKey() != null) {
            try {
                storage.delete(done.imageKey());
            } catch (RuntimeException e) {
                log.warn("지운 주식 채팅 메시지의 이미지 파일을 지우지 못했다 messageId={}", id);
            }
        }
        return done.view();
    }

    private static Long parseId(String raw) {
        if (raw == null || !raw.strip().matches("\\d{1,19}")) {
            return null;
        }
        try {
            return Long.parseLong(raw.strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
