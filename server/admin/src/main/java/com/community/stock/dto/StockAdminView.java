package com.community.stock.dto;

import com.community.stock.entity.StockEventEntity;
import com.community.stock.entity.StockItemEntity;
import com.community.stock.entity.StockQuoteEntity;
import com.community.stock.entity.StockSettingsEntity;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** 주식 페이지 관리 API 의 응답·요청 모양(관리자 서버) */
public final class StockAdminView {

    private StockAdminView() {
    }

    /**
     * 하이퍼리퀴드 켜기·가격 튐 기준·투표 질문·멘탈회복센터 1층 게시판({@code restBoardSlugs})·2층 게시판({@code restFloor2Slugs}, shared V310 — 비면 2층 숨김)·보기 조건·정보 게시판({@code infoBoardSlug}, 인기글이 이 게시판·산업·주식·주식 강좌에서 고른다).
     * DART 인증키는 값을 돌려주지 않는다 — {@code dartKeyConfigured} 넣어 둔 키가 있는가 · {@code dartKeyUpdatedAt}·{@code dartKeyUpdatedBy} 마지막으로 넣거나 지운 시각·운영자 이름 ·
     * {@code cryptoConfigured} 암호화 키({@code IROBIT_CRYPTO_KEY})가 있는가(없으면 키를 저장할 수 없다 — 503 {@code CRYPTO_KEY_MISSING}, 택배 조회 키 화면과 같은 뜻).
     * 채팅(shared V309): {@code chatGuestWriteEnabled} 비회원 쓰기 · {@code chatImageLimitEnabled}·{@code chatImageWindowMinutes}·{@code chatImageCount} 이미지 한도(회원당 n분에 m번) ·
     * {@code chatBlockedWords} 홍보 낱말(줄바꿈 목록).
     */
    public record Settings(boolean hyperliquid, BigDecimal jumpPct, String voteQuestion, List<String> restBoardSlugs, List<String> restFloor2Slugs,
                           String restAccess, String infoBoardSlug, Instant updatedAt, boolean dartKeyConfigured, Instant dartKeyUpdatedAt, String dartKeyUpdatedBy, boolean cryptoConfigured,
                           boolean chatGuestWriteEnabled, boolean chatImageLimitEnabled, int chatImageWindowMinutes, int chatImageCount, String chatBlockedWords) {

        public static Settings of(StockSettingsEntity s, String dartKeyUpdatedBy, boolean cryptoConfigured) {
            return new Settings(s.isHyperliquidEnabled(), s.getJumpPct(), s.getVoteQuestion(), slugs(s.getRestBoardSlugs()), slugs(s.getRestFloor2Slugs()),
                    s.getRestAccess().name(), s.getInfoBoardSlug(), s.getUpdatedAt(), s.isDartKeyConfigured(), s.getDartKeyUpdatedAt(), dartKeyUpdatedBy, cryptoConfigured,
                    s.isChatGuestWriteEnabled(), s.isChatImageLimitEnabled(), s.getChatImageWindowMinutes(), s.getChatImageCount(), s.getChatBlockedWords());
        }

        private static List<String> slugs(String raw) {
            return raw == null || raw.isBlank() ? List.of() : List.of(raw.split(","));
        }
    }

    /** DART 인증키 저장 — 앞뒤 공백은 지운다 */
    public record DartKeyRequest(String apiKey) {
    }

    /** 채팅 칸(chat*)·2층 게시판({@code restFloor2Slugs})은 보내지 않으면(null) 그대로 둔다 — 그 칸이 없던 화면의 저장이 값을 덮지 않게 */
    public record SettingsRequest(Boolean hyperliquid, BigDecimal jumpPct, String voteQuestion, List<String> restBoardSlugs, List<String> restFloor2Slugs,
                                  String restAccess, String infoBoardSlug, Boolean chatGuestWriteEnabled, Boolean chatImageLimitEnabled, Integer chatImageWindowMinutes,
                                  Integer chatImageCount, String chatBlockedWords) {
    }

    /**
     * 채팅 관리 목록 한 줄 — 작성자(회원 ID·닉네임 또는 비회원 브라우저 ID·4자) · IP 해시(같은 사람 묶어 보기용, 원본 IP 없음) · 가림 사유·운영자·시각.
     * 가린 줄은 내용·이미지가 비어 있다.
     */
    public record ChatMessage(String id, String authorId, String nickname, Integer level, String guestId, String guestCode, String stockKey, String html, String text,
                              String imageUrl, boolean hidden, String hiddenReason, String hiddenBy, Instant hiddenAt, String ipHash, Instant createdAt) {
    }

    /** 채팅 관리 목록 — 새것부터, {@code nextBefore} 를 다음 {@code before} 로(끝이면 null) */
    public record ChatPage(List<ChatMessage> items, String nextBefore) {
    }

    /** 가리기 — 사유(선택, 200자) */
    public record ChatHideRequest(String reason) {
    }

    /**
     * 항목 한 줄 — 켜기·기호·배수는 고칠 수 있고 나머지는 보기만. {@code quote} = 지금 표에 있는 최신 값(없으면 null) — 배수가 맞는지 보는 데 쓴다
     */
    public record Item(String key, String group, int sortOrder, String type, String name, String nameEn, String code, String source, boolean estimate, boolean enabled,
                       String hlSymbol, BigDecimal multiplier, Instant updatedAt, Quote quote) {

        public static Item of(StockItemEntity i, StockQuoteEntity q) {
            return new Item(i.getItemKey(), i.getGroupKey(), i.getSortOrder(), i.getItemType(), i.getName(), i.getNameEn(), i.getCode(), i.getSource(), i.isEstimate(),
                    i.isEnabled(), i.getHlSymbol(), i.getMultiplier(), i.getUpdatedAt(), q == null ? null : Quote.of(q));
        }
    }

    /** 최신 값 — {@code refValue} 는 등락을 셀 때 쓴 기준 스냅샷(없으면 null) */
    public record Quote(BigDecimal value, BigDecimal changePct, boolean checking, String source, BigDecimal refValue, Instant updatedAt) {

        static Quote of(StockQuoteEntity q) {
            return new Quote(q.getValue(), q.getChangePct(), q.isChecking(), q.getSource(), q.getRefValue(), q.getUpdatedAt());
        }
    }

    public record ItemRequest(Boolean enabled, String hlSymbol, BigDecimal multiplier) {
    }

    /** 일정 한 줄 — {@code source} = OPERATOR(운영자 입력·씨앗) | AUTO(자동 채우기 배치 stock-event-sync 가 넣은 줄 — 고치면 OPERATOR 가 된다) */
    public record Event(String id, String date, Instant at, String title, String country, String importance, String source) {

        public static Event of(StockEventEntity e) {
            return new Event(String.valueOf(e.getId()), e.getEventDate().toString(), e.getEventAt(), e.getTitle(), e.getCountry(), e.getImportance().name(),
                    e.getSource() == null ? null : e.getSource().name());
        }
    }

    /** {@code at} 은 ISO 순간(시각 미정이면 비움) */
    public record EventRequest(String date, String at, String title, String country, String importance) {
    }
}
