package com.smartstudy.skills;

import static com.smartstudy.support.TestData.body;
import static com.smartstudy.support.TestData.expect;
import static com.smartstudy.support.TestData.read;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.smartstudy.support.ApiClient;
import com.smartstudy.support.IntegrationTestBase;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** My Skill Development through the real API: tracks, goals, track and manual roadmaps, projects, isolation. */
class SkillIntegrationTest extends IntegrationTestBase {

    @Autowired
    MockMvc mvc;

    ApiClient student() throws Exception {
        ApiClient c = new ApiClient(mvc);
        c.registerNewStudent("Skill learner");
        return c;
    }

    String pythonTrackId(ApiClient c) throws Exception {
        List<String> ids = JsonPath.read(body(expect(c.get("/api/skills/tracks?q=Python"), 200)), "$[?(@.key=='python-fundamentals')].id");
        return ids.getFirst();
    }

    @Test
    void seededTracksAreListedCuratedFirstWithTheirGraphAndTemplate() throws Exception {
        ApiClient c = student();
        MvcResult all = expect(c.get("/api/skills/tracks"), 200);
        assertThat(read(all, "$[0].curated")).isEqualTo("true");
        List<String> keys = JsonPath.read(body(all), "$[*].key");
        assertThat(keys).contains("python-fundamentals", "excel-for-finance", "ml-foundations");
        MvcResult python = expect(c.get("/api/skills/tracks/" + pythonTrackId(c)), 200);
        assertThat((List<?>) JsonPath.read(body(python), "$.concepts")).hasSize(12);
        assertThat(read(python, "$.projects[0].key")).isEqualTo("python-expense-tracker");
        // Loops has Conditionals as a prerequisite
        String conditionals = ((List<String>) JsonPath.read(body(python), "$.concepts[?(@.key=='py-conditionals')].id")).getFirst();
        List<List<String>> loopPre = JsonPath.read(body(python), "$.concepts[?(@.key=='py-loops')].prerequisiteIds");
        assertThat(loopPre.getFirst()).containsExactly(conditionals);
        // catalogue entries have no invented topics
        List<Integer> mlCount = JsonPath.read(body(all), "$[?(@.key=='ml-foundations')].conceptCount");
        assertThat(mlCount).containsExactly(0);
        assertThat((List<?>) JsonPath.read(body(expect(c.get("/api/skills/tracks?category=EXCEL"), 200)), "$[*]")).isNotEmpty();
    }

