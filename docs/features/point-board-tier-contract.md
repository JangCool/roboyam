# 게시판 등급별 포인트 계약 (시안 확정 2026-11-17 · 서버 구현·연결 2026-11-17)

**의도**: 모든 게시판이 같은 금액을 받던 글 적립을 게시판 등급(일반·정보·핵심 글)으로 나눈다. 쓰면 바로 주는 포인트는 작게, 가치가 확인됐을 때(추천 문턱·우수 글 선정) 주는 보너스는 크게 준다. 하루 인기글 보상도 실제로 지급한다.
**관련 계약**: `point-contract.md`(지금 적립 규칙 정본) · `member-title-contract.md`(우수 글 → 이달의 작가 후보) · `trial-group-contract.md`(구매 인증 보너스·체험단 사용기).
**시안**: 대화 시안 「1 / 3 · 포인트」(2026-11-17).

## 화면
- 관리자 `/points/policy`: 「글·댓글」 다음에 새 구획 **「게시판 등급별 지급」**. 지금 구획(출석·글·댓글·추천 보너스·하루 총 한도·핫딜·가입·운영 조정)은 그대로 둔다. 지금 글·댓글 금액은 「일반」 등급의 기본값이 된다.
- 관리자 `/points/policy` 「인기글 보상」: 「아직 적용되지 않아요」 딱지를 뗀다(실제 지급).
- 관리자 게시판 설정(`/boards/[slug]`·`/boards/defaults`): 포인트 칸 `pointMode` ON/OFF → **끔·일반·정보·핵심 글** 넷 중 하나. 고르면 그 등급의 금액·조건을 한 줄로 보인다.
- 관리자 글 보기 관리 메뉴: **「우수 글로 선정」**(포인트 + 홈·매거진 노출 후보), **「이달의 작가 후보에 넣기」**.
- 회원 글쓰기(`/write`): 정보·핵심 글 게시판이면 받을 포인트를 안내한다(「쓰면 50P, 추천 5개 받으면 150P 더, 우수 글로 뽑히면 500P」). 지금 글자 수·사진 수와 적립 조건을 같이 보인다.

## 등급별 칸 (기본값 · 범위는 기존 정책 칸과 같은 0~10,000)
| 칸 | 일반 | 정보 | 핵심 글 |
|---|---|---|---|
| 쓰면 바로(P) | 20 | 30 | 50 |
| 추천 문턱 보너스(P) | 10 | 50 | 150 |
| 우수 글 선정(P) | 0 | 100 | 500 |
| 최소 글자 수 | 50 | 100 | 500 |
| 사진 최소(장) | 0 | 0 | 1 |
| 보너스 보류(시간) | 0 | 24 | 24 |
- 추천 문턱은 지금 `likeBonusThreshold`(인정된 추천 규칙 그대로)를 함께 쓴다.
- 기본 배정: 일반 = 그 밖의 게시판, 정보 = 뉴스·핫딜, 핵심 글 = 사용기·팁·강좌.

## 규칙
- **쓰면 바로** 받는 포인트만 하루 총 한도(`dailyTotalCap`)에 든다. 추천 문턱 보너스·우수 글 선정·인기글 보상은 한도 밖이다.
- **보너스 보류**: 추천 문턱 보너스와 우수 글 보상은 보류 시간이 지난 뒤 확정한다. 그 사이 글이 지워지거나 신고로 숨겨지면 주지 않는다(지금은 숨김 회수가 없어서 보류로 막는다).
- 정보 등급: **같은 출처 링크는 한 번만 적립**(스위치, 기본 켬).
- AI 회원·운영팀 계정은 적립 안 함(스위치, 기본 켬).
- 기존 적립 조건(작성 간격·최소 글자 수 적용 스위치·내 글 댓글 제외·같은 글 댓글 1회)은 그대로 둔다. 「최소 글자 수」는 게시판 등급의 값을 쓴다.
- 인기글 보상: 매일 0시(한국 시간)에 전날 인기글 상위 `popularRewardTopN` 개에 `popularRewardPoints` 씩. 원장 사유 `POPULAR`(이미 있음), admin 배치.
- 우수 글 선정은 글마다 한 번(원장 유일). 운영자가 선정을 취소하면 보류 중일 땐 지급 취소, 확정 뒤면 회수하지 않는다. 글쓴이가 확정 뒤 글을 지우면 회수한다(추천 보너스와 같은 규칙).

