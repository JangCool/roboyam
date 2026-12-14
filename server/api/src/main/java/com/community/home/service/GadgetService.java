package com.community.home.service;

import com.community.cache.definition.CacheCatalog;
import com.community.cache.definition.CacheNames;
import com.community.group.dto.response.GroupRowView;
import com.community.zconfiguration.crypto.Digests;
import org.springframework.cache.CacheManager;
import com.community.board.dto.BoardCatalogSnapshot;
import com.community.board.dto.BoardPrefixInfo;
import com.community.board.dto.EffectiveBoard;
import com.community.board.entity.BoardGadget;
import com.community.board.service.BlockedWordDisplay;
import com.community.board.service.BoardCatalog;
import com.community.board.service.BoardFields;
import com.community.group.service.GroupQueryService;
import com.community.groupbuy.service.GroupBuyMemberService;
import com.community.groupbuy.service.GroupBuySalesSwitch;
import com.community.highlight.service.HighlightPicks;
import com.community.highlight.service.HighlightPlaces;
import com.community.home.dto.GadgetSpec;
import com.community.home.dto.HomeGridLayout;
import com.community.board.service.PublicBoardService;
import com.community.home.dto.response.BoardLayoutResponse;
import com.community.home.dto.response.GadgetPageResponse;
import com.community.home.dto.response.GadgetView;
import com.community.home.dto.response.GadgetsResponse;
import com.community.home.dto.response.gadget.AdFallbackDataView;
import com.community.home.dto.response.gadget.AdFallbackPostView;
import com.community.home.dto.response.gadget.AdFallbackView;
import com.community.home.dto.response.gadget.BoardCardView;
import com.community.home.dto.response.gadget.BoardCardsDataView;
import com.community.home.dto.response.gadget.GalleryItemView;
import com.community.home.dto.response.gadget.GroupBuyDataView;
import com.community.home.dto.response.gadget.HighlightDataView;
import com.community.home.dto.response.gadget.HotDealsDataView;
import com.community.hotdeal.repository.master.DealQueries;
import com.community.hotdeal.service.DealSettingsReader;
import com.community.hotdeal.service.DealWriter;
import com.community.home.dto.response.gadget.HighlightPickView;
import com.community.home.dto.response.gadget.IrobitTalkDataView;
import com.community.home.dto.response.gadget.ItemsDataView;
import com.community.irobittalk.service.IrobitTalk;
import com.community.irobittalk.service.IrobitTalkGadgetReader;
import com.community.home.dto.response.gadget.NoticeTextDataView;
import com.community.home.dto.response.gadget.PostListDataView;
import com.community.home.entity.BoardLayoutEntity;
import com.community.home.entity.GadgetPageEntity;
import com.community.home.entity.GadgetPageLayoutEntity;
import com.community.home.entity.GadgetEntity;
import com.community.home.entity.HomeLayoutEntity;
import com.community.home.exception.GadgetPageNotFoundException;
import com.community.home.repository.master.BoardLayoutRepository;
import com.community.home.repository.master.GadgetPageLayoutRepository;
import com.community.home.repository.master.GadgetPageRepository;
import com.community.home.repository.master.GadgetRepository;
import com.community.home.repository.master.HomeLayoutRepository;
import com.community.post.dto.PostRowData;
import com.community.post.dto.response.PostFeedRowView;
import com.community.post.entity.PostEntity;
import com.community.post.repository.master.PostFeedRepositoryQDSL;
import com.community.post.repository.master.PostRepository;
import com.community.tips.service.TipsService;
import com.community.adultboard.service.AdultBoardGate;
import com.community.post.service.PostFeedRows;
import com.community.post.service.PostTagStore;
import com.community.post.service.PostTags;
import com.community.site.service.PublicSiteService;
import com.community.site.service.SiteNoticeBars;
import com.community.site.service.SiteThemes;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

/**
 * 공개 가젯(홈 {@code GET /api/home/gadgets} — 가젯 페이지·게시판 레이아웃도 이 서비스) — 홈은 지금 사이트 테마의 홈 구성(저장한 것, 없으면 테마 기본 배치 {@link HomeLayoutDefaults})에 가젯마다 종류별 데이터를 붙인다. 비회원도 본다.
 *
 * <ul>
 *   <li>테마는 공개 사이트 사본({@code PublicSiteService}, 20초)의 값이다. 배치는 캐시 {@code home.layout}·{@code pages.layout}·{@code boards.layout}(기본 300초), 가젯 데이터는
 *       종류별 캐시 {@code gadget.<종류>}(항목 키 = 설정 지문)에 둔다 — 관리자 저장은 세대 번호로 몇 초 안에, 새 글은 TTL 안에 보인다(docs/features/cache-admin-contract.md).
 *       캐시에는 공용 값만 담고 보는 사람 몫은 꺼낸 뒤 덧입힌다. 관리자 테마 미리보기({@code theme})는 캐시를 거치지 않는다. 본문·한 줄 광고 칸은 캐시하지 않는다.</li>
 *   <li>글 줄은 최신글·인기글 목록과 같은 거름·모양이다({@link PostFeedRows}, 로그인하면 차단·메모 표시). 가젯 설정 {@code boardIds} 는 게시판 slug 목록이고
 *       없거나 꺼진 게시판은 건너뛴다(하나도 남지 않으면 거르지 않는다).</li>
 *   <li>{@code POST_LIST}: {@code sort} LATEST(최신글과 같은 게시판 범위) · POPULAR(인기글 순위 스냅샷, {@code periodTabs} 면 세 기간을 함께) ·
 *       VIEWS·LIKES·COMMENTS(이번 주 인기글 후보를 그 수로 다시 정렬 — 전체 글을 세지 않는다). {@code count} 기본 10.
 *       {@code lead: THUMB} 이면 사진 줄이 되는 글(첫 글 · 모바일 쪽 넘기기면 쪽마다 첫 글, 기간 탭이면 탭마다 첫 글)에만 {@code excerpt}(본문 앞부분 글자 — home-news-contract)를 싣는다.
 *       {@code tagTabs} 가 있으면 탭마다 그 태그가 달린 글 줄을 {@code tagged} 로 함께 싣는다(같은 정렬·개수·범위·요약 규칙 — 가젯은 탭을 눌러도 서버를 부르지 않는다, post-tags-contract).
 *       {@code prefixNames} 가 있으면 말머리 이름이 그중 하나인 글만 싣는다(목록·기간 탭·태그 탭 모두 — 최신글은 대상 게시판의 같은 이름 말머리 id 로 질의, 순위 줄은 줄의 말머리 이름으로 거른다).</li>
 *   <li>{@code HIGHLIGHT}: 설정 {@code place}(기본 home — 없는 곳도 home, V161)의 노출 중인 하이라이트(관리자 순서, {@link HighlightPicks}), 글이 지금 보이는 것만, {@code count} 1~6(기본 5). {@code GALLERY}: 사진 있는 최신 글, {@code count} 기본 6.
 *       {@code BOARD_CARDS}: 게시판마다 최신 {@code perBoard}(기본 4)개 + 대표 글(대표 글에 {@code excerpt} — 제목 한 줄 · 본문 한 줄), 게시판을 정하지 않으면 켜진 일반 게시판 앞 6개. {@code GROUPS}: 지금 뜨는 소모임 {@code count} 1~6(기본 3)개(범위는 {@link GadgetConfigs#count}).</li>
 *   <li>{@code GROUP_BUY}: 모집 중인 공개 공구 {@code count}(기본 5, 1~10)개를 {@code sort} 차례로(DEADLINE 마감 이른 순 기본 · NEWEST 새로 시작한 순 · POPULAR 참여 많은 순) — 줄은 회원 공구 목록과 같은 모양
 *       ({@link GroupBuyMemberService#recruiting}), 판매 스위치는 거르지 않고 {@code salesOpen} 으로 싣는다(운영 주체가 팔 수 없는 단계면 빈 목록). {@code QUICK_LINKS}·{@code NOTICE_TEXT}: 가젯 설정의 {@code items}·{@code text}·{@code format}.</li>
 *   <li>대상 게시판 {@code boardScope}(gadget-page-contract 「가젯 설정」): {@code ALL} 전체 · {@code PICK} {@code boardIds} · {@code FOLDER} 가젯 페이지의 기준 폴더 켜진 게시판
 *       (폴더가 없거나 게시판이 없으면 전체) · {@code BOARD} 게시판 레이아웃이 그리는 게시판(그 밖에서는 전체). 칸이 없는 옛 설정은 {@code boardIds} 가 있으면 PICK.</li>
 *   <li>가젯 페이지({@code GET /api/pages/{key}}, {@link #page}): 지금 테마의 그 페이지 배치(저장한 것, 없으면 페이지의 처음 배치) + 머리(이름·설명·글쓰기 단추·글쓰기 게시판). 없는 페이지는 404.</li>
 *   <li>게시판 레이아웃({@code GET /api/boards/{slug}/layout}, {@link #boardLayout}): 그 테마의 게시판 레이아웃(저장한 것, 없으면 본문만) + 적용 화면. 본문 가젯은 {@code data: null}·{@code empty: false}.</li>
 *   <li>광고 가젯({@code AD}·{@code AD_TEXT_LINE}): {@code empty: false} — 화면이 {@code GET /api/ads} 로 후보를 채운다(ad-contract 「공개 노출」). {@code AD_TEXT_LINE} 은 {@code data: null},
 *       {@code AD} 는 광고가 없을 때 할 일 {@link AdFallbackDataView}(ad-gadget-fallback-contract — 캐시 {@code gadget.AD}, 항목 키 = 설정 지문 + 화면의 하이라이트 곳 + 그 곳을
 *       이미 보이는 하이라이트 가젯의 글 수). 글 하나 자동({@code POST}) — HIGHLIGHT 는 화면(홈 home · 가젯 페이지 그 키 · 게시판 레이아웃 home)의 노출 중인 하이라이트 중
 *       같은 화면의 하이라이트 가젯이 보이는 수 다음 것(없으면 첫째), NOTICE 는 공지 게시판(slug notice — 켜짐 · 소모임 아님) 최신 글. 고를 글이 없으면 {@code whenEmpty: HIDE}.</li>
 *   <li>노출 기간·보는 사람(로그인 전용) 설정은 아직 없다 — {@code locked} 는 늘 false.</li>
 *   <li>19금 글(adult-board-contract 「19금 노출 규칙」 2026-11-16): 글 목록 가젯(최신글·인기글·게시판 카드·하이라이트·갤러리·핫딜·태그 탭)은 <b>성인이어도</b> 19금 글을 빼고,
 *       성인 전용 게시판(V226)은 대상 게시판·게시판 카드·가젯 페이지 기준 폴더에서 뺀다 — 이 데이터는 보는 사람과 무관해 캐시 키에 성인 여부가 없다.
 *       19금 글은 <b>19금 전용 가젯</b>({@code ADULT_POSTS} — 고른 성인 전용 게시판 글 목록, 캐시하지 않음)에서만 성인에게 보인다. 성인이 아니면 그 가젯은
 *       {@code hidden: true}·{@code empty: true}·{@code data: null} 로 내려 화면이 자리째 그리지 않는다.</li>
 *   <li>성인 전용 게시판의 게시판 레이아웃은 성인이 아니면 없는 게시판과 같은 {@code 404 BOARD_NOT_FOUND}.</li>
 * </ul>
 */
