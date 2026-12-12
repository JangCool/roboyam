package com.community.stock.repository.master;

import com.community.stock.entity.QStockChatRestrictionEntity;
import com.community.stock.entity.StockChatRestrictionEntity;
import com.community.user.entity.QProfileEntity;
import com.community.zconfiguration.jpa.IrobitRepositoryQDSL;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

/**
 * 주식 채팅 강퇴 · 차단 질의(shared V332) — 「지금 유효한 제한」은 풀지 않았고({@code lifted_at IS NULL}) 끝 시각이 없거나 지나지 않은 줄이다
 * (부분 색인 {@code ix_stock_chat_restrictions_user} · {@code _ip}).
 */
@Repository
public class StockChatRestrictionStore extends IrobitRepositoryQDSL {

    private static final QStockChatRestrictionEntity R = QStockChatRestrictionEntity.stockChatRestrictionEntity;

    public StockChatRestrictionStore(JPAQueryFactory query) {
        super(query);
    }

    /** 관리자 목록 한 줄 — 대상 회원 닉네임(손님이면 null) · 누른 회원 닉네임 */
    public record AdminRow(StockChatRestrictionEntity row, String nickname, String createdByNickname) {
    }

    /** 이 회원의 지금 유효한 제한(영구 차단이 먼저, 그다음 끝 시각이 늦은 쪽) */
    public Optional<StockChatRestrictionEntity> activeForMember(long userId, Instant now) {
        return first(R.userId.eq(userId), now);
    }

    /** 이 손님 IP 해시의 지금 유효한 제한 */
    public Optional<StockChatRestrictionEntity> activeForGuest(String ipHash, Instant now) {
        return first(R.ipHash.eq(ipHash), now);
    }

    /** 지금 유효한 제한 — 새것부터 {@code limit} 줄 */
    public List<AdminRow> activeList(Instant now, int limit) {
        return adminRows(active(now), limit);
    }

    /** 관리자 줄 하나(풀었어도 — 해제 응답) */
    public Optional<AdminRow> adminOne(long id) {
        return adminRows(R.id.eq(id), 1).stream().findFirst();
    }

    private List<AdminRow> adminRows(BooleanExpression where, int limit) {
        QProfileEntity target = new QProfileEntity("target");
        QProfileEntity creator = new QProfileEntity("creator");
        return query.select(R, target.nickname, creator.nickname).from(R)
                .leftJoin(target).on(target.userId.eq(R.userId))
                .leftJoin(creator).on(creator.userId.eq(R.createdBy))
                .where(where).orderBy(R.createdAt.desc(), R.id.desc()).limit(limit).fetch().stream()
                .map(t -> new AdminRow(t.get(R), t.get(target.nickname), t.get(creator.nickname))).toList();
    }

    private Optional<StockChatRestrictionEntity> first(BooleanExpression who, Instant now) {
        return Optional.ofNullable(query.selectFrom(R).where(who, active(now)).orderBy(R.endsAt.desc().nullsFirst()).limit(1).fetchFirst());
    }

    private static BooleanExpression active(Instant now) {
        return R.liftedAt.isNull().and(R.endsAt.isNull().or(R.endsAt.gt(now)));
    }
}
