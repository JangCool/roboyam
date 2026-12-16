-- IROBIT 한 줄 토크 질문 글의 「아바타 줄」(docs/features/irobit-talk-contract.md) — 운영자가 질문 글마다 붙이는 아바타 묶음(단계) 목록.
-- 예: 「꿈꾸던 어른이 되었나요?」 → [["basic-adult-m","basic-adult-f"],["job-middle-aged-m","job-middle-aged-f"],["job-grandpa","job-grandma"]].
-- 홈 IROBIT_TALK 가젯이 질문 제목 줄 오른쪽에 그린다. 값은 아바타 카탈로그 ID(avatars/manifest.json) — 규칙(묶음 1~4 · 묶음마다 1~3 · 모두 6 이하 · 카탈로그의 정지 그림만)은 관리자 서버가 검사한다.
-- 행이 없으면 아바타 줄 없음(빈 목록을 저장하면 행을 지운다). 글은 FK 를 걸지 않는다(V348 후보 표와 같은 이유 — 글이 지워져도 이 줄은 남고, 읽는 쪽이 보이는 질문 글 ID 로만 찾는다).
CREATE TABLE irobit_talk_question_avatars (
    post_id        bigint       PRIMARY KEY,
    avatar_groups  jsonb        NOT NULL,
    updated_at     timestamptz  NOT NULL,
    updated_by     bigint,
    CONSTRAINT ck_irobit_talk_question_avatars_groups CHECK (jsonb_typeof(avatar_groups) = 'array')
);
COMMENT ON TABLE irobit_talk_question_avatars IS 'IROBIT 한 줄 토크 질문 글의 아바타 줄(묶음 목록 string[][] — 아바타 카탈로그 ID) — V358 irobit-talk-contract';
COMMENT ON COLUMN irobit_talk_question_avatars.post_id IS '질문 글(posts.id, FK 없음)';
COMMENT ON COLUMN irobit_talk_question_avatars.avatar_groups IS '묶음(단계) 목록 [["<아바타 ID>", ...], ...] — 묶음 1~4개, 묶음마다 1~3개, 모두 6개 이하';
COMMENT ON COLUMN irobit_talk_question_avatars.updated_by IS '마지막으로 저장한 운영자(operators, FK 없음)';
