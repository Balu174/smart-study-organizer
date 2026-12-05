package com.smartstudy.intelligence;

import java.util.List;
import java.util.Map;

/**
 * Everything the dashboard shows, in one response (one efficient call). The lanes and widgets fill up
 * as later phases add exam plans, roadmaps, mastery and motivation; until then they are honestly empty.
 */
public record DashboardResponse(
        String displayName,
        boolean onboardingCompleted,
        String primaryIntent,
        NextUp nextUp,
        Map<String, List<LaneItem>> lanes,
        Progress progress,
        List<UpcomingItem> upcoming,
        Streak streak,
        int xpToday) {

    /** The single recommended next activity. */
    public record NextUp(String ref, String title, String reason, Integer estimatedMinutes, Action action) {}

    public record Action(String type, String path) {}

    public record LaneItem(String ref, String section, String title, String reason, Integer estimatedMinutes,
                           Action action) {}

    public record Progress(CollegeProgress college, SkillsProgress skills) {}

    public record CollegeProgress(boolean hasAcademicProfile, String nextExam, Double readiness,
                                  long conceptsDemonstrated) {}

    public record SkillsProgress(long activeGoals, String activeGoal, Double percentComplete,
                                 String projectedCompletion, long conceptsDemonstrated) {}

    public record UpcomingItem(String date, String title, String type, String verificationStatus) {}

    public record Streak(int current, int longest) {}
}
