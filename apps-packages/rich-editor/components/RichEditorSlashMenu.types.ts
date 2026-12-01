import type { RichQuickItemKey } from '#layers/rich-editor/utils/util-rich-quick';

/** 「/」 넣기 메뉴 한 줄(`RichEditorSlashMenu`) — 이름·아이콘은 부르는 쪽(`RichEditor`)이 화면 언어로 만든다 */
export interface RichSlashMenuItem {
    key: RichQuickItemKey;
    label: string;
    icon: string;
    /** 이름 옆 작은 설명(데스크톱만) */
    hint?: string;
}
