package com.community.installation.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * 설치 상태(행이 하나뿐이다, {@code id = 1}) — V4__installation.sql, V6__installation_board_preset.sql.
 *
 * <p>행은 마이그레이션이 만든다. 쓰기는 조건부 UPDATE 로만 한다({@code InstallationRepositoryQDSL} — 설치 토큰 해시 갱신·완료 표시는
 * {@code status = PENDING} 일 때만 먹는다)라 엔티티에는 값을 바꾸는 메서드가 없다. 설치 토큰은 <b>해시</b>만 들고 있다.
 *
 * <p>{@link #toString()} 은 값을 싣지 않는다(기본 {@code Object.toString} 을 그대로 쓴다).
 */
@Entity
@Table(name = "installation")
public class InstallationEntity {

    /** 행 번호 — 행은 하나뿐이라 항상 1 이다 */
    public static final int ROW_ID = 1;

    @Id
    private Integer id;

    @Enumerated(EnumType.STRING)
    private InstallationStatus status;

    /** 설치 토큰의 SHA-256(16진 64자). 설치가 끝나면 비워진다 */
    private String tokenHash;

    private Instant installedAt;

    /** 설치 때 만든 루트 운영자(최고 관리자, operators.id) */
    private Long rootOperatorId;

    /** 설치 때 고른 기본 게시판 구성의 아이디({@code NEUTRAL} · {@code IROBIT} …). 게시판을 실제로 만드는 적용은 게시판 기능에서 한다 */
    private String boardPreset;

    /** 고른 게시판 구성으로 기본 게시판을 만든(또는 게시판이 이미 있어 건너뛴) 시각 — V42__boards.sql. null 이면 아직 */
    private Instant boardPresetAppliedAt;

    /** 설치 때 「데모 데이터 포함」을 골랐는가(V171) */
    private boolean demoData;

    /** 데모를 넣은 결과 — {@code APPLIED} · {@code FAILED}, 고르지 않았으면 null(V171) */
    private String demoStatus;

    private Instant demoDoneAt;

    /** 설치 구성의 AI 기본 계정을 넣은(또는 넣을 것이 없어 건너뛴) 시각 — V266. null 이면 아직 */
    private Instant aiMembersSeededAt;

    /** 설치 구성의 AI 연애상담소 기본값(「AI 상담소」 말머리 · 상담사 3계정 — 꺼진 채)을 넣은(또는 넣을 곳이 없어 건너뛴) 시각 — V274. null 이면 아직 */
    private Instant counselSeededAt;

    /** 설치 구성의 질문·답변 AI 도우미(「AI 도우미」 — 꺼진 채)를 넣은(또는 건너뛴) 시각 — V329. null 이면 아직 */
    private Instant qaSeededAt;

    protected InstallationEntity() {
    }

    public Instant getQaSeededAt() {
        return qaSeededAt;
    }

    public Integer getId() {
        return id;
    }

    public InstallationStatus getStatus() {
        return status;
    }

    public boolean isCompleted() {
        return status == InstallationStatus.COMPLETED;
    }

    public Instant getInstalledAt() {
        return installedAt;
    }

    public Long getRootOperatorId() {
        return rootOperatorId;
    }

    public String getBoardPreset() {
        return boardPreset;
    }

    public Instant getBoardPresetAppliedAt() {
        return boardPresetAppliedAt;
    }

    public boolean isDemoData() {
        return demoData;
    }

    public String getDemoStatus() {
        return demoStatus;
    }

    public Instant getDemoDoneAt() {
        return demoDoneAt;
    }

    public Instant getAiMembersSeededAt() {
        return aiMembersSeededAt;
    }

    public Instant getCounselSeededAt() {
        return counselSeededAt;
    }
}
