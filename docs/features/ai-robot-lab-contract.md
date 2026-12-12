# AI·로봇 연구소 계약

## 의도
AI·로봇을 사이트 정체성으로 두고 학생·메이커가 「써 보고 만들어 보는」 자리를 만든다. 뉴스 자리를 「AI·로봇 연구소」가 이어받고, 「AI·로봇 라운지」는 「커뮤니티」로 이름을 바꾼다. 「질문·답변」 게시판(AI 첫 답 + 채택) — AI 가 첫 답을 달고, 글쓴이가 AI 답이나 사람 답 하나를 채택한다(2026-12-12 사용자 결정 — 옛 「AI 답 검증소」를 시안 `design/maker-area-mockup` ②③ 모양으로 바꿈, 같은 slug `verify`).

## 화면
- 상단 탭 순서(그룹 이름): 🏠홈 · 🍀커뮤니티 · 🤖AI·로봇 · 🔥주식 | 아추! · 🤝소모임 | 🛒알뜰구매. 페이지 제목은 「AI·로봇 연구소」 그대로. 모바일 하단 탭 이름은 「커뮤니티」(이모지 뺌), 모바일 탭 밑줄은 이름 글자 아래만.
- 연구소 = 가젯 페이지 `/p/lab`(메뉴 폴더 GADGET_PAGE): 뉴스(뉴스 게시판 중 말머리 AI·로봇만 `prefixNames` · 첫 글 크게 · 말머리 테두리 칩 `prefixShape: OUTLINE`) · 마감 다가오는 일정(`LAB_SCHEDULE`) · 질문·답변(`AI_VERIFY`) · 최신글(뉴스 뺀 연구소 게시판을 PICK) · 만든 것 자랑(갤러리, 맨 아래). 따라 해 보기·연구소 인기글은 뺌(사용자 2026-12-12).
- 글 목록 가젯 새 칸: `prefixNames` 말머리 이름 0~10개(각 1~20자, 대소문자 무시, 비면 거르지 않음) · `prefixShape` DEFAULT·OUTLINE.
- 연구소 폴더 게시판: 뉴스 · AI · 로봇 · 질문·답변(`verify`) · 만든 것 자랑(`made`, 갤러리형) · 대회·일정(`/lab/schedule` 링크) · 팀원 구함(`team`).
- 질문·답변 목록(게시판 `qaEnabled` — 지금은 `/boards/verify`): 글쓰기 단추 글자 「질문하기」(`qaEnabled` 게시판만), 말머리 칩 줄 아래 상태 줄 「전체 · 미해결 · 해결됨」(주소 `?qa=`), 글 줄 제목 앞 상태 칩(미해결 빨강 테두리 · 해결됨 초록 테두리 — 서버 `PostRow.qa`, 고정 공지는 빼고). 게시판 이름·설명·말머리(AI 활용·아두이노·라즈베리파이·ROS·모터·3D프린팅)는 운영자가 DB 에서.
- 질문 글 상세: 제목 위 「말머리 · 미해결」(미해결 빨강·해결됨 초록 글자), 본문 다음 AI 첫 답 칸(파란 테두리 — 「해 봤더니」 됐어요/안 됐어요 숫자 · 내 표 채움 · 다시 누르면 취소 · 비로그인은 로그인 안내, 오른쪽 위 「채택하기」), 사람 답(원댓글) 오른쪽 위 「채택하기」 — 글쓴이만, 글에 하나. 채택한 답은 「✓ 채택됨」 + 초록 테두리 상자.
  - AI 답 차례: `WAITING` 이면 같은 칸에 「AI 가 답을 쓰고 있어요(보통 10분 안)」, `SKIPPED` 는 하루 상한(`MEMBER_LIMIT`·`SITE_LIMIT`)만 「오늘 AI 답 한도가 찼어요.」 한 줄, 그 밖의 까닭은 칸 없음.
  - 채택은 고르기 전 확인창(「채택하면 24시간 안에 한 번만 취소하거나 바꿀 수 있어요.」). 글쓴이이고 `canChange` 면 채택된 답에 「n월 n일 hh:mm까지」 · 「채택 취소」(확인창), 다른 답에 「이 답으로 바꾸기」(확인창). 실패 코드는 서버 문구 토스트 뒤 질문 칸을 다시 받는다. 채택·표의 성공은 응답 칸으로 다시 그린다.
