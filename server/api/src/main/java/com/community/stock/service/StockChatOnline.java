package com.community.stock.service;

import com.community.operator.service.OperatorMemberAccountService;
import com.community.pointshop.service.AvatarLooks;
import com.community.stock.dto.response.StockChatOnlineView;
import com.community.stock.repository.master.StockChatStore;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/**
 * 채팅 참여자 목록({@code GET /api/stock/chat/online}) — 채팅방 머리 「● n명」을 누르면 보이는 회원 목록 · 손님 수. 모든 화면이 부를 수 있으니 DB 는 서버마다
 * {@link StockChatRules#ONLINE_TTL} 에 한 번만 읽는다({@link StockChatSummary} 와 같은 틀). 메모리 값에는 {@code me} 를 넣지 않고 응답 때 요청한 회원으로 채운다.
 *
 * <ul>
 *   <li>{@code total} = {@link StockChatService#online()} 그대로(SSE {@code online} 이벤트 · 요약과 같은 셈 — 최근 60초 안의 접속 줄 수).</li>
 *   <li>접속 줄 열쇠({@code StockChatHub#viewerKey}) — {@code m:회원ID} 는 회원, {@code g:} · {@code c:} 는 손님. 회원은 한 질의로 살아 있는 사람만 읽고({@code ACTIVE} · 지워지지 않음 ·
 *       프로필 있음), 빠진 회원(정지 · 탈퇴 · 없는 회원)은 목록에서도 {@code memberCount} 에서도 빼되 손님으로 넘기지 않는다.</li>
 *   <li>그래서 세 수는 어긋날 수 있다: {@code total} 은 기존 기준 그대로, {@code memberCount} = 살아 있는 회원 수, {@code guestCount} = {@code g:} · {@code c:} 줄 수.
 *       또 {@code total} 과 열쇠 목록은 두 번 읽으니 그사이 들고 난 사람만큼 다를 수 있다 — 화면은 머리 수로 {@code total}, 목록 칸 수로 나머지를 쓴다.</li>
 *   <li>운영자 판정 = 글 · 댓글 작성자 운영자 뱃지와 같은 {@link OperatorMemberAccountService#activeOperatorUserIds}(한 질의) · 아바타 = 채팅 메시지와 같은 {@link AvatarLooks}
 *       (목록에 넣는 {@value StockChatRules#ONLINE_MEMBERS_MAX}명만, 한 번에).</li>
 *   <li>다시 읽다 실패하면 이전 값을 다음 {@code ONLINE_TTL} 동안 쓴다(처음부터 못 읽었으면 오류 그대로).</li>
 * </ul>
 */
@Service
public class StockChatOnline {

    private static final Logger log = LoggerFactory.getLogger(StockChatOnline.class);

    static final String MEMBER_PREFIX = "m:";

    /** 운영자 먼저 → 닉네임 오름차순 → 회원 ID(목록이 들썩이지 않게) */
    static final Comparator<Entry> ORDER = Comparator.comparing(Entry::operator).reversed()
            .thenComparing(Entry::nickname)
            .thenComparingLong(Entry::userId);

    private final StockChatService chat;
    private final StockChatStore store;
    private final OperatorMemberAccountService operatorAccounts;
    private final AvatarLooks avatarLooks;
    private final Clock clock;
    private volatile Snapshot snapshot;

    /** 정렬 전 회원 한 명 */
    record Entry(long userId, String nickname, String profileImage, boolean operator) {
    }

    /** 서버 메모리 값 — {@code view} 의 회원은 모두 {@code me=false} */
    record Snapshot(Instant loadedAt, StockChatOnlineView view, Map<String, Integer> index) {
    }

    public StockChatOnline(StockChatService chat, StockChatStore store, OperatorMemberAccountService operatorAccounts, AvatarLooks avatarLooks,
                           ObjectProvider<Clock> clocks) {
        this.chat = chat;
        this.store = store;
        this.operatorAccounts = operatorAccounts;
        this.avatarLooks = avatarLooks;
        this.clock = clocks.getIfUnique(Clock::systemUTC);
    }

