package com.community.captcha.repository.master;

import com.community.captcha.CaptchaRedemptions;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 작업 증명 문제 사용 기록({@code captcha_redemptions}, V276) — 같은 문제를 두 번 쓰지 못하게 한다(API 서버 여러 대가 같은 표를 본다).
 *
 * <p>Native SQL 인 이유: 「없으면 넣고 있으면 아무것도 안 한다」를 한 문장({@code INSERT … ON CONFLICT DO NOTHING})으로 해야 서버 여러 대가 같은 토큰을
 * 동시에 받아도 한 번만 통과한다. 만료가 지난 줄은 같은 트랜잭션에서 100줄까지 지운다 — 따로 배치를 두지 않는다(api 서버 배치 금지).
 * 다른 요청이 지우고 있는 줄은 건너뛴다({@code SKIP LOCKED}).
 *
 * <p>자기 트랜잭션({@code REQUIRES_NEW}) — 검증은 쓰기 트랜잭션 밖에서 불린다.
 */
@Repository
public class CaptchaRedemptionQueries implements CaptchaRedemptions {

    /** 한 번에 지우는 만료 줄 수 */
    static final int PURGE_LIMIT = 100;

    private final EntityManager entityManager;

    public CaptchaRedemptionQueries(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean redeem(String challenge, Instant expiresAt) {
        entityManager.createNativeQuery("""
                        delete from captcha_redemptions
                         where challenge in (select challenge from captcha_redemptions where expires_at < now() limit ?1 for update skip locked)
                        """)
                .setParameter(1, PURGE_LIMIT)
                .executeUpdate();
        int inserted = entityManager.createNativeQuery("insert into captcha_redemptions (challenge, expires_at) values (?1, ?2) on conflict do nothing")
                .setParameter(1, challenge)
                .setParameter(2, OffsetDateTime.ofInstant(expiresAt, ZoneOffset.UTC))
                .executeUpdate();
        return inserted == 1;
    }
}
