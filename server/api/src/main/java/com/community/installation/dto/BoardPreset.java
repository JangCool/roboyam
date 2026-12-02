package com.community.installation.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.community.menu.dto.MenuNameArt;
import java.util.List;
import java.util.Locale;

/**
 * 설치 때 고르는 <b>기본 게시판 구성(프리셋)</b> 하나 — {@code install-presets/*.json} 데이터의 모양이다. 프리셋은 코드에 박지 않고 데이터로 둔다.
 *
 * <p>JSON 에는 게시판을 실제로 만들 때 쓸 칸(주소·목록 모양·표시색·종류·소모임 분류 이름 …)과 공개 메뉴 {@code main} 트리({@code menu})도 들어 있다.
 * 설치({@code complete})는 이 칸으로 일반 게시판 → 소모임 게시판·분류 → 메뉴 트리를 만들고({@code BoardPresetApplier}), 이미 설치된 곳의 한 번 적용은 일반 게시판만 만든다.
 * 모르는 칸은 무시한다({@code ignoreUnknown}). 구조의 정본은 docs/features/install-contract.md 「프리셋 구조 (2026-10-27)」.
 *
 * @param id            {@code NEUTRAL} · {@code IROBIT} … 설치 요청의 {@code boardPreset} 값
 * <p>이름·설명은 기본값(한국어, {@code name}·{@code description})과 영문({@code nameEn}·{@code descriptionEn}) 짝으로 둔다 — 프로젝트의 "이름은 {@code name} + 선택 {@code nameEn}" 규칙과 같다.
 * 응답은 요청 언어가 {@code en} 이고 영문이 있으면 영문, 아니면 기본값이다({@link #localized}). 영문이 없는 프리셋도 {@code ko} 로 나가므로 깨지지 않지만, 이 저장소의 프리셋은 모두 영문을 갖추도록 시작 때 검사한다.
 *
 * @param name          설치 화면에 보이는 이름(한국어)
 * @param nameEn        영문 이름
 * @param description   설치 화면에 보이는 한 줄 설명(한국어)
 * @param descriptionEn 영문 설명
 * @param defaultPreset 설치 요청이 고르지 않았을 때 쓰는 것 — 프리셋 전체에서 정확히 하나
 * @param order         설치 화면의 순서(작을수록 앞)
 * @param siteName      이 구성을 고르고 설치 입력의 사이트 이름이 임시 이름(「SAMPLE」 — 설치 화면 처음 값)이거나 비어 있을 때 넣을 사이트 이름 — 없으면(null) 넣지 않는다. 직접 입력한 이름이 이긴다
 * @param siteTagline   이 구성을 고르고 설치 입력의 슬로건이 비어 있을 때 사이트 설정에 넣을 슬로건 — 없으면(null) 넣지 않는다. 입력한 값이 있으면 그것이 이긴다
 * @param menu          설치 때 공개 메뉴 {@code main} 그룹의 트리를 바꿀 정의(최상위 노드 차례대로). 없으면(null) 메뉴를 바꾸지 않는다(V43 시드 + 게시판 자동 추가 그대로)
 * @param structure     구조 스냅숏 파일 이름({@code install-presets/} 안, 예: {@code irobit.structure.json} — {@code scripts/export-install-preset.mjs} 가 만든다). 있으면 설치는
 *                      {@code boards}·{@code menu} 대신 이 스냅숏(게시판·메뉴·가젯·홈 배치·게시판 설정 …)을 넣고, 넣지 못하면 {@code boards} 로 물러선다. {@code boards} 는 설치 화면 목록과
 *                      이미 설치된 곳의 한 번 적용에 쓴다. 정본은 docs/features/install-contract.md 「데모 데이터 선택 (2026-11-08)」
 * @param demo          이 구성으로 설치할 때 데모 데이터(데모 팩)를 고를 수 있는가 — 팩이 그 구성의 구조를 가리키므로 구조 스냅숏이 있는 구성만. 비우면 false
 * @param siteAbout     사이트 소개(공개 푸터 「사이트 소개」 페이지) 기본 본문 파일 이름({@code install-presets/} 안, 예: {@code irobit.about.html}) — 이 구성으로 설치하면
 *                      사이트 설정의 소개가 비어 있을 때 넣는다(사용자 2026-11-13 「데모 전체 설치했는데 사이트 소개가 빠져 있다」). 없으면(null) 넣지 않는다.
 *                      저장 규칙은 관리자 저장과 같다({@code SiteAbouts} — 길이·소독). 이미 설치된 DB 의 기본 소개는 마이그레이션 V203·V205 가 넣었다
 * @param siteBrand     이 구성으로 설치하면 사이트 아이콘·링크 미리보기 이미지에 브랜드 그림({@code install-presets/brand/})을 넣는가 — 데모 포함 여부와 무관
 *                      ({@code SiteBrandInstaller}, 사용자 2026-11-13). 비우면 false
 * @param aiMembers     AI 기본 계정 파일 이름({@code install-presets/} 안, 예: {@code irobit.ai-members.json} — {@code scripts/build-ai-member-preset.mjs} 가 데모 원고에서 만든다).
 *                      이 구성으로 설치하면 데모 포함 여부와 무관하게 그 계정들을 꺼진 채 만든다({@code AiMemberPresetInstaller} — 이미 같은 닉네임이 있으면 건너뜀, 사용자 2026-11-24).
 *                      없으면(null) 만들지 않는다
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record BoardPreset(String id, String name, String nameEn, String description, String descriptionEn, boolean defaultPreset, int order,
                          String siteName, String siteTagline, List<Board> boards, List<MenuEntry> menu, String structure, Boolean demo,
                          String siteAbout, Boolean siteBrand, String aiMembers) {

    /** 설치 때 브랜드 그림(사이트 아이콘·링크 미리보기)을 넣는 구성인가 */
    public boolean brandOn() {
        return Boolean.TRUE.equals(siteBrand);
    }

    /** 데모 데이터를 고를 수 있는 구성인가 */
    public boolean demoOn() {
        return Boolean.TRUE.equals(demo);
    }

    /** 요청 언어가 {@code en} 이고 영문이 비어 있지 않으면 영문, 아니면 기본값 */
    public static String localized(String name, String nameEn, Locale locale) {
        return "en".equals(locale.getLanguage()) && nameEn != null && !nameEn.isBlank() ? nameEn : name;
    }

    /**
     * 프리셋 안의 게시판 하나.
     *
     * @param nameEn    영문 이름
     * @param slug      게시판 주소 — 프리셋 안에서 겹치지 않는다
     * @param kind           {@code GENERAL}(비우면 이것) · {@code GROUP}(소모임 게시판 — 메뉴에 두지 않는 그릇이라 설치 화면 목록·메뉴에 싣지 않는다. 설치 때만 만든다)
     * @param sortOrder      게시판 순서(10 단위)
     * @param description    설명(없으면 빈 글자)
     * @param layout         LIST · CARD · GALLERY(비우면 LIST)
     * @param color          표시색 이름(없으면 자동)
     * @param staffOnlyWrite 운영진만 글쓰기 — 게시판 정책 writeMin = STAFF 로 만든다
     * @param groupCategoryName 소모임 게시판({@code GROUP})만 — 이 이름의 소모임 분류(없으면 만든다)에 게시판을 잇는다. 일반 게시판은 비운다
     * @param debateEnabled  글쓴이가 찬반 토론을 열 수 있음 — 게시판 정책 {@code debateEnabled} 를 켠 채 만든다(비우면 기본값 따름, 예: 시사 — 사용자 2026-11-13)
     * @param adultOnly      성인 전용 게시판(V226 {@code boards.adult_only}, adult-board-contract)으로 만든다 — 일반 게시판만(소모임 게시판이면 무시). 비우면 false.
     *                       구조 스냅숏을 넣지 못해 이 목록으로 물러설 때도 성인 게시판(예: 전방/후방 {@code frontback})이 제한 없이 만들어지지 않게(2026-11-16)
     * @param commonPrefixes 이 게시판에 있는 공통 말머리 키(QUESTION·REVIEW·CHAT·NOTICE — 켜고 끈 것 상관없이, board-lineup-contract 「공통 말머리 지우기·다시 넣기」).
     *                       여기 없는 공통 말머리는 만든 뒤 지운다({@code prefixes} 의 같은 이름 말머리로 켠 것은 남긴다). 비우면(옛 형식) 공통 말머리 4개를 모두 둔다
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Board(String slug, String name, String nameEn, String kind, int sortOrder, List<Prefix> prefixes, String description, String layout,
                        boolean viewToggle, String color, boolean investmentNotice, boolean staffOnlyWrite, String groupCategoryName,
                        Boolean debateEnabled, Boolean adultOnly, List<String> commonPrefixes) {

        /** 글쓴이 찬반 토론을 켠 채 만드는가 */
        public boolean debateOn() {
            return Boolean.TRUE.equals(debateEnabled);
        }

        /** 성인 전용 게시판으로 만드는가 — 일반 게시판만 */
        public boolean adultOn() {
            return Boolean.TRUE.equals(adultOnly) && !isGroupBoard();
        }

        /** 소모임 게시판인가 */
        public boolean isGroupBoard() {
            return "GROUP".equals(kind);
        }
    }

    /**
     * 프리셋 안의 말머리 하나. {@code nameEn} 은 영문 이름. {@code common} 이면 같은 이름의 공통 말머리(질문·후기·잡담·공지)를 켠다는 뜻이고,
     * 아니면 고유 말머리({@code staffOnly} = 운영진 전용)다.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Prefix(String name, String nameEn, int sortOrder, boolean common, boolean staffOnly) {
    }

    /**
     * 공개 메뉴 {@code main} 트리의 노드 하나 — 메뉴 표({@code menu_nodes})의 노드가 된다. {@code type} 에 따라 쓰는 칸이 다르다.
     *
     * <ul>
     *   <li>{@code FOLDER}: {@code label}(필수)·{@code nameEn}·{@code autoAdd}(새 게시판이 끝에 들어가는 폴더 — 트리에 하나까지)·{@code collapsible}·{@code collapsed}·{@code children}.</li>
     *   <li>{@code BUILTIN}: {@code key} = 앱 화면 키({@code MenuBuiltin}). 로그인 필요 화면은 {@code audience} 가 {@code MEMBER}·{@code STAFF} 여야 한다.</li>
     *   <li>{@code BOARD}: {@code slug} = 이 프리셋의 일반 게시판 주소(소모임 게시판 불가). 설치 때 만들지 못한 게시판이면 그 항목은 빠진다.</li>
     *   <li>항목 공통: {@code label}·{@code nameEn}(비우면 대상 이름) · {@code mobileTab} · {@code audience}(비우면 {@code ALL} · {@code GUEST} · {@code MEMBER} · {@code STAFF}
     *       — 등급 키는 설치마다 달라 {@code GRADE_MIN} 은 받지 않는다).</li>
     *   <li>항목의 이름 모양(V258): {@code nameStyle}(비우면 {@code TEXT} · {@code LOGO}) · {@code nameArt}({@code LOGO} 면 필수 — {@code {d, w, h, em, sw}}, 관리자 화면이 만드는 것과 같은 개구체 패스를
     *       미리 굳혀 둔다). 폴더는 쓰지 않는다.</li>
     *   <li>로고 옆 메뉴(V291): {@code logoOrder}(비우면 로고 옆 아님, 1 이상) — 최상위 항목만, 5개까지. 폴더·폴더 안 항목은 쓰지 않는다.</li>
     *   <li>공통: {@code visible}(비우면 보임).</li>
     * </ul>
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record MenuEntry(String type, String key, String slug, String label, String nameEn, String audience, Boolean visible, Boolean mobileTab,
                            Boolean autoAdd, Boolean collapsible, Boolean collapsed, List<MenuEntry> children, String nameStyle, MenuNameArt nameArt,
                            Integer logoOrder) {

        public static final String FOLDER = "FOLDER";
        public static final String BUILTIN = "BUILTIN";
        public static final String BOARD = "BOARD";

        public MenuEntry {
            children = children == null ? List.of() : List.copyOf(children);
        }

        public boolean isFolder() {
            return FOLDER.equals(type);
        }

        /** 보이는 대상(비우면 {@code ALL}) */
        public String audienceOrAll() {
            return audience == null ? "ALL" : audience;
        }

        /** 보임(비우면 true) */
        public boolean visibleOrDefault() {
            return visible == null || visible;
        }

        // 아래 켜짐 칸은 JSON 에서 생략할 수 있게 Boolean 으로 받는다(Jackson 3 은 빠진 primitive 칸을 null → 실패로 본다). 비우면 꺼짐

        public boolean tabOn() {
            return Boolean.TRUE.equals(mobileTab);
        }

        public boolean autoAddOn() {
            return Boolean.TRUE.equals(autoAdd);
        }

        public boolean collapsibleOn() {
            return Boolean.TRUE.equals(collapsible);
        }

        public boolean collapsedOn() {
            return Boolean.TRUE.equals(collapsed);
        }
    }
}
