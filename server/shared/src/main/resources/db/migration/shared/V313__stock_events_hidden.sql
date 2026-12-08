-- 주식 페이지 경제 일정 — 자동 줄 숨김(사용자 2026-12-08 「숨김으로 해」).
-- 배치(stock-event-sync)가 넣은 줄(source_key 가 있는 줄)을 운영자가 지우면 실제로 지우지 않고 hidden = true 로 남긴다.
-- 숨긴 줄은 공개 화면·관리자 목록에 보이지 않고, 배치는 같은 source_key 를 다시 넣지 않는다. 운영자가 처음 넣은 줄(source_key 없음)은 지금처럼 실제로 지운다.

ALTER TABLE stock_events ADD COLUMN hidden boolean NOT NULL DEFAULT false;
