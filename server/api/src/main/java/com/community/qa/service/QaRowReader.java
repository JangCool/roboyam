package com.community.qa.service;

import com.community.board.dto.EffectiveBoard;
import com.community.post.dto.response.PostQaRowView;
import com.community.qa.entity.QaPostEntity;
import com.community.qa.repository.master.QaPostRepository;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * 글 목록 줄의 질문·답변 표시({@code PostRow.qa} — ai-robot-lab-contract 「질문·답변」). 게시판 글 목록({@code PostQueryService#list})이 쪽마다 한 번 부른다 — 「질문·답변 쓰기」 게시판이
 * 아니면 질의하지 않고, 맞으면 질문 줄을 한 번에 읽는다. (질문 칸 서비스는 글 읽기 서비스를 쓰므로 목록 쪽은 이 부품으로 따로 둔다 — 서로 부르지 않게.)
 */
@Component
public class QaRowReader {

    private final QaPostRepository rows;

    public QaRowReader(QaPostRepository rows) {
        this.rows = rows;
    }

    /** @return 글 ID → 표시(질문·답변 게시판이 아니면 빈 값 — 줄이 없는 글은 미해결) */
    public Map<Long, PostQaRowView> rowsOf(EffectiveBoard b, Collection<Long> postIds) {
        Map<Long, PostQaRowView> out = new HashMap<>();
        if (!b.qaEnabled() || postIds.isEmpty()) {
            return out;
        }
        Map<Long, QaPostEntity> found = new HashMap<>();
        rows.findAllById(postIds).forEach(r -> found.put(r.getPostId(), r));
        for (Long id : postIds) {
            out.put(id, new PostQaRowView(QaRules.status(found.get(id))));
        }
        return out;
    }
}
