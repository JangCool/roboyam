/**
 * AI & robot lab (gadget page) — the 「Upcoming deadlines」(`LAB_SCHEDULE`) and 「Q&A」(`AI_VERIFY`) gadgets, the schedule page (`/lab/schedule`), and the Q&A board.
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

    // ── Q&A (first AI answer + accepted answer) ─
    verifyStatus: {
        UNSOLVED: 'Open',
        SOLVED: 'Solved',
    },
    /** Answer count (gadget row) */
    verifyAnswers: 'Answers {n}',
    verifyAsk: 'Ask',
    /** Q&A gadget — no rows */
    verifyEmpty: 'No questions yet',
    verifyStatusLabel: 'Status',
    verifyFilterAll: 'All',
    verifyFilterEmpty: 'No posts with this status.',
    verifyPanelTitle: 'First AI answer — try it and tell us if it works',
    verifyAuto: 'Auto answer',
    verifyTriedLabel: 'I tried it',
    verifyWorked: 'Worked',
    verifyFailed: "Didn't work",
    verifyVoteAria: '{name}: {n}',
    /** Accept answer (asker only) */
    verifyPick: 'Accept',
    verifyPicked: 'Accepted',
    verifyPickedToast: 'You accepted this answer.',
};
