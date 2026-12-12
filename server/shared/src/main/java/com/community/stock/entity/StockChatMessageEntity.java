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
    private Long hiddenBy;
    private Instant hiddenAt;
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

    protected StockChatMessageEntity() {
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

    /** 운영자 가리기 — 내용·이미지·인용을 비운다. 이미 가렸으면 false(그대로) */
    public boolean hide(String reason, long operatorId, Instant now) {
        if (hidden) {
            return false;
        }
        this.hidden = true;
        this.hiddenReason = reason;
        this.hiddenBy = operatorId;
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
        return true;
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
}
