package com.community.stock.repository.master;

import com.community.stock.entity.QStockChatImageEntity;
import com.community.stock.entity.QStockChatIndexPostEntity;
import com.community.stock.entity.QStockChatMessageEntity;
import com.community.stock.entity.QStockChatPresenceEntity;
import com.community.stock.entity.StockChatIndexPostEntity;
import com.community.stock.entity.StockChatMessageEntity;
import com.community.user.entity.QProfileEntity;
import com.community.user.entity.QUserEntity;
import com.community.user.entity.UserStatus;
import com.community.zconfiguration.jpa.IrobitRepositoryQDSL;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 주식 채팅 표 질의(stock-page-contract 「3차 실시간 채팅 서버」, shared V309) — 메시지({@code stock_chat_messages}) · 이미지({@code stock_chat_images}) ·
 * 접속 수({@code stock_chat_presence}). 메시지 차례는 늘 {@code (created_at, id)} 다.
 *
 * <p>Native SQL 로 남긴 것(사유): 작성자 잠금 {@code pg_advisory_xact_lock}(서버 여러 대에서 간격·이미지 한도를 셀 때 같은 작성자의 동시 요청을 줄 세운다 — 잠글 행이 없다) ·
 * 알림 {@code pg_notify}(DB 함수 — 커밋 때만 나간다) · 접속자 몰아 쓰기 {@code INSERT … SELECT unnest … ON CONFLICT DO UPDATE}(줄이 없을 수도 있어 upsert, 사람 여러 명을 한 문장으로 — V324).
 */
@Repository
public class StockChatStore extends IrobitRepositoryQDSL {

    /** LISTEN/NOTIFY 채널 이름 */
    public static final String CHANNEL = "stock_chat";
    /** 작성자 잠금의 첫 키(다른 기능의 advisory 잠금과 겹치지 않게 — 글쓰기는 7340101) */
    private static final int LOCK_CLASS = 7340309;

    private static final QStockChatMessageEntity M = QStockChatMessageEntity.stockChatMessageEntity;
    private static final QStockChatImageEntity IMG = QStockChatImageEntity.stockChatImageEntity;
    private static final QStockChatPresenceEntity PR = QStockChatPresenceEntity.stockChatPresenceEntity;
    private static final QStockChatIndexPostEntity IX = QStockChatIndexPostEntity.stockChatIndexPostEntity;
    private static final QProfileEntity P = QProfileEntity.profileEntity;

    private final EntityManager entityManager;
    private final JdbcTemplate jdbc;

    public StockChatStore(JPAQueryFactory query, EntityManager entityManager, DataSource dataSource) {
        super(query);
        this.entityManager = entityManager;
        this.jdbc = new JdbcTemplate(dataSource);
    }

    /**
     * 메시지 한 줄(작성자 닉네임·레벨·아바타 값 · 이미지 키 포함) — 공개 화면 · SSE 가 쓴다.
     *
     * @param guestIp  비회원 IP 앞자리(V325 — 가린 값) — 회원 · 예전 메시지는 null
     * @param nickname 회원 닉네임(비회원 · 프로필 없음이면 null)
     * @param gradeKey 회원 등급 키({@code profiles.grade_key} — 사용자 2026-12-12 「레벨보다 등급」) — 비회원 · 프로필 없음이면 null
     * @param profileImage 회원이 고른 아바타 값({@code profiles.profile_image} — 닉네임과 같은 조인으로 읽는다, 그림 주소는 {@code AvatarLooks} 가 푼다) — 비회원 · 프로필 없음이면 null
     * @param imageKey 붙은 이미지의 저장소 키(없으면 null)
     * @param quote    인용(shared V317 — 글 · 공시) — 없으면 null
     * @param hiddenBy 가린 쪽의 공개 구분(V337 — {@code AUTHOR} 본인 삭제 · {@code STAFF} 운영자가 가림/운영진 삭제, {@link StockChatMessageEntity#publicHiddenBy}) — 가리지 않았으면 null
     * @param sticker  스티커(shared V354) — 스티커 메시지가 아니거나 가렸으면 null
     */
    public record MessageRow(long id, Long authorId, String guestId, String guestCode, String guestIp, String nickname, Integer level, String gradeKey, String profileImage, String stockKey, String html, String text,
                             String imageKey, Integer imageWidth, Integer imageHeight, boolean hidden, Instant createdAt, Quote quote, String hiddenBy, Sticker sticker) {

        /** 스티커 없는 줄(예전 모양 — 시험 · 다른 부르는 곳) */
        public MessageRow(long id, Long authorId, String guestId, String guestCode, String guestIp, String nickname, Integer level, String gradeKey, String profileImage, String stockKey,
                          String html, String text, String imageKey, Integer imageWidth, Integer imageHeight, boolean hidden, Instant createdAt, Quote quote, String hiddenBy) {
            this(id, authorId, guestId, guestCode, guestIp, nickname, level, gradeKey, profileImage, stockKey, html, text, imageKey, imageWidth, imageHeight, hidden, createdAt, quote,
                    hiddenBy, null);
        }
    }

