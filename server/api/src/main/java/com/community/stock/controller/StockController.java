package com.community.stock.controller;

import com.community.auth.dto.AuthUser;
import com.community.stock.dto.request.StockVoteRequest;
import com.community.stock.dto.response.StockBoardView;
import com.community.stock.dto.response.StockBoardsView;
import com.community.stock.dto.response.StockBuzzView;
import com.community.stock.dto.response.StockPopularView;
import com.community.stock.dto.response.StockVoteHistoryView;
import com.community.stock.dto.response.StockEventListView;
import com.community.stock.dto.response.StockIssueView;
import com.community.stock.dto.response.StockNightView;
import com.community.stock.dto.response.StockDisclosureListView;
import com.community.stock.dto.response.StockDisclosurePageView;
import com.community.stock.dto.response.StockSentimentView;
import com.community.stock.dto.response.StockRestListView;
import com.community.stock.dto.response.StockSeriesView;
import com.community.stock.dto.response.StockVoteResultView;
import com.community.stock.dto.response.StockVoteView;
import com.community.stock.dto.response.StockWatchlistView;
import com.community.stock.service.StockBoardService;
import com.community.stock.service.StockChatStockService;
import com.community.stock.service.StockCommunityService;
import com.community.stock.service.StockVoteHistoryService;
import com.community.stock.service.StockEventQueryService;
import com.community.stock.service.StockNightService;
import com.community.stock.service.StockRestService;
import com.community.stock.service.StockDisclosureService;
import com.community.stock.service.StockSentimentService;
import com.community.stock.service.StockSeriesService;
import com.community.stock.service.StockVoteService;
import com.community.stock.service.StockWatchlistService;
import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.exception.ErrorCode;
import com.community.zconfiguration.response.ApiResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 주식 페이지 API(user-web {@code /stock}, docs/features/stock-page-contract.md 「서버 1차」). 시세·차트·야간 추정·일정·투표 읽기·휴게소는 비회원도(SecurityConfig GET 허용),
 * 관심 항목·투표하기는 로그인 회원만(SecurityConfig 가 401, 쓰기는 CSRF). 시세 값은 관리자 서버의 수집기가 쓴 표를 읽기만 한다.
 * 응답은 {@code Cache-Control: no-store}(몇 초마다 바뀌는 값 · 회원별 값).
 */
@RestController
@RequestMapping("/api/stock")
public class StockController {

    private final StockBoardService board;
    private final StockSeriesService series;
    private final StockNightService night;
    private final StockSentimentService sentiment;
    private final StockWatchlistService watchlist;
    private final StockVoteService votes;
    private final StockEventQueryService events;
    private final StockRestService rest;
    private final StockDisclosureService disclosures;
    private final StockVoteHistoryService voteHistory;
    private final StockCommunityService community;
    private final StockChatStockService chatStocks;

    public StockController(StockBoardService board, StockSeriesService series, StockNightService night, StockSentimentService sentiment, StockWatchlistService watchlist, StockVoteService votes,
                           StockEventQueryService events, StockRestService rest, StockDisclosureService disclosures,
                           StockVoteHistoryService voteHistory, StockCommunityService community, StockChatStockService chatStocks) {
        this.board = board;
        this.series = series;
        this.night = night;
        this.sentiment = sentiment;
        this.watchlist = watchlist;
        this.votes = votes;
        this.events = events;
        this.rest = rest;
        this.disclosures = disclosures;
        this.voteHistory = voteHistory;
        this.community = community;
        this.chatStocks = chatStocks;
    }

    @GetMapping("/board")
    public ResponseEntity<ApiResponse<StockBoardView>> board() {
        return noStore(board.board());
    }

    @GetMapping("/universe")
    public ResponseEntity<ApiResponse<StockBoardView>> universe() {
        return noStore(board.universe());
    }

    @GetMapping("/series")
    public ResponseEntity<ApiResponse<StockSeriesView>> series(@RequestParam(required = false) String key, @RequestParam(required = false) String period) {
        return noStore(series.series(key, period));
    }

    /** 값이 없으면 {@code data: null} */
    @GetMapping("/night")
    public ResponseEntity<ApiResponse<StockNightView>> night() {
        return noStore(night.night());
    }

    /** 코스피200 주간 추정(응답 모양은 야간과 같다) — 값이 없으면 {@code data: null} */
    @GetMapping("/day")
    public ResponseEntity<ApiResponse<StockNightView>> day() {
        return noStore(night.day());
    }

    @GetMapping("/issue")
    public ResponseEntity<ApiResponse<StockIssueView>> issue() {
        return noStore(night.issue());
    }

    @GetMapping("/sentiment")
    public ResponseEntity<ApiResponse<StockSentimentView>> sentiment() {
        return noStore(sentiment.sentiment());
    }

    /** 공시 소식 — {@code size} 기본 6 · 최대 20(숫자가 아니면 기본). 수집이 꺼져 있으면 {@code configured: false} · 빈 목록 */
    @GetMapping("/disclosures")
    public ResponseEntity<ApiResponse<StockDisclosureListView>> disclosures(@RequestParam(required = false) String size) {
        return noStore(disclosures.disclosures(size(size)));
    }

