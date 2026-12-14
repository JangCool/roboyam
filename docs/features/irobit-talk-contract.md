# IROBIT 한 줄 토크 계약 (시안 확정 2026-12-14 — 화면부터 구현)

**의도**: 홈이 정보 가젯판(시세·일정·뉴스)만으로 보여서 사람 목소리가 없다. 아이로빗이 매번 질문 하나를 던지고, 회원이 한 줄(댓글)로 답하는 「IROBIT 한 줄 토크」를 홈 첫 화면에 둔다. 질문은 각 게시판의 운영자 글이라 게시판 글을 빼앗지 않고 게시판으로 이어 준다.
**시안**: `design/mobile-home-people-first-mockup/shots/` (커밋 안 함) — 휴대폰 `talk-irobit-en.png`·`talk-chip-sizes.png`(가운데 크기)·`final-flow-irobit-asks.png`(목록·글 흐름, 이름만 옛것), PC `desktop-talk-lower-abc.png`(B), 관리자 `admin-irobit-talk.png`.

## 이름·모양
- 이름 **IROBIT 한 줄 토크**(영문 IROBIT). 좁은 칩(게시판 목록 고정 줄)만 로봇 그림 + 「한 줄 토크」.
- 색 주황 `#d97706`(공지 파랑과 구분). 아이콘은 사이트 로고 로봇(`/brand/irobit-logo-ko-light.svg#symbol`).
- 주제 칩 셋: **커뮤니티 · AI·로봇 · 주식**. 칩 크기 글자 10.5px · 안 여백 2/5px · 간격 2px · 높이 18px, 누르는 영역은 보이지 않게 위아래로 넓힌다. 제목 자간 -0.02em — 폭 360에서도 제목이 안 잘린다(그보다 좁으면 말줄임).

## 홈 가젯 (새 가젯 종류, 휴대폰·PC 같은 모양)
- 머리: 로봇 아이콘 + 「IROBIT 한 줄 토크」 + 오른쪽 칩 셋. 처음 고른 칩 = **가장 최근에 올라온 질문의 주제**. 칩을 누르면(PC 는 마우스를 올려도) 그 주제 질문으로 바뀐다.
- 본문: 「{게시판 이름} · 답은 댓글로 달려요」 → 굵은 질문(16px) → 최근 답한 회원 아바타 3 + 「답 N」(주황) + 최근 답 한 줄(“…”) → 「한 줄로 답하기…」 칸 + 주황 「답하기」. 본문 안에 「아이로빗이 묻습니다」 같은 문구·로봇 말풍선은 넣지 않는다.
- 답하기: 회원만. 손님이 누르면 로그인 안내. 홈에서 바로 댓글이 달린다(100자).
- 질문은 **새 질문이 올라오기 전까지 유지**. 칩의 질문이 없으면 그 칩은 숨긴다(셋 다 없으면 가젯 숨김).

## 홈 배치
- **휴대폰 순서**: 시세(불장연구소) → 경제 일정 → **한 줄 토크** → 최신글 → 영상·짤 → 이후 지금 순서 그대로.
- **PC 첫 줄**(24칸): 뉴스 `x0 w9 h13`(목록 한 줄) | 한 줄 토크 `x9 w9 h7` + **지금 채팅 중** `x9 w9 h6` | 인기글 `x18 w6 h13`. 그 아래는 지금 그대로.
- 시세 띠의 「오를까 내릴까」 투표는 휴대폰·PC 모두 뺀다(주식 게시판에서). 빈자리는 그래프를 늘려 채운다.
- 뉴스 가젯을 9칸으로 줄이면 목록 글자가 넘친다 — 한 열 grid 에 `minmax(0,1fr)` 를 주고, 좁을 때 머리 태그는 「전체 · #AI · #반도체」 정도만.

## 지금 채팅 중 (PC 새 가젯)
- 채팅방은 **주식 채팅방 하나뿐**. 머리 「지금 채팅 중」(초록) + 「● N명 대화 중 · 들어가기 ›」, 본문 최근 채팅 3줄(아바타 · 닉네임 · 말 한 줄 · 시간).
- 조용할 때는 가젯을 바꾸지 않고 「마지막 대화 N시간 전」을 보인다.
- **휴대폰 홈에서는 보이지 않는다**(하단 탭에 채팅이 있음 — 사용자 2026-12-14).

