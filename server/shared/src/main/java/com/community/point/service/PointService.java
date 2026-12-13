package com.community.point.service;

import com.community.grade.service.XpService;
import com.community.point.dto.PointLotRules;
import com.community.point.dto.PointRules;
import com.community.point.dto.PointTierRules;
import com.community.point.dto.PointTierValues;
import com.community.point.entity.PointBoardTier;
import com.community.point.entity.PointKind;
import com.community.point.entity.PointLotKind;
import com.community.point.entity.PointReason;
import com.community.point.exception.PointFrozenException;
import com.community.point.exception.PointInsufficientException;
import com.community.point.repository.master.PointLedgerWriter;
import com.community.point.repository.master.PointLedgerWriter.Balance;
import com.community.point.repository.master.PointLedgerWriter.Entry;
import com.community.point.repository.master.PointLedgerWriter.EntryLot;
import com.community.point.repository.master.PointLedgerWriter.Lot;
import com.community.point.repository.master.PointLedgerWriter.NewLot;
import com.community.point.repository.master.PointLedgerWriter.Shortfall;
import com.community.point.service.PointDeductionPolicy.Take;
import com.community.hotdeal.service.DealUrlKey;
import com.community.post.dto.PostSource;
import com.community.post.service.PostSources;
import com.community.restriction.entity.RestrictionType;
import com.community.restriction.service.MemberRestrictionService;
import com.community.zconfiguration.id.SnowflakeIdGenerator;
import com.community.zconfiguration.jpa.IsolatedSideWork;
import com.community.zconfiguration.time.ServiceTime;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 포인트 지급·회수·조정·사용·사용 취소·소멸의 <b>유일한 길</b> — docs/features/point-contract.md, docs/features/commerce-stage1-contract.md 「A」·「1-1 서버 세부」,
 * docs/domain/commerce.md 5절. 모든 쓰기는 회원의 잔액 행을 잠근 뒤(트랜잭션의 마지막 잠금) 원장·묶음·잔액을 같은 트랜잭션에서 바꾼다 — 묶음은 그 잠금 아래에서만 고친다.
 *
 * <ul>
 *   <li><b>묶음</b>: 적립 하나 = 무상 묶음 하나({@code free_valid_days} 뒤 소멸). 원장 줄마다 어느 묶음에 얼마 반영됐는지({@code point_ledger_lots})와 무상·유상 몫을 남긴다.
 *       <b>소멸일이 지난 묶음은 쓰지 않는다</b> — 사용·회수·차감 조정·미회수 상계 전에 그 회원의 지난 묶음을 먼저 소멸(EXPIRE) 처리한다(배치가 늦어도). 차감 순서는 {@link PointDeductionPolicy}.</li>
 *   <li><b>적립</b>({@link #earnPost}·{@link #earnComment}·{@link #likeBonus}·{@link #attendance}·{@link #signup}): 업무 트랜잭션 안에서 부른다. <b>적립 실패가 업무를 깨지 않는다</b> —
 *       {@link IsolatedSideWork}(세이브포인트) 안에서 하고 실패하면 0 이다(로그만). 하루 상한은 한국 시간 0시부터 그 사유로 <b>지급한 횟수</b>(원장 줄 — 지운 글·댓글도 센다).
 *       정상(ACTIVE) 회원만, <b>포인트 동결</b> 중이면 조용히 건너뛴다. 커머스 1-3(commerce.md 6-2): 게시판 {@code pointMode} OFF · 최소 글자 수 · 자기 글 댓글 · 같은 글 댓글 1회 ·
 *       작성 간격 · <b>하루 총 한도</b>(활동 적립 합 — 걸치면 남은 만큼만)를 잔액 행 잠금 아래에서 본다.
 *       <b>미회수가 있으면</b> 같은 트랜잭션에서 적립 줄 다음에 {@code REVOKE_DEBT_OFFSET} 줄로 min(빚, 무상 잔액)을 방금 만든 묶음부터 뺀다(대상 = 적립 줄 {@code LEDGER}).</li>
 *   <li><b>회수</b>({@link #revokeContent}): 지운 글·댓글의 <b>실제로 지급했던 양</b>만(작성 포인트 + 추천 보너스, 줄 따로), <b>무상에서만</b> — 그 적립 줄이 만든 묶음 먼저 → 다른 무상(차감 순서).
 *       0P 바닥이고 모자라면 미회수(잔액 행 {@code revoke_debt} + {@code point_revoke_shortfalls}, 같은 대상은 한 번만). 반영 0 이면 원장 줄은 없다. 숨김은 회수하지 않는다.</li>
 *   <li><b>복구 되돌림</b>({@link #restoreContent}): 회수 줄이 뺀 묶음으로 되돌리고(만료면 {@code restored_lot_valid_days} 새 묶음), 그 글의 미회수 기록을 지우며 빚을 줄인다.
 *       이미 상계로 갚은 몫은 새 무상 묶음으로 준다. {@code POST_RESTORE} 한 줄(합 0 이면 줄 없음), 같은 글에 한 번.</li>
 *   <li><b>조정</b>({@link #adjust}): 무상만 — +는 무상 묶음(미회수가 있으면 상계 — 5-4 「운영 지급」 포함), −는 무상에서만 0P 바닥(빚을 만들지 않는다). 정지·동결 회원에게도 한다.</li>
 *   <li><b>사용</b>({@link #use})·<b>사용 취소</b>({@link #cancelUse}): 돈 흐름이라 격리하지 않는다({@code MANDATORY} — 실패하면 업무도 실패). 동결이면 사용 거절. 사용 취소는 원래 묶음으로
 *       (만료된 묶음이면 같은 종류 새 묶음 {@code restored_lot_valid_days}).</li>
 *   <li><b>소멸</b>({@link #expireLot}): 소멸 배치가 묶음마다 부른다(조건부·멱등).</li>
 *   <li><b>경험치</b>(grade-level-contract 1절): 원장 줄을 쓸 때마다({@code line}) 같은 트랜잭션·같은 잠금 아래에서 {@link XpService#onLedgerLine} 이 경험치·레벨을 바꾼다
 *       (경험치에 드는 사유만 — 적립 경로의 세이브포인트 안이라 실패하면 그 적립과 함께 되돌아간다).</li>
 * </ul>
 */
@Service
public class PointService {

    private static final Logger log = LoggerFactory.getLogger(PointService.class);

    public static final String REF_POST = "POST";
    public static final String REF_COMMENT = "COMMENT";
    /** 미회수 상계 줄의 대상 — 그 적립 줄 */
    public static final String REF_LEDGER = "LEDGER";
    /** 소멸 줄의 대상 — 그 묶음 */
    public static final String REF_LOT = "LOT";
    /** 포인트 상점 구매·환불의 대상(1-2) */
    public static final String REF_POINT_SHOP_PURCHASE = "POINT_SHOP_PURCHASE";
    /** 출석 포인트·연속 보너스의 대상 — 그 출석 줄({@code point_attendances}, 1-3) */
    public static final String REF_ATTENDANCE = "ATTENDANCE";
    /** 가입 포인트의 대상 — 그 회원(멱등 {@code SIGNUP:USER:{user_id}}, 1-3) */
    public static final String REF_USER = "USER";
    /** 핫딜 종료 요청 보상의 대상 — 그 요청 줄({@code deal_end_requests.id}, V122 — 원장 유일로 요청마다 한 번) */
    public static final String REF_DEAL_END_REQUEST = "DEAL_END_REQUEST";
    /** 무료 로보티콘 팩 받기 보상의 대상 — 그 받기 줄({@code emoticon_acquisitions.id}, V142 — 원장 유일로 줄마다 한 번) */
    public static final String REF_EMOTICON_ACQUIRE = "EMOTICON_ACQUIRE";
    /** 보상 이벤트 지급·회수의 대상 — 그 줄 결과({@code reward_event_line_results.id}, V163 — 원장 유일로 줄마다 한 번) */
    public static final String REF_REWARD_EVENT_RESULT = "REWARD_EVENT_RESULT";
    /** 보상 이벤트 한 줄의 최대 포인트(event-admin-contract 「보상 줄」) */
    public static final int EVENT_REWARD_MAX = 100_000;
    /** 포인트 게임 룰렛 돌리기·당첨의 대상 — 그 돌린 기록({@code point_game_roulette_spins.id}, V235 — 원장 유일로 기록마다 한 번) */
    public static final String REF_ROULETTE_SPIN = "ROULETTE_SPIN";
    /** 포인트 게임 로또 번호 뽑기의 대상 — 한 번에 뽑은 묶음({@code point_game_lotto_draws.batch_id}, V235) */
    public static final String REF_LOTTO_DRAW = "LOTTO_DRAW";

    /**
     * 하루 총 한도에 드는 활동 적립(commerce.md 6-2 — 인기글 보상·운영 조정·충전 보너스·가입 포인트는 제외). 게시판 등급별 포인트(point-board-tier-contract 「규칙」)부터
     * 「쓰면 바로」 받는 것만 든다 — 추천 문턱 보너스({@code LIKE_BONUS})·우수 글({@code POST_FEATURED})·인기글 보상은 한도 밖이다.
     */
    public static final Set<PointReason> DAILY_TOTAL_REASONS = EnumSet.of(PointReason.ATTENDANCE, PointReason.ATTENDANCE_STREAK, PointReason.POST,
            PointReason.COMMENT);
    private static final List<String> DAILY_TOTAL_NAMES = DAILY_TOTAL_REASONS.stream().map(PointReason::name).toList();
    /** 작성 간격이 보는 적립(글·댓글 합쳐) */
    private static final Set<PointReason> WRITE_REASONS = EnumSet.of(PointReason.POST, PointReason.COMMENT);
    private static final List<String> WRITE_NAMES = WRITE_REASONS.stream().map(PointReason::name).toList();

    private static final EnumSet<PointLotKind> FREE_ONLY = EnumSet.of(PointLotKind.FREE);
    private static final EnumSet<PointLotKind> ALL_KINDS = EnumSet.allOf(PointLotKind.class);

    private final PointLedgerWriter ledger;
    private final PointPolicy policy;
    private final IsolatedSideWork isolated;
    private final SnowflakeIdGenerator ids;
    private final MemberRestrictionService restrictions;
    private final Clock clock;
    /** 경험치·레벨 — 시험 키트처럼 없이 만들면(null) 경험치를 세지 않는다 */
    private final XpService xp;

    /** 경험치 없이(시험 키트) */
    public PointService(PointLedgerWriter ledger, PointPolicy policy, IsolatedSideWork isolated, SnowflakeIdGenerator ids, MemberRestrictionService restrictions,
                        ObjectProvider<Clock> clocks) {
        this(ledger, policy, isolated, ids, restrictions, clocks, null);
    }

    @Autowired
    public PointService(PointLedgerWriter ledger, PointPolicy policy, IsolatedSideWork isolated, SnowflakeIdGenerator ids, MemberRestrictionService restrictions,
                        ObjectProvider<Clock> clocks, XpService xp) {
        this.xp = xp;
        this.ledger = ledger;
        this.policy = policy;
        this.isolated = isolated;
        this.ids = ids;
        this.restrictions = restrictions;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    /** 조정 결과 — {@code applied} 는 실제 반영값(부호 포함, 0 이면 원장 줄 없음), {@code balance} 는 반영(과 미회수 상계) 뒤 합계 */
    public record Adjusted(long applied, long balance) {
    }

    // ── 적립 ────────────────────────────────────────────────────────────────

    /**
     * 글 적립 맥락 — 글을 저장한 트랜잭션에서 넘긴다(비회원 글은 부르지 않는다).
     *
     * @param plainText        본문의 보이는 글자({@code ContentBody.plain()} — 서식 태그는 이미 빠졌다). 공백은 여기서 뺀다
     * @param pointMode        게시판 유효 {@code pointMode} — {@code OFF} 면 그 게시판 글·댓글·추천 보너스는 0(확정 2), 아니면 등급 {@code NORMAL}·{@code INFO}·{@code CORE}
     *                         (point-board-tier-contract — 쓰면 바로 금액·최소 글자 수·사진 최소는 그 등급 값)
     * @param minLengthApplied 게시판 유효 「적립 최소 글자 수 적용」 — false 면 글 본문 최소 글자 수만 빠진다(확정 1)
     * @param imageCount       본문 사진 수(올린 이미지 — {@code ContentBody.imageIds()}) — 등급의 사진 최소가 본다
     */
    public record PostEarn(long userId, long postId, String plainText, String pointMode, boolean minLengthApplied, int imageCount) {

        /** 등급 없이(포인트 켬 = 일반 등급, 사진 0장) — 1-3 시험·예전 호출 모양 */
        public PostEarn(long userId, long postId, String plainText, boolean boardPoints, boolean minLengthApplied) {
            this(userId, postId, plainText, boardPoints ? PointBoardTier.NORMAL.name() : PointBoardTier.OFF, minLengthApplied, 0);
        }
    }

    /**
     * 댓글 적립 맥락 — 댓글을 저장한 트랜잭션에서 넘긴다(비회원 댓글은 부르지 않는다).
     *
     * @param postAuthorId 댓글이 달린 글의 작성자(비회원 글이면 null) — 「자기 글 댓글 제외」가 본다
     * @param plainText    댓글의 보이는 글자
     * @param boardPoints  게시판 유효 {@code pointMode} 가 ON 인가
     */
    public record CommentEarn(long userId, long commentId, long postId, Long postAuthorId, String plainText, boolean boardPoints) {
    }

    /** 출석 지급 결과 — 출석 포인트·연속 보너스로 실제 준 양(동결·한도·꺼짐이면 0) */
    public record AttendanceEarned(long earned, long streakBonus) {
    }

    /**
     * 글 작성 적립(commerce.md 6-2, 계약 「1-3」) — 게시판 포인트 끔 → 꺼짐·상한 0 → 본문 최소 글자 수(게시판 스위치가 켜졌을 때) 를 먼저 보고,
     * 잔액 행 잠금 아래에서 이미 지급 → 하루 상한(횟수) → 작성 간격 → 하루 총 한도(남은 만큼만)를 본다. 조건에 걸려도 글은 그대로 올라간다(0 일 뿐).
     *
     * @return 지급한 포인트(없으면 0 — 꺼짐·조건 미달·상한·정지·동결·이미 지급·실패). 미회수 상계로 바로 빠진 양도 지급한 양에 든다
     */
    public long earnPost(PostEarn post) {
        // 정책 읽기도 세이브포인트 안에서 — 읽다 실패한 문장이 업무 트랜잭션을 망가뜨리지 않게
        Optional<PointBoardTier> tier = PointBoardTier.ofMode(post.pointMode());
        if (tier.isEmpty()) {
            return 0L; // 게시판 포인트 끔
        }
        return isolated.run("point:earn", () -> {
            PointTierRules tiers = policy.tiers();
            if (excluded(post.userId(), tiers)) {
                return 0L; // AI 회원(ai-members-contract 정책 10)·운영팀 계정(스위치)은 포인트를 받지 않는다
            }
            PointRules rules = policy.current();
            PointTierValues values = tiers.values(tier.get(), rules);
            if (values.postPoints() <= 0 || rules.postDailyCap() <= 0) {
                return 0L;
            }
            if (post.minLengthApplied() && visibleLength(post.plainText()) < values.minLength()) {
                return 0L;
            }
            if (post.imageCount() < values.minImages()) {
                return 0L;
            }
            // 정보 등급 「같은 출처 링크는 한 번만」 — 링크 열쇠마다 잠그고(동시에 쓴 두 글이 둘 다 처음이 되지 않게) 이미 받은 열쇠가 있으면 0
            List<String> keys = tier.get() == PointBoardTier.INFO && tiers.infoSourceOnce() ? sourceKeys(post.postId()) : List.of();
            BooleanSupplier claimed = keys.isEmpty() ? null : () -> {
                ledger.lockSourceKeys(keys);
                return ledger.sourceClaimed(keys);
            };
            long given = grant(post.userId(), PointReason.POST, REF_POST, post.postId(), values.postPoints(), rules.postDailyCap(), rules, claimed);
            if (given > 0 && !keys.isEmpty()) {
                ledger.claimSources(keys, post.postId(), post.userId(), clock.instant());
            }
            return given;
        }, 0L);
    }

    /**
     * 댓글 작성 적립(commerce.md 6-2, 계약 「1-3」) — 게시판 포인트 끔 → 꺼짐·상한 0 → 댓글 최소 글자 수 → 자기 글 댓글(켜졌을 때) 을 먼저 보고, 잔액 행 잠금 아래에서
     * 이미 지급 → 하루 상한 → 같은 글 댓글 적립 1회(켜졌을 때, 지운 댓글로 받은 것도 센다) → 작성 간격 → 하루 총 한도. 조건에 걸려도 댓글은 그대로 올라간다.
     *
     * @return 지급한 포인트(없으면 0)
     */
    public long earnComment(CommentEarn comment) {
        return isolated.run("point:earn", () -> {
            if (excluded(comment.userId(), policy.tiers())) {
                return 0L; // AI 회원은 포인트를 받지 않는다(정책 10) · 운영팀 계정(스위치)
            }
            PointRules rules = policy.current();
            if (!comment.boardPoints() || rules.commentPoints() <= 0 || rules.commentDailyCap() <= 0) {
                return 0L;
            }
            if (visibleLength(comment.plainText()) < rules.commentMinLength()) {
                return 0L;
            }
            if (rules.commentOwnPostExcluded() && comment.postAuthorId() != null && comment.postAuthorId() == comment.userId()) {
                return 0L;
            }
            BooleanSupplier oncePerPost = rules.commentOncePerPost()
                    ? () -> ledger.commentEarnedOnPost(comment.userId(), comment.postId(), comment.commentId()) : null;
            return grant(comment.userId(), PointReason.COMMENT, REF_COMMENT, comment.commentId(), rules.commentPoints(), rules.commentDailyCap(), rules, oncePerPost);
        }, 0L);
    }

    /**
     * 추천 받음 보너스 — 추천을 저장하고 추천 수를 올린 <b>같은 트랜잭션</b>에서(글·댓글 행 갱신으로 같은 대상의 추천이 줄을 선 뒤) 부른다.
     * 방금 추천한 회원이 인정되는 회원이고, 그 대상의 인정된 추천이 <b>정확히 문턱 개</b>가 됐을 때만 작성자에게 한 번 준다(문턱 뒤의 추천·나중에 인정된 추천은 소급하지 않는다).
     * <b>늘 보류로 남긴다</b> — 최소 {@link #LIKE_BONUS_MIN_HOLD_HOURS}(24시간, 그 등급 보류 시간이 더 길면 그것). 확정 배치가 그때 인정된 추천이 아직 문턱 이상인지 다시 보고,
     * 아래로 줄었으면 취소한다({@link HeldRelease#LIKES_DROPPED}). 취소된 뒤 다시 문턱에 닿으면 새 보류가 생긴다(원장·대기 보류 중복 막기는 그대로).
     * 게시판 {@code pointMode} 가 OFF 면 0(확정 2). <b>하루 총 한도 밖</b>(point-board-tier-contract 「규칙」).
     *
     * <p>게시판 등급별(point-board-tier-contract): 금액은 글이면 그 게시판 등급의 {@code likeBonusPoints}, 댓글이면 전역 {@code likeBonusPoints}. 그 등급의 보류 시간이 0 보다 크면
     * 그만큼(최소 24시간) 보류({@code point_pending_grants}, 금액은 지금 정책값으로 고정)로 남긴다 — 확정은 관리자 배치. 하루 횟수({@code likeBonusDailyLimit})는 오늘 지급한 줄 + 오늘 시작해
     * 대기 중인 보류로 센다.
     *
     * @param refType   {@link #REF_POST} · {@link #REF_COMMENT}
     * @param pointMode 그 글·댓글이 있는 게시판의 유효 {@code pointMode}(OFF · NORMAL · INFO · CORE)
     * @return 지금 지급한 포인트(없거나 보류로 남겼으면 0)
     */
    public long likeBonus(Long authorId, String refType, long refId, long likerId, String pointMode) {
        Optional<PointBoardTier> tier = PointBoardTier.ofMode(pointMode);
        if (authorId == null || authorId == likerId || tier.isEmpty()) {
            return 0;
        }
        return isolated.run("point:like-bonus", () -> {
            PointRules rules = policy.current();
            PointTierRules tiers = policy.tiers();
            PointTierValues values = tiers.values(tier.get(), rules);
            int amount = REF_POST.equals(refType) ? values.likeBonusPoints() : rules.likeBonusPoints();
            if (amount <= 0 || rules.likeBonusDailyLimit() <= 0) {
                return 0L;
            }
            int threshold = rules.likeBonusThreshold();
            if (ledger.aiMember(likerId) || excluded(authorId, tiers)) {
                return 0L; // AI 회원 글·운영팀 계정 글(스위치)은 보너스가 없고, AI 의 추천은 세지 않는다(정책 10)
            }
            if (!ledger.recognizedLiker(likerId)) {
                return 0L; // 인정되지 않는 추천은 수를 바꾸지 않는다 — 문턱을 채울 수 없다
            }
            if (ledger.recognizedLikes(refType, refId, authorId, threshold + 1) != threshold) {
                return 0L;
            }
            int cap = rules.likeBonusDailyLimit();
            BooleanSupplier overCap = () -> ledger.countSince(authorId, PointReason.LIKE_BONUS.name(), todayStartId())
                    + ledger.pendingCountSince(authorId, PointReason.LIKE_BONUS.name(), todayStartId()) >= cap;
            // 늘 보류 — 최소 LIKE_BONUS_MIN_HOLD_HOURS(24시간, 등급 보류가 더 길면 그것). 확정 때 추천이 문턱 아래로 줄었으면 취소(사용자 2026-12-11)
            hold(authorId, PointReason.LIKE_BONUS, refType, refId, amount, Math.max(values.holdHours(), LIKE_BONUS_MIN_HOLD_HOURS), overCap);
            return 0L;
        }, 0L);
    }

    /**
     * 추천 보너스 최소 보류 시간 — 추천은 되돌릴 수 있어서(글 추천 되돌리기 · 댓글 비추천으로 추천 풀기) 바로 주지 않고 이만큼 지난 뒤
     * 그때도 인정된 추천이 문턱 이상이면 준다({@link #releaseHeld}). 사용자 결정 2026-12-11 「24시간 지나서도 추천이 유지되면 주고 아니면 회수」.
     */
    public static final int LIKE_BONUS_MIN_HOLD_HOURS = 24;

    /** {@link #likeBonus(Long, String, long, long, String)} — 게시판 포인트 켬(일반 등급)·끔으로만(1-3 시험 모양) */
    public long likeBonus(Long authorId, String refType, long refId, long likerId, boolean boardPoints) {
        return likeBonus(authorId, refType, refId, likerId, boardPoints ? PointBoardTier.NORMAL.name() : PointBoardTier.OFF);
    }

    /** 우수 글 선정 보상의 결과 — 지금 준 양, 보류로 남긴 양과 확정 예정 시각(없으면 0 · null) */
    public record FeatureReward(long granted, long held, Instant releaseAt) {

        public static final FeatureReward NONE = new FeatureReward(0, 0, null);
    }

    /**
     * 우수 글 선정 보상(point-board-tier-contract) — 운영자가 글을 우수 글로 선정한 트랜잭션에서 부른다. 그 게시판 등급의 {@code featuredPoints}(0 이면 없음 — 선정만), 끈 게시판·
     * 비회원 글·AI 회원·운영팀 계정(스위치)이면 없음. 보류 시간이 0 보다 크면 보류로 남기고(금액 고정), 아니면 바로 {@code POST_FEATURED}(대상 글 — 원장 유일로 글마다 한 번,
     * 다시 선정해도 두 번 주지 않는다). 하루 총 한도 밖. <b>실패해도 선정은 그대로</b>(세이브포인트).
     */
    public FeatureReward featurePost(Long authorId, long postId, String pointMode) {
        Optional<PointBoardTier> tier = PointBoardTier.ofMode(pointMode);
        if (authorId == null || tier.isEmpty()) {
            return FeatureReward.NONE;
        }
        return isolated.run("point:feature", () -> {
            PointRules rules = policy.current();
            PointTierRules tiers = policy.tiers();
            PointTierValues values = tiers.values(tier.get(), rules);
            if (values.featuredPoints() <= 0 || excluded(authorId, tiers)) {
                return FeatureReward.NONE;
            }
            if (values.holdHours() > 0) {
                Instant at = hold(authorId, PointReason.POST_FEATURED, REF_POST, postId, values.featuredPoints(), values.holdHours(), null);
                return at == null ? FeatureReward.NONE : new FeatureReward(0, values.featuredPoints(), at);
            }
            long given = grant(authorId, PointReason.POST_FEATURED, REF_POST, postId, values.featuredPoints(), null, rules, null);
            return given == 0 ? FeatureReward.NONE : new FeatureReward(given, 0, null);
        }, FeatureReward.NONE);
    }

    /**
     * 인기글 보상(point-board-tier-contract 「인기글 보상」) — 인기글 보상 배치가 글마다 부른다(배치 덩어리 트랜잭션 안 — 실패하면 그 글만 실패로 남는다). 사유 {@code POPULAR},
     * 대상 그 글(원장 유일 — 두 번 돌아도 한 번). 하루 총 한도 밖, 정상 회원·동결·미회수 상계는 다른 적립과 같다. AI 회원·운영팀 계정(스위치)은 주지 않는다.
     *
     * @return 지급한 포인트(없으면 0)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public long popularReward(long userId, long postId, int points) {
        if (points <= 0 || excluded(userId, policy.tiers())) {
            return 0L;
        }
        return grant(userId, PointReason.POPULAR, REF_POST, postId, points, null, policy.current(), null);
    }

    /**
     * 구매 인증 승인 보너스(trial-group-contract 「구현 결정」 13) — 매니저·운영자가 구매 인증을 승인한 트랜잭션에서 부른다. 사유 {@code PURCHASE_PROOF}, 대상 그 글
     * (원장 유일 — 다시 승인해도 한 번). 하루 총 한도 밖, 정상 회원·동결·미회수 상계는 다른 적립과 같다. AI 회원·운영팀 계정(스위치)은 주지 않는다. 금액 0 이면 없음.
     * <b>실패해도 승인은 그대로</b>(세이브포인트).
     *
     * @return 지급한 포인트(없으면 0)
     */
    public long purchaseProofReward(long userId, long postId, int points) {
        if (points <= 0) {
            return 0L;
        }
        return isolated.run("point:purchase-proof", () -> excluded(userId, policy.tiers()) ? 0L
                : grant(userId, PointReason.PURCHASE_PROOF, REF_POST, postId, points, null, policy.current(), null), 0L);
    }

    /**
     * 개척자 포인트 보너스(pioneer-history-contract 「특권」, V342) — 개척자 줄을 세운 글쓰기 트랜잭션에서 부른다. 그 글의 글쓰기 지급액 × (배수 − 1) 을 {@code PIONEER_BONUS} 보류로
     * 남긴다(확정 예정 = 지금 + holdDays, 금액 고정). 지급은 개척자 확정 때 개척자 배치가 {@link #releaseHeld} 로 한다(보류 확정 배치는 이 사유를 건너뛴다). AI 회원·운영팀 계정(스위치)·
     * 정상 아님·동결이면 없음. <b>실패해도 글쓰기·줄 서기는 그대로</b>(세이브포인트).
     *
     * @param postPoints 그 글의 글쓰기 지급액({@link #earnPost} 의 반환)
     * @return 보류한 금액(없으면 0)
     */
    public int pioneerBonus(long userId, long postId, long postPoints, int multiplier, int holdDays) {
        long amount = postPoints * Math.max(0, multiplier - 1);
        if (amount <= 0 || holdDays <= 0) {
            return 0;
        }
        int fixed = (int) Math.min(Integer.MAX_VALUE, amount);
        return isolated.run("point:pioneer-bonus", () -> {
            if (excluded(userId, policy.tiers())) {
                return 0;
            }
            return hold(userId, PointReason.PIONEER_BONUS, REF_POST, postId, fixed, holdDays * 24, null) == null ? 0 : fixed;
        }, 0);
    }

    /** 보류 확정 판정 — 확정했거나, 지급하지 않고 취소한 까닭(취소 까닭 코드로 남긴다) */
    public enum HeldRelease {
        RELEASED,
        /** 글·댓글이 사라졌거나 숨겨졌다 */
        TARGET_GONE,
        /** 우수 글 선정이 취소됐다 */
        UNFEATURED,
        /** 정상(ACTIVE) 회원이 아니다 */
        MEMBER_INACTIVE,
        /** 포인트 동결 중 */
        POINT_FROZEN,
        /** 추천 보너스 — 확정 때 인정된 추천이 문턱 아래로 줄었다(추천 되돌리기 · 비추천으로 추천 풀기) */
        LIKES_DROPPED
    }

    /**
     * 보류 하나를 확정한다(관리자 배치 {@code point-pending-release} — 보류 행을 잠근 같은 트랜잭션). 확정 때 다시 본다: 대상이 사라졌거나 숨겨졌으면 · 우수 글 선정이 취소됐으면 ·
     * (추천 보너스) 인정된 추천이 문턱 아래로 줄었으면 ·
     * 정상 회원이 아니면 · 포인트 동결 중이면 주지 않는다(부르는 쪽이 취소로 남긴다). 그 밖이면 지급 한 길({@code grant} — 원장 유일로 이미 준 대상이면 0 이어도 확정)로 보류 때 고정한
     * 금액을 준다. 하루 횟수는 보류를 시작할 때 셌으므로 다시 세지 않는다. <b>격리하지 않는다</b> — 실패하면 배치가 그 건을 실패로 남긴다.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public HeldRelease releaseHeld(long userId, PointReason reason, String refType, long refId, int amount) {
        Instant now = clock.instant();
        if (!ledger.contentAlive(refType, refId, now)) {
            return HeldRelease.TARGET_GONE;
        }
        if (reason == PointReason.POST_FEATURED && !ledger.featureActive(refId)) {
            return HeldRelease.UNFEATURED;
        }
        if (reason == PointReason.LIKE_BONUS) {
            int threshold = policy.current().likeBonusThreshold();
            if (threshold > 0 && ledger.recognizedLikes(refType, refId, userId, threshold) < threshold) {
                return HeldRelease.LIKES_DROPPED; // 보류한 사람 = 글·댓글 작성자 — 그 사람 말고 인정된 추천이 아직 문턱 이상이어야 준다
            }
        }
        if (!ledger.earnable(userId)) {
            return HeldRelease.MEMBER_INACTIVE;
        }
        if (restrictions.hasActive(userId, RestrictionType.POINT_FREEZE)) {
            return HeldRelease.POINT_FROZEN;
        }
        grant(userId, reason, refType, refId, amount, null, policy.current(), null);
        return HeldRelease.RELEASED;
    }

    /** 보류 취소 까닭 — 삭제(본인·운영자) */
    public static final String CANCEL_DELETED = "DELETED";
    /** 보류 취소 까닭 — 신고·운영자·스텝 숨김 */
    public static final String CANCEL_HIDDEN = "HIDDEN";

    /**
     * 그 글·댓글의 대기 중인 보류를 취소한다 — 숨김(신고 자동 숨김·운영자·스텝 숨김)·선정 취소가 일어나는 <b>같은 트랜잭션</b>에서 부른다(삭제는 {@link #revokeContent} 가 함께 한다).
     * <b>실패해도 업무는 그대로</b>(세이브포인트 — 확정 배치가 대상·선정을 다시 본다).
     *
     * @param reason       그 사유만(null 이면 모든 사유)
     * @param cancelReason 취소 까닭 코드({@link #CANCEL_HIDDEN} · {@link HeldRelease#UNFEATURED} 등)
     * @return 취소한 보류 수
     */
    public int cancelHeld(String refType, long refId, PointReason reason, String cancelReason) {
        return isolated.run("point:cancel-held", () -> ledger.cancelPending(refType, refId, reason == null ? null : reason.name(), cancelReason, clock.instant()), 0);
    }

    /**
     * 출석 지급(계약 「1-3 출석체크」) — 출석 줄을 넣은 같은 트랜잭션에서 부른다. 출석 포인트({@code ATTENDANCE}) 다음 연속 보너스({@code ATTENDANCE_STREAK} — 연속 일수가
     * {@code attendanceStreakDays} 의 배수인 날, 둘 중 0 이면 끔). 대상은 둘 다 그 출석 줄. 하루 총 한도·미회수 상계·동결·정상 회원 규칙은 다른 활동 적립과 같다.
     * <b>적립 실패는 출석을 깨지 않는다</b> — 각각 세이브포인트(실패하면 그 몫만 0).
     *
     * @param streak 이 출석의 연속 일수(1 이상)
     */
    public AttendanceEarned attendance(long userId, long attendanceId, int streak) {
        long earned = isolated.run("point:attendance", () -> {
            PointRules rules = policy.current();
            if (rules.attendancePoints() <= 0) {
                return 0L;
            }
            return grant(userId, PointReason.ATTENDANCE, REF_ATTENDANCE, attendanceId, rules.attendancePoints(), null, rules, null);
        }, 0L);
        long bonus = isolated.run("point:attendance-streak", () -> {
            PointRules rules = policy.current();
            if (!rules.streakBonusEnabled() || streak <= 0 || streak % rules.attendanceStreakDays() != 0) {
                return 0L;
            }
            return grant(userId, PointReason.ATTENDANCE_STREAK, REF_ATTENDANCE, attendanceId, rules.attendanceStreakBonus(), null, rules, null);
        }, 0L);
        return new AttendanceEarned(earned, bonus);
    }

    /**
     * 가입 포인트(commerce.md 6-2, 계약 「1-3」 확정 3·4) — 이메일 첫 인증(가입 완료)·확인된 이메일의 소셜 가입 트랜잭션에서 부른다(2026-11-17 사용자 결정 — 전에는 본인인증 때). 계정마다 평생 한 번({@code SIGNUP} + 대상 {@code USER:{user_id}} — 원장 유일 색인).
     * {@code signupPoints} 가 0 이면 없음. 그때 포인트 동결이거나 정상 회원이 아니면 주지 않고 나중에도 주지 않는다(다시 부를 길이 없다). 하루 총 한도에 들지 않는다. 미회수가 있으면 상계한다.
     * <b>실패해도 인증·가입은 성공한다</b>(세이브포인트).
     *
     * @return 지급한 포인트(없으면 0)
     */
    public long signup(long userId) {
        return isolated.run("point:signup", () -> {
            PointRules rules = policy.current();
            if (rules.signupPoints() <= 0) {
                return 0L;
            }
            return grant(userId, PointReason.SIGNUP, REF_USER, userId, rules.signupPoints(), null, rules, null);
        }, 0L);
    }

    /**
     * 핫딜 종료 요청 보상(hotdeal-contract 서버 단계 고정 규칙 5) — 의심 구간에 종료를 요청한 회원에게, 그 딜이 끝난 트랜잭션(작성자·운영진·자동 종료)에서 부른다.
     * 사유 {@code DEAL_END_REQUEST}, 대상 = 그 요청 줄(원장 유일 — 같은 요청에 두 번 주지 않는다). 금액 {@code dealEndRequestPoints} · 하루(한국 0시) 지급 횟수
     * {@code dealEndRequestDailyLimit}(포인트 정책 소유, 둘 중 0 이면 끔). 하루 총 한도에 들지 않는다(인기글 보상과 같은 보상 계열). 동결·정상 회원 아님·미회수 상계는 다른 적립과 같다.
     * 하루 횟수는 잔액 행 잠금 아래에서 세므로 동시 종료가 넘지 못한다. <b>실패해도 종료는 그대로</b>(세이브포인트).
     *
     * @return 지급한 포인트(없으면 0)
     */
    public long dealEndRequestReward(long userId, long requestId) {
        return isolated.run("point:deal-end-request", () -> {
            PointRules rules = policy.current();
            if (rules.dealEndRequestPoints() <= 0 || rules.dealEndRequestDailyLimit() <= 0) {
                return 0L;
            }
            return grant(userId, PointReason.DEAL_END_REQUEST, REF_DEAL_END_REQUEST, requestId, rules.dealEndRequestPoints(), rules.dealEndRequestDailyLimit(), rules,
                    null);
        }, 0L);
    }

    /**
     * 무료 로보티콘 팩 받기 보상(emoticon-contract 가정 6 — S1) — 다른 회원이 작가의 무료 팩을 <b>처음</b> 받은 트랜잭션에서 부른다(받기 줄을 넣은 뒤). 사유
     * {@code EMOTICON_CREATOR_REWARD}, 대상 = 그 받기 줄({@code EMOTICON_ACQUIRE} — 원장 유일로 줄마다 한 번 = 같은 회원의 같은 팩은 빼고 다시 받아도 처음 한 번만).
     * 작가 하루 상한은 <b>포인트 합</b>({@code dailyCap}, 한국 0시부터 이 사유로 받은 양 — 걸치면 남은 만큼만)이고 잔액 행 잠금 아래에서 세므로 동시 받기가 넘지 못한다.
     * 하루 총 한도(활동 적립)에 들지 않는다(보상 계열 — 인기글 보상·핫딜 종료 요청 보상과 같다). 동결·정상 회원 아님·미회수 상계는 다른 적립과 같다.
     * <b>인정된 받기</b>만 센다 — 본인(작가) 아님 · 받은 회원이 이메일 인증 정상 회원이고 등급이 가장 낮은 등급(새싹)보다 높다(인정된 추천과 같은 판정 + 이메일 인증 —
     * {@link PointLedgerWriter#recognizedAcquirer}). 운영 팩·유료 팩 제외는 부르는 쪽이 본다.
     * <b>실패해도 받기는 그대로</b>(판정·적립 모두 세이브포인트 안 — point-contract 가정 1).
     *
     * @param acquirerId 받은 회원
     * @param points     한 번 보상({@code reward_per_acquire}, 0 이면 끔)
     * @param dailyCap   작가 하루 상한(P)
     * @return 지급한 포인트(없으면 0)
     */
    public long emoticonCreatorReward(long creatorId, long acquirerId, long acquisitionId, int points, int dailyCap) {
        if (points <= 0 || dailyCap <= 0 || creatorId == acquirerId) {
            return 0;
        }
        return isolated.run("point:emoticon-creator-reward", () -> {
            if (!ledger.recognizedAcquirer(acquirerId)) {
                return 0L; // 인정되지 않는 받기 — 이메일 인증 전·정지·새싹
            }
            if (!ledger.earnable(creatorId)) {
                return 0L;
            }
            if (restrictions.hasActive(creatorId, RestrictionType.POINT_FREEZE)) {
                return 0L;
            }
            Account a = open(creatorId);
            if (ledger.exists(PointReason.EMOTICON_CREATOR_REWARD.name(), REF_EMOTICON_ACQUIRE, acquisitionId)) {
                return 0L;
            }
            long left = dailyCap - ledger.earnedSince(creatorId, List.of(PointReason.EMOTICON_CREATOR_REWARD.name()), todayStartId());
            if (left <= 0) {
                log.debug("작가 하루 상한이라 받기 보상을 주지 않는다 creatorId={}", creatorId);
                return 0L;
            }
            long give = Math.min(points, left);
            if (a.debt > 0) {
                expireDue(a); // 상계는 차감이다 — 지난 묶음을 먼저 소멸
            }
            Credit credit = creditNewLot(a, PointReason.EMOTICON_CREATOR_REWARD, give, null, REF_EMOTICON_ACQUIRE, acquisitionId, null);
            offsetDebt(a, credit);
            return give;
        }, 0L);
    }

    /** 가입 포인트를 받았나 */
    public boolean signupReceived(long userId) {
        return ledger.exists(PointReason.SIGNUP.name(), REF_USER, userId);
    }

    /** 오늘(한국 시간 0시부터) 그 사유로 지급한 횟수 */
    public int countToday(long userId, PointReason reason) {
        return ledger.countSince(userId, reason.name(), todayStartId());
    }

    /** 오늘(한국 시간 0시부터) 활동 적립({@link #DAILY_TOTAL_REASONS})으로 지급한 양의 합 — 하루 총 한도가 세는 값(상계 전 양, 지운 글로 받은 것도) */
    public long earnedToday(long userId) {
        return ledger.earnedSince(userId, DAILY_TOTAL_NAMES, todayStartId());
    }

    /**
     * 적립 최소 글자 수가 세는 글자 수 — 보이는 글자(서식 태그는 이미 빠진 것)에서 <b>모든 공백</b>(유니코드 공백·줄바꿈·NBSP·폭 없는 공백 포함)을 빼고 코드 포인트로 센다.
     */
    public static int visibleLength(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        return (int) text.codePoints().filter(cp -> !blank(cp)).count();
    }

    private static boolean blank(int cp) {
        return Character.isWhitespace(cp) || Character.isSpaceChar(cp) || cp == 0x200B || cp == 0x200C || cp == 0x200D || cp == 0x2060 || cp == 0xFEFF
                || cp == 0x180E;
    }

    // ── 회수·복구 ───────────────────────────────────────────────────────────

    /**
     * 지운 글·댓글의 포인트 회수 — 작성 포인트와 그 대상이 받은 추천 보너스를 따로 회수한다(원장 줄·미회수 기록도 따로).
     *
     * @param refType {@link #REF_POST} · {@link #REF_COMMENT}
     * @return 실제로 회수한 합(양수, 없으면 0 — 모자란 양은 미회수로 남고 여기에 들지 않는다)
     */
    public long revokeContent(long userId, String refType, long refId) {
        PointReason earned = REF_POST.equals(refType) ? PointReason.POST : PointReason.COMMENT;
        PointReason revoke = REF_POST.equals(refType) ? PointReason.POST_REVOKE : PointReason.COMMENT_REVOKE;
        return isolated.run("point:revoke", () -> {
            // 대기 중인 보류(추천 보너스·우수 글)는 주지 않는다 — 잔액 행보다 먼저(확정 배치와 같은 잠금 차례: 보류 행 → 잔액 행)
            ledger.cancelPending(refType, refId, null, CANCEL_DELETED, clock.instant());
            long taken = revoke(userId, earned, revoke, refType, refId) + revoke(userId, PointReason.LIKE_BONUS, PointReason.LIKE_BONUS_REVOKE, refType, refId);
            if (REF_POST.equals(refType)) {
                taken += revoke(userId, PointReason.POST_FEATURED, PointReason.POST_FEATURED_REVOKE, refType, refId); // 확정 뒤 지운 우수 글(추천 보너스와 같은 규칙)
            }
            return taken;
        }, 0L);
    }

    /**
     * 지운 글을 복구했다 — 그 글로 회수했던 만큼 {@link PointReason#POST_RESTORE} 한 줄로 되돌려 준다(결정 7, 계약 「1-1 서버 세부」 — 관리자 게시글 관리, 상한 없음).
     *
     * <ul>
     *   <li>회수 줄(글 포인트·추천 보너스)이 뺀 묶음으로 되돌린다 — 소멸일이 지난 묶음이면 같은 종류의 새 묶음({@code restored_lot_valid_days}, {@code restored_from_lot_id}).
     *       묶음 추적 전(V85 이전)의 회수 줄은 어느 묶음인지 몰라 새 무상 묶음({@code free_valid_days})으로 준다.</li>
     *   <li>그 글의 미회수 기록을 지우고 빚을 min(빚, 모자란 양 합)만큼 줄인다. 모자란 양 중 이미 상계로 갚은 몫(모자란 양 합 − 줄인 빚)은 새 무상 묶음({@code free_valid_days})으로 준다.</li>
     *   <li>합이 0 이면 원장 줄은 없다(미회수 정리만). 탈퇴·삭제된 회원에게는 하지 않는다(정지 회원은 받는다). 같은 글에 한 번만(원장 유일 색인). 되돌림은 적립이 아니라 미회수 상계를 하지 않는다.</li>
     * </ul>
     * <b>되돌림 실패가 복구를 깨지 않는다</b>(세이브포인트 — 실패하면 0, 로그만).
     *
     * @return 되돌려 준 포인트(없으면 0)
     */
    public long restoreContent(long userId, long postId) {
        return isolated.run("point:restore", () -> restore(userId, postId), 0L);
    }

    // ── 조정 ────────────────────────────────────────────────────────────────

    /**
     * 운영 조정 — 부르는 서비스의 트랜잭션 안에서만(감사 기록·알림과 한 트랜잭션). <b>무상만</b>(5-4): +는 무상 묶음 하나({@code free_valid_days}, 미회수가 있으면 상계),
     * −는 무상에서만 0P 까지(반영값이 요청보다 작을 수 있다, 빚을 만들지 않는다). 범위·권한·큰 금액 문턱 검사는 부르는 쪽(관리자 서버)이 한다.
     *
     * @param delta 0 이 아닌 요청 값
     * @param note  회원에게 공개되는 사유
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Adjusted adjust(long userId, int delta, String note, long operatorId) {
        if (delta == 0) {
            throw new IllegalArgumentException("조정 값은 0 이 아니어야 한다");
        }
        Account a = open(userId);
        if (delta > 0) {
            if (a.debt > 0) {
                expireDue(a);
            }
            Credit credit = creditNewLot(a, PointReason.ADMIN_ADJUST, delta, note, null, null, operatorId);
            offsetDebt(a, credit);
            return new Adjusted(delta, a.total());
        }
        expireDue(a);
        long take = Math.min(-(long) delta, a.free);
        if (take == 0) {
            return new Adjusted(0, a.total());
        }
        debit(a, PointKind.REVOKE, PointReason.ADMIN_ADJUST, PointDeductionPolicy.allocate(ledger.usableLots(userId, FREE_ONLY, a.now), take, null), note, null, null,
                operatorId);
        return new Adjusted(-take, a.total());
    }

    // ── 보상 이벤트 ─────────────────────────────────────────────────────────

    /**
     * 보상 이벤트 지급(event-admin-contract 「보상 줄」 POINT, commerce.md 5-4) — 보상 이벤트의 줄 처리(줄마다 세이브포인트)가 부른다. <b>무상만</b>: 무상 묶음 하나({@code free_valid_days}
     * — 기본 1년), 사유 {@code EVENT_REWARD}, 대상 = 그 줄 결과({@code REWARD_EVENT_RESULT} — 원장 유일로 같은 줄은 한 번만). 하루 활동 한도에 들지 않는다. 미회수가 있으면 같은 트랜잭션에서
     * 적립 줄 다음에 상계한다(5-4 「운영 지급」). 정상 회원 판정·탈퇴·정지는 부르는 쪽(줄 결과 사유)이 본다. 유상은 만들 길이 없다.
     *
     * @param note 회원에게 보이는 사유(이벤트 이름)
     * @return 지급한 포인트(이미 지급한 줄이면 0)
     * @throws PointFrozenException 포인트 동결 중 — 잔액 행을 잡기 전에 던진다(아무것도 쓰지 않았다)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public long eventReward(long userId, long resultId, int points, String note, Long operatorId) {
        if (points <= 0 || points > EVENT_REWARD_MAX) {
            throw new IllegalArgumentException("이벤트 보상 포인트가 범위 밖이다: " + points);
        }
        if (restrictions.hasActive(userId, RestrictionType.POINT_FREEZE)) {
            throw new PointFrozenException();
        }
        Account a = open(userId);
        if (ledger.exists(PointReason.EVENT_REWARD.name(), REF_REWARD_EVENT_RESULT, resultId)) {
            return 0L;
        }
        if (a.debt > 0) {
            expireDue(a); // 상계는 차감이다 — 지난 묶음을 먼저 소멸
        }
        Credit credit = creditNewLot(a, PointReason.EVENT_REWARD, points, note, REF_REWARD_EVENT_RESULT, resultId, operatorId);
        offsetDebt(a, credit);
        return points;
    }

    /**
     * 보상 이벤트 회수 — 그 줄 결과로 지급했던 양을 <b>무상에서만 0P 까지</b> 뺀다(그 적립 줄이 만든 묶음 먼저 → 다른 무상, 차감 순서). <b>빚을 만들지 않는다</b>(운영 차감과 같다 —
     * 미회수 기록·{@code revoke_debt} 없음). 유상은 그대로. 반영 0 이면 원장 줄은 없다. 같은 줄 결과에 한 번만(원장 유일 + 부르는 쪽의 줄 결과 상태).
     *
     * @return 실제로 회수한 양(0 ~ 지급한 양)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public long eventRewardRevoke(long userId, long resultId, String note, Long operatorId) {
        Optional<Entry> earned = ledger.entry(userId, PointReason.EVENT_REWARD.name(), REF_REWARD_EVENT_RESULT, resultId);
        if (earned.isEmpty() || earned.get().delta() <= 0) {
            return 0L;
        }
        Account a = open(userId);
        if (ledger.exists(PointReason.EVENT_REWARD_REVOKE.name(), REF_REWARD_EVENT_RESULT, resultId)) {
            return 0L;
        }
        expireDue(a);
        long take = Math.min(earned.get().delta(), a.free);
        if (take > 0) {
            Long first = ledger.lotMadeBy(earned.get().id()).orElse(null);
            debit(a, PointKind.REVOKE, PointReason.EVENT_REWARD_REVOKE, PointDeductionPolicy.allocate(ledger.usableLots(userId, FREE_ONLY, a.now), take, first), note,
                    REF_REWARD_EVENT_RESULT, resultId, operatorId);
        }
        return take;
    }

    // ── 사용·사용 취소 ──────────────────────────────────────────────────────

    /**
     * 포인트 사용 — 업무(포인트 상점 구매 등)의 트랜잭션 안에서만, 업무의 다른 잠금(재고 등) 뒤에 마지막으로. 소멸일이 지난 묶음을 먼저 소멸 처리한 뒤 무상(소멸 임박순) → 유상(먼저 만든 순)으로 뺀다.
     *
     * @param amount 양수(1 줄 금액 — int 범위)
     * @param reason 사용 사유({@link PointKind#USE} — 예: {@link PointReason#POINT_SHOP_PURCHASE})
     * @param refType 대상 종류(예: {@link #REF_POINT_SHOP_PURCHASE}) — 사유·대상은 유일(같은 대상에 두 번 쓰지 않는다)
     * @return 사용 원장 줄 ID(사용 취소에 넘긴다)
     * @throws PointFrozenException       포인트 동결 중
     * @throws PointInsufficientException 쓸 수 있는 포인트가 모자라다
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public long use(long userId, long amount, PointReason reason, String refType, long refId) {
        if (amount <= 0 || amount > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("사용 양이 범위 밖이다: " + amount);
        }
        if (reason.kind(-amount) != PointKind.USE) {
            throw new IllegalArgumentException("사용 사유가 아니다: " + reason);
        }
        if (restrictions.hasActive(userId, RestrictionType.POINT_FREEZE)) {
            throw new PointFrozenException();
        }
        Account a = open(userId);
        expireDue(a);
        if (a.total() < amount) {
            throw new PointInsufficientException();
        }
        return debit(a, PointKind.USE, reason, PointDeductionPolicy.allocate(ledger.usableLots(userId, ALL_KINDS, a.now), amount, null), null, refType, refId, null);
    }

    /**
     * 적립(무상) 포인트만 사용 — 포인트 게임(point-games-contract 「쓰는 포인트」)처럼 <b>충전(유상) 포인트를 절대 빼면 안 되는</b> 사용. 차감 순서(무상 먼저)에 기대지 않고
     * 무상 묶음만 골라 뺀다(소멸 임박순). 그 밖은 {@link #use} 와 같다 — 업무 트랜잭션 안에서만, 동결이면 거절, 잔액 행 잠금 뒤 지난 묶음 소멸 → 잔액 확인.
     *
     * @param underLock 잔액 행을 잠근 <b>바로 뒤</b>(소멸·잔액 확인 전)에 부른다 — 같은 회원의 동시 요청이 줄을 선 상태에서 볼 업무 조건(하루 횟수·보관 한도 등). 던지면 아무것도 쓰지 않는다
     * @return 사용 원장 줄 ID
     * @throws PointFrozenException       포인트 동결 중
     * @throws PointInsufficientException 쓸 수 있는 <b>적립</b> 포인트가 모자라다(충전 포인트가 많아도)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public long useFree(long userId, long amount, PointReason reason, String refType, long refId, Runnable underLock) {
        if (amount <= 0 || amount > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("사용 양이 범위 밖이다: " + amount);
        }
        if (reason.kind(-amount) != PointKind.USE) {
            throw new IllegalArgumentException("사용 사유가 아니다: " + reason);
        }
        if (restrictions.hasActive(userId, RestrictionType.POINT_FREEZE)) {
            throw new PointFrozenException();
        }
        Account a = open(userId);
        if (underLock != null) {
            underLock.run();
        }
        expireDue(a);
        if (a.free < amount) {
            throw new PointInsufficientException();
        }
        return debit(a, PointKind.USE, reason, PointDeductionPolicy.allocate(ledger.usableLots(userId, FREE_ONLY, a.now), amount, null), null, refType, refId, null);
    }

    /**
     * 포인트 게임 룰렛 당첨 지급(point-games-contract 「룰렛 당첨」) — 돌리기({@link #useFree})와 같은 트랜잭션에서 그 뒤에 부른다(잔액 행은 이미 잠겼다). <b>무상만</b>: 새 무상 묶음
     * 하나({@code free_valid_days} — 보통 적립과 같은 소멸), 사유 {@code ROULETTE_WIN}, 대상 = 그 돌린 기록({@code ROULETTE_SPIN} — 원장 유일로 기록마다 한 번).
     * 하루 활동 한도({@link #DAILY_TOTAL_REASONS})·포인트 랭킹(활동 적립)·경험치에 들지 않는다. 미회수가 있으면 적립 줄 다음에 상계한다(무상 포인트가 들어오면 먼저 갚는다 — 5-4).
     *
     * @return 지급한 포인트(이미 지급한 기록이면 0)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public long gameReward(long userId, long spinId, int points) {
        if (points <= 0) {
            throw new IllegalArgumentException("당첨 포인트는 양수여야 한다: " + points);
        }
        Account a = open(userId);
        if (ledger.exists(PointReason.ROULETTE_WIN.name(), REF_ROULETTE_SPIN, spinId)) {
            return 0L;
        }
        if (a.debt > 0) {
            expireDue(a); // 상계는 차감이다 — 지난 묶음을 먼저 소멸
        }
        Credit credit = creditNewLot(a, PointReason.ROULETTE_WIN, points, null, REF_ROULETTE_SPIN, spinId, null);
        offsetDebt(a, credit);
        return points;
    }

    /**
     * 사용 취소 — 원래 사용 줄이 뺀 묶음으로 같은 양을 되돌린다. 소멸일이 지난 묶음이면 같은 종류의 새 묶음({@code restored_lot_valid_days}, {@code restored_from_lot_id})으로 준다
     * (유상은 소멸이 없어 늘 원래 묶음). 동결 중에도 한다. <b>멱등</b>: 같은 사유·대상 줄이 이미 있으면 그 줄 ID 를 돌려준다.
     *
     * @param useLedgerId {@link #use} 가 돌려준 줄 ID
     * @param reason      사용 취소 사유({@link PointKind#CANCEL_USE} — 예: {@link PointReason#POINT_SHOP_REFUND})
     * @return 사용 취소 원장 줄 ID
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public long cancelUse(long useLedgerId, PointReason reason, String refType, long refId) {
        if (reason.kind(1) != PointKind.CANCEL_USE) {
            throw new IllegalArgumentException("사용 취소 사유가 아니다: " + reason);
        }
        Entry use = ledger.entry(useLedgerId).filter(entry -> entry.kind() == PointKind.USE)
                .orElseThrow(() -> new IllegalArgumentException("사용 줄이 아니다: " + useLedgerId));
        Account a = open(use.userId());
        Optional<Long> done = ledger.entryId(reason.name(), refType, refId);
        if (done.isPresent()) {
            return done.get();
        }
        Map<Long, Long> back = new LinkedHashMap<>();
        long tracked = 0;
        for (EntryLot part : ledger.entryLots(useLedgerId)) {
            back.merge(part.lotId(), -part.amount(), Long::sum);
            tracked += -part.amount();
        }
        return creditBack(a, PointKind.CANCEL_USE, reason, back, -(long) use.delta() - tracked, refType, refId);
    }

    // ── 소멸 ────────────────────────────────────────────────────────────────

    /**
     * 묶음 하나를 소멸 — 소멸 배치가 묶음마다 부른다. 무상이고 소멸일이 지났고 남은 양이 있을 때만 남은 양 전부를 {@code EXPIRE} 줄(대상 = 묶음)로 뺀다. <b>조건부·멱등</b>:
     * 이미 소멸했거나(남은 양 0) 아직 소멸일 전이면 0. 회원의 잔액 행을 잠근 뒤 묶음을 다시 읽는다(사용·회수와 줄을 선다).
     *
     * @return 소멸한 양(없으면 0)
     */
    @Transactional
    public long expireLot(long lotId) {
        Optional<Lot> found = ledger.lot(lotId);
        if (found.isEmpty()) {
            return 0;
        }
        Account a = open(found.get().userId());
        Lot lot = ledger.lot(lotId).orElseThrow();
        if (lot.kind() != PointLotKind.FREE || lot.remaining() == 0 || !lot.expiredAt(a.now)) {
            return 0;
        }
        return expire(a, lot);
    }

    // ── 안쪽: 적립·회수·복구 ────────────────────────────────────────────────

    /**
     * 받을 수 있는 회원인가(정상 회원 · 포인트 동결 아님) → <b>잔액 행 잠금</b> → 이미 지급했나 → 하루 상한(횟수, {@code cap} 이 null 이면 없음) → 잠금 아래 조건({@code blocked})
     * → 작성 간격(글·댓글) → 하루 총 한도(활동 적립 — 남은 만큼만, 남은 0 이면 줄 없음) → 지급(+ 미회수 상계).
     * 잠금 아래에서 판정하므로 같은 회원의 동시 적립이 간격·한도를 넘지 못한다.
     */
    private long grant(long userId, PointReason reason, String refType, long refId, int amount, Integer cap, PointRules rules, BooleanSupplier blocked) {
        if (!ledger.earnable(userId)) {
            return 0L;
        }
        if (restrictions.hasActive(userId, RestrictionType.POINT_FREEZE)) {
            log.debug("포인트 동결 중이라 지급하지 않는다 userId={} reason={}", userId, reason); // 글쓰기는 그대로 성공한다(commerce.md 12-3, 계약 「0-4」)
            return 0L;
        }
        Account a = open(userId);
        if (ledger.exists(reason.name(), refType, refId)) {
            return 0L;
        }
        if (cap != null && ledger.countSince(userId, reason.name(), todayStartId()) >= cap) {
            log.debug("하루 상한이라 지급하지 않는다 userId={} reason={}", userId, reason);
            return 0L;
        }
        if (blocked != null && blocked.getAsBoolean()) {
            return 0L;
        }
        if (WRITE_REASONS.contains(reason) && rules.writeIntervalSeconds() > 0) {
            Optional<Instant> last = ledger.lastEarnedAt(userId, WRITE_NAMES);
            if (last.isPresent() && Duration.between(last.get(), a.now).compareTo(Duration.ofSeconds(rules.writeIntervalSeconds())) < 0) {
                log.debug("작성 간격이 짧아 지급하지 않는다 userId={} reason={}", userId, reason);
                return 0L;
            }
        }
        long give = amount;
        if (DAILY_TOTAL_REASONS.contains(reason) && rules.dailyTotalCap() > 0) {
            long left = rules.dailyTotalCap() - ledger.earnedSince(userId, DAILY_TOTAL_NAMES, todayStartId());
            if (left <= 0) {
                log.debug("하루 총 한도라 지급하지 않는다 userId={} reason={}", userId, reason);
                return 0L;
            }
            give = Math.min(give, left);
        }
        if (a.debt > 0) {
            expireDue(a); // 상계는 차감이다 — 지난 묶음을 먼저 소멸
        }
        Credit credit = creditNewLot(a, reason, give, null, refType, refId, null);
        offsetDebt(a, credit);
        return give;
    }

    /** 지급했던 양만 무상에서 회수한다 — 그 적립 줄의 묶음 먼저, 0P 바닥, 모자라면 미회수. 같은 대상에 한 번 */
    private long revoke(long userId, PointReason earned, PointReason revoke, String refType, long refId) {
        Optional<Entry> earnedEntry = ledger.entry(userId, earned.name(), refType, refId);
        if (earnedEntry.isEmpty() || earnedEntry.get().delta() <= 0) {
            return 0L;
        }
        Account a = open(userId);
        if (ledger.exists(revoke.name(), refType, refId) || ledger.shortfallExists(revoke.name(), refType, refId)
                || REF_POST.equals(refType) && ledger.exists(PointReason.POST_RESTORE.name(), REF_POST, refId)) {
            return 0L; // 이미 회수했거나(반영 0 이어도 미회수 기록이 남는다) 복구로 되돌려 준 글 — 두 번째 회수는 없다
        }
        expireDue(a);
        long granted = earnedEntry.get().delta();
        long take = Math.min(granted, a.free);
        if (take > 0) {
            Long first = ledger.lotMadeBy(earnedEntry.get().id()).orElse(null);
            debit(a, PointKind.REVOKE, revoke, PointDeductionPolicy.allocate(ledger.usableLots(userId, FREE_ONLY, a.now), take, first), null, refType, refId, null);
        }
        if (take < granted) {
            ledger.insertShortfall(ids.nextId(), userId, revoke.name(), refType, refId, granted, take, a.now);
            a.debt += granted - take;
            save(a);
            log.info("잔액이 모자라 미회수로 남겼다 userId={} reason={} 요청={} 반영={}", userId, revoke, granted, take);
        }
        return take;
    }

    /** 글 복구가 되돌리는 회수 — 글 포인트·추천 보너스·우수 글(V238) */
    private static final List<PointReason> RESTORED_REVOKES = List.of(PointReason.POST_REVOKE, PointReason.LIKE_BONUS_REVOKE, PointReason.POST_FEATURED_REVOKE);

    /** AI 회원이거나(늘 — ai-members-contract 정책 10) 운영팀 계정인가(스위치 {@code excludeAiAndOps} 가 켜졌을 때) — 적립하지 않는 계정 */
    private boolean excluded(long userId, PointTierRules tiers) {
        return ledger.aiMember(userId) || (tiers.excludeAiAndOps() && ledger.opsMember(userId));
    }

    /**
     * 보류를 시작한다(보류 시간 {@code holdHours} 뒤 확정 — 금액은 지금 값으로 고정). 받을 수 있는 회원(정상·동결 아님)일 때만 → 잔액 행 잠금(같은 회원의 지급·보류가 줄을 선다) →
     * 이미 준 대상·대기 중이거나 확정된 보류가 있으면 없음 → 잠금 아래 조건({@code blocked} — 하루 횟수) → 보류 한 줄.
     *
     * @return 확정 예정 시각(보류를 남기지 않았으면 null)
     */
    private Instant hold(long userId, PointReason reason, String refType, long refId, int amount, int holdHours, BooleanSupplier blocked) {
        if (!ledger.earnable(userId) || restrictions.hasActive(userId, RestrictionType.POINT_FREEZE)) {
            return null;
        }
        Account a = open(userId);
        if (ledger.exists(reason.name(), refType, refId) || ledger.pendingOpen(reason.name(), refType, refId)) {
            return null;
        }
        if (blocked != null && blocked.getAsBoolean()) {
            log.debug("하루 상한이라 보류를 남기지 않는다 userId={} reason={}", userId, reason);
            return null;
        }
        Instant releaseAt = a.now.plus(Duration.ofHours(holdHours));
        return ledger.insertPending(ids.nextId(), userId, reason.name(), refType, refId, amount, releaseAt, a.now) ? releaseAt : null;
    }

    /**
     * 정보 등급 「같은 출처 링크 1회」의 열쇠 — 핫딜 글의 같은 딜 키 + 글 출처 목록의 주소마다 같은 딜 키 규칙({@link DealUrlKey} — 추적 파라미터를 뗀 정규 주소의 SHA-256).
     * 같은 글 안에서 겹치면 하나.
     */
    private List<String> sourceKeys(long postId) {
        LinkedHashSet<String> keys = new LinkedHashSet<>(ledger.postDealKeys(postId));
        for (PostSource source : PostSources.fromJson(ledger.postSourcesJson(postId))) {
            String key = DealUrlKey.of(source.url(), List.of());
            if (key != null) {
                keys.add(key);
            }
        }
        return List.copyOf(keys);
    }

    private long restore(long userId, long postId) {
        if (!ledger.restorable(userId)) {
            return 0L;
        }
        Account a = open(userId);
        if (ledger.exists(PointReason.POST_RESTORE.name(), REF_POST, postId)) {
            return 0L;
        }
        Map<Long, Long> back = new LinkedHashMap<>();
        long untracked = 0;
        for (PointReason reason : RESTORED_REVOKES) {
            Optional<Entry> revoked = ledger.entry(userId, reason.name(), REF_POST, postId);
            if (revoked.isEmpty()) {
                continue;
            }
            long tracked = 0;
            for (EntryLot part : ledger.entryLots(revoked.get().id())) {
                back.merge(part.lotId(), -part.amount(), Long::sum);
                tracked += -part.amount();
            }
            untracked += -(long) revoked.get().delta() - tracked; // 묶음 추적 전(V85 이전) 줄
        }
        List<Shortfall> shortfalls = ledger.shortfalls(userId, RESTORED_REVOKES.stream().map(PointReason::name).toList(), REF_POST, postId);
        long shortSum = shortfalls.stream().mapToLong(Shortfall::shortAmount).sum();
        long debtCut = Math.min(a.debt, shortSum);
        long repaid = shortSum - debtCut; // 이미 상계로 갚은 몫 — 되돌려 준다
        for (Shortfall shortfall : shortfalls) {
            ledger.deleteShortfall(shortfall.id());
        }
        if (debtCut > 0) {
            a.debt -= debtCut;
            save(a);
        }
        long fresh = untracked + repaid;
        if (back.isEmpty() && fresh == 0) {
            return 0L;
        }
        long total = back.values().stream().mapToLong(Long::longValue).sum() + fresh;
        creditBack(a, PointKind.EARN, PointReason.POST_RESTORE, back, fresh, REF_POST, postId);
        return total;
    }

    // ── 안쪽: 원장·묶음 한 걸음 ─────────────────────────────────────────────

    /** 잠근 잔액 행의 지금 값 — 이 흐름 안에서만 바꾼다 */
    private static final class Account {
        final long userId;
        final Instant now;
        long free;
        long paid;
        long debt;

        Account(long userId, Instant now, Balance balance) {
            this.userId = userId;
            this.now = now;
            this.free = balance.free();
            this.paid = balance.paid();
            this.debt = balance.debt();
        }

        long total() {
            return free + paid;
        }
    }

    /** 새 묶음을 만든 적립 줄 */
    private record Credit(long lineId, long lotId) {
    }

    private Account open(long userId) {
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS); // DB 는 마이크로초
        return new Account(userId, now, ledger.lockBalance(userId, now));
    }

    private void save(Account a) {
        ledger.saveBalance(a.userId, a.free, a.paid, a.debt, a.now);
    }

    /** 원장 한 줄 + 잔액(묶음 반영은 부르는 쪽) */
    private long line(Account a, PointKind kind, PointReason reason, long freeDelta, long paidDelta, String note, String refType, Long refId, Long actor) {
        long delta = freeDelta + paidDelta;
        if (delta == 0 || Math.abs(delta) > Integer.MAX_VALUE) {
            throw new IllegalStateException("원장 한 줄 금액이 범위 밖이다: " + delta);
        }
        a.free += freeDelta;
        a.paid += paidDelta;
        long id = ids.nextId();
        ledger.insertEntry(id, a.userId, kind, reason.name(), (int) delta, freeDelta, paidDelta, a.total(), note, refType, refId, actor, a.now);
        save(a);
        if (xp != null) {
            xp.onLedgerLine(a.userId, reason, delta); // 경험치(V196) — 같은 트랜잭션·같은 잠금 아래
        }
        return id;
    }

    /** 무상 묶음 하나를 새로 만드는 지급 줄(적립 하나 = 묶음 하나, {@code free_valid_days} 뒤 소멸) */
    private Credit creditNewLot(Account a, PointReason reason, long amount, String note, String refType, Long refId, Long actor) {
        long lineId = line(a, PointKind.EARN, reason, amount, 0, note, refType, refId, actor);
        long lotId = ids.nextId();
        ledger.insertLot(new NewLot(lotId, a.userId, PointLotKind.FREE, amount, a.now.plus(Duration.ofDays(lots().freeValidDays())), reason.name(), refType, refId,
                lineId, null, a.now));
        ledger.insertEntryLot(lineId, lotId, amount);
        return new Credit(lineId, lotId);
    }

    /**
     * 되돌림 줄 하나 — {@code back}(묶음 → 양)은 원래 묶음으로(소멸일이 지났으면 같은 종류 새 묶음 {@code restored_lot_valid_days}), {@code fresh} 는 새 무상 묶음({@code free_valid_days}).
     */
    private long creditBack(Account a, PointKind kind, PointReason reason, Map<Long, Long> back, long fresh, String refType, long refId) {
        List<Lot> lots = ledger.lots(back.keySet());
        Map<Long, Lot> byId = new LinkedHashMap<>();
        lots.forEach(lot -> byId.put(lot.id(), lot));
        long free = fresh;
        long paid = 0;
        for (Map.Entry<Long, Long> part : back.entrySet()) {
            if (byId.get(part.getKey()).kind() == PointLotKind.FREE) {
                free += part.getValue();
            } else {
                paid += part.getValue();
            }
        }
        long lineId = line(a, kind, reason, free, paid, null, refType, refId, null);
        PointLotRules rules = lots();
        for (Map.Entry<Long, Long> part : back.entrySet()) {
            Lot lot = byId.get(part.getKey());
            long amount = part.getValue();
            if (lot.expiredAt(a.now)) {
                long restoredId = ids.nextId();
                ledger.insertLot(new NewLot(restoredId, a.userId, lot.kind(), amount, a.now.plus(Duration.ofDays(rules.restoredLotValidDays())), reason.name(), refType,
                        refId, null, lot.id(), a.now));
                ledger.insertEntryLot(lineId, restoredId, amount);
            } else {
                ledger.changeRemaining(lot.id(), amount);
                ledger.insertEntryLot(lineId, lot.id(), amount);
            }
        }
        if (fresh > 0) {
            long freshId = ids.nextId();
            ledger.insertLot(new NewLot(freshId, a.userId, PointLotKind.FREE, fresh, a.now.plus(Duration.ofDays(rules.freeValidDays())), reason.name(), refType, refId,
                    lineId, null, a.now));
            ledger.insertEntryLot(lineId, freshId, fresh);
        }
        return lineId;
    }

    /** 차감 줄 하나 — 나눈 묶음마다 남은 양을 빼고 반영을 남긴다 */
    private long debit(Account a, PointKind kind, PointReason reason, List<Take> takes, String note, String refType, Long refId, Long actor) {
        long free = takes.stream().filter(take -> take.lot().kind() == PointLotKind.FREE).mapToLong(Take::amount).sum();
        long paid = takes.stream().filter(take -> take.lot().kind() == PointLotKind.PAID).mapToLong(Take::amount).sum();
        long lineId = line(a, kind, reason, -free, -paid, note, refType, refId, actor);
        for (Take take : takes) {
            ledger.changeRemaining(take.lot().id(), -take.amount());
            ledger.insertEntryLot(lineId, take.lot().id(), -take.amount());
        }
        return lineId;
    }

    /** 미회수 상계 — 방금 적립한 묶음부터(그다음 차감 순서) min(빚, 무상 잔액)을 뺀다. 대상 = 그 적립 줄 */
    private void offsetDebt(Account a, Credit credit) {
        long amount = Math.min(a.debt, a.free);
        if (amount <= 0) {
            return;
        }
        a.debt -= amount;
        debit(a, PointKind.REVOKE, PointReason.REVOKE_DEBT_OFFSET, PointDeductionPolicy.allocate(ledger.usableLots(a.userId, FREE_ONLY, a.now), amount, credit.lotId()),
                null, REF_LEDGER, credit.lineId(), null);
    }

    /** 탈퇴로 포기한 포인트 — 무상·유상 포기 양 */
    public record Forfeited(long free, long paid) {
    }

    /**
     * 회원 탈퇴 — 남은 묶음(무상·유상 모두)을 {@code WITHDRAW_FORFEIT} 로 소멸시켜 잔액을 0 으로 만든다(commerce.md 17-2 D4: 원장은 지우지 않고 잔액만 0, 불변식 유지).
     * 유상은 환불이 끝났거나 포기 동의 뒤에만 부른다(부르는 쪽이 본다 — 지금은 충전이 없어 늘 0). 미회수({@code revoke_debt})는 그대로 둔다(계정이 닫혀 더 생기지 않는다).
     * 탈퇴 트랜잭션 안에서 부른다.
     */
    @Transactional
    public Forfeited forfeitAll(long userId) {
        Account a = open(userId);
        expireDue(a);
        long free = 0;
        long paid = 0;
        for (Lot lot : ledger.usableLots(userId, EnumSet.allOf(PointLotKind.class), a.now)) {
            long amount = lot.remaining();
            boolean isFree = lot.kind() == PointLotKind.FREE;
            long lineId = line(a, PointKind.EXPIRE, PointReason.WITHDRAW_FORFEIT, isFree ? -amount : 0, isFree ? 0 : -amount, null, REF_LOT, lot.id(), null);
            ledger.changeRemaining(lot.id(), -amount);
            ledger.insertEntryLot(lineId, lot.id(), -amount);
            if (isFree) {
                free += amount;
            } else {
                paid += amount;
            }
        }
        return new Forfeited(free, paid);
    }

    /** 그 회원의 소멸일이 지난 무상 묶음을 모두 소멸 처리한다(차감 전에 — 지난 포인트가 쓰이지 않게) */
    private void expireDue(Account a) {
        List<Lot> due = new ArrayList<>(ledger.dueLots(a.userId, a.now));
        for (Lot lot : due) {
            expire(a, lot);
        }
    }

    private long expire(Account a, Lot lot) {
        long amount = lot.remaining();
        boolean free = lot.kind() == PointLotKind.FREE;
        long lineId = line(a, PointKind.EXPIRE, PointReason.EXPIRE, free ? -amount : 0, free ? 0 : -amount, null, REF_LOT, lot.id(), null);
        ledger.changeRemaining(lot.id(), -amount);
        ledger.insertEntryLot(lineId, lot.id(), -amount);
        return amount;
    }

    private PointLotRules lots() {
        return policy.lots();
    }

    /** 한국 시간 오늘 0시 이후의 원장 ID 하한(Snowflake 는 시각순 — 발급기의 시계가 실제 시계라 오늘도 실제 시계로 정한다) */
    private static long todayStartId() {
        Instant start = LocalDate.now(ServiceTime.ZONE).atStartOfDay(ServiceTime.ZONE).toInstant();
        return SnowflakeIdGenerator.floorIdAt(start);
    }
}
