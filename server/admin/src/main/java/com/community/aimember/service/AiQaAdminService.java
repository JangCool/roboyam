package com.community.aimember.service;

import com.community.aimember.dto.AiMemberViews;
import com.community.aimember.dto.AiQaAdminDtos;
import com.community.aimember.entity.AiMemberProfileEntity;
import com.community.aimember.entity.AiMemberSettingsEntity;
import com.community.aimember.entity.AiProvider;
import com.community.aimember.entity.AiProviderKeyStatus;
import com.community.aimember.repository.master.AiMemberProfileRepository;
import com.community.aimember.repository.master.AiMemberQueries;
import com.community.aimember.repository.master.AiMemberSettingsRepository;
import com.community.audit.dto.AuditActions;
import com.community.audit.dto.AuditEvent;
import com.community.audit.entity.AuditResult;
import com.community.audit.service.AuditLogService;
import com.community.board.dto.BoardCatalogSnapshot;
import com.community.board.dto.EffectiveBoard;
import com.community.board.service.BoardCatalog;
import com.community.permission.dto.AdminActor;
import com.community.qa.repository.master.QaQueries;
import com.community.qa.service.QaRules;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.message.MessageRef;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 질문·답변 AI 첫 답 설정(ai-robot-lab-contract 「질문·답변」 — 관리자 화면 없이 API 로). 도우미({@code ai_member_profiles.qa_helper} — 하나) · 하루 상한(회원당 · 사이트).
 * 읽기 {@code ai-member.read}, 저장 {@code ai-member.manage}. 저장은 감사 {@code AI_QA_SETTINGS_UPDATE}(대상 {@code AI_MEMBER_SETTINGS}/{@code QA}) 하나를 남긴다.
 * 도우미는 상담사 · 동물 소리 계정 · AI 기자 속보 계정이 아니어야 한다(400 {@code fields.helperAiMemberId}). 질문 게시판 켜기는 관리자 게시판 설정({@code qaEnabled})이 한다.
 */
@Service
@Transactional(readOnly = true)
public class AiQaAdminService {

    static final String AUDIT_TARGET_ID = "QA";

    private final AiMemberSettingsRepository settings;
    private final AiMemberProfileRepository accounts;
    private final AiMemberQueries queries;
    private final AiProviderKeys keys;
    private final AiModelCatalog models;
    private final BoardCatalog catalog;
    private final QaQueries qa;
    private final AuditLogService audit;

    public AiQaAdminService(AiMemberSettingsRepository settings, AiMemberProfileRepository accounts, AiMemberQueries queries, AiProviderKeys keys, AiModelCatalog models,
                            BoardCatalog catalog, QaQueries qa, AuditLogService audit) {
        this.settings = settings;
        this.accounts = accounts;
        this.queries = queries;
        this.keys = keys;
        this.models = models;
        this.catalog = catalog;
        this.qa = qa;
        this.audit = audit;
    }

    public AiQaAdminDtos.View view() {
        return view(row(), accounts.findAllByOrderByIdAsc());
    }

    /** 저장 — 400 {@code VALIDATION}: {@code memberDailyLimit}(0~20) · {@code siteDailyLimit}(0~5000) · {@code helperAiMemberId}(없음 · 상담사 · 동물 소리 · 속보 계정) */
    @Transactional
    public AiQaAdminDtos.View save(AdminActor actor, AiQaAdminDtos.Save body) {
        AiQaAdminDtos.Save b = body == null ? new AiQaAdminDtos.Save(null, null, null) : body;
        Map<String, MessageRef> fields = new LinkedHashMap<>();
        int member = range(b.memberDailyLimit(), 0, QaRules.MEMBER_DAILY_MAX, "memberDailyLimit", fields);
        int site = range(b.siteDailyLimit(), 0, QaRules.SITE_DAILY_MAX, "siteDailyLimit", fields);
        AiMemberSettingsEntity current = row();
        List<AiMemberProfileEntity> all = accounts.findAllByOrderByIdAsc();
        AiMemberProfileEntity wanted = null;
        if (b.helperAiMemberId() != null && !b.helperAiMemberId().isBlank()) {
            Long id = AiMemberAdminService.parseLong(b.helperAiMemberId().strip());
            wanted = id == null ? null : all.stream().filter(a -> a.getId() == id.longValue()).findFirst().orElse(null);
            if (wanted == null || !selectable(wanted, current)) {
                fields.put("helperAiMemberId", new MessageRef("aiQa.helper.invalid"));
            }
        }
        if (!fields.isEmpty()) {
            throw new ValidationException(fields);
        }
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        AiMemberSettingsEntity s = settings.findWithLockById(AiMemberSettingsEntity.ID).orElseThrow(() -> new IllegalStateException("ai_member_settings 행이 없다(V183)"));
        Map<String, Object> before = snapshot(s, all);
        s.saveQaLimits(new AiMemberSettingsEntity.QaLimits(member, site), actor.operatorId(), now);
        // 도우미는 하나(고유 색인) — 옛 도우미를 먼저 풀고 내보낸 뒤 새 도우미를 표시한다
        Long wantedId = wanted == null ? null : wanted.getId();
        for (AiMemberProfileEntity a : all) {
            if (a.isQaHelper() && !Objects.equals(a.getId(), wantedId)) {
                a.markQaHelper(false, actor.operatorId(), now);
            }
        }
        accounts.flush();
        if (wanted != null && !wanted.isQaHelper()) {
            wanted.markQaHelper(true, actor.operatorId(), now);
            accounts.flush();
        }
        audit.record(AuditEvent.byOperator(actor.operatorId(), actor.ip(), AuditActions.AI_QA_SETTINGS_UPDATE, AuditResult.SUCCESS)
                .target(AiMemberSettingsAdminService.AUDIT_TARGET, AUDIT_TARGET_ID).with("before", before).with("after", snapshot(s, all)));
        return view(s, all);
    }

