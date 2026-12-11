-- 주식 채팅 손님 이름 옆에 IP 앞자리(사용자 2026-12-12 「손님은 아이피도 보여줘 이름 옆에」) — 게시판 비회원 글과 같은 모양(IPv4 123.45.*.* · IPv6 앞 두 묶음).
-- 가린 값만 둔다(원본 IP 는 V309 대로 두지 않는다 — 간격 확인은 ip_hash). 회원 메시지 · 이 칸이 생기기 전 메시지는 NULL(화면에 안 보인다).
ALTER TABLE stock_chat_messages ADD COLUMN guest_ip varchar(24) NULL;
