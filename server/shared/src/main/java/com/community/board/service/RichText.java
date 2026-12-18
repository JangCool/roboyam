package com.community.board.service;

import com.community.post.entity.ContentFormat;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.owasp.html.ElementPolicy;
import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;
import org.springframework.web.util.HtmlUtils;

/**
 * 글·댓글 HTML 본문 — 허용 목록 정화(OWASP Java HTML Sanitizer)와 정화된 HTML 에서 뽑는 값(보이는 글자·링크·이미지 표식·YouTube 표식).
 * 에디터가 만든 HTML 이라도 <b>서버에서 반드시</b> 거친다. 목록에 없는 태그·속성(스크립트, 이벤트 속성, 임의 style, iframe …)은 모두 사라진다(글자는 남는다).
 * community {@code UtilPostHtml}·{@code PostMedia} 를 아이로빗 에디터 수준(간단·고급)에 맞춰 옮겼다.
 *
 * <ul>
 *   <li><b>간단</b>(글·댓글): {@code p br strong em u s a ul ol li blockquote}. 링크는 http·https·mailto 만, 저장할 때 {@code target="_blank"}
 *       {@code rel="nofollow noopener noreferrer"} 를 늘 붙인다.</li>
 *   <li><b>고급</b>(글만): 간단 + {@code h2 h3 hr code pre} + 표 {@code table tbody tr th td}(속성 없음) + 이미지 표식 {@code <img data-image-id="숫자">}(주소·크기는 서버가 채운다 — {@link #expandImages})
 *       + 이미지 묶음 {@code <figure data-align data-width><img data-image-id alt><figcaption>글자</figcaption></figure>}({@link #figures} — 정렬·크기는 정해진 값만, 캡션은 서식 없는 글자 200자까지)
 *       + 글자색·배경색 {@code span}({@code style} 의 {@code color}·{@code background-color} 중 팔레트 값만, 그 밖은 버리고 남는 것이 없으면 span 을 벗긴다)
 *       + 캡션 모양 {@code figure data-caption="plain|overlay|chip|note"}(없으면 카드) · 사진 모음 {@code <figure data-gallery="grid|collage|slide">이미지 2장 이상<figcaption></figure>}
 *       + 알림 상자 {@code <aside data-callout="info|tip|warn|check">…</aside>}(값이 틀리면 aside 만 벗긴다 — 사용자 2026-12-18)
 *       + YouTube 표식 {@code <div data-youtube-id="11자"></div>}(iframe 은 저장하지 않는다 — 화면이 ID 로 youtube-nocookie 를 그린다).</li>
 *   <li><b>로보티콘 크기</b>(모든 수준): {@code <span data-emoticon-size="s|m">:emo-ID:</span>} — 글 에디터의 크기 띠(작게·보통, 원본은 감싸지 않는다 — 사용자 2026-12-18).
 *       정해진 값만 남기고 아니면 span 을 벗긴다. 고급은 글자색·배경색 span 과 같은 span 이라 두 속성을 함께 받는다({@link #span}).</li>
 *   <li><b>댓글</b>: 간단 + 영상 표식(에디터가 붙여 넣은 영상 주소를 표식으로 바꾼다 — 사용자 결정 2026-11-06, 개수는 {@link ContentRules#COMMENT_VIDEO_MAX}).</li>
 * </ul>
 * 영상 표식은 둘이다 — YouTube {@code <div data-youtube-id="11자"></div>} 와 그 밖의 플랫폼 {@code <div data-embed="플랫폼:ID"></div>}
 * (치지직 클립 {@code chzzk:영문·숫자} · SOOP 다시보기 {@code soop:숫자} · 틱톡 {@code tiktok:숫자} · 인스타그램 {@code instagram:단축 코드}). 고급·댓글 수준이 받는다.
 * 주소는 저장하지 않는다 — 화면이 플랫폼마다 정해진 퍼가기 주소 틀에 ID 만 끼워 iframe 을 만든다(사용자가 쓴 주소가 iframe 에 들어가지 않는다).
 * 링크 카드 표식 {@code <div data-link-card="" data-url data-title data-description data-image data-site></div>}(editor-quick-insert-contract 「저장 표식」)도
 * 같은 자리(고급·댓글)에서 받는다 — 주소는 http(s)·{@value #LINK_CARD_URL_MAX}자(틀리면 카드를 버린다), 사진은 https·{@value #LINK_CARD_IMAGE_MAX}자(틀리면 그 속성만 뺀다),
 * 글자는 공백을 하나로 줄여 제목 {@value #LINK_CARD_TITLE_MAX}·요약 {@value #LINK_CARD_DESCRIPTION_MAX}·사이트 {@value #LINK_CARD_SITE_MAX}자까지 자른다.
 * 영상 개수에는 세지 않고 링크 수({@link #linkCount})에는 하나로 센다. 보이는 글자({@link #plainText})에는 들지 않는다.
 * 팔레트는 community 에디터({@code richFormats.TEXT_COLORS}·{@code BACKGROUND_COLORS})와 같은 값이다 — user-web 에디터도 같은 값을 써야 한다.
 */
public final class RichText {

    /** 에디터 수준 */
    public enum Level {
        SIMPLE,
        ADVANCED,
        /** 댓글 — 간단 + 영상 표식 */
        COMMENT
    }

