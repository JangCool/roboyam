import UtilDmContact from '~/utils/util-dm-contact';
import UtilRichEmoticon from '#layers/rich-editor/utils/util-rich-emoticon';
import UtilRichFormats from '#layers/rich-editor/utils/util-rich-formats';

/** 채팅 내용의 한 조각 — 같은 서식이 이어진 글자 */
export interface StockChatRun {
    text: string;
    bold: boolean;
    /** 팔레트 글자색(`#rrggbb`) — 기본 색이면 null */
    color: string | null;
}

/** 채팅 글자의 한 토막 — 「@닉네임」 부르기면 `nick` 이 그 닉네임 */
export interface StockChatMentionPart {
    text: string;
    nick: string | null;
}

/** 채팅 이미지 한도(관리자 설정 모양) */
interface ImageLimit {
    enabled: boolean;
    windowMinutes: number;
    count: number;
}

/** 내용째 버리는 태그 — 글자도 남기지 않는다 */
const DROP_TAGS = new Set(['script', 'style', 'template', 'iframe', 'object', 'embed', 'noscript', 'svg', 'math', 'video', 'audio', 'picture', 'canvas', 'textarea', 'select', 'input', 'button', 'head', 'title', 'meta', 'link']);
/** 팔레트 글자색(서버 RichText colorSpan 팔레트와 같은 값 — `UtilRichFormats.TEXT_COLORS`) */
const PALETTE = new Set(UtilRichFormats.TEXT_COLORS.map((o) => o.value));
/** 로보티콘 ID(서버 `EmoticonGuard` 와 같은 꼴 — 1~19자리 숫자) */
const EMOTICON_ID = /^\d{1,19}$/;
/** 공백 모음(줄바꿈 · nbsp 포함) — 한 줄 채팅이라 한 칸으로 줄인다 */
const SPACES = /[\s ]+/g;

/**
 * 주식 페이지 실시간 채팅의 순수 규칙(stock-page-contract 3차 채팅) — 내용 HTML 정리(허용: 굵게 · 팔레트 글자색), 보이는 글자 수, 링크 감지, 이미지 서명·크기·한도.
 * 서버 정화와 같은 허용 목록이다(`strong` · `span style="color:팔레트값"` — 그 밖의 태그·속성·style 은 글자만 남기거나 통째로 버린다). 화면은 받은 HTML 도 이 규칙으로 한 번 더 정리해 Vue 로 그린다(v-html 을 쓰지 않는다).
 */
export default class UtilStockChat {
    /**
     * 글자를 「@닉네임」 부르기와 나머지로 나눈다 — 앞은 처음이나 띄어쓰기, 뒤는 끝 · 띄어쓰기 · 문장부호일 때만(「@철수」 가 「@철수네」 에 걸리지 않게).
     * 대화에 보이는 닉네임(`nicks`)을 긴 것부터 먼저 맞추고(띄어쓰기 든 닉네임도), 없으면 「@」 뒤 띄어쓰기 전까지를 닉네임으로 본다.
     * @param {string} text - 글자.
     * @param {string[]} nicks - 아는 닉네임.
     * @returns {StockChatMentionPart[]} 토막(부르기가 없으면 글자 하나).
     */
    static mentions(text: string, nicks: string[]): StockChatMentionPart[] {
        if (!text.includes('@')) return [{ text, nick: null }];
        const known = [...new Set(nicks.filter(Boolean))].sort((a, b) => b.length - a.length);
        const out: StockChatMentionPart[] = [];
        let from = 0;
        for (let at = text.indexOf('@'); at >= 0; at = text.indexOf('@', at + 1)) {
            if (at < from || (at > 0 && !/\s/.test(text[at - 1]!))) continue;
            const rest = text.slice(at + 1);
            const ends = (n: string): boolean => rest.startsWith(n) && /^$|^[\s.,!?~]/.test(rest.slice(n.length));
            const nick = known.find(ends) ?? /^[^\s@.,!?~]+/.exec(rest)?.[0] ?? null;
            if (!nick) continue;
            if (at > from) out.push({ text: text.slice(from, at), nick: null });
            out.push({ text: `@${nick}`, nick });
            from = at + 1 + nick.length;
        }
        if (from < text.length) out.push({ text: text.slice(from), nick: null });
        return out.length ? out : [{ text, nick: null }];
    }

