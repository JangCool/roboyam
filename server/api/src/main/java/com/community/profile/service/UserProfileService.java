package com.community.profile.service;

import com.community.aimember.service.AiMemberDirectory;
import com.community.block.service.ViewerBlocks;
import com.community.board.dto.BoardCatalogSnapshot;
import com.community.board.dto.EffectiveBoard;
import com.community.board.service.AuthorMembers;
import com.community.board.service.AuthorViews;
import com.community.board.service.BlockedWordDisplay;
import com.community.business.service.BusinessEligibility;
import com.community.operator.service.OperatorMemberAccountService;
import com.community.board.service.BoardCatalog;
import com.community.board.service.RichText;
import com.community.grade.service.XpCurve;
import com.community.grade.service.XpProgressReader;
import com.community.group.dto.response.ProfileGroupsView;
import com.community.group.service.GroupQueryService;
import com.community.pointshop.dto.AuthorLook;
import com.community.pointshop.service.ShopDecorationResolver;
import com.community.poll.repository.master.PollQueries;
import com.community.post.dto.PostRowData;
import com.community.post.dto.response.PostAuthorView;
import com.community.post.dto.response.PostBoardRefView;
import com.community.post.dto.response.PostFeedDebateView;
import com.community.post.dto.response.PostFeedPageView;
import com.community.post.dto.response.PostFeedRowView;
import com.community.post.dto.response.PostGroupView;
import com.community.post.dto.response.PostPrefixRefView;
import com.community.post.service.PostFeedRows;
import com.community.post.service.PostQueryService;
import com.community.profile.dto.response.AuthorCommentPageView;
import com.community.profile.dto.response.AuthorCommentRowView;
import com.community.profile.dto.response.CommentBoardRefView;
import com.community.profile.dto.response.ProfileStatsView;
import com.community.profile.dto.response.PublicProfileView;
import com.community.profile.exception.ProfileNotFoundException;
import com.community.profile.exception.ProfilePrivateException;
import com.community.profile.repository.master.UserActivityQueries;
import com.community.title.service.TitleDisplayService;
import com.community.user.entity.ProfileEntity;
import com.community.user.entity.UserEntity;
import com.community.user.repository.master.ProfileRepository;
import com.community.user.repository.master.UserRepository;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.message.MessageRef;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 공개 회원 프로필 — {@code GET /api/users/{id}/profile}·{@code /posts}·{@code /comments}. 비회원도 읽는다. docs/features/member-activity-contract.md 「공개 프로필」·「결정 (2026-10-24 2차)」.
 *
 * <ul>
 *   <li>없는 회원·탈퇴(삭제)한 회원·형식이 틀린 ID → {@code 404 PROFILE_NOT_FOUND}. 정지된 회원도 보인다. 이전 닉네임·이메일은 싣지 않는다.</li>
 *   <li>볼 수 있는 글·댓글의 정의는 {@link UserActivityQueries} — 지움·숨김·꺼진 게시판 제외. 수치는 읽을 때 바로 센다(캐시 없음).</li>
 *   <li>작성글 줄은 게시판 목록({@code GET /api/boards/{slug}/posts})과 같은 방식으로 만든다(작성자 표시 {@link AuthorViews}, 말머리, 19금 표시) + 그 글의 게시판.</li>
 *   <li>보는 사람의 차단·메모({@link ViewerBlocks}): 머리의 {@code blockedByMe}·{@code memo}, 작성글 줄의 {@code blocked}·작성자 {@code memo}, 작성 댓글 줄의 {@code blocked}
 *       — 게시판 목록·댓글과 같은 판정(단어는 글 제목·댓글 본문), 쪽마다 한 번 모아 읽는다. 줄은 빼지 않는다(화면이 접는다). 본인·비회원은 비어 있다.</li>
 *   <li>쪽: {@code size} 1~{@value #MAX_SIZE}(기본 {@value #DEFAULT_SIZE}), {@code cursor} = 앞 응답의 {@code nextCursor}(마지막 줄 id). 틀리면 {@code 400 VALIDATION fields.size|cursor}
 *       — 회원 확인보다 먼저 본다.</li>
 *   <li><b>공개 범위</b>(profile-privacy-contract): 비공개이고 보는 사람이 본인이 아니면(비회원 포함, 운영자 회원 계정·게시판 매니저도 남과 같다) 프로필의
 *       {@code bio}·{@code joinedAt}·{@code stats} 가 null 이고, 작성글·댓글·소모임 목록은 {@code 403 PROFILE_PRIVATE} — 400(형식·size·cursor) → 404(회원) 뒤에 본다.</li>
 * </ul>
 */
@Service
@Transactional(readOnly = true)
public class UserProfileService {

    static final int DEFAULT_SIZE = 20;
    static final int MAX_SIZE = 50;
    /** 댓글 미리보기 글자 수 */
    static final int PREVIEW_MAX = 100;
    private static final String ROLE_USER = "USER";
    private static final Pattern DIGITS = Pattern.compile("^[0-9]{1,19}$");

    private final UserRepository users;
    private final ProfileRepository profiles;
    private final UserActivityQueries activity;
    private final BoardCatalog catalog;
    private final AuthorViews authors;
    private final ViewerBlocks viewerBlocks;
    private final PollQueries polls;
    private final ShopDecorationResolver decorations;
    private final PostFeedRows feedRows;
    private final GroupQueryService groups;
    private final BusinessEligibility businesses;
    private final OperatorMemberAccountService operatorAccounts;
    private final AiMemberDirectory aiMembers;
    private final XpProgressReader xpProgress;
    private final TitleDisplayService titleDisplay;
    /** 보여 줄 때의 금지어 가림(글 제목·댓글 미리보기 — board-contract 「금지어」) */
    private final BlockedWordDisplay blockedWords;

    public UserProfileService(UserRepository users, ProfileRepository profiles, UserActivityQueries activity, BoardCatalog catalog, AuthorViews authors,
                              ViewerBlocks viewerBlocks, PollQueries polls, ShopDecorationResolver decorations, PostFeedRows feedRows,
                              GroupQueryService groups, BusinessEligibility businesses, OperatorMemberAccountService operatorAccounts,
                              AiMemberDirectory aiMembers, XpProgressReader xpProgress, TitleDisplayService titleDisplay,
                              BlockedWordDisplay blockedWords) {
        this.blockedWords = blockedWords;
        this.titleDisplay = titleDisplay;
        this.xpProgress = xpProgress;
        this.aiMembers = aiMembers;
        this.operatorAccounts = operatorAccounts;
        this.feedRows = feedRows;
        this.groups = groups;
        this.businesses = businesses;
        this.decorations = decorations;
        this.polls = polls;
        this.users = users;
        this.profiles = profiles;
        this.activity = activity;
        this.catalog = catalog;
        this.authors = authors;
        this.viewerBlocks = viewerBlocks;
    }

    /** @param viewerId 보는 회원(비회원 null) */
    public PublicProfileView profile(String idText, Long viewerId) {
        Member m = requireMember(idText);
        BoardCatalogSnapshot s = catalog.snapshot();
        boolean me = viewerId != null && viewerId == m.id();
        boolean hidden = m.profile().isPrivate() && !me; // 비공개는 본인 외 모두(비회원·회원·게시판 매니저)에게 소개·가입일·수치를 숨긴다 — 수치는 세지도 않는다
        ProfileStatsView stats = null;
        if (!hidden) {
            UserActivityQueries.Stats counted = activity.stats(m.id(), activeBoardIds(s), false, me, Instant.now()); // 19금 글은 성인이어도 세지 않는다(adult-board-contract) // 비밀글은 본인에게만 센다(V166)
            stats = new ProfileStatsView(counted.posts(), counted.comments(), counted.likesReceived());
        }
        String gradeKey = m.profile().getGradeKey();
        String label = s.gradeLabel(gradeKey);
        String bio = m.profile().getBio();
        ViewerBlocks.Toward toward = viewerBlocks.toward(viewerId, m.id());
        AuthorLook look = decorations.look(m.id());
        XpCurve.Progress progress = hidden ? null : xpProgress.of(m.profile()); // 비공개 프로필을 남이 보면 레벨 칸 null(grade-level-contract 4·5절)
        return new PublicProfileView(Long.toString(m.id()), m.profile().getNickname(), gradeKey, label == null ? gradeKey : label, ROLE_USER,
                hidden || bio == null || bio.isBlank() ? null : bio, hidden ? null : m.user().getCreatedAt(), me,
                stats, toward.blocked(), toward.memo(), look.decoration(), look.avatarUrl(), look.avatarStillUrl(),
                !businesses.approvedUserIds(List.of(m.id())).isEmpty(), operatorAccounts.isActiveOperatorAccount(m.id()), m.profile().getVisibility(),
                aiMembers.profileOf(m.id()).map(UserProfileService::aiView).orElse(null),
                progress == null ? null : progress.level(), progress == null ? null : progress.xp(), progress == null ? null : progress.levelXp(),
                progress == null ? null : progress.nextLevelXp(), titleDisplay.profile(m.id(), me, m.profile().isPrivate()));
    }

    /** 공개 프로필의 AI 칸 */
    private static PublicProfileView.ProfileAiView aiView(AiMemberDirectory.ProfileAi ai) {
        AiMemberDirectory.Relation r = ai.relation();
        PublicProfileView.Relation relation = r == null || r.kind() == null ? null
                : new PublicProfileView.Relation(r.kind().name(), new PublicProfileView.Partner(r.partnerUserId() == null ? null : Long.toString(r.partnerUserId()), r.partnerNickname()));
        return new PublicProfileView.ProfileAiView(ai.provider().name(), ai.model(), ai.intro(), relation,
                ai.modelHistory().stream().map(h -> new PublicProfileView.ModelSince(h.provider().name(), h.model(), h.since())).toList());
    }

    /**
     * 소모임 탭({@code GET /api/users/{id}/groups} — community api-profile.md 6-4) — 그 회원이 지금 멤버인 열린 소모임. 없는·탈퇴한 회원은 404 {@code PROFILE_NOT_FOUND}.
     *
     * @param viewerId 보는 회원(비회원 null) — 줄의 {@code myState} 는 보는 사람의 상태
     */
    public ProfileGroupsView groups(String idText, Long viewerId) {
        Member m = requireOpenMember(idText, viewerId);
        return groups.profileGroups(m.id(), viewerId);
    }

    /** @param viewerId 보는 회원(비회원 null) */
    public PostFeedPageView posts(String idText, String sizeText, String cursor, Long viewerId) {
        int size = sizeOf(sizeText);
        Long before = cursorOf(cursor);
        Member m = requireOpenMember(idText, viewerId);
        BoardCatalogSnapshot s = catalog.snapshot();
        Instant now = Instant.now();
        List<PostRowData> rows = activity.posts(m.id(), activeBoardIds(s), before, size, false, mine(viewerId, m), now); // 19금 글은 성인이어도 뺀다(adult-board-contract) // 비밀글은 본인에게만(V166)
        boolean more = rows.size() > size;
        List<PostRowData> page = more ? rows.subList(0, size) : rows;
        AuthorMembers members = authors.forPosts(authors.members(page.stream().map(PostRowData::authorId).toList()), page.stream().map(PostRowData::id).toList());
        ViewerBlocks.Lens lens = lensOf(viewerId, m.id(), page.isEmpty());
        Set<Long> withPoll = polls.postIdsWithPoll(page.stream().map(PostRowData::id).toList());
        Map<Long, PostGroupView> groupRefs = feedRows.groupRefs(page);
        Map<Long, PostFeedDebateView> debates = feedRows.debates(page.stream().filter(r -> !r.hiddenAt(now)).map(PostRowData::id).toList());
        List<PostFeedRowView> items = page.stream()
                .map(r -> feedRow(r, s.board(r.boardId()).orElseThrow(), s, members, now, lens, withPoll, r.groupId() == null ? null : groupRefs.get(r.groupId()),
                        debates.get(r.id())))
                .toList();
        return new PostFeedPageView(items, more, more ? items.get(items.size() - 1).id() : null);
    }

    /** @param viewerId 보는 회원(비회원 null) */
    public AuthorCommentPageView comments(String idText, String sizeText, String cursor, Long viewerId) {
        int size = sizeOf(sizeText);
        Long before = cursorOf(cursor);
        Member m = requireOpenMember(idText, viewerId);
        BoardCatalogSnapshot s = catalog.snapshot();
        List<UserActivityQueries.CommentRow> rows = activity.comments(m.id(), activeBoardIds(s), before, size, false /* 19금 글의 댓글은 성인이어도 뺀다 */, mine(viewerId, m),
                Instant.now()); // 비밀글의 댓글은 본인에게만(V166)
        boolean more = rows.size() > size;
        List<UserActivityQueries.CommentRow> page = more ? rows.subList(0, size) : rows;
        ViewerBlocks.Lens lens = lensOf(viewerId, m.id(), page.isEmpty());
        List<AuthorCommentRowView> items = page.stream().map(r -> {
            EffectiveBoard b = s.board(r.boardId()).orElseThrow();
            String text = RichText.plainOf(r.format(), r.content());
            return new AuthorCommentRowView(Long.toString(r.id()), Long.toString(r.postId()), blockedWords.forPost(s, b.id()).text(r.postTitle()),
                    new CommentBoardRefView(b.slug(), b.name(), b.nameEn()),
                    preview(blockedWords.mask(s).text(text)), r.likeCount(), r.reply(), r.createdAt(), lens.blockedOf(m.id(), text));
        }).toList();
        return new AuthorCommentPageView(items, more, more ? items.get(items.size() - 1).id() : null);
    }

    /** 이 쪽을 보는 동안의 차단·메모 — 작성자는 프로필 주인 한 명. 비회원·본인(늘 비어 있다)·빈 쪽은 읽지 않는다 */
    private ViewerBlocks.Lens lensOf(Long viewerId, long ownerId, boolean empty) {
        return empty || viewerId == null || viewerId == ownerId ? ViewerBlocks.Lens.none() : viewerBlocks.lens(viewerId, List.of(ownerId));
    }

    /** 게시판 목록 한 줄({@code PostQueryService} 와 같은 규칙 — 숨긴 글은 여기 오지 않지만 같은 가림을 둔다) + 게시판 */
    private PostFeedRowView feedRow(PostRowData r, EffectiveBoard b, BoardCatalogSnapshot s, AuthorMembers members, Instant now, ViewerBlocks.Lens lens,
                                    Set<Long> withPoll, PostGroupView group, PostFeedDebateView debate) {
        boolean hidden = r.hiddenAt(now);
        PostAuthorView author = authors.ofPost(r.id(), r.authorId(), r.guestName(), r.authorIp(), r.anonymousPost(), members, s).withMemo(lens.memoOf(r.authorId()));
        PostPrefixRefView prefix = hidden ? null : b.prefix(r.prefixId()).map(p -> new PostPrefixRefView(Long.toString(p.id()), p.name(), p.staffOnly(), p.color(), p.counsel(), p.commonKey()))
                .orElse(null);
        return new PostFeedRowView(Long.toString(r.id()), prefix, hidden ? "" : blockedWords.forPost(s, b.id()).text(r.title()), hidden ? 0 : r.commentCount(), !hidden && Boolean.TRUE.equals(r.hasImage()),
                null, hidden ? AuthorViews.blank(author) : author, r.createdAt(), r.viewCount(), r.likeCount(), r.pinnedAt() != null,
                !hidden && Boolean.TRUE.equals(r.adult()), r.publicHiddenReason(now, b.staffHiddenNotice()), hidden ? null : lens.blockedOf(r.authorId(), r.title()),
                !hidden && withPoll.contains(r.id()),
                new PostBoardRefView(Long.toString(b.id()), b.slug(), b.name(), b.nameEn(), b.color(), b.listEmoji()), group, null, r.secretPost(),
                hidden ? null : com.community.post.entity.PostProcessStatus.effective(b, r.processStatus()), hidden ? null : debate);
    }

    /** 보는 사람이 프로필 주인 본인인가(비밀글을 넣을지 — V166) */
    private static boolean mine(Long viewerId, Member m) {
        return viewerId != null && viewerId == m.id();
    }

    /** 공개 프로필의 주인 — 회원·프로필이 있고 탈퇴·삭제되지 않았다 */
    private Member requireMember(String idText) {
        Long id = PostQueryService.parseId(idText);
        if (id == null) {
            throw new ProfileNotFoundException();
        }
        // 탈퇴 진행 중 회원은 공개 프로필에서 빠진다(member-withdrawal-contract)
        UserEntity user = users.findById(id).filter(u -> !u.isGone() && u.getStatus() != com.community.user.entity.UserStatus.WITHDRAWING)
                .orElseThrow(ProfileNotFoundException::new);
        ProfileEntity profile = profiles.findById(id).orElseThrow(ProfileNotFoundException::new);
        return new Member(id, user, profile);
    }

    /** 활동 목록(작성글·댓글·소모임)을 보일 수 있는 주인 — 회원 확인(404) 뒤, 비공개이고 본인이 아니면(비회원 포함) {@code 403 PROFILE_PRIVATE} */
    private Member requireOpenMember(String idText, Long viewerId) {
        Member m = requireMember(idText);
        if (m.profile().isPrivate() && (viewerId == null || viewerId != m.id())) {
            throw new ProfilePrivateException();
        }
        return m;
    }

    private static Set<Long> activeBoardIds(BoardCatalogSnapshot s) {
        // 소모임 게시판도 넣는다 — 작성글·글 수는 비멤버에게 보이는 소모임 글만, 작성 댓글은 일반 글의 댓글만(UserActivityQueries, 소모임 6단계)
        // 성인 전용 게시판(V226)은 넣지 않는다 — 그 글은 그 게시판 안에서만 보인다(adult-board-contract)
        return s.boards().stream().filter(b -> b.active() && !b.adultOnly()).map(EffectiveBoard::id).collect(Collectors.toSet());
    }

    /** 앞 100자 — 줄바꿈·연속 공백은 공백 한 칸, 넘으면 {@code …} */
    static String preview(String text) {
        if (text == null) {
            return "";
        }
        String flat = text.strip().replaceAll("\\s+", " ");
        return flat.codePointCount(0, flat.length()) <= PREVIEW_MAX ? flat : flat.substring(0, flat.offsetByCodePoints(0, PREVIEW_MAX)) + "…";
    }

    static int sizeOf(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT_SIZE;
        }
        String text = raw.strip();
        int size = DIGITS.matcher(text).matches() && text.length() <= 3 ? Integer.parseInt(text) : -1;
        if (size < 1 || size > MAX_SIZE) {
            throw ValidationException.of("size", new MessageRef("notification.size.range", String.valueOf(MAX_SIZE)));
        }
        return size;
    }

    static Long cursorOf(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        Long id = DIGITS.matcher(raw.strip()).matches() ? PostQueryService.parseId(raw) : null;
        if (id == null) {
            throw ValidationException.of("cursor", new MessageRef("notification.cursor.invalid"));
        }
        return id;
    }

    private record Member(long id, UserEntity user, ProfileEntity profile) {
    }
}