    /** 글자색 팔레트(7) — 소문자 {@code #rrggbb} */
    public static final Set<String> TEXT_COLORS = Set.of("#dc2626", "#ea580c", "#ca8a04", "#16a34a", "#2563eb", "#9333ea", "#64748b");
    /** 배경색 팔레트(6) */
    public static final Set<String> BACKGROUND_COLORS = Set.of("#fef08a", "#bbf7d0", "#bfdbfe", "#fecaca", "#e9d5ff", "#e2e8f0");

    private static final Pattern DIGITS = Pattern.compile("[1-9]\\d{0,18}");
    private static final Pattern YOUTUBE_ID = Pattern.compile("[A-Za-z0-9_-]{11}");
    /** 그 밖의 플랫폼 영상 표식 값 {@code 플랫폼:ID} — user-web {@code UtilRichMedia} 의 ID 규칙과 같다 */
    private static final Pattern EMBED = Pattern.compile("chzzk:[A-Za-z0-9]{6,20}|soop:[1-9]\\d{0,11}|tiktok:\\d{10,25}|instagram:[A-Za-z0-9_-]{5,40}");
    private static final Pattern HEX_COLOR = Pattern.compile("#[0-9a-f]{6}");
    private static final Pattern RGB_COLOR = Pattern.compile("rgb[(] *([0-9]{1,3}) *, *([0-9]{1,3}) *, *([0-9]{1,3}) *[)]");

    /** 정화된 HTML 안의 표식·요소(정화기가 내보내는 모양 그대로라 정규식으로 읽어도 안전하다 — 글 속 {@code <} 는 모두 {@code &lt;} 다) */
    private static final Pattern IMG_MARKER = Pattern.compile("<img data-image-id=\"(\\d{1,19})\"(?: alt=\"([^\"]*)\")?\\s*/?>");
    /** 이미지 정렬·크기 값(에디터 이미지 도구 — 「원본」은 크기 속성이 없다) */
    private static final Pattern ALIGN = Pattern.compile("left|center|right");
    private static final Pattern WIDTH = Pattern.compile("25|50|75");
    /** 캡션 모양(없으면 카드) · 사진 모음 모양 · 알림 상자 종류 — 에디터 imageShared · util-rich-gallery · calloutBlock 과 같은 값 */
    private static final Pattern CAPTION_STYLE = Pattern.compile("plain|overlay|chip|note");
    private static final Pattern GALLERY = Pattern.compile("grid|collage|slide");
    private static final Pattern CALLOUT = Pattern.compile("info|tip|warn|check");
    private static final Pattern CAPTION_STYLE_ATTR = Pattern.compile("\\sdata-caption=\"(plain|overlay|chip|note)\"");
    private static final Pattern GALLERY_ATTR = Pattern.compile("\\sdata-gallery=\"(grid|collage|slide)\"");
    private static final Pattern IMG_TAG = Pattern.compile("<img\\b[^>]*>");
    /** 사진 모음 한 벌의 사진 수 상한 — 에디터 GALLERY_MAX 와 같다 */
    public static final int GALLERY_MAX = 20;
    /** 로보티콘 크기 속성 — 작게 s · 보통 m(원본은 속성 없음) */
    static final String EMOTICON_SIZE_ATTR = "data-emoticon-size";
    private static final Pattern EMOTICON_SIZE = Pattern.compile("[sm]");
    private static final Pattern ALIGN_ATTR = Pattern.compile("\\sdata-align=\"(left|center|right)\"");
    private static final Pattern WIDTH_ATTR = Pattern.compile("\\sdata-width=\"(25|50|75)\"");
    /** 정화된 이미지 묶음 한 벌 — figure 안에 이미지 하나 이상(여럿이면 사진 모음) + 캡션(선택)만. 캡션 안에는 figure·figcaption 이 없어야 한다 */
    private static final Pattern FIGURE_BLOCK = Pattern.compile(
            "<figure((?:\\s+[a-z-]+=\"[^\"]*\")*)\\s*>\\s*(<img\\b[^>]*>(?:\\s*<img\\b[^>]*>)*)\\s*(?:<figcaption>((?:(?!</?fig)[\\s\\S])*?)</figcaption>\\s*)?</figure>");
    private static final Pattern FIGURE_TAG = Pattern.compile("</?fig(?:ure|caption)\\b[^>]*>");
    /** 캡션·대체 텍스트 최대 글자 수(코드 포인트) */
    public static final int CAPTION_MAX = 200;
    private static final Pattern DIV_OPEN = Pattern.compile("<div\\b([^>]*)>");
    private static final Pattern YOUTUBE_ATTR = Pattern.compile("\\sdata-youtube-id=\"([A-Za-z0-9_-]{11})\"");
    private static final Pattern EMBED_ATTR = Pattern.compile("\\sdata-embed=\"([^\"]+)\"");
    private static final Pattern VIDEO_MARKER = Pattern.compile("<div data-(?:youtube-id|embed)=\"[^\"]+\"></div>");
    /** 링크 카드 표식 칸 한도 — 계약 editor-quick-insert 「저장 표식」 */
    public static final int LINK_CARD_URL_MAX = 2000;
    public static final int LINK_CARD_IMAGE_MAX = 2000;
    public static final int LINK_CARD_TITLE_MAX = 200;
    public static final int LINK_CARD_DESCRIPTION_MAX = 300;
    public static final int LINK_CARD_SITE_MAX = 100;
    /** 링크 카드 표식의 속성(저장 차례) */
    private static final List<String> LINK_CARD_FIELDS = List.of("data-url", "data-title", "data-description", "data-image", "data-site");
    private static final Pattern LINK_CARD_FLAG = Pattern.compile("\\sdata-link-card(?:=\"[^\"]*\")?");
    private static final Pattern LINK_CARD_ATTR = Pattern.compile("\\s(data-(?:url|title|description|image|site))=\"([^\"]*)\"");
    /** 정화해 저장한 링크 카드 표식({@link #renderLinkCard} 가 만든 모양) */
    private static final Pattern LINK_CARD_MARKER = Pattern.compile("<div data-link-card=\"\"((?:\\s+data-(?:url|title|description|image|site)=\"[^\"]*\")*)></div>");
    private static final Pattern ANCHOR = Pattern.compile("(?s)<a\\b[^>]*>.*?</a>");
    private static final Pattern HREF = Pattern.compile("<a\\b[^>]*?\\shref=\"([^\"]*)\"");
    private static final Pattern TAG = Pattern.compile("<[^>]*>");
    private static final Pattern TRAILING_EMPTY_PARAGRAPHS = Pattern.compile("(?:<p></p>|<p><br\\s*/?></p>|\\s)+$");
    private static final Pattern LEADING_EMPTY_PARAGRAPHS = Pattern.compile("^(?:<p></p>|<p><br\\s*/?></p>|\\s)+");
    private static final Pattern BREAK = Pattern.compile("(?i)<br\\s*/?>|<hr\\s*/?>|</(?:p|li|blockquote|h2|h3|pre|div|figcaption|th|td|tr|aside)>");

