package com.community.installation.service;

import com.community.aimember.entity.AiAgeBand;
import com.community.aimember.entity.AiGender;
import com.community.aimember.entity.AiMemberProfileEntity;
import com.community.aimember.entity.AiModelEntity;
import com.community.aimember.entity.AiProvider;
import com.community.aimember.entity.AiVoice;
import com.community.aimember.repository.master.AiMemberProfileRepository;
import com.community.aimember.repository.master.AiModelRepository;
import com.community.aimember.service.AiMemberAccountFactory;
import com.community.aimember.service.AiMemberRules;
import com.community.aimember.service.AiModelCatalog;
import com.community.audit.dto.AuditActions;
import com.community.audit.dto.AuditEvent;
import com.community.audit.entity.AuditResult;
import com.community.audit.service.AuditLogService;
import com.community.board.dto.BoardCatalogSnapshot;
import com.community.board.dto.EffectiveBoard;
import com.community.board.service.BoardCatalog;
import com.community.installation.entity.InstallationEntity;
import com.community.installation.repository.master.InstallationRepositoryQDSL;
import com.community.qa.service.QaRules;
import com.community.user.repository.master.ProfileRepositoryQDSL;
import java.time.Instant;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 설치 구성의 <b>질문·답변 AI 도우미</b>를 한 번 넣는다(ai-robot-lab-contract 「질문·답변」 — 전용 AI 계정 1개). 「{@value #NICKNAME}」 — 도우미가 없을 때만, 같은 닉네임 회원이 있으면
 * 건너뛴다. 보통 AI 회원처럼 <b>꺼진 채</b>(로그인할 수 없는 회원 — {@link AiMemberAccountFactory}), 쓸 곳 = 지금 「질문·답변 쓰기」가 켜진 게시판(없으면 빈 목록 — 운영자가 고른다),
 * 새 글 상한 0. 모델은 OpenAI 기본 모델(꺼져 있으면 건너뛴다). 아바타는 넣지 않는다.
 *
 * <p>언제: AI 연애상담소 기본값({@link CounselPresetInstaller#seedOnce}) 바로 뒤. 한 번만: 설치 행 잠금 + {@code installation.qa_seeded_at}(V329). 데모를 넣는 중이면 데모 뒤로.
 * 던지지 않는다(실패하면 다음 기동이 다시 시도). 만든 이 = 루트 운영자, 감사 {@code AI_MEMBER_CREATE}(detail {@code source = INSTALL_PRESET} · {@code qaHelper = true}).
 */
@Service
public class QaPresetInstaller {

    private static final Logger log = LoggerFactory.getLogger(QaPresetInstaller.class);

    static final String NICKNAME = "AI 도우미";
    static final AiProvider PROVIDER = AiProvider.OPENAI;
    static final String BIO = "AI·로봇 연구소 질문·답변의 첫 답을 다는 AI 회원이에요. 틀릴 수 있으니 해 보고 결과를 알려 주세요. 전기·배터리 작업은 꼭 안전하게!";

    private final InstallationRepositoryQDSL installation;
    private final BoardCatalog boards;
    private final AiMemberProfileRepository accounts;
    private final AiMemberAccountFactory factory;
    private final AiModelCatalog modelCatalog;
    private final AiModelRepository models;
    private final ProfileRepositoryQDSL profiles;
    private final AuditLogService audit;
    private final TransactionTemplate tx;

    public QaPresetInstaller(InstallationRepositoryQDSL installation, BoardCatalog boards, AiMemberProfileRepository accounts, AiMemberAccountFactory factory,
                             AiModelCatalog modelCatalog, AiModelRepository models, ProfileRepositoryQDSL profiles, AuditLogService audit,
                             PlatformTransactionManager transactions) {
        this.installation = installation;
        this.boards = boards;
        this.accounts = accounts;
        this.factory = factory;
        this.modelCatalog = modelCatalog;
        this.models = models;
        this.profiles = profiles;
        this.audit = audit;
        this.tx = new TransactionTemplate(transactions);
    }

    /** 할 차례면 한 번 넣는다 — 자기 트랜잭션. 도우미를 만들었으면 true. <b>던지지 않는다</b> */
    public Optional<Boolean> seedOnce(String when) {
        try {
            return Optional.ofNullable(tx.execute(status -> seedLocked(when)));
        } catch (RuntimeException e) {
            log.warn("질문·답변 AI 도우미를 넣지 못해 건너뛰었다({}) — 다음 기동에서 다시 시도한다. 원인={}", when, e.toString(), e);
            return Optional.empty();
        }
    }

    private Boolean seedLocked(String when) {
        InstallationEntity row = installation.lockRow().orElse(null);
        if (row == null || !row.isCompleted() || row.getQaSeededAt() != null) {
            return null;
        }
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        if (AiMemberPresetInstaller.demoInProgress(row, now)) {
            return null;
        }
        Long rootId = row.getRootOperatorId();
        if (rootId == null) {
            log.warn("루트 운영자가 없어 질문·답변 AI 도우미를 넣지 않았다({})", when);
            return null;
        }
        boolean made = accounts.findFirstByQaHelperTrue().isEmpty() && createOne(rootId, now);
        installation.markQaSeeded(now);
        log.info("질문·답변 AI 도우미 기본값({}) — {}", when, made ? "「" + NICKNAME + "」 넣음(꺼진 채)" : "그대로");
        return made;
    }

    private boolean createOne(long rootId, Instant now) {
        if (profiles.existsByNickname(NICKNAME)) {
            log.info("질문·답변 AI 도우미 {} — 같은 닉네임의 회원이 이미 있어 건너뛴다", NICKNAME);
            return false;
        }
        AiModelCatalog.Enabled enabled = modelCatalog.enabled();
        String model = models.findFirstByProviderAndDefaultModelTrue(PROVIDER).map(AiModelEntity::getModelId).filter(m -> enabled.allows(PROVIDER, m)).orElse(null);
        if (model == null) {
            log.warn("질문·답변 AI 도우미 — {} 기본 모델이 없거나 꺼져 있어 건너뛴다", PROVIDER);
            return false;
        }
        boards.invalidate();
        BoardCatalogSnapshot snap = boards.snapshot();
        List<Long> boardIds = QaRules.qaBoardIds(snap).stream().sorted()
                .filter(id -> {
                    EffectiveBoard b = snap.byId().get(id);
                    return b != null && AiMemberRules.blockedReason(b) == null;
                }).toList();
        // 활동 창 · 새 글 상한은 도우미에게 쓰이지 않는다(질문 답은 시간대와 상관없이) — 칸 규칙(CHECK)만 맞춘다
        AiMemberProfileEntity.Values values = new AiMemberProfileEntity.Values(PROVIDER, model, AiGender.FEMALE, AiAgeBand.THIRTIES,
                "메이커·AI 도구 문제를 차분히 풀어 주는 도우미. 원인을 짐작하고 해 볼 순서를 쉬운 것부터 알려 주며, 위험한 작업에는 꼭 주의를 붙인다.",
                "친절하고 간결한 존댓말. 번호 목록으로 정리한다.", "아두이노, 라즈베리파이, ROS, 모터, 3D 프린팅, AI 도구",
                LocalTime.of(0, 0), LocalTime.of(12, 0), LocalTime.of(12, 0), LocalTime.of(23, 59), AiVoice.NORMAL, boardIds, 0, 0, null);
        AiMemberProfileEntity made = factory.create(NICKNAME, BIO, values, null, false, rootId, now);
        made.markQaHelper(true, rootId, now);
        audit.record(AuditEvent.byOperator(rootId, null, AuditActions.AI_MEMBER_CREATE, AuditResult.SUCCESS)
                .target("AI_MEMBER", Long.toString(made.getId())).with("userId", Long.toString(made.getUserId())).with("provider", PROVIDER.name())
                .with("model", model).with("voice", AiVoice.NORMAL.name()).with("source", AiMemberPresetInstaller.AUDIT_SOURCE).with("qaHelper", true));
        return true;
    }
}
