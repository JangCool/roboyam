package com.community.linkpreview.service;

import com.community.linkpreview.exception.LinkPreviewTooManyException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * 링크 미리보기 회원 한도 — 1분에 {@value #PER_MINUTE}회(넘으면 {@code 429 LINK_PREVIEW_TOO_MANY} + {@code Retry-After}). 캐시에 든 주소도 센다.
 * 남용 방지용이라 서버 메모리로 센다({@code DealLinkCheckLimiter} 와 같은 방식) — 서버가 여러 대면 대수만큼 늘 수 있다.
 */
@Component
public class LinkPreviewLimiter {

    public static final int PER_MINUTE = 30;
    static final Duration WINDOW = Duration.ofMinutes(1);
    private static final int SWEEP_AT = 10_000;

    private final Map<Long, ArrayDeque<Instant>> windows = new ConcurrentHashMap<>();

    /** 한 번 쓴다 — 한도를 넘으면 429(이번 요청은 세지 않는다) */
    public void acquire(long memberId, Instant now) {
        if (windows.size() > SWEEP_AT) {
            sweep(now);
        }
        ArrayDeque<Instant> times = windows.computeIfAbsent(memberId, k -> new ArrayDeque<>());
        synchronized (times) {
            Instant from = now.minus(WINDOW);
            while (!times.isEmpty() && !times.peekFirst().isAfter(from)) {
                times.pollFirst();
            }
            if (times.size() >= PER_MINUTE) {
                long wait = Math.max(1, Duration.between(now, times.peekFirst().plus(WINDOW)).toMillis() / 1000 + 1);
                throw new LinkPreviewTooManyException(wait);
            }
            times.addLast(now);
        }
    }

    private void sweep(Instant now) {
        Instant from = now.minus(WINDOW);
        windows.entrySet().removeIf(e -> {
            synchronized (e.getValue()) {
                return e.getValue().isEmpty() || !e.getValue().peekLast().isAfter(from);
            }
        });
    }
}
