package com.community.hotdeal.repository.master;

import com.community.hotdeal.entity.HotdealUrlDraftEntity;
import com.community.zconfiguration.jpa.IrobitRepository;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;

/** 주소로 핫딜 쓰기 초안({@code hotdeal_url_drafts}, shared V295) — 관리자 서버만 쓴다. 목록·집기·셈은 관리자 {@code HotdealUrlDraftQueries} */
public interface HotdealUrlDraftRepository extends IrobitRepository<HotdealUrlDraftEntity, Long> {

    /**
     * 상태를 바꾸는 쪽(고치기·게시·버리기·다시 시도·만들기 결과 저장)이 줄을 잠그고 읽는다.
     * 잠금 세기: PESSIMISTIC_WRITE(FOR NO KEY UPDATE) — hotdeal_url_drafts 를 FK 로 가리키는 표가 없다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<HotdealUrlDraftEntity> findWithLockById(Long id);
}
