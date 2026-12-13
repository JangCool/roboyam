package com.community.board.service;

import com.community.audit.dto.AuditActions;
import com.community.audit.dto.AuditEvent;
import com.community.audit.entity.AuditResult;
import com.community.audit.service.AuditLogService;
import com.community.board.dto.BoardPolicyValues;
import com.community.board.dto.BoardSecurityValues;
import com.community.board.dto.NewBoard;
import com.community.board.dto.WriteTemplate;
import com.community.board.dto.request.BoardActiveRequest;
import com.community.board.dto.request.BoardCommonPrefixSaveRequest;
import com.community.board.dto.request.BoardCreateRequest;
import com.community.board.dto.request.BoardOrderRequest;
import com.community.board.dto.request.BoardPrefixSaveRequest;
import com.community.board.dto.request.BoardSaveRequest;
import com.community.board.dto.request.BoardWriteTemplateSaveRequest;
import com.community.board.dto.response.BoardDetailView;
import com.community.board.dto.response.BoardListItemView;
import com.community.board.dto.response.BoardListResponse;
import com.community.board.entity.BoardEntity;
import com.community.board.entity.BoardGadget;
import com.community.board.entity.BoardPrefixEntity;
import com.community.board.entity.BoardSecuritySettingEntity;
import com.community.board.exception.BoardHasGroupsException;
import com.community.board.exception.BoardHasPostsException;
import com.community.board.exception.BoardInvestmentNoticeLockedException;
import com.community.board.exception.BoardNameDuplicateException;
import com.community.board.exception.BoardNotFoundException;
import com.community.board.exception.BoardPrefixInUseException;
import com.community.board.exception.BoardPrefixLimitException;
import com.community.board.exception.BoardSlugDuplicateException;
import com.community.board.repository.master.BoardContentQueries;
import com.community.board.repository.master.BoardPrefixRepository;
import com.community.board.repository.master.BoardRepository;
import com.community.board.repository.master.BoardSecuritySettingRepository;
import com.community.grade.entity.GradeEntity;
import com.community.grade.repository.master.GradeRepositoryQDSL;
import com.community.group.entity.GroupCategoryEntity;
import com.community.group.repository.master.GroupRepository;
import com.community.group.service.GroupCategoryService;
import com.community.menu.service.MenuBoardLinker;
import com.community.permission.dto.AdminActor;
import com.community.permission.entity.Permission;
import com.community.permission.exception.PermissionDeniedException;
import com.community.permission.service.AccessDeniedRecorder;
import com.community.post.service.PostTags;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import com.community.zconfiguration.message.MessageRef;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 게시판 목록·만들기·설정 저장·켜고 끄기·순서·삭제 (docs/features/board-contract.md).
 *
 * <ul>
 *   <li>권한: 입구는 컨트롤러가 선언하고, 저장({@link #save})은 <b>바뀐 부분의 권한만</b> 여기서 본다 — 기본 정보·말머리 {@code board.manage},
 *       정책(잠금·안내문·가젯 노출 금지 포함) {@code board.settings}, 매니저·스텝 한도 칸 {@code board.staff.limit}. 모자라면 403 {@code PERMISSION_DENIED} + 감사 기록(DENIED).</li>
 *   <li>입력 오류는 400 {@code VALIDATION} + 칸 경로({@code name} · {@code policy.writeMin} · {@code prefixes[0].name} …). 칸 범위·값 목록은 {@link BoardFields}.</li>
 *   <li>이름은 대소문자 무시 유일(409 {@code BOARD_NAME_DUPLICATE}), slug 는 유일·만든 뒤 변경 불가(409 {@code BOARD_SLUG_DUPLICATE}).
 *       투자 고지는 켜기만(409 {@code BOARD_INVESTMENT_NOTICE_LOCKED}). 사용 중 고유 말머리 최대 15(409 {@code PREFIX_LIMIT}), 글이 있는 말머리는 못 지운다(409 {@code PREFIX_IN_USE}).</li>
 *   <li>공통 말머리({@code commonPrefixes} — board-lineup-contract): 켜고 끄기 · {@code remove} 로 지우기(글이 있으면 409 {@code PREFIX_IN_USE}) ·
 *       {@code common} 키로 다시 넣기(그 게시판에 없을 때만). 체험단({@code TRIAL})·모르는 키·이미 있는 키는 400 {@code commonPrefixes}. 말머리 묶음({@code board.manage}),
 *       감사 {@code BOARD_UPDATE} before/after 의 {@code commonPrefixes}(켜진 키) · {@code commonPrefixKeys}(있는 키).</li>
 *   <li>쓰기 자격: GUEST · 등급 키(등급 표에 있는 것) · STAFF, 댓글은 OFF 도. 핫딜·직접홍보는 GUEST 불가, 핫딜 글쓰기는 첫 등급(새싹) 불가.</li>
 *   <li>가젯 노출 금지({@code gadgetExclusions}): null 이면 그대로, 중복은 하나로(목록 순서로 저장), 모르는 값은 400 {@code gadgetExclusions}.</li>
 *   <li>광고 숨김({@code adsHidden}, V117): null 이면 그대로 — 정책 묶음({@code board.settings})으로 본다(가젯 노출 금지와 같은 「노출」 설정, 가정).</li>
 *   <li>운영 게시판 설정(V166 — 비밀글 방식 {@code secretMode} OFF·OPTIONAL·ALWAYS, 처리 상태 {@code statusEnabled}): null 이면 그대로, 정책 묶음({@code board.settings}),
 *       감사 {@code BOARD_UPDATE} before/after, {@code diffCount} 에 세지 않는다. 일반·소모임 게시판만 켤 수 있다(핫딜·직접홍보 400 {@code board.ops.generalOnly}).
 *       바꿔도 이미 쓴 글의 비밀 여부·상태 값은 그대로다.</li>
 *   <li>질문·답변 쓰기({@code qaEnabled}, V329 — ai-robot-lab-contract 「질문·답변」): null 이면 그대로, 정책 묶음({@code board.settings}), 감사 {@code BOARD_UPDATE} before/after,
 *       {@code diffCount} 에 세지 않는다. 일반 게시판만 켤 수 있다(그 밖 400 {@code board.qa.generalOnly}). 끄면 질문 칸·AI 첫 답·채택이 멈추고 이미 쓴 답·채택 기록은 그대로 남는다.</li>
 *   <li>글 목록 칩 위치({@code chipPosition}, V169 — ABOVE·BEFORE·BELOW): 목록 모양이라 기본 정보 묶음({@code board.manage}). null 이면 그대로, 빈 글자면 사이트 기본 따름(null 저장),
 *       모르는 값 400 {@code chipPosition}. 감사 {@code BOARD_UPDATE} before/after(사이트 기본은 빈 글자로 남는다), {@code diffCount} 에 세지 않는다.</li>
 *   <li>글 목록 말머리 모양({@code prefixStyle}, V195 — TEXT·MUTED·COLOR): 칩 위치와 같은 규칙(null 그대로 · 빈 글자 = 사이트 기본 · 모르는 값 400 {@code prefixStyle}).</li>
 *   <li>글 상세 아래 게시판 목록({@code detailList}, V224 — OFF·LIST·COMPACT): 목록 모양이라 기본 정보 묶음({@code board.manage}). null 이면 그대로,
 *       사이트 기본이 없어 빈 글자·모르는 값 400 {@code detailList}. 감사 {@code BOARD_UPDATE} before/after, {@code diffCount} 에 세지 않는다.</li>
 *   <li>성인 전용 게시판({@code adultOnly}, V226 — adult-board-contract): 기본 정보 묶음({@code board.manage}). null 이면 그대로, 일반 게시판만(그 밖 400 {@code adultOnly}
 *       {@code board.adultOnly.generalOnly}). 켜면 19금 허용도 켠 것으로 보고(말머리 「성인 전용」 검사도) 그 게시판의 기존 글을 모두 19금으로(감사 {@code after.adultMarkedPosts} — 말머리 표시와 합산).</li>
 *   <li>말머리 색(V195): 13색 키 · 직접 고른 {@code #rrggbb}(대문자로 와도 소문자로 정리해 저장 — 게시판 표시색은 대문자) · null/빈 글자 = 자동. 그 밖 400 {@code prefixes[i].color}.</li>
 *   <li>삭제는 삭제되지 않은 글(임시저장 포함)이 없을 때만(409 {@code BOARD_HAS_POSTS}) — 남은 삭제된 글·댓글도 함께 지운다.</li>
 *   <li>만들기는 종류 {@code GENERAL}(기본)·{@code GROUP}(소모임 — 메뉴에 자동으로 넣지 않는다)·{@code DEAL}(핫딜)만 — 직접홍보({@code PROMO})는 설치 프리셋만.
 *       핫딜 게시판은 설치 프리셋과 같은 길({@link BoardCreator} — 19금 끔, 가젯 노출 금지 인기글, 비회원 글쓰기 없음)에 글쓰기 최소 자격을 첫 등급 바로 위 등급으로 정해 만든다
 *       (등급이 하나 이하면 STAFF — 저장 검사 {@code board.policy.dealGrade} 와 맞게). 종류는 만든 뒤 바꿀 수 없다(저장 요청에 종류 칸이 없다). 소모임 분류({@code groupCategoryId})는 소모임 게시판만 받고
 *       {@code group.settings} 도 필요하며, 같은 트랜잭션으로 그 분류 끝에 할당한다(docs/features/group-contract.md).</li>
 *   <li>글 양식 여러 개 · 말머리 기본 양식 · 추천 태그(V297 — write-templates-contract): {@code writeTemplates}(null 그대로, 최대 8 — 안내문 묶음 {@code board.settings}) ·
 *       {@code suggestedTags}(null 그대로, 글 태그 규칙·띄어쓰기/대소문자 무시 중복 제거·새로 넣은 태그 금지어 검사, 최대 10 — 정책 묶음 {@code board.settings}) ·
 *       말머리 {@code templateKey}(말머리 묶음 {@code board.manage} — 저장 뒤 양식에 없는 key 면 400 {@code prefixes[i].templateKey}·{@code commonPrefixes[i].templateKey}).
 *       말머리를 보내지 않으면 지운 양식을 가리키던 연결은 서버가 없음으로 정리한다(양식 변경의 뒤처리라 말머리 권한을 보지 않는다).
 *       호환 칸 {@code write_template} 은 맨 앞 양식 본문으로 맞추고, 예전 요청 칸 {@code writeTemplate} 만 오면 맨 앞 양식 본문만 바꾼다.
 *       감사 {@code BOARD_UPDATE} before/after 의 {@code writeTemplates}(이름 목록 — 본문은 남기지 않는다) · {@code suggestedTags} · {@code prefixTemplates}(말머리 이름=양식 key).</li>
 *   <li>말머리 자동 고르기(V344 — prefix-auto-contract): 게시판 {@code prefixAuto}(null 그대로) · 말머리 줄 {@code keywords}(찾는 말 — {@link PrefixKeywords} 로 정리,
 *       틀리면 400 {@code prefixes[i].keywords}·{@code commonPrefixes[i].keywords}). 찾는 말이 null 이면 기존 말머리는 그대로, 새 말머리(고유 새 줄·공통 다시 넣기)는
 *       사전({@link PrefixKeywordDefaults})의 같은 이름 값. 말머리 묶음({@code board.manage}), 감사 {@code prefixAuto} · {@code prefixKeywords}(말머리 이름=찾는 말, 이름 차례).</li>
 *   <li>감사 기록은 바뀐 값만 before/after 로 남긴다.</li>
 * </ul>
 */
@Service
public class BoardService {

    private static final Logger log = LoggerFactory.getLogger(BoardService.class);
    private static final Set<String> STAFF_LIMIT_FIELDS = Set.of("managerMax", "staffPostDailyLimit", "staffCommentDailyLimit", "staffSanctionDailyLimit");

    private final BoardRepository boards;
    private final BoardPrefixRepository prefixes;
    private final BoardContentQueries content;
    private final BoardCreator creator;
    private final BoardViews views;
    private final GradeRepositoryQDSL grades;
    private final SnowflakeIdGenerator ids;
    private final AuditLogService audit;
    private final AccessDeniedRecorder denied;
    private final MenuBoardLinker menu;
    private final GroupCategoryService groupCategories;
    private final GroupRepository groups;
    private final BoardSecuritySettingRepository security;
    private final PrefixKeywordDefaults keywordDefaults;

    public BoardService(BoardRepository boards, BoardPrefixRepository prefixes, BoardContentQueries content, BoardCreator creator, BoardViews views,
                        GradeRepositoryQDSL grades, SnowflakeIdGenerator ids, AuditLogService audit, AccessDeniedRecorder denied,
                        MenuBoardLinker menu, GroupCategoryService groupCategories, GroupRepository groups, BoardSecuritySettingRepository security,
                        PrefixKeywordDefaults keywordDefaults) {
        this.security = security;
        this.keywordDefaults = keywordDefaults;
        this.boards = boards;
        this.prefixes = prefixes;
        this.content = content;
        this.creator = creator;
        this.views = views;
        this.grades = grades;
        this.ids = ids;
        this.audit = audit;
        this.denied = denied;
        this.menu = menu;
        this.groupCategories = groupCategories;
        this.groups = groups;
    }

    @Transactional(readOnly = true)
    public BoardListResponse list() {
        return new BoardListResponse(views.list());
    }

    @Transactional(readOnly = true)
    public BoardDetailView bySlug(String slug) {
        BoardEntity board = slug == null ? null : boards.findBySlug(slug.strip()).orElse(null);
        if (board == null) {
            throw new BoardNotFoundException();
        }
        return views.detail(board);
    }

    @Transactional(readOnly = true)
    public BoardDetailView byId(String boardId) {
        Long id = BoardRules.parseId(boardId);
        return views.detail(id == null ? notFound() : boards.findById(id).orElseGet(BoardService::notFound));
    }

    // ── 만들기 ─────────────────────────────────────────────────────────────

    @Transactional
    public BoardListItemView create(AdminActor actor, BoardCreateRequest request) {
        String name = BoardRules.strip(request == null ? null : request.name());
        String slug = BoardRules.strip(request == null ? null : request.slug());
        String description = BoardRules.strip(request == null ? null : request.description());
        String layout = request == null ? null : request.layout();
        String kind = request == null || request.kind() == null || request.kind().isBlank() ? BoardFields.KIND_GENERAL : request.kind().strip();
        String rawCategoryId = BoardRules.stripToNull(request == null ? null : request.groupCategoryId());
        String listEmoji = BoardRules.stripToNull(request == null ? null : request.listEmoji());

        Map<String, MessageRef> invalid = new LinkedHashMap<>();
        nameProblem(name).ifPresent(problem -> invalid.put("name", problem));
        listEmojiProblem(listEmoji).ifPresent(problem -> invalid.put("listEmoji", problem));
        if (slug.isEmpty()) {
            invalid.put("slug", new MessageRef("board.slug.required"));
        } else if (slug.length() < BoardFields.SLUG_MIN || slug.length() > BoardFields.SLUG_MAX) {
            invalid.put("slug", new MessageRef("board.slug.length", String.valueOf(BoardFields.SLUG_MIN), String.valueOf(BoardFields.SLUG_MAX)));
        } else if (!BoardFields.SLUG.matcher(slug).matches()) {
            invalid.put("slug", new MessageRef("board.slug.format"));
        } else if (BoardFields.SLUG_RESERVED.contains(slug)) {
            invalid.put("slug", new MessageRef("board.slug.reserved"));
        }
        descriptionProblem(description).ifPresent(problem -> invalid.put("description", problem));
        if (layout == null || !BoardFields.LAYOUTS.contains(layout)) {
            invalid.put("layout", new MessageRef("board.field.choice"));
        }
        // 관리자 화면은 일반·소모임·핫딜을 만든다(직접홍보는 설치 프리셋만)
        boolean group = BoardFields.KIND_GROUP.equals(kind);
        boolean deal = BoardFields.KIND_DEAL.equals(kind);
        if (!group && !deal && !BoardFields.KIND_GENERAL.equals(kind)) {
            invalid.put("kind", new MessageRef("board.field.choice"));
        }
        Long categoryId = null;
        if (rawCategoryId != null) {
            if (!group) {
                if (!invalid.containsKey("kind")) {
                    invalid.put("groupCategoryId", new MessageRef("board.groupCategory.groupOnly"));
                }
            } else {
                categoryId = BoardRules.parseId(rawCategoryId);
                if (categoryId == null) {
                    invalid.put("groupCategoryId", new MessageRef("board.groupCategory.missing"));
                }
            }
        }
        if (!invalid.isEmpty()) {
            throw new ValidationException(invalid);
        }
        // 분류를 고르면 group.settings 도 있어야 한다(입구는 board.manage)
        if (categoryId != null && !actor.can(Permission.GROUP_SETTINGS)) {
            denied.record(actor, "MISSING_PERMISSION", "GROUP_CATEGORY", Long.toString(categoryId), List.of(Permission.GROUP_SETTINGS.code()));
            throw new PermissionDeniedException();
        }
        // 분류 잠금을 게시판 행보다 먼저 잡는다 — 없는 분류면 400 fields.groupCategoryId 이고 게시판은 만들어지지 않는다
        GroupCategoryEntity category = categoryId == null ? null : groupCategories.lockForNewBoard(categoryId);
        if (boards.existsBySlug(slug)) {
            throw new BoardSlugDuplicateException();
        }
        List<BoardEntity> all = boards.findAllByOrderBySortOrderAscIdAsc();
        if (all.stream().anyMatch(board -> board.getName().equalsIgnoreCase(name))) {
            throw new BoardNameDuplicateException();
        }
        Instant now = Instant.now();
        int nextOrder = all.stream().mapToInt(BoardEntity::getSortOrder).max().orElse(0) + 1;
        // 소모임 게시판은 메뉴에 자동으로 넣지 않는다(BoardCreator 가 종류를 본다). 핫딜 게시판의 가젯 노출 금지(인기글)도 BoardCreator 가 종류로 정한다.
        // 핫딜 게시판은 말머리를 비워 넘긴다 — BoardCreator 가 공통을 끈 채 고유 말머리 로봇·AI·메이킹·기타로 만든다
        BoardEntity board = creator.create(new NewBoard(slug, name, null, description, kind, layout, !"CARD".equals(layout), null, false,
                deal ? dealWriteMin() : null, deal ? Set.of() : new HashSet<>(BoardFields.COMMON_PREFIXES), List.of()), nextOrder, actor.operatorId(), now);
        board.changeListEmoji(listEmoji); // 목록 이모지(V257) — 첫 flush 의 INSERT 에 실린다
        flushOrDuplicated();
        if (category != null) {
            // 같은 트랜잭션으로 분류 끝에 할당하고 그 분류의 updatedAt 을 올린다
            groupCategories.appendNewBoard(category, board.getId(), actor.operatorId(), now);
            boards.flush();
        }
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("slug", slug);
        after.put("name", name);
        after.put("layout", layout);
        after.put("kind", kind);
        if (listEmoji != null) {
            after.put("listEmoji", listEmoji);
        }
        if (category != null) {
            after.put("groupCategoryId", Long.toString(category.getId()));
        }
        audit.record(event(actor, AuditActions.BOARD_CREATE, board.getId()).with("before", Map.of()).with("after", after));
        log.info("게시판을 만들었다 boardId={} kind={} by operatorId={}", board.getId(), kind, actor.operatorId());
        return views.itemOf(board.getId());
    }

    /**
     * 새 핫딜 게시판의 글쓰기 최소 자격 — 첫 등급 바로 위 등급(보통 REGULAR, hotdeal-contract 「쓰기 등급 기본 일반」). 핫딜 글쓰기는 첫 등급 불가라
     * 저장 검사({@code board.policy.dealGrade})에 걸리지 않게 한다. 등급이 하나 이하면 STAFF.
     */
    private String dealWriteMin() {
        List<GradeEntity> ordered = grades.findAllOrdered();
        return ordered.size() >= 2 ? ordered.get(1).getGradeKey() : BoardFields.STAFF;
    }

    // ── 저장(기본 정보 + 정책 + 말머리) ──────────────────────────────────────

    @Transactional
    public BoardDetailView save(AdminActor actor, String boardId, BoardSaveRequest request) {
        BoardEntity board = lock(boardId);
        if (request == null) {
            throw ValidationException.of("name", new MessageRef("board.field.required"));
        }
        Input in = normalize(board, request);
        List<BoardPrefixEntity> current = views.sortedPrefixes(board.getId());
        List<BoardPrefixEntity> currentOwn = current.stream().filter(p -> !p.isCommon()).toList();
        Map<Long, BoardPrefixEntity> commonById = new LinkedHashMap<>();
        current.stream().filter(BoardPrefixEntity::isCommon).forEach(p -> commonById.put(p.getId(), p));
        Set<String> templateKeys = new HashSet<>();
        in.templates.forEach(t -> templateKeys.add(t.key()));
        if (in.prefixes == null) {
            // 말머리 목록이 없으면 고유 말머리를 그대로 둔다(모두 지우라는 뜻으로 읽지 않는다) — 기본 양식 연결만, 지운 양식을 가리키면 없음으로 정리한다
            in.prefixes = currentOwn.stream()
                    .map(p -> new BoardPrefixSaveRequest(Long.toString(p.getId()), p.getName(), p.isStaffOnly(), p.getColor(), p.isActive(), p.isAdultOnly(),
                            keptTemplateKey(p.getTemplateKey(), templateKeys), null)).toList(); // 찾는 말 null = 그대로
        }

        // 1) 바뀐 부분의 권한
        Map<String, Object> before = new LinkedHashMap<>();
        Map<String, Object> after = new LinkedHashMap<>();
        boolean basicChanged = diff(before, after, "name", board.getName(), in.name)
                | diff(before, after, "nameEn", board.getNameEn(), in.nameEn)
                | diff(before, after, "description", board.getDescription(), in.description)
                | diff(before, after, "layout", board.getLayout(), in.layout)
                | diff(before, after, "viewToggle", board.isViewToggle(), in.viewToggleEffective())
                | diff(before, after, "color", board.getColor(), in.color)
                | diff(before, after, "allowAdult", board.isAllowAdult(), in.allowAdult)
                | diff(before, after, "investmentNotice", board.isInvestmentNotice(), in.investmentNotice)
                | diff(before, after, "chipPosition", board.getChipPosition(), in.chipPosition)
                | diff(before, after, "prefixStyle", board.getPrefixStyle(), in.prefixStyle)
                | diff(before, after, "detailList", board.getDetailList(), in.detailList)
                | diff(before, after, "adultOnly", board.isAdultOnly(), in.adultOnly)
                | diff(before, after, "listEmoji", board.getListEmoji(), in.listEmoji)
                | diff(before, after, "newsCopyLink", board.isNewsCopyLink(), in.newsCopyLink);
        boolean settingsChanged = diff(before, after, "writeLock", board.getWriteLock(), in.writeLock)
                | diff(before, after, "introText", board.getIntroText(), in.introText)
                | diff(before, after, "writeGuideText", board.getWriteGuideText(), in.writeGuideText)
                | diff(before, after, "writeGuideInBody", board.isWriteGuideInBody(), in.writeGuideInBody)
                | diffTemplates(before, after, board.getWriteTemplates(), in.templates)
                | diff(before, after, "suggestedTags", board.getSuggestedTags(), in.suggestedTags)
                | diff(before, after, "gadgetExclusions", gadgetNames(board.getGadgetExclusions()), gadgetNames(in.gadgetExclusions))
                | diff(before, after, "adsHidden", board.isAdsHidden(), in.adsHidden)
                | diff(before, after, "secretMode", board.getSecretMode(), in.secretMode)
                | diff(before, after, "statusEnabled", board.isStatusEnabled(), in.statusEnabled)
                | diff(before, after, "qaEnabled", board.isQaEnabled(), in.qaEnabled)
                | diff(before, after, "authorMode", board.getAuthorMode(), in.authorMode);
        boolean limitChanged = false;
        Map<String, Object> oldPolicy = board.policy().toMap();
        Map<String, Object> newPolicy = in.policy.toMap();
        for (String field : BoardFields.POLICY_FIELDS) {
            if (diff(before, after, "policy." + field, oldPolicy.get(field), newPolicy.get(field))) {
                if (STAFF_LIMIT_FIELDS.contains(field)) {
                    limitChanged = true;
                } else {
                    settingsChanged = true;
                }
            }
        }
        CommonChanges common = commonChanges(commonById, request.commonPrefixes());
        // 말머리 기본 양식(V297) — 저장 뒤 공통 말머리 연결: 줄이 온 것은 그 값, 안 온 것은 지금 값(지운 양식이면 없음)
        Map<Long, String> commonTemplate = new LinkedHashMap<>();
        commonById.values().stream().filter(p -> !common.removed.contains(p.getId()))
                .forEach(p -> commonTemplate.put(p.getId(), common.templateKeys.containsKey(p.getId()) ? common.templateKeys.get(p.getId())
                        : keptTemplateKey(p.getTemplateKey(), templateKeys)));
        Map<Long, BoardPrefixEntity> ownCurrentById = new HashMap<>();
        currentOwn.forEach(p -> ownCurrentById.put(p.getId(), p));
        boolean linkChanged = explicitLinkChange(in.prefixes, ownCurrentById, commonById, commonTemplate, common, templateKeys);
        // 찾는 말(V344) — 새 말머리(고유 새 줄·공통 다시 넣기)에 찾는 말이 없으면 사전의 같은 이름 값
        boolean needDictionary = in.prefixes.stream().anyMatch(p -> p.keywords() == null && !existingOwn(p, ownCurrentById))
                || common.added.keySet().stream().anyMatch(key -> !common.addedKeywords.containsKey(key));
        PrefixKeywordDefaults.Lookup dictionary = needDictionary ? keywordDefaults.lookup() : new PrefixKeywordDefaults.Lookup(Map.of());
        boolean prefixChanged = diff(before, after, "commonPrefixes", activeCommon(commonById.values()), common.activeKeys(commonById.values()))
                | diff(before, after, "commonPrefixKeys", commonKeys(commonById.values()), common.presentKeys(commonById.values()))
                | diff(before, after, "prefixes", ownSummary(currentOwn), requestSummary(in.prefixes))
                | diff(before, after, "prefixAuto", board.isPrefixAuto(), in.prefixAuto)
                | diff(before, after, "prefixKeywords", currentKeywords(current),
                        requestKeywords(in.prefixes, ownCurrentById, commonById, common, dictionary))
                | !in.prefixKeywordProblems.isEmpty() | !common.keywordProblems.isEmpty() // 틀린 찾는 말도 말머리 변경으로 보고 권한부터 본다
                | common.problem != null; // 거절할 공통 말머리 요청도 말머리 변경으로 보고 권한부터 본다
        // 연결 감사(말머리 이름=양식 key, 이름 차례) — 지운 양식 때문에 끊긴 연결만 바뀐 것은 양식 변경(안내문 묶음)으로 보고 말머리 권한을 따로 보지 않는다
        diff(before, after, "prefixTemplates", currentLinks(current), requestLinks(in.prefixes, commonById, commonTemplate, common));
        requirePermissions(actor, board, basicChanged || prefixChanged || linkChanged, settingsChanged, limitChanged);

        // 2) 입력 검사
        List<GradeEntity> gradeList = grades.findAllOrdered();
        Set<String> gradeKeys = new HashSet<>();
        gradeList.forEach(g -> gradeKeys.add(g.getGradeKey()));
        Map<String, MessageRef> invalid = new LinkedHashMap<>();
        nameProblem(in.name).ifPresent(problem -> invalid.put("name", problem));
        if (in.nameEn != null && (in.nameEn.length() > BoardFields.NAME_EN_MAX || BoardRules.hasControl(in.nameEn))) {
            invalid.put("nameEn", new MessageRef("board.nameEn.length", String.valueOf(BoardFields.NAME_EN_MAX)));
        }
        descriptionProblem(in.description).ifPresent(problem -> invalid.put("description", problem));
        if (!BoardFields.LAYOUTS.contains(in.layout)) {
            invalid.put("layout", new MessageRef("board.field.choice"));
        }
        if (fixedLayout(board.getLayout()) && fixedLayout(in.layout) && in.viewToggle) {
            invalid.put("viewToggle", new MessageRef("board.viewToggle.card"));
        }
        if (!BoardFields.isColor(in.color)) {
            invalid.put("color", new MessageRef("board.color.invalid")); // 메뉴 글자 색(MenuRules.textColorProblem)과 같은 규칙
        }
        if (in.writeLock != null && !BoardFields.WRITE_LOCKS.contains(in.writeLock)) {
            invalid.put("writeLock", new MessageRef("board.field.choice"));
        }
        if (BoardRules.length(in.introText) > BoardFields.TEXT_MAX) {
            invalid.put("introText", new MessageRef("board.text.length", String.valueOf(BoardFields.TEXT_MAX)));
        }
        if (BoardRules.length(in.writeGuideText) > BoardFields.TEXT_MAX) {
            invalid.put("writeGuideText", new MessageRef("board.text.length", String.valueOf(BoardFields.TEXT_MAX)));
        }
        if (in.legacyTemplate) {
            // 예전 화면의 글 양식 한 칸 — 맨 앞 양식 본문만 바뀌었다
            if (!in.templates.isEmpty() && BoardRules.length(in.templates.get(0).content()) > BoardFields.TEMPLATE_MAX) {
                invalid.put("writeTemplate", new MessageRef("board.text.length", String.valueOf(BoardFields.TEMPLATE_MAX)));
            }
        } else if (in.templatesGiven) {
            checkTemplates(in.templates, invalid);
        }
        if (in.suggestedTagsProblem != null) {
            invalid.put("suggestedTags", in.suggestedTagsProblem);
        } else if (in.suggestedTagsGiven) {
            blockedSuggestedTag(board.getSuggestedTags(), in.suggestedTags)
                    .ifPresent(tag -> invalid.put("suggestedTags", new MessageRef("board.suggestedTags.blocked", tag)));
        }
        checkCommonTemplateKeys(common, templateKeys, invalid);
        BoardRules.check(newPolicy, policySpecs(), "policy.", true, gradeKeys, BoardFields.guestAllowed(board.getKind()), invalid);
        if (BoardFields.KIND_DEAL.equals(board.getKind()) && !gradeList.isEmpty() && gradeList.get(0).getGradeKey().equals(in.policy.writeMin())) {
            invalid.putIfAbsent("policy.writeMin", new MessageRef("board.policy.dealGrade"));
        }
        if (BoardFields.KIND_DEAL.equals(board.getKind()) && in.allowAdult) {
            invalid.put("allowAdult", new MessageRef("board.allowAdult.deal")); // 핫딜 게시판은 19금 끔 고정(hotdeal-contract 서버 규칙 8)
        }
        // 성인 전용 게시판(V226) — 일반 게시판만. 켜져 있으면 19금 허용도 켠 것으로 본다(말머리 「성인 전용」 검사)
        if (in.adultOnly && !BoardFields.KIND_GENERAL.equals(board.getKind())) {
            invalid.put("adultOnly", new MessageRef("board.adultOnly.generalOnly"));
        }
        checkPrefixes(in.prefixes, currentOwn, in.allowAdult || in.adultOnly, templateKeys, invalid);
        in.prefixKeywordProblems.forEach((index, problem) -> invalid.put("prefixes[" + index + "].keywords", problem));
        if (common.problem != null) {
            invalid.put("commonPrefixes", common.problem);
        }
        common.keywordProblems.forEach((index, problem) -> invalid.put("commonPrefixes[" + index + "].keywords", problem));
        if (in.gadgetUnknown) {
            invalid.put("gadgetExclusions", new MessageRef("board.field.choice"));
        }
        // 운영 게시판 설정(V166·V168) — 값 목록, 일반·소모임 게시판만 켤 수 있다(핫딜·직접홍보는 공개 홍보가 목적이라 비밀글이 맞지 않고 진행 상태는 딜 마감 상태가 있다)
        if (!BoardFields.SECRET_MODES.contains(in.secretMode)) {
            invalid.put("secretMode", new MessageRef("board.field.choice"));
        } else if (!BoardFields.opsAllowed(board.getKind()) && !BoardFields.SECRET_OFF.equals(in.secretMode)) {
            invalid.put("secretMode", new MessageRef("board.ops.generalOnly"));
        }
        if (!BoardFields.opsAllowed(board.getKind()) && in.statusEnabled) {
            invalid.put("statusEnabled", new MessageRef("board.ops.generalOnly"));
        }
        // 질문·답변 쓰기(V329) — 일반 게시판만(소모임·핫딜·직접홍보 거절 — ai-robot-lab-contract 「질문·답변」)
        if (!BoardFields.KIND_GENERAL.equals(board.getKind()) && in.qaEnabled) {
            invalid.put("qaEnabled", new MessageRef("board.qa.generalOnly"));
        }
        // 작성자 표시(V184) — 값 목록, 익명은 일반 게시판만(핫딜·소모임·직접홍보 거절 — anonymous-board-contract 정책 1)
        if (!BoardFields.AUTHOR_MODES.contains(in.authorMode)) {
            invalid.put("authorMode", new MessageRef("board.field.choice"));
        } else if (!BoardFields.anonymousAllowed(board.getKind()) && BoardFields.AUTHOR_ANONYMOUS.equals(in.authorMode)) {
            invalid.put("authorMode", new MessageRef("board.anonymous.generalOnly"));
        } else if (BoardFields.AUTHOR_ANONYMOUS.equals(board.getAuthorMode()) && !BoardFields.AUTHOR_ANONYMOUS.equals(in.authorMode) && !actor.root()) {
            // 익명 → 닉네임은 최고 관리자만(사용자 2026-11-11 — 실수로 닉네임이 드러나지 않게). 닉네임 → 익명은 지금처럼 게시판 권한자
            invalid.put("authorMode", new MessageRef("board.anonymous.rootOnly"));
        }
        // 글 목록 칩 위치(V169) — null(사이트 기본 따름) 또는 값 목록
        if (in.chipPosition != null && !BoardFields.CHIP_POSITIONS.contains(in.chipPosition)) {
            invalid.put("chipPosition", new MessageRef("board.field.choice"));
        }
        // 글 목록 말머리 모양(V195) — null(사이트 기본 따름) 또는 값 목록
        if (in.prefixStyle != null && !BoardFields.PREFIX_STYLES.contains(in.prefixStyle)) {
            invalid.put("prefixStyle", new MessageRef("board.field.choice"));
        }
        // 글 상세 아래 게시판 목록(V224) — 값 목록(사이트 기본이 없어 빈 값도 거절)
        if (!BoardFields.DETAIL_LISTS.contains(in.detailList)) {
            invalid.put("detailList", new MessageRef("board.field.choice"));
        }
        // 목록 이모지(V257) — null(게시판 이름 첫 글자) 또는 16자(코드 포인트)까지
        listEmojiProblem(in.listEmoji).ifPresent(problem -> invalid.put("listEmoji", problem));
        if (!invalid.isEmpty()) {
            throw new ValidationException(invalid);
        }

        // 3) 업무 규칙(409)
        if (board.isInvestmentNotice() && !in.investmentNotice) {
            throw new BoardInvestmentNoticeLockedException();
        }
        if (!board.getName().equalsIgnoreCase(in.name)
                && boards.findAllByOrderBySortOrderAscIdAsc().stream().anyMatch(other -> !other.getId().equals(board.getId()) && other.getName().equalsIgnoreCase(in.name))) {
            throw new BoardNameDuplicateException();
        }
        long activeOwn = in.prefixes.stream().filter(p -> !Boolean.FALSE.equals(p.active())).count();
        if (activeOwn > BoardFields.PREFIX_ACTIVE_MAX && activeOwn > currentOwn.stream().filter(BoardPrefixEntity::isActive).count()) {
            throw new BoardPrefixLimitException(BoardFields.PREFIX_ACTIVE_MAX);
        }
        Set<Long> kept = new HashSet<>();
        in.prefixes.forEach(p -> {
            Long id = BoardRules.parseId(p.id());
            if (id != null) {
                kept.add(id);
            }
        });
        List<BoardPrefixEntity> removed = new ArrayList<>(currentOwn.stream().filter(p -> !kept.contains(p.getId())).toList());
        common.removed.forEach(id -> removed.add(commonById.get(id))); // 공통 말머리 지우기도 같은 사용 수 판정(삭제·임시저장 글 포함)
        if (!removed.isEmpty()) {
            Map<Long, Long> usage = content.prefixUsage(board.getId());
            if (removed.stream().anyMatch(p -> usage.getOrDefault(p.getId(), 0L) > 0)) {
                throw new BoardPrefixInUseException();
            }
        }

        // 4) 적용
        if (after.isEmpty()) {
            return views.detail(board);
        }
        Instant now = Instant.now();
        board.changeBasic(in.name, in.nameEn, in.description, in.layout, in.viewToggle, in.color, in.allowAdult, in.investmentNotice);
        board.changeGuides(in.writeLock, in.introText, in.writeGuideText);
        board.changeWriteGuideInBody(in.writeGuideInBody);
        board.changeNewsCopyLink(in.newsCopyLink);
        if (!board.getWriteTemplates().equals(in.templates)) {
            board.changeWriteTemplates(in.templates); // 호환 칸 write_template 도 맨 앞 본문으로
        }
        if (!board.getSuggestedTags().equals(in.suggestedTags)) {
            board.changeSuggestedTags(in.suggestedTags);
        }
        board.changeGadgetExclusions(in.gadgetExclusions);
        board.changeAdsHidden(in.adsHidden);
        board.changeOps(in.secretMode, in.statusEnabled);
        board.changeQaEnabled(in.qaEnabled);
        board.changePrefixAuto(in.prefixAuto);
        board.changeAuthorMode(in.authorMode);
        board.changeChipPosition(in.chipPosition);
        board.changePrefixStyle(in.prefixStyle);
        board.changeDetailList(in.detailList);
        board.changeListEmoji(in.listEmoji);
        boolean adultTurnedOn = in.adultOnly && !board.isAdultOnly();
        board.changeAdultOnly(in.adultOnly);
        board.changePolicy(in.policy);
        board.touch(actor.operatorId(), now);
        for (BoardPrefixEntity p : commonById.values()) {
            boolean active = common.wanted.getOrDefault(p.getId(), p.isActive());
            if (!common.removed.contains(p.getId()) && active != p.isActive()) {
                p.changeActive(active, now);
            }
            if (commonTemplate.containsKey(p.getId())) {
                p.changeTemplateKey(commonTemplate.get(p.getId()), now);
            }
            if (!common.removed.contains(p.getId()) && common.keywords.containsKey(p.getId())) {
                p.changeKeywords(common.keywords.get(p.getId()), now);
            }
        }
        removed.forEach(prefixes::delete);
        // 다시 넣는 공통 말머리 — 게시판을 만들 때와 같은 이름·운영진 전용(공지)·정렬(공통 순서 1~4), 찾는 말은 보낸 값 ?? 사전
        common.added.forEach((key, active) -> {
            BoardPrefixEntity added = BoardPrefixEntity.common(ids.nextId(), board.getId(), key, BoardFields.COMMON_PREFIX_NAMES.get(key),
                    active, BoardFields.COMMON_PREFIXES.indexOf(key) + 1, now);
            added.changeTemplateKey(common.addedTemplateKeys.get(key), now);
            added.changeKeywords(addedCommonKeywords(key, common, dictionary), now);
            prefixes.persist(added);
        });
        Map<Long, BoardPrefixEntity> ownById = new HashMap<>();
        currentOwn.forEach(p -> ownById.put(p.getId(), p));
        int order = 10;
        List<Long> newlyAdult = new ArrayList<>();
        for (BoardPrefixSaveRequest item : in.prefixes) {
            String name = BoardRules.strip(item.name());
            boolean staffOnly = Boolean.TRUE.equals(item.staffOnly());
            boolean adultOnly = Boolean.TRUE.equals(item.adultOnly());
            boolean active = !Boolean.FALSE.equals(item.active());
            Long id = BoardRules.parseId(item.id());
            if (id == null) {
                BoardPrefixEntity created = BoardPrefixEntity.own(ids.nextId(), board.getId(), name, staffOnly, adultOnly, item.color(), active, order++, now);
                created.changeTemplateKey(item.templateKey(), now);
                created.changeKeywords(item.keywords() != null ? item.keywords() : dictionary.keywordsFor(name), now); // 찾는 말(V344) — 보낸 값 ?? 사전
                prefixes.persist(created);
            } else {
                BoardPrefixEntity prefix = ownById.get(id);
                if (adultOnly && !prefix.isAdultOnly()) {
                    newlyAdult.add(id);
                }
                prefix.change(name, staffOnly, adultOnly, item.color(), active, order++, now);
                prefix.changeTemplateKey(item.templateKey(), now);
                if (item.keywords() != null) {
                    prefix.changeKeywords(item.keywords(), now); // null = 그대로
                }
            }
        }
        flushOrDuplicated();
        int markedAdult = content.markAdult(board.getId(), newlyAdult); // 성인 전용으로 새로 켠 말머리의 기존 글도 19금(adult-content-contract)
        if (adultTurnedOn) {
            markedAdult += content.markAllAdult(board.getId()); // 성인 전용 게시판을 켜면 그 게시판의 기존 글도 모두 19금(V226 — adult-board-contract)
        }
        if (markedAdult > 0) {
            after.put("adultMarkedPosts", markedAdult);
        }
        audit.record(event(actor, AuditActions.BOARD_UPDATE, board.getId()).with("before", before).with("after", after));
        log.info("게시판 설정을 저장했다 boardId={} 칸={} by operatorId={}", board.getId(), after.keySet(), actor.operatorId());
        return views.detail(board);
    }

    // ── 켜고 끄기 · 순서 · 삭제 ─────────────────────────────────────────────

    @Transactional
    public BoardListItemView setActive(AdminActor actor, String boardId, BoardActiveRequest request) {
        BoardEntity board = lock(boardId);
        if (request == null || request.active() == null) {
            throw ValidationException.of("active", new MessageRef("board.field.required"));
        }
        boolean active = request.active();
        if (board.isActive() != active) {
            board.changeActive(active);
            board.touch(actor.operatorId(), Instant.now());
            audit.record(event(actor, AuditActions.BOARD_ACTIVE, board.getId()).with("from", Boolean.toString(!active)).with("to", Boolean.toString(active)));
            log.info("게시판을 {} boardId={} by operatorId={}", active ? "켰다" : "껐다", board.getId(), actor.operatorId());
        }
        return views.itemOf(board.getId());
    }

    @Transactional
    public BoardListResponse order(AdminActor actor, BoardOrderRequest request) {
        List<BoardEntity> all = boards.findAllByOrderBySortOrderAscIdAsc();
        Map<Long, BoardEntity> byId = new LinkedHashMap<>();
        all.forEach(board -> byId.put(board.getId(), board));
        List<Long> wanted = new ArrayList<>();
        if (request != null && request.ids() != null) {
            for (String raw : request.ids()) {
                wanted.add(BoardRules.parseId(raw));
            }
        }
        if (wanted.size() != all.size() || wanted.contains(null) || new LinkedHashSet<>(wanted).size() != wanted.size() || !byId.keySet().containsAll(wanted)) {
            throw ValidationException.of("ids", new MessageRef("board.order.mismatch"));
        }
        List<String> beforeSlugs = all.stream().map(BoardEntity::getSlug).toList();
        List<String> afterSlugs = wanted.stream().map(id -> byId.get(id).getSlug()).toList();
        Instant now = Instant.now();
        for (int i = 0; i < wanted.size(); i++) {
            BoardEntity board = byId.get(wanted.get(i));
            if (board.getSortOrder() != i + 1) {
                board.reorder(i + 1);
                board.touch(actor.operatorId(), now);
            }
        }
        if (!beforeSlugs.equals(afterSlugs)) {
            boards.flush();
            audit.record(AuditEvent.byOperator(actor.operatorId(), actor.ip(), AuditActions.BOARD_ORDER, AuditResult.SUCCESS).target("BOARD", "order")
                    .with("before", Map.of("order", beforeSlugs)).with("after", Map.of("order", afterSlugs)));
            log.info("게시판 순서를 바꿨다 by operatorId={}", actor.operatorId());
        }
        return new BoardListResponse(views.list());
    }

    @Transactional
    public void delete(AdminActor actor, String boardId) {
        BoardEntity board = lock(boardId);
        if (content.hasLivePosts(board.getId())) {
            throw new BoardHasPostsException();
        }
        // 소모임이 쓰는 게시판(상태 무관 — 해산·반려 기록도 이 게시판을 가리킨다)은 지울 수 없다 — 대신 끈다(V90 groups.board_id FK 의 앞 검사)
        if (groups.existsByBoardId(board.getId())) {
            throw new BoardHasGroupsException();
        }
        content.deleteContent(board.getId());
        // 공개 메뉴에서 이 게시판 항목을 모든 그룹에서 지운다(같은 트랜잭션 — 바뀐 그룹은 버전이 오른다)
        List<String> menuSets = menu.boardDeleted(board.getId(), Instant.now());
        String slug = board.getSlug();
        String name = board.getName();
        boards.delete(board);
        boards.flush();
        AuditEvent deleted = event(actor, AuditActions.BOARD_DELETE, board.getId()).with("deleted", List.of(slug + " (" + name + ")"));
        audit.record(menuSets.isEmpty() ? deleted : deleted.with("menuSets", menuSets));
        log.info("게시판을 지웠다 boardId={} by operatorId={}", board.getId(), actor.operatorId());
    }

    // ── 안쪽 ────────────────────────────────────────────────────────────────

    /** 정리한 저장 입력 */
    private static final class Input {
        String name;
        String nameEn;
        String description;
        String layout;
        boolean viewToggle;
        String color;
        boolean allowAdult;
        boolean investmentNotice;
        String writeLock;
        String introText;
        String writeGuideText;
        /** 글쓰기 안내문 자리(V318) — 요청에 없으면 지금 값 */
        boolean writeGuideInBody;
        /** 저장 뒤 글 양식 목록(V297) — 요청에 {@code writeTemplates} 가 없으면 지금 값(예전 칸 {@code writeTemplate} 만 오면 맨 앞 양식 본문만 바꾼 값). 줄은 앞뒤 공백을 뗀 key·이름, 본문은 줄바꿈 정리(비면 null) */
        List<WriteTemplate> templates;
        /** 요청에 {@code writeTemplates} 가 왔다(줄마다 검사한다) */
        boolean templatesGiven;
        /** 예전 칸 {@code writeTemplate} 만 왔다 */
        boolean legacyTemplate;
        /** 저장 뒤 추천 태그(V297) — 요청에 없거나 틀리면 지금 값 */
        List<String> suggestedTags;
        boolean suggestedTagsGiven;
        /** 추천 태그 정리 오류(400 {@code suggestedTags}), 없으면 null */
        MessageRef suggestedTagsProblem;
        BoardPolicyValues policy;
        List<BoardPrefixSaveRequest> prefixes;
        /** 고를 가젯(enum 순서·중복 없음 — 모르는 값은 빼고 {@link #gadgetUnknown}) */
        List<BoardGadget> gadgetExclusions;
        boolean gadgetUnknown;
        boolean adsHidden;
        /** 비밀글 방식(V166) — 요청에 없으면 지금 값. 앞뒤 공백을 떼고 대문자로 맞춘 값(모르는 값은 검사에서 400) */
        String secretMode;
        boolean statusEnabled;
        /** 질문·답변 쓰기(V329) — 요청에 없으면 지금 값 */
        boolean qaEnabled;
        /** 말머리 자동 고르기(V344) — 요청에 없으면 지금 값 */
        boolean prefixAuto;
        /** 고유 말머리 줄 차례({@link #prefixes}) → 찾는 말 오류(400 {@code prefixes[i].keywords}) — 틀린 줄의 찾는 말은 null(그대로)로 둔다 */
        final Map<Integer, MessageRef> prefixKeywordProblems = new LinkedHashMap<>();
        /** 글 목록 칩 위치(V169) — 요청에 없으면 지금 값, 빈 글자면 null(사이트 기본 따름). 앞뒤 공백을 떼고 대문자로 맞춘 값 */
        String chipPosition;
        /** 글 목록 말머리 모양(V195) — 요청에 없으면 지금 값, 빈 글자면 null(사이트 기본 따름). 앞뒤 공백을 떼고 대문자로 맞춘 값 */
        String prefixStyle;
        /** 글 상세 아래 게시판 목록(V224) — 요청에 없으면 지금 값. 앞뒤 공백을 떼고 대문자로 맞춘 값(빈 글자·모르는 값은 검사에서 400) */
        String detailList;
        /** 작성자 표시(V184) — 요청에 없으면 지금 값. 앞뒤 공백을 떼고 대문자로 맞춘 값(모르는 값은 검사에서 400) */
        String authorMode;
        /** 성인 전용 게시판(V226) — 요청에 없으면 지금 값 */
        boolean adultOnly;
        /** 목록 이모지(V257) — 요청에 없으면 지금 값, 앞뒤 공백을 뗀 값, 빈 글자면 null(게시판 이름 첫 글자) */
        String listEmoji;
        /** 뉴스형 목록 카드의 링크 복사(V323) — 요청에 없으면 지금 값 */
        boolean newsCopyLink;

        /** 카드형은 보기 전환이 늘 꺼진다 */
        boolean viewToggleEffective() {
            return !fixedLayout(layout) && viewToggle;
        }
    }

    private static Input normalize(BoardEntity board, BoardSaveRequest request) {
        Input in = new Input();
        in.name = BoardRules.strip(request.name());
        in.nameEn = BoardRules.stripToNull(request.nameEn());
        in.description = BoardRules.strip(request.description());
        in.layout = request.layout() == null ? board.getLayout() : request.layout();
        in.viewToggle = request.viewToggle() == null ? board.isViewToggle() : request.viewToggle();
        in.color = BoardFields.normalizeColor(request.color()); // 13색 키 또는 #RRGGBB(대문자로 정리, V188) — 빈 값 = 자동
        in.allowAdult = request.allowAdult() == null ? board.isAllowAdult() : request.allowAdult();
        in.investmentNotice = request.investmentNotice() == null ? board.isInvestmentNotice() : request.investmentNotice();
        in.adsHidden = request.adsHidden() == null ? board.isAdsHidden() : request.adsHidden();
        in.secretMode = request.secretMode() == null ? board.getSecretMode() : request.secretMode().strip().toUpperCase(Locale.ROOT);
        in.statusEnabled = request.statusEnabled() == null ? board.isStatusEnabled() : request.statusEnabled();
        in.qaEnabled = BoardFields.LAYOUT_QA.equals(in.layout); // 질문·답변 쓰기는 질문·답변형(QA) 모양을 따른다(V330 — 요청 qaEnabled 는 쓰지 않음)
        in.prefixAuto = request.prefixAuto() == null ? board.isPrefixAuto() : request.prefixAuto();
        in.authorMode = request.authorMode() == null ? board.getAuthorMode() : request.authorMode().strip().toUpperCase(Locale.ROOT);
        in.chipPosition = request.chipPosition() == null ? board.getChipPosition()
                : request.chipPosition().isBlank() ? null : request.chipPosition().strip().toUpperCase(Locale.ROOT);
        in.prefixStyle = request.prefixStyle() == null ? board.getPrefixStyle()
                : request.prefixStyle().isBlank() ? null : request.prefixStyle().strip().toUpperCase(Locale.ROOT);
        in.detailList = request.detailList() == null ? board.getDetailList() : request.detailList().strip().toUpperCase(Locale.ROOT);
        in.adultOnly = request.adultOnly() == null ? board.isAdultOnly() : request.adultOnly();
        in.listEmoji = request.listEmoji() == null ? board.getListEmoji() : BoardRules.stripToNull(request.listEmoji());
        in.newsCopyLink = request.newsCopyLink() == null ? board.isNewsCopyLink() : request.newsCopyLink();
        in.writeLock = request.writeLock() == null || request.writeLock().isBlank() ? null : request.writeLock();
        in.introText = BoardRules.normalizeText(request.introText());
        in.writeGuideText = BoardRules.normalizeText(request.writeGuideText());
        in.writeGuideInBody = request.writeGuideInBody() == null ? board.isWriteGuideInBody() : request.writeGuideInBody();
        normalizeTemplates(board, request, in);
        normalizeSuggestedTags(board, request.suggestedTags(), in);
        in.policy = request.policy() == null ? board.policy() : request.policy();
        // 말머리 색 정리(V195 — 13색 키 · 직접 고른 #rrggbb 소문자 · 빈 값 = 자동), 기본 양식 key 는 앞뒤 공백을 떼고 비면 없음(V297),
        // 찾는 말은 PrefixKeywords 로 정리(V344 — null 은 그대로, 틀리면 줄 차례별 오류)
        if (request.prefixes() != null) {
            List<BoardPrefixSaveRequest> items = new ArrayList<>();
            for (BoardPrefixSaveRequest p : request.prefixes()) {
                if (p == null) {
                    continue;
                }
                List<String> keywords = null;
                if (p.keywords() != null) {
                    PrefixKeywords.Result r = PrefixKeywords.normalize(p.keywords());
                    if (r.ok()) {
                        keywords = r.keywords();
                    } else {
                        in.prefixKeywordProblems.put(items.size(), r.problem());
                    }
                }
                items.add(new BoardPrefixSaveRequest(p.id(), p.name(), p.staffOnly(), BoardFields.normalizePrefixColor(p.color()), p.active(), p.adultOnly(),
                        BoardRules.stripToNull(p.templateKey()), keywords));
            }
            in.prefixes = List.copyOf(items);
        }
        if (request.gadgetExclusions() == null) {
            in.gadgetExclusions = board.getGadgetExclusions();
        } else {
            Set<BoardGadget> wanted = EnumSet.noneOf(BoardGadget.class);
            for (String name : request.gadgetExclusions()) {
                BoardGadget.find(name).ifPresentOrElse(wanted::add, () -> in.gadgetUnknown = true);
            }
            in.gadgetExclusions = List.copyOf(wanted);
        }
        return in;
    }

    // ── 글 양식 여러 개 · 말머리 기본 양식 · 추천 태그(V297 — write-templates-contract) ─────────────────

    /**
     * 저장 뒤 글 양식 목록. {@code writeTemplates} 가 오면 그것(줄 정리만 — 검사는 {@link #checkTemplates}), 예전 칸 {@code writeTemplate} 만 오면 맨 앞 양식 본문만 바꾼다
     * (비우면 맨 앞 양식을 지우고, 양식이 없으면 「기본」 하나를 만든다 — V297 이 옮긴 모양), 둘 다 없으면 지금 값.
     */
    private static void normalizeTemplates(BoardEntity board, BoardSaveRequest request, Input in) {
        List<WriteTemplate> current = board.getWriteTemplates();
        if (request.writeTemplates() != null) {
            in.templatesGiven = true;
            List<WriteTemplate> items = new ArrayList<>();
            for (BoardWriteTemplateSaveRequest t : request.writeTemplates()) {
                items.add(t == null ? new WriteTemplate("", "", null)
                        : new WriteTemplate(BoardRules.strip(t.key()), BoardRules.strip(t.name()), BoardRules.normalizeText(t.content())));
            }
            in.templates = List.copyOf(items);
            return;
        }
        if (request.writeTemplate() != null) {
            in.legacyTemplate = true;
            String content = BoardRules.normalizeText(request.writeTemplate());
            List<WriteTemplate> next = new ArrayList<>(current);
            if (content == null) {
                if (!next.isEmpty()) {
                    next.remove(0);
                }
            } else if (next.isEmpty()) {
                next.addAll(WriteTemplate.fromLegacy(content));
            } else {
                next.set(0, new WriteTemplate(next.get(0).key(), next.get(0).name(), content));
            }
            in.templates = List.copyOf(next);
            return;
        }
        in.templates = current;
    }

    /** 추천 태그 — 글 태그 규칙({@link PostTags})으로 정리하고, 띄어쓰기·대소문자만 다르면 처음 것 하나(적은 차례). 틀리면 지금 값 + 오류 */
    private static void normalizeSuggestedTags(BoardEntity board, List<String> raw, Input in) {
        in.suggestedTags = board.getSuggestedTags();
        if (raw == null) {
            return;
        }
        in.suggestedTagsGiven = true;
        PostTags.Result r = PostTags.normalize(raw.stream().filter(Objects::nonNull).toList(), Integer.MAX_VALUE);
        if (!r.ok()) {
            in.suggestedTagsProblem = new MessageRef(r.error(), String.valueOf(PostTags.NAME_MAX));
            return;
        }
        Map<String, String> byCompact = new LinkedHashMap<>();
        r.tags().forEach(tag -> byCompact.putIfAbsent(PostTags.compact(PostTags.key(tag)), tag));
        if (byCompact.size() > BoardFields.SUGGESTED_TAGS_MAX) {
            in.suggestedTagsProblem = new MessageRef("post.tags.tooMany", String.valueOf(BoardFields.SUGGESTED_TAGS_MAX));
            return;
        }
        in.suggestedTags = List.copyOf(byCompact.values());
    }

    /** 양식 목록 검사 — 개수 {@code writeTemplates}, 줄마다 {@code writeTemplates[i].key|name|content} */
    private static void checkTemplates(List<WriteTemplate> items, Map<String, MessageRef> invalid) {
        if (items.size() > BoardFields.WRITE_TEMPLATES_MAX) {
            invalid.put("writeTemplates", new MessageRef("board.template.tooMany", String.valueOf(BoardFields.WRITE_TEMPLATES_MAX)));
        }
        Map<String, Integer> keys = new HashMap<>();
        Map<String, Integer> names = new HashMap<>();
        for (WriteTemplate t : items) {
            keys.merge(t.key(), 1, Integer::sum);
            if (!t.name().isEmpty()) {
                names.merge(t.name().toLowerCase(Locale.ROOT), 1, Integer::sum);
            }
        }
        for (int i = 0; i < items.size(); i++) {
            WriteTemplate t = items.get(i);
            String path = "writeTemplates[" + i + "]";
            if (!BoardFields.TEMPLATE_KEY.matcher(t.key()).matches()) {
                invalid.put(path + ".key", new MessageRef("board.template.key.format"));
            } else if (keys.get(t.key()) > 1) {
                invalid.put(path + ".key", new MessageRef("board.template.key.duplicate"));
            }
            if (t.name().isEmpty()) {
                invalid.put(path + ".name", new MessageRef("board.template.name.required"));
            } else if (BoardRules.length(t.name()) > BoardFields.TEMPLATE_NAME_MAX || BoardRules.hasControl(t.name()) || t.name().indexOf('\n') >= 0) {
                invalid.put(path + ".name", new MessageRef("board.template.name.length", String.valueOf(BoardFields.TEMPLATE_NAME_MAX)));
            } else if (names.get(t.name().toLowerCase(Locale.ROOT)) > 1) {
                invalid.put(path + ".name", new MessageRef("board.template.name.duplicate"));
            }
            if (t.content() == null) {
                invalid.put(path + ".content", new MessageRef("board.template.content.required"));
            } else if (BoardRules.length(t.content()) > BoardFields.TEMPLATE_MAX) {
                invalid.put(path + ".content", new MessageRef("board.template.content.length", String.valueOf(BoardFields.TEMPLATE_MAX)));
            }
        }
    }

    /**
     * 새로 넣은 추천 태그 중 금지어에 걸리는 첫 태그(글 태그와 같은 금지어 설정 — 거부 방식이면 걸린 것, 가림 방식이면 가려지는 것). 이미 있던 태그는 다시 보지 않는다
     * (금지어를 나중에 더해도 다른 칸 저장을 막지 않게).
     */
    private java.util.Optional<String> blockedSuggestedTag(List<String> currentTags, List<String> tags) {
        Set<String> kept = new HashSet<>(PostTags.keys(currentTags));
        List<String> added = tags.stream().filter(tag -> !kept.contains(PostTags.key(tag))).toList();
        if (added.isEmpty()) {
            return java.util.Optional.empty();
        }
        BoardSecurityValues sec = security.findById(BoardSecuritySettingEntity.ROW_ID).map(BoardSecuritySettingEntity::values).orElse(null);
        if (sec == null) {
            return java.util.Optional.empty();
        }
        return added.stream().filter(tag -> ContentRules.blockedWord(sec, tag).isPresent() || !tag.equals(ContentRules.mask(sec, tag))).findFirst();
    }

    /** 공통 말머리 줄의 기본 양식 key 검사 — 저장 뒤 양식에 없으면 {@code commonPrefixes[i].templateKey} */
    private static void checkCommonTemplateKeys(CommonChanges common, Set<String> templateKeys, Map<String, MessageRef> invalid) {
        common.requestedTemplateKeys.forEach((index, key) -> {
            if (!templateKeys.contains(key)) {
                invalid.put("commonPrefixes[" + index + "].templateKey", new MessageRef("board.prefix.templateKey.unknown"));
            }
        });
    }

    /** 말머리를 보내지 않았을 때의 연결 — 저장 뒤 양식에 그 key 가 있으면 그대로, 없으면 없음 */
    private static String keptTemplateKey(String key, Set<String> templateKeys) {
        return key != null && templateKeys.contains(key) ? key : null;
    }

    /**
     * 말머리 기본 양식 연결을 요청이 바꾸는가(말머리 묶음 {@code board.manage} 를 볼 변경) — 지운 양식을 가리키던 연결을 없음으로 바꾸는 것은 양식 변경의 뒤처리라 세지 않는다.
     */
    private static boolean explicitLinkChange(List<BoardPrefixSaveRequest> own, Map<Long, BoardPrefixEntity> ownCurrent, Map<Long, BoardPrefixEntity> commonById,
                                              Map<Long, String> commonTemplate, CommonChanges common, Set<String> templateKeys) {
        for (BoardPrefixSaveRequest item : own) {
            Long id = BoardRules.parseId(item.id());
            BoardPrefixEntity prefix = id == null ? null : ownCurrent.get(id);
            if (linkChanged(prefix == null ? null : prefix.getTemplateKey(), item.templateKey(), templateKeys)) {
                return true;
            }
        }
        for (Map.Entry<Long, String> entry : commonTemplate.entrySet()) {
            if (linkChanged(commonById.get(entry.getKey()).getTemplateKey(), entry.getValue(), templateKeys)) {
                return true;
            }
        }
        return common.addedTemplateKeys.values().stream().anyMatch(Objects::nonNull);
    }

    private static boolean linkChanged(String oldKey, String newKey, Set<String> templateKeys) {
        if (Objects.equals(oldKey, newKey)) {
            return false;
        }
        return newKey != null || templateKeys.contains(oldKey);
    }

    /** 지금 연결(말머리 이름=양식 key, 이름 차례) — 감사 {@code prefixTemplates} */
    private static List<String> currentLinks(List<BoardPrefixEntity> current) {
        List<String> out = new ArrayList<>();
        current.stream().filter(p -> p.getTemplateKey() != null).forEach(p -> out.add(p.getName() + "=" + p.getTemplateKey()));
        out.sort(null);
        return out;
    }

    /** 저장 뒤 연결(말머리 이름=양식 key, 이름 차례) — 감사 {@code prefixTemplates} */
    private static List<String> requestLinks(List<BoardPrefixSaveRequest> own, Map<Long, BoardPrefixEntity> commonById, Map<Long, String> commonTemplate,
                                             CommonChanges common) {
        List<String> out = new ArrayList<>();
        commonTemplate.forEach((id, key) -> {
            if (key != null) {
                out.add(commonById.get(id).getName() + "=" + key);
            }
        });
        common.addedTemplateKeys.forEach((commonKey, key) -> {
            if (key != null && common.added.containsKey(commonKey)) {
                out.add(BoardFields.COMMON_PREFIX_NAMES.get(commonKey) + "=" + key);
            }
        });
        own.stream().filter(p -> p.templateKey() != null).forEach(p -> out.add(BoardRules.strip(p.name()) + "=" + p.templateKey()));
        out.sort(null);
        return out;
    }

    // ── 찾는 말(V344 — prefix-auto-contract) ─────────────────────────────────

    /** 이 고유 말머리 줄이 지금 있는 말머리를 가리키는가(아니면 새로 만든다) */
    private static boolean existingOwn(BoardPrefixSaveRequest item, Map<Long, BoardPrefixEntity> ownCurrent) {
        Long id = BoardRules.parseId(item.id());
        return id != null && ownCurrent.containsKey(id);
    }

    /** 다시 넣는 공통 말머리의 찾는 말 — 보낸 값 ?? 사전의 같은 이름 값 */
    private static List<String> addedCommonKeywords(String key, CommonChanges common, PrefixKeywordDefaults.Lookup dictionary) {
        List<String> given = common.addedKeywords.get(key);
        return given != null ? given : dictionary.keywordsFor(BoardFields.COMMON_PREFIX_NAMES.get(key));
    }

    /** 지금 찾는 말(말머리 이름=찾는 말, 비지 않은 것만 · 이름 차례) — 감사 {@code prefixKeywords} */
    private static List<String> currentKeywords(List<BoardPrefixEntity> current) {
        List<String> out = new ArrayList<>();
        current.forEach(p -> keywordEntry(out, p.getName(), p.getKeywords()));
        out.sort(null);
        return out;
    }

    /** 저장 뒤 찾는 말(말머리 이름=찾는 말, 비지 않은 것만 · 이름 차례) — 감사 {@code prefixKeywords}. 적용({@link #save} 4단계)과 같은 규칙 */
    private static List<String> requestKeywords(List<BoardPrefixSaveRequest> own, Map<Long, BoardPrefixEntity> ownCurrent, Map<Long, BoardPrefixEntity> commonById,
                                                CommonChanges common, PrefixKeywordDefaults.Lookup dictionary) {
        List<String> out = new ArrayList<>();
        commonById.values().stream().filter(p -> !common.removed.contains(p.getId()))
                .forEach(p -> keywordEntry(out, p.getName(), common.keywords.getOrDefault(p.getId(), p.getKeywords())));
        common.added.keySet().forEach(key -> keywordEntry(out, BoardFields.COMMON_PREFIX_NAMES.get(key), addedCommonKeywords(key, common, dictionary)));
        for (BoardPrefixSaveRequest item : own) {
            String name = BoardRules.strip(item.name());
            List<String> keywords;
            if (item.keywords() != null) {
                keywords = item.keywords();
            } else if (existingOwn(item, ownCurrent)) {
                keywords = ownCurrent.get(BoardRules.parseId(item.id())).getKeywords();
            } else {
                keywords = dictionary.keywordsFor(name);
            }
            keywordEntry(out, name, keywords);
        }
        out.sort(null);
        return out;
    }

    private static void keywordEntry(List<String> out, String name, List<String> keywords) {
        if (keywords != null && !keywords.isEmpty()) {
            out.add(name + "=" + String.join(", ", keywords));
        }
    }

    /**
     * 양식 목록이 바뀌었으면 감사 before/after 에 이름 목록을 담고 true — 본문 내용은 남기지 않는다. 이름이 같고 본문만 바뀐 양식은 after 에 {@code [edited]}, 새 key 는 {@code [new]}.
     */
    private static boolean diffTemplates(Map<String, Object> before, Map<String, Object> after, List<WriteTemplate> oldList, List<WriteTemplate> newList) {
        if (oldList.equals(newList)) {
            return false;
        }
        Map<String, WriteTemplate> oldByKey = new HashMap<>();
        oldList.forEach(t -> oldByKey.put(t.key(), t));
        before.put("writeTemplates", oldList.stream().map(WriteTemplate::name).toList());
        after.put("writeTemplates", newList.stream().map(t -> {
            WriteTemplate old = oldByKey.get(t.key());
            if (old == null) {
                return t.name() + " [new]";
            }
            return Objects.equals(old.content(), t.content()) ? t.name() : t.name() + " [edited]";
        }).toList());
        return true;
    }

    private void requirePermissions(AdminActor actor, BoardEntity board, boolean manage, boolean settings, boolean limit) {
        List<String> missing = new ArrayList<>();
        if (manage && !actor.can(Permission.BOARD_MANAGE)) {
            missing.add(Permission.BOARD_MANAGE.code());
        }
        if (settings && !actor.can(Permission.BOARD_SETTINGS)) {
            missing.add(Permission.BOARD_SETTINGS.code());
        }
        if (limit && !actor.can(Permission.BOARD_STAFF_LIMIT)) {
            missing.add(Permission.BOARD_STAFF_LIMIT.code());
        }
        if (!missing.isEmpty()) {
            denied.record(actor, "MISSING_PERMISSION", "BOARD", Long.toString(board.getId()), missing);
            throw new PermissionDeniedException();
        }
    }

    /** 고유 말머리 검사 — 이름(비었나·길이·공통 이름 포함 중복)·색·모르는 id·기본 양식 key(저장 뒤 양식에 없음) → {@code prefixes[i].…} */
    private static void checkPrefixes(List<BoardPrefixSaveRequest> items, List<BoardPrefixEntity> currentOwn, boolean allowAdult, Set<String> templateKeys,
                                      Map<String, MessageRef> invalid) {
        Set<Long> ownIds = new HashSet<>();
        currentOwn.forEach(p -> ownIds.add(p.getId()));
        Map<String, Integer> seen = new HashMap<>();
        BoardFields.COMMON_PREFIX_NAMES.values().forEach(name -> seen.merge(name.toLowerCase(Locale.ROOT), 1, Integer::sum));
        BoardFields.COMMON_PREFIX_NAMES_EN.values().forEach(name -> seen.merge(name.toLowerCase(Locale.ROOT), 1, Integer::sum));
        for (BoardPrefixSaveRequest item : items) {
            String key = BoardRules.strip(item.name()).toLowerCase(Locale.ROOT);
            if (!key.isEmpty()) {
                seen.merge(key, 1, Integer::sum);
            }
        }
        Set<Long> usedIds = new HashSet<>();
        for (int i = 0; i < items.size(); i++) {
            BoardPrefixSaveRequest item = items.get(i);
            String path = "prefixes[" + i + "]";
            if (item.id() != null) {
                Long id = BoardRules.parseId(item.id());
                if (id == null || !ownIds.contains(id) || !usedIds.add(id)) {
                    invalid.put(path + ".id", new MessageRef("board.prefix.unknown"));
                }
            }
            String name = BoardRules.strip(item.name());
            if (name.isEmpty()) {
                invalid.put(path + ".name", new MessageRef("board.prefix.name.required"));
            } else if (name.length() > BoardFields.PREFIX_NAME_MAX || BoardRules.hasControl(name)) {
                invalid.put(path + ".name", new MessageRef("board.prefix.name.length", String.valueOf(BoardFields.PREFIX_NAME_MAX)));
            } else if (seen.getOrDefault(name.toLowerCase(Locale.ROOT), 0) > 1) {
                invalid.put(path + ".name", new MessageRef("board.prefix.name.duplicate"));
            }
            if (!BoardFields.isPrefixColor(item.color())) { // 13색 키 또는 #rrggbb(V195, 소문자로 정리한 값), null = 자동
                invalid.put(path + ".color", new MessageRef("board.field.choice"));
            }
            if (Boolean.TRUE.equals(item.adultOnly()) && !allowAdult) {
                invalid.put(path + ".adultOnly", new MessageRef("board.prefix.adultOnly.needsAdult")); // 19금 허용 게시판에서만(adult-content-contract)
            }
            if (item.templateKey() != null && !templateKeys.contains(item.templateKey())) {
                invalid.put(path + ".templateKey", new MessageRef("board.prefix.templateKey.unknown")); // 그 게시판 양식의 key 만(V297)
            }
        }
    }

    private static List<String> gadgetNames(List<BoardGadget> gadgets) {
        return gadgets.stream().map(Enum::name).toList();
    }

    private static List<String> activeCommon(java.util.Collection<BoardPrefixEntity> common) {
        return common.stream().filter(BoardPrefixEntity::isActive).map(BoardPrefixEntity::getCommonKey).toList();
    }

    /** 있는 공통 말머리 키(켜고 끈 것 상관없이 — 지우기·다시 넣기가 감사에 보이게) */
    private static List<String> commonKeys(java.util.Collection<BoardPrefixEntity> common) {
        return common.stream().map(BoardPrefixEntity::getCommonKey).toList();
    }

    /**
     * 공통 말머리 요청을 읽는다 — 켜고 끄기({@code wanted}) · 지우기({@code removed}) · 다시 넣기({@code added}, 공통 순서). 거절할 것이 있으면 {@code problem}(400 {@code commonPrefixes}).
     * 이 게시판에 없는 {@code id} 는 지금처럼 건너뛴다(이미 지워진 줄일 수 있다).
     */
    private static CommonChanges commonChanges(Map<Long, BoardPrefixEntity> commonById, List<BoardCommonPrefixSaveRequest> items) {
        CommonChanges out = new CommonChanges();
        if (items == null) {
            return out;
        }
        Set<String> present = new HashSet<>();
        commonById.values().forEach(p -> present.add(p.getCommonKey()));
        Map<String, Boolean> added = new HashMap<>();
        for (int index = 0; index < items.size(); index++) {
            BoardCommonPrefixSaveRequest item = items.get(index);
            if (item == null) {
                continue;
            }
            String templateKey = BoardRules.stripToNull(item.templateKey());
            Long id = BoardRules.parseId(item.id());
            if (id != null) {
                BoardPrefixEntity prefix = commonById.get(id);
                if (prefix == null) {
                    continue;
                }
                if (Boolean.TRUE.equals(item.remove())) {
                    if (BoardFields.TRIAL_PREFIX.equals(prefix.getCommonKey())) {
                        out.reject(new MessageRef("board.commonPrefix.trial")); // 체험단 후기에 서버가 다는 말머리(TrialPostLinker)
                    } else {
                        out.removed.add(id); // 같이 온 active 보다 지우기가 이긴다
                    }
                    continue;
                }
                if (item.active() != null) {
                    out.wanted.put(id, item.active());
                }
                // 기본 양식(V297) — 줄이 오면 그 값(null = 없음)
                out.templateKeys.put(id, templateKey);
                if (templateKey != null) {
                    out.requestedTemplateKeys.put(index, templateKey);
                }
                // 찾는 말(V344) — null 이면 그대로
                out.readKeywords(index, item.keywords(), list -> out.keywords.put(id, list));
                continue;
            }
            if (item.common() == null || item.common().isBlank()) {
                continue; // id 도 키도 없는 줄은 지금처럼 건너뛴다
            }
            String key = item.common().strip().toUpperCase(Locale.ROOT);
            if (BoardFields.TRIAL_PREFIX.equals(key)) {
                out.reject(new MessageRef("board.commonPrefix.trial"));
            } else if (!BoardFields.COMMON_PREFIXES.contains(key)) {
                out.reject(new MessageRef("board.commonPrefix.unknown"));
            } else if (present.contains(key) || added.containsKey(key)) {
                out.reject(new MessageRef("board.commonPrefix.exists"));
            } else {
                added.put(key, !Boolean.FALSE.equals(item.active()));
                out.addedTemplateKeys.put(key, templateKey);
                if (templateKey != null) {
                    out.requestedTemplateKeys.put(index, templateKey);
                }
                // 찾는 말(V344) — null 이면 사전의 같은 이름 값
                out.readKeywords(index, item.keywords(), list -> out.addedKeywords.put(key, list));
            }
        }
        BoardFields.COMMON_PREFIXES.stream().filter(added::containsKey).forEach(key -> out.added.put(key, added.get(key)));
        return out;
    }

    /** 공통 말머리 저장 요청을 읽은 것 */
    private static final class CommonChanges {
        final Map<Long, Boolean> wanted = new HashMap<>();
        final Set<Long> removed = new LinkedHashSet<>();
        /** 다시 넣을 키 → 켬 여부(공통 순서) */
        final Map<String, Boolean> added = new LinkedHashMap<>();
        /** 줄이 온 기존 공통 말머리 id → 기본 양식 key(V297, null = 없음) */
        final Map<Long, String> templateKeys = new HashMap<>();
        /** 다시 넣을 키 → 기본 양식 key(null = 없음) */
        final Map<String, String> addedTemplateKeys = new HashMap<>();
        /** 요청 줄 차례 → 보낸 기본 양식 key(비지 않은 것만 — {@code commonPrefixes[i].templateKey} 검사) */
        final Map<Integer, String> requestedTemplateKeys = new LinkedHashMap<>();
        /** 줄이 찾는 말을 보낸 기존 공통 말머리 id → 정리한 찾는 말(V344) */
        final Map<Long, List<String>> keywords = new HashMap<>();
        /** 다시 넣을 키 → 보낸 찾는 말(정리한 값 — 없으면 사전) */
        final Map<String, List<String>> addedKeywords = new HashMap<>();
        /** 요청 줄 차례 → 찾는 말 오류({@code commonPrefixes[i].keywords}) */
        final Map<Integer, MessageRef> keywordProblems = new LinkedHashMap<>();
        MessageRef problem;

        void reject(MessageRef ref) {
            if (problem == null) {
                problem = ref;
            }
        }

        /** 찾는 말을 정리해 맞으면 {@code sink} 에 넘기고, 틀리면 줄 차례로 오류를 남긴다. null 이면 아무것도 하지 않는다 */
        void readKeywords(int index, List<String> raw, java.util.function.Consumer<List<String>> sink) {
            if (raw == null) {
                return;
            }
            PrefixKeywords.Result r = PrefixKeywords.normalize(raw);
            if (r.ok()) {
                sink.accept(r.keywords());
            } else {
                keywordProblems.put(index, r.problem());
            }
        }

        /** 저장 뒤 켜진 공통 말머리 키(정렬은 {@link BoardViews#sortedPrefixes} 와 같게 — 공통 순서, 체험단은 앞) */
        List<String> activeKeys(java.util.Collection<BoardPrefixEntity> current) {
            List<String> keys = new ArrayList<>();
            for (BoardPrefixEntity p : current) {
                if (!removed.contains(p.getId()) && wanted.getOrDefault(p.getId(), p.isActive())) {
                    keys.add(p.getCommonKey());
                }
            }
            added.forEach((key, active) -> {
                if (active) {
                    keys.add(key);
                }
            });
            return sortCommon(keys);
        }

        /** 저장 뒤 있는 공통 말머리 키(켜고 끈 것 상관없이) */
        List<String> presentKeys(java.util.Collection<BoardPrefixEntity> current) {
            List<String> keys = new ArrayList<>();
            current.stream().filter(p -> !removed.contains(p.getId())).forEach(p -> keys.add(p.getCommonKey()));
            keys.addAll(added.keySet());
            return sortCommon(keys);
        }

        private static List<String> sortCommon(List<String> keys) {
            keys.sort(java.util.Comparator.comparingInt(BoardFields.COMMON_PREFIXES::indexOf));
            return keys;
        }
    }

    private static List<String> ownSummary(List<BoardPrefixEntity> own) {
        return own.stream().map(p -> summary(Long.toString(p.getId()), p.getName(), p.isStaffOnly(), p.isAdultOnly(), p.getColor(), p.isActive())).toList();
    }

    private static List<String> requestSummary(List<BoardPrefixSaveRequest> items) {
        return items.stream().map(p -> summary(p.id() == null ? "new" : p.id().strip(), BoardRules.strip(p.name()), Boolean.TRUE.equals(p.staffOnly()),
                Boolean.TRUE.equals(p.adultOnly()), p.color(), !Boolean.FALSE.equals(p.active()))).toList();
    }

    private static String summary(String id, String name, boolean staffOnly, boolean adultOnly, String color, boolean active) {
        return name + (staffOnly ? " [staff]" : "") + (adultOnly ? " [adult]" : "") + (color == null ? "" : " [" + color + "]") + (active ? "" : " [off]") + ("new".equals(id) ? " [new]" : "");
    }

    /** 다르면 before/after 에 담고 true */
    private static boolean diff(Map<String, Object> before, Map<String, Object> after, String key, Object oldValue, Object newValue) {
        if (Objects.equals(oldValue, newValue)) {
            return false;
        }
        before.put(key, oldValue == null ? "" : oldValue);
        after.put(key, newValue == null ? "" : newValue);
        return true;
    }

    private static java.util.Optional<MessageRef> nameProblem(String name) {
        if (name.isEmpty()) {
            return java.util.Optional.of(new MessageRef("board.name.required"));
        }
        if (name.length() > BoardFields.NAME_MAX || BoardRules.hasControl(name)) {
            return java.util.Optional.of(new MessageRef("board.name.length", String.valueOf(BoardFields.NAME_MAX)));
        }
        return java.util.Optional.empty();
    }

    private static java.util.Optional<MessageRef> descriptionProblem(String description) {
        if (description.length() > BoardFields.DESCRIPTION_MAX || BoardRules.hasControl(description)) {
            return java.util.Optional.of(new MessageRef("board.description.length", String.valueOf(BoardFields.DESCRIPTION_MAX)));
        }
        return java.util.Optional.empty();
    }

    /** 목록 이모지(V257) — null 은 통과(게시판 이름 첫 글자), 16자(코드 포인트 — DB varchar(16) 과 같은 셈)를 넘거나 제어 문자가 있으면 거절 */
    private static java.util.Optional<MessageRef> listEmojiProblem(String listEmoji) {
        if (listEmoji != null && (BoardRules.length(listEmoji) > BoardFields.LIST_EMOJI_MAX || BoardRules.hasControl(listEmoji))) {
            return java.util.Optional.of(new MessageRef("board.listEmoji.length", String.valueOf(BoardFields.LIST_EMOJI_MAX)));
        }
        return java.util.Optional.empty();
    }

    private BoardEntity lock(String boardId) {
        Long id = BoardRules.parseId(boardId);
        return id == null ? notFound() : boards.findWithLockById(id).orElseGet(BoardService::notFound);
    }

    private static BoardEntity notFound() {
        throw new BoardNotFoundException();
    }

    /** 이름·slug 유일 색인 위반(동시 요청)을 중복 오류로 바꾼다 */
    private void flushOrDuplicated() {
        try {
            boards.flush();
        } catch (DataIntegrityViolationException e) {
            String message = String.valueOf(e.getMostSpecificCause().getMessage());
            if (message.contains("ux_boards_slug")) {
                throw new BoardSlugDuplicateException();
            }
            if (message.contains("ux_boards_name")) {
                throw new BoardNameDuplicateException();
            }
            throw e;
        }
    }

    private static AuditEvent event(AdminActor actor, String action, long boardId) {
        return AuditEvent.byOperator(actor.operatorId(), actor.ip(), action, AuditResult.SUCCESS).target("BOARD", Long.toString(boardId));
    }

    /** 기본 설정 칸 정의 중 게시판별 정책 칸만 */
    private static Map<String, BoardFields.Spec> policySpecs() {
        Map<String, BoardFields.Spec> specs = new LinkedHashMap<>();
        BoardFields.POLICY_FIELDS.forEach(field -> specs.put(field, BoardFields.DEFAULTS.get(field)));
        return specs;
    }

    /** 보기 전환 없이 늘 그 모양인 목록 — 카드형 · 뉴스형(news-board-contract) · 질문·답변형(V330) */
    static boolean fixedLayout(String layout) {
        return "CARD".equals(layout) || BoardFields.LAYOUT_NEWS.equals(layout) || BoardFields.LAYOUT_QA.equals(layout);
    }
}