## 게시판 글·목록 (운영 방식)
- 질문 = 각 게시판의 **운영자 글**(말머리 「IROBIT 한 줄 토크」), 답 = **댓글(100자)**. 주제별 게시판: 커뮤니티 = 자유 게시판, AI·로봇 = AI 게시판 · 로봇 게시판 중 질문에 맞는 쪽, 주식 = 개미 광장.
- 말머리는 운영진 전용(이미 있는 `BoardPrefixEntity.staffOnly`) — 회원 글쓰기에는 안 보인다. 게시판 스탭도 자기 게시판에 직접 올릴 수 있다.
- 홈에 걸리는 글 = 칩에 묶인 게시판들에서 그 말머리의 **가장 최근 글**(관리자에서 올린 것·스탭이 올린 것 구분 없음).
- 게시판 목록: 공지 아래 주황 고정 줄(로봇 그림 + 「한 줄 토크」 칩 · 제목 · 「답 N」 · 「오늘」/날짜) — 지금 걸린 질문만. 지난 질문은 일반 글 줄(주황 말머리 + 글쓴이 「아이로빗 공식」). 말머리 탭 「IROBIT 한 줄 토크」를 「전체」 바로 옆에.
- 질문 글: 글쓴이 「아이로빗」 + 주황 **공식** 배지 · 본문은 로봇 아바타 + 주황 말풍선 안내 · 댓글 제목 「답 N」 · 입력칸을 목록 위로(편집기 도구 없음, 「한 줄로 답하기… (100자까지)」, 「0 / 100」, 「답하기」) · 「✍️ 할 말이 많다면? {게시판}에 글로 쓰기 ›」 · 답 목록 · 「💡 회원 제안 중에서 아이로빗이 골라 올려요 · 질문 제안 ›」 · 「이 이야기 더 하는 곳」(같은 게시판 최근 글 3개).
- 질문 제안: 회원이 한 줄로 낸다 → 관리자 후보함으로. 1차에는 제안에 추천(투표) 없음.

## 관리자 「IROBIT 한 줄 토크」 (메뉴: 콘텐츠 › 하이라이트 아래)
- 머리 단추: 「질문 직접 쓰기」 · 「가젯 설정」(칩마다 볼 게시판 고르기 — 홈 가젯 config).
- 왼쪽: 전체 후보 / 주제별(커뮤니티·AI·로봇·주식) / 지난 질문 · 숨긴 후보.
- ① **지금 홈에 걸린 질문** 3칸: 칩 · 게시판 · 질문 · 「며칠부터 · 답 N · 올린 사람」 · 「글 보기」 · 「새 질문 올리기」. 오래 그대로면 주황 테두리 + 「⚠ N일째 그대로」(기준 일수는 미확정).
- ② **질문 후보함**: 탭 전체 · 🤖 AI 초안 · 💡 회원 제안. 줄 = 출처 · 칩 · 질문 · 근거(AI: 근거 글 제목·조회수·만든 시각 / 제안: 회원·시각) · 올릴 게시판 고르기 · 「올리기」(운영자 회원 계정 「아이로빗」 이름으로 그 게시판에 말머리 붙여 바로 게시) · 「고쳐서 올리기」 · 「숨기기」.
- ③ **AI 초안 만들기**: 주제 · 게시판 · 기간(**기본 어제 하루** — 그때그때 이슈를 담으려고, 넓혀도 **최대 7일**) · 근거 글 수(조회수 순 상위 N, 기본 5) · 만들 질문 수(기본 3) → 후보함에 넣는다. **자동 게시 금지**(사람이 고른 것만 올라감). 규칙: 「내 경험」을 묻기 · 정치·사람·정당 찬반 금지 · 100자 한 줄로 답할 수 있게 · 최근 30일 질문과 겹치지 않게 · 원글 내용·작성자가 드러나지 않게(주제만). 근거 글에서 공지·비밀글·가려진 글·성인·익명 게시판은 뺀다.
- 「매일 아침 자동으로 초안 만들기」 스위치 — 1차는 꺼진 채(배치는 admin 서버). 예약 올리기(날짜별 자동 게시)는 운영해 본 뒤.

