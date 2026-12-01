import type { RichLinkPreview, RichLinkPreviewFetcher } from '#layers/rich-editor/components/RichEditor.types';

/**
 * 에디터의 링크 미리보기 함수(`RichEditor` 의 `linkPreview`) — 글쓰기(고급 수준)·댓글 에디터가 같이 쓴다(계약 editor-quick-insert).
 * 로그인하지 않았으면 서버에 묻지 않고 null(링크 글자로 둔다 — 서버도 401). 실패(400·429·네트워크)도 null.
 * 간단 수준 글 에디터에는 넘기지 않는다 — 서버 정화가 간단 수준 글의 카드를 버린다(부르는 쪽이 정한다).
 * @returns {RichLinkPreviewFetcher} 주소 → 미리보기(못 받으면 null).
 */
export function useEditorLinkPreview(): RichLinkPreviewFetcher {
    const api = useLinkPreviewApi();
    const { user } = useAuth();

    return async (url: string): Promise<RichLinkPreview | null> => {
        if (!user.value) return null;
        try {
            return await api.preview(url);
        } catch {
            return null;
        }
    };
}
