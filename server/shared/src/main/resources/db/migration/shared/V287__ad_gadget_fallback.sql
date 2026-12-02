-- 광고 가젯 「광고가 없을 때」(docs/features/ad-gadget-fallback-contract.md, 사용자 2026-12-02)
--
-- 1) 파일 용도 GADGET_IMAGE — 광고 가젯의 대신 보일 그림(config.fallback.imageFileId). 관리자 POST /api/admin/files(purpose GADGET_IMAGE, 권한 layout.settings)로 올려 PENDING,
--    홈·가젯 페이지 배치 저장에 쓰이면 IN_USE. 하이라이트 대표 이미지와 같은 검사·다시 만들기(PNG·JPG·GIF·WEBP 2MB), 저장소 키 gadget-image/{버전}/image.{확장자}.
--    쓰이지 않고 둔 파일은 「올리다 만 파일 정리」(file-orphan-cleanup)가 지운다. 가젯에서 바꿔 뺀 그림(IN_USE)은 지금은 지우지 않는다(제목 아이콘 V178 과 같다).
-- ⚠ 합칠 때 합집합 확인 — 다른 세션도 이 CHECK 를 다시 만들 수 있다(나중에 적용되는 쪽이 모든 용도를 담아야 한다). 직전 정의는 V206.
ALTER TABLE files DROP CONSTRAINT ck_files_purpose;
ALTER TABLE files ADD CONSTRAINT ck_files_purpose CHECK (purpose IN ('SITE_LOGO', 'POST_IMAGE', 'HIGHLIGHT_IMAGE', 'BIZ_AD_IMAGE', 'GROUP_IMAGE', 'SITE_POPUP_IMAGE', 'GADGET_ICON',
                                                                     'POST_THUMBNAIL', 'GADGET_IMAGE'));

-- 2) 이번 배포 값 — 아이로빗 홈(theme irobit · 가젯 페이지 아님 · 게시판 레이아웃 아님)의 「상단 띠 배너」 광고 가젯 하나만 광고가 없을 때 사이트 소개 배너
--    (config.whenEmpty = FALLBACK, config.fallback = {kind: ABOUT}). 다른 광고 가젯은 칸이 없어 HIDE(지금과 같다).
--    설치 프리셋 irobit.structure.json · 코드 기본 배치 HomeLayoutDefaults.irobit() 와 같은 값. 이미 설치된 DB 에서만, 운영자가 이미 정했으면(whenEmpty 칸이 있으면) 건드리지 않는다.
--    서버는 이 마이그레이션 뒤에 뜨므로 홈 배치·가젯 캐시는 비어 있다. 다시 돌아도 그대로다.
DO $v287$
BEGIN
    PERFORM 1 FROM installation i WHERE i.id = 1 AND i.status = 'COMPLETED';
    IF NOT FOUND THEN
        RETURN;
    END IF;
    UPDATE home_gadgets
       SET config = coalesce(config, '{}'::jsonb) || '{"whenEmpty": "FALLBACK", "fallback": {"kind": "ABOUT"}}'::jsonb
     WHERE theme = 'irobit' AND page_id IS NULL AND NOT board_layout AND type = 'AD' AND title = '상단 띠 배너'
       AND NOT (coalesce(config, '{}'::jsonb) ? 'whenEmpty');
END
$v287$;
