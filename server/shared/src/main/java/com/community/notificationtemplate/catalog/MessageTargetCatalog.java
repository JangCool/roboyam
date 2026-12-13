package com.community.notificationtemplate.catalog;

import com.community.membernotification.entity.MemberEvent;
import static com.community.notificationtemplate.catalog.MessageVariable.Sample;

import com.community.notification.entity.AdminNotificationEvent;
import com.community.notificationtemplate.catalog.MessageTarget.InAppText;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 문구 대상 카탈로그 — <b>코드가 원천</b>이다({@code AdminNotificationEvent} · {@code Permission} 과 같은 방식). 대상마다 받는 사람 · 채널 · 변수 · 조건 선택지 ·
 * 기본 앱 알림 문구의 번들 출처를 정한다. 운영자가 화면에서 바꾸는 것은 문구·선택·규칙뿐이다.
 *
 * <ul>
 *   <li>운영자 이벤트 = {@link AdminNotificationEvent} 전부(준비 중 포함). 채널 앱 알림 · 이메일 · Slack · Mattermost · 카카오톡(준비 중) —
 *       공유 채널로 퍼뜨리면 안 되는 이벤트({@code broadcastAllowed=false} — 본인에게만 가는 {@code *_ME})는 Slack · Mattermost 가 없다.</li>
 *   <li>회원 이벤트 = {@link MemberEvent} 중 실제로 일어나는 것. 채널 앱 알림 · 이메일 · 카카오톡(준비 중).</li>
 *   <li>필수 안내 메일 = {@link RequiredMail}. 채널 이메일뿐.</li>
 * </ul>
 * 공통 변수는 받는 사람이 정한다 — 회원 {@code siteName}·{@code siteUrl}·{@code recipientName}, 운영자 {@code siteName}·{@code adminUrl}·{@code recipientName}.
 * 이메일 · Slack · Mattermost · 카카오톡은 이벤트의 「앱 알림 문구로 만든 글」 {@code title}·{@code body} 와 {@code link}·{@code occurredAt} 을 더 쓴다.
 * 대상 코드는 종류(이벤트 · 필수 안내 메일)를 넘어 겹치지 않는다(기동 때 확인).
 */
public final class MessageTargetCatalog {

    // 운영자 이벤트 — 번들 notification.event.<코드>.title|body 의 인자 자리 이름(쓰지 않는 자리는 null). 아래 TARGETS 보다 먼저 초기화돼야 한다
    private static final Map<AdminNotificationEvent, List<String>> OPERATOR_ARGS = Map.of(
            AdminNotificationEvent.BATCH_RUN_FAILED, Arrays.asList("jobName", null, "reason"),
            AdminNotificationEvent.OPERATOR_INVITATION_ACCEPTED, List.of("operatorName"),
            AdminNotificationEvent.OPERATOR_ACCOUNT_CREATED, List.of("operatorName"),
            AdminNotificationEvent.OPERATOR_STATUS_CHANGED_ME, List.of("change"),
            AdminNotificationEvent.OPERATOR_LOCKED_BY_FAILURES, List.of("operatorName"),
            AdminNotificationEvent.ROLES_CHANGED_ME, List.of("change"),
            AdminNotificationEvent.SITE_SETTINGS_CHANGED, List.of("changedItems"),
            AdminNotificationEvent.GRADE_PROMOTION_RUN, List.of("count"),
            AdminNotificationEvent.AI_PROVIDER_PAUSED, List.of("provider", "reason"));

    // 운영자 이벤트 인자 변수의 번들 id(뜻이 이벤트마다 다르면 id 가 다르다) — 위 이름 중 null 이 아닌 것의 차례
    private static final Map<AdminNotificationEvent, List<String>> OPERATOR_ARG_IDS = Map.of(
            AdminNotificationEvent.BATCH_RUN_FAILED, List.of("jobName", "batchReason"),
            AdminNotificationEvent.OPERATOR_INVITATION_ACCEPTED, List.of("operatorName"),
            AdminNotificationEvent.OPERATOR_ACCOUNT_CREATED, List.of("operatorName"),
            AdminNotificationEvent.OPERATOR_STATUS_CHANGED_ME, List.of("statusChange"),
            AdminNotificationEvent.OPERATOR_LOCKED_BY_FAILURES, List.of("lockedOperatorName"),
            AdminNotificationEvent.ROLES_CHANGED_ME, List.of("roleChange"),
            AdminNotificationEvent.SITE_SETTINGS_CHANGED, List.of("changedItems"),
            AdminNotificationEvent.GRADE_PROMOTION_RUN, List.of("promotedCount"),
            AdminNotificationEvent.AI_PROVIDER_PAUSED, List.of("aiProvider", "aiPauseReason"));

    private static final List<MessageTarget> TARGETS = build();
    private static final Map<String, MessageTarget> BY_KEY = index(TARGETS);

    private MessageTargetCatalog() {
    }

    /** 모든 대상 — 회원 이벤트 · 운영자 이벤트 · 필수 안내 메일 차례 */
    public static List<MessageTarget> all() {
        return TARGETS;
    }

    public static Optional<MessageTarget> find(MessageTargetType type, String code) {
        return type == null || code == null ? Optional.empty() : Optional.ofNullable(BY_KEY.get(type.name() + ":" + code));
    }

    public static Optional<MessageTarget> find(String type, String code) {
        return MessageTargetType.of(type).flatMap(found -> find(found, code));
    }

    /** 운영자 이벤트의 대상 */
    public static MessageTarget of(AdminNotificationEvent event) {
        return find(MessageTargetType.EVENT, event.code()).orElseThrow();
    }

    /** 필수 안내 메일의 대상 */
    public static MessageTarget of(RequiredMail mail) {
        return find(MessageTargetType.REQUIRED_MAIL, mail.code()).orElseThrow();
    }

