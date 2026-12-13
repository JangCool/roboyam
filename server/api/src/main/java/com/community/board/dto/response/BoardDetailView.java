package com.community.board.dto.response;

import com.community.board.dto.WriteTemplate;
import com.community.hotdeal.dto.response.DealRulesView;

import java.util.List;

/**
 * {@code GET /api/boards/{slug}} — 게시판 요약 + 유효 정책 + 지금 보는 사람의 판정(user-web {@code BoardDetail}).
 *
 * @param writeMinGradeLabel   {@code writeMin} 이 등급 키일 때 그 등급의 이름(안내 문구용), 아니면 null
 * @param commentMinGradeLabel {@code commentMin} 이 등급 키일 때 그 등급의 이름, 아니면 null
 * @param introText            게시판 안내문(평문), 없으면 null
 * @param writeGuideText       글쓰기 안내문(평문), 없으면 null
 * @param writeGuideInBody     글쓰기 안내문을 본문 빈 자리 안내 글자로(V318 — 새 글 빈 본문일 때만, 본문을 누르면 사라진다), 거짓이면 글쓰기 화면 맨 위 상자
 * @param newsCopyLink         뉴스형 목록 카드에 「링크 복사」 단추 보이기(V323 — news-board-contract, 기본 끔)
 * @param qaEnabled            질문·답변 쓰기(V329 — {@link BoardView#qaEnabled()} 와 같다)
 * @param prefixAuto           말머리 자동 고르기(V344 — prefix-auto-contract, 기본 켬) — 켜져 있으면 새 글에서 글쓴이가 말머리를 직접 고르지 않았을 때 제목·본문의 찾는 말({@code prefixes[].keywords})로 골라 둔다
 * @param writeTemplate        글 양식 한 칸(V153 — 호환용, 늘 {@code writeTemplates} 맨 앞 본문), 없으면 null
 * @param writeTemplates       글 양식 목록 {@code [{key,name,content}]}(V297 — write-templates-contract, 순서대로 · 맨 앞 = 새 글 처음 본문), 없으면 빈 목록. 말머리 {@code prefixes[].templateKey} 가 key 를 가리킨다
 * @param suggestedTags        운영자 추천 태그(V297, 적은 차례 · 최대 10), 없으면 빈 목록
 * @param reportEnabled        신고 기능 사용(관리자 신고 정책)
 * @param debateEnabled        글쓴이가 자기 글에 찬반 토론을 열 수 있는가(유효 정책, {@link BoardView#debateEnabled()} 와 같다)
 * @param pollEnabled          글쓴이가 자기 글에 투표를 붙일 수 있는가(유효 정책, {@link BoardView#pollEnabled()} 와 같다)
 * @param kind                 게시판 종류 GENERAL · DEAL · PROMO · GROUP
 * @param dealAffiliateMode    핫딜 게시판이면 지금 제휴 링크 방식(MEMBER · SITE — D5), 아니면 null
 * @param dealRules            핫딜 게시판이면 핫딜 설정 공개 칸(금액 상한·할인율 경고·기간 종료 일수·HOT 문턱 — 메모 1-1), 아니면 null
 * @param adsHidden            관리자 「이 게시판에 광고 숨김」 — 켜면 목록 한 줄·글 보기·핫딜 노출 광고가 없다(19금 게시판은 광고 자리 설정 {@code adult.enabled} 가 꺼져 있으면 없다 — 화면은 {@code adsHidden || (allowAdult && !adult.enabled)})
 * @param secretMode           비밀글 방식 OFF · OPTIONAL · ALWAYS({@link BoardView#secretMode()} 와 같다 — V166)
 * @param statusEnabled        처리 상태를 쓰는가({@link BoardView#statusEnabled()} 와 같다 — V166). 상태를 바꾸는 사람 = {@code viewer.staff}
 * @param chipPosition         글 목록 칩 위치({@link BoardView#chipPosition()} 와 같다 — V169, 푼 실제 값)
 * @param authorMode           작성자 표시 NICKNAME · ANONYMOUS({@link BoardView#authorMode()} 와 같다 — V184)
 * @param prefixStyle          말머리 모양 TEXT · MUTED · COLOR({@link BoardView#prefixStyle()} 와 같다 — V195, 푼 실제 값)
 * @param authorThumbnailEnabled 글쓴이(회원)가 글쓰기·고치기에서 대표 이미지(목록 썸네일)를 고를 수 있는가(유효 정책, 기본 false — V206, list-thumbnail-contract 「2단계」)
 * @param tagsEnabled          글쓰기·고치기에 태그 입력 칸을 보이는가(유효 정책 「태그 쓰기」, 기본 false — V215, post-tags-contract). 꺼져 있으면 서버가 {@code tags} 를 무시한다
 * @param detailList           글 상세 아래 게시판 목록 OFF · LIST · COMPACT({@link BoardView#detailList()} 와 같다 — V224)
 * @param detailFeedTabsPc     글 상세 아래 [인기글]·[최신글] 탭 PC({@link BoardView#detailFeedTabsPc()} 와 같다 — V226)
 * @param detailFeedTabsMobile 같은 탭 모바일({@link BoardView#detailFeedTabsMobile()} 와 같다 — V226)
 * @param prefixRequired       말머리 필수({@link BoardView#prefixRequired()} 와 같다 — V226) — 글쓰기 화면이 미리 막는다
 * @param tagRequired          태그 필수({@link BoardView#tagRequired()} 와 같다 — V226)
 * @param adultOnly            성인 전용 게시판({@link BoardView#adultOnly()} 와 같다 — V226)
 * @param indexable            검색엔진 색인(유효 정책 「검색엔진 색인」, 기본 true) — false 면 화면이 게시판 목록·글 보기에 robots noindex 를 단다(관리자 QA 2026-11-17 F-7)
 * @param pointTier            이 게시판의 포인트 등급과 금액·조건(point-board-tier-contract) — 포인트를 주지 않는 게시판(pointMode OFF)·소모임 게시판 응답이면 null
 * @param purchaseSourceMode   글쓰기 「어떻게 구했나요」(V241 — trial-group-contract): OFF 안 보임 · OPTIONAL 고를 수 있음 · REQUIRED 꼭 골라야 함(일반 게시판만, 그 밖 OFF)
 * @param trialReviewsEnabled  「체험단 사용기 받기」 — 켜져 있으면 뽑힌 체험단 사용기로 쓸 수 있다(V241)
 * @param sourcesEnabled       글쓰기·고치기에 「출처」 칸을 보이는가(유효 정책 「출처 칸 쓰기」, 기본 false — V232). 꺼져 있으면 서버가 {@code sources} 를 무시한다
 * @param postJjalAllowed      글 본문에 내 짤을 붙일 수 있는가(유효 정책 「본문 짤 허용」, 기본 true — V261, my-jjal-contract). 꺼져 있으면 서버가 새로 넣은 짤 토큰을 거절한다
 * @param commentJjalAllowed   댓글에 내 짤을 붙일 수 있는가(유효 정책 「댓글 짤 허용」, 기본 true — V261)
 */
