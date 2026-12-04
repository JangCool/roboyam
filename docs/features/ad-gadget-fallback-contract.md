# 광고 가젯 「광고가 없을 때」 계약 (시안 확정 2026-12-02 — 화면·서버 동시 구현)

**의도**: 광고 가젯(홈·가젯 페이지 격자의 `AD`)에 걸린 광고가 없을 때 지금은 가젯이 숨고 아래 가젯이 올라온다. 운영자가 가젯마다 「숨기기 · 자리 비워 두기 · 대신 보일 내용」을 고르게 해 레이아웃이 비거나 흔들리지 않게 한다.
**시안**: https://claude.ai/artifact/H41YL8J1H6vLEGcY12mwbN

## 설정 (AD 가젯 config, 관리자 가젯 설정 창)
- `whenEmpty`: `HIDE`(기본 — 지금과 같다, 값이 없는 기존 가젯도 HIDE) · `KEEP`(자리 비워 두기 — 레이아웃 칸만큼 빈 칸) · `FALLBACK`(대신 보일 내용).
- `fallback` (FALLBACK 일 때만): `{ kind, ... }`
  - `ABOUT` — **사이트 소개 배너**(기본으로 만든 그림 배너: 사이트 로고·이름·한 줄 소개 + 「사이트 소개 보기」, 누르면 `/about`). 올릴 그림 없음(사용자 2026-12-02 「사이트 소개로 가게 하는 이미지」).
  - `QUIET` — **차분한 배너**(자리 채움용: 가젯 카드와 같은 흰 바탕·테두리 + 옅은 점 무늬 + 선 로봇 + 흐린 사이트 이름·한 줄 소개, 누를 수 없음 · 읽기 도구에 감춤 `GadgetQuietBanner`). 올릴 그림 없음(사용자 2026-12-04 「광고 하기 전까지 자리 채움용 — 튀지 않게, 바탕은 하얀색」, 「빈 광고 배너 2개 선택」).
  - `IMAGE` — 운영자가 올린 배너 그림(`imageFileId`, 기존 광고·하이라이트 이미지 올리기 방식) + `href`(누르면 갈 곳, 비우면 누를 수 없음 — 사이트 안 경로 `/…` 또는 https).
  - `TEXT` — 안내 문구 `text`(1~40자) + `href`.
  - `POST` — 글 하나 자동: `source` = `HIGHLIGHT`(그 화면 하이라이트 곳에서 지금 다른 하이라이트 가젯에 안 보이는 것 중 첫째, 없으면 첫째) · `NOTICE`(최신 공지 1개). 띠 모양(가로로 긴) 칸은 제목 한 줄, 상자 모양 칸은 사진 + 제목.
- 대신 보이는 내용에는 「광고」 표시를 붙이지 않는다. 광고가 걸리면 광고가 먼저다.

## 공개 화면
- 광고가 없을 때: HIDE = 숨김(아래 가젯이 올라옴, 지금) · KEEP = 칸만큼 빈 자리(카드 없이 투명) · FALLBACK = 칸 안에 대신 보일 내용(칸 높이 그대로, `boxHeight` 규칙 — 정한 높이보다 줄지 않음).
- 모바일 한 줄 배치도 같다(KEEP 은 모바일에서는 숨김 — 한 줄에 빈 칸은 의미 없음).

## 이번 배포에서 정하는 값
- 운영 홈(irobit 테마)의 「상단 띠 배너」(AD, 홈 가젯) 하나만 `whenEmpty=FALLBACK, fallback.kind=ABOUT` 로 둔다(사용자 「해당 영역에만」). 다른 광고 가젯은 HIDE 그대로.
- 운영 알뜰구매(`/p/deals`) 회원장터 아래 「네모 광고」는 `fallback.kind=QUIET`(2026-12-04).

