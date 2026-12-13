package com.community.board.entity;

import com.community.board.dto.BoardPolicyValues;
import com.community.board.dto.WriteTemplate;
import com.community.board.service.BoardFields;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * 게시판 — V42__boards.sql 의 {@code boards}. ID 는 Snowflake(앱 발급)라 새 행은 {@code persist()} 로 넣는다.
 * 정책 칸은 null = 기본 설정({@link BoardDefaultsEntity})을 따른다. slug·종류는 만든 뒤 바꾸지 않는다.
 * 가젯 노출 금지({@code gadget_exclusions}, V69)는 게시판마다의 값이다(기본 설정에서 물려받지 않는다) — {@link BoardGadget} 이름, enum 순서·중복 없음.
 */
@Entity
@Table(name = "boards")
@DynamicUpdate
public class BoardEntity {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<List<WriteTemplate>> TEMPLATE_LIST = new TypeReference<>() {
    };

    @Id
    private Long id;

    private String slug;
    private String name;
    private String nameEn;
    private String description;
    private String kind;
    private String layout;
    private boolean viewToggle;
    private String color;
    /** 목록 이모지(V257) — 사진 없는 글의 썸네일 자리에 보이는 이모지 한 개, NULL = 게시판 이름 첫 글자(mobile-home-list-contract) */
    private String listEmoji;
    private boolean allowAdult;
    /** 「이 게시판에 광고 숨김」(V117) — 목록 한 줄·글 보기·핫딜 노출 광고 없음. 게시판마다의 값 */
    private boolean adsHidden;
    /** 비밀글 방식(V166) OFF · OPTIONAL · ALWAYS — 게시판마다의 값(기본 설정에서 물려받지 않는다). 일반 게시판만 켤 수 있다 */
    private String secretMode = BoardFields.SECRET_OFF;
    /** 처리 상태를 쓰는가(V166) — 게시판마다의 값. 일반 게시판만 켤 수 있다 */
    private boolean statusEnabled;
    /** 작성자 표시(V184) NICKNAME · ANONYMOUS — 게시판마다의 값. 일반 게시판만 익명을 고를 수 있다(anonymous-board-contract 정책 1) */
    private String authorMode = BoardFields.AUTHOR_NICKNAME;
    /** 글 목록 말머리·상태 칩 위치(V169) ABOVE · BEFORE · BELOW, NULL = 사이트 기본({@link BoardDefaultsEntity} {@code listChipPosition})을 따름 */
    private String chipPosition;
    /** 글 목록 말머리 모양(V195) TEXT · MUTED · COLOR, NULL = 사이트 기본({@link BoardDefaultsEntity} {@code listPrefixStyle})을 따름 */
    private String prefixStyle;
    /** 글 상세 아래 게시판 목록(V224) OFF · LIST · COMPACT — 게시판마다의 값(사이트 기본 없음, post-detail-board-list-contract) */
    private String detailList = BoardFields.DETAIL_LIST_LIST;
    /** 성인 전용 게시판(V226) — 게시판마다의 값(사이트 기본 없음, adult-board-contract). 일반 게시판만 켤 수 있다 */
    private boolean adultOnly;
    private boolean investmentNotice;
    private boolean active;
    private int sortOrder;
    private String writeLock;
    private String introText;
    private String writeGuideText;
    /** 글쓰기 안내문을 본문 빈 자리 안내 글자로(V318 — 새 글 빈 본문일 때만, 본문을 누르면 사라진다). 끄면 글쓰기 화면 맨 위 상자 */
    private boolean writeGuideInBody;
    /** 뉴스형 목록 카드에 「링크 복사」 단추 보이기(V323 — news-board-contract, 기본 끔) */
    private boolean newsCopyLink;
    /** 질문·답변 쓰기(V329 — ai-robot-lab-contract 「질문·답변」, 기본 끔). 일반 게시판만 — AI 첫 답 + 채택 */
    private boolean qaEnabled;
    /** 말머리 자동 고르기(V344 — prefix-auto-contract, 기본 켬) — 글쓰기 화면이 제목·본문의 「찾는 말」로 말머리를 골라 둔다 */
    private boolean prefixAuto = true;
    /** 글 양식 한 칸(V153) — 호환용. 늘 {@link #writeTemplates} 의 맨 앞 본문(없으면 NULL)으로 맞춘다({@link #changeWriteTemplates}) */
    private String writeTemplate;
    /** 글 양식 목록(V297) JSON 배열 {@code [{key,name,content}]} — 정본. 순서 = 보이는 순서, 맨 앞 = 새 글 기본 */
    @JdbcTypeCode(SqlTypes.JSON)
    private String writeTemplates = "[]";
    /** 추천 태그(V297) — 글 태그 규칙으로 정리한 값, 최대 10개(적은 차례) */
    @JdbcTypeCode(SqlTypes.ARRAY)
    private String[] suggestedTags = new String[0];
    @JdbcTypeCode(SqlTypes.ARRAY)
    private String[] gadgetExclusions = new String[0];

