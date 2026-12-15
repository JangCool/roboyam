import type { LocationQueryRaw, RouteLocationRaw } from 'vue-router';
import type { BoardGuestRules, BoardNewMemberRules, BoardWriteTemplate } from '~/composables/board/api/useBoardApi.types';
import type { ContentFormat } from '~/composables/board/api/usePostApi.types';
import UtilRichText from '#layers/rich-editor/utils/util-rich-text';

/**
 * 글·댓글을 그리고 미리 검사하는 순수 규칙. 판정은 서버가 한다 — 여기 검사는 미리 알려 주는 용도다.
 * 서버 규칙 이름(후보): 글 길이 `PostPolicy.TITLE_*`·`CONTENT_*`, 비회원 `GuestPolicy`(관리자 보안 설정 `guest*`), 새 회원 `NewMemberPolicy`(`newMember*`).
 *
 * 본문 형식(`ContentFormat`)이 `TEXT` 면 평문이다 — HTML 로 해석하지 않고 빈 줄로 문단을, 줄바꿈으로 줄을 나누고 `http(s)://` 주소만 링크로 만든다.
 * `HTML`(게시판 에디터)이면 길이는 보이는 글자 수(태그를 뗀 글자 — 서버 기준)로 재고, 그리기는 글 보기·댓글 보기가 서버가 정화한 HTML 을 `v-html` 로 한다.
 */

/** 본문 한 조각 — 글자 또는 링크 */
export interface TextSegment {
    kind: 'text' | 'link';
    text: string;
    /** 링크 주소(`http`·`https` 만) */
    href: string;
    /** 이 사이트 밖으로 가는 링크 */
    external: boolean;
}

/** 상대 시간의 단위와 수 */
export interface RelativeAge {
    unit: 'minute' | 'hour' | 'day' | 'month' | 'year';
    value: number;
}

/** 입력칸 문제 — 비었음 · 길이 */
export type LengthProblem = 'REQUIRED' | 'LENGTH';

