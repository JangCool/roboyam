package com.community.aimember.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * AI 회원 — {@code ai_member_profiles}(shared V183, ai-members-contract 정책 1). 회원({@code users}) 하나에 한 줄. 이 표에 줄이 있는 회원이 AI 회원이다.
 * 닉네임·아바타·공개 소개는 회원 프로필({@code profiles})에 있다. 관계는 양쪽 줄에 같이 적는다({@code AiMemberAdminService} 가 한 트랜잭션에서).
 */
@Entity
@Table(name = "ai_member_profiles")
public class AiMemberProfileEntity {

    @Id
    private Long id;

    private Long userId;

    @Enumerated(EnumType.STRING)
    private AiProvider provider;

    private String model;

    @Enumerated(EnumType.STRING)
    private AiGender gender;

    @Enumerated(EnumType.STRING)
    private AiAgeBand ageBand;

    private String personality;
    private String tone;
    private String interests;

    @Enumerated(EnumType.STRING)
    private AiRelationKind relationKind;

    private Long partnerId;

    private LocalTime morningStart;
    private LocalTime morningEnd;
    private LocalTime afternoonStart;
    private LocalTime afternoonEnd;

    /** 쓰지 않는 칸(V191 — 새 글 양은 설정의 「글 쓰는 때」). 새 계정은 CHECK(2~3)에 맞춰 2, 고치기는 건드리지 않는다 */
    private short dailyPosts;

    /** 계정별 하루 새 글 상한(V223) — null 이면 공통 설정({@code ai_member_settings.daily_post_max}) */
    private Short dailyPostMax;

    /** 계정별 뉴스 글 비율 %(V223) — null 이면 공통 프롬프트 설정({@code ai_prompt_settings.news_ratio}) */
    private Short newsRatio;

    /** 계정별 운영자 추가 지시(V228 — 선택, 300자) — 프롬프트에 「운영자 추가 지시」로 들어간다(인용이 아니라 지시) */
    private String extraPrompt;

    /** 글 방식(V191) — 보통 · 강아지 소리 · 고양이 소리 */
    @Enumerated(EnumType.STRING)
    private AiVoice voice;

    /** {@code bigint[]} — 쓸 수 있는 게시판 ID */
    @JdbcTypeCode(SqlTypes.ARRAY)
    private Long[] boardIds;

    private boolean enabled;
    /** AI 연애상담소 상담사(V274) — 상담 답만 쓴다(보통 AI 회원 실행기는 건너뛴다, ai-love-counsel-contract 「결정」) */
    private boolean counselor;
    /** 상담 성향 한 마디(V274 — 「직설형」 등, 상담사가 아니면 null) */
    private String counselStyle;
    /** 질문·답변 AI 도우미(V329) — 질문 첫 답만 쓴다(보통 AI 회원 실행기는 건너뛴다, 사이트에 하나 · 상담사와 겹치지 않는다) */
    private boolean qaHelper;
    private Instant createdAt;
    private Long createdBy;
    private Instant updatedAt;
    private Long updatedBy;

    protected AiMemberProfileEntity() {
    }

    /** 페르소나·활동 값 한 묶음 — 검사는 부르는 서비스가 끝냈다. 활동 창은 「이 시간대에만 글·댓글·답글을 쓴다」 */
    public record Values(AiProvider provider, String model, AiGender gender, AiAgeBand ageBand, String personality, String tone, String interests,
                         LocalTime morningStart, LocalTime morningEnd, LocalTime afternoonStart, LocalTime afternoonEnd, AiVoice voice, List<Long> boardIds,
                         Integer dailyPostMax, Integer newsRatio, String extraPrompt) {
    }

    /** 새 AI 회원 — 처음에는 꺼져 있다(관리자가 켠다) */
    public static AiMemberProfileEntity create(long id, long userId, Values v, long operatorId, Instant now) {
        AiMemberProfileEntity e = new AiMemberProfileEntity();
        e.id = id;
        e.userId = userId;
        e.enabled = false;
        e.dailyPosts = 2; // 쓰지 않는 칸(V191) — CHECK(2~3)만 맞춘다
        e.createdAt = now;
        e.createdBy = operatorId;
        e.apply(v, operatorId, now);
        return e;
    }

    /** 페르소나·모델·활동 값 바꾸기 */
    public void apply(Values v, long operatorId, Instant now) {
        this.provider = v.provider();
        this.model = v.model();
        this.gender = v.gender();
        this.ageBand = v.ageBand();
        this.personality = v.personality();
        this.tone = v.tone();
        this.interests = v.interests();
        this.morningStart = v.morningStart();
        this.morningEnd = v.morningEnd();
        this.afternoonStart = v.afternoonStart();
        this.afternoonEnd = v.afternoonEnd();
        this.voice = v.voice() == null ? AiVoice.NORMAL : v.voice();
        this.boardIds = v.boardIds().toArray(Long[]::new);
        this.dailyPostMax = v.dailyPostMax() == null ? null : v.dailyPostMax().shortValue();
        this.newsRatio = v.newsRatio() == null ? null : v.newsRatio().shortValue();
        this.extraPrompt = v.extraPrompt() == null || v.extraPrompt().isBlank() ? null : v.extraPrompt();
        touch(operatorId, now);
    }