    @Test
    void goalFromTrackGetsAWeeklyRoadmapWithProjectAndProjectionThatChangesWithWeeklyTime() throws Exception {
        ApiClient c = student();
        String track = pythonTrackId(c);
        MvcResult g = expect(c.postJson("/api/skills/goals", """
                {"title":"Learn Python","desiredOutcome":"Build an expense tracker","currentLevel":"NONE","weeklyMinutes":180,
                 "skillTrackId":"%s"}""".formatted(track)), 201);
        String goal = read(g, "$.id");
        assertThat(read(g, "$.hasRoadmap")).isEqualTo("false");
        expect(c.get("/api/skills/goals/" + goal + "/roadmap"), 404);

        MvcResult r = expect(c.postJson("/api/skills/goals/" + goal + "/roadmap", "{\"mode\":\"TRACK\"}"), 200);
        assertThat(read(r, "$.generatedBy")).isEqualTo("RULES");
        List<Map<String, Object>> items = JsonPath.read(body(r), "$.weeks[*].items[*]");
        assertThat(items).isNotEmpty();
        assertThat(items.getFirst().get("title").toString()).startsWith("Variables & data types");
        assertThat(items.stream().filter(i -> "PROJECT_WORK".equals(i.get("activityType")))).isNotEmpty();
        List<Integer> weekMinutes = JsonPath.read(body(r), "$.weeks[*].plannedMinutes");
        assertThat(weekMinutes).allMatch(m -> m <= 153);   // 85% of 180
        assertThat(read(r, "$.weeks[0].current")).isEqualTo("true");
        String before = read(r, "$.projectedCompletionDate");
        assertThat(read(r, "$.projectionReason")).startsWith("At 180 minutes a week");

        // project created from the template, linked to the goal
        MvcResult projects = expect(c.get("/api/skills/projects?goalId=" + goal), 200);
        assertThat(read(projects, "$[0].templateKey")).isEqualTo("python-expense-tracker");
        assertThat((List<?>) JsonPath.read(body(projects), "$[0].milestones")).hasSize(3);

        // halving the weekly time pushes the finish date out, and says why
        String goalJson = """
                {"title":"Learn Python","currentLevel":"NONE","weeklyMinutes":90,"skillTrackId":"%s"}""".formatted(track);
        MvcResult saved = expect(c.putJson("/api/skills/goals/" + goal, goalJson), 200);
        assertThat(read(saved, "$.rescheduleNote")).contains("from 180 to 90 minutes").contains("Projected finish moved");
        MvcResult after = expect(c.get("/api/skills/goals/" + goal + "/roadmap"), 200);
        assertThat(read(after, "$.projectedCompletionDate")).isGreaterThan(before);
        assertThat(read(after, "$.lastChange")).contains("90 minutes");
        assertThat(read(expect(c.get("/api/skills/goals/" + goal), 200), "$.totalSessions")).isNotEqualTo("0");

        // marking a session done counts as progress
        expect(c.patchJson("/api/roadmaps/items/" + read(after, "$.weeks[0].items[0].id"), "{\"status\":\"DONE\"}"), 200);
        assertThat(read(expect(c.get("/api/skills/goals/" + goal + "/roadmap"), 200), "$.doneSessions")).isEqualTo("1");
    }

    @Test
    void aiModeIsHonestAndPlacementIsComingLater() throws Exception {
        ApiClient c = student();
        String goal = read(expect(c.postJson("/api/skills/goals", "{\"title\":\"Public speaking\",\"weeklyMinutes\":60}"), 201), "$.id");
        assertThat(read(expect(c.postJson("/api/skills/goals/" + goal + "/roadmap", "{\"mode\":\"AI\"}"), 503), "$.code"))
                .isEqualTo("AI_NOT_CONFIGURED");
        assertThat(read(expect(c.postJson("/api/skills/goals/" + goal + "/roadmap", "{\"mode\":\"TRACK\"}"), 400), "$.errors[0].field"))
                .isEqualTo("mode");
        assertThat(read(expect(c.postJson("/api/skills/goals/" + goal + "/placement", "{}"), 501), "$.code")).isEqualTo("COMING_LATER");
        expect(c.postJson("/api/skills/goals", "{\"title\":\"\",\"weeklyMinutes\":5}"), 400);
        expect(c.postJson("/api/skills/goals", "{\"title\":\"x\",\"weeklyMinutes\":60,\"targetDate\":\"2000-01-01\"}"), 400);
    }