const URL_PATTERN = /https?:\/\/[^\s<>"']+/g;
/** 링크로 세는 것 — `http(s)://` 와 `www.` 로 시작하는 주소 */
const LINK_COUNT_PATTERN = /(https?:\/\/[^\s<>"']+|\bwww\.[^\s<>"']+)/gi;
/** 이미지로 세는 것(목업 — 에디터가 생기면 첨부 수로 바뀐다): 이미지 확장자 주소, 마크다운 이미지 */
const IMAGE_PATTERN = /(!\[[^\]]*\]\([^)]*\)|https?:\/\/[^\s<>"']+\.(?:png|jpe?g|gif|webp)\b)/gi;

const MINUTE = 60_000;
const HOUR = 60 * MINUTE;
const DAY = 24 * HOUR;

export default class UtilPost {
    static readonly TITLE_MIN = 1;
    static readonly TITLE_MAX = 100;
    static readonly CONTENT_MIN = 10;
    static readonly CONTENT_MAX = 200_000;
    /** 댓글 길이 — 관리자 설정에 없는 값이라 가정(1~2,000자) */
    static readonly COMMENT_MAX = 2000;
    /** 댓글 하나에 넣을 수 있는 영상 수(유튜브·치지직 클립·SOOP·틱톡·인스타그램 합) — 붙여 넣은 주소가 카드가 된다(서버 `ContentRules.COMMENT_VIDEO_MAX` 와 같다) */
    static readonly COMMENT_VIDEO_MAX = 1;
    /** 기타 신고 사유 설명 최대 길이(가정) */
    static readonly REPORT_DETAIL_MAX = 300;

    /**
     * 글 보기 주소 — 목록 문맥 쿼리(쪽·거르기, post-detail-board-list-contract)가 있으면 함께 싣는다
     * @param {string} id - 글 ID.
     * @param {LocationQueryRaw | null} [query] - 목록 문맥 쿼리. 비면 쿼리 없이.
     * @returns {RouteLocationRaw} `/posts/{id}` 또는 `{ path, query }`.
     */
    static link(id: string, query?: LocationQueryRaw | null): RouteLocationRaw {
        const path = `/posts/${id}`;
        return query && Object.keys(query).length > 0 ? { path, query } : path;
    }

    /**
     * 본문에 든 링크 수
     * @param {string} text - 본문.
     * @returns {number} `http(s)://`·`www.` 주소 개수.
     */
    static linkCount(text: string): number {
        return text.match(LINK_COUNT_PATTERN)?.length ?? 0;
    }

    /**
     * 본문에 든 이미지 수(목업 판정)
     * @param {string} text - 본문.
     * @returns {number} 이미지 주소·마크다운 이미지 개수.
     */
    static imageCount(text: string): number {
        return text.match(IMAGE_PATTERN)?.length ?? 0;
    }

    /**
     * 본문을 문단 → 줄로 나눈다. 빈 문단은 뺀다
     * @param {string} text - 평문 본문.
     * @returns {string[][]} 문단마다 줄 목록.
     */
    static paragraphs(text: string): string[][] {
        return text
            .replace(/\r\n?/g, '\n')
            .split(/\n{2,}/)
            .map((block) => block.split('\n'))
            .filter((lines) => lines.some((line) => line.trim() !== ''));
    }

    /** 속보 글 태그(서버 `AiNewsBreakingWriter.BREAKING_TAG` — 외신 속보에도 붙는다) */
    static readonly BREAKING_TAG = '속보';

    /**
     * 속보 글의 「· 」 요약을 핵심 포인트 상자로 옮긴다(사용자 2026-12-14 외신 — 뉴스 글은 「KEY POINTS」 상자 모양, 2026-12-15 공식 발표·연합뉴스 속보도 같은 모양).
     * 서버가 핵심 포인트를 주지 않은 평문 글 중 태그에 「속보」가 있고 본문 첫 문단이 「· 」 줄들(1줄 이상)이면 그 줄들을 상자로, 남은 본문(투자 안내 등)만 본문으로 그린다.
     * 예전 한 줄 속보(「· 」 없음)는 그대로 본문으로 그린다.
     * 글 내용은 바꾸지 않는다(목록 미리보기·검색은 원래 본문 그대로).
     * @param {{ content: string; contentFormat?: ContentFormat; tags?: string[]; keyPoints?: string[] | null }} post - 글.
     * @returns {{ points: string[]; rest: string } | null} 옮길 게 없으면 null.
     */
    static worldSummary(post: { content: string; contentFormat?: ContentFormat; tags?: string[]; keyPoints?: string[] | null }): { points: string[]; rest: string } | null {
        if ((post.contentFormat ?? 'TEXT') !== 'TEXT' || (post.keyPoints?.length ?? 0) > 0 || !(post.tags ?? []).includes(UtilPost.BREAKING_TAG)) return null;
        const [first = '', ...others] = post.content.replace(/\r\n?/g, '\n').trim().split(/\n{2,}/);
        const lines = first.split('\n').map((line) => line.trim()).filter((line) => line !== '');
        if (lines.length < 1 ||!lines.every((line) => line.startsWith('· '))) return null;
        return { points: lines.map((line) => line.slice(2).trim()), rest: others.join('\n\n') };
    }

    /** 글 양식 「핵심 포인트」 머리로 보는 소제목 — 그림 글자·기호·띄어쓰기를 뺀 글자(「📌 핵심 포인트」「KEY POINTS」「키포인트」) */
    static readonly KEY_POINTS_HEADING = /^(핵심포인트|키포인트|keypoints?)$/i;

    /**
     * 회원 글의 「핵심 포인트」 양식 머리를 핵심 포인트 상자로 옮긴다(사용자 2026-12-15 「일반회원도 키포인트 양식」 B안 — 서버는 그대로, 글 보기만).
     * 서버가 핵심 포인트를 주지 않은 에디터 글에서, 맨 앞 요소(빈 문단은 건너뛴다)가 소제목(`h1`~`h4`, 간단 에디터는 굵은 글자만 있는 문단)이고 그 글자가
     * {@link UtilPost.KEY_POINTS_HEADING} 이며 바로 다음이 목록(`ul`·`ol`)이면 목록 칸을 상자로, 소제목·목록·바로 뒤 구분선(`hr`)은 본문에서 뺀다.
     * 칸이 모두 비었으면(양식을 채우지 않음) 상자 없이 그 머리만 뺀다. 게시판은 가리지 않는다(양식을 둔 게시판이면 어디든).
     * 입력은 서버가 정화한 글 본문이고, 남은 본문은 같은 노드를 다시 적은 것이라 새 태그가 생기지 않는다(`UtilLab.splitSpec` 과 같은 방식). 글 내용은 바꾸지 않는다.
     * @param {{ content: string; contentFormat?: ContentFormat; keyPoints?: string[] | null }} post - 글.
     * @returns {{ points: string[]; rest: string } | null} 양식 머리가 없으면 null.
     */
    static templateKeyPoints(post: { content: string; contentFormat?: ContentFormat; keyPoints?: string[] | null }): { points: string[]; rest: string } | null {
        if (post.contentFormat !== 'HTML' || (post.keyPoints?.length ?? 0) > 0 || !post.content || typeof DOMParser === 'undefined') return null;
        const body = new DOMParser().parseFromString(post.content, 'text/html').body;
        const blank = (el: Element) => el.tagName === 'P' && !el.textContent?.trim() && !el.querySelector('img');
        const skipBlank = (el: Element | null) => {
            let cur = el;
            while (cur && blank(cur)) cur = cur.nextElementSibling;
            return cur;
        };
        const heading = skipBlank(body.firstElementChild);
        if (!heading) return null;
        const isHeading = /^H[1-4]$/.test(heading.tagName) || (heading.tagName === 'P' && heading.children.length === 1 && heading.firstElementChild?.tagName === 'STRONG' && heading.textContent?.trim() === heading.firstElementChild.textContent?.trim());
        if (!isHeading || !UtilPost.KEY_POINTS_HEADING.test((heading.textContent ?? '').replace(/[^\p{L}\p{N}]/gu, ''))) return null;
        const list = skipBlank(heading.nextElementSibling);
        if (!list || (list.tagName !== 'UL' && list.tagName !== 'OL')) return null;
        const points = Array.from(list.children)
            .filter((li) => li.tagName === 'LI')
            .map((li) => (li.textContent ?? '').replace(/\s+/g, ' ').trim())
            .filter((line) => line !== '');
        const rule = skipBlank(list.nextElementSibling);
        heading.remove();
        list.remove();
        if (rule?.tagName === 'HR') rule.remove();
        // 뗀 자리 위의 빈 문단은 본문 맨 앞 여백이 되므로 뺀다
        while (body.firstElementChild && blank(body.firstElementChild)) body.firstElementChild.remove();
        return { points, rest: body.innerHTML };
    }

    /**
     * 한 줄을 글자·링크 조각으로 나눈다. `http(s)` 주소만 링크다(다른 스킴은 글자로 남는다)
     * @param {string} line - 한 줄.
     * @param {string} siteOrigin - 이 사이트의 출처(`location.origin`) — 다르면 바깥 링크.
     * @returns {TextSegment[]} 조각 목록.
     */
    static segments(line: string, siteOrigin: string): TextSegment[] {
        const out: TextSegment[] = [];
        let last = 0;
        for (const match of line.matchAll(URL_PATTERN)) {
            const start = match.index ?? 0;
            // 문장 끝 문장부호는 주소에서 뗀다
            const raw = match[0];
            const href = raw.replace(/[.,!?)\]]+$/, '');
            if (start > last) out.push({ kind: 'text', text: line.slice(last, start), href: '', external: false });
            out.push({ kind: 'link', text: href, href, external: UtilPost.isExternal(href, siteOrigin) });
            last = start + href.length;
        }
        if (last < line.length) out.push({ kind: 'text', text: line.slice(last), href: '', external: false });
        return out;
    }

    /**
     * 바깥 링크인가
     * @param {string} href - 주소.
     * @param {string} siteOrigin - 이 사이트의 출처.
     * @returns {boolean} 출처가 다르거나 읽을 수 없으면 true.
     */
    static isExternal(href: string, siteOrigin: string): boolean {
        try {
            return new URL(href).origin !== siteOrigin;
        } catch {
            return true;
        }
    }

    /**
     * 링크의 `rel` — 바깥 링크는 `noopener`, 관리자 설정 `externalLinkNofollow` 가 켜져 있으면 `nofollow ugc noopener`
     * @param {boolean} external - 바깥 링크인가.
     * @param {boolean} nofollow - 관리자 보안 설정 `externalLinkNofollow`.
     * @returns {string | undefined} rel 값. 사이트 안 링크는 undefined.
     */
    static linkRel(external: boolean, nofollow: boolean): string | undefined {
        if (!external) return undefined;
        return nofollow ? 'nofollow ugc noopener' : 'noopener';
    }

    /**
     * 「새 글」 표시를 붙일까
     * @param {string} iso - 작성 시각.
     * @param {number} hours - 기준(시간).
     * @param {number} now - 지금(밀리초).
     * @returns {boolean} 기준 안에 쓴 글이면 true.
     */
    static isNew(iso: string, hours: number, now: number): boolean {
        const at = Date.parse(iso);
        return Number.isFinite(at) && now - at >= 0 && now - at < hours * HOUR;
    }

    /**
     * 지금으로부터 얼마나 지났는가 — 분·시간·일·달(30일)·해(365일)
     * @param {string} iso - 시각.
     * @param {number} now - 지금(밀리초).
     * @returns {RelativeAge | null} 단위와 수. 시각을 읽을 수 없으면 null.
     */
    static age(iso: string, now: number): RelativeAge | null {
        const at = Date.parse(iso);
        if (!Number.isFinite(at)) return null;
        const diff = Math.max(0, now - at);
        if (diff < HOUR) return { unit: 'minute', value: Math.floor(diff / MINUTE) };
        if (diff < DAY) return { unit: 'hour', value: Math.floor(diff / HOUR) };
        if (diff < 30 * DAY) return { unit: 'day', value: Math.floor(diff / DAY) };
        if (diff < 365 * DAY) return { unit: 'month', value: Math.floor(diff / (30 * DAY)) };
        return { unit: 'year', value: Math.floor(diff / (365 * DAY)) };
    }

    /**
     * 같은 해인가(표시 시간대가 아니라 사용자 기기 기준 — 표준형 날짜의 연 생략 판단용)
     * @param {string} iso - 시각.
     * @param {number} now - 지금(밀리초).
     * @returns {boolean} 같은 해면 true.
     */
    static sameYear(iso: string, now: number): boolean {
        const at = Date.parse(iso);
        return Number.isFinite(at) && new Date(at).getFullYear() === new Date(now).getFullYear();
    }

    /**
     * 제목 문제 — 1~100자(앞뒤 공백 제외)
     * @param {string} title - 제목.
     * @returns {LengthProblem | null} 문제가 없으면 null.
     */
    static titleProblem(title: string): LengthProblem | null {
        const length = title.trim().length;
        if (length === 0) return 'REQUIRED';
        return length > UtilPost.TITLE_MAX ? 'LENGTH' : null;
    }

    /**
     * 본문 글자 수 — 평문은 앞뒤 공백을 뺀 길이, 에디터 HTML 은 **보이는 글자 수**(태그를 뗀 글자 — 서버가 재는 기준, `UtilRichText.visibleLength`)
     * @param {string} content - 본문.
     * @param {ContentFormat} format - 본문 형식.
     * @returns {number} 글자 수.
     */
    static contentLength(content: string, format: ContentFormat = 'TEXT'): number {
        return format === 'HTML' ? UtilRichText.visibleLength(content) : content.trim().length;
    }

    /**
     * 포인트 적립 조건의 글자 수 — 서식·공백·그림을 뺀 글자(포인트 정책 안내 「글자 수는 서식·공백·그림을 뺀 글자로 세요」). 판정은 서버다(화면은 안내만).
     * @param {string} content - 본문.
     * @param {ContentFormat} format - 본문 형식.
     * @returns {number} 공백을 모두 뺀 글자 수.
     */
    static pointLength(content: string, format: ContentFormat = 'TEXT'): number {
        const text = format === 'HTML' ? UtilRichText.plainText(content) : content;
        return text.replace(/\s+/g, '').length;
    }

    /**
     * 포인트 적립 조건의 사진 수 — 본문에 붙은 **올린 이미지**(`img[data-image-id]`, 겹친 것 포함)만 센다. 서버(`ContentBody.imageIds()`)와 같은 셈이라
     * 평문 본문의 이미지 주소·마크다운 이미지는 세지 않는다(평문은 0). 판정은 서버다(화면은 안내만).
     * @param {string} content - 본문.
     * @param {ContentFormat} format - 본문 형식.
     * @returns {number} 사진 수.
     */
    static photoCount(content: string, format: ContentFormat = 'TEXT'): number {
        return format === 'HTML' ? UtilRichText.imageCount(content) : 0;
    }

    /**
     * 내용이 있는가(나가기 확인용) — 에디터 HTML 은 보이는 글자나 이미지·유튜브가 있으면 true
     * @param {string} content - 본문.
     * @param {ContentFormat} format - 본문 형식.
     * @returns {boolean} 내용이 있으면 true.
     */
    static hasContent(content: string, format: ContentFormat = 'TEXT'): boolean {
        return format === 'HTML' ? UtilRichText.hasContent(content) : content.trim() !== '';
    }

    /**
     * 본문을 다른 형식으로 바꾼다 — 평문 글을 에디터 게시판에서 고치거나(평문 → HTML), 에디터 글을 평문 게시판에서 고칠 때(HTML → 평문, 서식·이미지는 빠진다).
     * 글쓰기에서 에디터 설정이 다른 게시판으로 바꿀 때도 쓴다.
     * @param {string} content - 본문.
     * @param {ContentFormat} from - 지금 형식.
     * @param {ContentFormat} to - 바꿀 형식.
     * @returns {string} 바꾼 본문(형식이 같으면 그대로).
     */
    static convertContent(content: string, from: ContentFormat, to: ContentFormat): string {
        if (from === to) return content;
        return to === 'HTML' ? UtilRichText.htmlFromText(content) : UtilRichText.textFromHtml(content);
    }

    /**
     * 게시판 글 양식(평문 + 짧은 표기) → 새 글 본문.
     * 표기(write-templates-contract): `## 제목`(`#`~`###`) 소제목 · `- `/`* ` 글머리 목록(`-` 만 있으면 빈 칸) · `1. ` 번호 목록 · `> ` 안내 인용 ·
     * `| 항목 |` 표 한 줄(회색 항목 칸 + 빈 내용 칸, `| 항목 | 내용 |` 이면 내용도, `| |` 는 테두리만 있는 빈 칸 하나 — 이어진 줄은 한 표) · `---` 구분선, 나머지 줄은 한 문단(빈 줄은 빈 문단). 고급 에디터에서 표 뒤에 다른 줄이 이어지면 빈 문단 하나를 넣는다(여백).
     * 에디터 게시판은 표기를 서식으로 바꾼다 — 소제목·표·구분선은 `advanced`(고급 에디터)일 때만 `h3`·`table`·`hr`, 아니면 소제목은 굵은 문단·표 줄은 「**항목**: 」 문단(빈 칸은 빈 문단)·구분선은 뺀다.
     * 평문 게시판은 소제목을 `▍제목`, 표 줄을 「항목: 」으로 바꾸고 나머지는 그대로. 글자는 이스케이프한다(양식 속 `<` 는 태그가 아니다).
     * @param {string | null | undefined} template - 게시판 글 양식.
     * @param {ContentFormat} format - 본문 형식.
     * @param {boolean} advanced - 고급 에디터인가(소제목 `h3`·표를 쓸 수 있다).
     * @returns {string} 미리 채울 본문(양식이 없으면 빈 글자).
     */
    static templateContent(template: string | null | undefined, format: ContentFormat, advanced = false): string {
        if (!template?.trim()) return '';
        const lines = template.replace(/\r\n?/g, '\n').split('\n');
        const heading = /^#{1,3}\s+(.*)$/;
        const tableRow = /^\|(.*)$/;
        const rule = /^-{3,}\s*$/;
        /** `| a | b |` → ['a', 'b'] (맨 끝 `|` 는 있어도 없어도 된다) */
        const cells = (line: string) => (line.match(tableRow)?.[1] ?? '').replace(/\|\s*$/, '').split('|').map((cell) => cell.trim());
        if (format !== 'HTML') {
            return lines
                .map((line) => {
                    if (!tableRow.test(line)) return line.replace(heading, '▍$1');
                    const [label = '', ...rest] = cells(line);
                    return label ? `${label}: ${rest.join(' ')}` : '';
                })
                .join('\n');
        }
        const escape = (line: string) => line.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
        const item = (line: string, re: RegExp) => `<li><p>${escape((line.match(re)?.[1] ?? '').trim())}</p></li>`;
        const listItem = /^[-*](?:\s+(.*))?$/;
        const numberItem = /^\d+\.(?:\s+(.*))?$/;
        const quote = /^>(?:\s?(.*))?$/;
        const blocks = [
            { re: listItem, open: '<ul>', close: '</ul>', row: (line: string) => item(line, listItem) },
            { re: numberItem, open: '<ol>', close: '</ol>', row: (line: string) => item(line, numberItem) },
            { re: quote, open: '<blockquote>', close: '</blockquote>', row: (line: string) => `<p>${escape((line.match(quote)?.[1] ?? '').trim())}</p>` },
            {
                re: tableRow,
                open: advanced ? '<table><tbody>' : '',
                close: advanced ? '</tbody></table>' : '',
                row: (line: string) => {
                    const [label = '', ...rest] = cells(line).map(escape);
                    if (!advanced) return label ? `<p><strong>${label}</strong>: ${rest.join(' ')}</p>` : '<p></p>';
                    if (!label && !rest.some(Boolean)) return '<tr><td><p></p></td></tr>';
                    const values = rest.length ? rest : [''];
                    return `<tr><th><p>${label}</p></th>${values.map((v) => `<td><p>${v}</p></td>`).join('')}</tr>`;
                },
            },
        ];
        let html = '';
        let open: (typeof blocks)[number] | null = null;
        for (const line of lines) {
            const block = blocks.find((b) => b.re.test(line)) ?? null;
            if (open && open !== block) {
                html += open.close;
                // 표 뒤에 다른 줄이 이어지면 빈 줄 하나 — 위쪽 표와 아래 소제목 사이 여백(사용자 2026-12-03)
                if (advanced && open.re === tableRow) html += '<p></p>';
                open = null;
            }
            if (block) {
                if (!open) html += block.open;
                open = block;
                html += block.row(line);
                continue;
            }
            if (rule.test(line)) {
                // 구분선은 고급 에디터만(간단 에디터에는 없다 — 그냥 뺀다)
                if (advanced) html += '<hr>';
                continue;
            }
            const title = line.match(heading)?.[1]?.trim();
            if (title !== undefined) html += advanced ? `<h3>${escape(title)}</h3>` : `<p><strong>${escape(title)}</strong></p>`;
            else html += `<p>${escape(line)}</p>`;
        }
        if (open) html += open.close;
        return html;
    }

    /**
     * 본문이 미리 채운 양식 그대로인가(손대지 않았나) — 에디터가 HTML 을 다듬어 다시 내보내도 보이는 글자로 비교한다.
     * @param {string} content - 지금 본문.
     * @param {string} applied - 미리 채운 양식 본문.
     * @param {ContentFormat} format - 본문 형식.
     * @returns {boolean} 그대로면 true(양식을 채운 적이 없으면 false).
     */
    static isUntouchedTemplate(content: string, applied: string, format: ContentFormat): boolean {
        if (!applied) return false;
        if (content === applied) return true;
        // 에디터는 목록 칸을 `li > p` 로 다듬어 줄바꿈 수가 달라진다 — 보이는 글자만(공백 빼고) 비교
        const visible = (html: string) => UtilRichText.textFromHtml(html).replace(/\s+/g, '');
        return format === 'HTML' && visible(content) === visible(applied);
    }

    /**
     * 게시판의 글 양식 목록 — 여러 양식(`writeTemplates`)이 있으면 그것(빈 본문 제외, 맨 위 = 새 글 처음 본문), 비어 있으면 `writeTemplate` 하나(옛 서버 호환 — 이름 빈 글자, 화면이 「기본」으로 부른다).
     * @param {{ writeTemplate?: string | null; writeTemplates: BoardWriteTemplate[] }} board - 게시판 상세.
     * @returns {BoardWriteTemplate[]} 양식(없으면 빈 목록).
     */
    static writeTemplates(board: { writeTemplate?: string | null; writeTemplates: BoardWriteTemplate[] }): BoardWriteTemplate[] {
        // 옛 서버 응답에는 칸이 없을 수 있다(배포 순서) — 없으면 빈 목록으로 본다
        const many = (board.writeTemplates ?? []).filter((tpl) => tpl.content.trim());
        if (many.length) return many;
        return board.writeTemplate?.trim() ? [{ key: 'default', name: '', content: board.writeTemplate }] : [];
    }

    /**
     * 본문 문제 — 10~200,000자(평문은 앞뒤 공백 제외, 에디터 HTML 은 보이는 글자 수)
     * @param {string} content - 본문.
     * @param {ContentFormat} format - 본문 형식.
     * @returns {LengthProblem | null} 문제가 없으면 null.
     */
    static contentProblem(content: string, format: ContentFormat = 'TEXT'): LengthProblem | null {
        const length = UtilPost.contentLength(content, format);
        if (length === 0) return 'REQUIRED';
        return length < UtilPost.CONTENT_MIN || length > UtilPost.CONTENT_MAX ? 'LENGTH' : null;
    }

    /**
     * 댓글 문제 — 1~2,000자(평문은 앞뒤 공백 제외, 에디터 HTML 은 보이는 글자 수)
     * @param {string} content - 댓글.
     * @param {ContentFormat} format - 본문 형식.
     * @param {number} max - 글자 수 한도 — 입장 배지가 붙는 댓글은 토론 한도(`debate.opinionMax`), 그 밖은 `COMMENT_MAX`.
     * @returns {LengthProblem | null} 문제가 없으면 null.
     */
    static commentProblem(content: string, format: ContentFormat = 'TEXT', max: number = UtilPost.COMMENT_MAX): LengthProblem | null {
        const length = UtilPost.contentLength(content, format);
        // 영상만 있는 댓글(붙여 넣은 영상 카드)은 보이는 글자가 없어도 된다(서버와 같다)
        if (length === 0 && !(format === 'HTML' && UtilRichText.hasContent(content))) return 'REQUIRED';
        return length > max ? 'LENGTH' : null;
    }

    /**
     * 비회원 이름 문제 — 관리자 보안 설정의 길이
     * @param {string} name - 이름.
     * @param {BoardGuestRules} rules - 비회원 규칙.
     * @returns {LengthProblem | null} 문제가 없으면 null.
     */
    static guestNameProblem(name: string, rules: BoardGuestRules): LengthProblem | null {
        const length = name.trim().length;
        if (length === 0) return 'REQUIRED';
        return length < rules.nameMin || length > rules.nameMax ? 'LENGTH' : null;
    }

    /**
     * 비회원 비밀번호 문제 — 관리자 보안 설정의 최소 길이 ~ 최대 길이
     * @param {string} password - 비밀번호.
     * @param {BoardGuestRules} rules - 비회원 규칙.
     * @returns {LengthProblem | null} 문제가 없으면 null.
     */
    static guestPasswordProblem(password: string, rules: BoardGuestRules): LengthProblem | null {
        if (password.length === 0) return 'REQUIRED';
        return password.length < rules.passwordMin || password.length > rules.passwordMax ? 'LENGTH' : null;
    }

    /**
     * 링크·이미지 수가 규칙을 넘었는가 — 비회원 규칙이 먼저, 회원은 새 회원(첫 등급)일 때만 본다
     * @param {string} content - 본문.
     * @param {{ guest: boolean; guestRules: BoardGuestRules; newMember: BoardNewMemberRules; allowImages: boolean; format?: ContentFormat }} rule - 적용할 규칙(`format` 이 `HTML` 이면 링크는 `a[href]`+글자 속 주소, 이미지는 `img[data-image-id]` 로 센다).
     * @returns {'GUEST_LINK' | 'GUEST_IMAGE' | 'NEW_LINK' | 'NEW_IMAGE' | 'NO_IMAGE' | null} 넘은 규칙. 없으면 null.
     */
    static linkProblem(
        content: string,
        rule: { guest: boolean; guestRules: BoardGuestRules; newMember: BoardNewMemberRules; allowImages: boolean; format?: ContentFormat },
    ): 'GUEST_LINK' | 'GUEST_IMAGE' | 'NEW_LINK' | 'NEW_IMAGE' | 'NO_IMAGE' | null {
        const html = rule.format === 'HTML';
        const links = html ? UtilRichText.linkCount(content) : UtilPost.linkCount(content);
        const images = html ? UtilRichText.imageCount(content) : UtilPost.imageCount(content);
        if (rule.guest) {
            if (links > rule.guestRules.linkLimit) return 'GUEST_LINK';
            if (images > 0 && (!rule.guestRules.imageUploadAllowed || !rule.allowImages)) return 'GUEST_IMAGE';
            return null;
        }
        if (images > 0 && !rule.allowImages) return 'NO_IMAGE';
        if (rule.newMember.applies && links > rule.newMember.linkLimit) return 'NEW_LINK';
        if (rule.newMember.applies && images > rule.newMember.imageLimit) return 'NEW_IMAGE';
        return null;
    }
}