    /** 받는 사람의 공통 변수 */
    public static List<MessageVariable> commonVariables(MailTemplateAudience audience) {
        List<MessageVariable> out = new ArrayList<>();
        out.add(new MessageVariable(MessageVariable.SITE_NAME, "siteName", false, false, Sample.SITE_NAME));
        if (audience == MailTemplateAudience.MEMBER) {
            out.add(new MessageVariable(MessageVariable.SITE_URL, "siteUrl", false, true, Sample.SITE_URL));
        } else if (audience == MailTemplateAudience.OPERATOR) {
            out.add(new MessageVariable(MessageVariable.ADMIN_URL, "adminUrl", false, true, Sample.ADMIN_URL));
        }
        out.add(MessageVariable.of(MessageVariable.RECIPIENT_NAME, "recipientName"));
        return List.copyOf(out);
    }

    public static List<MessageVariable> commonVariables(MessageAudience audience) {
        return commonVariables(MailTemplateAudience.of(audience));
    }

    /** 템플릿 틀의 본문 자리 변수 */
    public static MessageVariable contentVariable() {
        return new MessageVariable(MessageVariable.CONTENT, "content", true, false, Sample.BUNDLE);
    }

    /** 다른 받는 사람에게만 있는 공통 변수 이름(검사의 「이 메일에서는 쓸 수 없는 변수」) — 회원 {@code siteUrl}, 운영자 {@code adminUrl} */
    public static String audienceOnlyVariable(MessageAudience audience) {
        return audience == MessageAudience.MEMBER ? MessageVariable.SITE_URL : MessageVariable.ADMIN_URL;
    }

    // ── 정의 ────────────────────────────────────────────────────────────────

    private static List<MessageTarget> build() {
        List<MessageTarget> out = new ArrayList<>();
        out.addAll(memberEvents());
        for (AdminNotificationEvent event : AdminNotificationEvent.values()) {
            out.add(operatorEvent(event));
        }
        out.addAll(requiredMails());
        return Collections.unmodifiableList(out);
    }

    private static Map<String, MessageTarget> index(List<MessageTarget> targets) {
        Map<String, MessageTarget> out = new LinkedHashMap<>();
        Map<String, MessageTargetType> codes = new LinkedHashMap<>();
        for (MessageTarget target : targets) {
            out.put(target.type().name() + ":" + target.code(), target);
            MessageTargetType seen = codes.putIfAbsent(target.code(), target.type());
            if (seen != null) {
                throw new IllegalStateException("문구 대상 코드가 겹친다: " + target.code());
            }
        }
        return Collections.unmodifiableMap(out);
    }

    private static MessageTarget operatorEvent(AdminNotificationEvent event) {
        List<String> argNames = OPERATOR_ARGS.getOrDefault(event, List.of());
        List<String> argIds = OPERATOR_ARG_IDS.getOrDefault(event, List.of());
        List<MessageVariable> params = new ArrayList<>();
        int at = 0;
        for (String name : argNames) {
            if (name != null) {
                params.add(MessageVariable.of(name, argIds.get(at++)));
            }
        }
        List<MessageVariable> common = commonVariables(MessageAudience.OPERATOR);
        List<MessageVariable> sent = sentVariables("linkAdmin");
        boolean batch = event == AdminNotificationEvent.BATCH_RUN_FAILED;
        MessageCondition job = MessageCondition.dynamic(MessageCondition.JOB_NAME, MessageCondition.Source.BATCH_JOBS);
        MessageCondition recipient = MessageCondition.fixed(MessageCondition.RECIPIENT_SOURCE, MessageCondition.DEFAULT, MessageCondition.TEAM);

        List<MessageChannelDef> channels = new ArrayList<>();
        channels.add(new MessageChannelDef(MessageChannel.IN_APP, concat(common, params), List.of()));
        channels.add(new MessageChannelDef(MessageChannel.EMAIL, concat(common, params, sent), batch ? List.of(recipient, job) : List.of(recipient)));
        if (event.broadcastAllowed()) {
            channels.add(new MessageChannelDef(MessageChannel.SLACK, concat(common, params, sent), batch ? List.of(job) : List.of()));
            channels.add(new MessageChannelDef(MessageChannel.MATTERMOST, concat(common, params, sent), batch ? List.of(job) : List.of()));
        }
        channels.add(new MessageChannelDef(MessageChannel.KAKAO, concat(common, params, sent), List.of()));

        String path = event.linkPath() == null ? "/" : event.linkPath().replace("{jobName}", "grade-promotion");
        return new MessageTarget(MessageTargetType.EVENT, event.code(), MessageAudience.OPERATOR, event.area().id(), MessageSeverity.of(event.severity()),
                event.nameKey(), event.descriptionKey(), false, channels, new InAppText(event.titleKey(), event.bodyKey(), null, argNames), path);
    }

