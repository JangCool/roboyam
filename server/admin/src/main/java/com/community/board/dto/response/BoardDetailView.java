package com.community.board.dto.response;

import com.community.board.dto.BoardDefaultsValues;
import com.community.board.dto.BoardPolicyValues;
import com.community.board.dto.WriteTemplate;
import java.util.List;

/**
 * 게시판 설정 화면 한 번에(admin-web {@code BoardDetail}) — {@code GET /api/admin/boards/by-slug/{slug}} · {@code GET·PUT /api/admin/boards/{id}}
 *
 * @param gadgetExclusions 「가젯 노출 금지」로 고른 가젯 이름({@code BoardGadget}, 목록 순서) — 게시판마다의 값(기본 설정에서 물려받지 않는다)
 * @param gadgets          고를 수 있는 가젯 전부(목록 순서, 이름은 요청 언어)
 * @param groupCategoryId   할당된 소모임 분류(소모임 게시판만) — 분류에 안 들었거나 일반 게시판이면 null
 * @param groupCategoryName 그 분류 이름 — 없으면 null
 * @param adsHidden        「이 게시판에 광고 숨김」(기본 false) — 19금 게시판은 광고 자리 설정 {@code adult.enabled} 가 꺼져 있으면 이 칸과 상관없이 광고가 없다
 * @param secretMode       비밀글 방식 OFF(기본) · OPTIONAL · ALWAYS(V166 — 게시판마다의 값, {@code diffCount} 에 세지 않는다)
 * @param statusEnabled    처리 상태를 쓰는가(기본 false, V166 — 게시판마다의 값)
 * @param chipPosition     글 목록 말머리·상태 칩 위치 ABOVE · BEFORE · BELOW, null = 사이트 기본 따름(그 값은 {@code defaults.listChipPosition} — V169, {@code diffCount} 에 세지 않는다)
 * @param authorMode       작성자 표시 NICKNAME(기본) · ANONYMOUS(V184 — 게시판마다의 값, {@code diffCount} 에 세지 않는다)
 * @param prefixStyle      글 목록 말머리 모양 TEXT · MUTED · COLOR, null = 사이트 기본 따름(그 값은 {@code defaults.listPrefixStyle} — V195, {@code diffCount} 에 세지 않는다)
 * @param detailList       글 상세 아래 게시판 목록 OFF · LIST(기본) · COMPACT(V224 — 게시판마다의 값·사이트 기본 없음, {@code diffCount} 에 세지 않는다)
 * @param adultOnly        성인 전용 게시판(V226 — 게시판마다의 값·사이트 기본 없음, {@code diffCount} 에 세지 않는다, adult-board-contract)
 * @param listEmoji        목록 이모지(V257 — 게시판마다의 값, 없으면 null = 게시판 이름 첫 글자, {@code diffCount} 에 세지 않는다, mobile-home-list-contract)
 * @param writeTemplate    글 양식 한 칸(V153 — 호환용, 늘 {@code writeTemplates} 맨 앞 본문, 없으면 null)
 * @param writeTemplates   글 양식 목록 {@code [{key,name,content}]}(V297 — write-templates-contract, 순서 = 보이는 순서, 맨 앞 = 새 글 기본), 없으면 빈 목록. {@code diffCount} 에 세지 않는다
 * @param suggestedTags    추천 태그(V297, 적은 차례), 없으면 빈 목록. {@code diffCount} 에 세지 않는다
 * @param newsCopyLink     뉴스형 목록 카드에 「링크 복사」 단추 보이기(V323 — news-board-contract, 기본 끔)
 * @param qaEnabled        질문·답변 쓰기(V329 — ai-robot-lab-contract 「질문·답변」, 일반 게시판만 · 기본 끔, {@code diffCount} 에 세지 않는다)
 * @param prefixAuto       말머리 자동 고르기(V344 — prefix-auto-contract, 기본 켬, {@code diffCount} 에 세지 않는다)
 */
public record BoardDetailView(String id, String slug, String name, String nameEn, String description, String kind, String layout, boolean viewToggle,
                              String color, boolean allowAdult, boolean investmentNotice, boolean active, long postCount, String writeLock, String introText,
                              String writeGuideText, String writeTemplate, List<String> gadgetExclusions, BoardPolicyValues policy, List<BoardPrefixView> prefixes,
                              BoardDefaultsValues defaults, int diffCount, List<BoardGadgetView> gadgets, String groupCategoryId,
                              String groupCategoryName, boolean adsHidden, String secretMode, boolean statusEnabled, String chipPosition,
                              String authorMode, String prefixStyle, String detailList, boolean adultOnly, String listEmoji,
                              List<WriteTemplate> writeTemplates, List<String> suggestedTags, boolean writeGuideInBody,
                              boolean newsCopyLink, boolean qaEnabled, boolean prefixAuto) {
}
