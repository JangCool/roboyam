/**
 * 링크 카드(계약 `docs/features/editor-quick-insert-contract.md`) — 글에 실리는 표식은
 * `<div data-link-card="" data-url data-title data-description data-image data-site></div>` 하나다.
 * 에디터의 카드 노드(`editor/linkCardBlock.ts`)와 글 보기 손질(`UtilRichBody.enhance`)이 **같은 모양**을 그리도록 값 읽기·검사·DOM 만들기를 여기 한 곳에 둔다.
 * 칸 한도는 서버 정화와 같다(url 2000 · title 200 · description 300 · site 100 · image 2000, image 는 https 만). 넘는 값은 잘라서 넣는다(서버가 다시 검사한다).
 * ⚠ DOM 은 `createElement`·`textContent` 로만 만든다(`innerHTML` 금지 — 제목·요약은 남의 사이트 글이다).
 */

/** 미리보기 응답 — 서버 `GET /api/link-preview` 의 200 본문 모양(못 읽은 칸은 null) */
export interface RichLinkPreview {
    url: string;
    title: string | null;
    description: string | null;
    imageUrl: string | null;
    siteName: string | null;
}

/** 카드 한 장의 값(노드 attrs · 표식 data-*) */
export interface RichLinkCardData {
    url: string;
    title: string;
    description: string | null;
    image: string | null;
    site: string | null;
}

/** 카드를 그릴 요소 — 글 보기는 새 창 링크(`a`), 에디터 안은 누를 수 없는 상자(`div`) */
export type RichLinkCardTag = 'a' | 'div';

function clip(value: unknown, max: number): string | null {
    if (typeof value !== 'string') return null;
    const text = value.replace(/\s+/g, ' ').trim();
    if (!text) return null;
    return text.length > max ? text.slice(0, max) : text;
}

function element<K extends keyof HTMLElementTagNameMap>(tag: K, className: string): HTMLElementTagNameMap[K] {
    const el = document.createElement(tag);
    el.className = className;
    return el;
}

export default class UtilRichLinkCard {
    static readonly URL_MAX = 2000;
    static readonly TITLE_MAX = 200;
    static readonly DESCRIPTION_MAX = 300;
    static readonly SITE_MAX = 100;
    static readonly IMAGE_MAX = 2000;

