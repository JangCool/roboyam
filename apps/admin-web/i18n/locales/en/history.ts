/**
 * History hall admin (pioneer-history-contract “History”) — Site › History hall: entry table, write operator entry, append correction, hide/show.
 * Same keys and order as `ko/history.ts`.
 */
export default {
    title: 'History hall',
    subtitle: 'Entries of the Irobit History hall, which records what happened on the site in time order.',
    neverDeleted: 'Entries are never deleted. To fix one, append a correction (the original stays); to take one off the public page, hide it with a reason.',
    loadFailed: 'Couldn’t load entries.',
    empty: 'No entries.',
    boardGone: 'board removed',
    postDeleted: 'deleted post',
    hidden: 'Hidden',
    shown: 'Shown',
    more: 'Load more',

    filter: {
        kind: 'Type',
        board: 'Board',
        allBoards: 'All boards',
        allKinds: 'All',
    },

    col: {
        date: 'Date',
        kind: 'Type',
        board: 'Board',
        title: 'Entry',
        hidden: 'Public',
    },

    kind: {
        BOARD_OPEN: 'Board opened',
        FIRST_POST: 'First post',
        PIONEER_CONFIRMED: 'Pioneer confirmed',
        PIONEER_PASSED: 'Pioneer seat passed',
        PIONEER_DEAD: 'Became a legend',
        MILESTONE: 'Milestone',
        OPS: 'Operator entry',
    },

    member: {
        private: 'Private member',
        withdrawn: 'Withdrawn member',
        rank: ' (#{rank})',
    },

    correction: {
        label: 'Correction',
        action: 'Append correction',
        title: 'Append correction',
        body: 'Correction',
        submit: 'Append',
        notice: 'The original stays and the correction is added below it with the date. Corrections are never deleted either.',
        done: 'Correction appended.',
    },

    hide: {
        action: 'Hide',
        title: 'Hide entry',
        reason: 'Reason',
        notice: 'It only leaves the public History hall; the entry stays. The reason is kept in the audit log.',
        done: 'Entry hidden.',
    },

    unhide: {
        action: 'Show again',
        title: 'Show entry again',
        notice: 'It appears on the public History hall again. The reason is kept in the audit log.',
        done: 'Entry shown again.',
    },

    create: {
        action: 'Write operator entry',
        title: 'Write operator entry',
        occurredAt: 'Date',
        titleLabel: 'Title',
        lengthHint: '{n} / {max}',
        titleEn: 'English title',
        titleEnHelp: 'Shown on the English site. Leave empty to show the title as is.',
        board: 'Board',
        boardHelp: 'If chosen, it also appears in that board’s history.',
        noBoard: 'No board',
        notice: 'Entries can’t be deleted. Fix mistakes by appending a correction or hiding the entry.',
        submit: 'Save entry',
        occurredAtRequired: 'Pick a date.',
        titleRequired: 'Enter a title.',
        done: 'Operator entry saved.',
    },
};
