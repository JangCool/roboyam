package com.community.auth.service;

import com.community.boardfavorite.service.BoardFavoriteDefaults;
import com.community.user.entity.MemberGender;
import com.community.user.entity.ProfileEntity;
import com.community.user.entity.UserEntity;
import com.community.user.exception.UserEmailTakenException;
import com.community.user.exception.UserNicknameTakenException;
import com.community.user.repository.master.ProfileRepository;
import com.community.user.repository.master.ProfileRepositoryQDSL;
import com.community.user.repository.master.UserRepository;
import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.exception.ErrorCode;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 이메일·비밀번호 회원 만들기의 DB 일 — 메서드마다 짧은 트랜잭션이다(비밀번호 해시는 이 밖에서 끝낸 뒤 부른다). 회원·프로필을 만드는 방식은 소셜 가입({@code SocialAccountWriter#createMember})과 같다
 * — {@code users}(비밀번호 있음, 이메일 인증 전) + {@code profiles}(기본 등급).
 * 공개 이메일 가입(api {@code SignupService})과 관리자의 운영자 회원 계정 새로 만들기(admin {@code OperatorMemberCreateService} — 부르는 쪽 트랜잭션에 참여한다)가 같이 쓴다.
 * 이메일·닉네임 중복은 409 이고, 동시에 같은 값으로 가입하면 유일 제약({@code ux_users_email}·{@code ux_profiles_nickname})이 마지막 방어선이다 — 같은 409 로 바꾼다.
 * 로그에는 회원 ID 만 남긴다(유일 제약 위반의 DB 문구에는 입력값이 실리므로 쓰지 않는다).
 */
@Service
public class MemberSignupWriter {

    private static final Logger log = LoggerFactory.getLogger(MemberSignupWriter.class);

    private final UserRepository users;
    private final ProfileRepository profiles;
    private final ProfileRepositoryQDSL profileQueries;
    private final SnowflakeIdGenerator ids;
    /** 게시판 즐겨찾기 기본 목록 — 가입 트랜잭션 안에서 넣는다(board-favorites-contract) */
    private final BoardFavoriteDefaults favoriteDefaults;
    private final com.community.pioneer.service.PioneerLegendNames legends;

    public MemberSignupWriter(UserRepository users, ProfileRepository profiles, ProfileRepositoryQDSL profileQueries, SnowflakeIdGenerator ids,
                              BoardFavoriteDefaults favoriteDefaults, com.community.pioneer.service.PioneerLegendNames legends) {
        this.favoriteDefaults = favoriteDefaults;
        this.legends = legends;
        this.users = users;
        this.profiles = profiles;
        this.profileQueries = profileQueries;
        this.ids = ids;
    }

    /**
     * 이메일·닉네임을 쓸 수 있는지 미리 본다(느린 비밀번호 해시 전에 거르려는 것 — 저장 때 다시 본다).
     *
     * @throws UserEmailTakenException    이미 그 이메일의 회원이 있다(409)
     * @throws UserNicknameTakenException 이미 그 닉네임의 회원이 있다(409, 대소문자 무시)
     */
    @Transactional(readOnly = true)
    public void assertAvailable(String email, String nickname) {
        if (users.existsByEmail(email)) {
            throw new UserEmailTakenException();
        }
        if (profileQueries.existsByNickname(nickname)) {
            throw new UserNicknameTakenException();
        }
        legends.assertNotLegend(nickname); // 전설이 된 개척자의 박제 닉네임(409 NICKNAME_LEGEND — pioneer-history-contract 규칙 6)
    }

    /**
     * 회원을 만든다(약관·개인정보·만 14세 동의 = 지금, 마지막 로그인 = 지금).
     *
     * @param email        정규화한 이메일
     * @param passwordHash bcrypt 해시
     * @param termsVersion 동의한 약관 버전(api {@code TermsVersionProvider#currentTermsVersion()} = {@code TermsService#currentAgreementVersion()})
     * @return 만든 회원 ID
     */
    @Transactional
    public long create(String email, String passwordHash, String nickname, String termsVersion) {
        return create(email, passwordHash, nickname, MemberGender.NONE, termsVersion);
    }

    /** 회원을 만든다 — 가입 때 고른 성별과 함께(선택 항목, 기본 「밝히지 않음」). 만든 회원 ID 를 돌려준다 */
    @Transactional
    public long create(String email, String passwordHash, String nickname, MemberGender gender, String termsVersion) {
        assertAvailable(email, nickname);
        Instant now = Instant.now();
        long userId = ids.nextId();
        try {
            users.persist(UserEntity.createWithPassword(userId, email, passwordHash, termsVersion, now));
            profiles.persist(ProfileEntity.create(userId, nickname, gender, now));
            users.flush();
        } catch (DataIntegrityViolationException e) {
            throw conflictOf(e); // 동시에 같은 이메일·닉네임으로 가입했다
        }
        // 게시판 즐겨찾기 기본 목록(board-favorites-contract) — 같은 트랜잭션
        favoriteDefaults.seedNewMember(userId);
        log.info("이메일·비밀번호 회원을 만들었다 userId={}", userId);
        return userId;
    }

    /**
     * 로그인 없는 회원을 만든다(이메일·비밀번호 없음, 이메일 인증 없음 — {@link UserEntity#createWithoutLogin}). 관리자의 운영자 회원 계정 「로그인 없이」 만들기
     * (admin {@code OperatorMemberCreateService}, {@code passwordMode = NONE})만 쓴다. 닉네임 중복만 본다(409, 대소문자 무시 — 동시면 유일 제약이 같은 409).
     *
     * @return 만든 회원 ID
     */
    @Transactional
    public long createWithoutLogin(String nickname, String termsVersion) {
        if (profileQueries.existsByNickname(nickname)) {
            throw new UserNicknameTakenException();
        }
        legends.assertNotLegend(nickname);
        Instant now = Instant.now();
        long userId = ids.nextId();
        try {
            users.persist(UserEntity.createWithoutLogin(userId, termsVersion, now));
            profiles.persist(ProfileEntity.create(userId, nickname, MemberGender.NONE, now));
            users.flush();
        } catch (DataIntegrityViolationException e) {
            throw conflictOf(e);
        }
        favoriteDefaults.seedNewMember(userId);
        log.info("로그인 없는 회원을 만들었다 userId={}", userId);
        return userId;
    }

    /** 유일 제약 이름으로 어느 칸이 겹쳤는지 가른다(DB 문구 자체는 입력값이 실려 로그·응답에 쓰지 않는다) */
    private static CommonException conflictOf(DataIntegrityViolationException e) {
        Throwable cause = NestedExceptionUtils.getMostSpecificCause(e);
        String text = cause.getMessage() == null ? "" : cause.getMessage();
        if (text.contains("ux_users_email")) {
            return new UserEmailTakenException();
        }
        if (text.contains("ux_profiles_nickname")) {
            return new UserNicknameTakenException();
        }
        log.error("이메일 가입 저장이 제약에 걸렸다 원인={}", cause.getClass().getSimpleName());
        return new CommonException(ErrorCode.INTERNAL);
    }
}
