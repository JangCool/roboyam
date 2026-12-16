package com.community.irobittalk.service;

import com.community.block.service.ViewerBlocks;
import com.community.board.dto.BoardCatalogSnapshot;
import com.community.board.dto.EffectiveBoard;
import com.community.board.dto.BoardPrefixInfo;
import com.community.board.service.AuthorMembers;
import com.community.board.service.AuthorViews;
import com.community.board.service.BlockedWordDisplay;
import com.community.board.service.RichText;
import com.community.comment.entity.CommentEntity;
import com.community.home.dto.response.gadget.IrobitTalkDataView;
import com.community.irobittalk.entity.IrobitTalkQuestionAvatarsEntity;
import com.community.irobittalk.repository.master.IrobitTalkQueries;
import com.community.irobittalk.repository.master.IrobitTalkQuestionAvatarsRepository;
import com.community.pointshop.service.AvatarCatalog;
import com.community.post.dto.response.PostAuthorView;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

/**
 * 홈 「IROBIT 한 줄 토크」 가젯 데이터(irobit-talk-contract 「가젯 IROBIT_TALK」) — 보는 사람 없이 만든다(캐시 {@code gadget.IROBIT_TALK} 60초).
 * 주제마다: 그 주제 게시판들의 한 줄 토크 말머리 글 중 가장 최근 보이는 글 · 댓글 수 · 최근 답한 회원 3명 · 최근 답 한 줄. 질의 = 주제마다 글 1 + 댓글 1 + 프로필 1, 그리고 질문 글들의 아바타 줄 1(한 번에 — shared V358).
 * 보는 사람 몫(차단한 회원의 아바타·답 빼기)은 {@link #forViewer}.
 */
@Component
public class IrobitTalkGadgetReader {

    /** 최근 답한 회원 3명을 고를 때 읽는 최근 댓글 수(같은 회원이 여러 번 단 경우를 넘긴다) */
    private static final int RECENT_COMMENTS = 30;

    private final IrobitTalkQueries queries;
    private final AuthorViews authors;
    private final BlockedWordDisplay blockedWords;
    private final ViewerBlocks viewerBlocks;
    private final IrobitTalkQuestionAvatarsRepository questionAvatars;
    private final AvatarCatalog avatarCatalog;

    public IrobitTalkGadgetReader(IrobitTalkQueries queries, AuthorViews authors, BlockedWordDisplay blockedWords, ViewerBlocks viewerBlocks,
                                  IrobitTalkQuestionAvatarsRepository questionAvatars, AvatarCatalog avatarCatalog) {
        this.questionAvatars = questionAvatars;
        this.avatarCatalog = avatarCatalog;
        this.queries = queries;
        this.authors = authors;
        this.blockedWords = blockedWords;
        this.viewerBlocks = viewerBlocks;
    }

