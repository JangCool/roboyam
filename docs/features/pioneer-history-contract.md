# 개척자 칭호 · 아이로빗 역사관 계약 (시안 확정 2026-12-13 · 구현 2026-12-13)

**의도**: 글이 하나도 없는 게시판에 첫 글을 쓰게 하려고, 게시판마다 처음 글을 쓴 3명을 「개척자」로 남기고 작은 특권(아이콘·강조·포인트)을 준다. 그 발자취와 사이트에 일어난 일을 시간순으로 남기는 「아이로빗 역사관」을 함께 만든다.
**시안**: `design/pioneer-title-mockup/shots/` 16·16b·16c(목록 아이콘) · 17(내 칭호 개척자 표시) · 18·18b·19(역사관) · 06(홈 모집 가젯) · 09(글쓰기 강조) · 10(내 칭호 내려놓기).
**관련 계약**: `member-title-contract.md`(대표 칭호 — 섞지 않고 옆에 둔다) · `point-board-tier-contract.md`(보류 지급) · `member-notification-contract.md`.

## 개척자 — 규칙
1. **자리**: 게시판마다 3자리(설정 `slots`, 1~10). 줄 순서 = 그 게시판에 「자격 있는 첫 글」을 쓴 시각 순(DB 가 게시판 단위 잠금으로 정한다 — API 서버 2~3대).
2. **줄 서기 자격**(글을 쓰는 순간): 기능 켜짐 · 게시판 「개척자 대상」 켜짐(일반 게시판만 — 공지·운영·비밀·익명·19금은 켤 수 없음) · 회원 글(비회원·익명 글 제외) · 이메일 인증 · 최소 레벨(설정 `minLevel`, 기본 1) · 최소 글 수(설정 `minPosts`, 기본 3 — 줄 서는 글 포함, 지우지 않은 공개·숨김 아닌 글) · AI 회원·운영팀 계정 아님 · 시작일(`goLiveAt`) 뒤 글 · 그 게시판에 살아 있는 줄이 없음(내려놓음·박탈된 게시판은 다시 못 섬) · 이미 자리(순위 1~3)를 가진 게시판이 3곳(설정 `maxBoardsPerMember`) 미만.
   - **세션 결정(2026-12-14, 사용자)**: 처음 구현의 고정 「견습 등급 이상」(코드 등급 서열 2 — 계약 문구는 「정식」이었음)을 없애고 설정값 둘로 바꿨다(shared V352). 「하드코딩 금지 — 레벨 1부터, 글은 최소 3개」. 까닭 코드 `GRADE` → `LEVEL`·`POSTS`, 줄 서기 안내 응답에 `minLevel`·`minPosts`·`postsLeft`, 글쓰기 화면은 POSTS·LEVEL 이면 흐린 안내 한 줄.
