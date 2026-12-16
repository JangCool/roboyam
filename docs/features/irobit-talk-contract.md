# IROBIT 한 줄 토크 계약 (시안 확정 2026-12-14 — 화면부터 구현)

**의도**: 홈이 정보 가젯판(시세·일정·뉴스)만으로 보여서 사람 목소리가 없다. 아이로빗이 매번 질문 하나를 던지고, 회원이 한 줄(댓글)로 답하는 「IROBIT 한 줄 토크」를 홈 첫 화면에 둔다. 질문은 각 게시판의 운영자 글이라 게시판 글을 빼앗지 않고 게시판으로 이어 준다.
**시안**: `design/mobile-home-people-first-mockup/shots/` (커밋 안 함) — 휴대폰 `talk-irobit-en.png`·`talk-chip-sizes.png`(가운데 크기)·`final-flow-irobit-asks.png`(목록·글 흐름, 이름만 옛것), PC `desktop-talk-lower-abc.png`(B), 관리자 `admin-irobit-talk.png`.

## 이름·모양
- 이름 **IROBIT 한 줄 토크**(영문 IROBIT). 좁은 칩(게시판 목록 고정 줄)만 로봇 그림 + 「한 줄 토크」.
- 색 주황 `#d97706`(공지 파랑과 구분). 아이콘은 사이트 로고 로봇(`/brand/irobit-logo-ko-light.svg#symbol`).
- 주제 칩 셋: **커뮤니티 · AI·로봇 · 주식**. 칩 크기 글자 10.5px · 안 여백 2/5px · 간격 2px · 높이 18px, 누르는 영역은 보이지 않게 위아래로 넓힌다. 제목 자간 -0.02em — 폭 360에서도 제목이 안 잘린다(그보다 좁으면 말줄임).
- 넘기기: 본문을 왼쪽→오른쪽으로 끌면 다음 주제, 반대로 끌면 이전 주제(사용자 2026-12-15, 끝에서 처음으로 돈다). 점(지금 것은 길쭉한 주황 16px, 나머지 6px 회색 — 사용자 2026-12-16 시안 C, design/talk-swipe-hint-mockup) — 답하기 칸 아래 가운데(PC 도 아래 — 사용자 2026-12-16 「점 위치는 아래」, 그래서 PC 격자는 질문을 한 줄 말줄임으로 · 간격을 조금 좁혀 칸 안에 든다. PC 는 답하기 칸과 점 사이 14px(사용자 「입력 영역과 여백을 좀 늘려」, 카드 아래 여백은 그대로)) — 누르면 그 주제로, 주제가 하나면 없다. 격자(PC)는 남는 높이를 답 줄과 답하기 칸 사이에 두어 답하기 칸이 카드 아래 끝에 붙는다. 답하기 칸 높이 36px(2026-12-16, 40 → 36). 「‹ 1/3 ›」(시안 B)는 써 보고 버림. 질문 위 「{게시판} · 답은 댓글로 달려요」 줄은 한때 뺐다가 원복(아래 「본문」).

## 홈 가젯 (새 가젯 종류, 휴대폰·PC 같은 모양)
- 머리: 로봇 아이콘 + 「IROBIT 한 줄 토크」 + 오른쪽 칩 셋. 처음 고른 칩 = **가장 최근에 올라온 질문의 주제**. 칩을 누르면(PC 는 마우스를 올려도) 그 주제 질문으로 바뀐다.
- 본문: 질문 위 회색 작은 줄 「{게시판 이름} · 답은 댓글로 달려요」 — 게시판 이름만 게시판 표시색 굵게(메뉴 색 점과 같은 출처, 색이 없으면 한 줄 토크 주황; 사용자 2026-12-16, 뱃지로 바꿔 봤다가 원복) → 굵은 질문(16px, 모바일 두 줄 · PC 한 줄 말줄임)
- 답하기: 회원은 바로. **비회원도 그 게시판이 비회원 댓글을 받으면**(게시판 「댓글 쓰기 등급」 = 비회원) 칸을 누를 때 아래에 이름·비밀번호(+ 자동입력 방지)가 펼쳐져 거기서 단다(세션 결정 2026-12-14, 사용자 「가젯 안에 펼치기」). 비회원 답은 게시판의 비회원 댓글 공개 지연(기본 180분)을 그대로 따른다(사용자 「그대로 3시간 뒤」) — 칸 아래·올린 뒤 「N시간 뒤에 보여요」 안내, 가젯의 답 수·최근 답은 덮지 않는다. 비회원 댓글을 막은 게시판이면 로그인 안내. 이모지 단추는 비회원도 연다(이모지만 — 로보티콘 팩은 회원 것, 사용자 2026-12-14). 홈에서 바로 댓글이 달린다(100자).
- 질문은 **새 질문이 올라오기 전까지 유지**. 칩의 질문이 없으면 그 칩은 숨긴다(셋 다 없어도 가젯 자리는 두고 「아직 올라온 질문이 없어요」 안내 — 사용자 결정 2026-12-14).