@Service
@Transactional(readOnly = true)
public class GadgetService {

    private static final int POPULAR_POOL = 50;
    private static final int BOARD_CARDS_DEFAULT = 6;
    static final int GROUP_BUY_DEFAULT = GadgetKinds.GROUP_BUY_COUNT_DEFAULT;
    static final int GROUP_BUY_MAX = GadgetKinds.GROUP_BUY_COUNT_MAX;
    private static final List<String> PERIODS = List.of("REALTIME", "YESTERDAY", "WEEK");

    private final PublicSiteService site;
    private final HomeLayoutRepository layouts;
    private final GadgetRepository gadgets;
    private final BoardCatalog catalog;
    private final PostFeedRepositoryQDSL feeds;
    private final PostFeedRows rows;
    private final PopularService popular;
    private final HighlightPicks highlightPicks;
    private final GroupQueryService groups;
    private final GroupBuyMemberService groupBuys;
    private final GroupBuySalesSwitch sales;
    private final GadgetPageRepository pages;
    private final GadgetPageLayoutRepository pageLayouts;
    private final GadgetPageFolders folders;
    private final BoardLayoutRepository boardLayouts;
    private final DealQueries dealQueries;
    private final DealSettingsReader dealSettings;
    private final AdultBoardGate adultBoards;
    private final CacheManager caches;
    private final PostRepository posts;
    private final PostTagStore tagStore;
    /** 보여 줄 때의 금지어 가림(대표 글 본문 앞부분 — 제목은 줄 만들기가 가린다, board-contract 「금지어」) */
    private final BlockedWordDisplay blockedWords;
    /** IROBIT 한 줄 토크 가젯 데이터(irobit-talk-contract) */
    private final IrobitTalkGadgetReader irobitTalk;

    public GadgetService(PublicSiteService site, HomeLayoutRepository layouts, GadgetRepository gadgets, BoardCatalog catalog,
                             PostFeedRepositoryQDSL feeds, PostFeedRows rows, PopularService popular, HighlightPicks highlightPicks,
                             GroupQueryService groups, GroupBuyMemberService groupBuys, GroupBuySalesSwitch sales,
                             GadgetPageRepository pages, GadgetPageLayoutRepository pageLayouts, GadgetPageFolders folders,
                             BoardLayoutRepository boardLayouts, DealQueries dealQueries, DealSettingsReader dealSettings, AdultBoardGate adultBoards,
                             CacheManager caches, PostRepository posts, PostTagStore tagStore, BlockedWordDisplay blockedWords,
                             IrobitTalkGadgetReader irobitTalk) {
        this.irobitTalk = irobitTalk;
        this.blockedWords = blockedWords;
        this.tagStore = tagStore;
        this.caches = caches;
        this.posts = posts;
        this.adultBoards = adultBoards;
        this.dealQueries = dealQueries;
        this.dealSettings = dealSettings;
        this.boardLayouts = boardLayouts;
        this.pages = pages;
        this.pageLayouts = pageLayouts;
        this.folders = folders;
        this.groupBuys = groupBuys;
        this.sales = sales;
        this.site = site;
        this.layouts = layouts;
        this.gadgets = gadgets;
        this.catalog = catalog;
        this.feeds = feeds;
        this.rows = rows;
        this.popular = popular;
        this.highlightPicks = highlightPicks;
        this.groups = groups;
    }

    /**
     * @param requestedTheme 관리자 미리보기가 보는 테마(아니면 null) — 아는 테마면 그 테마의 구성, 아니면 사이트 테마
     * @param viewerId 로그인한 회원(비로그인 null) — 글 줄의 차단·메모, 소모임 줄의 내 상태
     */
    public GadgetsResponse gadgets(String requestedTheme, Long viewerId) {
        // 관리자 미리보기(theme)는 캐시를 거치지 않는다 — 저장한 배치를 바로 보여야 하고, 사이트 테마가 아닌 테마의 항목을 캐시에 남기지 않는다
        boolean preview = SiteThemes.isKnown(requestedTheme);
        String theme = preview ? requestedTheme : site.snapshot().info().theme();
        Layout home = preview ? homeLayout(theme) : caches.getCache(CacheNames.HOME_LAYOUT).get(theme, () -> homeLayout(theme));
        BoardCatalogSnapshot snapshot = catalog.snapshot();
        Ctx ctx = new Ctx(snapshot, Instant.now(), viewerId, adultOpen(snapshot, viewerId), null, null, !preview, HighlightPlaces.HOME,
                highlightTaken(home.specs(), HighlightPlaces.HOME));
        return new GadgetsResponse(theme, home.layout(), home.specs().stream().map(spec -> view(spec, ctx)).toList());
    }

    /**
     * 19금 전용 가젯({@code ADULT_POSTS})을 이 사람에게 그리는가 — 성인 + 「19금 게시판 접근」 켜짐 + 이 기기 핀 확인({@link AdultBoardGate#open}, adult-board-pin-contract).
     * 켜진 성인 전용 게시판이 하나도 없으면 읽지 않는다. 가젯을 그리는 것은 「보는 동안 연장」으로 치지 않는다.
     */
    private boolean adultOpen(BoardCatalogSnapshot snapshot, Long viewerId) {
        return viewerId != null && snapshot.boards().stream().anyMatch(b -> b.active() && b.adultOnly()) && adultBoards.open(viewerId);
    }

    /** 홈 배치(가젯 구성·위치·설정) — 저장한 것, 없으면 테마 기본 배치. 캐시 {@code home.layout}(항목 키 = 테마) */
    private Layout homeLayout(String theme) {
        HomeLayoutEntity row = layouts.findById(theme).orElse(null);
        if (row == null) {
            HomeLayoutDefaults.Home home = HomeLayoutDefaults.of(theme);
            return new Layout(home.layout(), List.copyOf(home.gadgets()));
        }
        return new Layout(row.toLayout(), gadgets.findByThemeAndPageIdIsNullAndBoardLayoutFalseOrderByIdAsc(theme).stream().map(GadgetEntity::toSpec).toList());
    }