    private static List<MessageTarget> memberEvents() {
        MessageCondition grouped = MessageCondition.fixed(MessageCondition.GROUPED, MessageCondition.SINGLE, MessageCondition.GROUPED_VALUE);
        MessageCondition postHide = MessageCondition.fixed(MessageCondition.HIDE_REASON, MessageCondition.REPORTS, MessageCondition.RIGHTS, MessageCondition.STAFF);
        List<MessageTarget> out = new ArrayList<>();
        out.add(member(MemberEvent.COMMENT, List.of(MessageVariable.of("actorName", "commentActor"), MessageVariable.of("postTitle", "postTitle"),
                        MessageVariable.of("excerpt", "commentExcerpt"), MessageVariable.of("otherCount", "otherCount")),
                new InAppText("member.notification.COMMENT.title", null, "{{excerpt}}", List.of("actorName")), "/boards/free/123", List.of(grouped)));
        out.add(member(MemberEvent.REPLY, List.of(MessageVariable.of("actorName", "replyActor"), MessageVariable.of("excerpt", "replyExcerpt")),
                new InAppText("member.notification.REPLY.title", null, "{{excerpt}}", List.of("actorName")), "/boards/free/123#c-456", List.of()));
        out.add(member(MemberEvent.POINTS_REVOKED, List.of(MessageVariable.of("amount", "revokedAmount"), MessageVariable.of("reason", "revokeReason")),
                new InAppText("member.notification.POINTS_REVOKED.title", null, "{{reason}}", List.of("amount")), "/me/points", List.of()));
        out.add(member(MemberEvent.POST_HIDDEN, List.of(MessageVariable.of("postTitle", "hiddenPostTitle"), MessageVariable.of("reason", "staffHideReason")),
                new InAppText("member.notification.POST_HIDDEN.title", null, "{{postTitle}}", List.of()), "/me/posts", List.of(postHide)));
        out.add(member(MemberEvent.COMMENT_HIDDEN, List.of(MessageVariable.of("excerpt", "hiddenCommentExcerpt"), MessageVariable.of("reason", "staffHideReason")),
                new InAppText("member.notification.COMMENT_HIDDEN.title", null, "{{excerpt}}", List.of()), "/me/comments", List.of(postHide)));
        out.add(member(MemberEvent.DM, List.of(MessageVariable.of("actorName", "dmSender")),
                new InAppText("member.notification.DM.title", null, null, List.of("actorName")), "/messages/123", List.of()));
        out.add(member(MemberEvent.NICKNAME_IMAGE_REVIEWED, List.of(MessageVariable.of("result", "nicknameImageResult"), MessageVariable.of("reason", "nicknameImageReason")),
                new InAppText("member.notification.NICKNAME_IMAGE_REVIEWED.title", null, "{{reason}}", List.of("result")), "/settings/nickname-image", List.of()));
        out.add(member(MemberEvent.AVATAR_UPLOAD_REVIEWED, List.of(MessageVariable.of("result", "avatarUploadResult"), MessageVariable.of("reason", "avatarUploadReason")),
                new InAppText("member.notification.AVATAR_UPLOAD_REVIEWED.title", null, "{{reason}}", List.of("result")), "/settings/avatar-upload", List.of()));
        out.add(member(MemberEvent.OPINION_PIN_REQUESTED, List.of(MessageVariable.of("actorName", "pinRequester"), MessageVariable.of("postTitle", "postTitle"),
                        MessageVariable.of("excerpt", "opinionExcerpt")),
                new InAppText("member.notification.OPINION_PIN_REQUESTED.title", null, "{{excerpt}}", List.of("actorName")), "/posts/123", List.of()));
        out.add(member(MemberEvent.OPINION_PIN_REVIEWED, List.of(MessageVariable.of("result", "pinRequestResult"), MessageVariable.of("postTitle", "postTitle"),
                        MessageVariable.of("reason", "pinRejectReason")),
                new InAppText("member.notification.OPINION_PIN_REVIEWED.title", null, "{{reason}}", List.of("result")), "/posts/123", List.of()));
        out.add(member(MemberEvent.POST_REMOVED, List.of(MessageVariable.of("postTitle", "removedPostTitle"), MessageVariable.of("reason", "removeReason")),
                new InAppText("member.notification.POST_REMOVED.title", null, "{{reason}}", List.of("postTitle")), "/me/posts", List.of()));
        // 관리자 신고 관리(docs/features/report-admin-contract.md) — 운영자가 내 댓글을 지움 · 내 신고의 처리 결과
        out.add(member(MemberEvent.COMMENT_REMOVED, List.of(MessageVariable.of("excerpt", "removedCommentExcerpt"), MessageVariable.of("reason", "removeReason")),
                new InAppText("member.notification.COMMENT_REMOVED.title", null, "{{reason}}", List.of("excerpt")), "/posts/123", List.of()));
        out.add(member(MemberEvent.REPORT_RESULT, List.of(MessageVariable.of("result", "reportResult"), MessageVariable.of("target", "reportedContent")),
                new InAppText("member.notification.REPORT_RESULT.title", null, "{{target}}", List.of("result")), "/posts/123",
                List.of(MessageCondition.fixed(MessageCondition.REPORT_RESULT, MessageCondition.ACTIONED, MessageCondition.NO_VIOLATION))));
        out.add(member(MemberEvent.FEATURE_RESTRICTED, List.of(MessageVariable.of("restriction", "restrictionFeature"), MessageVariable.of("until", "restrictionUntil"),
                MessageVariable.of("reason", "restrictionReason")),
                new InAppText("member.notification.FEATURE_RESTRICTED.title", null, "{{reason}}", List.of("restriction", "until")), "/me/notifications", List.of()));
        // 포인트 소멸 예정(소멸 예정 알림 배치 — commerce.md 14) — 알림 기간 안 소멸 예정 합 · 가장 가까운 소멸일 · 일수
        out.add(member(MemberEvent.POINTS_EXPIRING, List.of(MessageVariable.of("amount", "expiringAmount"), MessageVariable.of("date", "expiringDate"),
                        MessageVariable.of("days", "expiringDays")),
                new InAppText("member.notification.POINTS_EXPIRING.title", "member.notification.POINTS_EXPIRING.body", null, List.of("amount", "date", "days")),
                "/me/points", List.of()));
        // 포인트 상점 환불 신청 결과(정지 중 신청 — V87) — 수락: 품목 이름 · 돌려준 포인트 / 거절: 품목 이름 · 사유
        out.add(member(MemberEvent.POINT_SHOP_REFUND_APPROVED, List.of(MessageVariable.of("itemName", "refundItemName"), MessageVariable.of("amount", "refundAmount")),
                new InAppText("member.notification.POINT_SHOP_REFUND_APPROVED.title", "member.notification.POINT_SHOP_REFUND_APPROVED.body", null, List.of("itemName", "amount")),
                "/me/items", List.of()));
        out.add(member(MemberEvent.POINT_SHOP_REFUND_REJECTED, List.of(MessageVariable.of("itemName", "refundItemName"), MessageVariable.of("reason", "refundRejectReason")),
                new InAppText("member.notification.POINT_SHOP_REFUND_REJECTED.title", null, "{{reason}}", List.of("itemName")), "/me/items", List.of()));
        // 공동구매(커머스 2b-4) — 공구 제목 · 종류별 한 줄(주문 확인·관심 알림·환불 완료 등 — 번들 member.notification.GROUP_BUY.kind.*)
        out.add(member(MemberEvent.GROUP_BUY, List.of(MessageVariable.of("groupBuyTitle", "groupBuyTitle"), MessageVariable.of("detail", "groupBuyDetail")),
                new InAppText("member.notification.GROUP_BUY.title", "member.notification.GROUP_BUY.body", null, List.of("groupBuyTitle", "detail")), "/me/orders",
                List.of()));
        // 사업자 신원(V111 — business-contract) — 상호 · 종류별 한 줄(접수·승인·반려·정지·해제·재심사 — 번들 member.notification.BUSINESS.kind.*)
        out.add(member(MemberEvent.BUSINESS, List.of(MessageVariable.of("companyName", "businessCompanyName"), MessageVariable.of("detail", "businessDetail")),
                new InAppText("member.notification.BUSINESS.title", "member.notification.BUSINESS.body", null, List.of("companyName", "detail")), "/business",
                List.of()));
        // 사업자 신청 건(V112 — biz-application-contract) — 신청 건 제목 · 종류별 한 줄(접수·승인·결제·기한·시작·종료·환불 — 번들 member.notification.BIZ_APPLICATION.kind.*)
        out.add(member(MemberEvent.BIZ_APPLICATION, List.of(MessageVariable.of("bizTitle", "bizApplicationTitle"), MessageVariable.of("detail", "bizApplicationDetail")),
                new InAppText("member.notification.BIZ_APPLICATION.title", "member.notification.BIZ_APPLICATION.body", null, List.of("bizTitle", "detail")),
                "/business/applications/123", List.of()));
        // 회원 핫딜(V122 — hotdeal-contract 규칙 9) — 글 제목(+운영진 종료 사유). 누르면 그 글
        for (MemberEvent deal : List.of(MemberEvent.DEAL_FLAGGED, MemberEvent.DEAL_AUTO_ENDED, MemberEvent.DEAL_EXPIRED, MemberEvent.DEAL_REOPENED_FIX_ENDS)) {
            out.add(member(deal, List.of(MessageVariable.of("postTitle", "postTitle")),
                    new InAppText("member.notification." + deal.code() + ".title", "member.notification." + deal.code() + ".body", null, List.of("postTitle")),
                    "/posts/123", List.of()));
        }
        out.add(member(MemberEvent.DEAL_MANAGER_ENDED, List.of(MessageVariable.of("postTitle", "postTitle"), MessageVariable.of("reason", "dealEndReason")),
                new InAppText("member.notification.DEAL_MANAGER_ENDED.title", null, "{{reason}}", List.of("postTitle")), "/posts/123", List.of()));
        // 사이트 제재(V136 — member-sanction-contract 정책 8) — 제재 이름(+끝 · 사유) · 풀림 · 이의제기 답변(결과 · 답변). 누르면 내 제재
        out.add(member(MemberEvent.SANCTION_ISSUED, List.of(MessageVariable.of("sanction", "sanctionKind"), MessageVariable.of("until", "sanctionUntil"),
                        MessageVariable.of("reason", "sanctionReason")),
                new InAppText("member.notification.SANCTION_ISSUED.title", null, "{{reason}}", List.of("sanction", "until")), "/sanction", List.of()));
        out.add(member(MemberEvent.SANCTION_LIFTED, List.of(MessageVariable.of("sanction", "sanctionKind")),
                new InAppText("member.notification.SANCTION_LIFTED.title", "member.notification.SANCTION_LIFTED.body", null, List.of("sanction")), "/sanction",
                List.of()));
        out.add(member(MemberEvent.APPEAL_ANSWERED, List.of(MessageVariable.of("sanction", "sanctionKind"), MessageVariable.of("result", "appealResult"),
                        MessageVariable.of("answer", "appealAnswer")),
                new InAppText("member.notification.APPEAL_ANSWERED.title", null, "{{answer}}", List.of("sanction", "result")), "/sanction", List.of()));
        // 게시판 제재(V137 — board-sanction-contract 결정 6) — 게시판 이름 · 단계(+끝) · 사유 한 줄. 처리자는 없다(결정 7). 누르면 내 제재
        out.add(member(MemberEvent.BOARD_SANCTION_ISSUED, List.of(MessageVariable.of("board", "sanctionBoard"), MessageVariable.of("sanction", "boardSanctionKind"),
                        MessageVariable.of("until", "sanctionUntil"), MessageVariable.of("reason", "boardSanctionReason")),
                new InAppText("member.notification.BOARD_SANCTION_ISSUED.title", null, "{{reason}}", List.of("board", "sanction", "until")), "/sanction",
                List.of()));
        // 로보티콘 팩 처리(V142 — emoticon-contract S1) — 팩 이름 · 종류별 한 줄(승인·반려·새 판 승인·반려·판매 중단·다시 판매 — 번들 member.notification.EMOTICON_PACK.kind.*)
        out.add(member(MemberEvent.EMOTICON_PACK, List.of(MessageVariable.of("packName", "emoticonPackName"), MessageVariable.of("detail", "emoticonPackDetail")),
                new InAppText("member.notification.EMOTICON_PACK.title", "member.notification.EMOTICON_PACK.body", null, List.of("packName", "detail")),
                "/robotikon/studio/123", List.of()));
        // 로보티콘 유료 팩 구매(V146 — emoticon-contract 후속 결정 2) — 팩 이름 · 종류별 한 줄(구매 완료·자동 취소·셀프 환불 접수·예외 환불 — 번들 member.notification.EMOTICON_PURCHASE.kind.*)
        out.add(member(MemberEvent.EMOTICON_PURCHASE, List.of(MessageVariable.of("packName", "emoticonPurchasePackName"),
                        MessageVariable.of("detail", "emoticonPurchaseDetail")),
                new InAppText("member.notification.EMOTICON_PURCHASE.title", "member.notification.EMOTICON_PURCHASE.body", null, List.of("packName", "detail")),
                "/me/robotikon", List.of()));
        // 보상 이벤트(V163 — event-admin-contract 「알림·감사」) — 지급: 이벤트 이름 · 보상 요약 / 회수: 이벤트 이름 · 사유
        out.add(member(MemberEvent.REWARD_EVENT_GRANTED, List.of(MessageVariable.of("eventName", "rewardEventName"), MessageVariable.of("rewards", "rewardEventRewards")),
                new InAppText("member.notification.REWARD_EVENT_GRANTED.title", "member.notification.REWARD_EVENT_GRANTED.body", null, List.of("eventName", "rewards")),
                "/me/points", List.of()));
        out.add(member(MemberEvent.REWARD_EVENT_REVOKED, List.of(MessageVariable.of("eventName", "rewardEventName"), MessageVariable.of("reason", "rewardEventRevokeReason")),
                new InAppText("member.notification.REWARD_EVENT_REVOKED.title", null, "{{reason}}", List.of("eventName")), "/me/points", List.of()));
        // 체험단·구매 인증(V241 — trial-group-contract 「구현 결정」 14) — 제목(모집 제목 · 구매 인증은 글 제목) + 본문 한 줄
        out.add(member(MemberEvent.TRIAL_SELECTED, List.of(MessageVariable.of("trialTitle", "trialTitle"), MessageVariable.of("note", "trialNote")),
                new InAppText("member.notification.TRIAL_SELECTED.title", null, "{{note}}", List.of("trialTitle")), "/me/trials", List.of()));
        out.add(member(MemberEvent.TRIAL_NOT_SELECTED, List.of(MessageVariable.of("trialTitle", "trialTitle"), MessageVariable.of("note", "trialNote")),
                new InAppText("member.notification.TRIAL_NOT_SELECTED.title", null, "{{note}}", List.of("trialTitle")), "/me/trials", List.of()));
        out.add(member(MemberEvent.TRIAL_SHIPPED, List.of(MessageVariable.of("trialTitle", "trialTitle"), MessageVariable.of("note", "trialNote")),
                new InAppText("member.notification.TRIAL_SHIPPED.title", null, "{{note}}", List.of("trialTitle")), "/me/trials", List.of()));
        out.add(member(MemberEvent.TRIAL_REVIEW_DUE, List.of(MessageVariable.of("trialTitle", "trialTitle"), MessageVariable.of("note", "trialNote")),
                new InAppText("member.notification.TRIAL_REVIEW_DUE.title", null, "{{note}}", List.of("trialTitle")), "/me/trials", List.of()));
        out.add(member(MemberEvent.TRIAL_RETURN_DUE, List.of(MessageVariable.of("trialTitle", "trialTitle"), MessageVariable.of("note", "trialNote")),
                new InAppText("member.notification.TRIAL_RETURN_DUE.title", null, "{{note}}", List.of("trialTitle")), "/me/trials", List.of()));
        out.add(member(MemberEvent.TRIAL_UNRETURNED, List.of(MessageVariable.of("trialTitle", "trialTitle"), MessageVariable.of("note", "trialNote")),
                new InAppText("member.notification.TRIAL_UNRETURNED.title", null, "{{note}}", List.of("trialTitle")), "/me/trials", List.of()));
        out.add(member(MemberEvent.TRIAL_DAMAGE_REPORTED, List.of(MessageVariable.of("trialTitle", "trialTitle"), MessageVariable.of("note", "trialNote")),
                new InAppText("member.notification.TRIAL_DAMAGE_REPORTED.title", null, "{{note}}", List.of("trialTitle")), "/me/trials", List.of()));
        out.add(member(MemberEvent.TRIAL_DAMAGE_DECIDED, List.of(MessageVariable.of("trialTitle", "trialTitle"), MessageVariable.of("note", "trialNote")),
                new InAppText("member.notification.TRIAL_DAMAGE_DECIDED.title", null, "{{note}}", List.of("trialTitle")), "/me/trials", List.of()));
        out.add(member(MemberEvent.TRIAL_CANCELLED_BY_OPERATOR, List.of(MessageVariable.of("trialTitle", "trialTitle"), MessageVariable.of("note", "trialNote")),
                new InAppText("member.notification.TRIAL_CANCELLED_BY_OPERATOR.title", null, "{{note}}", List.of("trialTitle")), "/me/trials", List.of()));
        out.add(member(MemberEvent.TRIAL_STOCK_SHORT, List.of(MessageVariable.of("trialTitle", "trialTitle"), MessageVariable.of("note", "trialNote")),
                new InAppText("member.notification.TRIAL_STOCK_SHORT.title", null, "{{note}}", List.of("trialTitle")), "/business/trials", List.of()));
        out.add(member(MemberEvent.PURCHASE_PROOF_APPROVED, List.of(MessageVariable.of("postTitle", "postTitle"), MessageVariable.of("note", "trialNote")),
                new InAppText("member.notification.PURCHASE_PROOF_APPROVED.title", null, "{{note}}", List.of("postTitle")), "/boards/appliance/123", List.of()));
        out.add(member(MemberEvent.PURCHASE_PROOF_REJECTED, List.of(MessageVariable.of("postTitle", "postTitle"), MessageVariable.of("note", "trialNote")),
                new InAppText("member.notification.PURCHASE_PROOF_REJECTED.title", null, "{{note}}", List.of("postTitle")), "/boards/appliance/123", List.of()));
        // 개척자(V342 — pioneer-history-contract) — 제목: 게시판 이름(강조 끝은 글 제목) · 자리, 박탈은 본문에 사유
        out.add(member(MemberEvent.PIONEER_CONFIRMED, List.of(MessageVariable.of("pioneerName", "pioneerName"), MessageVariable.of("pioneerRank", "pioneerRank")),
                new InAppText("member.notification.PIONEER_CONFIRMED.title", null, null, List.of("pioneerName", "pioneerRank")), "/boards/free", List.of()));
        out.add(member(MemberEvent.PIONEER_INHERITED, List.of(MessageVariable.of("pioneerName", "pioneerName"), MessageVariable.of("pioneerRank", "pioneerRank")),
                new InAppText("member.notification.PIONEER_INHERITED.title", null, null, List.of("pioneerName", "pioneerRank")), "/boards/free", List.of()));
        out.add(member(MemberEvent.PIONEER_DISQUALIFIED, List.of(MessageVariable.of("pioneerName", "pioneerName"), MessageVariable.of("note", "pioneerNote")),
                new InAppText("member.notification.PIONEER_DISQUALIFIED.title", null, "{{note}}", List.of("pioneerName")), "/me/titles", List.of()));
        out.add(member(MemberEvent.PIONEER_HIGHLIGHT_ENDED, List.of(MessageVariable.of("pioneerName", "pioneerName")),
                new InAppText("member.notification.PIONEER_HIGHLIGHT_ENDED.title", null, null, List.of("pioneerName")), "/posts/123", List.of()));
        // 칭호를 받음(V240 — member-title-contract) — 제목만(표시 이름 · 단계). 누르면 내 칭호
        out.add(member(MemberEvent.TITLE_GRANTED, List.of(MessageVariable.of("titleName", "titleName"), MessageVariable.of("titleTier", "titleTier")),
                new InAppText("member.notification.TITLE_GRANTED.title", null, null, List.of("titleName", "titleTier")), "/me/titles", List.of()));
        // 내 글의 처리 상태가 바뀜(V166 — 운영 게시판) — 제목은 게시판 이름 · 새 상태, 본문은 글 제목 + 메모 한 줄(V168 — 메모가 없으면 빈 글자). 누르면 그 글
        out.add(member(MemberEvent.POST_STATUS_CHANGED, List.of(MessageVariable.of("boardName", "statusBoardName"), MessageVariable.of("status", "postProcessStatus"),
                        MessageVariable.of("postTitle", "postTitle"), MessageVariable.of("statusNote", "postProcessStatusNote")),
                new InAppText("member.notification.POST_STATUS_CHANGED.title", null, "{{postTitle}} {{statusNote}}", List.of("boardName", "status")), "/posts/123",
                List.of()));
        // 소모임(V90 — group-contract 1단계) — 소모임 이름(+반려·거절·비활성 사유, 가입 신청한 회원)
        out.add(groupEvent(MemberEvent.GROUP_APPROVED, null, "/groups/123"));
        out.add(groupEvent(MemberEvent.GROUP_REJECTED, "groupRejectReason", "/groups/me"));
        out.add(member(MemberEvent.GROUP_JOIN_REQUEST, List.of(MessageVariable.of("groupName", "groupName"), MessageVariable.of("actorName", "groupApplicant")),
                new InAppText("member.notification.GROUP_JOIN_REQUEST.title", null, null, List.of("groupName", "actorName")), "/groups/123/manage/applications",
                List.of()));
        out.add(groupEvent(MemberEvent.GROUP_JOIN_APPROVED, null, "/groups/123"));
        out.add(groupEvent(MemberEvent.GROUP_JOIN_REJECTED, "groupJoinRejectReason", "/groups/me"));
        out.add(groupEvent(MemberEvent.GROUP_KICKED, null, "/groups"));
        out.add(groupEvent(MemberEvent.GROUP_DISSOLVED, null, "/groups"));
        out.add(groupEvent(MemberEvent.GROUP_LEADER_TRANSFERRED, null, "/groups/123"));
        out.add(groupEvent(MemberEvent.GROUP_DEACTIVATED, "groupDeactivateReason", "/groups/123"));
        out.add(groupEvent(MemberEvent.GROUP_REACTIVATED, null, "/groups/123"));
        out.add(groupEvent(MemberEvent.GROUP_CREATED_BY_OPERATOR, null, "/groups/123"));
        // 소모임 글 비공개 되돌림(V91 — group-contract 2단계) — 소모임 이름 · 처리자(「모임장이」·「매니저가」) · 글 제목. 누르면 그 글
        out.add(member(MemberEvent.GROUP_POST_UNPUBLISHED, List.of(MessageVariable.of("groupName", "groupName"), MessageVariable.of("actorRole", "groupActorRole"),
                        MessageVariable.of("postTitle", "groupPostTitle")),
                new InAppText("member.notification.GROUP_POST_UNPUBLISHED.title", null, "{{postTitle}}", List.of("groupName", "actorRole")), "/posts/123",
                List.of()));
        // 소모임 매니저(V92 — group-contract 3단계) — 임명·맡은 일 바뀜은 본문이 맡은 일, 사퇴·매니저 강퇴는 일으킨 매니저(+내보낸 멤버)
        for (MemberEvent event : List.of(MemberEvent.GROUP_MANAGER_APPOINTED, MemberEvent.GROUP_MANAGER_PERMISSIONS_CHANGED)) {
            out.add(member(event, List.of(MessageVariable.of("groupName", "groupName"), MessageVariable.of("permissions", "groupManagerTasks")),
                    new InAppText("member.notification." + event.code() + ".title", null, "{{permissions}}", List.of("groupName")), "/groups/123/manage", List.of()));
        }
        out.add(groupEvent(MemberEvent.GROUP_MANAGER_REMOVED, null, "/groups/123"));
        out.add(member(MemberEvent.GROUP_MANAGER_RESIGNED, List.of(MessageVariable.of("groupName", "groupName"), MessageVariable.of("actorName", "groupManagerName")),
                new InAppText("member.notification.GROUP_MANAGER_RESIGNED.title", null, null, List.of("groupName", "actorName")), "/groups/123/manage/members",
                List.of()));
        out.add(member(MemberEvent.GROUP_KICKED_BY_MANAGER, List.of(MessageVariable.of("groupName", "groupName"), MessageVariable.of("actorName", "groupManagerName"),
                        MessageVariable.of("targetName", "groupKickedMember")),
                new InAppText("member.notification.GROUP_KICKED_BY_MANAGER.title", null, null, List.of("groupName", "actorName", "targetName")),
                "/groups/123/manage/members", List.of()));
        // 소모임 일정(V93 — group-contract 4단계) — 제목은 소모임 이름 + 한 일(「새 일정이 등록됐어요」·「일정이 수정됐어요」·「일정이 취소됐어요」), 본문은 일정 제목(+취소 사유)
        out.add(member(MemberEvent.GROUP_EVENT, List.of(MessageVariable.of("groupName", "groupName"), MessageVariable.of("eventAction", "groupEventAction"),
                        MessageVariable.of("eventTitle", "groupEventTitle"), MessageVariable.of("reason", "groupEventCancelReason")),
                new InAppText("member.notification.GROUP_EVENT.title", null, "{{eventTitle}}", List.of("groupName", "eventAction")), "/groups/123/events/456",
                List.of()));
        // 소모임 공개 범위·공개 요청(V94 — group-contract 5단계) — 제목은 소모임 이름 + 한 사람(요청한 작성자 · 「모임장이」·「매니저가」), 본문은 글 제목(+거절 사유)
        out.add(member(MemberEvent.GROUP_PUBLISH_REQUESTED, List.of(MessageVariable.of("groupName", "groupName"), MessageVariable.of("actorName", "groupPublishRequester"),
                        MessageVariable.of("postTitle", "groupPublishPostTitle")),
                new InAppText("member.notification.GROUP_PUBLISH_REQUESTED.title", null, "{{postTitle}}", List.of("groupName", "actorName")),
                "/groups/123/manage/publish-requests", List.of()));
        for (MemberEvent event : List.of(MemberEvent.GROUP_PUBLISH_APPROVED, MemberEvent.GROUP_PUBLISH_REJECTED, MemberEvent.GROUP_POST_PUBLISHED,
                MemberEvent.GROUP_POST_MEMBERS_ONLY, MemberEvent.GROUP_POST_RELEASED)) {
            List<MessageVariable> params = event == MemberEvent.GROUP_PUBLISH_REJECTED
                    ? List.of(MessageVariable.of("groupName", "groupName"), MessageVariable.of("actorRole", "groupPublishActorRole"),
                    MessageVariable.of("postTitle", "groupPublishPostTitle"), MessageVariable.of("reason", "groupPublishRejectReason"))
                    : List.of(MessageVariable.of("groupName", "groupName"), MessageVariable.of("actorRole", "groupPublishActorRole"),
                    MessageVariable.of("postTitle", "groupPublishPostTitle"));
            out.add(member(event, params, new InAppText("member.notification." + event.code() + ".title", null, "{{postTitle}}", List.of("groupName", "actorRole")),
                    "/posts/123", List.of()));
        }
        out.add(member(MemberEvent.GROUP_VISIBILITY_CHANGED, List.of(MessageVariable.of("groupName", "groupName"), MessageVariable.of("visibility", "groupVisibilityTo")),
                new InAppText("member.notification.GROUP_VISIBILITY_CHANGED.title", null, null, List.of("groupName", "visibility")), "/groups/123", List.of()));
        return out;
    }

