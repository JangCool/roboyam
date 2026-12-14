/**
 * Pioneer title (pioneer-history-contract). Same keys and order as `ko/pioneer.ts`. Board names come from operators (not translated).
 */
export default {
    // Rank · flag
    ordinal1: '1st',
    ordinal2: '2nd',
    ordinal3: '3rd',
    ordinalN: '#{n}',
    flagTitle: '{ordinal} pioneer of {board}',
    flagTitleNoBoard: '{ordinal} pioneer',
    chip: 'Pioneer',
    // Legendary pioneer (withdrawn) — keep it light
    deadName: 'Legendary pioneer',
    deadLabel: 'Legendary pioneer',
    deadTooltip: 'Ascended gloriously while pioneering (left the site)',
    privatePioneer: 'Private pioneer',
    goneBoard: 'Removed board "{name}"',

    // Board pioneer band
    bandTitle: 'Pioneers of this board',
    pending: 'Pending',
    openSlots: '{n} spot(s) left',
    openSlotsHint: 'Post now to be the {ordinal} pioneer',
    bandHistory: 'History',

    // Empty board recruiting
    recruitTitle: 'This board is waiting for its pioneers',
    recruitLead: 'The first {n} writers get the',
    boardPioneerName: '{board} pioneer',
    recruitTail: 'title.',
    recruitForever: 'The title can never be earned again and stays forever.',
    slotsLabel: 'Pioneer spots',
    slotFirst: 'First',
    slotEmpty: 'Open',
    benefitFlag: 'Permanent flag',
    benefitPoint: 'Bonus writing points',
    benefitPointN: '{n}x points',
    benefitHighlight: 'Highlight your posts',
    benefitHighlightN: 'Highlight {n} posts a month',
    ruleLine: 'Confirmed when the post has {chars}+ characters and stays up for {days} days',
    ruleLineGeneric: 'Confirmed a few days later if the post stays up and is long enough',
    writeWaitPosts: 'The {board} pioneer line opens to members with {min}+ posts · write {left} more post(s) first, then your next post joins',
    writeWaitLevel: 'The {board} pioneer line opens at Lv.{level}',
    recruitWrite: 'Write the first post',

    // My titles — pioneer display
    displayHeading: 'Pioneer display',
    displayHint: 'Applies only in lists, posts and comments of boards you pioneered. Elsewhere the main title rule above applies.',
    displayPioneerOnly: 'Pioneer only (default)',
    displayPioneerOnlyHint: 'Flag instead of your main title on that board',
    displayBoth: 'Both',
    displayBothHint: 'Flag next to your main title',
    displayTitleOnly: 'Main title only',
    displayTitleOnlyHint: 'No flag',
    displayHiddenNote: 'If you hide your main title, the flag is hidden too.',
    displaySaved: 'Pioneer display updated.',

    // My titles — pioneer boards
    myHeading: 'Pioneer boards ({count})',
    myConfirmed: 'Pioneer #{rank}',
    myConfirmedAt: 'Pioneer #{rank} · confirmed {date}',
    myPending: '#{rank} · pending',
    myPendingAt: '#{rank} · pending · confirms {date}',
    myWaiting: 'Waiting #{n} — you move up if someone steps down',
    myHighlightActive: 'Highlighted until {date}',
    myHighlightLeft: '{n} highlight(s) left this month',
    myNote: 'Each board has a fixed number of pioneer spots. If someone steps down or is removed, the next in line moves up.',
    stepDown: 'Step down',
    stepDownTitle: 'Step down as {board} pioneer?',
    stepDownMessage: 'Your spot passes to the next in line and everyone behind moves up. You can never be a pioneer of this board again. Any active highlight ends.',
    stepDownDone: 'You stepped down as {board} pioneer.',

    // Write
    writeQueueTitle: 'This post puts you in line to be a {board} pioneer',
    highlightTitle: 'Pioneer highlight',
    highlightText: 'Highlights this post in the {board} list for {days} days. You can turn it off any time.',
    highlightBusy: 'Another post is already highlighted. You can turn this on after it ends.',
    highlightUsedUp: 'No highlights left this month. They refill on the 1st.',
    highlightLeftLabel: 'Left this month',
    highlightStarted: 'Pioneer highlight is on.',
    highlightFailedAfterSave: 'The post is up, but the highlight could not be turned on — {message}',

    // Post ⋯ menu
    postMenu: 'Post menu',
    menuHighlightOn: 'Turn on pioneer highlight ({n} left this month)',
    menuHighlightOff: 'Turn off pioneer highlight',
    highlightOffTitle: 'Turn off the highlight?',
    highlightOffMessage: 'It still counts toward this month.',
    highlightOffConfirm: 'Turn off',
    highlightEnded: 'Pioneer highlight is off.',

    // Home gadget "Pioneers wanted"
    gadgetLead: 'First writers on each board get a title',
    gadgetFirstOpen: 'First spot open',
    gadgetItemLabel: '{board} — {n} spot(s) left',
    gadgetRest: '+{n} more',
    gadgetAll: 'All boards',
};
