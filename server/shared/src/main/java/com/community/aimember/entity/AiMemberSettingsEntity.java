package com.community.aimember.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** AI 회원 설정 — {@code ai_member_settings} 행 하나(id = 1, shared V183). 전체 정지 · 바로 게시 · 하루 호출 상한 · 회원 글 댓글 허용(기본 꺼짐) · 글 쓰는 때(V191) · 뉴스 관심 키워드(V230) */
@Entity
@Table(name = "ai_member_settings")
public class AiMemberSettingsEntity {

    public static final int ID = 1;
    /** 뉴스 관심 키워드 — 낱말 하나 최대 글자 수 · 최대 개수(V230, 관리자 저장 검사와 같다) */
    public static final int NEWS_KEYWORD_MAX = 30;
    public static final int NEWS_KEYWORDS_MAX = 60;

    @Id
    private Integer id;

    private boolean stopped;
    private Instant stoppedAt;
    private Long stoppedBy;
    private boolean instantPublish;

    @Enumerated(EnumType.STRING)
    private AiInstantScope instantScope;

    @JdbcTypeCode(SqlTypes.ARRAY)
    private Long[] instantAccountIds;

    private int dailyCallLimit;
    private boolean commentOnMemberPosts;
    /** 글 쓰는 때(V191) — 조용한 게시판 기준 일수 · 글이 잘 올라오는 게시판의 AI 글 간격(일) · 계정당 하루 최대 새 글 */
    private short quietDays;
    private short busyIntervalDays;
    private short dailyPostMax;
    /** 뉴스 관심 키워드(V230) — 쉼표로 이음, 빈 글자 = 거르지 않음. RSS·YOUTUBE 수집 항목은 제목·요약에 하나라도 들어간 것만 넣는다 */
    private String newsCollectKeywords;
    /** AI 연애상담소(V274) — 회원 한 명이 하루 올리는 상담 사연 수 · 사이트 하루 상한(0 = 받지 않음) */
    private short counselMemberDaily;
    private int counselSiteDaily;
    /** 질문·답변 AI 첫 답(V329) — 회원 한 명이 하루 받는 수 · 사이트 하루 상한(0 = 달지 않음). 넘으면 AI 답 없이 글만 올라간다 */
    private short qaMemberDaily;
    private int qaSiteDaily;
    /** 속보 글을 쓰는 AI 계정(V315 — {@code ai_member_profiles.id}) — null 이면 속보 글을 쓰지 않는다 */
    private Long breakingMemberId;
    private Instant updatedAt;
    private Long updatedBy;

    protected AiMemberSettingsEntity() {
    }

    /** 글 쓰는 때 값(검사를 마친 것) */
    public record PostTiming(int quietDays, int busyIntervalDays, int dailyPostMax) {
    }

    /** 전체 정지 켜기·끄기(바로 반영) */
    public void stop(boolean on, long operatorId, Instant now) {
        this.stopped = on;
        this.stoppedAt = on ? now : null;
        this.stoppedBy = on ? operatorId : null;
    }

    /** 설정 저장 — 바로 게시가 꺼져 있거나 범위가 전체면 고른 계정은 비운다 */
    public void save(boolean instantPublish, AiInstantScope scope, List<Long> accountIds, int dailyCallLimit, boolean commentOnMemberPosts, PostTiming timing,
                     long operatorId, Instant now) {
        this.instantPublish = instantPublish;
        this.instantScope = scope;
        this.instantAccountIds = instantPublish && scope == AiInstantScope.SELECTED ? accountIds.toArray(Long[]::new) : new Long[0];
        this.dailyCallLimit = dailyCallLimit;
        this.commentOnMemberPosts = commentOnMemberPosts;
        this.quietDays = (short) timing.quietDays();
        this.busyIntervalDays = (short) timing.busyIntervalDays();
        this.dailyPostMax = (short) timing.dailyPostMax();
        this.updatedAt = now;
        this.updatedBy = operatorId;
    }

