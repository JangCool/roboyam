-- 불장콘(V326) 2판 + 모든 회원에게 지급(사용자 2026-12-13).
--   1. 「존버」「상한가」「하한가」 그림이 어울리지 않는다 → 다이아몬드 · 황소 · 곰을 모아이 석상 · 별눈(+30% 딱지) · 오열(-30% 딱지)로.
--      로보티콘 ID(토큰)는 그대로라 이미 쓴 글·채팅의 그 콘도 새 그림으로 보인다. 새 그림은 새 파일 이름(NN-v2.gif — 브라우저·CDN 캐시).
--   2. 커뮤니티 웃음 콘 10개를 더한다 — 아 팔걸 · 구조대 · 줍줍 · 라면 각 · 세력 등장 · 강제 장투 · 털렸다 · 주린이 · 9시 땡 · 뇌동매매.
--   그림: robotikon/bulljang/build.mjs --only=4,9,10,17-26(Google Noto 움직이는 이모지 CC BY 4.0 + 외곽선 글자 — V326 과 같은 출처·크기·형식).
--   낸 판은 고칠 수 없어(tr_emoticon_pack_revisions_sealed) V202 처럼 관리자 운영 팩 저장(EmoticonPackAdminService.updateOfficial)과 같은 길로 새 판을 낸다:
--   임시 판 → 차례(지금 판 그대로 + 바꾼 그림 · 더한 콘) → 낸다 → 상점 판을 새 판으로. 그 팩에 임시 판이 있으면 판은 건너뛴다(팩마다 임시 판 하나).
--   대상 팩 = 상점 판에 /emoticons/bulljang/01.gif 그림이 든 운영(OFFICIAL) 팩(팩 ID 는 설치마다 다르다). 바꿀 그림도 경로로 찾는다(운영자가 차례를 바꿨어도 맞게).
--   설명은 V326 기본값 그대로일 때만 새 문구로.
--   3. 이미 가입한 회원에게도 준다 — 계약의 「가입 뒤 새로 나온 운영 팩은 주지 않는다」의 예외(불장콘만). 대상·방식은 V201 과 같다:
--      받기 줄(kind FREE)이 없는 회원만 · 탈퇴 · AI 회원 · 운영자 회원 계정(판매 중 팩을 이미 다 쓴다) 제외 · 스스로 뺀 회원(받기 줄이 남아 있다)은 건드리지 않는다 · 받은 수 + n.
--      새 가입은 EmoticonAcquireService.grantSignupPacks 가 이미 준다(판매 중 무료 운영 팩).
-- ID 는 앱 Snowflake 와 같은 모양(2026-01-01 기준 ms << 22 | 서버 번호 1023(마이그레이션 몫) << 12 | 순번) — 그림 · 콘 · 판은 순번 0..99, 받기 줄은 100 부터(4096 마다 1ms 앞으로).

DO $bulljang$
DECLARE
    v_ms   bigint := greatest(0, (extract(epoch FROM clock_timestamp()) * 1000)::bigint - 1767225600000);
    v_base bigint;
    v_now  timestamptz := now();
    v_pack bigint;
    v_live bigint;
    v_rev  bigint;
    v_ver  integer;
    v_max  integer;
    r      record;
