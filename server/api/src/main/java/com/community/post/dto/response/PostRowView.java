package com.community.post.dto.response;

import com.community.hotdeal.dto.response.PostDealView;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;

/**
 * 글 목록 한 줄(user-web {@code PostRow}). 신고·운영자가 숨긴 글은 자리만 — 제목·말머리·작성자 이름이 비고 {@code hiddenReason = REPORTED}
 * (운영자가 숨긴 글은 게시판 옵션 {@code staffHiddenNotice} 가 켜졌을 때만 {@code STAFF} — docs/features/post-admin-contract.md).
 *
 * @param thumbnailUrl 썸네일 — 첫 글 이미지, 없으면 첫 YouTube 영상 썸네일, 둘 다 없으면 null({@code PostThumbnails})
 * @param blocked      보는 사람이 작성 회원을 차단했으면 {@code USER}, 제목에 차단 단어가 들었으면 {@code WORD}, 아니면 null(내 글·비로그인 늘 null). 지금은 게시판 글 목록만 채운다
 * @param hasPoll      글에 투표가 붙었는가(숨긴 글은 false) — 제목 옆 투표 칩(docs/features/post-poll-contract.md)
 * @param deal         핫딜 게시판 목록의 줄이면 딜(숨긴 글·그 밖 목록은 null — docs/features/hotdeal-contract.md)
 * @param secret       비밀글인가(V166) — 줄과 제목은 그대로 두고, 읽을 수 없는 사람에게는 썸네일·이미지·투표 표시를 비운다(글을 열면 403 SECRET_POST)
 * @param processStatus 처리 상태(V166) — 게시판이 상태를 쓰지 않으면 null, 쓰면 글 값(없으면 RECEIVED). 숨긴 글은 null
 * @param purchaseSource 구입 경로(V241 — TRIAL·SELF·SPONSORED·BORROWED, 없으면 null) — 목록 칩. 게시판 글 목록만 채운다(숨긴 글 null)
 * @param purchaseProofApproved 구매 인증이 승인된 글인가 — 「구매 인증」 칩
 * @param debate       찬반 토론 요약(찬·반·중 수) — 토론 글만, 그 밖·숨긴 글·읽을 수 없는 비밀글은 null. 게시판 글 목록만 채운다(섞인 목록은 {@link PostFeedRowView#debate}) — feed-debate-counts-contract
 * @param counsel      AI 연애상담소 상태(V274 — 「AI 상담소」 말머리 글만, 그 밖·숨긴 글은 null). 게시판 글 목록만 채운다 — ai-love-counsel-contract
 * @param staffProtected 보는 사람이 그 게시판 매니저·스텝(운영자 회원 계정 포함)이고 글쓴이가 같은 게시판 운영진이다 — 글 상세 {@code staffProtected} 의 작성자 판정과 같다
 *                     (소모임·익명 글은 늘 false, 운영진이 아닌 보는 사람은 늘 false — 누가 운영진인지 새지 않게). 게시판 글 목록만 채운다 — 목록 「글 관리」 모드가 고르지 못하게 한다
 * @param news         뉴스형 게시판(layout {@code NEWS})의 줄이면 한 줄 요약·원문 주소·태그(숨긴 글·읽을 수 없는 비밀글·그 밖 게시판은 null — 응답에서 빠진다, news-board-contract)
 * @param qa           질문·답변 상태(V329 — 「질문·답변 쓰기」 게시판 글만, 그 밖·숨긴 글은 null). 게시판 글 목록만 채운다 — ai-robot-lab-contract 「질문·답변」
 * @param pioneerHighlight 개척자 강조 중인 글(pioneer-history-contract 규칙 10 — 목록에서 색만). 게시판 글 목록만 채운다(그 밖 목록·숨긴 글은 false)
 */