    /**
     * 스티커 메시지의 스냅숏(shared V354 — 보낸 때의 값).
     *
     * @param id          상품 ID(상품이 지워졌으면 null)
     * @param image       그림 값(정적 경로 또는 저장소 키 — {@code StockStickerImages#url})
     * @param points      가격 × 수량
     * @param message     함께 보낸 한 마디(없으면 null)
     * @param pinnedUntil 위 띠에 머무는 끝 시각
     */
    public record Sticker(Long id, String name, String image, int qty, int points, String message, Instant pinnedUntil) {
    }

    /** 기간 안 회원 한 명의 스티커 합계(순위) — 개수 = 수량 합, 포인트 = 가격×수량 합, 마지막 = 그 합에 도달한 시각 */
    public record StickerTotal(long authorId, long count, long points, Instant lastAt) {
    }

    /** 기간 안 회원 · 상품별 수량 합(대표 상품 고르기) */
    public record StickerFavorite(long authorId, long stickerId, long count, Instant lastAt) {
    }

    /** 회원 이름표(순위 줄) — 닉네임 · 고른 아바타 값 */
    public record Member(long userId, String nickname, String profileImage) {
    }

    /** 가려진 메시지 ID 와 공개 구분({@code AUTHOR} · {@code STAFF}) */
    public record HiddenRow(long id, String hiddenBy) {
    }

    /** 인용 — {@code kind} POST · DISCLOSURE, 보낼 때 적어 둔 제목 · 출처(게시판 이름 · 회사 이름) · 주소 */
    public record Quote(String kind, String ref, String title, String source, String url, String tone, String chart) {
    }

    /** 관리자 목록 한 줄 — 공개 줄 + IP 해시 · 가린 사유·사람·시각 */
    public record AdminRow(MessageRow message, String ipHash, String hiddenReason, Long hiddenBy, Instant hiddenAt) {
    }

    /** 정리할 이미지 */
    public record ImageFile(long id, String storageKey) {
    }

    // ── 메시지 읽기 ──

    /** 최근 {@code limit} 줄 — 새것부터 */
    public List<MessageRow> latest(int limit) {
        return rows(select().orderBy(M.createdAt.desc(), M.id.desc()).limit(limit));
    }

    /** {@code (at, id)} 앞의 {@code limit} 줄 — 새것부터 */
    public List<MessageRow> before(Instant at, long id, int limit) {
        return rows(select().where(before(at, id)).orderBy(M.createdAt.desc(), M.id.desc()).limit(limit));
    }

    /** {@code from} 부터의 {@code limit} 줄 — 오래된 것부터 */
    public List<MessageRow> since(Instant from, int limit) {
        return rows(select().where(M.createdAt.goe(from)).orderBy(M.createdAt.asc(), M.id.asc()).limit(limit));
    }

