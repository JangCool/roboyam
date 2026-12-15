package com.community.stock.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * 주식 페이지 설정 1행({@code stock_settings}, shared V300) — 출처 켜기/끄기 · 가격 튐 기준 · 투표 질문 · 휴게소 게시판·보기 조건 · 정보 게시판.
 * 관리자 서버만 바꾼다({@link #change}), 공개 사이트 서버와 수집기는 읽는다.
 */
@Entity
@Table(name = "stock_settings")
public class StockSettingsEntity {

    public static final short ID = 1;

    @Id
    private Short id;

    private boolean hyperliquidEnabled;
    private BigDecimal jumpPct;
    private String voteQuestion;
    /** 멘탈회복센터 카드 1층(개미 응급실) 게시판 목록(쉼표) — 사진 없는 글도 넣는다 */
    private String restBoardSlugs;
    /** 2층(현실도피 상영관) 게시판 목록(쉼표, shared V310) — 사진 있는 글만, 비면 2층을 숨긴다 */
    @Column(name = "rest_floor2_slugs")
    private String restFloor2Slugs;
    /** 정보 게시판 주소(shared V301, V302 부터 기본 stock — 주식 정보 게시판을 없애고 산업·주식으로) — 인기글이 이 게시판·산업·주식(stock)·주식 강좌(stock-lecture)에서 고른다 */
    private String infoBoardSlug;

    @Enumerated(EnumType.STRING)
    private StockRestAccess restAccess;

    /** 채팅(shared V309) — 비회원 쓰기 · 이미지 한도(회원당 n분에 m번) · 홍보 낱말(줄바꿈 목록) */
    private boolean chatGuestWriteEnabled;
    private boolean chatImageLimitEnabled;
    private short chatImageWindowMinutes;
    private short chatImageCount;
    private String chatBlockedWords;

    /** 채팅 스티커(shared V354) — 회원마다 보내기 간격(초, 10~600) · 위 띠에 머무는 시간(초, 30~3600) */
    private short stickerSendIntervalSec;
    private short stickerPinSec;

    private Long updatedBy;
    private Instant updatedAt;

    /** 공시 소식 수집이 마지막으로 성공한 시각 — 수집 배치가 따로 쓴다(이 엔티티로는 쓰지 않아 운영자 저장과 섞이지 않는다) */
    @Column(insertable = false, updatable = false)
    private Instant disclosureCollectedAt;

    /** DART 인증키 암호문 · 바꾼 시각 · 사람 — 키 저장·지우기만 따로 쓴다(이 엔티티로는 쓰지 않아 운영자 설정 저장과 섞이지 않는다). 값은 화면에 내보내지 않는다 */
    @Column(insertable = false, updatable = false)
    private String dartKeyCipher;

    @Column(insertable = false, updatable = false)
    private Instant dartKeyUpdatedAt;

    @Column(insertable = false, updatable = false)
    private Long dartKeyUpdatedBy;

    protected StockSettingsEntity() {
    }

    /** 모든 칸을 한 번에 바꾼다(관리자 저장 — 검사는 서비스가 끝냈다) */
    public void change(boolean hyperliquid, BigDecimal jump, String question, String restBoards, String restFloor2, String infoBoard, StockRestAccess access,
                       long operatorId, Instant now) {
        this.hyperliquidEnabled = hyperliquid;
        this.jumpPct = jump;
        this.voteQuestion = question;
        this.restBoardSlugs = restBoards;
        this.restFloor2Slugs = restFloor2;
        this.infoBoardSlug = infoBoard;
        this.restAccess = access;
        this.updatedBy = operatorId;
        this.updatedAt = now;
    }

    /** 채팅 설정 칸을 바꾼다(관리자 저장 — 검사는 서비스가 끝냈다, 같은 저장의 {@link #change} 가 바꾼 사람·시각을 찍는다) */
    public void changeChat(boolean guestWrite, boolean imageLimit, int windowMinutes, int imageCount, String blockedWords) {
        this.chatGuestWriteEnabled = guestWrite;
        this.chatImageLimitEnabled = imageLimit;
        this.chatImageWindowMinutes = (short) windowMinutes;
        this.chatImageCount = (short) imageCount;
        this.chatBlockedWords = blockedWords;
    }

    /** 채팅 스티커 설정을 바꾼다(관리자 「채팅 스티커」 탭 저장 — 검사는 서비스가 끝냈다) */
    public void changeSticker(int sendIntervalSec, int pinSec, long operatorId, Instant now) {
        this.stickerSendIntervalSec = (short) sendIntervalSec;
        this.stickerPinSec = (short) pinSec;
        this.updatedBy = operatorId;
        this.updatedAt = now;
    }

    public int getStickerSendIntervalSec() {
        return stickerSendIntervalSec;
    }

    public int getStickerPinSec() {
        return stickerPinSec;
    }

    public boolean isChatGuestWriteEnabled() {
        return chatGuestWriteEnabled;
    }

    public boolean isChatImageLimitEnabled() {
        return chatImageLimitEnabled;
    }

    public int getChatImageWindowMinutes() {
        return chatImageWindowMinutes;
    }

    public int getChatImageCount() {
        return chatImageCount;
    }

    /** 홍보 낱말 원문(줄바꿈 목록, 빈 글자일 수 있다) */
    public String getChatBlockedWords() {
        return chatBlockedWords;
    }

    public boolean isDartKeyConfigured() {
        return dartKeyCipher != null;
    }

    public Instant getDartKeyUpdatedAt() {
        return dartKeyUpdatedAt;
    }

    public Long getDartKeyUpdatedBy() {
        return dartKeyUpdatedBy;
    }

    public Instant getDisclosureCollectedAt() {
        return disclosureCollectedAt;
    }

    public boolean isHyperliquidEnabled() {
        return hyperliquidEnabled;
    }

    public BigDecimal getJumpPct() {
        return jumpPct;
    }

    public String getVoteQuestion() {
        return voteQuestion;
    }

    public String getRestBoardSlugs() {
        return restBoardSlugs;
    }

    public String getRestFloor2Slugs() {
        return restFloor2Slugs;
    }

    public String getInfoBoardSlug() {
        return infoBoardSlug;
    }

    public StockRestAccess getRestAccess() {
        return restAccess;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
