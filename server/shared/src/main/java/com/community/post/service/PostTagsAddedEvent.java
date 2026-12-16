package com.community.post.service;

import java.util.List;

/**
 * 글에 태그가 새로 붙었다({@link PostTagStore#replace} — 글 저장 트랜잭션 안에서 바로 나간다, 커밋 전).
 * 듣는 쪽은 같은 트랜잭션에서 돈다 — 트랜잭션 밖 일(외부 호출)을 하려면 {@code @TransactionalEventListener} 로 받는다.
 *
 * @param postId 글 ID
 * @param boardId 게시판 ID
 * @param addedKeys 새로 붙은 태그의 비교 열쇠({@link PostTags#key} — 영문 소문자)
 */
public record PostTagsAddedEvent(long postId, long boardId, List<String> addedKeys) {
}