## 홈 위 시트 (사용자 시안 확정 2026-12-15 A′ — 글 상세 대신)
- 가젯의 질문 제목 · 「답 N」을 누르면 글 상세로 가지 않고 홈 위에 시트(모바일 아래에서 올라옴 86dvh · PC 가운데 480px). 주소 `?talk={postId}` — 뒤로 가기로 닫힘, 가운데 클릭 · 새 창은 글 상세 그대로. 시안 `design/irobit-talk-sheet-mockup/shots/`(커밋 안 함).
- 「질문에 답이 달리는」 모양(채팅방처럼 보이지 않게): 로봇 질문 말풍선 → 답한 회원 · 「답 N」 · 정렬(최신 · 오래된 — 서버가 공감순을 안 줌) → 질문에서 내려오는 주황 선에 답 카드(아바타 · 닉네임 · 「나」 · 시간 · ♡). 아래 고정 「‹ 지난 토크」(그 게시판의 한 줄 토크 말머리 목록) · 「할 말이 많다면 {게시판}에 글로 쓰기 ›」 + 한 줄 답하기(가젯과 같은 부품 `IrobitTalkAnswerForm`).
- 머리 아이콘 바탕은 홈 가젯 제목 아이콘과 같다(`gadget-icon` soft). 날짜 구분선 · 「N명 보는 중」은 없다(서버에 값 없음).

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
- `data`: `{ initialTopic, topics: [{ key, board: { slug, name, nameEn }, post: { id, title, createdAt }, commentCount, recentAvatars: [{ nickname, avatarUrl }] (최근 댓글 쓴 회원 최대 3, 겹치지 않게), latestComment: null | { nickname, body(앞 80자), createdAt } }] }`. 질문 없는 주제는 빠짐, 하나도 없으면 `empty:true`. `initialTopic` = 가장 최근 글의 주제(화면은 처음 칩을 올라온 주제 중 무작위로 고르고, 이 값은 고를 수 없을 때만 쓴다 — 사용자 2026-12-14). 금지어 가림·차단 회원 가림은 기존 규칙대로. 캐시 `gadget.IROBIT_TALK` 60초(글·댓글 생길 때 비움은 선택).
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

### 서버 구현 결과 (2026-12-14 — 위 계약을 구현하며 정한 것)
- **말머리 칸**: `board_prefixes.common_key` 가 varchar(10)이라 `IROBIT_TALK`(11자)가 안 들어가 shared **V348** 이 varchar(20)으로 넓히고 CHECK 에 `IROBIT_TALK` 를 더했다. 관리자 게시판 저장은 TRIAL 처럼 켜고 끄기만(다시 넣기는 「unknown」).
- **글 목록 `irobitTalk`**: 게시판에 IROBIT_TALK 말머리(꺼진 것 포함)가 있을 때만 읽는다. 쪽·말머리·검색 거르기와 무관하게 늘 그 게시판의 가장 최근 보이는 질문 글(지우지 않음·숨기지 않음·비밀·19금·소모임 글 아님), 제목은 금지어 가림. `prefix.commonKey` 는 글 상세·목록 줄·프로필 글 줄에 모두 나온다.
- **가젯 config `topics`**: `boardIds` 는 게시판 ID **글자**로 저장·응답한다(글자·숫자 둘 다 받는다). 주제 줄이 없거나 빈 배열이면 기본 게시판(자유 · AI·로봇 · 개미 광장 — slug 로 찾음)을 쓴다. 관리자 홈 구성 저장은 IROBIT_TALK 가젯의 `topics` 가 없거나 비었으면 기본 게시판 ID 로 채워 저장한다(편집기에서 새로 넣은 가젯). 보낸 `topics` 는 통째로 바꾸며 주제 키 겹침·없는 게시판·질문을 둘 수 없는 게시판(성인 전용·익명·모든 글 비밀·꺼짐·일반 아님)은 400 `config.topics`. 기본 배치(`HomeLayoutDefaults`)는 게시판 ID 를 몰라 `topics` 없이 두고, 설치 프리셋·V349 는 실제 ID 를 적는다.
- **가젯 data**: 질문 글은 그 주제 게시판들의 **켜진** IROBIT_TALK 말머리 글. `recentAvatars` 는 최근 댓글 30개에서 회원만(비회원 답 제외), `latestComment` 는 가장 최근 보이는 댓글(비회원이면 비회원 이름). 보는 사람이 차단한 회원의 아바타·답(또는 차단 단어가 든 답)은 회원 덧입힘이 뺀다. 질문 글을 새로 올려도 캐시(60초)는 비우지 않는다.
- **`GET /api/stock/chat/summary`**: 선택 칸 `lastMessageAt`(가리지 않은 마지막 메시지가 올라온 시각 — 메시지 ID 의 시각, 없으면 null)을 더했다.
- **홈 배치 마이그레이션**: shared **V349**(V348 은 말머리·후보 표·권한). 저장한 irobit 홈에 IROBIT_TALK·STOCK_CHAT 이 각각 없을 때만 넣는다. 뉴스가 `x0 w18`(24칸)이면 위 자리, 아니면 배치 맨 아래에 나란히. 휴대폰 차례는 IROBIT_TALK 을 이번에 넣었을 때만 고친다. 지금 채팅 중의 「더 보기」는 비워 둔다(화면이 정한다).
- **제안 `POST /api/irobit-talk/suggestions`**: 비로그인 401, 1~100자 아니면 400 `VALIDATION`(fields.body), 하루(한국 시각) 5개 넘으면 429 `IROBIT_TALK_SUGGESTION_LIMIT`. `postId` 의 주제는 지금 홈 IROBIT_TALK 가젯 설정 기준(그 게시판이 든 첫 주제). `postId` 가 한 줄 토크 글이 아니면 무시한다(오류 아님).
- **관리자 오류 코드**: 연결 계정 없음·멈춤 400 `IROBIT_TALK_WRITER_NOT_LINKED` · 게시판 틀림/말머리 없음·꺼짐 400 `VALIDATION`(fields.boardId) · 질문 길이 400 fields.body · 주제 400 fields.topic · 후보 없음 404 `IROBIT_TALK_CANDIDATE_NOT_FOUND` · 올린 후보 숨기기·숨긴 후보 올리기 등 409 `IROBIT_TALK_CANDIDATE_STATE`(이미 그 상태로 숨기기·되살리기는 그대로 204) · AI 키·모델 없음 400 `IROBIT_TALK_AI_UNAVAILABLE` · AI 호출 실패·쓸 만한 줄 없음 503 `IROBIT_TALK_AI_FAILED` · 그 기간 근거 글 없음 400 fields.days · days/sourceCount/count 범위 400 그 칸.
- **관리자 응답**: 목록 `page` 는 0부터, 한 쪽 20줄. `/ai-drafts` 응답은 만든 후보 배열(후보 목록 `items` 줄과 같은 모양). `hide`·`unhide` 는 204. `/current` 의 `days` 는 한국 시각 날짜 차이(오늘 올렸으면 0), 질문이 없는 주제는 `post:null`·`board` = 그 주제 첫 게시판(없으면 null). `/history` 는 모든 게시판의 IROBIT_TALK 글(최신순), `topic` 은 지금 가젯 설정 기준(어느 주제에도 없는 게시판이면 null). 올린 글은 평문(TEXT), 제목 = 질문, 본문 = 「한 줄로 답을 남겨 주세요. 답은 댓글로 달리고 100자까지 쓸 수 있어요.」
- **권한**: `irobit-talk.read`·`irobit-talk.manage`(축·종류는 하이라이트와 같음). V348 이 지금 `highlight.read`/`highlight.manage` 를 가진 운영자 역할에 함께 준다. 설치 프리셋의 운영자 역할 권한 줄(`role_permissions`)에는 더하지 않았다(V342 선례) — 새 설치의 프리셋 역할은 관리자 화면에서 켠다.

