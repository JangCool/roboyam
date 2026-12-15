package com.community.post.service;

import com.community.pioneer.service.PioneerBadges;
import com.community.adultboard.service.AdultBoardGate;
import com.community.block.service.ViewerBlocks;
import com.community.board.dto.BoardCatalogSnapshot;
import com.community.board.dto.BoardPrefixInfo;
import com.community.board.dto.EffectiveBoard;
import com.community.board.service.AuthorMembers;
import com.community.board.service.AuthorViews;
import com.community.board.service.BlockedWordDisplay;
import com.community.board.service.BlockedWordMask;
import com.community.board.service.BoardActorResolver;
import com.community.board.service.BoardCatalog;
import com.community.board.service.ContentRules;
import com.community.board.service.PublicBoardService;
import com.community.debate.service.DebateReader;
import com.community.group.service.GroupPostGate;
import com.community.hotdeal.dto.response.DealStoreChipView;
import com.community.hotdeal.dto.response.DealWarningView;
import com.community.hotdeal.dto.response.PostDealView;
import com.community.hotdeal.repository.master.DealQueries;
import com.community.hotdeal.service.DealReader;
import com.community.hotdeal.service.DealSettingsReader;
import com.community.hotdeal.service.DealWriter;
import com.community.notice.dto.response.GlobalNoticeView;
import com.community.notice.service.GlobalNoticeReader;
import java.util.Map;
import com.community.post.dto.response.PostGroupView;
import com.community.post.dto.response.PostIrobitTalkView;
import com.community.poll.repository.master.PollQueries;
import com.community.poll.service.PollReader;
import com.community.post.dto.PostNeighborData;
import com.community.post.dto.PostRowData;
import com.community.post.dto.response.PostAuthorView;
import com.community.post.dto.response.PostBoardRefView;
import com.community.post.dto.response.PostCounselRowView;
import com.community.counsel.service.CounselRowReader;
import com.community.post.dto.response.PostQaRowView;
import com.community.qa.repository.master.QaQueries;
import com.community.qa.service.QaRowReader;
import com.community.qa.service.QaRules;
import java.util.HashMap;
import com.community.post.dto.response.PostDetailView;
import com.community.post.dto.response.PostThumbnailView;
import com.community.post.dto.response.PostListResponse;
import com.community.post.dto.response.PostFeedDebateView;
import com.community.post.dto.response.PostNeighborView;
import com.community.post.dto.response.PostNewsCardView;
import com.community.post.dto.PostSource;
import com.community.board.service.BoardFields;
import com.community.board.service.RichText;
import com.community.post.dto.response.PostPrefixRefView;
import com.community.post.dto.response.PostProtectionView;
import com.community.post.dto.response.PostRowView;
import com.community.post.dto.response.PostViewerView;
import com.community.board.dto.BoardActor;
import com.community.post.entity.ContentFormat;
import com.community.post.entity.PostEntity;
import com.community.post.entity.PostProcessStatus;
import com.community.post.exception.PostHiddenException;
import com.community.post.exception.PostNotFoundException;
import com.community.post.repository.master.PostCounterQueries;
import com.community.post.repository.master.PostRepository;
import com.community.post.repository.master.PostRepositoryQDSL;
import com.community.trial.service.TrialPostLinker;
import com.community.sanction.service.BoardStaffActionService;
import com.community.zconfiguration.crypto.Digests;
import java.time.Duration;
import com.community.irobittalk.repository.master.IrobitTalkQueries;
import com.community.irobittalk.service.IrobitTalk;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 글 읽기 — 게시판 글 목록({@code GET /api/boards/{slug}/posts})과 글 하나({@code GET /api/posts/{id}}, 조회수 증가).
 *
 * <ul>
 *   <li>목록: 고정 공지는 첫 쪽이고 말머리·검색어가 없을 때만 위에 따로(최대 유효 {@code pinnedMax}), 그때 목록에서는 뺀다. 신고로 숨긴 글은 <b>자리만</b>(제목·작성자 이름 비움,
 *       {@code hiddenReason = REPORTED}, 운영자 숨김은 게시판 옵션 {@code staffHiddenNotice} 가 켜졌으면 {@code STAFF}) 남고 검색 결과에서는 빠진다. 정렬은 id(= 작성 시각) 순.</li>
 *   <li>글 하나: 숨긴 글 {@code 403 POST_HIDDEN}, 없거나 지운 글(예약 삭제 시각이 지난 글 포함) {@code 404 POST_NOT_FOUND}, 꺼진 게시판 {@code 403 BOARD_INACTIVE}.</li>
 *   <li>조회수: 같은 회원(비회원은 IP 의 해시)이 보안 설정 {@code viewCountDedupHours} 시간 안에 다시 보면 세지 않는다({@code post_views} 기록, 정리는 DB 배치 board-post-upkeep).</li>
 * </ul>
 */
@Service
public class PostQueryService {

    private final BoardCatalog catalog;
    private final PostRepository posts;
    private final PostRepositoryQDSL postQueries;
    private final PostCounterQueries counters;
    private final AuthorViews authors;
    private final ViewerBlocks viewerBlocks;
    private final DebateReader debate;
    private final PollReader pollReader;
    private final PollQueries pollQueries;
    private final GroupPostGate groupGate;
    private final BoardActorResolver actors;
    private final DealReader dealReader;
    private final DealQueries dealQueries;
    private final DealSettingsReader dealSettings;
    private final BoardStaffActionService staffActions;
    private final AdultContentGate adultGate;
    private final PostThumbnails thumbnails;
    private final SecretPostGate secretGate;
    private final PostProcessStatusChanger statusChanger;
    private final GlobalNoticeReader globalNotices;
    private final PostFeedRows feedRows;
    private final PostThumbnailChoices thumbnailChoices;
    private final PostTagStore tagStore;
    /** 구입 경로·구매 인증(V241) */
    private final TrialPostLinker purchases;
    /** 성인 전용 게시판 접근 판정(adult-board-pin-contract) — 일반 19금 글 판정({@link AdultContentGate})과 따로다 */
    private final AdultBoardGate adultBoards;
    /** 글 줄의 AI 연애상담소 표시(V274 — ai-love-counsel-contract) */
    private final CounselRowReader counselRows;
    /** 글 줄의 질문·답변 표시(V329 — ai-robot-lab-contract 「질문·답변」) */
    private final QaRowReader qaRows;
    /** 보여 줄 때의 금지어 가림(제목·본문·태그·출처 — board-contract 「금지어」) */
    private final BlockedWordDisplay blockedWords;
    /** 개척자 깃발·강조(pioneer-history-contract) — 게시판 목록·글 상세만 */
    private final PioneerBadges pioneerBadges;
    /** IROBIT 한 줄 토크 고정 줄(irobit-talk-contract) — 게시판 목록만 */
    private final IrobitTalkQueries talkQueries;

