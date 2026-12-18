import { Node as TiptapNode } from '@tiptap/vue-3';
import type { DOMOutputSpec } from '@tiptap/pm/model';
import { NodeSelection } from '@tiptap/pm/state';
import type { RichEmoticonResolve, RichEmoticonSize } from '#layers/rich-editor/utils/util-rich-emoticon';
import UtilRichEmoticon from '#layers/rich-editor/utils/util-rich-emoticon';
import { trackCatalogNode } from '#layers/rich-editor/editor/catalogNodeRedraw';

/**
 * 이모티콘 인라인 노드 — 에디터 안에서는 그림으로 보이고, **저장(`getHTML`)할 때는 토큰 글자 `:emo-ID:`** 로 나간다(본문에는 토큰만 저장 — 이모티콘 계약 가정 7).
 * 불러올 때는 `UtilRichEmoticon.toEditorHtml` 이 토큰을 `<img data-emoticon-id>` 표식으로 바꿔 넣고 이 노드가 그 표식을 읽는다.
 * 쓰는 앱이 `RichEditor` 의 `emoticons` 속성을 줄 때만 켜진다(admin-web 은 켜지 않는다). 그림은 `resolve` 로 찾고, 모르면 토큰 글자를 회색 글자로 보인다.
 *
 * 크기(`size` — 작게 `s` · 보통 `m` · 원본 null, 사용자 2026-12-18): 고르면 그림 위에 크기 띠가 뜬다(모양 B — 「크기」 이름표 · 작게·보통·원본 한 칸 · 지우기, 사진 도구 띠와 같은 모양).
 * 저장은 작게·보통일 때만 토큰을 `<span data-emoticon-size>` 로 감싼다(`UtilRichEmoticon.fromEditorHtml`).
 *
 * 화면(NodeView)은 DOM API 로만 만든다(문자열을 HTML 로 넣지 않는다).
 */

export interface EmoticonToolLabels {
    toolbar: string;
    size: string;
    small: string;
    medium: string;
    original: string;
    remove: string;
    removeLabel: string;
}

export interface EmoticonInlineOptions {
    resolve: RichEmoticonResolve;
    labels: EmoticonToolLabels;
}

