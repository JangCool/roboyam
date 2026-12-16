/**
 * IROBIT 한 줄 토크의 문구(irobit-talk-contract) — 홈 가젯(`IROBIT_TALK`), 게시판 목록 고정 줄·「공식」 배지, 질문 글 화면(말풍선·한 줄 답·질문 제안·이 이야기 더 하는 곳).
 * 키는 `irobitTalk.무엇` 두 마디. `en/irobitTalk.ts` 와 같은 키, 같은 차례.
 */
export default {
    // ── 이름 ─
    /** 가젯 제목 기본값(운영자가 가젯 이름을 비웠을 때) */
    title: 'IROBIT 한 줄 토크',
    /** 좁은 칩(게시판 목록 고정 줄) — 로봇 그림 옆 */
    chip: '한 줄 토크',
    /** 질문 글 글쓴이 옆 주황 배지 */
    official: '공식',

    // ── 홈 가젯 ─
    /** 주제 칩 묶음의 이름(화면 읽기) */
    topics: '한 줄 토크 주제',
    topic: {
        COMMUNITY: '커뮤니티',
        AI_ROBOT: 'AI·로봇',
        STOCK: '주식',
    },
    /** 질문 위 작은 줄 — 「자유 게시판 · 답은 댓글로 달려요」 */
    boardLine: '{board} · 답은 댓글로 달려요',
    /** 답 수(주황) */
    answers: '답 {n}',
    /** 최근 답 한 줄(화면 읽기) */
    latestAnswer: '최근 답: {nickname} — {body}',
    /** 최근 답한 회원 아바타 묶음(화면 읽기) */
    recentAnswerers: '최근 답한 회원',
    /** 위 줄 오른쪽 넘기기 「‹ 1/3 ›」(화면 읽기) */
    prevTopic: '이전 주제',
    nextTopic: '다음 주제',
    pagerPosition: '주제 {n}/{total}',
    answerPlaceholder: '한 줄로 답하기…',
    /** 홈 가젯 — 걸린 질문이 하나도 없을 때(자리는 그대로 둔다) */
    empty: '아직 올라온 질문이 없어요',
    /** 빈 가젯 아래 한 줄 */
    emptyHint: '아이로빗이 곧 새 질문을 올려요.',
    answerSubmit: '답하기',
    answerSent: '답을 달았어요',
    /** 비회원 답 — 펼친 칸 아래 안내(공개 지연이 있을 때 · 없을 때) */
    guestDelayNote: '비회원 답은 {time} 뒤에 모두에게 보여요. 비밀번호는 고치거나 지울 때 써요.',
    guestNote: '비밀번호는 고치거나 지울 때 써요.',
    /** 비회원 답을 올린 뒤 */
    guestSentDelayed: '답을 올렸어요. {time} 뒤에 모두에게 보여요',
    delayHours: '{n}시간',
    delayMinutes: '{n}분',
    answerTooLong: '{max}자까지 쓸 수 있어요',

    // ── 게시판 목록 고정 줄 ─
    /** 고정 줄 목록 이름(화면 읽기) */
    pinList: '지금 걸린 한 줄 토크',
    /** 고정 줄 날짜 — 오늘 올린 질문 */
    today: '오늘',

    // ── 질문 글 화면 ─
    /** 말풍선 아래 작은 안내 */
    rule: '※ 사람·정당 찬반보다 「내 경험」을 나눠요.',
    /** 댓글 제목 「답 N」 */
    answerHeading: '답',
    /** 입력칸 안내 — 「한 줄로 답하기… (100자까지)」 */
    answerPlaceholderMax: '한 줄로 답하기… ({max}자까지)',
    /** 글자 수 「0 / 100」 */
    counter: '{n} / {max}',
    writeMoreLead: '할 말이 많다면?',
    /** 「AI 게시판에 글로 쓰기 ›」 */
    writeMoreLink: '{board}에 글로 쓰기',
    suggestNote: '회원 제안 중에서 아이로빗이 골라 올려요',
    suggestOpen: '질문 제안',
    suggestTitle: '질문 제안하기',
    suggestHint: '아이로빗이 물어봤으면 하는 질문을 한 줄로 적어 주세요. 운영진이 골라 올려요.',
    suggestPlaceholder: '예) 요즘 가장 잘 산 물건은?',
    suggestSubmit: '제안하기',
    suggestSent: '질문 제안을 보냈어요. 고마워요!',
    moreTitle: '이 이야기 더 하는 곳',
    moreGo: '게시판 가기',

    // ── 홈 위 시트(가젯의 질문·「답 N」을 누르면) ─
    /** 질문 말풍선 위 작은 줄 — 「자유 게시판에서 묻습니다 · 12월 14일」의 앞부분 */
    askedIn: '{board} 게시판에서 묻습니다',
    /** 정렬 단추 묶음(화면 읽기) */
    sortLabel: '답 정렬',
    sortLatest: '최신',
    sortOldest: '오래된',
    /** 내 답 표시 */
    mine: '나',
    /** 방금 단 답 */
    newAnswer: '새 답',
    /** ♡ 단추(화면 읽기) — 「공감 3」 */
    likeLabel: '공감 {n}',
    /** 최신순일 때 아래에 더 있는 답 */
    olderAnswers: '이전 답 더 보기',
    /** 오래된순일 때 아래에 더 있는 답 */
    moreAnswers: '답 더 보기',
    answersLoading: '답을 불러오는 중',
    answersEmpty: '아직 답이 없어요. 첫 답을 달아 보세요!',
    /** 아래 고정 줄 왼쪽 — 그 게시판의 한 줄 토크 말머리 목록 */
    pastTalks: '지난 토크',
    /** 아래 고정 줄 오른쪽 앞마디 — 뒤에 「{게시판}에 글로 쓰기 ›」 */
    sheetWriteLead: '할 말이 많다면',
    answerPlaceholderSheet: '이 질문에 한 줄로 답하기…',
};
