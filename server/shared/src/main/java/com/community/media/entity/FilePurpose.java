package com.community.media.entity;

/** 파일의 용도 — 용도마다 허용하는 형식·크기와 저장소 키 머리가 다르다 */
public enum FilePurpose {

    /** 사이트 로고 그림(PNG·JPG·GIF·WEBP) — 저장소 키 {@code site-logo/{버전}/…}. 운영자가 올린다 */
    SITE_LOGO,

    /** 글 본문 이미지(JPEG·PNG·WebP·GIF) — 저장소 키 {@code post-image/{년월}/{버전}.{확장자}}. 회원이 공개 사이트 에디터에서 올린다({@code POST /api/images}) */
    POST_IMAGE,

    /** 하이라이트 대표 이미지(PNG·JPG·GIF·WEBP — GIF 는 첫 장면 PNG) — 저장소 키 {@code highlight/{버전}/image.{확장자}}. 운영자가 올린다(권한 highlight.manage, V75) */
    HIGHLIGHT_IMAGE,

    /** 사업자 광고 이미지(JPEG·PNG·WebP·GIF) — 저장소 키 {@code biz-ad/{년월}/{버전}.{확장자}}. 승인 사업자가 공개 사이트에서 올린다({@code POST /api/business/ad-images}, V112). 공개 노출이라 /media */
    BIZ_AD_IMAGE,

    /** 소모임 대표 이미지(JPEG·PNG·WebP·GIF) — 저장소 키 {@code group/{년월}/{버전}.{확장자}}. 회원이 공개 사이트에서 올리고({@code POST /api/groups/images}, V154) 개설 신청·정보 수정에 붙인다 */
    GROUP_IMAGE,

    /** 팝업 그림(PNG·JPG·GIF·WEBP — GIF 는 첫 장면 PNG, 하이라이트 대표 이미지와 같은 검사) — 저장소 키 {@code site-popup/{버전}/image.{확장자}}. 운영자가 올린다(권한 site.manage, V162) */
    SITE_POPUP_IMAGE,

    /** 가젯 제목 아이콘(SVG — 위험 요소 거절 · PNG·WEBP, 200KB) — 저장소 키 {@code gadget-icon/{버전}/icon.{확장자}}. 운영자가 올린다({@code POST /api/admin/home-layouts/icons}, 권한 site.manage, V178) */
    GADGET_ICON,

    /**
     * 글의 대표 썸네일로 따로 올린 그림(JPEG·PNG·WebP·GIF, 글 이미지와 같은 검사·한도 10MB) — 저장소 키 {@code post-thumb/{년월}/{버전}.{확장자}} + 목록 썸네일 {@code …-t.{jpg|png}}(V206).
     * 글쓴이({@code POST /api/images/thumbnails})나 운영자({@code POST /api/admin/files}, 권한 post.manage)가 올리고, 대표 썸네일로 정하면 그 글에 IN_USE({@code post_id}).
     * 바꾸거나 자동으로 되돌리면 PENDING 으로 돌아가 정리 배치가 지운다. 글 본문 이미지({@link #POST_IMAGE})와 용도를 나눠 「첫 이미지」·본문 동기화가 건드리지 않게 한다
     */
    POST_THUMBNAIL,

    /**
     * 광고 가젯의 「광고가 없을 때」 대신 보일 그림(PNG·JPG·GIF·WEBP — GIF 는 첫 장면 PNG, 하이라이트 대표 이미지와 같은 검사·다시 만들기 2MB) — 저장소 키 {@code gadget-image/{버전}/image.{확장자}}.
     * 운영자가 올리고({@code POST /api/admin/files} purpose GADGET_IMAGE, 권한 layout.settings — V287) 가젯 저장의 {@code config.fallback.imageFileId} 로 쓰이면 IN_USE(ad-gadget-fallback-contract)
     */
    GADGET_IMAGE,

    /**
     * 채팅 스티커 그림(GIF · PNG · WEBP · SVG — 위험 요소 거절, 1MB — 움직이는 GIF 는 그대로) — 저장소 키 {@code chat-sticker/{버전}/sticker.{확장자}}.
     * 운영자가 올리고({@code POST /api/admin/stock/stickers/images}, 권한 site.manage — V354) 상품 저장에 쓰이면 IN_USE(stock-chat-sticker-contract)
     */
    CHAT_STICKER
}
