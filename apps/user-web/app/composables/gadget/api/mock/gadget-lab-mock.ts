// MOCK: AI·로봇 연구소 가젯 「AI 답 검증소」(`AI_VERIFY`)의 줄 — 서버 응답 `data` 가 null 인 동안 가젯 컴포넌트가 **개발 서버에서만**(`import.meta.dev`) 이 줄을 그린다(운영 빌드는 빈 안내).
// 「마감 다가오는 일정」(`LAB_SCHEDULE`)은 목업이 아니다 — `/lab/schedule` 와 같은 정적 목록(`~/composables/lab/lab-events.ts`).
// 데이터 API(또는 가젯 `data`)가 정해지면 이 파일과 컴포넌트의 `// MOCK:` 줄을 지운다. 제목 글자는 서버 몫이라 번역 키로 옮기지 않는다.

import type { AiVerifyRow } from '~/composables/gadget/api/useGadgetApi.types';

/**
 * AI 답 검증소 목업
 * @returns {AiVerifyRow[]} 줄.
 */
export function mockAiVerify(): AiVerifyRow[] {
    return [
        { id: 'lab-v1', status: 'CHECKING', title: '서보가 90도에서 계속 떨려요', triedCount: 1, fixedCount: 0 },
        { id: 'lab-v2', status: 'CORRECT', title: 'ROS2 humble 에서 tf 가 안 떠요', triedCount: 4, fixedCount: 0 },
        { id: 'lab-v3', status: 'WRONG', title: '아두이노 핀 번호를 AI가 잘못 알려 줌', triedCount: 3, fixedCount: 2 },
        { id: 'lab-v4', status: 'CHECKING', title: '회의록 정리 AI 3종, 같은 녹음으로 비교', triedCount: 0, fixedCount: 0 },
    ];
}
