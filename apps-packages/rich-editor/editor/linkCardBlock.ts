import { Extension, Node as TiptapNode } from '@tiptap/vue-3';
import { Plugin, PluginKey } from '@tiptap/pm/state';
import type { EditorState, Transaction } from '@tiptap/pm/state';
import { Decoration, DecorationSet } from '@tiptap/pm/view';
import UtilRichLinkCard from '#layers/rich-editor/utils/util-rich-link-card';
import type { RichLinkCardData } from '#layers/rich-editor/utils/util-rich-link-card';

/**
 * 링크 카드 노드(계약 editor-quick-insert) — 글에 실리는 표식은 `<div data-link-card="" data-url data-title …></div>` 하나다(글 보기는 `UtilRichBody.enhance` 가 같은 카드로 그린다).
 * 주소·제목이 틀린 표식은 읽지 않는다(서버도 저장 때 다시 검사한다). 에디터 안 모양은 글 보기 카드와 같고(`UtilRichLinkCard.build`), 고르기·지우기·끌기가 된다.
 *
 * `LinkCardPending` — 붙여 넣은 주소를 받는 동안의 자리 표시. 주소 글자(링크) 범위를 장식(decoration)으로 기억하고 옆에 「불러오는 중」을 띄운다.
 * 장식은 문서가 바뀌어도 따라 움직이고(`DecorationSet.map`) 글자를 지우면 사라진다. 저장되는 HTML 에는 들어가지 않는다(받는 중에 저장하면 그냥 링크 글자).
 */

export interface LinkCardBlockLabels {
    remove: string;
}

export interface LinkCardBlockOptions {
    labels: LinkCardBlockLabels;
}

export const LinkCardBlock = TiptapNode.create<LinkCardBlockOptions>({
    name: 'linkCard',
    group: 'block',
    atom: true,
    draggable: true,
    selectable: true,

    addOptions() {
        return { labels: { remove: 'remove' } };
    },

    addAttributes() {
        // 값은 표식 전체를 한 번에 검사해 읽는다(`UtilRichLinkCard.read`) — 칸마다 따로 읽으면 한 칸만 틀린 값이 들어올 수 있다
        const read = (key: keyof RichLinkCardData) => (el: HTMLElement) => UtilRichLinkCard.read(el)?.[key] ?? null;
        return {
            url: { default: null, parseHTML: read('url'), renderHTML: () => ({}) },
            title: { default: null, parseHTML: read('title'), renderHTML: () => ({}) },
            description: { default: null, parseHTML: read('description'), renderHTML: () => ({}) },
            image: { default: null, parseHTML: read('image'), renderHTML: () => ({}) },
            site: { default: null, parseHTML: read('site'), renderHTML: () => ({}) },
        };
    },

    parseHTML() {
        return [
            {
                tag: 'div[data-link-card]',
                getAttrs: (el: HTMLElement | string) => (typeof el !== 'string' && UtilRichLinkCard.read(el) ? null : false),
            },
        ];
    },

    renderHTML({ node }) {
        const data = UtilRichLinkCard.normalize(node.attrs);
        // 값이 틀린 카드는 주소 글자로라도 남긴다(빈 div 를 저장하지 않는다)
        if (!data) return ['p', String(node.attrs.url ?? '')];
        return ['div', UtilRichLinkCard.markerAttrs(data)];
    },

    addNodeView() {
        const labels = this.options.labels;
        return ({ node, getPos, editor }) => {
            let current = node;

            const dom = document.createElement('div');
            dom.className = 'rt-figure rt-figure--card';
            dom.contentEditable = 'false';

            const remove = document.createElement('button');
            remove.type = 'button';
            remove.className = 'rt-remove';
            remove.setAttribute('aria-label', labels.remove);
            remove.title = labels.remove;
            remove.textContent = '✕';
            remove.addEventListener('mousedown', (event) => event.preventDefault());
            remove.addEventListener('click', () => {
                const pos = getPos();
                if (typeof pos !== 'number') return;
                editor.chain().focus().deleteRange({ from: pos, to: pos + current.nodeSize }).run();
            });

            const paint = (n: typeof node) => {
                const data = UtilRichLinkCard.normalize(n.attrs);
                if (!data) {
                    dom.replaceChildren();
                    return;
                }
                const card = UtilRichLinkCard.build(data, 'div');
                card.append(remove);
                dom.replaceChildren(card);
                dom.dataset.url = data.url;
            };
            paint(node);

            return {
                dom,
                update(updated) {
                    if (updated.type !== current.type) return false;
                    const changed = JSON.stringify(updated.attrs) !== JSON.stringify(current.attrs);
                    current = updated;
                    if (changed) paint(updated);
                    return true;
                },
                stopEvent: (event) => event.target instanceof Element && event.target.closest('button') !== null,
            };
        };
    },
});

