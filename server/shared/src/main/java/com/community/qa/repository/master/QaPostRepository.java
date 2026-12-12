package com.community.qa.repository.master;

import com.community.qa.entity.QaPostEntity;
import com.community.zconfiguration.jpa.IrobitRepository;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;

/** 질문·답변 질문 줄({@code qa_posts}, V329) — 목록·셈은 {@link QaQueries}, 줄 만들기는 {@link QaRowStore#ensure} */
public interface QaPostRepository extends IrobitRepository<QaPostEntity, Long> {

    /** 채택 · 「해 봤더니」 · 실행기의 판정 — 겹치지 않게 줄을 잠근다(서버 여러 대) */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<QaPostEntity> findWithLockByPostId(long postId);
}