## 화면 구현 결과 (2026-12-02, 서버 결과에 맞추기 전)
- **관리자**: 가젯 설정 창(⚙) 「내용」 탭 — 배너 유형 아래 「광고가 없을 때」 라디오 셋 + FALLBACK 이면 「대신 보일 내용」(사이트 소개 · 차분한 배너 · 그림 배너 · 안내 문구 · 글 하나). 칸 읽기·저장 모양은 `UtilGadgetConfig`(`whenEmpty` 늘 · `fallback` 은 FALLBACK 일 때만, 종류가 쓰는 칸만 — IMAGE `imageFileId`·`href` / TEXT `text`·`href` / POST `source` / ABOUT·QUIET 칸 없음, 빈 `href` 는 null). 그림은 고르는 즉시 파일 API 로 올림(쓰임 `UtilGadgetConfig.AD_FALLBACK_IMAGE_PURPOSE` — 지금 `HIGHLIGHT_IMAGE`). 미리보기는 관리자 응답 `fallback.imageUrl` 이 있으면 씀. 「숨기기」가 아니면 「노출」 탭의 옛 「비었을 때」(자리 남기기·광고 문의)는 잠근다.
- **공개 화면**: 응답 읽기는 `UtilAdFallback.read(config, 서버 data)` 한 곳 — 모드는 `data.whenEmpty`(서버 판정, 없으면 `config.whenEmpty`), 내용은 `config.fallback` 에 `data.fallback`(있으면 이김)을 겹쳐 `kind`·`href`·`text`·`imageUrl`·`post { id, title, imageUrl, source }` 를 읽는다(글 주소 `/posts/{id}`). 못 그리면 HIDE. 관리자 미리보기(저장 전)는 서버 `data` 가 저장된 값이라 모드가 저장 값을 따른다. KEEP = 투명 빈 칸(한 열에서는 감춤), FALLBACK = `GadgetAdFallback`(칸 높이 그대로 — 내용은 칸을 채우는 겹, 재는 높이는 최소 받침만).
- **사이트 소개 배너**(`GadgetAboutBanner`): 주 색상 바탕(다크는 어두운 면에 섞음) · 점 무늬 + 작은 로봇 선 그림 · `SiteBrand` + 슬로건(없으면 「AI와 로봇, 우리가 함께 만드는 작은 이야기」) + 「사이트 소개 보기 ›」, 전체 `/about` 링크. 칸 크기 컨테이너로 띠(한 줄) · 상자(세로 가운데, 높이 9rem 이상 · 3:1 이하) · 좁은 띠(알약 → ›).

## 미확정
- 사이트 소개 배너의 한 줄 소개 문구 = 사이트 설정의 사이트 설명(있으면) 또는 기본 문구.
- 서버와 맞출 자리: 공개 응답의 그림 주소·고른 글 칸 이름과 위치(`config.fallback` 인지 `data.fallback` 인지) · 그림 올리기 쓰임(purpose) · 관리자 응답의 저장된 그림 미리보기 주소.

