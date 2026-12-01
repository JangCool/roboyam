-- 게시판 즐겨찾기(docs/features/board-favorites-contract.md) — 회원별로 담은 게시판과 차례. PC·휴대폰이 같은 목록을 본다.
--
-- · board_favorite_states: 회원의 즐겨찾기가 「한 번이라도 채워졌는가」(행 있음 = 채워짐). 가입할 때(같은 트랜잭션) 또는 기능 이전 회원의 첫 조회 때
--   기본 목록(기본 즐겨찾기 그룹의 게시판)을 넣으며 이 행을 만든다. 행이 있는데 즐겨찾기 줄이 없으면 「회원이 모두 뺐다」는 뜻이다(다시 채우지 않는다).
--   첫 조회 지연 채우기는 INSERT ... ON CONFLICT DO NOTHING 으로 이 행을 먼저 만든 요청 하나만 기본 목록을 넣는다(서버 여러 대·동시 요청).
--   차례 바꾸기(PUT)는 이 행을 잠가(upsert DO UPDATE) 같은 회원의 저장을 한 줄로 세운다.
-- · board_favorites: 즐겨찾기 줄 — (회원, 게시판) 유일, sort_order 작을수록 앞(0 = 즐겨찾기 줄 맨 앞). 게시판을 지우면 줄도 지운다(CASCADE).
--   공개 메뉴에서 그 회원에게 안 보이게 된 게시판(꺼짐·보이는 대상 밖)의 줄은 남기고 응답에서만 뺀다.
-- 회원 행은 탈퇴해도 지우지 않으므로(익명화) 탈퇴 완료 정리(WithdrawalEraseStore#deleteOwnRows)가 두 표의 줄을 직접 지운다.

CREATE TABLE board_favorite_states (
    user_id     bigint       PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    updated_at  timestamptz  NOT NULL DEFAULT now()
);
COMMENT ON TABLE board_favorite_states IS '게시판 즐겨찾기를 채운 적 있는 회원(행 있음 = 채워짐, 이후 빈 목록은 회원이 모두 뺀 것) — V277, board-favorites-contract';

CREATE TABLE board_favorites (
    id          bigint       PRIMARY KEY,
    user_id     bigint       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    board_id    bigint       NOT NULL REFERENCES boards (id) ON DELETE CASCADE,
    sort_order  smallint     NOT NULL,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT ux_board_favorites_user_board UNIQUE (user_id, board_id),
    CONSTRAINT ck_board_favorites_sort_order CHECK (sort_order >= 0)
);
-- 내 즐겨찾기(회원이 정한 차례)
CREATE INDEX ix_board_favorites_user_sort ON board_favorites (user_id, sort_order);
-- 게시판 삭제 CASCADE
CREATE INDEX ix_board_favorites_board ON board_favorites (board_id);
COMMENT ON TABLE board_favorites IS '회원의 즐겨찾기 게시판 — (회원, 게시판) 유일, sort_order 작을수록 앞(V277, board-favorites-contract)';