    /**
     * 가젯 페이지 하나 — 지금 테마의 배치(저장한 것, 없으면 처음 배치) + 가젯마다 데이터 + 머리. 대상 게시판 {@code FOLDER} 는 기준 폴더의 켜진 게시판이다.
     * @param key      영문 주소
     * @param viewerId 로그인한 회원(비로그인 null)
     */
    public GadgetPageResponse page(String key, Long viewerId) {
        if (key == null) {
            throw new GadgetPageNotFoundException();
        }
        String theme = site.snapshot().info().theme();
        String pageKey = key.strip();
        // 캐시 pages.layout(항목 키 = 페이지 주소 · 테마) — 없는 페이지도 「없음」으로 담는다(같은 주소를 거듭 물어도 TTL 안에서는 DB 를 읽지 않는다)
        PageLayout page = caches.getCache(CacheNames.PAGES_LAYOUT).get(pageKey + "|" + theme, () -> pageLayout(pageKey, theme));
        if (page == null) {
            throw new GadgetPageNotFoundException();
        }
        BoardCatalogSnapshot snapshot = catalog.snapshot();
        Set<String> activeFolder = new java.util.LinkedHashSet<>();
        for (String slug : page.folderSlugs()) {
            snapshot.board(slug).filter(b -> b.active() && !b.adultOnly()).ifPresent(b -> activeFolder.add(b.slug())); // 성인 전용 게시판은 기준 폴더에서 뺀다(V226)
        }
        String place = HighlightPlaces.wellFormed(page.pageKey()) ? HighlightPlaces.canonical(page.pageKey()) : HighlightPlaces.HOME;
        Ctx ctx = new Ctx(snapshot, Instant.now(), viewerId, adultOpen(snapshot, viewerId), activeFolder.isEmpty() ? null : activeFolder, null, true, place,
                highlightTaken(page.specs(), place));
        String writeBoard = activeFolder.isEmpty() ? null : activeFolder.iterator().next();
        GadgetPageResponse.Page head = new GadgetPageResponse.Page(page.pageKey(), page.name(), page.nameEn(), page.description(), page.writeButton(), writeBoard, page.mobileLook());
        return new GadgetPageResponse(head, theme, page.layout(), page.specs().stream().map(spec -> view(spec, ctx)).toList());
    }

    /** 가젯 페이지 하나의 배치·머리·기준 폴더 게시판(켜짐 판정 전) — 없는 페이지는 null */
    private PageLayout pageLayout(String pageKey, String theme) {
        GadgetPageEntity page = pages.findByPageKey(pageKey).orElse(null);
        if (page == null) {
            return null;
        }
        GadgetPageLayoutEntity row = pageLayouts.findByPageIdAndTheme(page.getId(), theme).orElse(null);
        HomeGridLayout layout;
        List<GadgetSpec> specs;
        if (row == null) {
            HomeLayoutDefaults.Home initial = GadgetPageInitial.read(page.getInitialLayout(), theme);
            layout = initial.layout();
            specs = List.copyOf(initial.gadgets());
        } else {
            layout = row.toLayout();
            specs = gadgets.findByPageIdAndThemeOrderByIdAsc(page.getId(), theme).stream().map(GadgetEntity::toSpec).toList();
        }
        List<String> folderSlugs = List.copyOf(folders.of(page.getFolderId()).map(GadgetPageFolders.Folder::activeSlugs).orElse(List.of()));
        return new PageLayout(page.getPageKey(), page.getName(), page.getNameEn(), page.getDescription(), page.isWriteButton(), page.isMobileLook(), layout, specs, folderSlugs);
    }

    /**
     * 게시판 레이아웃 — 그 테마의 게시판 레이아웃(저장한 것, 없으면 기본 배치 — 본문만) + 가젯마다 데이터 + 적용 화면(board-layout-contract).
     * 본문 가젯({@code BOARD_BODY})은 {@code data: null}·{@code empty: false}, 대상 게시판 {@code BOARD} 는 이 게시판이다. 없는·꺼진 게시판은 게시판 조회와 같은 오류
     * ({@code 404 BOARD_NOT_FOUND}·{@code 403 BOARD_INACTIVE} — 소모임 게시판은 없는 게시판).
     *
     * @param requestedTheme 관리자 미리보기가 보는 테마(아니면 null) — 아는 테마면 그 테마, 아니면 사이트 테마(홈 가젯과 같은 규칙)
     * @param viewerId       로그인한 회원(비로그인 null)
     */
    public BoardLayoutResponse boardLayout(String slug, String requestedTheme, Long viewerId) {
        BoardCatalogSnapshot snapshot = catalog.snapshot();
        EffectiveBoard board = PublicBoardService.requireActive(snapshot, slug == null ? "" : slug.strip());
        adultBoards.requireBoard(board, viewerId); // 성인 전용 게시판 — 숨김이면 404, 핀이 필요하면 403 ADULT_BOARD_PIN_REQUIRED(adult-board-pin-contract)
        // 관리자 미리보기(theme)는 캐시를 거치지 않는다(홈 가젯과 같은 규칙)
        boolean preview = SiteThemes.isKnown(requestedTheme);
        String theme = preview ? requestedTheme : site.snapshot().info().theme();
        BoardLayout cached = preview ? boardLayout(theme) : caches.getCache(CacheNames.BOARDS_LAYOUT).get(theme, () -> boardLayout(theme));
        Ctx ctx = new Ctx(snapshot, Instant.now(), viewerId, adultOpen(snapshot, viewerId), null, board.slug(), !preview, HighlightPlaces.HOME,
                highlightTaken(cached.specs(), HighlightPlaces.HOME));
        return new BoardLayoutResponse(theme, cached.screens(), cached.layout(), cached.specs().stream().map(spec -> view(spec, ctx)).toList());
    }

    /** 그 테마의 게시판 레이아웃(저장한 것, 없으면 기본 배치 — 본문만) + 적용 화면. 캐시 {@code boards.layout}(항목 키 = 테마 — 모든 게시판이 함께 쓴다) */
    private BoardLayout boardLayout(String theme) {
        BoardLayoutEntity row = boardLayouts.findById(theme).orElse(null);
        if (row == null) {
            BoardLayoutDefaults.Board defaults = BoardLayoutDefaults.of(theme);
            return new BoardLayout(new BoardLayoutResponse.Screens(defaults.screens().list(), defaults.screens().post()), defaults.home().layout(),
                    List.copyOf(defaults.home().gadgets()));
        }
        return new BoardLayout(new BoardLayoutResponse.Screens(row.isListEnabled(), row.isPostEnabled()), row.toLayout(),
                gadgets.findByThemeAndBoardLayoutTrueOrderByIdAsc(theme).stream().map(GadgetEntity::toSpec).toList());
    }

    /**
     * 가젯 하나 — 가젯 데이터 캐시를 두는 종류({@code gadget.<종류>}, 항목 키 = 가젯 설정 지문)면 공용 데이터(보는 사람 없이 만든 것)를 캐시에서 꺼내고, 아니면(미리보기 · 캐시하지 않는 종류)
     * 그 자리에서 만든다. 어느 쪽이든 보는 사람 몫(글 줄의 차단·메모·딜의 내 종료 요청, 소모임의 내 상태)은 꺼낸 뒤 덧입히고, 공동구매 판매 스위치는 요청마다 지금 값이다.
     */
    private GadgetView view(GadgetSpec g, Ctx ctx) {
        if (GadgetKinds.ADULT_POSTS.equals(g.type()) && !ctx.adult()) {
            // 19금 전용 가젯 — 성인이 아니거나 19금 게시판 접근·핀 확인이 없으면 데이터 없이 숨김 표시(화면이 자리째 그리지 않는다, adult-board-contract)
            return new GadgetView(g.id(), g.type(), g.title(), g.desktop(), g.mobile(), true, false, g.style(), g.config(), g.more(), null, true);
        }
        Ctx shared = ctx.shared();
        GadgetData built = ctx.cached() && CacheCatalog.cachedGadget(g.type())
                ? caches.getCache(CacheNames.gadget(g.type())).get(gadgetKey(g, ctx), () -> compute(g, shared))
                : compute(g, shared);
        Object data = overlay(built, ctx.viewerId());
        return new GadgetView(g.id(), g.type(), g.title(), g.desktop(), g.mobile(), built.empty(), false, g.style(), g.config(), g.more(), data, false);
    }