    /**
     * http(s) 주소만 — 길이 한도 안이고 `URL` 로 읽혀야 한다.
     * @param {unknown} value - 주소 후보.
     * @returns {string | null} 써도 되는 주소, 아니면 null.
     */
    static httpUrl(value: unknown): string | null {
        if (typeof value !== 'string') return null;
        const url = value.trim();
        if (!url || url.length > UtilRichLinkCard.URL_MAX || !/^https?:\/\//i.test(url)) return null;
        try {
            const parsed = new URL(url);
            return parsed.protocol === 'http:' || parsed.protocol === 'https:' ? url : null;
        } catch {
            return null;
        }
    }

    /**
     * 카드 사진 — https 만(서버 정화와 같다).
     * @param {unknown} value - 사진 주소 후보.
     * @returns {string | null} 써도 되는 주소, 아니면 null.
     */
    static httpsImage(value: unknown): string | null {
        if (typeof value !== 'string') return null;
        const url = value.trim();
        if (!url || url.length > UtilRichLinkCard.IMAGE_MAX || !/^https:\/\//i.test(url)) return null;
        try {
            return new URL(url).protocol === 'https:' ? url : null;
        } catch {
            return null;
        }
    }

    /**
     * 붙여 넣은 글자가 주소 하나뿐인가(앞뒤 공백은 이미 뗀 값).
     * @param {string} text - 붙여 넣은 글자.
     * @returns {boolean} http(s) 주소 하나뿐이면 true.
     */
    static isSingleUrl(text: string): boolean {
        return /^https?:\/\/\S+$/i.test(text) && UtilRichLinkCard.httpUrl(text) !== null;
    }

    /**
     * 미리보기 응답 → 카드 값. 제목이 없으면 카드로 만들지 않는다(링크 글자로 둔다).
     * @param {RichLinkPreview | null} preview - 서버 응답(실패면 null).
     * @param {string} pastedUrl - 붙여 넣은 주소(응답 `url` 이 비었을 때 쓴다).
     * @returns {RichLinkCardData | null} 카드 값, 못 만들면 null.
     */
    static fromPreview(preview: RichLinkPreview | null, pastedUrl: string): RichLinkCardData | null {
        if (!preview) return null;
        const title = clip(preview.title, UtilRichLinkCard.TITLE_MAX);
        const url = UtilRichLinkCard.httpUrl(preview.url) ?? UtilRichLinkCard.httpUrl(pastedUrl);
        if (!title || !url) return null;
        return {
            url,
            title,
            description: clip(preview.description, UtilRichLinkCard.DESCRIPTION_MAX),
            image: UtilRichLinkCard.httpsImage(preview.imageUrl),
            site: clip(preview.siteName, UtilRichLinkCard.SITE_MAX),
        };
    }

    /**
     * 표식 요소(`div[data-link-card]`)의 값 — 주소·제목이 틀리면 null(그리지 않는다).
     * @param {Element} el - 표식 요소.
     * @returns {RichLinkCardData | null} 카드 값.
     */
    static read(el: Element): RichLinkCardData | null {
        return UtilRichLinkCard.normalize({
            url: el.getAttribute('data-url'),
            title: el.getAttribute('data-title'),
            description: el.getAttribute('data-description'),
            image: el.getAttribute('data-image'),
            site: el.getAttribute('data-site'),
        });
    }

    /**
     * 아무 값 → 검사한 카드 값(노드 attrs 를 다시 검사할 때도 쓴다).
     * @param {Record<string, unknown>} raw - url·title·description·image·site.
     * @returns {RichLinkCardData | null} 카드 값, 주소·제목이 틀리면 null.
     */
    static normalize(raw: Record<string, unknown>): RichLinkCardData | null {
        const url = UtilRichLinkCard.httpUrl(raw.url);
        const title = clip(raw.title, UtilRichLinkCard.TITLE_MAX);
        if (!url || !title) return null;
        return {
            url,
            title,
            description: clip(raw.description, UtilRichLinkCard.DESCRIPTION_MAX),
            image: UtilRichLinkCard.httpsImage(raw.image),
            site: clip(raw.site, UtilRichLinkCard.SITE_MAX),
        };
    }

    /**
     * 저장 표식의 속성 — 빈 칸은 싣지 않는다.
     * @param {RichLinkCardData} data - 카드 값.
     * @returns {Record<string, string>} `data-*` 속성.
     */
    static markerAttrs(data: RichLinkCardData): Record<string, string> {
        const attrs: Record<string, string> = { 'data-link-card': '', 'data-url': data.url, 'data-title': data.title };
        if (data.description) attrs['data-description'] = data.description;
        if (data.image) attrs['data-image'] = data.image;
        if (data.site) attrs['data-site'] = data.site;
        return attrs;
    }

    /**
     * 카드에 보이는 사이트 글자 — 사이트 이름, 없으면 주소의 호스트(`www.` 뺌).
     * @param {RichLinkCardData} data - 카드 값.
     * @returns {string} 사이트 글자.
     */
    static siteOf(data: RichLinkCardData): string {
        if (data.site) return data.site;
        try {
            return new URL(data.url).hostname.replace(/^www\./i, '');
        } catch {
            return data.url;
        }
    }

    /**
     * 카드 DOM — 사진(있으면) + 제목 1줄 · 요약 2줄 · 사이트. 사진을 못 받으면 사진 칸을 빼고 글만 있는 카드로 바꾼다.
     * @param {RichLinkCardData} data - 카드 값.
     * @param {RichLinkCardTag} tag - `a`(글 보기 — 새 창) 또는 `div`(에디터 안).
     * @param {string} newWindowLabel - 새 창 안내(화면 읽기 프로그램용, `a` 일 때만).
     * @returns {HTMLElement} 카드 요소.
     */
    static build(data: RichLinkCardData, tag: RichLinkCardTag, newWindowLabel = ''): HTMLElement {
        const card = element(tag, 'rt-link-card');
        if (card instanceof HTMLAnchorElement) {
            card.href = data.url;
            card.target = '_blank';
            card.rel = 'noopener nofollow ugc';
        }

        if (data.image) {
            const thumb = element('span', 'rt-link-card-thumb');
            const img = document.createElement('img');
            img.alt = '';
            img.loading = 'lazy';
            img.decoding = 'async';
            img.draggable = false;
            img.referrerPolicy = 'no-referrer'; // 사진을 받으며 글 주소를 남의 사이트에 알리지 않는다
            img.src = data.image;
            img.addEventListener(
                'error',
                () => {
                    thumb.remove();
                    card.classList.add('rt-link-card--text');
                },
                { once: true },
            );
            thumb.append(img);
            card.append(thumb);
        } else {
            card.classList.add('rt-link-card--text');
        }

        const body = element('span', 'rt-link-card-body');
        const title = element('span', 'rt-link-card-title');
        title.textContent = data.title;
        body.append(title);
        if (data.description) {
            const description = element('span', 'rt-link-card-desc');
            description.textContent = data.description;
            body.append(description);
        }
        const site = element('span', 'rt-link-card-site');
        site.textContent = UtilRichLinkCard.siteOf(data);
        body.append(site);
        if (tag === 'a' && newWindowLabel) {
            const hint = element('span', 'sr-only');
            hint.textContent = ` (${newWindowLabel})`;
            body.append(hint);
        }
        card.append(body);
        return card;
    }
}
