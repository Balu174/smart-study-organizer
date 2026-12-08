package com.smartstudy.mastery;

import com.smartstudy.common.time.UserTimeService;
import com.smartstudy.practice.AttemptGradedEvent;
import com.smartstudy.user.service.UserCalendar;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Applies graded answers to concept mastery (M.13), records why, and writes adaptation decisions. */
@Service
public class MasteryService {

    private final MasteryRepository repo;
    private final UserTimeService time;
    private final UserCalendar calendar;
    private final ApplicationEventPublisher events;

    public MasteryService(MasteryRepository repo, UserTimeService time, UserCalendar calendar, ApplicationEventPublisher events) {
        this.repo = repo;
        this.time = time;
        this.calendar = calendar;
        this.events = events;
    }

    @EventListener
    @Transactional
    public void onAttemptGraded(AttemptGradedEvent e) {
        if (e.conceptIds() == null || e.conceptIds().isEmpty()) {
            return;
        }
        Instant now = time.now();
        ZoneId zone = calendar.zone(e.userId());
        MasteryRepository.QuestionFacts q = repo.question(e.questionId());
        boolean newQuestion = repo.firstTimeQuestion(e.userId(), e.questionId(), e.attemptId());
        boolean retention = "RETENTION_CHECK".equals(e.sessionType());
        double outcome = Outcomes.of(q.type(), e.correct(), e.hintsUsed(), e.solutionViewed(), e.score(), e.maxScore());
        boolean primary = true;
        for (UUID conceptId : new java.util.LinkedHashSet<>(e.conceptIds())) {
            String domain = repo.domainOf(conceptId).orElse(null);
            if (domain == null) {
                continue;
            }
            MasteryRow m = repo.lock(e.userId(), conceptId).orElseGet(() -> MasteryRow.fresh(e.userId(), conceptId, domain));
            // Classify the mistake with the M.13 rules (the attempt itself is already in "recent", so skip it).
            List<MasteryRepository.RecentAttempt> recent = repo.recent(e.userId(), conceptId, 7);
            List<MasteryRepository.RecentAttempt> before = recent.size() > 1 ? recent.subList(1, Math.min(6, recent.size())) : List.of();
            Long days = m.lastEvidenceAt == null ? null : Duration.between(m.lastEvidenceAt, now).toDays();
            String category = ErrorClassifier.classify(new ErrorClassifier.Input(e.correct(), m.state, days,
                    (int) before.stream().filter(MasteryRepository.RecentAttempt::correct).count(), before.size(), e.errorCategory(),
                    q.cognitiveLevel(), !e.correct() && repo.correctOnLowerLevels(e.userId(), conceptId), e.hintsUsed()));
            if (primary && !e.correct() && !category.equals(e.errorCategory())) {
                repo.setAttemptCategory(e.userId(), e.attemptId(), category);
            }
            boolean newDay = m.lastEvidenceAt == null || !m.lastEvidenceAt.atZone(zone).toLocalDate().equals(now.atZone(zone).toLocalDate());
            MasteryEngine.Result r = MasteryEngine.apply(m, new Evidence(outcome, e.correct(), q.type(), q.application(), newQuestion,
                    retention, category, newDay, now));
            repo.save(m);
            repo.insertEvent(m, r.stateChanged() ? "STATE_CHANGE" : "EVIDENCE", e.attemptId(), outcome, r);
            adapt(m, recent);
            if (r.stateChanged()) {
                events.publishEvent(new MasteryChangedEvent(e.userId(), conceptId, r.before(), r.after()));
            }
            primary = false;
        }
    }

    private void adapt(MasteryRow m, List<MasteryRepository.RecentAttempt> recent) {
        List<AdaptationRules.Recent> rs = recent.stream().limit(6)
                .map(a -> new AdaptationRules.Recent(a.correct(), a.hintsUsed(), a.errorCategory())).toList();
        AdaptationRules.Decision d = AdaptationRules.decide(rs, repo.weakRequiredPrerequisite(m.userId, m.conceptId), m.paceOverride);
        if (d == null || repo.recentDecision(m.userId, m.conceptId, d.decision(), time.now().minus(Duration.ofHours(12)))) {
            return;
        }
        repo.insertDecision(m.userId, m.conceptId, d.decision(), d.reasonCode(), d.reasonText(), d.applied(), d.studentOverridden());
        if (d.applied() && (d.decision().equals("STEP_UP") || d.decision().equals("STEP_DOWN"))) {
            m.paceLevel = Math.max(-2, Math.min(2, m.paceLevel + (d.decision().equals("STEP_UP") ? 1 : -1)));
            repo.save(m);
        }
    }

    /** NOT_STARTED/UPCOMING → CURRENTLY_LEARNING on the first lesson open. */
    @Transactional
    public void lessonOpened(UUID userId, UUID conceptId, String domain) {
        MasteryRow m = repo.lock(userId, conceptId).orElseGet(() -> MasteryRow.fresh(userId, conceptId, domain));
        MasteryEngine.Result r = MasteryEngine.lessonOpened(m, time.now());
        if (r != null) {
            repo.save(m);
            repo.insertEvent(m, "STATE_CHANGE", null, null, r);
            events.publishEvent(new MasteryChangedEvent(userId, conceptId, r.before(), r.after()));
        }
    }

    /** Moves understood/mastered concepts whose review date has passed to NEEDS_REVISION. Called when maps, progress or the dashboard load. */
    @Transactional
    public int refreshDueReviews(UUID userId) {
        Instant now = time.now();
        int n = 0;
        for (MasteryRow m : repo.due(userId, now)) {
            MasteryEngine.Result r = MasteryEngine.dueReview(m, now);
            if (r != null) {
                repo.save(m);
                repo.insertEvent(m, "STATE_CHANGE", null, null, r);
                n++;
            }
        }
        return n;
    }

    @Transactional
    public int markPlanned(UUID userId, List<UUID> conceptIds, String domain) {
        return repo.markPlanned(userId, conceptIds, domain);
    }
}
