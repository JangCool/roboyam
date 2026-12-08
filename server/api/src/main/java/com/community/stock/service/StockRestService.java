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
 * 멘탈회복센터 카드({@code GET /api/stock/rest}) — 운영자 설정(1층·2층 게시판 · 보기 조건)과 기존 글 목록(최신글 질의 · 목록 줄 만들기 — 홈 사진 가젯과 같은 방식)을 묶는 얇은 API.
 * 1층(개미 응급실, {@code restBoardSlugs}) — 최근 보이는 글 {@value #FLOOR1_COUNT}개, 사진 없는 글도 넣는다(화면이 빈 썸네일을 그린다).
 * 2층(현실도피 상영관, {@code restFloor2Slugs}) — 사진이 있는 최근 글 {@value #FLOOR2_COUNT}개, 설정이 비면 2층 없음(사용자 2026-12-08 「1층·2층으로」).
 * 19금 글·성인 전용 게시판은 빼고, 꺼진·없는 게시판은 건너뛴다.
 * 보기 조건을 못 채우면(비회원 — {@code MEMBER}, 본인인증한 성인이 아님 — {@code ADULT}) 칸 수는 그대로 두고 사진 주소만 비운다 — 사진이 있던 글인지는 {@code hasImage} 로 따로 알린다.
 */
@Service
@Transactional(readOnly = true)
public class StockRestService {

    static final int FLOOR1_COUNT = 8;
    static final int FLOOR2_COUNT = 4;
    /** 2층은 사진 있는 글만 고르므로 넉넉히 읽는다 */
    private static final int FLOOR2_READ = FLOOR2_COUNT * 10;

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
        boolean open = switch (access) {
            case ALL -> true;
            case MEMBER -> viewerId != null;
            case ADULT -> viewerId != null && adult.adult(viewerId);
        };
        Instant now = clock.instant();
        StockRestListView.Floor floor1 = floor(boards(snapshot, s.getRestBoardSlugs()), snapshot, now, viewerId, open, FLOOR1_COUNT * 2, FLOOR1_COUNT, false);
        StockRestListView.Floor floor2 = floor(boards(snapshot, s.getRestFloor2Slugs()), snapshot, now, viewerId, open, FLOOR2_READ, FLOOR2_COUNT, true);
        return new StockRestListView(access.name(), floor1, floor2);
    }

    /** 설정 목록(쉼표) → 켜진·성인 전용이 아닌 게시판(설정 차례) */
    private static List<EffectiveBoard> boards(BoardCatalogSnapshot snapshot, String slugs) {
        return Arrays.stream((slugs == null ? "" : slugs).split(",")).map(String::strip).filter(x -> !x.isEmpty()).distinct()
                .map(slug -> snapshot.board(slug).orElse(null)).filter(Objects::nonNull).filter(b -> b.active() && !b.adultOnly()).toList();
    }

    /** 한 층 — 게시판들의 최근 글을 시각 순으로(19금 글 빼고), {@code imageOnly} 면 사진 있는 글만. 게시판이 없으면 null */
    private StockRestListView.Floor floor(List<EffectiveBoard> boards, BoardCatalogSnapshot snapshot, Instant now, Long viewerId, boolean open, int read, int count,
                                          boolean imageOnly) {
        if (boards.isEmpty()) {
            return null;
        }
        List<PostRowData> latest = feeds.latest(boards.stream().map(EffectiveBoard::id).toList(), null, read, false, now).stream()
                .filter(r -> !Boolean.TRUE.equals(r.adult())).toList();
        List<StockRestListView.Item> items = rows.of(latest, snapshot, now, viewerId).stream().filter(r -> !imageOnly || r.thumbnailUrl() != null).limit(count)
                .map(r -> new StockRestListView.Item(r.id(), r.title(), r.board() == null ? "" : r.board().name(), r.board() == null ? null : r.board().nameEn(),
                        open ? r.thumbnailUrl() : null, r.thumbnailUrl() != null, r.likeCount(), r.commentCount(), r.createdAt()))
                .toList();
        return new StockRestListView.Floor(boards.getFirst().slug(), items);
    }
}
