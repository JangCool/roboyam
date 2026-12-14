package com.community.board.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 게시판 말머리 — V42__boards.sql 의 {@code board_prefixes}. 공통 말머리(질문·후기·잡담·공지 · 체험단 TRIAL · IROBIT 한 줄 토크 IROBIT_TALK)는 {@code commonKey} 가 있고 이름·운영진 전용이 고정이라 켜고 끄기만 한다.
 * 고유 말머리는 {@code commonKey} 가 null 이다.
 */
@Entity
@Table(name = "board_prefixes")
public class BoardPrefixEntity {

    @Id
    private Long id;

    private Long boardId;
    private String commonKey;
    private String name;
    private boolean staffOnly;
    /** 성인 전용(V152, 고유 말머리만) — 이 말머리를 고른 글은 19금({@code posts.adult})으로 저장한다 */
    private boolean adultOnly;
    private String color;
    /** AI 연애상담소 말머리(V274, 고유 말머리만) — 이 말머리 글에 상담사 AI 가 답한다(ai-love-counsel-contract). 관리자 게시판 저장({@link #change})은 건드리지 않는다 */
    private boolean counsel;
    /** 기본 글 양식(V297, 고유·공통 모두) — 그 게시판 {@code write_templates} 의 key, 없으면 null. 글쓰기에서 이 말머리를 고르면 그 양식을 채운다 */
    private String templateKey;
    /** 찾는 말(V344 — prefix-auto-contract, 고유·공통 모두) — 말머리 자동 고르기가 제목·본문에서 찾는 말. 정리를 마친 값, 최대 20개(적은 차례) */
    @JdbcTypeCode(SqlTypes.ARRAY)
    private String[] keywords = new String[0];
    private boolean active;
    private int sortOrder;
    private Instant createdAt;
    private Instant updatedAt;

    protected BoardPrefixEntity() {
    }

    public static BoardPrefixEntity common(long id, long boardId, String commonKey, String name, boolean active, int sortOrder, Instant now) {
        BoardPrefixEntity prefix = new BoardPrefixEntity();
        prefix.id = id;
        prefix.boardId = boardId;
        prefix.commonKey = commonKey;
        prefix.name = name;
        // 운영진 전용 공통 말머리 — 공지 · IROBIT 한 줄 토크(V348 — irobit-talk-contract)
        prefix.staffOnly = "NOTICE".equals(commonKey) || "IROBIT_TALK".equals(commonKey);
        prefix.active = active;
        prefix.sortOrder = sortOrder;
        prefix.createdAt = now;
        prefix.updatedAt = now;
        return prefix;
    }

    public static BoardPrefixEntity own(long id, long boardId, String name, boolean staffOnly, String color, boolean active, int sortOrder, Instant now) {
        return own(id, boardId, name, staffOnly, false, color, active, sortOrder, now);
    }

    public static BoardPrefixEntity own(long id, long boardId, String name, boolean staffOnly, boolean adultOnly, String color, boolean active, int sortOrder,
                                        Instant now) {
        BoardPrefixEntity prefix = new BoardPrefixEntity();
        prefix.id = id;
        prefix.boardId = boardId;
        prefix.name = name;
        prefix.staffOnly = staffOnly;
        prefix.adultOnly = adultOnly;
        prefix.color = color;
        prefix.active = active;
        prefix.sortOrder = sortOrder;
        prefix.createdAt = now;
        prefix.updatedAt = now;
        return prefix;
    }

    /** 고유 말머리를 고친다 */
    public void change(String name, boolean staffOnly, boolean adultOnly, String color, boolean active, int sortOrder, Instant now) {
        this.name = name;
        this.staffOnly = staffOnly;
        this.adultOnly = adultOnly;
        this.color = color;
        this.active = active;
        this.sortOrder = sortOrder;
        this.updatedAt = now;
    }

    /** AI 상담소 표시를 켜고 끈다(V274 — 고유 말머리만, 부르는 쪽이 확인) */
    public void markCounsel(boolean on, Instant now) {
        this.counsel = on;
        this.updatedAt = now;
    }

    /** 기본 글 양식을 바꾼다(V297 — 그 게시판 양식의 key 인지는 부르는 쪽이 확인, null = 없음). 같으면 아무것도 하지 않는다 */
    public void changeTemplateKey(String templateKey, Instant now) {
        if (java.util.Objects.equals(this.templateKey, templateKey)) {
            return;
        }
        this.templateKey = templateKey;
        this.updatedAt = now;
    }

    /** 찾는 말을 바꾼다(V344 — 정리를 마친 값, null = 없음). 같으면 아무것도 하지 않는다 */
    public void changeKeywords(List<String> keywords, Instant now) {
        String[] next = keywords == null ? new String[0] : keywords.toArray(String[]::new);
        if (Arrays.equals(this.keywords, next)) {
            return;
        }
        this.keywords = next;
        this.updatedAt = now;
    }

    /** 켜고 끈다(공통 말머리) */
    public void changeActive(boolean active, Instant now) {
        this.active = active;
        this.updatedAt = now;
    }

    public boolean isCommon() {
        return commonKey != null;
    }

    public Long getId() {
        return id;
    }

    public Long getBoardId() {
        return boardId;
    }

    public String getCommonKey() {
        return commonKey;
    }

    public String getName() {
        return name;
    }

    public boolean isStaffOnly() {
        return staffOnly;
    }

    public boolean isAdultOnly() {
        return adultOnly;
    }

    public String getColor() {
        return color;
    }

    public boolean isCounsel() {
        return counsel;
    }

    /** 기본 글 양식 key(V297) — 없으면 null */
    public String getTemplateKey() {
        return templateKey;
    }

    /** 찾는 말(V344, 적은 차례) — 없으면 빈 목록 */
    public List<String> getKeywords() {
        return keywords == null ? List.of() : List.of(keywords);
    }

    public boolean isActive() {
        return active;
    }

    public int getSortOrder() {
        return sortOrder;
    }
}
