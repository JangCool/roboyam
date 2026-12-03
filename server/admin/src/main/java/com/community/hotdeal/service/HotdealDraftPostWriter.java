package com.community.hotdeal.service;

import com.community.audit.dto.AuditActions;
import com.community.audit.dto.AuditEvent;
import com.community.audit.entity.AuditResult;
import com.community.audit.service.AuditLogService;
import com.community.board.dto.BoardActor;
import com.community.board.dto.BoardCatalogSnapshot;
import com.community.board.dto.BoardPrefixInfo;
import com.community.board.dto.BoardSecurityValues;
import com.community.board.dto.ContentBody;
import com.community.board.dto.EffectiveBoard;
import com.community.board.exception.BlockedWordException;
import com.community.board.service.BoardAccessPolicy;
import com.community.board.service.BoardActorResolver;
import com.community.board.service.BoardCatalog;
import com.community.board.service.ContentRules;
import com.community.comment.service.CommentWriteRules;
import com.community.emoticon.service.EmoticonGuard;
import com.community.hotdeal.dto.request.DealImageInput;
import com.community.hotdeal.dto.request.DealInput;
import com.community.hotdeal.dto.request.HotdealUrlDraftRequest;
import com.community.hotdeal.entity.HotdealUrlDraftEntity;
import com.community.hotdeal.entity.HotdealUrlDraftStatus;
import com.community.hotdeal.entity.PostDealEntity;
import com.community.hotdeal.exception.HotdealDraftAuthorUnavailableException;
import com.community.hotdeal.exception.HotdealDraftDailyLimitException;
import com.community.hotdeal.exception.HotdealDraftNotFoundException;
import com.community.hotdeal.exception.HotdealDraftStateChangedException;
import com.community.hotdeal.repository.master.DealSettingsStore;
import com.community.hotdeal.repository.master.HotdealUrlDraftQueries;
import com.community.hotdeal.repository.master.HotdealUrlDraftRepository;
import com.community.hotdeal.repository.master.PostDealRepository;
import com.community.operator.service.OperatorMemberAccountService;
import com.community.permission.dto.AdminActor;
import com.community.post.entity.ContentFormat;
import com.community.post.entity.PostEntity;
import com.community.post.repository.master.PostRepository;
import com.community.post.service.PostContentFields;
import com.community.post.service.PostWriteRules;
import com.community.post.service.WriterPromotion;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import com.community.zconfiguration.message.MessageRef;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 주소로 핫딜 쓰기의 게시 — 운영자 회원 계정 이름으로 핫딜 글(글 + {@code post_deals})을 쓴다(hotdeal-url-draft-contract 「권한·정책」). 공개 사이트 글쓰기
 * (api {@code PostWriteService#create})와 <b>같은 판정 부품</b>을 부른다 — AI 회원 쓰기({@code AiContentWriter})와 같은 방식:
 * 쓰기 판정({@link BoardAccessPolicy#writeBlocked} — 핫딜 게시판 쓰기 자격 포함)·게시판 제재({@link PostWriteRules#requireNotRestricted})·글 칸({@link PostContentFields})·
 * 말머리 필수({@link PostWriteRules#checkRequired})·로보티콘({@link EmoticonGuard})·금칙어·가림({@link ContentRules})·같은 글 반복({@link PostWriteRules#checkRate}),
 * 딜 칸은 회원 핫딜과 같은 검사({@link DealFieldRules}).
 *
 * <ul>
 *   <li><b>면제</b>: 사이트 작성 간격·하루 글 수({@code checkRate} 의 면제 — 작성자 잠금·같은 글 반복은 본다)와 회원 핫딜 하루 글 수·같은 판매처 간격(api {@code DealWriter#checkRate})은
 *       보지 않고, 대신 이 화면의 하루 상한(핫딜 설정 행을 잠근 아래에서 셈 — 동시에 게시해도 넘지 않는다)을 본다.</li>
 *   <li><b>링크</b>: 운영자는 주소를 고치지 않는다 — 초안이 따라간 리디렉션 체인을 지금 링크 규칙으로 다시 판정(차단이면 {@code fields."deal.productUrl"},
 *       사이트 제휴 방식에서 제휴 링크면 {@code DEAL_MEMBER_AFFILIATE_OFF} — 회원과 같다). 제휴 판정이면 글의 제휴 표시가 켜진다.</li>
 *   <li><b>글</b>: 평문(TEXT) · 글 IP = 게시한 운영자의 IP · <b>글 포인트는 주지 않는다</b>(사용자 2026-12-03 — 운영자 계정이 하루 수십 건 올려도 포인트가 쌓이지 않게) · 즉시 승급 판정은 회원 글과 같다. 칸 오류 경로는 화면에 맞춰 {@code deal.title}·{@code deal.body}·{@code deal.prefixId}.</li>
 *   <li>게시 결과(글 번호·글쓴이·게시한 운영자·확인 셋)는 초안에 남기고 감사 {@code HOTDEAL_DRAFT_PUBLISH}(대상 HOTDEAL_URL_DRAFT · 초안 ID).</li>
 * </ul>
 */
@Component
public class HotdealDraftPostWriter {

    private static final Logger log = LoggerFactory.getLogger(HotdealDraftPostWriter.class);

    private final DealSettingsStore settingsStore;
    private final HotdealUrlDraftQueries queries;
    private final HotdealUrlDraftRepository drafts;
    private final DealFieldRules fieldRules;
    private final OperatorMemberAccountService operatorAccounts;
    private final BoardCatalog catalog;
    private final BoardActorResolver actors;
    private final PostWriteRules postRules;
    private final EmoticonGuard emoticons;
    private final PostRepository posts;
    private final PostDealRepository deals;
    private final WriterPromotion promotion;
    private final AuditLogService audit;
    private final SnowflakeIdGenerator ids;
    private final TransactionTemplate tx;
    private final Clock clock;

    public HotdealDraftPostWriter(DealSettingsStore settingsStore, HotdealUrlDraftQueries queries, HotdealUrlDraftRepository drafts, DealFieldRules fieldRules,
                                  OperatorMemberAccountService operatorAccounts, BoardCatalog catalog, BoardActorResolver actors, PostWriteRules postRules,
                                  EmoticonGuard emoticons, PostRepository posts, PostDealRepository deals, WriterPromotion promotion,
                                  AuditLogService audit, SnowflakeIdGenerator ids, PlatformTransactionManager transactions, ObjectProvider<Clock> clocks) {
        this.settingsStore = settingsStore;
        this.queries = queries;
        this.drafts = drafts;
        this.fieldRules = fieldRules;
        this.operatorAccounts = operatorAccounts;
        this.catalog = catalog;
        this.actors = actors;
        this.postRules = postRules;
        this.emoticons = emoticons;
        this.posts = posts;
        this.deals = deals;
        this.promotion = promotion;
        this.audit = audit;
        this.ids = ids;
        this.tx = new TransactionTemplate(transactions);
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    /** 검사를 마친 게시 — 저장 트랜잭션에 넘긴다 */
    public record Prepared(long authorId, BoardCatalogSnapshot snapshot, EffectiveBoard board, Long prefixId, String title, ContentBody content, boolean adult,
                           boolean hasImage, DealFieldRules.Result deal, HotdealUrlDraftEntity.Deal saved) {
    }

    /**
     * 트랜잭션 밖의 검사(공개 글쓰기와 같은 차례) — 글쓴이 → 하루 상한(미리) → 게시판·쓰기 판정 → 딜 칸 + 글 칸(모아 한 번에 400) → 로보티콘 → 금칙어.
     *
     * @param in     게시 요청의 딜 칸(그대로)
     * @param shaped 모양 검사를 마친 딜 칸(그림은 OG 사본으로 확인한 것)
     */
    public Prepared prepare(HotdealUrlDraftEntity draft, HotdealUrlDraftRequest.Deal in, HotdealUrlDraftEntity.Deal shaped, Instant now) {
        DealSettingsStore.UrlDraftSettings settings = settingsStore.urlDraft();
        Long authorId = settings.authorMemberId();
        if (authorId == null || !operatorAccounts.isActiveOperatorAccount(authorId)) {
            throw new HotdealDraftAuthorUnavailableException();
        }
        if (queries.countPublishedSince(HotdealUrlDraftAdminService.dayStart(now)) >= settings.dailyLimit()) {
            throw new HotdealDraftDailyLimitException(settings.dailyLimit());
        }
        BoardCatalogSnapshot s = catalog.snapshot();
        EffectiveBoard b = s.board(draft.getBoardId()).filter(HotdealUrlDraftAdminService::dealBoard).orElse(null);
        if (b == null) {
            throw ValidationException.of("boardId", new MessageRef("hotdeal.draft.board.invalid"));
        }
        BoardActor actor = actors.resolve(authorId, s);
        if (actor.guest()) {
            throw new HotdealDraftAuthorUnavailableException();
        }
        actor = operatorAuthor(actor);
        PostWriteRules.requireWritable(BoardAccessPolicy.writeBlocked(b, actor, s), b, s); // 핫딜 게시판 쓰기 자격(이메일 인증·등급·정지)도 이 판정이 본다
        PostWriteRules.requireNotRestricted(actor, b.id());
        BoardSecurityValues sec = s.security();

        Map<String, MessageRef> fields = new LinkedHashMap<>();
        DealImageInput image = shaped.imageUrl() == null ? null : new DealImageInput(shaped.imageUrl(), PostDealEntity.IMAGE_OG, null, null);
        DealInput input = new DealInput(in.storeName(), draft.getSourceUrl(), in.normalPrice(), in.dealPrice(), in.shippingFee(), in.couponNote(), in.priceBasisKind(),
                in.dutyIncluded(), in.priceBasis(), in.endsAt(), in.stockState(), null, image);
        List<String> chain = draft.getChainHosts();
        DealFieldRules.Result deal = fieldRules.check(input, null, authorId, null, chain.isEmpty() ? null : chain, now, fields);

        Map<String, MessageRef> postFields = new LinkedHashMap<>();
        PostContentFields.Cleaned c = PostContentFields.check(b, actor.staffOf(b.id()), CommentWriteRules.writer(actor, b, s), null,
                shaped.prefixId() == null ? null : Long.toString(shaped.prefixId()), shaped.title(), ContentFormat.TEXT.name(), shaped.body(), null, sec, postFields);
        if (shaped.prefixId() != null && !postFields.containsKey("prefixId") && b.prefix(shaped.prefixId()).map(BoardPrefixInfo::adultOnly).orElse(false)) {
            postFields.put("prefixId", new MessageRef("board.content.prefix.unknown")); // 이 화면은 19금 글을 쓰지 않는다
        }
        PostWriteRules.checkRequired(b, c.prefixId(), 0, postFields);
        EmoticonGuard.countInto(c.body().content(), "content", postFields);
        postFields.forEach((key, message) -> fields.putIfAbsent(dealPath(key), message));
        if (!fields.isEmpty() || deal == null) {
            throw new ValidationException(fields);
        }
        emoticons.requireOwned(authorId, c.body().content());
        Optional<String> word = ContentRules.blockedWord(sec, c.title(), c.body().wordsHaystack());
        if (word.isPresent()) {
            throw new BlockedWordException(word.get());
        }
        return new Prepared(authorId, s, b, c.prefixId(), ContentRules.mask(sec, c.title()), c.body().masked(sec), c.adult(), c.hasImage(), deal, shaped);
    }

    /**
     * 글쓴이는 힘이 살아 있는 운영자 회원 계정이다(위에서 확인) — 이 게시에서만 이메일 인증 조건을 면제한다(operator-member-account-contract 「로그인 없는 운영 계정 만들기(2026-12-03)」:
     * 이메일 없는 「로그인 없이」 계정·인증 전 「새 계정 만들기」 계정도 글쓴이가 된다). 공개 사이트 판정({@link BoardActorResolver})은 그대로다. 정지·제재·등급 판정은 바꾸지 않는다.
     */
    private static BoardActor operatorAuthor(BoardActor actor) {
        if (actor.emailVerified()) {
            return actor;
        }
        return new BoardActor(actor.userId(), actor.gradeKey(), actor.gradeLevel(), true, actor.restricted(), actor.business(), actor.permissions(),
                actor.staffBoardIds(), actor.writeRestrictions());
    }

    /**
     * 저장 — 한 트랜잭션:핫딜 설정 행 잠금(글쓴이가 그사이 바뀌었으면 409 · 하루 상한 429) → 초안 줄 잠금(검수 대기가 아니면 409) → 작성자 잠금·같은 글 반복 → 글 · 딜 · 그림 붙이기 ·
     * 초안 게시 → 감사(글 포인트 없음). 커밋 뒤 즉시 승급.
     *
     * @return 새 글 ID
     */
    public long publish(AdminActor actor, long draftId, Prepared p, String checksJson) {
        long postId = ids.nextId();
        long authorId = p.authorId();
        EffectiveBoard b = p.board();
        ContentBody content = p.content();
        tx.executeWithoutResult(status -> {
            Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
            DealSettingsStore.UrlDraftSettings locked = settingsStore.lockUrlDraft(); // 이 트랜잭션의 첫 읽기 — 동시 게시가 여기서 줄을 선다
            if (!Objects.equals(locked.authorMemberId(), authorId)) {
                throw new HotdealDraftStateChangedException();
            }
            if (queries.countPublishedSince(HotdealUrlDraftAdminService.dayStart(now)) >= locked.dailyLimit()) {
                throw new HotdealDraftDailyLimitException(locked.dailyLimit());
            }
            HotdealUrlDraftEntity draft = drafts.findWithLockById(draftId).orElseThrow(HotdealDraftNotFoundException::new);
            if (draft.getStatus() != HotdealUrlDraftStatus.PENDING) {
                throw new HotdealDraftStateChangedException();
            }
            postRules.checkRate(p.snapshot(), authorId, actor.ip(), p.title(), content.plain(), now, true); // 간격·하루 글 수 면제 — 작성자 잠금·같은 글 반복은 본다
            PostEntity created = PostEntity.create(postId, b.id(), p.prefixId(), authorId, null, null, actor.ip(), p.title(), content.format(), content.content(),
                    content.plain(), p.adult(), p.hasImage(), now);
            created.initOps(PostWriteRules.secretOnCreate(b, null), b.statusEnabled());
            if (b.anonymous()) {
                created.markAnonymous(); // 익명 게시판 — 공개 글쓰기와 같다
            }
            posts.persist(created);
            emoticons.recordUse(authorId, content.content());
            deals.persist(PostDealEntity.create(postId, b.id(), authorId, p.deal().values(), p.deal().link(), now));
            fieldRules.attachImage(postId, p.deal().values(), now);
            draft.publish(p.saved(), postId, authorId, actor.operatorId(), checksJson, now);
            audit.record(AuditEvent.byOperator(actor.operatorId(), actor.ip(), AuditActions.HOTDEAL_DRAFT_PUBLISH, AuditResult.SUCCESS)
                    .target(HotdealUrlDraftAdminService.TARGET, Long.toString(draftId)).with("postId", Long.toString(postId)).with("boardId", Long.toString(b.id()))
                    .with("authorMemberId", Long.toString(authorId)).with("productHost", draft.getProductHost()).with("affiliate", p.deal().values().affiliate())
                    .with("checks", Map.of("lowestPrice", true, "finalPrice", true, "endsAt", true)));
        });
        promotion.afterWrite(authorId); // 커밋 뒤 — 활동 수 조건 즉시 승급(실패해도 글은 그대로)
        log.info("주소로 핫딜 쓰기 — 게시 draftId={} postId={} authorId={} by operatorId={}", draftId, postId, authorId, actor.operatorId());
        return postId;
    }

    /** 글 칸 오류 경로 → 화면의 딜 칸 경로 */
    static String dealPath(String key) {
        return switch (key) {
            case "title" -> "deal.title";
            case "content", "contentFormat" -> "deal.body";
            case "prefix", "prefixId" -> "deal.prefixId";
            default -> "deal." + key;
        };
    }
}
