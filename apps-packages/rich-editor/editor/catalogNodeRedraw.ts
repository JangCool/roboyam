/**
 * 카탈로그(로보티콘·짤) 그림 노드 다시 그리기 — 노드 화면은 만들 때 그림을 찾는데, 카탈로그가 늦게 오면(글 고치기 첫 진입 등) 토큰 글자로 그려진다.
 * 같은 본문으로 `setContent` 를 다시 해도 ProseMirror 는 같은 노드(`node.eq`)의 화면을 그대로 다시 쓰므로 새로 그려지지 않는다 —
 * 그래서 노드 화면마다 「다시 그리기」를 여기 적어 두고, 카탈로그 `version` 이 오르면 `RichEditor` 가 `redrawCatalogNodes` 로 부른다.
 */
const redraws = new WeakMap<object, Set<() => void>>();

/**
 * 노드 화면의 다시 그리기를 적는다.
 * @param {object} editor - 노드가 든 에디터.
 * @param {() => void} redraw - 그림을 다시 찾아 그리는 함수.
 * @returns {() => void} 적은 것을 지우는 함수(노드 화면 `destroy` 에서 부른다).
 */
export function trackCatalogNode(editor: object, redraw: () => void): () => void {
    let set = redraws.get(editor);
    if (!set) {
        set = new Set();
        redraws.set(editor, set);
    }
    set.add(redraw);
    const tracked = set;
    return () => {
        tracked.delete(redraw);
    };
}

/**
 * 에디터의 카탈로그 그림 노드를 모두 다시 그린다(그림이 바뀐 노드만 실제로 바뀐다).
 * @param {object} editor - 에디터.
 */
export function redrawCatalogNodes(editor: object): void {
    redraws.get(editor)?.forEach((redraw) => redraw());
}
