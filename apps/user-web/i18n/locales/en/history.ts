/**
 * IROBIT history hall (pioneer-history-contract). Same keys and order as `ko/history.ts`. Entry titles come from the server (`title`·`titleEn`).
 */
export default {
    title: 'IROBIT History Hall',
    lead: 'Everything that happened on IROBIT, in date order. Records are never deleted.',
    leadBoard: 'Every footprint on this board, from the very beginning.',
    loading: 'Loading the history hall',
    loadFailed: 'Could not load the history hall',
    empty: 'No records yet',
    emptyHint: 'Records pile up here as boards open and first posts arrive.',
    more: 'Show more',

    // Filters
    filterLabel: 'Record type',
    filter: {
        ALL: 'All',
        PIONEER: 'Pioneers',
        BOARD: 'Boards',
        MILESTONE: 'Milestones',
        OPS: 'Staff notes',
    },
    boardLabel: 'Choose a board',
    boardSearch: 'Find a board',
    allBoards: 'All boards',

    // Board chronicle card
    chronicleLabel: '{board} history',
    chronicleSuffix: 'History',
    chronicleOpened: 'Opened {date}',
    chroniclePosts: '{n} posts',
    chronicleEntries: '{n} records',

    // Timeline
    monthLabel: '{month} {year}',
    months: {
        m1: 'January',
        m2: 'February',
        m3: 'March',
        m4: 'April',
        m5: 'May',
        m6: 'June',
        m7: 'July',
        m8: 'August',
        m9: 'September',
        m10: 'October',
        m11: 'November',
        m12: 'December',
    },
    kind: {
        BOARD_OPEN: 'Board',
        FIRST_POST: 'First post',
        PIONEER_CONFIRMED: 'Pioneer',
        PIONEER_PASSED: 'Passed on',
        PIONEER_DEAD: 'Legend',
        MILESTONE: 'Milestone',
        OPS: 'Staff note',
    },
    deletedPost: '(deleted post)',
    passedTail: 'took over as the next in line',
    deadTail: 'Ascended gloriously while pioneering. The name lives on as a legend.',
    opsBy: 'Written by staff',
    correction: 'Correction',
    privateMember: 'Private member',
    withdrawnMember: 'Former member',
};
