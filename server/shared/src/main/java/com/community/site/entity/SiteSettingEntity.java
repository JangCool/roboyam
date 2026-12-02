package com.community.site.entity;

import com.community.site.service.SiteNoticeBars;
import com.community.site.service.SiteThemes;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;

/**
 * 사이트 설정(행이 하나뿐이다, {@code id = 1}) — V4__installation.sql, V5__site_tagline.sql, V12__site_media.sql, V52(테마), V156(공지 띠), V249(로고 보이기 규칙의 평소 로고·성별 묶음 — 로고 그림은 {@link SiteLogoBundleEntity}).
 * 사이트 이름과 공개 주소(서버가 밖으로 내보내는 링크의 기준), 슬로건, 로고·사이트 아이콘·링크 미리보기 이미지, 표시 기본값, 공개 사이트 테마다.
 * 행은 설치 때 처음 생기고, 이후 관리자 앱의 설정 > 일반 화면이 고친다(공개 주소는 그 화면이 건드리지 않는다).
 */
@Entity
@Table(name = "site_settings")
public class SiteSettingEntity {

    /** 행 번호 — 행은 하나뿐이라 항상 1 이다 */
    public static final int ROW_ID = 1;

    /** 표시 기본값의 처음 값(설치 직후) — V12 의 칸 기본값과 같다 */
    public static final String DEFAULT_LANGUAGE = "ko";
    public static final String DEFAULT_ZONE_ID = "Asia/Seoul";
    public static final String DEFAULT_TIME_FORMAT = "H24";
    public static final String DEFAULT_DATE_FORMAT = "YMD_DASH";

    /** 기념일 로고 유형의 「평소 로고에 맞춤」 — V252 의 칸 기본값 */
    public static final String HOLIDAY_STYLE_AUTO = "AUTO";
    /** 기념일 로고 유형의 허용 값 — V252 의 CHECK 와 같다 */
    public static final List<String> HOLIDAY_STYLES = List.of(HOLIDAY_STYLE_AUTO, SiteLogoBundleEntity.STYLE_CHARACTER, SiteLogoBundleEntity.STYLE_WORDMARK);

    @Id
    private Integer id;

    private String siteName;

    private String publicUrl;

    /** 사이트 슬로건(한 줄 소개). 없으면(null) 문구 없음 */
    private String tagline;

    /** 평소 로고 — 로고 묶음({@code site_logo_bundles.id}, V249). 처음 값은 기본 제공 「캐릭터 로고」({@link SiteLogoBundleEntity#CHARACTER_ID}) */
    private Long logoDefaultBundleId;

    /** 성별 규칙 — 로그인한 남성 회원에게 보일 묶음(V249). 없으면(null) 평소 로고 */
    private Long logoMaleBundleId;

    /** 성별 규칙 — 로그인한 여성 회원에게 보일 묶음(V249). 없으면(null) 평소 로고 */
    private Long logoFemaleBundleId;

    /**
     * 기념일 로고 유형(V252) — 기본 제공 기념일 묶음의 두 벌 가운데 어느 쪽을 보일지. {@link #HOLIDAY_STYLE_AUTO}(그 회원에게 평소 보일 로고 — 성별 로고 또는 기본 로고 — 의 벌에 맞춤, 기본) ·
     * {@code CHARACTER}(늘 캐릭터 벌) · {@code WORDMARK}(늘 글자 벌) — 뒤의 둘은 {@link SiteLogoBundleEntity#STYLE_CHARACTER}·{@link SiteLogoBundleEntity#STYLE_WORDMARK} 와 같은 값이다
     */
    private String holidayLogoStyle;

    /** 모바일 상단에서 로고 캐릭터 숨기기(V292 — V293 에서 처음 값을 켰다가 V294 에서 다시 끔) — 켜면 모바일 헤더 로고만 그림의 {@code #wordmark} 보기 자리(글자 부분)로 보인다(menu-logo-side-contract) */
    private boolean logoMobileTextOnly;

    /** 사이트 아이콘의 버전 토큰(저장소 키 {@code site-icon/{버전}/…}). 없으면(null) 기본 아이콘 */
    private String iconToken;

