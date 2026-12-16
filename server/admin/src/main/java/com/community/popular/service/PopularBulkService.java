package com.community.popular.service;

import com.community.permission.dto.AdminActor;
import com.community.popular.dto.request.PopularBulkRequest;
import com.community.popular.dto.request.PopularExcludeRequest;
import com.community.popular.dto.response.PopularBulkResultView;
import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.exception.ValidationException;
import com.community.zconfiguration.message.MessageRef;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 인기글 일괄 빼기·다시 넣기 — 트랜잭션 없이 글마다 {@link PopularAdminService#exclude}·{@link PopularAdminService#restore} 를 그대로 부른다(프록시를 거치므로 글마다 따로 커밋).
 * 한 개 처리와 같은 검사(지운 글 404 · 사유 코드 · 메모 100자 · OTHER 면 메모 필수)·감사(POPULAR_EXCLUDE · POPULAR_RESTORE)·다시 계산 요청을 거친다.
 * 사유·메모가 틀리면 모든 글에 같으므로 첫 글에서 {@code 400 fields.reason|memo} 로 멈춘다(그 글도 커밋되지 않는다). 글 하나가 실패하면(그사이 지워짐 등) 나머지는 처리하고 까닭을 돌려준다.
 */
@Service
public class PopularBulkService {

    private static final Logger log = LoggerFactory.getLogger(PopularBulkService.class);

    /** 한 번에 고를 수 있는 수 */
    static final int BULK_MAX = 100;
    static final String EXCLUDE = "EXCLUDE";
    static final String RESTORE = "RESTORE";

    private final PopularAdminService popular;

    public PopularBulkService(PopularAdminService popular) {
        this.popular = popular;
    }

    public PopularBulkResultView bulk(AdminActor actor, PopularBulkRequest body) {
        Map<String, MessageRef> invalid = new LinkedHashMap<>();
        String action = body == null || body.action() == null ? null : body.action().strip().toUpperCase(Locale.ROOT);
        if (!EXCLUDE.equals(action) && !RESTORE.equals(action)) {
            invalid.put("action", new MessageRef("popular.bulk.action.invalid"));
        }
        Set<String> wanted = new LinkedHashSet<>();
        if (body != null && body.postIds() != null) {
            body.postIds().stream().filter(Objects::nonNull).map(String::strip).filter(s -> !s.isEmpty()).forEach(wanted::add);
        }
        if (wanted.isEmpty() || wanted.size() > BULK_MAX) {
            invalid.put("postIds", new MessageRef("popular.bulk.ids.size", String.valueOf(BULK_MAX)));
        }
        if (!invalid.isEmpty()) {
            throw new ValidationException(invalid);
        }
        List<String> done = new ArrayList<>();
        List<PopularBulkResultView.Failure> failed = new ArrayList<>();
        for (String postId : wanted) {
            try {
                if (EXCLUDE.equals(action)) {
                    popular.exclude(actor, new PopularExcludeRequest(postId, body.reason(), body.memo()));
                } else {
                    popular.restore(actor, postId);
                }
                done.add(postId);
            } catch (ValidationException e) {
                if (e.getFields().containsKey("reason") || e.getFields().containsKey("memo")) {
                    throw e; // 모든 글에 같은 사유·메모 — 칸 오류로 돌려준다(앞에서 처리한 글은 없다: 첫 글에서 걸린다)
                }
                failed.add(new PopularBulkResultView.Failure(postId, e.getErrorCode()));
            } catch (CommonException e) {
                failed.add(new PopularBulkResultView.Failure(postId, e.getErrorCode()));
            } catch (RuntimeException e) {
                log.error("인기글 일괄 처리 중 글 하나를 처리하지 못했다 postId={} action={} 원인={}", postId, action, e.getClass().getSimpleName(), e);
                failed.add(new PopularBulkResultView.Failure(postId, "INTERNAL"));
            }
        }
        log.info("인기글 일괄 {} 처리={} 못 함={} by operatorId={}", action, done.size(), failed.size(), actor.operatorId());
        return new PopularBulkResultView(done, failed);
    }
}
