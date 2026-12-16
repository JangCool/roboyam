package com.community.stock.service;

import com.community.board.entity.BoardEntity;
import com.community.board.repository.master.BoardRepository;
import com.community.board.service.BoardFields;
import com.community.post.service.PostTagsAddedEvent;
import com.community.stock.repository.master.StockChatStore;
import java.util.Set;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 뉴스 게시판 글에 「속보」·「외신」 태그가 새로 붙으면 주식 채팅에 바로 알린다(stock-page-contract 「채팅방 속보 알림」, 사용자 2026-12-16 「즉시 뜨게」).
 * 글 저장 트랜잭션 안에서 {@code pg_notify('stock_chat', 'n:<글 ID>')} — 커밋될 때만 나가고(글이 롤백되면 알림도 없다), api 서버마다 듣는
 * {@code StockChatListener} 가 열린 채팅 연결에 {@code {type:'breaking', id}} 를 보낸다. 화면은 받자마자 속보 목록을 다시 받아 새 글을 띄운다(1분 다시 받기는 그대로 — 놓친 것을 잡는 길).
 * 사람이 쓴 글(api)과 AI 기자 글(admin) 모두 {@link com.community.post.service.PostTagStore#replace} 를 거쳐 여기로 온다.
 */
@Component
public class StockBreakingSignal {

    /** 화면 {@code UtilStock.BREAKING_TAG} · {@code WORLD_TAG} 와 같은 글자(비교 열쇠 — 한글이라 소문자로 바꿔도 같다) */
    static final Set<String> TAGS = Set.of("속보", "외신");

    private final BoardRepository boards;
    private final StockChatStore store;

    public StockBreakingSignal(BoardRepository boards, StockChatStore store) {
        this.boards = boards;
        this.store = store;
    }

    @EventListener
    public void onTagsAdded(PostTagsAddedEvent e) {
        if (e.addedKeys().stream().noneMatch(TAGS::contains)) {
            return;
        }
        boolean news = boards.findById(e.boardId()).map(BoardEntity::getSlug).filter(BoardFields.NEWS_SLUG::equals).isPresent();
        if (news) {
            store.notify("n:" + e.postId());
        }
    }
}
