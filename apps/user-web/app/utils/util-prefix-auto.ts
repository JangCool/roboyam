import type { PrefixView } from '~/composables/board/api/useBoardApi.types';

/** 자동으로 고른 말머리와 맞은 찾는 말(설명 한 줄에 보인다 — 제목에서 맞은 말이 앞) */
export interface PrefixAutoPick {
    prefixId: string;
    words: string[];
}

/**
 * 말머리 자동 고르기(prefix-auto-contract) — AI 없이 말머리의 「찾는 말」로 고른다.
 * 제목에 있으면 2점, 본문에만 있으면 1점(말마다 한 번). 가장 높은 말머리, 같으면 제목에서 더 많이 맞은 쪽, 그다음 앞 차례. 0점이면 고르지 않는다.
 * 영문·숫자로만 된 말은 단어 경계로 찾는다(「AS」가 gas·class 에 걸리지 않게), 한글이 섞인 말은 포함 여부로.
 */
export default class UtilPrefixAuto {
    /** 설명 한 줄에 보일 맞은 말 수 */
    static readonly WORDS_SHOWN = 3;
    /** 제목·본문이 멈춘 뒤 다시 고르기까지(ms) */
    static readonly DEBOUNCE_MS = 600;

    private static readonly ASCII = /^[\x20-\x7e]+$/;
    private static readonly TOKENS = /:(?:emo-\d{1,19}|jjal-[A-Za-z0-9]{1,32}):/g;
    private static readonly ENTITIES: Record<string, string> = { '&nbsp;': ' ', '&amp;': '&', '&lt;': '<', '&gt;': '>', '&quot;': '"', '&#39;': "'" };

    /**
     * 자동 대상 말머리 — 찾는 말이 있고, 운영진 전용(공지 포함)·성인 전용·AI 상담 말머리가 아닌 것(차례 그대로).
     * @param {readonly PrefixView[]} prefixes - 게시판 말머리.
     * @returns {PrefixView[]} 대상.
     */
    static candidates(prefixes: readonly PrefixView[]): PrefixView[] {
        return prefixes.filter((p) => !p.staffOnly && p.adultOnly !== true && p.counsel !== true && (p.keywords?.length ?? 0) > 0);
    }

    /**
     * 본문을 찾기용 평문으로 — 태그·이모티콘/짤 토큰을 빼고 소문자로.
     * @param {string} text - 평문 또는 에디터 HTML.
     * @returns {string} 소문자 평문.
     */
    static plain(text: string): string {
        return text
            .replace(/<[^>]*>/g, ' ')
            .replace(/&(?:nbsp|amp|lt|gt|quot|#39);/g, (m) => UtilPrefixAuto.ENTITIES[m] ?? ' ')
            .replace(UtilPrefixAuto.TOKENS, ' ')
            .toLowerCase();
    }

    /**
     * 글자에 찾는 말이 있는가.
     * @param {string} haystack - 소문자 평문.
     * @param {string} word - 찾는 말.
     * @returns {boolean} 있으면 참.
     */
    static has(haystack: string, word: string): boolean {
        const w = word.trim().toLowerCase();
        if (!w) return false;
        if (!UtilPrefixAuto.ASCII.test(w)) return haystack.includes(w);
        const escaped = w.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
        return new RegExp(`(^|[^a-z0-9])${escaped}($|[^a-z0-9])`).test(haystack);
    }

    /**
     * 말머리 고르기.
     * @param {readonly PrefixView[]} candidates - 대상 말머리(`candidates`).
     * @param {string} title - 제목.
     * @param {string} content - 본문(평문 또는 HTML).
     * @returns {PrefixAutoPick | null} 고른 말머리, 없으면 null.
     */
    static pick(candidates: readonly PrefixView[], title: string, content: string): PrefixAutoPick | null {
        const t = UtilPrefixAuto.plain(title);
        const b = UtilPrefixAuto.plain(content);
        let best: { id: string; score: number; inTitle: string[]; inBody: string[] } | null = null;
        for (const p of candidates) {
            const inTitle: string[] = [];
            const inBody: string[] = [];
            for (const word of p.keywords ?? []) {
                if (UtilPrefixAuto.has(t, word)) inTitle.push(word);
                else if (UtilPrefixAuto.has(b, word)) inBody.push(word);
            }
            const score = inTitle.length * 2 + inBody.length;
            // 같은 점수면 제목에서 더 많이 맞은 쪽, 그것도 같으면 앞 차례
            if (score > 0 && (!best || score > best.score || (score === best.score && inTitle.length > best.inTitle.length))) best = { id: p.id, score, inTitle, inBody };
        }
        return best ? { prefixId: best.id, words: [...best.inTitle, ...best.inBody].slice(0, UtilPrefixAuto.WORDS_SHOWN) } : null;
    }
}
