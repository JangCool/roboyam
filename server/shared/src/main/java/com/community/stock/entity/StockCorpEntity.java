package com.community.stock.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Set;

/**
 * 국내 상장사 한 줄({@code stock_corps}, shared V314) — 관리자 배치 {@code stock-corp-sync} 가 DART 회사 목록(corpCode.xml)과 기업개황(company.json)으로 채운다.
 * 채팅 「/」 종목 고르기에서 시세 항목 다음으로 고를 수 있는 종목이다(키 {@code kr:} + 종목코드). 줄은 지우지 않는다 — 상장폐지돼도 이미 붙은 메시지는 이름을 보인다.
 */
@Entity
@Table(name = "stock_corps")
public class StockCorpEntity {

    /** 상장으로 보는 DART 법인구분 — Y 유가증권 · K 코스닥 · N 코넥스(E 기타는 아니다) */
    public static final Set<String> LISTED_CLS = Set.of("Y", "K", "N");

    @Id
    private String stockCode;

    private String corpCode;
    private String name;
    private String nameEn;
    private String corpCls;
    private boolean listed;
    private LocalDate dartModified;
    private Instant checkedAt;
    private Instant updatedAt;

    protected StockCorpEntity() {
    }

    /** 처음 본 종목코드 — 상장 여부는 아직 모른다(기업개황 확인 대상) */
    public static StockCorpEntity create(String stockCode, String corpCode, String name, String nameEn, LocalDate dartModified, Instant now) {
        StockCorpEntity row = new StockCorpEntity();
        row.stockCode = stockCode;
        row.corpCode = corpCode;
        row.name = name;
        row.nameEn = nameEn;
        row.dartModified = dartModified;
        row.updatedAt = now;
        return row;
    }

    /**
     * 오늘 목록의 값으로 고친다. 고유번호나 DART 수정일이 바뀌면 확인 시각을 비워 다음 확인 대상이 되게 한다.
     *
     * @return 바뀐 칸이 있었는가
     */
    public boolean refresh(String corpCode, String name, String nameEn, LocalDate dartModified, Instant now) {
        boolean recheck = !corpCode.equals(this.corpCode) || !Objects.equals(dartModified, this.dartModified);
        if (!recheck && name.equals(this.name) && Objects.equals(nameEn, this.nameEn)) {
            return false;
        }
        this.corpCode = corpCode;
        this.name = name;
        this.nameEn = nameEn;
        this.dartModified = dartModified;
        if (recheck) {
            this.checkedAt = null;
        }
        this.updatedAt = now;
        return true;
    }

    /**
     * 오늘 목록에서 빠졌다 — 상장 아님으로 두고 다시 나타나면 확인하게 확인 시각을 비운다.
     *
     * @return 바뀐 칸이 있었는가(이미 상장 아님이었으면 false)
     */
    public boolean dropOut(Instant now) {
        if (!listed && checkedAt == null) {
            return false;
        }
        this.listed = false;
        this.checkedAt = null;
        this.updatedAt = now;
        return true;
    }

    public String getStockCode() {
        return stockCode;
    }

    public String getCorpCode() {
        return corpCode;
    }

    public String getName() {
        return name;
    }

    public String getNameEn() {
        return nameEn;
    }

    public String getCorpCls() {
        return corpCls;
    }

    public boolean isListed() {
        return listed;
    }

    public LocalDate getDartModified() {
        return dartModified;
    }

    public Instant getCheckedAt() {
        return checkedAt;
    }
}
