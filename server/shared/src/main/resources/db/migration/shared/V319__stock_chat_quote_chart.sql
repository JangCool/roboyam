-- 주식 채팅 인용 카드의 작은 차트(사용자 2026-12-09 「코스피200 · 공포탐욕을 인용하면 채팅방에 차트가 떠서 보이면 멋있겠다」).
-- 보낼 때 서버가 그 순간의 값으로 적어 둔다(나중에 봐도 인용한 때의 모양) — 화면이 이 값으로 그린다(그림 파일을 만들지 않는다).
-- quote_chart: {"type":"LINE","points":[…최대 60개],"base":기준선|null} (코스피200 주간 · 야간 추정, 시세 차트) · {"type":"GAUGE","value":0~100} (공포 · 탐욕). 그 밖 인용은 NULL.
-- 운영자가 메시지를 가리면 인용과 함께 비운다.
ALTER TABLE stock_chat_messages ADD COLUMN quote_chart jsonb NULL;
COMMENT ON COLUMN stock_chat_messages.quote_chart IS '인용 카드 작은 차트(V319) — LINE{points,base} · GAUGE{value}, 보낼 때의 값';
