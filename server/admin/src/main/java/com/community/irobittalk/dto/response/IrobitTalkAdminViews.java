package com.community.irobittalk.dto.response;

import java.time.Instant;
import java.util.List;

/** 관리자 「IROBIT 한 줄 토크」 응답 모양(irobit-talk-contract 「관리자」) — ID 는 모두 글자 */
public final class IrobitTalkAdminViews {

    private IrobitTalkAdminViews() {
    }

    public record BoardRef(String id, String slug, String name) {
    }

    /** {@code GET /history} 의 게시판(ID 없음) */
    public record BoardSlugRef(String slug, String name) {
    }

    public record MemberRef(String id, String nickname) {
    }

    /** AI 초안 근거 글 */
    public record Evidence(String postId, String title, int views) {
    }

    // ── GET /current ──

    /**
     * @param authorNickname 글쓴이(운영자 회원 계정) 별명
     * @param avatarGroups   아바타 줄(묶음 목록 — 아바타 카탈로그 ID, 저장된 그대로), 없으면 빈 배열
     */
    public record CurrentPost(String id, String title, Instant createdAt, String authorNickname, List<List<String>> avatarGroups) {
    }

    // ── PUT /questions/{postId}/avatars ──

    /** 저장된 아바타 줄(묶음 목록 — 아바타 카탈로그 ID, 지웠으면 빈 배열) */
    public record AvatarGroups(List<List<String>> groups) {
    }

    /** 아바타 줄에 고를 수 있는 아바타 — 카탈로그 정지 그림(올린 그림·움직이는 아바타 제외), 카탈로그 차례 */
    public record AvatarOption(String id, String name, String category) {
    }

    /**
     * 주제 하나의 지금 걸린 질문.
     *
     * @param board 질문 글의 게시판, 질문이 없으면 그 주제의 첫 게시판(주제에 게시판이 없으면 null)
     * @param post  질문이 없으면 null
     * @param days  올린 지 날 수(한국 시각 날짜 차이 — 오늘 올렸으면 0), 질문이 없으면 0
     */
    public record Current(String topic, BoardRef board, CurrentPost post, int commentCount, int days) {
    }

    // ── GET /candidates · POST /ai-drafts ──

    /**
     * 질문 후보 한 줄.
     *
     * @param board    후보에 붙은 게시판(없으면 null)
     * @param evidence AI 초안 근거 글(회원 제안은 빈 배열)
     * @param member   제안한 회원(AI 초안은 null)
     */
    public record Candidate(String id, String source, String topic, String body, BoardRef board, List<Evidence> evidence, MemberRef member, Instant createdAt) {
    }

    public record Counts(long all, long ai, long member) {
    }

    /** @param total 그 거르기(출처 포함)의 전체 줄 수 · {@code counts} 는 출처 거르기 없이 상태·주제만 */
    public record CandidatePage(List<Candidate> items, long total, Counts counts) {
    }

    /** 올린 글 */
    public record Published(String postId) {
    }

    // ── GET /history ──

    public record HistoryPost(String id, String title, Instant createdAt) {
    }

    public record HistoryItem(HistoryPost post, BoardSlugRef board, String topic, int commentCount) {
    }

    public record HistoryPage(List<HistoryItem> items, long total) {
    }
}
