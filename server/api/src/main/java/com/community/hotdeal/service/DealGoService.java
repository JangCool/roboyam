package com.community.hotdeal.service;

import com.community.board.dto.BoardCatalogSnapshot;
import com.community.board.dto.EffectiveBoard;
import com.community.board.service.BoardCatalog;
import com.community.board.service.PublicBoardService;
import com.community.hotdeal.dto.DealSettings;
import com.community.hotdeal.entity.DealView;
import com.community.hotdeal.entity.PostDealEntity;
import com.community.hotdeal.repository.master.DealQueries;
import com.community.hotdeal.repository.master.PostDealRepository;
import com.community.post.entity.PostEntity;
import com.community.post.repository.master.PostRepository;
import com.community.post.service.PostQueryService;
import com.community.zconfiguration.crypto.BlindIndex;
import com.community.zconfiguration.crypto.DataPurpose;
import com.community.zconfiguration.time.ServiceTime;
import java.time.Clock;
import java.time.Instant;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 구매하기 {@code GET /api/deals/{postId}/go}(D5 — 메모 1-3) — 어디로 302 할지 정하고 클릭을 센다. 로그인 없이 부른다.
 *
 * <ul>
 *   <li>글 없음·지움·숨김·소모임 글·꺼진 게시판·핫딜 게시판 아님·딜 줄 없음 → {@code /posts/{postId}}(화면이 그 오류를 보인다).</li>
 *   <li>지금 링크 규칙상 차단 호스트(최종 호스트 포함) → {@code /posts/{postId}}.</li>
 *   <li>종료·기간 종료 → 저장된 상품 링크 그대로(변환·집계 없음).</li>
 *   <li>진행 중(ACTIVE·FLAGGED) → 클릭 시점의 {@code affiliateMode}: {@code MEMBER} 저장 링크 그대로 · {@code SITE} 추적 파라미터(개인 제휴)를 떼고, 켠 사이트 제휴 몰이면 그 몰의
 *       변환(TEMPLATE·QUERY), 아니면 뗀 주소. 저장된 상품 링크는 바꾸지 않는다. 집계는 한국 날짜 하루 같은 방문자·같은 글 1번, 봇·빈 User-Agent·키 없음은 세지 않는다.</li>
 * </ul>
 * 화면은 2026-12-03 부터 구매하기를 딜 보기의 {@code targetUrl}(같은 판정 — {@link DealViewAssembler#buyTarget})로 바로 열고 클릭만 {@link #click} 으로 센다
 * (사용자 「바로 연결되게, 제휴 링크로」 — 경유 302 에 붙던 {@code Referrer-Policy: no-referrer} 로 쿠팡이 막는 경우가 있었다). {@code /go} 는 옛 화면·공유된 주소용으로 남긴다.
 */
@Service
public class DealGoService {

    private static final Logger log = LoggerFactory.getLogger(DealGoService.class);
    static final DataPurpose VISITOR = DataPurpose.of("deal.visitor");
    /** 세지 않는 User-Agent — 공개 광고 클릭({@code PublicAdService})과 같은 목록 */
    private static final Pattern BOT = Pattern.compile("(?i)(bot|crawl|spider|slurp|scrap|facebookexternalhit|embedly|preview|headless|phantomjs|lighthouse|pingdom|uptime"
            + "|monitor|curl|wget|python|java/|go-http|okhttp|axios|node-fetch|httpclient|libwww|postman|insomnia)");
    private static final int UA_MAX = 512;

    /** 방문자 — 로그인 회원이면 {@code memberId}, 아니면 IP + User-Agent(원본은 저장하지 않는다 — HMAC 만) */
    public record Visitor(Long memberId, String ip, String userAgent) {
    }

    private final PostRepository posts;
    private final PostDealRepository deals;
    private final DealQueries queries;
    private final BoardCatalog catalog;
    private final DealSettingsReader settings;
    private final DealViewAssembler assembler;
    private final BlindIndex index;
    private final ObjectProvider<Clock> clocks;

    public DealGoService(PostRepository posts, PostDealRepository deals, DealQueries queries, BoardCatalog catalog, DealSettingsReader settings,
                         DealViewAssembler assembler, BlindIndex index, ObjectProvider<Clock> clocks) {
        this.assembler = assembler;
        this.posts = posts;
        this.deals = deals;
        this.queries = queries;
        this.catalog = catalog;
        this.settings = settings;
        this.index = index;
        this.clocks = clocks;
    }

    /** @return 302 로 보낼 곳(절대 상품 주소 또는 {@code /posts/{id}}) */
    @Transactional
    public String target(String postIdText, Visitor visitor) {
        Long id = PostQueryService.parseId(postIdText);
        if (id == null) {
            return "/";
        }
        String back = "/posts/" + id;
        Instant now = clocks.getIfUnique(Clock::systemUTC).instant();
        Resolved r = resolve(id, now);
        if (r == null || r.url() == null) {
            return back;
        }
        if (r.live()) {
            count(id, visitor, now);
        }
        return r.url();
    }

    /**
     * 구매하기 클릭만 센다({@code POST /api/deals/{postId}/clicks} — 화면이 {@code targetUrl} 로 바로 열면서 sendBeacon 으로 보낸다). {@link #target} 과 같은 판정:
     * 열 수 없는 글·차단 호스트·끝난 딜은 세지 않는다. 남이 대신 보내도 셈만 늘고(하루 같은 방문자·같은 글 1번) 상태를 바꾸지 않는다.
     */
    @Transactional
    public void click(String postIdText, Visitor visitor) {
        Long id = PostQueryService.parseId(postIdText);
        if (id == null) {
            return;
        }
        Instant now = clocks.getIfUnique(Clock::systemUTC).instant();
        Resolved r = resolve(id, now);
        if (r != null && r.url() != null && r.live()) {
            count(id, visitor, now);
        }
    }

    /** 열 곳과 진행 중 여부 — 글 없음·지움·숨김·소모임 글·꺼진/공개 아님/핫딜 아닌 게시판·딜 없음이면 null, 차단 호스트면 url null */
    private Resolved resolve(long id, Instant now) {
        PostEntity post = posts.findById(id).orElse(null);
        if (post == null || post.isGoneAt(now) || post.isHiddenAt(now) || post.isGroupPost()) {
            return null;
        }
        BoardCatalogSnapshot s = catalog.snapshot();
        EffectiveBoard b = s.board(post.getBoardId()).filter(PublicBoardService::isPublic).orElse(null);
        if (b == null || !b.active() || !DealWriter.dealBoard(b)) {
            return null;
        }
        PostDealEntity deal = deals.findById(id).orElse(null);
        if (deal == null) {
            return null;
        }
        DealSettings current = settings.current();
        DealView view = deal.view(current.autoExpireDays(), now);
        return new Resolved(assembler.buyTarget(deal, view, current), view.live());
    }

    private record Resolved(String url, boolean live) {
    }

    private void count(long postId, Visitor visitor, Instant now) {
        String hash = visitorHash(visitor, now);
        if (hash != null) {
            queries.recordClick(postId, ServiceTime.dateOf(now), hash, now);
        }
    }

    /** 세지 않을 방문자(키 없음 · 봇 · 빈 User-Agent)면 null */
    String visitorHash(Visitor visitor, Instant now) {
        if (visitor == null || !index.isConfigured()) {
            return null;
        }
        String ua = visitor.userAgent() == null ? "" : visitor.userAgent().strip();
        if (ua.isEmpty() || BOT.matcher(ua).find()) {
            return null;
        }
        if (ua.length() > UA_MAX) {
            ua = ua.substring(0, UA_MAX);
        }
        String who = visitor.memberId() != null ? "m:" + visitor.memberId() : "g:" + (visitor.ip() == null ? "" : visitor.ip()) + "\n" + ua;
        try {
            return index.hash(VISITOR, ServiceTime.dateOf(now) + "|" + who);
        } catch (RuntimeException e) {
            log.warn("핫딜 방문자 해시를 만들지 못해 세지 않는다: {}", e.getClass().getSimpleName());
            return null;
        }
    }
}