    /** 소모임 회원 이벤트 — 제목은 소모임 이름, 사유가 있는 이벤트는 본문이 사유({@code reasonId} = 사유 변수의 설명·견본 키) */
    private static MessageTarget groupEvent(MemberEvent event, String reasonId, String path) {
        List<MessageVariable> params = reasonId == null ? List.of(MessageVariable.of("groupName", "groupName"))
                : List.of(MessageVariable.of("groupName", "groupName"), MessageVariable.of("reason", reasonId));
        return member(event, params, new InAppText("member.notification." + event.code() + ".title", null, reasonId == null ? null : "{{reason}}",
                List.of("groupName")), path, List.of());
    }

    private static MessageTarget member(MemberEvent event, List<MessageVariable> params, InAppText inApp, String path, List<MessageCondition> conditions) {
        if (!event.featureReady()) {
            throw new IllegalStateException("준비 중인 회원 이벤트는 문구 대상이 아니다: " + event);
        }
        List<MessageVariable> common = commonVariables(MessageAudience.MEMBER);
        List<MessageVariable> sent = sentVariables("linkSite");
        List<MessageChannelDef> channels = List.of(
                new MessageChannelDef(MessageChannel.IN_APP, concat(common, params), conditions),
                new MessageChannelDef(MessageChannel.EMAIL, concat(common, params, sent), conditions),
                new MessageChannelDef(MessageChannel.KAKAO, concat(common, params, sent), List.of()));
        return new MessageTarget(MessageTargetType.EVENT, event.code(), MessageAudience.MEMBER, event.area().id(), null, event.nameKey(), event.descriptionKey(), false,
                channels, inApp, path);
    }

