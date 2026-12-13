package com.community.history.dto;

import com.community.pioneer.dto.PioneerMemberView;
import com.fasterxml.jackson.annotation.JsonProperty;

/** 역사관 기록의 회원(pioneer-history-contract 「API」 {@code member + {rank, first}}) — 개척자 기록이 아니면 rank·first 는 null */
public record HistoryMemberView(String memberId, String nickname, String avatarUrl, String avatarStillUrl, @JsonProperty("private") boolean privateProfile, boolean dead,
                                boolean withdrawn, Integer rank, Boolean first) {

    public static HistoryMemberView of(PioneerMemberView m, Integer rank, Boolean first) {
        return new HistoryMemberView(m.memberId(), m.nickname(), m.avatarUrl(), m.avatarStillUrl(), m.privateProfile(), m.dead(), m.withdrawn(), rank, first);
    }
}
