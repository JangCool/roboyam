# 비회원 보이는 글자 확인 + 댓글 A안 배치 계약 (사용자 결정 2026-12-02)

**의도**: 비회원 자동입력 방지에 「보이는 글자 그림 + 입력」을 더한다. 지금의 작업 증명(ALTCHA v1)·함정 칸·한 번만은 뒤에서 그대로 돈다(사용자 「지금것에 더하고」). 비회원 댓글 입력은 디시식 A안 배치로 바꾼다.
**시안**: https://claude.ai/artifact/ELeDRDjwDFzu9uGiavGzBF (A안 = `Main.dc.html`, 모바일 = `Mobile.dc.html`). 앞 계약: `guest-captcha-contract.md`.

## 화면
- **비회원 댓글(PC·태블릿 md 이상)**: 왼쪽 = 댓글 에디터(지금 그대로 — 게시판 댓글 에디터 설정, 운영은 모두 「간단」 툴바, 로보티콘은 툴바 안) + 글자 수는 에디터 아래 오른쪽. 오른쪽 칸(약 11rem 고정) = 이름(익명 게시판이면 없음) → 비밀번호 → [글자 그림 · ↻ 다른 글자] → 「위 글자 입력」 → 등록 버튼(칸 아래쪽, 폭 가득). 라벨은 화면에 안 보이고 placeholder + `aria-label`(좁은 칸이라). 오류 문구는 그 칸 아래.
- **비회원 댓글(모바일)**: 이름 | 비밀번호 한 줄 → 에디터 → [글자 그림 · ↻ · 글자 입력] 한 줄 → 글자 수 · 등록. 아래 따로 붙는 로보티콘 버튼 없음(에디터 툴바에 있음 — 평문 게시판에서만 붙던 버튼은 평문일 때만 그대로 둔다).
- 답글·취소 버튼이 있는 경우(답글 입력)는 등록 옆에 취소. 회원 댓글 입력은 바꾸지 않는다.
- **비회원 글쓰기(`/write`)**: 배치는 지금 그대로(왼쪽 이름·비밀번호, 오른쪽 자동입력 방지), 자동입력 방지 칸만 글자 그림 · ↻ · 입력으로 바뀐다.
- 작업 증명 상태(확인 중·확인됨)는 따로 크게 보이지 않는다. 풀기 전 제출하면 지금처럼 「잠시만 기다려 주세요」류 문구. 문제 받기 실패면 그림 자리에 [다시] 버튼.
- ↻ 누르면 새 문제(새 그림 + 새 작업 증명). 제출 응답 뒤(성공·실패)에도 새 문제 + 글자 입력 칸 비우기(한 번만).

## API (지금 것에 덧붙임 — 호환)
- `GET /api/captcha/challenge` 응답 `data` 에 `text: null | { image, hash }` 추가.
  - `image` = `data:image/png;base64,…`(그림 크기 280×80, 화면은 140×40 으로 보임 — 고해상도 화면 대비). 글자 5개, 헷갈리는 글자 뺀 대문자·숫자(예: `ABCDEFGHJKMNPRSTUVWXYZ23456789`), 기울임·흔들림·방해선.
  - `hash` = hex(HMAC-SHA256(캡차 키, `"text:" + salt + ":" + 정답(대문자)`)) — 서버가 상태를 갖지 않는다(API 서버 여러 대). salt 는 이미 서명으로 묶여 있어 바꿀 수 없다.
  - 설정 `irobit.captcha.text.enabled`(기본 true) 가 꺼지면 `text: null` 이고 검증도 안 한다(화면은 그림 칸을 안 그림).
- 토큰(`guest.captchaToken`) JSON 에 `text`(입력값), `textHash`(받은 hash) 추가. 글자 확인이 켜졌는데 둘 중 하나가 없으면 거절.
- 검증 순서: 지금 1~7단계(서명·답·만료·3초·함정 칸·**한 번만 기록**) 다음에 글자 비교 — 입력을 앞뒤 공백 떼고 대문자로 바꿔 HMAC 을 다시 만들어 상수 시간 비교. 한 번만 기록을 먼저 하므로 같은 문제로 글자를 여러 번 맞혀 볼 수 없다.
- 거절: 글자만 틀리면 `400 fields.guest.captchaToken` 문구 `board.guest.captcha.text` 「글자가 맞지 않아요. 새 글자로 다시 입력해 주세요.」(사람이 고칠 수 있게 따로 알림). 그 밖의 거절은 지금 문구 그대로(봇에게 이유를 안 알림).
- 그림 만들기는 **시스템 글꼴에 기대지 않는다** — 운영 서버(Rocky Linux aarch64, headless)에 fontconfig·글꼴이 없다. 글자 모양을 코드 안의 도형(Path2D 선·곡선)으로 그리고 `ImageIO` PNG 로 낸다(외부 라이브러리 없음).