    /** @return 질문이 하나도 없으면 주제가 빈 값(가젯이 비었다) */
    @Transactional(readOnly = true)
    public IrobitTalkDataView build(JsonNode config, BoardCatalogSnapshot s, Instant now) {
        record Found(IrobitTalk.Topic topic, IrobitTalkQueries.TalkPost post) {
        }
        List<Found> found = new ArrayList<>();
        for (IrobitTalk.Topic topic : IrobitTalk.topics(config, s)) {
            List<Long> prefixIds = topic.boards().stream().map(IrobitTalk::prefixOf).flatMap(Optional::stream).filter(BoardPrefixInfo::active)
                    .map(BoardPrefixInfo::id).toList();
            if (!prefixIds.isEmpty()) {
                queries.latest(prefixIds, now).ifPresent(p -> found.add(new Found(topic, p)));
            }
        }
        if (found.isEmpty()) {
            return new IrobitTalkDataView(null, List.of());
        }
        String initial = found.stream().max(Comparator.comparing((Found f) -> f.post().createdAt()).thenComparing(f -> f.post().id())).map(f -> f.topic().key()).orElse(null);
        Map<Long, List<List<String>>> avatarGroups = avatarGroups(found.stream().map(f -> f.post().id()).distinct().toList());

        List<IrobitTalkDataView.Topic> topics = new ArrayList<>();
        for (Found f : found) {
            IrobitTalkQueries.TalkPost p = f.post();
            EffectiveBoard b = s.board(p.boardId()).orElse(null);
            if (b == null) {
                continue;
            }
            List<CommentEntity> comments = queries.recentComments(p.id(), RECENT_COMMENTS, now);
            Set<Long> avatarIds = new LinkedHashSet<>();
            for (CommentEntity c : comments) {
                if (c.getAuthorId() != null && avatarIds.size() < IrobitTalk.AVATARS_MAX) {
                    avatarIds.add(c.getAuthorId());
                }
            }
            CommentEntity latest = comments.isEmpty() ? null : comments.getFirst();
            List<Long> memberIds = Stream.concat(avatarIds.stream(), Stream.ofNullable(latest).map(CommentEntity::getAuthorId).filter(Objects::nonNull)).distinct().toList();
            AuthorMembers members = authors.members(memberIds);
            List<IrobitTalkDataView.Avatar> avatars = avatarIds.stream().map(id -> {
                PostAuthorView a = authors.of(id, null, null, members, s);
                return new IrobitTalkDataView.Avatar(a.name(), a.avatarUrl(), id);
            }).toList();
            IrobitTalkDataView.LatestComment last = null;
            if (latest != null) {
                PostAuthorView a = authors.of(latest.getAuthorId(), latest.getGuestName(), null, members, s);
                String body = blockedWords.forPost(s, b.id()).text(IrobitTalk.cut(RichText.plainOf(latest.getContentFormat(), latest.getContent()), IrobitTalk.LATEST_COMMENT_MAX));
                last = new IrobitTalkDataView.LatestComment(a.name(), body, latest.getCreatedAt(), latest.getAuthorId());
            }
            topics.add(new IrobitTalkDataView.Topic(f.topic().key(), new IrobitTalkDataView.Board(b.slug(), b.name(), b.nameEn()),
                    new IrobitTalkDataView.Post(Long.toString(p.id()), blockedWords.forPost(s, b.id()).text(p.title()), p.createdAt(),
                            avatarGroups.getOrDefault(p.id(), List.of())), p.comments(), avatars, last));
        }
        return new IrobitTalkDataView(topics.isEmpty() ? null : initial, topics);
    }

    /** 질문 글들의 아바타 줄(한 번에 읽는다) — 글 ID → 그림 주소 묶음 목록. 카탈로그에 없는 ID·움직이는 아바타는 조용히 빼고, 그래서 빈 묶음도 뺀다 */
    private Map<Long, List<List<String>>> avatarGroups(List<Long> postIds) {
        Map<Long, List<List<String>>> out = new HashMap<>();
        if (postIds.isEmpty()) {
            return out;
        }
        for (IrobitTalkQuestionAvatarsEntity row : questionAvatars.findAllById(postIds)) {
            List<List<String>> groups = new ArrayList<>();
            for (List<String> g : IrobitTalk.avatarGroupsOf(row.getAvatarGroups())) {
                List<String> urls = g.stream().map(avatarCatalog::find).flatMap(Optional::stream).filter(a -> !a.animated()).map(AvatarCatalog.Avatar::url).toList();
                if (!urls.isEmpty()) {
                    groups.add(urls);
                }
            }
            if (!groups.isEmpty()) {
                out.put(row.getPostId(), List.copyOf(groups));
            }
        }
        return out;
    }

    /** 보는 사람이 차단한 회원(또는 차단 단어가 든 답)을 뺀다 — 비로그인이면 그대로 */
    public IrobitTalkDataView forViewer(IrobitTalkDataView d, Long viewerId) {
        if (viewerId == null || d.topics().isEmpty()) {
            return d;
        }
        Set<Long> ids = new LinkedHashSet<>();
        for (IrobitTalkDataView.Topic t : d.topics()) {
            t.recentAvatars().forEach(a -> ids.add(a.authorId()));
            if (t.latestComment() != null && t.latestComment().authorId() != null) {
                ids.add(t.latestComment().authorId());
            }
        }
        ViewerBlocks.Lens lens = viewerBlocks.lens(viewerId, ids);
        return new IrobitTalkDataView(d.initialTopic(), d.topics().stream().map(t -> new IrobitTalkDataView.Topic(t.key(), t.board(), t.post(), t.commentCount(),
                t.recentAvatars().stream().filter(a -> lens.blockedOf(a.authorId(), null) == null).toList(),
                t.latestComment() == null || lens.blockedOf(t.latestComment().authorId(), t.latestComment().body()) != null ? null : t.latestComment())).toList());
    }

}
