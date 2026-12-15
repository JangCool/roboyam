package com.community.stock.service;

import com.community.audit.dto.AuditActions;
import com.community.audit.dto.AuditEvent;
import com.community.audit.entity.AuditResult;
import com.community.audit.service.AuditLogService;
import com.community.media.entity.FileEntity;
import com.community.media.entity.FilePurpose;
import com.community.media.repository.master.FileRepository;
import com.community.media.service.ImageStorage;
import com.community.stock.dto.StockStickerAdminView;
import com.community.stock.entity.StockChatStickerEntity;
import com.community.stock.entity.StockSettingsEntity;
import com.community.stock.exception.StockAdminNotFoundException;
import com.community.stock.repository.master.StockChatStickerRepository;
import com.community.stock.repository.master.StockChatStore;
import com.community.stock.repository.master.StockSettingsRepository;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import com.community.zconfiguration.message.MessageRef;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 채팅 스티커 관리(stock-chat-sticker-contract 「관리자」 — 관리자 서버, 보기 {@code site.read} · 바꾸기 {@code site.manage}). 감사 대상은 STOCK/{@code sticker:<ID>} ·
 * STOCK/{@code sticker-settings}.
 *
 * <ul>
 *   <li>상품 표 — 순서대로(켠 것 · 끈 것 모두) + 보낸 수(수량 합, 가린 것 포함) + 설정.</li>
 *   <li>더하기 · 고치기 — 이름 1~12자(앞뒤 공백을 뗀 코드 포인트) · 그림 = 올린 {@code CHAT_STICKER} 파일(쓰면 IN_USE, 바꿔 뺀 예전 그림은 지우지 않는다 — 지난 메시지의 스냅숏이
 *       그 주소를 쓴다). 가격은 받지 않는다(지금 0). 새 상품은 맨 뒤.</li>
 *   <li>지우기 — 보낸 적이 있으면 지우지 않고 끈다(지난 메시지 · 순위가 상품을 가리킨다), 없으면 지운다.</li>
 *   <li>순서 — 위 · 아래 옆 상품과 자리를 바꾸고 1부터 다시 매긴다.</li>
 *   <li>설정 — 보내기 간격 10~600초 · 위 띠 머무는 시간 30~3600초({@code stock_settings}). 공개 사이트 서버는 요청마다 읽는다(캐시 없음).</li>
 * </ul>
 */
@Service
public class StockChatStickerAdminService {

    static final int INTERVAL_MIN = 10;
    static final int INTERVAL_MAX = 600;
    static final int PIN_MIN = 30;
    static final int PIN_MAX = 3600;

    private final StockChatStickerRepository stickers;
    private final StockSettingsRepository settings;
    private final StockChatStore store;
    private final FileRepository files;
    private final ImageStorage storage;
    private final AuditLogService audit;
    private final SnowflakeIdGenerator ids;
    private final Clock clock;