## 미확정
- 소리로 듣기(보조기기 사용자)는 이번에 없다. 글자 그림의 `alt` 는 「자동입력 방지 글자 그림」.
- 글자 수(5)·방해선 세기는 운영해 보고 조정.

## 화면 구현 결과 (2026-12-02, 브라우저 확인 전)
- `BoardGuestFields.vue`: `layout: 'form' | 'comment'`(앞의 `compact` 는 없앰). `comment` 는 상자 없이(`display: contents`) 이름·비밀번호를 `cred`, 글자 확인을 `captcha` 격자 자리에 놓는다. 라벨 없이 placeholder + `aria-label`, 오류는 칸 아래.
- 글자 확인 칸: 그림 `<img>` 140×40 · ↻(`다른 글자로 바꾸기`) · 입력(대문자로 받음, 최대 12자). 실패면 그림 자리에 [다시]. 서버가 `text:null` 을 준 것을 확인하면 그림 칸 없이 작업 증명 상태만 작게 보인다. 아직 모를 때(첫 받기 전)는 켜짐으로 보고 자리를 잡는다.
- 그림이 바뀌면(↻ · 제출 응답 뒤 · 만료 1분 전 새로 받기) 글자 입력을 비운다. 그래서 9분쯤 지나 자동으로 새로 받으면, 치던 글자도 함께 지워진다.
- 토큰은 작업 증명을 풀었고 (글자 확인이 켜졌으면) 글자도 넣었을 때만 만든다. `text`(앞뒤 공백 뗀 대문자)·`textHash` 는 `textHash` 가 있을 때만 싣는다.
- 제출 전에 막는 문제는 `update:captchaProblem`(`PENDING` | `TEXT_REQUIRED`)으로 올린다. 글자 그림이 보이는데 비었으면 「자동입력 방지 글자를 입력해 주세요.」가, 그 밖에 아직 못 풀었으면 지금 문구가 보인다. 글쓰기(`PostEditorForm`)도 같다.
- `CommentForm.vue`: 비회원만 격자 `guest-grid`(scoped CSS)를 쓴다.
  - md 이상: 왼쪽 에디터, 오른쪽 11.5rem 칸이다. 칸 폭은 그림 140px + ↻ 가 들어가게 11rem 보다 조금 넓혔다.
  - 아래 줄은 글자 수(에디터 아래 오른쪽) | 취소·등록(칸 폭 가득)이다.
  - md 이상에서는 간단 에디터 본문 최소 높이를 8.5rem 으로, 평문 칸은 11rem 으로 높였다.
  - 회원 입력은 상자 없이(`contents`) 예전 차례·모양 그대로다.
- 새 문구: `post.captchaTextImage·captchaTextLabel·captchaTextPlaceholder(위 글자 입력, 댓글 md)·captchaTextPlaceholderShort(글자 입력)·captchaTextChange·captchaTextReload·captchaTextRequired`(ko·en).

## 서버 구현 결과 (2026-12-02)
- **문제 응답** `GET /api/captcha/challenge`(`Cache-Control: no-store`) `data` = `{ algorithm, challenge, maxnumber, salt, signature, text }`. `text` = `{ image: "data:image/png;base64,…", hash: "<hex 64>" }` 또는 `null`(설정 꺼짐·기동 때 그림을 못 그림). 응답 전체 약 14KB(그림 PNG 약 10.5KB).
- **토큰** base64(JSON) 에 `"text": "<입력값>"`, `"textHash": "<받은 text.hash>"` 를 더한다. 글자 확인이 켜졌는데 둘 중 하나가 문자열이 아니거나 `textHash` 가 hex 64자가 아니면 일반 거절(한 번만 기록 전이라 기록도 안 남음).
- **글자 비교**(8단계, 한 번만 기록 뒤): 입력을 NFKC(전각 → 반각) → 모든 공백 제거 → 대문자. 비었거나 32자 넘거나 HMAC 이 다르면 글자 틀림.
- **오류**: 글자만 틀림 → `400` `fields.guest.captchaToken` = `board.guest.captcha.text`(ko 「글자가 맞지 않아요. 새 글자로 다시 입력해 주세요.」 / en 「The characters didn't match. Please type the new characters.」). 그 밖은 지금처럼 `board.guest.captcha.failed`. 어느 쪽이든 그 문제는 이미 썼으니 화면은 새 문제를 받는다.
- **설정** `irobit.captcha.text.enabled`(환경 변수 `IROBIT_CAPTCHA_TEXT_ENABLED`, 기본 true). provider 가 `POW` 가 아니면 `text` 는 내려가도 검증하지 않는다(지금 규칙과 같음).
- **그림**: 글꼴 없이 코드 안의 선·곡선 글자(`CaptchaTextImages`)를 굵은 획으로 그린다. 글자마다 크기·기울기(약 ±16°)·비틀기·높낮이, 전체 물결, 가는 방해선 2개 + 짧은 곡선·점. 한 장 약 2ms(PC 기준). 기동 때 한 장 그려 보고 실패하면 오류 로그 + 글자 확인 없이 돈다.
