package com.community.aimember.repository.master;

import com.community.aimember.entity.AiMemberProfileEntity;
import com.community.aimember.entity.AiProvider;
import com.community.zconfiguration.jpa.IrobitRepository;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;

/** AI 회원 줄 — 목록·묶음 조회는 {@link AiMemberQueries} */
public interface AiMemberProfileRepository extends IrobitRepository<AiMemberProfileEntity, Long> {

    Optional<AiMemberProfileEntity> findByUserId(long userId);

    /** 고치기 — 관계는 상대 줄도 고치므로 줄을 잠근다 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<AiMemberProfileEntity> findWithLockById(long id);

    List<AiMemberProfileEntity> findAllByOrderByIdAsc();

    /** AI 연애상담소 상담사(V274) — 만든 차례(화면의 상담사 차례) */
    List<AiMemberProfileEntity> findByCounselorTrueOrderByIdAsc();

    /** 질문·답변 도우미(V329 — 사이트에 하나) */
    Optional<AiMemberProfileEntity> findFirstByQaHelperTrue();

    /** 이 모델을 쓰는 계정 수(모델 목록에서 지우기 전 확인) */
    long countByProviderAndModel(AiProvider provider, String model);
}
