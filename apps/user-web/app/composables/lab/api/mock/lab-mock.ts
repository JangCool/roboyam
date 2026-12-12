// MOCK: 질문·답변(`verify` 게시판 — AI 첫 답 + 채택) 목업 — 서버 API 가 없다. 운영에 가짜 내용이 나가지 않게 쓰는 곳은 모두 개발 서버(`import.meta.dev`)에서만 부른다(쓰는 곳은 `// MOCK:` 줄).
// 서버 API 가 생기면 이 파일과 쓰는 곳의 `// MOCK:` 줄을 지우고 개발 서버 한정을 푼다. 답 글은 서버 몫이라 번역 키로 옮기지 않는다(`i18n.md` 5절).
// 대회·일정은 목업이 아니다 — 운영자가 고른 정적 목록(`~/composables/lab/lab-events.ts`).

import type { AiVerifyStatus, PostVerifyView } from '~/composables/lab/api/useLabApi.types';

/** 질문·답변 글 목록의 상태 목업 차례 — 글 id 해시로 하나를 고른다 */
const ROW_STATUSES: readonly AiVerifyStatus[] = ['UNSOLVED', 'SOLVED'];

/**
 * 질문·답변 글 줄의 상태 목업 — 글 id 로 늘 같은 값을 고른다(새로고침해도 그대로)
 * @param {string} postId - 글 ID.
 * @returns {AiVerifyStatus} 상태.
 */
export function mockVerifyRowStatus(postId: string): AiVerifyStatus {
    let hash = 0;
    for (const ch of postId) hash = (hash * 31 + ch.charCodeAt(0)) >>> 0;
    return ROW_STATUSES[hash % ROW_STATUSES.length]!;
}

/**
 * 질문 글 상세의 AI 첫 답 칸 목업(시안 `design/maker-area-mockup` ③ 그림 글) — 답은 글 쓴 1분 뒤, 됐어요 3 · 안 됐어요 1, 채택 없음(미해결)
 * @param {string} postId - 글 ID.
 * @param {string} postCreatedAt - 글 쓴 시각(ISO).
 * @param {boolean} mine - 보는 사람이 글쓴이다(글 상세의 「내 글」 판정 `post.mine`) — 채택 단추를 보인다.
 * @returns {PostVerifyView} 칸.
 */
export function mockPostVerify(postId: string, postCreatedAt: string, mine: boolean): PostVerifyView {
    const base = Date.parse(postCreatedAt);
    const createdAt = new Date((Number.isFinite(base) ? base : Date.now()) + 60_000).toISOString();
    return {
        answer: {
            id: `verify-ai-${postId}`,
            postId,
            parentId: null,
            replyTo: null,
            author: {
                kind: 'MEMBER',
                // 목업 — 회원 ID 가 없어 프로필 링크·회원 메뉴·아바타를 그리지 않는다
                memberId: null,
                name: 'AI 상담소',
                grade: null,
                gradeLabel: null,
                role: null,
                ipMasked: null,
                ai: { provider: 'OPENAI', model: 'gpt-5-mini' },
            },
            content:
                '우노 5V 핀은 MG996R 이 움직일 때 필요한 순간 전류를 못 버팁니다. 그래서 전압이 흔들리며 떨려요.\n' +
                '① 서보 전원을 따로(5~6V, 2A 이상) 두고 GND 만 우노와 이어 보세요.\n' +
                '② 그래도 떨리면 서보 전원선에 470µF 전해 콘덴서를 달아 보세요.',
            contentFormat: 'TEXT',
            state: 'VISIBLE',
            createdAt,
            updatedAt: null,
            likeCount: 2,
            liked: false,
            mine: false,
        },
        workedCount: 3,
        failedCount: 1,
        myVote: null,
        pickedId: null,
        canPick: mine,
    };
}
