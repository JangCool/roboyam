package com.community.pioneer.service;

import com.community.pioneer.dto.PioneerMemberView;
import com.community.pioneer.repository.master.PioneerQueries;
import com.community.pointshop.dto.AuthorLook;
import com.community.pointshop.service.ShopDecorationResolver;
import com.community.user.entity.ProfileEntity;
import com.community.user.entity.UserEntity;
import com.community.user.repository.master.ProfileRepository;
import com.community.user.repository.master.UserRepository;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 개척자 띠·역사관의 회원 표시를 묶어 만든다(pioneer-history-contract 「API」 {@code member}) — 비공개 프로필은 닉네임·아바타를 가리고, 탈퇴는 {@code withdrawn}.
 * 탈퇴한 회원이 전설이 된 개척자면 박제 닉네임으로 보인다.
 */
@Service
public class PioneerMemberResolver {

    private final UserRepository users;
    private final ProfileRepository profiles;
    private final ShopDecorationResolver looks;
    private final PioneerQueries pioneers;

    public PioneerMemberResolver(UserRepository users, ProfileRepository profiles, ShopDecorationResolver looks, PioneerQueries pioneers) {
        this.pioneers = pioneers;
        this.users = users;
        this.profiles = profiles;
        this.looks = looks;
    }

    /** 회원 ID → 표시(요청한 ID 가 모두 들어 있다 — 없는 회원은 탈퇴로) */
    @Transactional(readOnly = true)
    public Map<Long, PioneerMemberView> resolve(Collection<Long> userIds) {
        return resolve(userIds, false);
    }

    /**
     * @param revealPrivate 운영자 화면 — 비공개 회원도 닉네임·아바타를 내고 {@code private} 만 참으로 둔다
     */
    @Transactional(readOnly = true)
    public Map<Long, PioneerMemberView> resolve(Collection<Long> userIds, boolean revealPrivate) {
        Set<Long> ids = new LinkedHashSet<>(userIds);
        Map<Long, PioneerMemberView> out = new HashMap<>();
        if (ids.isEmpty()) {
            return out;
        }
        Map<Long, UserEntity> u = users.findAllById(ids).stream().collect(Collectors.toMap(UserEntity::getId, Function.identity()));
        Map<Long, ProfileEntity> p = profiles.findAllById(ids).stream().collect(Collectors.toMap(ProfileEntity::getUserId, Function.identity()));
        List<Long> visible = ids.stream().filter(id -> u.containsKey(id) && !u.get(id).isGone() && p.containsKey(id) && (revealPrivate || !p.get(id).isPrivate())).toList();
        Map<Long, AuthorLook> look = looks.resolve(visible);
        // 탈퇴한 회원 중 전설이 된 개척자는 박제 닉네임으로(계약 「실록 원칙」)
        Map<Long, String> legends = pioneers.legendNames(ids.stream().filter(id -> !u.containsKey(id) || u.get(id).isGone()).toList());
        for (Long id : ids) {
            UserEntity user = u.get(id);
            ProfileEntity profile = p.get(id);
            if (user == null || user.isGone() || profile == null || profile.getNickname() == null) {
                out.put(id, legends.containsKey(id) ? PioneerMemberView.legend(id, legends.get(id)) : PioneerMemberView.gone(id));
            } else if (profile.isPrivate() && !revealPrivate) {
                out.put(id, PioneerMemberView.hidden(id));
            } else {
                AuthorLook l = look.get(id);
                out.put(id, new PioneerMemberView(Long.toString(id), profile.getNickname(), l == null ? null : l.avatarUrl(), l == null ? null : l.avatarStillUrl(),
                        profile.isPrivate(), false, false));
            }
        }
        return out;
    }
}