    private String writeMin;
    private String commentMin;
    private String postEditor;
    private Boolean imageUploadAllowed;
    private String commentEditor;
    private Integer listSize;
    private Integer pinnedMax;
    private Boolean indexable;
    private Boolean searchable;
    private Boolean inHome;
    private String pointMode;
    /** 「적립 최소 글자 수 적용」(V90, NULL = 기본값 따름) — 끄면 글 본문 최소 글자 수만 빠진다(커머스 1-3 확정 1) */
    private Boolean pointMinLengthApplied;
    private Integer commentProtectMin;
    private Boolean commentProtectEdit;
    private String commentProtectDelete;
    private Integer commentProtectDelayMinutes;
    private Integer commentGuestDelayMinutes;
    private Boolean staffHiddenNotice;
    private Boolean commentDislikeEnabled;
    private String commentLikeLabel;
    private String commentDislikeLabel;
    /** 고정 요청 확인자 — 쉼표로 이은 값(빈 글자 = 끔, NULL = 기본값 따름). API 는 목록 */
    private String pinRequestReviewers;
    /** 「글쓴이가 찬반 토론을 열 수 있음」(V79, NULL = 기본값 따름) */
    private Boolean debateEnabled;
    /** 「글쓴이가 투표를 붙일 수 있음」(V81, NULL = 기본값 따름) */
    private Boolean pollEnabled;
    /** 「글쓴이가 대표 이미지 고르기」(V206, NULL = 기본값 따름) */
    private Boolean authorThumbnailEnabled;
    /** 「태그 쓰기」(V215, NULL = 기본값 따름) — post-tags-contract */
    private Boolean tagsEnabled;
    /** 글 상세 아래 [인기글]·[최신글] 탭 PC · 모바일(V226, NULL = 기본값 따름) — post-detail-board-list-contract 「2차」 */
    private Boolean detailFeedTabsPc;
    private Boolean detailFeedTabsMobile;
    /** 말머리 필수 · 태그 필수(V226, NULL = 기본값 따름) — ai-news-reporter-contract 「뉴스 게시판 글 규칙」 */
    private Boolean prefixRequired;
    private Boolean tagRequired;
    /** 「출처 칸 쓰기」(V232, NULL = 기본값 따름) — 글에 출처 목록 */
    private Boolean sourcesEnabled;
    /** 「구입 경로 받기」 OFF·OPTIONAL·REQUIRED · 「체험단 사용기 받기」(V241, NULL = 기본값 따름) — trial-group-contract */
    private String purchaseSourceMode;
    private Boolean trialReviewsEnabled;
    /** 본문 짤 허용 · 댓글 짤 허용(V261, NULL = 기본값 따름) — my-jjal-contract 「게시판별 사용」 */
    private Boolean postJjalAllowed;
    private Boolean commentJjalAllowed;
    private Integer managerMax;
    private Integer staffPostDailyLimit;
    private Integer staffCommentDailyLimit;
    private Integer staffSanctionDailyLimit;
    /** 개척자 대상(V342 — pioneer-history-contract, 기본 꺼짐 · 일반 게시판만 켤 수 있다) */
    private boolean pioneerEnabled;

    private Instant createdAt;
    private Long createdBy;
    private Instant updatedAt;
    private Long updatedBy;

    protected BoardEntity() {
    }

