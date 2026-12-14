package com.community.irobittalk.repository.master;

import com.community.irobittalk.entity.IrobitTalkCandidateEntity;
import com.community.zconfiguration.jpa.IrobitRepository;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;

/** IROBIT 한 줄 토크 질문 후보({@code irobit_talk_candidates}, shared V348) — 목록·셈은 {@link IrobitTalkQueries} */
public interface IrobitTalkCandidateRepository extends IrobitRepository<IrobitTalkCandidateEntity, Long> {

    /** 상태를 바꾸는 쪽(숨기기·되살리기·올리기)이 줄을 잠그고 읽는다 — 이 표를 FK 로 가리키는 표가 없다 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<IrobitTalkCandidateEntity> findWithLockById(Long id);

    /** 회원이 그 시각 뒤에 낸 제안 수(하루 한도) */
    long countByMemberIdAndCreatedAtGreaterThanEqual(Long memberId, Instant since);
}