BEGIN
    v_base := (v_ms << 22) | (1023::bigint << 12);

    SELECT p.id, p.live_revision_id INTO v_pack, v_live
      FROM emoticon_packs p
      JOIN emoticon_revision_items i ON i.revision_id = p.live_revision_id
      JOIN emoticon_images m ON m.id = i.image_id
     WHERE p.source = 'OFFICIAL' AND m.static_path = '/emoticons/bulljang/01.gif'
     ORDER BY p.id
     LIMIT 1;
    IF v_pack IS NULL THEN
        RETURN; -- 불장콘이 없는 설치(운영자가 지운 등) — 할 일 없음
    END IF;

    -- ── 1·2. 새 판 ────────────────────────────────────────────────────────────
    -- 이미 2판 그림(17.gif)이 든 상점 판이면 건너뛴다(손으로 먼저 적용했거나 다시 돌려도 콘이 겹치지 않게)
    IF NOT EXISTS (SELECT 1 FROM emoticon_pack_revisions d WHERE d.pack_id = v_pack AND d.version IS NULL)
       AND NOT EXISTS (SELECT 1 FROM emoticon_revision_items i JOIN emoticon_images m ON m.id = i.image_id
                        WHERE i.revision_id = v_live AND m.static_path = '/emoticons/bulljang/17.gif') THEN
        -- old_path: 바꿀 그림(그 자리 콘의 그림만 바꾼다), NULL = 새 콘(끝에 붙인다)
        CREATE TEMP TABLE v341_seed (no integer, old_path text, bytes integer, hash text, path text, label text) ON COMMIT DROP;
        INSERT INTO v341_seed VALUES
            (4, '/emoticons/bulljang/04.gif', 104487, '6b0bf0e164b156d253bc760be3b6d6115703949bbeeeaae49380ae1e8005dffa', '/emoticons/bulljang/04-v2.gif', '존버'),
            (9, '/emoticons/bulljang/09.gif', 157900, '588547eeb6f08dbdbe8173ff7c7f0f3ff37bb2816fbc7c5054fe32c6f3a531df', '/emoticons/bulljang/09-v2.gif', '상한가'),
            (10, '/emoticons/bulljang/10.gif', 160950, '13a44ddd680f28e60955e962bd98a2d22c20df9bc3a4f011d8868207321928a7', '/emoticons/bulljang/10-v2.gif', '하한가'),
            (17, NULL, 152733, '1462d01f645a4c4529b06aedc9b4064576d31dc5a8aea28dee42b7afa411a168', '/emoticons/bulljang/17.gif', '아팔걸'),
            (18, NULL, 116355, 'cab25ba714386b8979fa24146e7eb1b3218de3f1b8b109aad49b691e66e8fc16', '/emoticons/bulljang/18.gif', '구조대'),
            (19, NULL, 60925, '4094537b5e715b328cd9bf77c1a327db29bb4d209c5762bcedd705c7d2468a95', '/emoticons/bulljang/19.gif', '줍줍'),
            (20, NULL, 110409, 'db444297849cdbe6d982d05a74e05d4a919aba3671be0a7694ca7fee28993a21', '/emoticons/bulljang/20.gif', '라면각'),
            (21, NULL, 80269, 'e69b81f0ba2f8af9bc0b4e92be83bcbf549ecd07e100b45a28973a0051f49df5', '/emoticons/bulljang/21.gif', '세력등장'),
            (22, NULL, 156212, '24a8c20790a370b53a80259e551ab4f71b7a3222de569aad670b92b18d883ff0', '/emoticons/bulljang/22.gif', '강제장투'),
            (23, NULL, 71066, 'd164c67422956eca850f4ca6e276744b7ed097103cc2b2fd70069fcb93de7d38', '/emoticons/bulljang/23.gif', '털렸다'),
            (24, NULL, 74839, '666c3fd9562c0bfa3b89f5db1837e6101e48db26220a1e0eeb0ea36ec7aba9a9', '/emoticons/bulljang/24.gif', '주린이'),
            (25, NULL, 109302, 'fe560350c56984df499087baf973f9a0d3efac9dd7dd94a332108d20198ce497', '/emoticons/bulljang/25.gif', '9시땡'),
            (26, NULL, 106951, '80f41ec17a83f60ac554a377a1ef67af5192fe64ee0c0805b90428e63c3c03c9', '/emoticons/bulljang/26.gif', '뇌동매매');

        INSERT INTO emoticon_images (id, kind, format, width, height, bytes, frames, loop_forever, content_hash, static_path, created_at)
        SELECT v_base + no, 'EMOTICON', 'GIF', 200, 200, bytes, 24, true, hash, path, v_now FROM v341_seed;
        INSERT INTO emoticons (id, pack_id, created_at)
        SELECT v_base + 40 + no, v_pack, v_now FROM v341_seed WHERE old_path IS NULL;

        v_rev := v_base + 99;
        SELECT coalesce(max(version), 0) + 1 INTO v_ver FROM emoticon_pack_revisions WHERE pack_id = v_pack;
        INSERT INTO emoticon_pack_revisions (id, pack_id, name, description, tags, cover_image_id, sale_wish, price_request_memo, created_at)
        SELECT v_rev, l.pack_id, l.name,
               CASE WHEN l.description = '가즈아부터 떡상, 떡락, 존버, 물타기, 익절, 손절까지 주식할 때 쓰는 움직이는 로보티콘입니다. 그림: Google Noto Emoji 움직이는 이모지(CC BY 4.0)에 글자를 얹었습니다.'
                    THEN '가즈아부터 떡상, 떡락, 존버, 줍줍, 구조대, 강제 장투까지 주식할 때 쓰는 움직이는 로보티콘입니다. 그림: Google Noto Emoji 움직이는 이모지(CC BY 4.0)에 글자를 얹었습니다.'
                    ELSE l.description END,
               l.tags, l.cover_image_id, l.sale_wish, l.price_request_memo, v_now
          FROM emoticon_pack_revisions l
         WHERE l.id = v_live;
        -- 지금 판의 차례 그대로 — 바꿀 그림이면 새 그림으로
        INSERT INTO emoticon_revision_items (revision_id, position, pack_id, emoticon_id, image_id, label)
        SELECT v_rev, i.position, i.pack_id, i.emoticon_id, coalesce(v_base + s.no, i.image_id), i.label
          FROM emoticon_revision_items i
          JOIN emoticon_images m ON m.id = i.image_id
          LEFT JOIN v341_seed s ON s.old_path = m.static_path
         WHERE i.revision_id = v_live;
        -- 더한 콘은 끝에(한 판 60개까지 — 넘치면 넣지 않는다)
        SELECT coalesce(max(position), 0) INTO v_max FROM emoticon_revision_items WHERE revision_id = v_rev;
        INSERT INTO emoticon_revision_items (revision_id, position, pack_id, emoticon_id, image_id, label)
        SELECT v_rev, v_max + row_number() OVER (ORDER BY no), v_pack, v_base + 40 + no, v_base + no, label
          FROM v341_seed
         WHERE old_path IS NULL
         ORDER BY no
         LIMIT greatest(0, 60 - v_max);
        UPDATE emoticon_pack_revisions SET version = v_ver, submitted_at = v_now WHERE id = v_rev;
        UPDATE emoticon_packs SET live_revision_id = v_rev, updated_at = v_now WHERE id = v_pack;
    END IF;

    -- ── 3. 이미 가입한 회원에게 지급(판매 중 · 무료일 때만 — 상점 받기와 같은 조건) ─────────
    IF EXISTS (SELECT 1 FROM emoticon_packs p WHERE p.id = v_pack AND p.status = 'APPROVED' AND p.price = 0) THEN
        CREATE TEMP TABLE v341_grants ON COMMIT DROP AS
        SELECT row_number() OVER (ORDER BY u.id) - 1 + 100 AS n, u.id AS user_id
          FROM users u
         WHERE u.status <> 'WITHDRAWN' AND u.deleted_at IS NULL
           AND NOT EXISTS (SELECT 1 FROM ai_member_profiles a WHERE a.user_id = u.id)
           AND NOT EXISTS (SELECT 1 FROM operator_member_accounts o WHERE o.user_id = u.id)
           AND NOT EXISTS (SELECT 1 FROM emoticon_acquisitions e WHERE e.user_id = u.id AND e.pack_id = v_pack);

        INSERT INTO emoticon_acquisitions (id, user_id, pack_id, kind, first_acquired_at, acquired_at)
        SELECT ((v_ms + g.n / 4096) << 22) | (1023::bigint << 12) | (g.n % 4096), g.user_id, v_pack, 'FREE', v_now, v_now
          FROM v341_grants g;

        UPDATE emoticon_packs SET acquire_count = acquire_count + (SELECT count(*)::int FROM v341_grants) WHERE id = v_pack;
    END IF;
END
$bulljang$;