    private static List<MessageTarget> requiredMails() {
        List<MessageTarget> out = new ArrayList<>();
        out.add(required(RequiredMail.MEMBER_EMAIL_VERIFY, List.of(MessageVariable.of("nickname", "nickname"), MessageVariable.requiredLink("verifyLink", "verifyLink"),
                MessageVariable.of("validHours", "verifyValidHours")), List.of(MessageCondition.fixed(MessageCondition.SIGNUP_METHOD, MessageCondition.EMAIL,
                MessageCondition.SOCIAL))));
        out.add(required(RequiredMail.OPERATOR_INVITE, List.of(MessageVariable.requiredLink("inviteLink", "inviteLink"), MessageVariable.of("validHours", "inviteValidHours")),
                List.of(MessageCondition.dynamic(MessageCondition.INVITE_ROLE, MessageCondition.Source.OPERATOR_ROLES))));
        out.add(required(RequiredMail.OPERATOR_CREDENTIALS, List.of(MessageVariable.of("operatorName", "credentialOperatorName"),
                MessageVariable.required("temporaryPassword", "temporaryPassword")), List.of()));
        out.add(required(RequiredMail.OPERATOR_RESET_CODE, List.of(MessageVariable.required("code", "resetCode"), MessageVariable.of("validMinutes", "resetValidMinutes")),
                List.of()));
        out.add(required(RequiredMail.MAIL_TEST, List.of(), List.of()));
        out.add(required(RequiredMail.MEMBER_PASSWORD_RESET, List.of(MessageVariable.of("nickname", "nickname"), MessageVariable.requiredLink("resetLink", "memberResetLink"),
                MessageVariable.of("validMinutes", "memberResetValidMinutes")), List.of()));
        out.add(required(RequiredMail.MEMBER_PASSWORD_SOCIAL, List.of(MessageVariable.of("nickname", "nickname"), MessageVariable.of("providerName", "socialProviderName"),
                MessageVariable.requiredLink("socialLink", "socialLoginLink")), List.of()));
        out.add(required(RequiredMail.MEMBER_EMAIL_CHANGE, List.of(MessageVariable.of("nickname", "nickname"), MessageVariable.requiredLink("changeLink", "emailChangeLink"),
                MessageVariable.of("validHours", "emailChangeValidHours")), List.of()));
        out.add(required(RequiredMail.MEMBER_EMAIL_CHANGE_NOTICE, List.of(MessageVariable.of("nickname", "nickname"), MessageVariable.of("newEmail", "maskedNewEmail")),
                List.of()));
        // 공동구매(커머스 2b-4) — 주문 확인은 계약 내용 통지(결정 57: 판매 조건·발송 예정일·청약철회 제한·사업자 정보 — 고정 안내는 기본 문구에)
        out.add(required(RequiredMail.GROUP_BUY_ORDER_CONFIRMED, List.of(MessageVariable.of("orderNo", "groupBuyOrderNo"),
                MessageVariable.of("groupBuyTitle", "groupBuyTitle"), MessageVariable.of("items", "groupBuyOrderItems"), MessageVariable.of("amount", "groupBuyOrderAmount"),
                MessageVariable.of("shippingFee", "groupBuyShippingFee"), MessageVariable.of("saleTerms", "groupBuySaleTerms"), MessageVariable.of("shipPlan", "groupBuyShipPlan"),
                MessageVariable.of("withdrawal", "groupBuyWithdrawal"), MessageVariable.of("seller", "groupBuySeller"),
                MessageVariable.requiredLink("orderLink", "groupBuyOrderLink")), List.of()));
        out.add(required(RequiredMail.GROUP_BUY_REFUND_COMPLETED, List.of(MessageVariable.of("orderNo", "groupBuyOrderNo"),
                MessageVariable.of("groupBuyTitle", "groupBuyTitle"), MessageVariable.of("amount", "groupBuyRefundAmount"), MessageVariable.of("refundMethod", "groupBuyRefundMethod"),
                MessageVariable.requiredLink("orderLink", "groupBuyOrderLink")), List.of()));
        out.add(required(RequiredMail.GROUP_BUY_ORDER_NOTICE, List.of(MessageVariable.of("orderNo", "groupBuyOrderNo"),
                MessageVariable.of("groupBuyTitle", "groupBuyTitle"), MessageVariable.of("detail", "groupBuyDetail"),
                MessageVariable.requiredLink("orderLink", "groupBuyOrderLink")), List.of()));
        // 회원 탈퇴(member-withdrawal-contract) — 완료 안내(익명화 전 주소로, 변수에 이메일 없음) · 진행 상태(신청 10일 뒤에도 남은 일이 있을 때)
        out.add(required(RequiredMail.MEMBER_WITHDRAWAL_COMPLETED, List.of(MessageVariable.of("nickname", "nickname"), MessageVariable.of("retentionYears", "withdrawalRetentionYears"),
                MessageVariable.of("contactNotice", "withdrawalContactNotice"), MessageVariable.of("rejoinDate", "withdrawalRejoinDate"),
                MessageVariable.of("supportEmail", "withdrawalSupportEmail")), List.of()));
        out.add(required(RequiredMail.MEMBER_WITHDRAWAL_PROGRESS, List.of(MessageVariable.of("nickname", "nickname"), MessageVariable.of("pendingSummary", "withdrawalPendingSummary"),
                MessageVariable.of("expectedDate", "withdrawalExpectedDate"), MessageVariable.of("supportEmail", "withdrawalSupportEmail")), List.of()));
        // 약관 변경(terms-operator-contract) — 불리한 변경으로 게시한 문서의 이름·시행일·변경 요지·보기 링크
        out.add(required(RequiredMail.MEMBER_TERMS_CHANGE, List.of(MessageVariable.of("termsName", "termsChangeName"),
                MessageVariable.of("effectiveDate", "termsChangeEffectiveDate"), MessageVariable.of("changeNote", "termsChangeNote"),
                MessageVariable.requiredLink("termsLink", "termsChangeLink")), List.of()));
        // 운영자 회원 계정 새로 만들기(operator-member-account-contract 「새 계정 만들기」) — 비밀번호 정하기 링크(정하면 이메일 인증도 끝난다)
        out.add(required(RequiredMail.MEMBER_PASSWORD_SETUP, List.of(MessageVariable.of("nickname", "nickname"), MessageVariable.requiredLink("setupLink", "memberSetupLink"),
                MessageVariable.of("validHours", "memberSetupValidHours")), List.of()));
        return out;
    }