    public Optional<MessageRow> one(long id) {
        return rows(select().where(M.id.eq(id))).stream().findFirst();
    }

    /** 메시지 작성 시각(없으면 빈 값) */
    public Optional<Instant> createdAt(long id) {
        return Optional.ofNullable(query.select(M.createdAt).from(M).where(M.id.eq(id)).fetchOne());
    }

    /** 가리지 않은 최근 메시지 ID {@code limit} 개 — 새것부터(목록과 같은 {@code (created_at, id)} 차례 · 모바일 하단 탭 요약의 「새 메시지 수」) */
    public List<Long> visibleLatestIds(int limit) {
        return query.select(M.id).from(M).where(M.hidden.isFalse()).orderBy(M.createdAt.desc(), M.id.desc()).limit(limit).fetch();
    }

    /** {@code from} 뒤에 가려진 메시지 ID — 가린 차례 */
    public List<Long> hiddenSince(Instant from, int limit) {
        return query.select(M.id).from(M).where(M.hidden.isTrue(), M.hiddenAt.goe(from)).orderBy(M.hiddenAt.asc(), M.id.asc()).limit(limit).fetch();
    }

    /** {@link #hiddenSince} 와 같은 줄 — 공개 구분(본인 삭제 · 운영자)까지 */
    public List<HiddenRow> hiddenRowsSince(Instant from, int limit) {
        return query.select(M.id, M.hiddenKind).from(M).where(M.hidden.isTrue(), M.hiddenAt.goe(from)).orderBy(M.hiddenAt.asc(), M.id.asc()).limit(limit).fetch().stream()
                .map(t -> new HiddenRow(t.get(M.id), StockChatMessageEntity.publicHiddenBy(true, t.get(M.hiddenKind)))).toList();
    }

    /** 가린 줄의 공개 구분(SSE {@code hidden} 이벤트) — 없거나 가리지 않았으면 빈 값 */
    public Optional<String> publicHiddenBy(long id) {
        Tuple t = query.select(M.hidden, M.hiddenKind).from(M).where(M.id.eq(id)).fetchOne();
        return t == null ? Optional.empty() : Optional.ofNullable(StockChatMessageEntity.publicHiddenBy(Boolean.TRUE.equals(t.get(M.hidden)), t.get(M.hiddenKind)));
    }

    /** {@code from} 뒤에 태그된 종목 키 — 마지막으로 태그된 차례 */
    public List<String> taggedSince(Instant from, int limit) {
        return query.select(M.stockKey).from(M).where(M.stockKey.isNotNull(), M.createdAt.goe(from), M.hidden.isFalse())
                .groupBy(M.stockKey).orderBy(M.createdAt.max().desc()).limit(limit).fetch();
    }

    /** 종목 키 하나의 언급 수(가려지지 않은 메시지) · 마지막 언급 시각 */
    public record Mention(String stockKey, Long mentions, Instant lastAt) {
    }

    /** {@code from} 뒤 종목 키별 언급 수 — 많은 차례(같으면 마지막 언급이 최근인 차례). 색인 {@code ix_stock_chat_messages_stock} 범위 */
    public List<Mention> mentionsSince(Instant from, int limit) {
        var count = M.id.count();
        var last = M.createdAt.max();
        return query.select(Projections.constructor(Mention.class, M.stockKey, count, last)).from(M)
                .where(M.stockKey.isNotNull(), M.createdAt.goe(from), M.hidden.isFalse())
                .groupBy(M.stockKey).orderBy(count.desc(), last.desc(), M.stockKey.asc()).limit(limit).fetch();
    }

