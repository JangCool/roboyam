package com.community.stock.service;

import com.community.post.service.AdultContentGate;
import com.community.board.dto.BoardCatalogSnapshot;
import com.community.board.dto.EffectiveBoard;
import com.community.board.service.BoardCatalog;
import com.community.post.dto.PostRowData;
import com.community.post.repository.master.PostFeedRepositoryQDSL;
import com.community.post.service.PostFeedRows;
import com.community.stock.dto.response.StockRestListView;
import com.community.stock.entity.StockRestAccess;
import com.community.stock.entity.StockSettingsEntity;
import com.community.stock.repository.master.StockSettingsRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 휴게소({@code GET /api/stock/rest}) — 운영자 설정 칸(게시판 slug 여럿 · 보기 조건)과 기존 글 목록(최신글 질의 · 목록 줄 만들기 — 홈 사진 가젯과 같은 방식)을 묶는 얇은 API.
 * 사진(목록 썸네일)이 있는 보이는 글 {@value #COUNT}개. 19금 글·성인 전용 게시판은 빼고, 꺼진·없는 게시판은 건너뛴다.
 * 보기 조건을 못 채우면(비회원 — {@code MEMBER}, 본인인증한 성인이 아님 — {@code ADULT}) 칸 수는 그대로 두고 사진 주소만 비운다.
 */
@Service
@Transactional(readOnly = true)
public class StockRestService {

    static final int COUNT = 8;

    private final StockSettingsRepository settings;
    private final BoardCatalog catalog;
    private final PostFeedRepositoryQDSL feeds;
    private final PostFeedRows rows;
    private final AdultContentGate adult;
    private final Clock clock;

    public StockRestService(StockSettingsRepository settings, BoardCatalog catalog, PostFeedRepositoryQDSL feeds, PostFeedRows rows, AdultContentGate adult,
                            ObjectProvider<Clock> clocks) {
        this.settings = settings;
        this.catalog = catalog;
        this.feeds = feeds;
        this.rows = rows;
        this.adult = adult;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    public StockRestListView rest(Long viewerId) {
        StockSettingsEntity s = settings.findById(StockSettingsEntity.ID).orElseThrow();
        StockRestAccess access = s.getRestAccess();
        BoardCatalogSnapshot snapshot = catalog.snapshot();
        List<EffectiveBoard> boards = Arrays.stream(s.getRestBoardSlugs().split(",")).map(String::strip).filter(x -> !x.isEmpty()).distinct()
                .map(slug -> snapshot.board(slug).orElse(null)).filter(Objects::nonNull).filter(b -> b.active() && !b.adultOnly()).toList();
        if (boards.isEmpty()) {
            return new StockRestListView(access.name(), null, List.of());
        }
        Instant now = clock.instant();
        boolean open = switch (access) {
            case ALL -> true;
            case MEMBER -> viewerId != null;
            case ADULT -> viewerId != null && adult.adult(viewerId);
        };
        List<PostRowData> latest = feeds.latest(boards.stream().map(EffectiveBoard::id).toList(), null, COUNT * 8, false, now).stream()
                .filter(r -> !Boolean.TRUE.equals(r.adult())).toList();
        List<StockRestListView.Item> items = rows.of(latest, snapshot, now, viewerId).stream().filter(r -> r.thumbnailUrl() != null).limit(COUNT)
                .map(r -> new StockRestListView.Item(r.id(), r.title(), r.board() == null ? "" : r.board().name(), r.board() == null ? null : r.board().nameEn(),
                        open ? r.thumbnailUrl() : null, r.likeCount(), r.commentCount()))
                .toList();
        return new StockRestListView(access.name(), boards.getFirst().slug(), items);
    }
}
