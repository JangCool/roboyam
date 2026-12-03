package com.community.hotdeal.service;

import com.community.aimember.entity.AiModelEntity;
import com.community.aimember.entity.AiProvider;
import com.community.aimember.entity.AiProviderKeyStatus;
import com.community.aimember.llm.AiLlmClient;
import com.community.aimember.llm.AiLlmException;
import com.community.aimember.llm.AiLlmRequest;
import com.community.aimember.llm.AiLlmResult;
import com.community.aimember.repository.master.AiModelRepository;
import com.community.aimember.service.AiProviderKeys;
import java.text.NumberFormat;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 주소로 핫딜 쓰기의 AI 소개 초안(hotdeal-url-draft-contract 「권한·정책」 AI) — AI 회원에 넣어 둔 제공사 키({@link AiProviderKeys})와 모델 목록의 <b>기본 모델</b>
 * ({@code ai_models.is_default}, 켜진 것)을 같이 쓰고 호출은 같은 클라이언트({@link AiLlmClient})다.
 *
 * <ul>
 *   <li><b>제공사 고르기</b>: OPENAI → GOOGLE → ANTHROPIC 차례로 키가 있고(풀 수 있고) 쉬는 중이 아니며 켜진 기본 모델이 있는 첫 제공사. 없으면 소개 없음.</li>
 *   <li><b>문장</b>: 2~3문장 평문. 「역대 최저가」·「최저가」 같은 단정은 쓰지 않게 지시하고, 그래도 들어간 문장은 뺀다(확인된 것만 운영자가 직접 쓴다). 가격·몰 이름 밖의 사실을 지어내지 않게 지시.</li>
 *   <li><b>실패</b>: 키 오류·결제 부족이면 AI 회원과 같이 그 제공사를 쉬게 한다({@link AiProviderKeys#pause}). 어떤 실패든 빈 값 — 초안은 검수 대기(소개 빈칸)로 간다.</li>
 *   <li>AI 회원의 전체 정지·하루 호출 상한은 AI 회원 실행기의 것이라 보지 않는다. 키·프롬프트·응답은 로그에 싣지 않는다.</li>
 * </ul>
 */
@Component
public class HotdealDraftIntroWriter {

    private static final Logger log = LoggerFactory.getLogger(HotdealDraftIntroWriter.class);

    static final int MAX_TOKENS = 600;
    static final int BODY_MAX = 600;
    private static final List<AiProvider> ORDER = List.of(AiProvider.OPENAI, AiProvider.GOOGLE, AiProvider.ANTHROPIC);
    /** 단정 금지 낱말 — 이 낱말이 든 문장은 뺀다 */
    private static final List<String> BANNED = List.of("최저가", "최저 가격", "역대급 가격", "가장 싸", "제일 싸");
    private static final Pattern SENTENCE_END = Pattern.compile("(?<=[.!?。])\\s+");

    static final String SYSTEM = """
            너는 한국 온라인 커뮤니티 핫딜 게시판의 소개 글을 쓰는 편집자다.
            규칙:
            - 한국어 존댓말(~요체)로 2~3문장만 쓴다. 제목·머리말·목록·이모지·해시태그·링크는 쓰지 않는다.
            - 주어진 상품 이름·쇼핑몰·가격 정보만 쓴다. 성능·후기·재고·할인율 같은 주어지지 않은 사실을 지어내지 않는다.
            - "최저가", "역대 최저가", "가장 싸다" 같은 단정은 절대 쓰지 않는다.
            - 가격은 바뀔 수 있으니 구매 전에 상품 페이지에서 확인하라는 뜻을 한 번 넣는다.
            - 소개 글만 출력한다.""";

    private final AiProviderKeys keys;
    private final AiModelRepository models;
    private final AiLlmClient llm;

    public HotdealDraftIntroWriter(AiProviderKeys keys, AiModelRepository models, AiLlmClient llm) {
        this.keys = keys;
        this.models = models;
        this.llm = llm;
    }

    /** 소개를 쓸 상품 값(빈 값은 null) */
    public record Facts(String title, String storeName, Long dealPrice, Long normalPrice, Long shippingFee, String couponNote) {
    }

    /** @return 소개(2~3문장), 쓸 수 없으면 빈 값 */
    public Optional<String> write(Facts facts, Instant now) {
        Set<AiProvider> usable = keys.usable();
        Map<AiProvider, AiProviderKeyStatus> paused = keys.paused();
        for (AiProvider provider : ORDER) {
            if (!usable.contains(provider) || paused.containsKey(provider)) {
                continue;
            }
            Optional<AiModelEntity> model = models.findFirstByProviderAndDefaultModelTrue(provider).filter(AiModelEntity::isEnabled);
            if (model.isEmpty()) {
                continue;
            }
            Optional<AiProviderKeys.LoadedKey> key = keys.load(provider);
            if (key.isEmpty()) {
                continue;
            }
            return call(provider, model.get().getModelId(), key.get(), facts, now);
        }
        log.info("주소로 핫딜 쓰기 — 쓸 수 있는 AI 제공사·기본 모델이 없어 소개를 비운다");
        return Optional.empty();
    }

    private Optional<String> call(AiProvider provider, String model, AiProviderKeys.LoadedKey key, Facts facts, Instant now) {
        try {
            AiLlmResult result = llm.generate(new AiLlmRequest(provider, model, SYSTEM, user(facts), MAX_TOKENS), key.value());
            String body = clean(result.text());
            log.info("주소로 핫딜 쓰기 — AI 소개 provider={} model={} in={} out={} 빈값={}", provider, model, result.inputTokens(), result.outputTokens(), body == null);
            return Optional.ofNullable(body);
        } catch (AiLlmException e) {
            log.info("주소로 핫딜 쓰기 — AI 소개 실패 provider={} model={} 까닭={}", provider, model, e.reason());
            if (e.pausesProvider()) {
                keys.pause(provider, e.reason(), e.detail(), key.keyUpdatedAt(), now);
            }
            return Optional.empty();
        }
    }

    static String user(Facts f) {
        StringBuilder s = new StringBuilder("아래 핫딜의 소개 글을 써 줘.\n");
        s.append("상품: ").append(f.title() == null || f.title().isBlank() ? "(모름)" : f.title()).append('\n');
        s.append("쇼핑몰: ").append(f.storeName() == null || f.storeName().isBlank() ? "(모름)" : f.storeName()).append('\n');
        if (f.dealPrice() != null) {
            s.append("딜가(쿠폰 적용 뒤 결제가, 배송비 제외): ").append(won(f.dealPrice())).append('\n');
        }
        if (f.normalPrice() != null) {
            s.append("정상가: ").append(won(f.normalPrice())).append('\n');
        }
        if (f.shippingFee() != null) {
            s.append("배송비: ").append(f.shippingFee() == 0 ? "무료" : won(f.shippingFee())).append('\n');
        }
        if (f.couponNote() != null && !f.couponNote().isBlank()) {
            s.append("쿠폰·조건: ").append(f.couponNote()).append('\n');
        }
        return s.toString();
    }

    /** 단정 낱말이 든 문장을 빼고 앞뒤를 정리한다 — 남는 게 없으면 null */
    static String clean(String text) {
        if (text == null) {
            return null;
        }
        String t = text.replace("\r\n", "\n").replace('\r', '\n').strip();
        List<String> kept = new ArrayList<>();
        for (String paragraph : t.split("\n")) {
            List<String> sentences = new ArrayList<>();
            for (String sentence : SENTENCE_END.split(paragraph.strip())) {
                String s = sentence.strip();
                if (!s.isEmpty() && BANNED.stream().noneMatch(s::contains)) {
                    sentences.add(s);
                }
            }
            if (!sentences.isEmpty()) {
                kept.add(String.join(" ", sentences));
            }
        }
        String out = String.join("\n", kept).strip();
        if (out.isEmpty()) {
            return null;
        }
        return out.length() > BODY_MAX ? out.substring(0, BODY_MAX).strip() : out;
    }

    private static String won(long n) {
        return NumberFormat.getIntegerInstance(Locale.KOREA).format(n) + "원";
    }
}
