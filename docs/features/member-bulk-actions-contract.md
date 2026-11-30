# 회원 일괄 처리 계약 (2026-11-30 — 화면 확정 · 서버 구현 · 실제 API 연결)

- **의도**: 사용자 「회원 관리 행 멀티 전체 선택이나 다중 선택이 안 되는 것 같아. 삭제·회원 정지·제재 이런 거는 한 번에 할 수 있어야지」. 회원 관리 표에서 여러 회원을 골라 제재·정지와 강제 탈퇴(삭제)를 한 번에 한다.
- **작업 자리**: 작업 트리 `.claude/worktrees/member-bulk-actions`, 브랜치 `claude/member-bulk-actions`(develop `cf79e0a3` 에서).

## 화면 (admin-web `/members`)
- 표 맨 앞에 고르기 칸(`sanction.manage` 또는 `member.withdraw` 가 있을 때만). 머리 칸 = 이 쪽 전체. 쪽을 넘겨도 고른 회원은 남고, 새로 검색하면 비운다. 줄을 누르면 지금처럼 상세 서랍(고르기 칸을 누른 것은 서랍을 열지 않는다).
- 고르면 표 위에 「N명 선택」 줄: [제재·정지](`sanction.manage`) · [강제 탈퇴](`member.withdraw`) · [선택 해제]. 한 번에 최대 100명 — 넘으면 단추를 끈다.
- **제재·정지** 대화상자(`MemberBulkSanctionDialog`): 방식 — 각자 다음 단계(기본) · 정지 3일·7일·30일(모두 같은 기간) · 영구 정지(`sanction.ban`). 방식을 고를 때마다 회원별 미리보기(들어갈 제재 · 「단계 건너뜀」 · 건너뛸 까닭). 사유 1~500자(모두에게 같은 사유). 영구 정지가 하나라도 섞이면 「영구 정지 N명」을 그대로 친다.
- **강제 탈퇴** 대화상자(`MemberBulkWithdrawDialog`): 고른 회원 이름 · 사유 종류 · 운영 메모 5~500자 · 「N명 탈퇴」를 그대로 친다. 회원 한 명 강제 탈퇴와 같은 칸.
- **결과** 창(`MemberBulkResultDialog`): 회원별 처리함 · 탈퇴 진행 중(남은 일) · 건너뜀 · 실패와 합계. 닫으면 목록을 다시 받고 고른 것을 비운다.

## 규칙 (2026-11-30 사용자 「확정, 서버 진행」 — 목업 가정 그대로)
1. 회원마다 따로 판정·처리한다. 한 명이 안 돼도 나머지는 진행하고 결과를 회원별로 준다(한 트랜잭션으로 묶지 않는다).
2. 제재는 지금 한 명 제재 규칙 그대로 — 다음 단계보다 낮은 제재는 건너뜀, 높으면 단계 건너뛰기(`sanction.ban` 없으면 건너뜀), 정지 중인 회원은 영구 정지만, 이미 영구 정지·탈퇴 회원은 건너뜀. 감사 `SANCTION_ISSUE`·회원 알림 `SANCTION_ISSUED` 는 회원마다.
3. 강제 탈퇴도 한 명 강제 탈퇴 서비스 그대로 — 남은 일이 있으면 진행 중, 이미 탈퇴한 회원은 건너뜀. 감사 `MEMBER_WITHDRAW_FORCE` 회원마다.
4. 한 번에 최대 100명.

## 서버 (admin `MemberBulkController` · `MemberBulkActionService`, 마이그레이션 없음)
- 회원마다 한 명 처리(`MemberSanctionService.issue` · `MemberWithdrawalAdminService.force`)를 **제 트랜잭션**으로 부른다 — 한 명이 거절돼도 200, 그 줄이 FAILED(서버 문구). 감사·회원 알림은 그 서비스가 회원마다 남긴다(일괄 감사 행위는 따로 없다).
- 제재 판정은 `SanctionLadder` 그대로. 영구 정지의 닉네임 확인은 서버가 회원마다 그 회원의 닉네임을 넣고, 운영자 확인은 **수**로 받는다: `confirmCount` = 서버가 센 영구 정지 수(제재) · 고른 회원 수(탈퇴), 다르면 `400 fields.confirmCount`. 화면은 「영구 정지 N명」·「N명 탈퇴」를 그대로 쳐야 단추가 나간다.
- 미리보기는 읽기만 하고 실제 처리 때 다시 판정한다. 탈퇴(진행 중 포함) 회원은 제재 WITHDRAWN, 강제 탈퇴는 `MEMBER_ALREADY_WITHDRAWN`·`WITHDRAWAL_ALREADY_SCHEDULED` 를 SKIPPED(WITHDRAWN)로.
- 권한: 미리보기·제재 `sanction.manage` 또는 `sanction.ban`(단계별은 회원마다) · 탈퇴 `member.withdraw`.

## API
- `POST /api/admin/members/bulk/sanctions/preview {memberNos, mode}` → `{lines[{memberNo, nickname, kind|null, skipStep, skipReason|null}], applyCount}`(`sanction.manage`)
- `POST /api/admin/members/bulk/sanctions {memberNos, mode, reason, confirmCount}` → `{lines[{memberNo, nickname, outcome, kind, message}], counts}`
- `POST /api/admin/members/bulk/withdrawals {memberNos, reasonKind, memo, confirmCount}` → 같은 결과 모양(`member.withdraw`)
- 100명 넘으면 `400 fields.memberNos`. 정본 모양은 `useMemberBulkApi.types.ts`.

## 미확정
- 「회원 정지」를 제재 단계(정지 3·7·30일·영구)로 볼지 — 지금은 그렇게 했다. 기능 제한(포인트 동결·공구 금지 등)의 일괄 걸기는 넣지 않았다.
- 고른 회원 수 한도 100명.
- 검색 결과 전체(쪽 너머)를 한 번에 고르기는 넣지 않았다(실수로 수천 명을 처리하지 않게).
