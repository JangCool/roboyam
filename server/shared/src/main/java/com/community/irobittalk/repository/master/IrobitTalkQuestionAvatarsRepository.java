package com.community.irobittalk.repository.master;

import com.community.irobittalk.entity.IrobitTalkQuestionAvatarsEntity;
import com.community.zconfiguration.jpa.IrobitRepository;

/**
 * IROBIT 한 줄 토크 질문 글의 아바타 줄({@code irobit_talk_question_avatars}, shared V358) — 키는 글 ID.
 * 가젯·관리자 「지금 걸린 질문」은 질문 글 ID 들로 {@code findAllById} 한 번에 읽는다. 저장은 글 행을 잠근 뒤(같은 글을 동시에 저장해도 넣기가 겹치지 않게) 넣기·고치기·지우기.
 */
public interface IrobitTalkQuestionAvatarsRepository extends IrobitRepository<IrobitTalkQuestionAvatarsEntity, Long> {
}
