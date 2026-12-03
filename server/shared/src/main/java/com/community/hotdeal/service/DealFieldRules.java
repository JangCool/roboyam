package com.community.hotdeal.service;

import com.community.board.service.ContentRules;
import com.community.hotdeal.dto.DealSettings;
import com.community.hotdeal.dto.DealValues;
import com.community.hotdeal.dto.request.DealImageInput;
import com.community.hotdeal.dto.request.DealInput;
import com.community.hotdeal.dto.response.DealWarningView;
import com.community.hotdeal.entity.DealViews;
import com.community.hotdeal.entity.PostDealEntity;
import com.community.hotdeal.og.DealLinkInspector;
import com.community.hotdeal.repository.master.DealOgImageRepository;
import com.community.hotdeal.service.DealLinkJudge.ChainVerdict;
import com.community.media.entity.FileEntity;
import com.community.media.entity.FileStatus;
import com.community.media.repository.master.FileRepositoryQDSL;
import com.community.media.service.ImageStorage;
import com.community.zconfiguration.message.MessageRef;
import com.community.zconfiguration.message.Messages;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * 딜 칸 검사(회원 핫딜 글쓰기·고치기와 운영자 「주소로 핫딜 쓰기」가 같이 쓴다) — 원래 api {@code DealWriter#validate} 에 있던 것을 그대로 옮겼다(hotdeal-url-draft-contract
 * 「필드·검증」 — 회원 핫딜과 같은 칸·같은 검사). 칸 오류는 {@code fields."deal.*"}. 규칙은 docs/features/hotdeal-contract.md 「필드·검증」 그대로다:
 *
 * <ul>
 *   <li><b>링크</b>: {@code http(s)} ≤1000자. 새 링크는 리디렉션 체인의 모든 호스트를 지금 규칙으로 판정 — 차단이면 칸 오류, {@code SITE} 에서 제휴(개인 제휴)면 칸 오류
 *       {@code DEAL_MEMBER_AFFILIATE_OFF}. 고치기에서 링크를 그대로 두면 저장한 호스트로 다시 판정하고 차단이어도 경고만.</li>
 *   <li><b>가격</b>: 딜가 필수 0 이상, 정상가 ≥ 딜가, 셋 다 ≤ {@code priceMaxWon}. 0원 딜이거나 할인율 ≥ {@code discountWarnPercent} 면 가격 기준 필수.</li>
 *   <li><b>마감</b>: 지금 이후 ~ 365일(고치기에서 처음과 같은 마감은 다시 보지 않는다). <b>이미지</b>: OG 사본 주소이거나 글쓴이가 올린 글 이미지.</li>
 * </ul>
 */
@Component
public class DealFieldRules {

    public static final String WARN_LINK_BLOCKED = "DEAL_LINK_BLOCKED";
    public static final int STORE_NAME_MAX = 40;
    public static final int NOTE_MAX = 100;
    public static final int ENDS_MAX_DAYS = 365;
    public static final Set<String> PRICE_BASIS = Set.of("LISTED", "COUPON", "CARD", "MEMBER", "OVERSEAS");
    public static final Set<String> STOCKS = Set.of("UNKNOWN", "IN_STOCK", "LOW", "SOLD_OUT");

    private final DealSettingsReader settings;
    private final DealRuleBook rules;
    private final DealLinkInspector inspector;
    private final DealOgImageRepository ogImages;
    private final FileRepositoryQDSL files;
    private final ImageStorage storage;
    private final Messages messages;

    public DealFieldRules(DealSettingsReader settings, DealRuleBook rules, DealLinkInspector inspector, DealOgImageRepository ogImages, FileRepositoryQDSL files,
                          ImageStorage storage, Messages messages) {
        this.settings = settings;
        this.rules = rules;
        this.inspector = inspector;
        this.ogImages = ogImages;
        this.files = files;
        this.storage = storage;
        this.messages = messages;
    }

    /** 검사를 마친 딜 — 저장할 값 · 링크 판정 · 경고 */
    public record Result(DealValues values, PostDealEntity.Link link, ChainVerdict verdict, List<DealWarningView> warnings) {
    }