    @Test
    void manualBuilderRejectsLoopsReordersAndBuildsARoadmap() throws Exception {
        ApiClient c = student();
        String goal = read(expect(c.postJson("/api/skills/goals", "{\"title\":\"Public speaking\",\"weeklyMinutes\":120}"), 201), "$.id");
        String base = "/api/skills/goals/" + goal + "/concepts";
        expect(c.postJson("/api/skills/goals/" + goal + "/roadmap", "{\"mode\":\"MANUAL\"}"), 400);
        String a = read(expect(c.postJson(base, "{\"title\":\"Structure a talk\",\"estimatedMinutes\":60}"), 201), "$[0].id");
        String b = read(expect(c.postJson(base, "{\"title\":\"Voice and pace\",\"estimatedMinutes\":45,\"prerequisiteIds\":[\"%s\"]}"
                .formatted(a)), 201), "$[1].id");
        String d = read(expect(c.postJson(base, "{\"title\":\"Handling questions\",\"estimatedMinutes\":45,\"prerequisiteIds\":[\"%s\"]}"
                .formatted(b)), 201), "$[2].id");
        // a <- b <- d; making a depend on d would be a loop
        MvcResult loop = expect(c.putJson(base + "/" + a, "{\"title\":\"Structure a talk\",\"prerequisiteIds\":[\"%s\"]}".formatted(d)), 400);
        assertThat(read(loop, "$.detail")).contains("loop");
        MvcResult reordered = expect(c.putJson(base + "/order", "{\"conceptIds\":[\"%s\",\"%s\",\"%s\"]}".formatted(d, b, a)), 200);
        assertThat(read(reordered, "$[0].id")).isEqualTo(d);
        expect(c.putJson(base + "/order", "{\"conceptIds\":[\"%s\"]}".formatted(a)), 400);

        // own project with a self-checklist
        String project = read(expect(c.postJson("/api/skills/projects", """
                {"goalId":"%s","title":"Give a 5-minute talk","milestones":[{"title":"Record a practice talk","minutes":60,
                 "checklist":["Has an opening","Has a clear ending"]}]}""".formatted(goal)), 201), "$.id");

        MvcResult r = expect(c.postJson("/api/skills/goals/" + goal + "/roadmap", "{\"mode\":\"MANUAL\"}"), 200);
        assertThat(read(r, "$.generatedBy")).isEqualTo("MANUAL");
        List<String> titles = JsonPath.read(body(r), "$.weeks[*].items[*].title");
        // prerequisites win over the chosen order
        assertThat(titles.getFirst()).startsWith("Structure a talk");
        assertThat(titles.getLast()).isEqualTo("Project: Record a practice talk");

        expect(c.delete(base + "/" + d), 200);
        assertThat((List<?>) JsonPath.read(body(expect(c.get(base), 200)), "$")).hasSize(2);
        assertThat(project).isNotBlank();
    }

    @Test
    void milestoneSubmissionAndSelfCheckAreIdempotentAndCompleteTheProject() throws Exception {
        ApiClient c = student();
        String track = pythonTrackId(c);
        String goal = read(expect(c.postJson("/api/skills/goals", "{\"title\":\"Python\",\"weeklyMinutes\":300,\"skillTrackId\":\"%s\"}"
                .formatted(track)), 201), "$.id");
        expect(c.postJson("/api/skills/goals/" + goal + "/roadmap", "{\"mode\":\"TRACK\"}"), 200);
        MvcResult p = expect(c.get("/api/skills/projects?goalId=" + goal), 200);
        String project = read(p, "$[0].id");
        String m1 = read(p, "$[0].milestones[0].id");
        int items = ((List<?>) JsonPath.read(body(p), "$[0].milestones[0].checklist")).size();
        String url = "/api/skills/projects/" + project + "/milestones/" + m1;

        expect(c.postJson(url + "/submission", "{\"link\":\"javascript:alert(1)\"}"), 400);
        expect(c.postJson(url + "/submission", "{}"), 400);
        MvcResult sub = expect(c.postJson(url + "/submission", "{\"link\":\"https://github.com/example/expenses\",\"description\":\"v1\"}"), 200);
        assertThat(read(sub, "$.status")).isEqualTo("SUBMITTED");
        assertThat(read(sub, "$.submission.link")).isEqualTo("https://github.com/example/expenses");

        MvcResult partial = expect(c.postJson(url + "/self-check", "{\"checkedItems\":[0]}"), 200);
        assertThat(read(partial, "$.newlyCompleted")).isEqualTo("false");
        assertThat(read(partial, "$.milestone.checkedItems")).isEqualTo("[0]");
        expect(c.postJson(url + "/self-check", "{\"checkedItems\":[99]}"), 400);

        String all = "{\"checkedItems\":[" + String.join(",", java.util.stream.IntStream.range(0, items).mapToObj(String::valueOf).toList()) + "]}";
        MvcResult done = expect(c.postJson(url + "/self-check", all), 200);
        assertThat(read(done, "$.newlyCompleted")).isEqualTo("true");
        assertThat(read(done, "$.milestone.status")).isEqualTo("COMPLETED");
        MvcResult again = expect(c.postJson(url + "/self-check", all), 200);
        assertThat(read(again, "$.newlyCompleted")).isEqualTo("false");

        // the roadmap's project sessions for that milestone are done
        MvcResult r = expect(c.get("/api/skills/goals/" + goal + "/roadmap"), 200);
        List<String> statuses = JsonPath.read(body(r), "$.weeks[*].items[?(@.projectMilestoneId=='" + m1 + "')].status");
        assertThat(statuses).isNotEmpty().allMatch("DONE"::equals);

        // archiving blocks further work
        expect(c.patchJson("/api/skills/projects/" + project, "{\"status\":\"ARCHIVED\"}"), 200);
        expect(c.postJson(url + "/submission", "{\"description\":\"more\"}"), 400);
    }