    public PostQueryService(BoardCatalog catalog, PostRepository posts, PostRepositoryQDSL postQueries, PostCounterQueries counters, AuthorViews authors,
                            ViewerBlocks viewerBlocks, DebateReader debate, PollReader pollReader, PollQueries pollQueries, GroupPostGate groupGate,
                            BoardActorResolver actors, DealReader dealReader, DealQueries dealQueries, DealSettingsReader dealSettings,
                            BoardStaffActionService staffActions, AdultContentGate adultGate, PostThumbnails thumbnails, SecretPostGate secretGate,
                            PostProcessStatusChanger statusChanger, GlobalNoticeReader globalNotices, PostFeedRows feedRows,
                            PostThumbnailChoices thumbnailChoices, PostTagStore tagStore, TrialPostLinker purchases, AdultBoardGate adultBoards,
                            CounselRowReader counselRows, BlockedWordDisplay blockedWords, QaRowReader qaRows, PioneerBadges pioneerBadges,
                            IrobitTalkQueries talkQueries) {
        this.talkQueries = talkQueries;
        this.pioneerBadges = pioneerBadges;
        this.qaRows = qaRows;
        this.blockedWords = blockedWords;
        this.counselRows = counselRows;
        this.adultBoards = adultBoards;
        this.purchases = purchases;
        this.tagStore = tagStore;
        this.feedRows = feedRows;
        this.thumbnailChoices = thumbnailChoices;
        this.globalNotices = globalNotices;
        this.statusChanger = statusChanger;
        this.secretGate = secretGate;
        this.thumbnails = thumbnails;
        this.adultGate = adultGate;
        this.staffActions = staffActions;
        this.dealReader = dealReader;
        this.dealQueries = dealQueries;
        this.dealSettings = dealSettings;
        this.groupGate = groupGate;
        this.actors = actors;
        this.pollReader = pollReader;
        this.pollQueries = pollQueries;
        this.debate = debate;
        this.catalog = catalog;
        this.posts = posts;
        this.postQueries = postQueries;
        this.counters = counters;
        this.authors = authors;
        this.viewerBlocks = viewerBlocks;
    }

    /**
     * @param prefix 말머리 ID(문자열) — 비면 전체. 이 게시판의 말머리가 아니면 빈 목록
     * @param sort   LATEST(기본) · OLDEST
     * @param q      게시판 안 검색어(제목·본문·작성자 이름) — 비면 검색하지 않는다. {@value PostRepositoryQDSL#QUERY_MAX}자에서 자른다
     * @param page   1부터
     */
    @Transactional(readOnly = true)
    public PostListResponse list(String slug, String prefix, String sort, String q, int page) {
        return list(slug, prefix, sort, q, page, null);
    }

    /**
     * 보는 사람의 차단·메모를 싣는 글 목록 — 줄의 {@code blocked}(차단한 작성자 {@code USER} · 제목의 차단 단어 {@code WORD}, 내 글·숨긴 글은 null)와 작성자 {@code memo}.
     * 목록 하나에 차단·단어·메모 질의를 한 번씩만 한다({@link ViewerBlocks}).
     *
     * @param viewerId 로그인한 회원(비로그인 null — 두 칸 모두 null)
     */
    @Transactional(readOnly = true)
    public PostListResponse list(String slug, String prefix, String sort, String q, int page, Long viewerId) {
        return list(slug, prefix, sort, q, page, viewerId, null, null);
    }

    /**
     * 핫딜 게시판이면 핫딜 목록(메모 1-5): 정렬 {@code latest|popular|ending}(대소문자 무시, {@code ENDING_SOON} 도), 종료 숨기기({@code hideEnded} — 빠지면 켬), 쇼핑몰 이름 거르기,
     * 줄마다 {@code deal}, 응답 {@code stores}(상위 8몰). 차례는 진행 중 → 의심 → 끝남, 그 안에서 정렬 키. 그 밖 게시판은 새 값을 무시하고 예전 그대로.
     *
     * @param hideEnded 핫딜 — 종료·기간 종료 글을 뺀다(null = 켬)
     * @param store     핫딜 — 쇼핑몰 이름(정확히 같음, 비면 전체)
     */
    @Transactional(readOnly = true)
    public PostListResponse list(String slug, String prefix, String sort, String q, int page, Long viewerId, Boolean hideEnded, String store) {
        return list(slug, prefix, sort, q, page, viewerId, hideEnded, store, null);
    }

    /**
     * 처리 상태 거르기까지(V166 — {@code ?status=}, 말머리 거르기와 함께 쓸 수 있다). 게시판이 상태를 쓰지 않으면 무시하고, 모르는 값이면 빈 목록(모르는 말머리와 같다).
     * {@code RECEIVED} 는 값 없는 글(상태를 켜기 전에 쓴 글)도 포함한다. 거르면 고정 공지를 위에 따로 두지 않는다(말머리 거르기와 같다).
     *
     * @param status 처리 상태 이름(대소문자 무시) — 비면 전체
     */
    @Transactional(readOnly = true)
    public PostListResponse list(String slug, String prefix, String sort, String q, int page, Long viewerId, Boolean hideEnded, String store, String status) {
        return list(slug, prefix, sort, q, page, viewerId, hideEnded, store, status, null);
    }