    /**
     * 딜 칸 검사.
     *
     * @param current    고치기면 지금 딜(쓰기는 null)
     * @param knownHosts 이미 따라간 리디렉션 체인 호스트(주소로 핫딜 쓰기 — 초안을 만들 때 따라갔다). null 이면 새 링크의 체인을 여기서 가져온다(트랜잭션 밖에서 부른다)
     * @return 저장할 딜 — 칸 오류가 하나라도 있으면 null
     */
    public Result check(DealInput in, PostDealEntity current, Long authorId, Long postId, List<String> knownHosts, Instant now, Map<String, MessageRef> fields) {
        DealSettings s = settings.current();
        int before = fields.size();
        List<DealWarningView> warnings = new ArrayList<>();

        String storeName = text(in.storeName());
        if (storeName == null || ContentRules.length(storeName) > STORE_NAME_MAX) {
            fields.put("deal.storeName", new MessageRef("hotdeal.storeName.length", STORE_NAME_MAX));
        }

        String url = in.productUrl() == null ? null : in.productUrl().strip();
        ChainVerdict verdict = null;
        boolean linkKept = current != null && url != null && url.equals(current.getProductUrl());
        if (url == null || url.isEmpty() || url.length() > DealHosts.URL_MAX || !DealHosts.isHttpUrl(url)) {
            fields.put("deal.productUrl", new MessageRef("hotdeal.productUrl.invalid", DealHosts.URL_MAX));
        } else {
            List<String> hosts = linkKept ? hostsOf(current) : knownHosts != null ? knownHosts : inspector.inspect(url, authorId, false).hosts();
            verdict = rules.judge(hosts.isEmpty() ? List.of(DealHosts.hostOf(url)) : hosts);
            if (verdict.blocked()) {
                if (linkKept) {
                    warnings.add(blockedWarning()); // 그대로 둔 링크 — 지금 규칙이 차단이어도 저장한다(규칙 7)
                } else {
                    fields.put("deal.productUrl", new MessageRef(verdict.shortener() ? "hotdeal.productUrl.shortener" : "hotdeal.productUrl.blocked"));
                }
            } else if (verdict.affiliate() && s.siteMode() && !linkKept) {
                fields.put("deal.productUrl", new MessageRef("error.DEAL_MEMBER_AFFILIATE_OFF"));
            }
        }

        Long dealPrice = in.dealPrice();
        long max = s.priceMaxWon();
        if (dealPrice == null || dealPrice < 0) {
            fields.put("deal.dealPrice", new MessageRef("hotdeal.price.dealRequired"));
        } else if (dealPrice > max) {
            fields.put("deal.dealPrice", new MessageRef("hotdeal.price.max", String.format("%,d", max)));
        }
        Long normalPrice = in.normalPrice();
        if (normalPrice != null) {
            if (normalPrice < 0) {
                fields.put("deal.normalPrice", new MessageRef("hotdeal.price.invalid"));
            } else if (normalPrice > max) {
                fields.put("deal.normalPrice", new MessageRef("hotdeal.price.max", String.format("%,d", max)));
            } else if (dealPrice != null && dealPrice >= 0 && normalPrice < dealPrice) {
                fields.put("deal.normalPrice", new MessageRef("hotdeal.price.normalBelowDeal"));
            }
        }
        Long shippingFee = in.shippingFee();
        if (shippingFee != null) {
            if (shippingFee < 0) {
                fields.put("deal.shippingFee", new MessageRef("hotdeal.price.invalid"));
            } else if (shippingFee > max) {
                fields.put("deal.shippingFee", new MessageRef("hotdeal.price.max", String.format("%,d", max)));
            }
        }
        String couponNote = lines(in.couponNote()); // 여러 줄(쿠폰·적립·카드 조건을 줄마다 — 사용자 2026-12-03)
        if (couponNote != null && ContentRules.length(couponNote) > NOTE_MAX) {
            fields.put("deal.couponNote", new MessageRef("hotdeal.note.length", NOTE_MAX));
        }
        String basisKind = in.priceBasisKind() == null || in.priceBasisKind().isBlank() ? null : in.priceBasisKind().strip();
        if (basisKind != null && !PRICE_BASIS.contains(basisKind)) {
            fields.put("deal.priceBasisKind", new MessageRef("hotdeal.priceBasis.unknown"));
        } else if (basisKind == null && dealPrice != null && dealPrice == 0) {
            fields.put("deal.priceBasisKind", new MessageRef("hotdeal.priceBasis.requiredFree"));
        } else if (basisKind == null && !fields.containsKey("deal.normalPrice")) {
            Integer discount = DealViews.discountRate(normalPrice, dealPrice);
            if (discount != null && discount >= s.discountWarnPercent()) {
                fields.put("deal.priceBasisKind", new MessageRef("hotdeal.priceBasis.requiredDiscount", s.discountWarnPercent()));
            }
        }
        boolean dutyIncluded = "OVERSEAS".equals(basisKind) && Boolean.TRUE.equals(in.dutyIncluded());
        String priceBasis = text(in.priceBasis());
        if (priceBasis != null && ContentRules.length(priceBasis) > NOTE_MAX) {
            fields.put("deal.priceBasis", new MessageRef("hotdeal.note.length", NOTE_MAX));
        }

        Instant endsAt = null;
        if (in.endsAt() != null && !in.endsAt().isBlank()) {
            endsAt = parseInstant(in.endsAt().strip());
            boolean sameAsBefore = current != null && endsAt != null && endsAt.equals(current.getEndsAt());
            if (endsAt == null) {
                fields.put("deal.endsAt", new MessageRef("hotdeal.endsAt.range", ENDS_MAX_DAYS));
            } else if (!sameAsBefore && (!endsAt.isAfter(now) || endsAt.isAfter(now.plus(Duration.ofDays(ENDS_MAX_DAYS))))) {
                fields.put("deal.endsAt", new MessageRef("hotdeal.endsAt.range", ENDS_MAX_DAYS));
            }
        }
        String stock = in.stockState() == null || in.stockState().isBlank() ? PostDealEntity.STOCK_UNKNOWN : in.stockState().strip();
        if (!STOCKS.contains(stock)) {
            fields.put("deal.stockState", new MessageRef("hotdeal.stock.unknown"));
        }

        ImageChoice image = image(in.image(), current, authorId, postId);
        if (image == null) {
            fields.put("deal.image", new MessageRef("hotdeal.image.invalid"));
        }

        if (fields.size() > before || verdict == null) {
            return null;
        }
        boolean affiliate;
        if (s.siteMode()) {
            affiliate = linkKept && current.isAffiliate(); // 사이트 제휴 — 새 링크는 개인 제휴를 받지 않는다(D5)
        } else {
            affiliate = verdict.affiliate() || Boolean.TRUE.equals(in.affiliate()); // 제휴 판정이면 강제로 켠다
        }
        DealValues values = new DealValues(storeName, url, normalPrice, dealPrice, shippingFee, couponNote, basisKind, dutyIncluded, priceBasis, endsAt, stock,
                affiliate, image.source(), image.ogImageId(), image.imageId(), image.url());
        PostDealEntity.Link link = new PostDealEntity.Link(verdict.host(), verdict.finalHost(), DealUrlKey.of(url, verdict.keyParams()));
        return new Result(values, link, verdict, warnings);
    }