    /** 뉴스 관심 키워드 저장(검사를 마친 것 — 낱말에 쉼표 없음). 「설정」 저장 시각({@code updatedAt})은 건드리지 않는다(감사 기록으로 남긴다) */
    public void saveNewsCollectKeywords(List<String> keywords) {
        this.newsCollectKeywords = String.join(",", keywords);
    }

    /** 속보 글 계정(V315) — null 이면 끔 */
    public Long getBreakingMemberId() {
        return breakingMemberId;
    }

    /** 속보 글 계정 저장(검사를 마친 것 — 있는 AI 계정 · 상담사 아님). 「설정」 저장 시각은 건드리지 않는다(감사 기록으로 남긴다) */
    public void saveBreakingMemberId(Long aiMemberId) {
        this.breakingMemberId = aiMemberId;
    }

    /** 뉴스 관심 키워드 — 저장한 차례, 빈 낱말·중복(대소문자 무시) 없음. 비면 거르지 않는다 */
    public List<String> getNewsCollectKeywords() {
        if (newsCollectKeywords == null || newsCollectKeywords.isBlank()) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String k : newsCollectKeywords.split(",")) {
            String t = k.strip();
            if (!t.isEmpty() && seen.add(t.toLowerCase(Locale.ROOT))) {
                out.add(t);
            }
        }
        return List.copyOf(out);
    }

    /** 그 AI 계정이 바로 게시 대상인가(정책 6) */
    public boolean instantFor(long aiMemberId) {
        if (!instantPublish) {
            return false;
        }
        return instantScope != AiInstantScope.SELECTED || getInstantAccountIds().contains(aiMemberId);
    }

    public boolean isStopped() {
        return stopped;
    }

    public Instant getStoppedAt() {
        return stoppedAt;
    }

    public Long getStoppedBy() {
        return stoppedBy;
    }

    public boolean isInstantPublish() {
        return instantPublish;
    }

    public AiInstantScope getInstantScope() {
        return instantScope == null ? AiInstantScope.ALL : instantScope;
    }

    public List<Long> getInstantAccountIds() {
        return instantAccountIds == null ? List.of() : Arrays.asList(instantAccountIds.clone());
    }

    public int getDailyCallLimit() {
        return dailyCallLimit;
    }

    public boolean isCommentOnMemberPosts() {
        return commentOnMemberPosts;
    }

    public PostTiming getPostTiming() {
        return new PostTiming(quietDays, busyIntervalDays, dailyPostMax);
    }

    /** AI 연애상담소 하루 상한(V274) — 회원 한 명 · 사이트 전체(한국 날짜, 0 = 받지 않음) */
    public record CounselLimits(int memberDaily, int siteDaily) {
    }

    public CounselLimits getCounselLimits() {
        return new CounselLimits(counselMemberDaily, counselSiteDaily);
    }

    /** 상담소 하루 상한 저장(검사를 마친 것 — 회원 0~10 · 사이트 0~5000) */
    public void saveCounselLimits(CounselLimits limits, long operatorId, Instant now) {
        this.counselMemberDaily = (short) limits.memberDaily();
        this.counselSiteDaily = limits.siteDaily();
        this.updatedAt = now;
        this.updatedBy = operatorId;
    }

    /** 질문·답변 AI 첫 답 하루 상한(V329) — 회원 한 명 · 사이트 전체(한국 날짜, 0 = 달지 않음) */
    public record QaLimits(int memberDaily, int siteDaily) {
    }

    public QaLimits getQaLimits() {
        return new QaLimits(qaMemberDaily, qaSiteDaily);
    }

    /** 질문 첫 답 하루 상한 저장(검사를 마친 것 — 회원 0~20 · 사이트 0~5000) */
    public void saveQaLimits(QaLimits limits, long operatorId, Instant now) {
        this.qaMemberDaily = (short) limits.memberDaily();
        this.qaSiteDaily = limits.siteDaily();
        this.updatedAt = now;
        this.updatedBy = operatorId;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getUpdatedBy() {
        return updatedBy;
    }
}
