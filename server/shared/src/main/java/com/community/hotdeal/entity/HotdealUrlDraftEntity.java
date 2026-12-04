package com.community.hotdeal.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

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
    public static final int IMAGE_URL_MAX = 1000;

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

    /** 코드 줄(쿠팡 파트너스 HTML 코드·페이지 소스)의 원본 값(shared V296) — {@code {"title","imageUrl","dealPrice","normalPrice","stockState"}}, 일반 주소 줄은 null */
    @JdbcTypeCode(SqlTypes.JSON)
    private String snippet;

    /** 만드는 일이 AI 소개를 부를지(shared V299) — 거짓이면 소개를 비운다. 다시 시도도 이 값을 따른다 */
    private boolean useAi;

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

    /**
     * 운영자가 붙인 주소 한 줄 — 만드는 중으로
     *
     * @param useAi 만드는 일이 AI 소개를 부를지(거짓이면 소개를 비운다)
     */
    public static HotdealUrlDraftEntity generating(long id, String sourceUrl, String productHost, long boardId, long operatorId, boolean useAi, Instant now) {
        HotdealUrlDraftEntity e = new HotdealUrlDraftEntity();
        e.id = id;
        e.useAi = useAi;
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

    /**
     * 쿠팡 파트너스 HTML 코드 줄의 원본 값(hotdeal-url-draft-contract 「쿠팡 파트너스 HTML 코드 붙여넣기」) — {@code snippet}(jsonb, shared V296) 칸에
     * {@code {"title":…,"imageUrl":…}} 로 담는다. 만든 뒤에도 지우지 않는다(다시 시도해도 코드 줄로 만든다). 응답에는 내보내지 않는다.
     *
     * @param title       상품 이름(없으면 null)
     * @param imageUrl    외부 그림 주소(https, 없으면 null) — 만드는 일이 우리 서버 OG 사본으로 복사한다
     * @param dealPrice   딜가(원, 없으면 null — 「페이지 소스로 만들기」가 소스에서 읽은 값). 만드는 일이 딜 칸에 그대로 채운다
     * @param normalPrice 정상가(원, 없으면 null)
     * @param stockState  재고({@code UNKNOWN·IN_STOCK·LOW·SOLD_OUT}, 없으면 null)
     */
    public record Snippet(String title, String imageUrl, Long dealPrice, Long normalPrice, String stockState) {
    }

    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** 쿠팡 파트너스 HTML 코드 한 줄 — 만드는 중으로(원본 값을 담아 둔다. 제목·그림이 둘 다 없어도 코드 줄이다 — 페이지를 읽지 않는다) */
    public static HotdealUrlDraftEntity generatingFromSnippet(long id, String sourceUrl, String productHost, long boardId, long operatorId, Snippet snippet,
                                                              boolean useAi, Instant now) {
        HotdealUrlDraftEntity e = generating(id, sourceUrl, productHost, boardId, operatorId, useAi, now);
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("title", snippet.title());
        value.put("imageUrl", snippet.imageUrl());
        value.put("dealPrice", snippet.dealPrice());
        value.put("normalPrice", snippet.normalPrice());
        value.put("stockState", snippet.stockState());
        e.snippet = JSON.writeValueAsString(value);
        return e;
    }

    /** 코드 줄의 원본 값(일반 주소 줄은 null) — 상태와 무관하게 칸 그대로 */
    public Snippet snippet() {
        if (snippet == null) {
            return null;
        }
        try {
            JsonNode node = JSON.readTree(snippet);
            if (node == null || !node.isObject()) {
                return null;
            }
            return new Snippet(text(node.get("title")), text(node.get("imageUrl")), number(node.get("dealPrice")), number(node.get("normalPrice")),
                    text(node.get("stockState")));
        } catch (JacksonException e) {
            return null;
        }
    }

    /** 0 이상 정수만(V296 때 담은 줄엔 칸이 없다 — null) */
    private static Long number(JsonNode node) {
        return node == null || !node.isIntegralNumber() || !node.canConvertToLong() || node.longValue() < 0 ? null : node.longValue();
    }

    private static String text(JsonNode node) {
        return node == null || !node.isString() || node.asString().isBlank() ? null : node.asString();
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

    /** 링크 바꾸기(검수 대기만 — 부르는 쪽이 상태를 본다) — 처음에 제휴 링크를 빠뜨렸을 때. 딜 칸은 그대로, 게시는 이 주소·체인으로 다시 판정한다 */
    public void relink(String sourceUrl, String productHost, String finalHost, List<String> chainHosts, boolean affiliate, Instant now) {
        this.sourceUrl = sourceUrl;
        link(productHost, finalHost, chainHosts, affiliate);
        this.updatedAt = now;
    }

    /** 게시한 글을 고쳤다 — 초안의 딜 칸·주소·링크를 글과 맞춘다(게시됨 그대로, 부르는 쪽이 상태를 본다) */
    public void editPublished(Deal deal, String sourceUrl, String productHost, String finalHost, List<String> chainHosts, boolean affiliate, Instant now) {
        apply(deal);
        this.sourceUrl = sourceUrl;
        link(productHost, finalHost, chainHosts, affiliate);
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

    public boolean isUseAi() {
        return useAi;
    }
}
