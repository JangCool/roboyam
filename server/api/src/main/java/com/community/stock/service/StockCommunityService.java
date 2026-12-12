package com.community.stock.service;

import com.community.board.dto.BoardCatalogSnapshot;
import com.community.board.dto.EffectiveBoard;
import com.community.board.service.BoardCatalog;
import com.community.popular.entity.PopularExclusionEntity;
import com.community.popular.repository.master.PopularExclusionRepository;
import com.community.popular.repository.master.PopularRankQueries;
import com.community.popular.service.PopularRules;
import com.community.post.dto.PostRowData;
import com.community.post.repository.master.PostFeedRepositoryQDSL;
import com.community.post.service.PostFeedRows;
import com.community.stock.dto.response.StockBoardsView;
import com.community.stock.dto.response.StockPopularView;
import com.community.stock.entity.StockSettingsEntity;
import com.community.stock.repository.master.StockSettingsRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 주식 페이지의 게시판 잇기({@code GET /api/stock/boards}) · 주식 인기글({@code GET /api/stock/popular}) — 운영 설정과 기존 게시판 사본·글 목록 줄을 묶는 얇은 API.
 *
 * <p>인기글 고르기:
 * <ol>
 *   <li>먼저 기존 인기글 순위(DB 배치 {@code popular-rank} 의 「이번 주」 스냅샷 — 사이트 인기글과 같은 점수) 중 산업·주식 · 정보 게시판(설정 — 기본은 산업·주식과 같다) · 주식 강좌 글을 순위 차례로(같은 게시판은 한 번만).</li>
 *   <li>스냅샷은 사이트 전체 상위 50개뿐이라 모자라면, 그 게시판들에서 최근 {@value #FALLBACK_DAYS}일 안에 쓴 글을 좋아요 + 댓글 수가 많은 차례로 채운다(합이 0 인 글은 넣지 않는다).</li>
 * </ol>
 * 거름은 사이트 인기글과 같다 — 지움·임시저장·숨김(신고·운영자)·비밀글·19금 글·비공개 소모임 글은 빠지고({@link PostFeedRepositoryQDSL}), 운영자가 인기글에서 뺀 글({@code popular_exclusions})도 빠진다.
 * 차단한 회원의 글은 빼지 않고 줄의 {@code blocked} 로 표시한다(게시판 목록과 같다). 게시판의 「가젯 노출 금지」(홈 가젯 설정)는 여기 적용하지 않는다.
 */
@Service
@Transactional(readOnly = true)
public class StockCommunityService {

    public static final String TALK_SLUG = "stock";
    /** 주식 강좌(shared V302) — 주소 고정, 운영 설정 없음 */
    public static final String LECTURE_SLUG = "stock-lecture";
    static final int DEFAULT_SIZE = 6;
    static final int MAX_SIZE = 20;
    static final int FALLBACK_DAYS = 7;

    private final StockSettingsRepository settings;
    private final BoardCatalog catalog;
    private final PopularRankQueries ranks;
    private final PopularExclusionRepository exclusions;
    private final PostFeedRepositoryQDSL feeds;
    private final PostFeedRows rows;
    private final Clock clock;

    public StockCommunityService(StockSettingsRepository settings, BoardCatalog catalog, PopularRankQueries ranks, PopularExclusionRepository exclusions,
                                 PostFeedRepositoryQDSL feeds, PostFeedRows rows, ObjectProvider<Clock> clocks) {
        this.settings = settings;
        this.catalog = catalog;
        this.ranks = ranks;
        this.exclusions = exclusions;
        this.feeds = feeds;
        this.rows = rows;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    public StockBoardsView boards() {
        StockSettingsEntity s = settings.findById(StockSettingsEntity.ID).orElseThrow();
        BoardCatalogSnapshot snapshot = catalog.snapshot();
        List<StockBoardsView.Board> rest = Arrays.stream((s.getRestBoardSlugs() + "," + s.getRestFloor2Slugs()).split(",")).map(String::strip).filter(x -> !x.isEmpty()).distinct()
                .map(slug -> board(snapshot, slug)).filter(Objects::nonNull).toList();
        return new StockBoardsView(board(snapshot, TALK_SLUG), board(snapshot, s.getInfoBoardSlug()), board(snapshot, LECTURE_SLUG), rest);
    }

    /** {@code size} 는 1~{@value #MAX_SIZE}(없거나 틀리면 {@value #DEFAULT_SIZE}) */
    public StockPopularView popular(Integer size, Long viewerId) {
        int limit = size == null || size < 1 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        StockSettingsEntity s = settings.findById(StockSettingsEntity.ID).orElseThrow();
        BoardCatalogSnapshot snapshot = catalog.snapshot();
        Set<Long> boardIds = new HashSet<>();
        for (String slug : new String[] {TALK_SLUG, s.getInfoBoardSlug(), LECTURE_SLUG}) {
            snapshot.board(slug == null ? "" : slug.strip()).filter(b -> b.active() && !b.adultOnly()).ifPresent(b -> boardIds.add(b.id()));
        }
        if (boardIds.isEmpty()) {
            return new StockPopularView(List.of());
        }
        Instant now = clock.instant();
        // ① 인기글 스냅샷(이번 주) — 순위 차례
        List<Long> ranked = ranks.snapshot(PopularRules.WEEK).stream().map(PopularRankQueries.Entry::postId).toList();
        Map<Long, PostRowData> found = feeds.visibleRows(ranked, false, now).stream().collect(Collectors.toMap(PostRowData::id, Function.identity()));
        Map<Long, PostRowData> picked = new LinkedHashMap<>();
        for (Long id : ranked) {
            PostRowData r = found.get(id);
            if (r != null && boardIds.contains(r.boardId())) {
                picked.putIfAbsent(id, r);
            }
        }
        // ② 모자라면 최근 7일 좋아요 + 댓글 순(뺀 글이 걸러질 몫까지 넉넉히 읽는다)
        List<PostRowData> extra = picked.size() >= limit ? List.of()
                : feeds.mostReacted(boardIds, now.minus(Duration.ofDays(FALLBACK_DAYS)), limit * 3, now);
        List<PostRowData> candidates = new ArrayList<>(picked.values());
        for (PostRowData r : extra) {
            if (!picked.containsKey(r.id())) {
                candidates.add(r);
            }
        }
        Set<Long> excluded = candidates.isEmpty() ? Set.of()
                : exclusions.findAllById(candidates.stream().map(PostRowData::id).toList()).stream().map(PopularExclusionEntity::getPostId).collect(Collectors.toSet());
        List<PostRowData> page = candidates.stream().filter(r -> !excluded.contains(r.id()) && !Boolean.TRUE.equals(r.adult())).limit(limit).toList();
        return new StockPopularView(rows.of(page, snapshot, now, viewerId));
    }

    private static StockBoardsView.Board board(BoardCatalogSnapshot snapshot, String slug) {
        if (slug == null || slug.isBlank()) {
            return null;
        }
        return snapshot.board(slug.strip()).filter(EffectiveBoard::active).map(b -> new StockBoardsView.Board(b.slug(), b.name(), b.nameEn(), b.color(), b.listEmoji())).orElse(null);
    }
}
