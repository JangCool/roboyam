/**
 * AI & robot lab (gadget page) — the 「Upcoming deadlines」(`LAB_SCHEDULE`) and 「AI answer check」(`AI_VERIFY`) gadgets, the schedule page (`/lab/schedule`), and the answer-check board.
 * Same keys, same order as `ko/lab.ts`.
 */
export default {
    // ── Upcoming deadlines ─
    dDay: 'D-day',
    dMinus: 'D-{n}',
    scheduleAll: 'All',

    // ── Schedule page ─
    scheduleTitle: 'Contests & events',
    scheduleLead: 'Robot contests, AI hackathons, grants and seminar deadlines in one place.',
    scheduleReport: 'Suggest an event',
    scheduleReportSoon: 'Event suggestions are coming soon.',
    scheduleKindNav: 'Event type',
    scheduleKindAll: 'All',
    scheduleKind: {
        CONTEST: 'Contest',
        HACKATHON: 'Hackathon',
        SUPPORT: 'Grant',
        EVENT: 'Event & seminar',
    },
    scheduleGroup: {
        THIS_WEEK: 'This week',
        NEXT_WEEK: 'Next week',
        LATER: 'Later',
    },
    scheduleDeadline: 'Deadline',
    scheduleEmpty: 'No upcoming events of this type.',
    scheduleRemind: 'Remind me the day before',
    scheduleRemindOn: "We'll remind you the day before the deadline.",
    scheduleRemindOff: 'Reminder turned off.',
    /** Row link label suffix (new tab) */
    scheduleOpenNotice: '(official notice, opens in a new tab)',
    /** Upcoming events gadget — nothing left */
    scheduleGadgetEmpty: 'No upcoming events.',
    scheduleNote: 'Our team adds these from official notices. Please check dates and eligibility in the official notice before applying.',

    // ── AI answer check ─
    verifyStatus: {
        CHECKING: 'Pending',
        CORRECT: 'Right',
        WRONG: 'Wrong',
    },
    verifyTried: 'Tried {n}',
    verifyFixed: 'Fixes {n}',
    verifyAsk: 'Ask',
    /** AI answer check gadget — no rows */
    verifyEmpty: 'No questions to check yet',
    verifyStatusLabel: 'Check status',
    verifyFilterAll: 'All',
    verifyFilterEmpty: 'No posts with this status.',
    verifyPanelTitle: 'First AI answer — try it and tell us if it works',
    verifyAuto: 'Auto answer',
    verifyTriedLabel: 'I tried it',
    verifyWorked: 'Worked',
    verifyFailed: "Didn't work",
    verifyVoteAria: '{name}: {n}',
    verifyRule: '{n} 「Worked」 votes mark it 「Right」',
    verifySolve: 'Solved it',
    verifySolved: 'Solved',
    verifySolvedToast: 'Marked as the answer that solved it.',
};