    /**
     * 태그 거르기까지({@code ?tag=} — post-tags-contract). 정확히 같은 태그(대소문자 무시 — {@link PostTags#filterKey})가 달린 글만, 말머리·상태 거르기와 함께 쓸 수 있다.
     * 게시판의 태그 쓰기를 나중에 꺼도 이미 단 태그로 거른다. 모양이 틀린 값이면 빈 목록. 거르면 고정 공지를 위에 따로 두지 않는다(말머리 거르기와 같다).
     *
     * @param tag 태그 글자(앞의 # 는 떼고 본다) — 비면 전체
     */
    @Transactional(readOnly = true)
    public PostListResponse list(String slug, String prefix, String sort, String q, int page, Long viewerId, Boolean hideEnded, String store, String status,
                                 String tag) {
        return list(slug, prefix, sort, q, Integer.valueOf(page), viewerId, hideEnded, store, status, tag, null);
    }

    /**
     * 그 글이 들어 있는 쪽까지({@code ?around=} — post-detail-board-list-contract). {@code page} 가 없고(null) {@code around} 가 있을 때만 — 같은 거르기·정렬·제외 조건으로
     * 그 글보다 앞에 오는 글 수 ÷ 한 쪽 글 수 + 1 이 그 쪽이다. 그 글이 이 목록에 없으면(다른 게시판·삭제·거르기 밖·거르기 없을 때 위에 따로 보이는 고정 공지 등) 1쪽.
     * 핫딜 게시판은 최신순만 계산하고 인기·마감 임박 정렬이면 1쪽. 응답 {@code page} 가 계산된 쪽이다.
     *
     * @param page   1부터 — null 이면 1(또는 {@code around} 로 계산)
     * @param around 글 ID(글자) — 모양이 틀리면 무시(1쪽)
     */
    @Transactional(readOnly = true)
    public PostListResponse list(String slug, String prefix, String sort, String q, Integer page, Long viewerId, Boolean hideEnded, String store, String status,
                                 String tag, String around) {
        return list(slug, prefix, sort, q, page, viewerId, hideEnded, store, status, tag, around, null);
    }

    /**
     * 구입 경로 거르기까지({@code ?purchase=} — V241 trial-group-contract): PROOF 구매 인증 승인 글만 · NO_TRIAL 체험단 빼고. 그 밖 값·빈 값은 거르지 않는다. 거르면 고정 공지를 위에 따로
     * 두지 않는다(말머리 거르기와 같다). 핫딜 게시판은 무시한다.
     */
    @Transactional(readOnly = true)
    public PostListResponse list(String slug, String prefix, String sort, String q, Integer page, Long viewerId, Boolean hideEnded, String store, String status,
                                 String tag, String around, String purchase) {
        return list(slug, prefix, sort, q, page, viewerId, hideEnded, store, status, tag, around, purchase, false);
    }

    /**
     * 운영진 글 표시까지({@code ?staffView=true} — board-staff-action-contract 「목록 일괄 처리」): 켜면 줄마다 {@code staffProtected} 를 채운다(보는 사람이 그 게시판 운영진이 아니면 늘 false).
     * 끄면 운영진 판정 질의를 하지 않는다 — 화면은 게시판 정보로 운영진임을 알 때만 켠다(일반 회원 목록에 질의를 더하지 않게).
     */
    @Transactional(readOnly = true)
    public PostListResponse list(String slug, String prefix, String sort, String q, Integer page, Long viewerId, Boolean hideEnded, String store, String status,
                                 String tag, String around, String purchase, boolean staffView) {
        return list(slug, prefix, sort, q, page, viewerId, hideEnded, store, status, tag, around, purchase, staffView, null);
    }

