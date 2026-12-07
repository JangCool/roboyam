package com.community.stock.service;

import com.community.stock.repository.master.StockDisclosureStore;
import com.community.zconfiguration.crypto.SecretEncryptor;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * DART 인증키 풀기 — 관리자 화면에서 넣은 키는 {@link SecretEncryptor}({@code IROBIT_CRYPTO_KEY}) 암호문으로 {@code stock_settings.dart_key_cipher} 에 있다
 * (택배 조회 키 {@code ParcelTrackingSettingsService#apiKey} 와 같은 방식). 공시 배치가 바퀴마다 부른다.
 * 키가 없거나 풀 수 없으면(암호화 키가 없거나 바뀜) 비어 있다 — 로그는 상태가 바뀔 때 한 번만(10분마다 같은 경고가 쌓이지 않게). 푼 값은 응답·로그에 싣지 않는다.
 */
@Service
public class StockDartKeys {

    private static final Logger log = LoggerFactory.getLogger(StockDartKeys.class);

    enum State { OK, MISSING, NO_CRYPTO, UNREADABLE }

    private final StockDisclosureStore store;
    private final SecretEncryptor encryptor;
    private final AtomicReference<State> last = new AtomicReference<>();

    public StockDartKeys(StockDisclosureStore store, SecretEncryptor encryptor) {
        this.store = store;
        this.encryptor = encryptor;
    }

    /** 지금 쓸 키(풀어서) */
    public Optional<String> key() {
        String cipher = store.dartKeyCipher();
        if (cipher == null) {
            note(State.MISSING);
            return Optional.empty();
        }
        if (!encryptor.isConfigured()) {
            note(State.NO_CRYPTO);
            return Optional.empty();
        }
        try {
            String value = encryptor.decrypt(cipher);
            if (value == null || value.isBlank()) {
                note(State.UNREADABLE);
                return Optional.empty();
            }
            note(State.OK);
            return Optional.of(value);
        } catch (IllegalArgumentException e) {
            note(State.UNREADABLE); // 값·암호문은 싣지 않는다
            return Optional.empty();
        }
    }

    private void note(State state) {
        if (last.getAndSet(state) == state) {
            return;
        }
        switch (state) {
            case MISSING -> log.info("DART 인증키가 없어 공시 소식을 받지 않는다(관리자 화면 「주식 설정」에서 넣는다) — 공개 화면의 공시 카드는 숨는다");
            case NO_CRYPTO -> log.error("DART 인증키를 풀 수 없다 — 암호화 키(IROBIT_CRYPTO_KEY)가 없다. 공시 수집을 쉰다");
            case UNREADABLE -> log.error("DART 인증키를 풀지 못했다 — 암호화 키가 바뀌었는지 확인하고 키를 다시 넣는다. 공시 수집을 쉰다");
            case OK -> log.info("DART 인증키로 공시 소식을 받는다");
        }
    }
}
