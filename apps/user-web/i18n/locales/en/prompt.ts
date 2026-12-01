/**
 * Login prompt sheet shown when a guest tries to write, plus the delayed-comment notice — same keys and order as `ko/prompt.ts`.
 */
export default {
    // Sheet
    later: 'Not now',
    ageNotice: 'You must be 14 or older to sign up',

    // Title and description per action
    writeTitle: 'Log in to write a post',
    writeDescription: 'Guests can only read. Log in or sign up to leave a post.',
    commentTitle: 'Log in to comment',
    commentDescription: 'Only logged-in members can comment. You can read without logging in.',
    replyTitle: 'Log in to reply',
    replyDescription: 'Only logged-in members can reply. You can read without logging in.',
    opinionTitle: 'Log in to share your opinion',
    opinionDescription: 'Only logged-in members can post for/against opinions. You can read without logging in.',
    likeTitle: 'Log in to upvote',
    likeDescription: 'Only logged-in members can upvote. You can read without logging in.',
    voteTitle: 'Log in to vote',
    voteDescription: 'Only logged-in members can vote. You can read without logging in.',
    scrapTitle: 'Log in to bookmark posts',
    scrapDescription: 'Bookmarked posts appear in Bookmarks under My profile, visible only to you.',
    blockTitle: 'Log in to block members',
    blockDescription: 'Only logged-in members can block others. They will not be notified.',
    memoTitle: 'Log in to leave a note',
    memoDescription: 'Only logged-in members can write member notes. Notes are visible only to you.',
    dmTitle: 'Log in to send messages',
    dmDescription: 'You can send messages 7 days after signing up, up to 20 a day and 5 new people.',
    reportTitle: 'Log in to report',
    reportDescription: 'Only logged-in members can report. You can read without logging in.',
    dealEndTitle: 'Log in to report a deal as ended',
    dealEndDescription: 'Only logged-in members at the regular grade or above can report sold-out or price changes. You can read without logging in.',
    viewTitle: 'Log in to see it right away',
    viewDescription: 'A new comment appears a little later to visitors who are not logged in. Log in to read comments as soon as they are posted.',
    viewTimeHoursTitle: 'This comment goes public in {n} hours',
    viewTimeMinutesTitle: 'This comment goes public in {n} minutes',
    viewTimeSoonTitle: 'This comment goes public soon',
    viewTimeDescription: 'New comments appear a little later to visitors who are not logged in. Log in to read it right now.',
    // Clubs — join · create
    groupJoinTitle: 'Log in to join a club',
    groupJoinDescription: 'You can browse clubs without logging in. Only logged-in members can join or apply.',
    groupCreateTitle: 'Log in to create a club',
    groupCreateDescription: 'Only logged-in members can request a new club. You can browse without logging in.',

    // Placeholder for a hidden comment body
    delayPlaceholder: 'Log in to see it right away',
    delayPlaceholderLabel: '{name}’s comment — Log in to see it right away',
    delayAfterHours: 'Visible in {n} hours · Log in to see it now',
    delayAfterMinutes: 'Visible in {n} minutes · Log in to see it now',
    delaySoon: 'Visible soon · Log in to see it now',
    delayNoticeLabel: '{name}’s comment — {notice}',
    favoriteTitle: 'Log in to add favorites',
    favoriteDescription: 'Favorite boards gather on the second menu row, on PC and phone alike.',
};