    /**
     * 질문·답변 해결 거르기까지({@code ?qa=UNSOLVED|SOLVED} — V329 ai-robot-lab-contract 「질문·답변」, 대소문자 무시). 「질문·답변 쓰기」 게시판에서만 보고(그 밖은 무시),
     * 모르는 값은 빈 목록(처리 상태 거르기와 같다). 거르면 고정 공지를 위에 따로 두지 않는다.
     */
    @Transactional(readOnly = true)
    public PostListResponse list(String slug, String prefix, String sort, String q, Integer page, Long viewerId, Boolean hideEnded, String store, String status,
                                 String tag, String around, String purchase, boolean staffView, String qa) {
        BoardCatalogSnapshot s = catalog.snapshot();
        EffectiveBoard b = PublicBoardService.requireActive(s, slug);
        adultBoards.requireBoard(b, viewerId); // 성인 전용 게시판 — 숨김이면 없는 게시판 404, 핀이 필요하면 403 ADULT_BOARD_PIN_REQUIRED(around 포함 — adult-board-pin-contract)
        // 성인이 아니면 19금 글을 목록에서 아예 뺀다(adult-content-contract — 핀과 무관한 일반 판정). 성인 전용 게시판을 통과했으면 성인이다(다시 읽지 않는다)
        boolean adultViewer = b.adultOnly() || adultGate.adult(viewerId);
        Instant now = Instant.now();
        int listSize = b.listSize();

        Long prefixId = null;
        boolean impossible = false;
        if (prefix != null && !prefix.isBlank()) {
            prefixId = parseId(prefix);
            impossible = prefixId == null || b.prefix(prefixId).isEmpty();
        }
        String query = ContentRules.normalize(q);
        if (query.length() > PostRepositoryQDSL.QUERY_MAX) {
            query = query.substring(0, PostRepositoryQDSL.QUERY_MAX);
        }
        String search = query.isEmpty() ? null : query;
        PostProcessStatus statusFilter = null;
        if (b.statusEnabled() && status != null && !status.isBlank()) {
            statusFilter = PostProcessStatus.parse(status).orElse(null);
            impossible = impossible || statusFilter == null;
        }
        String tagKey = PostTags.filterKey(tag);
        if (tagKey != null && tagKey.isEmpty()) {
            impossible = true; // 모양이 틀린 태그 — 맞는 글이 없다
            tagKey = null;
        }
        String purchaseFilter = TrialPostLinker.filter(com.community.post.entity.QPostEntity.postEntity, purchase) == null ? null : purchase.strip().toUpperCase(java.util.Locale.ROOT);
        com.querydsl.core.types.dsl.BooleanExpression qaFilter = null;
        if (b.qaEnabled() && qa != null && !qa.isBlank()) {
            String qaValue = qa.strip().toUpperCase(java.util.Locale.ROOT);
            if (QaRules.SOLVED.equals(qaValue) || QaRules.UNSOLVED.equals(qaValue)) {
                qaFilter = QaQueries.solvedFilter(com.community.post.entity.QPostEntity.postEntity, QaRules.SOLVED.equals(qaValue));
            } else {
                impossible = true; // 모르는 값 — 맞는 글이 없다
            }
        }
        boolean plain = prefixId == null && search == null && statusFilter == null && tagKey == null && purchaseFilter == null && qaFilter == null && !impossible;
        boolean oldest = "OLDEST".equals(sort);
        boolean deal = DealWriter.dealBoard(b);
        boolean hide = !Boolean.FALSE.equals(hideEnded);
        String storeName = store == null || store.isBlank() ? null : store.strip();
        int autoExpireDays = deal ? dealSettings.current().autoExpireDays() : 0;

        int current = page != null ? Math.max(1, page) : 1;
        Long aroundId = page == null && !impossible ? parseId(around) : null;
        if (aroundId != null) {
            OptionalLong ahead = deal
                    ? dealSort(sort) == PostRepositoryQDSL.DealSort.LATEST
                            ? postQueries.dealLatestBefore(b.id(), prefixId, tagKey, search, hide, storeName, plain, autoExpireDays, aroundId, now)
                            : OptionalLong.empty()
                    : postQueries.before(b.id(), prefixId, statusFilter, tagKey, purchaseFilter, qaFilter, search, oldest, plain, adultViewer, aroundId, now);
            if (ahead.isPresent()) {
                current = (int) Math.min(Integer.MAX_VALUE, ahead.getAsLong() / listSize + 1);
            }
        }
        List<PostRowData> pinned = plain && current == 1 ? postQueries.pinned(b.id(), b.pinnedMax(), adultViewer, now) : List.of();
        PostRepositoryQDSL.Page result;
        if (impossible) {
            result = new PostRepositoryQDSL.Page(List.of(), 0);
        } else if (deal) {
            result = postQueries.dealPage(b.id(), prefixId, tagKey, search, dealSort(sort), hide, storeName, plain, autoExpireDays, (long) (current - 1) * listSize,
                    listSize, now);
        } else {
            result = postQueries.page(b.id(), prefixId, statusFilter, tagKey, purchaseFilter, qaFilter, search, oldest, plain, adultViewer, (long) (current - 1) * listSize,
                    listSize, now);
        }
        // 읽을 수 없는 비밀글은 줄만 남긴다 — 비밀글이 있을 때만 보는 사람 판정을 읽는다(운영진이면 모두 읽는다)
        boolean anySecret = Stream.concat(pinned.stream(), result.items().stream()).anyMatch(PostRowData::secretPost);
        BoardActor viewer = anySecret && viewerId != null ? actors.resolve(viewerId, s) : null;
        Set<Long> sealed = new java.util.HashSet<>();
        Stream.concat(pinned.stream(), result.items().stream())
                .filter(r -> !SecretPostGate.canRead(r.secretPost(), r.authorId(), b.id(), viewer))
                .filter(r -> r.authorId() != null || !secretGate.unlocked(r.id())) // 비밀번호로 연 비회원 비밀글은 이 방문자에게 열린다(V168)
                .forEach(r -> sealed.add(r.id()));

        List<Long> authorIds = Stream.concat(pinned.stream(), result.items().stream()).map(PostRowData::authorId).toList();
        AuthorMembers members = authors.forPosts(authors.members(authorIds), Stream.concat(pinned.stream(), result.items().stream()).map(PostRowData::id).toList());
        ViewerBlocks.Lens lens = viewerBlocks.lens(viewerId, authorIds);
        // 같은 게시판 운영진의 글 — `staffView` 일 때만 판정한다(보는 사람이 그 게시판 운영진이 아니면 빈 집합). 끄면·비로그인은 질의하지 않는다
        Set<Long> staffAuthors = staffView ? staffActions.protectedAuthorsFor(b.id(), viewerId) : Set.of();
        Set<Long> polls = pollQueries.postIdsWithPoll(Stream.concat(pinned.stream(), result.items().stream()).map(PostRowData::id).toList());
        Map<Long, String> thumbs = thumbnails.of(Stream.concat(pinned.stream(), result.items().stream()).filter(r -> !r.hiddenAt(now) && !sealed.contains(r.id()))
                .map(PostRowData::id).toList());
        Map<Long, PostDealView> deals = deal ? dealReader.forRows(Stream.concat(pinned.stream(), result.items().stream()).filter(r -> !r.hiddenAt(now)).toList(), b,
                viewerId, now) : Map.of();
        List<DealStoreChipView> stores = !deal ? null : impossible ? List.of()
                : dealQueries.storeChips(b.id(), prefixId, hide, autoExpireDays, now, STORE_CHIPS).stream().map(c -> new DealStoreChipView(c.name(), c.count()))
                .toList();
        // 찬반 토론 글의 찬·반·중 수 — 섞인 목록과 같은 계산(질의 두 번, 사용자 2026-11-12 「게시판 목록에도 찬반중」)
        Map<Long, PostFeedDebateView> debates = feedRows.debates(Stream.concat(pinned.stream(), result.items().stream())
                .filter(r -> !r.hiddenAt(now) && !sealed.contains(r.id())).map(PostRowData::id).toList());
        // 구입 경로 칩(V241) — 글 묶음의 구입 경로·구매 인증 승인(질의 두 번)
        Map<Long, TrialPostLinker.ListInfo> purchaseInfo = purchases.forList(Stream.concat(pinned.stream(), result.items().stream()).filter(r -> !r.hiddenAt(now))
                .map(PostRowData::id).toList());
        // AI 연애상담소 상태(V274 — 「AI 상담소」 말머리 글만, 숨긴 글 제외 · 상담 글이 없으면 질의 없음)
        Map<Long, Long> prefixByPost = new HashMap<>();
        Stream.concat(pinned.stream(), result.items().stream()).filter(r -> !r.hiddenAt(now) && r.prefixId() != null).forEach(r -> prefixByPost.put(r.id(), r.prefixId()));
        Map<Long, PostCounselRowView> counsels = counselRows.rowsOf(b, prefixByPost);
        // 질문·답변 상태(V329 — 「질문·답변 쓰기」 게시판 글만, 숨긴 글 제외 · 다른 게시판은 질의 없음)
        Map<Long, PostQaRowView> qas = qaRows.rowsOf(b, Stream.concat(pinned.stream(), result.items().stream()).filter(r -> !r.hiddenAt(now)).map(PostRowData::id).toList());
        // 뉴스형 게시판(layout NEWS — news-board-contract)의 한 줄 요약·원문 주소·태그(숨긴 글·읽을 수 없는 비밀글 제외 · 다른 게시판은 질의 없음)
        Map<Long, PostNewsCardView> news = BoardFields.LAYOUT_NEWS.equals(b.layout()) ? newsCards(Stream.concat(pinned.stream(), result.items().stream())
                .filter(r -> !r.hiddenAt(now) && !sealed.contains(r.id())).map(PostRowData::id).toList(), b, s) : Map.of();
        // 개척자 깃발·강조(pioneer-history-contract 규칙 10~12) — 그 게시판 목록에서만. 기능이 꺼졌으면 질의 없음
        PioneerBadges.Display pioneerFlags = pioneerBadges.forBoard(b.id(), authorIds.stream().filter(java.util.Objects::nonNull).toList());
        Set<Long> pioneerHighlights = pioneerBadges.highlighted(Stream.concat(pinned.stream(), result.items().stream()).filter(r -> !r.hiddenAt(now) && !sealed.contains(r.id()))
                .map(PostRowData::id).toList(), now);
        int totalPages = (int) ((result.total() + listSize - 1) / listSize);
        // 전체 공지(V174) — 고정 공지와 같은 조건(첫 쪽 · 거르기 없음)일 때만 맨 위에
        List<GlobalNoticeView> global = plain && current == 1 ? globalNotices.forBoard(b, now) : List.of();
        return new PostListResponse(global,
                pinned.stream().map(r -> row(r, b, s, members, now, lens, polls, deals, thumbs, debates, sealed.contains(r.id()), purchaseInfo, counsels, staffAuthors, pioneerFlags)
                        .withNews(news.get(r.id())).withQa(qas.get(r.id())).withPioneerHighlight(pioneerHighlights.contains(r.id()))).toList(),
                result.items().stream().map(r -> row(r, b, s, members, now, lens, polls, deals, thumbs, debates, sealed.contains(r.id()), purchaseInfo, counsels, staffAuthors, pioneerFlags)
                        .withNews(news.get(r.id())).withQa(qas.get(r.id())).withPioneerHighlight(pioneerHighlights.contains(r.id()))).toList(),
                current, totalPages, result.total(), stores, irobitTalk(b, s, now));
    }