    private static final PolicyFactory SIMPLE = span(base(), false).toFactory();

    private static final PolicyFactory COMMENT = video(span(base(), false)).toFactory();

    private static final PolicyFactory ADVANCED = video(span(base(), true)
            .allowElements("h2", "h3", "hr", "code", "pre")
            // 표 — 칸 합치기·너비(colspan·rowspan·style·colgroup)는 받지 않는다. thead 없이 tbody 하나(에디터가 만드는 꼴)
            .allowElements("table", "tbody", "tr", "th", "td")
            .allowElements(imageMarker(), "img")
            .allowAttributes("data-image-id").matching(DIGITS).onElements("img")
            .allowAttributes("alt").onElements("img")
            .allowElements("figure", "figcaption")
            .allowAttributes("data-align").matching(ALIGN).onElements("figure")
            .allowAttributes("data-width").matching(WIDTH).onElements("figure")
            .allowAttributes("data-caption").matching(CAPTION_STYLE).onElements("figure")
            .allowAttributes("data-gallery").matching(GALLERY).onElements("figure")
            // 알림 상자 — 종류 값이 맞을 때만 aside 를 남긴다(아니면 태그만 벗기고 안의 내용은 남는다)
            .allowElements((name, attrs) -> attrs.contains("data-callout") ? name : null, "aside")
            .allowAttributes("data-callout").matching(CALLOUT).onElements("aside"))
            .toFactory();

    private RichText() {
    }

    /**
     * 영상 표식 {@code <div data-youtube-id="11자">} · {@code <div data-embed="플랫폼:ID">} 와 링크 카드 표식 {@code <div data-link-card="">} 를 더한다
     * (영상 속성 하나가 형식에 맞거나, 링크 카드의 주소가 맞는 div 만 남는다)
     */
    private static HtmlPolicyBuilder video(HtmlPolicyBuilder builder) {
        return builder
                .allowElements(markerDiv(Map.of("data-youtube-id", YOUTUBE_ID, "data-embed", EMBED)), "div")
                .allowAttributes("data-youtube-id").matching(YOUTUBE_ID).onElements("div")
                .allowAttributes("data-embed").matching(EMBED).onElements("div")
                .allowAttributes("data-link-card", "data-url", "data-title", "data-description", "data-image", "data-site").onElements("div");
    }

    private static HtmlPolicyBuilder base() {
        return new HtmlPolicyBuilder()
                .allowElements("p", "br", "strong", "em", "u", "s", "blockquote", "ul", "ol", "li")
                .allowElements(newTab(), "a")
                .allowUrlProtocols("http", "https", "mailto")
                .allowAttributes("href").onElements("a")
                .requireRelsOnLinks("nofollow", "noopener", "noreferrer");
    }

    /** 에디터 값(SIMPLE · ADVANCED) → 수준. 평문(NONE)이면 null */
    public static Level level(String editor) {
        if (BoardFields.EDITOR_ADVANCED.equals(editor)) {
            return Level.ADVANCED;
        }
        return BoardFields.EDITOR_SIMPLE.equals(editor) ? Level.SIMPLE : null;
    }

