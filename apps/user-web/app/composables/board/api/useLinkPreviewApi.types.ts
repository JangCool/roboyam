/**
 * 링크 미리보기 API 가 주는 모양 — `GET /api/link-preview?url=` 의 `200` 본문(계약 `docs/features/editor-quick-insert-contract.md`).
 * `url` 은 요청 주소 그대로, 나머지는 못 읽으면 null(페이지를 못 받으면 모두 null). 모양은 에디터 레이어의 `RichLinkPreview` 와 같아 그대로 넘길 수 있다.
 */
export interface LinkPreviewResponse {
    url: string;
    title: string | null;
    description: string | null;
    imageUrl: string | null;
    siteName: string | null;
}
