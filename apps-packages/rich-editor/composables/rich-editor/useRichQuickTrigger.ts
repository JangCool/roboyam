import type { Editor } from '@tiptap/vue-3';
import type { Transaction } from '@tiptap/pm/state';
import type { Slice } from '@tiptap/pm/model';
import UtilRichQuick, { RICH_QUICK_CHAR } from '#layers/rich-editor/utils/util-rich-quick';
import type { RichQuickKind } from '#layers/rich-editor/utils/util-rich-quick';

/** 열린 여는 글자 — `from` 은 여는 글자(`/`·`:`)의 문서 위치, `query` 는 그 뒤부터 커서까지의 글자 */
export interface RichQuickTrigger {
    kind: RichQuickKind;
    from: number;
    query: string;
}

export interface RichQuickTriggerOptions {
    /** 지금 이 종류를 열 수 있는가(잠김·꺼짐·칸 없음이면 false) */
    allowed: (kind: RichQuickKind) => boolean;
}

/** 이번 트랜잭션이 넣은 글자 — 바꾸기 단계(ReplaceStep)가 아닌 단계가 섞이면 null */
function insertedText(tr: Transaction): string | null {
    let text = '';
    for (const step of tr.steps) {
        const slice = (step as unknown as { slice?: Slice }).slice;
        if (!slice) return null;
        text += slice.content.textBetween(0, slice.content.size, '\n', '￼');
    }
    return text;
}

/**
 * 「/」 넣기 메뉴·「:」 최근 로보티콘 줄을 여는 글자를 지켜본다(계약 editor-quick-insert) — 에디터의 트랜잭션마다 `onTransaction` 을 부른다.
 *  - 연다: 방금 **친** 글자가 `/`·`:` 하나이고, 그 앞이 줄 맨 앞이거나 띄어쓰기일 때(붙여넣기·끌어놓기·코드 안은 열지 않는다). 커서를 옮겨 예전 `/` 옆에 가도 다시 열지 않는다.
 *  - 따라간다: 여는 글자 위치를 문서 변화에 맞춰 옮기고, 그 뒤 글자를 거르기 글자로 읽는다.
 *  - 닫는다: 여는 글자가 지워짐 · 커서가 그 앞으로 가거나 다른 줄로 감 · 글자를 고름 · `/` 뒤 띄어쓰기나 20자 넘김 · `:` 뒤에 아무 글자나 침.
 * 위치·키보드·항목은 부르는 쪽(`RichEditor`)이 맡는다.
 * @param {RichQuickTriggerOptions} options - 열어도 되는지 묻는 함수.
 * @returns 지금 열린 여는 글자와 다루는 함수.
 */
export function useRichQuickTrigger(options: RichQuickTriggerOptions) {
    const trigger = shallowRef<RichQuickTrigger | null>(null);

    /** 방금 친 여는 글자 */
    function opened(tr: Transaction): RichQuickTrigger | null {
        if (!tr.docChanged || tr.getMeta('paste') || tr.getMeta('uiEvent') === 'drop') return null;
        const selection = tr.selection;
        if (!selection.empty) return null;
        const $cursor = selection.$from;
        const parent = $cursor.parent;
        if (!parent.isTextblock || parent.type.spec.code || $cursor.marks().some((mark) => mark.type.spec.code)) return null;
        const text = insertedText(tr);
        const kind: RichQuickKind | null = text === RICH_QUICK_CHAR.slash ? 'slash' : text === RICH_QUICK_CHAR.colon ? 'colon' : null;
        if (!kind || !options.allowed(kind)) return null;
        const offset = $cursor.parentOffset;
        if (offset < 1 || parent.textBetween(offset - 1, offset, '\n', '￼') !== RICH_QUICK_CHAR[kind]) return null;
        const before = offset >= 2 ? parent.textBetween(offset - 2, offset - 1, '\n', '￼') : '';
        if (!UtilRichQuick.openerAllowed(before)) return null;
        return { kind, from: $cursor.pos - 1, query: '' };
    }

    /** 열린 여는 글자를 이번 변화에 맞춰 옮긴다 — 더 열어 둘 수 없으면 null */
    function follow(current: RichQuickTrigger, tr: Transaction): RichQuickTrigger | null {
        const from = tr.mapping.map(current.from);
        const doc = tr.doc;
        const selection = tr.selection;
        if (!selection.empty || selection.from <= from || from >= doc.content.size) return null;
        if (!doc.resolve(from).sameParent(selection.$from)) return null;
        if (doc.textBetween(from, from + 1, '\n', '￼') !== RICH_QUICK_CHAR[current.kind]) return null;
        const query = doc.textBetween(from + 1, selection.from, '\n', '￼');
        if (current.kind === 'colon' ? query.length > 0 : !UtilRichQuick.slashQueryOk(query)) return null;
        if (from === current.from && query === current.query) return current;
        return { kind: current.kind, from, query };
    }

    /** 에디터 트랜잭션마다 — 열린 것을 따라가고, 닫혔으면 새로 여는지 본다 */
    function onTransaction(tr: Transaction): void {
        const current = trigger.value;
        const next = (current ? follow(current, tr) : null) ?? opened(tr);
        if (next !== current) trigger.value = next;
    }

    /** 지우지 않고 닫는다(Esc · 초점이 나감) */
    function close(): void {
        trigger.value = null;
    }

    /**
     * 여는 글자부터 커서까지(`/거르기글자`·`:`)를 지우고 닫는다 — 바로 뒤에 그 자리에 무엇을 넣는다.
     * @param {Editor} editor - 에디터.
     */
    function take(editor: Editor): void {
        const current = trigger.value;
        trigger.value = null;
        if (!current) return;
        const to = editor.state.selection.from;
        if (to <= current.from) return;
        editor.chain().focus().deleteRange({ from: current.from, to }).run();
    }

    return { trigger, onTransaction, close, take };
}
