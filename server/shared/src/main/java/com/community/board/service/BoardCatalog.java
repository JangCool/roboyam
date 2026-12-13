package com.community.board.service;

import com.community.cache.definition.CacheNames;
import com.community.zconfiguration.cache.CacheReloader;
import org.springframework.cache.CacheManager;
import com.community.board.dto.BoardCatalogSnapshot;
import com.community.board.dto.BoardCatalogSnapshot.GradeInfo;
import com.community.board.dto.BoardDefaultsValues;
import com.community.board.dto.BoardPolicyValues;
import com.community.board.dto.BoardPrefixInfo;
import com.community.board.dto.BoardReportValues;
import com.community.board.dto.BoardSecurityValues;
import com.community.board.dto.EffectiveBoard;
import com.community.board.entity.BoardDefaultsEntity;
import com.community.board.entity.BoardEntity;
import com.community.board.entity.BoardPrefixEntity;
import com.community.board.entity.BoardReportSettingEntity;
import com.community.board.entity.BoardSecuritySettingEntity;
import com.community.board.repository.master.BoardDefaultsRepository;
import com.community.board.repository.master.BoardPrefixRepository;
import com.community.board.repository.master.BoardReportSettingRepository;
import com.community.board.repository.master.BoardRepository;
import com.community.board.repository.master.BoardSecuritySettingRepository;
import com.community.grade.entity.GradeEntity;
import com.community.grade.repository.master.GradeRepositoryQDSL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 게시판·유효 정책·기본 설정 하위 화면(보안·신고)·등급 목록의 <b>짧은 메모리 사본</b>({@link BoardCatalogSnapshot}) — 공개 게시판 API 가 요청마다 DB 를 읽지 않게 한다.
 *
 * <ul>
 *   <li>캐시 {@code board.catalog}(기본 15초 — docs/features/cache-admin-contract.md)에 둔다. 관리자 저장은 세대 번호로 모든 서버에 몇 초 안에 닿는다.
 *       같은 서버 안에서는 {@link #invalidate()} 로 바로 비울 수 있다.</li>
 *   <li>처음 읽다 실패하면 담지 않고 그 요청이 실패한다(다음 요청이 다시 읽는다). TTL 이 지나 다시 읽다 실패하면 이전 값을 쓴다({@link CacheReloader}).</li>
 *   <li>유효값 = 게시판 값 ?? 기본값. 게시판별로 덮어쓸 수 없는 칸은 {@link BoardCatalogSnapshot#defaults()} 에서 읽는다.</li>
 * </ul>
 */
@Component
public class BoardCatalog implements CacheReloader {


    private final BoardRepository boards;
    private final BoardPrefixRepository prefixes;
    private final BoardDefaultsRepository defaults;
    private final BoardSecuritySettingRepository security;
    private final BoardReportSettingRepository report;
    private final GradeRepositoryQDSL grades;
    private final CacheManager caches;

    public BoardCatalog(BoardRepository boards, BoardPrefixRepository prefixes, BoardDefaultsRepository defaults, BoardSecuritySettingRepository security,
                        BoardReportSettingRepository report, GradeRepositoryQDSL grades, CacheManager caches) {
        this.caches = caches;
        this.boards = boards;
        this.prefixes = prefixes;
        this.defaults = defaults;
        this.security = security;
        this.report = report;
        this.grades = grades;
    }

    /** 지금 쓸 수 있는 사본 — 캐시 {@code board.catalog} */
    public BoardCatalogSnapshot snapshot() {
        return caches.getCache(CacheNames.BOARD_CATALOG).get(CacheNames.SINGLE, this::load);
    }

    @Override
    public String cacheName() {
        return CacheNames.BOARD_CATALOG;
    }

    /** TTL 이 지난 뒤의 다시 읽기({@link CacheReloader}) — 처음 담는 로더와 같은 값. 실패하면 캐시가 이전 값을 쓴다 */
    @Override
    public Object reload(Object key) {
        return load();
    }

    /** 이 서버의 사본을 버린다 — 다음 {@link #snapshot()} 이 다시 읽는다(다른 서버까지 비우려면 관리자 저장이 {@code CacheRefresher} 로 세대 번호를 올린다) */
    public void invalidate() {
        caches.getCache(CacheNames.BOARD_CATALOG).clear();
    }

    private BoardCatalogSnapshot load() {
        BoardDefaultsValues d = defaults.findById(BoardDefaultsEntity.ROW_ID).map(BoardDefaultsEntity::values)
                .orElseThrow(() -> new IllegalStateException("board_defaults 행이 없다"));
        BoardSecurityValues sec = security.findById(BoardSecuritySettingEntity.ROW_ID).map(BoardSecuritySettingEntity::values)
                .orElseThrow(() -> new IllegalStateException("board_security_settings 행이 없다"));
        BoardReportValues rep = report.findById(BoardReportSettingEntity.ROW_ID).map(BoardReportSettingEntity::values)
                .orElseThrow(() -> new IllegalStateException("board_report_settings 행이 없다"));

        List<GradeEntity> gradeRows = new ArrayList<>(grades.findAllOrdered());
        gradeRows.sort(Comparator.comparingInt(GradeEntity::getLevel));
        Map<String, GradeInfo> gradeMap = new LinkedHashMap<>();
        for (GradeEntity g : gradeRows) {
            gradeMap.put(g.getGradeKey(), new GradeInfo(g.getGradeKey(), g.getLevel(), g.getLabel()));
        }
        String firstGrade = gradeRows.isEmpty() ? null : gradeRows.get(0).getGradeKey();

        Map<Long, List<BoardPrefixInfo>> prefixMap = new HashMap<>();
        for (BoardPrefixEntity p : prefixes.findAll()) {
            prefixMap.computeIfAbsent(p.getBoardId(), k -> new ArrayList<>())
                    .add(new BoardPrefixInfo(p.getId(), p.getName(), p.isStaffOnly(), p.isAdultOnly(), p.getCommonKey(), p.getColor(), p.isActive(), p.getSortOrder(),
                            p.isCounsel(), p.getTemplateKey(), p.getKeywords()));
        }
        prefixMap.values().forEach(list -> list.sort(Comparator.comparingInt(BoardPrefixInfo::sortOrder).thenComparingLong(BoardPrefixInfo::id)));

        List<EffectiveBoard> list = new ArrayList<>();
        Map<Long, EffectiveBoard> byId = new HashMap<>();
        Map<String, EffectiveBoard> bySlug = new HashMap<>();
        for (BoardEntity b : boards.findAllByOrderBySortOrderAscIdAsc()) {
            EffectiveBoard e = effective(b, d, List.copyOf(prefixMap.getOrDefault(b.getId(), List.of())));
            list.add(e);
            byId.put(e.id(), e);
            bySlug.put(e.slug(), e);
        }
        return new BoardCatalogSnapshot(Collections.unmodifiableList(list), Collections.unmodifiableMap(byId), Collections.unmodifiableMap(bySlug), d, sec, rep,
                Collections.unmodifiableMap(gradeMap), firstGrade);
    }

    /** 유효값 = 게시판 값 ?? 기본값. 이미지 올리기는 고급 에디터에서만 참일 수 있다(간단·평문은 이미지를 받지 않는다) */
    static EffectiveBoard effective(BoardEntity b, BoardDefaultsValues d, List<BoardPrefixInfo> prefixes) {
        BoardPolicyValues p = b.policy();
        String postEditor = or(p.postEditor(), d.postEditor());
        boolean imageSetting = or(p.imageUploadAllowed(), d.imageUploadAllowed());
        String description = b.getDescription() == null || b.getDescription().isBlank() ? null : b.getDescription();
        // 성인 전용 게시판(V226 — adult-board-contract) — 일반 게시판만. 켜져 있으면 19금 허용도 켠 것으로 본다
        boolean adultOnly = b.isAdultOnly() && BoardFields.KIND_GENERAL.equals(b.getKind());
        boolean tagsEnabled = or(p.tagsEnabled(), d.tagsEnabled());
        boolean anyPrefix = prefixes.stream().anyMatch(BoardPrefixInfo::active);
        return new EffectiveBoard(b.getId(), b.getSlug(), b.getName(), b.getNameEn(), description, b.getKind(), b.getLayout(), b.isViewToggle(), b.getColor(),
                (b.isAllowAdult() || adultOnly) && !BoardFields.KIND_DEAL.equals(b.getKind()) /* 핫딜 게시판은 19금 끔 고정(hotdeal 서버 규칙 8) */, b.isInvestmentNotice(), b.isActive(), b.getSortOrder(), b.getWriteLock(), b.getIntroText(), b.getWriteGuideText(), b.getWriteTemplate(),
                or(p.writeMin(), d.writeMin()), or(p.commentMin(), d.commentMin()), postEditor,
                BoardFields.EDITOR_ADVANCED.equals(postEditor) && imageSetting, imageSetting, or(p.commentEditor(), d.commentEditor()),
                or(p.listSize(), d.listSize()), or(p.pinnedMax(), d.pinnedMax()), or(p.commentProtectMin(), d.commentProtectMin()),
                or(p.commentProtectEdit(), d.commentProtectEdit()), or(p.commentProtectDelete(), d.commentProtectDelete()),
                or(p.commentProtectDelayMinutes(), d.commentProtectDelayMinutes()), or(p.commentGuestDelayMinutes(), d.commentGuestDelayMinutes()),
                or(p.staffHiddenNotice(), d.staffHiddenNotice()), or(p.commentDislikeEnabled(), d.commentDislikeEnabled()),
                or(p.commentLikeLabel(), d.commentLikeLabel()), or(p.commentDislikeLabel(), d.commentDislikeLabel()),
                or(p.pinRequestReviewers(), d.pinRequestReviewers()), or(p.debateEnabled(), d.debateEnabled()), or(p.pollEnabled(), d.pollEnabled()),
                or(p.pointMode(), d.pointMode()), or(p.pointMinLengthApplied(), d.pointMinLengthApplied()), prefixes,
                Set.copyOf(b.getGadgetExclusions()), b.isAdsHidden(),
                // 운영 게시판 설정(V166·V168) — 일반·소모임 게시판만 받는다(관리자 저장이 막지만, 핫딜·직접홍보는 늘 꺼진 값으로 본다)
                BoardFields.opsAllowed(b.getKind()) ? b.getSecretMode() : BoardFields.SECRET_OFF,
                BoardFields.opsAllowed(b.getKind()) && b.isStatusEnabled(),
                // 글 목록 칩 위치(V169) — 게시판 값 ?? 사이트 기본
                or(b.getChipPosition(), d.listChipPosition()),
                // 작성자 표시(V184) — 일반 게시판만 익명(anonymous-board-contract 정책 1)
                BoardFields.anonymousAllowed(b.getKind()) ? b.getAuthorMode() : BoardFields.AUTHOR_NICKNAME,
                // 글 목록 말머리 모양(V195) — 게시판 값 ?? 사이트 기본
                or(b.getPrefixStyle(), d.listPrefixStyle()),
                // 글쓴이 대표 이미지 고르기(V206) — 게시판 값 ?? 기본값
                or(p.authorThumbnailEnabled(), d.authorThumbnailEnabled()),
                // 태그 쓰기(V215) — 게시판 값 ?? 기본값
                tagsEnabled,
                // 글 상세 아래 게시판 목록(V224) — 게시판 값 그대로(사이트 기본 없음)
                b.getDetailList(),
                // 글 상세 아래 [인기글]·[최신글] 탭 PC·모바일(V226) — 게시판 값 ?? 기본값
                or(p.detailFeedTabsPc(), d.detailFeedTabsPc()), or(p.detailFeedTabsMobile(), d.detailFeedTabsMobile()),
                // 말머리 필수(V226) — 켜진 말머리가 있을 때만 · 태그 필수 — 태그 쓰기가 켜졌을 때만(쓸 수 없게 막지 않는다)
                anyPrefix && or(p.prefixRequired(), d.prefixRequired()), tagsEnabled && or(p.tagRequired(), d.tagRequired()),
                // 성인 전용 게시판(V226)
                adultOnly,
                // 출처 칸 쓰기(V232) — 게시판 값 ?? 기본값
                or(p.sourcesEnabled(), d.sourcesEnabled()),
                or(p.indexable(), d.indexable()), or(p.searchable(), d.searchable()), or(p.inHome(), d.inHome()),
                // 구입 경로 받기 · 체험단 사용기 받기(V241) — 일반 게시판만(그 밖 늘 끔)
                BoardFields.KIND_GENERAL.equals(b.getKind()) ? or(p.purchaseSourceMode(), d.purchaseSourceMode()) : BoardFields.PURCHASE_OFF,
                BoardFields.KIND_GENERAL.equals(b.getKind()) && or(p.trialReviewsEnabled(), d.trialReviewsEnabled()),
                // 목록 이모지(V257) — 게시판 값 그대로
                b.getListEmoji(),
                // 본문 짤 허용 · 댓글 짤 허용(V261) — 게시판 값 ?? 기본값
                or(p.postJjalAllowed(), d.postJjalAllowed()), or(p.commentJjalAllowed(), d.commentJjalAllowed()),
                // 글 양식 목록 · 추천 태그(V297) — 게시판 값 그대로
                b.getWriteTemplates(), b.getSuggestedTags(), b.isWriteGuideInBody(),
                // 뉴스형 목록 카드의 링크 복사(V323) — 게시판 값 그대로
                b.isNewsCopyLink(),
                // 질문·답변 쓰기(V329) — 일반 게시판만
                BoardFields.KIND_GENERAL.equals(b.getKind()) && b.isQaEnabled(),
                // 말머리 자동 고르기(V344) — 게시판 값 그대로
                b.isPrefixAuto());
    }

    private static <T> T or(T value, T fallback) {
        return value != null ? value : fallback;
    }

}
