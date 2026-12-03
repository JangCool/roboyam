-- 링크 규칙의 제휴(AFFILIATE) 도메인마다 「수수료 받는 중(최종 승인됨)」(docs/features/hotdeal-url-draft-contract.md 「가젯 제휴 배지 — 제휴 도메인(몰·제휴 프로그램)별」).
-- 제휴 프로그램마다 심사 중·승인됨이 달라서 사이트 전체 스위치가 아니라 도메인 줄마다 둔다. 처음 값 끔.
-- 공개 딜 보기 affiliateCommission 은 읽을 때 이 칸으로 계산한다(글에 저장하지 않음) — 켜면 가젯에서도 「제휴·수수료」, 끄면 「제휴」.
-- 제휴 규칙에서만 뜻이 있다(단축 주소 표시와 같은 꼴의 CHECK — 관리자 저장은 다른 규칙이면 false 로 둔다).
ALTER TABLE deal_domains ADD COLUMN commission_active boolean NOT NULL DEFAULT false;
ALTER TABLE deal_domains ADD CONSTRAINT ck_deal_domains_commission_active CHECK (NOT commission_active OR rule = 'AFFILIATE');
