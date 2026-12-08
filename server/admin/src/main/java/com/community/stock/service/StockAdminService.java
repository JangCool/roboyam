package com.community.stock.service;

import com.community.audit.dto.AuditActions;
import com.community.audit.dto.AuditEvent;
import com.community.audit.entity.AuditResult;
import com.community.audit.service.AuditLogService;
import com.community.board.repository.master.BoardRepository;
import com.community.operator.repository.master.OperatorRepository;
import com.community.stock.client.StockDartSource;
import com.community.stock.client.StockFetchException;
import com.community.stock.dto.StockAdminView;
import com.community.stock.entity.StockEventEntity;
import com.community.stock.entity.StockEventImportance;
import com.community.stock.entity.StockEventSource;
import com.community.stock.entity.StockItemEntity;
import com.community.stock.entity.StockQuoteEntity;
import com.community.stock.entity.StockRestAccess;
import com.community.stock.entity.StockSettingsEntity;
import com.community.stock.exception.StockAdminNotFoundException;
import com.community.stock.repository.master.StockDisclosureStore;
import com.community.stock.repository.master.StockEventRepository;
import com.community.stock.repository.master.StockEventStore;
import com.community.stock.repository.master.StockItemRepository;
import com.community.stock.repository.master.StockMarketStore;
import com.community.stock.repository.master.StockSettingsRepository;
import com.community.zconfiguration.crypto.SecretEncryptor;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import com.community.zconfiguration.message.MessageRef;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.beans.factory.ObjectProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 주식 페이지 운영 설정(stock-page-contract 「서버 1차」 — 관리자 서버). 보기 {@code site.read}, 고치기 {@code site.manage}(컨트롤러). 바꾼 값은 다음 수집 바퀴부터 쓰인다.
 *
 * <ul>
 *   <li>설정: 하이퍼리퀴드 켜기 · 가격 튐 기준 {@code jumpPct}(0 초과 100 이하) · 투표 질문(비우면 기본 문구, {@value #QUESTION_MAX}자까지) ·
 *       멘탈회복센터 1층·2층 게시판 주소(있는 게시판만, 층마다 {@value #SLUGS_MAX}개까지, 2층은 보내지 않으면 그대로 · 비면 2층 숨김) · 휴게소 보기 조건(ALL·MEMBER·ADULT) · 정보 게시판 주소(있는 게시판만, 보내지 않으면 그대로) ·
 *       채팅 칸(비회원 쓰기 · 이미지 한도 · 홍보 낱말 — 보내지 않으면 그대로, {@link #chatInput}). 감사 {@code STOCK_SETTINGS_UPDATE}.</li>
 *   <li>항목: 켜기·하이퍼리퀴드 기호(필수)·배수(0 초과). 감사 {@code STOCK_ITEM_UPDATE}.</li>
 *   <li>일정: 날짜·시각(선택)·제목({@value #TITLE_MAX}자)·나라(두 글자)·중요도. 감사 {@code STOCK_EVENT_CREATE/UPDATE/DELETE}.</li>
 *   <li>DART 인증키(공시 소식): {@link SecretEncryptor} 암호문만 저장한다(택배 조회 키 {@code ParcelTrackingSettingsService} 와 같은 방식). 저장 전에 DART 를 한 번 시험해
 *       틀린 키는 400 으로 막는다(트랜잭션 밖). 화면에는 「설정됨」 여부·바꾼 시각·사람만 — 값을 돌려주지 않는다. 감사 {@code STOCK_DART_KEY_UPDATE}·{@code _DELETE} 에도 칸 이름만.
 *       지우면 마지막 수집 시각도 지워 공개 화면의 공시 카드가 숨는다.</li>
 * </ul>
 */
@Service
public class StockAdminService {

    private static final Logger log = LoggerFactory.getLogger(StockAdminService.class);

    public static final String AUDIT_TARGET = "STOCK";
    static final int QUESTION_MAX = 100;
    static final int SLUGS_MAX = 10;
    static final int TITLE_MAX = 100;
    static final int EVENT_LIST_DAYS = 400;
    static final BigDecimal PCT_MAX = BigDecimal.valueOf(100);
    /** 채팅 이미지 한도 범위(표 CHECK 와 같다 — shared V309) */
    static final int CHAT_WINDOW_MIN = 1;
    static final int CHAT_WINDOW_MAX = 1440;
    static final int CHAT_COUNT_MIN = 1;
    static final int CHAT_COUNT_MAX = 100;
    /** DART 키 최대 길이(발급 키는 40자) · 감사의 칸 이름 · 키가 틀렸다는 DART 상태 코드(010 미등록 · 011 사용할 수 없음 · 012 접근할 수 없는 IP · 901 기간 만료) */
    static final int DART_KEY_MAX = 200;
    public static final String DART_KEY_FIELD = "apiKey";
    static final Set<String> DART_KEY_REJECTED = Set.of("010", "011", "012", "901");
    private static final Pattern SYMBOL = Pattern.compile("[A-Za-z0-9:._-]{1,40}");
    private static final Pattern COUNTRY = Pattern.compile("[A-Z]{2}");

    private final StockSettingsRepository settings;
    private final StockItemRepository items;
    private final StockEventRepository events;
    private final StockEventStore eventStore;
    private final StockMarketStore market;
    private final BoardRepository boards;
    private final SnowflakeIdGenerator ids;
    private final AuditLogService audit;
    private final ObjectProvider<Clock> clocks;
    private final StockDisclosureStore disclosures;
    private final StockDartSource dart;
    private final SecretEncryptor encryptor;
    private final OperatorRepository operators;
    private final TransactionTemplate tx;

    public StockAdminService(StockSettingsRepository settings, StockItemRepository items, StockEventRepository events, StockEventStore eventStore, StockMarketStore market, BoardRepository boards,
                             SnowflakeIdGenerator ids, AuditLogService audit, ObjectProvider<Clock> clocks, StockDisclosureStore disclosures, StockDartSource dart,
                             SecretEncryptor encryptor, OperatorRepository operators, PlatformTransactionManager transactions) {
        this.settings = settings;
        this.items = items;
        this.events = events;
        this.eventStore = eventStore;
        this.market = market;
        this.boards = boards;
        this.ids = ids;
        this.audit = audit;
        this.clocks = clocks;
        this.disclosures = disclosures;
        this.dart = dart;
        this.encryptor = encryptor;
        this.operators = operators;
        this.tx = new TransactionTemplate(transactions);
    }

    @Transactional(readOnly = true)
    public StockAdminView.Settings settings() {
        return view(row());
    }

    @Transactional
    public StockAdminView.Settings updateSettings(StockAdminView.SettingsRequest body, long operatorId, String ip) {
        if (body == null) {
            throw ValidationException.of("jumpPct", new MessageRef("stock.admin.pct.invalid"));
        }
        BigDecimal jump = pct("jumpPct", body.jumpPct());
        String question = body.voteQuestion() == null || body.voteQuestion().isBlank() ? null : body.voteQuestion().strip();
        if (question != null && question.length() > QUESTION_MAX) {
            throw ValidationException.of("voteQuestion", new MessageRef("stock.admin.question.tooLong", QUESTION_MAX));
        }
        List<String> slugs = boardSlugs("restBoardSlugs", body.restBoardSlugs());
        StockRestAccess access;
        try {
            access = StockRestAccess.valueOf(body.restAccess() == null ? "" : body.restAccess());
        } catch (IllegalArgumentException e) {
            throw ValidationException.of("restAccess", new MessageRef("stock.admin.access.invalid"));
        }
        StockSettingsEntity s = row();
        // 정보 게시판 — 보내지 않으면(null) 그대로, 보내면 있는 게시판이어야 한다
        // 2층 게시판 — 보내지 않으면(null) 그대로, 빈 목록이면 2층 숨김
        String floor2 = body.restFloor2Slugs() == null ? s.getRestFloor2Slugs() : String.join(",", boardSlugs("restFloor2Slugs", body.restFloor2Slugs()));
        String info = body.infoBoardSlug() == null ? s.getInfoBoardSlug() : body.infoBoardSlug().strip();
        if (body.infoBoardSlug() != null && (info.isEmpty() || !boards.existsBySlug(info))) {
            throw ValidationException.of("infoBoardSlug", new MessageRef("stock.admin.board.notFound", info));
        }
        ChatInput chat = chatInput(body, s);
        Map<String, Object> before = settingsMap(s);
        s.change(Boolean.TRUE.equals(body.hyperliquid()), jump, question, String.join(",", slugs), floor2, info,
                access, operatorId, clocks.getIfUnique(Clock::systemUTC).instant());
        s.changeChat(chat.guestWrite, chat.imageLimit, chat.windowMinutes, chat.imageCount, chat.blockedWords);
        settings.update(s);
        Map<String, Object> after = settingsMap(s);
        AuditEvent event = AuditEvent.byOperator(operatorId, ip, AuditActions.STOCK_SETTINGS_UPDATE, AuditResult.SUCCESS).target(AUDIT_TARGET, "settings");
        for (Map.Entry<String, Object> e : after.entrySet()) {
            if (!Objects.equals(before.get(e.getKey()), e.getValue())) {
                event = event.with(e.getKey(), e.getValue());
            }
        }
        audit.record(event);
        return view(s);
    }

    /**
     * DART 인증키 저장 — 앞뒤 공백을 지우고, 빈 값은 400 {@code fields.apiKey}({@code stock.admin.dartKey.required}), 가운데 공백·{@value #DART_KEY_MAX}자 초과는
     * 400 {@code stock.admin.dartKey.invalid}. 암호화 키가 없으면 503 {@code CRYPTO_KEY_MISSING}. 그다음 DART 를 한 번 시험해(트랜잭션 밖) 틀린 키(010·011·012·901)는
     * 400 {@code stock.admin.dartKey.rejected}, 확인하지 못하면(연결 실패·한도 초과·점검 등) 400 {@code stock.admin.dartKey.unchecked} — 둘 다 저장하지 않는다.
     */
    public StockAdminView.Settings saveDartKey(StockAdminView.DartKeyRequest body, long operatorId, String ip) {
        String value = body == null || body.apiKey() == null ? "" : body.apiKey().strip();
        if (value.isEmpty()) {
            throw ValidationException.of(DART_KEY_FIELD, new MessageRef("stock.admin.dartKey.required"));
        }
        if (value.length() > DART_KEY_MAX || value.chars().anyMatch(Character::isWhitespace)) {
            throw ValidationException.of(DART_KEY_FIELD, new MessageRef("stock.admin.dartKey.invalid", DART_KEY_MAX));
        }
        encryptor.requireConfigured();
        Instant now = clocks.getIfUnique(Clock::systemUTC).instant();
        String status;
        try {
            status = dart.probe(value, StockSessions.kstDate(now));
        } catch (StockFetchException e) {
            log.warn("DART 인증키 시험 실패 사유={}", e.reason()); // 키는 싣지 않는다
            throw ValidationException.of(DART_KEY_FIELD, new MessageRef("stock.admin.dartKey.unchecked", e.reason()));
        }
        if (DART_KEY_REJECTED.contains(status)) {
            throw ValidationException.of(DART_KEY_FIELD, new MessageRef("stock.admin.dartKey.rejected", status));
        }
        if (!"000".equals(status) && !"013".equals(status)) {
            throw ValidationException.of(DART_KEY_FIELD, new MessageRef("stock.admin.dartKey.unchecked", status));
        }
        String cipher = encryptor.encrypt(value);
        return tx.execute(st -> {
            disclosures.saveDartKey(cipher, operatorId, now);
            audit.record(AuditEvent.byOperator(operatorId, ip, AuditActions.STOCK_DART_KEY_UPDATE, AuditResult.SUCCESS).target(AUDIT_TARGET, "dart-key")
                    .with("fields", List.of(DART_KEY_FIELD)));
            return view(row());
        });
    }

    /** DART 인증키 지우기 — 없으면 그대로(감사 없음). 공시 수집은 키가 생길 때까지 쉬고, 공개 화면의 공시 카드는 숨는다 */
    @Transactional
    public StockAdminView.Settings deleteDartKey(long operatorId, String ip) {
        if (disclosures.clearDartKey(operatorId, clocks.getIfUnique(Clock::systemUTC).instant())) {
            audit.record(AuditEvent.byOperator(operatorId, ip, AuditActions.STOCK_DART_KEY_DELETE, AuditResult.SUCCESS).target(AUDIT_TARGET, "dart-key")
                    .with("field", DART_KEY_FIELD));
        }
        return view(row());
    }

    private StockAdminView.Settings view(StockSettingsEntity s) {
        String by = s.getDartKeyUpdatedBy() == null ? null : operators.findById(s.getDartKeyUpdatedBy()).map(o -> o.getOperatorName()).orElse(null);
        return StockAdminView.Settings.of(s, by, encryptor.isConfigured());
    }

    @Transactional(readOnly = true)
    public List<StockAdminView.Item> items() {
        Map<String, StockQuoteEntity> quotes = new java.util.HashMap<>();
        market.quotes().forEach(q -> quotes.put(q.getItemKey(), q));
        return items.findAll().stream().sorted(Comparator.comparing(StockItemEntity::getGroupKey).thenComparingInt(StockItemEntity::getSortOrder))
                .map(i -> StockAdminView.Item.of(i, quotes.get(i.getItemKey()))).toList();
    }

    @Transactional
    public StockAdminView.Item updateItem(String key, StockAdminView.ItemRequest body, long operatorId, String ip) {
        StockItemEntity item = items.findById(key == null ? "" : key).orElseThrow(StockAdminService::itemNotFound);
        if (body == null || body.enabled() == null) {
            throw ValidationException.of("enabled", new MessageRef("stock.admin.enabled.required"));
        }
        String hl = symbol("hlSymbol", body.hlSymbol());
        if (hl == null) {
            throw ValidationException.of("hlSymbol", new MessageRef("stock.admin.symbol.invalid"));
        }
        BigDecimal multiplier = body.multiplier() == null ? BigDecimal.ONE : body.multiplier();
        if (multiplier.signum() <= 0 || multiplier.compareTo(BigDecimal.valueOf(1_000_000)) > 0) {
            throw ValidationException.of("multiplier", new MessageRef("stock.admin.multiplier.invalid"));
        }
        String beforeHl = item.getHlSymbol();
        BigDecimal beforeMul = item.getMultiplier();
        boolean beforeEnabled = item.isEnabled();
        item.configure(body.enabled(), hl, multiplier, operatorId, clocks.getIfUnique(Clock::systemUTC).instant());
        items.update(item);
        audit.record(AuditEvent.byOperator(operatorId, ip, AuditActions.STOCK_ITEM_UPDATE, AuditResult.SUCCESS).target(AUDIT_TARGET, "item:" + item.getItemKey())
                .with("enabled", beforeEnabled + "→" + item.isEnabled()).with("hlSymbol", beforeHl + "→" + hl)
                .with("multiplier", beforeMul.toPlainString() + "→" + multiplier.toPlainString()));
        return StockAdminView.Item.of(item, market.quotes().stream().filter(q -> q.getItemKey().equals(item.getItemKey())).findFirst().orElse(null));
    }

    /** 일정 목록 — {@code from} 부터 {@value #EVENT_LIST_DAYS}일(비우면 오늘부터 30일 전) */
    @Transactional(readOnly = true)
    public List<StockAdminView.Event> events(String from) {
        LocalDate start = from == null || from.isBlank() ? StockSessions.kstDate(clocks.getIfUnique(Clock::systemUTC).instant()).minusDays(30) : date("from", from);
        return eventStore.between(start, start.plusDays(EVENT_LIST_DAYS), 1000).stream().map(StockAdminView.Event::of).toList();
    }

    @Transactional
    public StockAdminView.Event createEvent(StockAdminView.EventRequest body, long operatorId, String ip) {
        EventInput in = eventInput(body);
        Instant now = clocks.getIfUnique(Clock::systemUTC).instant();
        StockEventEntity e = StockEventEntity.create(ids.nextId(), in.date, in.at, in.title, in.country, in.importance, operatorId, now);
        events.persist(e);
        audit.record(AuditEvent.byOperator(operatorId, ip, AuditActions.STOCK_EVENT_CREATE, AuditResult.SUCCESS).target(AUDIT_TARGET, "event:" + e.getId())
                .with("date", in.date.toString()).with("title", in.title));
        return StockAdminView.Event.of(e);
    }

    @Transactional
    public StockAdminView.Event updateEvent(long id, StockAdminView.EventRequest body, long operatorId, String ip) {
        StockEventEntity e = events.findById(id).filter(row -> !row.isHidden()).orElseThrow(StockAdminService::eventNotFound);
        EventInput in = eventInput(body);
        // 자동 채우기 줄(AUTO)을 고치면 운영자 줄(OPERATOR)이 된다 — 배치(stock-event-sync)가 다시 덮지 않는다(source_key 는 남아 같은 일정을 다시 넣지도 않는다)
        StockEventSource before = e.getSource();
        e.change(in.date, in.at, in.title, in.country, in.importance, clocks.getIfUnique(Clock::systemUTC).instant());
        events.update(e);
        AuditEvent updated = AuditEvent.byOperator(operatorId, ip, AuditActions.STOCK_EVENT_UPDATE, AuditResult.SUCCESS).target(AUDIT_TARGET, "event:" + id)
                .with("date", in.date.toString()).with("title", in.title);
        if (before == StockEventSource.AUTO) {
            updated = updated.with("source", "AUTO → OPERATOR");
        }
        audit.record(updated);
        return StockAdminView.Event.of(e);
    }

    @Transactional
    public void deleteEvent(long id, long operatorId, String ip) {
        StockEventEntity e = events.findById(id).filter(row -> !row.isHidden()).orElseThrow(StockAdminService::eventNotFound);
        // 출처 키가 있는 줄(배치가 넣은 줄)은 지우면 다음 배치가 다시 넣으므로 숨긴다(V313). 운영자가 처음 넣은 줄은 실제로 지운다.
        boolean hide = e.getSourceKey() != null;
        if (hide) {
            e.hide(clocks.getIfUnique(Clock::systemUTC).instant());
        } else {
            events.delete(e);
        }
        audit.record(AuditEvent.byOperator(operatorId, ip, AuditActions.STOCK_EVENT_DELETE, AuditResult.SUCCESS).target(AUDIT_TARGET, "event:" + id)
                .with("date", e.getEventDate().toString()).with("title", e.getTitle()).with("hidden", String.valueOf(hide)));
    }

    private record EventInput(LocalDate date, Instant at, String title, String country, StockEventImportance importance) {
    }

    private static EventInput eventInput(StockAdminView.EventRequest body) {
        if (body == null) {
            throw ValidationException.of("date", new MessageRef("stock.events.date.invalid"));
        }
        LocalDate date = date("date", body.date());
        Instant at = null;
        if (body.at() != null && !body.at().isBlank()) {
            try {
                at = Instant.parse(body.at());
            } catch (DateTimeParseException e) {
                throw ValidationException.of("at", new MessageRef("stock.admin.event.at.invalid"));
            }
        }
        String title = body.title() == null ? "" : body.title().strip();
        if (title.isEmpty() || title.length() > TITLE_MAX) {
            throw ValidationException.of("title", new MessageRef("stock.admin.event.title.invalid", TITLE_MAX));
        }
        String country = body.country() == null ? "" : body.country().strip().toUpperCase(java.util.Locale.ROOT);
        if (!COUNTRY.matcher(country).matches()) {
            throw ValidationException.of("country", new MessageRef("stock.admin.event.country.invalid"));
        }
        StockEventImportance importance;
        try {
            importance = StockEventImportance.valueOf(body.importance() == null ? "" : body.importance());
        } catch (IllegalArgumentException e) {
            throw ValidationException.of("importance", new MessageRef("stock.admin.event.importance.invalid"));
        }
        return new EventInput(date, at, title, country, importance);
    }

    /** 게시판 주소 목록 — 앞뒤 공백·빈 칸·겹침은 빼고, 없는 게시판이면 그 칸 오류, {@value #SLUGS_MAX}개까지 */
    private List<String> boardSlugs(String field, List<String> raws) {
        List<String> slugs = new ArrayList<>();
        for (String raw : raws == null ? List.<String>of() : raws) {
            String slug = raw == null ? "" : raw.strip();
            if (slug.isEmpty() || slugs.contains(slug)) {
                continue;
            }
            if (!boards.existsBySlug(slug)) {
                throw ValidationException.of(field, new MessageRef("stock.admin.board.notFound", slug));
            }
            slugs.add(slug);
        }
        if (slugs.size() > SLUGS_MAX) {
            throw ValidationException.of(field, new MessageRef("stock.admin.board.tooMany", SLUGS_MAX));
        }
        return slugs;
    }

    private StockSettingsEntity row() {
        return settings.findById(StockSettingsEntity.ID).orElseThrow(() -> new IllegalStateException("stock_settings 한 줄이 없다(V300)"));
    }

    private static Map<String, Object> settingsMap(StockSettingsEntity s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("hyperliquid", s.isHyperliquidEnabled());
        m.put("jumpPct", s.getJumpPct().stripTrailingZeros().toPlainString());
        m.put("voteQuestion", s.getVoteQuestion());
        m.put("restBoardSlugs", s.getRestBoardSlugs());
        m.put("restFloor2Slugs", s.getRestFloor2Slugs());
        m.put("infoBoardSlug", s.getInfoBoardSlug());
        m.put("restAccess", s.getRestAccess().name());
        m.put("chatGuestWriteEnabled", s.isChatGuestWriteEnabled());
        m.put("chatImageLimitEnabled", s.isChatImageLimitEnabled());
        m.put("chatImageWindowMinutes", s.getChatImageWindowMinutes());
        m.put("chatImageCount", s.getChatImageCount());
        m.put("chatBlockedWords", s.getChatBlockedWords());
        return m;
    }

    private record ChatInput(boolean guestWrite, boolean imageLimit, int windowMinutes, int imageCount, String blockedWords) {
    }

    /**
     * 채팅 칸 — 보내지 않은 칸(null)은 지금 값 그대로. 이미지 한도 시간 {@value #CHAT_WINDOW_MIN}~{@value #CHAT_WINDOW_MAX}분 · 번 수 {@value #CHAT_COUNT_MIN}~{@value #CHAT_COUNT_MAX} ·
     * 홍보 낱말은 줄마다 앞뒤 공백을 떼고 빈 줄·같은 낱말을 뺀 뒤 {@link StockChatWords#MAX_WORDS}개 · 한 낱말 {@link StockChatWords#WORD_MAX}자 · 모두 {@link StockChatWords#STORE_MAX}자까지.
     */
    private static ChatInput chatInput(StockAdminView.SettingsRequest body, StockSettingsEntity s) {
        int window = body.chatImageWindowMinutes() == null ? s.getChatImageWindowMinutes() : body.chatImageWindowMinutes();
        if (window < CHAT_WINDOW_MIN || window > CHAT_WINDOW_MAX) {
            throw ValidationException.of("chatImageWindowMinutes", new MessageRef("stock.admin.chat.window.invalid", CHAT_WINDOW_MIN, CHAT_WINDOW_MAX));
        }
        int count = body.chatImageCount() == null ? s.getChatImageCount() : body.chatImageCount();
        if (count < CHAT_COUNT_MIN || count > CHAT_COUNT_MAX) {
            throw ValidationException.of("chatImageCount", new MessageRef("stock.admin.chat.count.invalid", CHAT_COUNT_MIN, CHAT_COUNT_MAX));
        }
        String words = s.getChatBlockedWords();
        if (body.chatBlockedWords() != null) {
            List<String> list = StockChatWords.parse(body.chatBlockedWords());
            if (list.size() > StockChatWords.MAX_WORDS) {
                throw ValidationException.of("chatBlockedWords", new MessageRef("stock.admin.chat.words.tooMany", StockChatWords.MAX_WORDS));
            }
            if (list.stream().anyMatch(w -> w.length() > StockChatWords.WORD_MAX)) {
                throw ValidationException.of("chatBlockedWords", new MessageRef("stock.admin.chat.words.tooLong", StockChatWords.WORD_MAX));
            }
            words = String.join("\n", list);
            if (words.length() > StockChatWords.STORE_MAX) {
                throw ValidationException.of("chatBlockedWords", new MessageRef("stock.admin.chat.words.tooMany", StockChatWords.MAX_WORDS));
            }
        }
        return new ChatInput(body.chatGuestWriteEnabled() == null ? s.isChatGuestWriteEnabled() : body.chatGuestWriteEnabled(),
                body.chatImageLimitEnabled() == null ? s.isChatImageLimitEnabled() : body.chatImageLimitEnabled(), window, count, words);
    }

    private static BigDecimal pct(String field, BigDecimal v) {
        if (v == null || v.signum() <= 0 || v.compareTo(PCT_MAX) > 0 || v.scale() > 2) {
            throw ValidationException.of(field, new MessageRef("stock.admin.pct.invalid"));
        }
        return v;
    }

    private static String symbol(String field, String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String s = raw.strip();
        if (!SYMBOL.matcher(s).matches()) {
            throw ValidationException.of(field, new MessageRef("stock.admin.symbol.invalid"));
        }
        return s;
    }

    private static LocalDate date(String field, String raw) {
        try {
            return LocalDate.parse(raw == null ? "" : raw);
        } catch (DateTimeParseException e) {
            throw ValidationException.of(field, new MessageRef("stock.events.date.invalid"));
        }
    }

    private static StockAdminNotFoundException itemNotFound() {
        return new StockAdminNotFoundException(StockAdminNotFoundException.ITEM);
    }

    private static StockAdminNotFoundException eventNotFound() {
        return new StockAdminNotFoundException(StockAdminNotFoundException.EVENT);
    }
}
