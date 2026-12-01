/**
 * 「/」 넣기 메뉴·「:」 최근 로보티콘 줄(계약 editor-quick-insert)의 순수 규칙 — 항목 차례·거르기·여는 글자 판정.
 * 화면 글자(항목 이름)는 쓰는 쪽이 `t('richEditor.quick.<key>')` 로 고른다. 여기 있는 낱말(`ALIASES`)은 보이는 글자가 아니라 거르기용 찾기 낱말이다(한국어·영어 둘 다).
 */

/** 넣기 메뉴 항목 — 이 차례로 보인다 */
export type RichQuickItemKey = 'emoticon' | 'jjal' | 'image' | 'youtube' | 'link' | 'divider';

/** 여는 글자의 종류 — 「/」 넣기 메뉴, 「:」 최근 로보티콘 줄 */
export type RichQuickKind = 'slash' | 'colon';

export const RICH_QUICK_ITEMS: readonly RichQuickItemKey[] = ['emoticon', 'jjal', 'image', 'youtube', 'link', 'divider'];

/** 항목 아이콘(PrimeIcons) */
export const RICH_QUICK_ICONS: Record<RichQuickItemKey, string> = {
    emoticon: 'pi pi-face-smile',
    jjal: 'pi pi-images',
    image: 'pi pi-image',
    youtube: 'pi pi-youtube',
    link: 'pi pi-link',
    divider: 'pi pi-minus',
};

/** 거르기용 찾기 낱말 — 화면 언어와 상관없이 둘 다 받는다 */
const ALIASES: Record<RichQuickItemKey, readonly string[]> = {
    emoticon: ['로보티콘', '이모티콘', '이모지', 'emoticon', 'emoji', 'robotikon'],
    jjal: ['짤', '내짤', 'jjal', 'meme', 'gif'],
    image: ['사진', '이미지', '그림', 'image', 'photo', 'picture'],
    youtube: ['유튜브', '영상', 'youtube', 'video'],
    link: ['링크', '주소', 'link', 'url'],
    divider: ['구분선', '가로줄', 'divider', 'line', 'hr'],
};

/** 여는 글자 */
export const RICH_QUICK_CHAR: Record<RichQuickKind, string> = { slash: '/', colon: ':' };

/** 「/」 뒤 거르기 글자의 최대 길이 — 넘으면 메뉴를 닫는다(보통 글로 본다) */
export const RICH_QUICK_QUERY_MAX = 20;

const CHO = ['ㄱ', 'ㄲ', 'ㄴ', 'ㄷ', 'ㄸ', 'ㄹ', 'ㅁ', 'ㅂ', 'ㅃ', 'ㅅ', 'ㅆ', 'ㅇ', 'ㅈ', 'ㅉ', 'ㅊ', 'ㅋ', 'ㅌ', 'ㅍ', 'ㅎ'];
const JUNG = ['ㅏ', 'ㅐ', 'ㅑ', 'ㅒ', 'ㅓ', 'ㅔ', 'ㅕ', 'ㅖ', 'ㅗ', 'ㅘ', 'ㅙ', 'ㅚ', 'ㅛ', 'ㅜ', 'ㅝ', 'ㅞ', 'ㅟ', 'ㅠ', 'ㅡ', 'ㅢ', 'ㅣ'];
const JONG = ['', 'ㄱ', 'ㄲ', 'ㄳ', 'ㄴ', 'ㄵ', 'ㄶ', 'ㄷ', 'ㄹ', 'ㄺ', 'ㄻ', 'ㄼ', 'ㄽ', 'ㄾ', 'ㄿ', 'ㅀ', 'ㅁ', 'ㅂ', 'ㅄ', 'ㅅ', 'ㅇ', 'ㅈ', 'ㅊ', 'ㅋ', 'ㅌ', 'ㅍ', 'ㅎ'];

export default class UtilRichQuick {
    /**
     * 한글 음절을 낱자로 푼다(「롭」 → 「ㄹㅗㅂ」) — 입력 중인 글자(조합 중)로도 걸러지게.
     * @param {string} text - 글자.
     * @returns {string} 낱자로 푼 소문자 글자.
     */
    static jamo(text: string): string {
        let out = '';
        for (const ch of text.toLowerCase()) {
            const code = ch.charCodeAt(0) - 0xac00;
            if (code < 0 || code > 11171) {
                out += ch;
                continue;
            }
            out += (CHO[Math.floor(code / 588)] ?? '') + (JUNG[Math.floor((code % 588) / 28)] ?? '') + (JONG[code % 28] ?? '');
        }
        return out;
    }

    /**
     * 거르기 글자에 맞는가 — 화면 이름이나 찾기 낱말 가운데 하나에 들어 있으면(빈 거르기는 모두).
     * @param {RichQuickItemKey} key - 항목.
     * @param {string} label - 화면 이름.
     * @param {string} query - 「/」 뒤에 친 글자.
     * @returns {boolean} 맞으면 true.
     */
    static matches(key: RichQuickItemKey, label: string, query: string): boolean {
        const q = UtilRichQuick.jamo(query.trim());
        if (!q) return true;
        return [label, ...ALIASES[key]].some((word) => UtilRichQuick.jamo(word).includes(q));
    }

    /**
     * 여는 글자 앞이 줄 맨 앞이거나 띄어쓰기인가.
     * @param {string} before - 여는 글자 바로 앞 한 글자(줄 맨 앞이면 빈 글자).
     * @returns {boolean} 열어도 되면 true.
     */
    static openerAllowed(before: string): boolean {
        return before === '' || /\s/.test(before);
    }

    /**
     * 「/」 뒤 거르기 글자가 아직 메뉴를 열어 둘 만한가 — 띄어쓰기·줄바꿈이 없고 길이 한도 안.
     * @param {string} query - 「/」 뒤 글자.
     * @returns {boolean} 열어 둔다면 true.
     */
    static slashQueryOk(query: string): boolean {
        return query.length <= RICH_QUICK_QUERY_MAX && !/[\s￼/]/.test(query);
    }
}
