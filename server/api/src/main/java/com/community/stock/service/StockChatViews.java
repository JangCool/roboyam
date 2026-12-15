package com.community.stock.service;

import com.community.media.service.ImageStorage;
import com.community.pointshop.service.AvatarLooks;
import com.community.stock.dto.response.StockChatMessageView;
import com.community.stock.dto.response.StockChatStockView;
import com.community.stock.entity.StockItemEntity;
import com.community.stock.entity.StockQuoteEntity;
import com.community.stock.repository.master.StockChatStore.MessageRow;
import com.community.stock.repository.master.StockCorpStore;
import com.community.stock.repository.master.StockCorpStore.CorpName;
import com.community.stock.repository.master.StockItemRepository;
import com.community.stock.repository.master.StockMarketStore;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 채팅 줄 → 화면 모양. 종목 태그는 시세 항목 표(이름) + 최신 값 표(지금 등락률 — 확인 중이면 null) + 국내 상장사 표(이름)를 한 번에 읽어 채우고, 이미지 주소는 저장소가 만든다.
 * 회원 아바타는 글 · 댓글 작성자와 같은 {@link AvatarLooks} 로 목록마다 한 번에 푼다.
 * {@code mine} 은 받는 사람(회원 ID · 비회원 브라우저 ID) 기준이다. 지연 로딩이 없다(프로젝션만 쓴다 — SSE 스레드에서도 부른다).
 */
@Component
public class StockChatViews {

    private final StockItemRepository items;
    private final StockMarketStore market;
    private final StockCorpStore corpStore;
    private final ImageStorage storage;
    private final AvatarLooks avatarLooks;

    public StockChatViews(StockItemRepository items, StockMarketStore market, StockCorpStore corpStore, ImageStorage storage, AvatarLooks avatarLooks) {
        this.items = items;
        this.market = market;
        this.corpStore = corpStore;
        this.storage = storage;
        this.avatarLooks = avatarLooks;
    }

    /** 줄 목록 → 화면 모양(차례 그대로) */
    public List<StockChatMessageView> views(List<MessageRow> rows, Long viewerId, String viewerGuestId) {
        Set<String> keys = new LinkedHashSet<>();
        rows.forEach(r -> {
            if (r.stockKey() != null) {
                keys.add(r.stockKey());
            }
        });
        Map<String, StockChatStockView> stocks = stocks(keys);
        Map<Long, AvatarLooks.Look> avatars = avatars(rows);
        return rows.stream().map(r -> view(r, stocks, avatars, viewerId, viewerGuestId)).toList();
    }

    /**
     * 회원 ID → 아바타 그림(주소 · 움직이는 것의 정지 그림) — 글 · 댓글 작성자와 같은 판정({@link AvatarLooks}, {@code ShopDecorationResolver} 가 쓰는 것). 고른 값은 메시지 줄이 닉네임과 같은 조인으로
     * 이미 읽었으니({@link MessageRow#profileImage}) 더 읽지 않고, 내가 올린 아바타를 쓰는 회원이 있을 때만 승인된 신청을 한 번(IN) 읽는다. 가린 줄 · 비회원은 뺀다.
     */
    private Map<Long, AvatarLooks.Look> avatars(List<MessageRow> rows) {
        Map<Long, String> images = new HashMap<>();
        for (MessageRow r : rows) {
            if (r.authorId() != null && !r.hidden()) {
                images.putIfAbsent(r.authorId(), r.profileImage());
            }
        }
        return images.isEmpty() ? Map.of() : avatarLooks.of(images);
    }

