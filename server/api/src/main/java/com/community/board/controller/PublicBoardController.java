package com.community.board.controller;

import com.community.auth.dto.AuthUser;
import com.community.board.dto.response.BoardDetailView;
import com.community.board.dto.response.BoardListResponse;
import com.community.board.service.PublicBoardService;
import com.community.post.dto.response.PostListResponse;
import com.community.post.dto.response.TagCountView;
import com.community.post.service.PostQueryService;
import com.community.zconfiguration.response.ApiResponse;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 공개 게시판 — 로그인 없이 부른다(로그인했으면 그 사람 기준으로 판정한다). 모양은 user-web {@code useBoardApi.types.ts}·{@code usePostApi.types.ts} 그대로.
 * 보는 사람마다 다를 수 있어 브라우저·중간 캐시에 남기지 않는다({@code no-store}). 서버 응답 캐시도 두지 않는다(계약 추가 결정 3).
 */
@RestController
@RequestMapping("/api/boards")
public class PublicBoardController {

    private final PublicBoardService boardService;
    private final PostQueryService postQueries;

    public PublicBoardController(PublicBoardService boardService, PostQueryService postQueries) {
        this.boardService = boardService;
        this.postQueries = postQueries;
    }

    /** 메뉴·허브용 켜진 게시판 전체(정렬 순서대로) */
    @GetMapping
    public ResponseEntity<ApiResponse<BoardListResponse>> boards(Authentication authentication) {
        // 성인 전용 게시판은 성인에게만(V226) — 보는 사람마다 달라 no-store
        return noStore(ApiResponse.success(boardService.boards(userId(authentication))));
    }

    /** 지금 사용자가 새 글을 쓸 수 있는 게시판(글쓰기 화면의 게시판 고르기) */
    @GetMapping("/writable")
    public ResponseEntity<ApiResponse<BoardListResponse>> writable(Authentication authentication) {
        return noStore(ApiResponse.success(boardService.writable(userId(authentication))));
    }

    /** 게시판 하나 + 유효 정책 + 지금 보는 사람의 판정. 꺼진 게시판 403 BOARD_INACTIVE, 없는 게시판 404 BOARD_NOT_FOUND */
    @GetMapping("/{slug}")
    public ResponseEntity<ApiResponse<BoardDetailView>> board(@PathVariable String slug, Authentication authentication) {
        return noStore(ApiResponse.success(boardService.board(slug, userId(authentication))));
    }

    /**
     * 글 목록 — {@code prefix}(말머리 ID)·{@code sort}(LATEST·OLDEST)·{@code q}(검색어)·{@code page}(1부터). 로그인했으면 줄마다 차단({@code blocked})·작성자 메모를 싣는다.
     * 핫딜 게시판이면 {@code sort=latest|popular|ending}·{@code hideEnded}(빠지면 켬)·{@code store}(쇼핑몰 이름) + 줄 {@code deal} + 응답 {@code stores}.
     * 처리 상태를 쓰는 게시판이면 {@code status}(V166 — RECEIVED 는 값 없는 글도, 말머리 거르기와 함께, 모르는 값은 빈 목록).
     * {@code tag} = 태그 거르기(V215 — 정확히 같은 태그, 대소문자 무시, 앞의 # 는 뗀다 · post-tags-contract).
     * {@code purchase} = 구입 경로 거르기(V241 — PROOF 구매 인증만 · NO_TRIAL 체험단 빼고 · trial-group-contract).
     * {@code around} = 글 ID — {@code page} 가 없을 때만 그 글이 들어 있는 쪽을 돌려준다(응답 {@code page}, 목록에 없는 글이면 1쪽 · post-detail-board-list-contract)
     * {@code qa} = 질문·답변 해결 거르기 UNSOLVED · SOLVED(V329 — 「질문·답변 쓰기」 게시판만, 모르는 값은 빈 목록 · ai-robot-lab-contract)
     * {@code staffView} = 줄마다 운영진 글 표시({@code staffProtected})를 채운다(그 게시판 운영진이 볼 때만 참 — 화면은 운영진일 때만 보낸다, 빠지면 판정하지 않는다)
     */
    @GetMapping("/{slug}/posts")
    public ResponseEntity<ApiResponse<PostListResponse>> posts(@PathVariable String slug, @RequestParam(required = false) String prefix,
                                                               @RequestParam(required = false, defaultValue = "LATEST") String sort,
                                                               @RequestParam(required = false) String q, @RequestParam(required = false) Integer page,
                                                               @RequestParam(required = false) Boolean hideEnded, @RequestParam(required = false) String store,
                                                               @RequestParam(required = false) String status, @RequestParam(required = false) String tag,
                                                               @RequestParam(required = false) String around, @RequestParam(required = false) String purchase,
                                                               @RequestParam(required = false, defaultValue = "false") boolean staffView,
                                                               @RequestParam(required = false) String qa, Authentication authentication) {
        return noStore(ApiResponse.success(postQueries.list(slug, prefix, sort, q, page, userId(authentication), hideEnded, store, status, tag, around, purchase,
                staffView, qa)));
    }

    /** 글쓰기 태그 추천 — 이 게시판에서 쓰인 태그 {@code [{name, count}]}(많이 쓴 순, 「태그 쓰기」가 꺼졌으면 빈 목록 · post-tags-contract 「글쓰기 추천」) */
    @GetMapping("/{slug}/tags")
    public ResponseEntity<ApiResponse<List<TagCountView>>> tags(@PathVariable String slug, Authentication authentication) {
        return noStore(ApiResponse.success(boardService.tags(slug, userId(authentication))));
    }

    static Long userId(Authentication authentication) {
        return authentication != null && authentication.getPrincipal() instanceof AuthUser principal ? principal.id() : null;
    }

    static <T> ResponseEntity<T> noStore(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }
}