## 구현 계약 (2026-12-14 — 서버·화면 동시 구현의 정본, 아래 「API 후보」보다 우선)
**말머리**: 공통 말머리 키 `IROBIT_TALK`(이름 「IROBIT 한 줄 토크」/ en 「IROBIT One-line Talk」, 운영진 전용 `staffOnly=true`, 정렬은 말머리 맨 앞). `BoardPrefixEntity.common` 에서 NOTICE 와 같이 staffOnly. 모든 새 게시판에 붙이지는 않는다(`COMMON_PREFIXES` 기본 목록에 넣지 않음) — shared 마이그레이션이 자유 게시판·AI 게시판·로봇 게시판·개미 광장(slug 로 찾고 없으면 건너뜀)에만 넣는다.
**댓글 100자**: 글의 말머리 공통 키가 `IROBIT_TALK` 이면 댓글 쓰기·고치기 한도 100자(그 외 지금 그대로). 오류 칸은 기존 본문 길이 오류와 같은 모양.
**글 응답**: 글 상세와 목록 줄에 말머리 `commonKey` 를 낸다(이미 있으면 그대로). 게시판 글 목록 응답에 `irobitTalk: null | { postId, title, commentCount, createdAt }` — 그 게시판의 가장 최근 IROBIT_TALK 글(고정 줄용).

**가젯 `IROBIT_TALK`** (홈, 휴대폰·PC)
- config `{ topics: [{ key: "COMMUNITY"|"AI_ROBOT"|"STOCK", boardIds: [long] }] }`. 기본: COMMUNITY=자유 게시판, AI_ROBOT=AI·로봇 게시판, STOCK=개미 광장. 관리자 가젯 설정 창에서 주제마다 게시판 여러 개 고르기.
- `data`: `{ initialTopic, topics: [{ key, board: { slug, name, nameEn }, post: { id, title, createdAt }, commentCount, recentAvatars: [{ nickname, avatarUrl }] (최근 댓글 쓴 회원 최대 3, 겹치지 않게), latestComment: null | { nickname, body(앞 80자), createdAt } }] }`. 질문 없는 주제는 빠짐, 하나도 없으면 `empty:true`. `initialTopic` = 가장 최근 글의 주제. 금지어 가림·차단 회원 가림은 기존 규칙대로. 캐시 `gadget.IROBIT_TALK` 60초(글·댓글 생길 때 비움은 선택).
- 답하기 = 기존 `POST /api/posts/{postId}/comments`(회원만, 100자).
- 기본 크기: 24칸 `w9 h7`, 12칸 최소는 기존 일정 가젯 수준.

**가젯 `STOCK_CHAT`** (PC 전용 — `mobile:false`)
- `data:null`(일정 가젯처럼 화면이 공개 API 직접): `GET /api/stock/chat/summary`(접속자 `online`·마지막 대화 시각) + 최근 메시지 3개(기존 `/api/stock/chat` 목록). config 없음. 기본 크기 `w9 h6`.

**홈 배치 마이그레이션**(shared V348~, 설치된 irobit 홈 · `HomeLayoutDefaults.irobit()` · 설치 프리셋 같은 값)
- PC: 뉴스 POST_LIST `x0 y3 w18` → `w9` · IROBIT_TALK `x9 y3 w9 h7` · STOCK_CHAT `x9 y10 w9 h6` · 인기글 그대로 `x18`.
- 휴대폰 `mobileOrder`: STOCK_STRIP → ECONOMY_SCHEDULE → IROBIT_TALK → 최신글 POST_LIST → GALLERY → 나머지 지금 순서(STOCK_CHAT 은 넣지 않음).
- 이미 같은 종류가 있으면 건너뛴다(다시 돌려도 안전).

**질문 후보** (shared 표 `irobit_talk_candidates`: id · source `AI`|`MEMBER` · topic(null 가능) · body(1~100자) · board_id(null 가능) · evidence jsonb(`[{postId,title,views}]`) · member_id(null 가능) · status `PENDING`|`HIDDEN`|`PUBLISHED` · post_id · created_at · updated_at)
- 공개 `POST /api/irobit-talk/suggestions` `{ body(1~100), postId? }` — 회원만, 하루 5개, `postId` 가 IROBIT_TALK 글이면 그 글의 주제·게시판을 붙인다. 201 `{ id }`.

