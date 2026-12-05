package com.smartstudy.planner;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Looks for exam plans with sessions left pending on earlier days. It runs every hour, so each student's plan is
 * checked soon after midnight in their own timezone. (Opening the plan does the same check immediately.)
 */
@Component
public class MissedSessionSweeper {

    private static final Logger log = LoggerFactory.getLogger(MissedSessionSweeper.class);

    private final RoadmapRepository roadmaps;
    private final ExamPlanService plans;
    private final Clock clock;

    public MissedSessionSweeper(RoadmapRepository roadmaps, ExamPlanService plans, Clock clock) {
        this.roadmaps = roadmaps;
        this.plans = plans;
        this.clock = clock;
    }

    @Scheduled(cron = "${planner.missed-sweep-cron:0 7 * * * *}")
    public int sweep() {
        // UTC date + 1 covers every timezone; each student's own "today" is checked inside the service.
        LocalDate bound = LocalDate.now(clock.withZone(ZoneOffset.UTC)).plusDays(1);
        int replanned = 0;
        for (var r : roadmaps.activeAcademicWithPendingBefore(bound)) {
            try {
                replanned += plans.sweepMissed(r.userId(), r.id());
            } catch (RuntimeException e) {
                log.warn("Missed-session check failed for plan {}", r.id(), e);
            }
        }
        return replanned;
    }
}