    /**
     * 가젯 데이터 캐시의 항목 키 — 설정 지문(같은 설정이면 홈·가젯 페이지·게시판 레이아웃 어디에 있든 한 항목을 함께 쓴다) + 데이터를 바꾸는 요청 값:
     * 대상 게시판이 쪽에 따라 정해지는 설정의 그 게시판(가젯 페이지 기준 폴더 {@code FOLDER} · 게시판 레이아웃 {@code BOARD}). 성인 여부는 넣지 않는다 —
     * 캐시하는 가젯은 성인이어도 19금 글을 빼서 보는 사람과 무관하다(adult-board-contract, 19금 전용 가젯 {@code ADULT_POSTS} 는 캐시하지 않는다).
     */
    private static String gadgetKey(GadgetSpec g, Ctx ctx) {
        if (GadgetKinds.AD.equals(g.type())) {
            // 광고 가젯 — 글 하나 자동(HIGHLIGHT)이 화면의 하이라이트 곳 · 이미 보이는 수에 따라 달라진다
            return Digests.sha256Hex("A|" + ctx.place() + "|" + ctx.highlightTaken() + "|" + Objects.toString(g.config()));
        }
        String scope = GadgetConfigs.scope(g.config());
        String place = GadgetConfigs.FOLDER.equals(scope) ? String.valueOf(ctx.folder()) : GadgetConfigs.BOARD.equals(scope) ? String.valueOf(ctx.board()) : "";
        return Digests.sha256Hex("N|" + place + "|" + Objects.toString(g.config()));
    }

    /** 보는 사람 몫을 덧입힌다 — 비로그인이면 그대로(공동구매 판매 스위치만 지금 값으로) */
    private Object overlay(GadgetData built, Long viewerId) {
        Object data = built.data();
        if (data instanceof GroupBuyDataView d) {
            return new GroupBuyDataView(d.items(), sales.groupBuyOpen());
        }
        if (viewerId == null) {
            return data;
        }
        return switch (data) {
            case PostListDataView d -> {
                List<PostFeedRowView> all = new ArrayList<>(d.items());
                if (d.periods() != null) {
                    d.periods().values().forEach(all::addAll);
                }
                if (d.tagged() != null) {
                    d.tagged().values().forEach(all::addAll);
                }
                PostFeedRows.Overlay o = rows.overlay(all, viewerId);
                yield new PostListDataView(o.apply(d.items()), mapLists(d.periods(), o::apply), mapLists(d.tagged(), o::apply));
            }
            case HighlightDataView d -> {
                PostFeedRows.Overlay o = rows.overlay(d.picks().stream().map(HighlightPickView::post).toList(), viewerId);
                yield new HighlightDataView(d.picks().stream().map(p -> new HighlightPickView(p.id(), o.apply(p.post()), p.title(), p.summary(), p.imageUrl())).toList());
            }
            case BoardCardsDataView d -> {
                List<PostFeedRowView> all = new ArrayList<>();
                for (BoardCardView c : d.cards()) {
                    if (c.lead() != null) {
                        all.add(c.lead());
                    }
                    all.addAll(c.items());
                }
                PostFeedRows.Overlay o = rows.overlay(all, viewerId);
                yield new BoardCardsDataView(d.cards().stream().map(c -> new BoardCardView(c.board(), o.apply(c.lead()), o.apply(c.items()))).toList());
            }
            case HotDealsDataView d -> new HotDealsDataView(rows.forViewer(d.items(), viewerId), d.more());
            case IrobitTalkDataView d -> irobitTalk.forViewer(d, viewerId); // 차단한 회원의 아바타·답 빼기
            case ItemsDataView d when built.leaders() != null -> {
                @SuppressWarnings("unchecked")
                List<GroupRowView> items = (List<GroupRowView>) d.items();
                yield new ItemsDataView(groups.withMine(items, built.leaders(), viewerId));
            }
            case null, default -> data;
        };
    }

    /** 가젯 하나의 데이터(보는 사람 없이 — {@code ctx.viewerId()} 는 null) */
    private GadgetData compute(GadgetSpec g, Ctx ctx) {
        JsonNode config = g.config();
        Object data;
        boolean empty;
        List<Long> leaders = null;
        switch (g.type()) {
            case GadgetKinds.AD -> {
                // 광고: 화면이 GET /api/ads 로 채우고 비었는지도 화면이 정한다 — 서버는 광고가 없을 때 할 일만 싣는다(ad-gadget-fallback-contract)
                data = adFallback(config, ctx);
                empty = false;
            }
            case GadgetKinds.BOARD_BODY, GadgetKinds.AD_TEXT_LINE, GadgetKinds.TIPS_HEADLINE, GadgetKinds.TIPS_LATEST, GadgetKinds.TIPS_POPULAR,
                 GadgetKinds.TIPS_TAGS, GadgetKinds.POINT_GAMES, GadgetKinds.STOCK_STRIP, GadgetKinds.LAB_SCHEDULE, GadgetKinds.AI_VERIFY,
                 GadgetKinds.PIONEER_RECRUIT, GadgetKinds.ECONOMY_SCHEDULE, GadgetKinds.STOCK_CHAT -> {
                // 본문: 화면이 그 자리에 게시판 목록·글 보기를 그린다 · 광고: 화면이 GET /api/ads 로 채우고 비었는지도 화면이 정한다
                // 매거진 4종(/tips 시스템 페이지): 화면이 GET /api/tips · /api/tips/posts 로 채운다
                // 포인트 게임: 두 입구는 고정이고 오늘 남은 룰렛 횟수는 회원마다 달라 화면이 GET /api/me/point-games/roulette 로 받는다(point-games-contract)
                // 주식 띠: 화면이 공개 API GET /api/stock/night · /api/stock/day · /api/stock/sentiment 로 직접 받는다
                // 개척자 모집 중: 화면이 GET /api/pioneers/recruiting 을 직접 부른다(pioneer-history-contract)
                // 경제 일정: 화면이 공개 API GET /api/stock/events 를 직접 부른다
                // 지금 채팅 중(PC 전용): 화면이 GET /api/stock/chat/summary · /api/stock/chat 을 직접 부른다(irobit-talk-contract)
                // AI·로봇 연구소 2종(마감 일정·AI 답 검증소): 서버 데이터 없음 — 일정은 화면의 정적 목록, 검증소는 서버 API 전까지 빈 상태(개발 서버만 목업)
                data = null;
                empty = false;
            }
            case GadgetKinds.IROBIT_TALK -> {
                // IROBIT 한 줄 토크: 주제마다 지금 걸린 질문(질문 없는 주제는 빠지고, 하나도 없으면 비었다)
                IrobitTalkDataView d = irobitTalk.build(config, ctx.s(), ctx.now());
                data = d;
                empty = d.topics().isEmpty();
            }
            case "POST_LIST" -> {
                PostListDataView d = postList(config, ctx);
                data = d;
                // 기간 탭이면 세 기간이 모두 빌 때만 비었다(실시간만 비어도 다른 탭에 글이 있다)
                empty = d.periods() == null ? d.items().isEmpty() : d.periods().values().stream().allMatch(List::isEmpty);
            }
            case "HIGHLIGHT" -> {
                HighlightDataView d = highlight(config, ctx);
                data = d;
                empty = d.picks().isEmpty();
            }
            case "GALLERY" -> {
                List<GalleryItemView> items = gallery(config, ctx);
                data = new ItemsDataView(items);
                empty = items.isEmpty();
            }
            case "BOARD_CARDS" -> {
                BoardCardsDataView d = boardCards(config, ctx);
                data = d;
                empty = d.cards().isEmpty();
            }
            case "GROUPS" -> {
                GadgetConfigs.Count limit = GadgetConfigs.count("GROUPS");
                int count = HomeLayoutJson.number(config, "count", limit.initial(), limit.min(), limit.max());
                // 공용 줄(내 상태 null) + 줄마다 모임장 — 내 상태는 꺼낸 뒤 덧입힌다(overlay)
                GroupQueryService.TrendingShared trending = groups.trendingShared();
                List<GroupRowView> items = trending.rows().stream().limit(count).toList();
                leaders = trending.leaderIds().stream().limit(count).toList();
                data = new ItemsDataView(items);
                empty = items.isEmpty();
            }
            case "QUICK_LINKS" -> {
                List<JsonNode> items = new ArrayList<>();
                JsonNode raw = config == null ? null : config.get("items");
                if (raw != null && raw.isArray()) {
                    raw.forEach(items::add);
                }
                data = new ItemsDataView(items);
                empty = items.isEmpty();
            }
            case "NOTICE_TEXT" -> {
                String text = HomeLayoutJson.text(config, "text", "");
                data = new NoticeTextDataView(text, HomeLayoutJson.text(config, "format", "PLAIN"));
                empty = text.isBlank();
            }
            case "GROUP_BUY" -> {
                GroupBuyDataView d = groupBuy(config);
                data = d;
                empty = d.items().isEmpty();
            }
            case GadgetKinds.HOT_DEALS -> {
                HotDealsDataView d = hotDeals(config, ctx);
                data = d;
                empty = d.items().isEmpty();
            }
            case GadgetKinds.ADULT_POSTS -> {
                // 19금 전용 가젯(성인만 여기에 온다 — view 가 막는다) — 고른 성인 전용 게시판 글 목록
                PostListDataView d = adultPosts(config, ctx);
                data = d;
                empty = d.items().isEmpty();
            }
            default -> {
                data = null;
                empty = true;
            }
        }
        return new GadgetData(data, empty, leaders);
    }