    /** 도우미로 고를 수 있는가 — 상담사(V274) · 동물 소리 계정 · AI 기자 속보 계정 제외 */
    private static boolean selectable(AiMemberProfileEntity a, AiMemberSettingsEntity s) {
        return !a.isCounselor() && !a.getVoice().animal() && !Objects.equals(s.getBreakingMemberId(), a.getId());
    }

    private AiQaAdminDtos.View view(AiMemberSettingsEntity s, List<AiMemberProfileEntity> all) {
        BoardCatalogSnapshot snap = catalog.snapshot();
        Set<Long> qaBoards = QaRules.qaBoardIds(snap);
        List<AiQaAdminDtos.Board> boards = new ArrayList<>();
        for (Long id : qaBoards) {
            EffectiveBoard b = snap.byId().get(id);
            if (b != null) {
                boards.add(new AiQaAdminDtos.Board(Long.toString(b.id()), b.slug(), b.name(), b.active()));
            }
        }
        Set<AiProvider> usable = keys.usable();
        Map<AiProvider, AiProviderKeyStatus> paused = keys.paused();
        AiModelCatalog.Enabled enabled = models.enabled();
        List<Long> userIds = all.stream().map(AiMemberProfileEntity::getUserId).toList();
        Map<Long, Boolean> restricted = all.isEmpty() ? Map.of() : queries.restricted(userIds);
        Map<Long, String> nicknames = all.isEmpty() ? Map.of() : queries.nicknames(userIds);
        List<AiQaAdminDtos.Member> members = new ArrayList<>();
        String helperId = null;
        for (AiMemberProfileEntity a : all) {
            String resting = AiMemberDirectory.restingReason(a, s, usable, paused, enabled.allows(a.getProvider(), a.getModel()), restricted.getOrDefault(a.getUserId(), true));
            boolean boardAllowed = !qaBoards.isEmpty() && a.getBoardIds().containsAll(qaBoards);
            members.add(new AiQaAdminDtos.Member(Long.toString(a.getId()), Long.toString(a.getUserId()), nicknames.getOrDefault(a.getUserId(), ""), a.getProvider().name(),
                    a.getModel(), a.isEnabled(), a.isQaHelper(), selectable(a, s), boardAllowed, resting));
            if (a.isQaHelper()) {
                helperId = Long.toString(a.getId());
            }
        }
        AiMemberSettingsEntity.QaLimits limits = s.getQaLimits();
        long today = qa.queuedSince(null, QaRules.startOfDay(Instant.now()));
        return new AiQaAdminDtos.View(limits.memberDaily(), limits.siteDaily(), new AiMemberViews.Range(0, QaRules.MEMBER_DAILY_MAX),
                new AiMemberViews.Range(0, QaRules.SITE_DAILY_MAX), helperId, today, boards, members);
    }

    private static Map<String, Object> snapshot(AiMemberSettingsEntity s, List<AiMemberProfileEntity> all) {
        Map<String, Object> m = new LinkedHashMap<>();
        AiMemberSettingsEntity.QaLimits limits = s.getQaLimits();
        m.put("memberDailyLimit", limits.memberDaily());
        m.put("siteDailyLimit", limits.siteDaily());
        m.put("helperAiMemberId", all.stream().filter(AiMemberProfileEntity::isQaHelper).map(a -> Long.toString(a.getId())).findFirst().orElse(null));
        return m;
    }

    private static int range(Integer raw, int min, int max, String field, Map<String, MessageRef> fields) {
        if (raw == null || raw < min || raw > max) {
            fields.put(field, new MessageRef("aiQa.limit.range", min, max));
            return min;
        }
        return raw;
    }

    private AiMemberSettingsEntity row() {
        return settings.findById(AiMemberSettingsEntity.ID).orElseThrow(() -> new IllegalStateException("ai_member_settings 행이 없다(V183)"));
    }
}
