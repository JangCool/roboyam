package com.community.hotdeal.service;

import com.community.board.service.ContentRules;
import com.community.hotdeal.entity.HotdealUrlDraftEntity;
import com.community.hotdeal.og.DealOgImageEncoder;
import com.community.hotdeal.og.DealOgImageStore;
import com.community.hotdeal.og.DealPageFetcher;
import com.community.hotdeal.og.DealPageFetcher.Outcome;
import com.community.hotdeal.og.DealPageFetcher.ProductPage;
import com.community.hotdeal.service.DealLinkJudge.ChainVerdict;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 주소로 핫딜 쓰기 — 주소 한 줄을 읽는다(hotdeal-url-draft-contract 「필드·검증」). 관리자 서버의 만드는 일({@link HotdealUrlDraftWorker})이 트랜잭션 밖에서 부른다.
 *
 * <ol>
 *   <li><b>링크 판정</b>(지금 핫딜 링크 규칙 그대로 — {@link DealRuleBook}): 처음 호스트가 차단이면 가져오지 않고 실패. 가져온 뒤 리디렉션 체인의 모든 호스트를 다시 판정 —
 *       단축 주소 차단이면 {@code SHORTENER_BLOCKED}, 그 밖의 차단이면 {@code BLOCKED_DOMAIN}. 제휴(AFFILIATE) 판정은 그대로 초안에 남긴다.</li>
 *   <li><b>페이지 읽기</b>: 회원 핫딜과 같은 안전한 클라이언트({@link DealPageFetcher#fetchProductPage} — 사설망 거절 · 리디렉션 3회 · 6초)로 OG(제목·그림)와 가격(메타·JSON-LD)을 읽는다.
 *       연결·시간 초과·4xx·5xx·막힌 주소면 {@code FETCH_FAILED}. HTML 이 아니거나 제목·그림·상품 표시가 하나도 없으면 {@code NOT_PRODUCT}. 가격을 못 읽으면 비운다(실패 아님).</li>
 *   <li><b>그림</b>: 같은 클라이언트로 받아 기존 OG 사본 규칙({@link DealOgImageEncoder} → {@link DealOgImageStore}, 우리 서버 사본 — 외부 직접 링크 금지)으로 저장. 실패하면 그림 없음.</li>
 *   <li><b>몰 이름</b>: 링크 규칙의 쇼핑몰 이름 → OG {@code og:site_name} → 판매처 호스트.</li>
 * </ol>
 * 핫딜 설정의 「상품 이미지 가져오기」({@code ogFetchEnabled})는 회원 link-check 의 스위치라 여기서는 보지 않는다 — 운영자가 직접 붙인 주소를 읽는 화면이다.
 */
@Component
public class HotdealUrlDraftReader {

    private static final Logger log = LoggerFactory.getLogger(HotdealUrlDraftReader.class);

    private final DealPageFetcher fetcher;
    private final DealRuleBook rules;
    private final DealOgImageEncoder encoder;
    private final DealOgImageStore images;

    public HotdealUrlDraftReader(DealPageFetcher fetcher, DealRuleBook rules, DealOgImageEncoder encoder, DealOgImageStore images) {
        this.fetcher = fetcher;
        this.rules = rules;
        this.encoder = encoder;
        this.images = images;
    }

    /**
     * 읽은 결과 — {@code failureCode} 가 있으면 실패(알게 된 링크만 든다).
     *
     * @param price 페이지에서 읽은 가격(원, 못 읽었으면 null)
     */
    public record Read(String failureCode, String productHost, String finalHost, List<String> hosts, boolean affiliate, String title, String storeName, Long price,
                       Long ogImageId, String imageUrl) {

        public boolean failed() {
            return failureCode != null;
        }
    }

    public Read read(String url, Instant now) {
        String host = DealHosts.hostOf(url);
        if (host == null) {
            return failed(HotdealUrlDraftEntity.FETCH_FAILED, null, null, List.of(), false);
        }
        ChainVerdict first = rules.judge(List.of(host));
        if (first.blocked()) {
            return failed(blockedCode(first), host, null, List.of(host), false); // 처음 호스트가 차단 — 가져오지 않는다
        }
        ProductPage product = fetcher.fetchProductPage(url);
        DealPageFetcher.Page page = product.page();
        List<String> chain = page.hosts().isEmpty() ? List.of(host) : List.copyOf(page.hosts());
        List<String> hosts = withoutSignInTail(chain);
        ChainVerdict verdict = rules.judge(hosts);
        if (verdict.blocked()) {
            return failed(blockedCode(verdict), verdict.host(), verdict.finalHost(), hosts, false);
        }
        if (hosts.size() < chain.size()) {
            // 로그인 화면으로 돌려보냄(네이버 스마트스토어 등) — 읽은 것은 로그인 페이지라 상품이 아니다 → 화면이 [페이지 소스] 탭을 안내한다
            return failed(HotdealUrlDraftEntity.FETCH_FAILED, verdict.host(), verdict.finalHost(), hosts, verdict.affiliate());
        }
        if (page.outcome() == Outcome.NOT_HTML) {
            return failed(HotdealUrlDraftEntity.NOT_PRODUCT, verdict.host(), verdict.finalHost(), hosts, verdict.affiliate());
        }
        if (page.outcome() != Outcome.OK || page.og() == null) {
            return failed(HotdealUrlDraftEntity.FETCH_FAILED, verdict.host(), verdict.finalHost(), hosts, verdict.affiliate());
        }
        DealPageFetcher.OgTags og = page.og();
        if (og.title() == null && og.imageUrl() == null && !product.meta().product()) {
            return failed(HotdealUrlDraftEntity.NOT_PRODUCT, verdict.host(), verdict.finalHost(), hosts, verdict.affiliate());
        }
        Long ogImageId = null;
        String imageUrl = null;
        if (og.imageUrl() != null) {
            DealOgImageStore.Saved saved = copyImage(og.imageUrl(), now);
            if (saved != null) {
                ogImageId = saved.id();
                imageUrl = saved.url();
            }
        }
        String storeHost = verdict.finalHost() != null ? verdict.finalHost() : verdict.host();
        String storeName = first(verdict.storeName(), og.siteName(), storeHost);
        return new Read(null, verdict.host(), verdict.finalHost(), hosts, verdict.affiliate(), cut(og.title(), ContentRules.TITLE_MAX), cut(storeName,
                DealFieldRules.STORE_NAME_MAX), product.meta().price(), ogImageId, imageUrl);
    }

    /**
     * 쿠팡 파트너스 HTML 코드 줄(hotdeal-url-draft-contract 「쿠팡 파트너스 HTML 코드 붙여넣기」) — 상품 페이지는 읽지 않는다(쿠팡은 서버 요청을 403 으로 막는다, 우회하지 않는다).
     *
     * <ol>
     *   <li><b>링크 판정</b>: {@link #read} 와 같은 규칙. 체인은 본문 없이 리디렉션만 따라가({@link DealPageFetcher#fetchPage} {@code readHead=false} — 같은 주소 검사·3회·6초)
     *       얻는다. 처음 호스트·체인에 차단이 있으면 실패. <b>마지막 페이지가 4xx·5xx·HTML 아님·연결 실패여도 실패가 아니다</b> — 회원 핫딜 글 저장의 재판정과 같이 따라간
     *       호스트만 본다(게시 때 이 체인을 다시 판정한다).</li>
     *   <li><b>그림</b>: 코드의 {@code img src} 를 같은 안전한 가져오기 + OG 사본 규칙으로 복사. 실패하면 그림 없음(초안은 그대로).</li>
     *   <li><b>제목</b>: 코드의 상품 이름(다듬어 자름) · <b>몰 이름</b>: 링크 규칙의 쇼핑몰 이름 → 판매처 호스트 · <b>가격</b>: 여기서는 비움 — 「페이지 소스로 만들기」 줄의
     *       딜가·정상가·재고는 만드는 일({@code HotdealUrlDraftWorker})이 코드 줄 원본 값에서 채운다(없으면 운영자가 넣는다).</li>
     * </ol>
     */
    public Read readSnippet(String url, String title, String imageSourceUrl, Instant now) {
        Read link = judgeLink(url);
        if (link.failed()) {
            return link;
        }
        Long ogImageId = null;
        String imageUrl = null;
        if (imageSourceUrl != null) {
            DealOgImageStore.Saved saved = copyImage(imageSourceUrl, now);
            if (saved != null) {
                ogImageId = saved.id();
                imageUrl = saved.url();
            }
        }
        return new Read(null, link.productHost(), link.finalHost(), link.hosts(), link.affiliate(), cut(title, ContentRules.TITLE_MAX), link.storeName(), null,
                ogImageId, imageUrl);
    }

    /**
     * 링크만 판정 — {@link #readSnippet} 의 1단계(본문 없이 리디렉션만 따라간 체인, 로그인 화면 꼬리 뗌, 차단이면 실패). 페이지·그림은 읽지 않는다.
     * 성공이면 호스트·체인·제휴와 몰 이름(링크 규칙의 쇼핑몰 이름 → 판매처 호스트)만 든다. 초안 서랍의 「링크 바꾸기」도 이것을 쓴다.
     */
    public Read judgeLink(String url) {
        String host = DealHosts.hostOf(url);
        if (host == null) {
            return failed(HotdealUrlDraftEntity.FETCH_FAILED, null, null, List.of(), false);
        }
        ChainVerdict first = rules.judge(List.of(host));
        if (first.blocked()) {
            return failed(blockedCode(first), host, null, List.of(host), false);
        }
        DealPageFetcher.Page page = fetcher.fetchPage(url, false);
        // 로그인 화면으로 끝난 체인은 그 앞까지만(스마트스토어 주소가 nid.naver.com 로 끝나 몰 이름이 「nid.naver.com」 이 되던 것)
        List<String> hosts = withoutSignInTail(page.hosts().isEmpty() ? List.of(host) : List.copyOf(page.hosts()));
        ChainVerdict verdict = rules.judge(hosts);
        if (verdict.blocked()) {
            return failed(blockedCode(verdict), verdict.host(), verdict.finalHost(), hosts, false);
        }
        String storeHost = verdict.finalHost() != null ? verdict.finalHost() : verdict.host();
        return new Read(null, verdict.host(), verdict.finalHost(), hosts, verdict.affiliate(), null, cut(first(verdict.storeName(), storeHost),
                DealFieldRules.STORE_NAME_MAX), null, null, null);
    }

    /** 운영자가 올린 그림 — 같은 사본 규칙(가로 600px JPEG · 300KB). 만들 수 없는 그림이면 null */
    public DealOgImageStore.Saved saveUpload(byte[] data, Instant now) {
        DealOgImageEncoder.Encoded encoded = encoder.encode(data);
        return encoded == null ? null : images.save(encoded, null, null, now);
    }

    private DealOgImageStore.Saved copyImage(String imageUrl, Instant now) {
        DealPageFetcher.Image image = fetcher.fetchImage(imageUrl);
        if (image.outcome() != Outcome.OK || image.data() == null) {
            return null;
        }
        DealOgImageEncoder.Encoded encoded = encoder.encode(image.data());
        if (encoded == null) {
            return null;
        }
        try {
            return images.save(encoded, imageUrl, null, now);
        } catch (RuntimeException e) {
            log.warn("주소로 핫딜 쓰기 — 그림 사본을 저장하지 못했다 원인={}", e.getClass().getSimpleName());
            return null;
        }
    }

    private static String blockedCode(ChainVerdict v) {
        return v.shortener() ? HotdealUrlDraftEntity.SHORTENER_BLOCKED : HotdealUrlDraftEntity.BLOCKED_DOMAIN;
    }

    private static Read failed(String code, String productHost, String finalHost, List<String> hosts, boolean affiliate) {
        return new Read(code, productHost, finalHost, hosts, affiliate, null, null, null, null, null);
    }

    /**
     * 체인 끝의 로그인 화면 호스트를 뗀다 — 서버 요청을 로그인으로 돌려보내는 몰이 있다(네이버 스마트스토어·브랜드스토어 → {@code nid.naver.com}, 2026-12-03 확인).
     * 로그인 화면은 상품·판매처가 아니므로 판정·몰 이름에서 빼고 그 앞 호스트를 판매처로 본다. 처음 호스트는 남긴다.
     */
    static List<String> withoutSignInTail(List<String> hosts) {
        int end = hosts.size();
        while (end > 1 && isSignInHost(hosts.get(end - 1))) {
            end--;
        }
        return end == hosts.size() ? hosts : List.copyOf(hosts.subList(0, end));
    }

    /** 로그인 화면 호스트 — {@code nid.}·{@code login.}·{@code accounts.}·{@code signin.}·{@code auth.} 로 시작 */
    static boolean isSignInHost(String host) {
        String h = host == null ? "" : host.toLowerCase(Locale.ROOT);
        return h.startsWith("nid.") || h.startsWith("login.") || h.startsWith("accounts.") || h.startsWith("signin.") || h.startsWith("auth.");
    }

    private static String first(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v.strip();
            }
        }
        return null;
    }

    private static String cut(String value, int max) {
        if (value == null) {
            return null;
        }
        String t = ContentRules.normalize(value).replace('\n', ' ').strip();
        if (t.isEmpty()) {
            return null;
        }
        return t.codePointCount(0, t.length()) > max ? t.substring(0, t.offsetByCodePoints(0, max)) : t;
    }
}
