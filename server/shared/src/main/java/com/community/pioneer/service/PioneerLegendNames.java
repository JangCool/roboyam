package com.community.pioneer.service;

import com.community.pioneer.repository.master.PioneerQueries;
import com.community.user.exception.NicknameLegendException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 전설이 된 개척자의 박제 닉네임(pioneer-history-contract 규칙 6) — 다른 사람이 가입·닉네임 바꾸기에 쓰지 못한다(대소문자 무시). 가입·소셜 가입·닉네임 바꾸기·중복 확인이 부른다.
 */
@Service
public class PioneerLegendNames {

    private final PioneerQueries queries;

    public PioneerLegendNames(PioneerQueries queries) {
        this.queries = queries;
    }

    @Transactional(readOnly = true)
    public boolean isLegend(String nickname) {
        return queries.legendNickname(nickname);
    }

    /** @throws NicknameLegendException 박제 닉네임이다(409 NICKNAME_LEGEND) */
    @Transactional(readOnly = true)
    public void assertNotLegend(String nickname) {
        if (queries.legendNickname(nickname)) {
            throw new NicknameLegendException();
        }
    }
}
