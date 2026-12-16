import type { Translate } from '#layers/i18n/utils/util-i18n';
import type { StockBoardGroup, StockChatHiddenBy, StockChatStock, StockPeriod, StockQuote, StockSeriesPoint } from '~/composables/stock/api/useStockApi.types';
import UtilStock from '~/utils/util-stock';

/** 주식 페이지의 계산이 낀 문구(묶음 머리 · 줄 보조 글 · 차트 출처 · 차트 요약 · 공포·탐욕 단계 · 채팅 종목 칩) — 규칙은 `UtilStock`(stock-page-contract) */
export default class UtilStockMessages {
    /**
     * 묶음 머리 오른쪽 — 실시간 · `12.04 종가` · `12.04 고시` · 일 단위
     * @param {Translate} t - 번역 함수.
     * @param {StockBoardGroup} group - 묶음.
     * @returns {string} 글자.
     */
    static groupNote(t: Translate, group: StockBoardGroup): string {
        const date = UtilStock.monthDay(group.asOf);
        if (group.session) return t(`stock.session.${group.session}`);
        if (group.kind === 'LIVE') return t('stock.live');
        if (group.kind === 'FX') return t('stock.fxAt', { date });
        if (group.kind === 'RATE') return t('stock.daily');
        return t('stock.closeAt', { date });
    }

    /**
     * 줄 보조 글 — 국내 추정가 `해외 추정 · 하이퍼리퀴드` · 미국 추정가 `NVDA · …` · 코인 `하이퍼리퀴드 · 달러가 × ECB 환율` (그 밖의 종류는 지금 서버가 보내지 않는다 — 키 없는 공개 API 만)
     * @param {Translate} t - 번역 함수.
     * @param {StockQuote} quote - 항목.
     * @param {StockBoardGroup} group - 그 묶음.
     * @returns {string} 글자.
     */
    static quoteSub(t: Translate, quote: StockQuote, group: StockBoardGroup): string {
        const date = UtilStock.monthDay(group.asOf);
        const source = t(`stock.source.${quote.source}`);
        if (quote.estimate && quote.market === 'US') return quote.type === 'STOCK' ? `${quote.code ?? ''} · ${t('stock.estimateSubUs')}` : t('stock.estimateSubUs');
        if (quote.estimate) return t('stock.estimateSubSrc', { source });
        if (quote.type === 'STOCK') return `${quote.code ?? ''} · ${t('stock.closeAt', { date })}`;
        if (quote.type === 'INDEX') return t('stock.closeAt', { date });
        if (quote.type === 'FX') return t('stock.fxSub');
        if (quote.type === 'COIN') return t('stock.coinSub');
        return `${source} · ${t(`stock.unit.${quote.unit}`)}`;
    }

    /**
     * 기간 이름 — 일봉 · 주봉 · 월봉
     * @param {Translate} t - 번역 함수.
     * @param {StockPeriod} period - 기간.
     * @returns {string} 글자.
     */
    static periodName(t: Translate, period: StockPeriod): string {
        return t(`stock.periodName.${period}`);
    }

    /**
     * 차트 출처 한 줄 — 해외 추정가 「국내 거래소 체결가 아님 · 시초가 오차」, 코인 「실시간 체결 기준」, 종가 「최근 종가까지」, 환율 「수출입은행 고시 기준」, 금리·유가 「출처 이름」
     * @param {Translate} t - 번역 함수.
     * @param {StockQuote} quote - 항목.
     * @param {StockBoardGroup} group - 그 묶음.
     * @param {StockPeriod} period - 차트 기간.
     * @returns {string} 글자.
     */
    static sourceLine(t: Translate, quote: StockQuote, group: StockBoardGroup, period: StockPeriod): string {
        const name = UtilStockMessages.periodName(t, period);
        if (quote.estimate && quote.market === 'US') return t('stock.srcEstimateUs', { source: t(`stock.source.${quote.source}`) });
        if (quote.estimate) {
            return group.estimateErrorPct == null ? t('stock.srcEstimateBare') : t('stock.srcEstimate', { error: group.estimateErrorPct.toFixed(1) });
        }
        if (quote.type === 'COIN') return t('stock.srcCoin', { period: name });
        if (group.kind === 'LIVE') return t('stock.srcLive', { period: name, source: t(`stock.source.${quote.source}`) });
        if (group.kind === 'FX') return t('stock.srcFx', { period: name });
        if (group.kind === 'RATE') return t('stock.srcRate', { period: name, source: t(`stock.source.${quote.source}`) });
        return t('stock.srcClose', { period: name });
    }

