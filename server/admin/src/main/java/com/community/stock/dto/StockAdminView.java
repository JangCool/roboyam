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
     * 하이퍼리퀴드 켜기·가격 튐 기준·투표 질문·휴게소 게시판·보기 조건·정보 게시판({@code infoBoardSlug}, 인기글이 이 게시판·산업·주식·주식 강좌에서 고른다).
     * DART 인증키는 값을 돌려주지 않는다 — {@code dartKeyConfigured} 넣어 둔 키가 있는가 · {@code dartKeyUpdatedAt}·{@code dartKeyUpdatedBy} 마지막으로 넣거나 지운 시각·운영자 이름 ·
     * {@code cryptoConfigured} 암호화 키({@code IROBIT_CRYPTO_KEY})가 있는가(없으면 키를 저장할 수 없다 — 503 {@code CRYPTO_KEY_MISSING}, 택배 조회 키 화면과 같은 뜻)
     */
    public record Settings(boolean hyperliquid, BigDecimal jumpPct, String voteQuestion, List<String> restBoardSlugs,
                           String restAccess, String infoBoardSlug, Instant updatedAt, boolean dartKeyConfigured, Instant dartKeyUpdatedAt, String dartKeyUpdatedBy, boolean cryptoConfigured) {

        public static Settings of(StockSettingsEntity s, String dartKeyUpdatedBy, boolean cryptoConfigured) {
            List<String> slugs = s.getRestBoardSlugs() == null || s.getRestBoardSlugs().isBlank() ? List.of() : List.of(s.getRestBoardSlugs().split(","));
            return new Settings(s.isHyperliquidEnabled(), s.getJumpPct(), s.getVoteQuestion(), slugs,
                    s.getRestAccess().name(), s.getInfoBoardSlug(), s.getUpdatedAt(), s.isDartKeyConfigured(), s.getDartKeyUpdatedAt(), dartKeyUpdatedBy, cryptoConfigured);
        }
    }

    /** DART 인증키 저장 — 앞뒤 공백은 지운다 */
    public record DartKeyRequest(String apiKey) {
    }

    public record SettingsRequest(Boolean hyperliquid, BigDecimal jumpPct, String voteQuestion, List<String> restBoardSlugs,
                                  String restAccess, String infoBoardSlug) {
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

    /** 일정 한 줄 */
    public record Event(String id, String date, Instant at, String title, String country, String importance) {

        public static Event of(StockEventEntity e) {
            return new Event(String.valueOf(e.getId()), e.getEventDate().toString(), e.getEventAt(), e.getTitle(), e.getCountry(), e.getImportance().name());
        }
    }

    /** {@code at} 은 ISO 순간(시각 미정이면 비움) */
    public record EventRequest(String date, String at, String title, String country, String importance) {
    }
}