    /** 링크 미리보기 이미지의 버전 토큰(저장소 키 {@code site-og/{버전}/…}). 없으면(null) 기본 이미지 */
    private String ogToken;

    private String displayLanguage;

    private String displayZoneId;

    private String displayTimeFormat;

    private String displayDateFormat;

    /** 공개 사이트 테마 id — 허용 값은 {@link SiteThemes}(서버 코드). 설치 직후는 {@code default} */
    private String theme;

    /** 마지막으로 저장한 운영자(회원 ID). 설치 때는 루트 계정 */
    private Long updatedBy;

    private Instant updatedAt;

    /** 가입·로그인 화면에 약관 「보기」 링크를 보일지(V62, 기본 끔) — docs/features/terms-contract.md */
    private boolean termsLinksVisible;

    /** 공지 띠를 보일지(V156, 기본 켬) — 규칙은 {@link SiteNoticeBars} */
    private boolean noticeBarEnabled;

    /** 공지 띠 출처 {@code BOARD}(slug notice 게시판 최근 글) · {@code CUSTOM}(운영자 문구) */
    private String noticeBarSource;

    /** {@code BOARD} 일 때 차례로 보일 글 수 — 5 또는 10 */
    private int noticeBarBoardCount;

    /** {@code CUSTOM} 문구(없으면 null) — 출처가 {@code BOARD} 여도 지우지 않고 둔다 */
    private String noticeBarCustomText;

    /** {@code CUSTOM} 문구를 누르면 갈 곳(선택, 없으면 null) */
    private String noticeBarCustomLink;

    /** 팝업 여러 창 배치(V165) — {@code HORIZONTAL}(PC 가로로 나란히) · {@code VERTICAL}(위아래로 쌓기). 규칙은 {@code SitePopups} */
    private String popupLayout;

    /** 사이트 소개(V203 — 공개 사이트 푸터 「사이트 소개」 페이지). 서버가 소독한 HTML({@code TermsHtml}), 없으면(null) 소개 없음 */
    private String aboutHtml;

    /** 사이트 소개를 마지막으로 바꾼 때(V203) — 행의 {@code updatedAt} 은 다른 설정 저장에도 바뀐다. 저장한 적 없으면 null */
    private Instant aboutUpdatedAt;

    /** 검색 엔진 소유 확인 코드(V271) — 네이버 {@code naver-site-verification}. 없으면(null) 태그를 넣지 않는다 */
    private String searchVerifyNaver;

    /** 검색 엔진 소유 확인 코드(V271) — 구글 {@code google-site-verification}. 없으면(null) 태그를 넣지 않는다 */
    private String searchVerifyGoogle;

    /** 검색 엔진 소유 확인 코드(V271) — 빙 {@code msvalidate.01}. 없으면(null) 태그를 넣지 않는다 */
    private String searchVerifyBing;

    protected SiteSettingEntity() {
    }

    /** 설치 때 처음 만든다 — 평소 로고는 기본 제공 「캐릭터 로고」, 아이콘·이미지는 없고 표시 기본값은 처음 값이다 */
    public static SiteSettingEntity create(String siteName, String publicUrl, String tagline, long updatedBy, Instant now) {
        SiteSettingEntity setting = new SiteSettingEntity();
        setting.id = ROW_ID;
        setting.siteName = siteName;
        setting.publicUrl = publicUrl;
        setting.tagline = tagline;
        setting.displayLanguage = DEFAULT_LANGUAGE;
        setting.displayZoneId = DEFAULT_ZONE_ID;
        setting.displayTimeFormat = DEFAULT_TIME_FORMAT;
        setting.displayDateFormat = DEFAULT_DATE_FORMAT;
        setting.theme = SiteThemes.DEFAULT;
        // 평소 로고 처음 값 — V249 의 칸 기본값과 같다(기본 제공 「캐릭터 로고」)
        setting.logoDefaultBundleId = SiteLogoBundleEntity.CHARACTER_ID;
        // 기념일 로고 유형 처음 값 — V252 의 칸 기본값과 같다(JPA 가 모든 칸을 넣으므로 여기서도 채운다)
        setting.holidayLogoStyle = HOLIDAY_STYLE_AUTO;
        // 공지 띠 처음 값 — V156 의 칸 기본값과 같다(JPA 가 모든 칸을 넣으므로 여기서도 채운다)
        setting.noticeBarEnabled = true;
        setting.noticeBarSource = SiteNoticeBars.SOURCE_BOARD;
        setting.noticeBarBoardCount = SiteNoticeBars.DEFAULT_BOARD_COUNT;
        // 팝업 배치 처음 값 — V165 의 칸 기본값과 같다
        setting.popupLayout = "HORIZONTAL";
        setting.updatedBy = updatedBy;
        setting.updatedAt = now;
        return setting;
    }

