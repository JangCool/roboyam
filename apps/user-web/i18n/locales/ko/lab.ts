/**
 * AI·로봇 연구소(가젯 페이지)의 문구 — 「마감 다가오는 일정」(`LAB_SCHEDULE`)·「AI 답 검증소」(`AI_VERIFY`) 가젯, 대회·일정 화면(`/lab/schedule`), 검증소 글 보기·목록.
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
    scheduleNote: '운영자가 공고를 보고 올려요. 신청 전에 공식 공고에서 날짜·자격을 꼭 확인하세요.',

    // ── AI 답 검증소 ─
    verifyStatus: {
        CHECKING: '검증 중',
        CORRECT: '맞음',
        WRONG: '틀림',
    },
    /** 해 본 사람 수 */
    verifyTried: '해 봄 {n}',
    /** 고친 답 수(틀림 판정 글) */
    verifyFixed: '고친 답 {n}',
    /** 가젯 머리 「질문하기 ›」 */
    verifyAsk: '질문하기',
    /** 가젯 「AI 답 검증소」 — 줄이 없다 */
    verifyEmpty: '아직 검증할 질문이 없어요',
    /** 상태 칩·거르기 줄의 읽기 이름 */
    verifyStatusLabel: '검증 상태',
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
    verifyRule: '「됐어요」 {n}명이면 「맞음」',
    verifySolve: '해결됐어요',
    verifySolved: '해결된 답',
    verifySolvedToast: '이 답으로 해결됐다고 표시했어요.',
};
