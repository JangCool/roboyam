package com.community.hotdeal.service;

import com.community.board.service.BlockedWordDisplay;
import com.community.board.service.BlockedWordMask;
import com.community.board.dto.EffectiveBoard;
import com.community.hotdeal.dto.DealSettings;
import com.community.hotdeal.dto.response.DealSameRefView;
import com.community.hotdeal.dto.response.PostDealModerationView;
import com.community.hotdeal.dto.response.PostDealView;
import com.community.hotdeal.entity.PostDealEntity;
import com.community.hotdeal.repository.master.DealQueries;
import com.community.hotdeal.repository.master.PostDealRepository;
import com.community.post.dto.PostRowData;
import com.community.post.entity.PostEntity;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 딜의 보기({@link PostDealView}) — 글 상세·목록 줄·고치기 응답이 같은 모양을 쓴다. 상태·할인율·기간 종료·되돌리기 기한·HOT·같은 딜 수·제휴 표시 종류는 <b>읽을 때 지금 설정·규칙으로</b>
 * 계산한다(서버가 정하고 화면은 그대로 그린다 — 한 장의 계산은 shared {@link DealViewAssembler}, 관리자 핫딜 목록도 같은 것을 쓴다). 트랜잭션은 부르는 쪽이 연다.
 * 목록은 줄마다가 아니라 한 번에 센다(종료 요청·같은 딜).
 */
@Component
public class DealReader {

    public static final String BUY_PATH = DealViewAssembler.BUY_PATH;
    public static final String KIND_MEMBER = DealViewAssembler.KIND_MEMBER;
    public static final String KIND_SITE = DealViewAssembler.KIND_SITE;
    public static final int SAME_DEALS_MAX = 20;

    private final PostDealRepository deals;
    private final DealQueries queries;
    private final DealSettingsReader settings;
    private final DealViewAssembler assembler;
    private final DealModeration moderation;
    /** 같은 딜 제목의 금지어 가림(board-contract 「금지어」) */
    private final BlockedWordDisplay blockedWords;

    public DealReader(PostDealRepository deals, DealQueries queries, DealSettingsReader settings, DealViewAssembler assembler, DealModeration moderation,
                      BlockedWordDisplay blockedWords) {
        this.blockedWords = blockedWords;
        this.moderation = moderation;
        this.deals = deals;
        this.queries = queries;
        this.settings = settings;
        this.assembler = assembler;
    }

    /** 사업자 글의 신청 건(회원 글·딜 없음 null) */
    public Long applicationIdOf(long postId) {
        return deals.findById(postId).filter(PostDealEntity::isBusiness).map(PostDealEntity::getBizApplicationId).orElse(null);
    }

    /** 글 상세의 {@code deal} — 핫딜 게시판이 아니거나 딜 줄이 없으면 null */
    public PostDealView forPost(PostEntity post, EffectiveBoard b, Long viewerId, Instant now) {
        if (!DealWriter.dealBoard(b)) {
            return null;
        }
        return deals.findById(post.getId()).map(d -> {
            DealSettings s = settings.current();
            List<Long> ids = List.of(d.getPostId());
            DealQueries.EndCounts counts = queries.endRequestCounts(ids).get(d.getPostId());
            String mine = viewerId == null ? null : queries.myEndRequests(ids, viewerId).get(d.getPostId());
            int live = queries.liveCountsByKey(List.of(d.getProductUrlKey()), s.autoExpireDays(), now).getOrDefault(d.getProductUrlKey(), 0);
            boolean selfCounted = d.view(s.autoExpireDays(), now).live() && !post.isGroupPost() && !post.isHiddenAt(now);
            boolean operatorAuthor = DealViewAssembler.byOperator(assembler.operatorAuthors(List.of(d), s), d);
            PostDealView v = view(d, post.getLikeCount(), counts, mine, Math.max(0, live - (selfCounted ? 1 : 0)), s, now, operatorAuthor);
            // 사업자 글의 신청 건 — 보는 사람이 그 사업자(작성자)일 때만(딜 카드 [일시 정지] — biz-pause-contract, V127)
            boolean author = viewerId != null && d.isBusiness() && d.getBizApplicationId() != null && viewerId.equals(post.getAuthorId());
            return author ? v.withApplicationId(Long.toString(d.getBizApplicationId())) : v;
        }).orElse(null);
    }