    /**
     * 이 작성자의 마지막 메시지 시각 — 회원은 회원 ID, 비회원은 브라우저 ID 또는 같은 IP 해시(비회원끼리만).
     *
     * @return 없으면 빈 값
     */
    public Optional<Instant> lastAt(Long authorId, String guestId, String ipHash) {
        Predicate who;
        if (authorId != null) {
            who = M.authorId.eq(authorId);
        } else {
            BooleanExpression guest = M.guestId.eq(guestId);
            who = ipHash == null ? guest : guest.or(M.authorId.isNull().and(M.ipHash.eq(ipHash)));
        }
        return Optional.ofNullable(query.select(M.createdAt.max()).from(M).where(who).fetchOne());
    }

    /** 관리자 목록 — {@code (at, id)} 앞의 {@code limit} 줄(둘 다 null 이면 맨 앞부터), 새것부터 */
    public List<AdminRow> adminPage(Instant at, Long id, int limit) {
        JPAQuery<Tuple> q = query.select(columns(M.ipHash, M.hiddenReason, M.hiddenBy, M.hiddenAt)).from(M)
                .leftJoin(P).on(P.userId.eq(M.authorId)).leftJoin(IMG).on(IMG.id.eq(M.imageId));
        if (at != null && id != null) {
            q.where(before(at, id));
        }
        return q.orderBy(M.createdAt.desc(), M.id.desc()).limit(limit).fetch().stream()
                .map(t -> new AdminRow(row(t), t.get(M.ipHash), t.get(M.hiddenReason), t.get(M.hiddenBy), t.get(M.hiddenAt))).toList();
    }

    /** 관리자 줄 하나(없으면 빈 값) */
    public Optional<AdminRow> adminOne(long id) {
        return query.select(columns(M.ipHash, M.hiddenReason, M.hiddenBy, M.hiddenAt)).from(M)
                .leftJoin(P).on(P.userId.eq(M.authorId)).leftJoin(IMG).on(IMG.id.eq(M.imageId)).where(M.id.eq(id)).fetch().stream()
                .map(t -> new AdminRow(row(t), t.get(M.ipHash), t.get(M.hiddenReason), t.get(M.hiddenBy), t.get(M.hiddenAt))).findFirst();
    }

    // ── 스티커(shared V354 — stock-chat-sticker-contract) ──

    /** 이 회원의 마지막 스티커 메시지 시각(가린 것도 — 보내기 간격) — 없으면 빈 값. 색인 {@code ix_stock_chat_messages_sticker_author} */
    public Optional<Instant> lastStickerAt(long authorId) {
        return Optional.ofNullable(query.select(M.createdAt.max()).from(M).where(M.authorId.eq(authorId), M.stickerName.isNotNull()).fetchOne());
    }

    /** 지금 위 띠에 머무는 스티커 메시지(가리지 않은 것) — 새것부터 {@code limit} 줄 */
    public List<MessageRow> pinnedStickers(Instant now, Instant since, int limit) {
        return rows(select().where(M.stickerName.isNotNull(), M.hidden.isFalse(), M.createdAt.goe(since), M.stickerPinnedUntil.gt(now))
                .orderBy(M.createdAt.desc(), M.id.desc()).limit(limit));
    }

    /** {@code from} 뒤 가리지 않은 스티커 메시지의 회원별 합계(모든 회원 — 정렬은 부르는 쪽) */
    public List<StickerTotal> stickerTotals(Instant from) {
        var count = M.stickerQty.castToNum(Long.class).sum();
        var points = M.stickerPoints.castToNum(Long.class).sum();
        var last = M.createdAt.max();
        return query.select(M.authorId, count, points, last).from(M)
                .where(M.stickerName.isNotNull(), M.hidden.isFalse(), M.createdAt.goe(from), M.authorId.isNotNull())
                .groupBy(M.authorId).fetch().stream()
                .map(t -> new StickerTotal(t.get(M.authorId), nz(t.get(count)), nz(t.get(points)), t.get(last))).toList();
    }