    /**
     * 키 → 종목 태그(없는 항목은 빠진다) — 키 차례. 시세 항목 키는 항목 표 + 최신 값 표, 상장사 키({@code kr:종목코드})는 상장사 표의 이름
     * (상장 여부와 상관없이 — 상장폐지돼도 이미 붙은 메시지는 이름을 보인다, 등락 null).
     */
    public Map<String, StockChatStockView> stocks(Collection<String> keys) {
        Map<String, StockChatStockView> out = new LinkedHashMap<>();
        if (keys.isEmpty()) {
            return out;
        }
        List<String> itemKeys = new ArrayList<>();
        Map<String, String> corpCodes = new HashMap<>();
        for (String key : keys) {
            String code = StockCorpDirectory.code(key);
            if (code != null) {
                corpCodes.put(key, code);
            } else {
                itemKeys.add(key);
            }
        }
        Map<String, StockItemEntity> byKey = new HashMap<>();
        Map<String, StockQuoteEntity> quotes = new HashMap<>();
        if (!itemKeys.isEmpty()) {
            items.findAllById(itemKeys).forEach(i -> byKey.put(i.getItemKey(), i));
            if (!byKey.isEmpty()) {
                market.quotes().forEach(q -> quotes.put(q.getItemKey(), q));
            }
        }
        Map<String, CorpName> corps = new HashMap<>();
        corpStore.names(Set.copyOf(corpCodes.values())).forEach(c -> corps.put(c.stockCode(), c));
        for (String key : keys) {
            String code = corpCodes.get(key);
            if (code != null) {
                CorpName corp = corps.get(code);
                if (corp != null) {
                    out.put(key, new StockChatStockView(key, corp.name(), corp.nameEn(), null, false, false));
                }
                continue;
            }
            StockItemEntity item = byKey.get(key);
            if (item == null) {
                continue;
            }
            StockQuoteEntity q = quotes.get(key);
            out.put(key, new StockChatStockView(key, item.getName(), item.getNameEn(), q == null || q.isChecking() ? null : q.getChangePct(), item.isEstimate(), true));
        }
        return out;
    }

    /** @param avatars 회원 ID → 아바타 그림({@link #avatars}) — 비회원 · 가린 줄은 없다 */
    public StockChatMessageView view(MessageRow r, Map<String, StockChatStockView> stocks, Map<Long, AvatarLooks.Look> avatars, Long viewerId, String viewerGuestId) {
        boolean member = r.authorId() != null;
        AvatarLooks.Look avatar = member && !r.hidden() ? avatars.get(r.authorId()) : null;
        StockChatMessageView.Image image = r.hidden() || r.imageKey() == null ? null
                : new StockChatMessageView.Image(storage.publicUrl(r.imageKey()), r.imageWidth() == null ? 0 : r.imageWidth(), r.imageHeight() == null ? 0 : r.imageHeight());
        return new StockChatMessageView(Long.toString(r.id()), member ? Objects.requireNonNullElse(r.nickname(), "") : "", member ? Objects.requireNonNullElse(r.level(), 1) : null, member ? r.gradeKey() : null,
                avatar == null ? null : avatar.url(), avatar == null ? null : avatar.stillUrl(), member ? null : r.guestCode(), member ? null : r.guestIp(), r.stockKey() == null ? null : stocks.get(r.stockKey()), r.hidden() ? "" : r.html(), r.hidden() ? "" : r.text(), image,
                r.createdAt(), mine(r.authorId(), r.guestId(), viewerId, viewerGuestId), r.hidden(), quote(r), r.hiddenBy(), sticker(r));
    }

    /** 스티커 — 가린 줄 · 보통 메시지는 없다 */
    public StockChatMessageView.Sticker sticker(MessageRow r) {
        com.community.stock.repository.master.StockChatStore.Sticker s = r.sticker();
        if (r.hidden() || s == null) {
            return null;
        }
        return new StockChatMessageView.Sticker(s.id() == null ? null : Long.toString(s.id()), s.name(), StockStickerImages.url(s.image(), storage), s.qty(), s.points(),
                s.message(), s.pinnedUntil());
    }

    /** 인용 — 가린 줄은 없다 */
    public static StockChatMessageView.Quote quote(MessageRow r) {
        return r.hidden() || r.quote() == null ? null : of(r.quote());
    }

    /** 저장소 인용 → 화면 모양 */
    public static StockChatMessageView.Quote of(com.community.stock.repository.master.StockChatStore.Quote q) {
        return new StockChatMessageView.Quote(q.kind(), q.ref(), q.title(), q.source(), q.url(), q.tone(), chart(q.chart()));
    }

    private static final tools.jackson.databind.json.JsonMapper JSON = tools.jackson.databind.json.JsonMapper.builder().build();

    /** 저장한 차트 JSON → 화면 모양(틀린 값이면 차트 없이) */
    static StockChatMessageView.Chart chart(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return JSON.readValue(json, StockChatMessageView.Chart.class);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** 받는 사람이 보낸 것인가 — 회원은 회원 ID, 비회원은 브라우저 ID */
    public static boolean mine(Long authorId, String guestId, Long viewerId, String viewerGuestId) {
        if (authorId != null) {
            return authorId.equals(viewerId);
        }
        return viewerId == null && guestId != null && guestId.equals(viewerGuestId);
    }
}
