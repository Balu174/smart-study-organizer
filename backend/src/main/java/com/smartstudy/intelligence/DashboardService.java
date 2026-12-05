package com.smartstudy.intelligence;

import com.smartstudy.user.model.PrimaryIntent;
import com.smartstudy.user.model.User;
import com.smartstudy.user.service.UserService;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Builds the dashboard ("Central Student Intelligence").
 *
 * <p>Phase 1 version: it decides the one clear first step from onboarding answers, and reports real
 * counts from the database (which are zero for a new student). Later phases add the full
 * NextActivityService ranking (MUST / SHOULD / EXPLORE lanes).
 */
@Service
public class DashboardService {

    private final UserService userService;
    private final NamedParameterJdbcTemplate jdbc;

    public DashboardService(UserService userService, NamedParameterJdbcTemplate jdbc) {
        this.userService = userService;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public DashboardResponse build(UUID userId) {
        User user = userService.require(userId);
        MapSqlParameterSource p = new MapSqlParameterSource("userId", userId);

        long collegeDemonstrated = countDemonstrated(p, "ACADEMIC");
        long skillDemonstrated = countDemonstrated(p, "SKILL");
        Long activeGoals = jdbc.queryForObject(
                "SELECT count(*) FROM learning_goals WHERE user_id = :userId AND status = 'ACTIVE'", p, Long.class);

        Map<String, List<DashboardResponse.LaneItem>> lanes = new LinkedHashMap<>();
        lanes.put("MUST", List.of());
        lanes.put("SHOULD", List.of());
        lanes.put("EXPLORE", List.of());

        return new DashboardResponse(
                user.displayName(),
                user.onboardingCompleted(),
                user.primaryIntent() == null ? null : user.primaryIntent().name(),
                firstStep(user),
                lanes,
                new DashboardResponse.Progress(
                        new DashboardResponse.CollegeProgress(false, null, null, collegeDemonstrated),
                        new DashboardResponse.SkillsProgress(activeGoals == null ? 0 : activeGoals, null, null, null,
                                skillDemonstrated)),
                List.of(),
                new DashboardResponse.Streak(0, 0),
                0);
    }

    /** One clear next step, never forcing academic setup before the student can learn something. */
    static DashboardResponse.NextUp firstStep(User user) {
        if (!user.onboardingCompleted()) {
            return new DashboardResponse.NextUp("setup:onboarding", "Finish setting up (about 1 minute)",
                    "Tell us a little about yourself so suggestions fit you. Every step can be skipped.", 1,
                    new DashboardResponse.Action("OPEN_PAGE", "/app/onboarding"));
        }
        PrimaryIntent intent = user.primaryIntent() == null ? PrimaryIntent.BOTH : user.primaryIntent();
        return switch (intent) {
            case COLLEGE -> new DashboardResponse.NextUp("setup:college", "Set up your college semester",
                    "Add your programme and semester so we can organise your subjects and exams.", 5,
                    new DashboardResponse.Action("OPEN_PAGE", "/app/college"));
            case SKILLS -> new DashboardResponse.NextUp("setup:skills", "Create your first skill goal",
                    "Pick something you want to learn, like Python, and we'll build a roadmap.", 3,
                    new DashboardResponse.Action("OPEN_PAGE", "/app/skills"));
            case BOTH -> new DashboardResponse.NextUp("setup:both", "Start with your college semester",
                    "Set up College Learning first; your skill journey is one tap away in My Skills.", 5,
                    new DashboardResponse.Action("OPEN_PAGE", "/app/college"));
        };
    }

    private long countDemonstrated(MapSqlParameterSource p, String domain) {
        Long n = jdbc.queryForObject("""
                SELECT count(*) FROM concept_mastery
                WHERE user_id = :userId AND domain = :domain AND state IN ('DEMONSTRATED_UNDERSTANDING', 'MASTERED')""",
                new MapSqlParameterSource(p.getValues()).addValue("domain", domain), Long.class);
        return n == null ? 0 : n;
    }
}
