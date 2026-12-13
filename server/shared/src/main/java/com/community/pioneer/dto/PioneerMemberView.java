package com.community.pioneer.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 개척자 띠·역사관의 회원 표시(pioneer-history-contract 「API」 {@code member}). 비공개면 닉네임·아바타 null + {@code private true}, 개척자 사망이면 박제 닉네임 + {@code dead true}
 * (아바타 null), 탈퇴(사망 아님)면 닉네임·아바타 null + {@code withdrawn true}(계약 밖 덧붙임 — 화면이 「탈퇴한 회원」을 고른다).
 */
public record PioneerMemberView(String memberId, String nickname, String avatarUrl, String avatarStillUrl, @JsonProperty("private") boolean privateProfile, boolean dead,
                                boolean withdrawn) {

    public static PioneerMemberView legend(long userId, String nickname) {
        return new PioneerMemberView(Long.toString(userId), nickname, null, null, false, true, false);
    }

    public static PioneerMemberView gone(long userId) {
        return new PioneerMemberView(Long.toString(userId), null, null, null, false, false, true);
    }

    public static PioneerMemberView hidden(long userId) {
        return new PioneerMemberView(Long.toString(userId), null, null, null, true, false, false);
    }
}