    /** 새 게시판 — 켜진 채, 정책은 모두 기본값을 따르고, 안내문·잠금은 없다 */
    public static BoardEntity create(long id, String slug, String name, String nameEn, String description, String kind, String layout, boolean viewToggle,
                                     String color, boolean investmentNotice, int sortOrder, Long operatorId, Instant now) {
        BoardEntity board = new BoardEntity();
        board.id = id;
        board.slug = slug;
        board.name = name;
        board.nameEn = nameEn;
        board.description = description == null ? "" : description;
        board.kind = kind;
        board.layout = layout;
        board.viewToggle = !"CARD".equals(layout) && viewToggle;
        board.color = color;
        board.investmentNotice = investmentNotice;
        board.active = true;
        board.sortOrder = sortOrder;
        board.createdAt = now;
        board.createdBy = operatorId;
        board.updatedAt = now;
        board.updatedBy = operatorId;
        return board;
    }

    /** 기본 정보를 바꾼다 */
    public void changeBasic(String name, String nameEn, String description, String layout, boolean viewToggle, String color, boolean allowAdult,
                            boolean investmentNotice) {
        this.name = name;
        this.nameEn = nameEn;
        this.description = description;
        this.layout = layout;
        this.viewToggle = !"CARD".equals(layout) && viewToggle;
        this.color = color;
        this.allowAdult = allowAdult;
        this.investmentNotice = investmentNotice;
    }

    /** 목록 이모지를 바꾼다 — null 이면 게시판 이름 첫 글자(값 정리는 부르는 쪽이 끝냈다) */
    public void changeListEmoji(String listEmoji) {
        this.listEmoji = listEmoji;
    }

    /** 「광고 숨김」을 바꾼다 */
    public void changeAdsHidden(boolean adsHidden) {
        this.adsHidden = adsHidden;
    }

    /** 운영 게시판 설정(비밀글 방식 · 처리 상태)을 바꾼다 — 이미 쓴 글의 비밀 여부·상태 값은 그대로 둔다 */
    public void changeOps(String secretMode, boolean statusEnabled) {
        this.secretMode = secretMode;
        this.statusEnabled = statusEnabled;
    }

    /** 작성자 표시를 바꾼다 — 이미 쓴 글·댓글의 익명 여부는 그대로 둔다(정책 2, 값 검사는 부르는 쪽이 끝냈다) */
    public void changeAuthorMode(String authorMode) {
        this.authorMode = authorMode;
    }

    /** 글 목록 칩 위치를 바꾼다 — null 이면 사이트 기본을 따른다(값 검사는 부르는 쪽이 끝냈다) */
    public void changeChipPosition(String chipPosition) {
        this.chipPosition = chipPosition;
    }

    /** 글 목록 말머리 모양을 바꾼다 — null 이면 사이트 기본을 따른다(값 검사는 부르는 쪽이 끝냈다) */
    public void changePrefixStyle(String prefixStyle) {
        this.prefixStyle = prefixStyle;
    }

    /** 글 상세 아래 게시판 목록을 바꾼다(값 검사는 부르는 쪽이 끝냈다) */
    public void changeDetailList(String detailList) {
        this.detailList = detailList;
    }

    /** 성인 전용 게시판을 바꾼다(값 검사는 부르는 쪽이 끝냈다 — 기존 글 19금 표시도 부르는 쪽) */
    public void changeAdultOnly(boolean adultOnly) {
        this.adultOnly = adultOnly;
    }

    /** 잠금·안내문을 바꾼다 */
    public void changeGuides(String writeLock, String introText, String writeGuideText) {
        this.writeLock = writeLock;
        this.introText = introText;
        this.writeGuideText = writeGuideText;
    }

    /** 글쓰기 안내문 자리(V318)를 바꾼다 */
    public void changeWriteGuideInBody(boolean writeGuideInBody) {
        this.writeGuideInBody = writeGuideInBody;
    }

    /** 뉴스형 목록 카드의 「링크 복사」 단추 보이기(V323)를 바꾼다 */
    public void changeNewsCopyLink(boolean newsCopyLink) {
        this.newsCopyLink = newsCopyLink;
    }

    /** 질문·답변 쓰기(V329)를 바꾼다 — 이미 있는 채택·AI 답은 그대로 둔다(값 검사는 부르는 쪽) */
    public void changeQaEnabled(boolean qaEnabled) {
        this.qaEnabled = qaEnabled;
    }