- 글 양식(보드·부품·전원·증상)은 게시판 글 양식(`writeTemplates`의 `| 칸 |` 줄)을 쓴다 — 고급 에디터 게시판이면 본문 맨 위 테두리 표(회색 항목 칸)로 그려진다(따로 만들지 않음).
- 대회·일정 `/lab/schedule`: 분류(대회·해커톤·지원사업·행사·세미나), 이번 주/다음 주/그 뒤 묶음, 줄 = D-n·날짜(행사는 날짜·요일)·제목·「분류 · 대상 · 방식」, 줄을 누르면 공식 공고(새 탭).
- 가젯 「내용 보기」 창: 제목 아래 글 상세와 같은 작성자 줄(`PostHeadMeta` — 작성자·시각·조회·추천), 바닥 고정 버튼 줄(왼쪽 게시판 가기, 오른쪽 글 보러 가기·닫기).

## 데이터·정책
- 일정은 서버 API 전까지 화면 정적 목록(`composables/lab/lab-events.ts`, 2026-12-12 확인한 실제 공고). 운영자가 코드로 갱신.
- 질문·답변 상세 칸(AI 첫 답·됐어요/안 됐어요·채택)·목록 상태(미해결/해결됨)·해결 거르기는 서버 API 에 연결됐다(2026-12-12) — `qaEnabled` 게시판이면 운영에도 보인다(판정은 slug 가 아니라 `qaEnabled`). 가젯 `AI_VERIFY` 줄·일정 ☆ 알림·일정 제보는 아직 **개발 서버에서만**(`import.meta.dev`) 목업(운영의 가젯 `AI_VERIFY` 는 빈 안내).
- 상태: 채택한 답(AI 첫 답 포함)이 있으면 해결됨, 없으면 미해결. 채택은 글쓴이만, 글에 하나(24시간 안 한 번 취소·바꾸기 — 아래 서버 절). 됐어요/안 됐어요 숫자는 상태와 상관없다.

## 질문·답변 서버(V329 — 2026-12-12 구현)
- 켜기: 게시판 설정 `boards.qa_enabled`(일반 게시판만). 마이그레이션 V329 가 slug `verify` 일반 게시판이면 켠다. 그 밖은 관리자 `PUT /api/admin/boards/{id}` `qaEnabled`(소모임·핫딜·직접홍보 400 `board.qa.generalOnly`). 공개 게시판 응답 `BoardView·BoardDetailView.qaEnabled`.
- AI 도우미: 전용 AI 계정 하나(`ai_member_profiles.qa_helper`, 상담사와 겸할 수 없음). 설치 때 「AI 도우미」(OpenAI 기본 모델 · **꺼진 채** · 쓸 곳 = 그때 켜진 질문 게시판)를 한 번 넣는다(`installation.qa_seeded_at`, 같은 닉네임이 있으면 건너뜀). 보통 AI 회원 차례·뉴스 속보 후보에서 빠진다.
- 첫 답: 관리자 실행기(`AiMemberScheduler` 1분 · 잠금 `ai-member-runner`)가 상담소 다음에 돈다. 대상 = 질문 게시판 · 24시간 안 · 회원 글 · 비밀글·소모임 아님 · AI 제외 끈 회원 · 지우지·숨기지 않음. 위험 낱말(상담소 목록) → 달지 않음, 회원/사이트 하루 상한(기본 3 · 300, 답 차례에 든 질문 수) 넘으면 달지 않음(글은 그대로). 원댓글로 단다(목표 10분, 실패 3번 또는 60분 지나면 포기). 답에 위험 낱말·개인정보 모양이 있으면 검수 대기함. 시간대·「글 쓰는 때」·호출 상한과 무관.
- 도우미 답은 일반 댓글 목록(`threads`·`best`·`total`)과 인기글 점수의 댓글 수에서 빠진다(질문 칸 응답에만). 글 줄의 `commentCount` 에는 들어 있다. AI 첫 답에는 답글을 달지 않는다(상담소처럼 화면이 단추를 안 줌 — 서버는 막지 않고, 달리면 일반 목록에서 함께 빠진다).
- 채택(글쓴이만, 글에 하나): AI 첫 답 또는 사람 원댓글(답글 · 지운·숨긴 댓글 · 내 댓글 · 다른 AI 회원 댓글 제외). 처음 채택 + 24시간 안에 **한 번만** 취소 또는 바꾸기, 그 뒤 고정. 취소한 뒤 다시 고르기는 시간과 상관없이 되고 그 한 번에 든다(고른 뒤 고정). 같은 답을 다시 보내면 그대로.
- 됐어요/안 됐어요: AI 첫 답에만, 로그인 회원 한 사람 한 표(글쓴이 포함) — 바꾸기·취소. 숫자는 상태와 무관.

