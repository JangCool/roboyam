/**
 * 개척자 칭호(pioneer-history-contract) — 작성자 줄 깃발·새싹·유령 · 게시판 개척자 띠 · 빈 게시판 모집 안내 · 내 칭호 「개척자 표시」·개척자 게시판·내려놓기 · 글쓰기 줄 서기 안내·강조 토글 · 글 ⋯ 강조 · 홈 「개척자 모집 중」 가젯.
 * 키는 `pioneer.무엇` 두 마디. `en/pioneer.ts` 와 같은 키, 같은 차례. 게시판 이름은 운영자가 정한 값(번역하지 않는다).
 */
export default {
    // 순위·깃발
    ordinal1: '첫 번째',
    ordinal2: '두 번째',
    ordinal3: '세 번째',
    ordinalN: '{n}번째',
    flagTitle: '{board} {ordinal} 개척자',
    flagTitleNoBoard: '{ordinal} 개척자',
    chip: '개척자',
    // 전설이 된 개척자(탈퇴) — 무겁지 않게
    deadName: '전설이 된 개척자',
    deadLabel: '전설이 된 개척자',
    deadTooltip: '개척하다 장렬히 승천했어요 (탈퇴)',
    privatePioneer: '비공개 개척자',
    goneBoard: '사라진 게시판 「{name}」',

    // 게시판 개척자 띠
    bandTitle: '이 게시판의 개척자',
    pending: '확정 대기',
    openSlots: '남은 자리 {n}',
    openSlotsHint: '지금 쓰면 {ordinal} 개척자',
    bandHistory: '연혁',

    // 빈 게시판 모집 안내
    recruitTitle: '이 게시판의 개척자를 기다려요',
    recruitLead: '처음 글을 쓴 {n}명에게',
    boardPioneerName: '{board} 개척자',
    recruitTail: '칭호를 드려요.',
    recruitForever: '칭호는 다시 얻을 수 없고 계속 남아요.',
    slotsLabel: '개척자 자리',
    slotFirst: '첫 번째',
    slotEmpty: '비어 있어요',
    benefitFlag: '영구 깃발 표시',
    benefitPoint: '글쓰기 포인트 더',
    benefitPointN: '포인트 {n}배',
    benefitHighlight: '내 글 강조',
    benefitHighlightN: '한 달 {n}번 글 강조',
    ruleLine: '본문 {chars}자 이상 · {days}일 동안 글이 남아 있으면 확정돼요',
    ruleLineGeneric: '글이 지워지지 않고 본문이 충분히 길면 며칠 뒤 확정돼요',
    writeWaitPosts: '{board} 개척자 줄은 글을 {min}개 이상 쓴 회원부터 설 수 있어요 · 다른 글 {left}개를 더 쓰면 그다음 글부터 서요',
    writeWaitLevel: '{board} 개척자 줄은 Lv.{level} 이상부터 설 수 있어요',
    recruitWrite: '첫 글 쓰고 개척자 되기',

    // 내 칭호 — 개척자 표시
    displayHeading: '개척자 표시',
    displayHint: '개척자인 게시판의 목록·글·댓글에서만 적용돼요. 다른 곳에서는 위의 대표 칭호 규칙을 따라요.',
    displayPioneerOnly: '개척자만 (기본)',
    displayPioneerOnlyHint: '그 게시판 안에서는 대표 칭호 대신 깃발',
    displayBoth: '둘 다',
    displayBothHint: '대표 칭호 옆에 깃발을 함께',
    displayTitleOnly: '대표 칭호만',
    displayTitleOnlyHint: '깃발은 보이지 않아요',
    displayHiddenNote: '대표 칭호를 「안 보이기」로 고르면 깃발도 함께 숨겨요.',
    displaySaved: '개척자 표시를 바꿨어요.',

    // 내 칭호 — 개척자 게시판
    myHeading: '개척자 게시판 {count}곳',
    myConfirmed: '{rank}번째 개척자',
    myConfirmedAt: '{rank}번째 개척자 · {date} 확정',
    myPending: '{rank}번째 · 확정 대기',
    myPendingAt: '{rank}번째 · 확정 대기 · {date} 확정 예정',
    myWaiting: '대기 {n}번째 — 앞 순번이 내려놓으면 이어받아요',
    myHighlightActive: '강조 중 · {date}까지',
    myHighlightLeft: '강조 이번 달 {n}번 남음',
    myNote: '개척자는 게시판마다 정해진 자리만 있어요. 누가 내려놓거나 박탈되면 다음 순번이 이어받아요.',
    stepDown: '내려놓기',
    stepDownTitle: '{board} 개척자를 내려놓을까요?',
    stepDownMessage: '다음 순번에게 자리가 넘어가고, 뒤 순번이 한 칸씩 올라가요. 이 게시판의 개척자는 다시 받을 수 없어요. 강조 중인 글은 강조가 꺼져요.',
    stepDownDone: '{board} 개척자를 내려놓았어요.',

    // 글쓰기
    writeQueueTitle: '이 글로 {board} 개척자 줄에 서요',
    highlightTitle: '개척자 강조',
    highlightText: '이 글을 {board} 목록에서 {days}일 동안 강조해요. 언제든 끌 수 있어요.',
    highlightBusy: '이미 강조 중인 글이 있어요. 그 글의 강조가 끝나면 켤 수 있어요.',
    highlightUsedUp: '이번 달 강조 횟수를 다 썼어요. 다음 달 1일에 다시 채워져요.',
    highlightLeftLabel: '이번 달 남은 횟수',
    highlightStarted: '개척자 강조를 켰어요.',
    highlightFailedAfterSave: '글은 올렸지만 강조를 켜지 못했어요 — {message}',

    // 글 ⋯ 메뉴
    postMenu: '글 메뉴',
    menuHighlightOn: '개척자 강조 켜기 (이번 달 {n}번 남음)',
    menuHighlightOff: '개척자 강조 끄기',
    highlightOffTitle: '강조를 끌까요?',
    highlightOffMessage: '끈 것도 이번 달 횟수에 들어가요.',
    highlightOffConfirm: '끄기',
    highlightEnded: '개척자 강조를 껐어요.',

    // 홈 가젯 「개척자 모집 중」
    gadgetLead: '게시판마다 처음 쓴 사람에게 칭호',
    gadgetFirstOpen: '첫 번째 자리 비어 있음',
    gadgetItemLabel: '{board} — 남은 자리 {n}',
    gadgetRest: '외 {n}곳',
    gadgetAll: '전체 게시판',
};
