package com.community.user.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.DynamicUpdate;

/**
 * 회원 계정 — V2__auth.sql 의 {@code users}. 닉네임·등급은 {@link ProfileEntity} 에 있다.
 *
 * <p>ID 는 애플리케이션이 발급(Snowflake)하므로 새 회원은 {@code persist()} 로 넣는다 — {@code save()} 는 INSERT 앞에 불필요한 SELECT 가 붙는다.
 * 지금은 로그인에 필요한 칸만 매핑했다(탈퇴·정지 처리·회원가입 등은 그 기능을 만들 때 더한다). 운영자는 회원이 아니라 {@code OperatorEntity} 다.
 *
 * <p>{@link DynamicUpdate}: 고친 열만 UPDATE 한다 — 로그인 시각을 갱신하면서, 다른 흐름이 따로 바꾼 열(상태·역할 등)을 읽어 둔 낡은 값으로 되써서 덮어쓰지 않게 한다.
 *
 * <p>{@link #toString()} 은 값을 싣지 않는다(기본 {@code Object.toString} 을 그대로 쓴다) — 이메일·비밀번호 해시가 로그에 새지 않게.
 */
@Entity
@Table(name = "users")
@DynamicUpdate
public class UserEntity {

    @Id
    private Long id;

    /** 소문자로 정규화해 저장 */
    private String email;

    private String passwordHash;

    @Enumerated(EnumType.STRING)
    private Role role;

    @Enumerated(EnumType.STRING)
    private UserStatus status;

    private Instant emailVerifiedAt;
    private String termsVersion;
    private Instant termsAgreedAt;
    private Instant ageConfirmedAt;
    private Instant lastLoginAt;
    private Instant createdAt;
    private Instant updatedAt;
    /** 탈퇴한 시각. 있으면 로그인할 수 없다 */
    private Instant deletedAt;

    protected UserEntity() {
    }

    /**
     * 소셜 계정으로 가입한 새 회원 — 비밀번호가 없다(소셜 로그인만 된다). 가입하면서 바로 로그인하므로 마지막 로그인 시각도 지금이다.
     *
     * @param email         공급자가 준 이메일(소문자로 정규화한 값). 안 줬으면 null
     * @param emailVerified 공급자가 그 이메일을 확인했다고 했는가 — 그때만 인증 완료로 둔다(아니면 이메일 인증 흐름을 따른다)
     * @param termsVersion  동의한 약관 버전. 이용약관·개인정보 처리방침·만 14세 이상 확인을 모두 {@code now} 에 받았다
     */
    public static UserEntity createSocial(long id, String email, boolean emailVerified, String termsVersion, Instant now) {
        UserEntity user = new UserEntity();
        user.id = id;
        user.email = email;
        user.passwordHash = null;
        user.role = Role.USER;
        user.status = UserStatus.ACTIVE;
        user.emailVerifiedAt = email != null && emailVerified ? now : null;
        user.termsVersion = termsVersion;
        user.termsAgreedAt = now;
        user.ageConfirmedAt = now;
        user.lastLoginAt = now;
        user.createdAt = now;
        user.updatedAt = now;
        return user;
    }

    /**
     * 이메일·비밀번호로 가입한 새 회원 — 이메일은 인증 전이다(인증 메일 흐름을 따른다). 가입하면서 바로 로그인하므로 마지막 로그인 시각도 지금이다.
     *
     * @param email        소문자로 정규화한 이메일
     * @param passwordHash bcrypt 해시(원문을 넘기지 않는다)
     * @param termsVersion 동의한 약관 버전. 이용약관·개인정보 처리방침·만 14세 이상 확인을 모두 {@code now} 에 받았다
     */
    public static UserEntity createWithPassword(long id, String email, String passwordHash, String termsVersion, Instant now) {
        UserEntity user = new UserEntity();
        user.id = id;
        user.email = email;
        user.passwordHash = passwordHash;
        user.role = Role.USER;
        user.status = UserStatus.ACTIVE;
        user.emailVerifiedAt = null;
        user.termsVersion = termsVersion;
        user.termsAgreedAt = now;
        user.ageConfirmedAt = now;
        user.lastLoginAt = now;
        user.createdAt = now;
        user.updatedAt = now;
        return user;
    }

