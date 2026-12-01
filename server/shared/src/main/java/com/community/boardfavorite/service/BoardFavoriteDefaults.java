package com.community.boardfavorite.service;

import com.community.menu.dto.MenuViewer;
import com.community.menu.dto.response.MenuResponse;
import com.community.menu.entity.MenuSetEntity;
import com.community.menu.service.MenuLimits;
import com.community.menu.service.MenuSales;
import com.community.menu.service.MenuSnapshots;
import com.community.menu.service.MenuTreeStore;
import com.community.menu.service.MenuViewComposer;
import com.community.menu.repository.master.MenuSetRepository;
import com.community.menu.target.MenuResolveContext;
import com.community.site.entity.SiteSettingEntity;
import com.community.site.entity.SiteThemeMenuEntity;
import com.community.site.repository.master.SiteSettingRepository;
import com.community.site.repository.master.SiteThemeMenuRepository;
import com.community.site.service.SiteThemeMenus;
import com.community.site.service.SiteThemes;
import com.community.user.entity.ProfileEntity;
import com.community.user.repository.master.ProfileRepository;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 기본 즐겨찾기 — 기본 즐겨찾기 그룹 읽기와 <b>가입 때 기본 목록 넣기</b>(board-favorites-contract 「API」).
 *
 * <ul>
 *   <li>기본 즐겨찾기 그룹 = 지금 테마의 메뉴 설정 {@code barGroupIds}(관리자 「기본 즐겨찾기 그룹」, 예전 「상단 띠에 둘 그룹」). 저장한 적 없는 테마는 빈 목록 → 첫 최상위 그룹
 *       ({@link BoardFavoriteRules#defaults}).</li>
 *   <li>가입 때({@link #seedNewMember}): 회원을 만든 트랜잭션 안에서 부른다 — 이메일 가입·운영자 회원 계정 새로 만들기({@code MemberSignupWriter#create})와 소셜 가입
 *       ({@code SocialAccountWriter#createMember}). 막 가입한 회원은 운영진(게시판 담당)도 성인 확인도 아니므로 보는 사람 = 「회원 · 기본 등급 서열 · 성인 아님」으로
 *       공개 메뉴 {@code main} 을 조립해(공개 {@code GET /api/menu} 와 같은 조립기 {@link MenuViewComposer}) 기본 목록을 고른다. 가입은 드물어 메뉴 캐시를 쓰지 않는다.</li>
 *   <li>기능 이전에 가입한 회원·AI 회원처럼 이 길을 거치지 않은 회원은 첫 조회 때 채운다(api {@code BoardFavoriteService} — 그 사람 기준 공개 메뉴).</li>
 * </ul>
 */
@Component
public class BoardFavoriteDefaults {

    private static final Logger log = LoggerFactory.getLogger(BoardFavoriteDefaults.class);

    private final SiteSettingRepository settings;
    private final SiteThemeMenuRepository themeMenus;
    private final MenuSetRepository sets;
    private final MenuTreeStore store;
    private final MenuSnapshots snapshots;
    private final MenuViewComposer composer;
    private final MenuSales sales;
    private final ProfileRepository profiles;
    private final BoardFavoriteWriter writer;

    public BoardFavoriteDefaults(SiteSettingRepository settings, SiteThemeMenuRepository themeMenus, MenuSetRepository sets, MenuTreeStore store,
                                 MenuSnapshots snapshots, MenuViewComposer composer, MenuSales sales, ProfileRepository profiles, BoardFavoriteWriter writer) {
        this.settings = settings;
        this.themeMenus = themeMenus;
        this.sets = sets;
        this.store = store;
        this.snapshots = snapshots;
        this.composer = composer;
        this.sales = sales;
        this.profiles = profiles;
        this.writer = writer;
    }

    /** 지금 테마의 기본 즐겨찾기 그룹 ID(공개 메뉴 main 의 최상위 그룹 ID) — 비면 첫 그룹 폴백 */
    @Transactional(readOnly = true)
    public List<String> barGroupIds() {
        String theme = SiteThemes.normalize(settings.findById(SiteSettingEntity.ROW_ID).map(SiteSettingEntity::getTheme).orElse(null));
        return themeMenus.findById(theme).map(SiteThemeMenuEntity::toMenu).orElseGet(() -> SiteThemeMenus.initialOf(theme)).barGroupIds();
    }

    /**
     * 막 만든 회원에게 기본 목록을 넣는다 — 회원·프로필을 넣은 트랜잭션 안에서 부른다(같이 커밋·롤백). 기본 목록이 비면(메뉴가 꺼졌거나 게시판이 없음) 넣지 않고 첫 조회에 맡긴다.
     */
    @Transactional
    public void seedNewMember(long userId) {
        MenuResponse menu = newMemberMenu(userId);
        boolean seeded = writer.seedIfAbsent(userId, BoardFavoriteRules.defaults(menu, barGroupIds()));
        log.debug("가입 기본 즐겨찾기 userId={} seeded={}", userId, seeded);
    }

    /** 막 가입한 회원이 보는 공개 메뉴 main — 꺼졌거나 없으면 빈 트리 */
    private MenuResponse newMemberMenu(long userId) {
        MenuSetEntity set = sets.findById(MenuLimits.MAIN_SET).orElse(null);
        if (set == null || !set.isEnabled()) {
            return new MenuResponse(List.of(), List.of(), "0");
        }
        Map<String, Integer> levels = MenuSnapshots.levels(snapshots.grades());
        Integer level = profiles.findById(userId).map(ProfileEntity::getGradeKey).map(levels::get).orElse(null);
        MenuViewer viewer = new MenuViewer(MenuViewer.MEMBER, level, false);
        MenuResolveContext context = new MenuResolveContext(snapshots.boards(), levels, sales.enabled(), viewer, snapshots.pages());
        return composer.compose(store.load(set.getSetKey()), MenuLimits.isSide(set.getPlacement()), context, Long.toString(set.getVersion()));
    }
}