    /**
     * 허용 목록으로 정화한 HTML. 앞뒤의 빈 문단은 저장하지 않고(에디터가 이미지·영상 뒤에 커서 자리로 붙인다), 영상 표식은 늘 속성 하나짜리 빈 블록으로 맞춘다
     * (안에 들어온 글자는 블록 뒤로 나온다. 두 속성이 다 있으면 YouTube 를 남긴다).
     */
    public static String sanitize(String raw, Level level) {
        PolicyFactory policy = level == null ? SIMPLE : switch (level) {
            case ADVANCED -> ADVANCED;
            case COMMENT -> COMMENT;
            case SIMPLE -> SIMPLE;
        };
        String safe = policy.sanitize(raw == null ? "" : raw);
        if (policy != SIMPLE) {
            // 정화기가 남기는 div 는 영상·링크 카드 표식뿐이다 — 닫는 태그를 모두 떼고 여는 태그를 빈 블록으로 바꾼다(균형이 깨지지 않는다)
            safe = DIV_OPEN.matcher(safe.replace("</div>", "")).replaceAll(match -> Matcher.quoteReplacement(blockMarker(match.group(1))));
        }
        if (policy == ADVANCED) {
            safe = figures(safe);
        }
        // 정화기는 rel 을 「noreferrer noopener nofollow」 차례로 쓴다 — 계약의 차례로 맞춘다(뜻은 같다)
        safe = safe.replace(" rel=\"noreferrer noopener nofollow\"", " rel=\"nofollow noopener noreferrer\"");
        safe = TRAILING_EMPTY_PARAGRAPHS.matcher(safe).replaceFirst("");
        return LEADING_EMPTY_PARAGRAPHS.matcher(safe).replaceFirst("");
    }

    /**
     * 정화된 HTML 의 <b>보이는 글자</b> — 태그를 떼고 엔티티를 풀고, 문단·줄바꿈·목록 항목 같은 블록 경계는 줄바꿈 하나({@code \n}), 이어진 공백은 하나로 줄인다.
     * 이미지·YouTube 는 글자가 없다. 본문 길이 규칙·검색·같은 글 판정·알림 미리보기·금지어가 이 값을 쓴다.
     */
    public static String plainText(String safeHtml) {
        if (safeHtml == null || safeHtml.isEmpty()) {
            return "";
        }
        String s = safeHtml.replaceAll("[\\r\\n\\t]+", " ");
        s = BREAK.matcher(s).replaceAll("\n");
        s = TAG.matcher(s).replaceAll("");
        s = HtmlUtils.htmlUnescape(s).replace('\u00a0', ' ').replace("\u0000", "");
        s = s.replaceAll(" {2,}", " ").replaceAll(" *\n *", "\n").replaceAll("\n{2,}", "\n");
        return s.strip();
    }

    /** 저장된 본문의 보이는 글자 — HTML 이면 {@link #plainText}, TEXT 면 그대로(알림 미리보기·신고 스냅샷) */
    public static String plainOf(ContentFormat format, String content) {
        return format == ContentFormat.HTML ? plainText(content) : content;
    }

    /** 링크 수 — 링크 요소({@code <a href>}) 하나당 1 + 링크 카드 하나당 1 + 링크 요소 밖의 보이는 글자에 적힌 주소({@link ContentRules#linkCount}) */
    public static int linkCount(String safeHtml) {
        int anchors = count(HREF, safeHtml);
        String outside = ANCHOR.matcher(safeHtml).replaceAll(" ");
        return anchors + linkCardCount(safeHtml) + ContentRules.linkCount(plainText(outside));
    }

    /** 링크 카드 표식 수 */
    public static int linkCardCount(String safeHtml) {
        return count(LINK_CARD_MARKER, safeHtml);
    }

    /**
     * 링크 카드의 글자들(엔티티를 푼 값, 본문 순서 — 카드마다 주소·제목·요약·사이트 중 있는 것) — 보이는 글자({@link #plainText})에 들지 않으므로 금지어 검사가 따로 본다.
     * 사진 주소는 넣지 않는다(글자로 보이지 않는다).
     */
    public static List<String> linkCardTexts(String safeHtml) {
        List<String> out = new ArrayList<>();
        if (safeHtml == null || safeHtml.isEmpty()) {
            return out;
        }
        Matcher m = LINK_CARD_MARKER.matcher(safeHtml);
        while (m.find()) {
            Map<String, String> card = linkCardAttributes(m.group(1));
            for (String field : List.of("data-url", "data-title", "data-description", "data-site")) {
                String value = card.get(field);
                if (value != null && !value.isEmpty()) {
                    out.add(value);
                }
            }
        }
        return out;
    }

    /**
     * 링크 카드의 제목·요약·사이트 이름에 {@code mask} 를 건다(금지어 가림 — {@link #maskText} 는 속성을 건드리지 않으므로 따로 부른다). 주소·사진은 그대로, 바뀐 카드만 다시 쓴다.
     */
    public static String maskLinkCards(String safeHtml, UnaryOperator<String> mask) {
        if (safeHtml == null || !safeHtml.contains("data-link-card")) {
            return safeHtml;
        }
        return LINK_CARD_MARKER.matcher(safeHtml).replaceAll(match -> {
            Map<String, String> card = linkCardAttributes(match.group(1));
            boolean changed = false;
            for (String field : List.of("data-title", "data-description", "data-site")) {
                String value = card.get(field);
                if (value == null || value.isEmpty()) {
                    continue;
                }
                String masked = mask.apply(value);
                if (!masked.equals(value)) {
                    card.put(field, masked);
                    changed = true;
                }
            }
            return Matcher.quoteReplacement(changed ? renderLinkCard(card) : match.group());
        });
    }

    /** 링크 주소들(엔티티를 푼 값, 본문 순서) — 금지어 검사가 주소도 본다 */
    public static List<String> hrefs(String safeHtml) {
        List<String> out = new ArrayList<>();
        Matcher m = HREF.matcher(safeHtml);
        while (m.find()) {
            out.add(HtmlUtils.htmlUnescape(m.group(1)));
        }
        return out;
    }

