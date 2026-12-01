import type { RichEmoticonResolve } from '#layers/rich-editor/utils/util-rich-emoticon';
import type { RichLinkPreview } from '#layers/rich-editor/utils/util-rich-link-card';
import type { RichJjalResolve } from '#layers/rich-editor/utils/util-rich-jjal';
export type { RichLinkPreview };

/**
 * `RichEditor` 의 계약 타입 — 쓰는 앱(글쓰기·댓글·나중에 관리자 메일 템플릿)이 명시적으로 import 한다(`#layers/rich-editor/components/RichEditor.types`).
 */

/**
 * 에디터 수준 — 게시판 설정의 `postEditor`·`commentEditor` 유효값 중 에디터를 쓰는 값(`NONE` 은 에디터 없이 Textarea 다).
 *  - `SIMPLE`: 굵게·기울임·밑줄·취소선·링크·글머리 목록·번호 목록·인용(태그 `p br strong em u s a ul ol li blockquote`)
 *  - `ADVANCED`(글만): SIMPLE + 제목(h2·h3)·구분선·인라인 코드·코드 블록·글자색/배경색(팔레트)·이미지·유튜브·블록 끌기 손잡이
 *  - `DOCUMENT`(관리자 문서 — 약관): SIMPLE + 제목(h2·h3)·구분선(태그 `+ h2 h3 hr`). 게시판 설정 값이 아니다
 */
export type RichEditorLevel = 'SIMPLE' | 'ADVANCED' | 'DOCUMENT';

/** 이미지 올리기 결과 — 서버 `POST /api/images` 의 `201` 응답(`{id, url, width, height}`) 모양 */
export interface RichImageUploadResult {
    id: string;
    url: string;
    width: number;
    height: number;
}

/** 올리기 진행·취소 */
export interface RichImageUploadOptions {
    signal: AbortSignal;
    /** 0~1. 본문을 다 보냈을 때 1 */
    onProgress: (fraction: number) => void;
}

/**
 * 이미지 한 장을 올리는 함수 — 레이어는 서버를 부르지 않으므로 쓰는 앱이 자기 API 컴포저블로 만들어 넘긴다.
 * 실패는 앱의 `ApiError`(`status`·`code`·`message`)를 그대로 던진다 — 문구는 서버 문구를 쓴다.
 */
export type RichImageUploader = (file: File, options: RichImageUploadOptions) => Promise<RichImageUploadResult>;

/**
 * 이모티콘 그림 찾기 — 쓰는 앱이 자기 카탈로그로 만들어 준다(레이어는 서버를 부르지 않는다). 주면 이모티콘 노드가 켜진다(`editor/emoticonInline.ts`, user-web 만).
 * `version` 이 바뀌면(카탈로그를 늦게 받았을 때) 본문의 이모티콘을 다시 그린다.
 */
export interface RichEmoticonSource {
    resolve: RichEmoticonResolve;
    version?: number;
}

/**
 * 내 짤 그림 찾기 — 쓰는 앱이 자기 짤 정보로 만들어 준다(레이어는 서버를 부르지 않는다). 주면 짤 노드가 켜진다(`editor/jjalInline.ts`, user-web 만).
 * `version` 이 바뀌면(짤 정보를 늦게 받았을 때) 본문의 짤을 다시 그린다. `blockedLabel` = 내려간 짤 자리 글(앱이 번역).
 */
export interface RichJjalSource {
    resolve: RichJjalResolve;
    version?: number;
    blockedLabel?: string;
}

/** 에디터의 첨부 상태 — 부모가 「올리는 중·실패한 이미지가 있으면 저장 막기」에 쓴다 */
export interface RichEditorMediaState {
    /** 본문에 들어 있는 이미지 수 */
    images: number;
    /** 본문에 들어 있는 유튜브 수 */
    videos: number;
    /** 올리는 중(대기 포함)인 이미지 수 */
    uploading: number;
    /** 올리지 못하고 남아 있는 이미지 수 */
    failed: number;
}

/**
 * 링크 미리보기를 받는 함수 — 레이어는 서버를 부르지 않으므로 쓰는 앱이 자기 API 컴포저블로 만들어 넘긴다(user-web `GET /api/link-preview`).
 * 실패(비로그인·속도 제한·주소 거절·네트워크)는 던지거나 null 을 돌려준다 — 에디터는 어느 쪽이든 링크 글자로 둔다. 주면 링크 카드 노드가 켜진다(계약 editor-quick-insert).
 */
export type RichLinkPreviewFetcher = (url: string) => Promise<RichLinkPreview | null>;

/**
 * 「/」 넣기 메뉴·「:」 최근 로보티콘 줄을 켠다(주면 켜짐). 사진·유튜브·링크·구분선은 에디터가 스스로 안다(올리기 허용·수준).
 * 로보티콘·짤 항목은 고르기 창이 앱에 있어 앱이 켠다 — 고르면 에디터가 `quickPicker` 이벤트로 앱에 창을 열어 달라고 한다.
 */
export interface RichQuickInsert {
    /** 「로보티콘」 항목 + 「:」 최근 로보티콘 줄(`#quickEmoticons` 칸을 줄 때) */
    emoticon?: boolean;
    /** 「짤」 항목(그 자리가 짤을 받을 때 — 게시판 설정) */
    jjal?: boolean;
}

/** 넣기 메뉴가 앱에 열어 달라는 고르기 창의 첫 탭 */
export type RichQuickPickerTab = 'emoticon' | 'jjal';

/** `#quickEmoticons` 칸(「:」 최근 로보티콘 줄)에 주는 값 */
export interface RichQuickEmoticonSlotProps {
    /** 여는 글자 `:` 를 지우고 줄을 닫는다 — 바로 뒤에 앱이 `insertText`·`insertEmoticon`·`insertJjal` 로 그 자리에 넣는다 */
    take: () => void;
    /** `:` 를 지우고 「전체」 고르기 창을 연다(`quickPicker` 이벤트) */
    openAll: () => void;
    /** 지우지 않고 닫는다 */
    close: () => void;
    /** 모바일(키보드 위 가로 줄)로 보이는 중 */
    mobile: boolean;
}