    public StockChatStickerAdminService(StockChatStickerRepository stickers, StockSettingsRepository settings, StockChatStore store, FileRepository files, ImageStorage storage,
                                        AuditLogService audit, SnowflakeIdGenerator ids, ObjectProvider<Clock> clocks) {
        this.stickers = stickers;
        this.settings = settings;
        this.store = store;
        this.files = files;
        this.storage = storage;
        this.audit = audit;
        this.ids = ids;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    /** 상품 표 + 설정 */
    @Transactional(readOnly = true)
    public StockStickerAdminView.Page page() {
        Map<Long, Long> sent = store.stickerSentCounts();
        List<StockStickerAdminView.Sticker> rows = stickers.findAllByOrderBySortOrderAscIdAsc().stream().map(s -> view(s, sent.getOrDefault(s.getId(), 0L))).toList();
        return new StockStickerAdminView.Page(rows, settingsView(row()));
    }

    /** 더하기 — 이름 · 그림 필수, 맨 뒤에 */
    @Transactional
    public StockStickerAdminView.Sticker create(StockStickerAdminView.StickerRequest body, long operatorId, String ip) {
        Map<String, MessageRef> fields = new LinkedHashMap<>();
        String name = name(body == null ? null : body.name(), fields);
        FileEntity file = null;
        if (body == null || body.imageFileId() == null || body.imageFileId().isBlank()) {
            fields.put("imageFileId", new MessageRef("stock.sticker.image.required"));
        } else {
            file = imageFile(body.imageFileId(), fields);
        }
        if (!fields.isEmpty()) {
            throw new ValidationException(fields);
        }
        Instant now = clock.instant();
        int order = stickers.findAllByOrderBySortOrderAscIdAsc().stream().mapToInt(StockChatStickerEntity::getSortOrder).max().orElse(0) + 1;
        boolean enabled = body.enabled() == null || body.enabled();
        StockChatStickerEntity s = StockChatStickerEntity.create(ids.nextId(), name, file.getStorageKey(), enabled, order, operatorId, now);
        stickers.persist(s);
        file.markUsed(now);
        files.update(file);
        audit.record(AuditEvent.byOperator(operatorId, ip, AuditActions.STOCK_STICKER_CREATE, AuditResult.SUCCESS).target(StockAdminService.AUDIT_TARGET, "sticker:" + s.getId())
                .with("name", name).with("enabled", enabled));
        return view(s, 0);
    }

    /** 고치기 — 없는 ID 404 {@code STOCK_STICKER_NOT_FOUND}. 그림 파일이 없으면 그림은 그대로 */
    @Transactional
    public StockStickerAdminView.Sticker update(long id, StockStickerAdminView.StickerRequest body, long operatorId, String ip) {
        StockChatStickerEntity s = stickers.findWithLockById(id).orElseThrow(() -> new StockAdminNotFoundException(StockAdminNotFoundException.STICKER));
        Map<String, MessageRef> fields = new LinkedHashMap<>();
        String name = name(body == null ? null : body.name(), fields);
        FileEntity file = body == null || body.imageFileId() == null || body.imageFileId().isBlank() ? null : imageFile(body.imageFileId(), fields);
        if (!fields.isEmpty()) {
            throw new ValidationException(fields);
        }
        Instant now = clock.instant();
        boolean enabled = body.enabled() == null ? s.isEnabled() : body.enabled();
        Map<String, Object> before = new LinkedHashMap<>();
        Map<String, Object> after = new LinkedHashMap<>();
        if (!s.getName().equals(name)) {
            before.put("name", s.getName());
            after.put("name", name);
        }
        if (s.isEnabled() != enabled) {
            before.put("enabled", s.isEnabled());
            after.put("enabled", enabled);
        }
        String image = s.getImagePath();
        if (file != null && !file.getStorageKey().equals(image)) {
            before.put("image", image);
            after.put("image", file.getStorageKey());
            image = file.getStorageKey();
        }
        if (file != null) {
            file.markUsed(now);
            files.update(file);
        }
        if (!before.isEmpty()) {
            s.change(name, image, enabled, operatorId, now);
            stickers.update(s);
            audit.record(AuditEvent.byOperator(operatorId, ip, AuditActions.STOCK_STICKER_UPDATE, AuditResult.SUCCESS).target(StockAdminService.AUDIT_TARGET, "sticker:" + id)
                    .with("before", before).with("after", after));
        }
        return view(s, store.stickerSentCounts().getOrDefault(id, 0L));
    }

    /** 지우기 — 보낸 적 있으면 끄기만. 없는 ID 404 {@code STOCK_STICKER_NOT_FOUND} */
    @Transactional
    public StockStickerAdminView.DeleteResult delete(long id, long operatorId, String ip) {
        StockChatStickerEntity s = stickers.findWithLockById(id).orElseThrow(() -> new StockAdminNotFoundException(StockAdminNotFoundException.STICKER));
        AuditEvent event = AuditEvent.byOperator(operatorId, ip, AuditActions.STOCK_STICKER_DELETE, AuditResult.SUCCESS).target(StockAdminService.AUDIT_TARGET, "sticker:" + id)
                .with("name", s.getName());
        if (store.stickerUsed(id)) {
            if (s.disable(operatorId, clock.instant())) {
                stickers.update(s);
                audit.record(event.with("disabled", true));
            }
            return new StockStickerAdminView.DeleteResult(false, view(s, store.stickerSentCounts().getOrDefault(id, 0L)));
        }
        stickers.delete(s);
        audit.record(event.with("disabled", false));
        return new StockStickerAdminView.DeleteResult(true, null);
    }

    /** 순서 옮기기 — {@code UP} · {@code DOWN}(그 밖 400 {@code fields.direction}). 맨 끝에서 더 못 가면 그대로. 결과는 상품 표 전체 */
    @Transactional
    public StockStickerAdminView.Page move(long id, StockStickerAdminView.MoveRequest body, long operatorId, String ip) {
        String direction = body == null || body.direction() == null ? "" : body.direction().strip().toUpperCase(Locale.ROOT);
        if (!direction.equals("UP") && !direction.equals("DOWN")) {
            throw ValidationException.of("direction", new MessageRef("stock.sticker.direction.invalid"));
        }
        stickers.findWithLockById(id).orElseThrow(() -> new StockAdminNotFoundException(StockAdminNotFoundException.STICKER));
        List<StockChatStickerEntity> list = new ArrayList<>(stickers.findAllByOrderBySortOrderAscIdAsc());
        int at = -1;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getId() == id) {
                at = i;
                break;
            }
        }
        int to = direction.equals("UP") ? at - 1 : at + 1;
        if (at >= 0 && to >= 0 && to < list.size()) {
            StockChatStickerEntity moved = list.remove(at);
            list.add(to, moved);
            Instant now = clock.instant();
            for (int i = 0; i < list.size(); i++) {
                StockChatStickerEntity s = list.get(i);
                if (s.getSortOrder() != i + 1) {
                    s.moveTo(i + 1, operatorId, now);
                    stickers.update(s);
                }
            }
            audit.record(AuditEvent.byOperator(operatorId, ip, AuditActions.STOCK_STICKER_UPDATE, AuditResult.SUCCESS).target(StockAdminService.AUDIT_TARGET, "sticker:" + id)
                    .with("move", direction).with("from", at + 1).with("to", to + 1));
        }
        return page();
    }

    /** 설정 저장 — 간격 {@value #INTERVAL_MIN}~{@value #INTERVAL_MAX}초 · 머무는 시간 {@value #PIN_MIN}~{@value #PIN_MAX}초(400 {@code fields.sendIntervalSec|pinSec}) */
    @Transactional
    public StockStickerAdminView.Settings updateSettings(StockStickerAdminView.SettingsRequest body, long operatorId, String ip) {
        Map<String, MessageRef> fields = new LinkedHashMap<>();
        Integer interval = body == null ? null : body.sendIntervalSec();
        Integer pin = body == null ? null : body.pinSec();
        if (interval == null || interval < INTERVAL_MIN || interval > INTERVAL_MAX) {
            fields.put("sendIntervalSec", new MessageRef("stock.sticker.interval.invalid", INTERVAL_MIN, INTERVAL_MAX));
        }
        if (pin == null || pin < PIN_MIN || pin > PIN_MAX) {
            fields.put("pinSec", new MessageRef("stock.sticker.pin.invalid", PIN_MIN, PIN_MAX));
        }
        if (!fields.isEmpty()) {
            throw new ValidationException(fields);
        }
        StockSettingsEntity s = settings.findById(StockSettingsEntity.ID).orElseThrow(() -> new IllegalStateException("stock_settings 한 줄이 없다(V300)"));
        if (s.getStickerSendIntervalSec() != interval || s.getStickerPinSec() != pin) {
            Map<String, Object> before = Map.of("sendIntervalSec", s.getStickerSendIntervalSec(), "pinSec", s.getStickerPinSec());
            s.changeSticker(interval, pin, operatorId, clock.instant());
            settings.update(s);
            audit.record(AuditEvent.byOperator(operatorId, ip, AuditActions.STOCK_STICKER_SETTINGS_UPDATE, AuditResult.SUCCESS).target(StockAdminService.AUDIT_TARGET, "sticker-settings")
                    .with("before", before).with("after", Map.of("sendIntervalSec", interval, "pinSec", pin)));
        }
        return settingsView(s);
    }

    // ── 안쪽 ──

    /** 이름 검사 — 앞뒤 공백을 떼고 1~12자(코드 포인트) */
    private static String name(String raw, Map<String, MessageRef> fields) {
        String name = raw == null ? "" : raw.strip();
        int n = name.codePointCount(0, name.length());
        if (n < 1 || n > StockChatStickerEntity.NAME_MAX) {
            fields.put("name", new MessageRef("stock.sticker.name.invalid", StockChatStickerEntity.NAME_MAX));
        }
        return name;
    }

    /** 올린 그림 파일 — 용도 CHAT_STICKER 인 것만(잠그고 읽는다). 아니면 {@code fields.imageFileId} 를 채우고 null */
    private FileEntity imageFile(String raw, Map<String, MessageRef> fields) {
        String text = raw.strip();
        if (!text.matches("\\d{1,19}")) {
            fields.put("imageFileId", new MessageRef("stock.sticker.image.invalid"));
            return null;
        }
        long fileId;
        try {
            fileId = Long.parseLong(text);
        } catch (NumberFormatException e) {
            fields.put("imageFileId", new MessageRef("stock.sticker.image.invalid"));
            return null;
        }
        FileEntity file = files.findWithLockById(fileId).filter(f -> f.getPurpose() == FilePurpose.CHAT_STICKER).orElse(null);
        if (file == null) {
            fields.put("imageFileId", new MessageRef("stock.sticker.image.invalid"));
        }
        return file;
    }

    private StockStickerAdminView.Sticker view(StockChatStickerEntity s, long sentCount) {
        return new StockStickerAdminView.Sticker(Long.toString(s.getId()), s.getName(), StockStickerImages.url(s.getImagePath(), storage), s.getPricePoints(), s.isEnabled(),
                s.getSortOrder(), sentCount, s.getCreatedAt(), s.getUpdatedAt());
    }

    private static StockStickerAdminView.Settings settingsView(StockSettingsEntity s) {
        return new StockStickerAdminView.Settings(s.getStickerSendIntervalSec(), s.getStickerPinSec());
    }

    private StockSettingsEntity row() {
        return settings.findById(StockSettingsEntity.ID).orElseThrow(() -> new IllegalStateException("stock_settings 한 줄이 없다(V300)"));
    }
}