**관리자** (`/api/admin/irobit-talk`, 권한 새 `IROBIT_TALK_READ`·`IROBIT_TALK_MANAGE`, 하이라이트와 같은 묶음 · 화면 `/content/irobit-talk` 메뉴 키 `irobitTalk` 하이라이트 아래 · admin 마이그레이션으로 저장 메뉴에 추가)
- `GET /current` → `[{ topic, board{id,slug,name}, post{id,title,createdAt,authorNickname} | null, commentCount, days }]`(IROBIT_TALK 가젯 config 의 주제·게시판 기준, `days` = 올린 지 날 수).
- `GET /candidates?source=ALL|AI|MEMBER&topic=&status=PENDING|HIDDEN&page=` → `{ items:[{ id, source, topic, body, board{id,slug,name}|null, evidence[], member{id,nickname}|null, createdAt }], total, counts{ all, ai, member } }`.
- `POST /candidates/{id}/publish` `{ body(1~100), boardId }` → 로그인한 운영자에 연결된 운영자 회원 계정 이름으로 그 게시판에 IROBIT_TALK 말머리 글 생성(제목=body, 본문=안내 문단), 후보 PUBLISHED · post_id 기록 → `{ postId }`. 연결 계정이 없으면 400. 게시판에 IROBIT_TALK 말머리가 없으면 400.
- `POST /publish` `{ topic, boardId, body }` — 후보 없이 바로 올리기(같은 규칙).
- `POST /candidates/{id}/hide` · `/unhide`.
- `POST /ai-drafts` `{ topic, boardId, days(1~7, 기본 1=어제 하루), sourceCount(1~10, 기본 5), count(1~5, 기본 3) }` → 기간(KST 어제 0시부터 오늘 0시까지, days 만큼 뒤로) 그 게시판 조회수 상위 글(공지·비밀·가려진 글·IROBIT_TALK 글 제외, 성인·익명 게시판은 400)을 근거로 기존 `AiLlmClient`(기본 모델·저장된 키)로 질문 후보를 만들어 PENDING 으로 넣고 돌려준다. 규칙은 이 문서 「관리자」 ③. 최근 30일 IROBIT_TALK 글 제목을 프롬프트에 넣어 겹치지 않게. 키·모델 없으면 400.
- `GET /history?page=` → 지난 IROBIT_TALK 글 `{ items:[{ post{id,title,createdAt}, board{slug,name}, topic, commentCount }], total }`.
- 매일 자동 초안 배치는 이번에 만들지 않는다(화면 스위치는 잠김 「나중에」).

## API 후보
- 공개: 홈 가젯 응답의 새 종류 `data` — 칩별 `{ topic, board {slug,name}, post {id,title,createdAt}, commentCount, recentAvatars[3], latestComment }`, 처음 칩. 홈 답하기 = 기존 댓글 쓰기 API(100자 검사는 서버). 질문 제안 `POST` (회원, 1~100자). 채팅 가젯 `data` — `{ online, lastMessageAt, messages[3] }`.
- 관리자: 지금 걸린 질문 3칸 조회 · 후보 목록/숨기기 · 후보 올리기(운영자 계정으로 글 생성) · AI 초안 만들기(동기 또는 작업) · 지난 질문 목록. 권한은 서버 `Permission`·`AdminScreenRegistry` 에서 하이라이트와 같은 묶음 후보.

## 추천대로 정한 것 (사용자 2026-12-14 「나머지는 추천대로」)
- 「N일째 그대로」 경고 = 올린 지 **3일** 이상.
- 댓글 100자 제한 = **말머리 공통 키 기준**. 「IROBIT 한 줄 토크」 말머리를 공지(`commonKey = NOTICE`)처럼 게시판 공통 말머리(예: `IROBIT_TALK`, 운영진 전용)로 만들고, 서버는 댓글을 쓸 때 그 글의 말머리 공통 키를 보고 100자를 검사한다. 홈 가젯도 이 공통 키로 질문 글을 찾는다(게시판마다 말머리 이름을 따로 맞출 필요 없음).
- AI 호출 = 기존 AI 회원·AI 기자가 쓰는 연결·모델을 그대로 재사용(새 키·새 연결 만들지 않음). 구체 클래스는 구현 때 확인.
- 「N명 대화 중」 = 주식 채팅에 접속자 수가 이미 있으면 그 값, 없으면 **최근 30분 동안 말한 사람 수**로 대신하고 문구는 「최근 30분 N명 참여」.

## 미확정
- 없음(구현하며 생기면 여기 적는다).