    /** 이미지 표식의 ID(본문 순서, 겹친 것 포함) */
    public static List<Long> imageIds(String safeHtml) {
        List<Long> ids = new ArrayList<>();
        Matcher m = IMG_MARKER.matcher(safeHtml);
        while (m.find()) {
            try {
                ids.add(Long.parseLong(m.group(1)));
            } catch (NumberFormatException e) {
                ids.add(-1L); // 표식 형식은 맞지만 범위를 넘는다 — 찾을 수 없는 이미지로 거절된다
            }
        }
        return ids;
    }

    /** 이미지 표식의 대체 텍스트들(엔티티를 푼 값, 본문 순서, 빈 것은 뺀다) — 보이지 않는 글자라도 금지어 검사는 본다 */
    public static List<String> altTexts(String safeHtml) {
        List<String> out = new ArrayList<>();
        if (safeHtml == null || safeHtml.isEmpty()) {
            return out;
        }
        Matcher m = IMG_MARKER.matcher(safeHtml);
        while (m.find()) {
            if (m.group(2) != null && !m.group(2).isEmpty()) {
                out.add(HtmlUtils.htmlUnescape(m.group(2)));
            }
        }
        return out;
    }

    /** 이미지 표식의 대체 텍스트에 {@code mask} 를 건다(금지어 가림 — {@link #maskText} 는 속성을 건드리지 않으므로 따로 부른다). 바뀐 값만 다시 이스케이프한다 */
    public static String maskAlts(String safeHtml, UnaryOperator<String> mask) {
        if (safeHtml == null || safeHtml.isEmpty()) {
            return safeHtml;
        }
        return IMG_MARKER.matcher(safeHtml).replaceAll(match -> {
            String alt = match.group(2);
            if (alt == null || alt.isEmpty()) {
                return Matcher.quoteReplacement(match.group());
            }
            String text = HtmlUtils.htmlUnescape(alt);
            String masked = mask.apply(text);
            if (masked.equals(text)) {
                return Matcher.quoteReplacement(match.group());
            }
            return Matcher.quoteReplacement("<img data-image-id=\"" + match.group(1) + "\" alt=\"" + HtmlUtils.htmlEscape(masked) + "\" />");
        });
    }

    /** 영상 표식 수(YouTube + 그 밖의 플랫폼) */
    public static int videoCount(String safeHtml) {
        return count(VIDEO_MARKER, safeHtml);
    }

    /** 정화된 div 여는 태그의 속성 → 빈 영상 표식 하나(영상이 먼저), 아니면 링크 카드 표식 하나. 정화기가 형식을 이미 봤으므로 영상 값은 그대로 쓴다 */
    private static String blockMarker(String attributes) {
        Matcher youtube = YOUTUBE_ATTR.matcher(attributes);
        if (youtube.find()) {
            return "<div data-youtube-id=\"" + youtube.group(1) + "\"></div>";
        }
        Matcher embed = EMBED_ATTR.matcher(attributes);
        if (embed.find() && EMBED.matcher(embed.group(1)).matches()) {
            return "<div data-embed=\"" + embed.group(1) + "\"></div>";
        }
        if (!LINK_CARD_FLAG.matcher(attributes).find()) {
            return "";
        }
        Map<String, String> card = cleanLinkCard(linkCardAttributes(attributes));
        return card == null ? "" : renderLinkCard(card);
    }

    /** 속성 글자(정화기가 내보낸 것·저장한 표식) → 링크 카드 칸(엔티티를 푼 값, 처음 나온 것) */
    private static Map<String, String> linkCardAttributes(String attributes) {
        Map<String, String> out = new HashMap<>();
        Matcher m = LINK_CARD_ATTR.matcher(attributes);
        while (m.find()) {
            out.putIfAbsent(m.group(1), HtmlUtils.htmlUnescape(m.group(2)));
        }
        return out;
    }

    /** 정해진 한 모양의 링크 카드 표식 — 속성 차례 {@link #LINK_CARD_FIELDS}, 빈 칸은 뺀다, 값은 다시 이스케이프 */
    private static String renderLinkCard(Map<String, String> card) {
        StringBuilder out = new StringBuilder("<div data-link-card=\"\"");
        for (String field : LINK_CARD_FIELDS) {
            String value = card.get(field);
            if (value != null && !value.isEmpty()) {
                out.append(' ').append(field).append("=\"").append(HtmlUtils.htmlEscape(value)).append('"');
            }
        }
        return out.append("></div>").toString();
    }

    /**
     * 링크 카드 칸 검사 — 주소 http(s)·{@value #LINK_CARD_URL_MAX}자(틀리면 null = 카드를 버린다), 사진 https·{@value #LINK_CARD_IMAGE_MAX}자(틀리면 그 칸만 뺀다),
     * 제목·요약·사이트는 제어 문자·이어진 공백을 하나로 줄여 한도까지 자르고 비면 뺀다. 같은 값을 다시 넣으면 같은 값이 나온다.
     */
    static Map<String, String> cleanLinkCard(Map<String, String> raw) {
        String url = linkCardUrl(raw.get("data-url"), false, LINK_CARD_URL_MAX);
        if (url == null) {
            return null;
        }
        Map<String, String> card = new HashMap<>();
        card.put("data-url", url);
        putIfPresent(card, "data-title", linkCardText(raw.get("data-title"), LINK_CARD_TITLE_MAX));
        putIfPresent(card, "data-description", linkCardText(raw.get("data-description"), LINK_CARD_DESCRIPTION_MAX));
        putIfPresent(card, "data-image", linkCardUrl(raw.get("data-image"), true, LINK_CARD_IMAGE_MAX));
        putIfPresent(card, "data-site", linkCardText(raw.get("data-site"), LINK_CARD_SITE_MAX));
        return card;
    }

