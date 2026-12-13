/**
 * 아이로빗 역사관 관리(pioneer-history-contract 「역사관」) — 사이트 › 역사관 화면: 기록 표 · 운영 기록 쓰기 · 정정 덧붙이기 · 숨기기/다시 보이기.
 * 키는 `history.무엇` 두 마디(묶음은 세 마디). `en/history.ts` 와 같은 키, 같은 차례.
 */
export default {
    title: '역사관',
    subtitle: '아이로빗에 일어난 일을 시간순으로 남기는 「아이로빗 역사관」의 기록이에요.',
    neverDeleted: '기록은 지우지 않아요. 고칠 때는 정정을 덧붙이고(원문은 그대로 남아요), 공개 화면에서 내릴 때는 사유를 남기고 숨겨요.',
    loadFailed: '기록을 불러오지 못했어요.',
    empty: '기록이 없어요.',
    boardGone: '사라진 게시판',
    postDeleted: '지워진 글',
    hidden: '숨김',
    shown: '보임',
    more: '더 보기',

    filter: {
        kind: '종류',
        board: '게시판',
        allBoards: '모든 게시판',
        allKinds: '전체',
    },

    col: {
        date: '날짜',
        kind: '종류',
        board: '게시판',
        title: '기록',
        hidden: '공개',
    },

    kind: {
        BOARD_OPEN: '게시판 열림',
        FIRST_POST: '첫 글',
        PIONEER_CONFIRMED: '개척자 확정',
        PIONEER_PASSED: '개척자 이어받음',
        PIONEER_DEAD: '전설이 됨',
        MILESTONE: '이정표',
        OPS: '운영 기록',
    },

    member: {
        private: '비공개 회원',
        withdrawn: '탈퇴한 회원',
        rank: ' ({rank}번)',
    },

    correction: {
        label: '정정',
        action: '정정 덧붙이기',
        title: '정정 덧붙이기',
        body: '정정 내용',
        submit: '덧붙이기',
        notice: '원문은 그대로 남고, 정정이 아래에 날짜와 함께 덧붙어요. 덧붙인 정정도 지우지 않아요.',
        done: '정정을 덧붙였어요.',
    },

    hide: {
        action: '숨기기',
        title: '기록 숨기기',
        reason: '사유',
        notice: '공개 역사관에서만 내려가고 기록은 남아요. 사유는 감사 기록에 남아요.',
        done: '기록을 숨겼어요.',
    },

    unhide: {
        action: '다시 보이기',
        title: '기록 다시 보이기',
        notice: '공개 역사관에 다시 보여요. 사유는 감사 기록에 남아요.',
        done: '기록을 다시 보이게 했어요.',
    },

    create: {
        action: '운영 기록 쓰기',
        title: '운영 기록 쓰기',
        occurredAt: '날짜',
        titleLabel: '제목',
        lengthHint: '{n} / {max}자',
        titleEn: '영어 제목',
        titleEnHelp: '영어 화면에서 보여요. 비우면 제목을 그대로 보여요.',
        board: '게시판',
        boardHelp: '고르면 그 게시판의 연혁에도 함께 보여요.',
        noBoard: '게시판 없음',
        notice: '쓴 기록은 지울 수 없어요. 잘못 쓴 곳은 정정을 덧붙이거나 숨겨요.',
        submit: '기록 남기기',
        occurredAtRequired: '날짜를 골라 주세요.',
        titleRequired: '제목을 입력해 주세요.',
        done: '운영 기록을 남겼어요.',
    },
};
