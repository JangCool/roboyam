package com.community.hotdeal.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * 주소로 핫딜 쓰기 응답(admin-web {@code useHotdealUrlDraftApi.types.ts} — 이름·칸이 같다). ID 는 글자, 빈 값은 null.
 */
public final class HotdealUrlDraftView {

    private HotdealUrlDraftView() {
    }

    public record BoardRef(String id, String name, String nameEn) {
    }

    public record Prefix(String id, String name) {
    }

    /** 올릴 수 있는 핫딜 게시판(종류 DEAL · 켜짐)과 켜진 말머리(성인 전용 제외) */
    public record BoardOption(String id, String name, String nameEn, List<Prefix> prefixes) {
    }

    public record Author(String memberId, String nickname) {
    }

    public record Image(String url) {
    }

    public record Deal(String title, Image image, String storeName, Long dealPrice, Long normalPrice, Long shippingFee, Instant endsAt, String stockState,
                       String priceBasisKind, boolean dutyIncluded, String priceBasis, String couponNote, String prefixId, String body) {
    }

    public record Failure(String code, String message) {
    }

    public record Published(String postId, String publicUrl, Instant at) {
    }

    /**
     * 초안 한 건.
     *
     * @param author 게시할(게시한) 글쓴이 — 게시됨은 게시한 계정, 아니면 지금 설정의 계정(설정이 비었으면 null)
     * @param useAi  AI 소개까지 만드는 초안인지([AI 초안 만들기]로 만든 줄 — 다시 시도도 따른다). 거짓이면 소개를 비운 채 만든다
     */
    public record Draft(String id, String status, String sourceUrl, String productHost, String finalHost, boolean affiliate, BoardRef board, Author author, Deal deal,
                        Failure failure, Published published, boolean useAi, Instant createdAt, Instant updatedAt) {
    }

    /**
     * 목록 — 최근 만든 순(최대 {@code HotdealUrlDraftAdminService#LIST_MAX}건).
     *
     * @param counts 탭별 건수(PENDING 에 GENERATING 포함 · PUBLISHED · FAILED — 삭제한 초안은 줄이 없다)
     */
    public record ListView(List<Draft> items, Map<String, Long> counts, long todayPublished, int dailyLimit, int discountWarnPercent, int autoExpireDays) {
    }

    public record PublishResult(Draft draft, long todayPublished) {
    }

    public record Rewrite(String body) {
    }

    public record Upload(String url) {
    }

    public record AuthorOption(String memberId, String nickname, String operatorName) {
    }

    public record Settings(String authorMemberId, int dailyLimit, List<AuthorOption> authors) {
    }

    /** 일괄 조치에서 처리하지 못한 초안 — {@code code}: HOTDEAL_DRAFT_STATE_CHANGED · HOTDEAL_DRAFT_NOT_FOUND(그 밖 오류는 그 코드), {@code message} 는 그 오류의 문구 */
    public record BulkFailure(String id, String code, String message) {
    }

    /** {@code POST /bulk} — 초안마다 따로 처리한 결과(요청 차례, 같은 ID 는 한 번만) */
    public record BulkResult(List<String> done, List<BulkFailure> failed) {
    }
}