    /** 고른 이미지를 글에 붙인다(OG 사본은 처음 붙은 글을 남기고, 올린 이미지는 글 이미지로 쓰는 중) — 글 저장 트랜잭션 안 */
    public void attachImage(long postId, DealValues v, Instant now) {
        if (PostDealEntity.IMAGE_OG.equals(v.imageSource()) && v.ogImageId() != null) {
            ogImages.findById(v.ogImageId()).ifPresent(og -> og.attach(postId, now));
        } else if (PostDealEntity.IMAGE_UPLOAD.equals(v.imageSource()) && v.imageId() != null) {
            files.lockPostImages(List.of(v.imageId())).forEach(f -> f.attachToPost(postId, now));
        }
    }

    /** 「그대로 둔 링크가 지금 규칙으로 차단」 경고 */
    public DealWarningView blockedWarning() {
        return new DealWarningView(WARN_LINK_BLOCKED, messages.get(new MessageRef("hotdeal.warning.DEAL_LINK_BLOCKED")));
    }

    /** 저장한 딜의 판정 호스트(호스트 · 최종 호스트) */
    public static List<String> hostsOf(PostDealEntity d) {
        List<String> hosts = new ArrayList<>();
        hosts.add(d.getProductHost());
        if (d.getFinalHost() != null) {
            hosts.add(d.getFinalHost());
        }
        return hosts;
    }