    /** @param viewerId 로그인한 회원 ID(손님이면 null) — {@code me} 만 정한다 */
    public StockChatOnlineView online(Long viewerId) {
        Snapshot s = current();
        StockChatOnlineView v = s.view();
        Integer at = viewerId == null ? null : s.index().get(Long.toString(viewerId));
        if (at == null) {
            return v;
        }
        List<StockChatOnlineView.Member> members = new ArrayList<>(v.members());
        members.set(at, members.get(at).withMe(true));
        return new StockChatOnlineView(v.total(), v.memberCount(), v.guestCount(), List.copyOf(members), v.more());
    }

    private Snapshot current() {
        Instant now = clock.instant();
        Snapshot s = snapshot;
        if (fresh(s, now)) {
            return s;
        }
        synchronized (this) {
            s = snapshot;
            if (fresh(s, now)) {
                return s;
            }
            try {
                s = load(now);
            } catch (RuntimeException e) {
                if (s == null) {
                    throw e;
                }
                log.warn("주식 채팅 참여자 목록을 다시 읽지 못했다(이전 값을 쓴다) 사유={}", e.getClass().getSimpleName());
                s = new Snapshot(now, s.view(), s.index());
            }
            snapshot = s;
            return s;
        }
    }

    private Snapshot load(Instant now) {
        int total = chat.online();
        List<String> keys = store.onlineKeys(now.minus(StockChatRules.PRESENCE_WINDOW));
        Set<Long> memberIds = new LinkedHashSet<>();
        int guests = 0;
        for (String key : keys) {
            Long id = memberId(key);
            if (id != null) {
                memberIds.add(id);
            } else if (key != null && !key.startsWith(MEMBER_PREFIX)) {
                guests++;
            }
        }
        List<StockChatStore.Member> alive = store.activeMembers(memberIds);
        Set<Long> operators = alive.isEmpty() ? Set.of() : operatorAccounts.activeOperatorUserIds(alive.stream().map(StockChatStore.Member::userId).toList());
        List<Entry> sorted = alive.stream()
                .map(m -> new Entry(m.userId(), Objects.requireNonNullElse(m.nickname(), ""), m.profileImage(), operators.contains(m.userId())))
                .sorted(ORDER).toList();
        List<Entry> shown = sorted.size() > StockChatRules.ONLINE_MEMBERS_MAX ? sorted.subList(0, StockChatRules.ONLINE_MEMBERS_MAX) : sorted;
        Map<Long, String> images = new HashMap<>();
        shown.forEach(e -> images.put(e.userId(), e.profileImage()));
        Map<Long, AvatarLooks.Look> looks = images.isEmpty() ? Map.of() : avatarLooks.of(images);
        Map<String, Integer> index = new HashMap<>();
        List<StockChatOnlineView.Member> members = new ArrayList<>(shown.size());
        for (Entry e : shown) {
            AvatarLooks.Look look = looks.get(e.userId());
            String id = Long.toString(e.userId());
            index.put(id, members.size());
            members.add(new StockChatOnlineView.Member(id, e.nickname(), look == null ? null : look.url(), look == null ? null : look.stillUrl(), e.operator(), false));
        }
        int memberCount = sorted.size();
        StockChatOnlineView view = new StockChatOnlineView(total, memberCount, Math.max(0, guests), List.copyOf(members), Math.max(0, memberCount - members.size()));
        return new Snapshot(now, view, Map.copyOf(index));
    }

    private static boolean fresh(Snapshot s, Instant now) {
        return s != null && s.loadedAt().plus(StockChatRules.ONLINE_TTL).isAfter(now);
    }

    /** {@code m:회원ID} 의 회원 ID — 회원 열쇠가 아니거나 꼴이 틀리면 null */
    static Long memberId(String key) {
        if (key == null || !key.startsWith(MEMBER_PREFIX)) {
            return null;
        }
        String raw = key.substring(MEMBER_PREFIX.length());
        if (!raw.matches("\\d{1,19}")) {
            return null;
        }
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
