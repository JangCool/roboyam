# 편집기 자동 카드·빠른 넣기 계약 (시안 확정 2026-12-01 — 화면·서버 동시 구현)

**의도**: 글쓰기·댓글 편집기에서 툴바 버튼을 누르지 않고도 유튜브·링크·로보티콘을 넣는다. 주소를 붙여 넣으면 유튜브는 유튜브 블록, 다른 사이트는 섬네일 + 제목 + 요약 카드로 바뀌고, `/` 로 넣기 메뉴, `:` 로 최근 로보티콘 줄을 연다.
**시안**: https://claude.ai/artifact/DB6otkisS3TQi8Sca5aXCo

## 화면 (편집기 `apps-packages/rich-editor` — 글쓰기 + 댓글)
- **주소 붙여넣기 자동 변환**: 붙여 넣은 내용이 **주소 하나뿐**일 때만.
  - 유튜브 주소 → 기존 유튜브 블록(`youtubeBlock`). 틱톡·인스타그램 → 기존 `embedBlock`. (기존 유튜브 대화상자가 아는 주소 규칙 재사용)
  - 그 밖의 http(s) 주소 → **링크 카드**. 받는 동안 자리 표시(주소 한 줄 + 불러오는 중), 받으면 카드, 못 받거나 제목이 없으면 그냥 링크 글자.
  - 바뀐 직후 잠깐 안내 「카드로 바꿨어요 · 링크 글자로 되돌리기」(되돌리기 = Ctrl+Z 한 번과 같음).
  - 문장 속에 섞인 주소·여러 줄 붙여넣기는 지금처럼 그대로(뉴스 출처 자동 등록 `pasteSource` 와 부딪히지 않게).
- **「/」 넣기 메뉴**: 줄 맨 앞이나 띄어쓰기 뒤의 `/`. 항목 = 로보티콘 · 짤 · 사진 · 유튜브 · 링크 · 구분선(그 자리에서 쓸 수 없는 것은 숨김 — 예: 짤을 받지 않는 게시판, 사진 업로드 불가). 이어 친 글자로 거르기, ↑↓·Enter·Esc, 마우스 클릭. 고르면 `/거르기글자` 를 지우고 그 동작(로보티콘 = 툴바 「로보티콘」 버튼과 **같은 고르기 창**(이모지·짤·받은 팩 탭) 열기, 사진·유튜브·링크 = 기존 대화상자·업로드, 구분선 = 가로줄).
  - 데스크톱: 커서 아래 작은 목록. 모바일: 키보드 위 가로 큰 단추 줄.
- **「:」 최근 로보티콘 줄**: 줄 맨 앞이나 띄어쓰기 뒤의 `:`. 최근 쓴 이모지·로보티콘 줄 + 탭(최근 · 이모지 · 짤 · 받은 팩) + 「전체 ›」(= 같은 고르기 창). 누르면 `:` 를 지우고 그 자리에 넣음. **글자로 찾기(`:웃`)는 하지 않는다**(로보티콘 그림마다 이름이 없음 — 사용자 결정 2026-12-01, 후속 과제). `:` 뒤에 글자를 치면 줄을 닫는다(보통 글로).
- **글 보기 링크 카드**: 데스크톱 가로(왼쪽 사진 132px · 제목 1줄 · 요약 2줄 · 사이트 주소), 모바일 세로(위 사진 · 아래 글). 사진 없으면 글만 있는 작은 카드. 전체가 새 창 링크(`rel="noopener nofollow ugc"`), 사진은 `referrerpolicy="no-referrer"`·`loading="lazy"`.
- **떠 있는 서식 띠**(사용자 2026-12-18 「B로 개발해」, 시안 `design/floating-format-bar-mockup`): 글자를 고르면 데스크톱은 고른 글자 위 가운데(위가 화면 밖이면 아래), 휴대폰(좁은 화면·터치)은 고른 글자 아래(기본 복사 메뉴가 위에 뜬다). 단추 = 제목(본문·제목 2·제목 3) | 굵게·기울임·밑줄·취소선 | 블록(알림 상자 — 알림·팁·주의·확인·상자 풀기, 고급만. 사용자 「블록은 코드 블록이 아니라 메시지 블록」) | 글자색·배경색 | 링크 — 위 도구 모음과 같은 부품(`RichEditorToolbar floating`), 수준에 없는 것은 빠진다. 마우스로 끄는 동안·빈 선택·그림 고르기·코드 블록·넣기 메뉴가 열린 동안·초점이 나가면 숨긴다. 로보티콘 크기 띠는 emoticon-contract 10번.