    /**
     * 차트 요약(화면 읽기 프로그램 — 차트 상자의 이름)
     * @param {Translate} t - 번역 함수.
     * @param {string} name - 항목 이름.
     * @param {StockQuote} quote - 항목(소수 자리).
     * @param {StockPeriod} period - 기간.
     * @param {StockSeriesPoint[]} points - 봉(OHLC).
     * @returns {string} 글자.
     */
    static chartSummary(t: Translate, name: string, quote: StockQuote, period: StockPeriod, points: StockSeriesPoint[]): string {
        const fmt = (v: number) => UtilStock.value(v, quote.decimals);
        return t('stock.chartSummary', {
            name,
            period: UtilStockMessages.periodName(t, period),
            from: points[0]?.t ?? '',
            to: points[points.length - 1]?.t ?? '',
            high: fmt(Math.max(...points.map((p) => p.h))),
            low: fmt(Math.min(...points.map((p) => p.l))),
            last: fmt(points[points.length - 1]?.c ?? 0),
        });
    }

    /**
     * 공포·탐욕 단계 이름 — 극단적 공포 · 공포 · 중립 · 탐욕 · 극단적 탐욕
     * @param {Translate} t - 번역 함수.
     * @param {number} value - 0~100.
     * @returns {string} 글자.
     */
    static fearGreedLabel(t: Translate, value: number): string {
        return t(`stock.fearGreedLevel.${UtilStock.fearGreedLevel(value)}`);
    }

    /**
     * 채팅 종목 칩 — `SK하이닉스 추정 +2.6%` · `코스피 -5.0%`
     * @param {Translate} t - 번역 함수.
     * @param {StockChatStock} stock - 종목 태그.
     * @param {string} name - 보이는 이름(언어에 맞춘 것).
     * @returns {string} 글자.
     */
    static chatStock(t: Translate, stock: StockChatStock, name: string): string {
        const pct = UtilStock.pct(stock.changePct, 1);
        return stock.estimate ? `${name} ${t('stock.chatEstimate')} ${pct}` : `${name} ${pct}`;
    }

    /**
     * 채팅 인용 카드 `INDEX`(연합뉴스 지수 기사)의 종류 이름 — 코스피 개장 · 코스피 마감 · 코스닥 개장 · 코스닥 마감 · 뉴욕증시. 모르는 ref 는 null(생략)
     * @param {Translate} t - 번역 함수.
     * @param {string} ref - 카드 ref(`KOSPI_OPEN` 등).
     * @returns {string | null} 글자, 모르는 ref 면 null.
     */
    static chatQuoteIndexKind(t: Translate, ref: string): string | null {
        return (UtilStockMessages.QUOTE_INDEX_REFS as readonly string[]).includes(ref) ? t(`stock.chatQuoteIndexKind.${ref}`) : null;
    }

    /** `INDEX` 인용 카드가 아는 ref — 번역 키 `stock.chatQuoteIndexKind.*` 와 같은 목록 */
    private static readonly QUOTE_INDEX_REFS = ['KOSPI_OPEN', 'KOSPI_CLOSE', 'KOSDAQ_OPEN', 'KOSDAQ_CLOSE', 'NY_CLOSE'] as const;

    /**
     * 채팅 보낸 사람 이름 — 회원은 닉네임, 비회원은 `손님-a1b2`
     * @param {Translate} t - 번역 함수.
     * @param {{ nickname: string; guestCode: string | null }} m - 메시지(보낸 사람 칸).
     * @returns {string} 글자.
     */
    static chatName(t: Translate, m: { nickname: string; guestCode: string | null }): string {
        return m.guestCode ? t('stock.chatGuestName', { code: m.guestCode }) : m.nickname;
    }

    /**
     * 가린 채팅 줄 문구 — 쓴 사람이 지웠으면(`AUTHOR`) 「삭제된 메시지」, 그 밖(`STAFF` · 칸 없음)은 「운영자가 가린 메시지」(stock-page-contract 「채팅 메시지 삭제」)
     * @param {Translate} t - 번역 함수.
     * @param {{ hiddenBy?: StockChatHiddenBy | null }} m - 가린 메시지.
     * @returns {string} 글자.
     */
    static chatHidden(t: Translate, m: { hiddenBy?: StockChatHiddenBy | null }): string {
        return m.hiddenBy === 'AUTHOR' ? t('stock.chatDeleted') : t('stock.chatHidden');
    }

    /**
     * 채팅 이미지 한도 안내 — `5분에 2번까지 올릴 수 있어요 · 3분 12초 뒤에 다시`
     * @param {Translate} t - 번역 함수.
     * @param {number} windowMinutes - 한도 시간(분).
     * @param {number} count - 한도 횟수.
     * @param {number} waitMs - 남은 시간(ms).
     * @returns {string} 글자.
     */
    static chatImageLimit(t: Translate, windowMinutes: number, count: number, waitMs: number): string {
        const total = Math.max(1, Math.ceil(waitMs / 1000));
        const min = Math.floor(total / 60);
        const sec = total % 60;
        const wait = min > 0 ? t('stock.chatWaitMinSec', { min, sec }) : t('stock.chatWaitSec', { sec });
        return t('stock.chatImageLimit', { minutes: windowMinutes, count, wait });
    }
}
