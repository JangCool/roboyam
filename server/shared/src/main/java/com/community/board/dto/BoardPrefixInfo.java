package com.community.board.dto;

import java.util.List;

/**
 * 말머리 하나의 읽기 사본({@link com.community.board.service.BoardCatalog}). 꺼진 말머리도 담는다 — 예전 글의 말머리를 그릴 때 쓴다(고르기 목록에는 켜진 것만).
 *
 * @param commonKey 공통 말머리(QUESTION·REVIEW·CHAT·NOTICE)면 그 종류, 고유 말머리면 null
 * @param adultOnly 성인 전용 — 이 말머리를 고른 글은 19금으로 저장한다(V152)
 * @param counsel   AI 연애상담소 말머리(V274 — ai-love-counsel-contract)
 * @param templateKey 기본 글 양식 key(V297 — write-templates-contract), 없으면 null
 * @param keywords  찾는 말(V344 — prefix-auto-contract, 말머리 자동 고르기), 없으면 빈 목록
 */
public record BoardPrefixInfo(long id, String name, boolean staffOnly, boolean adultOnly, String commonKey, String color, boolean active, int sortOrder,
                              boolean counsel, String templateKey, List<String> keywords) {

    public BoardPrefixInfo {
        keywords = keywords == null ? List.of() : List.copyOf(keywords);
    }

    /** 찾는 말 없이(예전 모양 — 시험 등) */
    public BoardPrefixInfo(long id, String name, boolean staffOnly, boolean adultOnly, String commonKey, String color, boolean active, int sortOrder,
                           boolean counsel, String templateKey) {
        this(id, name, staffOnly, adultOnly, commonKey, color, active, sortOrder, counsel, templateKey, List.of());
    }

    /** 기본 글 양식 없이(예전 모양 — 시험 등) */
    public BoardPrefixInfo(long id, String name, boolean staffOnly, boolean adultOnly, String commonKey, String color, boolean active, int sortOrder,
                           boolean counsel) {
        this(id, name, staffOnly, adultOnly, commonKey, color, active, sortOrder, counsel, null);
    }

    /** 상담소 표시 없이(예전 모양 — 시험 등) */
    public BoardPrefixInfo(long id, String name, boolean staffOnly, boolean adultOnly, String commonKey, String color, boolean active, int sortOrder) {
        this(id, name, staffOnly, adultOnly, commonKey, color, active, sortOrder, false);
    }

    public boolean common() {
        return commonKey != null;
    }
}
