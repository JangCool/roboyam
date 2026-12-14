/**
 * 추천 이름 — 관리자 게시판 기본 설정 「추천 이름」(댓글 단추와 같은 값, `GET /api/site/info` 의 `boardDisplay.likeLabel`).
 * 글 추천 단추·글 머리 「추천 n」·목록·가젯·테마 목록의 추천 수가 같이 쓴다(사용자 2026-12-14 「글 추천도 바꿔」 — 떡상).
 * 비었거나 받기 전이면 화면 기본 이름(`post.like` — 「추천」). 문구는 `{like}` 자리에 이 값을 넣는다(예: `board.likesShort` 「{like} {n}」).
 */
export function usePostLikeLabel(): ComputedRef<string> {
    const { display } = useBoardDisplay();
    const { t } = useI18n();
    return computed(() => display.value.likeLabel || t('post.like'));
}