public record PostRowView(String id, PostPrefixRefView prefix, String title, int commentCount, boolean hasImage, String thumbnailUrl, PostAuthorView author,
                          Instant createdAt, int viewCount, int likeCount, boolean pinned, boolean adult, String hiddenReason, String blocked, boolean hasPoll,
                          PostDealView deal, boolean secret, String processStatus, PostFeedDebateView debate, String purchaseSource, boolean purchaseProofApproved,
                          PostCounselRowView counsel, boolean staffProtected, @JsonInclude(JsonInclude.Include.NON_NULL) PostNewsCardView news, PostQaRowView qa,
                          boolean pioneerHighlight) {

    /** 개척자 강조 칸 없이(늘 false) */
    public PostRowView(String id, PostPrefixRefView prefix, String title, int commentCount, boolean hasImage, String thumbnailUrl, PostAuthorView author,
                       Instant createdAt, int viewCount, int likeCount, boolean pinned, boolean adult, String hiddenReason, String blocked, boolean hasPoll,
                       PostDealView deal, boolean secret, String processStatus, PostFeedDebateView debate, String purchaseSource, boolean purchaseProofApproved,
                       PostCounselRowView counsel, boolean staffProtected, PostNewsCardView news, PostQaRowView qa) {
        this(id, prefix, title, commentCount, hasImage, thumbnailUrl, author, createdAt, viewCount, likeCount, pinned, adult, hiddenReason, blocked, hasPoll, deal, secret,
                processStatus, debate, purchaseSource, purchaseProofApproved, counsel, staffProtected, news, qa, false);
    }

    /** 뉴스 칸 없이(뉴스형이 아닌 게시판·그 밖 목록) */
    public PostRowView(String id, PostPrefixRefView prefix, String title, int commentCount, boolean hasImage, String thumbnailUrl, PostAuthorView author,
                       Instant createdAt, int viewCount, int likeCount, boolean pinned, boolean adult, String hiddenReason, String blocked, boolean hasPoll,
                       PostDealView deal, boolean secret, String processStatus, PostFeedDebateView debate, String purchaseSource, boolean purchaseProofApproved,
                       PostCounselRowView counsel, boolean staffProtected) {
        this(id, prefix, title, commentCount, hasImage, thumbnailUrl, author, createdAt, viewCount, likeCount, pinned, adult, hiddenReason, blocked, hasPoll, deal, secret,
                processStatus, debate, purchaseSource, purchaseProofApproved, counsel, staffProtected, null, null);
    }

    /** 뉴스 칸을 붙인 줄(값이 null 이면 그대로) */
    public PostRowView withNews(PostNewsCardView value) {
        return value == null ? this : new PostRowView(id, prefix, title, commentCount, hasImage, thumbnailUrl, author, createdAt, viewCount, likeCount, pinned, adult,
                hiddenReason, blocked, hasPoll, deal, secret, processStatus, debate, purchaseSource, purchaseProofApproved, counsel, staffProtected, value, qa, pioneerHighlight);
    }

    /** 질문·답변 칸을 붙인 줄(값이 null 이면 그대로) */
    public PostRowView withQa(PostQaRowView value) {
        return value == null ? this : new PostRowView(id, prefix, title, commentCount, hasImage, thumbnailUrl, author, createdAt, viewCount, likeCount, pinned, adult,
                hiddenReason, blocked, hasPoll, deal, secret, processStatus, debate, purchaseSource, purchaseProofApproved, counsel, staffProtected, news, value, pioneerHighlight);
    }

    /** 개척자 강조 표시를 바꾼 줄 */
    public PostRowView withPioneerHighlight(boolean value) {
        return value == pioneerHighlight ? this : new PostRowView(id, prefix, title, commentCount, hasImage, thumbnailUrl, author, createdAt, viewCount, likeCount, pinned, adult,
                hiddenReason, blocked, hasPoll, deal, secret, processStatus, debate, purchaseSource, purchaseProofApproved, counsel, staffProtected, news, qa, value);
    }

    /** 운영진 글 표시 없이(그 밖 목록 — 늘 false) */
    public PostRowView(String id, PostPrefixRefView prefix, String title, int commentCount, boolean hasImage, String thumbnailUrl, PostAuthorView author,
                       Instant createdAt, int viewCount, int likeCount, boolean pinned, boolean adult, String hiddenReason, String blocked, boolean hasPoll,
                       PostDealView deal, boolean secret, String processStatus, PostFeedDebateView debate, String purchaseSource, boolean purchaseProofApproved,
                       PostCounselRowView counsel) {
        this(id, prefix, title, commentCount, hasImage, thumbnailUrl, author, createdAt, viewCount, likeCount, pinned, adult, hiddenReason, blocked, hasPoll, deal, secret,
                processStatus, debate, purchaseSource, purchaseProofApproved, counsel, false);
    }

    /** 상담 칸 없이(프로필 글 목록 등 — 늘 비어 있다) */
    public PostRowView(String id, PostPrefixRefView prefix, String title, int commentCount, boolean hasImage, String thumbnailUrl, PostAuthorView author,
                       Instant createdAt, int viewCount, int likeCount, boolean pinned, boolean adult, String hiddenReason, String blocked, boolean hasPoll,
                       PostDealView deal, boolean secret, String processStatus, PostFeedDebateView debate, String purchaseSource, boolean purchaseProofApproved) {
        this(id, prefix, title, commentCount, hasImage, thumbnailUrl, author, createdAt, viewCount, likeCount, pinned, adult, hiddenReason, blocked, hasPoll, deal, secret,
                processStatus, debate, purchaseSource, purchaseProofApproved, null, false);
    }

    /** 구입 경로 칸 없이(섞인 목록 — 늘 비어 있다) */
    public PostRowView(String id, PostPrefixRefView prefix, String title, int commentCount, boolean hasImage, String thumbnailUrl, PostAuthorView author,
                       Instant createdAt, int viewCount, int likeCount, boolean pinned, boolean adult, String hiddenReason, String blocked, boolean hasPoll,
                       PostDealView deal, boolean secret, String processStatus, PostFeedDebateView debate) {
        this(id, prefix, title, commentCount, hasImage, thumbnailUrl, author, createdAt, viewCount, likeCount, pinned, adult, hiddenReason, blocked, hasPoll, deal, secret,
                processStatus, debate, null, false, null, false);
    }
}
