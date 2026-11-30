# 비회원 자동입력 방지 — 작업 증명 + 함정 칸 계약 (사용자 결정 2026-11-30)

**의도**: 비회원 글·댓글의 자동입력 방지를 외부 서비스(Cloudflare Turnstile) 없이 한다. 브라우저가 서버가 낸 계산 문제를 1~2초 안에 스스로 풀고(사람은 누르지 않는다), 사람 눈에 안 보이는 함정 칸·너무 빠른 제출로 단순 봇을 거른다. 회원은 아무것도 하지 않는다.
**근거**: 사용자 「Turnstile 외부 서비스 종속적」 → 자체 방식. 규격은 공개 규격 **ALTCHA v1(SHA-256)** 을 따른다(흔한 방식 — 위젯 라이브러리는 4MB·디자인 불일치라 쓰지 않고 푸는 코드·화면은 직접).

## 화면 경로
- 비회원 글쓰기(`/write`)·비회원 댓글·답글 입력 — 모두 `BoardGuestFields` 의 자동입력 방지 자리. 지금 「로봇이 아닙니다」 체크(자리 표시)를 이것으로 바꾼다.
- 보이는 것: 「자동입력 방지 확인 중…」(돌아가는 아이콘) → 「확인됨」(방패 체크) · 실패 시 「다시 확인」 단추. 누를 것 없음.

## API
- `GET /api/captcha/challenge` (공개, 비회원·회원 모두, `Cache-Control: no-store`) → `200 { success, data: { algorithm: "SHA-256", challenge, maxnumber, salt, signature } }`
  - `salt` = `<무작위 hex 24자>?expires=<유닉스 초>&issued=<유닉스 밀리초>` (ALTCHA 처럼 salt 안에 만료를 싣는다 — 서명이 덮으므로 고칠 수 없다).
  - `challenge` = hex(SHA-256(salt + 문자열(number))) — `number` 는 서버가 `[0, maxnumber]` 에서 무작위로 고른다.
  - `signature` = hex(HMAC-SHA256(키, challenge)). 키는 데이터 키(`IROBIT_DATA_KEY`)에서 「captcha」 용도로 파생(새 환경 변수 없음, API 서버 여러 대가 같은 키).
  - `maxnumber` 기본 **100,000**(설정 `irobit.captcha.pow.max-number`), 만료 **10분**(`irobit.captcha.pow.ttl`).
- 쓰기 요청의 `guest.captchaToken` = base64(JSON `{ algorithm, challenge, number, salt, signature, hp }`) — `hp` 는 함정 칸 값(사람은 늘 빈 문자열).
- 서버 검증(비회원 글 `POST /api/posts`·댓글 `POST /api/posts/{id}/comments` — 이미 `captcha.verify` 를 부르는 두 곳, 게시판 보안 설정 `guestCaptchaRequired` 가 켜졌을 때만):
  1. 해석 실패·알고리즘 다름 → 거절. 2. HMAC 서명 불일치 → 거절. 3. SHA-256(salt+number) ≠ challenge → 거절. 4. 만료 지남 → 거절.
  5. **너무 빠름**: 지금 − issued < **3초** → 거절(설정 `irobit.captcha.pow.min-solve`). 6. **함정 칸**: `hp` 가 비어 있지 않으면 거절.
  7. **한 번만**: challenge 를 DB 표 `captcha_redemptions`(challenge PK, expires_at)에 넣는다 — 이미 있으면 거절(API 서버 2~3대가 같이 보므로 DB). 넣을 때 만료가 지난 줄을 조금씩(예: 100줄) 지운다 — 따로 배치를 두지 않는다.
  - 거절은 지금과 같은 `400 fields.guest.captchaToken`(`board.guest.captcha.failed` 「자동입력 방지 확인에 실패했어요…」). 어느 단계에서 거절했는지는 서버 로그(DEBUG)에만.
- 구현 고르기: `irobit.captcha.provider` = `POW`(기본) · `TURNSTILE`(기존 코드 유지 — 화면 위젯은 없음, 후속) · `NONE`(검증 안 함, 시험용). `TURNSTILE_SECRET_KEY` 만 있고 provider 를 안 정하면 POW 그대로(화면이 POW 만 안다).

## 서버 구현 메모 (2026-11-30)
- 코드: `server/api/.../captcha/` — `PowCaptchaChallenges`(문제 내기·서명) · `PowCaptchaVerifier`(1~7단계) · `repository/master/CaptchaRedemptionQueries`(표 `captcha_redemptions`, shared **V276**) · `controller/CaptchaController`.
- 서명 키 = HMAC-SHA256(데이터 키, `"irobit-captcha-v1"`)(`DataCipher.deriveKey`). 데이터 키가 없으면 그 서버만 아는 무작위 키 + 기동 WARN(서버가 여럿이면 다른 서버가 낸 문제는 거절). 데이터 키를 교체하면 그때 받아 둔 문제는 무효(최대 10분).
- 토큰: 표준 base64(URL-safe·패딩 없음도 받는다), 2,048자까지. **`hp` 칸은 늘 있어야 한다**(사람은 `""`) — 빠지면 해석 실패로 거절. `number` 는 0 이상 정수.
- 만료는 `지금 ≥ expires` 면 거절. 사용 기록 저장이 실패하면(DB 오류) 거절. 문제 내기(`GET /api/captcha/challenge`)는 provider 와 상관없이 늘 열려 있다.
- 설정: `irobit.captcha.provider`(환경 변수 `IROBIT_CAPTCHA_PROVIDER`, 기본 `POW`) · `irobit.captcha.pow.max-number`(100000) · `ttl`(10m) · `min-solve`(3s). `TURNSTILE` 인데 비밀키가 없으면 검증하지 않고 WARN(기존 동작).

## 화면 규칙
- 비회원 칸이 보일 때(그리고 `guestRules.captchaRequired`) 문제를 받아와 **Web Worker** 에서 푼다(화면이 멈추지 않게, `crypto.subtle` 또는 순수 JS SHA-256 — 휴대폰 1~2초 목표).
- 토큰은 **한 번 쓰면 끝** — 제출 응답을 받으면(성공·실패 모두) 새 문제를 다시 받아 푼다. 만료(10분) 1분 전에도 새로 받는다.
- 함정 칸: `BoardGuestFields` 안에 화면 밖으로 뺀 입력 칸(이름 예: `website`, `tabindex=-1`, `autocomplete=off`, `aria-hidden`, 보조기기에서 숨김) — 값은 토큰의 `hp` 로.
- 확인 전 제출: 지금 `captchaMissing` 처럼 막고 「자동입력 방지 확인을 기다려 주세요」.
- 문구는 i18n 키(한국어·영어).

## 권한·정책
- 회원은 대상 아님. 게시판 보안 설정의 「비회원 자동입력 방지」 끄면 검증하지 않는다(지금과 같음).
- 함정 칸·빠른 제출로 걸러진 요청도 같은 400 — 봇에게 이유를 알려 주지 않는다.

## 미확정
- 난이도(100,000)·최소 3초는 운영해 보고 조정. 기기별 실제 시간은 측정 전.
- 「작정한」 스팸(사람 손·계산 감수)은 못 막는다 — 작성 간격·하루 한도·180분 공개 지연·금칙어·운영진 가리기가 받친다.
