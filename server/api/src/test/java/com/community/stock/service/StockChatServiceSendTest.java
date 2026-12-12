package com.community.stock.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.community.board.dto.BoardActor;
import com.community.board.exception.BoardWriteBlockedException;
import com.community.board.service.BoardActorResolver;
import com.community.board.service.BoardCatalog;
import com.community.captcha.CaptchaVerifier;
import com.community.emoticon.service.EmoticonGuard;
import com.community.permission.entity.MemberPermission;
import com.community.stock.dto.request.StockChatSendRequest;
import com.community.stock.entity.StockSettingsEntity;
import com.community.stock.exception.StockChatForbiddenException;
import com.community.stock.exception.StockChatRateLimitException;
import com.community.stock.exception.StockChatRejectedException;
import com.community.stock.repository.master.StockChatImageRepository;
import com.community.stock.repository.master.StockChatMessageRepository;
import com.community.stock.repository.master.StockChatStore;
import com.community.stock.repository.master.StockSettingsRepository;
import com.community.zconfiguration.crypto.BlindIndex;
import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * 주식 채팅 보내기의 거절 규칙({@link StockChatService#send}) — 비회원 규칙(쓰기 꺼짐 · ID 꼴 · 이미지 · 자동입력 방지) · 글자 수 · 링크 · 금지어 · 보내기 간격.
 * 저장까지 가지 않는 거절 경로만 본다(저장소 · 확인기는 가짜).
 */
class StockChatServiceSendTest {

    private static final Instant NOW = Instant.parse("2026-12-08T03:00:00Z");
    private static final String GUEST = "Ab3dEf7hIj9K";

    private final StockChatStore store = fake(StockChatStore.class);
    private final StockSettingsRepository settingsRepo = fake(StockSettingsRepository.class);
    private final StockSettingsEntity settings = fake(StockSettingsEntity.class);
    private final BoardActorResolver actors = fake(BoardActorResolver.class);
    private final CaptchaVerifier captcha = fake(CaptchaVerifier.class);
    private final BlindIndex index = fake(BlindIndex.class);
    private StockChatService service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        ObjectProvider<Clock> clocks = fake(ObjectProvider.class);
        when(clocks.getIfUnique(any())).thenReturn(Clock.fixed(NOW, ZoneOffset.UTC));
        service = new StockChatService(store, fake(StockChatMessageRepository.class), fake(StockChatImageRepository.class), settingsRepo,
                fake(StockChatStockService.class), fake(StockChatViews.class), fake(StockChatQuotes.class), actors, fake(BoardCatalog.class), fake(EmoticonGuard.class), captcha, index,
                fake(SnowflakeIdGenerator.class), clocks, fake(PlatformTransactionManager.class), fake(StockChatRestrictionService.class));
        when(settingsRepo.findById(StockSettingsEntity.ID)).thenReturn(Optional.of(settings));
        when(settings.isChatGuestWriteEnabled()).thenReturn(true);
        when(settings.getChatBlockedWords()).thenReturn("리딩방");
        when(store.lastAt(any(), any(), any())).thenReturn(Optional.empty());
    }

    private static StockChatSendRequest guest(String html, String imageId, String token) {
        return new StockChatSendRequest(html, null, imageId, GUEST, token);
    }

    private static StockChatSendRequest member(String html) {
        return new StockChatSendRequest(html, null, null, null, null);
    }

    /** Mockito 는 하위 클래스 방식(src/test/resources/mockito-extensions) — 홈 경로에 한글이 있는 PC 에서 inline 방식의 byte-buddy 에이전트 붙이기가 실패한다 */
    private static <T> T fake(Class<T> type) {
        return mock(type);
    }

    private void memberActor(boolean restricted, boolean canComment) {
        Set<String> permissions = canComment ? Set.of(MemberPermission.COMMENT_WRITE.code()) : Set.of();
        BoardActor actor = new BoardActor(7L, "g1", 1, true, restricted, false, permissions, Set.of(), Map.of());
        when(actors.resolve(eq(7L), any())).thenReturn(actor);
    }

    private static String code(Throwable e) {
        return ((CommonException) e).getErrorCode();
    }

    @Test
    void 비회원_쓰기를_끄면_403_CHAT_GUEST_DISABLED() {
        when(settings.isChatGuestWriteEnabled()).thenReturn(false);
        assertThatThrownBy(() -> service.send(null, guest("안녕", null, "tok"), true, "1.2.3.4"))
                .isInstanceOf(StockChatForbiddenException.class)
                .satisfies(e -> assertThat(code(e)).isEqualTo(StockChatForbiddenException.GUEST_DISABLED));
    }

    @Test
    void 비회원_ID_꼴이_아니면_guestId_칸_오류() {
        StockChatSendRequest body = new StockChatSendRequest("안녕", null, null, "short", "tok");
        assertThatThrownBy(() -> service.send(null, body, true, "1.2.3.4"))
                .isInstanceOf(ValidationException.class)
                .satisfies(e -> assertThat(((CommonException) e).getFields()).containsKey("guestId"));
    }

    @Test
    void 비회원은_이미지를_못_붙인다() {
        assertThatThrownBy(() -> service.send(null, guest("안녕", "123", "tok"), true, "1.2.3.4"))
                .satisfies(e -> assertThat(code(e)).isEqualTo(StockChatForbiddenException.IMAGE_MEMBER_ONLY));
    }

    @Test
    void 비회원_통과_기록도_토큰도_없으면_CAPTCHA_REQUIRED() {
        assertThatThrownBy(() -> service.send(null, guest("안녕", null, null), false, "1.2.3.4"))
                .isInstanceOf(StockChatRejectedException.class)
                .satisfies(e -> assertThat(code(e)).isEqualTo(StockChatRejectedException.CAPTCHA_REQUIRED));
    }

    @Test
    void 비회원_간격은_5초_토큰을_쓰기_전에_거절한다() {
        when(store.lastAt(any(), eq(GUEST), any())).thenReturn(Optional.of(NOW.minusSeconds(2)));
        assertThatThrownBy(() -> service.send(null, guest("안녕", null, "tok"), false, "1.2.3.4"))
                .isInstanceOf(StockChatRateLimitException.class)
                .satisfies(e -> {
                    assertThat(code(e)).isEqualTo("CHAT_TOO_FAST");
                    assertThat(((CommonException) e).getRetryAfterSeconds()).isEqualTo(3L);
                });
        verify(captcha, never()).outcome(any(), any());
    }

    @Test
    void 자동입력_방지_거절은_captchaToken_칸_오류() {
        when(captcha.outcome("bad", "1.2.3.4")).thenReturn(CaptchaVerifier.Outcome.REJECTED);
        assertThatThrownBy(() -> service.send(null, guest("안녕", null, "bad"), false, "1.2.3.4"))
                .isInstanceOf(ValidationException.class)
                .satisfies(e -> assertThat(((CommonException) e).getFields()).containsKey("captchaToken"));
    }

    @Test
    void 회원_간격은_3초() {
        memberActor(false, true);
        when(store.lastAt(eq(7L), any(), any())).thenReturn(Optional.of(NOW.minusMillis(1500)));
        assertThatThrownBy(() -> service.send(7L, member("안녕"), false, "1.2.3.4"))
                .isInstanceOf(StockChatRateLimitException.class)
                .satisfies(e -> assertThat(((CommonException) e).getRetryAfterSeconds()).isEqualTo(2L));
    }

    @Test
    void 정지된_회원과_댓글_권한_없는_회원은_403() {
        memberActor(true, true);
        assertThatThrownBy(() -> service.send(7L, member("안녕"), false, null)).isInstanceOf(BoardWriteBlockedException.class);
        memberActor(false, false);
        assertThatThrownBy(() -> service.send(7L, member("안녕"), false, null)).isInstanceOf(BoardWriteBlockedException.class);
    }

    @Test
    void 빈_내용과_200자_넘는_내용은_html_칸_오류() {
        memberActor(false, true);
        assertThatThrownBy(() -> service.send(7L, member("<p> <br> </p>"), false, null))
                .satisfies(e -> assertThat(((CommonException) e).getFields().get("html").key()).isEqualTo("stock.chat.html.required"));
        assertThatThrownBy(() -> service.send(7L, member("가".repeat(201)), false, null))
                .satisfies(e -> assertThat(((CommonException) e).getFields().get("html").key()).isEqualTo("stock.chat.html.tooLong"));
        assertThatThrownBy(() -> service.send(7L, member("<b></b>".repeat(4000)), false, null))
                .satisfies(e -> assertThat(((CommonException) e).getFields().get("html").key()).isEqualTo("stock.chat.html.tooLong"));
    }

    @Test
    void 링크는_CHAT_LINK_금지어는_띄어써도_CHAT_BLOCKED_WORD() {
        memberActor(false, true);
        assertThatThrownBy(() -> service.send(7L, member("여기로 naver.com"), false, null))
                .satisfies(e -> assertThat(code(e)).isEqualTo(StockChatRejectedException.LINK));
        assertThatThrownBy(() -> service.send(7L, member("무료 리 딩 방 모집"), false, null))
                .satisfies(e -> assertThat(code(e)).isEqualTo(StockChatRejectedException.BLOCKED_WORD));
    }
}
