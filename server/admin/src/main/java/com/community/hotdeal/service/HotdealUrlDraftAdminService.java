package com.community.hotdeal.service;

import com.community.audit.dto.AuditActions;
import com.community.audit.dto.AuditEvent;
import com.community.audit.entity.AuditResult;
import com.community.audit.service.AuditLogService;
import com.community.board.dto.BoardCatalogSnapshot;
import com.community.board.dto.BoardPrefixInfo;
import com.community.board.dto.EffectiveBoard;
import com.community.board.service.BoardCatalog;
import com.community.board.service.BoardFields;
import com.community.board.service.ContentRules;
import com.community.hotdeal.dto.DealSettings;
import com.community.hotdeal.dto.request.HotdealUrlDraftRequest;
import com.community.hotdeal.dto.response.HotdealUrlDraftView;
import com.community.hotdeal.entity.DealOgImageEntity;
import com.community.hotdeal.entity.HotdealUrlDraftEntity;
import com.community.hotdeal.entity.HotdealUrlDraftStatus;
import com.community.hotdeal.exception.HotdealDraftAiUnavailableException;
import com.community.hotdeal.exception.HotdealDraftNotFoundException;
import com.community.hotdeal.exception.HotdealDraftStateChangedException;
import com.community.hotdeal.og.DealOgImageStore;
import com.community.hotdeal.repository.master.DealOgImageRepository;
import com.community.hotdeal.repository.master.DealSettingsStore;
import com.community.hotdeal.repository.master.HotdealUrlDraftQueries;
import com.community.hotdeal.repository.master.HotdealUrlDraftRepository;
import com.community.operator.repository.master.OperatorMemberAccountStore.Link;
import com.community.operator.service.OperatorMemberAccountService;
import com.community.permission.dto.AdminActor;
import com.community.site.dto.SiteValues;
import com.community.site.service.SiteSettingsService;
import com.community.user.entity.ProfileEntity;
import com.community.user.repository.master.ProfileRepository;
import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import com.community.zconfiguration.message.MessageRef;
import com.community.zconfiguration.message.Messages;
import com.community.zconfiguration.time.ServiceTime;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * 관리자 › 핫딜 › 주소로 핫딜 쓰기(docs/features/hotdeal-url-draft-contract.md) — 조회 {@code hotdeal.read}, 나머지 {@code hotdeal.manage}(권한은 컨트롤러).
 *
 * <ul>
 *   <li><b>만들기</b>: 주소 1~10줄(앞뒤 공백을 떼고 빈 줄·겹친 줄은 한 번만 — 그래도 0줄이거나 10줄을 넘으면 {@code fields.urls}), 줄마다 {@code http(s)} ≤1000자
 *       ({@code fields."urls[i]"}), 게시판은 켜진 핫딜 게시판({@code fields.boardId}). 줄마다 만드는 중 초안 → 커밋 뒤 만드는 일({@link HotdealUrlDraftWorker}).
 *       쿠팡 파트너스 HTML 코드 줄({@code snippets} — 주소 줄과 합쳐 1~10건, 같은 주소는 코드 줄로 한 번만)은 제목·외부 그림 주소를 초안에 담아 두고 만드는 일이 페이지를
 *       읽지 않고 체인 판정·그림 사본만 한다({@link HotdealUrlDraftReader#readSnippet}).</li>
 *   <li><b>고치기</b>({@code PUT}): 검수 대기만(아니면 409 {@code HOTDEAL_DRAFT_STATE_CHANGED}). 칸의 모양·길이만 보고({@code fields."deal.*"}) 업무 검사는 게시 때 한다.</li>
 *   <li><b>게시</b>: 검수 대기 · 확인 셋({@code fields.checks}) · 딜 칸은 회원 핫딜과 같은 검사({@link DealFieldRules}, 링크는 초안이 따라간 체인을 지금 규칙으로 다시 판정) ·
 *       제목·소개·말머리는 공개 글쓰기와 같은 판정({@link HotdealDraftPostWriter}). 회원 하루 핫딜 수·같은 몰 간격은 보지 않고 이 화면의 하루 상한(한국 시각 하루, 게시 건수 —
 *       429 {@code HOTDEAL_DRAFT_DAILY_LIMIT})을 본다. 글쓴이 = 설정한 운영자 회원 계정(없거나 힘이 멈췄으면 409 {@code HOTDEAL_DRAFT_AUTHOR_UNAVAILABLE}).
 *       감사 {@code HOTDEAL_DRAFT_PUBLISH}.</li>
 *   <li><b>삭제</b>(검수 대기·실패만 — 만드는 중·게시됨은 409 {@code HOTDEAL_DRAFT_STATE_CHANGED}) 줄을 잠그고 지운다 · 감사 {@code HOTDEAL_DRAFT_DELETE}.
 *       그림 사본은 OG 사본 정리 배치가 고아로 치운다 · <b>다시 시도</b>(실패 → 만드는 중) · <b>AI 다시 쓰기</b>(검수 대기, 저장하지 않음 — 못 쓰면 503
 *       {@code HOTDEAL_DRAFT_AI_UNAVAILABLE}) · <b>그림 올리기</b>(OG 사본 규칙 — 우리 서버 사본 주소).</li>
 *   <li><b>설정</b>: 글쓴이(살아 있는 운영자 회원 계정) · 하루 상한 1~200(기본 50). 기존 핫딜 설정과 따로 저장 · 감사 {@code HOTDEAL_DRAFT_SETTINGS_UPDATE}(대상 HOTDEAL_SETTINGS · 1).</li>
 * </ul>
 */
@Service
public class HotdealUrlDraftAdminService {

    public static final int LINES_MAX = 10;
    public static final int LIST_MAX = 200;
    public static final int DAILY_LIMIT_MIN = 1;
    public static final int DAILY_LIMIT_MAX = 200;
    public static final int BULK_MAX = 50;
    static final String BULK_DELETE = "DELETE";
    static final String TARGET = "HOTDEAL_URL_DRAFT";
    static final String SETTINGS_TARGET = HotdealSettingsAdminService.TARGET;

    private static final Logger log = LoggerFactory.getLogger(HotdealUrlDraftAdminService.class);

    private final HotdealUrlDraftRepository drafts;
    private final HotdealUrlDraftQueries queries;
    private final DealSettingsStore settingsStore;
    private final DealSettingsReader dealSettings;
    private final DealOgImageRepository ogImages;
    private final HotdealUrlDraftReader reader;
    private final HotdealUrlDraftWorker worker;
    private final HotdealDraftIntroWriter intro;
    private final HotdealDraftPostWriter postWriter;
    private final HotdealDraftPostEditor postEditor;
    private final BoardCatalog catalog;
    private final OperatorMemberAccountService operatorAccounts;
    private final ProfileRepository profiles;
    private final SiteSettingsService site;
    private final AuditLogService audit;
    private final Messages messages;
    private final SnowflakeIdGenerator ids;
    private final TransactionTemplate tx;
    private final TransactionTemplate readTx;
    private final Clock clock;

    public HotdealUrlDraftAdminService(HotdealUrlDraftRepository drafts, HotdealUrlDraftQueries queries, DealSettingsStore settingsStore, DealSettingsReader dealSettings,
                                       DealOgImageRepository ogImages, HotdealUrlDraftReader reader, HotdealUrlDraftWorker worker, HotdealDraftIntroWriter intro,
                                       HotdealDraftPostWriter postWriter, HotdealDraftPostEditor postEditor, BoardCatalog catalog, OperatorMemberAccountService operatorAccounts, ProfileRepository profiles,
                                       SiteSettingsService site, AuditLogService audit, Messages messages, SnowflakeIdGenerator ids, PlatformTransactionManager transactions,
                                       ObjectProvider<Clock> clocks) {
        this.drafts = drafts;
        this.queries = queries;
        this.settingsStore = settingsStore;
        this.dealSettings = dealSettings;
        this.ogImages = ogImages;
        this.reader = reader;
        this.worker = worker;
        this.intro = intro;
        this.postWriter = postWriter;
        this.postEditor = postEditor;
        this.catalog = catalog;
        this.operatorAccounts = operatorAccounts;
        this.profiles = profiles;
        this.site = site;
        this.audit = audit;
        this.messages = messages;
        this.ids = ids;
        this.tx = new TransactionTemplate(transactions);
        this.readTx = new TransactionTemplate(transactions);
        this.readTx.setReadOnly(true);
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    // ── 조회 ──────────────────────────────────────────────────────────────

    /** 올릴 수 있는 핫딜 게시판(켜짐 · 종류 DEAL, 게시판 차례)과 켜진 말머리(성인 전용 제외) */
    public List<HotdealUrlDraftView.BoardOption> boards() {
        List<HotdealUrlDraftView.BoardOption> out = new ArrayList<>();
        for (EffectiveBoard b : catalog.snapshot().boards()) {
            if (!dealBoard(b)) {
                continue;
            }
            List<HotdealUrlDraftView.Prefix> prefixes = b.prefixes().stream().filter(BoardPrefixInfo::active).filter(p -> !p.adultOnly())
                    .sorted(Comparator.comparingInt(BoardPrefixInfo::sortOrder)).map(p -> new HotdealUrlDraftView.Prefix(Long.toString(p.id()), p.name())).toList();
            out.add(new HotdealUrlDraftView.BoardOption(Long.toString(b.id()), b.name(), b.nameEn(), prefixes));
        }
        return out;
    }

    public HotdealUrlDraftView.ListView list() {
        return readTx.execute(status -> {
            List<HotdealUrlDraftEntity> rows = queries.recent(LIST_MAX);
            Map<HotdealUrlDraftStatus, Long> byStatus = queries.countByStatus();
            Map<String, Long> counts = new LinkedHashMap<>();
            counts.put("PENDING", byStatus.get(HotdealUrlDraftStatus.PENDING) + byStatus.get(HotdealUrlDraftStatus.GENERATING));
            counts.put("PUBLISHED", byStatus.get(HotdealUrlDraftStatus.PUBLISHED));
            counts.put("FAILED", byStatus.get(HotdealUrlDraftStatus.FAILED));
            DealSettingsStore.UrlDraftSettings s = settingsStore.urlDraft();
            DealSettings deal = dealSettings.current();
            return new HotdealUrlDraftView.ListView(views(rows, s.authorMemberId()), counts, todayPublished(now()), s.dailyLimit(), deal.discountWarnPercent(),
                    deal.autoExpireDays());
        });
    }

    // ── 만들기 ────────────────────────────────────────────────────────────

    public List<HotdealUrlDraftView.Draft> create(AdminActor actor, HotdealUrlDraftRequest.Create body) {
        Map<String, MessageRef> fields = new LinkedHashMap<>();
        List<String> raw = body == null || body.urls() == null ? List.of() : body.urls();
        Set<String> urls = new LinkedHashSet<>();
        for (String line : raw) {
            String url = line == null ? "" : line.strip();
            if (!url.isEmpty()) {
                urls.add(url);
            }
        }
        List<HotdealUrlDraftRequest.Snippet> rawSnippets = body == null ? null : body.snippets();
        long priceMax = rawSnippets == null || rawSnippets.isEmpty() ? Long.MAX_VALUE : readTx.execute(status -> dealSettings.current().priceMaxWon());
        Map<String, HotdealUrlDraftEntity.Snippet> snippets = snippets(rawSnippets, priceMax, fields);
        urls.removeAll(snippets.keySet()); // 같은 주소가 둘 다에 있으면 코드 줄로 한 번만(쿠팡처럼 페이지를 못 읽는 몰이 실패하지 않게)
        int total = urls.size() + snippets.size();
        boolean snippetErrors = fields.keySet().stream().anyMatch(k -> k.startsWith("snippets["));
        if ((total == 0 && !snippetErrors) || total > LINES_MAX) {
            fields.put("urls", new MessageRef("hotdeal.draft.urls.count", LINES_MAX));
        } else {
            int i = 0;
            for (String url : urls) {
                if (url.length() > DealHosts.URL_MAX || !DealHosts.isHttpUrl(url)) {
                    fields.put("urls[" + i + "]", new MessageRef("hotdeal.productUrl.invalid", DealHosts.URL_MAX));
                }
                i++;
            }
        }
        Long boardId = parseId(body == null ? null : body.boardId());
        EffectiveBoard board = boardId == null ? null : catalog.snapshot().board(boardId).filter(HotdealUrlDraftAdminService::dealBoard).orElse(null);
        if (board == null) {
            fields.put("boardId", new MessageRef("hotdeal.draft.board.invalid"));
        }
        if (!fields.isEmpty()) {
            throw new ValidationException(fields);
        }
        boolean useAi = body.useAi(); // 없으면 거짓 — AI 없이 초안 만들기가 기본
        List<Long> made = new ArrayList<>();
        List<HotdealUrlDraftEntity> rows = tx.execute(status -> {
            Instant now = now();
            List<HotdealUrlDraftEntity> out = new ArrayList<>();
            long tick = 0;
            for (String url : urls) {
                // 같은 묶음 안에서도 붙인 차례가 목록(최근 만든 순)에 남게 마이크로초씩 민다
                HotdealUrlDraftEntity row = HotdealUrlDraftEntity.generating(ids.nextId(), url, DealHosts.hostOf(url), board.id(), actor.operatorId(), useAi,
                        now.plus(tick++, ChronoUnit.MICROS));
                drafts.persist(row);
                out.add(row);
                made.add(row.getId());
            }
            for (Map.Entry<String, HotdealUrlDraftEntity.Snippet> s : snippets.entrySet()) {
                String url = s.getKey();
                HotdealUrlDraftEntity row = HotdealUrlDraftEntity.generatingFromSnippet(ids.nextId(), url, DealHosts.hostOf(url), board.id(), actor.operatorId(),
                        s.getValue(), useAi, now.plus(tick++, ChronoUnit.MICROS));
                drafts.persist(row);
                out.add(row);
                made.add(row.getId());
            }
            worker.startAfterCommit(made);
            return out;
        });
        return readTx.execute(status -> views(rows, settingsStore.urlDraft().authorMemberId()));
    }

    /**
     * 쿠팡 파트너스 HTML 코드 줄 — 주소 → 원본 값(제목·그림이 둘 다 없어도 코드 줄 — 페이지를 읽지 않는다). 칸 오류는 보낸 목록의 차례로 {@code fields."snippets[i].url"}(http(s) ≤1000자 아님)·
     * {@code fields."snippets[i].imageUrl"}(https ≤1000자 아님). 제목은 오류 없이 다듬어 글 제목 최대 길이({@link ContentRules#TITLE_MAX})로 자른다.
     * 같은 주소는 처음 줄만 남긴다. 「페이지 소스로 만들기」의 가격·재고: 딜가·정상가가 음수면 {@code fields."snippets[i].dealPrice"}·{@code ."normalPrice"}
     * ({@code hotdeal.price.invalid} — 초안 고치기와 같은 검사), 핫딜 설정 가격 상한({@code priceMaxWon})을 넘으면 그 칸만 버리고(운영자가 넣는다 — 상한은 게시 때 다시 본다),
     * 재고가 {@link DealFieldRules#STOCKS} 밖이면 무시한다.
     */
    private static Map<String, HotdealUrlDraftEntity.Snippet> snippets(List<HotdealUrlDraftRequest.Snippet> raw, long priceMax, Map<String, MessageRef> fields) {
        Map<String, HotdealUrlDraftEntity.Snippet> out = new LinkedHashMap<>();
        if (raw == null) {
            return out;
        }
        for (int i = 0; i < raw.size(); i++) {
            HotdealUrlDraftRequest.Snippet s = raw.get(i);
            String url = s == null || s.url() == null ? "" : s.url().strip();
            boolean bad = false;
            if (url.isEmpty() || url.length() > DealHosts.URL_MAX || !DealHosts.isHttpUrl(url)) {
                fields.put("snippets[" + i + "].url", new MessageRef("hotdeal.productUrl.invalid", DealHosts.URL_MAX));
                bad = true;
            }
            String imageUrl = s == null ? null : blankToNull(s.imageUrl());
            if (imageUrl != null && (imageUrl.length() > HotdealUrlDraftEntity.IMAGE_URL_MAX || !imageUrl.regionMatches(true, 0, "https://", 0, 8)
                    || !DealHosts.isHttpUrl(imageUrl))) {
                fields.put("snippets[" + i + "].imageUrl", new MessageRef("hotdeal.draft.snippet.imageUrl", HotdealUrlDraftEntity.IMAGE_URL_MAX));
                bad = true;
            }
            Long dealPrice = s == null ? null : s.dealPrice();
            Long normalPrice = s == null ? null : s.normalPrice();
            if (dealPrice != null && dealPrice < 0) {
                fields.put("snippets[" + i + "].dealPrice", new MessageRef("hotdeal.price.invalid"));
                bad = true;
            }
            if (normalPrice != null && normalPrice < 0) {
                fields.put("snippets[" + i + "].normalPrice", new MessageRef("hotdeal.price.invalid"));
                bad = true;
            }
            if (bad || out.containsKey(url)) {
                continue;
            }
            String stock = blankToNull(s.stockState());
            out.put(url, new HotdealUrlDraftEntity.Snippet(snippetTitle(s.title()), imageUrl, withinMax(dealPrice, priceMax), withinMax(normalPrice, priceMax),
                    stock != null && DealFieldRules.STOCKS.contains(stock) ? stock : null));
        }
        return out;
    }

    /** 가격 상한 안이면 그대로, 넘으면 null(그 칸만 버린다) */
    private static Long withinMax(Long price, long max) {
        return price == null || price > max ? null : price;
    }

    /** 코드의 상품 이름 — 줄바꿈을 띄어쓰기로, 앞뒤 공백을 떼고 글 제목 최대 길이로(글자 단위) 자른다. 비면 null */
    static String snippetTitle(String raw) {
        String t = ContentRules.normalize(raw).replace('\n', ' ').strip();
        if (t.isEmpty()) {
            return null;
        }
        return t.codePointCount(0, t.length()) > ContentRules.TITLE_MAX ? t.substring(0, t.offsetByCodePoints(0, ContentRules.TITLE_MAX)).strip() : t;
    }

    // ── 고치기 ────────────────────────────────────────────────────────────

    public HotdealUrlDraftView.Draft update(String idText, HotdealUrlDraftRequest.Deal body) {
        long id = requireId(idText);
        Map<String, MessageRef> fields = new LinkedHashMap<>();
        HotdealUrlDraftEntity.Deal deal = shape(body, fields);
        if (!fields.isEmpty()) {
            throw new ValidationException(fields);
        }
        HotdealUrlDraftEntity row = tx.execute(status -> {
            HotdealUrlDraftEntity d = drafts.findWithLockById(id).orElseThrow(HotdealDraftNotFoundException::new);
            if (d.getStatus() != HotdealUrlDraftStatus.PENDING) {
                throw new HotdealDraftStateChangedException();
            }
            d.edit(deal, now());
            return d;
        });
        return view(row);
    }

    /**
     * 링크 바꾸기 — 검수 대기 초안의 주소를 새 링크(처음에 빠뜨린 제휴 링크 등)로. 만들 때와 같은 링크 판정({@link HotdealUrlDraftReader#judgeLink} — 리디렉션만 따라가
     * 체인·제휴를 다시 얻는다, 페이지는 읽지 않는다)을 잠금 밖에서 한 뒤 줄을 잠그고 바꾼다. 딜 칸(몰 이름 포함)은 그대로 — 운영자가 고친다.
     * 칸 오류 {@code fields.url}: 주소 모양({@code hotdeal.productUrl.invalid}) · 단축 주소 차단({@code .shortener}) · 차단 몰({@code .blocked}).
     */
    public HotdealUrlDraftView.Draft relink(String idText, HotdealUrlDraftRequest.Link body) {
        long id = requireId(idText);
        String url = body == null || body.url() == null ? "" : body.url().strip();
        if (url.isEmpty() || url.length() > DealHosts.URL_MAX || !DealHosts.isHttpUrl(url)) {
            throw new ValidationException(Map.of("url", new MessageRef("hotdeal.productUrl.invalid", DealHosts.URL_MAX)));
        }
        HotdealUrlDraftEntity current = drafts.findById(id).orElseThrow(HotdealDraftNotFoundException::new);
        if (current.getStatus() != HotdealUrlDraftStatus.PENDING) {
            throw new HotdealDraftStateChangedException();
        }
        HotdealUrlDraftReader.Read link = reader.judgeLink(url);
        if (link.failed()) {
            String key = switch (link.failureCode()) {
                case HotdealUrlDraftEntity.SHORTENER_BLOCKED -> "hotdeal.productUrl.shortener";
                case HotdealUrlDraftEntity.BLOCKED_DOMAIN -> "hotdeal.productUrl.blocked";
                default -> "hotdeal.productUrl.invalid";
            };
            throw new ValidationException(Map.of("url", new MessageRef(key, DealHosts.URL_MAX)));
        }
        HotdealUrlDraftEntity row = tx.execute(status -> {
            HotdealUrlDraftEntity d = drafts.findWithLockById(id).orElseThrow(HotdealDraftNotFoundException::new);
            if (d.getStatus() != HotdealUrlDraftStatus.PENDING) {
                throw new HotdealDraftStateChangedException();
            }
            d.relink(url, link.productHost(), link.finalHost(), link.hosts(), link.affiliate(), now());
            return d;
        });
        return view(row);
    }

    /**
     * 게시한 글 고치기 — 게시된 초안 서랍에서 고친 딜 칸·링크를 실제 글에 반영한다({@link HotdealDraftPostEditor}). 칸 모양은 고치기와 같은 검사({@code fields."deal.*"}),
     * 링크 모양이 틀리면 {@code fields."deal.productUrl"}. 응답은 맞춘 초안.
     */
    public HotdealUrlDraftView.Draft editPost(AdminActor actor, String idText, HotdealUrlDraftRequest.PostEdit body) {
        long id = requireId(idText);
        Map<String, MessageRef> fields = new LinkedHashMap<>();
        HotdealUrlDraftEntity.Deal deal = shape(body == null ? null : body.deal(), fields);
        String url = body == null || body.url() == null || body.url().isBlank() ? null : body.url().strip();
        if (url != null && (url.length() > DealHosts.URL_MAX || !DealHosts.isHttpUrl(url))) {
            fields.put("deal.productUrl", new MessageRef("hotdeal.productUrl.invalid", DealHosts.URL_MAX));
        }
        if (!fields.isEmpty()) {
            throw new ValidationException(fields);
        }
        postEditor.edit(actor, id, body.deal(), deal, url);
        return readTx.execute(status -> view(drafts.findById(id).orElseThrow(HotdealDraftNotFoundException::new)));
    }

    // ── 게시 ──────────────────────────────────────────────────────────────

    public HotdealUrlDraftView.PublishResult publish(AdminActor actor, String idText, HotdealUrlDraftRequest.Publish body) {
        long id = requireId(idText);
        HotdealUrlDraftEntity draft = drafts.findById(id).orElseThrow(HotdealDraftNotFoundException::new);
        if (draft.getStatus() != HotdealUrlDraftStatus.PENDING) {
            throw new HotdealDraftStateChangedException();
        }
        Map<String, MessageRef> fields = new LinkedHashMap<>();
        HotdealUrlDraftEntity.Deal shaped = shape(body == null ? null : body.deal(), fields);
        if (body == null || body.checks() == null || !body.checks().allChecked()) {
            fields.put("checks", new MessageRef("hotdeal.draft.checks.required"));
        }
        if (!fields.isEmpty()) {
            throw new ValidationException(fields);
        }
        HotdealDraftPostWriter.Prepared prepared = postWriter.prepare(draft, body.deal(), shaped, now());
        long postId = postWriter.publish(actor, id, prepared, checksJson(body.checks()));
        return readTx.execute(status -> {
            HotdealUrlDraftEntity row = drafts.findById(id).orElseThrow(HotdealDraftNotFoundException::new);
            return new HotdealUrlDraftView.PublishResult(views(List.of(row), settingsStore.urlDraft().authorMemberId()).get(0), todayPublished(now()));
        });
    }

    /** 오늘(한국 시각) 이 화면으로 게시한 수 */
    long todayPublished(Instant now) {
        return queries.countPublishedSince(dayStart(now));
    }

    static Instant dayStart(Instant now) {
        return ServiceTime.dateOf(now).atStartOfDay(ServiceTime.ZONE).toInstant();
    }

    // ── 삭제 · 다시 시도 · AI 다시 쓰기 · 그림 ─────────────────────────────

    /**
     * 검수 대기·실패 초안을 지운다 — 줄을 잠그고 상태를 본 뒤 지운다. 만드는 중(다시 시도 직후 포함 — 만드는 일이 결과를 쓰려는 줄)·게시됨(기록으로 남긴다)은 409.
     * 만드는 일은 집기(조건부 UPDATE)·다시 읽기·결과 쓰기(잠금 뒤 다시 읽기)에서 줄이 없으면 조용히 넘어간다. 그림 사본은 OG 사본 정리 배치가 고아로 치운다.
     */
    public void delete(AdminActor actor, String idText) {
        deleteOne(actor, requireId(idText), false);
    }

    /**
     * 일괄 삭제 — 클래스 트랜잭션 없이 초안마다 따로 커밋한다(한 줄 실패가 다른 줄을 되돌리지 않는다). 검사: {@code action} DELETE 만(400 {@code fields.action}) ·
     * {@code ids} 1~50개(앞뒤 공백을 떼고 같은 ID 는 한 번, 400 {@code fields.ids}) 를 모아 한 번에. 줄마다 단건 삭제와 같은 몸통(잠금·상태·삭제·감사
     * {@code HOTDEAL_DRAFT_DELETE} + {@code bulk}) — 만드는 중·게시됨은 실패 {@code HOTDEAL_DRAFT_STATE_CHANGED}, 없거나 형식이 틀린 ID 는 {@code HOTDEAL_DRAFT_NOT_FOUND}.
     */
    public HotdealUrlDraftView.BulkResult bulk(AdminActor actor, HotdealUrlDraftRequest.Bulk body) {
        Map<String, MessageRef> invalid = new LinkedHashMap<>();
        String action = body == null || body.action() == null ? null : body.action().strip().toUpperCase(Locale.ROOT);
        if (!BULK_DELETE.equals(action)) {
            invalid.put("action", new MessageRef("hotdeal.draft.bulk.action.invalid"));
        }
        Set<String> idTexts = new LinkedHashSet<>();
        if (body != null && body.ids() != null) {
            body.ids().stream().filter(Objects::nonNull).map(String::strip).filter(s -> !s.isEmpty()).forEach(idTexts::add);
        }
        if (idTexts.isEmpty() || idTexts.size() > BULK_MAX) {
            invalid.put("ids", new MessageRef("hotdeal.draft.bulk.ids.size", String.valueOf(BULK_MAX)));
        }
        if (!invalid.isEmpty()) {
            throw new ValidationException(invalid);
        }
        List<String> done = new ArrayList<>();
        List<HotdealUrlDraftView.BulkFailure> failed = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (String raw : idTexts) {
            Long id = parseId(raw);
            if (id == null) {
                failed.add(failure(raw, new HotdealDraftNotFoundException()));
                continue;
            }
            if (!seen.add(id)) {
                continue; // "007" 과 "7" 처럼 글자는 달라도 같은 ID 는 한 번만
            }
            String key = Long.toString(id);
            try {
                deleteOne(actor, id, true);
                done.add(key);
            } catch (CommonException e) {
                failed.add(failure(key, e));
            } catch (RuntimeException e) {
                log.error("초안 일괄 삭제 중 하나를 처리하지 못했다 draftId={} 원인={}", id, e.getClass().getSimpleName(), e);
                failed.add(new HotdealUrlDraftView.BulkFailure(key, "INTERNAL", messages.get(new MessageRef("error.INTERNAL"))));
            }
        }
        log.info("주소로 핫딜 쓰기 초안 일괄 삭제 done={} failed={} by operatorId={}", done.size(), failed.size(), actor.operatorId());
        return new HotdealUrlDraftView.BulkResult(done, failed);
    }

    private HotdealUrlDraftView.BulkFailure failure(String id, CommonException e) {
        return new HotdealUrlDraftView.BulkFailure(id, e.getErrorCode(), messages.get(e.getMessageRef()));
    }

    /** 삭제 몸통(단건·일괄 공용) — 한 트랜잭션: 줄 잠금 → 검수 대기·실패만 → 지우기 → 감사({@code bulk} 면 덧붙임 {@code bulk: true}) */
    private void deleteOne(AdminActor actor, long id, boolean bulk) {
        tx.executeWithoutResult(status -> {
            HotdealUrlDraftEntity d = drafts.findWithLockById(id).orElseThrow(HotdealDraftNotFoundException::new);
            if (d.getStatus() != HotdealUrlDraftStatus.PENDING && d.getStatus() != HotdealUrlDraftStatus.FAILED) {
                throw new HotdealDraftStateChangedException();
            }
            String was = d.getStatus().name();
            String productHost = d.getProductHost();
            long boardId = d.getBoardId();
            drafts.delete(d);
            drafts.flush();
            AuditEvent event = AuditEvent.byOperator(actor.operatorId(), actor.ip(), AuditActions.HOTDEAL_DRAFT_DELETE, AuditResult.SUCCESS).target(TARGET, Long.toString(id))
                    .with("status", was).with("productHost", productHost).with("boardId", Long.toString(boardId));
            audit.record(bulk ? event.with("bulk", true) : event);
        });
    }

    public HotdealUrlDraftView.Draft retry(String idText) {
        long id = requireId(idText);
        HotdealUrlDraftEntity row = tx.execute(status -> {
            HotdealUrlDraftEntity d = drafts.findWithLockById(id).orElseThrow(HotdealDraftNotFoundException::new);
            if (d.getStatus() != HotdealUrlDraftStatus.FAILED) {
                throw new HotdealDraftStateChangedException();
            }
            d.retry(now());
            worker.startAfterCommit(List.of(id));
            return d;
        });
        return view(row);
    }

    /** 소개만 새로(저장하지 않는다 — 보낸 칸 값의 제목·가격으로 쓴다) */
    public HotdealUrlDraftView.Rewrite rewrite(String idText, HotdealUrlDraftRequest.Deal body) {
        long id = requireId(idText);
        HotdealUrlDraftEntity draft = drafts.findById(id).orElseThrow(HotdealDraftNotFoundException::new);
        if (draft.getStatus() != HotdealUrlDraftStatus.PENDING) {
            throw new HotdealDraftStateChangedException();
        }
        HotdealUrlDraftEntity.Deal current = draft.deal();
        String title = body != null && body.title() != null ? body.title() : current.title();
        String store = body != null && body.storeName() != null ? body.storeName() : current.storeName();
        Long dealPrice = body != null ? body.dealPrice() : current.dealPrice();
        Long normalPrice = body != null ? body.normalPrice() : current.normalPrice();
        Long shipping = body != null ? body.shippingFee() : current.shippingFee();
        String coupon = body != null ? body.couponNote() : current.couponNote();
        String text = intro.write(new HotdealDraftIntroWriter.Facts(cut(title, ContentRules.TITLE_MAX), cut(store, DealFieldRules.STORE_NAME_MAX), nonNegative(dealPrice),
                nonNegative(normalPrice), nonNegative(shipping), cut(coupon, DealFieldRules.NOTE_MAX)), now()).orElseThrow(HotdealDraftAiUnavailableException::new);
        return new HotdealUrlDraftView.Rewrite(text);
    }

    /** 그림 바꾸기 — OG 사본 규칙(가로 600px JPEG · 300KB, 만들 수 없는 그림은 {@code fields.file}) */
    public HotdealUrlDraftView.Upload uploadImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw ValidationException.of("file", new MessageRef("hotdeal.draft.image.required"));
        }
        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            throw ValidationException.of("file", new MessageRef("hotdeal.draft.image.invalid"));
        }
        DealOgImageStore.Saved saved = reader.saveUpload(data, now());
        if (saved == null) {
            throw ValidationException.of("file", new MessageRef("hotdeal.draft.image.invalid"));
        }
        return new HotdealUrlDraftView.Upload(saved.url());
    }

    // ── 설정 ──────────────────────────────────────────────────────────────

    public HotdealUrlDraftView.Settings settings() {
        return readTx.execute(status -> settingsView(settingsStore.urlDraft()));
    }

    public HotdealUrlDraftView.Settings saveSettings(AdminActor actor, HotdealUrlDraftRequest.Settings body) {
        Map<String, MessageRef> fields = new LinkedHashMap<>();
        Long author = parseId(body == null ? null : body.authorMemberId());
        if (author == null || !operatorAccounts.isActiveOperatorAccount(author)) {
            fields.put("authorMemberId", new MessageRef("hotdeal.draft.settings.author"));
        }
        Integer limit = body == null ? null : body.dailyLimit();
        if (limit == null || limit < DAILY_LIMIT_MIN || limit > DAILY_LIMIT_MAX) {
            fields.put("dailyLimit", new MessageRef("hotdeal.admin.settings.range", String.valueOf(DAILY_LIMIT_MIN), String.valueOf(DAILY_LIMIT_MAX)));
        }
        if (!fields.isEmpty()) {
            throw new ValidationException(fields);
        }
        return tx.execute(status -> {
            DealSettingsStore.UrlDraftSettings was = settingsStore.lockUrlDraft();
            Map<String, Object> before = new LinkedHashMap<>();
            Map<String, Object> after = new LinkedHashMap<>();
            if (!Objects.equals(was.authorMemberId(), author)) {
                before.put("urlDraftAuthorMemberId", was.authorMemberId() == null ? null : Long.toString(was.authorMemberId()));
                after.put("urlDraftAuthorMemberId", Long.toString(author));
            }
            if (was.dailyLimit() != limit) {
                before.put("urlDraftDailyLimit", was.dailyLimit());
                after.put("urlDraftDailyLimit", limit);
            }
            if (!after.isEmpty()) {
                settingsStore.updateUrlDraft(author, limit);
                audit.record(AuditEvent.byOperator(actor.operatorId(), actor.ip(), AuditActions.HOTDEAL_DRAFT_SETTINGS_UPDATE, AuditResult.SUCCESS)
                        .target(SETTINGS_TARGET, "1").with("before", before).with("after", after));
            }
            return settingsView(new DealSettingsStore.UrlDraftSettings(author, limit));
        });
    }

    private HotdealUrlDraftView.Settings settingsView(DealSettingsStore.UrlDraftSettings s) {
        Set<Long> userIds = operatorAccounts.allActiveOperatorUserIds();
        Map<Long, Link> links = operatorAccounts.linksOfUsers(userIds);
        List<HotdealUrlDraftView.AuthorOption> authors = links.values().stream().filter(Link::active)
                .sorted(Comparator.comparing((Link l) -> l.nickname() == null ? "" : l.nickname()).thenComparingLong(Link::userId))
                .map(l -> new HotdealUrlDraftView.AuthorOption(Long.toString(l.userId()), l.nickname(), l.operatorName())).toList();
        return new HotdealUrlDraftView.Settings(s.authorMemberId() == null ? null : Long.toString(s.authorMemberId()), s.dailyLimit(), authors);
    }

    // ── 칸 모양 ───────────────────────────────────────────────────────────

    /**
     * 고친 칸의 모양·길이(저장 표에 들어가는지)만 본다 — 업무 검사(딜가 필수·정상가 ≥ 딜가·마감 범위 등)는 게시 때 {@link DealFieldRules}.
     * 그림은 우리 OG 사본 주소만(아니면 {@code fields."deal.image"}).
     */
    HotdealUrlDraftEntity.Deal shape(HotdealUrlDraftRequest.Deal in, Map<String, MessageRef> fields) {
        if (in == null) {
            fields.put("deal", new MessageRef("hotdeal.deal.required"));
            return null;
        }
        String title = in.title() == null ? "" : in.title().strip();
        if (title.length() > HotdealUrlDraftEntity.TITLE_MAX) {
            fields.put("deal.title", new MessageRef("hotdeal.draft.text.tooLong", HotdealUrlDraftEntity.TITLE_MAX));
        }
        String storeName = in.storeName() == null ? "" : in.storeName().strip();
        if (storeName.length() > HotdealUrlDraftEntity.STORE_NAME_MAX) {
            fields.put("deal.storeName", new MessageRef("hotdeal.draft.text.tooLong", HotdealUrlDraftEntity.STORE_NAME_MAX));
        }
        price(in.dealPrice(), "deal.dealPrice", fields);
        price(in.normalPrice(), "deal.normalPrice", fields);
        price(in.shippingFee(), "deal.shippingFee", fields);
        Instant endsAt = null;
        if (in.endsAt() != null && !in.endsAt().isBlank()) {
            endsAt = DealFieldRules.parseInstant(in.endsAt().strip());
            if (endsAt == null) {
                fields.put("deal.endsAt", new MessageRef("hotdeal.endsAt.range", DealFieldRules.ENDS_MAX_DAYS));
            }
        }
        String stock = blankToNull(in.stockState());
        if (stock != null && !DealFieldRules.STOCKS.contains(stock)) {
            fields.put("deal.stockState", new MessageRef("hotdeal.stock.unknown"));
        }
        String basisKind = blankToNull(in.priceBasisKind());
        if (basisKind != null && !DealFieldRules.PRICE_BASIS.contains(basisKind)) {
            fields.put("deal.priceBasisKind", new MessageRef("hotdeal.priceBasis.unknown"));
        }
        String priceBasis = blankToNull(in.priceBasis());
        if (priceBasis != null && priceBasis.length() > HotdealUrlDraftEntity.NOTE_MAX) {
            fields.put("deal.priceBasis", new MessageRef("hotdeal.draft.text.tooLong", HotdealUrlDraftEntity.NOTE_MAX));
        }
        String couponNote = blankToNull(in.couponNote());
        if (couponNote != null && couponNote.length() > HotdealUrlDraftEntity.NOTE_MAX) {
            fields.put("deal.couponNote", new MessageRef("hotdeal.draft.text.tooLong", HotdealUrlDraftEntity.NOTE_MAX));
        }
        Long prefixId = null;
        if (in.prefixId() != null && !in.prefixId().isBlank()) {
            prefixId = parseId(in.prefixId());
            if (prefixId == null) {
                fields.put("deal.prefixId", new MessageRef("board.content.prefix.unknown"));
            }
        }
        String body = in.body() == null ? "" : in.body().replace("\r\n", "\n").replace('\r', '\n').strip();
        if (body.length() > HotdealUrlDraftEntity.BODY_MAX) {
            fields.put("deal.body", new MessageRef("hotdeal.draft.text.tooLong", HotdealUrlDraftEntity.BODY_MAX));
        }
        String imageUrl = null;
        Long ogImageId = null;
        if (in.image() != null && in.image().url() != null && !in.image().url().isBlank()) {
            imageUrl = in.image().url().strip();
            Optional<DealOgImageEntity> og = ogImages.findByPublicUrl(imageUrl).filter(o -> !o.isRemoved());
            if (og.isEmpty()) {
                fields.put("deal.image", new MessageRef("hotdeal.image.invalid"));
            } else {
                ogImageId = og.get().getId();
            }
        }
        return new HotdealUrlDraftEntity.Deal(title, imageUrl, ogImageId, storeName, in.dealPrice(), in.normalPrice(), in.shippingFee(), endsAt, stock, basisKind,
                Boolean.TRUE.equals(in.dutyIncluded()), priceBasis, couponNote, prefixId, body);
    }

    private static void price(Long value, String field, Map<String, MessageRef> fields) {
        if (value != null && value < 0) {
            fields.put(field, new MessageRef("hotdeal.price.invalid"));
        }
    }

    // ── 응답 ──────────────────────────────────────────────────────────────

    private HotdealUrlDraftView.Draft view(HotdealUrlDraftEntity row) {
        return readTx.execute(status -> views(List.of(row), settingsStore.urlDraft().authorMemberId()).get(0));
    }

    /** 응답 줄들 — 닉네임은 한 번에 읽는다. 게시됨은 게시한 글쓴이, 아니면 지금 설정의 글쓴이 */
    private List<HotdealUrlDraftView.Draft> views(List<HotdealUrlDraftEntity> rows, Long settingAuthor) {
        Set<Long> authorIds = new HashSet<>();
        if (settingAuthor != null) {
            authorIds.add(settingAuthor);
        }
        rows.stream().map(HotdealUrlDraftEntity::getAuthorMemberId).filter(Objects::nonNull).forEach(authorIds::add);
        Map<Long, String> nicknames = new HashMap<>();
        for (ProfileEntity p : profiles.findAllById(authorIds)) {
            nicknames.put(p.getUserId(), p.getNickname());
        }
        BoardCatalogSnapshot s = catalog.snapshot();
        String base = site.current().map(SiteValues::publicUrl).filter(u -> u != null && !u.isBlank()).map(u -> u.strip().replaceAll("/+$", "")).orElse(null);
        List<HotdealUrlDraftView.Draft> out = new ArrayList<>();
        for (HotdealUrlDraftEntity r : rows) {
            Long authorId = r.getStatus() == HotdealUrlDraftStatus.PUBLISHED && r.getAuthorMemberId() != null ? r.getAuthorMemberId() : settingAuthor;
            HotdealUrlDraftView.Author author = authorId == null ? null : new HotdealUrlDraftView.Author(Long.toString(authorId), nicknames.get(authorId));
            EffectiveBoard b = s.board(r.getBoardId()).orElse(null);
            HotdealUrlDraftView.BoardRef board = new HotdealUrlDraftView.BoardRef(Long.toString(r.getBoardId()), b == null ? "" : b.name(), b == null ? null : b.nameEn());
            HotdealUrlDraftEntity.Deal d = r.deal();
            HotdealUrlDraftView.Deal deal = new HotdealUrlDraftView.Deal(d.title(), d.imageUrl() == null ? null : new HotdealUrlDraftView.Image(d.imageUrl()), d.storeName(),
                    d.dealPrice(), d.normalPrice(), d.shippingFee(), d.endsAt(), d.stockState(), d.priceBasisKind(), d.dutyIncluded(), d.priceBasis(), d.couponNote(),
                    d.prefixId() == null ? null : Long.toString(d.prefixId()), d.body());
            HotdealUrlDraftView.Failure failure = r.getStatus() == HotdealUrlDraftStatus.FAILED && r.getFailureCode() != null
                    ? new HotdealUrlDraftView.Failure(r.getFailureCode(), messages.get(new MessageRef("hotdeal.draft.failure." + r.getFailureCode()))) : null;
            HotdealUrlDraftView.Published published = r.getStatus() == HotdealUrlDraftStatus.PUBLISHED && r.getPublishedPostId() != null
                    ? new HotdealUrlDraftView.Published(Long.toString(r.getPublishedPostId()), base == null ? null : base + "/posts/" + r.getPublishedPostId(),
                            r.getPublishedAt()) : null;
            out.add(new HotdealUrlDraftView.Draft(Long.toString(r.getId()), r.getStatus().name(), r.getSourceUrl(), r.getProductHost(), r.getFinalHost(),
                    r.isAffiliate(), board, author, deal, failure, published, r.isUseAi(), r.getCreatedAt(), r.getUpdatedAt()));
        }
        return out;
    }

    // ── 도우미 ────────────────────────────────────────────────────────────

    static boolean dealBoard(EffectiveBoard b) {
        return b.active() && BoardFields.KIND_DEAL.equals(b.kind());
    }

    private static long requireId(String idText) {
        Long id = parseId(idText);
        if (id == null) {
            throw new HotdealDraftNotFoundException();
        }
        return id;
    }

    static Long parseId(String raw) {
        if (raw == null || raw.isBlank() || raw.strip().length() > 19) {
            return null;
        }
        try {
            long id = Long.parseLong(raw.strip());
            return id > 0 ? id : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String blankToNull(String v) {
        return v == null || v.isBlank() ? null : v.strip();
    }

    private static Long nonNegative(Long v) {
        return v == null || v < 0 ? null : v;
    }

    private static String cut(String v, int max) {
        if (v == null) {
            return null;
        }
        String t = v.strip();
        return t.length() > max ? t.substring(0, max) : t;
    }

    private static String checksJson(HotdealUrlDraftRequest.Checks c) {
        return "{\"lowestPrice\":" + Boolean.TRUE.equals(c.lowestPrice()) + ",\"finalPrice\":" + Boolean.TRUE.equals(c.finalPrice()) + ",\"endsAt\":"
                + Boolean.TRUE.equals(c.endsAt()) + "}";
    }
}
