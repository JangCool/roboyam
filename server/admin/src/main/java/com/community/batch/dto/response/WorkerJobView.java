package com.community.batch.dto.response;

import java.time.Instant;

/**
 * 상시 작업 한 줄 — {@code GET /api/admin/worker-jobs}(카탈로그 차례). docs/features/batch-workers-contract.md.
 *
 * @param key            작업 키({@code worker_heartbeats.worker_key})
 * @param name           이름(요청 언어)
 * @param description    하는 일(요청 언어)
 * @param warn           끄면 어떻게 되는지 한 줄(요청 언어)
 * @param group          묶음 {@code BUSINESS}(업무) · {@code CONTENT}(콘텐츠) · {@code INFRA}(배치 기반) — 업무·배치 기반은 끌 때 까닭이 필요하다
 * @param intervalSeconds 주기(초) — 이 서버의 실제 설정값(끝나면 이어서 — fixed delay)
 * @param enabled        켜짐(스위치)
 * @param disabledAt     끈 시각(꺼져 있을 때만, 아니면 null)
 * @param disabledBy     끈 운영자 이름(꺼져 있을 때만 — 지워진 운영자면 null)
 * @param disabledReason 끈 까닭(꺼져 있을 때만)
 * @param lastSuccessAt  마지막 성공(워커 기록이 없거나 아직 성공이 없으면 null) — 일이 없으면 30초({@code irobit.batch.heartbeat-idle-seconds})마다만 기록한다
 * @param lastCount      마지막 성공 바퀴에 다룬 건수
 * @param lastErrorAt    마지막 실패 시각(없으면 null)
 * @param lastError      마지막 실패의 가린 오류 한 줄
 * @param nodeId         마지막으로 기록한 서버 번호({@code NODE_ID})
 * @param state          {@code OFF}(꺼짐) &gt; {@code NO_RECORD}(워커 기록 없음) &gt; {@code STALLED}(마지막 성공이 주기의 3배 — 짧으면 기록 간격의 3배 — 넘게 지남) &gt; {@code OK}
 */
public record WorkerJobView(String key, String name, String description, String warn, String group, long intervalSeconds, boolean enabled, Instant disabledAt,
                            String disabledBy, String disabledReason, Instant lastSuccessAt, Long lastCount, Instant lastErrorAt, String lastError, Integer nodeId,
                            String state) {
}