## 서버 구현 결과 (2026-12-02, shared V287)
- **설정(AD 가젯 `config`)** — 관리자 홈·가젯 페이지 배치 저장(`GadgetPatches` → `GadgetLayoutWriter`). 칸 정본 `GadgetConfigs`(`WHEN_EMPTY`·`FALLBACK_*`·`adWhenEmpty`·`adFallback`).
  - `whenEmpty`: `HIDE`·`KEEP`·`FALLBACK`(없거나 모르는 값 = HIDE). 틀리면 400 `fields.gadgets[i].config.whenEmpty`.
  - `fallback`: 저장 결과의 `whenEmpty` 가 FALLBACK 일 때만 보고 저장한다(다른 값이면 보낸 `fallback` 은 버리고 저장된 것은 그대로 둔다). 보낸 것은 통째로 바꾼다. FALLBACK 인데 보낸 것도 저장된 것도 없으면 `config.fallback`.
    - `{kind:"ABOUT"}` · `{kind:"QUIET"}` · `{kind:"IMAGE", imageFileId, href}` · `{kind:"TEXT", text, href}` · `{kind:"POST", source:"HIGHLIGHT"|"NOTICE"}` — 오류 칸 `config.fallback.kind|imageFileId|text|href|source`.
    - `imageFileId`: `POST /api/admin/files` multipart `file` + `purpose=GADGET_IMAGE`(권한 `layout.settings`, PNG·JPG·GIF·WEBP 2MB — 하이라이트 이미지와 같은 검사) → 201 `{id}`. 저장하면 서버가 파일에서 `imageUrl` 을 채워 넣고(보낸 주소는 버림) 파일을 IN_USE 로(안 쓰면 「올리다 만 파일 정리」가 지움).
    - `text`: 앞뒤 공백 뗀 1~40자, 제어 문자 없음. `href`: 선택 — 없음·null·빈 글자 = 누를 수 없음(null 로 저장), 있으면 `/…`(사이트 안, `//` 금지) 또는 `https://…`(메뉴 외부 링크 `MenuRules.hrefProblem` 과 같은 규칙).
  - 편집기 읽기(`GET` 배치의 가젯 `config`): AD 는 `adType`·`whenEmpty`·`fallback`(다듬은 값 또는 null — IMAGE 면 `imageFileId`·`imageUrl`·`href`).
- **공개 응답**(`GET /api/home/gadgets` · `/api/pages/{key}` · `/api/boards/{slug}/layout` 의 AD 가젯): `empty:false` 그대로, `data` 가 null 이 아니라
  `{ whenEmpty: "HIDE"|"KEEP"|"FALLBACK", fallback: null | { kind, imageUrl, href, text, post } }`.
  - `ABOUT`·`QUIET`: 다른 칸 null(화면이 사이트 설정으로 그림). `IMAGE`: `imageUrl`·`href`(null=누를 수 없음). `TEXT`: `text`·`href`.
  - `POST`: `post = { id, title, imageUrl, href:"/posts/{id}", source:"HIGHLIGHT"|"NOTICE", boardName, boardNameEn }`, `fallback.href` = `post.href`. `title` 은 금지어 가림(공지 글은 그대로) — 하이라이트면 운영자 노출 제목(없으면 글 제목), `imageUrl` 은 운영자 대표 이미지 → 글 썸네일 → null.
    - HIGHLIGHT: 화면의 하이라이트 곳(홈 `home` · 가젯 페이지 그 키(팁 페이지는 `tips`) · 게시판 레이아웃 `home`)에서 노출 중인 것 중, 같은 화면에서 그 곳을 보이는 하이라이트 가젯의 가장 큰 `count` 다음 것(모자라면 첫째).
    - NOTICE: 공지 게시판(slug `notice`, 켜짐·소모임 아님) 최신 글 1개.
  - 설정이 FALLBACK 이어도 그릴 것이 없으면(글 없음·설정 틀림) `whenEmpty:"HIDE"`, `fallback:null` 로 낸다 — 화면은 `data.whenEmpty` 만 보면 된다.
  - 캐시 `gadget.AD`(120초, 하이라이트·공지 저장과 게시글 조치 때 비움). 한 줄 광고(`AD_TEXT_LINE`)는 `data:null` 그대로.
- **이번 배포 값**: shared V287 — 설치된 DB 의 irobit 홈(page_id null·게시판 레이아웃 아님) AD 「상단 띠 배너」 config 에 `whenEmpty` 가 없을 때만 `{"whenEmpty":"FALLBACK","fallback":{"kind":"ABOUT"}}` 를 더함(+ 파일 용도 CHECK 에 `GADGET_IMAGE`). 설치 프리셋 `irobit.structure.json` 그 줄과 코드 기본 배치 `HomeLayoutDefaults.irobit()` 도 같은 값.