    // ── AD(광고가 없을 때) ─────────────────────────────────────────────────

    /**
     * 같은 화면에서 그 하이라이트 곳을 이미 보이는 하이라이트 가젯의 글 수 — 그 곳을 쓰는(PC·모바일 어느 쪽이든 보이는) 하이라이트 가젯 중 가장 많은 {@code count}.
     * 광고 가젯의 글 하나 자동(HIGHLIGHT)이 이 다음 것을 고른다(같은 글이 두 번 보이지 않게).
     */
    private static int highlightTaken(List<GadgetSpec> specs, String place) {
        GadgetConfigs.Count limit = GadgetConfigs.count("HIGHLIGHT");
        return specs.stream()
                .filter(s -> "HIGHLIGHT".equals(s.type()) && (s.desktop() || s.mobile()) && place.equals(GadgetConfigs.highlightPlace(s.config())))
                .mapToInt(s -> HomeLayoutJson.number(s.config(), limit.field(), limit.initial(), limit.min(), limit.max()))
                .max().orElse(0);
    }

    /** 광고 가젯의 「광고가 없을 때」 — 설정이 FALLBACK 이어도 그려 줄 것이 없으면 HIDE 로 낸다 */
    private AdFallbackDataView adFallback(JsonNode config, Ctx ctx) {
        String whenEmpty = GadgetConfigs.adWhenEmpty(config);
        if (!GadgetConfigs.WHEN_EMPTY_FALLBACK.equals(whenEmpty)) {
            return new AdFallbackDataView(whenEmpty, null);
        }
        JsonNode fb = GadgetConfigs.adFallback(config);
        AdFallbackView view = null;
        if (fb != null) {
            String kind = fb.get("kind").asString();
            String href = HomeLayoutJson.text(fb, "href", null);
            switch (kind) {
                case GadgetConfigs.FALLBACK_ABOUT, GadgetConfigs.FALLBACK_QUIET -> view = new AdFallbackView(kind, null, null, null, null);
                case GadgetConfigs.FALLBACK_IMAGE -> view = new AdFallbackView(kind, HomeLayoutJson.text(fb, "imageUrl", null), href, null, null);
                case GadgetConfigs.FALLBACK_TEXT -> view = new AdFallbackView(kind, null, href, HomeLayoutJson.text(fb, "text", ""), null);
                case GadgetConfigs.FALLBACK_POST -> {
                    AdFallbackPostView post = GadgetConfigs.FALLBACK_SOURCE_NOTICE.equals(fb.get("source").asString()) ? latestNotice(ctx) : highlightPost(ctx);
                    view = post == null ? null : new AdFallbackView(kind, null, post.href(), null, post);
                }
                default -> {
                }
            }
        }
        return view == null ? new AdFallbackDataView(GadgetConfigs.WHEN_EMPTY_HIDE, null) : new AdFallbackDataView(whenEmpty, view);
    }

    /** 화면의 하이라이트 곳에서 노출 중인 것(노출 켬 · 기간 안 · 글이 보임) 중 이미 보이는 수 다음 것, 없으면 첫째 */
    private AdFallbackPostView highlightPost(Ctx ctx) {
        int taken = ctx.highlightTaken();
        List<HighlightPicks.Pick> picks = highlightPicks.showing(highlightPicks.resolve(ctx.place()), ctx.s(), ctx.now(), null, null, taken + 1);
        if (picks.isEmpty()) {
            return null;
        }
        HighlightPicks.Pick p = picks.size() > taken ? picks.get(taken) : picks.getFirst();
        PostFeedRowView post = p.post();
        String custom = p.highlight().getTitle();
        // 운영자 노출 제목도 보여 줄 때 금지어를 가린다(글 제목은 줄 만들기가 이미 가렸다 — 공지 게시판 글은 그대로)
        String title = custom == null || custom.isBlank() ? post.title() : blockedWords.forPost(ctx.s(), boardIdOf(post)).text(custom);
        String image = p.imageUrl() != null ? p.imageUrl() : post.thumbnailUrl();
        return fallbackPost(post, title, image, GadgetConfigs.FALLBACK_SOURCE_HIGHLIGHT);
    }

    /** 공지 게시판(slug notice — 켜짐 · 소모임 아님, 공지 띠와 같은 판정)의 최신 글 하나 — 없으면 null */
    private AdFallbackPostView latestNotice(Ctx ctx) {
        EffectiveBoard notice = ctx.s().board(SiteNoticeBars.NOTICE_BOARD_SLUG).filter(b -> b.active() && !BoardFields.KIND_GROUP.equals(b.kind())).orElse(null);
        if (notice == null) {
            return null;
        }
        PostFeedRowView post = latest(List.of(notice.id()), 1, ctx).stream().filter(r -> r.hiddenReason() == null).findFirst().orElse(null);
        return post == null ? null : fallbackPost(post, post.title(), post.thumbnailUrl(), GadgetConfigs.FALLBACK_SOURCE_NOTICE);
    }

    private static AdFallbackPostView fallbackPost(PostFeedRowView post, String title, String image, String source) {
        return new AdFallbackPostView(post.id(), title, image, "/posts/" + post.id(), source, post.board() == null ? null : post.board().name(),
                post.board() == null ? null : post.board().nameEn());
    }

