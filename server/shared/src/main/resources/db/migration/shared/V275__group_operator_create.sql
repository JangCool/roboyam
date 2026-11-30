-- 운영자 직접 개설 · 회원 개설 신청 끄기(docs/features/group-contract.md 「운영자 직접 개설 · 회원 개설 신청 끄기」, 2026-11-30)
--
-- · group_settings.member_requests_enabled: 회원 개설 신청 받기(개설 규칙 구획, NULL = 켜짐). 끄면 공개 사이트 POST /api/groups 가 403 GROUP_REQUESTS_CLOSED.
--   이미 들어온 승인 대기 신청은 그대로 승인·반려할 수 있고, 운영자 직접 개설(POST /api/admin/groups)은 늘 된다.
-- · group_settings.closed_message: 막혔을 때 공개 사이트에 보일 운영자 안내(0~200자, NULL·빈 값 = 화면 기본 문구).
-- · 회원 알림 종류 GROUP_CREATED_BY_OPERATOR: 운영자가 소모임을 만들고 그 회원을 모임장으로 세웠다.
ALTER TABLE group_settings ADD COLUMN member_requests_enabled boolean;
ALTER TABLE group_settings ADD COLUMN closed_message varchar(200);

-- 회원 알림 종류: V243 목록 ∪ GROUP_CREATED_BY_OPERATOR
-- ⚠ 합칠 때 합집합 확인 — 다른 세션도 이 CHECK 를 다시 만들 수 있다(나중에 적용되는 쪽이 모든 종류를 담아야 한다).
ALTER TABLE member_notifications DROP CONSTRAINT ck_member_notifications_type;
ALTER TABLE member_notifications ADD CONSTRAINT ck_member_notifications_type
    CHECK (type IN ('COMMENT', 'REPLY', 'POINTS_REVOKED', 'POST_HIDDEN', 'COMMENT_HIDDEN', 'DM', 'NICKNAME_IMAGE_REVIEWED', 'OPINION_PIN_REQUESTED',
                    'OPINION_PIN_REVIEWED', 'POST_REMOVED', 'COMMENT_REMOVED', 'REPORT_RESULT', 'FEATURE_RESTRICTED', 'POINTS_EXPIRING',
                    'POINT_SHOP_REFUND_APPROVED', 'POINT_SHOP_REFUND_REJECTED',
                    'GROUP_APPROVED', 'GROUP_REJECTED', 'GROUP_JOIN_REQUEST', 'GROUP_JOIN_APPROVED', 'GROUP_JOIN_REJECTED', 'GROUP_KICKED',
                    'GROUP_DISSOLVED', 'GROUP_LEADER_TRANSFERRED', 'GROUP_DEACTIVATED', 'GROUP_REACTIVATED',
                    'GROUP_POST_UNPUBLISHED',
                    'GROUP_MANAGER_APPOINTED', 'GROUP_MANAGER_PERMISSIONS_CHANGED', 'GROUP_MANAGER_REMOVED', 'GROUP_MANAGER_RESIGNED',
                    'GROUP_KICKED_BY_MANAGER',
                    'GROUP_EVENT',
                    'GROUP_PUBLISH_REQUESTED', 'GROUP_PUBLISH_APPROVED', 'GROUP_PUBLISH_REJECTED', 'GROUP_POST_PUBLISHED', 'GROUP_VISIBILITY_CHANGED',
                    'GROUP_POST_MEMBERS_ONLY', 'GROUP_POST_RELEASED',
                    'GROUP_BUY',
                    'BUSINESS',
                    'BIZ_APPLICATION',
                    'DEAL_FLAGGED', 'DEAL_AUTO_ENDED', 'DEAL_MANAGER_ENDED', 'DEAL_EXPIRED', 'DEAL_REOPENED_FIX_ENDS',
                    'SANCTION_ISSUED', 'SANCTION_LIFTED', 'APPEAL_ANSWERED',
                    'BOARD_SANCTION_ISSUED',
                    'EMOTICON_PACK',
                    'EMOTICON_PURCHASE',
                    'AVATAR_UPLOAD_REVIEWED',
                    'REWARD_EVENT_GRANTED', 'REWARD_EVENT_REVOKED',
                    'POST_STATUS_CHANGED',
                    'TITLE_GRANTED',
                    'TRIAL_SELECTED', 'TRIAL_NOT_SELECTED', 'TRIAL_SHIPPED', 'TRIAL_REVIEW_DUE', 'TRIAL_RETURN_DUE', 'TRIAL_UNRETURNED',
                    'TRIAL_DAMAGE_REPORTED', 'TRIAL_DAMAGE_DECIDED', 'TRIAL_CANCELLED_BY_OPERATOR', 'TRIAL_STOCK_SHORT',
                    'PURCHASE_PROOF_APPROVED', 'PURCHASE_PROOF_REJECTED',
                    'GROUP_CREATED_BY_OPERATOR'));