    /**
     * HTML 을 서식 조각으로 나눈다 — 굵게(`strong`·`b`·굵은 style)와 팔레트 글자색(`span style`·`font color`)만 남기고 나머지는 글자만. 공백은 한 칸으로, 앞뒤 공백은 뗀다.
     * @param {string | null | undefined} html - 정리할 HTML.
     * @returns {StockChatRun[]} 조각(같은 서식은 이어 붙인다).
     */
    static runs(html: string | null | undefined): StockChatRun[] {
        if (!html) return [];
        const doc = new DOMParser().parseFromString(`<!doctype html><body>${html}</body>`, 'text/html');
        const raw: StockChatRun[] = [];
        UtilStockChat.walk(doc.body, false, null, raw);
        const out: StockChatRun[] = [];
        for (const run of raw) {
            const text = run.text.replace(SPACES, ' ');
            if (!text) continue;
            const last = out.at(-1);
            if (last && last.bold === run.bold && last.color === run.color) last.text += text;
            else out.push({ text, bold: run.bold, color: run.color });
        }
        // 공백끼리 붙은 곳 · 앞뒤 공백 정리
        for (let i = 1; i < out.length; i++) if (out[i - 1]!.text.endsWith(' ') && out[i]!.text.startsWith(' ')) out[i]!.text = out[i]!.text.slice(1);
        if (out[0]) out[0].text = out[0].text.replace(/^ +/, '');
        if (out.at(-1)) out.at(-1)!.text = out.at(-1)!.text.replace(/ +$/, '');
        return out.filter((r) => r.text.length > 0);
    }

    /**
     * 조각을 보낼 HTML 로 — `<strong>` 이 바깥, `<span style="color:#rrggbb">` 가 안쪽. 글자는 HTML 이스케이프.
     * @param {StockChatRun[]} runs - 조각.
     * @returns {string} 정리한 HTML.
     */
    static toHtml(runs: StockChatRun[]): string {
        return runs
            .map((r) => {
                let s = UtilStockChat.escape(r.text);
                if (r.color) s = `<span style="color:${r.color}">${s}</span>`;
                if (r.bold) s = `<strong>${s}</strong>`;
                return s;
            })
            .join('');
    }

    /**
     * HTML 을 허용 목록으로 정리한다(`runs` → `toHtml`).
     * @param {string | null | undefined} html - 정리할 HTML.
     * @returns {string} 정리한 HTML(비면 빈 글자).
     */
    static sanitize(html: string | null | undefined): string {
        return UtilStockChat.toHtml(UtilStockChat.runs(html));
    }

    /**
     * 조각의 글자만.
     * @param {StockChatRun[]} runs - 조각.
     * @returns {string} 태그를 뗀 글자.
     */
    static plain(runs: StockChatRun[]): string {
        return runs.map((r) => r.text).join('');
    }

    /**
     * 보이는 글자 수 — 로보티콘 토큰(`:emo-ID:`)은 그림 하나라 1자, 나머지는 코드 포인트로 센다(이모지 한 개 = 1자 근사).
     * @param {string} text - 태그를 뗀 글자.
     * @returns {number} 글자 수.
     */
    static length(text: string): number {
        return UtilRichEmoticon.split(text).reduce((n, s) => n + (s.kind === 'text' ? Array.from(s.text).length : 1), 0);
    }

    /**
     * 링크(URL · 도메인 모양)가 있는가 — 쪽지 링크 감지(`UtilDmContact` — 서버 DmContactDetector 와 같은 규칙)의 링크 부분만 쓴다(전화·이메일은 보지 않는다).
     * @param {string} text - 태그를 뗀 글자.
     * @returns {boolean} 링크가 있으면 true.
     */
    static hasLink(text: string): boolean {
        // 감지 차례가 링크 → 이메일 → … 라서 링크가 있으면 언제나 'LINK' 다
        return UtilDmContact.detect(text) === 'LINK';
    }

    /**
     * 파일 첫 바이트 서명으로 이미지 형식을 판별한다(MIME 은 믿지 않는다) — PNG · JPEG · WebP 만.
     * @param {Uint8Array} bytes - 파일 앞 16바이트 이상.
     * @returns {'image/png' | 'image/jpeg' | 'image/webp' | null} 형식. 셋이 아니면 null.
     */
    static imageMime(bytes: Uint8Array): 'image/png' | 'image/jpeg' | 'image/webp' | null {
        const at = (i: number): number => bytes[i] ?? -1;
        const png = [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a];
        if (png.every((b, i) => at(i) === b)) return 'image/png';
        if (at(0) === 0xff && at(1) === 0xd8 && at(2) === 0xff) return 'image/jpeg';
        const ascii = (from: number, word: string): boolean => Array.from(word).every((c, i) => at(from + i) === c.charCodeAt(0));
        if (ascii(0, 'RIFF') && ascii(8, 'WEBP')) return 'image/webp';
        return null;
    }

    /**
     * 가로·세로·총 화소 한도 안인가.
     * @param {number} width - 가로(px).
     * @param {number} height - 세로(px).
     * @param {number} maxSide - 각 변 최대.
     * @param {number} maxPixels - 총 화소 최대.
     * @returns {boolean} 안이면 true.
     */
    static withinPixels(width: number, height: number, maxSide: number, maxPixels: number): boolean {
        return width > 0 && height > 0 && width <= maxSide && height <= maxSide && width * height <= maxPixels;
    }

    /**
     * 긴 변을 `maxSide` 에 맞춘 크기(비율 유지) — 이미 작으면 그대로.
     * @param {number} width - 가로(px).
     * @param {number} height - 세로(px).
     * @param {number} maxSide - 긴 변 최대.
     * @returns {{ width: number; height: number }} 맞춘 크기.
     */
    static fit(width: number, height: number, maxSide: number): { width: number; height: number } {
        const long = Math.max(width, height);
        if (long <= maxSide) return { width, height };
        const scale = maxSide / long;
        return { width: Math.max(1, Math.round(width * scale)), height: Math.max(1, Math.round(height * scale)) };
    }

