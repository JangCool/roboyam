/** 글쓰기 강조 토글을 보일 때의 값(`PioneerWriteCard` 의 `highlight`) — 이번 달 남은 횟수 · 한 달 횟수 · 강조 날 수 · 이미 강조 중인 글이 있나 */
export interface PioneerWriteHighlight {
    left: number;
    perMonth: number;
    days: number;
    busy: boolean;
}
