package com.community.linkpreview.service;

import com.community.board.service.RichText;
import com.community.hotdeal.og.DealPageFetcher;
import com.community.hotdeal.og.DealPageFetcher.OgTags;
import com.community.hotdeal.og.DealPageFetcher.Outcome;
import com.community.hotdeal.og.DealPageFetcher.Page;
import com.community.hotdeal.service.DealHosts;
import com.community.linkpreview.dto.response.LinkPreviewView;
import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.exception.ErrorCode;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.message.MessageRef;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Semaphore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/**
 * 편집기 링크 카드 미리보기({@code GET /api/link-preview} — docs/features/editor-quick-insert-contract.md 「API」).
 *
 * <ul>
 *   <li><b>받기</b>: 핫딜 링크 가져오기({@link DealPageFetcher} — 운영 {@code SafeDealPageFetcher})를 그대로 쓴다. 사설·내부 IP 늘 거절(설정 무관), 검사한 IP 로만 연결,
 *       리디렉션 3회까지 매 단계 다시 검사, 연결 2초·읽기 4초·전체 6초, {@code text/html} 만 1MB·{@code </head>} 까지. OG 는 {@code OgParser}.</li>
 *   <li><b>400</b> {@code VALIDATION fields.url}: 비었거나 http(s) 주소가 아니거나 {@value #URL_MAX}자를 넘음, 또는 처음 주소가 사설·내부 IP 로 풀림.
 *       리디렉션 뒤에 막힌 주소·이름을 못 풂·시간 초과·HTML 아님은 200 + 빈 칸.</li>
 *   <li><b>캐시</b>: 같은 주소는 서버 메모리에 {@link #OK_TTL}(받지 못했으면 {@link #FAIL_TTL}) 동안 다시 받지 않는다 — 최대 {@value #CACHE_MAX}개(오래 안 쓴 것부터 버림).
 *       서버마다 따로다.</li>
 *   <li><b>동시</b>: 이 서버에서 동시에 {@value #CONCURRENT_MAX}개까지 받는다(요청 스레드가 최대 6초 묶이므로) — 넘치면 기다리지 않고 빈 칸(캐시하지 않음).</li>
 *   <li>회원 분당 {@value LinkPreviewLimiter#PER_MINUTE}회({@link LinkPreviewLimiter}). 유튜브·틱톡·인스타 주소도 그냥 처리한다(화면이 부르지 않을 뿐).</li>
 * </ul>
 * 글자 칸은 저장 정화의 링크 카드 규칙({@link RichText#linkCardText}·{@link RichText#linkCardUrl})으로 다듬어 낸다. 받은 본문·주소는 로그에 남기지 않는다.
 */
@Service
public class LinkPreviewService {

    public static final int URL_MAX = RichText.LINK_CARD_URL_MAX;
    static final int CACHE_MAX = 2000;
    static final int CONCURRENT_MAX = 8;
    public static final Duration OK_TTL = Duration.ofHours(1);
    public static final Duration FAIL_TTL = Duration.ofMinutes(10);

    /** @param blocked 처음 주소가 막힌 주소였다(다시 와도 400) */
    private record Entry(LinkPreviewView view, boolean blocked, Instant expiresAt) {
    }

    private final DealPageFetcher fetcher;
    private final LinkPreviewLimiter limiter;
    private final ObjectProvider<Clock> clocks;
    private final Semaphore slots = new Semaphore(CONCURRENT_MAX);
    private final Map<String, Entry> cache = new LinkedHashMap<>(256, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Entry> eldest) {
            return size() > CACHE_MAX;
        }
    };

    public LinkPreviewService(DealPageFetcher fetcher, LinkPreviewLimiter limiter, ObjectProvider<Clock> clocks) {
        this.fetcher = fetcher;
        this.limiter = limiter;
        this.clocks = clocks;
    }

    public LinkPreviewView preview(String url, Long userId) {
        if (userId == null) {
            throw new CommonException(ErrorCode.UNAUTHENTICATED);
        }
        String link = url == null ? null : url.strip();
        if (link == null || link.isEmpty() || link.length() > URL_MAX || !DealHosts.isHttpUrl(link)) {
            throw invalidUrl();
        }
        Instant now = now();
        limiter.acquire(userId, now);
        Entry hit;
        synchronized (cache) {
            hit = cache.get(link);
        }
        if (hit != null && now.isBefore(hit.expiresAt())) {
            if (hit.blocked()) {
                throw invalidUrl();
            }
            return hit.view();
        }
        if (!slots.tryAcquire()) {
            return LinkPreviewView.empty(link);
        }
        Page page;
        try {
            page = fetcher.fetchPage(link, true);
        } finally {
            slots.release();
        }
        // 처음 주소에서 막혔다(리디렉션 전) — 사설·내부 주소. 리디렉션 뒤에 막혔으면 빈 칸
        boolean blocked = page.outcome() == Outcome.BLOCKED && link.equals(page.finalUrl());
        LinkPreviewView view = blocked ? null : view(link, page);
        boolean ok = view != null && view.title() != null;
        synchronized (cache) {
            cache.put(link, new Entry(view, blocked, clocks.getIfUnique(Clock::systemUTC).instant().plus(ok ? OK_TTL : FAIL_TTL)));
        }
        if (blocked) {
            throw invalidUrl();
        }
        return view;
    }

    /** 캐시를 비운다(시험·운영 확인용) */
    public void clearCache() {
        synchronized (cache) {
            cache.clear();
        }
    }

    private static LinkPreviewView view(String link, Page page) {
        OgTags og = page.og();
        if (page.outcome() != Outcome.OK || og == null) {
            return LinkPreviewView.empty(link);
        }
        return new LinkPreviewView(link,
                RichText.linkCardText(og.title(), RichText.LINK_CARD_TITLE_MAX),
                RichText.linkCardText(og.description(), RichText.LINK_CARD_DESCRIPTION_MAX),
                RichText.linkCardUrl(og.imageUrl(), true, RichText.LINK_CARD_IMAGE_MAX),
                RichText.linkCardText(og.siteName(), RichText.LINK_CARD_SITE_MAX));
    }

    private static ValidationException invalidUrl() {
        return ValidationException.of("url", new MessageRef("linkPreview.url.invalid", URL_MAX));
    }

    private Instant now() {
        return clocks.getIfUnique(Clock::systemUTC).instant();
    }
}
