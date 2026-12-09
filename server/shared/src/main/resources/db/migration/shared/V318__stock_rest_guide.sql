-- 멘탈회복센터(stock-rest) 안내 나누기(사용자 2026-12-09 「경고글이 목록에 너무 길다 — 간단히, 상세 내용은 본문 적을 때 보여 주고 본문을 누르면 사라지게」 · 「멘탈회복센터만」).
--   ① boards.write_guide_in_body — 글쓰기 안내문을 본문 빈 자리 안내 글자로 보이는 게시판(새 글을 빈 본문으로 시작할 때만, 본문을 누르면 사라진다 — PostEditorForm).
--      끄면(처음 값) 예전처럼 글쓰기 화면 맨 위 안내 상자. 관리자 게시판 설정 「안내문」 묶음에서 켠다.
--   ② 게시판 안내(intro_text — 목록 위)는 한 줄로 줄이고, V305 가 넣은 자세한 규칙은 글쓰기 안내문(write_guide_text)으로 옮긴다.
--      「운영자가 바꾸지 않은 경우만」: 게시판 안내가 V305 규칙 글(✅ 올려도 돼요 …)로 시작하고 글쓰기 안내문이 비어 있을 때만.
--   ③ 옮긴 규칙 글이 글쓰기 안내문에 있으면 ① 을 켠다.
--   빈 DB 는 설치 프리셋(install-presets/irobit.structure.json)이 같은 두 글과 ① 켬을 넣는다.
ALTER TABLE boards ADD COLUMN write_guide_in_body boolean NOT NULL DEFAULT false;
COMMENT ON COLUMN boards.write_guide_in_body IS '글쓰기 안내문을 본문 빈 자리 안내 글자로(V318) — 새 글 빈 본문일 때만, 본문을 누르면 사라진다. false 면 글쓰기 화면 맨 위 상자';

UPDATE boards
   SET write_guide_text = intro_text,
       intro_text = '코스프레·화보·패션 사진 환영 · 과한 노출·몰카·딥페이크는 안 돼요 · 노출 사진은 「후방주의」 말머리 · 자세한 규칙은 글쓰기 화면에서',
       updated_at = now()
 WHERE slug = 'stock-rest'
   AND intro_text LIKE '✅ 올려도 돼요%'
   AND (write_guide_text IS NULL OR btrim(write_guide_text) = '');

UPDATE boards
   SET write_guide_in_body = true,
       updated_at = now()
 WHERE slug = 'stock-rest'
   AND write_guide_text LIKE '✅ 올려도 돼요%';