    private static Long boardIdOf(PostFeedRowView post) {
        try {
            return post.board() == null || post.board().id() == null ? null : Long.valueOf(post.board().id());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ── POST_LIST ───────────────────────────────────────────────────────────

    private PostListDataView postList(JsonNode config, Ctx ctx) {
        PostListDataView d = postListRows(config, ctx);
        // 카드형(cardStyle EACH·ONE) — 글 카드마다 본문 첫 줄을 보인다(사용자 2026-12-11 「목업 문장 — 서버 연결」): 모든 줄에 본문 앞부분 글자를 한 번에 읽어 싣는다
        if (!GadgetConfigs.CARD_STYLE_BASIC.equals(HomeLayoutJson.text(config, "cardStyle", GadgetConfigs.CARD_STYLE_BASIC))) {
            return withExcerpts(d);
        }
        if (!GadgetConfigs.LEAD_THUMB.equals(HomeLayoutJson.text(config, "lead", null))) {
            return d;
        }
        // 첫 글 작은 사진 줄(home-news-contract) — 사진 줄이 되는 글에만 본문 앞부분 글자: 첫 글 + 모바일 쪽 넘기기면 쪽마다 첫 글(사용자 2026-11-15).
        // 목록 조회에 본문을 끼우지 않고 그 글들만 따로 읽는다(쪽 수 최대 3 — 글 셋까지)
        int pages = Math.clamp(config.path("mobilePages").asInt(1), 1, 3);
        int pageSize = Math.clamp(config.path("mobilePageSize").asInt(5), 3, 10);
        Map<String, String> read = new LinkedHashMap<>();
        BiFunction<List<PostFeedRowView>, Integer, List<PostFeedRowView>> lead = (list, leads) -> {
            if (list == null || list.isEmpty()) {
                return list;
            }
            List<PostFeedRowView> out = new ArrayList<>(list);
            for (int k = 0; k < leads; k++) {
                int i = k * pageSize;
                if (i >= out.size()) {
                    break;
                }
                PostFeedRowView row = out.get(i);
                String excerpt = read.computeIfAbsent(row.id(), id -> excerptOf(row)); // 같은 글이면 한 번만 읽는다
                if (excerpt != null) {
                    out.set(i, row.withExcerpt(excerpt));
                }
            }
            return List.copyOf(out);
        };
        Map<String, List<PostFeedRowView>> periods = mapLists(d.periods(), list -> lead.apply(list, 1)); // 기간 탭 목록은 쪽 넘기기를 쓰지 않는다
        int leads = periods == null ? pages : 1;
        // 태그 탭 목록은 「전체」 목록과 같은 규칙(post-tags-contract — 첫 글 사진 줄·모바일 쪽 넘기기 그대로)
        Map<String, List<PostFeedRowView>> tagged = mapLists(d.tagged(), list -> lead.apply(list, leads));
        return new PostListDataView(lead.apply(d.items(), leads), periods, tagged);
    }

    /** 이름 → 글 줄 맵의 줄마다 {@code fn} 을 건다(차례 그대로) — null 이면 null */
    private static Map<String, List<PostFeedRowView>> mapLists(Map<String, List<PostFeedRowView>> in, Function<List<PostFeedRowView>, List<PostFeedRowView>> fn) {
        if (in == null) {
            return null;
        }
        Map<String, List<PostFeedRowView>> out = new LinkedHashMap<>();
        in.forEach((k, v) -> out.put(k, fn.apply(v)));
        return out;
    }

    /**
     * 목록·기간 탭·태그 탭의 모든 줄에 본문 앞부분 글자를 싣는다 — 줄에 나온 글을 한 번에 읽는다(같은 글은 한 번, 가려진 글·19금 글은 읽지 않는다 — {@link #excerptOf} 와 같은 규칙)
     */
    private PostListDataView withExcerpts(PostListDataView d) {
        Map<Long, PostFeedRowView> wanted = new LinkedHashMap<>();
        Consumer<List<PostFeedRowView>> collect = list -> {
            if (list != null) {
                list.stream().filter(r -> r.hiddenReason() == null && !r.adult() && r.excerpt() == null).forEach(r -> wanted.putIfAbsent(Long.parseLong(r.id()), r));
            }
        };
        collect.accept(d.items());
        if (d.periods() != null) {
            d.periods().values().forEach(collect);
        }
        if (d.tagged() != null) {
            d.tagged().values().forEach(collect);
        }
        if (wanted.isEmpty()) {
            return d;
        }
        Map<String, String> text = new HashMap<>();
        for (PostEntity p : posts.findAllById(wanted.keySet())) {
            String excerpt = blockedWords.forPost(p.getBoardId()).text(TipsService.excerpt(p.plainContent()));
            if (excerpt != null) {
                text.put(Long.toString(p.getId()), excerpt);
            }
        }
        Function<List<PostFeedRowView>, List<PostFeedRowView>> fill = list -> list == null ? null
                : list.stream().map(r -> r.excerpt() == null && text.containsKey(r.id()) ? r.withExcerpt(text.get(r.id())) : r).toList();
        return new PostListDataView(fill.apply(d.items()), mapLists(d.periods(), fill), mapLists(d.tagged(), fill));
    }

    /** 글 하나의 본문 앞부분 글자(팁 묶음 요약과 같은 다듬기 — {@link TipsService#excerpt}) — 가려진 글·19금 글은 읽지 않고 null */
    private String excerptOf(PostFeedRowView row) {
        if (row.hiddenReason() != null || row.adult()) {
            return null;
        }
        return posts.findById(Long.parseLong(row.id())).map(p -> blockedWords.forPost(p.getBoardId()).text(TipsService.excerpt(p.plainContent()))).orElse(null);
    }

    private PostListDataView postListRows(JsonNode config, Ctx ctx) {
        int count = HomeLayoutJson.number(config, "count", 10, 1, 30);
        Set<String> slugs = boardSlugs(config, ctx);
        // 뺄 게시판(home-news-contract) — 대상이 ALL 일 때만. 다른 범위(FOLDER·BOARD 가 전체로 풀린 경우 포함)는 무시한다
        Set<String> exclude = GadgetConfigs.ALL.equals(GadgetConfigs.scope(config)) ? Set.copyOf(GadgetConfigs.excludeBoards(config)) : Set.of();
        String sort = HomeLayoutJson.text(config, "sort", "LATEST");
        List<String> tabs = GadgetConfigs.tagTabs(config); // 태그 탭(post-tags-contract) — 비면 tagged 없음
        // 말머리로 거르기 — 이름 비교 열쇠, 비면 거르지 않음(게시판마다 말머리 id 가 달라 이름으로 맞춘다)
        Set<String> prefixKeys = GadgetConfigs.prefixNames(config).stream().map(GadgetConfigs::prefixKey).collect(Collectors.toSet());
        return switch (sort) {
            case "POPULAR" -> {
                List<PostFeedRowView> realtime = ranked("REALTIME", slugs, exclude, prefixKeys, ctx);
                if (HomeLayoutJson.flag(config, "periodTabs")) {
                    // 기간 탭과 태그 탭은 함께 쓰지 않는다(공개 화면이 기간 탭을 고른다) — tagged 를 싣지 않는다
                    Map<String, List<PostFeedRowView>> periods = new LinkedHashMap<>();
                    for (String period : PERIODS) {
                        periods.put(period, ("REALTIME".equals(period) ? realtime : ranked(period, slugs, exclude, prefixKeys, ctx)).stream().limit(count).toList());
                    }
                    yield new PostListDataView(periods.get("REALTIME"), periods, null);
                }
                yield new PostListDataView(realtime.stream().limit(count).toList(), null, taggedFromPool(tabs, realtime, count));
            }
            case "VIEWS", "LIKES", "COMMENTS" -> {
                Comparator<PostFeedRowView> by = switch (sort) {
                    case "VIEWS" -> Comparator.comparingInt(PostFeedRowView::viewCount);
                    case "LIKES" -> Comparator.comparingInt(PostFeedRowView::likeCount);
                    default -> Comparator.comparingInt(PostFeedRowView::commentCount);
                };
                List<PostFeedRowView> pool = new ArrayList<>(ranked("WEEK", slugs, exclude, prefixKeys, ctx));
                pool.sort(by.reversed());
                yield new PostListDataView(pool.stream().limit(count).toList(), null, taggedFromPool(tabs, pool, count));
            }
            default -> {
                // 최신글 — 전체 범위(켜짐 · 최신글 가젯 노출 금지 아님)의 게시판 ID 목록에서 뺄 게시판을 덜어 질의한다(질의가 count 만큼 채운다)
                List<Long> ids = boardIds(slugs, ctx);
                if (!exclude.isEmpty()) {
                    Set<Long> drop = exclude.stream().map(slug -> ctx.s().board(slug).map(EffectiveBoard::id).orElse(null)).filter(Objects::nonNull)
                            .collect(Collectors.toSet());
                    ids = ids.stream().filter(id -> !drop.contains(id)).toList();
                }
                List<Long> prefixIds = prefixIds(ids, prefixKeys, ctx); // null = 거르지 않음 · 빈 목록 = 맞는 말머리가 없어 글 없음
                List<Long> talkIds = talkPrefixIds(ids, ctx); // 한 줄 토크 질문 글은 최신글에서 뺀다(홈 한 줄 토크 가젯이 따로 보인다, 사용자 2026-12-14)
                Map<String, List<PostFeedRowView>> tagged = null;
                if (!tabs.isEmpty()) {
                    tagged = new LinkedHashMap<>();
                    for (String tab : tabs) {
                        List<PostRowData> found = feeds.latestTagged(ids, PostTags.key(tab), prefixIds, talkIds, count, false, ctx.now()); // 19금 글은 성인이어도 뺀다
                        tagged.put(tab, rows.of(found, ctx.s(), ctx.now(), ctx.viewerId()));
                    }
                }
                List<PostRowData> found = feeds.latestWithPrefixes(ids, prefixIds, talkIds, count, false, ctx.now()); // 말머리로 거르지 않으면 최신글(latest)과 같다
                yield new PostListDataView(rows.of(found, ctx.s(), ctx.now(), ctx.viewerId()), null, tagged);
            }
        };
    }

    /**
     * 순위 줄(정렬을 마친 차례)에서 태그마다 그 태그가 달린 글만 골라 {@code count} 개까지(post-tags-contract) — 태그는 줄 전체에 한 번 읽는다. 탭이 없으면 null
     */
    private Map<String, List<PostFeedRowView>> taggedFromPool(List<String> tabs, List<PostFeedRowView> pool, int count) {
        if (tabs.isEmpty()) {
            return null;
        }
        Map<Long, List<String>> tagsOf = tagStore.of(pool.stream().map(r -> Long.parseLong(r.id())).toList());
        Map<String, List<PostFeedRowView>> out = new LinkedHashMap<>();
        for (String tab : tabs) {
            String key = PostTags.key(tab);
            out.put(tab, pool.stream()
                    .filter(r -> tagsOf.getOrDefault(Long.parseLong(r.id()), List.of()).stream().anyMatch(t -> PostTags.key(t).equals(key)))
                    .limit(count).toList());
        }
        return out;
    }

    /** 대상 게시판의 IROBIT 한 줄 토크 말머리 id(꺼진 것 포함 — 예전 질문도 뺀다) */
    private static List<Long> talkPrefixIds(List<Long> boardIds, Ctx ctx) {
        return boardIds.stream().map(id -> ctx.s().board(id).orElse(null)).filter(Objects::nonNull)
                .flatMap(b -> b.prefixes().stream())
                .filter(p -> IrobitTalk.PREFIX.equals(p.commonKey()))
                .map(BoardPrefixInfo::id).toList();
    }

    /**
     * 말머리로 거르기의 말머리 id — 대상 게시판({@code boardIds})의 말머리(꺼진 것 포함 — 예전 글도 든다) 중 이름 열쇠({@link GadgetConfigs#prefixKey})가 맞는 것.
     * 거르지 않으면({@code prefixKeys} 빔) null, 맞는 말머리가 하나도 없으면 빈 목록(글 없음).
     */
    private static List<Long> prefixIds(List<Long> boardIds, Set<String> prefixKeys, Ctx ctx) {
        if (prefixKeys.isEmpty()) {
            return null;
        }
        return boardIds.stream().map(id -> ctx.s().board(id).orElse(null)).filter(Objects::nonNull)
                .flatMap(b -> b.prefixes().stream())
                .filter(p -> prefixKeys.contains(GadgetConfigs.prefixKey(p.name())))
                .map(BoardPrefixInfo::id).toList();
    }

    /**
     * 인기글 스냅샷의 한 기간(최대 {@value #POPULAR_POOL}줄 — 배치가 미리 계산한 순위) — 게시판을 정했으면 그 게시판 글만, 뺄 게시판({@code exclude})의 글은 뺀다.
     * 말머리로 거르면({@code prefixKeys} 가 있으면) 줄의 말머리 이름이 그중 하나인 글만(말머리 없는 글·가려진 글은 빠진다). 거른 뒤의 줄에서 부르는 쪽이 {@code count} 만큼 자른다
     */
    private List<PostFeedRowView> ranked(String period, Set<String> slugs, Set<String> exclude, Set<String> prefixKeys, Ctx ctx) {
        List<PostFeedRowView> items = popular.popular(period, "1", String.valueOf(POPULAR_POOL), ctx.viewerId()).items();
        return items.stream()
                .filter(r -> slugs == null || r.board() != null && slugs.contains(r.board().slug()))
                .filter(r -> exclude.isEmpty() || r.board() == null || !exclude.contains(r.board().slug()))
                .filter(r -> prefixKeys.isEmpty() || r.prefix() != null && prefixKeys.contains(GadgetConfigs.prefixKey(r.prefix().name())))
                .toList();
    }

    /** 최신글 — 최신글 전체와 같은 게시판 범위(켜짐 · 최신글 가젯 노출 금지 아님), 또는 정한 게시판. 19금 글은 성인이어도 뺀다(adult-board-contract) */
    private List<PostFeedRowView> latest(List<Long> boardIds, int count, Ctx ctx) {
        List<PostRowData> found = feeds.latest(boardIds, null, count, false, ctx.now());
        return rows.of(found, ctx.s(), ctx.now(), ctx.viewerId());
    }

    // ── ADULT_POSTS ─────────────────────────────────────────────────────────

    /**
     * 19금 전용 가젯(adult-board-contract) — 설정 {@code boards}(성인 전용 게시판 slug — 없거나 꺼졌거나 성인 전용이 아닌 게시판은 건너뛰고, 비면 켜진 성인 전용 게시판 전부)의
     * 최신 글 {@code count}(기본 {@value GadgetKinds#ADULT_POSTS_COUNT_DEFAULT}, 1~{@value GadgetKinds#ADULT_POSTS_COUNT_MAX})개 — 19금 글을 넣는다. 성인만 부른다.
     */
    private PostListDataView adultPosts(JsonNode config, Ctx ctx) {
        List<EffectiveBoard> all = ctx.s().boards().stream().filter(b -> b.active() && b.adultOnly()).toList();
        List<String> picked = GadgetKinds.adultPostsBoards(config);
        List<EffectiveBoard> boards = picked.isEmpty() ? all
                : picked.stream().map(slug -> ctx.s().board(slug).orElse(null)).filter(Objects::nonNull).filter(b -> b.active() && b.adultOnly()).toList();
        if (boards.isEmpty() && !picked.isEmpty()) {
            boards = all; // 고른 게시판이 하나도 남지 않으면 거르지 않는다(핫딜 가젯과 같다)
        }
        if (boards.isEmpty()) {
            return new PostListDataView(List.of(), null, null);
        }
        List<PostRowData> found = feeds.latest(boards.stream().map(EffectiveBoard::id).toList(), null, GadgetKinds.adultPostsCount(config), true, ctx.now());
        return new PostListDataView(rows.of(found, ctx.s(), ctx.now(), ctx.viewerId()), null, null);
    }

    // ── HIGHLIGHT · GALLERY · BOARD_CARDS ───────────────────────────────────

    private HighlightDataView highlight(JsonNode config, Ctx ctx) {
        GadgetConfigs.Count limit = GadgetConfigs.count("HIGHLIGHT");
        int count = HomeLayoutJson.number(config, "count", limit.initial(), limit.min(), limit.max());
        // 설정의 곳(V161 — 없거나 모르는 곳이면 home)의 노출 중인 하이라이트(tips-contract 「결정」)
        String place = highlightPicks.resolve(GadgetConfigs.highlightPlace(config));
        List<HighlightPickView> picks = highlightPicks.showing(place, ctx.s(), ctx.now(), ctx.viewerId(), null, count).stream()
                .map(p -> new HighlightPickView(Long.toString(p.highlight().getId()), p.post(), p.highlight().getTitle(), p.highlight().getSummary(), p.imageUrl()))
                .toList();
        return new HighlightDataView(picks);
    }

    private List<GalleryItemView> gallery(JsonNode config, Ctx ctx) {
        int count = HomeLayoutJson.number(config, "count", 6, 1, 24);
        // 19금 글은 누구에게나 빼므로 질의에서 거른다(성인 아님 = false). 썸네일 = 첫 이미지, 없으면 YouTube 영상(PostThumbnails) — 영상만 있는 글도 든다
        List<PostRowData> withImage = feeds.latest(boardIds(boardSlugs(config, ctx), ctx), null, Math.min(count * 8, 200), false, ctx.now()).stream()
                .filter(r -> !Boolean.TRUE.equals(r.adult())).toList();
        return rows.of(withImage, ctx.s(), ctx.now(), ctx.viewerId()).stream()
                .filter(r -> r.thumbnailUrl() != null)
                .limit(count)
                .map(r -> new GalleryItemView(r.id(), r.title(), r.thumbnailUrl(), null,
                        new GalleryItemView.BoardRef(r.board().slug(), r.board().name(), r.board().nameEn()), r.likeCount(), r.createdAt(),
                        r.prefix() == null ? null : r.prefix().name()))
                .toList();
    }

    private BoardCardsDataView boardCards(JsonNode config, Ctx ctx) {
        int perBoard = HomeLayoutJson.number(config, "perBoard", 4, 1, 10);
        Set<String> slugs = boardSlugs(config, ctx);
        List<EffectiveBoard> boards = slugs != null
                ? slugs.stream().map(slug -> ctx.s().board(slug).orElse(null)).filter(Objects::nonNull).toList()
                : ctx.s().boards().stream().filter(b -> b.active() && !b.adultOnly() && !BoardFields.KIND_GROUP.equals(b.kind())).limit(BOARD_CARDS_DEFAULT).toList();
        boards = boards.stream().filter(b -> !b.adultOnly()).toList(); // 성인 전용 게시판은 카드로 내지 않는다(그 글은 게시판 안에서만 — V226)
        List<BoardCardView> cards = new ArrayList<>();
        for (EffectiveBoard b : boards) {
            List<PostFeedRowView> latest = latest(List.of(b.id()), perBoard + 1, ctx);
            PostFeedRowView picked = latest.stream().filter(r -> r.thumbnailUrl() != null).findFirst().orElse(latest.isEmpty() ? null : latest.getFirst());
            List<PostFeedRowView> items = latest.stream().filter(r -> r != picked).limit(perBoard).toList();
            // 대표 글은 제목 한 줄 + 본문 한 줄(사용자 2026-11-15) — 본문 앞부분 글자(excerpt)를 싣는다
            String excerpt = picked == null ? null : excerptOf(picked);
            PostFeedRowView lead = excerpt == null ? picked : picked.withExcerpt(excerpt);
            cards.add(new BoardCardView(new BoardCardView.Board(b.slug(), b.name(), b.nameEn(), b.color(), b.investmentNotice()), lead, items));
        }
        return new BoardCardsDataView(cards);
    }

    // ── GROUP_BUY ───────────────────────────────────────────────────────────

    /** 모집 중인 공개 공구(목록 진행 탭과 같은 거름) — 설정 {@code count}·{@code sort}({@link GadgetKinds#groupBuyCount}·{@link GadgetKinds#groupBuySort}) + 판매 스위치 */
    GroupBuyDataView groupBuy(JsonNode config) {
        GroupBuyMemberService.RecruitingOrder order = GroupBuyMemberService.RecruitingOrder.valueOf(GadgetKinds.groupBuySort(config));
        return new GroupBuyDataView(groupBuys.recruiting(GadgetKinds.groupBuyCount(config), order), sales.groupBuyOpen());
    }

    // ── HOT_DEALS ───────────────────────────────────────────────────────────

    /**
     * 진행 중인 핫딜(hotdeal-contract 「가젯 HOT_DEALS 설정」, 규칙 8) — 설정 {@code boards}(핫딜 게시판 slug — 없거나 꺼졌거나 핫딜이 아닌 게시판은 건너뛰고, 비면 켜진 핫딜 게시판 전부)에서
     * ACTIVE(의심·종료·기간 종료 제외)·공개 글을 {@code sort}·{@code count} 대로. 광고 숨김과 무관하다. 줄은 섞인 목록 줄 + {@code deal}.
     * 「더 보기」 = 고른 첫 핫딜 게시판, 고르지 않았으면 켜진 핫딜 게시판의 첫째(게시판 차례), 없으면 null.
     */
    public HotDealsDataView hotDeals(JsonNode config, Long viewerId) {
        return hotDeals(config, new Ctx(catalog.snapshot(), Instant.now(), viewerId, false, null, null, false, HighlightPlaces.HOME, 0)); // 19금 글은 성인이어도 뺀다(핫딜 게시판은 19금이 없다)
    }

    HotDealsDataView hotDeals(JsonNode config, Ctx ctx) {
        List<EffectiveBoard> all = ctx.s().boards().stream().filter(EffectiveBoard::active).filter(DealWriter::dealBoard).toList();
        List<String> picked = GadgetKinds.hotDealsBoards(config);
        List<EffectiveBoard> boards = picked.isEmpty() ? all
                : picked.stream().map(slug -> ctx.s().board(slug).orElse(null)).filter(Objects::nonNull).filter(EffectiveBoard::active).filter(DealWriter::dealBoard)
                .toList();
        if (boards.isEmpty() && !picked.isEmpty()) {
            boards = all; // 고른 게시판이 하나도 남지 않으면 거르지 않는다(글 목록 가젯과 같다)
        }
        HotDealsDataView.More more = boards.isEmpty() ? null : new HotDealsDataView.More("/boards/" + boards.get(0).slug());
        DealQueries.GadgetSort sort = DealQueries.GadgetSort.valueOf(GadgetKinds.hotDealsSort(config));
        List<Long> ids = dealQueries.gadgetDealIds(boards.stream().map(EffectiveBoard::id).toList(), sort, dealSettings.current().autoExpireDays(), ctx.now(),
                GadgetKinds.hotDealsCount(config));
        Map<Long, PostRowData> found = feeds.visibleRows(ids, false, ctx.now()).stream().collect(Collectors.toMap(PostRowData::id, Function.identity()));
        List<PostRowData> ordered = ids.stream().map(found::get).filter(Objects::nonNull).toList();
        return new HotDealsDataView(rows.of(ordered, ctx.s(), ctx.now(), ctx.viewerId()), more);
    }

    // ── 게시판 고르기 ───────────────────────────────────────────────────────

    /**
     * 대상 게시판(slug, 차례) — {@code ALL} 은 null(거르지 않음), {@code FOLDER} 는 페이지 기준 폴더의 켜진 게시판(없으면 null),
     * {@code PICK} 은 설정 {@code boardIds} 중 켜진 게시판(하나도 남지 않으면 null). 차례는 설정·폴더 차례
     */
    private static Set<String> boardSlugs(JsonNode config, Ctx ctx) {
        String scope = GadgetConfigs.scope(config);
        if (GadgetConfigs.ALL.equals(scope)) {
            return null;
        }
        if (GadgetConfigs.FOLDER.equals(scope)) {
            return ctx.folder();
        }
        if (GadgetConfigs.BOARD.equals(scope)) {
            return ctx.board() == null ? null : Set.of(ctx.board());
        }
        Set<String> out = new java.util.LinkedHashSet<>();
        for (String slug : HomeLayoutJson.texts(config, "boardIds")) {
            ctx.s().board(slug).filter(b -> b.active() && !b.adultOnly()).ifPresent(b -> out.add(b.slug())); // 성인 전용 게시판은 빼고(V226)
        }
        return out.isEmpty() ? null : out;
    }

    /** 정한 게시판의 ID, 정하지 않았으면 최신글 전체와 같은 범위(켜짐 · 최신글 가젯 노출 금지 아님) */
    private static List<Long> boardIds(Set<String> slugs, Ctx ctx) {
        if (slugs != null) {
            return slugs.stream().map(slug -> ctx.s().board(slug).map(EffectiveBoard::id).orElse(null)).filter(Objects::nonNull).toList();
        }
        return ctx.s().boards().stream().filter(b -> b.active() && !b.adultOnly() && !b.excludedFrom(BoardGadget.LATEST)).map(EffectiveBoard::id).toList();
    }

    /**
     * 한 요청 동안 같이 쓰는 값
     *
     * @param folder 가젯 페이지 기준 폴더의 켜진 게시판 slug — 홈이거나 없으면 null(대상 {@code FOLDER} 는 전체)
     * @param adult  보는 사람에게 성인 전용 게시판이 열려 있는가({@link AdultBoardGate#open} — 성인 + 접근 켜짐 + 핀 확인) —19금 전용 가젯({@code ADULT_POSTS})만 본다(다른 글 목록 가젯은 성인이어도 19금 글을 뺀다)
     * @param board  게시판 레이아웃이 그리는 게시판 slug(켜진 게시판) — 게시판 레이아웃이 아니면 null(대상 {@code BOARD} 는 전체)
     * @param place  이 화면의 하이라이트 곳(홈·게시판 레이아웃 home · 가젯 페이지 그 키) — 광고 가젯의 글 하나 자동(HIGHLIGHT)
     * @param highlightTaken 같은 화면에서 그 곳을 이미 보이는 하이라이트 가젯의 글 수({@link #highlightTaken})
     */
    private record Ctx(BoardCatalogSnapshot s, Instant now, Long viewerId, boolean adult, Set<String> folder, String board, boolean cached, String place,
                       int highlightTaken) {

        /** 같은 값에서 보는 사람만 뺀 것 — 가젯 데이터는 이것으로 만든다(성인 여부·대상 게시판은 남는다) */
        Ctx shared() {
            return new Ctx(s, now, null, adult, folder, board, cached, place, highlightTaken);
        }
    }

    /** 캐시에 담는 가젯 데이터 — {@code leaders} 는 소모임 가젯의 줄마다 모임장(내 상태 덧입힘용, 그 밖에는 null) */
    private record GadgetData(Object data, boolean empty, List<Long> leaders) {
    }

    /** 캐시에 담는 홈 배치 */
    private record Layout(HomeGridLayout layout, List<GadgetSpec> specs) {
    }

    /** 캐시에 담는 가젯 페이지 — 머리 · 배치 · 기준 폴더 게시판(켜짐 판정은 요청마다 게시판 사본으로) */
    private record PageLayout(String pageKey, String name, String nameEn, String description, boolean writeButton, boolean mobileLook, HomeGridLayout layout,
                              List<GadgetSpec> specs, List<String> folderSlugs) {
    }

    /** 캐시에 담는 게시판 레이아웃 */
    private record BoardLayout(BoardLayoutResponse.Screens screens, HomeGridLayout layout, List<GadgetSpec> specs) {
    }
}