## 저장 표식 (본문 HTML)
`<div data-link-card="" data-url="…" data-title="…" data-description="…" data-image="…" data-site="…"></div>` — 글 보기에서 `UtilRichBody.enhance` 가 카드로 그린다(유튜브 `data-youtube-id` 와 같은 방식). 칸 한도: url 2000 · title 200 · description 300 · site 100 · image 2000(https 만). 서버 저장 정화(sanitizer)가 이 표식·속성만 남기고 값 검사(url http(s), image https, 길이). 금지어는 title·description·site 도 저장 때·보여 줄 때 가린다.

## API
- `GET /api/link-preview?url=<인코딩한 주소>` (로그인 회원만, 아니면 401) → 200 `{ url, title, description, imageUrl, siteName }`(못 읽은 칸은 null, 페이지를 못 받으면 모두 null — 화면은 title 이 없으면 링크 글자로 둠).
  - 400 `VALIDATION` `fields.url`: http(s) 아님·사설/내부 주소·2000자 초과. 429 `LINK_PREVIEW_TOO_MANY`(회원당 분당 30).
  - 서버는 핫딜의 안전한 페이지 받기(`SafeDealPageFetcher` — 사설 IP 차단·시간·크기 제한)와 `OgParser`(og:title·og:description·og:image·og:site_name, 없으면 `<title>`·meta description)를 재사용. 같은 주소는 서버 메모리에 1시간 캐시.

## 미확정·후속
- 로보티콘 그림별 낱말 + `:낱말` 찾기(데이터 칸·입력 화면·기존 팩 채우기 필요).
- 외부 사진을 우리 저장소로 복사할지(지금은 원본 주소를 그대로 보여 줌).

## 서버 구현 결과 (2026-12-01)
- **API** `GET /api/link-preview?url=` (api 서버, `com.community.linkpreview`) — 로그인 아니면 401 `UNAUTHENTICATED`. 200 `{ url, title, description, imageUrl, siteName }`: `url` 은 요청 주소(앞뒤 공백 뗌, 리디렉션 뒤 주소 아님)라 늘 채워지고, 나머지는 못 읽으면 null(페이지를 못 받으면 넷 다 null). `siteName` 은 `og:site_name` 만(없으면 null — 화면이 호스트를 씀). 글자는 저장 정화와 같은 규칙으로 다듬어 내므로 그대로 표식에 넣어도 바뀌지 않는다. `Cache-Control: no-store`.
  - 400 `VALIDATION` `fields.url`(`linkPreview.url.invalid`): 비었음·http(s) 아님·2000자 초과·**처음 주소**가 사설/내부 IP. 리디렉션 뒤에 막힘·DNS 실패·시간 초과·HTML 아님은 200 + 빈 칸.
  - 429 `LINK_PREVIEW_TOO_MANY` + `Retry-After`: 회원당 분당 30(서버 메모리, 핫딜 link-check 한도와 같은 방식 — 캐시 적중도 셈).
  - 받기 = 핫딜 `DealPageFetcher`(`SafeDealPageFetcher`) 그대로 재사용, `OgTags` 에 `description` 칸 추가(`og:description` → `twitter:description` → `meta name=description`, 300자). 캐시 = 서버 메모리 LRU 2000개, 받은 결과 1시간 · 못 받은 결과 10분. 한 서버 동시 받기 8개(넘치면 기다리지 않고 빈 칸).
- **저장 정화** `RichText`(고급·댓글 수준 — 영상 표식과 같은 자리, 간단 수준은 버림): `data-link-card` + 5속성만 남기고 차례 고정. url http(s)·2000자(틀리면 카드째 버림), image https·2000자(틀리면 속성만 뺌), title 200·description 300·site 100(공백 정리 뒤 자름). 영상 속성이 같이 있으면 영상 표식이 남는다.
- **금지어**: 거부 방식은 카드의 주소·제목·요약·사이트도 검사(`ContentBody.wordsHaystack`), 가림은 저장 때(`ContentBody.masked`)·보여 줄 때(`BlockedWordMask.html`) 모두 `RichText.maskLinkCards` 로 제목·요약·사이트를 가린다(주소·사진 그대로).
- **세기**: 영상 개수에 세지 않음. **링크 수에는 카드 1개 = 링크 1개**(비회원·새내기 링크 한도를 카드로 우회하지 못하게). 보이는 글자(길이·요약·검색)에 들지 않음. 댓글은 카드만 있어도 받음(영상만 있는 댓글처럼). 글은 기존대로 보이는 글자 10자 이상 필요.
- **섬네일**: 카드 사진은 글 섬네일로 쓰지 않음(외부 사진 — `PostThumbnails` 는 이미지·유튜브 표식만 봄, 바꾼 것 없음).

