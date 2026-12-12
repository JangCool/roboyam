package com.community.menu.service;

import com.community.menu.dto.MenuNameArt;
import com.community.menu.dto.MenuNode;
import com.community.menu.target.BoardMenuTargetResolver;
import com.community.menu.target.MenuTargetRegistry;
import com.community.menu.target.MenuTargetResolver;
import com.community.menu.target.MenuValidationContext;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.message.MessageRef;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 공개 메뉴 트리 검사·정리 — admin-web {@code UtilMenu.validate} 와 같은 규칙. 위반을 <b>칸별로 모아</b> 400 {@code VALIDATION} 으로 던진다
 * (칸 경로 {@code nodes[1].children[2].label}, 트리 전체 문제는 {@code nodes}).
 *
 * <ul>
 *   <li>폴더: 이름 필수 · 깊이 ≤ 3({@code kind}) · 자동 추가는 {@code SIDE} 그룹만({@code autoAdd}). 접힌 채 시작은 접기를 켰을 때만 남긴다.
 *       선택 연결({@code targetType} 이 비면 연결 없음 — 연결 칸과 {@code linkClick} 을 버린다)은 항목과 같은 리졸버 정리·검사를 거치되
 *       「그룹 안에서 한 번」 중복 규칙에 세지 않고 로그인 필요 화면의 보이는 대상 규칙도 걸지 않는다. 화면이 모르는 유형은 400({@code targetType}),
 *       {@code linkClick} 은 빠지면 {@code NAVIGATE_OPEN}, 목록 밖은 400({@code linkClick}).</li>
 *   <li>항목: 하위 노드 금지({@code children}) · 깊이 ≤ 4({@code kind}) · 모바일 탭은 {@code SIDE} 그룹만({@code mobileTab}) · 유형별 검사는 리졸버
 *       (이름 필수 여부·대상·주소·로그인 필요 화면의 보이는 대상) · 게시판·앱 화면은 그룹 안에서 한 번.
 *       모르는 유형은 유형 코드 모양·이름 길이만 보고 나머지 칸은 받은 그대로 보존한다.</li>
 *   <li>공통: 영문명 · 보이는 대상 값 · {@code GRADE_MIN} 의 등급(등급 목록에 있는 키) · 글자 색({@code textColor} — 비면 기본, 12색 키 또는 {@code #RRGGBB}
 *       대문자로) · 배지({@code badge} — 앞뒤 공백 정리, 비면 없음, 4자까지, 제어 문자 금지).</li>
 *   <li>이름 모양(V258, 항목만): {@code nameStyle} 은 빠지면 {@code TEXT}, 목록 밖은 400({@code nameStyle}). {@code LOGO} 면 그림 필수({@code nameArt})·모양 검사
 *       ({@code nameArt.d}·{@code .w}·{@code .h}·{@code .em}·{@code .sw} — {@link MenuRules#nameArtProblems}), {@code TEXT} 면 그림을 버린다. 폴더는 늘 {@code TEXT}(받은 값은 버린다).</li>
 *   <li>아이콘(V306 {@code icon}): 항목 · 폴더(V339) — 고정 목록({@link MenuItemIcons#ALL}) 이름(비면 없음, 대소문자 무관)이 아니면 400({@code icon}).</li>
 *   <li>점 색(V303 {@code dotColor}): 항목만 — 값 규칙은 글자 색과 같고(비면 없음, 13색 키 또는 {@code #RRGGBB}) 틀리면 400({@code dotColor}). 폴더에 온 값은 버린다.</li>
 *   <li>로고 옆 순서(V291 {@code logoOrder}, menu-logo-side-contract): 최상위 항목만 — 폴더·폴더 안 항목에 값이 오면 400({@code logoOrder}), 1 미만도 400.
 *       한 묶음에 {@link MenuLimits#LOGO_SIDE_MAX}개까지(넘으면 {@code nodes}). 통과하면 (logoOrder, 트리 차례)로 1..n 으로 다시 매긴다.</li>
 *   <li>트리: 노드 ≤ 80 · 모바일 탭 ≤ 10 · 자동 추가 폴더 하나 — 새로 켠 폴더가 하나면 이미 켜져 있던 것을 끄고, 새로 켠 것이 둘 이상이면 400.</li>
 *   <li>바로가기({@code shortcut}, menu-shortcut-contract): {@code BOARD} 항목만({@code targetType}) · 모바일 탭 없음({@code mobileTab}) ·
 *       「그룹 안에서 한 번」에 세지 않는다(진짜 자리끼리만). 칸 {@code targetId} 에 — 같은 그룹에 같은 게시판의 진짜 자리가 없음({@code SHORTCUT_ORIGIN_MISSING}) ·
 *       최상위(폴더 밖) · 진짜 자리와 같은 폴더이거나 같은 폴더에 같은 게시판 바로가기가 앞에 이미 있음({@code SHORTCUT_SAME_FOLDER}, 뒤의 것에만).
 *       폴더의 {@code shortcut} 은 버린다.</li>
 * </ul>
 */
@Component
public class MenuTreeValidator {

    /** 최상위 목록의 경로 */
    private static final String ROOT = "nodes";

    /** 바로가기 자리 오류를 거는 칸 — {@code BOARD} 의 대상 칸 */
    private static final String TARGET_FIELD = "targetId";

    private final MenuTargetRegistry registry;

    public MenuTreeValidator(MenuTargetRegistry registry) {
        this.registry = registry;
    }

    /**
     * @param nodes         요청 트리(ID 는 부르는 쪽이 정리했다)
     * @param storedAutoAdd 지금 저장된 노드 ID → 자동 추가 켜짐(새로 켠 폴더 판정). 미리보기는 빈 맵
     * @return 정리한 트리(이름 다듬기·안 쓰는 칸 비우기·자동 추가 하나로)
     */
    public List<MenuNode> validate(List<MenuNode> nodes, MenuValidationContext context, Map<Long, Boolean> storedAutoAdd) {
        Walk walk = new Walk(context);
        List<MenuNode> out = walk.nodes(nodes == null ? List.of() : nodes, ROOT, 1);
        walk.shortcuts();

        if (MenuNode.count(out) > MenuLimits.NODES) {
            walk.errors.putIfAbsent("nodes", new MessageRef("menu.tree.nodesLimit", String.valueOf(MenuLimits.NODES)));
        }
        if (walk.tabs > MenuLimits.MOBILE_TABS) {
            walk.errors.putIfAbsent("nodes", new MessageRef("menu.tree.tabsLimit", String.valueOf(MenuLimits.MOBILE_TABS)));
        }
        if (walk.logoSide > MenuLimits.LOGO_SIDE_MAX) {
            walk.errors.putIfAbsent("nodes", new MessageRef("menu.tree.logoSideLimit", String.valueOf(MenuLimits.LOGO_SIDE_MAX)));
        }
        List<MenuNode> fresh = walk.autoAddFolders.stream().filter(f -> f.id() == null || !Boolean.TRUE.equals(storedAutoAdd.get(f.id()))).toList();
        if (fresh.size() > 1 || (fresh.isEmpty() && walk.autoAddFolders.size() > 1)) {
            walk.errors.putIfAbsent("nodes", new MessageRef("menu.tree.autoAddMulti"));
        }
        if (!walk.errors.isEmpty()) {
            throw new ValidationException(walk.errors);
        }
        if (walk.autoAddFolders.size() > 1) {
            MenuNode keep = fresh.get(0);
            out = keepOnlyAutoAdd(out, keep);
        }
        return renumberLogoOrder(out);
    }

    /** 로고 옆 순서를 (logoOrder, 트리 차례)로 줄 세워 1..n 으로 다시 매긴다 — 빈 번호·같은 번호도 받는다. 최상위 항목만 값을 가진다(검사를 마친 트리) */
    private static List<MenuNode> renumberLogoOrder(List<MenuNode> nodes) {
        List<Integer> marked = new ArrayList<>();
        for (int i = 0; i < nodes.size(); i++) {
            if (nodes.get(i).logoOrder() != null) {
                marked.add(i);
            }
        }
        if (marked.isEmpty()) {
            return nodes;
        }
        marked.sort(java.util.Comparator.<Integer>comparingInt(i -> nodes.get(i).logoOrder()).thenComparingInt(i -> i));
        List<MenuNode> out = new ArrayList<>(nodes);
        for (int rank = 0; rank < marked.size(); rank++) {
            int index = marked.get(rank);
            out.set(index, nodes.get(index).withLogoOrder(rank + 1));
        }
        return out;
    }

    /** 자동 추가를 {@code keep} 폴더 하나로 — 나머지 폴더는 끈다 */
    private static List<MenuNode> keepOnlyAutoAdd(List<MenuNode> nodes, MenuNode keep) {
        List<MenuNode> out = new ArrayList<>();
        for (MenuNode node : nodes) {
            if (!node.isFolder()) {
                out.add(node);
                continue;
            }
            MenuNode folder = node.autoAdd() && node != keep ? node.withAutoAdd(false) : node;
            out.add(folder.withChildren(keepOnlyAutoAdd(node.children(), keep)));
        }
        return out;
    }

    private final class Walk {

        final Map<String, MessageRef> errors = new LinkedHashMap<>();
        final Set<String> linked = new HashSet<>();
        final List<MenuNode> autoAddFolders = new ArrayList<>();
        /** 게시판 항목의 자리(트리 차례) — 바로가기 규칙({@link #shortcuts}) */
        final List<BoardPlace> boardPlaces = new ArrayList<>();
        final MenuValidationContext context;
        final boolean side;
        int tabs;
        /** 로고 옆 순서가 있는 최상위 항목 수 */
        int logoSide;

        Walk(MenuValidationContext context) {
            this.context = context;
            this.side = MenuLimits.isSide(context.placement());
        }

        List<MenuNode> nodes(List<MenuNode> nodes, String prefix, int depth) {
            List<MenuNode> out = new ArrayList<>();
            for (int i = 0; i < nodes.size(); i++) {
                String path = prefix + "[" + i + "]";
                MenuFieldErrors fieldErrors = new MenuFieldErrors(path, errors);
                MenuNode node = nodes.get(i);
                if (node == null || (!node.isFolder() && !node.isItem())) {
                    fieldErrors.add("kind", new MessageRef("menu.node.kind"));
                    continue;
                }
                String audience = node.audience();
                // List.of 는 contains(null) 에 NullPointerException 을 던진다 — 빠진 값은 400(관리자 QA 2026-11-17 F-3)
                if (audience == null || !MenuLimits.AUDIENCES.contains(audience)) {
                    fieldErrors.add("audience", new MessageRef("menu.audience.choice"));
                }
                String minGrade = null;
                if ("GRADE_MIN".equals(audience)) {
                    minGrade = MenuRules.stripToNull(node.minGrade());
                    if (minGrade == null) {
                        fieldErrors.add("minGrade", new MessageRef("menu.grade.required"));
                    } else if (!context.gradeKeys().contains(minGrade)) {
                        fieldErrors.add("minGrade", new MessageRef("menu.grade.unknown"));
                    }
                }
                fieldErrors.add("nameEn", MenuRules.nameEnProblem(node.nameEn()));
                String label = MenuRules.stripToNull(node.label());
                String nameEn = MenuRules.stripToNull(node.nameEn());
                String divider = node.divider() == null ? MenuNode.DIVIDER_NONE : node.divider();
                if (!MenuLimits.DIVIDERS.contains(divider)) {
                    fieldErrors.add("divider", new MessageRef("menu.divider.choice"));
                }
                // 글자 색·굵게·배지(V186) — 폴더·항목 모두
                String textColor = MenuRules.normalizeTextColor(node.textColor());
                fieldErrors.add("textColor", MenuRules.textColorProblem(textColor));
                fieldErrors.add("badge", MenuRules.badgeProblem(node.badge()));
                // 점 색(V303) — 항목만(폴더는 버린다). 값 규칙·오류는 글자 색과 같다
                String dotColor = node.isFolder() ? null : MenuRules.normalizeTextColor(node.dotColor());
                fieldErrors.add("dotColor", MenuRules.textColorProblem(dotColor) == null ? null : new MessageRef("menu.dotColor.invalid"));
                // 아이콘(V306) — 항목 · 폴더(V339, 그룹 이름 앞 그림). 고정 목록(MenuItemIcons) 밖이면 400
                String icon = MenuItemIcons.normalize(node.icon());
                fieldErrors.add("icon", MenuItemIcons.allowed(icon) ? null : new MessageRef("menu.icon.invalid"));
                String badge = MenuRules.stripToNull(node.badge());
                // 로고 옆 순서(V291) — 최상위 항목만, 1 이상. 정리(1..n 다시 매기기)는 트리를 다 본 뒤 validate 에서
                Integer logoOrder = node.logoOrder();
                if (logoOrder != null) {
                    if (node.isFolder() || depth != 1) {
                        fieldErrors.add("logoOrder", new MessageRef("menu.logoOrder.topLevel"));
                        logoOrder = null;
                    } else if (logoOrder < 1) {
                        fieldErrors.add("logoOrder", new MessageRef("menu.logoOrder.min"));
                        logoOrder = null;
                    } else {
                        logoSide++;
                    }
                }
                if (node.isFolder()) {
                    // 글자 색은 폴더를 만들 때 붙인다 — 자동 추가 하나로 줄이기(keepOnlyAutoAdd)가 폴더를 같은 객체로 찾는다
                    out.add(folder(node, path, depth, fieldErrors, label, nameEn, audience, minGrade, divider, textColor, badge, MenuItemIcons.allowed(icon) ? icon : null));
                } else {
                    // 이름 모양·그림(V258) — 항목만. LOGO 면 그림 필수·모양 검사, TEXT 면 그림을 버린다
                    String nameStyle = node.nameStyle() == null ? MenuNode.NAME_STYLE_TEXT : node.nameStyle();
                    MenuNameArt nameArt = null;
                    if (!MenuLimits.NAME_STYLES.contains(nameStyle)) {
                        fieldErrors.add("nameStyle", new MessageRef("menu.nameStyle.choice"));
                    } else if (MenuNode.NAME_STYLE_LOGO.equals(nameStyle)) {
                        MenuRules.nameArtProblems(node.nameArt()).forEach(fieldErrors::add);
                        nameArt = MenuRules.normalizeNameArt(node.nameArt());
                    }
                    out.add(item(node, path, prefix, depth, fieldErrors, label, nameEn, audience, minGrade)
                            .withDivider(divider).withStyle(textColor, node.bold(), badge)
                            .withNameArt(nameArt == null ? MenuNode.NAME_STYLE_TEXT : MenuNode.NAME_STYLE_LOGO, nameArt)
                            .withLogoOrder(logoOrder).withDotColor(dotColor).withIcon(MenuItemIcons.allowed(icon) ? icon : null));
                }
            }
            return out;
        }

        private MenuNode folder(MenuNode node, String path, int depth, MenuFieldErrors fieldErrors, String label, String nameEn, String audience,
                                String minGrade, String divider, String textColor, String badge, String icon) {
            fieldErrors.add("label", MenuRules.labelProblem(node.label(), true, MenuLimits.LABEL_MAX));
            if (depth > MenuLimits.FOLDER_DEPTH) {
                fieldErrors.add("kind", new MessageRef("menu.node.folderDepth", String.valueOf(MenuLimits.FOLDER_DEPTH)));
            }
            if (node.autoAdd() && !side) {
                fieldErrors.add("autoAdd", new MessageRef("menu.autoAdd.side"));
            }
            MenuNode link = folderLink(node, path, audience, fieldErrors);
            String linkClick = null;
            if (link != null) {
                linkClick = node.linkClick() == null ? MenuNode.LINK_CLICK_NAVIGATE_OPEN : node.linkClick();
                if (!MenuLimits.LINK_CLICKS.contains(linkClick)) {
                    fieldErrors.add("linkClick", new MessageRef("siteThemeMenu.choice"));
                }
            }
            List<MenuNode> children = nodes(node.children(), path + ".children", depth + 1);
            MenuNode folder = new MenuNode(node.id(), MenuNode.FOLDER, label, nameEn, node.visible(), audience, minGrade, node.collapsible(),
                    node.collapsible() && node.collapsed(), side && node.autoAdd(), link == null ? null : link.targetType(),
                    link == null ? null : link.targetId(), link == null ? null : link.targetKey(), link == null ? null : link.settings(), false, children,
                    divider, linkClick).withStyle(textColor, node.bold(), badge).withIcon(icon);
            if (folder.autoAdd()) {
                autoAddFolders.add(folder);
            }
            return folder;
        }

        /**
         * 폴더의 선택 연결 — 항목과 같은 리졸버로 정리·검사하고 정리한 연결 칸(유형·ID·키·설정)을 가진 노드를 돌려준다. 연결이 없으면 null.
         * 「그룹 안에서 한 번」 중복에 세지 않고, 리졸버가 거는 보이는 대상 문제({@code audience} — 로그인 필요 화면)는 폴더에 걸지 않는다.
         */
        private MenuNode folderLink(MenuNode node, String path, String audience, MenuFieldErrors fieldErrors) {
            String type = MenuRules.stripToNull(node.targetType());
            if (type == null) {
                return null;
            }
            MenuTargetResolver resolver = registry.find(type).orElse(null);
            if (resolver == null) {
                // 폴더 연결은 화면이 아는 유형만 저장한다(모르는 유형 보존은 항목만)
                fieldErrors.add("targetType", new MessageRef("menu.target.type"));
                return null;
            }
            MenuNode base = new MenuNode(node.id(), MenuNode.ITEM, null, null, true, audience, null, false, false, false, type, node.targetId(),
                    node.targetKey(), node.settings(), false, List.of());
            MenuNode link = resolver.normalize(base);
            Map<String, MessageRef> found = new LinkedHashMap<>();
            resolver.validate(link, context, new MenuFieldErrors(path, found));
            String audienceField = path + ".audience";
            found.forEach((field, message) -> {
                if (!field.equals(audienceField)) {
                    errors.putIfAbsent(field, message);
                }
            });
            return link;
        }

        private MenuNode item(MenuNode node, String path, String prefix, int depth, MenuFieldErrors fieldErrors, String label, String nameEn, String audience,
                              String minGrade) {
            boolean shortcut = node.shortcut();
            if (shortcut) {
                if (!BoardMenuTargetResolver.TYPE.equals(MenuRules.stripToNull(node.targetType()))) {
                    fieldErrors.add("targetType", new MessageRef("menu.shortcut.board"));
                }
                if (node.mobileTab()) {
                    fieldErrors.add("mobileTab", new MessageRef("menu.shortcut.mobileTab"));
                }
            }
            if (!node.children().isEmpty()) {
                fieldErrors.add("children", new MessageRef("menu.node.children"));
            }
            if (depth > MenuLimits.ITEM_DEPTH) {
                fieldErrors.add("kind", new MessageRef("menu.node.itemDepth", String.valueOf(MenuLimits.ITEM_DEPTH)));
            }
            if (node.mobileTab() && !side) {
                fieldErrors.add("mobileTab", new MessageRef("menu.mobileTab.side"));
            }
            String type = MenuRules.stripToNull(node.targetType());
            MenuNode base = new MenuNode(node.id(), MenuNode.ITEM, label, nameEn, node.visible(), audience, minGrade, false, false, false, type, node.targetId(),
                    node.targetKey(), node.settings(), side && node.mobileTab(), List.of());
            MenuTargetResolver resolver = registry.find(type).orElse(null);
            MenuNode item;
            if (resolver != null) {
                item = resolver.normalize(base);
                fieldErrors.add("label", MenuRules.labelProblem(node.label(), resolver.labelRequired(), MenuLimits.LABEL_MAX));
                resolver.validate(item, context, fieldErrors);
                String linkId = resolver.linkId(item);
                // 「그룹 안에서 한 번」은 진짜 자리끼리만 — 바로가기는 세지 않는다
                if (linkId != null && !shortcut && !linked.add(linkId)) {
                    fieldErrors.add(resolver.targetField(), new MessageRef("menu.target.duplicate"));
                }
            } else {
                // 모르는 유형 — 받은 그대로 보존한다(유형 코드 모양·칸 크기만 본다)
                item = base;
                if (type == null || !MenuLimits.TARGET_TYPE.matcher(type).matches()) {
                    fieldErrors.add("targetType", new MessageRef("menu.target.type"));
                }
                fieldErrors.add("label", MenuRules.labelProblem(node.label(), false, MenuLimits.LABEL_MAX));
                if (node.targetId() != null && node.targetId().length() > MenuLimits.TARGET_VALUE_MAX) {
                    fieldErrors.add("targetId", new MessageRef("menu.target.length", String.valueOf(MenuLimits.TARGET_VALUE_MAX)));
                }
                if (node.targetKey() != null && node.targetKey().length() > MenuLimits.TARGET_VALUE_MAX) {
                    fieldErrors.add("targetKey", new MessageRef("menu.target.length", String.valueOf(MenuLimits.TARGET_VALUE_MAX)));
                }
            }
            if (item.mobileTab()) {
                tabs++;
            }
            if (shortcut) {
                item = item.withShortcut(BoardMenuTargetResolver.TYPE.equals(type));
            }
            if (BoardMenuTargetResolver.TYPE.equals(type) && item.targetId() != null) {
                boardPlaces.add(new BoardPlace(path, prefix, item.targetId(), item.shortcut()));
            }
            return item;
        }

        /**
         * 바로가기의 자리 규칙(트리 전체를 본 뒤) — admin-web {@code UtilMenu.validate} 와 같은 차례: 진짜 자리 없음 → 최상위 → 같은 폴더.
         * 게시판의 진짜 자리는 트리 차례로 첫 번째 진짜 항목이고, 같은 폴더의 같은 게시판 바로가기는 첫 번째 것만 통과한다.
         */
        void shortcuts() {
            Map<String, String> originParent = new HashMap<>();
            for (BoardPlace place : boardPlaces) {
                if (!place.shortcut()) {
                    originParent.putIfAbsent(place.boardId(), place.parent());
                }
            }
            Set<String> firstInFolder = new HashSet<>();
            for (BoardPlace place : boardPlaces) {
                if (!place.shortcut()) {
                    continue;
                }
                MenuFieldErrors fieldErrors = new MenuFieldErrors(place.path(), errors);
                String origin = originParent.get(place.boardId());
                boolean first = firstInFolder.add(place.parent() + "|" + place.boardId());
                if (origin == null) {
                    fieldErrors.add(TARGET_FIELD, new MessageRef("menu.shortcut.originMissing"));
                } else if (ROOT.equals(place.parent())) {
                    fieldErrors.add(TARGET_FIELD, new MessageRef("menu.shortcut.topLevel"));
                } else if (origin.equals(place.parent()) || !first) {
                    fieldErrors.add(TARGET_FIELD, new MessageRef("menu.shortcut.sameFolder"));
                }
            }
        }
    }

    /**
     * 게시판 항목 하나의 자리
     *
     * @param path   노드 경로({@code nodes[1].children[2]})
     * @param parent 들어 있는 목록의 경로 — 폴더마다 다르고 최상위는 {@link #ROOT}
     */
    private record BoardPlace(String path, String parent, String boardId, boolean shortcut) {
    }
}
