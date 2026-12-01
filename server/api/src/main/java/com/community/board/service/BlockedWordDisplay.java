package com.community.board.service;

import com.community.board.dto.BoardCatalogSnapshot;
import com.community.board.dto.BoardSecurityValues;
import com.community.site.service.SiteNoticeBars;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Component;

/**
 * 공개 사이트 응답의 금지어 가림(2026-12-01 사용자 결정 — board-contract 「금지어」 · {@link BlockedWordMask}). 관리자 서버는 원문을 보므로 이 빈은 api 에만 있다.
 *
 * <ul>
 *   <li>금지어·켜짐은 게시판 사본({@link BoardCatalog} — 캐시 {@code board.catalog})의 보안 설정에서 읽는다. 컴파일한 목록은 사본의 보안 값이 바뀔 때만 다시 만든다
 *       (요청마다 DB·컴파일 없음). 관리자가 보안 설정을 저장하면 감사 기록 → {@code BOARD_DEFAULTS_SAVE} 가 게시판 사본과 글 목록 캐시(최신글·인기글·가젯·추천 글·공지)를
 *       모든 서버에서 세대 번호로 비우므로, 가린 결과를 담은 목록 캐시도 함께 새 목록으로 다시 만들어진다.</li>
 *   <li>예외 — 공지 게시판(slug {@code notice}) 글의 제목·본문·태그·출처: 운영자 공지는 저장 때 금지어를 보지 않으므로({@code NoticeWriteService}) 보여 줄 때도 가리지 않는다.
 *       공지 글의 댓글·비회원 이름은 가린다.</li>
 * </ul>
 */
@Component
public class BlockedWordDisplay {

    private record Compiled(BoardSecurityValues source, Boolean enabled, List<String> words, BlockedWordMask mask) {
    }

    private final BoardCatalog catalog;
    private volatile Compiled compiled = new Compiled(null, null, null, BlockedWordMask.NONE);

    public BlockedWordDisplay(BoardCatalog catalog) {
        this.catalog = catalog;
    }

    /** 지금 게시판 사본의 금지어 */
    public BlockedWordMask mask() {
        return mask(catalog.snapshot());
    }

    /** 주어진 사본(null 이면 지금 사본)의 금지어 — 같은 사본(같은 보안 값)이면 컴파일해 둔 것을 쓴다 */
    public BlockedWordMask mask(BoardCatalogSnapshot s) {
        BoardSecurityValues sec = (s == null ? catalog.snapshot() : s).security();
        Compiled c = compiled;
        if (c.source() == sec) {
            return c.mask();
        }
        Boolean enabled = sec == null ? null : sec.blockedWordsEnabled();
        List<String> words = sec == null ? null : sec.blockedWords();
        if (Objects.equals(c.enabled(), enabled) && Objects.equals(c.words(), words)) {
            compiled = new Compiled(sec, enabled, words, c.mask()); // 사본만 새로 읽었고 금지어는 같다
            return c.mask();
        }
        BlockedWordMask mask = BlockedWordMask.of(sec);
        compiled = new Compiled(sec, enabled, words == null ? null : List.copyOf(words), mask);
        return mask;
    }

    /** 글 칸(제목·본문·태그·출처)용 — 공지 게시판 글이면 {@link BlockedWordMask#NONE} */
    public BlockedWordMask forPost(BoardCatalogSnapshot snapshot, Long boardId) {
        BoardCatalogSnapshot s = snapshot == null ? catalog.snapshot() : snapshot;
        if (boardId != null && s.board(SiteNoticeBars.NOTICE_BOARD_SLUG).map(b -> b.id() == boardId.longValue()).orElse(false)) {
            return BlockedWordMask.NONE;
        }
        return mask(s);
    }

    /** 지금 사본으로 {@link #forPost(BoardCatalogSnapshot, Long)} */
    public BlockedWordMask forPost(Long boardId) {
        return forPost(catalog.snapshot(), boardId);
    }

    /** 글 제목 하나(지금 사본) — 공지 게시판 글은 그대로 */
    public String title(Long boardId, String title) {
        return forPost(boardId).text(title);
    }
}
