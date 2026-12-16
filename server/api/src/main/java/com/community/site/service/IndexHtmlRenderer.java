package com.community.site.service;

import com.community.site.dto.PageSeo;
import com.community.site.dto.PostLinkPreview;
import com.community.site.dto.PublicSiteSnapshot;
import com.community.site.dto.RenderedIndex;
import com.community.site.dto.SearchVerificationCodes;
import com.community.site.dto.response.SiteIconResponse;
import com.community.site.dto.response.SiteInfoResponse;
import com.community.zconfiguration.StaticAssetUrls;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

/**
 * 화면(SPA)의 {@code index.html} <b>머리(head)를 사이트 설정으로 채운다</b>. 탭 아이콘·매니페스트 링크·링크 미리보기 메타(og·twitter)는 화면이 뜬 뒤 자바스크립트로 넣으면
 * 크롤러(카카오톡·페이스북·검색엔진)가 읽지 못하므로 서버가 처음부터 넣어 내린다.
 *
 * <ul>
 *   <li>빌드가 만든 {@code classpath:/static/index.html} 을 틀로 쓴다. 없으면(화면을 아직 빌드하지 않은 환경) {@link Optional#empty()} — 부르는 쪽이 그대로 지나가게 한다.</li>
 *   <li>틀 머리에 이미 있는 {@code <title>}·{@code description}·{@code og:*}·{@code twitter:*}·매니페스트 링크는 지우고 우리 것을 머리 앞({@code <meta charset>} 바로 뒤)에 넣는다.
 *       {@code <script>}·{@code <style>} 안은 건드리지 않는다. 아이콘 링크는 운영자가 아이콘을 올렸을 때만 틀의 것을 지우고 바꿔 넣는다(없으면 틀의 링크를 두고, 틀에도 없으면 기본 SVG 아이콘).</li>
 *   <li>올린 로고가 있으면 첫 로딩 스플래시용 {@code <meta name="irobit-site-logo">}(② 어두운 바탕용 칸이 있으면 {@code irobit-site-logo-dark} 도)를 넣는다(SVG 로고는 주소 대신 {@code inline}).</li>
 *   <li>이름·소개·주소는 모두 HTML 이스케이프한다(속성값 포함). 설정 행이 없으면(설치 전) 틀을 그대로 내린다.</li>
 *   <li>결과는 설정 사본({@link PublicSiteSnapshot})이 바뀔 때까지 캐시한다.</li>
 *   <li>검색 엔진 소유 확인 코드(V271 — 네이버·구글·빙)가 있으면 그 메타를 {@code </head>} 바로 앞에 넣는다(값이 있는 것만, 사본에 함께 캐시).</li>
 *   <li>구글 애드센스(V176)가 켜져 있으면 부르는 쪽이 {@link #withAdSense} 로 머리 끝에 메타·스크립트를 더한다(바탕 사본 지문 + 게시자 ID 로 캐시 — 설정은 요청마다 읽으므로 바꾸면 다음 요청부터).</li>
 * </ul>
 */
@Service
public class IndexHtmlRenderer {

    private static final Logger log = LoggerFactory.getLogger(IndexHtmlRenderer.class);

    private static final String INDEX = "static/index.html";
    private static final String MANIFEST_URL = "/manifest.webmanifest";
    private static final String TITLE_SEPARATOR = " — ";
    /** 관리자 미리보기 응답에만 넣는 관리자 origin 메타 이름(user-web {@code plugins/03.admin-preview.client.ts} 가 읽는다) */
    static final String ADMIN_ORIGIN_META = "irobit-admin-origin";
    /** 첫 로딩 스플래시가 읽는 로고 메타 이름(user-web {@code app/spa-loading-template.html}) · SVG 로고일 때의 값 */
    static final String SPLASH_LOGO_META = "irobit-site-logo";
    static final String SPLASH_LOGO_INLINE = "inline";
    /** 어두운 바탕용 로고 메타 — 올린 로고의 ② 칸, 로고가 없으면 기본 로고(밝은 바탕용은 {@link #SPLASH_LOGO_META}) */
    static final String SPLASH_LOGO_DARK_META = "irobit-site-logo-dark";
    /** 스플래시 기본 로고(올린 로고가 없을 때 — user-web {@code spa-loading-template.html} 의 기본 그림과 같은 주소) */
    static final String DEFAULT_SPLASH_LOGO_LIGHT = "/brand/irobit-logo-ko-light.svg";
    static final String DEFAULT_SPLASH_LOGO_DARK = "/brand/irobit-logo-ko-dark.svg";
    /** 첫 화면 데이터 스크립트 id(user-web {@code utils/util-boot-data.ts} 가 읽는다) */
    static final String BOOT_SCRIPT_ID = "irb-boot";

