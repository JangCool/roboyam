// MOCK: AI·로봇 연구소 가젯 「질문·답변」(`AI_VERIFY`)의 줄 — 서버 응답 `data` 가 null 인 동안 가젯 컴포넌트가 **개발 서버에서만**(`import.meta.dev`) 이 줄을 그린다(운영 빌드는 빈 안내).
// 「마감 다가오는 일정」(`LAB_SCHEDULE`)은 목업이 아니다 — `/lab/schedule` 와 같은 정적 목록(`~/composables/lab/lab-events.ts`).
// 데이터 API(또는 가젯 `data`)가 정해지면 이 파일과 컴포넌트의 `// MOCK:` 줄을 지운다. 제목 글자는 서버 몫이라 번역 키로 옮기지 않는다.

import type { AiVerifyRow } from '~/composables/gadget/api/useGadgetApi.types';

/**
 * 질문·답변 목업(시안 `design/maker-area-mockup` ② 글 줄)
 * @returns {AiVerifyRow[]} 줄.
 */
export function mockAiVerify(): AiVerifyRow[] {
    return [
        { id: 'lab-v1', status: 'UNSOLVED', title: '서보가 90도에서 계속 떨려요 (MG996R)', answerCount: 0 },
        { id: 'lab-v2', status: 'UNSOLVED', title: 'ROS2 humble 에서 tf 가 안 떠요', answerCount: 1 },
        { id: 'lab-v3', status: 'SOLVED', title: '라즈베리파이5 카메라 인식 안 됨', answerCount: 3 },
        { id: 'lab-v4', status: 'SOLVED', title: '로컬 LLM 을 라즈베리파이에서 돌릴 수 있나요', answerCount: 2 },
    ];
}