    /** 사이트 이름과 한 줄 소개를 바꾼다(공개 주소는 건드리지 않는다) */
    public void changeBasic(String siteName, String tagline, long operatorId, Instant now) {
        this.siteName = siteName;
        this.tagline = tagline;
        touch(operatorId, now);
    }

    /** 로고 보이기 규칙의 평소 로고·성별 묶음을 바꾼다(묶음이 있는지는 부르는 쪽이 확인했다 — 성별은 null 이면 고르지 않음) */
    public void changeLogoRules(long defaultBundleId, Long maleBundleId, Long femaleBundleId, long operatorId, Instant now) {
        this.logoDefaultBundleId = defaultBundleId;
        this.logoMaleBundleId = maleBundleId;
        this.logoFemaleBundleId = femaleBundleId;
        touch(operatorId, now);
    }

    /** 평소 로고 묶음 — 칸은 NOT NULL 이지만 비어 읽히면 「캐릭터 로고」로 본다 */
    public long getLogoDefaultBundleId() {
        return logoDefaultBundleId == null ? SiteLogoBundleEntity.CHARACTER_ID : logoDefaultBundleId;
    }

    public Long getLogoMaleBundleId() {
        return logoMaleBundleId;
    }

    public Long getLogoFemaleBundleId() {
        return logoFemaleBundleId;
    }

    /** 기념일 로고 유형을 바꾼다(허용 값인지는 부르는 쪽이 확인했다 — 바꾼 사람·때는 함께 부르는 {@link #changeLogoRules} 가 남긴다) */
    public void changeHolidayLogoStyle(String style) {
        this.holidayLogoStyle = style;
    }

    /** 모바일 상단에서 로고 캐릭터 숨기기를 바꾼다 — 같은 값이면 아무것도 바꾸지 않고 false */
    public boolean changeLogoMobileTextOnly(boolean enabled, long operatorId, Instant now) {
        if (this.logoMobileTextOnly == enabled) {
            return false;
        }
        this.logoMobileTextOnly = enabled;
        this.updatedBy = operatorId;
        this.updatedAt = now;
        return true;
    }

    public boolean isLogoMobileTextOnly() {
        return logoMobileTextOnly;
    }

    /** 기념일 로고 유형 — 칸은 NOT NULL 이지만 비어 읽히면 「평소 로고에 맞춤」으로 본다 */
    public String getHolidayLogoStyle() {
        return holidayLogoStyle == null ? HOLIDAY_STYLE_AUTO : holidayLogoStyle;
    }

    /** 사이트 아이콘의 버전을 바꾼다. {@code null} 이면 기본 아이콘으로 되돌린다 */
    public void changeIconToken(String token, long operatorId, Instant now) {
        this.iconToken = token;
        touch(operatorId, now);
    }

    /** 링크 미리보기 이미지의 버전을 바꾼다. {@code null} 이면 기본 이미지로 되돌린다 */
    public void changeOgToken(String token, long operatorId, Instant now) {
        this.ogToken = token;
        touch(operatorId, now);
    }

    /** 표시 기본값을 바꾼다(값 검사는 부르는 쪽이 끝냈다) */
    public void changeDisplay(String language, String zoneId, String timeFormat, String dateFormat, long operatorId, Instant now) {
        this.displayLanguage = language;
        this.displayZoneId = zoneId;
        this.displayTimeFormat = timeFormat;
        this.displayDateFormat = dateFormat;
        touch(operatorId, now);
    }

