package com.community.installation.service;

import com.community.board.service.BoardFields;
import com.community.group.service.GroupCategoryNames;
import com.community.installation.dto.AiMemberPreset;
import com.community.installation.dto.BoardPreset;
import com.community.installation.dto.TablePack;
import com.community.installation.dto.response.BoardPresetBoardItem;
import com.community.installation.dto.response.BoardPresetItem;
import com.community.installation.dto.response.BoardPresetsResponse;
import com.community.menu.service.MenuLimits;
import com.community.menu.service.MenuRules;
import com.community.menu.target.MenuBuiltin;
import com.community.site.service.SiteAbouts;
import com.community.site.service.SitePolicy;
import com.community.zconfiguration.message.MessageRef;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * 설치 때 고를 수 있는 <b>기본 게시판 구성(프리셋)</b>의 목록.
 *
 * <p>프리셋은 코드에 박지 않고 {@code install-presets/*.json} 데이터다 — 새 구성은 파일 하나를 더 두면 된다. 서버가 뜰 때 한 번 읽어 <b>모양을 검사하고</b>,
 * 틀린 것이 있으면 앱이 뜨지 않는다(설치 마법사가 한 번뿐인 트랜잭션 안에서 틀린 데이터에 걸려 실패하지 않게).
 * 게시판을 실제로 만드는 적용은 {@link BoardPresetApplier} 가 한다(설치 트랜잭션 안, 그리고 이미 설치된 곳은 서버가 뜰 때 한 번).
 *
 * <p>검사하는 것: 아이디 형식·유일, 기본값 정확히 하나, 이름·설명, 게시판 주소 형식·유일, 게시판 이름 유일, 말머리 이름 유일,
 * 사이트 슬로건({@code siteTagline})은 사이트 설정의 슬로건 규칙을 지킴, 영문 이름·설명({@code nameEn}·{@code descriptionEn})이 있음,
 * 소모임 게시판은 소모임 분류 이름({@code groupCategoryName} — {@link GroupCategoryNames} 규칙)이 있고 일반 게시판은 없음,
 * 메뉴({@code menu})는 메뉴 계약의 한도·규칙(노드 유형·폴더 깊이 ≤ 3·항목 깊이 ≤ 4·노드 ≤ 80·모바일 탭 ≤ 10·자동 추가 폴더 하나·앱 화면 키와 로그인 필요 화면의 보이는 대상·
 * 게시판은 이 프리셋의 일반 게시판·같은 대상 한 번·이름 길이)을 지킴. 설치 때 메뉴 검사기({@code MenuTreeValidator})가 한 번 더 본다.
 *
 * <p>구조 스냅숏({@code structure} — {@code <프리셋>.structure.json}, 프리셋 목록으로는 읽지 않는다)도 이때 읽어 검사한다: 형식 1·같은 프리셋 아이디, 표는 허용 목록({@link #STRUCTURE_TABLES})의
 * 표와 방식만, 열쇠 칸이 있고 행마다 값이 있음, 행의 칸은 {@code columns} 안, 게시판 주소 형식·유일, 프리셋 {@code boards} 의 주소가 모두 스냅숏에 있음. 데모({@code demo})는 구조 스냅숏이
 * 있는 구성만. 운영자 역할(roles)은 axis OPERATOR · builtin false · 데모 로더 역할 아님, 권한 줄(role_permissions)의 역할은 스냅숏 roles 에 있음. 칸이 이 DB 에 있는지는 설치 때 본다({@link TablePackRestorer} — 없는 칸은 빼고 경고).
 */
@Component
public class BoardPresetCatalog {

    /** 프리셋 파일 위치 */
    static final String LOCATION = "classpath*:install-presets/*.json";
    /** 구조 스냅숏 파일의 끝 — 프리셋 목록으로 읽지 않는다 */
    static final String STRUCTURE_SUFFIX = ".structure.json";
    static final String ABOUT_SUFFIX = ".about.html";
    /** AI 기본 계정 파일의 끝 — 프리셋 목록으로 읽지 않는다(프리셋이 {@code aiMembers} 로 가리킨다) */
    static final String AI_MEMBERS_SUFFIX = ".ai-members.json";

    /**
     * 구조 스냅숏에 담을 수 있는 표와 방식 — {@code scripts/export-install-preset.mjs} 의 TABLES 와 같아야 한다(표를 더하면 둘 다 고친다).
     * 회원·글·비밀값 표는 여기 없으므로 스냅숏이 건드릴 수 없다. 운영자 쪽은 운영자 역할(roles·role_permissions)만 — 운영자 계정·역할 배정(operator_roles)은 없다.
     */
    static final Map<String, TablePack.Mode> STRUCTURE_TABLES = Map.ofEntries(
            Map.entry("grades", TablePack.Mode.UPSERT), Map.entry("boards", TablePack.Mode.REPLACE), Map.entry("board_prefixes", TablePack.Mode.REPLACE),
            Map.entry("group_categories", TablePack.Mode.REPLACE), Map.entry("group_category_boards", TablePack.Mode.REPLACE),
            Map.entry("menu_sets", TablePack.Mode.UPSERT), Map.entry("menu_nodes", TablePack.Mode.REPLACE), Map.entry("gadget_pages", TablePack.Mode.REPLACE),
            Map.entry("gadget_page_layouts", TablePack.Mode.REPLACE), Map.entry("home_gadgets", TablePack.Mode.REPLACE), Map.entry("home_layouts", TablePack.Mode.REPLACE),
            Map.entry("board_layouts", TablePack.Mode.REPLACE), Map.entry("site_theme_menus", TablePack.Mode.REPLACE), Map.entry("site_settings", TablePack.Mode.UPDATE),
            Map.entry("board_defaults", TablePack.Mode.UPSERT), Map.entry("board_report_settings", TablePack.Mode.UPSERT),
            Map.entry("board_security_settings", TablePack.Mode.UPSERT), Map.entry("board_notification_settings", TablePack.Mode.UPSERT),
            Map.entry("board_privacy_settings", TablePack.Mode.UPSERT), Map.entry("popular_settings", TablePack.Mode.UPSERT), Map.entry("point_settings", TablePack.Mode.UPSERT),
            Map.entry("point_shop_settings", TablePack.Mode.UPSERT), Map.entry("deal_settings", TablePack.Mode.UPSERT), Map.entry("ad_placement_settings", TablePack.Mode.UPSERT),
            Map.entry("group_settings", TablePack.Mode.UPSERT), Map.entry("grade_settings", TablePack.Mode.UPSERT), Map.entry("member_event_settings", TablePack.Mode.UPSERT),
            Map.entry("nickname_image_settings", TablePack.Mode.UPSERT), Map.entry("emoticon_settings", TablePack.Mode.UPSERT), Map.entry("group_buy_settings", TablePack.Mode.UPSERT),
            Map.entry("roles", TablePack.Mode.UPSERT), Map.entry("role_permissions", TablePack.Mode.UPSERT));

    /** 데모 로더 전용 역할(로더가 도는 동안만 쓰는 데모 운영자 몫) — 구조 스냅숏에 담지 않는다 */
    static final String DEMO_LOADER_ROLE = "ROLE_DEMO_SEED";

    private static final Pattern PRESET_ID = Pattern.compile("[A-Z][A-Z0-9_]{1,19}");
    private static final Pattern SLUG = Pattern.compile("[a-z][a-z0-9-]{1,39}");
    private static final int NAME_MAX = 40;
    private static final int DESCRIPTION_MAX = 200;
    private static final int PREFIX_NAME_MAX = 20;

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    /** 설치 화면의 순서(order, 아이디) 대로 */
    private final Map<String, BoardPreset> presets = new LinkedHashMap<>();
    private final BoardPreset defaultPreset;
    /** 프리셋 아이디 → 구조 스냅숏(있는 것만) */
    private final Map<String, TablePack> structures = new LinkedHashMap<>();
    /** 프리셋 아이디 → 사이트 소개 기본 본문(소독한 HTML, 있는 것만) */
    private final Map<String, String> abouts = new LinkedHashMap<>();
    /** 프리셋 아이디 → AI 기본 계정(있는 것만) */
    private final Map<String, AiMemberPreset> aiMembers = new LinkedHashMap<>();

    /** 클래스패스의 {@code install-presets/*.json} 을 읽는다 */
    public BoardPresetCatalog() {
        List<BoardPreset> loaded = loadAll();
        if (loaded.isEmpty()) {
            throw new IllegalStateException("설치 프리셋이 하나도 없다(" + LOCATION + ")");
        }
        List<BoardPreset> sorted = new ArrayList<>(loaded);
        sorted.sort(Comparator.comparingInt(BoardPreset::order).thenComparing(BoardPreset::id));
        BoardPreset defaultFound = null;
        for (BoardPreset preset : sorted) {
            validate(preset);
            if (preset.structure() != null) {
                structures.put(preset.id(), loadStructure(preset));
            }
            if (preset.siteAbout() != null) {
                abouts.put(preset.id(), loadAbout(preset));
            }
            if (preset.aiMembers() != null) {
                aiMembers.put(preset.id(), loadAiMembers(preset));
            }
            if (presets.put(preset.id(), preset) != null) {
                throw invalid(preset.id(), "아이디가 겹친다");
            }
            if (preset.defaultPreset()) {
                if (defaultFound != null) {
                    throw invalid(preset.id(), "기본 프리셋이 둘 이상이다(" + defaultFound.id() + ", " + preset.id() + ")");
                }
                defaultFound = preset;
            }
        }
        if (defaultFound == null) {
            throw new IllegalStateException("설치 프리셋 중 기본값(defaultPreset)이 하나도 없다");
        }
        this.defaultPreset = defaultFound;
    }

    /** 설치 요청이 고르지 않았을 때 쓰는 프리셋 */
    public BoardPreset defaultPreset() {
        return defaultPreset;
    }

    /** 그 구성의 사이트 소개 기본 본문(소독한 HTML) — 없으면 비어 있다 */
    public Optional<String> aboutOf(String presetId) {
        return presetId == null ? Optional.empty() : Optional.ofNullable(abouts.get(presetId));
    }

    /** 그 구성의 AI 기본 계정 — 없으면 비어 있다 */
    public Optional<AiMemberPreset> aiMembersOf(String presetId) {
        return presetId == null ? Optional.empty() : Optional.ofNullable(aiMembers.get(presetId));
    }

    /** 그 구성의 구조 스냅숏 — 없으면 비어 있다 */
    public Optional<TablePack> structureOf(String presetId) {
        return presetId == null ? Optional.empty() : Optional.ofNullable(structures.get(presetId));
    }

    /** 아이디로 찾는다 — 모르는 아이디면 비어 있다 */
    public Optional<BoardPreset> find(String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(presets.get(id));
    }

    /**
     * 설치 화면에 내보내는 목록 — 이름·설명·게시판 이름·말머리 이름, 데모를 고를 수 있는가({@code demoPackPreset} = 이 서버의 데모 팩이 쓰는 구성, 없으면 null). 이름·설명은 요청 언어({@code locale}, ko|en)의 값이고 응답 모양은 언어와 무관하다. <b>소모임 게시판은 싣지 않는다</b>: 메뉴·게시판 페이지가 없는 소모임의 그릇이라
     * "이 구성이 만드는 게시판" 목록에 나오면 이름만 보고 메뉴에 생기는 게시판으로 오해한다.
     */
    public BoardPresetsResponse toResponse(Locale locale, String demoPackPreset) {
        List<BoardPresetItem> items = new ArrayList<>();
        for (BoardPreset preset : presets.values()) {
            List<BoardPresetBoardItem> boards = preset.boards().stream()
                    .filter(board -> !board.isGroupBoard())
                    .sorted(Comparator.comparingInt(BoardPreset.Board::sortOrder))
                    .map(board -> new BoardPresetBoardItem(BoardPreset.localized(board.name(), board.nameEn(), locale),
                            board.prefixes().stream().sorted(Comparator.comparingInt(BoardPreset.Prefix::sortOrder)).map(prefix -> BoardPreset.localized(prefix.name(), prefix.nameEn(), locale)).toList()))
                    .toList();
            items.add(new BoardPresetItem(preset.id(), BoardPreset.localized(preset.name(), preset.nameEn(), locale),
                    BoardPreset.localized(preset.description(), preset.descriptionEn(), locale), boards,
                    preset.siteName(), preset.siteTagline(), preset.demoOn() && preset.id().equals(demoPackPreset)));
        }
        return new BoardPresetsResponse(defaultPreset.id(), items);
    }

    // ── 읽기 ──

    private static List<BoardPreset> loadAll() {
        List<BoardPreset> loaded = new ArrayList<>();
        try {
            for (Resource resource : new PathMatchingResourcePatternResolver(BoardPresetCatalog.class.getClassLoader()).getResources(LOCATION)) {
                if (resource.getFilename() != null && (resource.getFilename().endsWith(STRUCTURE_SUFFIX) || resource.getFilename().endsWith(AI_MEMBERS_SUFFIX))) {
                    continue; // 구조 스냅숏 · AI 기본 계정 — 프리셋이 structure · aiMembers 로 가리킨다
                }
                try (InputStream in = resource.getInputStream()) {
                    loaded.add(MAPPER.readValue(in, BoardPreset.class));
                } catch (RuntimeException e) {
                    throw new IllegalStateException("설치 프리셋 파일을 읽지 못했다: " + resource.getFilename(), e);
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("설치 프리셋 파일 목록을 읽지 못했다(" + LOCATION + ")", e);
        }
        return loaded;
    }

    // ── 검사 ──

    private static void validate(BoardPreset preset) {
        String id = preset.id();
        if (id == null || !PRESET_ID.matcher(id).matches()) {
            throw invalid(String.valueOf(id), "아이디는 영문 대문자·숫자·_ 2~20자다");
        }
        requireText(id, "name", preset.name(), NAME_MAX);
        requireText(id, "description", preset.description(), DESCRIPTION_MAX);
        requireText(id, "nameEn", preset.nameEn(), NAME_MAX);
        requireText(id, "descriptionEn", preset.descriptionEn(), DESCRIPTION_MAX);
        if (preset.boards() == null || preset.boards().isEmpty()) {
            throw invalid(id, "게시판이 하나도 없다");
        }
        Set<String> slugs = new HashSet<>();
        Set<String> names = new HashSet<>();
        for (BoardPreset.Board board : preset.boards()) {
            validateBoard(id, board);
            if (!slugs.add(board.slug())) {
                throw invalid(id, "게시판 주소가 겹친다: " + board.slug());
            }
            if (!names.add(board.name().toLowerCase(Locale.ROOT))) {
                throw invalid(id, "게시판 이름이 겹친다: " + board.name());
            }
        }
        validateSiteName(id, preset.siteName());
        validateSiteTagline(id, preset.siteTagline());
        if (preset.demoOn() && preset.structure() == null) {
            throw invalid(id, "데모(demo)는 구조 스냅숏(structure)이 있는 구성만 고를 수 있다");
        }
        if (preset.structure() != null && !(preset.structure().endsWith(STRUCTURE_SUFFIX) && preset.structure().matches("[a-z0-9][a-z0-9.-]*"))) {
            throw invalid(id, "structure 는 install-presets 안의 *" + STRUCTURE_SUFFIX + " 파일 이름이다: " + preset.structure());
        }
        if (preset.menu() != null) {
            validateMenu(preset);
        }
    }

    // ── 사이트 소개 기본 본문 ──

    /** {@code install-presets/<siteAbout>} 를 읽어 관리자 저장과 같은 규칙(길이·소독)으로 — 어기면 서버가 뜨지 않는다 */
    private static String loadAbout(BoardPreset preset) {
        String where = preset.id() + "/" + preset.siteAbout();
        if (!(preset.siteAbout().endsWith(ABOUT_SUFFIX) && preset.siteAbout().matches("[a-z0-9][a-z0-9.-]*"))) {
            throw invalid(preset.id(), "siteAbout 는 install-presets 안의 *" + ABOUT_SUFFIX + " 파일 이름이다: " + preset.siteAbout());
        }
        Resource resource = new PathMatchingResourcePatternResolver(BoardPresetCatalog.class.getClassLoader()).getResource("classpath:install-presets/" + preset.siteAbout());
        String raw;
        try (InputStream in = resource.getInputStream()) {
            raw = new String(in.readAllBytes(), StandardCharsets.UTF_8).strip();
        } catch (IOException e) {
            throw new IllegalStateException("설치 프리셋의 사이트 소개를 읽지 못했다: " + where, e);
        }
        if (SiteAbouts.tooLong(raw)) {
            throw invalid(where, "사이트 소개가 " + SiteAbouts.HTML_MAX + "자를 넘는다");
        }
        String safe = SiteAbouts.clean(raw);
        if (safe == null) {
            throw invalid(where, "사이트 소개에 보이는 글자가 없다");
        }
        return safe;
    }

    // ── AI 기본 계정 ──

    /** {@code install-presets/<aiMembers>} 를 읽어 모양을 검사한다({@link AiMemberPresetValidator}) — 어기면 서버가 뜨지 않는다 */
    private static AiMemberPreset loadAiMembers(BoardPreset preset) {
        String where = preset.id() + "/" + preset.aiMembers();
        if (!(preset.aiMembers().endsWith(AI_MEMBERS_SUFFIX) && preset.aiMembers().matches("[a-z0-9][a-z0-9.-]*"))) {
            throw invalid(preset.id(), "aiMembers 는 install-presets 안의 *" + AI_MEMBERS_SUFFIX + " 파일 이름이다: " + preset.aiMembers());
        }
        Resource resource = new PathMatchingResourcePatternResolver(BoardPresetCatalog.class.getClassLoader()).getResource("classpath:install-presets/" + preset.aiMembers());
        AiMemberPreset file;
        try (InputStream in = resource.getInputStream()) {
            file = MAPPER.readValue(in, AiMemberPreset.class);
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("설치 프리셋의 AI 기본 계정을 읽지 못했다: " + where, e);
        }
        AiMemberPresetValidator.validate(preset.id(), where, file);
        return file;
    }

    // ── 구조 스냅숏 ──

    private static TablePack loadStructure(BoardPreset preset) {
        String where = preset.id() + "/" + preset.structure();
        Resource resource = new PathMatchingResourcePatternResolver(BoardPresetCatalog.class.getClassLoader()).getResource("classpath:install-presets/" + preset.structure());
        TablePack snapshot;
        try (InputStream in = resource.getInputStream()) {
            snapshot = MAPPER.readValue(in, TablePack.class);
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("설치 프리셋의 구조 스냅숏을 읽지 못했다: " + where, e);
        }
        validateStructure(preset, snapshot, where);
        return snapshot;
    }

    /** 구조 스냅숏 — 허용한 표·방식만, 열쇠·칸 모양, 게시판 주소, 프리셋 boards 와 맞음, 운영자 역할만·권한 줄의 역할이 스냅숏에 있음 */
    static void validateStructure(BoardPreset preset, TablePack snapshot, String where) {
        if (snapshot.format() != 1) {
            throw invalid(where, "형식(format)은 1 이어야 한다: " + snapshot.format());
        }
        if (!preset.id().equals(snapshot.preset())) {
            throw invalid(where, "다른 구성의 스냅숏이다: " + snapshot.preset());
        }
        Set<String> seen = new HashSet<>();
        Set<String> boardSlugs = new HashSet<>();
        Set<String> roleIds = new HashSet<>();
        Set<String> permissionRoleIds = new java.util.TreeSet<>();
        for (TablePack.Table table : snapshot.tables()) {
            TablePack.Mode allowed = STRUCTURE_TABLES.get(table.table());
            if (allowed == null || allowed != table.modeOrNull()) {
                throw invalid(where, "담을 수 없는 표·방식이다: " + table.table() + " " + table.mode());
            }
            if (!seen.add(table.table())) {
                throw invalid(where, "표가 두 번 있다: " + table.table());
            }
            if (table.key().isEmpty() || !table.columns().keySet().containsAll(table.key())) {
                throw invalid(where, "열쇠 칸이 칸 목록에 없다: " + table.table());
            }
            for (Map<String, Object> row : table.rows()) {
                if (row == null || !table.columns().keySet().containsAll(row.keySet())) {
                    throw invalid(where, "칸 목록 밖의 칸이 있는 행이다: " + table.table());
                }
                for (String key : table.key()) {
                    if (row.get(key) == null) {
                        throw invalid(where, "열쇠 값이 빈 행이 있다: " + table.table());
                    }
                }
                for (Object value : row.values()) {
                    if (value instanceof String text && text.startsWith("$") && !PresetStructureApplier.ROOT_MARK.equals(text)) {
                        throw invalid(where, "모르는 자리 표시다: " + table.table() + " " + text);
                    }
                }
                if ("boards".equals(table.table())) {
                    Object slug = row.get("slug");
                    if (!(slug instanceof String text) || !SLUG.matcher(text).matches() || !boardSlugs.add(text)) {
                        throw invalid(where, "게시판 주소가 비었거나 형식이 틀리거나 겹친다: " + slug);
                    }
                }
                if ("roles".equals(table.table())) {
                    // 운영자 역할만 — 회원 역할·기본 제공 역할은 마이그레이션이 만들고, 데모 로더 역할은 데모 운영자 몫이다
                    Object roleId = row.get("role_id");
                    if (!"OPERATOR".equals(row.get("axis")) || !Boolean.FALSE.equals(row.get("builtin")) || DEMO_LOADER_ROLE.equals(roleId)) {
                        throw invalid(where, "운영자 역할(axis OPERATOR · builtin false · " + DEMO_LOADER_ROLE + " 아님)만 담는다: " + roleId);
                    }
                    roleIds.add(String.valueOf(roleId));
                }
                if ("role_permissions".equals(table.table())) {
                    permissionRoleIds.add(String.valueOf(row.get("role_id")));
                }
            }
        }
        permissionRoleIds.removeAll(roleIds);
        if (!permissionRoleIds.isEmpty()) {
            throw invalid(where, "role_permissions 가 스냅숏 roles 에 없는 역할을 가리킨다: " + permissionRoleIds);
        }
        if (boardSlugs.isEmpty()) {
            throw invalid(where, "게시판(boards)이 하나도 없다");
        }
        for (BoardPreset.Board board : preset.boards()) {
            if (!boardSlugs.contains(board.slug())) {
                throw invalid(where, "프리셋 boards 의 게시판이 스냅숏에 없다: " + board.slug());
            }
        }
    }

    // ── 메뉴 ──

    /** 메뉴 트리 — 설치 트랜잭션의 메뉴 검사기({@code MenuTreeValidator})에 걸리지 않게 같은 한도·규칙을 미리 본다 */
    private static void validateMenu(BoardPreset preset) {
        String where = preset.id() + "/menu";
        Set<String> generalSlugs = new HashSet<>();
        preset.boards().stream().filter(board -> !board.isGroupBoard()).forEach(board -> generalSlugs.add(board.slug()));
        MenuWalk walk = new MenuWalk(where, generalSlugs);
        walk.nodes(preset.menu(), 1);
        if (walk.nodes > MenuLimits.NODES) {
            throw invalid(where, "노드가 " + MenuLimits.NODES + "개를 넘는다");
        }
        if (walk.tabs > MenuLimits.MOBILE_TABS) {
            throw invalid(where, "모바일 탭이 " + MenuLimits.MOBILE_TABS + "개를 넘는다");
        }
        if (walk.autoAdd > 1) {
            throw invalid(where, "자동 추가 폴더(autoAdd)는 하나까지다");
        }
        if (walk.logoSide > MenuLimits.LOGO_SIDE_MAX) {
            throw invalid(where, "로고 옆 항목(logoOrder)이 " + MenuLimits.LOGO_SIDE_MAX + "개를 넘는다");
        }
    }

    private static final class MenuWalk {

        final String where;
        final Set<String> generalSlugs;
        final Set<String> linked = new HashSet<>();
        int nodes;
        int tabs;
        int autoAdd;
        int logoSide;

        MenuWalk(String where, Set<String> generalSlugs) {
            this.where = where;
            this.generalSlugs = generalSlugs;
        }

        void nodes(List<BoardPreset.MenuEntry> list, int depth) {
            for (BoardPreset.MenuEntry entry : list) {
                if (entry == null) {
                    throw invalid(where, "빈 노드가 있다");
                }
                nodes++;
                String audience = entry.audienceOrAll();
                if (!MenuLimits.AUDIENCES.contains(audience) || "GRADE_MIN".equals(audience)) {
                    throw invalid(where, "audience 는 ALL·GUEST·MEMBER·STAFF 중 하나다: " + audience);
                }
                check("nameEn", MenuRules.nameEnProblem(entry.nameEn()), entry.nameEn());
                if (entry.nameEn() != null && !entry.nameEn().equals(entry.nameEn().strip())) {
                    throw invalid(where, "nameEn 은 앞뒤 공백이 없어야 한다: " + entry.nameEn());
                }
                if (entry.label() != null && !entry.label().equals(entry.label().strip())) {
                    throw invalid(where, "label 은 앞뒤 공백이 없어야 한다: " + entry.label());
                }
                if (entry.logoOrder() != null) {
                    // 로고 옆(V291) — 메뉴 검사기와 같은 규칙: 최상위 항목만, 1 이상
                    if (entry.isFolder() || depth != 1 || entry.logoOrder() < 1) {
                        throw invalid(where, "logoOrder 는 최상위 항목에 1 이상으로만 둔다: " + entry.logoOrder());
                    }
                    logoSide++;
                }
                if (entry.isFolder()) {
                    folder(entry, depth);
                } else {
                    item(entry, depth);
                }
            }
        }

        private void folder(BoardPreset.MenuEntry entry, int depth) {
            check("label", MenuRules.labelProblem(entry.label(), true, MenuLimits.LABEL_MAX), entry.label());
            if (depth > MenuLimits.FOLDER_DEPTH) {
                throw invalid(where, "폴더 깊이는 " + MenuLimits.FOLDER_DEPTH + " 이하다: " + entry.label());
            }
            if (entry.tabOn() || entry.key() != null || entry.slug() != null) {
                throw invalid(where, "폴더는 mobileTab·key·slug 를 쓰지 않는다: " + entry.label());
            }
            if (entry.autoAddOn()) {
                autoAdd++;
            }
            nodes(entry.children(), depth + 1);
        }

        private void item(BoardPreset.MenuEntry entry, int depth) {
            check("label", MenuRules.labelProblem(entry.label(), false, MenuLimits.LABEL_MAX), entry.label());
            if (depth > MenuLimits.ITEM_DEPTH) {
                throw invalid(where, "항목 깊이는 " + MenuLimits.ITEM_DEPTH + " 이하다");
            }
            if (!entry.children().isEmpty() || entry.autoAddOn() || entry.collapsibleOn() || entry.collapsedOn()) {
                throw invalid(where, "항목은 children·autoAdd·collapsible·collapsed 를 쓰지 않는다");
            }
            if (entry.tabOn()) {
                tabs++;
            }
            // 이름 모양(V258) — LOGO 면 그림 모양을 메뉴 검사기와 같은 규칙으로 본다
            String nameStyle = entry.nameStyle() == null ? MenuLimits.NAME_STYLE_TEXT : entry.nameStyle();
            if (!MenuLimits.NAME_STYLES.contains(nameStyle)) {
                throw invalid(where, "nameStyle 은 TEXT·LOGO 중 하나다: " + nameStyle);
            }
            if (MenuLimits.NAME_STYLE_LOGO.equals(nameStyle) && !MenuRules.nameArtProblems(entry.nameArt()).isEmpty()) {
                throw invalid(where, "이름 그림(nameArt)이 올바르지 않다: " + MenuRules.nameArtProblems(entry.nameArt()).keySet());
            }
            if (BoardPreset.MenuEntry.BUILTIN.equals(entry.type())) {
                MenuBuiltin builtin = MenuBuiltin.of(entry.key()).orElseThrow(() -> invalid(where, "모르는 앱 화면 키다: " + entry.key()));
                if (entry.slug() != null) {
                    throw invalid(where, "앱 화면 항목은 slug 를 쓰지 않는다: " + entry.key());
                }
                if (builtin.loginRequired() && !MenuLimits.isLoginAudience(entry.audienceOrAll())) {
                    throw invalid(where, "로그인 필요 화면은 audience 가 MEMBER·STAFF 여야 한다: " + entry.key());
                }
                if (!linked.add("BUILTIN:" + entry.key())) {
                    throw invalid(where, "같은 앱 화면이 두 번 있다: " + entry.key());
                }
            } else if (BoardPreset.MenuEntry.BOARD.equals(entry.type())) {
                if (entry.key() != null) {
                    throw invalid(where, "게시판 항목은 key 를 쓰지 않는다: " + entry.slug());
                }
                if (entry.slug() == null || !generalSlugs.contains(entry.slug())) {
                    throw invalid(where, "이 프리셋의 일반 게시판 주소가 아니다(소모임 게시판은 메뉴에 둘 수 없다): " + entry.slug());
                }
                if (!linked.add("BOARD:" + entry.slug())) {
                    throw invalid(where, "같은 게시판이 두 번 있다: " + entry.slug());
                }
            } else {
                throw invalid(where, "type 은 FOLDER·BUILTIN·BOARD 중 하나다: " + entry.type());
            }
        }

        private void check(String field, MessageRef problem, String value) {
            if (problem != null) {
                throw invalid(where, field + " 이(가) 메뉴 규칙(" + problem.key() + ")에 맞지 않다: " + value);
            }
        }
    }

    /** 사이트 이름 — 없거나(null), 사이트 설정의 이름 규칙({@link SitePolicy#nameViolation})을 지키는 앞뒤 공백 없는 값이어야 한다 */
    private static void validateSiteName(String presetId, String name) {
        if (name == null) {
            return;
        }
        if (!name.equals(SitePolicy.normalizeName(name))) {
            throw invalid(presetId, "siteName 은 앞뒤 공백 없는 1~" + SitePolicy.NAME_MAX_LENGTH + "자여야 한다");
        }
        SitePolicy.nameViolation(name).ifPresent(reason -> {
            throw invalid(presetId, "siteName: " + reason.key());
        });
    }

    /** 사이트 슬로건 — 없거나(null), 사이트 설정의 슬로건 규칙({@link SitePolicy#taglineViolation})을 지키는 앞뒤 공백 없는 값이어야 한다(설치 트랜잭션의 DB CHECK 에 걸리지 않게) */
    private static void validateSiteTagline(String presetId, String tagline) {
        if (tagline == null) {
            return;
        }
        if (!tagline.equals(SitePolicy.normalizeTagline(tagline))) {
            throw invalid(presetId, "siteTagline 은 앞뒤 공백 없는 1~" + SitePolicy.TAGLINE_MAX_LENGTH + "자여야 한다");
        }
        SitePolicy.taglineViolation(tagline).ifPresent(reason -> {
            throw invalid(presetId, "siteTagline: " + reason.key());
        });
    }

    private static void validateBoard(String presetId, BoardPreset.Board board) {
        String where = presetId + "/" + board.slug();
        if (board.slug() == null || !SLUG.matcher(board.slug()).matches()) {
            throw invalid(presetId, "게시판 주소 형식이 맞지 않다: " + board.slug());
        }
        requireText(where, "name", board.name(), NAME_MAX);
        requireText(where, "nameEn", board.nameEn(), NAME_MAX);
        // 게시판을 만드는 적용(BoardPresetApplier)이 DB CHECK 에 걸리지 않게 값 목록을 미리 본다
        if (board.description() != null && board.description().length() > DESCRIPTION_MAX) {
            throw invalid(where, "description 은 " + DESCRIPTION_MAX + "자 이하여야 한다");
        }
        if (board.layout() != null && !BoardFields.LAYOUTS.contains(board.layout())) {
            throw invalid(where, "layout 은 " + BoardFields.LAYOUTS + " 중 하나여야 한다");
        }
        // 13색 키 또는 #RRGGBB(대문자 — DB CHECK V188 이 대문자만 받는다)
        if (!BoardFields.isColor(board.color()) || !java.util.Objects.equals(board.color(), BoardFields.normalizeColor(board.color()))) {
            throw invalid(where, "color 는 " + BoardFields.COLORS + " 중 하나이거나 #RRGGBB(대문자)여야 한다");
        }
        if (board.kind() != null && !BoardFields.KINDS.contains(board.kind())) {
            throw invalid(where, "kind 는 " + BoardFields.KINDS + " 중 하나여야 한다");
        }
        if (BoardFields.SLUG_RESERVED.contains(board.slug())) {
            throw invalid(where, "쓸 수 없는 게시판 주소다");
        }
        // 소모임 게시판은 설치 때 이 이름의 분류에 잇는다(분류 표의 이름 규칙 — DB CHECK·유일 키에 걸리지 않게)
        String category = board.groupCategoryName();
        if (board.isGroupBoard()) {
            if (GroupCategoryNames.problem(category).isPresent() || !category.equals(GroupCategoryNames.normalize(category))) {
                throw invalid(where, "소모임 게시판은 groupCategoryName 이 앞뒤·겹친 공백 없는 1~" + GroupCategoryNames.NAME_MAX + "자여야 한다");
            }
        } else if (category != null) {
            throw invalid(where, "groupCategoryName 은 소모임 게시판(kind GROUP)만 쓴다");
        }
        if (board.prefixes() == null || board.prefixes().isEmpty()) {
            throw invalid(where, "말머리가 하나도 없다(게시판은 말머리가 하나 이상 있어야 켤 수 있다)");
        }
        Set<String> prefixNames = new HashSet<>();
        for (BoardPreset.Prefix prefix : board.prefixes()) {
            requireText(where, "말머리 이름", prefix.name(), PREFIX_NAME_MAX);
            requireText(where, "말머리 영문 이름", prefix.nameEn(), PREFIX_NAME_MAX);
            if (!prefixNames.add(prefix.name().toLowerCase(Locale.ROOT))) {
                throw invalid(where, "말머리 이름이 겹친다: " + prefix.name());
            }
        }
        // 있는 공통 말머리 키(비우면 옛 형식 — 4개 모두) — 공통 4개 중에서, 겹치지 않게
        if (board.commonPrefixes() != null) {
            Set<String> commonKeys = new HashSet<>();
            for (String key : board.commonPrefixes()) {
                if (!BoardFields.COMMON_PREFIXES.contains(key) || !commonKeys.add(key)) {
                    throw invalid(where, "commonPrefixes 는 " + BoardFields.COMMON_PREFIXES + " 중 겹치지 않는 값이어야 한다: " + key);
                }
            }
        }
    }

    private static void requireText(String where, String field, String value, int max) {
        if (value == null || value.isBlank() || value.length() > max || !value.equals(value.strip())) {
            throw invalid(where, field + " 은(는) 앞뒤 공백 없는 1~" + max + "자여야 한다");
        }
    }

    private static IllegalStateException invalid(String where, String reason) {
        return new IllegalStateException("설치 프리셋이 올바르지 않다 [" + where + "]: " + reason);
    }
}
