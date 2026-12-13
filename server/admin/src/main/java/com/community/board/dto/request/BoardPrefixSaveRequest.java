package com.community.board.dto.request;

import java.util.List;

/**
 * 저장할 고유 말머리 — id 가 null 이면 새로 만든다. 목록 순서가 표시 순서이고 빠진 기존 말머리는 지운다(쓰는 글이 있으면 409 PREFIX_IN_USE).
 *
 * @param adultOnly   성인 전용(빠지면 false) — 게시판 {@code allowAdult} 가 켜져 있어야 한다(아니면 {@code fields.prefixes[i].adultOnly}). 새로 켜면 그 말머리의 기존 글도 19금이 된다
 * @param templateKey 기본 글 양식 key(V297 — write-templates-contract, 빠지면·빈 글자면 없음). 저장 뒤 그 게시판 양식에 없는 key 면 400 {@code fields.prefixes[i].templateKey}
 * @param keywords    찾는 말(V344 — prefix-auto-contract). null 이면 기존 말머리는 그대로, 새 말머리는 사전({@code prefix_keyword_defaults})의 같은 이름 값.
 *                    앞뒤 공백을 떼고 빈 것은 버리며 대소문자만 다른 것은 처음 것 하나. 20자 초과·제어 문자·20개 초과면 400 {@code fields.prefixes[i].keywords}
 */
public record BoardPrefixSaveRequest(String id, String name, Boolean staffOnly, String color, Boolean active, Boolean adultOnly, String templateKey,
                                     List<String> keywords) {

    /** 찾는 말 칸 없이(그대로 · 새 말머리는 사전) */
    public BoardPrefixSaveRequest(String id, String name, Boolean staffOnly, String color, Boolean active, Boolean adultOnly, String templateKey) {
        this(id, name, staffOnly, color, active, adultOnly, templateKey, null);
    }

    /** 기본 글 양식 칸 없이(없음) */
    public BoardPrefixSaveRequest(String id, String name, Boolean staffOnly, String color, Boolean active, Boolean adultOnly) {
        this(id, name, staffOnly, color, active, adultOnly, null);
    }
}
