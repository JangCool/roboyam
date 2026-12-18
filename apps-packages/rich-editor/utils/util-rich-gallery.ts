/**
 * 사진 모음(`figure[data-gallery]`)의 칸 상자 — 글 보기 손질(`UtilRichBody`)과 에디터 노드(`editor/imageGallery`)가 같이 쓴다.
 * 칸 나누기는 CSS(`rich-text.css` 「사진 모음」)가 `data-layout`·`data-count`·`--rt-cols` 로 한다.
 */
export type RichGalleryLayout = 'grid' | 'collage' | 'slide';

export default class UtilRichGallery {
    static readonly LAYOUTS: readonly RichGalleryLayout[] = ['grid', 'collage', 'slide'];

    /** 모르는 값이면 나란히 */
    static layout(value: string | null | undefined): RichGalleryLayout {
        return UtilRichGallery.LAYOUTS.find((v) => v === value) ?? 'grid';
    }

    /** 나란히의 칸 수 — 2장·4장은 2칸, 나머지는 3칸 */
    static columns(count: number): number {
        return count === 2 || count === 4 ? 2 : 3;
    }

    /** 칸 상자에 모양 표시 */
    static paintTrack(track: HTMLElement, layout: RichGalleryLayout, count: number): void {
        track.dataset.layout = layout;
        track.dataset.count = String(Math.min(count, 4));
        track.style.setProperty('--rt-cols', String(UtilRichGallery.columns(count)));
    }
}
