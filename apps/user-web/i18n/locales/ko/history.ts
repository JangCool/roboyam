/**
 * 아이로빗 역사관(pioneer-history-contract 「역사관」) — `/history` 연표 · 거르기 · 게시판 연혁 카드 · 명예의 전당 링크.
 * 키는 `history.무엇` 두 마디(묶음은 세 마디). `en/history.ts` 와 같은 키, 같은 차례. 기록 제목은 서버가 준다(`title`·`titleEn`).
 */
export default {
    title: '아이로빗 역사관',
    lead: '아이로빗에 일어난 일을 날짜순으로 남겨요. 한 번 남은 기록은 지우지 않아요.',
    leadBoard: '게시판마다 처음부터 지금까지 남은 발자취예요.',
    loading: '역사관을 불러오는 중',
    loadFailed: '역사관을 불러오지 못했어요',
    empty: '아직 남은 기록이 없어요',
    emptyHint: '게시판이 열리고 첫 글이 올라오면 여기에 차곡차곡 쌓여요.',
    more: '더 보기',

    // 거르기
    filterLabel: '기록 종류',
    filter: {
        ALL: '전체',
        PIONEER: '개척자',
        BOARD: '게시판',
        MILESTONE: '이정표',
        OPS: '운영 기록',
    },
    boardLabel: '게시판 고르기',
    boardSearch: '게시판 찾기',
    allBoards: '모든 게시판',

    // 게시판 연혁 카드
    chronicleLabel: '{board} 연혁',
    chronicleSuffix: '연혁',
    chronicleOpened: '{date} 열림',
    chroniclePosts: '글 {n}개',
    chronicleEntries: '기록 {n}개',

    // 연표
    monthLabel: '{year}년 {month}',
    months: {
        m1: '1월',
        m2: '2월',
        m3: '3월',
        m4: '4월',
        m5: '5월',
        m6: '6월',
        m7: '7월',
        m8: '8월',
        m9: '9월',
        m10: '10월',
        m11: '11월',
        m12: '12월',
    },
    kind: {
        BOARD_OPEN: '게시판',
        FIRST_POST: '첫 글',
        PIONEER_CONFIRMED: '개척자',
        PIONEER_PASSED: '이어받음',
        PIONEER_DEAD: '전설',
        MILESTONE: '이정표',
        OPS: '운영 기록',
    },
    deletedPost: '(지워진 글)',
    passedTail: '님이 다음 순번으로 이어받았어요',
    deadTail: '개척하다 장렬히 승천했어요. 이름은 전설로 남아요.',
    opsBy: '운영자 기록',
    correction: '정정',
    privateMember: '비공개 회원',
    withdrawnMember: '탈퇴한 회원',
};
