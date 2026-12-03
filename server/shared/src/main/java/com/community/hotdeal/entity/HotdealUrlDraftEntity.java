package com.community.hotdeal.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 주소로 핫딜 쓰기 초안 한 건 — {@code hotdeal_url_drafts}(shared V295, docs/features/hotdeal-url-draft-contract.md). 운영자가 붙인 상품 주소 한 줄이다.
 * 관리자 서버가 만드는 일(링크 판정 → 페이지 읽기 → AI 소개)을 끝내면 {@link #resolve}·{@link #fail}, 운영자가 고치면 {@link #edit}, 게시하면 {@link #publish}.
 * 만드는 일 집기({@code claimed_at}·{@code attempts})는 조건부 UPDATE 로만 바꾼다(관리자 서버 {@code HotdealUrlDraftQueries#claim}).
 */
@Entity
@Table(name = "hotdeal_url_drafts")
public class HotdealUrlDraftEntity {

    public static final String SHORTENER_BLOCKED = "SHORTENER_BLOCKED";
    public static final String BLOCKED_DOMAIN = "BLOCKED_DOMAIN";
    public static final String FETCH_FAILED = "FETCH_FAILED";
    public static final String NOT_PRODUCT = "NOT_PRODUCT";
    /** 칸 길이 상한(표와 같다) */
    public static final int TITLE_MAX = 300;
    public static final int STORE_NAME_MAX = 100;
    public static final int NOTE_MAX = 300;
    public static final int BODY_MAX = 20_000;

    @Id
    private Long id;

    @Enumerated(EnumType.STRING)
    private HotdealUrlDraftStatus status;

    private String sourceUrl;
    private String productHost;
    private String finalHost;

    @JdbcTypeCode(SqlTypes.ARRAY)
    private String[] chainHosts;

    private boolean affiliate;
    private Long boardId;
    private String title;
    private String storeName;
    private Long dealPrice;
    private Long normalPrice;
    private Long shippingFee;
    private Instant endsAt;
    private String stockState;
    private String priceBasisKind;
    private boolean dutyIncluded;
    private String priceBasis;
    private String couponNote;
    private Long prefixId;
    private String body;
    private String imageUrl;
    private Long ogImageId;
    private String failureCode;
    private int attempts;
    private Instant claimedAt;
    private Long createdBy;
    private Instant createdAt;
    private Instant updatedAt;
    private Long publishedPostId;
    private Instant publishedAt;
    private Long publishedBy;
    private Long authorMemberId;

    @JdbcTypeCode(SqlTypes.JSON)
    private String publishChecks;

    protected HotdealUrlDraftEntity() {
    }

    /**
     * 딜 칸(운영자가 고치는 값) — 회원 핫딜과 같은 칸 + 제목·말머리·소개. 빈 값은 null(제목·몰 이름·소개는 빈 글자).
     *
     * @param ogImageId 그림이 우리 OG 사본이면 그 ID(없으면 null)
     */
    public record Deal(String title, String imageUrl, Long ogImageId, String storeName, Long dealPrice, Long normalPrice, Long shippingFee, Instant endsAt,
                       String stockState, String priceBasisKind, boolean dutyIncluded, String priceBasis, String couponNote, Long prefixId, String body) {
    }

    /** 만드는 일의 결과 — 링크(호스트·체인·제휴)와 읽은 딜 칸 */
    public record Resolved(String productHost, String finalHost, List<String> chainHosts, boolean affiliate, Deal deal) {
    }

    /** 운영자가 붙인 주소 한 줄 — 만드는 중으로 */
    public static HotdealUrlDraftEntity generating(long id, String sourceUrl, String productHost, long boardId, long operatorId, Instant now) {
        HotdealUrlDraftEntity e = new HotdealUrlDraftEntity();
        e.id = id;
        e.status = HotdealUrlDraftStatus.GENERATING;
        e.sourceUrl = sourceUrl;
        e.productHost = productHost;
        e.chainHosts = new String[0];
        e.boardId = boardId;
        e.title = "";
        e.storeName = "";
        e.stockState = PostDealEntity.STOCK_UNKNOWN;
        e.body = "";
        e.createdBy = operatorId;
        e.createdAt = now;
        e.updatedAt = now;
        return e;
    }

    /** 만들기 끝 — 검수 대기(가격을 못 읽었으면 딜가 null, AI 가 실패했으면 소개 빈칸) */
    public void resolve(Resolved r, Instant now) {
        link(r.productHost(), r.finalHost(), r.chainHosts(), r.affiliate());
        apply(r.deal());
        this.status = HotdealUrlDraftStatus.PENDING;
        this.failureCode = null;
        this.claimedAt = null;
        this.updatedAt = now;
    }

    /** 만들기 실패(까닭 코드) — 알게 된 링크는 남긴다 */
    public void fail(String code, String productHost, String finalHost, List<String> chainHosts, boolean affiliate, Instant now) {
        link(productHost == null ? this.productHost : productHost, finalHost, chainHosts, affiliate);
        this.status = HotdealUrlDraftStatus.FAILED;
        this.failureCode = code;
        this.claimedAt = null;
        this.updatedAt = now;
    }

    /** 실패 줄 다시 시도 — 만드는 중으로(집은 횟수를 새로 센다) */
    public void retry(Instant now) {
        this.status = HotdealUrlDraftStatus.GENERATING;
        this.failureCode = null;
        this.attempts = 0;
        this.claimedAt = null;
        this.updatedAt = now;
    }

    /** 고친 칸 저장(검수 대기만 — 부르는 쪽이 상태를 본다) */
    public void edit(Deal deal, Instant now) {
        apply(deal);
        this.updatedAt = now;
    }

    public void discard(Instant now) {
        this.status = HotdealUrlDraftStatus.DISCARDED;
        this.claimedAt = null;
        this.updatedAt = now;
    }

    /** 게시 — 게시한 딜 칸 · 글 · 글쓴이 · 게시한 운영자 · 확인 셋(JSON) */
    public void publish(Deal deal, long postId, long authorMemberId, long operatorId, String checksJson, Instant now) {
        apply(deal);
        this.status = HotdealUrlDraftStatus.PUBLISHED;
        this.publishedPostId = postId;
        this.publishedAt = now;
        this.publishedBy = operatorId;
        this.authorMemberId = authorMemberId;
        this.publishChecks = checksJson;
        this.updatedAt = now;
    }

    private void link(String productHost, String finalHost, List<String> chainHosts, boolean affiliate) {
        this.productHost = productHost;
        this.finalHost = finalHost;
        this.chainHosts = chainHosts == null ? new String[0] : chainHosts.toArray(String[]::new);
        this.affiliate = affiliate;
    }

    private void apply(Deal d) {
        this.title = d.title() == null ? "" : d.title();
        this.imageUrl = d.imageUrl();
        this.ogImageId = d.ogImageId();
        this.storeName = d.storeName() == null ? "" : d.storeName();
        this.dealPrice = d.dealPrice();
        this.normalPrice = d.normalPrice();
        this.shippingFee = d.shippingFee();
        this.endsAt = d.endsAt();
        this.stockState = d.stockState() == null ? PostDealEntity.STOCK_UNKNOWN : d.stockState();
        this.priceBasisKind = d.priceBasisKind();
        this.dutyIncluded = d.dutyIncluded();
        this.priceBasis = d.priceBasis();
        this.couponNote = d.couponNote();
        this.prefixId = d.prefixId();
        this.body = d.body() == null ? "" : d.body();
    }

    /** 지금 딜 칸 */
    public Deal deal() {
        return new Deal(title, imageUrl, ogImageId, storeName, dealPrice, normalPrice, shippingFee, endsAt, stockState, priceBasisKind, dutyIncluded, priceBasis,
                couponNote, prefixId, body);
    }

    public Long getId() {
        return id;
    }

    public HotdealUrlDraftStatus getStatus() {
        return status;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public String getProductHost() {
        return productHost;
    }

    public String getFinalHost() {
        return finalHost;
    }

    public List<String> getChainHosts() {
        return chainHosts == null ? List.of() : Arrays.asList(chainHosts.clone());
    }

    public boolean isAffiliate() {
        return affiliate;
    }

    public Long getBoardId() {
        return boardId;
    }

    public String getFailureCode() {
        return failureCode;
    }

    public int getAttempts() {
        return attempts;
    }

    public Instant getClaimedAt() {
        return claimedAt;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getPublishedPostId() {
        return publishedPostId;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }

    public Long getPublishedBy() {
        return publishedBy;
    }

    public Long getAuthorMemberId() {
        return authorMemberId;
    }

    public String getPublishChecks() {
        return publishChecks;
    }
}
