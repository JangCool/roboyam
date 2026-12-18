import { mergeAttributes, Node as TiptapNode } from '@tiptap/vue-3';

/**
 * 알림 상자(메시지 블록 — 사용자 2026-12-18 「블록은 코드 블록 말하는 게 아니야, 메시지 블록」) — 아이콘 + 색 상자 안에 문단·목록을 담는다.
 * 저장 모양: `<aside data-callout="info|tip|warn|check">…</aside>`(서버 `RichText` 고급 수준이 이 네 값만 받는다. div 는 서버가 영상·링크 카드 표식으로만 쓰므로 aside 로 둔다).
 * 아이콘·색은 CSS(`rich-text.css` 「알림 상자」)가 종류별로 그린다 — 상자 이름 글자는 저장하지 않는다.
 * 넣기·바꾸기·풀기는 TipTap 기본 명령(wrapIn·updateAttributes·lift)으로 한다 — RichEditorToolbar onCallout.
 * 넣기: 글자를 고르면 뜨는 서식 띠의 「블록」 메뉴, 위 도구 모음의 알림 상자 메뉴. 같은 메뉴에서 종류를 바꾸거나 「상자 풀기」로 꺼낸다.
 */

export type CalloutKind = 'info' | 'tip' | 'warn' | 'check';
export const CALLOUT_KINDS: readonly CalloutKind[] = ['info', 'tip', 'warn', 'check'];
/** 메뉴 아이콘(primeicons) — 글 보기의 상자 아이콘과 같은 뜻 */
export const CALLOUT_ICONS: Record<CalloutKind, string> = {
    info: 'pi pi-info-circle',
    tip: 'pi pi-lightbulb',
    warn: 'pi pi-exclamation-triangle',
    check: 'pi pi-check-circle',
};

export const CalloutBlock = TiptapNode.create({
    name: 'callout',
    group: 'block',
    content: 'block+',
    defining: true,

    addAttributes() {
        return {
            kind: {
                default: 'info',
                parseHTML: (el: HTMLElement) => {
                    const value = el.getAttribute('data-callout');
                    return CALLOUT_KINDS.includes(value as CalloutKind) ? value : 'info';
                },
                renderHTML: (attrs: Record<string, unknown>) => ({ 'data-callout': String(attrs.kind ?? 'info') }),
            },
        };
    },

    parseHTML() {
        return [{ tag: 'aside[data-callout]' }];
    },

    renderHTML({ HTMLAttributes }) {
        return ['aside', mergeAttributes(HTMLAttributes), 0];
    },
});
