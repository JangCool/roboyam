package com.community.qa.repository.master;

import com.community.qa.entity.QaVoteEntity;
import com.community.zconfiguration.jpa.IrobitRepository;
import java.util.Optional;

/** 질문·답변 「해 봤더니」 표({@code qa_votes}, V329) — 쓰기는 질문 줄을 잠근 채로 */
public interface QaVoteRepository extends IrobitRepository<QaVoteEntity, QaVoteEntity.Key> {

    Optional<QaVoteEntity> findByPostIdAndUserId(long postId, long userId);
}