## 화면 구현 결과 (2026-12-01)
- **편집기 레이어**(`apps-packages/rich-editor`): `RichEditor` 에 `linkPreview`(미리보기 함수 — 주면 `linkCard` 노드 켜짐)·`quickInsert`(`{ emoticon, jjal }` — 「/」·「:」 켜짐) 속성, `quickPicker(tab, anchor)` 이벤트, `#quickEmoticons` 칸(`take`·`openAll`·`close`·`mobile`) 추가. 새 의존성 없음(ProseMirror 플러그인·장식으로 직접).
  - 붙여넣기: 주소 하나 + 고른 글자 없음일 때만. 유튜브·치지직·SOOP·틱톡·인스타 → 고급은 늘 영상 블록, 댓글은 기존 `videoLinks` 한도대로(영상 주소는 링크 카드로 만들지 않음). 그 밖 → 링크 글자로 먼저 넣고 옆에 「미리보기 불러오는 중…」(장식, 저장 안 됨) → 제목 있고 글자가 그대로면 카드로 바꿈(따로 기록해 **Ctrl+Z 한 번 = 링크 글자**) + 카드 아래 6초 안내 「카드로 바꿨어요 · 링크 글자로 되돌리기」(다음에 글을 고치면 닫힘).
  - 카드 노드 = atom·내용 없음 빈 `div` 표식(빈 칸은 속성 생략), 고르기·✕ 지우기·끌기. 모양은 글 보기와 같은 `UtilRichLinkCard.build`(`rt-link-card`, 사이트 이름 없으면 호스트).
  - 「/」: 줄 맨 앞·띄어쓰기 뒤에서 **친** `/` 만(붙여넣기·코드 안·커서 이동으로는 안 열림). 항목 로보티콘·짤·사진·유튜브·링크·구분선, 못 쓰는 것 숨김(짤 = 게시판 짤 허용, 사진 = 올리기 허용, 유튜브 = 고급, 구분선 = 고급·문서 — StarterKit `horizontalRule` 이 그때만 켜짐 → **댓글·간단 글엔 구분선 없음**). 거르기는 이름 + 찾기 낱말(한·영), 조합 중 한글 낱자도 맞춤. ↑↓·Enter/Tab·Esc·클릭, `role="listbox"`/`option` + 에디터 `aria-activedescendant`·`aria-controls`. 데스크톱 = 커서 아래 상자, 모바일(`max-width:767px` 또는 `pointer:coarse`) = 키보드 위(visualViewport) 가로 큰 단추 줄(body 로 옮김).
  - 「:」: 같은 여는 규칙, `:` 뒤에 글자를 치면 닫힘, Esc 닫힘.
  - 글 보기 `UtilRichBody.enhance`: `div[data-link-card]` → 새 창 `a`(`rel="noopener nofollow ugc"`), 사진 `referrerpolicy="no-referrer"`·`loading="lazy"`, 못 받으면 글만. 데스크톱 가로(사진 132px)·모바일 세로.
  - `UtilRichText`: 카드 = 링크 1개(`linkCount`), 카드만 있어도 내용 있음(`hasContent`), 글자 수에서 빠짐(빈 블록이라 원래 0), 평문 바꾸기에선 주소 한 줄.
- **user-web**: `useLinkPreviewApi`(`GET /api/link-preview`) + `useEditorLinkPreview`(비회원은 묻지 않음, 어떤 실패든 null → 링크 글자). 글쓰기는 **고급 수준만** `linkPreview`(간단 수준 글은 서버가 카드를 버림), 댓글은 늘. 「/」 로보티콘·짤 = 툴바와 같은 `EmoticonPicker`(새 `show(tab, anchor)` — 데스크톱 팝오버는 커서 자리, 짤은 짤 탭으로). 「:」 줄 = 새 `EmoticonQuickBar`(최근 · 이모지 · 짤 · 받은 팩 · 전체 ›). 최근 = `useRecentEmoji` 에 이모지·로보티콘 섞은 `mixed`(이 기기 localStorage `irobit.robotikon.recent`, 고르기 창에서 넣어도 쌓임).
- 판단·가정: 운영자 회원 계정의 「가지지 않은 판매 중 팩」은 「:」 줄 탭에 넣지 않음(고르기 창 「전체 ›」에는 있음). 주소를 문장 가운데 붙여도 카드가 되면 문단이 나뉨(되돌리기로 복구). 관리자 앱 편집기는 그대로(속성 안 줌).
