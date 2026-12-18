/** 본문 사진 하나 — 크게 보기 창(`PostImageViewer`)에 넘긴다 */
export interface PostBodyImage {
    /** 원본 주소(서버가 채운 본문 `img` 의 `src` — 올린 원본) */
    src: string;
    alt: string;
    width: number;
    height: number;
}

/** 크게 볼 수 있게 손질한 본문 사진 표시(CSS `cursor: zoom-in` 도 이 속성으로) */
const ZOOM_ATTR = 'data-rt-zoom';

/**
 * 글 본문 사진 크게 보기(사용자 2026-12-18) — 서버가 정화한 본문 HTML(`v-html`) 안의 사진(`img[data-image-id]`)을 누르면(키보드는 Enter·Space) 그 글의 사진들을 크게 보기 창에 넘긴다.
 * 링크 안의 사진·불러오지 못한 사진은 대상이 아니다. 로보티콘·짤(`img.emoticon`·`img.jjal`)은 `data-image-id` 가 없어 대상이 아니다.
 * 본문을 그린 뒤 `prepare(root)` 로 사진에 초점·이름을 달고, 본문 요소에 `onClick`·`onKeydown` 을 건다(위임 — 사진마다 리스너를 달지 않는다).
 */
export function usePostImageViewer() {
    const { t } = useI18n();
    const images = ref<PostBodyImage[]>([]);
    const index = ref<number | null>(null);

    /** 크게 볼 수 있는 본문 사진들(본문 순서) */
    function zoomable(root: HTMLElement): HTMLImageElement[] {
        return Array.from(root.querySelectorAll<HTMLImageElement>('img[data-image-id]')).filter((img) => Boolean(img.getAttribute('src')) && !img.closest('a'));
    }

    /** 사진에 초점·이름을 단다 — 여러 번 불러도 된다 */
    function prepare(root: HTMLElement | null): void {
        if (!root) return;
        for (const img of zoomable(root)) {
            if (img.hasAttribute(ZOOM_ATTR)) continue;
            img.setAttribute(ZOOM_ATTR, '');
            img.tabIndex = 0;
            img.setAttribute('role', 'button');
            img.setAttribute('aria-label', img.alt ? t('post.imageViewer.openNamed', { name: img.alt }) : t('post.imageViewer.open'));
        }
    }

    function open(root: HTMLElement, target: HTMLImageElement): void {
        const list = zoomable(root).filter((img) => img.isConnected);
        const at = list.indexOf(target);
        if (at < 0) return;
        images.value = list.map((img) => ({ src: img.currentSrc || img.src, alt: img.alt, width: img.naturalWidth || img.width, height: img.naturalHeight || img.height }));
        index.value = at;
    }

    function targetOf(event: Event): { root: HTMLElement; img: HTMLImageElement } | null {
        const root = event.currentTarget;
        const img = event.target instanceof Element ? event.target.closest(`img[${ZOOM_ATTR}]`) : null;
        if (!(root instanceof HTMLElement) || !(img instanceof HTMLImageElement) || !root.contains(img)) return null;
        return { root, img };
    }

    function onClick(event: MouseEvent): void {
        const hit = targetOf(event);
        if (!hit) return;
        event.preventDefault();
        open(hit.root, hit.img);
    }

    function onKeydown(event: KeyboardEvent): void {
        if (event.key !== 'Enter' && event.key !== ' ') return;
        const hit = targetOf(event);
        if (!hit) return;
        event.preventDefault();
        open(hit.root, hit.img);
    }

    return { images, index, prepare, onClick, onKeydown };
}
