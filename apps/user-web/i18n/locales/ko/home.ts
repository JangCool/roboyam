/**
 * 공개 홈(`/`)과 가젯 문구 — 템플릿(테마별 겉모양 — 배치는 운영자 격자)·가젯 껍데기·가젯 종류별 조각(`components/gadget/`·`components/themes/*Home.vue`).
 * 가젯 제목·「더보기」 글자·안내 글은 운영자가 정하는 값이라 서버가 준다(여기 없다). 키는 `home.무엇` 두 마디. `en/home.ts` 와 같은 키, 같은 차례.
 */
export default {
    // 홈 전체
    loading: '홈을 불러오는 중이에요',
    loadFailed: '홈을 불러오지 못했어요',
    investmentNote: '산업·주식 게시판의 글은 개인 의견이며 투자 권유가 아니에요. 투자 판단과 결과의 책임은 본인에게 있어요.',

    // 가젯 껍데기
    more: '더보기',
    foldOpen: '{title} 펼치기',
    foldClose: '{title} 접기',
    emptyDefault: '아직 내용이 없어요',
    emptyPosts: '아직 글이 없어요',
    emptyGallery: '아직 사진이 있는 글이 없어요',
    emptyHighlight: '아직 하이라이트가 없어요',
    emptyGroups: '아직 소개할 소모임이 없어요',
    emptyGroupBuy: '진행 중인 공동구매가 없어요',
    lockedText: '로그인하면 볼 수 있어요',
    lockedLogin: '로그인',

    // 글 줄
    commentCount: '댓글 {n}개',
    newMark: 'NEW',
    newLabel: '새 글',
    hotMark: 'HOT',
    hotLabel: '추천이 많은 글',

    // 갤러리
    galleryLabel: '사진이 있는 글',
    badgeGif: 'GIF',
    badgeVideo: '영상',
    // 모바일 뉴스형 카드 — 하이라이트(아추!) 첫 글 표시
    featuredPick: '오늘의 픽',
    newsViewContent: '내용 보기', // 가젯 카드 「내용 보기」 — 누르면 글 본문 전체 화면(GadgetPostQuickView)
    quickViewLoading: '글을 불러오는 중이에요',
    quickViewOpenPost: '글 보러 가기',
    /** 「내용 보기」 창 아래 왼쪽 — 그 글의 게시판으로 */
    quickViewGoBoard: '게시판 가기',
    imageViewerLabel: '사진 크게 보기', // 썸네일 전체 화면(GadgetImageViewer)
    imageViewerOpen: '사진 크게 보기',
    // 주식 띠 가젯(STOCK_STRIP) — 제목 기본값 · 공포·탐욕 칸 이름
    stockStripTitle: '불장연구소',
    stockStripFearGreed: '공포·탐욕',
    stockStripNight: '코스피200 야선 추정', // 모바일 주식 띠 값 줄 이름 — 야간(하이퍼리퀴드 기반 자체 추정, 실제 지수 아님)
    stockStripDay: '코스피200 주간 추정',
    // 지금 채팅 중 가젯(STOCK_CHAT — PC 전용, irobit-talk-contract) — 제목 기본값 · 머리 오른쪽 · 조용할 때
    chatGadgetTitle: '지금 채팅 중',
    chatGadgetOnline: '{n}명 대화 중',
    chatGadgetEnter: '들어가기',
    chatGadgetLast: '마지막 대화 {ago}',

    // 게시판 카드
    boardGo: '게시판 가기',
    boardGoLabel: '{name} 게시판 가기',
    boardEmpty: '아직 글이 없어요',
    boardStockNote: '투자 권유가 아니에요',
    noImage: '이미지 없음',

    // 바로가기
    quickLinks: '바로가기',

    // 공동구매
    price: '{amount}원',
    listPriceLabel: '정가 {amount}',
    discount: '{n}%',
    discountLabel: '{n}% 할인',
    groupBuyDday: 'D-{n}',
    groupBuySoon: '곧 마감',
    groupBuySold: '{n}% 판매됨',
    groupBuyLeft: '남은 수량 {n}개',
    groupBuySalesClosed: '지금은 주문을 받지 않아요',
    groupBuyGo: '공구 보러 가기',
    groupBuyPrev: '이전 공동구매',
    groupBuyNext: '다음 공동구매',
    groupBuyPick: '{n}번째 공동구매 보기',
    groupBuyPosition: '{total}개 중 {n}번째',
    periodTabs: '인기글 기간',
    periodEmpty: '이 기간의 인기글이 아직 없어요',
    rankPages: '인기글 순위 쪽',
    rankRange: '{from}~{to}',
    rankRangeLabel: '{from}~{to}위 보기',
    // 글 목록 모바일 쪽 넘기기(home-news-contract) — 아래 동그라미
    pageDots: '{name} 쪽 고르기',
    pageDot: '{total}쪽 중 {n}쪽',
    // 한 열(모바일) 가로로 미는 줄의 이름
    scrollRowLabel: '{name} — 옆으로 밀어서 더 보기',
    // 관리자 미리보기 편집(관리자 테마 화면의 실제 화면 — 홈 격자 손잡이)
    editSize: '{w}×{h}',
    editMobileOnly: '모바일만',
    editOrder: '모바일 {n}번째',
    editMoveUp: '{title} 위로',
    editMoveDown: '{title} 아래로',
    editBoardBody: '게시판 본문',
    editRemove: '{title} 빼기',
    editSettings: '{title} 설정',
    editResize: '크기 바꾸기',
    // n = 칸 수
    editTooSmall: '더 줄일 수 없어요 — 최소 {n}칸',
    editTooLarge: '{n}칸 줄여도 내용이 다 보여요',
};
