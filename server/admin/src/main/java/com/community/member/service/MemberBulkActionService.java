package com.community.member.service;

import com.community.member.dto.request.MemberBulkRequests;
import com.community.member.dto.response.MemberBulkViews;
import com.community.permission.dto.AdminActor;
import com.community.permission.entity.Permission;
import com.community.sanction.dto.SanctionIssue;
import com.community.sanction.entity.SanctionKind;
import com.community.sanction.repository.master.MemberSanctionStore;
import com.community.sanction.service.AdminSanctionService;
import com.community.sanction.service.MemberSanctionService;
import com.community.sanction.service.SanctionLadder;
import com.community.withdrawal.dto.MemberWithdrawalAdminRequest;
import com.community.withdrawal.dto.MemberWithdrawalAdminView;
import com.community.withdrawal.service.MemberWithdrawalAdminService;
import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.message.MessageRef;
import com.community.zconfiguration.message.Messages;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 회원 여러 명 한 번에 처리(docs/features/member-bulk-actions-contract.md, 2026-11-30) — admin-web {@code useMemberBulkApi.ts} 머리말 그대로.
 *
 * <ul>
 *   <li><b>회원마다 따로</b>: 한 명씩 하는 처리(제재 {@link MemberSanctionService#issue} · 강제 탈퇴 {@link MemberWithdrawalAdminService#force})를 회원마다 <b>제 트랜잭션</b>으로 부른다.
 *       한 명이 거절돼도(서버 문구) 나머지는 진행하고 결과를 회원별로 돌려준다. 감사(SANCTION_ISSUE · MEMBER_WITHDRAW_FORCE)·회원 알림도 회원마다 그 서비스가 남긴다.</li>
 *   <li><b>입력</b>: {@code memberNos} 1~100개(겹치면 하나로), 아니면 {@code 400 fields.memberNos}. 사유·메모·확인 수는 처리 전에 한 번 본다(모두 같은 값이라 100번 거절하지 않게).</li>
 *   <li><b>제재 판정</b>은 한 명 제재와 같은 단계표({@link SanctionLadder}) — 방식 NEXT 는 회원마다 다음 단계, 정지·영구는 고정 단계. 다음 단계보다 낮으면 STEP_TOO_LOW,
 *       높으면 단계 건너뛰기(영구 정지 권한 필요), 정지 중이면 영구 정지만, 이미 영구 정지·탈퇴면 건너뜀. 영구 정지에 쓰는 닉네임 확인은 회원마다 서버가 그 회원의 닉네임을 넣고,
 *       대신 운영자는 「영구 정지 N명」의 N(확인 수)을 맞춰야 한다.</li>
 *   <li>미리보기는 읽기만 한다 — 실제 처리 때 회원마다 다시 판정한다(그 사이 바뀌면 그대로 따른다).</li>
 * </ul>
 */
@Service
public class MemberBulkActionService {

    private static final Logger log = LoggerFactory.getLogger(MemberBulkActionService.class);
    public static final int MAX = 100;
    static final Set<String> MODES = Set.of("NEXT", "SUSPEND_3", "SUSPEND_7", "SUSPEND_30", "BAN");
    static final Set<String> FORCE_REASON_KINDS = Set.of("UNDER_14", "POLICY_VIOLATION", "ON_BEHALF", "OTHER");
    static final int MEMO_MIN = 5;
    static final int MEMO_MAX = 500;

    private final MemberSanctionService sanctions;
    private final AdminSanctionService sanctionAdmin;
    private final MemberWithdrawalAdminService withdrawals;
    private final Messages messages;
    private final TransactionTemplate tx;

    public MemberBulkActionService(MemberSanctionService sanctions, AdminSanctionService sanctionAdmin, MemberWithdrawalAdminService withdrawals, Messages messages,
                                   PlatformTransactionManager transactions) {
        this.sanctions = sanctions;
        this.sanctionAdmin = sanctionAdmin;
        this.withdrawals = withdrawals;
        this.messages = messages;
        this.tx = new TransactionTemplate(transactions);
    }

    // ── 제재 ────────────────────────────────────────────────────────────────

    public MemberBulkViews.Plan sanctionPlan(AdminActor actor, MemberBulkRequests.SanctionPreview body) {
        MemberBulkRequests.SanctionPreview r = body == null ? new MemberBulkRequests.SanctionPreview(null, null) : body;
        Map<String, MessageRef> invalid = new LinkedHashMap<>();
        List<Long> ids = memberIds(r.memberNos(), invalid);
        String mode = mode(r.mode(), invalid);
        if (!invalid.isEmpty()) {
            throw new ValidationException(invalid);
        }
        List<MemberBulkViews.PlanLine> lines = plan(ids, mode, actor.can(Permission.SANCTION_BAN));
        return new MemberBulkViews.Plan(lines, (int) lines.stream().filter(l -> l.kind() != null).count());
    }

    public MemberBulkViews.Result sanction(AdminActor actor, MemberBulkRequests.Sanction body) {
        MemberBulkRequests.Sanction r = body == null ? new MemberBulkRequests.Sanction(null, null, null, null) : body;
        Map<String, MessageRef> invalid = new LinkedHashMap<>();
        List<Long> ids = memberIds(r.memberNos(), invalid);
        String mode = mode(r.mode(), invalid);
        String reason = r.reason() == null ? "" : r.reason().strip();
        if (reason.isEmpty() || reason.codePointCount(0, reason.length()) > MemberSanctionService.TEXT_MAX) {
            invalid.put("reason", new MessageRef("sanction.reason.length", 1, MemberSanctionService.TEXT_MAX));
        }
        if (!invalid.isEmpty()) {
            throw new ValidationException(invalid);
        }
        List<MemberBulkViews.PlanLine> plan = plan(ids, mode, actor.can(Permission.SANCTION_BAN));
        long banCount = plan.stream().filter(l -> "BAN".equals(l.kind())).count();
        if (banCount > 0 && (r.confirmCount() == null || r.confirmCount() != banCount)) {
            throw ValidationException.of("confirmCount", new MessageRef("member.bulk.confirmCount.mismatch", banCount));
        }

        List<MemberBulkViews.ResultLine> out = new ArrayList<>();
        for (MemberBulkViews.PlanLine line : plan) {
            if (line.kind() == null) {
                out.add(new MemberBulkViews.ResultLine(line.memberNo(), line.nickname(), "SKIPPED", null, line.skipReason()));
                continue;
            }
            long userId = Long.parseLong(line.memberNo());
            try {
                String confirm = "BAN".equals(line.kind()) ? line.nickname() : null; // 개별 닉네임 확인은 위의 확인 수로 갈음한다
                tx.executeWithoutResult(status -> sanctions.issue(new SanctionIssue(userId, line.kind(), reason, line.skipStep(), confirm, null, "", null),
                        sanctionAdmin.operator(actor, "MEMBER", line.memberNo())));
                out.add(new MemberBulkViews.ResultLine(line.memberNo(), line.nickname(), "DONE", line.kind(), null));
            } catch (CommonException e) {
                out.add(new MemberBulkViews.ResultLine(line.memberNo(), line.nickname(), "FAILED", line.kind(), messageOf(e)));
            }
        }
        MemberBulkViews.Result result = result(out);
        log.info("여러 회원을 한 번에 제재했다 operatorId={} mode={} 대상={} 결과={}", actor.operatorId(), mode, ids.size(), result.counts());
        return result;
    }

    /** 회원마다 들어갈 제재 — 한 명 제재(`issue`)의 판정 차례와 같다 */
    private List<MemberBulkViews.PlanLine> plan(List<Long> ids, String mode, boolean canBan) {
        Instant now = sanctions.now();
        List<MemberBulkViews.PlanLine> lines = new ArrayList<>();
        for (long id : ids) {
            Optional<MemberSanctionStore.MemberRow> member = sanctions.member(id);
            String memberNo = Long.toString(id);
            String nickname = member.map(MemberSanctionStore.MemberRow::nickname).orElse("");
            if (member.isEmpty() || member.get().gone() || "WITHDRAWING".equals(member.get().status())) {
                lines.add(new MemberBulkViews.PlanLine(memberNo, nickname, null, false, "WITHDRAWN"));
                continue;
            }
            SanctionLadder.Standing standing = SanctionLadder.standing(sanctions.allOf(id), now);
            if (SanctionLadder.BLOCKED_ALREADY_BANNED.equals(standing.blockedReason()) || ("NEXT".equals(mode) && standing.next() == null)) {
                lines.add(new MemberBulkViews.PlanLine(memberNo, nickname, null, false, "ALREADY_BANNED"));
                continue;
            }
            SanctionKind kind = "NEXT".equals(mode) ? standing.next() : SanctionKind.valueOf(mode);
            if (SanctionLadder.BLOCKED_SUSPENDED.equals(standing.blockedReason()) && kind != SanctionKind.BAN) {
                lines.add(new MemberBulkViews.PlanLine(memberNo, nickname, null, false, "SUSPENDED_ONLY_BAN"));
                continue;
            }
            SanctionLadder.Option option = standing.option(kind);
            if (SanctionLadder.LOWER.equals(option.state()) || SanctionLadder.BLOCKED.equals(option.state())) {
                lines.add(new MemberBulkViews.PlanLine(memberNo, nickname, null, false, "STEP_TOO_LOW"));
                continue;
            }
            boolean skip = SanctionLadder.SKIP.equals(option.state());
            if (option.requiresBan() && !canBan) {
                lines.add(new MemberBulkViews.PlanLine(memberNo, nickname, null, skip, "BAN_PERMISSION"));
                continue;
            }
            lines.add(new MemberBulkViews.PlanLine(memberNo, nickname, kind.name(), skip, null));
        }
        return lines;
    }

    // ── 강제 탈퇴 ────────────────────────────────────────────────────────────

    public MemberBulkViews.Result withdraw(AdminActor actor, MemberBulkRequests.Withdraw body) {
        MemberBulkRequests.Withdraw r = body == null ? new MemberBulkRequests.Withdraw(null, null, null, null) : body;
        Map<String, MessageRef> invalid = new LinkedHashMap<>();
        List<Long> ids = memberIds(r.memberNos(), invalid);
        String kind = r.reasonKind() == null ? null : r.reasonKind().strip();
        if (kind == null || !FORCE_REASON_KINDS.contains(kind)) {
            invalid.put("reasonKind", new MessageRef("withdrawalAdmin.reasonKind.invalid"));
        }
        String memo = r.memo() == null ? "" : r.memo().strip();
        int memoLength = memo.codePointCount(0, memo.length());
        if (memoLength < MEMO_MIN || memoLength > MEMO_MAX) {
            invalid.put("memo", new MessageRef("member.bulk.memo.length", MEMO_MIN, MEMO_MAX));
        }
        if (invalid.isEmpty() && (r.confirmCount() == null || r.confirmCount() != ids.size())) {
            invalid.put("confirmCount", new MessageRef("member.bulk.confirmCount.mismatch", ids.size()));
        }
        if (!invalid.isEmpty()) {
            throw new ValidationException(invalid);
        }

        List<MemberBulkViews.ResultLine> out = new ArrayList<>();
        for (long id : ids) {
            String memberNo = Long.toString(id);
            String nickname = sanctions.member(id).map(MemberSanctionStore.MemberRow::nickname).orElse("");
            try {
                MemberWithdrawalAdminView.ForceResult done = withdrawals.force(actor, memberNo, new MemberWithdrawalAdminRequest.Force(kind, memo));
                boolean completed = "COMPLETED".equals(done.status());
                out.add(new MemberBulkViews.ResultLine(memberNo, nickname, completed ? "DONE" : "PENDING", null,
                        completed ? null : messages.get(new MessageRef("member.bulk.withdrawPending", done.pendingCount()))));
            } catch (CommonException e) {
                boolean gone = "MEMBER_ALREADY_WITHDRAWN".equals(e.getErrorCode()) || "WITHDRAWAL_ALREADY_SCHEDULED".equals(e.getErrorCode());
                out.add(new MemberBulkViews.ResultLine(memberNo, nickname, gone ? "SKIPPED" : "FAILED", null, gone ? "WITHDRAWN" : messageOf(e)));
            }
        }
        MemberBulkViews.Result result = result(out);
        log.info("여러 회원을 한 번에 강제 탈퇴했다 operatorId={} reasonKind={} 대상={} 결과={}", actor.operatorId(), kind, ids.size(), result.counts());
        return result;
    }

    // ── 안쪽 ────────────────────────────────────────────────────────────────

    /** 회원 ID 1~100개(겹치면 하나로, 차례 유지) — 아니면 {@code fields.memberNos} */
    private static List<Long> memberIds(List<String> raw, Map<String, MessageRef> invalid) {
        Set<Long> ids = new LinkedHashSet<>();
        boolean bad = raw == null || raw.isEmpty();
        if (!bad) {
            for (String value : raw) {
                try {
                    ids.add(Long.parseLong(value == null ? "" : value.strip()));
                } catch (NumberFormatException e) {
                    bad = true;
                    break;
                }
            }
        }
        if (bad || ids.size() > MAX) {
            invalid.put("memberNos", new MessageRef("member.bulk.memberNos.invalid", MAX));
            return List.of();
        }
        return List.copyOf(ids);
    }

    private static String mode(String raw, Map<String, MessageRef> invalid) {
        String mode = raw == null ? "" : raw.strip().toUpperCase(Locale.ROOT);
        if (!MODES.contains(mode)) {
            invalid.put("mode", new MessageRef("member.bulk.mode.invalid"));
            return null;
        }
        return mode;
    }

    private String messageOf(CommonException e) {
        if (e instanceof ValidationException v && v.getFields() != null && !v.getFields().isEmpty()) {
            return messages.get(v.getFields().values().iterator().next());
        }
        return e.getMessageRef() == null ? e.getErrorCode() : messages.get(e.getMessageRef());
    }

    private static MemberBulkViews.Result result(List<MemberBulkViews.ResultLine> lines) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String outcome : List.of("DONE", "PENDING", "SKIPPED", "FAILED")) {
            counts.put(outcome, (int) lines.stream().filter(l -> outcome.equals(l.outcome())).count());
        }
        return new MemberBulkViews.Result(lines, counts);
    }
}