3. **확정**: 글을 쓴 뒤 7일(설정 `holdDays`) 동안 글이 살아 있고(지움·신고 숨김 아님) 본문이 100자(설정 `minBodyChars`, 태그 뺀 글자) 이상이면 확정. 그 전에 지워지거나 짧으면 줄이 **무효(VOID)** — 그 회원은 다른 글로 다시 줄 설 수 있다(맨 뒤). 확정 뒤 본문을 비우는 등은 신고 → 운영자 박탈로 처리.
4. **순위**: 살아 있는 줄(대기·확정)을 줄 순서로 세운 자리. 1~3번째가 자리 주인(확정이면 개척자, 아직이면 「확정 대기」). 4번째부터는 대기 명단(기록만).
5. **내려놓기(회원)·박탈(운영자)**: 그 줄은 끝나고 뒤 순번이 한 칸씩 올라 이어받는다(올림픽 방식). 그 게시판에서는 다시 받지 못한다. 박탈은 사유 필수 + 감사 기록, 되돌리지 않는다. 박탈 때 보류 중 포인트는 취소, 이미 확정된 포인트는 둔다.
6. **탈퇴 = 「사망」(사용자 결정 2026-12-13)**: 개척자(확정 + 자리 주인)가 탈퇴하면 **이어받지 않고 자리를 그대로 둔다**. 상태 `DEAD`, 그때 닉네임을 줄에 박제(`nicknameSnapshot`)하고 **그 닉네임은 다른 사람이 쓰지 못한다**(가입·닉네임 바꾸기 모두 「이미 전설이 된 개척자의 이름이에요」). 화면은 무겁지 않게 개그로: 유령 아이콘 👻(Tabler `ghost-2`) + 「전설이 된 개척자」, 마우스를 올리면 「개척하다 장렬히 승천했어요 (탈퇴)」. 아바타는 유령. 아직 확정 전(대기) 줄의 탈퇴는 무효(VOID)로 처리하고 뒤가 올라온다.
7. **한 사람 최대 3곳**: 줄 설 때 이미 자리 주인인 게시판이 3곳이면 줄을 세우지 않는다.
8. **게시판 이름 바뀜** → 칭호 그대로(게시판 ID 로 묶음). **게시판 삭제** → 줄은 남고 「사라진 게시판의 개척자」(이름 박제 `boardNameSnapshot`).
9. **포인트 3배**: 줄 설 때 그 글의 글쓰기 포인트 × (배수 `pointMultiplier` − 1, 기본 3 → +2배)를 `point_pending_grants` 사유 `PIONEER_BONUS`(대상 POST)로 보류, `release_at` = 글 시각 + holdDays. 확정 배치가 함께 확정, 무효·박탈이면 취소. 자리(1~3) 밖 대기 명단은 보너스 없음.
10. **강조(개척자 특권)**: 확정된 개척자만, 자기가 개척자인 게시판의 자기 글에. 한 번에 한 글, 한 달(1일 KST 리필) 2번(`highlightPerMonth`), 3일(`highlightDays`). 언제든 끌 수 있다(끈 것도 한 번 쓴 것으로 센다). 신고로 숨겨지면 끝. 글쓰기 화면 토글 · 기존 글 ⋯ 메뉴. 목록에선 **색만**(옅은 호박색 배경 + 왼쪽 호박색 띠, 글자·아이콘 없음). 그 게시판 목록에서만.
11. **표시**: 1번 개척자 = Tabler `flag-star` 선, 2·3번 = `flag` 선, 호박색 #fbbf24, 칩·글자 없음(툴팁 「자유 게시판 첫 번째 개척자」). 1번 개척자는 아바타 위 가운데 새싹 표시(Tabler `seedling`, 초록 #059669 알약, AI 표시와 같은 자리). **그 게시판 목록 · 그 게시판 글 · 그 글의 댓글에서만.**
12. **대표 칭호와의 관계(회원이 고름, 내 칭호 「개척자 표시」)**: `PIONEER_ONLY`(기본 — 그 게시판 안에서는 대표 칭호 대신 깃발) · `BOTH` · `TITLE_ONLY`(깃발·새싹 숨김). 대표 칭호 「안 보이기」면 깃발·새싹도 숨김. 다른 곳은 대표 칭호 규칙 그대로.
13. **비공개 프로필** 회원은 게시판 개척자 띠에서 「비공개 개척자」(아바타·닉네임 가림, 깃발은 보임).
14. **알림 4종**: 확정(`PIONEER_CONFIRMED`) · 이어받음(`PIONEER_INHERITED`) · 박탈(`PIONEER_DISQUALIFIED`) · 강조 끝(`PIONEER_HIGHLIGHT_ENDED`).
15. **배치**: admin Java 배치 `pioneer-daily`(분류 MEMBER, 기본 매시 5분) — 확정·무효·탈퇴(사망·무효) 처리 · 끝난 강조 정리 · 역사관 자동 기록(첫 글·이정표). api 에 `@Scheduled` 금지.
16. **기본값**: 기능 꺼짐(설치·데모 팩도 꺼진 채) · slots 3 · holdDays 7 · minBodyChars 100 · highlightPerMonth 2 · highlightDays 3 · maxBoardsPerMember 3 · pointMultiplier 3 · goLiveAt = 켠 시각(처음 켤 때 비어 있으면 그때로).

## 역사관 — 규칙
- 이름 「아이로빗 역사관」(`/history`). 명예의 전당 = 사람 중심, 역사관 = 시간순 사건. 서로 연결 링크.
- **기록 종류**(`kind`): `BOARD_OPEN`(게시판 열림 — 같은 날 여러 곳은 한 줄) · `FIRST_POST`(게시판 첫 글) · `PIONEER_CONFIRMED` · `PIONEER_PASSED`(이어받음 — 사유는 적지 않음) · `PIONEER_DEAD`(전설이 됨 — 개그 문구) · `MILESTONE`(회원 100·1,000·10,000명, 글 1,000·10,000·100,000개, 첫 공동구매 등 — 키마다 한 번) · `OPS`(운영자가 쓰는 기록).
- **실록 원칙**: 지우지 않는다. 고칠 때는 「정정」을 덧붙인다(원문 그대로 남김). 숨김은 운영자만 + 감사 기록. 비공개 프로필 회원은 「비공개 회원」, 탈퇴는 「탈퇴한 회원」(단 개척자 사망은 박제 닉네임). 지워진 글은 제목만 남기고 「지워진 글」.
- 자동 기록: 개척자 확정·이어받음·사망은 그 순간, 첫 글·이정표는 배치(빠진 것을 채워 넣음 — 이미 있는 게시판도 첫 글 기록이 생긴다), 게시판 열림은 게시판 만들 때 + 마이그레이션이 기존 게시판을 만든 날별로 묶어 한 번 채움.
- 화면: 연·월로 내려가는 세로 연표(세로선은 **카드 왼쪽 끝**에 붙여 글자와 겹치지 않게, 모바일도), 제목 위 여백 넉넉히, 재미 요소로 꾸밈(종류별 색 아이콘, 연도 큰 글씨, 은은한 종이·별빛 배경 등). 걸러 보기: 전체·개척자·게시판·이정표·운영 기록 + 게시판 고르기. 게시판을 고르면 위에 게시판 연혁 카드(아이콘·열린 날·글 수·기록 수·개척자 3명). 게시판 개척자 띠를 누르면 `/history?board={slug}`.