    private static void putIfPresent(Map<String, String> card, String field, String value) {
        if (value != null) {
            card.put(field, value);
        }
    }

    /** http(s)(또는 https 만)이고 호스트가 있는 절대 주소 — 공백·제어 문자·자격 증명이 없고 {@code max}자 이내. 아니면 null(링크 미리보기 API 도 같은 규칙으로 낸다) */
    public static String linkCardUrl(String value, boolean httpsOnly, int max) {
        if (value == null) {
            return null;
        }
        String s = value.strip();
        if (s.isEmpty() || s.length() > max) {
            return null;
        }
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c <= 0x20 || c == 0x7f || Character.isWhitespace(c) || Character.isISOControl(c)) {
                return null;
            }
        }
        URI uri;
        try {
            uri = new URI(s);
        } catch (URISyntaxException e) {
            return null;
        }
        String scheme = uri.getScheme();
        boolean ok = scheme != null && (scheme.equalsIgnoreCase("https") || (!httpsOnly && scheme.equalsIgnoreCase("http")));
        if (!ok || uri.getHost() == null || uri.getHost().isBlank() || uri.getRawUserInfo() != null) {
            return null;
        }
        return s;
    }

    /** 링크 카드 글자 — 제어 문자·이어진 공백을 하나로 줄이고 {@code max} 코드 포인트까지. 비면 null(링크 미리보기 API 도 같은 규칙으로 낸다) */
    public static String linkCardText(String value, int max) {
        if (value == null) {
            return null;
        }
        String t = value.replaceAll("[\\p{Cntrl}\\s\\u00a0]+", " ").strip();
        return t.isEmpty() ? null : limit(t, max);
    }

    /**
     * 이미지 표식을 서버가 만든 태그로 바꾼다({@code tag} 가 (ID, 대체 텍스트) → 태그. null 이면 그 표식을 지운다).
     * 대체 텍스트는 정화기가 이미 이스케이프한 속성 값이다(없으면 빈 글자) — 그대로 {@code alt="…"} 에 넣는다.
     */
    public static String expandImages(String safeHtml, BiFunction<Long, String, String> tag) {
        return IMG_MARKER.matcher(safeHtml).replaceAll(match -> {
            String replacement;
            try {
                replacement = tag.apply(Long.parseLong(match.group(1)), match.group(2) == null ? "" : match.group(2));
            } catch (NumberFormatException e) {
                replacement = null;
            }
            return replacement == null ? "" : Matcher.quoteReplacement(replacement);
        });
    }

    /**
     * 이미지 묶음을 정해진 한 모양으로 맞춘다 — {@code <figure data-align="…" data-width="…">이미지<figcaption>글자</figcaption></figure>}.
     * 정렬·크기 속성은 정화기가 값을 이미 봤다(없으면 왼쪽·원본). 캡션은 태그를 떼고 공백을 줄인 서식 없는 글자 {@link #CAPTION_MAX}자까지, 비면 빼낸다.
     * 이미지 하나를 감싼 모양이 아닌 figure·figcaption(이미지가 정화로 사라졌거나 다른 곳에서 붙여 넣은 것)은 태그만 벗기고 글자는 남긴다.
     * 이미지가 여럿이면 사진 모음 — {@code data-gallery} 가 맞을 때만 {@code <figure data-gallery="…">이미지들<figcaption>} 으로 남기고(정렬·크기는 버린다, 사진은 {@link #GALLERY_MAX}장까지·넘는 사진은 뒤에 하나씩),
     * 없으면 사진만 남긴다. 캡션 모양 {@code data-caption} 은 캡션이 있을 때만 남긴다(없으면 카드).
     * 공동구매 상품 설명({@code GroupBuyDescriptionHtml})도 정화한 뒤 이것을 부른다.
     *
     * @param safeHtml 정화기를 거친 HTML(정화기가 내보내는 모양 — 속성 값의 따옴표·꺾쇠는 모두 이스케이프돼 있다)
     */
    public static String figures(String safeHtml) {
        if (safeHtml == null || !safeHtml.contains("<fig")) {
            return safeHtml;
        }
        StringBuilder out = new StringBuilder(safeHtml.length());
        Matcher m = FIGURE_BLOCK.matcher(safeHtml);
        int last = 0;
        while (m.find()) {
            out.append(FIGURE_TAG.matcher(safeHtml.substring(last, m.start())).replaceAll(""));
            String attrs = m.group(1);
            List<String> imgs = new ArrayList<>();
            Matcher img = IMG_TAG.matcher(m.group(2));
            while (img.find()) {
                imgs.add(img.group());
            }
            String caption = m.group(3) == null ? "" : captionText(m.group(3));
            Matcher gallery = GALLERY_ATTR.matcher(attrs);
            if (imgs.size() > 1 && !gallery.find()) {
                // 사진 모음 표시가 없는 여러 장 묶음(다른 곳에서 붙여 넣은 것·모음을 받지 않는 정화) — 사진만 남긴다
                imgs.forEach(out::append);
                last = m.end();
                continue;
            }
            out.append("<figure");
            if (imgs.size() > 1) {
                out.append(" data-gallery=\"").append(gallery.group(1)).append('"');
            } else {
                Matcher align = ALIGN_ATTR.matcher(attrs);
                if (align.find()) {
                    out.append(" data-align=\"").append(align.group(1)).append('"');
                }
                Matcher width = WIDTH_ATTR.matcher(attrs);
                if (width.find()) {
                    out.append(" data-width=\"").append(width.group(1)).append('"');
                }
            }
            Matcher style = CAPTION_STYLE_ATTR.matcher(attrs);
            if (!caption.isEmpty() && style.find()) {
                out.append(" data-caption=\"").append(style.group(1)).append('"');
            }
            out.append('>');
            imgs.stream().limit(GALLERY_MAX).forEach(out::append);
            if (!caption.isEmpty()) {
                out.append("<figcaption>").append(HtmlUtils.htmlEscape(caption)).append("</figcaption>");
            }
            out.append("</figure>");
            // 상한을 넘는 사진은 모음 뒤에 하나씩 둔다
            imgs.stream().skip(GALLERY_MAX).forEach(out::append);
            last = m.end();
        }
        out.append(FIGURE_TAG.matcher(safeHtml.substring(last)).replaceAll(""));
        return out.toString();
    }

    /** 캡션 HTML → 서식 없는 글자(태그를 떼고 엔티티를 풀고 공백을 하나로, 최대 {@link #CAPTION_MAX}자) */
    private static String captionText(String html) {
        String text = HtmlUtils.htmlUnescape(TAG.matcher(html).replaceAll(" ")).replace(' ', ' ').replace("\u0000", "");
        return limit(text.replaceAll("\\s+", " ").strip());
    }

    /** 앞에서부터 {@link #CAPTION_MAX} 코드 포인트까지 */
    private static String limit(String text) {
        return limit(text, CAPTION_MAX);
    }

    /** 앞에서부터 {@code max} 코드 포인트까지 */
    private static String limit(String text, int max) {
        if (text.codePointCount(0, text.length()) <= max) {
            return text;
        }
        return text.substring(0, text.offsetByCodePoints(0, max)).strip();
    }

    /**
     * 태그 밖의 글자에만 {@code mask} 를 건다(금지어 가림) — 태그·속성은 건드리지 않는다. 바뀐 조각만 엔티티를 풀어 가린 뒤 다시 이스케이프한다.
     */
    public static String maskText(String safeHtml, UnaryOperator<String> mask) {
        StringBuilder out = new StringBuilder(safeHtml.length());
        Matcher m = TAG.matcher(safeHtml);
        int last = 0;
        while (m.find()) {
            out.append(maskSegment(safeHtml.substring(last, m.start()), mask));
            out.append(m.group());
            last = m.end();
        }
        out.append(maskSegment(safeHtml.substring(last), mask));
        return out.toString();
    }

    private static String maskSegment(String segment, UnaryOperator<String> mask) {
        if (segment.isEmpty()) {
            return segment;
        }
        String text = HtmlUtils.htmlUnescape(segment);
        String masked = mask.apply(text);
        return masked.equals(text) ? segment : HtmlUtils.htmlEscape(masked);
    }

    private static int count(Pattern pattern, String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        Matcher m = pattern.matcher(text);
        int n = 0;
        while (m.find()) {
            n++;
        }
        return n;
    }

    // ── 정화 규칙 ─────────────────────────────────────────────────────────

    /** 링크는 늘 새 탭으로 연다(주소가 남은 링크만) — rel 은 정화기가 붙인다 */
    private static ElementPolicy newTab() {
        return (elementName, attributes) -> {
            boolean href = false;
            for (int i = 0; i + 1 < attributes.size(); i += 2) {
                if ("href".equals(attributes.get(i))) {
                    href = true;
                }
            }
            if (href) {
                attributes.add("target");
                attributes.add("_blank");
            }
            return elementName;
        };
    }

    /**
     * 이미지 표식 — {@code data-image-id} 가 숫자일 때만 남기고, 속성을 {@code data-image-id}·{@code alt} 차례로 다시 쓴다.
     * 대체 텍스트는 공백을 하나로 줄여 {@link #CAPTION_MAX}자까지, 비면 뺀다(주소·크기 같은 다른 속성은 이미 정화기가 버렸다).
     */
    private static ElementPolicy imageMarker() {
        return (elementName, attributes) -> {
            String id = null;
            String alt = null;
            for (int i = 0; i + 1 < attributes.size(); i += 2) {
                String name = attributes.get(i).toLowerCase(Locale.ROOT);
                if ("data-image-id".equals(name) && DIGITS.matcher(attributes.get(i + 1)).matches()) {
                    id = attributes.get(i + 1);
                } else if ("alt".equals(name)) {
                    alt = limit(attributes.get(i + 1).replace("\u0000", "").replaceAll("\\s+", " ").strip());
                }
            }
            attributes.clear();
            if (id == null) {
                return null;
            }
            attributes.add("data-image-id");
            attributes.add(id);
            if (alt != null && !alt.isEmpty()) {
                attributes.add("alt");
                attributes.add(alt);
            }
            return elementName;
        };
    }

    /**
     * 표식 div — 영상 속성 중 하나라도 있고 값이 형식에 맞으면 요소를 남긴다(속성은 그대로 — {@link #blockMarker} 가 하나를 고른다).
     * 아니고 {@code data-link-card} 가 있으면 링크 카드 칸을 검사해({@link #cleanLinkCard}) 속성을 다시 쓰고, 주소가 틀리면 요소를 버린다(글자는 남는다).
     */
    private static ElementPolicy markerDiv(Map<String, Pattern> videoPatterns) {
        return (elementName, attributes) -> {
            boolean linkCard = false;
            Map<String, String> card = new HashMap<>();
            for (int i = 0; i + 1 < attributes.size(); i += 2) {
                String name = attributes.get(i).toLowerCase(Locale.ROOT);
                Pattern pattern = videoPatterns.get(name);
                if (pattern != null && pattern.matcher(attributes.get(i + 1)).matches()) {
                    return elementName;
                }
                if ("data-link-card".equals(name)) {
                    linkCard = true;
                } else if (LINK_CARD_FIELDS.contains(name)) {
                    card.putIfAbsent(name, attributes.get(i + 1));
                }
            }
            Map<String, String> clean = linkCard ? cleanLinkCard(card) : null;
            attributes.clear();
            if (clean == null) {
                return null;
            }
            attributes.add("data-link-card");
            attributes.add("1"); // 빈 값 대신 — 저장 모양(data-link-card="")은 blockMarker 가 다시 쓴다
            for (String field : LINK_CARD_FIELDS) {
                if (clean.containsKey(field)) {
                    attributes.add(field);
                    attributes.add(clean.get(field));
                }
            }
            return elementName;
        };
    }

    /**
     * span 을 받는다 — 로보티콘 크기({@code data-emoticon-size}, 모든 수준)와 {@code colors} 면 글자색·배경색({@code style}, 고급만). span 하나에 한 정책만 걸어야 해서
     * (정책 둘을 걸면 차례로 돌아 앞의 것이 지운 속성을 뒤의 것이 못 본다) 한 곳에서 함께 다룬다.
     */
    private static HtmlPolicyBuilder span(HtmlPolicyBuilder builder, boolean colors) {
        HtmlPolicyBuilder b = builder
                .allowElements(span(colors), "span")
                .allowAttributes(EMOTICON_SIZE_ATTR).matching(EMOTICON_SIZE).onElements("span");
        return colors ? b.allowAttributes("style").onElements("span") : b;
    }

    /**
     * span 정책 — 로보티콘 크기는 정해진 값만, {@code colors} 면 팔레트 안의 글자색·배경색만 {@code color:…;background-color:…} 로 다시 쓴다.
     * 남는 것이 없으면 null(span 만 벗긴다).
     */
    private static ElementPolicy span(boolean colors) {
        return (elementName, attributes) -> {
            String size = null;
            for (int i = 0; i + 1 < attributes.size(); i += 2) {
                if (EMOTICON_SIZE_ATTR.equals(attributes.get(i)) && EMOTICON_SIZE.matcher(attributes.get(i + 1)).matches()) {
                    size = attributes.get(i + 1);
                }
            }
            String style = colors ? paletteStyle(attributes) : "";
            attributes.clear();
            if (!style.isEmpty()) {
                attributes.add("style");
                attributes.add(style);
            }
            if (size != null) {
                attributes.add(EMOTICON_SIZE_ATTR);
                attributes.add(size);
            }
            return attributes.isEmpty() ? null : elementName;
        };
    }

    /** 팔레트 안의 글자색·배경색만 {@code color:…;background-color:…} 로 — 없으면 빈 글자 */
    private static String paletteStyle(List<String> attributes) {
        Map<String, String> declared = declarations(attributes);
        StringBuilder style = new StringBuilder();
        String color = normalizeColor(declared.get("color"));
        if (color != null && TEXT_COLORS.contains(color)) {
            style.append("color:").append(color);
        }
        String background = normalizeColor(declared.get("background-color"));
        if (background != null && BACKGROUND_COLORS.contains(background)) {
            if (!style.isEmpty()) {
                style.append(';');
            }
            style.append("background-color:").append(background);
        }
        return style.toString();
    }

    /** 색 값을 소문자 {@code #rrggbb} 로 — 브라우저가 {@code rgb(r, g, b)} 로 바꿔 쓴 값도 받는다. 그 밖의 모양은 null */
    static String normalizeColor(String value) {
        if (value == null) {
            return null;
        }
        String v = value.strip().toLowerCase();
        if (HEX_COLOR.matcher(v).matches()) {
            return v;
        }
        Matcher m = RGB_COLOR.matcher(v);
        if (!m.matches()) {
            return null;
        }
        int r = Integer.parseInt(m.group(1));
        int g = Integer.parseInt(m.group(2));
        int b = Integer.parseInt(m.group(3));
        if (r > 255 || g > 255 || b > 255) {
            return null;
        }
        return String.format("#%02x%02x%02x", r, g, b);
    }

    /** 속성 목록의 {@code style} 값을 속성 → 값(소문자)으로 푼다. {@code !important} 가 붙은 값은 버린다 */
    private static Map<String, String> declarations(List<String> attributes) {
        Map<String, String> result = new HashMap<>();
        for (int i = 0; i + 1 < attributes.size(); i += 2) {
            if (!attributes.get(i).equalsIgnoreCase("style")) {
                continue;
            }
            for (String declaration : attributes.get(i + 1).split(";")) {
                int colon = declaration.indexOf(':');
                if (colon < 0) {
                    continue;
                }
                String property = declaration.substring(0, colon).strip().toLowerCase();
                String value = declaration.substring(colon + 1).strip().toLowerCase();
                if (!value.contains("!")) {
                    result.put(property, value);
                }
            }
        }
        return result;
    }
}
