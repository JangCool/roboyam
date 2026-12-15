package com.community.stock.service;

import com.community.media.service.ImageStorage;

/**
 * 채팅 스티커 그림 값 → 주소(stock-chat-sticker-contract). 상품 · 메시지 스냅숏의 그림 값은 화면 정적 경로(「/」로 시작 — 처음 상품의 불장콘 · 동전, 공개 · 관리자 화면 둘 다
 * {@code public/} 에 같은 파일이 있다) 또는 관리자가 올린 그림의 저장소 키다. 키는 읽을 때 저장소가 주소를 만든다(DB 에는 키만 — 백엔드 공통 규칙).
 */
public final class StockStickerImages {

    /** 관리자가 올린 스티커 그림의 저장소 키 머리 */
    public static final String KEY_PREFIX = "chat-sticker/";

    private StockStickerImages() {
    }

    /** 그림 값 → 화면이 쓸 주소(값이 없으면 null) */
    public static String url(String imagePath, ImageStorage storage) {
        if (imagePath == null || imagePath.isBlank()) {
            return null;
        }
        if (imagePath.startsWith("/") || imagePath.startsWith("http://") || imagePath.startsWith("https://")) {
            return imagePath;
        }
        return storage.publicUrl(imagePath);
    }
}
