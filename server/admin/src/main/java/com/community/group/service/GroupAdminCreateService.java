package com.community.group.service;

import com.community.audit.dto.AuditActions;
import com.community.audit.dto.AuditEvent;
import com.community.audit.entity.AuditResult;
import com.community.audit.service.AuditLogService;
import com.community.board.dto.BoardActor;
import com.community.board.dto.EffectiveBoard;
import com.community.board.repository.master.BoardStaffQueries;
import com.community.board.service.BoardCatalog;
import com.community.board.service.BoardFields;
import com.community.group.dto.GroupRuleValues;
import com.community.group.dto.request.GroupAdminCreateRequest;
import com.community.group.dto.response.GroupAdminCreateResultView;
import com.community.group.dto.response.GroupAdminImageView;
import com.community.group.dto.response.GroupLeaderCandidateListView;
import com.community.group.dto.response.GroupPersonView;
import com.community.group.entity.GroupEntity;
import com.community.group.entity.GroupJoinType;
import com.community.group.entity.GroupMemberEntity;
import com.community.group.entity.GroupVisibility;
import com.community.group.exception.GroupNameTakenException;
import com.community.group.exception.GroupWriteBlockedException;
import com.community.group.repository.master.GroupMemberRepository;
import com.community.group.repository.master.GroupRepository;
import com.community.group.repository.master.GroupRepositoryQDSL;
import com.community.media.entity.FileEntity;
import com.community.media.entity.FilePurpose;
import com.community.media.repository.master.FileRepository;
import com.community.media.service.ImageStorage;
import com.community.media.service.PostImageProcessor;
import com.community.member.service.MemberMasking;
import com.community.permission.dto.AdminActor;
import com.community.user.entity.UserEntity;
import com.community.user.entity.UserStatus;
import com.community.user.repository.master.UserRepository;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import com.community.zconfiguration.message.MessageRef;
import java.io.IOException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * 운영자 직접 개설(V275, docs/features/group-contract.md 「운영자 직접 개설 · 회원 개설 신청 끄기」) — admin-web {@code useGroupAdminApi.ts} 머리말 그대로. 권한은 컨트롤러({@code group.manage}).
 *
 * <ul>
 *   <li><b>회원 개설 규칙을 보지 않는다</b>: 개설 방식(승인제)·최소 등급·1인 상한·해산 패널티·하루 신청 한도·회원 권한 {@code group.create}·「회원 개설 신청 받기」 — 승인 없이 바로 열린다(ACTIVE, 모임장 = 첫 멤버).</li>
 *   <li><b>모임장 자격</b>: 탈퇴하지 않은 활성 회원이고 소모임 쓰기 자격(이메일 인증 → 정지 → 사업자 홍보 전용 — {@link GroupAccess#writeBlocked})을 갖춰야 한다. 아니면 {@code 400 fields.leaderId}.
 *       모임장은 소모임 관리(정보 수정·멤버·일정)를 해야 해서 쓰기 자격을 그대로 요구한다.</li>
 *   <li>칸 규칙은 회원 개설과 같다(이름 2~20 · 소개 1~500 · 켜진 소모임 게시판이고 분류에 할당돼 있어야 · 정원은 운영 한도 · 공개 범위는 기능이 켜졌을 때만, 아니면 비공개).
 *       같은 이름(승인 대기·열림·비활성)은 {@code 409 GROUP_NAME_TAKEN}. 투자 고지 게시판이면 「공부 목적」 표시를 켠 채로 연다(운영자가 만든다).</li>
 *   <li>감사 {@code GROUP_CREATE}(대상 GROUP), 모임장에게 회원 알림 {@code GROUP_CREATED_BY_OPERATOR}. 처리 운영자는 {@code reviewed_by} 에 남는다.</li>
 *   <li>대표 이미지는 그 운영자가 관리자 앱에서 올린 PENDING 파일만({@link GroupImages#claimableByOperator}). 올리기는 회원 쪽과 같은 {@link PostImageProcessor} 규칙, 운영자 단위 속도 한도는 없다.</li>
 * </ul>
 */
@Service
@Transactional(readOnly = true)
public class GroupAdminCreateService {

    private static final Logger log = LoggerFactory.getLogger(GroupAdminCreateService.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyyMM").withZone(ZoneOffset.UTC);
    static final int CANDIDATE_LIMIT = 20;
    static final int SEARCH_MIN = 2;
    static final String TARGET = "GROUP";

    private final BoardStaffQueries memberSearch;
    private final GroupAccess access;
    private final GroupPeople people;
    private final GroupRepository groups;
    private final GroupMemberRepository members;
    private final GroupSettingsService settings;
    private final GroupCategoryLookup categories;
    private final BoardCatalog catalog;
    private final GroupImages images;
    private final GroupNotices notices;
    private final UserRepository users;
    private final SnowflakeIdGenerator ids;
    private final AuditLogService audit;
    private final PostImageProcessor processor;
    private final ImageStorage storage;
    private final FileRepository files;
    private final TransactionTemplate tx;

    public GroupAdminCreateService(BoardStaffQueries memberSearch, GroupAccess access, GroupPeople people, GroupRepository groups, GroupMemberRepository members,
                                   GroupSettingsService settings, GroupCategoryLookup categories, BoardCatalog catalog, GroupImages images, GroupNotices notices,
                                   UserRepository users, SnowflakeIdGenerator ids, AuditLogService audit, PostImageProcessor processor, ImageStorage storage,
                                   FileRepository files, PlatformTransactionManager transactions) {
        this.memberSearch = memberSearch;
        this.access = access;
        this.people = people;
        this.groups = groups;
        this.members = members;
        this.settings = settings;
        this.categories = categories;
        this.catalog = catalog;
        this.images = images;
        this.notices = notices;
        this.users = users;
        this.ids = ids;
        this.audit = audit;
        this.processor = processor;
        this.storage = storage;
        this.files = files;
        this.tx = new TransactionTemplate(transactions);
    }

    // ── 모임장 후보 ──────────────────────────────────────────────────────────

    /** 닉네임 일부 · 이메일 전체 · 회원 ID — 2자 미만이면 {@code 400 fields.q}. 세울 수 없는 회원도 까닭과 함께 싣는다(화면이 고르지 못하게 막는다) */
    public GroupLeaderCandidateListView candidates(String q) {
        String keyword = q == null ? "" : q.strip();
        if (keyword.codePointCount(0, keyword.length()) < SEARCH_MIN) {
            throw ValidationException.of("q", new MessageRef("group.admin.q.length"));
        }
        List<BoardStaffQueries.CandidateRow> rows = memberSearch.candidates(keyword, CANDIDATE_LIMIT);
        GroupPeople.Members persons = people.members(rows.stream().map(BoardStaffQueries.CandidateRow::userId).toList(), false);
        return new GroupLeaderCandidateListView(rows.stream().map(row -> {
            GroupPersonView person = persons.of(row.userId());
            return new GroupLeaderCandidateListView.Item(Long.toString(row.userId()), row.nickname(), MemberMasking.email(row.email()),
                    person == null ? null : person.grade(), groups.countByLeaderIdAndStatusIn(row.userId(), GroupRepositoryQDSL.LIVE),
                    blocked(row.status(), access.actor(row.userId())));
        }).toList());
    }

    /** 모임장으로 세울 수 없는 까닭 — 활성이 아니면 RESTRICTED, 그다음 쓰기 자격 차례. 세울 수 있으면 null */
    private static String blocked(UserStatus status, BoardActor actor) {
        if (status != UserStatus.ACTIVE) {
            return "RESTRICTED";
        }
        String code = GroupAccess.writeBlocked(actor);
        if (code == null) {
            return null;
        }
        return switch (code) {
            case GroupWriteBlockedException.EMAIL_NOT_VERIFIED -> "EMAIL_UNVERIFIED";
            case GroupWriteBlockedException.BUSINESS_ACCOUNT_RESTRICTED -> "BUSINESS";
            default -> "RESTRICTED";
        };
    }

    // ── 대표 이미지 ──────────────────────────────────────────────────────────

    /** 올리기 — 파일 칸({@code 400 fields.file}) → 검사·다시 만들기(트랜잭션 밖) → 공개 저장소 → 장부(GROUP_IMAGE, PENDING, 올린 운영자). 장부에 못 넣으면 쓴 파일을 지운다 */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public GroupAdminImageView upload(AdminActor actor, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw ValidationException.of("file", new MessageRef(file == null ? "file.required" : "site.image.empty"));
        }
        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            throw ValidationException.of("file", new MessageRef("site.image.corrupt"));
        }
        PostImageProcessor.Processed processed = processor.process(data);
        String key = "group/" + MONTH.format(Instant.now()) + "/" + token() + "." + processed.format().extension();
        storage.put(key, processed.data());
        long fileId = ids.nextId();
        try {
            tx.executeWithoutResult(status -> files.persist(FileEntity.pending(fileId, FilePurpose.GROUP_IMAGE, key, processed.format().contentType(),
                    processed.data().length, processed.width(), processed.height(), actor.operatorId(), Instant.now())));
        } catch (RuntimeException e) {
            try {
                storage.delete(key);
            } catch (RuntimeException ignored) {
                log.warn("장부에 넣지 못한 소모임 이미지 파일을 지우지 못했다 key={}", key);
            }
            throw e;
        }
        log.info("운영자가 소모임 대표 이미지를 올렸다 fileId={} bytes={} operatorId={}", fileId, processed.data().length, actor.operatorId());
        return new GroupAdminImageView(Long.toString(fileId), storage.publicUrl(key), processed.width(), processed.height());
    }

    // ── 만들기 ───────────────────────────────────────────────────────────────

    @Transactional
    public GroupAdminCreateResultView create(AdminActor actor, GroupAdminCreateRequest body) {
        GroupAdminCreateRequest r = body == null ? new GroupAdminCreateRequest(null, null, null, null, null, null, null, null, null) : body;
        Map<String, MessageRef> invalid = new LinkedHashMap<>();
        GroupRuleValues.Policy policy = settings.policy();

        // 모임장 — 행을 잠그고 탈퇴·정지·쓰기 자격을 본다(그 사이 탈퇴 처리와 겹치지 않게)
        Long leaderId = parseLong(r.leaderId());
        if (leaderId == null) {
            invalid.put("leaderId", new MessageRef("group.admin.leaderId.required"));
        } else {
            UserEntity leader = users.findWithLockById(leaderId).filter(u -> !u.isGone()).orElse(null);
            if (leader == null || blocked(leader.getStatus(), access.actor(leaderId)) != null) {
                invalid.put("leaderId", new MessageRef("group.admin.leaderId.invalid"));
            }
        }

        String nameProblem = GroupRules.nameProblem(r.name());
        String name = null;
        if (nameProblem != null) {
            invalid.put("name", new MessageRef(nameProblem, String.valueOf(GroupRules.NAME_MIN), String.valueOf(GroupRules.NAME_MAX)));
        } else {
            name = GroupRules.normalize(r.name());
        }
        String description = r.description() == null ? null : r.description().strip();
        if (description == null || description.isEmpty() || description.codePointCount(0, description.length()) > GroupRules.DESCRIPTION_MAX) {
            invalid.put("description", new MessageRef("group.description.length", String.valueOf(GroupRules.DESCRIPTION_MAX)));
        }

        // 게시판 — 켜진 소모임 게시판이고 분류에 할당돼 있어야 한다(소모임의 분류는 게시판의 분류다)
        Long boardId = parseLong(r.boardId());
        EffectiveBoard board = boardId == null ? null : catalog.snapshot().board(boardId)
                .filter(b -> b.active() && BoardFields.KIND_GROUP.equals(b.kind()) && categories.snapshot().ofBoard(boardId) != null).orElse(null);
        if (board == null) {
            invalid.put("boardId", new MessageRef("group.admin.boardId.invalid"));
        }

        GroupJoinType joinType = enumOf(GroupJoinType.class, r.joinType());
        if (joinType == null) {
            invalid.put("joinType", new MessageRef("group.joinType.invalid"));
        }
        if (r.capacity() == null || r.capacity() < policy.capacityMin() || r.capacity() > policy.capacityMax()) {
            invalid.put("capacity", new MessageRef("group.capacity.range", String.valueOf(policy.capacityMin()), String.valueOf(policy.capacityMax())));
        }
        GroupVisibility visibility = GroupVisibility.PRIVATE;
        if (settings.visibility().visibilityEnabled() && r.visibility() != null && !r.visibility().isBlank()) {
            visibility = enumOf(GroupVisibility.class, r.visibility());
            if (visibility == null) {
                invalid.put("visibility", new MessageRef("group.visibility.invalid"));
            }
        }

        FileEntity image = null;
        if (r.imageFileId() != null && !r.imageFileId().isBlank()) {
            Long imageId = parseLong(r.imageFileId());
            image = imageId == null ? null : images.claimableByOperator(actor.operatorId(), imageId);
            if (image == null) {
                invalid.put(GroupImages.FIELD, new MessageRef(GroupImages.INVALID));
            }
        }
        if (!invalid.isEmpty()) {
            throw new ValidationException(invalid);
        }

        String nameKey = GroupRules.nameKey(name);
        if (groups.existsByNameKeyAndStatusIn(nameKey, GroupRepositoryQDSL.LIVE)) {
            throw new GroupNameTakenException();
        }
        Instant now = Instant.now();
        GroupEntity group = GroupEntity.request(ids.nextId(), name, nameKey, description, board.id(), joinType, r.capacity(), Boolean.TRUE.equals(r.offline()),
                visibility, leaderId, settings.manager().limitDefault(), board.investmentNotice(), true, now);
        group.markOpenedByOperator(actor.operatorId(), now);
        if (image != null) {
            images.attach(group, image, now);
        }
        groups.persist(group);
        members.persist(GroupMemberEntity.leader(group.getId(), leaderId, now));
        try {
            groups.flush();
        } catch (DataIntegrityViolationException e) {
            if (String.valueOf(e.getMostSpecificCause().getMessage()).contains("ux_groups_name_key_live")) {
                throw new GroupNameTakenException();
            }
            throw e;
        }
        audit.record(AuditEvent.byOperator(actor.operatorId(), actor.ip(), AuditActions.GROUP_CREATE, AuditResult.SUCCESS).target(TARGET, Long.toString(group.getId()))
                .with("name", group.getName()).with("leaderId", Long.toString(leaderId)).with("boardId", Long.toString(board.id())));
        notices.createdByOperator(group);
        log.info("운영자가 소모임을 직접 열었다 groupId={} leaderId={} by operatorId={}", group.getId(), leaderId, actor.operatorId());
        return new GroupAdminCreateResultView(Long.toString(group.getId()));
    }

    private static Long parseLong(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(raw.strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static <E extends Enum<E>> E enumOf(Class<E> type, String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Enum.valueOf(type, raw.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String token() {
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}