export const EmoticonInline = TiptapNode.create<EmoticonInlineOptions>({
    name: 'emoticon',
    group: 'inline',
    inline: true,
    atom: true,
    selectable: true,
    draggable: false,

    addOptions() {
        return {
            resolve: () => null,
            labels: { toolbar: '', size: '', small: '', medium: '', original: '', remove: '', removeLabel: '' },
        };
    },

    addAttributes() {
        return {
            id: {
                default: null,
                parseHTML: (el: HTMLElement) => el.getAttribute('data-emoticon-id'),
                renderHTML: () => ({}),
            },
            size: {
                default: null,
                parseHTML: (el: HTMLElement) => UtilRichEmoticon.size(el.getAttribute(UtilRichEmoticon.SIZE_ATTR)),
                renderHTML: () => ({}),
            },
        };
    },

    parseHTML() {
        return [
            { tag: 'img[data-emoticon-id]' },
            // 에디터 안 복사·붙여넣기 — 직렬화 표식 span 을 다시 노드로(크기 속성도 같은 span 에 있다)
            {
                tag: `span[${UtilRichEmoticon.MARKER_ATTR}]`,
                getAttrs: (el: HTMLElement) => {
                    const part = UtilRichEmoticon.split(el.textContent ?? '').find((p) => p.kind === 'emoticon');
                    return part?.kind === 'emoticon' ? { id: part.id, size: UtilRichEmoticon.size(el.getAttribute(UtilRichEmoticon.SIZE_ATTR)) } : false;
                },
            },
        ];
    },

    /**
     * 저장 모양 = 토큰 글자. ProseMirror `renderSpec` 은 글자만 내보낼 수 없어(문자열을 주면 첫 글자를 태그 이름으로 써 `<:>emo-ID:</:>` 가 된다)
     * 표식 span 으로 감싸 내보내고, `RichEditor` 가 저장 전에 `UtilRichEmoticon.fromEditorHtml` 로 벗긴다(저장 HTML 에 태그가 남으면 서버 정화·글자 수가 달라진다).
     * 작게·보통이면 표식 span 에 크기 속성을 함께 단다(속성 차례는 `fromEditorHtml` 의 꼴과 같아야 한다 — 표식 다음 크기).
     */
    renderHTML({ node }) {
        const size = UtilRichEmoticon.size(node.attrs.size as string | null);
        const attrs: Record<string, string> = { [UtilRichEmoticon.MARKER_ATTR]: '' };
        if (size) attrs[UtilRichEmoticon.SIZE_ATTR] = size;
        return ['span', attrs, UtilRichEmoticon.token(String(node.attrs.id ?? ''))] as DOMOutputSpec;
    },

    renderText({ node }) {
        return UtilRichEmoticon.token(String(node.attrs.id ?? ''));
    },

    addNodeView() {
        const resolve = this.options.resolve;
        const labels = this.options.labels;
        return ({ node, editor, getPos }) => {
            let current = node;
            const id = String(node.attrs.id ?? '');
            const dom = document.createElement('span');
            dom.contentEditable = 'false';
            dom.className = 'rt-emoticon';
            /** 그림(또는 토큰 글자) 자리 — 도구 띠와 따로 둬서 다시 그려도 띠가 지워지지 않게 */
            const face = document.createElement('span');
            face.className = 'rt-emoticon-face';
            dom.append(face);

            /** 지금 그린 그림 주소(토큰 글자면 null) — 다시 그릴 때 같으면 그대로 둔다(움직이는 그림이 처음부터 다시 돌지 않게) */
            let shown: string | null | undefined;
            const draw = (): void => {
                const image = resolve(id);
                const url = image?.url ?? null;
                if (url === shown) return;
                shown = url;
                dom.classList.toggle('rt-emoticon-unknown', !image);
                if (image) face.replaceChildren(UtilRichEmoticon.image(document, id, image));
                else face.textContent = UtilRichEmoticon.token(id);
            };
            draw();

            /* ── 크기 띠(고른 동안만 보인다 — CSS) — 「크기」 이름표 · [작게 보통 원본] 한 칸 · 지우기 ── */
            const setSize = (size: RichEmoticonSize | null): void => {
                const pos = getPos();
                if (typeof pos !== 'number') return;
                const tr = editor.state.tr.setNodeAttribute(pos, 'size', size);
                tr.setSelection(NodeSelection.create(tr.doc, pos));
                editor.view.dispatch(tr);
            };
            const removeNode = (): void => {
                const pos = getPos();
                if (typeof pos !== 'number') return;
                editor.chain().focus().deleteRange({ from: pos, to: pos + current.nodeSize }).run();
            };
            const tools = document.createElement('span');
            tools.className = 'rt-img-tools rt-emoticon-tools';
            tools.setAttribute('role', 'toolbar');
            tools.setAttribute('aria-label', labels.toolbar);
            const name = document.createElement('span');
            name.className = 'rt-emoticon-tools-name';
            const nameIcon = document.createElement('i');
            nameIcon.className = 'pi pi-arrows-alt';
            nameIcon.setAttribute('aria-hidden', 'true');
            name.append(nameIcon, document.createTextNode(labels.size));
            const group = document.createElement('span');
            group.className = 'rt-emoticon-tools-group';
            group.setAttribute('role', 'group');
            group.setAttribute('aria-label', labels.size);
            const button = (text: string, onClick: () => void, className: string, label = text): HTMLButtonElement => {
                const b = document.createElement('button');
                b.type = 'button';
                b.className = className;
                b.textContent = text;
                b.title = label;
                b.setAttribute('aria-label', label);
                // 눌러도 에디터가 초점·선택을 잃지 않게
                b.addEventListener('mousedown', (event) => event.preventDefault());
                b.addEventListener('click', onClick);
                return b;
            };
            const sizeButtons: Array<[RichEmoticonSize | null, HTMLButtonElement]> = [
                ['s', button(labels.small, () => setSize('s'), 'rt-emoticon-tool')],
                ['m', button(labels.medium, () => setSize('m'), 'rt-emoticon-tool')],
                [null, button(labels.original, () => setSize(null), 'rt-emoticon-tool')],
            ];
            for (const [, b] of sizeButtons) group.append(b);
            const sep = document.createElement('span');
            sep.className = 'rt-img-tools-sep';
            sep.setAttribute('aria-hidden', 'true');
            const remove = button(labels.remove, removeNode, 'rt-img-tool rt-img-tool--danger', labels.removeLabel);
            const trash = document.createElement('i');
            trash.className = 'pi pi-trash';
            trash.setAttribute('aria-hidden', 'true');
            remove.prepend(trash);
            tools.append(name, group, sep, remove);
            dom.append(tools);

            const paint = (n: typeof node): void => {
                const size = UtilRichEmoticon.size(n.attrs.size as string | null);
                if (size) dom.setAttribute(UtilRichEmoticon.SIZE_ATTR, size);
                else dom.removeAttribute(UtilRichEmoticon.SIZE_ATTR);
                for (const [value, b] of sizeButtons) b.setAttribute('aria-pressed', String(size === value));
            };
            paint(node);

            // 카탈로그가 늦게 오면 `RichEditor` 가 다시 그리게 한다(같은 본문 `setContent` 로는 이 화면이 다시 만들어지지 않는다)
            const untrack = trackCatalogNode(editor, draw);
            return {
                dom,
                update(updated) {
                    if (updated.type !== current.type || String(updated.attrs.id ?? '') !== id) return false;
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
                // 띠의 단추 누르기는 에디터가 가로채지 않는다
                stopEvent: (event) => event.target instanceof Element && event.target.closest('button') !== null,
                ignoreMutation: () => true,
                destroy: untrack,
            };
        };
    },
});
