import { assetUrl } from 'virtual:static-assets/core';
import type { PostPrefixRef } from '~/composables/board/api/usePostApi.types';

/**
 * IROBIT 한 줄 토크의 순수 규칙 — 말머리 공통 키 판정 · 답 한도 · 색 · 로봇 그림 주소(`docs/features/irobit-talk-contract.md`). 상태도 요청도 없다.
 * 질문 = 각 게시판의 운영자 글(공통 말머리 `IROBIT_TALK`), 답 = 그 글의 댓글(100자 — 서버 `CommentWriteRules` 가 같은 키로 검사한다).
 */
export default class UtilIrobitTalk {
    /** 공통 말머리 키(서버 `BoardPrefixEntity.common` — 운영진 전용) */
    static readonly PREFIX_KEY = 'IROBIT_TALK';

    /** 답(댓글) 한도 — 서버 「구현 계약」 「댓글 100자」와 같다(보이는 글자 수) */
    static readonly ANSWER_MAX = 100;

    /** 질문 제안 한도 — 서버 `POST /api/irobit-talk/suggestions` 의 `body` 1~100자 */
    static readonly SUGGEST_MAX = 100;

    /** 한 줄 토크 색(공지 파랑과 구분) — 바탕·단추. 글자는 다크 모드에서 읽히게 `TEXT_CLASS` 를 쓴다 */
    static readonly COLOR = '#d97706';

    /** 주황 글자 — 라이트는 `#d97706`(amber-600), 다크는 amber-400(어두운 바탕 4.5:1) */
    static readonly TEXT_CLASS = 'text-amber-600 dark:text-amber-400';

    /** 사이트 로고 로봇(로고 SVG 의 `symbol` 보기) — 가젯 머리 · 게시판 고정 줄 · 질문 글 아바타 */
    static readonly ROBOT_URL = assetUrl('/brand/irobit-logo-ko-light.svg#symbol');
    /** 같은 로봇의 어두운 바탕용(다크 모드 — 짙은 남색 몸통이 어두운 바탕에 묻힌다) */
    static readonly ROBOT_DARK_URL = assetUrl('/brand/irobit-logo-ko-dark.svg#symbol');

    /** 같은 게시판 「이 이야기 더 하는 곳」 최근 글 수 */
    static readonly MORE_POSTS = 3;

    /**
     * 한 줄 토크 질문 글의 말머리인가 — 공통 키가 `IROBIT_TALK`
     * @param {Pick<PostPrefixRef, 'commonKey'> | null | undefined} prefix - 글·목록 줄의 말머리.
     * @returns {boolean} 질문 글이면 true.
     */
    static isTalk(prefix: Pick<PostPrefixRef, 'commonKey'> | null | undefined): boolean {
        return prefix?.commonKey === UtilIrobitTalk.PREFIX_KEY;
    }

    /**
     * 보이는 글자 수(이모지·한글 한 글자 = 1) — 「0 / 100」 표시와 넘침 판정
     * @param {string} value - 입력 글자.
     * @returns {number} 글자 수.
     */
    static length(value: string): number {
        return Array.from(value).length;
    }

    /**
     * 보낼 수 있는 답·제안인가 — 앞뒤 공백을 뺀 1~`max` 자
     * @param {string} value - 입력 글자.
     * @param {number} max - 한도.
     * @returns {boolean} 보낼 수 있으면 true.
     */
    static sendable(value: string, max: number): boolean {
        const n = UtilIrobitTalk.length(value.trim());
        return n >= 1 && n <= max;
    }
}
