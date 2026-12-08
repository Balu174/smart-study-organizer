package com.smartstudy.intelligence;

import java.util.List;
import java.util.Map;

/**
 * Everything the dashboard shows, in one response: it answers "What should I do next?", "How am I progressing?",
 * "What's coming up?" and "What can I explore?". Every item carries the reason it was suggested.
 */
public record DashboardResponse(
        String displayName,
        boolean onboardingCompleted,
        String primaryIntent,
        NextUp nextUp,
        Map<String, List<LaneItem>> lanes,
        Map<String, Integer> laneCounts,
        String balanceNote,
        Progress progress,
        List<UpcomingItem> upcoming,
        Streak streak,
        int xpToday,
        int xpTotal,
        List<Map<String, Object>> missions,
        Map<String, Object> weeklyGoal,
        String reminder,
        List<RecentItem> recentActivity) {

    /** The single recommended next activity. */
    public record NextUp(String ref, String title, String reason, Integer estimatedMinutes, Action action) {}

    public record Action(String type, String path) {}

    public record LaneItem(String ref, String section, String title, String reason, Integer estimatedMinutes, Action action, boolean pinned) {}

    public record Progress(CollegeProgress college, SkillsProgress skills) {}

    public record CollegeProgress(boolean hasAcademicProfile, String nextExam, Integer readiness, String nextExamDate,
                                  long conceptsDemonstrated) {}

    public record SkillsProgress(long activeGoals, String activeGoal, Integer percentComplete, String projectedCompletion,
                                 long conceptsDemonstrated) {}

    public record UpcomingItem(String date, String title, String type, String verificationStatus) {}

    public record Streak(int current, int longest, int freezes, boolean qualifiedToday, boolean restDayToday, boolean comebackAvailable) {}

    public record RecentItem(String at, String text) {}
}