    /** 말머리 자동 고르기(V344)를 바꾼다 */
    public void changePrefixAuto(boolean prefixAuto) {
        this.prefixAuto = prefixAuto;
    }

    /** 글 양식 목록을 바꾼다(검사를 마친 값, null = 빈 목록) — 호환 칸 {@code write_template} 은 맨 앞 본문(없으면 null)으로 맞춘다 */
    public void changeWriteTemplates(List<WriteTemplate> templates) {
        List<WriteTemplate> list = templates == null ? List.of() : List.copyOf(templates);
        this.writeTemplates = JSON.writeValueAsString(list);
        this.writeTemplate = list.isEmpty() ? null : list.get(0).content();
    }

    /** 추천 태그를 바꾼다(정리를 마친 값, null = 없음) */
    public void changeSuggestedTags(List<String> tags) {
        this.suggestedTags = tags == null ? new String[0] : tags.toArray(String[]::new);
    }

    /** 가젯 노출 금지를 바꾼다(enum 순서·중복 없이 저장) */
    public void changeGadgetExclusions(Collection<BoardGadget> gadgets) {
        this.gadgetExclusions = BoardGadget.toNames(gadgets);
    }

    /** 정책 칸 전체를 바꾼다(null = 기본값 따름) */
    public void changePolicy(BoardPolicyValues policy) {
        this.writeMin = policy.writeMin();
        this.commentMin = policy.commentMin();
        this.postEditor = policy.postEditor();
        this.imageUploadAllowed = policy.imageUploadAllowed();
        this.commentEditor = policy.commentEditor();
        this.listSize = policy.listSize();
        this.pinnedMax = policy.pinnedMax();
        this.indexable = policy.indexable();
        this.searchable = policy.searchable();
        this.inHome = policy.inHome();
        this.pointMode = policy.pointMode();
        this.pointMinLengthApplied = policy.pointMinLengthApplied();
        this.commentProtectMin = policy.commentProtectMin();
        this.commentProtectEdit = policy.commentProtectEdit();
        this.commentProtectDelete = policy.commentProtectDelete();
        this.commentProtectDelayMinutes = policy.commentProtectDelayMinutes();
        this.commentGuestDelayMinutes = policy.commentGuestDelayMinutes();
        this.staffHiddenNotice = policy.staffHiddenNotice();
        this.commentDislikeEnabled = policy.commentDislikeEnabled();
        this.commentLikeLabel = policy.commentLikeLabel();
        this.commentDislikeLabel = policy.commentDislikeLabel();
        this.pinRequestReviewers = BoardFields.joinReviewers(policy.pinRequestReviewers());
        this.debateEnabled = policy.debateEnabled();
        this.pollEnabled = policy.pollEnabled();
        this.authorThumbnailEnabled = policy.authorThumbnailEnabled();
        this.tagsEnabled = policy.tagsEnabled();
        this.detailFeedTabsPc = policy.detailFeedTabsPc();
        this.detailFeedTabsMobile = policy.detailFeedTabsMobile();
        this.prefixRequired = policy.prefixRequired();
        this.tagRequired = policy.tagRequired();
        this.sourcesEnabled = policy.sourcesEnabled();
        this.purchaseSourceMode = policy.purchaseSourceMode();
        this.trialReviewsEnabled = policy.trialReviewsEnabled();
        this.postJjalAllowed = policy.postJjalAllowed();
        this.commentJjalAllowed = policy.commentJjalAllowed();
        this.managerMax = policy.managerMax();
        this.staffPostDailyLimit = policy.staffPostDailyLimit();
        this.staffCommentDailyLimit = policy.staffCommentDailyLimit();
        this.staffSanctionDailyLimit = policy.staffSanctionDailyLimit();
    }

    /** 글쓴이 찬반 토론 정책 칸 하나만 바꾼다(null = 기본값 따름) — 설치 프리셋이 게시판을 만들 때 쓴다 */
    public void changeDebateEnabled(Boolean debateEnabled) {
        this.debateEnabled = debateEnabled;
    }

    public void changeActive(boolean active) {
        this.active = active;
    }

    public void reorder(int sortOrder) {
        this.sortOrder = sortOrder;
    }

    /** 마지막으로 고친 운영자·시각 */
    public void touch(Long operatorId, Instant now) {
        this.updatedBy = operatorId;
        this.updatedAt = now;
    }