## API
공통 응답 형식은 `.claude/guides/backend` 를 따른다. 회원 표시 `member` = `{ memberId, nickname, avatarUrl, avatarStillUrl, private, dead }`(비공개면 nickname·avatar null + private true, 사망이면 박제 nickname + dead true, avatar null).

**user (api)**
- `GET /api/boards/{slug}/pioneers` → `{ enabled, boardEligible, slots, holders: [{ rank, first, status: CONFIRMED|PENDING|DEAD, confirmedAt, member }], openSlots }` — 기능이 꺼졌거나 대상이 아니면 `enabled:false` 등으로 띠를 숨긴다.
- 작성자 DTO(`PostAuthorView`)에 `pioneer: { rank, first, dead } | null` — 게시판 목록(`/api/boards/{slug}/posts`)·글 상세·그 글의 댓글에서만 채운다. 표시 규칙 12 를 서버가 적용(`PIONEER_ONLY` 면 그 응답의 `title` 을 null 로, `TITLE_ONLY`·안 보이기면 `pioneer` null).
- 게시판 목록 글 줄에 `pioneerHighlight: boolean`.
- `GET /api/me/pioneers` → `{ display, items: [{ entryId, board: { slug, name, icon, color, gone }, rank, status: PENDING|CONFIRMED|WAITING, position, confirmAt, highlight: { active, postId, endsAt } | null }], highlightLeft, highlightPerMonth, highlightDays }`.
- `POST /api/me/pioneers/{entryId}/step-down` → 204.
- `PUT /api/me/titles/pioneer-display` `{ display: PIONEER_ONLY|BOTH|TITLE_ONLY }` → 204. `GET /api/me/titles` 응답에 `pioneerDisplay` 추가.
- `GET /api/posts/{id}/pioneer-highlight` → `{ allowed, active, endsAt, left }` (글쓰기·⋯ 메뉴가 버튼을 보일지). `POST /api/posts/{id}/pioneer-highlight` → `{ endsAt }` · `DELETE` → 204. 글쓰기 화면은 글을 만든 뒤 POST.
- `GET /api/boards/{slug}/pioneer-eligibility` → `{ canQueue, reason }` (글쓰기 화면에서 「이 글로 개척자 줄에 서요」 안내 — reason: FEATURE_OFF|BOARD_OFF|GUEST|NOT_VERIFIED|GRADE|ALREADY|MAX_BOARDS|ENDED).
- `GET /api/pioneers/recruiting?limit=6` → `{ items: [{ board: { slug, name, icon, color }, openSlots, holders: n }] }` — 홈 가젯 「개척자 모집 중」.
- `GET /api/history?kind=&board=&cursor=&size=30` → `{ items: [{ id, kind, occurredAt, board: {slug,name,icon,color,gone}|null, title, titleEn, members: [member + {rank, first}], post: { id, title, deleted }|null, corrections: [{ body, createdAt }] }], nextCursor }`. `GET /api/history/boards/{slug}` → `{ board, openedAt, postCount, entryCount, holders }`.

**admin**
- `GET/PUT /api/admin/pioneers/settings` (위 기본값 칸 + `enabled`, `goLiveAt`).
- `GET /api/admin/pioneers/boards` → 게시판마다 `{ boardId, slug, name, kind, pioneerEnabled, allowed(대상 가능 여부), holders, waiting }` · `PUT /api/admin/pioneers/boards/{boardId}` `{ pioneerEnabled }`.
- `GET /api/admin/pioneers/boards/{boardId}/entries` → 전체 줄(대기 명단·끝난 줄 포함, 상태·사유).
- `POST /api/admin/pioneers/entries/{entryId}/disqualify` `{ reason }` (감사 `PIONEER_DISQUALIFY`).
- `GET /api/admin/history` · `POST /api/admin/history`(OPS: occurredAt·title·titleEn·board?) · `POST /api/admin/history/{id}/corrections` `{ body }` · `PUT /api/admin/history/{id}/hidden` `{ hidden, reason }` (감사).
- 권한: `pioneer.read`·`pioneer.manage` · `history.read`·`history.manage`. 관리자 메뉴: 회원 › 개척자, 사이트 › 역사관.

## 표 (shared 마이그레이션)
- `pioneer_settings`(한 줄) · `boards.pioneer_enabled` · `pioneer_entries`(board_id·user_id·post_id·queued_at·status `PENDING|CONFIRMED|VOID|STEPPED_DOWN|DISQUALIFIED|DEAD`·rank·confirmed_at·ended_at·end_reason·nickname_snapshot·board_name_snapshot — 살아 있는 줄 (board,user) 유일, VOID 제외) · `pioneer_highlights`(entry·post·started_at·ends_at·ended_at·end_reason) · `member_title_prefs.pioneer_display` · `history_entries`(kind·occurred_at·board_id·board_name_snapshot·title·title_en·data jsonb·milestone_key 유일·hidden·hidden_reason·created_by) · `history_corrections`.

## 미확정
- 체험단 우대(개척자 가산점)는 이번에 넣지 않음 — 체험단 선발 화면에서 「개척자」 표시만 뒤에 의논.
