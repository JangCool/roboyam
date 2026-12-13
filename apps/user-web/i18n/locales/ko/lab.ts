/**
 * AI·로봇 연구소(가젯 페이지)의 문구 — 「마감 다가오는 일정」(`LAB_SCHEDULE`)·「질문·답변」(`AI_VERIFY`) 가젯, 대회·일정 화면(`/lab/schedule`), 질문·답변 글 보기·목록.
 * 키는 `lab.무엇` 두 마디. `en/lab.ts` 와 같은 키, 같은 차례.
 */
export default {
    // ── 마감 다가오는 일정 ─
    /** 오늘 마감 */
    dDay: 'D-day',
    /** 마감까지 n일 */
    dMinus: 'D-{n}',
    /** 가젯 머리 「전체 ›」(일정 화면으로) */
    scheduleAll: '전체',

    // ── 대회·일정 화면 ─
    scheduleTitle: '대회·일정',
    scheduleLead: '로봇 대회 · AI 해커톤 · 지원사업 · 세미나 마감을 한곳에서.',
    scheduleReport: '일정 제보',
    scheduleReportSoon: '일정 제보는 준비 중이에요.',
    scheduleKindNav: '일정 분류',
    scheduleKindAll: '전체',
    scheduleKind: {
        CONTEST: '대회',
        HACKATHON: '해커톤',
        SUPPORT: '지원사업',
        EVENT: '행사·세미나',
    },
    scheduleGroup: {
        THIS_WEEK: '이번 주',
        NEXT_WEEK: '다음 주',
        LATER: '그 뒤',
    },
    /** 마감 날짜 앞 읽기 이름 */
    scheduleDeadline: '마감',
    scheduleEmpty: '이 분류의 다가오는 일정이 없어요.',
    /** ☆ 읽기 이름 */
    scheduleRemind: '마감 전날 알림 받기',
    scheduleRemindOn: '마감 전날 알려 드려요.',
    scheduleRemindOff: '알림을 껐어요.',
    /** 줄 링크 읽기 이름(새 탭) */
    scheduleOpenNotice: '(공식 공고, 새 탭)',
    /** 가젯 「마감 다가오는 일정」 — 남은 일정이 없다 */
    scheduleGadgetEmpty: '다가오는 일정이 없어요.',
    /** 가젯 「경제 일정」 — 남은 일정이 없다 */
    economyGadgetEmpty: '다가오는 경제 일정이 없어요.',
    scheduleNote: '운영자가 공고를 보고 올려요. 신청 전에 공식 공고에서 날짜·자격을 꼭 확인하세요.',

    // ── 질문·답변(AI 첫 답 + 채택) ─
    verifyStatus: {
        UNSOLVED: '미해결',
        SOLVED: '해결됨',
    },
    /** 답 수(가젯 줄) */
    verifyAnswers: '답 {n}',
    /** 가젯 머리 「질문하기 ›」 · 질문·답변 게시판 글쓰기 단추 */
    verifyAsk: '질문하기',
    /** 가젯 「질문·답변」 — 줄이 없다 */
    verifyEmpty: '아직 질문이 없어요',
    /** 상태 칩·거르기 줄·글 보기 상태 글자의 읽기 이름 */
    verifyStatusLabel: '해결 상태',
    verifyFilterAll: '전체',
    verifyFilterEmpty: '이 상태의 글이 없어요.',
    /** 글 보기 AI 첫 답 칸 */
    verifyPanelTitle: 'AI 첫 답 — 맞는지 해 보고 알려 주세요',
    verifyAuto: '자동 답변',
    verifyTriedLabel: '해 봤더니',
    verifyWorked: '됐어요',
    verifyFailed: '안 됐어요',
    /** 「됐어요」·「안 됐어요」 단추 읽기 이름 */
    verifyVoteAria: '{name} {n}명',
    /** 채택(글쓴이만 — 글에 하나) */
    verifyPick: '채택하기',
    verifyPicked: '채택됨',
    verifyPickedToast: '이 답을 채택했어요.',
    /** 다른 답이 채택돼 있을 때(24시간 안 한 번) */
    verifyChange: '이 답으로 바꾸기',
    verifyUnpick: '채택 취소',
    /** 채택 취소·바꾸기 마감 — {at} = 짧은 날짜·시각 */
    verifyChangeUntil: '{at}까지',
    verifyPickConfirmTitle: '이 답을 채택할까요?',
    verifyPickConfirmMessage: '채택하면 24시간 안에 한 번만 취소하거나 바꿀 수 있어요.',
    verifyChangeConfirmTitle: '이 답으로 바꿀까요?',
    verifyChangeConfirmMessage: '바꾸면 더는 취소하거나 바꿀 수 없어요.',
    verifyUnpickConfirmTitle: '채택을 취소할까요?',
    verifyUnpickConfirmMessage: '취소한 뒤 다시 채택한 답은 바꿀 수 없어요.',
    verifyChangedToast: '채택한 답을 바꿨어요.',
    verifyUnpickedToast: '채택을 취소했어요.',
    /** AI 첫 답 칸 — 만드는 중 */
    verifyWaiting: 'AI 가 답을 쓰고 있어요(보통 10분 안)',
    /** AI 첫 답을 하루 상한 때문에 달지 않았다 */
    verifyLimitReached: '오늘 AI 답 한도가 찼어요.',

    // ── 질문·답변형 글 보기 — 답 카드 ─
    /** 답 카드 구획 제목(「답변 n」) */
    answersTitle: '답변',
    /** 사람 답이 아직 없다 */
    answersEmpty: '아직 회원 답변이 없어요. 아는 만큼 답해 주세요.',
    /** 새 답 입력 위 */
    answerWrite: '답변 쓰기',
    answerPlaceholder: '해 본 방법이나 확인할 점을 적어 주세요',
    /** 글 양식 상자(본문 맨 앞 표)의 읽기 이름 */
    specLabel: '질문 양식',
};