## 원장 사유 (결정 2026-11-17)
- 추천 문턱 보너스: 기존 **`LIKE_BONUS`** · `LIKE_BONUS_REVOKE` 그대로. 금액만 게시판 등급에서 읽는다(새 사유 없음).
- 우수 글 선정: 새 **`POST_FEATURED`**(EARN, 대상 = 글 `POST`, 원장 유일로 글마다 한 번) · 새 **`POST_FEATURED_REVOKE`**(REVOKE, 본인 삭제 회수 — 받은 양만, 0P 바닥).
- 경험치(XP)에 넣는다: `POST_FEATURED` 더함 · `POST_FEATURED_REVOKE` 뺌(`grade-level-contract.md` 1절 목록에 더한다).
- `ck_point_ledger_reason`·`ck_point_ledger_reason_kind` CHECK 와 admin-web `PointReasonCode`·번들 `point.reason.*` 에 두 코드를 더한다.

## 보류 확정 방식 (결정 2026-11-17)
- 새 표 **`point_pending_grants`**: 회원 · 사유(`LIKE_BONUS`|`POST_FEATURED`) · 대상(`POST`/`COMMENT` + id) · 금액 · `release_at` · 상태 `PENDING`|`RELEASED`|`CANCELLED` · 취소 사유. 같은 (사유, 대상) 에 PENDING 은 하나(유일 색인).
- 보류 시간이 0 이면 지금처럼 바로 지급하고 표에 넣지 않는다. **단 추천 보너스는 예외** — 아래 「추천 보너스 최소 보류」.
- **추천 보너스 최소 보류(결정 2026-12-11)**: 추천을 되돌릴 수 있게 되어(글 추천 되돌리기 `DELETE /api/posts/{id}/like` · 댓글은 비추천으로 추천 풀기) 추천 보너스는 등급과 상관없이 **늘 보류**, 보류 시간은 `max(등급 holdHours, 24)`. 확정 때 그 대상의 인정된 추천(작성자 제외)이 아직 문턱 이상이면 지급, 아래로 줄었으면 취소(`LIKES_DROPPED`). 취소된 뒤 다시 문턱에 닿으면 새 보류가 생긴다. 확정된 뒤의 추천 되돌리기는 회수하지 않는다(우수 글 선정 취소와 같은 규칙).
- 보류 시작: 추천 문턱을 채운 순간 / 운영자가 선정한 순간 → `release_at = 그때 + holdHours`. 금액은 **그 순간의 정책값**으로 고정한다.
- 취소: 글·댓글 삭제(본인·운영자), 신고 숨김, 운영자 선정 취소가 일어나는 **같은 트랜잭션**에서 PENDING → CANCELLED.
- 확정: **admin 서버 5분 배치**가 `release_at` 지난 PENDING 을 `FOR UPDATE SKIP LOCKED` 로 집어 기존 `PointService` 지급 한 길로 넘기고 RELEASED 로 바꾼다. pg_cron SQL 이 아니라 admin 인 이유 = 지급이 묶음·미회수 상계·경험치·등급 승급까지 이어지는 자바 로직이라 SQL 로 두 번 만들지 않으려고(배치 규칙상 admin 허용). 원장 유일 키가 있어 두 번 돌아도 한 번만 지급된다.
- 확정 때 다시 본다: 회원이 정상(ACTIVE)이 아니거나 포인트 동결 중이면 지급하지 않고 CANCELLED(사유 남김). 글이 그새 사라졌으면 CANCELLED.
- 회원 `/me/points`: 「확정 대기」 줄로 보인다(+150P · 11월 18일 14:00 확정 예정). 관리자 회원 상세 포인트 구획에도 대기 목록.

## 권한
- 등급 칸 저장 = 기존 `point.settings`. 게시판 등급 배정 = 기존 `board.settings`.
- 우수 글 선정 = 새 권한 후보 `post.feature`(운영자). 게시판 매니저에게 줄지는 구현 때 정한다(권장: 운영자만).

