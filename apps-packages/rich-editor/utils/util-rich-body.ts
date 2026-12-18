import type { Translate } from '#layers/i18n/utils/util-i18n';
import UtilRichMedia from '#layers/rich-editor/utils/util-rich-media';
import type { RichEmbed } from '#layers/rich-editor/utils/util-rich-media';
import UtilRichLinkCard from '#layers/rich-editor/utils/util-rich-link-card';
import UtilRichGallery from '#layers/rich-editor/utils/util-rich-gallery';

/**
 * 글 보기 본문을 그린 뒤의 손질 — 화면이 서버가 정화한 HTML 을 `v-html` 로 넣은 **다음에** 부른다(community `util-post-body.ts` 에서 GIF 정지를 빼고 옮겼다).
 * ⚠ 손질은 DOM API(`createElement`·`setAttribute`)로만 한다. `innerHTML`·`insertAdjacentHTML` 로 서버·사용자 문자열이나 iframe 을 넣지 않는다.
 *
 * 하는 일 둘 —
 *  1. **유튜브** `div[data-youtube-id]`: 썸네일 + 재생 단추로 바꿔 그리고, **누를 때** 비로소 youtube-nocookie.com iframe 을 만든다
 *     (누르기 전에는 구글 플레이어를 불러오지 않는다). 영상 ID 가 11자 형식이 아니면 그리지 않는다.
 *     그 밖의 플랫폼 `div[data-embed="플랫폼:ID"]`(치지직 클립·SOOP·틱톡·인스타그램)도 같은 방식 — 썸네일 대신 플랫폼 이름 카드, 누르면 정해진 퍼가기 주소의 iframe.
 *  2. **이미지** `img[data-image-id]`: 게으르게 불러오고, 주소가 없거나 불러오지 못하면 같은 크기의 자리표시로 바꾼다.
 *  4. **사진 모음** `figure[data-gallery]`(나란히·콜라주·슬라이드 — 계약 editor-image-tools 「사진 모음」): 사진을 `.rt-gallery-track` 에 담아 CSS 가 칸을 나눈다.
 *     슬라이드는 옆으로 밀어 넘기는 줄(scroll-snap)에 좌우 단추와 「1 / 3」을 더한다.
 *  3. **링크 카드** `div[data-link-card]`(계약 editor-quick-insert): 새 창 링크 카드(사진 · 제목 1줄 · 요약 2줄 · 사이트)로 바꿔 그린다. 주소·제목이 틀리면 지운다.
 *     사진은 `referrerpolicy="no-referrer"`·`loading="lazy"`, 못 받으면 글만 있는 카드. 모양은 에디터 안 카드와 같다(`UtilRichLinkCard.build`).
 *
 * 이미 손질한 요소는 `data-rt-done` 으로 표시해 다시 불러도 두 번 바꾸지 않는다. 리스너는 손질한 요소에만 달려 요소와 함께 사라진다.
 */

const DONE = 'rtDone';

function element<K extends keyof HTMLElementTagNameMap>(tag: K, className?: string): HTMLElementTagNameMap[K] {
    const el = document.createElement(tag);
    if (className) el.className = className;
    return el;
}

function positive(value: string | null): number | null {
    const n = Number(value);
    return Number.isFinite(n) && n > 0 ? n : null;
}

function buildYoutube(t: Translate, id: string): HTMLElement {
    const box = element('div', 'rt-yt');
    box.dataset.youtubeId = id;
    box.dataset[DONE] = '1';

    const button = element('button', 'rt-yt-play');
    button.type = 'button';
    button.setAttribute('aria-label', t('richEditor.youtubePlay'));

    const thumb = element('img');
    thumb.alt = '';
    thumb.loading = 'lazy';
    thumb.decoding = 'async';
    thumb.referrerPolicy = 'no-referrer'; // 썸네일을 받으며 글 주소를 구글에 알리지 않는다
    thumb.src = UtilRichMedia.youtubeThumbnail(id);
    thumb.addEventListener('error', () => thumb.remove()); // 썸네일이 없어도 검은 자리와 재생 단추는 남는다

    const icon = element('span', 'rt-yt-icon');
    icon.setAttribute('aria-hidden', 'true');

    button.append(thumb, icon);
    button.addEventListener(
        'click',
        () => {
            const frame = element('iframe');
            frame.title = t('richEditor.youtubeFrame');
            frame.allow = 'autoplay; encrypted-media; picture-in-picture';
            frame.allowFullscreen = true;
            frame.referrerPolicy = 'strict-origin-when-cross-origin';
            frame.src = UtilRichMedia.youtubeEmbedUrl(id);
            box.replaceChildren(frame);
            frame.focus(); // 누른 단추가 사라지므로 키보드 초점을 플레이어로 옮긴다
        },
        { once: true },
    );
    box.append(button);
    return box;
}