    /** {@code from} 뒤 가리지 않은 스티커 메시지의 회원 · 상품별 수량 합 — {@code authorIds} 만(상품이 지워진 줄은 뺀다) */
    public List<StickerFavorite> stickerFavorites(Instant from, Collection<Long> authorIds) {
        if (authorIds.isEmpty()) {
            return List.of();
        }
        var count = M.stickerQty.castToNum(Long.class).sum();
        var last = M.createdAt.max();
        return query.select(M.authorId, M.stickerId, count, last).from(M)
                .where(M.stickerName.isNotNull(), M.hidden.isFalse(), M.createdAt.goe(from), M.authorId.in(authorIds), M.stickerId.isNotNull())
                .groupBy(M.authorId, M.stickerId).fetch().stream()
                .map(t -> new StickerFavorite(t.get(M.authorId), t.get(M.stickerId), nz(t.get(count)), t.get(last))).toList();
    }

    /** 상품별 보낸 수(수량 합 — 가린 것 포함, 30일 보관 안의 기록) — 관리자 표 · 지우기 판단 */
    public java.util.Map<Long, Long> stickerSentCounts() {
        var count = M.stickerQty.castToNum(Long.class).sum();
        java.util.Map<Long, Long> out = new java.util.HashMap<>();
        query.select(M.stickerId, count).from(M).where(M.stickerId.isNotNull()).groupBy(M.stickerId).fetch()
                .forEach(t -> out.put(t.get(M.stickerId), nz(t.get(count))));
        return out;
    }

    /** 이 상품으로 보낸 메시지가 있는가(가린 것 포함) */
    public boolean stickerUsed(long stickerId) {
        return query.selectOne().from(M).where(M.stickerId.eq(stickerId)).fetchFirst() != null;
    }

    /** 회원 이름표(닉네임 · 고른 아바타 값) — 프로필이 없는 회원은 빠진다 */
    public List<Member> members(Collection<Long> userIds) {
        if (userIds.isEmpty()) {
            return List.of();
        }
        return query.select(P.userId, P.nickname, P.profileImage).from(P).where(P.userId.in(userIds)).fetch().stream()
                .map(t -> new Member(t.get(P.userId), t.get(P.nickname), t.get(P.profileImage))).toList();
    }

    private static long nz(Number n) {
        return n == null ? 0 : n.longValue();
    }

    // ── 이미지 ──

    /** 이 회원이 {@code from} 뒤에 올린 이미지 시각 — 오래된 것부터 */
    public List<Instant> imageTimes(long userId, Instant from) {
        return query.select(IMG.createdAt).from(IMG).where(IMG.userId.eq(userId), IMG.createdAt.goe(from)).orderBy(IMG.createdAt.asc()).fetch();
    }

    /**
     * 이미지를 메시지에 붙인다 — 이 회원이 {@code notBefore} 뒤에 올렸고 아직 안 붙은 것만(조건부 UPDATE). 붙였으면 1.
     */
    public long attachImage(long imageId, long userId, long messageId, Instant notBefore) {
        return query.update(IMG).set(IMG.messageId, messageId)
                .where(IMG.id.eq(imageId), IMG.userId.eq(userId), IMG.messageId.isNull(), IMG.createdAt.goe(notBefore)).execute();
    }

    /** 이미지 줄의 저장소 키(없으면 빈 값) */
    public Optional<String> imageKey(long imageId) {
        return Optional.ofNullable(query.select(IMG.storageKey).from(IMG).where(IMG.id.eq(imageId)).fetchOne());
    }

    public long deleteImage(long imageId) {
        return query.delete(IMG).where(IMG.id.eq(imageId)).execute();
    }

    // ── 정리(관리자 배치 stock-daily · chat-cleanup) ──

