package com.community.boardfavorite.dto.request;

import java.util.List;

/**
 * {@code PUT /api/me/board-favorites} — 차례 전체(맨 앞 = 즐겨찾기 줄 맨 앞). 검사는 서비스가 한다(보이는지는 메뉴를 봐야 해서).
 *
 * <p>{@code items} 를 보낸다(게시판·메뉴 링크 항목을 섞은 한 차례, V327 — 오류는 {@code fields.items}). {@code items} 가 없으면 예전 모양 {@code boardIds}(게시판만 —
 * 오류는 {@code fields.boardIds})로 읽는다 — 배포가 겹치는 동안 예전 화면이 보내는 요청. 둘 다 오면 {@code items} 만 본다.
 *
 * @param items    새 차례 — 빈 배열 허용(회원이 모두 뺌)
 * @param boardIds 예전 모양: 게시판 ID 글자(Snowflake)
 */
public record BoardFavoritesReplaceRequest(List<Item> items, List<String> boardIds) {

    /**
     * 즐겨찾기 하나 — 응답 항목을 그대로 보내도 된다(다른 칸은 무시).
     *
     * @param kind       {@code BOARD} · {@code LINK}
     * @param boardId    {@code BOARD} 의 게시판 ID 글자
     * @param menuNodeId {@code LINK} 의 메뉴 노드 ID 글자
     */
    public record Item(String kind, String boardId, String menuNodeId) {
    }
}
