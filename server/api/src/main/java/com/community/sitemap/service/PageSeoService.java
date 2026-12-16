package com.community.sitemap.service;

import com.community.board.dto.BoardCatalogSnapshot;
import com.community.board.dto.EffectiveBoard;
import com.community.board.service.BlockedWordDisplay;
import com.community.board.service.BoardCatalog;
import com.community.site.dto.PageSeo;
import com.community.site.dto.PublicSiteSnapshot;
import com.community.site.dto.response.SiteInfoResponse;
import com.community.sitemap.dto.SitemapRecentPost;
import com.community.sitemap.repository.master.SitemapPostRepositoryQDSL;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriUtils;

/**
 * 홈({@code /})·게시판 목록({@code /boards/{slug}}) 주소의 첫 HTML 칸(sitemap-contract 「첫 HTML 의 홈·게시판」, 사용자 결정 2026-12-17 「홈이랑 게시판도 개발해」).
 * 화면이 SPA 라 첫 HTML 이 비어 있고 제목·설명이 모든 주소에서 같아, 자바스크립트를 잘 돌리지 않는 네이버 Yeti 에게 빈 문서·중복 문서로 보였다.
 *
 * <ul>
 *   <li>홈: 제목·설명은 사이트 것 그대로, 대표 주소 {@code {공개 주소}/}, 화면 자리에 사이트 이름·소개 + 사이트맵에 넣는 게시판 링크 + 최근 글 {@value #RECENT}개 링크.</li>
 *   <li>게시판: 사이트맵에 넣는 게시판({@link SitemapService#listedBoard})만 — 제목 「게시판 이름 — 사이트 이름」, 설명은 게시판 설명(비면 사이트 소개),
 *       대표 주소 {@code {공개 주소}/boards/{slug}}, 화면 자리에 게시판 이름·설명 + 그 게시판의 최근 글 {@value #RECENT}개 링크. 그 밖의 게시판(성인 전용·색인 끔·꺼짐·소모임)은 해당 없음.</li>
 *   <li>글은 사이트맵과 같은 판정(비회원이 열 수 있는 글 — {@link SitemapPostRepositoryQDSL})이고 제목은 금지어를 가린다.</li>
 *   <li>최근 글 목록은 서버마다 메모리에 {@value #TTL_SECONDS}초 둔다 — 홈은 사람도 늘 여는 주소라 요청마다 읽지 않는다(키는 홈 + 게시판 수만큼).</li>
 * </ul>
 */
@Service
public class PageSeoService {

    /** 첫 HTML 에 싣는 최근 글 수 */
    static final int RECENT = 30;
    static final long TTL_SECONDS = 60;
    private static final String TITLE_SEPARATOR = " — ";
    private static final long HOME_KEY = -1L;
    private static final Pattern BOARD_PATH = Pattern.compile("^/boards/([^/]+)/?$");

    private final SitemapService sitemap;
    private final BoardCatalog catalog;
    private final SitemapPostRepositoryQDSL posts;
    private final BlockedWordDisplay blockedWords;
    private final Map<Long, Memo> recent = new ConcurrentHashMap<>();

    public PageSeoService(SitemapService sitemap, BoardCatalog catalog, SitemapPostRepositoryQDSL posts, BlockedWordDisplay blockedWords) {
        this.sitemap = sitemap;
        this.catalog = catalog;
        this.posts = posts;
        this.blockedWords = blockedWords;
    }

    /** 화면 주소가 홈·싣는 게시판 목록이면 그 칸 — 그 밖이면 비어 있다(사이트 머리 그대로) */
    public Optional<PageSeo> forPath(String path, PublicSiteSnapshot snapshot) {
        SiteInfoResponse info = snapshot.info();
        if (info.siteName() == null) {
            return Optional.empty();
        }
        String base = baseUrl(snapshot.publicUrl());
        if (path.isEmpty() || path.equals("/")) {
            return Optional.of(home(info, base));
        }
        Matcher m = BOARD_PATH.matcher(path);
        if (!m.matches()) {
            return Optional.empty();
        }
        String slug;
        try {
            slug = UriUtils.decode(m.group(1), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return Optional.empty(); // 깨진 %-인코딩 — 그런 게시판은 없다
        }
        return catalog.snapshot().boards().stream().filter(b -> b.slug().equals(slug) && SitemapService.listedBoard(b)).findFirst()
                .map(b -> board(b, info, base));
    }

    private PageSeo home(SiteInfoResponse info, String base) {
        SitemapService.Boards boards = sitemap.boards();
        List<PageSeo.Link> nav = catalog.snapshot().boards().stream().filter(SitemapService::listedBoard)
                .map(b -> new PageSeo.Link(b.name(), boardPath(b))).toList();
        return new PageSeo(null, null, base == null ? null : base + "/", info.siteName(), info.tagline(),
                links(recent(HOME_KEY, boards.general(), boards.group())), nav);
    }

    private PageSeo board(EffectiveBoard b, SiteInfoResponse info, String base) {
        String description = b.description() == null || b.description().isBlank() ? null : b.description().strip();
        return new PageSeo(b.name() + TITLE_SEPARATOR + info.siteName(), description, base == null ? null : base + boardPath(b), b.name(), description,
                links(recent(b.id(), List.of(b.id()), List.of())), List.of());
    }

    /** 최근 글 — {@value #TTL_SECONDS}초 안이면 메모리의 것 */
    private List<SitemapRecentPost> recent(long key, List<Long> boardIds, List<Long> groupBoardIds) {
        long now = System.nanoTime();
        Memo memo = recent.get(key);
        if (memo != null && now - memo.readAt < TTL_SECONDS * 1_000_000_000L) {
            return memo.rows;
        }
        List<SitemapRecentPost> rows = posts.recent(boardIds, groupBoardIds, RECENT, Instant.now());
        recent.put(key, new Memo(now, rows));
        return rows;
    }

    private List<PageSeo.Link> links(List<SitemapRecentPost> rows) {
        BoardCatalogSnapshot boards = catalog.snapshot();
        return rows.stream().map(p -> new PageSeo.Link(blockedWords.forPost(boards, p.boardId()).text(p.title()), "/posts/" + p.id())).toList();
    }

    private static String boardPath(EffectiveBoard b) {
        return "/boards/" + UriUtils.encodePathSegment(b.slug(), StandardCharsets.UTF_8);
    }

    /** 공개 주소(끝의 {@code /} 없이) — 없으면 null */
    private static String baseUrl(String publicUrl) {
        if (publicUrl == null) {
            return null;
        }
        String base = publicUrl.strip().replaceAll("/+$", "");
        return base.isEmpty() ? null : base;
    }

    private record Memo(long readAt, List<SitemapRecentPost> rows) {
    }
}