/* ── 받는 중 자리 표시 ── */

interface PendingMeta {
    add?: { id: number; from: number; to: number };
    remove?: number;
}

export const linkCardPendingKey = new PluginKey<DecorationSet>('linkCardPending');

export interface LinkCardPendingOptions {
    /** 「불러오는 중」 글자(화면 언어) */
    loading: string;
}

export const LinkCardPending = Extension.create<LinkCardPendingOptions>({
    name: 'linkCardPending',

    addOptions() {
        return { loading: '…' };
    },

    addProseMirrorPlugins() {
        const loading = this.options.loading;
        return [
            new Plugin<DecorationSet>({
                key: linkCardPendingKey,
                state: {
                    init: () => DecorationSet.empty,
                    apply(tr, set) {
                        let next = set.map(tr.mapping, tr.doc);
                        const meta = tr.getMeta(linkCardPendingKey) as PendingMeta | undefined;
                        if (meta?.add) {
                            const { id, from, to } = meta.add;
                            const widget = () => {
                                const span = document.createElement('span');
                                span.className = 'rt-link-pending-label';
                                span.setAttribute('role', 'status');
                                span.textContent = loading;
                                return span;
                            };
                            next = next.add(tr.doc, [Decoration.inline(from, to, { class: 'rt-link-pending' }, { id }), Decoration.widget(to, widget, { id, side: 1 })]);
                        }
                        if (meta?.remove !== undefined) {
                            const id = meta.remove;
                            next = next.remove(next.find(undefined, undefined, (spec) => spec.id === id));
                        }
                        return next;
                    },
                },
                props: {
                    decorations: (state) => linkCardPendingKey.getState(state),
                },
            }),
        ];
    },
});

/**
 * 받는 중 자리 표시를 단다(같은 트랜잭션에 싣는다).
 * @param {Transaction} tr - 주소 글자를 넣은 트랜잭션.
 * @param {number} id - 이번 붙여넣기 번호.
 * @param {number} from - 주소 글자 시작.
 * @param {number} to - 주소 글자 끝.
 * @returns {Transaction} 같은 트랜잭션.
 */
export function addLinkCardPending(tr: Transaction, id: number, from: number, to: number): Transaction {
    return tr.setMeta(linkCardPendingKey, { add: { id, from, to } } satisfies PendingMeta);
}

/**
 * 자리 표시를 뗀다(같은 트랜잭션에 싣는다).
 * @param {Transaction} tr - 트랜잭션.
 * @param {number} id - 붙여넣기 번호.
 * @returns {Transaction} 같은 트랜잭션.
 */
export function removeLinkCardPending(tr: Transaction, id: number): Transaction {
    return tr.setMeta(linkCardPendingKey, { remove: id } satisfies PendingMeta);
}

/**
 * 자리 표시가 가리키는 주소 글자의 지금 범위 — 글자를 지웠으면 null.
 * @param {EditorState} state - 에디터 상태.
 * @param {number} id - 붙여넣기 번호.
 * @returns {{ from: number; to: number } | null} 범위.
 */
export function findLinkCardPending(state: EditorState, id: number): { from: number; to: number } | null {
    const set = linkCardPendingKey.getState(state);
    const found = set?.find(undefined, undefined, (spec) => spec.id === id).find((d) => d.from !== d.to);
    return found ? { from: found.from, to: found.to } : null;
}