    /**
     * 관리자가 만드는 로그인 없는 운영 계정(operator-member-account-contract 「로그인 없는 운영 계정 만들기(2026-12-03)」) — 이메일·비밀번호·소셜 연결이 없어
     * <b>로그인할 수 없다</b>(글쓴이 이름으로만 쓴다). 이메일 인증도 없다(보낼 주소가 없다). 약관 버전·마지막 로그인은 이메일 가입과 같이 둔다(관리자가 운영팀 계정으로 만든 것으로 본다).
     *
     * @param termsVersion 지금 약관 버전
     */
    public static UserEntity createWithoutLogin(long id, String termsVersion, Instant now) {
        UserEntity user = new UserEntity();
        user.id = id;
        user.email = null;
        user.passwordHash = null;
        user.role = Role.USER;
        user.status = UserStatus.ACTIVE;
        user.emailVerifiedAt = null;
        user.termsVersion = termsVersion;
        user.termsAgreedAt = now;
        user.ageConfirmedAt = now;
        user.lastLoginAt = null; // 로그인 없는 계정 — AI 회원 계정과 같이 비운다
        user.createdAt = now;
        user.updatedAt = now;
        return user;
    }

    /** AI 회원 계정의 약관 버전 칸 값 — 사람이 동의한 것이 아니다(ai-members-contract 정책 1) */
    public static final String AI_ACCOUNT_TERMS = "AI-ACCOUNT";

    /**
     * 관리자가 만드는 AI 회원 계정(ai-members-contract 정책 1) — 이메일·비밀번호·소셜 연결이 없어 <b>로그인할 수 없다</b>. 글·댓글 쓰기 판정(이메일 인증 필요)을 사람 회원과 같은
     * 길로 지나도록 인증 시각은 만든 시각으로 둔다(보낼 주소가 없으니 메일은 가지 않는다). 약관 칸은 {@link #AI_ACCOUNT_TERMS}.
     */
    public static UserEntity createAiAccount(long id, Instant now) {
        UserEntity user = new UserEntity();
        user.id = id;
        user.email = null;
        user.passwordHash = null;
        user.role = Role.USER;
        user.status = UserStatus.ACTIVE;
        user.emailVerifiedAt = now;
        user.termsVersion = AI_ACCOUNT_TERMS;
        user.termsAgreedAt = now;
        user.ageConfirmedAt = now;
        user.lastLoginAt = null;
        user.createdAt = now;
        user.updatedAt = now;
        return user;
    }

    /** 이메일 인증을 마쳤다(이미 인증했으면 그대로 둔다) */
    public void markEmailVerified(Instant now) {
        if (this.emailVerifiedAt == null) {
            this.emailVerifiedAt = now;
            this.updatedAt = now;
        }
    }

    /** 비밀번호를 바꿨다(변경·재설정) — {@code passwordHash} 는 bcrypt 해시다 */
    public void changePassword(String passwordHash, Instant now) {
        this.passwordHash = passwordHash;
        this.updatedAt = now;
    }

    /** 이메일 변경 링크를 눌러 새 주소로 바꿨다 — 그 주소로 링크를 받았으므로 인증된 상태다 */
    public void changeEmail(String email, Instant now) {
        this.email = email;
        this.emailVerifiedAt = now;
        this.updatedAt = now;
    }

    /** 로그인했다 — 마지막 로그인 시각만 고친다 */
    public void markLoggedIn(Instant now) {
        this.lastLoginAt = now;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public Role getRole() {
        return role;
    }

    public UserStatus getStatus() {
        return status;
    }

    /** 비밀번호 해시. 응답·로그에 싣지 않는다(소셜로만 가입한 계정은 null) */
    public String getPasswordHash() {
        return passwordHash;
    }

    /** 비밀번호가 있는 계정인가(소셜로만 가입했으면 false) */
    public boolean hasPassword() {
        return passwordHash != null && !passwordHash.isEmpty();
    }

    public boolean isEmailVerified() {
        return emailVerifiedAt != null;
    }

    public Instant getEmailVerifiedAt() {
        return emailVerifiedAt;
    }

    public String getTermsVersion() {
        return termsVersion;
    }

    public Instant getTermsAgreedAt() {
        return termsAgreedAt;
    }

    /** 만 14세 이상 확인 시각 */
    public Instant getAgeConfirmedAt() {
        return ageConfirmedAt;
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }

    /** 가입 시각 */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /** 탈퇴한 시각 — 탈퇴하지 않았으면 null */
    public Instant getDeletedAt() {
        return deletedAt;
    }

    /** 탈퇴했거나 지워진 계정인가 — 로그인할 수 없고 로그인 상태로 보지 않는다 */
    public boolean isGone() {
        return status == UserStatus.WITHDRAWN || deletedAt != null;
    }
}
