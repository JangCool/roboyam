/** 차단한 사람 — `m:닉네임`(회원) · `g:손님코드`(비회원) */
export interface StockChatBlocked {
    key: string;
    /** 목록에 보일 이름(닉네임 · 「손님-xxxx」) */
    label: string;
}

/** 북마크한 메시지(그때의 이름 · 글자 — 메시지가 정리돼도 남는다) */
export interface StockChatBookmark {
    id: string;
    name: string;
    text: string;
    createdAt: string;
}

/** 채팅 설정(이 브라우저에만) */
export interface StockChatPrefs {
    /** 글자 크기 단계 1~7(기본 4) */
    fontStep: number;
    /** @멘션 받으면 짧은 벨소리 */
    mentionSound: boolean;
    /** 회원 채팅만 보기(비회원 메시지 숨김 — 내 것은 늘 보인다) */
    membersOnly: boolean;
    /** 메시지 종목 칩을 누르면 그 차트로(끄면 글자만) */
    stockLink: boolean;
    /** 비속어를 ***로 가림(기본 켬) */
    profanity: boolean;
    /** 채팅방 위 속보 알림(기본 켬 — 사용자 2026-12-14) */
    breakingToast: boolean;
    /** 스티커 효과(팡 — stock-chat-sticker-contract, 기본 켬). 끄면 팡만 없고 위 띠 · 기록은 그대로 */
    stickerFx: boolean;
    blocked: StockChatBlocked[];
    bookmarks: StockChatBookmark[];
}

/** 작성자 꼴(회원 닉네임 · 비회원 코드)만 보는 최소 모양 */
interface Author {
    nickname: string;
    guestCode: string | null;
}

/** 글자 크기 단계별 배율(4 = 지금 크기) */
const FONT_SCALE = [0.85, 0.92, 0.96, 1, 1.08, 1.16, 1.25] as const;

/**
 * 비속어(가림 켬일 때 ***) — 흔한 욕설 낱말만 짧게 둔다(가림은 보기 편의일 뿐, 막기는 서버의 홍보 낱말 · 운영자 가리기가 맡는다).
 * 낱말 안의 띄어쓰기 · 점은 건너뛰고 맞춘다(「씨 발」 · 「시.발」). 뒤에 오면 낱말이 바뀌는 글자는 빼고 맞춘다(「시발점」 · 「졸라맨」).
 */
const PROFANITY: Array<[word: string, notBefore?: string]> = [
    ['씨발'],
    ['시발', '점'],
    ['씨바'],
    ['씨팔'],
    ['시팔'],
    ['ㅅㅂ'],
    ['ㅆㅂ'],
    ['병신'],
    ['ㅂㅅ'],
    ['븅신'],
    ['개새끼'],
    ['개새기'],
    ['개색기'],
    ['좆'],
    ['존나'],
    ['졸라', '맨'],
    ['ㅈㄴ'],
    ['지랄'],
    ['ㅈㄹ'],
    ['미친놈'],
    ['미친년'],
    ['엿먹어'],
    ['fuck'],
    ['shit'],
    ['bitch'],
];
const GAP = '[\\s.·_\\-]*';
const PROFANITY_RE = new RegExp(PROFANITY.map(([w, notBefore]) => [...w].map((c) => c.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')).join(GAP) + (notBefore ? `(?!${notBefore})` : '')).join('|'), 'gi');

/**
 * 채팅 설정의 순수 규칙 — 저장 모양 읽기(틀린 값은 기본으로), 글자 크기, 작성자 키, 비속어 가림.
 */
export default class UtilStockChatPrefs {
    static readonly STORAGE_KEY = 'irobit.stockChat.prefs';
    static readonly FONT_MIN = 1;
    static readonly FONT_MAX = FONT_SCALE.length;
    static readonly FONT_DEFAULT = 4;
    static readonly BLOCK_MAX = 100;
    static readonly BOOKMARK_MAX = 50;
    static readonly BOOKMARK_TEXT_MAX = 200;

    static defaults(): StockChatPrefs {
        return { fontStep: UtilStockChatPrefs.FONT_DEFAULT, mentionSound: false, membersOnly: false, stockLink: true, profanity: true, breakingToast: true, stickerFx: true, blocked: [], bookmarks: [] };
    }

    /** 저장된 글자(JSON) → 설정. 없거나 깨졌으면 기본, 칸마다 꼴이 틀리면 그 칸만 기본 */
    static read(raw: string | null): StockChatPrefs {
        const base = UtilStockChatPrefs.defaults();
        if (!raw) return base;
        let v: unknown;
        try {
            v = JSON.parse(raw);
        } catch {
            return base;
        }
        if (!v || typeof v !== 'object') return base;
        const o = v as Record<string, unknown>;
        const bool = (x: unknown, d: boolean) => (typeof x === 'boolean' ? x : d);
        const blocked = Array.isArray(o.blocked)
            ? o.blocked.filter((b): b is StockChatBlocked => !!b && typeof b === 'object' && typeof (b as StockChatBlocked).key === 'string' && typeof (b as StockChatBlocked).label === 'string').slice(0, UtilStockChatPrefs.BLOCK_MAX)
            : [];
        const bookmarks = Array.isArray(o.bookmarks)
            ? o.bookmarks
                  .filter((b): b is StockChatBookmark => {
                      const x = b as StockChatBookmark;
                      return !!b && typeof b === 'object' && typeof x.id === 'string' && typeof x.name === 'string' && typeof x.text === 'string' && typeof x.createdAt === 'string';
                  })
                  .slice(0, UtilStockChatPrefs.BOOKMARK_MAX)
            : [];
        return {
            fontStep: typeof o.fontStep === 'number' ? UtilStockChatPrefs.clampFont(o.fontStep) : base.fontStep,
            mentionSound: bool(o.mentionSound, base.mentionSound),
            membersOnly: bool(o.membersOnly, base.membersOnly),
            stockLink: bool(o.stockLink, base.stockLink),
            profanity: bool(o.profanity, base.profanity),
            breakingToast: bool(o.breakingToast, base.breakingToast),
            stickerFx: bool(o.stickerFx, base.stickerFx),
            blocked,
            bookmarks,
        };
    }

    static clampFont(step: number): number {
        if (!Number.isFinite(step)) return UtilStockChatPrefs.FONT_DEFAULT;
        return Math.min(UtilStockChatPrefs.FONT_MAX, Math.max(UtilStockChatPrefs.FONT_MIN, Math.round(step)));
    }

    /** 글자 크기 배율(단계 → 배수) */
    static fontScale(step: number): number {
        return FONT_SCALE[UtilStockChatPrefs.clampFont(step) - 1]!;
    }

    /** 작성자 키 — 회원 `m:닉네임` · 비회원 `g:손님코드` */
    static who(m: Author): string {
        return m.guestCode ? `g:${m.guestCode}` : `m:${m.nickname}`;
    }

    /** 비속어 가림 — 맞은 글자 수만큼 `*`(띄어쓰기 · 점은 그대로 두지 않고 함께 가린다) */
    static mask(text: string): string {
        return text.replace(PROFANITY_RE, (hit) => '*'.repeat([...hit].length));
    }

    /** 비속어가 들어 있는가 */
    static hasProfanity(text: string): boolean {
        PROFANITY_RE.lastIndex = 0;
        const found = PROFANITY_RE.test(text);
        PROFANITY_RE.lastIndex = 0;
        return found;
    }
}
