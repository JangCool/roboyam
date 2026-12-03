import type { Translate } from '#layers/i18n/utils/util-i18n';
import type { DraftField, DraftProblems, DraftServerFields, UrlLinesCheck } from '~/utils/util-hotdeal-url-draft';
import UtilHotdealUrlDraft from '~/utils/util-hotdeal-url-draft';

/** 서버 칸 오류를 칸 이름과 함께 한 줄로 보일 때의 칸 이름 키 */
const FIELD_LABEL: Partial<Record<DraftField, string>> = {
    title: 'hotdealDraft.field.titleLabel',
    image: 'hotdealDraft.field.imageLabel',
    storeName: 'hotdealDraft.field.storeLabel',
    dealPrice: 'hotdealDraft.field.dealPriceLabel',
    normalPrice: 'hotdealDraft.field.normalPriceLabel',
    shippingFee: 'hotdealDraft.field.shippingLabel',
    endsAt: 'hotdealDraft.field.endsLabel',
    stockState: 'hotdealDraft.field.stockLabel',
    priceBasisKind: 'hotdealDraft.field.priceBasisLabel',
    priceBasis: 'hotdealDraft.field.priceBasisMemoAria',
    couponNote: 'hotdealDraft.field.couponLabel',
    prefixId: 'hotdealDraft.field.prefixLabel',
    body: 'hotdealDraft.field.bodyLabel',
};

/** 주소로 핫딜 쓰기 — 계산이 낀 문구(칸 문제 · 주소 줄 검사 · 서버 칸 오류 한 줄). 상수 문구는 화면이 `t('hotdealDraft.…')` 를 바로 부른다 */
export default class UtilHotdealUrlDraftMessages {
    /** 칸 문제 → 칸 옆 빨간 글 한 줄 */
    static problems(t: Translate, problems: DraftProblems, warnPercent: number): Partial<Record<DraftField, string>> {
        const out: Partial<Record<DraftField, string>> = {};
        for (const [field, problem] of Object.entries(problems) as [DraftField, NonNullable<DraftProblems[DraftField]>][]) {
            if (problem === 'TOO_LONG') out[field] = t('hotdealDraft.problem.TOO_LONG', { max: field === 'storeName' ? UtilHotdealUrlDraft.STORE_NAME_MAX : UtilHotdealUrlDraft.NOTE_MAX });
            else if (problem === 'BASIS_REQUIRED') out[field] = t('hotdealDraft.problem.BASIS_REQUIRED', { n: warnPercent });
            else out[field] = t(`hotdealDraft.problem.${problem}`);
        }
        return out;
    }

    /** 붙여 넣은 주소 줄의 막는 문제(주소가 아닌 줄 · 줄 수 초과) — 없으면 '' */
    static linesError(t: Translate, check: UrlLinesCheck): string {
        if (check.invalidLines.length) return t('hotdealDraft.urlsInvalid', { lines: check.invalidLines.join(', ') });
        if (check.tooMany) return t('hotdealDraft.urlsTooMany', { max: UtilHotdealUrlDraft.LINES_MAX, n: check.urls.length });
        return '';
    }

    /**
     * 만들기 서버 칸 오류(`fields.urls` · `fields."urls[i]"` — i 는 보낸 주소의 차례) → 주소 칸 아래 한 줄. 문구는 서버 그대로, 줄 번호는 붙여 넣은 글자에서 찾아 앞에 붙인다. 없으면 ''
     * @param {Translate} t - 번역 함수.
     * @param {Record<string, string>} fields - 서버 `ApiError.fields`.
     * @param {readonly string[]} sent - 보낸 주소(`urls`).
     * @param {string} text - 지금 주소 칸 글자.
     */
    static createUrlsError(t: Translate, fields: Record<string, string>, sent: readonly string[], text: string): string {
        const out: string[] = [];
        if (fields.urls) out.push(fields.urls);
        for (const [path, message] of Object.entries(fields)) {
            const match = /^urls\[(\d+)\]$/.exec(path);
            if (!match) continue;
            const url = sent[Number(match[1])];
            const line = url ? UtilHotdealUrlDraft.lineOf(text, url) : 0;
            out.push(line > 0 ? t('hotdealDraft.urlsServerLine', { n: line, reason: message }) : message);
        }
        return out.join(' ');
    }

    /** 서버 칸 오류를 「칸 이름: 문구」로 이은 한 줄(서랍 밖 토스트용) — 없으면 '' */
    static serverFieldsLine(t: Translate, split: DraftServerFields): string {
        const parts = (Object.entries(split.fields) as [DraftField, string][]).map(([field, message]) => {
            const label = FIELD_LABEL[field];
            return label ? `${t(label)}: ${message}` : message;
        });
        return [...parts, ...split.loose].join(' · ');
    }
}