/**
 * 유튜브 밖의 영상(치지직 클립·SOOP 다시보기·틱톡·인스타그램) — 썸네일을 주소로 받을 수 없어 플랫폼 이름 + 재생 단추 카드를 그리고, **누를 때** 퍼가기 iframe 을 만든다.
 * iframe 주소는 `UtilRichMedia.embedUrl` 의 정해진 틀뿐이다. 남의 플레이어라 `sandbox` 로 할 수 있는 일을 줄인다(스크립트·자기 사이트 저장소·새 창·전체 화면만).
 */
function buildEmbed(t: Translate, embed: RichEmbed): HTMLElement {
    const name = t(`richEditor.embedNames.${embed.provider}`);
    const box = element('div', UtilRichMedia.isTallEmbed(embed.provider) ? 'rt-yt rt-yt--tall' : 'rt-yt');
    box.dataset.embed = UtilRichMedia.embedMarker(embed);
    box.dataset[DONE] = '1';

    const button = element('button', 'rt-yt-play');
    button.type = 'button';
    button.setAttribute('aria-label', t('richEditor.embedPlay', { name }));

    const icon = element('span', 'rt-yt-icon');
    icon.setAttribute('aria-hidden', 'true');
    const label = element('span', 'rt-yt-label');
    label.textContent = name;

    button.append(icon, label);
    button.addEventListener(
        'click',
        () => {
            const frame = element('iframe');
            frame.title = t('richEditor.embedFrame', { name });
            frame.allow = 'autoplay; encrypted-media; picture-in-picture; fullscreen';
            frame.allowFullscreen = true;
            frame.referrerPolicy = 'strict-origin-when-cross-origin';
            frame.setAttribute('sandbox', 'allow-scripts allow-same-origin allow-popups allow-popups-to-escape-sandbox allow-presentation');
            frame.src = UtilRichMedia.embedUrl(embed);
            box.replaceChildren(frame);
            frame.focus();
        },
        { once: true },
    );
    box.append(button);
    return box;
}

function showImageFailure(t: Translate, target: HTMLElement, width: number | null, height: number | null): void {
    const fail = element('div', 'rt-img-fail');
    fail.setAttribute('role', 'img');
    fail.setAttribute('aria-label', t('richEditor.imageBroken'));
    fail.dataset[DONE] = '1';
    // 크기는 CSSOM 으로 준다(style 속성 문자열을 만들지 않는다)
    fail.style.aspectRatio = width && height ? `${width} / ${height}` : '16 / 9';
    if (width) fail.style.maxWidth = `${width}px`;
    const title = element('b');
    title.textContent = t('richEditor.imageBroken');
    const hint = element('span');
    hint.textContent = t('richEditor.imageBrokenHint');
    fail.append(title, hint);
    target.replaceWith(fail);
}

function enhanceImage(t: Translate, img: HTMLImageElement): void {
    img.dataset[DONE] = '1';
    img.loading = 'lazy';
    img.decoding = 'async';
    const width = positive(img.getAttribute('width'));
    const height = positive(img.getAttribute('height'));
    // 크기를 고른 이미지 묶음(25·50·75%)이라도 원본보다 크게 늘리지 않는다(CSS 는 `width` 속성을 읽어 상한을 걸 수 없다)
    if (width && img.parentElement?.matches('figure[data-width]')) img.style.maxWidth = `min(100%, ${width}px)`;
    if (!UtilRichMedia.safeImageUrl(img.getAttribute('src'))) {
        showImageFailure(t, img, width, height);
        return;
    }
    img.addEventListener('error', () => showImageFailure(t, img, width, height), { once: true });
    // 이미 실패한 채로 그려졌다면(캐시된 깨진 이미지 등) 지금 바꾼다
    if (img.complete && img.naturalWidth === 0) showImageFailure(t, img, width, height);
}

