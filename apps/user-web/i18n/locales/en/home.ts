/**
 * Public home (`/`) and gadget copy — see `ko/home.ts`. Same keys, same order.
 */
export default {
    // Home
    loading: 'Loading the home page',
    loadFailed: 'Couldn’t load the home page',
    investmentNote: 'Posts on the Industry & Stocks board are personal opinions, not investment advice. You are responsible for your own investment decisions.',

    // Gadget frame
    more: 'More',
    foldOpen: 'Expand {title}',
    foldClose: 'Collapse {title}',
    emptyDefault: 'Nothing here yet',
    emptyPosts: 'No posts yet',
    emptyGallery: 'No posts with images yet',
    emptyHighlight: 'No highlights yet',
    emptyGroups: 'No groups to show yet',
    emptyGroupBuy: 'No group buys in progress',
    lockedText: 'Log in to see this',
    lockedLogin: 'Log in',

    // Post rows
    commentCount: '{n} comments',
    newMark: 'NEW',
    newLabel: 'New post',
    hotMark: 'HOT',
    hotLabel: 'Popular post',

    // Gallery
    galleryLabel: 'Posts with images',
    badgeGif: 'GIF',
    badgeVideo: 'Video',
    // Mobile news cards — first highlight (Achu!) mark
    featuredPick: "Today's pick",
    newsViewContent: 'View', // 가젯 카드 「내용 보기」 — 누르면 글 본문 전체 화면(GadgetPostQuickView)
    quickViewLoading: 'Loading the post',
    quickViewOpenPost: 'View post',
    /** Quick view footer, left — go to the post's board */
    quickViewGoBoard: 'Go to board',
    imageViewerLabel: 'Full-size image', // 썸네일 전체 화면(GadgetImageViewer)
    imageViewerOpen: 'View image full size',
    // Stock strip gadget (STOCK_STRIP)
    stockStripTitle: 'Bull Lab',
    stockStripFearGreed: 'Fear & Greed',
    stockStripNight: 'KOSPI 200 night est.', // 모바일 주식 띠 값 줄 이름 — 야간(하이퍼리퀴드 기반 자체 추정, 실제 지수 아님)
    stockStripDay: 'KOSPI 200 day est.',
    // Chatting now gadget (STOCK_CHAT — desktop only, irobit-talk-contract)
    chatGadgetTitle: 'Chatting now',
    chatGadgetOnline: '{n} chatting',
    chatGadgetEnter: 'Join',
    chatGadgetLast: 'Last message {ago}',

    // Board cards
    boardGo: 'Go to board',
    boardGoLabel: 'Go to the {name} board',
    boardEmpty: 'No posts yet',
    boardStockNote: 'Not investment advice',
    noImage: 'No image',

    // Quick links
    quickLinks: 'Quick links',

    // Group buys
    price: '₩{amount}',
    listPriceLabel: 'List price {amount}',
    discount: '{n}%',
    discountLabel: '{n}% off',
    groupBuyDday: 'D-{n}',
    groupBuySoon: 'Ends soon',
    groupBuySold: '{n}% sold',
    groupBuyLeft: '{n} left',
    groupBuySalesClosed: 'Orders are paused right now',
    groupBuyGo: 'View group buy',
    groupBuyPrev: 'Previous group buy',
    groupBuyNext: 'Next group buy',
    groupBuyPick: 'Show group buy {n}',
    groupBuyPosition: '{n} of {total}',
    periodTabs: 'Popular period',
    periodEmpty: 'No popular posts for this period yet',
    rankPages: 'Popular rank pages',
    rankRange: '{from}–{to}',
    rankRangeLabel: 'Show ranks {from}–{to}',
    // Post list mobile pages (dots below)
    pageDots: '{name} pages',
    pageDot: 'Page {n} of {total}',
    // Horizontal swipe row (single-column / mobile home)
    scrollRowLabel: '{name} — swipe sideways for more',
    // Admin preview editing (live view in the admin theme screen — home grid handles)
    editSize: '{w}×{h}',
    editMobileOnly: 'Mobile only',
    editOrder: 'Mobile #{n}',
    editMoveUp: 'Move {title} up',
    editMoveDown: 'Move {title} down',
    editBoardBody: 'Board body',
    editRemove: 'Remove {title}',
    editSettings: '{title} settings',
    editResize: 'Resize',
    // n = rows
    editTooSmall: "Can't shrink further — at least {n} rows",
    editTooLarge: '{n} rows shorter still fits',
};
