/**
 * IROBIT One-line Talk (irobit-talk-contract) — the home gadget (`IROBIT_TALK`), the board list pinned row and 「Official」 badge, and the question post (speech bubble, one-line answers, question ideas, more on this board).
 * Same keys, same order as `ko/irobitTalk.ts`.
 */
export default {
    // ── Names ─
    title: 'IROBIT One-line Talk',
    chip: 'One-line Talk',
    official: 'Official',

    // ── Home gadget ─
    topics: 'One-line Talk topics',
    topic: {
        COMMUNITY: 'Community',
        AI_ROBOT: 'AI·Robots',
        STOCK: 'Stocks',
    },
    boardLine: '{board} · Answers go in the comments',
    answers: '{n} answers',
    latestAnswer: 'Latest answer: {nickname} — {body}',
    recentAnswerers: 'Recent answerers',
    prevTopic: 'Previous topic',
    nextTopic: 'Next topic',
    pagerPosition: 'Topic {n} of {total}',
    answerPlaceholder: 'Answer in one line…',
    /** Home gadget — no question yet (the area stays) */
    empty: 'No questions yet',
    /** Line under the empty gadget */
    emptyHint: 'IROBIT will post a new question soon.',
    answerSubmit: 'Answer',
    answerSent: 'Answer posted',
    /** Guest answer — note under the opened fields (with / without a public delay) */
    guestDelayNote: 'Guest answers become visible to everyone after {time}. The password is for editing or deleting.',
    guestNote: 'The password is for editing or deleting.',
    /** After a guest answer */
    guestSentDelayed: 'Answer posted. Visible to everyone after {time}',
    delayHours: '{n} h',
    delayMinutes: '{n} min',
    answerTooLong: 'Up to {max} characters',

    // ── Board list pinned row ─
    pinList: 'Current One-line Talk',
    today: 'Today',

    // ── Question post ─
    rule: '※ Share your own experience rather than taking sides on people or parties.',
    answerHeading: 'Answers',
    answerPlaceholderMax: 'Answer in one line… (up to {max})',
    counter: '{n} / {max}',
    writeMoreLead: 'Got more to say?',
    writeMoreLink: 'Write a post in {board}',
    suggestNote: 'IROBIT picks new questions from member ideas',
    suggestOpen: 'Suggest a question',
    suggestTitle: 'Suggest a question',
    suggestHint: 'Write a question you would like IROBIT to ask, in one line. The team picks from these.',
    suggestPlaceholder: 'e.g. Best thing you bought lately?',
    suggestSubmit: 'Suggest',
    suggestSent: 'Thanks! Your question idea was sent.',
    moreTitle: 'More on this board',
    moreGo: 'Go to board',

    // ── Sheet over the home ─
    askedIn: 'Asked in {board}',
    sortLabel: 'Sort answers',
    sortLatest: 'Newest',
    sortOldest: 'Oldest',
    mine: 'Me',
    newAnswer: 'New',
    likeLabel: 'Like {n}',
    olderAnswers: 'Show earlier answers',
    moreAnswers: 'Show more answers',
    answersLoading: 'Loading answers',
    answersEmpty: 'No answers yet. Be the first!',
    pastTalks: 'Past talks',
    sheetWriteLead: 'Got more to say?',
    answerPlaceholderSheet: 'Answer this in one line…',
};
