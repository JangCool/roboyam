# 뉴스형 게시판 목록 — 계약

## 의도
뉴스 게시판 목록을 「제목 + 한 줄 요약 + 원문 보기」 카드로 보여 줘서 길게 읽지 않고 훑게 한다(사용자 2026-12-09 「뉴스 게시판 본문을 야선지지처럼 — 원문 보기 버튼 PRIMARY 강조, 제목과 내용 한 줄」).
**홈 가젯·글 본문(글 보기)은 바꾸지 않는다**(사용자 정정 2026-12-09 — 가젯은 기존 목록형, 글 본문 카드 템플릿은 해 본 뒤 원복). 게시판 목록 모양 하나(`NEWS`)를 더해 게시판 설정에서 고른다.

## 화면 경로
- user-web `/boards/{slug}` — 게시판 `layout` 이 `NEWS` 면 `BoardPostNews`(테마 슬롯 `postList:NEWS`). 글 상세 아래 목록(`detailList: LIST`)도 같은 부품(`useBoardListView`).
- admin-web 게시판 설정 「목록 모양」에 「뉴스형(제목 · 한 줄 요약 · 원문 보기)」.

## 카드 한 장(글마다, 1열)
- 윗줄: 칩(말머리·상태·19 — `PostRowChips`) · 출처 칩(출처 이름, 없으면 원문 주소의 도메인) · 날짜(사이트 날짜 표시 방식 `dateDisplay`).
- 굵은 제목(글 상세 링크 — 새 글·비밀글 표시는 다른 목록과 같은 `PostRowTitle`, 댓글 수는 아래 댓글 단추가 보여 주므로 제목 옆에는 없다).
- 한 줄 요약(말줄임, 마우스를 올리면 전체).
- 구분선 아래 [**원문 보기**(PrimeVue `Button` 기본 = 주 색상, 새 창, `rel="nofollow noopener noreferrer"`) · 링크 복사(이 글 주소, 토스트 — 게시판 설정 `newsCopyLink` 를 켰을 때만, 기본 끔)] …… 태그(앞 4개, 글자만 — 휴대폰 폭(sm 미만)에서는 숨김) · **댓글 단추**(맨 오른쪽, 말풍선 아이콘 + 댓글 수).
- 댓글 단추를 누르면 카드 아래로 그 글의 댓글을 펼친다(`BoardNewsComments` — 처음 펼칠 때 `GET /api/posts/{id}/comments` 한 번, 정렬은 보기 설정의 댓글 정렬, 여러 글 동시에 펼침 가능, 다시 누르면 접힘). 댓글 줄은 글 상세와 같은 `CommentItem`: 추천·비추천·**답글·고치기·지우기**는 그 자리에서(사용자 2026-12-09 — 비회원 댓글은 비밀번호 대화상자, 지우기는 확인 대화상자), 신고·공개 전 댓글 보기·고정 요청·제재는 글 상세의 그 댓글(`#comment-{id}`)로 옮겨 간다. 맨 아래 **새 댓글 입력**은 글 상세와 같은 `CommentForm`으로 목록에서 바로 쓴다(사용자 2026-12-09 「본문 화면으로 넘어가지 말고」) — 쓰기 제한 안내·AI 글 경고·익명 안내·막힌 까닭(로그인 단추)도 글 상세와 같고, 등록하면 댓글을 다시 읽어 단추 수를 맞춘다. 게시판 정보(판정 `viewer`)는 `useBoardListView` 의 `listExtra.board` 로 받는다. 모바일도 같은 동작.
- 원문 주소가 없는 글(회원 글 등)은 「원문 보기」 자리에 「글 보기」(글 상세).
- 고정 공지·전체 공지는 위에 한 줄씩(다른 모양과 같다). 숨긴 글·차단 글은 다른 모양과 같은 자리 표시. 한 줄 광고는 카드 사이 한 줄.
- 보기 전환 없음(카드형과 같다 — 관리자 화면은 끄기만, 서버 `BoardService.fixedLayout`). 핫딜 게시판은 `NEWS` 를 골라도 핫딜 목록으로 그린다.

## 데이터
- 게시판 글 목록 `GET /api/boards/{slug}/posts` 의 줄(`PostRowView`)에 `news`(게시판 `layout = NEWS` 일 때만, 숨긴 글·읽을 수 없는 비밀글 제외 — 그 밖은 응답에서 빠진다):
  `{ summary: string|null, sourceName: string|null, sourceUrl: string|null, tags: string[] }`
- `summary` = 본문 글자의 **첫 문장**(`PostSummaries.firstSentence` — 공백 정리, 앞 8자 안의 마침표 무시, 「3.5%」처럼 글자가 붙은 점은 문장 끝 아님, 최대 140자 + 「…」, 금지어 가림). 요약 칸을 따로 저장하지 않는다.
- `sourceName`·`sourceUrl` = 글 출처 칸(`posts.sources`)의 첫 http(s) 줄. `tags` = 글 태그 앞 4개.
- 쪽마다 글 본문·태그를 한 번씩 묶어 읽는다(다른 게시판은 질의 없음).

## AI 글 쪽(한 줄 요약이 되게)
- AI 기자 뉴스 글 프롬프트: 본문 **첫 문장**을 기사 전체를 한 문장(60자 안팎, 「~다.」)으로 줄인 요약으로 쓰게 했다(「○○에 따르면」 같은 출처 머리는 둘째 문장부터) — ai-news-reporter-contract.
- 속보 글은 본문이 곧 한 줄 요약(ai-news-reporter-contract 「속보」).

## 글 보기 핵심 포인트(2026-12-12)
- AI 기자 뉴스 글 상세(`GET /api/posts/{id}`)에 `keyPoints: string[] | null`(shared V328 `posts.key_points` — 한 문장 3개). 화면은 제목 아래·본문 위 「KEY POINTS / 핵심 포인트」 상자, null 이면 숨김. 목록 줄(`news`)에는 없다. 만드는 법·규칙은 ai-news-reporter-contract 「핵심 포인트」.

## 저장·설치
- shared V316: `ck_boards_layout` 에 `NEWS` 추가, `slug = news` 이고 아직 `LIST` 인 게시판을 `NEWS` 로.
- shared V323: `boards.news_copy_link`(기본 false) — 관리자 게시판 설정 「기본 정보 → 목록 모양」이 뉴스형일 때 토글(권한 `board.manage`). 공개 `BoardDetail.newsCopyLink`.
- 홈·라운지 가젯의 카드형 글 카드(`GadgetPostNewsCard`)에는 링크 복사를 두지 않는다(사용자 2026-12-11).
- 설치 프리셋 `irobit.structure.json` 의 뉴스 게시판 `layout: NEWS`, `view_toggle: false`.
- 허용 값의 원천: 서버 `BoardFields.LAYOUTS`(+ `LAYOUT_NEWS`).

## 미확정
- 기존 회원·AI 뉴스 글은 출처 칸이 비어 있으면 「글 보기」로 나온다(로컬 23건은 모두 출처 없음).
- 소모임 게시판은 `NEWS` 를 고를 수 없게 막지는 않았다(소모임 목록은 목록형으로 그린다).