    /** 지울 이미지 — 안 붙은 채 {@code orphanBefore} 전에 올렸거나, 붙은 메시지가 {@code messageBefore} 전에 쓰였다 */
    public List<ImageFile> expiredImages(Instant orphanBefore, Instant messageBefore, int limit) {
        QStockChatMessageEntity old = new QStockChatMessageEntity("oldMessage");
        return query.select(IMG.id, IMG.storageKey).from(IMG)
                .where(IMG.messageId.isNull().and(IMG.createdAt.lt(orphanBefore))
                        .or(IMG.messageId.in(JPAExpressions.select(old.id).from(old).where(old.createdAt.lt(messageBefore)))))
                .orderBy(IMG.id.asc()).limit(limit).fetch().stream().map(t -> new ImageFile(t.get(IMG.id), t.get(IMG.storageKey))).toList();
    }

    public long deleteImages(Collection<Long> ids) {
        return ids.isEmpty() ? 0 : query.delete(IMG).where(IMG.id.in(ids)).execute();
    }

    /** 지울 메시지 ID — 오래된 것부터. 보통 메시지는 {@code before} 전, 스티커 메시지(스냅숏 이름이 있는 줄)는 {@code stickerBefore} 전 */
    public List<Long> oldMessageIds(Instant before, Instant stickerBefore, int limit) {
        return query.select(M.id).from(M)
                .where(M.createdAt.lt(stickerBefore).or(M.createdAt.lt(before).and(M.stickerName.isNull())))
                .orderBy(M.createdAt.asc(), M.id.asc()).limit(limit).fetch();
    }

    public long deleteMessages(Collection<Long> ids) {
        return ids.isEmpty() ? 0 : query.delete(M).where(M.id.in(ids)).execute();
    }

    public long deletePresenceBefore(Instant before) {
        return query.delete(PR).where(PR.seenAt.lt(before)).execute();
    }

    // ── 접속 수 ──

    /** 최근 {@code since} 뒤에 적힌 사람 수(V324 — 사람마다 한 줄) */
    public int onlineTotal(Instant since) {
        Long n = query.select(PR.count()).from(PR).where(PR.seenAt.gt(since)).fetchOne();
        return n == null ? 0 : (int) Math.min(Integer.MAX_VALUE, n);
    }

    /** 최근 {@code since} 뒤에 적힌 사람 열쇠({@code m:} · {@code g:} · {@code c:}) — {@link #onlineTotal} 과 같은 조건(참여자 목록) */
    public List<String> onlineKeys(Instant since) {
        return query.select(PR.viewerKey).from(PR).where(PR.seenAt.gt(since)).fetch();
    }

    /**
     * 살아 있는 회원 이름표(닉네임 · 고른 아바타 값) — 참여자 목록. 상태 {@code ACTIVE} 이고 지워지지 않았고 프로필이 있는 회원만(정지 · 영구 정지 · 탈퇴 진행 · 탈퇴는 빠진다). 한 질의.
     */
    public List<Member> activeMembers(Collection<Long> userIds) {
        if (userIds.isEmpty()) {
            return List.of();
        }
        QUserEntity u = QUserEntity.userEntity;
        return query.select(P.userId, P.nickname, P.profileImage).from(P).join(u).on(u.id.eq(P.userId))
                .where(P.userId.in(userIds), u.status.eq(UserStatus.ACTIVE), u.deletedAt.isNull()).fetch().stream()
                .map(t -> new Member(t.get(P.userId), t.get(P.nickname), t.get(P.profileImage))).toList();
    }

    /**
     * 이 서버에 붙은 사람들을 덮어쓴다 — 트랜잭션 없이(자동 커밋). 다른 서버가 적은 같은 사람 줄은 이 서버로 넘어온다(한 사람 한 줄).
     * {@code viewerKeys} 는 겹치지 않아야 한다(한 문장 UPSERT 가 같은 줄을 두 번 고칠 수 없다).
     */
    public void writePresence(String instanceId, Collection<String> viewerKeys, Instant now) {
        if (viewerKeys.isEmpty()) {
            return;
        }
        jdbc.update("INSERT INTO stock_chat_presence (viewer_key, instance_id, seen_at) SELECT k, ?, ? FROM unnest(?::text[]) AS k "
                + "ON CONFLICT (viewer_key) DO UPDATE SET instance_id = EXCLUDED.instance_id, seen_at = EXCLUDED.seen_at",
                instanceId, Timestamp.from(now), viewerKeys.toArray(String[]::new));
    }

