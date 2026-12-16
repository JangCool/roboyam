package com.community.home.dto.response.gadget;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;
import java.util.List;

/**
 * {@code IROBIT_TALK} 가젯 data(irobit-talk-contract 「가젯 IROBIT_TALK」) — 주제(COMMUNITY · AI_ROBOT · STOCK)마다 지금 걸린 질문(그 주제 게시판들의 가장 최근 한 줄 토크 말머리 글).
 * 질문 없는 주제는 빠지고 하나도 없으면 가젯이 비었다({@code empty:true}). 보는 사람이 차단한 회원의 아바타·최근 답은 회원 덧입힘이 뺀다(내부 {@code authorId} 는 응답에 없다).
 *
 * @param initialTopic 처음 보일 주제 — 가장 최근 질문의 주제
 */
public record IrobitTalkDataView(String initialTopic, List<Topic> topics) {

    /**
     * @param commentCount  질문 글의 댓글 수
     * @param recentAvatars 최근 답한 회원(겹치지 않게 최대 3, 최근 순 — 비회원 답 제외)
     * @param latestComment 가장 최근 답(없으면 null)
     */
    public record Topic(String key, Board board, Post post, int commentCount, List<Avatar> recentAvatars, LatestComment latestComment) {
    }

    public record Board(String slug, String name, String nameEn) {
    }

    /**
     * @param title        금지어 가림 적용
     * @param avatarGroups 운영자가 붙인 아바타 줄(묶음 목록 — 아바타 그림 주소, 내용 해시 붙음). 없으면 빈 배열(카탈로그에서 사라진 아바타·그래서 빈 묶음은 뺀다)
     */
    public record Post(String id, String title, Instant createdAt, List<List<String>> avatarGroups) {
    }

    public record Avatar(String nickname, String avatarUrl, @JsonIgnore Long authorId) {
    }

    /** @param body 보이는 글자 앞 80자(금지어 가림 적용) */
    public record LatestComment(String nickname, String body, Instant createdAt, @JsonIgnore Long authorId) {
    }
}