/** 사진 모음 — 사진을 칸 상자에 담는다(에디터 노드 화면과 같은 `.rt-gallery-track`). 슬라이드면 좌우 단추와 차례 표시를 더한다 */
function enhanceGallery(t: Translate, figure: HTMLElement): void {
    figure.dataset[DONE] = '1';
    const layout = UtilRichGallery.layout(figure.getAttribute('data-gallery'));
    const imgs = Array.from(figure.children).filter((child): child is HTMLImageElement => child instanceof HTMLImageElement && child.hasAttribute('data-image-id'));
    if (imgs.length === 0) return;
    const track = element('div', 'rt-gallery-track');
    UtilRichGallery.paintTrack(track, layout, imgs.length);
    track.append(...imgs);
    const caption = figure.querySelector(':scope > figcaption');
    if (layout !== 'slide') {
        figure.insertBefore(track, caption);
        return;
    }
    const slide = element('div', 'rt-gallery-slide');
    const count = element('span', 'rt-gallery-count');
    count.setAttribute('aria-live', 'polite');
    const nav = (label: string, icon: string, step: number) => {
        const b = element('button', `rt-gallery-nav rt-gallery-nav--${step < 0 ? 'prev' : 'next'}`);
        b.type = 'button';
        b.setAttribute('aria-label', label);
        b.title = label;
        const i = element('i', icon);
        i.setAttribute('aria-hidden', 'true');
        b.append(i);
        b.addEventListener('click', () => track.scrollBy({ left: step * track.clientWidth, behavior: 'smooth' }));
        return b;
    };
    const prev = nav(t('richEditor.gallery.prev'), 'pi pi-chevron-left', -1);
    const next = nav(t('richEditor.gallery.next'), 'pi pi-chevron-right', 1);
    const total = imgs.length;
    const paint = () => {
        const at = track.clientWidth > 0 ? Math.round(track.scrollLeft / track.clientWidth) : 0;
        count.textContent = `${Math.min(at, total - 1) + 1} / ${total}`;
        prev.disabled = at <= 0;
        next.disabled = at >= total - 1;
    };
    track.addEventListener('scroll', paint, { passive: true });
    slide.append(track, prev, next, count);
    figure.insertBefore(slide, caption);
    paint();
}

export default class UtilRichBody {
    /**
     * 글 본문 안의 유튜브·이미지·링크 카드를 손질한다. 여러 번 불러도 안전하다.
     * @param {Translate} t - 번역 함수(단추 이름·자리표시 문구).
     * @param {HTMLElement} root - 본문이 들어 있는 요소(`v-html` 로 넣은 뒤).
     */
    static enhance(t: Translate, root: HTMLElement): void {
        for (const el of Array.from(root.querySelectorAll<HTMLElement>('div[data-youtube-id]'))) {
            if (el.dataset[DONE]) continue;
            const id = el.getAttribute('data-youtube-id');
            if (UtilRichMedia.isYoutubeId(id)) el.replaceWith(buildYoutube(t, id));
            else el.remove(); // 형식이 틀린 ID 는 그리지 않는다
        }
        for (const el of Array.from(root.querySelectorAll<HTMLElement>('div[data-embed]'))) {
            if (el.dataset[DONE]) continue;
            const embed = UtilRichMedia.parseEmbedMarker(el.getAttribute('data-embed'));
            if (embed) el.replaceWith(buildEmbed(t, embed));
            else el.remove(); // 모르는 플랫폼·틀린 ID 는 그리지 않는다
        }
        for (const el of Array.from(root.querySelectorAll<HTMLElement>('div[data-link-card]'))) {
            if (el.dataset[DONE]) continue;
            const data = UtilRichLinkCard.read(el);
            if (!data) {
                el.remove(); // 주소·제목이 틀린 표식은 그리지 않는다
                continue;
            }
            const card = UtilRichLinkCard.build(data, 'a', t('richEditor.linkCardNewWindow'));
            card.dataset[DONE] = '1';
            el.replaceWith(card);
        }
        for (const figure of Array.from(root.querySelectorAll<HTMLElement>('figure[data-gallery]'))) {
            if (!figure.dataset[DONE]) enhanceGallery(t, figure);
        }
        for (const img of Array.from(root.querySelectorAll<HTMLImageElement>('img[data-image-id]'))) {
            if (img.dataset[DONE]) continue;
            enhanceImage(t, img);
        }
    }
}
