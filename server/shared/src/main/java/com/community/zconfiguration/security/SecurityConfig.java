package com.community.zconfiguration.security;

import com.community.installation.config.InstallationGuardFilter;
import com.community.installation.service.InstallationState;
import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.exception.ErrorCode;
import com.community.zconfiguration.exception.ErrorResponseWriter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.savedrequest.NullRequestCache;

/**
 * 보안 설정 — 공개 사이트(api)와 관리자 앱(admin)이 같이 쓴다.
 * <ul>
 *   <li>로그인은 Spring 의 기본 로그인 폼이 아니라 {@code POST /api/auth/login}(관리자 앱은 {@code POST /api/admin/auth/login}) 컨트롤러가 직접 확인하고 세션에 로그인 상태를 저장한다
 *       ({@link #securityContextRepository()} — 컨트롤러와 필터가 같은 저장소를 쓴다). 기본 로그인 폼·HTTP Basic·로그아웃 필터는 끈다.</li>
 *   <li>CSRF 는 쿠키(XSRF-TOKEN) + 헤더(X-XSRF-TOKEN) 방식이다(SPA). 쿠키는 어느 응답에서든 내려간다(설치 마법사는 {@code status} 응답이, 설치 뒤에는
 *       {@code GET /api/auth/me} 가 첫 쿠키다).</li>
 *   <li>설치 전에는 {@code /api/**} 중 설치 마법사만 열려 있고 나머지는 503 NOT_INSTALLED 다({@link InstallationGuardFilter} — CSRF 검사 앞).</li>
 *   <li>로그인 없이 쓰는 구간: {@code /api/system/installation/**}(토큰·설치 상태 검사는 서비스가 한다), {@code GET /api/auth/me}·{@code /api/auth/providers}·{@code /api/site/info}·{@code /api/site/theme}·{@code /api/site/notice-bar}·{@code /api/site/popups}·{@code /api/display/effective},
 *       {@code POST /api/auth/login}·{@code /api/auth/logout}, 소셜 로그인 {@code /api/auth/social/*}(시작·콜백·가입 대기·가입 완료). 그 밖의 {@code /api/**}(인증 메일 재발송 포함)는 인증이 필요하다 —
 *       인증이 없으면 JSON {@code 401 UNAUTHENTICATED}. 화면(정적 파일)·actuator 는 연다.</li>
 *   <li>오류는 JSON 으로 답한다(화면이 HTML 오류 페이지를 받지 않게). CSRF 거절은 {@code 403 CSRF_INVALID}.</li>
 *   <li>보안 헤더는 Spring 기본값이고 프레임만 {@link FrameHeaderWriter} 가 붙인다 — 늘 {@code X-Frame-Options: DENY}, 앱의 {@link FrameAncestorsPolicy} 가 허락한 응답만
 *       그 대신 {@code Content-Security-Policy: frame-ancestors …}(공개 사이트의 관리자 미리보기 화면).</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, InstallationState installationState,
                                           SecurityContextRepository securityContextRepository, ErrorResponseWriter errors,
                                           ObjectProvider<FrameAncestorsPolicy> framePolicy) throws Exception {
        http
                .csrf(csrf -> csrf
                        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .csrfTokenRequestHandler(new SpaCsrfTokenRequestHandler())
                        // 포트원 웹훅(서버 대 서버 — 브라우저 쿠키가 없다). 대신 Standard Webhooks 서명을 원본 바이트로 검증한다(commerce-payment-contract 결정 5)
                        .ignoringRequestMatchers(PaymentWebhookPaths.PORTONE)
                        // 공개 광고 노출·클릭 집계 — 화면이 sendBeacon 으로 보내 머리글을 못 붙인다. 셈만 늘고(하루 1번 거르기) 상태를 바꾸지 않는다(ad-contract 확정 2026-11-01)
                        .ignoringRequestMatchers(PublicAdPaths.IMPRESSIONS, PublicAdPaths.CLICKS)
                        // 핫딜 구매하기 클릭 집계 — 같은 이유(sendBeacon). 셈만 늘고 상태를 바꾸지 않는다(hotdeal-contract D5, 2026-12-03 직접 연결)
                        .ignoringRequestMatchers(PublicDealPaths.CLICKS)
                        // 방문 신호 — 광고 집계와 같은 이유(sendBeacon). 통계 숫자만 늘고 상태를 바꾸지 않는다(site-analytics-contract)
                        .ignoringRequestMatchers(PublicVisitPaths.VISITS)
                        // 방문 기록 삭제 요청 — 로그인과 무관한 브라우저 방문자 ID 의 통계 기록을 지운다(계정 없음 · IP 당 횟수 제한, site-analytics-contract 「2단계」)
                        .ignoringRequestMatchers(PublicVisitPaths.FORGET))
                .addFilterAfter(new CsrfCookieFilter(), BasicAuthenticationFilter.class)
                // 로그인 상태는 서버 세션(Spring Session JDBC)에 둔다 — 컨트롤러가 저장하고 필터가 요청마다 읽는다
                .securityContext(context -> context.securityContextRepository(securityContextRepository))
                // 인증 없이 보호된 주소를 부른 요청을 세션에 저장하지 않는다(기본값은 저장한다 — 익명 요청마다 세션 행이 DB 에 생긴다)
                .requestCache(cache -> cache.requestCache(new NullRequestCache()))
                // 설치 전에는 설치 마법사 말고 모든 /api/** 를 503 NOT_INSTALLED 로 막는다. 요청 정리(HttpFirewall) 뒤, CSRF 검사 앞이다
                .addFilterBefore(new InstallationGuardFilter(installationState, errors), CsrfFilter.class)
                .authorizeHttpRequests(auth -> auth
                        // 설치 마법사 — 로그인 없이 쓰는 구간이다. 토큰 인증·설치 상태 검사는 서비스가 한다
                        .requestMatchers("/api/system/installation/**").permitAll()
                        // 로그인 상태 조회·소셜 공급자 목록·로그인·로그아웃 — 로그인 전에도 부른다(로그아웃은 비로그인이어도 204)
                        .requestMatchers(HttpMethod.GET, "/api/auth/me", "/api/auth/providers").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/logout").permitAll()
                        // 소셜 로그인(공개 사이트 서버(api)에만 있는 주소) — 시작(페이지 이동)·공급자 콜백·가입 대기 조회·가입 완료. state·가입 대기는 서버 세션이 확인하고,
                        // IP 한도는 서비스가 센다. 로그인한 회원의 연결 관리(/api/me/social/**)는 아래 규칙대로 로그인이 필요하다
                        .requestMatchers(HttpMethod.GET, "/api/auth/social/*/start", "/api/auth/social/*/callback", "/api/auth/social/pending").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/social/complete").permitAll()
                        // 회원 계정 흐름(docs/features/member-account-contract.md) — 이메일 가입·이메일/닉네임 확인·메일 링크 확인(인증·이메일 변경)·비밀번호 찾기/재설정.
                        // 토큰·입력은 서비스가 검사한다(공개 사이트 서버(api)에만 있는 주소). 내 계정(/api/me/account·password·email-change)은 아래 규칙대로 로그인이 필요하다
                        .requestMatchers(HttpMethod.GET, "/api/auth/email-available", "/api/auth/nickname-available", "/api/auth/password/reset/check").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/signup", "/api/auth/email/verify", "/api/auth/password/forgot", "/api/auth/password/reset")
                        .permitAll()
                        // 공개 사이트 설정(이름·로고·아이콘·링크 미리보기 이미지·표시 기본값)·공지 띠·팝업·사이트 소개 — 로그인 전 화면도 읽는다(공개 사이트 서버(api)에만 있는 주소)
                        .requestMatchers(HttpMethod.GET, "/api/site/info", "/api/site/theme", "/api/site/notice-bar", "/api/site/popups", "/api/site/about", "/api/site/logos/*").permitAll()
                        // 오픈소스 라이선스 고지(docs/features/oss-licenses-contract.md) — 안내 문구·직접 추가 항목, 비회원도 읽는다(공개 사이트 서버(api)에만 있는 주소)
                        .requestMatchers(HttpMethod.GET, "/api/site/oss-licenses").permitAll()
                        // 표시 효과값(docs/features/display-contract.md) — 비로그인은 사이트 기본값, 로그인했으면 개인 값까지 합친 값. 개인 값 API(/api/me/display)는 아래 규칙대로 로그인 필요
                        .requestMatchers(HttpMethod.GET, "/api/display/effective").permitAll()
                        // 공개 사이트 메뉴 — 비로그인도 읽는다(로그인했으면 그 사람 기준으로 거른다. 공개 사이트 서버(api)에만 있는 주소)
                        .requestMatchers(HttpMethod.GET, "/api/menu").permitAll()
                        // 공개 게시판(docs/features/board-public-contract.md) — 읽기는 누구나, 글·댓글 쓰기·고치기·지우기·비밀번호 확인은 비회원도(게시판이 허용하는지·비밀번호는
                        // 서비스가 판정한다). 추천(…/like)·신고(/api/reports)는 여기 없으므로 아래 규칙대로 로그인이 필요하다(공개 사이트 서버(api)에만 있는 주소)
                        .requestMatchers(HttpMethod.GET, "/api/boards", "/api/boards/**", "/api/posts/**").permitAll()
                        // 핫딜 구매하기(302 — 서버 경유, hotdeal-contract D5). 판정·미리 채움(/api/deals/link-check·prefill)은 로그인 필요(아래 /api/** )
                        .requestMatchers(HttpMethod.GET, "/api/deals/*/go").permitAll()
                        .requestMatchers(HttpMethod.POST, PublicDealPaths.CLICKS).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/posts", "/api/posts/*/delete", "/api/posts/*/verify-password", "/api/posts/*/secret-unlock", "/api/posts/*/comments",
                                "/api/comments/*/delete").permitAll()
                        .requestMatchers(HttpMethod.PUT, "/api/posts/*", "/api/comments/*").permitAll()
                        // 공개 약관(docs/features/terms-contract.md) — 요약·본문·지난 버전은 비회원도 읽는다(공개 사이트 서버(api)에만 있는 주소)
                        .requestMatchers(HttpMethod.GET, "/api/terms/**").permitAll()
                        // 공개 회원 프로필(docs/features/member-activity-contract.md 「공개 프로필」) — 비회원도 읽는다(공개 사이트 서버(api)에만 있는 주소)
                        .requestMatchers(HttpMethod.GET, "/api/users/*/profile", "/api/users/*/posts", "/api/users/*/comments", "/api/users/*/groups").permitAll()
                        // 회원 활동·둘러보기(docs/features/member-activity-contract.md) — 최신글·인기글·통합 검색·등급 조건표는 비회원도 읽는다. 내 등급(/api/me/grade)은 아래 규칙대로 로그인 필요
                        .requestMatchers(HttpMethod.GET, "/api/home/latest", "/api/home/popular", "/api/search", "/api/grade-rules").permitAll()
                        // 칭호 도감·명예의 전당(member-title-contract) — 누구나 본다. 내 칭호(/api/me/titles)는 아래 규칙대로 로그인 필요
                        .requestMatchers(HttpMethod.GET, "/api/titles", "/api/hall-of-fame").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/history", "/api/history/boards/*", "/api/pioneers/recruiting").permitAll() // 역사관·개척자 모집(pioneer-history-contract)
                        // 체험단 목록·상세(trial-group-contract 「구현 결정」 9) — 누구나 본다. 신청·내 체험단(/api/me/trials)은 아래 규칙대로 로그인 필요
                        .requestMatchers(HttpMethod.GET, "/api/trials", "/api/trials/*").permitAll()
                        // 공개 홈 가젯(site-theme-layout-contract) — 비회원도 읽는다
                        .requestMatchers(HttpMethod.GET, "/api/home/gadgets").permitAll()
                        // 아추!(아이로빗 추천) — 기간 안에 고른 홈 하이라이트(achu-page-contract), 비회원도 읽는다(공개 사이트 서버(api)에만 있는 주소)
                        .requestMatchers(HttpMethod.GET, "/api/highlights").permitAll()
                        // 공개 가젯 페이지(gadget-page-contract) — 비회원도 읽는다(공개 사이트 서버(api)에만 있는 주소)
                        .requestMatchers(HttpMethod.GET, "/api/pages/*").permitAll()
                        // 팁·강좌·사용기 묶음(tips-contract) — 머리 몫·최신 글은 비회원도 읽는다(공개 사이트 서버(api)에만 있는 주소)
                        .requestMatchers(HttpMethod.GET, "/api/tips", "/api/tips/posts").permitAll()
                        // 프로필 아바타 목록(docs/features/commerce-stage1-contract.md 「1-2 화면 목업」 아바타) — 비회원도 읽는다(보유·잔액 없이). 공개 사이트 서버(api)에만 있는 주소
                        .requestMatchers(HttpMethod.GET, "/api/avatars").permitAll()
                        // 로보티콘(docs/features/emoticon-contract.md S1) — 카탈로그·규격·상점 목록·팩 상세는 비회원·정지 회원도 읽는다(로그인했으면 보유 칸). 받기·내 로보티콘·스튜디오는 로그인 필요
                        .requestMatchers(HttpMethod.GET, "/api/emoticons/catalog", "/api/emoticons/rules", "/api/emoticons/packs", "/api/emoticons/packs/*").permitAll()
                        // 글·댓글 속 짤의 표시 정보(my-jjal-contract) — 비회원도 글·댓글을 본다. 보관함(/api/me/jjals)은 회원만
                        .requestMatchers(HttpMethod.GET, "/api/jjals").permitAll()
                        // 공개 공휴일(달력 표시 — 공휴일만, 회사 휴무일은 보내지 않는다) — 비회원도 읽는다(공개 사이트 서버(api)에만 있는 주소)
                        .requestMatchers(HttpMethod.GET, "/api/holidays").permitAll()
                        // 주식 페이지(stock-page-contract 「서버 1차」) — 시세·차트·야간 추정·일정·투표 읽기·휴게소는 비회원도 읽는다. 관심 항목·투표하기는 로그인 필요(공개 사이트 서버(api)에만 있는 주소)
                        .requestMatchers(HttpMethod.GET, "/api/stock/board", "/api/stock/universe", "/api/stock/series", "/api/stock/night", "/api/stock/day", "/api/stock/issue", "/api/stock/sentiment", "/api/stock/disclosures", "/api/stock/disclosures/list",
                                "/api/stock/events", "/api/stock/vote", "/api/stock/vote/result", "/api/stock/vote/history", "/api/stock/rest",
                                "/api/stock/boards", "/api/stock/popular", "/api/stock/buzz").permitAll()
                        // 주식 실시간 채팅(stock-page-contract 「3차 실시간 채팅 서버」) — 읽기 · 모바일 하단 탭 요약(summary) · SSE · 「/」 종목 찾기 · 보내기 · 나가기 · 참여 알림(leave · presence — 접속 수에서 바로 빼고 넣기) · 참여자 목록(online)은 비회원도(CSRF 그대로, 비회원 쓰기 꺼짐·자동입력 방지는 서비스가 판정).
                        // 이미지 올리기(/api/stock/chat/images)는 여기 없으므로 아래 규칙대로 로그인 필요(공개 사이트 서버(api)에만 있는 주소)
                        .requestMatchers(HttpMethod.GET, "/api/stock/chat", "/api/stock/chat/stream", "/api/stock/chat/stocks", "/api/stock/chat/quote", "/api/stock/chat/summary", "/api/stock/chat/online").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/stock/chat", "/api/stock/chat/leave", "/api/stock/chat/presence").permitAll()
                        // 채팅 스티커(stock-chat-sticker-contract) — 상품 목록 · 위 띠 · 순위는 비회원도, 보내기(/api/stock/chat/stickers/send)는 여기 없으므로 로그인 필요
                        .requestMatchers(HttpMethod.GET, "/api/stock/chat/stickers", "/api/stock/chat/stickers/pinned", "/api/stock/chat/stickers/rank").permitAll()
                        // 채팅 메시지 삭제(「채팅 메시지 삭제」) — 손님 본인 삭제(브라우저 ID)도 있어 비회원도 부른다(CSRF 그대로, 본인 · 운영진 판정은 서비스)
                        .requestMatchers(HttpMethod.DELETE, "/api/stock/chat/*").permitAll()
                        // 비회원 글·댓글의 자동입력 방지 문제(guest-captcha-contract) — 비회원이 받는다(공개 사이트 서버(api)에만 있는 주소)
                        .requestMatchers(HttpMethod.GET, "/api/captcha/challenge").permitAll()
                        // 소모임(docs/features/group-contract.md 1단계) — 목록·분류·개설 규칙 안내·상세는 비회원도 읽는다(보는 사람에 따라 칸이 달라진다). 멤버 탭·쓰기는 로그인 필요
                        .requestMatchers(HttpMethod.GET, "/api/groups", "/api/groups/categories", "/api/groups/creation-rules", "/api/groups/*").permitAll()
                        // 소모임 글(2단계) — 글 탭(비회원은 공개로 전환된 글만)·소모임 게시판 정보는 비회원도 읽는다. 글쓰기·공개 전환·봤어요는 로그인 필요
                        .requestMatchers(HttpMethod.GET, "/api/groups/*/posts", "/api/groups/*/board").permitAll()
                        // 공동구매 목록·카테고리·상세·문의 목록·리뷰 목록·사업자 정보(커머스 2b-4·2b-6 — 로그인 없이 본다, 견적·주문·관심 신청·글쓰기는 로그인)
                        .requestMatchers(HttpMethod.GET, "/api/group-buys", "/api/group-buys/categories", "/api/group-buys/*", "/api/group-buys/*/questions", "/api/group-buys/*/reviews",
                                "/api/commerce/info").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/group-buys/*/quote").permitAll()
                        // 우편번호 찾기(docs/features/address-search-contract.md) — 제공처 설정·자체 주소 DB 검색은 비회원 화면(공구 견적·가입 등)도 쓴다. 검색은 IP 한도를
                        // 서비스가 센다(공개 사이트 서버(api)에만 있는 주소)
                        .requestMatchers(HttpMethod.GET, "/api/address/config", "/api/address/search").permitAll()
                        // 포트원 결제 웹훅(docs/features/commerce-payment-contract.md 결정 5) — 로그인·CSRF 없이 받고 서명은 서비스가 검증한다(틀리면 400). 공개 사이트 서버(api)에만 있는 주소
                        .requestMatchers(HttpMethod.POST, PaymentWebhookPaths.PORTONE).permitAll()
                        // 공개 광고(ad-contract 「공개 노출」) — 나가는 광고·노출 자리 설정 읽기와 노출·클릭 집계(CSRF 제외는 위). 공개 사이트 서버(api)에만 있는 주소
                        .requestMatchers(HttpMethod.GET, "/api/ads", "/api/ads/placements").permitAll()
                        .requestMatchers(HttpMethod.POST, PublicAdPaths.IMPRESSIONS, PublicAdPaths.CLICKS).permitAll()
                        // 방문 신호(site-analytics-contract) — 로그인 없이(CSRF 제외는 위). 공개 사이트 서버(api)에만 있는 주소
                        .requestMatchers(HttpMethod.POST, PublicVisitPaths.VISITS, PublicVisitPaths.FORGET).permitAll()
                        // 관리자 앱(admin)의 로그인 상태 조회·로그인·로그아웃 — 같은 규약이다(공개 사이트 서버에는 이 주소가 없다). 그 밖의 /api/admin/** 는 로그인이 필요하고,
                        // 어떤 권한이 필요한지는 컨트롤러가 선언하며 선언이 없으면 거절된다(admin 의 AdminAccessInterceptor — fail-closed)
                        .requestMatchers(HttpMethod.GET, "/api/admin/auth/me").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/admin/auth/login", "/api/admin/auth/logout").permitAll()
                        // 로그인 전 계정 흐름(초대 링크 확인·수락, 비밀번호 재설정 승인번호 요청·재설정) — 서비스가 토큰·승인번호·요청 한도를 검사한다
                        .requestMatchers(HttpMethod.POST, "/api/admin/auth/invitation/check", "/api/admin/auth/invitation/accept",
                                "/api/admin/auth/password-reset/code", "/api/admin/auth/password-reset").permitAll()
                        // 관리자 2차 인증의 로그인 2단계(docs/features/commerce-foundation-contract.md 「0-3」) — 「2차 대기」 세션은 로그인이 아니다. 대기 세션 확인·단계 확인은
                        // admin 의 AdminAccessInterceptor(@AdminMfaPending — 없거나 만료면 401 MFA_PENDING_EXPIRED)가, 대기 취소는 공개(@AdminPublic). CSRF 는 그대로 필요하다
                        .requestMatchers(HttpMethod.POST, "/api/admin/auth/mfa/verify", "/api/admin/auth/mfa/cancel",
                                "/api/admin/auth/mfa/enrollment", "/api/admin/auth/mfa/enrollment/confirm").permitAll()
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll())
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((request, response, ex) ->
                                errors.write(request, response, new CommonException(ErrorCode.UNAUTHENTICATED)))
                        .accessDeniedHandler((request, response, ex) ->
                                errors.write(request, response, new CommonException(
                                        ex instanceof CsrfException ? ErrorCode.CSRF_INVALID : ErrorCode.FORBIDDEN))))
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .logout(logout -> logout.disable())
                .headers(headers -> headers
                        // 프레임은 기본 X-Frame-Options 대신 FrameHeaderWriter 가 맡는다(허락한 응답만 frame-ancestors)
                        .frameOptions(frame -> frame.disable())
                        .addHeaderWriter(new FrameHeaderWriter(framePolicy.getIfAvailable())));
        return http.build();
    }

    /**
     * 로그인 상태(보안 컨텍스트)를 HTTP 세션에 저장하고 읽는 저장소. 세션은 Spring Session JDBC 가 DB 에 둔다 — 그래서 컨텍스트에 든
     * 로그인 주체는 직렬화할 수 있어야 한다. 로그인 컨트롤러가 같은 빈으로 직접 저장한다.
     */
    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    /**
     * Spring 의 사용자 저장소를 쓰지 않는다 — 로그인은 컨트롤러가 직접 확인한다. 이 빈이 없으면 Spring Boot 가 임시 사용자와 무작위 비밀번호를 만들어
     * 로그에 찍는다. 그것을 막으려는 자리 표시 빈이다.
     */
    @Bean
    public UserDetailsService noUserDetailsService() {
        return username -> {
            throw new UsernameNotFoundException("사용자 저장소를 쓰지 않는다 — 로그인은 /api/auth/login 이 직접 확인한다");
        };
    }
}