    /**
     * 글 상세의 {@code dealModeration} — 딜이 있고 보는 사람이 그 게시판의 매니저·스텝(활성 회원 — 정지·영구 정지면 아님)일 때만. 매번 지정 표를 다시 읽는다.
     * {@code canEnd} = 종료가 아님(진행·의심·기간 지남), {@code canReopen} = 종료.
     *
     * @param deal 이 글의 {@link #forPost} 결과(null 이면 null)
     */
    public PostDealModerationView moderationFor(PostDealView deal, EffectiveBoard b, Long viewerId) {
        if (deal == null || viewerId == null || !DealWriter.dealBoard(b)) {
            return null;
        }
        String role = moderation.boardRole(b.id(), viewerId);
        if (role == null) {
            return null;
        }
        boolean ended = PostDealEntity.ENDED.equals(deal.status());
        return new PostDealModerationView(role, !ended, ended);
    }

    /**
     * 목록 줄들의 {@code deal}(숨긴 줄은 빼고 넘긴다) — 글 ID → 딜. 딜 줄이 없는 글은 빠진다.
     */
    public Map<Long, PostDealView> forRows(List<PostRowData> rows, EffectiveBoard b, Long viewerId, Instant now) {
        Map<Long, PostDealView> out = new HashMap<>();
        if (!DealWriter.dealBoard(b) || rows.isEmpty()) {
            return out;
        }
        DealSettings s = settings.current();
        List<Long> ids = rows.stream().map(PostRowData::id).toList();
        List<PostDealEntity> found = deals.findAllById(ids);
        if (found.isEmpty()) {
            return out;
        }
        Map<Long, DealQueries.EndCounts> counts = queries.endRequestCounts(ids);
        Map<Long, String> mine = viewerId == null ? Map.of() : queries.myEndRequests(ids, viewerId);
        Map<String, Integer> live = queries.liveCountsByKey(found.stream().map(PostDealEntity::getProductUrlKey).distinct().toList(), s.autoExpireDays(), now);
        Map<Long, Integer> likes = new HashMap<>();
        rows.forEach(r -> likes.put(r.id(), r.likeCount() == null ? 0 : r.likeCount()));
        Set<Long> operatorAuthors = assembler.operatorAuthors(found, s); // 작성자 판정은 한 번에(줄마다 묻지 않는다)
        for (PostDealEntity d : found) {
            boolean selfCounted = d.view(s.autoExpireDays(), now).live();
            int same = Math.max(0, live.getOrDefault(d.getProductUrlKey(), 0) - (selfCounted ? 1 : 0));
            out.put(d.getPostId(), view(d, likes.getOrDefault(d.getPostId(), 0), counts.get(d.getPostId()), mine.get(d.getPostId()), same, s, now,
                    DealViewAssembler.byOperator(operatorAuthors, d)));
        }
        return out;
    }

    /** 그 회원이 이 글들에 보낸 종료 요청 사유(글 ID → 사유) — 공용 캐시 줄에 덧입힐 때({@code PostFeedRows#overlay}) */
    public Map<Long, String> myEndRequests(java.util.Collection<Long> postIds, long viewerId) {
        return queries.myEndRequests(postIds, viewerId);
    }

    /** 공개·진행 중인 같은 딜(이 글 제외, 최신 차례) */
    public List<DealSameRefView> same(PostDealEntity d, Instant now) {
        return same(d.getProductUrlKey(), d.getPostId(), now, SAME_DEALS_MAX);
    }

    public List<DealSameRefView> same(String key, Long excludePostId, Instant now, int limit) {
        BlockedWordMask words = blockedWords.mask();
        return queries.sameDeals(key, excludePostId, settings.current().autoExpireDays(), now, limit).stream()
                .map(r -> new DealSameRefView(Long.toString(r.postId()), words.text(r.title()), r.dealPrice(), r.shippingFee(), r.createdAt())).toList();
    }

    PostDealView view(PostDealEntity d, int likeCount, DealQueries.EndCounts counts, String mine, int sameCount, DealSettings s, Instant now,
                      boolean operatorAuthor) {
        return assembler.view(d, likeCount, counts, mine, sameCount, s, now, null, operatorAuthor); // 공개 응답은 OG 원본 주소를 싣지 않는다
    }
}