    /** 공시 전체 목록 — {@code kind} 종류(비면 전체) · {@code before} 앞 쪽의 {@code nextBefore} · {@code size} 기본 20 · 최대 50(숫자가 아니면 기본) */
    @GetMapping("/disclosures/list")
    public ResponseEntity<ApiResponse<StockDisclosurePageView>> disclosureList(@RequestParam(required = false) String kind, @RequestParam(required = false) String before,
                                                                               @RequestParam(required = false) String size) {
        return noStore(disclosures.list(kind, before, size(size)));
    }

    @GetMapping("/events")
    public ResponseEntity<ApiResponse<StockEventListView>> events(@RequestParam(required = false) String from, @RequestParam(required = false) String to) {
        return noStore(events.events(from, to));
    }

    @GetMapping("/watchlist")
    public ResponseEntity<ApiResponse<StockWatchlistView>> watchlist(Authentication authentication) {
        return noStore(watchlist.list(member(authentication)));
    }

    /** 담기 — 이미 있으면 그대로. 30개를 넘으면 409 {@code WATCHLIST_FULL}, 없는 항목 404 {@code STOCK_ITEM_NOT_FOUND} */
    @PutMapping("/watchlist/{key}")
    public ResponseEntity<ApiResponse<StockWatchlistView>> watchAdd(@PathVariable String key, Authentication authentication) {
        return noStore(watchlist.add(member(authentication), key));
    }

    /** 빼기 — 없어도 그대로(200, 남은 목록) */
    @DeleteMapping("/watchlist/{key}")
    public ResponseEntity<ApiResponse<StockWatchlistView>> watchRemove(@PathVariable String key, Authentication authentication) {
        return noStore(watchlist.remove(member(authentication), key));
    }

    @GetMapping("/vote")
    public ResponseEntity<ApiResponse<StockVoteView>> vote(Authentication authentication) {
        return noStore(votes.today(userId(authentication)));
    }

    /** 투표하기 — 본문 {@code {voteId, choice}}. 다른 쪽에 이미 투표했으면 409 {@code STOCK_ALREADY_VOTED}, 날이 바뀌었으면 409 {@code STOCK_VOTE_CLOSED} */
    @PostMapping("/vote")
    public ResponseEntity<ApiResponse<StockVoteView>> castVote(@RequestBody(required = false) StockVoteRequest body, Authentication authentication) {
        return noStore(votes.cast(member(authentication), body));
    }

    @GetMapping("/vote/result")
    public ResponseEntity<ApiResponse<StockVoteResultView>> voteResult(Authentication authentication) {
        return noStore(votes.result(userId(authentication)));
    }

    /**
     * 투표 기록 — {@code unit} DAY(기본)·WEEK·MONTH(그 밖 400 {@code fields.unit}) · {@code before} YYYY-MM-DD 앞의 기록(틀리면 400 {@code fields.before}) ·
     * {@code size} DAY 기본 10·최대 60, WEEK·MONTH 기본 10·최대 24(숫자가 아니면 기본). 비회원은 내 칸이 null
     */
    @GetMapping("/vote/history")
    public ResponseEntity<ApiResponse<StockVoteHistoryView<?>>> voteHistory(@RequestParam(required = false) String unit, @RequestParam(required = false) String before,
                                                                             @RequestParam(required = false) String size, Authentication authentication) {
        return noStore(voteHistory.history(unit, before, size(size), userId(authentication)));
    }

    /** 주식 페이지가 잇는 게시판 — 산업·주식(talk) · 정보(info) · 휴게소(rest) */
    @GetMapping("/boards")
    public ResponseEntity<ApiResponse<StockBoardsView>> boards() {
        return noStore(community.boards());
    }

    /** 주식 인기글 — {@code size} 기본 6 · 최대 20(숫자가 아니면 기본) */
    @GetMapping("/popular")
    public ResponseEntity<ApiResponse<StockPopularView>> popular(@RequestParam(required = false) String size, Authentication authentication) {
        return noStore(community.popular(size(size), userId(authentication)));
    }

    /** 커뮤니티 화제 종목 — 최근 24시간 채팅 종목 태그 수 상위 10개 */
    @GetMapping("/buzz")
    public ResponseEntity<ApiResponse<StockBuzzView>> buzz() {
        return noStore(chatStocks.buzz());
    }

    @GetMapping("/rest")
    public ResponseEntity<ApiResponse<StockRestListView>> rest(Authentication authentication) {
        return noStore(rest.rest(userId(authentication)));
    }

    private static <T> ResponseEntity<ApiResponse<T>> noStore(T data) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(data));
    }

    /** 쪽 크기 글자 — 숫자(세 자리까지)가 아니면 null(서비스가 기본값) */
    private static Integer size(String size) {
        return size != null && size.matches("\\d{1,3}") ? Integer.valueOf(size) : null;
    }

    private static Long userId(Authentication authentication) {
        return authentication != null && authentication.getPrincipal() instanceof AuthUser principal ? principal.id() : null;
    }

    private static long member(Authentication authentication) {
        Long id = userId(authentication);
        if (id == null) {
            throw new CommonException(ErrorCode.UNAUTHENTICATED);
        }
        return id;
    }
}