## 질문 아바타 줄 (사용자 2026-12-17 「제목 줄 안으로 개발」)
- 질문마다 운영자가 「아바타 줄」을 붙일 수 있다 — 예: 「꿈꾸던 어른이 되었나요?」에 [청년 남·여] › [중년 남·여] › [노년 남·여](`basic-adult-*` · `job-middle-aged-*` · `job-grandpa`/`job-grandma`).
- 가젯: 질문 제목과 **같은 줄** 오른쪽에 26px(제목이 줄어들어 말줄임). 새 줄을 만들지 않는다 — 카드 높이가 고정이라 답하기 칸이 밀리면 안 됨(사용자 「영역이 밀려나면 안되지」; 「답 0」 줄 18px 안·글 본문 그림 안은 버림). 시안은 운영 홈 위 DOM 만 바꿔 캡처.
- 값: 묶음(단계) `string[][]`(아바타 카탈로그 ID) — 묶음 1~4 · 묶음마다 1~3 · 합쳐 6 이하 · 올린 그림·움직이는 아바타 제외, 묶음 사이 「›」. 표 `irobit_talk_question_avatars`(V358, post_id 기준, FK 없음).
- 관리자: 「지금 홈에 걸린 질문」 칸의 「아바타 줄」 → `PUT /api/admin/irobit-talk/questions/{postId}/avatars {groups}`(`[]` = 지움, irobit-talk.manage). 가젯 data `post.avatarGroups`(그림 주소).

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

## 사용자 결정 2026-12-14
- 홈 가젯 처음 칩 = 올라온 주제 중 무작위(볼 때마다), 질문 제목은 두 줄까지 말줄임.
- 글 목록 가젯의 최신글(sort LATEST, 태그 탭 포함)에는 한 줄 토크 질문 글(말머리 공통 키 IROBIT_TALK, 꺼진 말머리 포함)을 뺀다 — 홈 한 줄 토크 가젯이 따로 보인다.
- 답 칸 왼쪽 앞에 이모지·로보티콘 단추(짤 없음 — 로보티콘은 토큰 `:emo-ID:` 로 들어가 칸 아래 칩으로 보이고, 토큰 글자도 100자에 센다). 주식 칩이면 불장콘이 이모지 바로 옆. 질문 글 상세의 한 줄 답 칸도 같은 고르개. 가젯의 최근 답 한 줄은 토큰을 「(이모티콘)」으로. 손님은 누르면 로그인 안내.
