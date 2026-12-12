package com.community.stock.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * 주식 채팅 강퇴 · 영구 차단 한 줄({@code stock_chat_restrictions}, shared V332). 대상은 회원({@code userId}) 또는 손님 IP 해시({@code ipHash}) 중 하나.
 * 강퇴({@link #KICK})는 {@code endsAt} 까지, 영구 차단({@link #BAN})은 끝 시각 없음. 한 대상에 유효한 줄은 하나 — 다시 막으면 {@link #extend} 로 더 긴 쪽으로 고친다.
 * 해제는 관리자({@link #lift}).
 */
@Entity
@Table(name = "stock_chat_restrictions")
public class StockChatRestrictionEntity {

    public static final String KICK = "KICK";
    public static final String BAN = "BAN";

    @Id
    private Long id;

    private Long userId;
    private String ipHash;
    private String guestCode;
    private String guestIp;
    private String kind;
    private Instant endsAt;
    private Long createdBy;
    private Instant createdAt;
    private Instant updatedAt;
    private Long messageId;
    private Instant liftedAt;
    private Long liftedBy;

    protected StockChatRestrictionEntity() {
    }

    /** 회원 막기 */
    public static StockChatRestrictionEntity member(long id, long userId, String kind, Instant endsAt, long createdBy, Long messageId, Instant now) {
        StockChatRestrictionEntity row = base(id, kind, endsAt, createdBy, messageId, now);
        row.userId = userId;
        return row;
    }

    /** 손님 IP 막기 — {@code guestCode} · {@code guestIp} 는 관리자 목록 표시용(근거 메시지의 값) */
    public static StockChatRestrictionEntity guest(long id, String ipHash, String guestCode, String guestIp, String kind, Instant endsAt, long createdBy, Long messageId,
                                                   Instant now) {
        StockChatRestrictionEntity row = base(id, kind, endsAt, createdBy, messageId, now);
        row.ipHash = ipHash;
        row.guestCode = guestCode;
        row.guestIp = guestIp;
        return row;
    }

    private static StockChatRestrictionEntity base(long id, String kind, Instant endsAt, long createdBy, Long messageId, Instant now) {
        StockChatRestrictionEntity row = new StockChatRestrictionEntity();
        row.id = id;
        row.kind = kind;
        row.endsAt = BAN.equals(kind) ? null : endsAt;
        row.createdBy = createdBy;
        row.createdAt = now;
        row.updatedAt = now;
        row.messageId = messageId;
        return row;
    }

    /** 지금 유효한가(풀지 않았고 끝 시각 전 — 영구 차단은 늘) */
    public boolean activeAt(Instant now) {
        return liftedAt == null && (endsAt == null || endsAt.isAfter(now));
    }

    /**
     * 이미 막혀 있는 대상을 다시 막는다 — 더 긴 쪽으로만 고친다(영구 차단 > 강퇴, 강퇴끼리는 끝 시각이 늦은 쪽). 고쳤으면 누른 사람 · 근거 메시지도 바꾼다.
     *
     * @return 바뀌었나(이미 같거나 더 길면 false)
     */
    public boolean extend(String newKind, Instant newEndsAt, long by, Long newMessageId, Instant now) {
        if (BAN.equals(kind)) {
            return false;
        }
        if (BAN.equals(newKind)) {
            this.kind = BAN;
            this.endsAt = null;
        } else if (endsAt != null && !newEndsAt.isAfter(endsAt)) {
            return false;
        } else {
            this.endsAt = newEndsAt;
        }
        this.createdBy = by;
        this.messageId = newMessageId;
        this.updatedAt = now;
        return true;
    }

    /** 관리자 해제 — 이미 풀었으면 false */
    public boolean lift(long operatorId, Instant now) {
        if (liftedAt != null) {
            return false;
        }
        this.liftedAt = now;
        this.liftedBy = operatorId;
        this.updatedAt = now;
        return true;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getIpHash() {
        return ipHash;
    }

    public String getGuestCode() {
        return guestCode;
    }

    public String getGuestIp() {
        return guestIp;
    }

    public String getKind() {
        return kind;
    }

    public Instant getEndsAt() {
        return endsAt;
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

    public Long getMessageId() {
        return messageId;
    }

    public Instant getLiftedAt() {
        return liftedAt;
    }

    public Long getLiftedBy() {
        return liftedBy;
    }
}
