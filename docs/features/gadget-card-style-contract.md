# 가젯 유형(기본형·카드형) · 주식 띠 가젯 계약

## 의도
- 사이트 테마를 새로 만들지 않고, **가젯마다 유형**(기본형 / 카드형)을 둔다. 기존 모양(기본형)도 계속 고를 수 있다(사용자 2026-12-10 「가젯 자체가 테마를 가지게 — 가젯도 유형이 있어야지」).
- 유형은 모든 화면의 설정이지만 카드 모양은 지금 모바일(한 열)에만 있다 — PC 격자는 기본형 모양 그대로(사용자 2026-12-10 「모두 적용하지만 현재 카드 화면은 모바일만」).
- 홈 뉴스 위에 불장연구소 주식 정보(코스피200 추정 + 공포·탐욕)를 한 줄로 보이는 새 가젯 「주식 띠」(`STOCK_STRIP`).

## 화면 경로
- 공개: `/`(홈) · `/p/{key}`(가젯 페이지). 관리자: `/settings/theme` 배치 편집 → 가젯 ⚙ 「내용」 탭 맨 위 「가젯 유형」.

## 가젯 유형 `config.cardStyle`
- `BASIC` 기본형(처음값 — 저장하면 키를 지운다) · `EACH` 카드형(글·항목마다 카드) · `ONE` 카드형(가젯 하나를 카드 한 장, 목록은 그대로).
- 대상 종류: POST_LIST · HIGHLIGHT · GALLERY · POINT_GAMES · GROUPS · HOT_DEALS. 목록 밖 값은 `400 gadgets[i].config.cardStyle`.
- 그리기: user-web `UtilGadgetNewsCard`(한 열에서만) — 글 카드 `GadgetPostNewsCard`, 한 장 상자는 글 목록이 직접 · 그 밖은 `GadgetFrame` `boxed`. 핫딜 카드형은 윗줄 [배지 · 가게 …… 날짜] → 사진 + 제목·가격.

## 주식 띠 `STOCK_STRIP`
- 한 줄: 🔥 제목(기본 「불장연구소」) | 해·달 · 코스피200 추정 값 · 등락률 | 공포·탐욕(코스피 자체 지수) 값 · 단계 › — 누르면 `/stock`.
- 설정 없음, 공개 응답 `data: null`, 머리 처음부터 숨김, 최소 3×2(12칸 기준), 아이콘 `pi-chart-line`.
- 값은 화면이 `GET /api/stock/day`·`/night`·`/sentiment` 로 받는다(1분마다, 창이 보일 때만). 주간·야간은 불장연구소 카드와 같은 규칙(`UtilStock.autoSession`). 못 받았거나 기준이 없으면 「—」(가짜 숫자 금지).

## 운영 데이터(shared V320)
- irobit 테마의 홈·가젯 페이지 가젯 중 유형이 없는 것에 규칙을 입힌다: POST_LIST 는 기간 탭 · 첫 글 크게(THUMB·HERO) · 줄 모양 COMPACT·LINE·RANK 면 `ONE`, 그 밖 `EACH` · HOT_DEALS `ONE` · HIGHLIGHT·GALLERY·POINT_GAMES·GROUPS `EACH`.
- irobit 홈만: 주식 띠를 맨 위 전체 폭(h2) · 모바일 순서 맨 앞에. 인기순 글 목록·게시판 카드는 모바일 끔, 핫딜은 모바일 켬(첫 하이라이트 뒤).
- 게시판 레이아웃 가젯·다른 테마는 손대지 않는다. 캐시 세대 home.layout·pages.layout +1. 저장 배치가 없는 설치는 `HomeLayoutDefaults.irobit()` 가 같은 규칙.

## 함께 바뀐 모바일 화면(테마 공통)
- 모바일 메뉴 줄(`AppMobileMenuRows`): 그룹 화면에서만 게시판 영역 — 접으면 즐겨찾기 칸만, 펼치면 4칸 격자, 아래 선 가운데 화살표, 처음엔 접힘.
- 가젯 페이지 모바일 머리: 제목은 화면에서 빼고(sr-only) 설명만, 메뉴에 붙임. 카드형 가젯은 머리 카드에 넣지 않는다.

## 미확정
- 설치 프리셋(`irobit.structure.json`)에는 아직 없다 — 새 설치는 V320 이 프리셋보다 먼저 돌아 유형·주식 띠가 빠진다.
- PC 카드 모양은 나중에(시안부터).