public record BoardDetailView(String id, String slug, String name, String nameEn, String description, boolean investmentNotice, boolean staffOnlyWrite,
                              String writeMin, String commentMin, String writeLock, boolean imageUploadAllowed, String postEditor, String commentEditor,
                              String layout, boolean dealEnabled,
                              boolean promo, boolean viewToggle, boolean allowAdult, List<PrefixView> prefixes, String color, String writeMinGradeLabel,
                              String commentMinGradeLabel, String introText, String writeGuideText, String writeTemplate, boolean reportEnabled, BoardPolicyView policy,
                              BoardGuestRulesView guestRules, BoardNewMemberRulesView newMemberRules, BoardViewerView viewer,
                              boolean debateEnabled, boolean pollEnabled, boolean adsHidden, String kind, String dealAffiliateMode, DealRulesView dealRules,
                              String secretMode, boolean statusEnabled, String chipPosition, String authorMode, String prefixStyle,
                              boolean authorThumbnailEnabled, boolean tagsEnabled, String detailList, boolean detailFeedTabsPc, boolean detailFeedTabsMobile,
                              boolean prefixRequired, boolean tagRequired, boolean adultOnly, boolean sourcesEnabled, boolean indexable,
                              BoardPointTierView pointTier, String purchaseSourceMode, boolean trialReviewsEnabled,
                              boolean postJjalAllowed, boolean commentJjalAllowed, List<WriteTemplate> writeTemplates, List<String> suggestedTags, boolean writeGuideInBody,
                              boolean newsCopyLink, boolean qaEnabled, boolean prefixAuto) {
}
