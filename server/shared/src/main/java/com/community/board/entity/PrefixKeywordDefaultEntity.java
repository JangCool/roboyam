package com.community.board.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 말머리 이름별 기본 찾는 말 사전 — V344 의 {@code prefix_keyword_defaults}(prefix-auto-contract). 마이그레이션이 채우고 서버는 읽기만 한다.
 * 새 말머리를 만들 때 찾는 말을 받지 않았으면 같은 이름의 값으로 채운다({@link com.community.board.service.PrefixKeywordDefaults}).
 */
@Entity
@Immutable
@Table(name = "prefix_keyword_defaults")
public class PrefixKeywordDefaultEntity {

    @Id
    private String name;

    @JdbcTypeCode(SqlTypes.ARRAY)
    private String[] keywords = new String[0];

    private Instant createdAt;

    protected PrefixKeywordDefaultEntity() {
    }

    public String getName() {
        return name;
    }

    /** 기본 찾는 말(적은 차례) — 없으면 빈 목록 */
    public List<String> getKeywords() {
        return keywords == null ? List.of() : List.of(keywords);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