## API 후보
- `GET/PUT /api/admin/settings/points` 에 `boardTiers: { NORMAL|INFO|CORE: { postPoints, likeBonusPoints, featuredPoints, minLength, minImages, holdHours } }`, `infoSourceOnce`, `excludeAiAndOps` 추가.
- 게시판 정책 `pointMode` 값 확장: `OFF|NORMAL|INFO|CORE`(기존 `ON` → `NORMAL` 전환).
- `POST /api/admin/posts/{id}/feature`·`DELETE`(우수 글 선정·취소).
- 회원 글쓰기 화면용: 게시판 정보 응답에 그 게시판의 등급 금액·조건.
- 회원 확정 대기: `GET /api/me/points/pending` → `{ items }`. 포인트 동결 중이면(요약 `GET /api/me/points` 의 `restriction`, P-5) 「확정 대기」 구획에 「동결 중에 확정 시각이 오면 받지 못해요」 안내(화면 목업 때 더함 2026-11-17).

## 미확정
- 없음(원장 사유·보류 확정 방식은 위 결정으로 닫음).

## 서버 구현 결과 (2026-11-17, shared `V238__point_board_tiers.sql`)
- 표: `point_settings` 등급 칸 16개 + `info_source_once`·`exclude_ai_and_ops` · `point_pending_grants`(PENDING 은 (사유, 대상)마다 하나) · **`post_features`**(우수 글 선정 이력 — 글·선정/취소 운영자·시각, 살아 있는 선정은 글마다 하나. **회원 칭호의 이달의 작가 후보는 이 표에서 달별 선정 글을 읽는다**) · `point_source_claims`(출처 링크 1회) · `point_popular_rewards`(날짜별 뽑은 인기글 목록 — 다시 돌려도 같은 목록).
- 일반 등급의 「쓰면 바로」·「최소 글자 수」는 새 칸이 아니라 전역 `postPoints`·`postMinLength`(화면도 「글·댓글」에서 고친다). 전역 `likeBonusPoints` 는 이제 **댓글** 추천 보너스 금액만, 글 추천 보너스는 등급 칸. 보류 시간은 댓글도 그 게시판 등급 값.
- `pointMode` 전환: ON → NORMAL, 뉴스(`news`)·핫딜(종류 DEAL) = INFO, `tip`·`review`(GENERAL) = CORE. 끈 게시판은 그대로. 설치 프리셋도 같은 값.
- 출처 링크: 핫딜은 딜 키(`post_deals.product_url_key`), 출처 목록(`posts.sources`)이 있으면 그 모든 주소(딜 키 규칙으로 정규화). 사이트 전체에서 하나라도 이미 글 적립을 받은 링크면 0(지운 글 포함).
- 적립 제외: 운영팀 계정 = `operator_member_accounts` 에 이어진 회원(스위치로 끌 수 있음). AI 회원은 스위치와 상관없이 늘 제외(ai-members 정책).
- 우수 글: 공개 글만 선정, 취소는 상태와 상관없이. 확정 뒤 회수는 본인·운영자·스텝 삭제 모두(추천 보너스와 같은 규칙), 글 복구 때 되돌림. 오류 404 `POST_NOT_FOUND`·409 `POST_STATE_INVALID`, 감사 `POST_FEATURE`·`POST_UNFEATURE`. 권한 `post.feature`(역할 기본 부여 없음 — 루트만, 역할 편집에서 준다).
- 보류: 정상·동결 아닌 회원일 때만 시작. 추천 보너스 하루 횟수는 시작 때(오늘 원장 + 오늘 대기 중 보류). 취소 까닭 `DELETED`·`HIDDEN`·`UNFEATURED`·`TARGET_GONE`·`MEMBER_INACTIVE`·`POINT_FROZEN`·`LIKES_DROPPED`(추천 보너스 — 확정 때 문턱 아래).
- 배치(배치를 켠 admin 에서만): `point-pending-release` 5분마다(SKIP LOCKED) · `point-popular-reward` 매일 00:00 KST(2026-12-16 칭호 자동 판정과 합쳐 단계 pick → reward → title — batch-contract 「배치 합치기」. 인기글 「어제」 탭과 같은 `popular_rank_candidates` 기준, 글쓴이 상한, 비회원 글 제외, 파라미터 `day`).
- 사진 최소는 올린 이미지(본문 이미지 id)만 센다.
- 시험 못 한 것: 신고 자동 숨김(api)·신고 처리 댓글 숨김(admin)의 보류 취소 HTTP 시험(코드만 — 확정 때 숨김을 다시 보므로 지급은 안 됨), 기본값이 OFF 인 사이트의 V238 분기, 자정 경계·실제 0시 실행.
