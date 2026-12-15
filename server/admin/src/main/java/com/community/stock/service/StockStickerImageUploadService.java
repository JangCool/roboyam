package com.community.stock.service;

import com.community.home.service.GadgetIconUploadService;
import com.community.media.entity.FileEntity;
import com.community.media.entity.FilePurpose;
import com.community.media.repository.master.FileRepository;
import com.community.media.service.ImageFormat;
import com.community.media.service.ImageStorage;
import com.community.media.service.PostImageProcessor;
import com.community.site.service.SiteImageFiles;
import com.community.site.service.SvgInspector;
import com.community.stock.dto.StockStickerAdminView;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import com.community.zconfiguration.message.MessageRef;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * 채팅 스티커 그림 올리기({@code POST /api/admin/stock/stickers/images}, stock-chat-sticker-contract) — 파일 용도 {@link FilePurpose#CHAT_STICKER}(V354).
 * 올린 파일은 {@code PENDING} 이고, 상품 더하기 · 고치기가 {@code imageFileId} 로 쓰면 {@code IN_USE} 가 된다({@link StockChatStickerAdminService}).
 *
 * <p>규칙(어기면 {@code 400 VALIDATION fields.file}): 빈 파일 → 용량 1MB → 형식. 형식은 이름·Content-Type 을 믿지 않고 내용으로 본다:
 * 첫 글자가 {@code <} 면 SVG — 가젯 제목 아이콘 · 로고 SVG 와 같은 검사({@link SvgInspector}, 정사각 요구 없음 · 위험 요소가 있으면 지우지 않고 거절)를 통과한 글을 저장한다.
 * 아니면 서명으로 GIF · PNG · WEBP 만 받고 글 이미지와 같은 다시 만들기({@link PostImageProcessor} — 움직이는 GIF 는 그대로, PNG 는 다시 인코딩, WEBP 는 컨테이너 정리,
 * 한 장짜리 GIF 는 PNG). JPEG 는 받지 않는다(투명이 없다). 저장소 키 {@code chat-sticker/{버전}/sticker.{확장자}}.
 */
@Service
public class StockStickerImageUploadService {

    private static final Logger log = LoggerFactory.getLogger(StockStickerImageUploadService.class);
    /** 용량 한도 */
    static final int MAX_BYTES = 1024 * 1024;

    private final PostImageProcessor processor;
    private final SiteImageFiles imageFiles;
    private final ImageStorage storage;
    private final FileRepository files;
    private final SnowflakeIdGenerator ids;
    private final TransactionTemplate tx;

    public StockStickerImageUploadService(PostImageProcessor processor, SiteImageFiles imageFiles, ImageStorage storage, FileRepository files, SnowflakeIdGenerator ids,
                                          PlatformTransactionManager txManager) {
        this.processor = processor;
        this.imageFiles = imageFiles;
        this.storage = storage;
        this.files = files;
        this.ids = ids;
        this.tx = new TransactionTemplate(txManager);
    }

    public StockStickerAdminView.UploadedImage upload(long operatorId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw ValidationException.of("file", new MessageRef(file == null ? "file.required" : "site.image.empty"));
        }
        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            throw ValidationException.of("file", new MessageRef("site.image.corrupt"));
        }
        if (data.length > MAX_BYTES) {
            throw ValidationException.of("file", new MessageRef("stock.sticker.image.size", "1"));
        }
        boolean svg = looksLikeSvg(data);
        byte[] out;
        String extension;
        String contentType;
        int width = 0;
        int height = 0;
        if (svg) {
            String source;
            try {
                source = SvgInspector.inspect(new String(data, StandardCharsets.UTF_8), false).source();
            } catch (ValidationException e) {
                // SVG 검사는 입력칸 svgSource 로 알린다 — 여기서는 올린 파일 칸으로 옮긴다
                MessageRef first = e.getFields().values().stream().findFirst().orElse(new MessageRef("site.svg.unreadable"));
                throw ValidationException.of("file", first);
            }
            out = source.getBytes(StandardCharsets.UTF_8);
            extension = "svg";
            contentType = GadgetIconUploadService.SVG_TYPE;
        } else {
            ImageFormat format = ImageFormat.sniff(data);
            if (format != ImageFormat.GIF && format != ImageFormat.PNG && format != ImageFormat.WEBP) {
                throw ValidationException.of("file", new MessageRef("stock.sticker.image.type"));
            }
            PostImageProcessor.Processed processed = processor.process(data);
            out = processed.data();
            extension = processed.format().extension();
            contentType = processed.format().contentType();
            width = processed.width();
            height = processed.height();
        }

        String key = StockStickerImages.KEY_PREFIX + imageFiles.newVersion() + "/sticker." + extension;
        imageFiles.writeAll(Map.of(key, out));
        long fileId = ids.nextId();
        FileEntity entity = FileEntity.pending(fileId, FilePurpose.CHAT_STICKER, key, contentType, out.length, width, height, operatorId, Instant.now());
        try {
            tx.executeWithoutResult(status -> files.persist(entity));
        } catch (RuntimeException e) {
            imageFiles.deleteQuietly(List.of(key)); // 장부에 없는 파일이 남지 않게
            throw e;
        }
        log.info("채팅 스티커 그림을 올렸다 fileId={} svg={} bytes={} operatorId={}", fileId, svg, out.length, operatorId);
        return new StockStickerAdminView.UploadedImage(Long.toString(fileId), storage.publicUrl(key), svg);
    }

    /** SVG 파일인가 — BOM·앞 공백을 건너뛴 첫 글자가 {@code <} */
    static boolean looksLikeSvg(byte[] data) {
        int i = 0;
        if (data.length >= 3 && (data[0] & 0xff) == 0xef && (data[1] & 0xff) == 0xbb && (data[2] & 0xff) == 0xbf) {
            i = 3;
        }
        while (i < data.length && (data[i] == ' ' || data[i] == '\n' || data[i] == '\r' || data[i] == '\t')) {
            i++;
        }
        return i < data.length && data[i] == '<';
    }
}
