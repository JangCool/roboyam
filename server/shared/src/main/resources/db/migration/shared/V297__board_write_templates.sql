-- 글 양식 여러 개 · 말머리 기본 양식 · 추천 태그(사용자 결정 2026-12-03 — docs/features/write-templates-contract.md).
-- 늘 게시판과 함께 읽고 작아서 별도 표 대신 boards 의 jsonb 칸에 둔다(순서 = 배열 순서, 맨 앞 = 새 글 기본 양식).
--   write_templates: [{"key","name","content"}] 최대 8개 — key 영숫자·-·_ 1~40자(게시판 안 유일), 이름 1~20자, 본문 평문 1~2,000자(검사는 서버 BoardService).
--   suggested_tags : 추천 태그 최대 10개(글 태그 규칙으로 정리한 값 — post_tags.tag 와 같은 20자).
--   board_prefixes.template_key: 그 말머리를 고르면 채울 양식 key(고유·공통 모두, 없으면 NULL). 게시판 양식에 있는 key 인지는 서버가 본다.
-- write_template(V153) 은 호환용으로 남긴다 — 서버가 저장 때 write_templates 의 맨 앞 본문(없으면 NULL)으로 맞춘다.
ALTER TABLE boards ADD COLUMN write_templates jsonb NOT NULL DEFAULT '[]'::jsonb;
ALTER TABLE boards ADD CONSTRAINT ck_boards_write_templates
    CHECK (CASE WHEN jsonb_typeof(write_templates) = 'array' THEN jsonb_array_length(write_templates) <= 8 ELSE false END);

ALTER TABLE boards ADD COLUMN suggested_tags varchar(20)[] NOT NULL DEFAULT '{}';
ALTER TABLE boards ADD CONSTRAINT ck_boards_suggested_tags CHECK (cardinality(suggested_tags) <= 10);

ALTER TABLE board_prefixes ADD COLUMN template_key varchar(40);
ALTER TABLE board_prefixes ADD CONSTRAINT ck_board_prefixes_template_key CHECK (template_key IS NULL OR template_key ~ '^[A-Za-z0-9_-]{1,40}$');

-- 지금 글 양식이 있는 게시판은 양식 하나(「기본」)로 옮긴다
UPDATE boards
SET write_templates = jsonb_build_array(jsonb_build_object('key', 'default', 'name', '기본', 'content', write_template))
WHERE write_template IS NOT NULL AND write_template <> '';
