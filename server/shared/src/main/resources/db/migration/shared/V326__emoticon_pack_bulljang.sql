-- 운영 팩 「불장콘」(사용자 2026-12-10 「주식 관련 로보티콘 짤 — 무료로 공개된 것 위주」 → Google Noto 움직이는 이모지로 시안 확정).
-- 그림: Google Noto Emoji 움직이는 이모지(CC BY 4.0 — 상업적 사용 가능, 출처 표시 필요)에 외곽선 한글 글자를 얹었다(robotikon/bulljang/build.mjs).
-- 출처는 팩 설명과 두 앱 public/emoticons/bulljang/NOTICE.txt 에 적는다.
-- 무료 운영 팩이라 새 가입 회원은 가입 때 받는다(EmoticonAcquireService#grantSignupPacks — 판매 중 무료 OFFICIAL 팩). 기존 회원은 상점에서 무료로 받는다(가입 뒤 새로 나온 운영 팩은 주지 않는다 — 계약).
-- ID 는 그 시각의 Snowflake(EPOCH 2026-01-01 UTC, 노드 1023 — 마이그레이션용 노드) + 순번: 팩 1, 판 2, 그림 100(대표)·101..116, 로보티콘 301..316(토큰 ID).
-- 그림 정보(용량·프레임·무한 반복·지문)는 두 앱 public 의 파일을 읽어 잰 값이다.
DO $$
DECLARE
    v_base bigint := ((floor(extract(epoch FROM clock_timestamp()) * 1000)::bigint - 1767225600000) << 22) | (1023::bigint << 12);
    v_now  timestamptz := now();
BEGIN
    CREATE TEMP TABLE seed_bulljang (no integer, kind text, format text, bytes integer, frames integer, loop_forever boolean, hash text, path text, label text) ON COMMIT DROP;
    INSERT INTO seed_bulljang VALUES
        (1, 'EMOTICON', 'GIF', 109038, 24, true, '1b0a3a46c9017084589befb98a75bc7c6ee8adf9e77be2fb4ef42dd5dac791dc', '/emoticons/bulljang/01.gif', '가즈아'),
        (2, 'EMOTICON', 'GIF', 102981, 24, true, 'f22f20f1337e563923230d85b4cf3c24fc39f1cd6cb9204cee35b707fbe508dd', '/emoticons/bulljang/02.gif', '떡상'),
        (3, 'EMOTICON', 'GIF', 99192, 24, true, 'bbedd30da61800a4f272c7906ef85ad941d5dadcb909223ea0aa68b2f1a10806', '/emoticons/bulljang/03.gif', '떡락'),
        (4, 'EMOTICON', 'GIF', 86470, 24, true, '5b644fc91a99691857a5e861f2a10a39b8fc94133c651333b15805e4b3c21398', '/emoticons/bulljang/04.gif', '존버'),
        (5, 'EMOTICON', 'GIF', 47074, 24, true, 'e068c9e207449b11a93a7f78095902f3c8253439fdefa1d3b6f31e2e4eb6f5c4', '/emoticons/bulljang/05.gif', '물타기'),
        (6, 'EMOTICON', 'GIF', 126661, 24, true, '019b62cbbaa35568e0164d8b4e7c23229c6a5fd1bea65e44acf352eb0e3b66f6', '/emoticons/bulljang/06.gif', '익절'),
        (7, 'EMOTICON', 'GIF', 72543, 24, true, '96c3d6e7e1399111d5ee6365daf9336804f9d015c97315597df2c2b3dcc4f57c', '/emoticons/bulljang/07.gif', '손절'),
        (8, 'EMOTICON', 'GIF', 126181, 24, true, '5ea3c5d4c2b58e3d24a01d27eb66dc2b0d049b23aeb3abcebecece663d610387', '/emoticons/bulljang/08.gif', '풀매수'),
        (9, 'EMOTICON', 'GIF', 91060, 24, true, '4d7787c67639005db77cfa066ed2ab47e8686d6e5de15ec08aa81134e48e0ffc', '/emoticons/bulljang/09.gif', '상한가'),
        (10, 'EMOTICON', 'GIF', 80581, 24, true, '365f2313b78d422405335231d79273798cee8f9e342d92fb4cefd2bc1b321591', '/emoticons/bulljang/10.gif', '하한가'),
        (11, 'EMOTICON', 'GIF', 130138, 24, true, '44d209dd8898e0768ebfe480e4894736066ae84b24aa45c7e3d7eb7d852d71f7', '/emoticons/bulljang/11.gif', '멘붕'),
        (12, 'EMOTICON', 'GIF', 82071, 24, true, 'e4b2d1db39209cfc5ffdc3d9d66b3d2e8c913730b770134dc7b0f53978835767', '/emoticons/bulljang/12.gif', '제발'),
        (13, 'EMOTICON', 'GIF', 146185, 24, true, '51f71f5d23aebd8ebc17f39a03afc8b4f7836fa1445883ba6a162453e6412c98', '/emoticons/bulljang/13.gif', '부자각'),
        (14, 'EMOTICON', 'GIF', 77480, 24, true, 'f53175b6b56e570c6e98381247b13c963606af0b3a9ef7ee1cabfb74d622d956', '/emoticons/bulljang/14.gif', '개미'),
        (15, 'EMOTICON', 'GIF', 194701, 24, true, '80143465a9d96e1d1fee9c5834fda46490287ca62a86060ba912c70211bd292e', '/emoticons/bulljang/15.gif', '물렸다'),
        (16, 'EMOTICON', 'GIF', 131130, 24, true, '2b8d61e4be505b234d7be48afb602f9b0042e721bf1ffbc17b7c8e4cac7f1edd', '/emoticons/bulljang/16.gif', '수익인증'),
        (0, 'COVER', 'PNG', 18652, 1, true, 'ad170798ff3e17de6c6c6d7d476a4d9fa989d47c047b0f1b69f0a52ff3698634', '/emoticons/bulljang/cover.png', NULL);

    INSERT INTO emoticon_images (id, kind, format, width, height, bytes, frames, loop_forever, content_hash, static_path, created_at)
    SELECT v_base + 100 + no, kind, format, 200, 200, bytes, frames, loop_forever, hash, path, v_now FROM seed_bulljang;

    -- 팩은 상점의 판을 먼저 가리키고(커밋 때 확인하는 외래 키), 판·차례를 넣은 뒤 판을 낸다(낸 판에는 차례를 더하지 못한다)
    INSERT INTO emoticon_packs (id, source, status, price, live_revision_id, acquire_count, published_at, created_at, updated_at)
    VALUES (v_base + 1, 'OFFICIAL', 'APPROVED', 0, v_base + 2, 0, v_now, v_now, v_now);
    INSERT INTO emoticon_pack_revisions (id, pack_id, name, description, tags, cover_image_id, created_at)
    VALUES (v_base + 2, v_base + 1, '불장콘',
            '가즈아부터 떡상, 떡락, 존버, 물타기, 익절, 손절까지 주식할 때 쓰는 움직이는 로보티콘입니다. 그림: Google Noto Emoji 움직이는 이모지(CC BY 4.0)에 글자를 얹었습니다.',
            ARRAY['주식', '불장연구소', '투자', '리액션'], v_base + 100, v_now);
    INSERT INTO emoticons (id, pack_id, created_at)
    SELECT v_base + 300 + no, v_base + 1, v_now FROM seed_bulljang WHERE kind = 'EMOTICON';
    INSERT INTO emoticon_revision_items (revision_id, position, pack_id, emoticon_id, image_id, label)
    SELECT v_base + 2, no, v_base + 1, v_base + 300 + no, v_base + 100 + no, label FROM seed_bulljang WHERE kind = 'EMOTICON';
    UPDATE emoticon_pack_revisions SET version = 1, submitted_at = v_now WHERE id = v_base + 2;
END
$$;