    private static MessageTarget required(RequiredMail mail, List<MessageVariable> variables, List<MessageCondition> conditions) {
        List<MessageChannelDef> channels = List.of(new MessageChannelDef(MessageChannel.EMAIL, concat(commonVariables(mail.audience()), variables), conditions));
        return new MessageTarget(MessageTargetType.REQUIRED_MAIL, mail.code(), mail.audience(), null, null, mail.nameKey(), mail.descriptionKey(), mail.security(),
                channels, null, null);
    }

    /** 이메일 · Slack · Mattermost · 카카오톡이 같이 쓰는 「앱 알림 문구로 만든 글」 변수 */
    private static List<MessageVariable> sentVariables(String linkId) {
        return List.of(new MessageVariable(MessageVariable.TITLE, "title", false, false, Sample.IN_APP_TITLE),
                new MessageVariable(MessageVariable.BODY, "body", false, false, Sample.IN_APP_BODY),
                new MessageVariable(MessageVariable.LINK, linkId, false, true, Sample.LINK),
                MessageVariable.of(MessageVariable.OCCURRED_AT, "occurredAt"));
    }

    @SafeVarargs
    private static List<MessageVariable> concat(List<MessageVariable>... lists) {
        List<MessageVariable> out = new ArrayList<>();
        for (List<MessageVariable> list : lists) {
            out.addAll(list);
        }
        return List.copyOf(out);
    }
}