    /**
     * 이미지 한도까지 남은 시간 — 한도 시간 안에 이미 `count` 번 올렸으면 그중 가장 오래된 것이 빠질 때까지.
     * @param {number[]} usedAt - 올린 시각(ms).
     * @param {ImageLimit} limit - 한도.
     * @param {number} now - 지금(ms).
     * @returns {number} 기다릴 시간(ms). 지금 올릴 수 있으면 0.
     */
    static imageWaitMs(usedAt: number[], limit: ImageLimit, now: number): number {
        if (!limit.enabled || limit.count <= 0) return 0;
        const windowMs = limit.windowMinutes * 60_000;
        const recent = usedAt.filter((at) => now - at < windowMs).sort((a, b) => a - b);
        if (recent.length < limit.count) return 0;
        return Math.max(0, recent[recent.length - limit.count]! + windowMs - now);
    }

    /**
     * 비회원 표시 4자 — 브라우저 ID 의 앞 4자.
     * @param {string} guestId - localStorage 의 무작위 ID.
     * @returns {string} 4자.
     */
    static guestCode(guestId: string): string {
        return guestId.slice(0, 4);
    }

    /**
     * 메시지 ID 가 기준 ID 보다 뒤인가 — ID 는 큰 수 글자라 숫자로 바꾸지 않고 자릿수 → 글자 차례로 비교한다. 숫자 꼴이 아니면(보내는 중 줄 `local-…`) false.
     * @param {string} id - 메시지 ID.
     * @param {string} ref - 기준 ID(마지막으로 본 메시지).
     * @returns {boolean} 뒤면 true.
     */
    static idAfter(id: string, ref: string): boolean {
        if (!/^\d+$/.test(id) || !/^\d+$/.test(ref)) return false;
        const a = id.replace(/^0+/, '');
        const b = ref.replace(/^0+/, '');
        return a.length !== b.length ? a.length > b.length : a > b;
    }

    /**
     * 보낸 사람 열쇠 — 같은 사람이 이어 쓴 메시지를 묶을 때 쓴다(회원은 닉네임, 비회원은 「손님-xxxx」 4자).
     * @param {{ nickname: string; guestCode: string | null }} m - 메시지(보낸 사람 칸).
     * @returns {string} 열쇠.
     */
    static authorKey(m: { nickname: string; guestCode: string | null }): string {
        return m.guestCode ? `g:${m.guestCode}` : `m:${m.nickname}`;
    }

    /**
     * 아바타 네모의 첫 글자 — 이름의 첫 글자(로마자는 대문자). 비었으면 「?」.
     * @param {string} name - 보이는 이름.
     * @returns {string} 한 글자.
     */
    static initial(name: string): string {
        const first = Array.from(name.trim())[0];
        return first ? first.toUpperCase() : '?';
    }

    private static walk(node: Node, bold: boolean, color: string | null, out: StockChatRun[]): void {
        for (const child of Array.from(node.childNodes)) {
            if (child.nodeType === Node.TEXT_NODE) {
                out.push({ text: child.textContent ?? '', bold, color });
                continue;
            }
            if (child.nodeType !== Node.ELEMENT_NODE) continue;
            const el = child as HTMLElement;
            const tag = el.tagName.toLowerCase();
            // 입력 칸이 그림으로 보여 주는 로보티콘(`UtilRichEmoticon.image` — data-emoticon-id)은 토큰 글자로 되돌린다. 그 밖의 img 는 버린다
            if (tag === 'img') {
                const id = el.dataset.emoticonId ?? '';
                if (EMOTICON_ID.test(id)) out.push({ text: UtilRichEmoticon.token(id), bold, color });
                continue;
            }
            if (DROP_TAGS.has(tag)) continue;
            if (tag === 'br') {
                out.push({ text: ' ', bold, color });
                continue;
            }
            const weight = el.style?.fontWeight ?? '';
            const isBold = bold || tag === 'strong' || tag === 'b' || weight === 'bold' || Number(weight) >= 600;
            // 색을 적은 요소는 그 색(팔레트 밖이면 기본 색 — 「기본 색」 고르기도 이렇게 들어온다), 적지 않았으면 바깥 색을 잇는다
            const rawColor = tag === 'font' ? el.getAttribute('color') : el.style?.color;
            const hex = UtilRichFormats.colorToHex(rawColor);
            const nextColor = rawColor ? (hex && PALETTE.has(hex) ? hex : null) : color;
            // 블록(div·p)은 띄어 쓴다 — 한 줄 채팅
            const block = tag === 'div' || tag === 'p' || tag === 'li';
            if (block) out.push({ text: ' ', bold, color });
            UtilStockChat.walk(el, isBold, nextColor, out);
            if (block) out.push({ text: ' ', bold, color });
        }
    }

    private static escape(text: string): string {
        return text.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
    }
}
