import type { StockChatSticker, StockChatStickerQty, StockChatStickerRankBasis, StockChatStickerRankMember } from '~/composables/stock/api/useStockChatStickerApi.types';
import type { Translate } from '#layers/i18n/utils/util-i18n';

/**
 * 채팅 스티커의 순수 규칙(docs/features/stock-chat-sticker-contract.md) — 상품명 + 수량 글자, 한 마디, 가격 글자, 칩 · 카드 색, 남은 시간, 순위 합계 글자.
 */
export default class UtilStockChatSticker {
    /** 보낼 수 있는 수량(서버도 1 · 3 · 5 · 10 만 받는다) */
    static readonly QTYS: readonly StockChatStickerQty[] = [1, 3, 5, 10];
    /** 함께 보낼 한 마디 최대 글자 수 */
    static readonly MESSAGE_MAX = 30;
    /** 서버 설정을 못 받았을 때 보내기 간격 · 머무는 시간(초) — 서버 기본값과 같다 */
    static readonly DEFAULT_INTERVAL_SEC = 30;
    static readonly DEFAULT_PIN_SEC = 300;
    /** 팡 대기열(지금 터지는 것 빼고) — 넘치면 버린다 */
    static readonly BURST_QUEUE_MAX = 5;
    /** 팡 길이(ms) · 움직임 줄이기면 보이는 시간 */
    static readonly BURST_MS = 2000;
    static readonly BURST_REDUCED_MS = 800;
    /** 위 띠에서 「방금 온」 칩(분홍 테두리)으로 보이는 시간(ms) */
    static readonly FRESH_MS = 10_000;
    /** 위 띠 최대 칩 수(서버 `pinned` 와 같다) */
    static readonly PINNED_MAX = 20;
    /** 칩 · 카드 머리 바탕 — 가격 0(지금)은 보라 → 분홍. 유료 전환 때 가격대 색을 여기서 고른다(미확정) */
    static readonly FREE_GRADIENT = 'linear-gradient(90deg, #8b3dff 0%, #c026d3 55%, #ec4899 100%)';

    /**
     * 화면에 보일 상품명 — 이름 하나만(가격을 덧붙이지 않는다), 수량이 2 이상이면 뒤에 「 x3」.
     * @param {string} name - 상품명.
     * @param {number} qty - 수량.
     * @returns {string} 「상한가」 · 「상한가 x3」.
     */
    static label(name: string, qty: number): string {
        return qty >= 2 ? `${name} x${qty}` : name;
    }

    /**
     * 함께 보낸 한 마디(없으면 빈 글자) — 메시지 `html`·`text` 는 가젯용 「🎁 상품명 x3 한 마디」라 쓰지 않는다.
     * @param {StockChatSticker} sticker - 메시지의 스티커.
     * @returns {string} 한 마디.
     */
    static note(sticker: StockChatSticker): string {
        return (sticker.message ?? '').trim();
    }

    /**
     * 가격 글자 — 0 이면 「무료」, 아니면 「1,000P」.
     * @param {Translate} t - 번역 함수.
     * @param {number} points - 포인트.
     * @returns {string} 가격 글자.
     */
    static price(t: Translate, points: number): string {
        return points > 0 ? t('stock.chatSticker.points', { n: points.toLocaleString('en-US') }) : t('stock.chatSticker.free');
    }

    /**
     * 칩 · 카드 머리 바탕 — 지금은 가격과 상관없이 보라 → 분홍(가격대 색은 유료 전환 때).
     * @param {number} _points - 포인트 합.
     * @returns {string} CSS 바탕.
     */
    static tone(_points: number): string {
        return UtilStockChatSticker.FREE_GRADIENT;
    }

    /**
     * 남은 시간 비율(0~1) — 위 띠 칩 아래 막대.
     * @param {string} pinnedUntil - 머무는 끝 시각.
     * @param {number} now - 지금(ms).
     * @param {number} pinSec - 머무는 시간(초).
     * @returns {number} 남은 비율.
     */
    static remaining(pinnedUntil: string, now: number, pinSec: number): number {
        const until = Date.parse(pinnedUntil);
        if (!Number.isFinite(until) || pinSec <= 0) return 0;
        return Math.min(1, Math.max(0, (until - now) / (pinSec * 1000)));
    }

    /**
     * 아직 머무는가.
     * @param {string} pinnedUntil - 머무는 끝 시각.
     * @param {number} now - 지금(ms).
     * @returns {boolean} 끝 시각 전.
     */
    static pinned(pinnedUntil: string, now: number): boolean {
        const until = Date.parse(pinnedUntil);
        return Number.isFinite(until) && until > now;
    }

    /**
     * 순위 합계 — 기준(`COUNT` 개수 · `POINTS` 포인트)의 값.
     * @param {StockChatStickerRankBasis} basis - 기준.
     * @param {{ count: number; points: number }} row - 순위 줄 · 나.
     * @returns {number} 합계.
     */
    static score(basis: StockChatStickerRankBasis, row: Pick<StockChatStickerRankMember, 'count' | 'points'>): number {
        return basis === 'POINTS' ? row.points : row.count;
    }

    /**
     * 합계 글자 — 개수면 「12개」, 포인트면 「1,000P」.
     * @param {Translate} t - 번역 함수.
     * @param {StockChatStickerRankBasis} basis - 기준.
     * @param {number} value - 합계.
     * @returns {string} 합계 글자.
     */
    static scoreText(t: Translate, basis: StockChatStickerRankBasis, value: number): string {
        const n = value.toLocaleString('en-US');
        return basis === 'POINTS' ? t('stock.chatSticker.points', { n }) : t('stock.chatSticker.count', { n });
    }
}
