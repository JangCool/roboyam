package com.community.stock.service;

import com.community.media.config.PostImageProperties;
import com.community.media.service.ImageCodec;
import com.community.media.service.ImageFormat;
import com.community.media.service.ImageStorage;
import com.community.media.service.PostImageProcessor;
import com.community.stock.dto.response.StockChatUploadedImageView;
import com.community.stock.entity.StockChatImageEntity;
import com.community.stock.entity.StockSettingsEntity;
import com.community.stock.exception.StockChatRateLimitException;
import com.community.stock.repository.master.StockChatImageRepository;
import com.community.stock.repository.master.StockChatStore;
import com.community.stock.repository.master.StockSettingsRepository;
import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.exception.ErrorCode;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import com.community.zconfiguration.message.MessageRef;
import java.io.IOException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * 주식 채팅 이미지 올리기({@code POST /api/stock/chat/images}, multipart {@code file} — 회원만, 비회원 401 은 {@code SecurityConfig}).
 *
 * <p>차례: 쓰기 자격(보내기와 같은 {@link StockChatService#requireMemberWriter}) → 파일 칸 400 {@code fields.file} → 용량 5MB → 형식(첫 바이트 서명 — PNG · JPEG · WebP 만,
 * GIF 는 받지 않는다) → 머리 읽기 · 한 변 8,000px → 한도(관리자 설정 — 회원당 n분에 m번, DB 의 올린 시각으로 센다) 429 {@code CHAT_IMAGE_LIMIT} →
 * 검사·다시 만들기({@link PostImageProcessor} — 2,500만 화소 · 디코딩 확인 · 재인코딩으로 EXIF 제거 · 긴 변 {@value StockChatRules#IMAGE_STORE_SIDE}px 로 줄이기, WebP 는
 * 디코더가 없어 컨테이너만 정리하고 줄이지 않는다 — 글 이미지와 같다, 트랜잭션 밖) → 저장소 쓰기 → 작성자 잠금 아래 한도 다시 + 줄 넣기(실패하면 쓴 파일을 지운다).
 *
 * <p>저장소 키는 {@code stock-chat/{UTC 년월}/{무작위 32자}.{확장자}}. 메시지에 안 붙은 채 하루가 지나면 정리 단계({@code StockChatCleaner})가 지운다.
 */
@Service
public class StockChatImageService {

    private static final Logger log = LoggerFactory.getLogger(StockChatImageService.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyyMM").withZone(ZoneOffset.UTC);
    private static final Set<ImageFormat> ACCEPTED = Set.of(ImageFormat.PNG, ImageFormat.JPEG, ImageFormat.WEBP);

    private final StockChatService chat;
    private final StockChatStore store;
    private final StockChatImageRepository images;
    private final StockSettingsRepository settings;
    private final ImageCodec codec;
    private final PostImageProcessor processor;
    private final ImageStorage storage;
    private final SnowflakeIdGenerator ids;
    private final Clock clock;
    private final TransactionTemplate tx;

    public StockChatImageService(StockChatService chat, StockChatStore store, StockChatImageRepository images, StockSettingsRepository settings, ImageCodec codec,
                                 ImageStorage storage, SnowflakeIdGenerator ids, ObjectProvider<Clock> clocks, PlatformTransactionManager transactions) {
        this.chat = chat;
        this.store = store;
        this.images = images;
        this.settings = settings;
        this.codec = codec;
        // 채팅 한도의 처리기 — 글 이미지와 같은 코덱·관문, 한도만 채팅 값(썸네일 칸은 쓰지 않는다)
        this.processor = new PostImageProcessor(codec, new PostImageProperties(StockChatRules.IMAGE_MAX_BYTES, StockChatRules.IMAGE_MAX_PIXELS,
                StockChatRules.IMAGE_STORE_SIDE, 0, 0, 800, 450, 1200, 0.8f));
        this.storage = storage;
        this.ids = ids;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
        this.tx = new TransactionTemplate(transactions);
    }

    public StockChatUploadedImageView upload(Long userId, MultipartFile file) {
        if (userId == null) {
            throw new CommonException(ErrorCode.UNAUTHENTICATED);
        }
        long me = userId;
        chat.requireMemberWriter(me);
        chat.requireMemberNotRestricted(me); // 강퇴 · 영구 차단 403 CHAT_RESTRICTED
        if (file == null || file.isEmpty()) {
            throw ValidationException.of("file", new MessageRef(file == null ? "file.required" : "site.image.empty"));
        }
        if (file.getSize() > StockChatRules.IMAGE_MAX_BYTES) {
            throw tooBig();
        }
        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            throw ValidationException.of("file", new MessageRef("site.image.corrupt"));
        }
        checkFile(data);
        StockSettingsEntity s = settings.findById(StockSettingsEntity.ID).orElseThrow(() -> new IllegalStateException("stock_settings 한 줄이 없다(V300)"));
        requireUnderLimit(me, s, clock.instant()); // 무거운 처리 전에 한 번

        PostImageProcessor.Processed processed = processor.process(data);
        String key = "stock-chat/" + MONTH.format(clock.instant()) + "/" + token() + "." + processed.format().extension();
        storage.put(key, processed.data());
        long id = ids.nextId();
        try {
            tx.executeWithoutResult(st -> {
                Instant now = clock.instant();
                store.lockWriter("image:" + me);
                requireUnderLimit(me, s, now);
                images.persist(StockChatImageEntity.create(id, me, key, processed.format().contentType(), processed.data().length, processed.width(), processed.height(), now));
            });
        } catch (RuntimeException e) {
            try {
                storage.delete(key); // 장부에 없는 파일이 남지 않게
            } catch (RuntimeException ignored) {
                log.warn("장부에 넣지 못한 주식 채팅 이미지 파일을 지우지 못했다 key={}", key);
            }
            throw e;
        }
        log.info("주식 채팅 이미지를 올렸다 imageId={} bytes={} userId={}", id, processed.data().length, me);
        return new StockChatUploadedImageView(Long.toString(id), storage.publicUrl(key), processed.width(), processed.height());
    }

    /** 형식(PNG · JPEG · WebP 서명) · 용량 · 한 변 — 틀리면 400 {@code fields.file} */
    void checkFile(byte[] data) {
        if (data == null || data.length == 0) {
            throw ValidationException.of("file", new MessageRef("site.image.empty"));
        }
        ImageFormat format = ImageFormat.sniff(data);
        if (format == null || !ACCEPTED.contains(format)) {
            throw ValidationException.of("file", new MessageRef("stock.chat.image.type"));
        }
        if (data.length > StockChatRules.IMAGE_MAX_BYTES) {
            throw tooBig();
        }
        ImageCodec.Info info;
        try {
            info = codec.probe(data, format);
        } catch (RuntimeException e) { // ImageUnreadableException · WebP 컨테이너 오류 — 깨진 파일
            throw ValidationException.of("file", new MessageRef("site.image.corrupt"));
        }
        if (info.width() > StockChatRules.IMAGE_MAX_SIDE || info.height() > StockChatRules.IMAGE_MAX_SIDE) {
            throw ValidationException.of("file", new MessageRef("stock.chat.image.side", StockChatRules.IMAGE_MAX_SIDE));
        }
        if ((long) info.width() * info.height() > StockChatRules.IMAGE_MAX_PIXELS) {
            throw ValidationException.of("file", new MessageRef("stock.chat.image.pixels", StockChatRules.IMAGE_MAX_PIXELS));
        }
    }

    private void requireUnderLimit(long userId, StockSettingsEntity s, Instant now) {
        if (!s.isChatImageLimitEnabled()) {
            return;
        }
        List<Instant> used = store.imageTimes(userId, now.minusSeconds(s.getChatImageWindowMinutes() * 60L));
        long wait = StockChatRules.imageWaitMillis(used, true, s.getChatImageWindowMinutes(), s.getChatImageCount(), now);
        if (wait > 0) {
            throw StockChatRateLimitException.imageLimit(s.getChatImageWindowMinutes(), s.getChatImageCount(), StockChatRules.ceilSeconds(wait));
        }
    }

    private static ValidationException tooBig() {
        return ValidationException.of("file", new MessageRef("stock.chat.image.size", StockChatRules.IMAGE_MAX_BYTES / (1024 * 1024)));
    }

    private static String token() {
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}
