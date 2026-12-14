package com.community.stock.service;

import com.community.stock.dto.response.StockChatSummaryView;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import com.community.stock.repository.master.StockChatStore;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/**
 * 모바일 하단 「채팅」 탭 요약({@code GET /api/stock/chat/summary}, stock-page-contract 「모바일 하단 채팅 탭 요약」) — 비회원 포함 모든 모바일 화면이 30~60초마다 부르므로
 * DB 는 서버마다 {@link StockChatRules#SUMMARY_TTL} 에 한 번만 읽는다(질의 2개: 접속 수 · 가리지 않은 최근 메시지 ID {@value StockChatRules#SUMMARY_NEW_MAX}개).
 * 새 메시지 수는 그 ID 목록으로 메모리에서 센다. 주식 화면의 다른 짧은 메모리 값({@code StockBoardService} · {@code StockCorpDirectory})과 같은 틀이다.
 *
 * <ul>
 *   <li>접속 수 = {@link StockChatService#online()} — SSE {@code online} 이벤트와 같은 셈(사람 수 · 채팅 창을 보고 있는 사람만 · 최근 60초, 서버 여러 대는 DB 한 표).</li>
 *   <li>가린 메시지는 마지막 ID 에도 새 메시지 수에도 넣지 않는다(내용이 없는 자리일 뿐이다).</li>
 *   <li>다시 읽다 실패하면 이전 값을 다음 {@code SUMMARY_TTL} 동안 쓴다(처음부터 못 읽었으면 오류 그대로).</li>
 * </ul>
 */
@Service
public class StockChatSummary {

    private static final Logger log = LoggerFactory.getLogger(StockChatSummary.class);

    private final StockChatService chat;
    private final StockChatStore store;
    private final Clock clock;
    private volatile Snapshot snapshot;

    /** @param ids 가리지 않은 최근 메시지 ID — 새것부터 */
    record Snapshot(Instant loadedAt, int online, List<Long> ids) {
    }

    public StockChatSummary(StockChatService chat, StockChatStore store, ObjectProvider<Clock> clocks) {
        this.chat = chat;
        this.store = store;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    /** @param after 이 브라우저가 마지막으로 본 메시지 ID(선택 — 꼴이 틀리면 없는 것으로, 이 조회는 늘 200) */
    public StockChatSummaryView summary(String after) {
        Snapshot s = current();
        Long base = parseId(after);
        Long last = s.ids().isEmpty() ? null : s.ids().getFirst();
        return new StockChatSummaryView(s.online(), last == null ? null : Long.toString(last), base == null ? null : newCount(s.ids(), base),
                last == null ? null : SnowflakeIdGenerator.instantOf(last));
    }

    private Snapshot current() {
        Instant now = clock.instant();
        Snapshot s = snapshot;
        if (fresh(s, now)) {
            return s;
        }
        synchronized (this) {
            s = snapshot;
            if (fresh(s, now)) {
                return s;
            }
            try {
                s = new Snapshot(now, chat.online(), List.copyOf(store.visibleLatestIds(StockChatRules.SUMMARY_NEW_MAX)));
            } catch (RuntimeException e) {
                if (s == null) {
                    throw e;
                }
                log.warn("주식 채팅 요약을 다시 읽지 못했다(이전 값을 쓴다) 사유={}", e.getClass().getSimpleName());
                s = new Snapshot(now, s.online(), s.ids());
            }
            snapshot = s;
            return s;
        }
    }

    private static boolean fresh(Snapshot s, Instant now) {
        return s != null && s.loadedAt().plus(StockChatRules.SUMMARY_TTL).isAfter(now);
    }

    /**
     * {@code after} 뒤의 메시지 수 — 목록(새것부터)에 있으면 그 앞 줄 수(화면 목록과 같은 차례), 없으면(가려짐 · 정리됨 · 목록보다 오래됨) ID 가 더 큰 줄 수
     * (Snowflake ID 는 시각 차례). 목록이 꽉 찼고 모두 더 새것이면 목록 크기({@value StockChatRules#SUMMARY_NEW_MAX} = 그 이상).
     */
    static int newCount(List<Long> idsNewestFirst, long after) {
        int at = idsNewestFirst.indexOf(after);
        if (at >= 0) {
            return at;
        }
        int n = 0;
        for (long id : idsNewestFirst) {
            if (id > after) {
                n++;
            }
        }
        return n;
    }

    private static Long parseId(String raw) {
        if (raw == null || !raw.strip().matches("\\d{1,19}")) {
            return null;
        }
        try {
            return Long.parseLong(raw.strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