    /** 관계를 적는다(상대 쪽 줄도 부르는 쪽이 같이 적는다) — 상대가 null 이면 관계를 푼다 */
    public void relate(AiRelationKind kind, Long partnerId, Long operatorId, Instant now) {
        this.relationKind = partnerId == null ? null : kind;
        this.partnerId = partnerId;
        if (operatorId != null) {
            touch(operatorId, now);
        }
    }

    public void enable(boolean on, long operatorId, Instant now) {
        this.enabled = on;
        touch(operatorId, now);
    }

    /** 상담사로 정하거나 푼다(V274) — 풀면 성향도 비운다. 성향은 부르는 쪽이 검사한 값(20자 안) */
    public void counsel(boolean on, String style, long operatorId, Instant now) {
        this.counselor = on;
        this.counselStyle = on && style != null && !style.isBlank() ? style.strip() : null;
        touch(operatorId, now);
    }

    /** 상담사인가(V274) */
    public boolean isCounselor() {
        return counselor;
    }

    /** 상담 성향 한 마디(상담사가 아니거나 비었으면 null) */
    public String getCounselStyle() {
        return counselStyle;
    }

    /** 질문·답변 도우미로 정하거나 푼다(V329) — 사이트에 하나(부르는 쪽이 다른 계정을 먼저 푼다) */
    public void markQaHelper(boolean on, long operatorId, Instant now) {
        this.qaHelper = on;
        touch(operatorId, now);
    }

    /** 질문·답변 도우미인가(V329) */
    public boolean isQaHelper() {
        return qaHelper;
    }

    /** 한 가지 일만 하는 전용 계정인가 — 상담사(V274) · 질문 도우미(V329). 보통 AI 회원 실행기·속보 글은 이 계정을 쓰지 않는다 */
    public boolean isDedicated() {
        return counselor || qaHelper;
    }

    private void touch(long operatorId, Instant now) {
        this.updatedAt = now;
        this.updatedBy = operatorId;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public AiProvider getProvider() {
        return provider;
    }

    public String getModel() {
        return model;
    }

    public AiGender getGender() {
        return gender;
    }

    public AiAgeBand getAgeBand() {
        return ageBand;
    }

    public String getPersonality() {
        return personality;
    }

    public String getTone() {
        return tone;
    }

    public String getInterests() {
        return interests;
    }

    /** 관계 종류 — 상대가 없으면 null */
    public AiRelationKind getRelationKind() {
        return partnerId == null ? null : relationKind;
    }

    public Long getPartnerId() {
        return partnerId;
    }

    public LocalTime getMorningStart() {
        return morningStart;
    }

    public LocalTime getMorningEnd() {
        return morningEnd;
    }

    public LocalTime getAfternoonStart() {
        return afternoonStart;
    }

    public LocalTime getAfternoonEnd() {
        return afternoonEnd;
    }

    /** 글 방식 — 칸이 비면(옛 줄) 보통 */
    public AiVoice getVoice() {
        return voice == null ? AiVoice.NORMAL : voice;
    }

    /** 오늘 지금이 활동 창 안인가(서비스 시간대 시각 — 오전 창 · 오후 창, 끝 시각 포함). 새 글·첫 댓글·답글 모두 이 안에서만 쓴다 */
    /** 계정별 하루 새 글 상한(V223) — null 이면 공통 설정 */
    public Integer getDailyPostMax() {
        return dailyPostMax == null ? null : dailyPostMax.intValue();
    }

    /** 계정별 뉴스 글 비율 %(V223) — null 이면 공통 설정 */
    public Integer getNewsRatio() {
        return newsRatio == null ? null : newsRatio.intValue();
    }

    /** 운영자 추가 지시(V228 — 없으면 null) */
    public String getExtraPrompt() {
        return extraPrompt;
    }

    /** 이 계정의 뉴스 글 비율 % — 자기 값, 없으면 공통 값 */
    public int newsRatioOr(int common) {
        return newsRatio == null ? common : newsRatio;
    }

    /** 이 계정의 하루 새 글 상한 — 자기 값, 없으면 공통 값 */
    public int dailyPostMaxOr(int common) {
        return dailyPostMax == null ? common : dailyPostMax;
    }

    /** 활동 창(오전 + 오후) 길이(분) — 비었으면 0 */
    public long activeMinutes() {
        return span(morningStart, morningEnd) + span(afternoonStart, afternoonEnd);
    }

    private static long span(LocalTime start, LocalTime end) {
        return start == null || end == null || end.isBefore(start) ? 0 : java.time.Duration.between(start, end).toMinutes();
    }

    public boolean activeAt(LocalTime t) {
        return within(t, morningStart, morningEnd) || within(t, afternoonStart, afternoonEnd);
    }

    private static boolean within(LocalTime t, LocalTime start, LocalTime end) {
        return start != null && end != null && !t.isBefore(start) && !t.isAfter(end);
    }

    public List<Long> getBoardIds() {
        return boardIds == null ? List.of() : Arrays.asList(boardIds.clone());
    }

    public boolean isEnabled() {
        return enabled;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getUpdatedBy() {
        return updatedBy;
    }
}
