package com.community.stock.dto.response;

import java.util.List;

/**
 * {@code GET /api/stock/chat/online[?guestId]} — 채팅방 머리 「● n명」을 눌렀을 때 지금 참여 중인 회원 목록 · 손님 수. 서버 메모리 값(5초까지 늦을 수 있다).
 * 세 수는 서로 어긋날 수 있다({@code total ≠ memberCount + guestCount}): {@code total} 은 SSE {@code online} 이벤트와 같은 기준(최근 60초 안의 접속 줄 수)을 그대로 두고,
 * {@code memberCount} 는 그 가운데 살아 있는 회원만(정지 · 탈퇴 · 프로필 없음은 뺀다), {@code guestCount} 는 손님 줄({@code g:} · {@code c:}) 수다.
 *
 * @param total       지금 접속 수 — SSE {@code online} 이벤트 · {@code /summary} 의 {@code online} 과 같은 값
 * @param memberCount 접속 중인 살아 있는 회원 수
 * @param guestCount  접속 중인 손님 수(0 이상)
 * @param members     회원 목록(최대 50명) — 운영자 먼저, 그다음 닉네임 오름차순(같으면 회원 ID)
 * @param more        목록에 넣지 못한 회원 수({@code memberCount - members.size()})
 */
public record StockChatOnlineView(int total, int memberCount, int guestCount, List<Member> members, int more) {

    /**
     * 참여 회원 한 명 — 아바타 칸은 채팅 메시지({@link StockChatMessageView#avatarUrl} · {@link StockChatMessageView#avatarStillUrl})와 같은 모양 · 같은 판정.
     *
     * @param id             회원 ID(문자열)
     * @param nickname       닉네임
     * @param avatarUrl      프로필 아바타 그림 주소(고르지 않았으면 {@code basic-default})
     * @param avatarStillUrl 움직이는 아바타의 정지 그림 — 정지 아바타면 null
     * @param operator       운영자 회원 계정(힘이 살아 있는 연결 — 글 · 댓글 작성자 {@code PostAuthorView.operator} 와 같은 판정)
     * @param me             로그인한 회원 자신
     */
    public record Member(String id, String nickname, String avatarUrl, String avatarStillUrl, boolean operator, boolean me) {

        public Member withMe(boolean value) {
            return value == me ? this : new Member(id, nickname, avatarUrl, avatarStillUrl, operator, value);
        }
    }
}
