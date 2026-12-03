# 글 양식 여러 개 · 말머리 기본 양식 · 추천 태그 — 계약

**의도**: 게시판마다 글 양식을 여러 개(이름 + 평문) 두고 글쓰기에서 고르게 한다. 말머리에 기본 양식을 이어 두면 그 말머리를 고를 때 채운다. 막 만든 게시판도 태그 추천이 비지 않게 운영자가 추천 태그를 미리 정한다.
**근거**: 사용자 2026-12-03 — AI·로봇 커뮤니티 글 종류 조사 뒤 「여러 개 두고 고르기 + 말머리 기본 양식」(추천안), 미확정은 추천대로, 운영까지 반영. 화면 시안은 브랜치 `claude/write-templates`.

## 화면
- 관리자 `/boards/{slug}`
  - 「안내문」 묶음: 양식 목록 — 이름(1~20자) + 본문(평문 1~2,000자), 최대 8개, 추가·삭제·위아래 이동. 맨 위 양식에 「새 글 기본」 표시.
  - 「말머리」 묶음: 고유·공통 말머리마다 「기본 양식」(없음 + 양식 이름). 양식을 지우면 그 양식을 고른 말머리는 없음.
  - 「태그 쓰기」 옆 「추천 태그」 — 최대 10개, 글 태그 규칙(1~20자, # 뗌, 띄어쓰기·대소문자만 다르면 하나). 태그 쓰기가 꺼져 있으면 흐리게.
- 글쓰기 `/write`(새 글만, 고치기 화면은 그대로)
  - 처음 본문 = **맨 위 양식**(지금 `writeTemplate` 과 같은 동작 — 미확정 1 추천안).
  - 양식이 2개 이상이면 본문 라벨 줄 「양식」 단추 → 이름 목록. 본문이 비었거나 어느 양식 그대로면 바로 바꾸고, 쓴 내용이 있으면 「지금 쓴 내용이 바뀌어요」 확인.
  - 말머리를 고르면 그 말머리의 기본 양식으로 — 본문이 비었거나 어느 양식 그대로일 때만, 쓴 내용이 있으면 묻지 않고 그대로.
  - 태그 칸: 쓴 태그 추천 칩(최대 8) 뒤 남는 자리를 추천 태그로 채움. 쓴 태그가 하나도 없으면 추천 태그 최대 10개(머리 글자 「추천 태그」) — 미확정 2 추천안.

## 데이터 · API
- 게시판: `writeTemplates: [{key, name, content}]`(순서 = 배열 순서, 최대 8). `key` 는 영숫자·`-`·`_` 1~40자, 게시판 안에서 유일 — 새 양식은 화면이 만들어 보낸다.
- 말머리(고유·공통): `templateKey: string | null` — 그 게시판 `writeTemplates` 의 key 만. 없는 key 면 400(`prefixes[i].templateKey` · `commonPrefixes[i].templateKey`).
- 게시판: `suggestedTags: string[]`(최대 10, 글 태그 규칙으로 정리·중복 제거, 금칙어 검사).
- **`writeTemplate`(V153) 은 호환용으로 남긴다**: 서버가 `writeTemplates[0].content`(없으면 null)로 맞춰 저장한다. 정본은 `writeTemplates`. 마이그레이션은 기존 `write_template` 이 있으면 `[{key:"default", name:"기본", content}]` 로 옮긴다.
- 관리자 저장 `PUT /api/admin/boards/{id}`: `writeTemplates`(null = 그대로) · `prefixes[].templateKey` · `commonPrefixes[].templateKey` · `suggestedTags`(null = 그대로). 권한: 양식 = 안내문 묶음과 같게 `board.settings`, 말머리 연결 = 말머리 묶음 `board.manage`, 추천 태그 = 정책 묶음 `board.settings`. 감사 `BOARD_UPDATE` before/after 에 양식 이름 목록·추천 태그.
- 조회: 관리자 by-slug·by-id, 공개 `GET /api/boards/{slug}` 에 세 칸. 공개 말머리 `prefixes[].templateKey`.
- 설치 프리셋 내보내기·적용에 세 칸을 함께 싣는다(없는 옛 프리셋은 빈 값).

## 운영 처음 값(관리자 화면·API 로 넣음 — 코드에 넣지 않음)
- AI(`ai`) 6개: 질문·오류 해결(맨 위) · 프롬프트·결과 공유 · AI 도구 써 보니 · 로컬 AI 돌려 보기 · AI로 만든 것 자랑 · 소식 공유. 말머리 연결 없음. 태그 쓰기 켬. 추천 태그 ChatGPT · Claude · Gemini · Midjourney · StableDiffusion · Ollama · 코딩 · 업무자동화 · 프롬프트 · 무료.
- 로봇(`robot`) 6개: 제작기·프로젝트(맨 위) · 고장·질문 · 부품·키트 구매 상담 · 대회 후기·일정 · 로봇 소식 · 교육·행사. 연결: 로봇 제작·DIY → 제작기, 부품·키트 → 구매 상담, 로봇 대회 → 대회, 교육·행사 → 교육·행사. 추천 태그 격투 · 축구 · 마라톤 · 장애물 · 아두이노 · 라즈베리파이 · ROS2 · ESP32 · 서보 · 3D프린팅.
- 스마트 가전(`appliance`) 3개: 기본(지금 양식) · 구매 상담 · 고장·AS. 연결: 구매 상담 → 구매 상담, 고장·AS → 고장·AS.
- 칸 내용은 화면 시안의 목업(`board-write-templates-mock.ts`, 이 브랜치 이력)과 같다.

## 구현 결정(2026-12-03)
- shared **V297**(`boards.write_templates jsonb` · `boards.suggested_tags varchar(20)[]` · `board_prefixes.template_key`). 번호는 핫딜 세션 V296 다음.
- 추천 태그 정리는 `PostTags` 재사용(# 뗌·공백 하나·compact 중복 제거), 금칙어는 글 태그 설정 그대로 — 새로 넣은 태그만 검사. 검증 오류 칸은 `suggestedTags` 하나.
- 말머리 줄을 보내지 않은 저장에서 지운 양식을 가리키던 연결은 서버가 null 로 정리(이 경우 `board.manage` 를 보지 않음). 요청이 없는 key 를 보내면 400.
- 감사 `BOARD_UPDATE`: `writeTemplates`(이름만, after 에 `[new]`·`[edited]`) · `suggestedTags` · `prefixTemplates`("말머리=key").
- 프리셋 적용: `write_templates` 칸이 없는 옛 스냅숏은 `write_template` 을 「기본」 하나로.
- 운영 처음 값은 SQL 로 넣었다(관리자 화면 쿠키를 도구가 못 읽어 API 호출 불가 — 감사 기록 없음): AI·로봇 양식·추천 태그, 스마트 가전 양식 2개 추가(맨 앞 기존 양식 유지), 말머리 연결, AI·로봇 태그 쓰기 켬.

## 정하지 않은 것
- AI 회원 글은 양식을 쓰지 않는다(지금 그대로).
- 「질문·오류 해결」이 AI 새 글마다 먼저 채워지는 것이 불편하면 순서만 바꾼다(운영 설정).
