package com.community.stock.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 주식 채팅의 숫자 규칙(stock-page-contract 「3차 실시간 채팅 서버」) — 쪽 크기 · 보내기 간격 · 비회원 ID · 이미지 한도. 시계를 받는 순수 함수라 시험이 시각을 옮긴다.
 * 이미지 한도 계산은 user-web {@code UtilStockChat.imageWaitMs} 와 같다.
 */
public final class StockChatRules {

    /** 첫 조회 · before 한 쪽 */
    public static final int PAGE = 30;
    /** after 한 번에 줄 수 — 넘으면 {@code hasMore} */
    public static final int AFTER_MAX = 50;
    /** after 겹쳐 주기 — Snowflake ID 는 커밋 차례가 아니라 기준 메시지 시각보다 이만큼 앞부터 준다(화면이 ID 로 거른다) */
    public static final Duration AFTER_OVERLAP = Duration.ofSeconds(10);
    /** after 의 「그사이 가려진 ID」 최대 */
    public static final int HIDDEN_MAX = 200;
    /** 종목 태그 칩 — 최근 이 시간 안에 태그된 것 · 최대 수 */
    public static final Duration STOCKS_WINDOW = Duration.ofHours(24);
    public static final int STOCKS_MAX = 20;
    /** 보내기 간격(초) — 회원 · 비회원 */
    public static final int MEMBER_GAP_SECONDS = 3;
    public static final int GUEST_GAP_SECONDS = 5;
    /** 비회원 자동입력 방지 통과 기록을 두는 시간 */
    public static final Duration GUEST_PASS = Duration.ofHours(1);
    /** 본인 메시지를 지울 수 있는 시간(보낸 뒤) — 지나면 403 {@code CHAT_DELETE_EXPIRED}. 운영진은 시간과 상관없다 */
    public static final Duration DELETE_WINDOW = Duration.ofHours(1);
    /** 접속 수 — 최근 이 시간 안에 적힌 서버 줄만 합한다 */
    public static final Duration PRESENCE_WINDOW = Duration.ofSeconds(60);
    /** 요약(모바일 하단 탭) — 새 메시지 수를 셀 최근 메시지 수(이만큼이면 「이만큼 이상」) · 서버 메모리에 두는 시간 */
    public static final int SUMMARY_NEW_MAX = 100;
    public static final Duration SUMMARY_TTL = Duration.ofSeconds(5);
    /** 참여자 목록(「● n명」 누름) — 보일 회원 최대 수 · 서버 메모리에 두는 시간 */
    public static final int ONLINE_MEMBERS_MAX = 50;
    public static final Duration ONLINE_TTL = Duration.ofSeconds(5);
    /** 이미지: 용량 · 각 변 · 총 화소 · 저장할 긴 변 · 올린 뒤 붙일 수 있는 시간 */
    public static final long IMAGE_MAX_BYTES = 5L * 1024 * 1024;
    public static final int IMAGE_MAX_SIDE = 8000;
    public static final long IMAGE_MAX_PIXELS = 25_000_000L;
    public static final int IMAGE_STORE_SIDE = 1600;
    public static final Duration IMAGE_ATTACH_WINDOW = Duration.ofHours(24);

    private static final Pattern GUEST_ID = Pattern.compile("[A-Za-z0-9]{12}");
    /** SSE 연결 번호(UUID 소문자 — {@code StockChatHub#open}) */
    private static final Pattern CONNECTION = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    private StockChatRules() {
    }

    /** 비회원 브라우저 ID 꼴(영숫자 12자)인가 */
    public static boolean validGuestId(String guestId) {
        return guestId != null && GUEST_ID.matcher(guestId).matches();
    }

    /** 나감 알림의 연결 번호 모양 */
    public static boolean validConnection(String connection) {
        return connection != null && CONNECTION.matcher(connection).matches();
    }

    /** 표시 4자 — 브라우저 ID 의 앞 4자 */
    public static String guestCode(String guestId) {
        return guestId.substring(0, 4);
    }

    /**
     * 보내기까지 남은 시간 — 마지막으로 보낸 뒤 {@code gapSeconds} 가 안 지났으면 그 나머지.
     *
     * @param last 마지막 메시지 시각(없으면 null)
     * @return 기다릴 시간(ms). 지금 보낼 수 있으면 0
     */
    public static long sendWaitMillis(Instant last, Instant now, int gapSeconds) {
        if (last == null || gapSeconds <= 0) {
            return 0;
        }
        long elapsed = Duration.between(last, now).toMillis();
        return Math.max(0, gapSeconds * 1000L - elapsed);
    }

    /**
     * 이미지 한도까지 남은 시간 — 한도 시간 안에 이미 {@code count} 번 올렸으면 그중 가장 오래된 것이 빠질 때까지.
     *
     * @param usedAt 올린 시각
     * @return 기다릴 시간(ms). 지금 올릴 수 있으면 0
     */
    public static long imageWaitMillis(List<Instant> usedAt, boolean enabled, int windowMinutes, int count, Instant now) {
        if (!enabled || count <= 0) {
            return 0;
        }
        long windowMs = windowMinutes * 60_000L;
        List<Instant> recent = usedAt.stream().filter(at -> Duration.between(at, now).toMillis() < windowMs).sorted().toList();
        if (recent.size() < count) {
            return 0;
        }
        return Math.max(0, recent.get(recent.size() - count).toEpochMilli() + windowMs - now.toEpochMilli());
    }

    /** 밀리초를 올림한 초(최소 1) */
    public static long ceilSeconds(long millis) {
        return Math.max(1, (millis + 999) / 1000);
    }
}