    @Test
    void anotherStudentCannotSeeOrChangeGoalsConceptsRoadmapsOrProjects() throws Exception {
        ApiClient owner = student();
        String goal = read(expect(owner.postJson("/api/skills/goals", "{\"title\":\"Mine\",\"weeklyMinutes\":60}"), 201), "$.id");
        String concept = read(expect(owner.postJson("/api/skills/goals/" + goal + "/concepts", "{\"title\":\"Secret\"}"), 201), "$[0].id");
        expect(owner.postJson("/api/skills/goals/" + goal + "/roadmap", "{\"mode\":\"MANUAL\"}"), 200);
        String project = read(expect(owner.postJson("/api/skills/projects", """
                {"title":"Mine","milestones":[{"title":"Step","checklist":["Done"]}]}"""), 201), "$.id");
        String milestone = read(expect(owner.get("/api/skills/projects/" + project), 200), "$.milestones[0].id");
        String item = read(expect(owner.get("/api/skills/goals/" + goal + "/roadmap"), 200), "$.weeks[0].items[0].id");

        ApiClient other = student();
        expect(other.get("/api/skills/goals/" + goal), 404);
        expect(other.putJson("/api/skills/goals/" + goal, "{\"title\":\"Hacked\",\"weeklyMinutes\":60}"), 404);
        expect(other.delete("/api/skills/goals/" + goal), 404);
        expect(other.get("/api/skills/goals/" + goal + "/concepts"), 404);
        expect(other.putJson("/api/skills/goals/" + goal + "/concepts/" + concept, "{\"title\":\"x\"}"), 404);
        expect(other.get("/api/skills/goals/" + goal + "/roadmap"), 404);
        expect(other.postJson("/api/skills/goals/" + goal + "/roadmap", "{\"mode\":\"MANUAL\"}"), 404);
        expect(other.patchJson("/api/roadmaps/items/" + item, "{\"status\":\"DONE\"}"), 404);
        expect(other.get("/api/skills/projects/" + project), 404);
        expect(other.postJson("/api/skills/projects/" + project + "/milestones/" + milestone + "/self-check", "{\"checkedItems\":[0]}"), 404);
        expect(other.postJson("/api/skills/projects", "{\"goalId\":\"%s\",\"title\":\"x\",\"milestones\":[{\"title\":\"y\"}]}"
                .formatted(goal)), 404);
        // their own goal cannot borrow the owner's topic as a prerequisite
        String theirs = read(expect(other.postJson("/api/skills/goals", "{\"title\":\"Theirs\",\"weeklyMinutes\":60}"), 201), "$.id");
        expect(other.postJson("/api/skills/goals/" + theirs + "/concepts", "{\"title\":\"t\",\"prerequisiteIds\":[\"%s\"]}"
                .formatted(concept)), 400);
        assertThat((List<?>) JsonPath.read(body(expect(other.get("/api/skills/projects"), 200)), "$")).isEmpty();
        assertThat((List<?>) JsonPath.read(body(expect(other.get("/api/skills/goals"), 200)), "$")).hasSize(1);
        assertThat(read(expect(owner.get("/api/skills/goals/" + goal), 200), "$.title")).isEqualTo("Mine");
    }
}