    /** 공개 사이트 테마를 바꾼다(값 검사는 부르는 쪽이 끝냈다) */
    public void changeTheme(String theme, long operatorId, Instant now) {
        this.theme = theme;
        touch(operatorId, now);
    }

    /** 약관 「보기」 링크 표시를 바꾼다 */
    public void changeTermsLinksVisible(boolean visible, long operatorId, Instant now) {
        this.termsLinksVisible = visible;
        touch(operatorId, now);
    }

    /** 공지 띠 설정을 통째로 바꾼다(값 검사·정리는 부르는 쪽이 끝냈다) */
    public void changeNoticeBar(boolean enabled, String source, int boardCount, String customText, String customLink, long operatorId, Instant now) {
        this.noticeBarEnabled = enabled;
        this.noticeBarSource = source;
        this.noticeBarBoardCount = boardCount;
        this.noticeBarCustomText = customText;
        this.noticeBarCustomLink = customLink;
        touch(operatorId, now);
    }

    /** 팝업 여러 창 배치를 바꾼다(값 검사는 부르는 쪽이 끝냈다) */
    public void changePopupLayout(String layout, long operatorId, Instant now) {
        this.popupLayout = layout;
        touch(operatorId, now);
    }

    /** 사이트 소개를 바꾼다(소독·빈 값 정리는 부르는 쪽이 끝냈다 — null 이면 소개 없음) */
    public void changeAbout(String html, long operatorId, Instant now) {
        this.aboutHtml = html;
        this.aboutUpdatedAt = now;
        touch(operatorId, now);
    }

    /** 검색 엔진 소유 확인 코드 셋을 통째로 바꾼다(검사·빈 값 정리는 부르는 쪽이 끝냈다 — null 이면 그 태그를 넣지 않는다) */
    public void changeSearchVerification(String naver, String google, String bing, long operatorId, Instant now) {
        this.searchVerifyNaver = naver;
        this.searchVerifyGoogle = google;
        this.searchVerifyBing = bing;
        touch(operatorId, now);
    }

    public String getSearchVerifyNaver() {
        return searchVerifyNaver;
    }

    public String getSearchVerifyGoogle() {
        return searchVerifyGoogle;
    }

    public String getSearchVerifyBing() {
        return searchVerifyBing;
    }

    /** 사이트 소개 HTML(소독된 것). 없으면 null */
    public String getAboutHtml() {
        return aboutHtml;
    }

    /** 사이트 소개를 마지막으로 바꾼 때. 저장한 적 없으면 null */
    public Instant getAboutUpdatedAt() {
        return aboutUpdatedAt;
    }

    /** 팝업 여러 창 배치 — {@code HORIZONTAL} · {@code VERTICAL} */
    public String getPopupLayout() {
        return popupLayout;
    }

    private void touch(long operatorId, Instant now) {
        this.updatedBy = operatorId;
        this.updatedAt = now;
    }

    public Integer getId() {
        return id;
    }

    public String getSiteName() {
        return siteName;
    }

    public String getPublicUrl() {
        return publicUrl;
    }

    public String getTagline() {
        return tagline;
    }

    public String getIconToken() {
        return iconToken;
    }

    public String getOgToken() {
        return ogToken;
    }

    public String getDisplayLanguage() {
        return displayLanguage;
    }

    public String getDisplayZoneId() {
        return displayZoneId;
    }

    public String getDisplayTimeFormat() {
        return displayTimeFormat;
    }

    public String getDisplayDateFormat() {
        return displayDateFormat;
    }

    public String getTheme() {
        return theme;
    }

    public Long getUpdatedBy() {
        return updatedBy;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public boolean isTermsLinksVisible() {
        return termsLinksVisible;
    }

    public boolean isNoticeBarEnabled() {
        return noticeBarEnabled;
    }

    public String getNoticeBarSource() {
        return noticeBarSource;
    }

    public int getNoticeBarBoardCount() {
        return noticeBarBoardCount;
    }

    public String getNoticeBarCustomText() {
        return noticeBarCustomText;
    }

    public String getNoticeBarCustomLink() {
        return noticeBarCustomLink;
    }
}
