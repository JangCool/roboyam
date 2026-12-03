-- 주소로 핫딜 쓰기 — 쿠팡 파트너스 「이미지+텍스트 HTML 코드」 줄(docs/features/hotdeal-url-draft-contract.md 「쿠팡 파트너스 HTML 코드 붙여넣기」).
-- 쿠팡은 서버 요청을 403 으로 막아 상품 페이지를 읽을 수 없다 — 화면이 코드를 풀어 보낸 원본 값을 담아 두고, 만드는 일은 페이지를 읽지 않고 리디렉션 체인 판정 + 이 값으로 초안을 채운다.
-- · snippet: 코드 줄이면 {"title": 상품 이름|null, "imageUrl": 외부 그림 주소(https)|null}, 일반 주소 줄이면 NULL. 그림은 만드는 일이 우리 서버 OG 사본으로 복사한다(외부 주소는 응답에 싣지 않는다).
--   다시 시도해도 코드 줄로 만들도록 만든 뒤에도 그대로 둔다.
ALTER TABLE hotdeal_url_drafts ADD COLUMN snippet jsonb;
