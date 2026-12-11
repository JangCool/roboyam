package com.community.stock.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** 접속 수는 사람 수(사용자 2026-12-12 「새로고침할 때마다 늘어난다 — 실제 참여자를 세야지」) — 연결(탭) 수가 아니다 */
class StockChatHubTest {

    private final StockChatHub hub = new StockChatHub(JsonMapper.builder().build());

    @Test
    void 회원은_회원ID_비회원은_브라우저ID로_센다() {
        assertThat(StockChatHub.viewerKey(7L, null)).isEqualTo("m:7");
        assertThat(StockChatHub.viewerKey(7L, "abcdEFGH1234")).isEqualTo("m:7");
        assertThat(StockChatHub.viewerKey(null, "abcdEFGH1234")).isEqualTo("g:abcdEFGH1234");
    }

    @Test
    void 브라우저ID도_없으면_연결마다_다른_사람() {
        String a = StockChatHub.viewerKey(null, null);
        String b = StockChatHub.viewerKey(null, null);
        assertThat(a).startsWith("c:").isNotEqualTo(b);
        assertThat(a.length()).isLessThanOrEqualTo(40);
    }

    @Test
    void 새로고침_탭_여러_개여도_한_사람() {
        // 새로고침: 끊긴 옛 연결이 하트비트에 걸릴 때까지 남은 채 새 연결이 붙는다
        hub.open(7L, null, StockChatHub.viewerKey(7L, null), true, 1);
        hub.open(7L, null, StockChatHub.viewerKey(7L, null), true, 1);
        hub.open(null, "abcdEFGH1234", StockChatHub.viewerKey(null, "abcdEFGH1234"), true, 1);
        hub.open(null, "abcdEFGH1234", StockChatHub.viewerKey(null, "abcdEFGH1234"), true, 1);
        hub.open(null, "zzzzYYYY9999", StockChatHub.viewerKey(null, "zzzzYYYY9999"), true, 1);

        assertThat(hub.size()).isEqualTo(5);
        assertThat(hub.viewerKeys()).containsExactlyInAnyOrder("m:7", "g:abcdEFGH1234", "g:zzzzYYYY9999");
    }

    @Test
    void 나감_알림은_마지막_연결일_때만_그_사람을_뺀다() {
        hub.open(7L, null, "m:7", true, 1);
        hub.open(7L, null, "m:7", true, 1);
        java.util.List<String> connections = hub.connections();

        assertThat(hub.leave("없는-번호")).isEmpty();
        assertThat(hub.leave(connections.get(0))).isEmpty(); // 같은 사람의 탭이 하나 남았다
        assertThat(hub.size()).isEqualTo(1);
        assertThat(hub.leave(connections.get(1))).contains("m:7"); // 마지막 연결
        assertThat(hub.size()).isZero();
        assertThat(hub.viewerKeys()).isEmpty();
    }

    @Test
    void 받기만_하는_연결은_세지_않고_참여로_바뀌면_센다() {
        hub.open(7L, null, "m:7", false, 1); // 가젯 미리 보기
        String preview = hub.connections().get(0);
        assertThat(hub.viewerKeys()).isEmpty();

        assertThat(hub.setActive(preview, true)).contains(new StockChatHub.ActiveChange("m:7", true));
        assertThat(hub.viewerKeys()).containsExactly("m:7");
        assertThat(hub.setActive(preview, true)).isEmpty(); // 이미 참여 중

        hub.open(7L, null, "m:7", true, 1); // 같은 사람의 다른 탭 — 채팅을 보는 중
        assertThat(hub.setActive(preview, false)).isEmpty(); // 다른 탭이 참여 중이라 빼지 않는다
        assertThat(hub.viewerKeys()).containsExactly("m:7");
    }

    @Test
    void 마지막_참여_연결이_가려지면_뺀다() {
        hub.open(null, "abcdEFGH1234", "g:abcdEFGH1234", true, 1);
        String only = hub.connections().get(0);
        assertThat(hub.setActive(only, false)).contains(new StockChatHub.ActiveChange("g:abcdEFGH1234", false));
        assertThat(hub.viewerKeys()).isEmpty();
        assertThat(hub.size()).isEqualTo(1); // 연결은 그대로 — 받기만
    }

    @Test
    void 연결_번호_모양() {
        assertThat(StockChatRules.validConnection(java.util.UUID.randomUUID().toString())).isTrue();
        assertThat(StockChatRules.validConnection("l:../x")).isFalse();
        assertThat(StockChatRules.validConnection(null)).isFalse();
    }
}
