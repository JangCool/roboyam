package com.community.hotdeal.service;

import com.community.audit.dto.AuditActions;
import com.community.audit.dto.AuditEvent;
import com.community.audit.entity.AuditResult;
import com.community.audit.service.AuditLogService;
import com.community.hotdeal.dto.request.DealImageInput;
import com.community.hotdeal.dto.request.DealInput;
import com.community.hotdeal.dto.request.HotdealUrlDraftRequest;
import com.community.hotdeal.entity.HotdealUrlDraftEntity;
import com.community.hotdeal.entity.HotdealUrlDraftStatus;
import com.community.hotdeal.entity.PostDealEntity;
import com.community.hotdeal.entity.PostDealRevisionEntity;
import com.community.hotdeal.exception.HotdealDraftDealEndedException;
import com.community.hotdeal.exception.HotdealDraftNotFoundException;
import com.community.hotdeal.exception.HotdealDraftStateChangedException;
import com.community.hotdeal.repository.master.HotdealUrlDraftRepository;
import com.community.hotdeal.repository.master.PostDealRepository;
import com.community.permission.dto.AdminActor;
import com.community.post.entity.PostEntity;
import com.community.post.repository.master.PostRepository;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.message.MessageRef;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 「주소로 핫딜 쓰기」로 <b>게시한 글</b>의 딜 칸 고치기(2026-12-04 사용자 「게시되더라도 수정할 수 있게」 → 「그렇게 만들어」) — 게시된 초안 서랍에서 고친 딜 칸·링크를 실제 글에 반영한다.
 *
 * <ul>
 *   <li><b>대상</b>: 이 화면으로 게시한 초안(PUBLISHED · 글 번호 있음)의 글만. 회원이 쓴 핫딜 글은 여기서 고칠 수 없다. 글이 없거나 지워졌으면 409 {@code HOTDEAL_DRAFT_STATE_CHANGED}.</li>
 *   <li><b>검사</b>: 회원 글 고치기와 같은 {@link DealFieldRules#check}(지금 딜 기준 — 링크를 그대로 두면 지금 규칙이 차단이어도 저장, 바꾸면 다시 판정해 차단·단축 주소는 칸 오류).
 *       바꾼 링크의 호스트는 초안 링크 바꾸기와 같은 {@link HotdealUrlDraftReader#judgeLink}(로그인 화면 꼬리 뗌)로 얻는다. 종료된 딜은 409 {@code DEAL_ENDED}(기간 종료는 고칠 수 있다).</li>
 *   <li><b>저장</b>: 한 트랜잭션 — 딜 줄 잠금 → {@link DealEditApplier}(회원 고치기와 같은 저장: 수정 이력은 글쓴이 자리 {@code AUTHOR} · 종료 보상 · 판매처 바뀜 알림 · 이미지) →
 *       초안의 딜 칸·주소도 맞춤 → 감사 {@code HOTDEAL_DRAFT_POST_EDIT}(대상 HOTDEAL_URL_DRAFT · 초안 ID — {@code postId}·바뀐 칸 {@code fields}). 제목·소개·말머리는 여기서 고치지 않는다.</li>
 * </ul>
 */
@Component
public class HotdealDraftPostEditor {

    private static final Logger log = LoggerFactory.getLogger(HotdealDraftPostEditor.class);

    private final HotdealUrlDraftRepository drafts;
    private final PostRepository posts;
    private final PostDealRepository deals;
    private final DealFieldRules fieldRules;
    private final DealEditApplier editApplier;
    private final HotdealUrlDraftReader reader;
    private final AuditLogService audit;
    private final TransactionTemplate tx;
    private final Clock clock;

    public HotdealDraftPostEditor(HotdealUrlDraftRepository drafts, PostRepository posts, PostDealRepository deals, DealFieldRules fieldRules, DealEditApplier editApplier,
                                  HotdealUrlDraftReader reader, AuditLogService audit, PlatformTransactionManager transactions, ObjectProvider<Clock> clocks) {
        this.drafts = drafts;
        this.posts = posts;
        this.deals = deals;
        this.fieldRules = fieldRules;
        this.editApplier = editApplier;
        this.reader = reader;
        this.audit = audit;
        this.tx = new TransactionTemplate(transactions);
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    /**
     * @param in     요청의 딜 칸(그대로)
     * @param shaped 모양 검사를 마친 딜 칸(그림은 OG 사본으로 확인한 것)
     * @param url    새 링크(앞뒤 공백 뗌) — null 이면 지금 글의 링크 그대로
     */
    public void edit(AdminActor actor, long draftId, HotdealUrlDraftRequest.Deal in, HotdealUrlDraftEntity.Deal shaped, String url) {
        Instant now = clock.instant();
        HotdealUrlDraftEntity draft = drafts.findById(draftId).orElseThrow(HotdealDraftNotFoundException::new);
        if (draft.getStatus() != HotdealUrlDraftStatus.PUBLISHED || draft.getPublishedPostId() == null) {
            throw new HotdealDraftStateChangedException();
        }
        long postId = draft.getPublishedPostId();
        PostEntity post = posts.findById(postId).orElse(null);
        if (post == null || post.isGoneAt(now)) {
            throw new HotdealDraftStateChangedException();
        }
        PostDealEntity current = deals.findById(postId).orElseThrow(HotdealDraftStateChangedException::new);
        if (current.isEnded()) {
            throw new HotdealDraftDealEndedException();
        }
        String link = url == null ? current.getProductUrl() : url;
        boolean linkKept = link.equals(current.getProductUrl());
        List<String> knownHosts = null;
        if (!linkKept) {
            HotdealUrlDraftReader.Read judged = reader.judgeLink(link);
            if (judged.failed()) {
                String key = switch (judged.failureCode()) {
                    case HotdealUrlDraftEntity.SHORTENER_BLOCKED -> "hotdeal.productUrl.shortener";
                    case HotdealUrlDraftEntity.BLOCKED_DOMAIN -> "hotdeal.productUrl.blocked";
                    default -> "hotdeal.productUrl.invalid";
                };
                throw ValidationException.of("deal.productUrl", new MessageRef(key, DealHosts.URL_MAX));
            }
            knownHosts = judged.hosts();
        }
        Map<String, MessageRef> fields = new LinkedHashMap<>();
        DealImageInput image = shaped.imageUrl() == null ? null : new DealImageInput(shaped.imageUrl(), PostDealEntity.IMAGE_OG, null, null);
        DealInput input = new DealInput(in.storeName(), link, in.normalPrice(), in.dealPrice(), in.shippingFee(), in.couponNote(), in.priceBasisKind(),
                in.dutyIncluded(), in.priceBasis(), in.endsAt(), in.stockState(), null, image);
        DealFieldRules.Result checked = fieldRules.check(input, current, post.getAuthorId(), postId, knownHosts, now, fields);
        if (!fields.isEmpty() || checked == null) {
            throw new ValidationException(fields);
        }
        List<String> hosts = knownHosts;
        tx.executeWithoutResult(status -> {
            Instant at = clock.instant().truncatedTo(ChronoUnit.MICROS);
            PostDealEntity locked = deals.findWithLockByPostId(postId).orElseThrow(HotdealDraftStateChangedException::new);
            if (locked.isEnded()) {
                throw new HotdealDraftDealEndedException();
            }
            List<String> changed = DealEditApplier.diff(locked, checked.values()).stream().map(c -> c.get("field")).toList();
            editApplier.apply(locked, checked.values(), checked.link(), PostDealRevisionEntity.BY_AUTHOR, post.getAuthorId(), at);
            HotdealUrlDraftEntity row = drafts.findWithLockById(draftId).orElseThrow(HotdealDraftNotFoundException::new);
            row.editPublished(shaped, link, checked.link().productHost(), checked.link().finalHost(), hosts != null ? hosts : row.getChainHosts(),
                    checked.values().affiliate(), at);
            audit.record(AuditEvent.byOperator(actor.operatorId(), actor.ip(), AuditActions.HOTDEAL_DRAFT_POST_EDIT, AuditResult.SUCCESS)
                    .target(HotdealUrlDraftAdminService.TARGET, Long.toString(draftId)).with("postId", Long.toString(postId)).with("fields", changed));
        });
        log.info("주소로 핫딜 쓰기 — 게시한 글 고치기 draftId={} postId={} by operatorId={}", draftId, postId, actor.operatorId());
    }
}