    private static final Pattern HEAD_OPEN = Pattern.compile("<head(?:\\s[^>]*)?>", Pattern.CASE_INSENSITIVE);
    private static final Pattern HEAD_CLOSE = Pattern.compile("</head\\s*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern SCRIPT_OR_STYLE = Pattern.compile("<(script|style)\\b[^>]*>.*?</\\1\\s*>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
    private static final Pattern CHARSET_META = Pattern.compile("<meta\\s+charset=[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern TITLE = Pattern.compile("<title[^>]*>.*?</title\\s*>\\s*", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
    private static final Pattern SEO_META = Pattern.compile(
            "<meta\\b[^>]*?\\b(?:name|property)=[\"']?(?:description|og:[^\"'\\s>]*|twitter:[^\"'\\s>]*)[\"']?(?=[\\s>/])[^>]*>\\s*", Pattern.CASE_INSENSITIVE);
    private static final Pattern MANIFEST_LINK = Pattern.compile("<link\\b[^>]*?\\brel=[\"']?manifest[\"']?(?=[\\s>/])[^>]*>\\s*", Pattern.CASE_INSENSITIVE);
    private static final Pattern ICON_LINK = Pattern.compile(
            "<link\\b[^>]*?\\brel=[\"']?(?:apple-touch-icon(?:-precomposed)?|shortcut icon|icon)[\"']?(?=[\\s>/])[^>]*>\\s*", Pattern.CASE_INSENSITIVE);

    /** {@link #fill} 이 넣은 제목·운영자 미리보기 그림 크기 칸({@link #withPost} 가 바꾸거나 뺀다) */
    private static final Pattern TITLE_TAG = Pattern.compile("<title>[^<]*</title>");
    /** 화면(SPA)이 붙는 자리 {@code <div id="__nuxt">} — 스플래시 {@code __nuxt-loader} 는 맞지 않는다. {@link #withPost} 가 글 본문을 이 안에 싣는다 */
    private static final Pattern APP_ROOT = Pattern.compile("<div\\b[^>]*?\\bid=\"__nuxt\"[^>]*>");
    private static final Pattern OG_IMAGE_SIZE =Pattern.compile("<meta property=\"og:image:(?:width|height)\" content=\"[^\"]*\">\\n?");

    /** 구글 애드센스 사이트 확인 메타 이름 · 스크립트 주소(V176 — 구글이 정한 값) */
    static final String ADSENSE_ACCOUNT_META = "google-adsense-account";
    static final String ADSENSE_SCRIPT = "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js";

    /** 검색 엔진 소유 확인 메타 이름(V271 — 각 검색 엔진이 정한 값) */
    static final String NAVER_VERIFICATION_META = "naver-site-verification";
    static final String GOOGLE_VERIFICATION_META = "google-site-verification";
    static final String BING_VERIFICATION_META = "msvalidate.01";

    private volatile String template;
    private volatile Cached cached;
    private volatile AdSenseCached adsenseCached;

    /** 설정 사본에 맞게 머리를 채운 index.html. 화면 파일이 없으면 비어 있다 */
    public Optional<RenderedIndex> render(PublicSiteSnapshot snapshot) {
        String html = template();
        if (html == null) {
            return Optional.empty();
        }
        Cached current = cached;
        if (current != null && current.snapshotEtag.equals(snapshot.etag())) {
            return Optional.of(current.index);
        }
        byte[] body = fill(html, snapshot).getBytes(StandardCharsets.UTF_8);
        RenderedIndex index = new RenderedIndex(body, hash(body));
        cached = new Cached(snapshot.etag(), index);
        return Optional.of(index);
    }

    /**
     * 관리자 미리보기 응답 — 머리 맨 앞에 {@code <meta name="irobit-admin-origin" content="관리자 origin">} 을 더한 사본(지문도 새로). 공개 화면이 이 주소의 메시지만 받는다
     * (user-web {@code plugins/03.admin-preview.client.ts}). 머리가 없는 틀이면 그대로다.
     */
    public RenderedIndex withAdminOrigin(RenderedIndex index, String adminOrigin) {
        String html = new String(index.body(), StandardCharsets.UTF_8);
        Matcher open = HEAD_OPEN.matcher(html);
        if (!open.find()) {
            return index;
        }
        String meta = "\n<meta name=\"" + ADMIN_ORIGIN_META + "\" content=\"" + HtmlUtils.htmlEscape(adminOrigin) + "\">";
        byte[] body = (html.substring(0, open.end()) + meta + html.substring(open.end())).getBytes(StandardCharsets.UTF_8);
        return new RenderedIndex(body, hash(body));
    }

    /**
     * 구글 애드센스 머리(V176, docs/features/adsense-contract.md) — {@code </head>} 바로 앞에 {@code <meta name="google-adsense-account">} 와 {@code adsbygoogle.js}
     * 스크립트({@code async}·{@code crossorigin="anonymous"})를 더한 사본(지문도 새로). 공개 화면 응답에만 쓴다(관리자 미리보기에는 쓰지 않는다 — {@code SitePageHandler}).
     * 게시자 ID 는 관리자 서버가 형식을 검사한 값이지만 다른 칸처럼 HTML 이스케이프한다. 같은 틀 지문·같은 게시자 ID 면 만들어 둔 사본을 다시 쓴다. 머리가 없는 틀이면 그대로다.
     */
    public RenderedIndex withAdSense(RenderedIndex index, String client) {
        AdSenseCached current = adsenseCached;
        if (current != null && current.baseEtag.equals(index.etag()) && current.client.equals(client)) {
            return current.index;
        }
        String html = new String(index.body(), StandardCharsets.UTF_8);
        Matcher open = HEAD_OPEN.matcher(html);
        Matcher close = HEAD_CLOSE.matcher(html);
        if (!open.find() || !close.find(open.end())) {
            return index;
        }
        String c = esc(client);
        String tags = "<meta name=\"" + ADSENSE_ACCOUNT_META + "\" content=\"" + c + "\">\n"
                + "<script async src=\"" + ADSENSE_SCRIPT + "?client=" + c + "\" crossorigin=\"anonymous\"></script>\n";
        byte[] body = (html.substring(0, close.start()) + tags + html.substring(close.start())).getBytes(StandardCharsets.UTF_8);
        RenderedIndex withAds = new RenderedIndex(body, hash(body));
        adsenseCached = new AdSenseCached(index.etag(), client, withAds);
        return withAds;
    }

    /**
     * 첫 화면 데이터({@code BootPreloadRenderer} — 화면이 처음 부르는 API 응답들)를 {@code </head>} 바로 앞에 {@code <script id="irb-boot" type="application/json">} 으로 더한 사본(지문도 새로).
     * JSON 안의 {@code <} 는 {@code <} 로 바꿔 {@code </script>} 로 끊기지 않게 한다(JSON 에서 {@code <} 는 문자열 안에만 나온다). 머리가 없는 틀이면 그대로다.
     */
    public RenderedIndex withBoot(RenderedIndex index, String bootJson) {
        String html = new String(index.body(), StandardCharsets.UTF_8);
        Matcher close = HEAD_CLOSE.matcher(html);
        if (!close.find()) {
            return index;
        }
        String tag = "<script id=\"" + BOOT_SCRIPT_ID + "\" type=\"application/json\">" + bootJson.replace("<", "\\u003c") + "</script>\n";
        byte[] body = (html.substring(0, close.start()) + tag + html.substring(close.start())).getBytes(StandardCharsets.UTF_8);
        return new RenderedIndex(body, hash(body));
    }

    /**
     * 글 공유 미리보기({@link PostLinkPreview} — {@code /posts/{id}}) — 머리를 채운 사본에서 제목·설명·og·twitter 칸을 글의 것으로 바꾼 사본(지문도 새로).
     * 제목은 「글 제목 — 사이트 이름」, {@code og:type} 은 {@code article}. 설명이 비면 사이트 소개를, 그림이 없으면 사이트 미리보기 그림을 그대로 둔다(글 그림이면 운영자 그림의 크기 칸은 뺀다).
     * 대표 주소가 있으면 {@code </head>} 바로 앞에 {@code <link rel="canonical">} 을 더한다(docs/features/sitemap-contract.md).
     * 화면 자리({@code <div id="__nuxt">}) 안에는 글 제목·본문 글자를 싣는다 — 자바스크립트를 잘 돌리지 않는 검색로봇(네이버 Yeti)이 내용을 읽게(사이트맵 2단계).
     * 모두 {@link #fill} 이 넣은 꼴({@code <meta property="og:title" content="…">})을 바꾸므로 머리를 채우지 않은 틀(설치 전)이면 그대로다.
     */
    public RenderedIndex withPost(RenderedIndex index, PostLinkPreview post, PublicSiteSnapshot snapshot) {
        String name = snapshot.info().siteName();
        if (name == null) {
            return index;
        }
        String html = new String(index.body(), StandardCharsets.UTF_8);
        String title = post.title() + TITLE_SEPARATOR + name;
        html = TITLE_TAG.matcher(html).replaceFirst(Matcher.quoteReplacement("<title>" + esc(title) + "</title>"));
        html = replaceMeta(html, "property", "og:type", "article");
        html = replaceMeta(html, "property", "og:title", title);
        html = replaceMeta(html, "name", "twitter:title", title);
        if (post.description() != null && !post.description().isBlank()) {
            html = replaceMeta(html, "name", "description", post.description());
            html = replaceMeta(html, "property", "og:description", post.description());
            html = replaceMeta(html, "name", "twitter:description", post.description());
        }
        if (post.imageUrl() != null) {
            html = replaceMeta(html, "property", "og:image", post.imageUrl());
            html = replaceMeta(html, "name", "twitter:image", post.imageUrl());
            html = OG_IMAGE_SIZE.matcher(html).replaceAll("");
        }
        Matcher close = HEAD_CLOSE.matcher(html);
        if (post.canonicalUrl() != null && close.find()) {
            html = html.substring(0, close.start()) + link("canonical", null, null, post.canonicalUrl()) + html.substring(close.start());
        }
        Matcher root = APP_ROOT.matcher(html);
        if (root.find()) {
            html = html.substring(0, root.end()) + article(post) + html.substring(root.end());
        }
        byte[] body = html.getBytes(StandardCharsets.UTF_8);
        return new RenderedIndex(body, hash(body));
    }

    /**
     * 홈·게시판 목록 칸({@link PageSeo} — sitemap-contract 「첫 HTML 의 홈·게시판」) — 제목·설명(있을 때만)과 og·twitter 칸을 바꾸고, 대표 주소를 더하고,
     * 화면 자리에 {@code <main><h1>…</h1><p>…</p><nav>게시판 링크</nav><ul>글 링크</ul></main>} 을 싣는다(모두 이스케이프한 글자).
     * Vue 가 화면을 붙일 때 화면 자리를 비우므로 사람이 보는 화면은 그대로다. 머리를 채우지 않은 틀(설치 전)이면 그대로다.
     */
    public RenderedIndex withPage(RenderedIndex index, PageSeo page) {
        String html = new String(index.body(), StandardCharsets.UTF_8);
        if (page.title() != null && !page.title().isBlank()) {
            html = TITLE_TAG.matcher(html).replaceFirst(Matcher.quoteReplacement("<title>" + esc(page.title()) + "</title>"));
            html = replaceMeta(html, "property", "og:title", page.title());
            html = replaceMeta(html, "name", "twitter:title", page.title());
        }
        if (page.description() != null && !page.description().isBlank()) {
            html = replaceMeta(html, "name", "description", page.description());
            html = replaceMeta(html, "property", "og:description", page.description());
            html = replaceMeta(html, "name", "twitter:description", page.description());
        }
        Matcher close = HEAD_CLOSE.matcher(html);
        if (page.canonicalUrl() != null && close.find()) {
            html = html.substring(0, close.start()) + link("canonical", null, null, page.canonicalUrl()) + html.substring(close.start());
        }
        Matcher root = APP_ROOT.matcher(html);
        if (root.find()) {
            html = html.substring(0, root.end()) + main(page) + html.substring(root.end());
        }
        byte[] body = html.getBytes(StandardCharsets.UTF_8);
        return new RenderedIndex(body, hash(body));
    }

    /** 화면 자리에 싣는 홈·게시판 — 제목·소개·게시판 링크·글 링크(모두 이스케이프) */
    private static String main(PageSeo page) {
        StringBuilder b = new StringBuilder("<main><h1>").append(esc(page.heading())).append("</h1>");
        if (page.intro() != null && !page.intro().isBlank()) {
            b.append("<p>").append(esc(page.intro().strip())).append("</p>");
        }
        if (!page.nav().isEmpty()) {
            b.append("<nav>").append(list(page.nav())).append("</nav>");
        }
        if (!page.links().isEmpty()) {
            b.append(list(page.links()));
        }
        return b.append("</main>").toString();
    }

    private static String list(List<PageSeo.Link> links) {
        StringBuilder b = new StringBuilder("<ul>");
        links.forEach(l -> b.append("<li><a href=\"").append(esc(l.href())).append("\">").append(esc(l.text())).append("</a></li>"));
        return b.append("</ul>").toString();
    }

    /**
     * 화면 자리에 싣는 글 — {@code <article><h1>제목</h1><p>줄</p>…</article>}. 모두 이스케이프한 글자뿐이다(본문 HTML 을 그대로 싣지 않는다).
     * Vue 가 화면을 붙일 때 {@code #__nuxt} 안을 비우므로 사람에게는 화면이 뜨기 전 스플래시 뒤에만 잠깐 있다.
     */
    private static String article(PostLinkPreview post) {
        StringBuilder b = new StringBuilder("<article><h1>").append(esc(post.title())).append("</h1>");
        if (post.body() != null) {
            for (String line : post.body().split("\n")) {
                if (!line.isBlank()) {
                    b.append("<p>").append(esc(line.strip())).append("</p>");
                }
            }
        }
        return b.append("</article>").toString();
    }

    private static String replaceMeta(String html, String attribute, String key, String content) {
        Pattern tag = Pattern.compile("<meta " + attribute + "=\"" + Pattern.quote(key) + "\" content=\"[^\"]*\">");
        return tag.matcher(html).replaceFirst(Matcher.quoteReplacement("<meta " + attribute + "=\"" + key + "\" content=\"" + esc(content) + "\">"));
    }

    /** 틀은 jar 안 파일이라 한 번 읽으면 된다. 없으면 기억하지 않고 다음 요청에 다시 본다(빌드 직후의 개발 환경) */
    private String template() {
        String loaded = template;
        if (loaded != null) {
            return loaded;
        }
        ClassPathResource resource = new ClassPathResource(INDEX);
        if (!resource.exists()) {
            return null;
        }
        try (InputStream in = resource.getInputStream()) {
            loaded = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            log.warn("화면 index.html 을 읽지 못했다: {}", e.toString());
            return null;
        }
        template = loaded;
        return loaded;
    }

    static String fill(String html, PublicSiteSnapshot snapshot) { // 시험(IndexHtmlRendererPostTest)이 틀 없이 부른다
        SiteInfoResponse info = snapshot.info();
        Matcher open = HEAD_OPEN.matcher(html);
        Matcher close = HEAD_CLOSE.matcher(html);
        if (info.siteName() == null || !open.find() || !close.find(open.end())) {
            return html; // 설정 행이 없거나(설치 전) 머리가 없는 틀 — 채울 것도 자리도 없다
        }
        String head = html.substring(open.end(), close.start());
        boolean customIcon = info.icon() != null;
        boolean templateHasIcon = ICON_LINK.matcher(head).find();

        String cleaned = removeOutsideScripts(head, customIcon);
        String block = block(snapshot, customIcon || templateHasIcon);
        int at = 0;
        Matcher charset = CHARSET_META.matcher(cleaned);
        if (charset.find()) {
            at = charset.end();
        }
        return html.substring(0, open.end()) + cleaned.substring(0, at) + "\n" + block + cleaned.substring(at) + searchVerification(snapshot.searchVerification())
                + html.substring(close.start());
    }

    /**
     * 검색 엔진 소유 확인 메타(V271 — 관리자 설정 > 일반 「검색 엔진 등록」) — 값이 있는 것만 {@code </head>} 바로 앞에. 값은 관리자 서버가 검사했지만 다른 칸처럼 이스케이프한다.
     * 머리 사본({@link #render})에 들어 사본 지문으로 함께 캐시된다(코드도 지문에 든다 — {@code PublicSiteService}).
     */
    private static String searchVerification(SearchVerificationCodes codes) {
        StringBuilder b = new StringBuilder();
        if (codes.naver() != null) {
            b.append(meta("name", NAVER_VERIFICATION_META, codes.naver()));
        }
        if (codes.google() != null) {
            b.append(meta("name", GOOGLE_VERIFICATION_META, codes.google()));
        }
        if (codes.bing() != null) {
            b.append(meta("name", BING_VERIFICATION_META, codes.bing()));
        }
        return b.toString();
    }

    /** {@code <script>}·{@code <style>} 는 그대로 두고 그 밖의 곳에서 우리가 다시 넣을 태그를 지운다 */
    private static String removeOutsideScripts(String head, boolean removeIcons) {
        StringBuilder out = new StringBuilder(head.length());
        Matcher blocks = SCRIPT_OR_STYLE.matcher(head);
        int last = 0;
        while (blocks.find()) {
            out.append(removeTags(head.substring(last, blocks.start()), removeIcons)).append(blocks.group());
            last = blocks.end();
        }
        out.append(removeTags(head.substring(last), removeIcons));
        return out.toString();
    }

    private static String removeTags(String part, boolean removeIcons) {
        String result = MANIFEST_LINK.matcher(SEO_META.matcher(TITLE.matcher(part).replaceAll("")).replaceAll("")).replaceAll("");
        return removeIcons ? ICON_LINK.matcher(result).replaceAll("") : result;
    }

    private static String block(PublicSiteSnapshot snapshot, boolean keepsIcon) {
        SiteInfoResponse info = snapshot.info();
        String name = info.siteName();
        String tagline = info.tagline();
        String title = tagline == null ? name : name + TITLE_SEPARATOR + tagline;
        String description = tagline == null ? name : tagline;

        StringBuilder b = new StringBuilder();
        SiteIconResponse icon = info.icon();
        if (icon != null) {
            b.append(link("icon", "image/png", "32x32", icon.favicon32()));
            b.append(link("icon", "image/png", "48x48", icon.favicon48()));
            b.append(link("apple-touch-icon", null, "180x180", icon.appleTouch()));
        } else if (!keepsIcon) {
            b.append(link("icon", "image/svg+xml", "any", SiteMediaKeys.DEFAULT_ICON_URL));
        }
        b.append(link("manifest", null, null, MANIFEST_URL));
        b.append("<title>").append(esc(title)).append("</title>\n");
        b.append(meta("name", "description", description));
        b.append(meta("property", "og:type", "website"));
        b.append(meta("property", "og:site_name", name));
        b.append(meta("property", "og:title", title));
        b.append(meta("property", "og:description", description));
        b.append(meta("property", "og:image", info.ogImageUrl()));
        if (snapshot.ogCustom()) {
            b.append(meta("property", "og:image:width", String.valueOf(SiteMediaKeys.OG_WIDTH)));
            b.append(meta("property", "og:image:height", String.valueOf(SiteMediaKeys.OG_HEIGHT)));
        }
        b.append(meta("name", "twitter:card", "summary_large_image"));
        b.append(meta("name", "twitter:title", title));
        b.append(meta("name", "twitter:description", description));
        b.append(meta("name", "twitter:image", info.ogImageUrl()));
        // 첫 로딩 스플래시(user-web `spa-loading-template.html`)가 JS 전에 읽는 로고 — 올린 로고가 그림 파일이면 그 주소,
        // SVG 로고(data URI, 최대 약 133KB)면 "inline"(머리를 키우지 않는다 — 스플래시는 아이콘·이름으로 대신한다).
        // 올린 로고에 ② 한글·어두운 바탕용 칸이 있으면 어두운 바탕용 메타도 넣는다(비면 ① 을 쓰는 화면 규칙 `UtilSiteLogo` 와 같게 넣지 않는다).
        // 로고가 없으면 기본 로고(밝은 바탕용 · 어두운 바탕용)를 내용 해시 붙은 주소로 — 미리 받기와 같은 주소라 한 번만 받는다
        String light;
        String dark;
        if (info.logoUrl() != null) {
            light = info.logoUrl();
            dark = info.logos() == null ? null : info.logos().koDark();
        } else {
            light = StaticAssetUrls.of(DEFAULT_SPLASH_LOGO_LIGHT);
            dark = StaticAssetUrls.of(DEFAULT_SPLASH_LOGO_DARK);
        }
        b.append(meta("name", SPLASH_LOGO_META, splashLogoValue(light)));
        if (dark != null) b.append(meta("name", SPLASH_LOGO_DARK_META, splashLogoValue(dark)));
        b.append(splashLogoPreload(light, dark));
        return b.toString();
    }

    private static String splashLogoValue(String url) {
        return url.startsWith("data:") ? SPLASH_LOGO_INLINE : url;
    }

    /**
     * 스플래시 로고 미리 받기 — 스플래시 스크립트가 돌기 전에 HTML 과 함께 받기 시작한다(예전에는 스크립트가 그림을 만든 뒤에야 받아 로고 자리가 비어 보였다, 사용자 2026-11-14).
     * 어두운 바탕용이 없으면 밝은 바탕용 하나. 둘이면(기본 로고, 또는 ② 칸까지 올린 로고) 화면 바탕에 맞춰 — 스플래시의 다크 판정(자동이면 휴대폰 폭은 라이트, 그 밖은 기기 설정)과 같은 미디어 조건.
     * 이 브라우저에 저장한 보기 설정(다크·라이트 직접 고름)은 서버가 모르므로 그때는 미리 받은 쪽을 쓰지 않을 수 있다(스플래시가 다시 받는다). SVG 로고(inline)는 아이콘을 쓰므로 받지 않는다.
     */
    private static String splashLogoPreload(String light, String dark) {
        if (dark == null) {
            return preloadImageUnlessInline(light, null);
        }
        return preloadImageUnlessInline(light, "(prefers-color-scheme: light), (max-width: 767.98px)")
                + preloadImageUnlessInline(dark, "(prefers-color-scheme: dark) and (min-width: 768px)");
    }

    private static String preloadImageUnlessInline(String href, String media) {
        return href.startsWith("data:") ? "" : preloadImage(href, media);
    }

    private static String preloadImage(String href, String media) {
        return "<link rel=\"preload\" as=\"image\" href=\"" + esc(href) + "\"" + (media == null ? "" : " media=\"" + media + "\"") + ">\n";
    }

    private static String link(String rel, String type, String sizes, String href) {
        return "<link rel=\"" + rel + "\"" + (type == null ? "" : " type=\"" + type + "\"") + (sizes == null ? "" : " sizes=\"" + sizes + "\"")
                + " href=\"" + esc(href) + "\">\n";
    }

    private static String meta(String attribute, String key, String content) {
        return "<meta " + attribute + "=\"" + key + "\" content=\"" + esc(content) + "\">\n";
    }

    /** {@code & < > " '} 를 이스케이프한다(한글 같은 글자는 그대로) — 속성값에도 안전하다 */
    private static String esc(String value) {
        return HtmlUtils.htmlEscape(value == null ? "" : value, "UTF-8");
    }

    private static String hash(byte[] body) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body), 0, 16);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private record Cached(String snapshotEtag, RenderedIndex index) {
    }

    /** 애드센스 머리를 더한 사본 — 바탕 사본의 지문·게시자 ID 가 같을 때만 다시 쓴다 */
    private record AdSenseCached(String baseEtag, String client, RenderedIndex index) {
    }
}
