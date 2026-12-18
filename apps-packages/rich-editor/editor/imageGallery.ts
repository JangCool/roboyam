import { Node as TiptapNode } from '@tiptap/vue-3';
import type { Node as PmNode } from '@tiptap/pm/model';
import { NodeSelection } from '@tiptap/pm/state';
import type { EditorState } from '@tiptap/pm/state';
import type { EditorView } from '@tiptap/pm/view';
import type { Schema } from '@tiptap/pm/model';
import UtilRichMedia from '#layers/rich-editor/utils/util-rich-media';
import UtilRichGallery, { type RichGalleryLayout } from '#layers/rich-editor/utils/util-rich-gallery';
import {
    captionStyleRow,
    cleanText,
    element,
    IMAGE_TEXT_MAX,
    paintCaption,
    parseCaptionStyle,
    toolButton,
    toolSeparator,
    type CaptionStyle,
    type CaptionStyleLabels,
} from '#layers/rich-editor/editor/imageShared';

/**
 * 사진 모음 노드(사용자 2026-12-18 「이미지 모아보는 것」) — 붙어 있는 사진 여러 장을 한 덩어리로 묶어 나란히 · 콜라주 · 슬라이드로 보인다.
 * 저장 모양(서버 `RichText.figures` 가 맞춘다):
 * `<figure data-gallery="grid|collage|slide" data-caption="…"><img data-image-id="…" alt="…">…<figcaption>글자</figcaption></figure>`
 * 사진은 2장부터 {@link GALLERY_MAX}장까지. 정렬·크기는 없다(늘 본문 폭). 캡션·캡션 모양은 사진 하나와 같다.
 * 만들기: 사진을 고르고 도구 막대의 「모아보기」 — 그 사진과 바로 위아래로 붙은 사진들을 묶는다. 「풀기」는 다시 사진 하나씩(가운데 정렬)으로 되돌린다.
 * 글 보기에서는 `UtilRichBody` 가 사진을 `.rt-gallery-track` 에 담고, 슬라이드면 좌우 단추·「1 / 3」을 더한다. 에디터 안에서는 같은 칸 모양으로 미리 보인다.
 */

export type GalleryLayout = RichGalleryLayout;
/** 한 모음의 사진 수 상한 */
export const GALLERY_MAX = 20;

export interface GalleryImage {
    imageId: string;
    src: string | null;
    width: number | null;
    height: number | null;
    alt: string | null;
}

export interface ImageGalleryLabels extends CaptionStyleLabels {
    gallery: string;
    tools: string;
    grid: string;
    collage: string;
    slide: string;
    split: string;
    caption: string;
    captionPlaceholder: string;
    remove: string;
}

export interface ImageGalleryOptions {
    labels: ImageGalleryLabels;
}

function positive(value: string | null): number | null {
    const n = Number(value);
    return Number.isFinite(n) && n > 0 ? n : null;
}

function readImage(img: Element): GalleryImage | null {
    const imageId = img.getAttribute('data-image-id');
    if (!imageId || !/^\d{1,19}$/.test(imageId)) return null;
    return {
        imageId,
        src: UtilRichMedia.safeImageUrl(img.getAttribute('src')),
        width: positive(img.getAttribute('width')),
        height: positive(img.getAttribute('height')),
        alt: cleanText(img.getAttribute('alt')) || null,
    };
}

/** 고른 사진 노드와 바로 위아래로 붙은 사진 노드들의 범위(2장 이상일 때만) */
function imageRun(editor: GalleryEditor, pos: number): { from: number; to: number; nodes: PmNode[] } | null {
    const $pos = editor.state.doc.resolve(pos);
    const parent = $pos.parent;
    const index = $pos.index();
    if (parent.child(index)?.type.name !== 'image') return null;
    let first = index;
    while (first > 0 && parent.child(first - 1).type.name === 'image') first--;
    let last = index;
    while (last + 1 < parent.childCount && parent.child(last + 1).type.name === 'image') last++;
    if (last - first + 1 > GALLERY_MAX) {
        // 고른 사진이 들어가게 상한만큼 자른다
        first = Math.max(first, Math.min(index, last - GALLERY_MAX + 1));
        last = first + GALLERY_MAX - 1;
    }
    if (last === first) return null;
    let from = $pos.start();
    for (let i = 0; i < first; i++) from += parent.child(i).nodeSize;
    const nodes: PmNode[] = [];
    let to = from;
    for (let i = first; i <= last; i++) {
        nodes.push(parent.child(i));
        to += parent.child(i).nodeSize;
    }
    return { from, to, nodes };
}

/** 모음 도우미가 쓰는 편집기 부분 — 노드 화면(core Editor)과 화면 쪽(vue Editor) 어느 쪽이든 받는다 */
type GalleryEditor = { schema: Schema; state: EditorState; view: EditorView };

/** 이 사진을 모음으로 묶을 수 있나(위아래로 붙은 사진이 있나) */
export function canMakeGallery(editor: GalleryEditor, pos: number): boolean {
    return Boolean(editor.schema.nodes.imageGallery) && imageRun(editor, pos) !== null;
}