    /**
     * 이 서버 줄 가운데 이제 붙어 있지 않은 사람을 지운다(나간 사람이 60초를 기다리지 않고 다음 바퀴에 빠진다) — 트랜잭션 없이.
     * {@code before} 뒤에 적힌 줄은 남긴다 — 방금 붙어 바로 적혔지만 아직 연결 목록에 오르기 전인 사람을 지우지 않게.
     */
    public void deletePresenceExcept(String instanceId, Collection<String> viewerKeys, Instant before) {
        jdbc.update("DELETE FROM stock_chat_presence WHERE instance_id = ? AND seen_at < ? AND NOT (viewer_key = ANY(?::text[]))",
                instanceId, Timestamp.from(before), viewerKeys.toArray(String[]::new));
    }

    /** 한 사람 줄 지우기 — 그 사람이 마지막 연결을 닫고 나갔다고 알렸을 때(이 서버가 적은 줄만 — 다른 서버로 옮겨 간 줄은 그대로). 트랜잭션 없이 */
    public void deletePresenceKey(String instanceId, String viewerKey) {
        jdbc.update("DELETE FROM stock_chat_presence WHERE instance_id = ? AND viewer_key = ?", instanceId, viewerKey);
    }

    /** 이 서버 줄 지우기(내릴 때) — 트랜잭션 없이 */
    public void deletePresence(String instanceId) {
        jdbc.update("DELETE FROM stock_chat_presence WHERE instance_id = ?", instanceId);
    }

    // ── 잠금 · 알림(부르는 쪽 트랜잭션 안) ──

    /** 작성자 단위 잠금(트랜잭션 끝까지) — 예: {@code send:m:<회원ID>} · {@code send:g:<브라우저ID>} · {@code image:<회원ID>} */
    public void lockWriter(String key) {
        entityManager.createNativeQuery("SELECT pg_advisory_xact_lock(" + LOCK_CLASS + ", hashtext(?1))::text").setParameter(1, key).getSingleResult();
    }

    /**
     * 지수 카드 올린 기록 잡기(V357 {@code stock_chat_index_posts} — 종류 키 · 한국 날짜마다 한 줄). 잡았으면 true — 이미 있으면(다른 서버 · 지난 바퀴가 올림) false.
     * 「있으면 건너뛰기」라 {@code ON CONFLICT DO NOTHING}(겹친 트랜잭션은 앞선 쪽이 끝날 때까지 기다렸다가 0을 받는다). 부르는 쪽 트랜잭션 안에서 메시지 넣기와 함께.
     */
    public boolean claimIndexPost(String eventKey, LocalDate tradeDate, long messageId, String title, Instant now) {
        int n = entityManager.createNativeQuery("INSERT INTO stock_chat_index_posts (event_key, trade_date, message_id, title, created_at) VALUES (?1, ?2, ?3, ?4, ?5)"
                        + " ON CONFLICT (event_key, trade_date) DO NOTHING")
                .setParameter(1, eventKey).setParameter(2, tradeDate).setParameter(3, messageId).setParameter(4, title).setParameter(5, now)
                .executeUpdate();
        return n == 1;
    }

    /** 그 날짜들에 이미 올린 지수 카드의 (종류 키, 날짜) — 넣기 전에 거른다(글쓴이를 찾기 전) */
    public Set<StockChatIndexPostEntity.Key> indexPosted(Collection<LocalDate> tradeDates) {
        if (tradeDates.isEmpty()) {
            return Set.of();
        }
        return query.select(IX.eventKey, IX.tradeDate).from(IX).where(IX.tradeDate.in(tradeDates)).fetch().stream()
                .map(t -> new StockChatIndexPostEntity.Key(t.get(IX.eventKey), t.get(IX.tradeDate))).collect(Collectors.toUnmodifiableSet());
    }

