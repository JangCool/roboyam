package com.community.stock.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * 주식 채팅 메시지 한 줄({@code stock_chat_messages}, shared V309). 작성자는 회원({@code authorId}) 또는 비회원({@code guestId}·{@code guestCode}) 중 하나.
 * {@code html} 은 서버가 허용 목록으로 다시 정화한 값, {@code text} 는 태그를 뗀 글자. 운영자가 가리면({@link #hide}) 내용·이미지·인용을 비운다(되돌리기 없음).
 */
@Entity
@Table(name = "stock_chat_messages")
public class StockChatMessageEntity {

    /** 가린 쪽(V337 {@code hidden_kind}) — 관리자 서버의 가리기 */
    public static final String HIDDEN_ADMIN = "ADMIN";
    /** 가린 쪽 — 쓴 사람이 지움(회원 · 손님) */
    public static final String HIDDEN_AUTHOR = "AUTHOR";
    /** 가린 쪽 — 공개 사이트의 운영진이 남의 메시지를 지움 */
    public static final String HIDDEN_STAFF = "STAFF";
    /** 본인 삭제 때 {@code hidden_reason} 에 적는 값(관리자 목록의 「사유」에 그대로 보인다) */
    public static final String REASON_AUTHOR_DELETE = "AUTHOR_DELETE";
    /** 운영진 삭제 때 {@code hidden_reason} 에 적는 값 */
    public static final String REASON_STAFF_DELETE = "STAFF_DELETE";
    /**
     * 인용 종류 — 지수 소식(V357). 관리자 서버의 상시 작업 {@code stock-index-feed} 가 연합뉴스 증권 피드의 지수 줄로 글자 없이 카드만 올린다(회원이 보내는 인용에는 없다).
     * {@code quote_ref} = 종류 키(KOSPI_OPEN · KOSPI_CLOSE · KOSDAQ_OPEN · KOSDAQ_CLOSE · NY_CLOSE), {@code quote_tone} = RED(오름) · BLUE(내림) · GRAY(그 밖).
     */
    public static final String QUOTE_INDEX = "INDEX";

    @Id
    private Long id;

    private Long authorId;
    private String guestId;
    private String guestCode;
    /** 비회원 IP 앞자리(V325 — 123.45.*.*, 가린 값만) — 회원 · 예전 메시지는 null */
    private String guestIp;
    private String stockKey;
    private String html;
    private String text;
    private Long imageId;
    private boolean hidden;
    private String hiddenReason;
    /** 가린 운영자 ID(관리자 서버 가리기 — operators) — 공개 사이트 삭제는 null */
    private Long hiddenBy;
    private Instant hiddenAt;
    /** 가린 쪽(V337) — {@link #HIDDEN_ADMIN} · {@link #HIDDEN_AUTHOR} · {@link #HIDDEN_STAFF}, 가리지 않았으면 null */
    private String hiddenKind;
    /** 공개 사이트에서 지운 회원 ID(V337 — 본인 삭제한 회원 · 운영진 회원) — 손님 본인 삭제 · 관리자 가리기는 null */
    private Long hiddenByUser;
    private String ipHash;
    private Instant createdAt;
    /** 인용(shared V317) — 없으면 모두 null */
    private String quoteKind;
    private String quoteRef;
    private String quoteTitle;
    private String quoteSource;
    private String quoteUrl;
    /** 인용 카드 색(RED · AMBER · BLUE · GRAY — null 이면 기본 주 색) */
    private String quoteTone;
    /** 인용 카드 작은 차트(V319 — JSON {@code {type:LINE,points,base}} · {@code {type:GAUGE,value}}, 없으면 null) */
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    private String quoteChart;
    /**
     * 스티커(shared V354 — stock-chat-sticker-contract) — 스티커 메시지면 상품 ID · 보낸 때의 이름 · 그림 값 · 수량 · 가격×수량 · 한 마디 · 위 띠에 머무는 끝 시각, 아니면 모두 null.
     * 상품이 지워지면 {@code stickerId} 만 비고 나머지 스냅숏은 남는다.
     */
    private Long stickerId;
    private String stickerName;
    private String stickerImage;
    private Short stickerQty;
    private Integer stickerPoints;
    private String stickerMessage;
    private Instant stickerPinnedUntil;

    protected StockChatMessageEntity() {
    }

    /** 스티커 붙이기(보낼 때 — 검사는 서비스가 끝냈다). {@code points} = 가격 × 수량 */
    public StockChatMessageEntity sticker(long stickerId, String name, String image, int qty, int points, String message, Instant pinnedUntil) {
        this.stickerId = stickerId;
        this.stickerName = name;
        this.stickerImage = image;
        this.stickerQty = (short) qty;
        this.stickerPoints = points;
        this.stickerMessage = message;
        this.stickerPinnedUntil = pinnedUntil;
        return this;
    }

    /** 회원 메시지 */
    public static StockChatMessageEntity member(long id, long authorId, String stockKey, String html, String text, Long imageId, String ipHash, Instant now) {
        StockChatMessageEntity row = base(id, stockKey, html, text, imageId, ipHash, now);
        row.authorId = authorId;
        return row;
    }

    /** 비회원 메시지 — {@code guestCode} = {@code guestId} 앞 4자 · {@code guestIp} = 가린 IP 앞자리(V325) */
    public static StockChatMessageEntity guest(long id, String guestId, String guestIp, String stockKey, String html, String text, String ipHash, Instant now) {
        StockChatMessageEntity row = base(id, stockKey, html, text, null, ipHash, now);
        row.guestId = guestId;
        row.guestCode = guestId.substring(0, 4);
        row.guestIp = guestIp;
        return row;
    }

    private static StockChatMessageEntity base(long id, String stockKey, String html, String text, Long imageId, String ipHash, Instant now) {
        StockChatMessageEntity row = new StockChatMessageEntity();
        row.id = id;
        row.stockKey = stockKey;
        row.html = html;
        row.text = text;
        row.imageId = imageId;
        row.ipHash = ipHash;
        row.createdAt = now;
        return row;
    }

    /** 인용 붙이기(보낼 때 서버가 확인한 값 — 글 · 공시 하나) */
    public StockChatMessageEntity quote(String kind, String ref, String title, String source, String url, String tone, String chart) {
        this.quoteKind = kind;
        this.quoteRef = ref;
        this.quoteTitle = title;
        this.quoteSource = source;
        this.quoteUrl = url;
        this.quoteTone = tone;
        this.quoteChart = chart;
        return this;
    }

    /** 운영자 가리기(관리자 서버) — 내용·이미지·인용을 비운다. 이미 가렸으면 false(그대로) */
    public boolean hide(String reason, long operatorId, Instant now) {
        if (hidden) {
            return false;
        }
        this.hiddenKind = HIDDEN_ADMIN;
        this.hiddenReason = reason;
        this.hiddenBy = operatorId;
        clear(now);
        return true;
    }

    /** 쓴 사람이 지움(공개 사이트) — 가리기와 같이 비운다. {@code memberId} = 회원이면 그 ID, 손님이면 null. 이미 가렸으면 false(그대로) */
    public boolean deleteByAuthor(Long memberId, Instant now) {
        if (hidden) {
            return false;
        }
        this.hiddenKind = HIDDEN_AUTHOR;
        this.hiddenReason = REASON_AUTHOR_DELETE;
        this.hiddenByUser = memberId;
        clear(now);
        return true;
    }

    /** 운영진(운영자 회원 계정)이 남의 메시지를 지움(공개 사이트) — 가리기와 같이 비운다. 이미 가렸으면 false(그대로) */
    public boolean deleteByStaff(long memberId, Instant now) {
        if (hidden) {
            return false;
        }
        this.hiddenKind = HIDDEN_STAFF;
        this.hiddenReason = REASON_STAFF_DELETE;
        this.hiddenByUser = memberId;
        clear(now);
        return true;
    }

    /** 가린 줄의 공개 구분 — 본인 삭제면 {@code AUTHOR}, 그 밖(관리자 가리기 · 운영진 삭제 · 예전 줄)은 {@code STAFF}. 가리지 않았으면 null */
    public static String publicHiddenBy(boolean hidden, String hiddenKind) {
        if (!hidden) {
            return null;
        }
        return HIDDEN_AUTHOR.equals(hiddenKind) ? HIDDEN_AUTHOR : HIDDEN_STAFF;
    }

    private void clear(Instant now) {
        this.hidden = true;
        this.hiddenAt = now;
        this.html = "";
        this.text = "";
        this.imageId = null;
        this.quoteKind = null;
        this.quoteRef = null;
        this.quoteTitle = null;
        this.quoteSource = null;
        this.quoteUrl = null;
        this.quoteTone = null;
        this.quoteChart = null;
        // 스티커는 상품 스냅숏(보낸 기록 · 「보낸 수」)을 남기고 회원이 쓴 한 마디만 비운다 — 위 띠 · 순위는 hidden 으로 뺀다
        this.stickerMessage = null;
    }

    public Long getId() {
        return id;
    }

    public Long getAuthorId() {
        return authorId;
    }

    public String getGuestId() {
        return guestId;
    }

    public String getGuestCode() {
        return guestCode;
    }

    public String getGuestIp() {
        return guestIp;
    }

    public String getStockKey() {
        return stockKey;
    }

    public String getHtml() {
        return html;
    }

    public String getText() {
        return text;
    }

    public Long getImageId() {
        return imageId;
    }

    public boolean isHidden() {
        return hidden;
    }

    public String getHiddenReason() {
        return hiddenReason;
    }

    public Long getHiddenBy() {
        return hiddenBy;
    }

    public Instant getHiddenAt() {
        return hiddenAt;
    }

    public String getHiddenKind() {
        return hiddenKind;
    }

    public Long getHiddenByUser() {
        return hiddenByUser;
    }

    public String getIpHash() {
        return ipHash;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getQuoteKind() {
        return quoteKind;
    }

    public String getQuoteRef() {
        return quoteRef;
    }

    public String getQuoteTitle() {
        return quoteTitle;
    }

    public String getQuoteSource() {
        return quoteSource;
    }

    public String getQuoteUrl() {
        return quoteUrl;
    }

    public Long getStickerId() {
        return stickerId;
    }

    public String getStickerName() {
        return stickerName;
    }

    public String getStickerImage() {
        return stickerImage;
    }

    public Short getStickerQty() {
        return stickerQty;
    }

    public Integer getStickerPoints() {
        return stickerPoints;
    }

    public String getStickerMessage() {
        return stickerMessage;
    }

    public Instant getStickerPinnedUntil() {
        return stickerPinnedUntil;
    }
}
