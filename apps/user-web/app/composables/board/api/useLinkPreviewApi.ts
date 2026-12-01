import type { LinkPreviewResponse } from '~/composables/board/api/useLinkPreviewApi.types';

/**
 * 링크 미리보기 API — 서버 주소(`/api/link-preview`)가 있는 유일한 곳. 상태는 없다. 글쓰기·댓글 에디터의 링크 카드가 쓴다(`useEditorLinkPreview` → `RichEditor` 의 `linkPreview`).
 * **서버 연결됨**(계약 `docs/features/editor-quick-insert-contract.md` 「API」).
 *   - `GET /api/link-preview?url=<주소>` → `200 { url, title, description, imageUrl, siteName }`(못 읽은 칸 null). 로그인 회원만 — 아니면 `401 UNAUTHENTICATED`.
 *   - `400 VALIDATION fields.url`(http(s) 아님·사설/내부 주소·2000자 초과) · `429 LINK_PREVIEW_TOO_MANY`(회원당 분당 30, `retryAfterSeconds`).
 * 화면은 어떤 실패든 링크 글자로 둔다(오류를 띄우지 않는다).
 */
const PATH = {
    preview: '/api/link-preview',
};

export function useLinkPreviewApi() {
    const client = useApiClient();

    return {
        /** 주소 하나의 미리보기 */
        preview: (url: string): Promise<LinkPreviewResponse> => client.get<LinkPreviewResponse>(PATH.preview, { query: { url } }),
    };
}