    /**
     * 뉴스형 게시판 줄의 덧붙임 칸 — 한 줄 요약(본문 첫 문장, {@link PostSummaries}) · 원문(출처 칸 첫 http(s) 줄) · 태그(앞 {@value PostSummaries#TAGS_MAX}개).
     * 글 본문을 한 번에 읽고(쪽 크기만큼) 태그도 한 번에 읽는다.
     */
    private Map<Long, PostNewsCardView> newsCards(List<Long> ids, EffectiveBoard b, BoardCatalogSnapshot s) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, List<String>> tags = tagStore.of(ids);
        Map<Long, PostNewsCardView> out = new HashMap<>();
        for (PostEntity p : posts.findAllById(ids)) {
            PostSource source = PostSources.fromJson(p.getSources()).stream()
                    .filter(x -> x.url().startsWith("http://") || x.url().startsWith("https://")).findFirst().orElse(null);
            // 회원 글의 「핵심 포인트」 양식 머리는 건너뛰고 본문 첫 문장을 요약으로(write-templates-contract 「핵심 포인트 양식」 — 글 보기는 그 머리를 상자로 그린다)
            String plain = p.plainContent();
            if (p.getContentFormat() == ContentFormat.HTML) {
                String body = PostKeyPoints.withoutTemplateHead(p.getContent());
                if (body != null && body != p.getContent()) {
                    plain = RichText.plainText(body);
                }
            }
            String summary = blockedWords.forPost(s, b.id()).text(PostSummaries.firstSentence(plain));
            List<String> tagList = tags.getOrDefault(p.getId(), List.of());
            out.put(p.getId(), new PostNewsCardView(summary, source == null ? null : source.name(), source == null ? null : source.url(),
                    tagList.size() > PostSummaries.TAGS_MAX ? tagList.subList(0, PostSummaries.TAGS_MAX) : tagList));
        }
        return out;
    }

    /** 쇼핑몰 칩 수 */
    static final int STORE_CHIPS = 8;

    /** 핫딜 정렬 — latest(기본) · popular · ending(ENDING_SOON) */
    static PostRepositoryQDSL.DealSort dealSort(String sort) {
        if (sort == null) {
            return PostRepositoryQDSL.DealSort.LATEST;
        }
        return switch (sort.strip().toUpperCase(java.util.Locale.ROOT)) {
            case "POPULAR" -> PostRepositoryQDSL.DealSort.POPULAR;
            case "ENDING", "ENDING_SOON" -> PostRepositoryQDSL.DealSort.ENDING;
            default -> PostRepositoryQDSL.DealSort.LATEST;
        };
    }

    /**
     * @param sealed       보는 사람이 읽을 수 없는 비밀글 — 제목·작성자는 그대로, 내용이 드러나는 칸(썸네일·이미지·투표·딜)을 비운다
     * @param staffAuthors 보호되는 작성자(같은 게시판 운영진 — {@link BoardStaffActionService#protectedAuthorsFor}, 보는 사람이 운영진이 아니면 빈 집합)
     */
    private PostRowView row(PostRowData r, EffectiveBoard b, BoardCatalogSnapshot s, AuthorMembers members, Instant now, ViewerBlocks.Lens lens,
                            Set<Long> polls, Map<Long, PostDealView> deals, Map<Long, String> thumbs, Map<Long, PostFeedDebateView> debates, boolean sealed,
                            Map<Long, TrialPostLinker.ListInfo> purchaseInfo, Map<Long, PostCounselRowView> counsels, Set<Long> staffAuthors,
                            PioneerBadges.Display pioneerFlags) {
        TrialPostLinker.ListInfo purchase = purchaseInfo.get(r.id());
        boolean hidden = r.hiddenAt(now);
        boolean bare = hidden || sealed;
        PostAuthorView author = authors.ofPost(r.id(), r.authorId(), r.guestName(), r.authorIp(), r.anonymousPost(), members, s).withMemo(lens.memoOf(r.authorId()));
        if (!r.anonymousPost() && r.groupId() == null) {
            author = author.withPioneer(pioneerFlags.badge(r.authorId()), pioneerFlags.hidesTitle(r.authorId()));
        }
        return new PostRowView(Long.toString(r.id()), hidden ? null : prefixRef(b, r.prefixId()), hidden ? "" : blockedWords.forPost(s, b.id()).text(r.title()),
                hidden ? 0 : r.commentCount(),
                !bare && Boolean.TRUE.equals(r.hasImage()), bare ? null : thumbs.get(r.id()), hidden ? AuthorViews.blank(author) : author, r.createdAt(), r.viewCount(), r.likeCount(),
                r.pinnedAt() != null, !hidden && Boolean.TRUE.equals(r.adult()), r.publicHiddenReason(now, b.staffHiddenNotice()),
                hidden ? null : lens.blockedOf(r.authorId(), r.title()), !bare && polls.contains(r.id()), bare ? null : deals.get(r.id()), r.secretPost(),
                hidden ? null : PostProcessStatus.effective(b, r.processStatus()), bare ? null : debates.get(r.id()), purchase == null ? null : purchase.source(),
                purchase != null && purchase.proofApproved(), hidden ? null : counsels.get(r.id()),
                r.groupId() == null && !r.anonymousPost() && r.authorId() != null && staffAuthors.contains(r.authorId()));
    }

    /**
     * 글 하나 — 볼 때 조회수가 오른다(중복 방지). 쓰기가 있어 읽기 전용 트랜잭션이 아니다.
     *
     * @param userId 로그인한 회원(비회원 null)
     * @param ip     요청한 사람의 IP(비회원 조회 중복 판정에 해시로만 쓴다)
     */
    @Transactional
    public PostDetailView detail(String idText, Long userId, String ip) {
        Instant now = Instant.now();
        PostEntity post = requireVisible(idText, now);
        BoardCatalogSnapshot s = catalog.snapshot();
        GroupPostGate.Resolved gate = groupGate.resolve(s, post, userId); // 소모임 글: 나가서 가림 404 · 비활성 403 · 비공개는 멤버만(403 GROUP_POST_PRIVATE)
        EffectiveBoard b = gate.board();
        if (post.isHiddenAt(now)) {
            if (post.sellerHiddenAt(now)) {
                // 판매자가 정지·중단한 사업자 핫딜 글(V127) — 404·신고 숨김 대신 안내만(본문·댓글·딜 없음, 조회수 그대로). 신청 건은 작성자에게만
                Long application = userId != null && userId.equals(post.getAuthorId()) ? dealReader.applicationIdOf(post.getId()) : null;
                throw new com.community.post.exception.DealSellerHiddenException(PostEntity.SELLER_PAUSED.equals(post.getHiddenReason()) ? "PAUSED" : "STOPPED",
                        b.slug(), b.name(), b.nameEn(), application == null ? null : Long.toString(application));
            }
            throw new PostHiddenException();
        }
        int dedupHours = s.security().viewCountDedupHours();
        String viewer = userId != null ? "m:" + userId : "g:" + Digests.sha256Hex(ip == null ? "" : ip);
        int viewCount = counters.recordView(post.getId(), viewer, now.minus(Duration.ofHours(dedupHours))) ? counters.incrementViews(post.getId())
                : post.getViewCount();
        boolean liked = userId != null && counters.postLiked(post.getId(), userId);
        List<Long> authorIds = post.getAuthorId() == null ? List.of() : List.of(post.getAuthorId());
        return view(post, b, s, userId, viewCount, liked, now, viewerBlocks.lens(userId, authorIds), groupInfo(gate, post, userId, s), null);
    }

    /**
     * 고친 뒤의 글(조회수는 그대로) — {@link PostWriteService#update} 가 같은 트랜잭션에서 부른다. 차단·메모는 싣지 않는다(응답 모양 그대로, 두 칸 null).
     *
     * @param warnings 저장은 됐지만 알릴 것(핫딜 — 없으면 빈 목록)
     */
    PostDetailView viewAfterEdit(PostEntity post, GroupPostGate.Resolved gate, BoardCatalogSnapshot s, Long userId, Instant now, List<DealWarningView> warnings) {
        boolean liked = userId != null && counters.postLiked(post.getId(), userId);
        return view(post, gate.board(), s, userId, post.getViewCount(), liked, now, ViewerBlocks.Lens.none(), groupInfo(gate, post, userId, s), warnings);
    }

    /** 소모임 글의 {@code group} 칸(일반 글 null) — 공개 전환 권한은 보는 사람의 쓰기 자격까지 본다 */
    private PostGroupView groupInfo(GroupPostGate.Resolved gate, PostEntity post, Long userId, BoardCatalogSnapshot s) {
        if (!gate.groupPost()) {
            return null;
        }
        return groupGate.info(gate, post, userId == null ? null : actors.resolve(userId, s));
    }

    /**
     * @param lens  보는 사람의 차단·메모 — 글 {@code blocked}(제목 단어 판정, 게시판 글 목록과 같음)와 작성자 {@code memo}
     * @param group 소모임 글이면 소모임 칸 — 소모임 글에는 이전·다음 글이 없고(null) 댓글 많은 글 보호가 걸리지 않는다(원본과 같다)
     */
    private PostDetailView view(PostEntity post, EffectiveBoard b, BoardCatalogSnapshot s, Long userId, int viewCount, boolean liked, Instant now,
                                ViewerBlocks.Lens lens, PostGroupView group, List<DealWarningView> warnings) {
        AuthorMembers members = authors.forPosts(authors.members(post.getAuthorId() == null ? List.of() : List.of(post.getAuthorId())), List.of(post.getId()));
        boolean adultViewer = !post.isGroupPost() && adultGate.adult(userId); // 성인이 아니면 이전·다음 글에서 19금 글을 건너뛴다
        // 읽을 수 없는 비밀글도 건너뛴다(글쓴이는 자기 글을 본다). 운영진은 모두 읽는다 — 회원 판정은 비밀글을 쓰는 게시판에서만 읽는다
        // (비밀글을 끈 뒤 남은 비밀글은 운영진에게도 이웃 글로 내지 않는다 — 목록에서는 연다)
        boolean staffViewer = (b.secretAlways() || b.secretOptional()) && userId != null && actors.resolve(userId, s).staffOf(b.id());
        Optional<PostNeighborData> older = post.isGroupPost() ? Optional.empty() : postQueries.older(b.id(), post.getId(), adultViewer, userId, staffViewer, now);
        Optional<PostNeighborData> newer = post.isGroupPost() ? Optional.empty() : postQueries.newer(b.id(), post.getId(), adultViewer, userId, staffViewer, now);
        PostAuthorView author = authors.ofPost(post.getId(), post.getAuthorId(), post.getGuestName(), post.getAuthorIp(), post.isAnonymous(), members, s).withMemo(lens.memoOf(post.getAuthorId()))
                .withProfile(authors.detailProfile(post.getAuthorId(), members)); // 작성자 자기소개·공개 범위는 상세에만(profile-privacy-contract — 숨긴 글은 여기 오지 않는다)
        if (!post.isGroupPost() && !post.isAnonymous() && post.getAuthorId() != null) {
            // 개척자 깃발(pioneer-history-contract 규칙 11·12) — 그 게시판 글에서
            PioneerBadges.Display flags = pioneerBadges.forBoard(b.id(), List.of(post.getAuthorId()));
            author = author.withPioneer(flags.badge(post.getAuthorId()), flags.hidesTitle(post.getAuthorId()));
        }
        DebateReader.Status highlight = debate.status(post.getId(), now);
        PostDealView deal = post.isGroupPost() ? null : dealReader.forPost(post, b, userId, now);
        boolean staffAuthor = staffAuthor(b, post, userId);
        BlockedWordMask words = blockedWords.forPost(s, b.id()); // 이웃 글도 같은 게시판이다
        return new PostDetailView(Long.toString(post.getId()), new PostBoardRefView(Long.toString(b.id()), b.slug(), b.name(), b.nameEn(), b.color(), b.listEmoji()),
                prefixRef(b, post.getPrefixId()), words.text(post.getTitle()), post.getContentFormat().name(), words.content(post.getContentFormat(), post.getContent()),
                author, post.getCreatedAt(), post.getEditedAt(), viewCount,
                post.getLikeCount(), liked, post.getCommentCount(), post.isAdult(), userId != null && userId.equals(post.getAuthorId()),
                protection(b, post), post.getDeleteScheduledAt(), older.map(n -> new PostNeighborView(Long.toString(n.id()), words.text(n.title()))).orElse(null),
                newer.map(n -> new PostNeighborView(Long.toString(n.id()), words.text(n.title()))).orElse(null), Boolean.TRUE.equals(s.security().externalLinkNofollow()),
                lens.blockedOf(post.getAuthorId(), post.getTitle()), highlight.highlighted(), debate.summary(highlight, post, b, userId, now),
                pollReader.forPost(post, userId, now), group, deal, dealReader.moderationFor(deal, b, userId), warnings,
                staffAuthor || BoardStaffActionService.noticeOrPinned(b, post), staffAuthor, post.isSecret(),
                PostProcessStatus.effective(b, post.getProcessStatus()), PostProcessStatus.effectiveAt(b, post.getProcessStatusAt()),
                statusChanger.lastNote(b, post.getId()), new PostViewerView(canChangeStatus(b, s, post, userId)), thumbnailFor(post, userId),
                words.tags(tagStore.of(post.getId())), words.sources(PostSources.fromJson(post.getSources())), purchases.view(post),
                keyPoints(post, words));
    }

    /** 글 보기의 핵심 포인트(V328 — 뉴스 글만, 없으면 null). 보는 사람의 차단 단어는 제목·태그처럼 가린다 */
    private static List<String> keyPoints(PostEntity post, BlockedWordMask words) {
        List<String> points = PostKeyPoints.fromJson(post.getKeyPoints());
        return points == null ? null : points.stream().map(words::text).toList();
    }

    /**
     * 글 보기의 대표 썸네일({@code thumbnail}) — 글쓴이 본인(회원 글 · 소모임 글 아님)에게만(고치기 화면이 쓴다), 그 밖 null. 질의 두세 번(선택 · 본문 이미지 · 고른 그림).
     * 게시판 정책 {@code authorThumbnailEnabled} 와 무관하게 싣는다(화면은 게시판 값으로 줄을 보일지 정한다)
     */
    private PostThumbnailView thumbnailFor(PostEntity post, Long userId) {
        if (userId == null || !userId.equals(post.getAuthorId()) || post.isGroupPost()) {
            return null;
        }
        PostThumbnailChoices.Detail d = thumbnailChoices.detail(post.getId(), post.getContentFormat() == ContentFormat.HTML ? post.getContent() : null);
        return new PostThumbnailView(d.mode(), d.setBy(), d.imageId() == null ? null : Long.toString(d.imageId()), d.fileId() == null ? null : Long.toString(d.fileId()),
                d.url());
    }

    /** 보는 사람이 처리 상태를 바꿀 수 있는가(V168 {@code viewer.canChangeStatus}) — 상태를 쓰지 않는 게시판·비회원이면 질의하지 않는다 */
    private boolean canChangeStatus(EffectiveBoard b, BoardCatalogSnapshot s, PostEntity post, Long userId) {
        return b.statusEnabled() && userId != null && secretGate.statusChanger(s, post, userId) != null;
    }

    /** 보는 사람이 그 게시판 매니저·스텝이고 글쓴이가 같은 게시판 매니저·스텝인가(처리·제재 대상 보호 — 그 밖의 보는 사람은 늘 false) */
    private boolean staffAuthor(EffectiveBoard b, PostEntity post, Long userId) {
        return !post.isGroupPost() && !post.isAnonymous() && post.getAuthorId() != null && staffActions.protectedAuthorsFor(b.id(), userId).contains(post.getAuthorId());
    }

    /** 글의 댓글 많은 글 보호 — 소모임 글은 걸리지 않는다(게시판 정책을 받지 않는다 — 원본 「운영진·운영자·소모임 글은 해당 없다」) */
    static PostProtectionView protection(EffectiveBoard b, PostEntity post) {
        if (post.isGroupPost()) {
            return new PostProtectionView(false, false, b.commentProtectDelete(), b.commentProtectDelayMinutes(), b.commentProtectMin());
        }
        return protection(b, post.getCommentCount());
    }

    /** 댓글 많은 글 보호 — 보이는 댓글 수가 기준 이상이면 보호 중 */
    static PostProtectionView protection(EffectiveBoard b, int visibleComments) {
        boolean active = b.commentProtectMin() > 0 && visibleComments >= b.commentProtectMin();
        return new PostProtectionView(active, active && b.commentProtectEdit(), b.commentProtectDelete(), b.commentProtectDelayMinutes(),
                b.commentProtectMin());
    }

    /**
     * 읽을 수 없는 비밀글이면 403 {@code SECRET_POST}({@link SecretPostGate}) — {@code GroupPostGate#resolve} 를 거치지 않는 글 API(찬반 토론·의견 고정 요청·신고)가 부른다.
     * 성인 전용 게시판(V226 — adult-board-contract)의 글은 숨김이면 없는 글과 같은 404 {@code POST_NOT_FOUND}, 핀이 필요하면 403
     * {@code ADULT_BOARD_PIN_REQUIRED}({@code GroupPostGate#resolve} 와 같은 판정 — {@code AdultBoardGate}).
     */
    public void requireSecretReadable(BoardCatalogSnapshot s, PostEntity post, Long viewerId) {
        if (!post.isGroupPost()) {
            adultBoards.requirePost(s.board(post.getBoardId()).orElse(null), viewerId);
        }
        secretGate.requireReadable(s, post, viewerId);
    }

    /** 보이는 글 — 형식이 틀리거나 없거나 지웠으면(예약 삭제 시각이 지났거나 임시저장 포함) 404 */
    public PostEntity requireVisible(String idText, Instant now) {
        Long id = parseId(idText);
        PostEntity post = id == null ? null : posts.findById(id).orElse(null);
        if (post == null || post.isGoneAt(now)) {
            throw new PostNotFoundException();
        }
        return post;
    }

    /**
     * 게시판 목록의 「IROBIT 한 줄 토크」 고정 줄(irobit-talk-contract) — 게시판에 한 줄 토크 말머리가 있을 때만 가장 최근 보이는 질문 글을 읽는다(질의 한 번).
     * 쪽·말머리·검색 거르기와 무관하다. 질문 글 노출은 {@link IrobitTalkQueries#latest} (지우지 않음 · 숨기지 않음 · 비밀·19금·소모임 글 아님).
     */
    private PostIrobitTalkView irobitTalk(EffectiveBoard b, BoardCatalogSnapshot s, Instant now) {
        return IrobitTalk.prefixOf(b)
                .flatMap(p -> talkQueries.latest(List.of(p.id()), now))
                .map(t -> new PostIrobitTalkView(Long.toString(t.id()), blockedWords.forPost(s, b.id()).text(t.title()), t.comments(), t.createdAt()))
                .orElse(null);
    }

    static PostPrefixRefView prefixRef(EffectiveBoard b, Long prefixId) {
        Optional<BoardPrefixInfo> prefix = b.prefix(prefixId);
        return prefix.map(p -> new PostPrefixRefView(Long.toString(p.id()), p.name(), p.staffOnly(), p.color(), p.counsel(), p.commonKey())).orElse(null);
    }

    /** 문자열 ID → long. 형식이 틀리면 null */
    public static Long parseId(String raw) {
        if (raw == null || raw.isBlank() || raw.strip().length() > 19) {
            return null;
        }
        try {
            long id = Long.parseLong(raw.strip());
            return id > 0 ? id : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