    public BoardPolicyValues policy() {
        return new BoardPolicyValues(writeMin, commentMin, postEditor, imageUploadAllowed, commentEditor, listSize, pinnedMax, indexable, searchable, inHome, pointMode, pointMinLengthApplied, commentProtectMin,
                commentProtectEdit, commentProtectDelete, commentProtectDelayMinutes, commentGuestDelayMinutes, staffHiddenNotice, commentDislikeEnabled,
                commentLikeLabel, commentDislikeLabel, BoardFields.splitReviewers(pinRequestReviewers), debateEnabled, pollEnabled, managerMax, staffPostDailyLimit,
                staffCommentDailyLimit, staffSanctionDailyLimit, authorThumbnailEnabled, tagsEnabled, detailFeedTabsPc, detailFeedTabsMobile, prefixRequired,
                tagRequired, sourcesEnabled, purchaseSourceMode, trialReviewsEnabled, postJjalAllowed, commentJjalAllowed);
    }

    /** 개척자 대상 켜고 끄기(관리자 개척자 화면 — 켤 수 있는지는 부르는 쪽이 본다) */
    public void changePioneerEnabled(boolean enabled, Long operatorId, Instant now) {
        this.pioneerEnabled = enabled;
        touch(operatorId, now);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public boolean isPioneerEnabled() {
        return pioneerEnabled;
    }

    public Long getId() {
        return id;
    }

    public String getSlug() {
        return slug;
    }

    public String getName() {
        return name;
    }

    public String getNameEn() {
        return nameEn;
    }

    public String getDescription() {
        return description;
    }

    public String getKind() {
        return kind;
    }

    public String getLayout() {
        return layout;
    }

    public boolean isViewToggle() {
        return viewToggle;
    }

    public String getColor() {
        return color;
    }

    public String getListEmoji() {
        return listEmoji;
    }

    public boolean isAllowAdult() {
        return allowAdult;
    }

    public boolean isAdsHidden() {
        return adsHidden;
    }

    public String getSecretMode() {
        return secretMode;
    }

    public boolean isStatusEnabled() {
        return statusEnabled;
    }

    public String getAuthorMode() {
        return authorMode;
    }

    /** 글 목록 칩 위치 — null 이면 사이트 기본 */
    public String getChipPosition() {
        return chipPosition;
    }

    /** 글 목록 말머리 모양 — null 이면 사이트 기본 */
    public String getPrefixStyle() {
        return prefixStyle;
    }

    /** 글 상세 아래 게시판 목록 OFF · LIST · COMPACT(V224) */
    public String getDetailList() {
        return detailList;
    }

    /** 성인 전용 게시판인가(V226) */
    public boolean isAdultOnly() {
        return adultOnly;
    }

    public boolean isInvestmentNotice() {
        return investmentNotice;
    }

    public boolean isActive() {
        return active;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public String getWriteLock() {
        return writeLock;
    }

    public String getIntroText() {
        return introText;
    }

    public String getWriteTemplate() {
        return writeTemplate;
    }

    /** 글 양식 목록(V297, 순서대로) — 없으면 빈 목록 */
    public List<WriteTemplate> getWriteTemplates() {
        if (writeTemplates == null || writeTemplates.isBlank()) {
            return List.of();
        }
        return List.copyOf(JSON.readValue(writeTemplates, TEMPLATE_LIST));
    }

    /** 추천 태그(V297, 적은 차례) — 없으면 빈 목록 */
    public List<String> getSuggestedTags() {
        return suggestedTags == null ? List.of() : List.of(suggestedTags);
    }

    public String getWriteGuideText() {
        return writeGuideText;
    }

    public boolean isWriteGuideInBody() {
        return writeGuideInBody;
    }

    public boolean isNewsCopyLink() {
        return newsCopyLink;
    }

    public boolean isQaEnabled() {
        return qaEnabled;
    }

    public boolean isPrefixAuto() {
        return prefixAuto;
    }

    /** 가젯 노출 금지(enum 순서) */
    public List<BoardGadget> getGadgetExclusions() {
        return BoardGadget.parse(gadgetExclusions);
    }

    public Integer getManagerMax() {
        return managerMax;
    }

    public String getWriteMin() {
        return writeMin;
    }

    public String getCommentMin() {
        return commentMin;
    }
}
