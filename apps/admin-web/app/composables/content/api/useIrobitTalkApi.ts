import type {
    IrobitTalkAiDraftRequest,
    IrobitTalkAvatarGroups,
    IrobitTalkAvatarOption,
    IrobitTalkCandidate,
    IrobitTalkCandidatePage,
    IrobitTalkCandidateQuery,
    IrobitTalkCurrent,
    IrobitTalkDirectPublishRequest,
    IrobitTalkHistoryPage,
    IrobitTalkPublishRequest,
    IrobitTalkPublishResult,
} from '~/composables/content/api/useIrobitTalkApi.types';

/**
 * IROBIT 한 줄 토크 관리 API — 서버 주소(`/api/admin/irobit-talk…`)가 있는 **유일한 곳**이다. 상태는 없다.
 * 계약: `docs/features/irobit-talk-contract.md` 「구현 계약」 › 관리자. 조회 `irobit-talk.read`, 올리기·숨기기·AI 초안 `irobit-talk.manage`.
 *   - `GET /current` → 지금 홈에 걸린 질문(주제·게시판마다) · `GET /candidates?source=ALL|AI|MEMBER&topic=&status=PENDING|HIDDEN&page=` → `{ items, total, counts }`
 *   - `POST /candidates/{id}/publish { body, boardId }` → `{ postId }`(운영자 회원 계정 이름으로 IROBIT_TALK 말머리 글) · 연결 계정 없음·말머리 없음 400
 *   - `POST /publish { topic, boardId, body }` → `{ postId }`(후보 없이) · `POST /candidates/{id}/hide` · `/unhide`
 *   - `POST /ai-drafts { topic, boardId, days, sourceCount, count }` → 만든 후보들(PENDING) · 키·모델 없음·성인·익명 게시판 400
 *   - `GET /history?page=` → `{ items, total }`
 *   - `PUT /questions/{postId}/avatars { groups: string[][] }` → `{ groups }` — 질문의 「아바타 줄」(묶음 1~4 · 묶음마다 1~3 · 합쳐 6 이하, 카탈로그 ID 만, `[]` 은 지움) · `irobit-talk.manage`
 * 서버가 아직 없다 — 계약의 모양 그대로 부른다(목업 없음, 지금은 404·오류 화면이 보인다).
 */
const BASE = '/api/admin/irobit-talk';
const PATH = {
    current: `${BASE}/current`,
    candidates: `${BASE}/candidates`,
    publish: `${BASE}/publish`,
    aiDrafts: `${BASE}/ai-drafts`,
    history: `${BASE}/history`,
    candidatePublish: (id: string) => `${BASE}/candidates/${encodeURIComponent(id)}/publish`,
    candidateHide: (id: string) => `${BASE}/candidates/${encodeURIComponent(id)}/hide`,
    candidateUnhide: (id: string) => `${BASE}/candidates/${encodeURIComponent(id)}/unhide`,
    questionAvatars: (postId: string) => `${BASE}/questions/${encodeURIComponent(postId)}/avatars`,
    avatarOptions: `${BASE}/avatar-options`,
};

export function useIrobitTalkApi() {
    const auth = useAdminAuthApi();
    const client = useApiClient({ refreshCsrf: () => auth.me() });

    return {
        /** 지금 홈에 걸린 질문 — 가젯 config 의 주제 차례 */
        current: (): Promise<IrobitTalkCurrent[]> => client.get<IrobitTalkCurrent[]>(PATH.current),

        /** 질문 후보함 */
        candidates: (query: IrobitTalkCandidateQuery): Promise<IrobitTalkCandidatePage> =>
            client.get<IrobitTalkCandidatePage>(PATH.candidates, {
                query: { source: query.source, status: query.status, page: query.page, ...(query.topic ? { topic: query.topic } : {}) },
            }),

        /** 후보를 (고쳐서) 올리기 */
        publishCandidate: (id: string, body: IrobitTalkPublishRequest): Promise<IrobitTalkPublishResult> => client.post<IrobitTalkPublishResult>(PATH.candidatePublish(id), body),

        /** 후보 없이 바로 올리기(질문 직접 쓰기 · 새 질문 올리기) */
        publish: (body: IrobitTalkDirectPublishRequest): Promise<IrobitTalkPublishResult> => client.post<IrobitTalkPublishResult>(PATH.publish, body),

        hide: (id: string): Promise<void> => client.post<void>(PATH.candidateHide(id)),

        unhide: (id: string): Promise<void> => client.post<void>(PATH.candidateUnhide(id)),

        /** AI 초안 만들기 — 만든 후보를 돌려준다(후보함에 PENDING 으로 들어간다, 자동 게시 없음) */
        aiDrafts: (body: IrobitTalkAiDraftRequest): Promise<IrobitTalkCandidate[]> => client.post<IrobitTalkCandidate[]>(PATH.aiDrafts, body),

        /** 지난 질문 */
        history: (page: number): Promise<IrobitTalkHistoryPage> => client.get<IrobitTalkHistoryPage>(PATH.history, { query: { page } }),

        /** 질문의 「아바타 줄」 저장(`groups: []` 이면 지움) — 저장된 묶음을 돌려준다 */
        avatarOptions: (): Promise<IrobitTalkAvatarOption[]> => client.get<IrobitTalkAvatarOption[]>(PATH.avatarOptions),
        saveAvatars: (postId: string, body: IrobitTalkAvatarGroups): Promise<IrobitTalkAvatarGroups> => client.put<IrobitTalkAvatarGroups>(PATH.questionAvatars(postId), body),
    };
}