### API
- `GET /api/posts/{id}/qa` → `{ status: UNSOLVED|SOLVED, aiState: WAITING|ANSWERED|SKIPPED, skipReason, answerDueAt, answer: CommentView|null, workedCount, failedCount, myVote: WORKED|FAILED|null, canVote, pickedId, pickedAt, canPick, canChange, changeUntil }`. `skipReason`: OFF · GUEST · SECRET · OPTED_OUT · NOT_ELIGIBLE · EXPIRED · RISK · MEMBER_LIMIT · SITE_LIMIT · FAILED · REJECTED · UNAVAILABLE · REMOVED.
- `PUT …/qa/pick {commentId}` · `DELETE …/qa/pick` · `PUT …/qa/vote {value: WORKED|FAILED}` · `DELETE …/qa/vote` — 응답은 모두 바뀐 질문 칸. 로그인 필요(401) + CSRF.
- 목록: `GET /api/boards/{slug}/posts?qa=UNSOLVED|SOLVED`(질문 게시판만, 모르는 값은 빈 목록), 줄 `PostRow.qa = { status } | null`.
- 관리자: `GET·PUT /api/admin/ai-members/qa` `{ memberDailyLimit 0~20, siteDailyLimit 0~5000, helperAiMemberId }`(상담사·동물 소리·속보 계정 400 `fields.helperAiMemberId`), 감사 `AI_QA_SETTINGS_UPDATE`.
- 오류 차례 — 공통: 글 열기(404 `POST_NOT_FOUND`, 403 `POST_HIDDEN`·비밀글·19금 등 글 보기와 같다) → 404 `QA_NOT_FOUND`(질문 게시판 아님·소모임 글).
  - pick: 401 → 400 `fields.commentId` → 글 열기 → `QA_NOT_FOUND` → 403 `QA_PICK_FORBIDDEN` → 404 `COMMENT_NOT_FOUND` → 409 `QA_PICK_UNAVAILABLE` → (같은 답이면 그대로 — 자답도 채택 가능, 채택 보상 없음) → 409 `QA_PICK_LOCKED`.
  - unpick: 401 → 글 열기 → `QA_NOT_FOUND` → 403 `QA_PICK_FORBIDDEN` → 409 `QA_NOT_PICKED` → 409 `QA_PICK_LOCKED`.
  - vote: 401 → 400 `fields.value` → 글 열기 → `QA_NOT_FOUND` → 409 `QA_VOTE_UNAVAILABLE`(보이는 AI 답 없음). unvote 도 같다(값 검사 없음, 표가 없으면 그대로).
- 운영자가 켜는 법: ① 질문 게시판 `qaEnabled` 확인 ② OpenAI 키 입력 ③ AI 회원 목록에서 「AI 도우미」 켜기(쓸 곳에 질문 게시판이 들어 있는지 확인 — 글쓰기 등급 면제) ④ 필요하면 `/api/admin/ai-members/qa` 로 상한·도우미 변경.

## API 후보(미구현)
- `GET /api/lab/events`, `PUT·DELETE /api/lab/events/{id}/remind`, 일정 제보 접수.
- 가젯 `AI_VERIFY` 줄 데이터(질문 게시판 최근 질문 + 상태).

## 미확정
- 채택한 답 작성자 보상(포인트).
- 글 줄 `commentCount` 에서 도우미 답을 뺄지(지금은 포함).

## 질문·답변형 게시판 유형 QA (V330, 사용자 2026-12-12 「뉴스 유형처럼 따로」)
- 게시판 모양 `layout = QA` 추가(LIST·CARD·GALLERY·NEWS·QA). **질문·답변 쓰기(qa_enabled)는 모양을 따른다** — 관리자 저장 시 `qaEnabled = (layout == QA)`. 보기 전환 없음(고정 모양). V330 이 verify 를 QA 로.
- 목록(`BoardPostQa`): [미해결/해결됨 테두리 칩] 굵은 제목 → 말머리 · 작성자 …… 답 n · 지난 시간. 썸네일·추천·조회 없음. 시안 design/maker-area-mockup ②.
- 상세: 말머리 · 상태 글자 → 제목 → 작성자 줄 → 본문 맨 앞 양식 표를 「칸 값 · 칸 값」 상자로(`UtilLab.splitSpec`) → 본문 → 「답변 n」(AI 첫 답 카드 맨 위 + 사람 원댓글 카드) → 「답변 쓰기」. 시안 ③.
