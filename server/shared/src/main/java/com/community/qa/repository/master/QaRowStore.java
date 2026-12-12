package com.community.qa.repository.master;

import java.sql.Timestamp;
import java.time.Instant;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 질문 줄({@code qa_posts}, V329)을 <b>없으면 만든다</b> — 한 문장 {@code INSERT … ON CONFLICT DO NOTHING}(PostgreSQL 전용). 줄은 실행기의 판정과 글쓴이의 첫 채택 두 곳에서 생기는데,
 * 서버 여러 대에서 동시에 처음 만들어도 한 줄만 남고 오류가 나지 않게 한다. 만든 뒤에는 부르는 쪽이 {@link QaPostRepository#findWithLockByPostId} 로 잠그고 고친다.
 */
@Repository
public class QaRowStore {

    private final JdbcTemplate jdbc;

    public QaRowStore(DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
    }

    /** 그 글의 질문 줄 — 없으면 판정 전 줄(ai_state NULL)로 만든다 */
    public void ensure(long postId, long boardId, long authorId, Instant postCreatedAt, Instant now) {
        Timestamp at = Timestamp.from(now);
        jdbc.update("INSERT INTO qa_posts (post_id, board_id, author_id, post_created_at, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?) "
                + "ON CONFLICT (post_id) DO NOTHING", postId, boardId, authorId, Timestamp.from(postCreatedAt), at, at);
    }
}
