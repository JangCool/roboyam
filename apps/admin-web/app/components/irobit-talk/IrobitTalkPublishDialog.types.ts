import type { IrobitTalkTopic } from '~/composables/content/api/useIrobitTalkApi.types';

/** 올리기 창(`IrobitTalkPublishDialog`)이 넘기는 값 — 후보를 고쳐 올릴 때 `topic` 은 후보의 주제(없을 수 있다) */
export interface IrobitTalkPublishInput {
    topic: IrobitTalkTopic | null;
    boardId: string;
    body: string;
}
