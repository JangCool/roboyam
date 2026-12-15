package com.community.stock.dto;

import java.time.Instant;
import java.util.List;

/**
 * 채팅 스티커 관리 API 모양(stock-chat-sticker-contract 「관리자」 — {@code /api/admin/stock/stickers}). 가격은 읽기 전용(지금 모두 0 — 유료 전환 때 연다, 요청에서는 받지 않는다).
 */
public final class StockStickerAdminView {

    private StockStickerAdminView() {
    }

    /** 「채팅 스티커」 탭 한 번에 — 상품 표(순서대로, 켠 것 · 끈 것 모두) + 설정 */
    public record Page(List<Sticker> stickers, Settings settings) {
    }

    /**
     * 상품 한 줄.
     *
     * @param id          상품 ID(문자열)
     * @param name        상품명(1~12자)
     * @param imageUrl    그림 주소 — 처음 상품은 화면 정적 경로({@code /emoticons/bulljang/…} · {@code /stickers/point-coin.svg}), 올린 그림은 저장소 주소
     * @param pricePoints 가격(읽기 전용, 지금 0)
     * @param enabled     켜기
     * @param sortOrder   순서(작은 것이 먼저)
     * @param sentCount   보낸 수(수량 합 · 가린 것 포함 — 채팅 보관 30일 안의 기록). 0 보다 크면 「지우기」가 끄기만 한다
     */
    public record Sticker(String id, String name, String imageUrl, int pricePoints, boolean enabled, int sortOrder, long sentCount, Instant createdAt, Instant updatedAt) {
    }

    /** 설정 — 회원마다 보내기 간격(초, 10~600) · 위 띠 머무는 시간(초, 30~3600) */
    public record Settings(int sendIntervalSec, int pinSec) {
    }

    /** 설정 저장 본문 — 둘 다 필요 */
    public record SettingsRequest(Integer sendIntervalSec, Integer pinSec) {
    }

    /**
     * 더하기 · 고치기 본문.
     *
     * @param name        상품명(필수, 앞뒤 공백을 뗀 1~12자, 아무 글자 — 「5,000P」 가능)
     * @param imageFileId 올린 그림 파일 번호({@code POST /images} 의 {@code fileId}) — 더하기는 필수, 고치기에서 null 이면 그림을 그대로 둔다
     * @param enabled     켜기(null 이면 더하기는 켬 · 고치기는 그대로)
     * @param pricePoints 받지만 무시한다(가격 읽기 전용 — 유료 전환 때 연다)
     */
    public record StickerRequest(String name, String imageFileId, Boolean enabled, Integer pricePoints) {
    }

    /** 순서 옮기기 본문 — {@code UP} · {@code DOWN} */
    public record MoveRequest(String direction) {
    }

    /** 지우기 결과 — 보낸 적 없으면 지움({@code deleted} true, {@code sticker} null), 있으면 끄기만({@code deleted} false, 끈 상품) */
    public record DeleteResult(boolean deleted, Sticker sticker) {
    }

    /** 그림 올리기 결과(201) — 더하기 · 고치기의 {@code imageFileId} 로 쓴다. 쓰지 않은 파일은 「올리다 만 파일 정리」가 지운다 */
    public record UploadedImage(String fileId, String url, boolean svg) {
    }
}