/** 고른 사진과 붙은 사진들을 모음 하나로 — 고른 사진의 캡션·캡션 모양을 모음이 이어받는다 */
export function makeGallery(editor: GalleryEditor, pos: number): void {
    const type = editor.schema.nodes.imageGallery;
    const run = imageRun(editor, pos);
    if (!type || !run) return;
    const picked = editor.state.doc.nodeAt(pos);
    const images: GalleryImage[] = run.nodes
        .map((n) => ({ imageId: String(n.attrs.imageId ?? ''), src: n.attrs.src ?? null, width: n.attrs.width ?? null, height: n.attrs.height ?? null, alt: n.attrs.alt ?? null }))
        .filter((i) => /^\d{1,19}$/.test(i.imageId));
    if (images.length < 2) return;
    const node = type.create({ images, layout: 'grid', caption: picked?.attrs.caption || null, captionStyle: picked?.attrs.captionStyle ?? null });
    const tr = editor.state.tr.replaceWith(run.from, run.to, node);
    tr.setSelection(NodeSelection.create(tr.doc, run.from));
    editor.view.dispatch(tr);
    editor.view.focus();
}

export const ImageGallery = TiptapNode.create<ImageGalleryOptions>({
    name: 'imageGallery',
    group: 'block',
    atom: true,
    draggable: true,
    selectable: true,

    addOptions() {
        return {
            labels: {
                gallery: 'photos',
                tools: 'photo tools',
                grid: 'grid',
                collage: 'collage',
                slide: 'slide',
                split: 'split',
                caption: 'caption',
                captionPlaceholder: 'caption',
                remove: 'remove',
                captionStyle: 'caption style',
                card: 'card',
                plain: 'plain',
                overlay: 'overlay',
                chip: 'chip',
                note: 'note',
            },
        };
    },

    addAttributes() {
        return {
            images: {
                default: [],
                rendered: false,
                parseHTML: (el: HTMLElement) =>
                    Array.from(el.querySelectorAll('img[data-image-id]'))
                        .map(readImage)
                        .filter((i): i is GalleryImage => i !== null)
                        .slice(0, GALLERY_MAX),
            },
            layout: {
                default: 'grid',
                rendered: false,
                parseHTML: (el: HTMLElement) => UtilRichGallery.layout(el.getAttribute('data-gallery')),
            },
            caption: {
                default: null,
                rendered: false,
                parseHTML: (el: HTMLElement) => cleanText(el.querySelector('figcaption')?.textContent) || null,
            },
            captionStyle: {
                default: null,
                rendered: false,
                parseHTML: (el: HTMLElement) => parseCaptionStyle(el),
            },
        };
    },

    parseHTML() {
        return [{ tag: 'figure[data-gallery]', priority: 70, getAttrs: (el) => ((el as HTMLElement).querySelectorAll('img[data-image-id]').length >= 2 ? null : false) }];
    },

    renderHTML({ node }) {
        const { images, layout, caption, captionStyle } = node.attrs as { images: GalleryImage[]; layout: GalleryLayout; caption: string | null; captionStyle: CaptionStyle | null };
        const text = cleanText(caption);
        const figure: Record<string, string> = { 'data-gallery': layout };
        if (text && captionStyle) figure['data-caption'] = captionStyle;
        const imgs = images.map((i) => {
            const attrs: Record<string, string> = { 'data-image-id': i.imageId, alt: cleanText(i.alt) };
            if (i.src) attrs.src = i.src;
            if (i.width) attrs.width = String(i.width);
            if (i.height) attrs.height = String(i.height);
            return ['img', attrs];
        });
        return text ? ['figure', figure, ...imgs, ['figcaption', {}, text]] : ['figure', figure, ...imgs];
    },

    addNodeView() {
        const labels = this.options.labels;
        return ({ node, getPos, editor }) => {
            let current = node;

            const setAttrs = (attrs: Record<string, unknown>, reselect = true) => {
                const pos = getPos();
                if (typeof pos !== 'number') return;
                const tr = editor.state.tr;
                for (const [key, value] of Object.entries(attrs)) tr.setNodeAttribute(pos, key, value);
                if (reselect) tr.setSelection(NodeSelection.create(tr.doc, pos));
                editor.view.dispatch(tr);
            };

            const removeNode = () => {
                const pos = getPos();
                if (typeof pos !== 'number') return;
                editor.chain().focus().deleteRange({ from: pos, to: pos + current.nodeSize }).run();
            };

            /** 풀기 — 사진 하나씩(가운데 정렬)으로 되돌린다. 캡션은 첫 사진이 이어받는다 */
            const split = () => {
                const pos = getPos();
                const imageType = editor.schema.nodes.image;
                if (typeof pos !== 'number' || !imageType) return;
                const { images, caption, captionStyle } = current.attrs as { images: GalleryImage[]; caption: string | null; captionStyle: CaptionStyle | null };
                const nodes = images.map((i, n) =>
                    imageType.create({ imageId: i.imageId, src: i.src, width: i.width, height: i.height, alt: i.alt, align: 'center', caption: n === 0 ? caption : null, captionStyle: n === 0 ? captionStyle : null }),
                );
                const tr = editor.state.tr.replaceWith(pos, pos + current.nodeSize, nodes);
                tr.setSelection(NodeSelection.create(tr.doc, pos));
                editor.view.dispatch(tr);
                editor.view.focus();
            };

            const backToNode = () => {
                const pos = getPos();
                if (typeof pos === 'number') editor.chain().focus().setNodeSelection(pos).run();
            };

            const dom = element('figure', 'rt-figure rt-gallery');
            dom.contentEditable = 'false';

            const tools = element('div', 'rt-img-tools');
            tools.setAttribute('role', 'toolbar');
            tools.setAttribute('aria-label', labels.tools);
            const layoutButtons: Array<[GalleryLayout, HTMLButtonElement]> = [
                ['grid', toolButton(tools, labels.grid, { icon: 'pi pi-th-large', text: labels.grid }, () => setAttrs({ layout: 'grid' }))],
                ['collage', toolButton(tools, labels.collage, { icon: 'pi pi-objects-column', text: labels.collage }, () => setAttrs({ layout: 'collage' }))],
                ['slide', toolButton(tools, labels.slide, { icon: 'pi pi-images', text: labels.slide }, () => setAttrs({ layout: 'slide' }))],
            ];
            toolSeparator(tools);
            const captionButton = toolButton(tools, labels.caption, { icon: 'pi pi-comment', text: labels.caption }, () => {
                if (current.attrs.caption === null) {
                    setAttrs({ caption: '' });
                    requestAnimationFrame(() => captionInput.focus());
                } else {
                    setAttrs({ caption: null });
                }
            });
            toolSeparator(tools);
            toolButton(tools, labels.split, { icon: 'pi pi-clone', text: labels.split }, split);
            toolButton(tools, labels.remove, { icon: 'pi pi-trash' }, removeNode, 'rt-img-tool--danger');
            const paintStyles = captionStyleRow(tools, labels, (style) => setAttrs({ captionStyle: style }));

            const track = element('div', 'rt-gallery-track');
            const remove = element('button', 'rt-remove');
            remove.type = 'button';
            remove.setAttribute('aria-label', labels.remove);
            remove.title = labels.remove;
            remove.textContent = '✕';
            remove.addEventListener('mousedown', (event) => event.preventDefault());
            remove.addEventListener('click', removeNode);
            const box = element('div', 'rt-gallery-box');
            box.append(track, remove);

            const captionInput = element('input', 'rt-figure-caption');
            captionInput.type = 'text';
            captionInput.maxLength = IMAGE_TEXT_MAX;
            captionInput.placeholder = labels.captionPlaceholder;
            captionInput.setAttribute('aria-label', labels.caption);
            captionInput.addEventListener('input', () => setAttrs({ caption: captionInput.value }, false));
            captionInput.addEventListener('keydown', (event) => {
                if (event.key === 'Enter' || event.key === 'Escape') {
                    event.preventDefault();
                    backToNode();
                }
            });

            dom.append(tools, box, captionInput);

            let shownKey = '';
            function paint(n: PmNode) {
                const { images, layout, caption, captionStyle } = n.attrs as { images: GalleryImage[]; layout: GalleryLayout; caption: string | null; captionStyle: CaptionStyle | null };
                dom.dataset.gallery = layout;
                UtilRichGallery.paintTrack(track, layout, images.length);
                const key = images.map((i) => `${i.imageId}:${i.src ?? ''}`).join('|');
                if (key !== shownKey) {
                    shownKey = key;
                    track.replaceChildren(
                        ...images.map((i) => {
                            const img = element('img');
                            img.decoding = 'async';
                            img.draggable = false;
                            img.alt = i.alt || labels.gallery;
                            if (i.src) img.src = i.src;
                            return img;
                        }),
                    );
                }
                for (const [value, b] of layoutButtons) b.setAttribute('aria-pressed', String(layout === value));
                captionButton.setAttribute('aria-pressed', String(caption !== null));
                paintStyles(caption !== null, captionStyle);
                paintCaption(dom, caption !== null, captionStyle);
                captionInput.hidden = caption === null;
                if (caption !== null && captionInput.value !== caption) captionInput.value = caption;
            }
            paint(node);

            return {
                dom,
                update(updated) {
                    if (updated.type !== current.type) return false;
                    current = updated;
                    paint(updated);
                    return true;
                },
                selectNode() {
                    dom.classList.add('ProseMirror-selectednode');
                },
                deselectNode() {
                    dom.classList.remove('ProseMirror-selectednode');
                },
                stopEvent: (event) => event.target instanceof Element && event.target.closest('button, input, label') !== null,
                ignoreMutation: () => true,
            };
        };
    },
});
