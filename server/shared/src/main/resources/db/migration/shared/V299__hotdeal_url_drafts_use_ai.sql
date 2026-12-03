-- 주소로 핫딜 쓰기 — AI 없이 초안 만들기가 기본, AI 초안은 보조(docs/features/hotdeal-url-draft-contract.md 「AI 없이 초안 만들기가 기본, AI 초안은 보조」).
-- · use_ai: 만드는 일이 AI 소개(HotdealDraftIntroWriter)를 부를지. 거짓이면 링크 판정·그림·제목·가격·몰 이름만 채우고 소개(본문)는 비운다.
--   만들기 요청의 ai(없으면 false)를 줄에 담고, 다시 시도도 그 줄의 값을 따른다. 서랍의 AI 다시 쓰기(/rewrite)는 이 값과 무관하게 언제든 AI 를 부른다.
--   이미 있던 줄은 AI 로 만든 것이라 처음 값은 참.
ALTER TABLE hotdeal_url_drafts ADD COLUMN use_ai boolean NOT NULL DEFAULT true;
