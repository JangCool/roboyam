package com.community.stock.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

/**
 * 경제 일정 한 줄({@code stock_events}, shared V300 — 운영자 입력 표, V312 부터 자동 채우기 배치의 줄도 함께). 제목은 운영자 문구 그대로.
 * {@link #source} 가 {@link StockEventSource#AUTO} 인 줄만 배치가 고치고, 운영자가 고치면({@link #change}) {@link StockEventSource#OPERATOR} 로 바뀐다.
 * 출처 키가 있는 줄을 운영자가 지우면 {@link #hide} — 실제로 지우지 않고 숨겨(V313) 화면에서 빼고, 배치가 같은 일정을 다시 넣지 않게 한다.
 */
@Entity
@Table(name = "stock_events")
public class StockEventEntity {

    @Id
    private Long id;

    private LocalDate eventDate;
    private Instant eventAt;
    private String title;
    private String country;

    @Enumerated(EnumType.STRING)
    private StockEventImportance importance;

    @Enumerated(EnumType.STRING)
    private StockEventSource source;
    /** 출처 안의 일정 키(예: {@code FOMC:2027-01-27}) — 운영자가 처음 넣은 줄은 null. 운영자가 AUTO 줄을 고쳐도 남는다(배치가 같은 일정을 다시 넣지 않게) */
    private String sourceKey;
    /** 운영자가 지운 자동 줄 — 공개 화면·관리자 목록에서 빠지고 배치도 다시 넣지 않는다 */
    private boolean hidden;

    private Long createdBy;
    private Instant createdAt;
    private Instant updatedAt;

    protected StockEventEntity() {
    }

    /** 운영자가 넣는 줄 */
    public static StockEventEntity create(long id, LocalDate date, Instant at, String title, String country, StockEventImportance importance, Long createdBy, Instant now) {
        StockEventEntity row = new StockEventEntity();
        row.id = id;
        row.createdBy = createdBy;
        row.createdAt = now;
        row.change(date, at, title, country, importance, now);
        return row;
    }

    /** 자동 채우기 배치가 넣는 줄 */
    public static StockEventEntity createAuto(long id, String sourceKey, LocalDate date, Instant at, String title, String country, StockEventImportance importance, Instant now) {
        StockEventEntity row = new StockEventEntity();
        row.id = id;
        row.createdAt = now;
        row.eventDate = date;
        row.eventAt = at;
        row.title = title;
        row.country = country;
        row.importance = importance;
        row.source = StockEventSource.AUTO;
        row.sourceKey = sourceKey;
        row.updatedAt = now;
        return row;
    }

    /** 운영자가 고친다 — 자동 줄이었으면 운영자 줄이 되어 배치가 다시 덮지 않는다 */
    public void change(LocalDate date, Instant at, String title, String country, StockEventImportance importance, Instant now) {
        this.eventDate = date;
        this.eventAt = at;
        this.title = title;
        this.country = country;
        this.importance = importance;
        this.source = StockEventSource.OPERATOR;
        this.updatedAt = now;
    }

    /**
     * 배치가 다시 받은 값으로 고친다(자동 줄만 — 운영자 줄이면 아무것도 하지 않는다).
     *
     * @return 바뀐 칸이 있었는가
     */
    public boolean refresh(LocalDate date, Instant at, String title, Instant now) {
        if (source != StockEventSource.AUTO) {
            return false;
        }
        if (date.equals(eventDate) && java.util.Objects.equals(at, eventAt) && title.equals(this.title)) {
            return false;
        }
        this.eventDate = date;
        this.eventAt = at;
        this.title = title;
        this.updatedAt = now;
        return true;
    }

    /** 지운 것으로 숨긴다(출처 키가 있는 줄 — 지우면 다음 배치가 다시 넣으므로) */
    public void hide(Instant now) {
        this.hidden = true;
        this.updatedAt = now;
    }

    public boolean isHidden() {
        return hidden;
    }

    public Long getId() {
        return id;
    }

    public LocalDate getEventDate() {
        return eventDate;
    }

    public Instant getEventAt() {
        return eventAt;
    }

    public String getTitle() {
        return title;
    }

    public String getCountry() {
        return country;
    }

    public StockEventImportance getImportance() {
        return importance;
    }

    public StockEventSource getSource() {
        return source;
    }

    public String getSourceKey() {
        return sourceKey;
    }
}
