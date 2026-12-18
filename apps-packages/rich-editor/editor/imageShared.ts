/**
 * 사진 노드(`imageBlock`)와 사진 모음 노드(`imageGallery`)가 같이 쓰는 것 — 글자 다듬기, 캡션 모양, 도구 막대 단추.
 * 계약 docs/features/editor-image-tools-contract.md 「캡션 모양」·「사진 모음」.
 */

/** 캡션·대체 텍스트 최대 글자 수 — 서버 `RichText.CAPTION_MAX` 와 같다 */
export const IMAGE_TEXT_MAX = 200;

/**
 * 캡션 모양 — 속성이 없으면 **카드**(기본, 사용자 2026-12-18). 저장은 `figure` 의 `data-caption`:
 * `plain` 글자만(예전 모양) · `overlay` 사진 위 · `chip` 이름표 · `note` 기사형(사진 아이콘 + 설명).
 */
export type CaptionStyle = 'plain' | 'overlay' | 'chip' | 'note';
export const CAPTION_STYLES: readonly CaptionStyle[] = ['plain', 'overlay', 'chip', 'note'];

export interface CaptionStyleLabels {
    /** 줄 이름(「캡션 모양」) */
    captionStyle: string;
    card: string;
    plain: string;
    overlay: string;
    chip: string;
    note: string;
}

/** 공백을 하나로 줄이고 최대 글자 수까지 — 서버도 같은 규칙으로 다시 자른다 */
export function cleanText(value: string | null | undefined): string {
    return Array.from((value ?? '').replace(/\s+/g, ' ').trim())
        .slice(0, IMAGE_TEXT_MAX)
        .join('');
}

/** figure 의 캡션 모양(없거나 모르는 값이면 null = 카드) */
export function parseCaptionStyle(figure: HTMLElement | null): CaptionStyle | null {
    const value = figure?.getAttribute('data-caption');
    return CAPTION_STYLES.includes(value as CaptionStyle) ? (value as CaptionStyle) : null;
}

export function element<K extends keyof HTMLElementTagNameMap>(tag: K, className?: string): HTMLElementTagNameMap[K] {
    const made = document.createElement(tag);
    if (className) made.className = className;
    return made;
}

/** 도구 막대 단추 — 눌러도 에디터가 초점·선택을 잃지 않는다 */
export function toolButton(parent: HTMLElement, label: string, content: { icon?: string; text?: string }, onClick: () => void, extra?: string): HTMLButtonElement {
    const b = element('button', extra ? `rt-img-tool ${extra}` : 'rt-img-tool');
    b.type = 'button';
    b.title = label;
    b.setAttribute('aria-label', label);
    if (content.icon) {
        const i = element('i', content.icon);
        i.setAttribute('aria-hidden', 'true');
        b.append(i);
    }
    if (content.text) {
        const s = element('span');
        s.textContent = content.text;
        s.setAttribute('aria-hidden', 'true');
        b.append(s);
    }
    b.addEventListener('mousedown', (event) => event.preventDefault());
    b.addEventListener('click', onClick);
    parent.append(b);
    return b;
}

export function toolSeparator(parent: HTMLElement): void {
    const s = element('span', 'rt-img-tools-sep');
    s.setAttribute('aria-hidden', 'true');
    parent.append(s);
}

/**
 * 도구 막대 둘째 줄 — 「캡션 모양  카드 · 글자만 · 사진 위 · 이름표 · 기사형」. 캡션을 켰을 때만 보인다.
 * @returns paint(캡션이 켜졌나, 지금 모양)
 */
export function captionStyleRow(tools: HTMLElement, labels: CaptionStyleLabels, pick: (style: CaptionStyle | null) => void): (on: boolean, style: CaptionStyle | null) => void {
    const line = element('span', 'rt-img-tools-break');
    line.setAttribute('aria-hidden', 'true');
    const name = element('span', 'rt-img-tools-name');
    name.textContent = labels.captionStyle;
    tools.append(line, name);
    const buttons: Array<[CaptionStyle | null, HTMLButtonElement]> = [
        [null, toolButton(tools, labels.card, { text: labels.card }, () => pick(null))],
        ...CAPTION_STYLES.map((style) => [style, toolButton(tools, labels[style], { text: labels[style] }, () => pick(style))] as [CaptionStyle, HTMLButtonElement]),
    ];
    return (on, style) => {
        line.hidden = !on;
        name.hidden = !on;
        for (const [value, b] of buttons) {
            b.hidden = !on;
            b.setAttribute('aria-pressed', String(on && style === value));
        }
    };
}

/** 노드 화면(figure)에 캡션 모양 표시 — CSS 가 에디터 안 미리보기를 그린다 */
export function paintCaption(dom: HTMLElement, on: boolean, style: CaptionStyle | null): void {
    if (on) dom.dataset.hasCaption = '';
    else delete dom.dataset.hasCaption;
    if (on && style) dom.dataset.captionStyle = style;
    else delete dom.dataset.captionStyle;
}
