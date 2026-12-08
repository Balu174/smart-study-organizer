package com.smartstudy.planner;

import com.smartstudy.academic.ExamService;
import com.smartstudy.mastery.MasteryChangedEvent;
import com.smartstudy.mastery.MasteryState;
import com.smartstudy.skills.SkillRoadmapService;
import com.smartstudy.user.service.UserCalendar;
import java.time.LocalDate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Adaptive replanning from mastery changes (M.5 + M.13): a topic understood early → LEARNED_FASTER; a topic that still needs
 * practice after its planned slot → TOOK_LONGER. Runs after the answer is saved, in its own transaction, and keeps the planner's
 * stability rules (one automatic replan per day, acceptance for big changes).
 */
@Component
public class MasteryReplanListener {

    private final RoadmapRepository roadmaps;
    private final ExamPlanService examPlans;
    private final ExamService exams;
    private final SkillRoadmapService skills;
    private final UserCalendar calendar;

    public MasteryReplanListener(RoadmapRepository roadmaps, ExamPlanService examPlans, ExamService exams, SkillRoadmapService skills,
                                 UserCalendar calendar) {
        this.roadmaps = roadmaps;
        this.examPlans = examPlans;
        this.exams = exams;
        this.skills = skills;
        this.calendar = calendar;
    }

    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onMasteryChanged(MasteryChangedEvent e) {
        boolean faster = MasteryState.STRONG.contains(e.after()) && !MasteryState.STRONG.contains(e.before())
                && e.before() != MasteryState.NEEDS_REVISION;
        boolean slower = e.after() == MasteryState.NEEDS_PRACTICE;
        if (!faster && !slower) {
            return;
        }
        LocalDate today = calendar.today(e.userId());
        for (var slot : roadmaps.activeWithConcept(e.userId(), e.conceptId(), today)) {
            String trigger;
            String lead;
            if (faster && slot.futurePending()) {
                trigger = "LEARNED_FASTER";
                lead = "You showed understanding of \"" + slot.conceptTitle() + "\" earlier than planned, so its remaining sessions were shortened";
            } else if (slower && slot.pastSlot()) {
                trigger = "TOOK_LONGER";
                lead = "\"" + slot.conceptTitle() + "\" still needs practice after its planned sessions, so more practice was added";
            } else {
                continue;
            }
            if ("ACADEMIC".equals(slot.domain()) && slot.examId() != null) {
                var exam = exams.require(e.userId(), slot.examId());
                roadmaps.find(e.userId(), slot.roadmapId())
                        .ifPresent(r -> examPlans.replanRoadmap(e.userId(), exam, r, trigger, lead, today));
            } else if ("SKILL".equals(slot.domain()) && slot.goalId() != null) {
                skills.rescheduleIfActive(e.userId(), slot.goalId(), trigger, lead);
            }
        }
    }
}