    /** 앞뒤 공백·줄바꿈을 정리한 글자(비면 null) */
    /**
     * 여러 줄 글(쿠폰·적용 방법) — 줄마다 앞뒤 공백을 떼고 빈 줄은 버린다. 줄바꿈은 남긴다(한 줄 칸은 {@link #text}). 비면 null
     */
    public static String lines(String value) {
        if (value == null) {
            return null;
        }
        String t = ContentRules.normalize(value).lines().map(String::strip).filter(line -> !line.isEmpty()).collect(Collectors.joining("\n"));
        return t.isEmpty() ? null : t;
    }

    public static String text(String value) {
        if (value == null) {
            return null;
        }
        String t = ContentRules.normalize(value).replace('\n', ' ').strip();
        return t.isEmpty() ? null : t;
    }

    /** UTC ISO 또는 오프셋 시각(못 읽으면 null) */
    public static Instant parseInstant(String text) {
        try {
            return Instant.parse(text);
        } catch (DateTimeParseException e) {
            try {
                return OffsetDateTime.parse(text).toInstant();
            } catch (DateTimeParseException e2) {
                return null;
            }
        }
    }

    /** 고른 이미지 — 없음은 모든 칸이 null */
    private record ImageChoice(String source, Long ogImageId, Long imageId, String url) {

        static final ImageChoice NONE = new ImageChoice(null, null, null, null);
    }

    /**
     * 딜 이미지 확인 — OG 는 우리 OG 사본 표의 주소(지우지 않은 것), UPLOAD 는 글쓴이가 올린 아직 쓰이지 않은 글 이미지이거나 이 글이 쓰던 이미지. 지금과 같으면 그대로.
     *
     * @return 고른 이미지, 쓸 수 없으면 null
     */
    private ImageChoice image(DealImageInput in, PostDealEntity current, Long authorId, Long postId) {
        if (in == null) {
            return ImageChoice.NONE;
        }
        if (PostDealEntity.IMAGE_OG.equals(in.source())) {
            if (in.url() == null || in.url().isBlank()) {
                return null;
            }
            String url = in.url().strip();
            if (current != null && PostDealEntity.IMAGE_OG.equals(current.getImageSource()) && url.equals(current.getImageUrl())) {
                return new ImageChoice(PostDealEntity.IMAGE_OG, current.getOgImageId(), null, current.getImageUrl());
            }
            return ogImages.findByPublicUrl(url).filter(og -> !og.isRemoved())
                    .map(og -> new ImageChoice(PostDealEntity.IMAGE_OG, og.getId(), null, og.getPublicUrl())).orElse(null);
        }
        if (PostDealEntity.IMAGE_UPLOAD.equals(in.source())) {
            Long id = parseId(in.imageId());
            if (id == null) {
                return null;
            }
            if (current != null && PostDealEntity.IMAGE_UPLOAD.equals(current.getImageSource()) && id.equals(current.getImageId())) {
                return new ImageChoice(PostDealEntity.IMAGE_UPLOAD, null, id, current.getImageUrl());
            }
            FileEntity file = files.postImages(List.of(id)).stream().findFirst().orElse(null);
            if (file == null || !usable(file, authorId, postId)) {
                return null;
            }
            return new ImageChoice(PostDealEntity.IMAGE_UPLOAD, null, id, storage.publicUrl(file.getStorageKey()));
        }
        return null;
    }

    private static boolean usable(FileEntity file, Long authorId, Long postId) {
        if (postId != null && postId.equals(file.getPostId()) && file.getStatus() == FileStatus.IN_USE) {
            return true;
        }
        return file.getStatus() == FileStatus.PENDING && authorId != null && authorId.equals(file.getUploadedByUser());
    }

    /** api {@code PostQueryService#parseId} 와 같은 규칙 — 양의 정수 글자만 */
    private static Long parseId(String raw) {
        if (raw == null || raw.isBlank() || raw.strip().length() > 19) {
            return null;
        }
        try {
            long id = Long.parseLong(raw.strip());
            return id > 0 ? id : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