    /** 실시간 알림 — 커밋될 때만 나간다. 페이로드는 {@code m:<ID>}(새 메시지) · {@code h:<ID>}(가림) · {@code l:<연결 번호>}(화면이 나감) · {@code a:} · {@code p:<연결 번호>}(채팅 창이 보임 · 가려짐) · {@code r:<제한 ID>}(강퇴 · 차단 바뀜) */
    public void notify(String payload) {
        entityManager.createNativeQuery("SELECT pg_notify(?1, ?2)::text").setParameter(1, CHANNEL).setParameter(2, payload).getSingleResult();
    }

    // ── 안쪽 ──

    private JPAQuery<Tuple> select() {
        return query.select(columns()).from(M).leftJoin(P).on(P.userId.eq(M.authorId)).leftJoin(IMG).on(IMG.id.eq(M.imageId));
    }

    private static Expression<?>[] columns(Expression<?>... extra) {
        Expression<?>[] base = {M.id, M.authorId, M.guestId, M.guestCode, M.guestIp, P.nickname, P.level, P.gradeKey, P.profileImage, M.stockKey, M.html, M.text,
                IMG.storageKey, IMG.width, IMG.height, M.hidden, M.createdAt, M.quoteKind, M.quoteRef, M.quoteTitle, M.quoteSource, M.quoteUrl, M.quoteTone, M.quoteChart, M.hiddenKind,
                M.stickerId, M.stickerName, M.stickerImage, M.stickerQty, M.stickerPoints, M.stickerMessage, M.stickerPinnedUntil};
        Expression<?>[] out = Arrays.copyOf(base, base.length + extra.length);
        System.arraycopy(extra, 0, out, base.length, extra.length);
        return out;
    }

    private static List<MessageRow> rows(JPAQuery<Tuple> q) {
        return q.fetch().stream().map(StockChatStore::row).toList();
    }

    private static MessageRow row(Tuple t) {
        Long authorId = t.get(M.authorId);
        return new MessageRow(t.get(M.id), authorId, t.get(M.guestId), t.get(M.guestCode), authorId == null ? t.get(M.guestIp) : null, authorId == null ? null : t.get(P.nickname),
                authorId == null ? null : t.get(P.level), authorId == null ? null : t.get(P.gradeKey), authorId == null ? null : t.get(P.profileImage), t.get(M.stockKey), t.get(M.html), t.get(M.text), t.get(IMG.storageKey), t.get(IMG.width), t.get(IMG.height),
                Boolean.TRUE.equals(t.get(M.hidden)), t.get(M.createdAt), quote(t), StockChatMessageEntity.publicHiddenBy(Boolean.TRUE.equals(t.get(M.hidden)), t.get(M.hiddenKind)), sticker(t));
    }

    private static Sticker sticker(Tuple t) {
        String name = t.get(M.stickerName);
        if (name == null || Boolean.TRUE.equals(t.get(M.hidden))) {
            return null;
        }
        Short qty = t.get(M.stickerQty);
        Integer points = t.get(M.stickerPoints);
        return new Sticker(t.get(M.stickerId), name, t.get(M.stickerImage), qty == null ? 1 : qty, points == null ? 0 : points, t.get(M.stickerMessage), t.get(M.stickerPinnedUntil));
    }

    private static Quote quote(Tuple t) {
        String kind = t.get(M.quoteKind);
        return kind == null || Boolean.TRUE.equals(t.get(M.hidden)) ? null : new Quote(kind, t.get(M.quoteRef), t.get(M.quoteTitle), t.get(M.quoteSource), t.get(M.quoteUrl), t.get(M.quoteTone), t.get(M.quoteChart));
    }

    private static BooleanExpression before(Instant at, long id) {
        return M.createdAt.lt(at).or(M.createdAt.eq(at).and(M.id.lt(id)));
    }
}
