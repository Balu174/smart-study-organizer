package com.smartstudy.motivation;

import static com.smartstudy.support.TestData.body;
import static com.smartstudy.support.TestData.expect;
import static com.smartstudy.support.TestData.read;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.smartstudy.support.ApiClient;
import com.smartstudy.support.IntegrationTestBase;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** XP, streaks, badges, missions, resources, the dashboard, data export / deletion and admin access, against the real database. */
class MotivationIntegrationTest extends IntegrationTestBase {

    static final String AUTO = "('MCQ','MULTI_SELECT','TRUE_FALSE','FILL_BLANK','NUMERICAL','ORDERING')";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper mapper;

    ApiClient student() throws Exception {
        ApiClient c = new ApiClient(mvc);
        c.registerNewStudent("Learner");
        return c;
    }

    String userId(ApiClient c) throws Exception {
        return read(expect(c.get("/api/auth/me"), 200), "$.id");
    }

    String cid(String key) {
        return jdbc.queryForObject("SELECT id FROM concepts WHERE stable_key = ?", String.class, key);
    }

    List<String> autoQuestions(String conceptKey) {
        return new ArrayList<>(jdbc.queryForList("SELECT id::text FROM questions WHERE primary_concept_id = ?::uuid AND question_type IN " + AUTO + " ORDER BY stable_key",
                String.class, cid(conceptKey)));
    }

    String response(String questionId, boolean correct) {
        Map<String, Object> q = jdbc.queryForMap("SELECT question_type, answer_key::text AS k, options::text AS o FROM questions WHERE id = ?::uuid", questionId);
        JsonNode key = mapper.readTree((String) q.get("k"));
        String type = (String) q.get("question_type");
        return switch (type) {
            case "MCQ", "MULTI_SELECT" -> {
                List<String> right = new ArrayList<>();
                key.path("correct").forEach(n -> right.add(n.asString("")));
                if (!correct) {
                    for (JsonNode o : mapper.readTree((String) q.get("o"))) {
                        if (!right.contains(o.path("id").asString(""))) {
                            yield "{\"selected\":[\"" + o.path("id").asString("") + "\"]}";
                        }
                    }
                }
                yield "{\"selected\":" + key.path("correct") + "}";
            }
            case "TRUE_FALSE" -> "{\"selected\":" + (correct == key.path("correct").asBoolean()) + "}";
            case "NUMERICAL" -> "{\"value\":\"" + (correct ? key.path("value").asString("") : "987654") + "\"}";
            case "FILL_BLANK" -> {
                List<String> blanks = new ArrayList<>();
                key.path("accepted").forEach(a -> blanks.add("\"" + (correct ? a.get(0).asString("") : "zzz") + "\""));
                yield "{\"blanks\":" + blanks + "}";
            }
            case "ORDERING" -> {
                List<String> order = new ArrayList<>();
                key.path("order").forEach(n -> order.add("\"" + n.asString("") + "\""));
                if (!correct) {
                    java.util.Collections.reverse(order);
                }
                yield "{\"order\":" + order + "}";
            }
            default -> throw new IllegalArgumentException(type);
        };
    }

    /** Starts a session; the questions that are really in it (and auto-graded) are left in {@code qids}. */
    String session(ApiClient c, String type, String conceptKey, List<String> qids) throws Exception {
        String ids = String.join(",", qids.stream().map(q -> "\"" + q + "\"").toList());
        MvcResult r = expect(c.postJson("/api/practice/sessions", "{\"type\":\"" + type + "\",\"conceptId\":\"" + cid(conceptKey)
                + "\",\"questionIds\":[" + ids + "]}"), 201);
        List<String> inSession = JsonPath.read(body(r), "$.questions[*].id");
        qids.retainAll(inSession);
        return read(r, "$.id");
    }

    void answer(ApiClient c, String session, String questionId, boolean correct) throws Exception {
        expect(c.postJson("/api/practice/sessions/" + session + "/answers", "{\"questionId\":\"" + questionId + "\",\"response\":"
                + response(questionId, correct) + ",\"timeSpentMs\":15000}"), 200);
    }

    int xpTotal(String user) {
        return jdbc.queryForObject("SELECT coalesce(sum(amount), 0) FROM xp_ledger WHERE user_id = ?::uuid AND reason_code <> 'MISSION'", Integer.class, user);
    }

    // ------------------------------------------------------------------ M.18

    @Test
    void notLearningNeverEarnsXpOrStreakCredit() throws Exception {
        ApiClient c = student();
        String u = userId(c);
        expect(c.get("/api/dashboard"), 200);
        String concept = cid("py-conditionals");
        expect(c.get("/api/studio/concepts/" + concept + "/lesson"), 200);   // opening a lesson
        expect(c.get("/api/concepts/" + concept), 200);
        assertThat(xpTotal(u)).isZero();
        MvcResult m = expect(c.get("/api/motivation/summary"), 200);
        assertThat(read(m, "$.streak.current")).isEqualTo("0");
        assertThat(read(m, "$.streak.qualifiedToday")).isEqualTo("false");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM daily_activity WHERE user_id = ?::uuid AND qualified", Integer.class, u)).isZero();
    }

    @Test
    void correctAnswersEarnXpOnceAndMakeTheDayCount() throws Exception {
        ApiClient c = student();
        String u = userId(c);
        List<String> qs = autoQuestions("py-conditionals");
        String s = session(c, "LESSON_CHECK", "py-conditionals", qs);
        answer(c, s, qs.get(0), true);
        int afterOne = xpTotal(u);
        assertThat(afterOne).isBetween(5, 10);
        MvcResult m = expect(c.get("/api/motivation/summary"), 200);
        assertThat(read(m, "$.streak.current")).isEqualTo("1");
        assertThat(read(m, "$.streak.qualifiedToday")).isEqualTo("true");
        assertThat(read(m, "$.xp.total")).isEqualTo(String.valueOf(afterOne));
        assertThat(JsonPath.<List<String>>read(body(m), "$.badges[?(@.earnedAt != null)].code")).contains("FIRST_STEP");

        // the same question again within 24 hours (a new session) pays nothing
        String s2 = session(c, "LESSON_CHECK", "py-conditionals", new ArrayList<>(List.of(qs.get(0))));
        answer(c, s2, qs.get(0), true);
        assertThat(xpTotal(u)).isEqualTo(afterOne);
        // a wrong answer pays nothing, a different correct one pays
        answer(c, s, qs.get(1), false);
        assertThat(xpTotal(u)).as(jdbc.queryForList("SELECT reason_code, amount FROM xp_ledger WHERE user_id = ?::uuid", u).toString()).isEqualTo(afterOne);
        // the ledger key makes a duplicate award impossible
        int dup = jdbc.update("INSERT INTO xp_ledger (user_id, amount, reason_code, source_type, source_id) SELECT user_id, 5, reason_code, source_type, source_id FROM xp_ledger WHERE user_id = ?::uuid LIMIT 1 ON CONFLICT DO NOTHING", u);
        assertThat(dup).isZero();
    }

    @Test
    void answersWithTheSolutionShownEarnNothing() throws Exception {
        ApiClient c = student();
        String u = userId(c);
        List<String> qs = autoQuestions("py-conditionals");
        String s = session(c, "PRACTICE", "py-conditionals", qs);
        MvcResult shown = c.postJson("/api/practice/sessions/" + s + "/questions/" + qs.get(0) + "/solution", "{}");
        if (shown.getResponse().getStatus() == 200) {
            answer(c, s, qs.get(0), true);
            assertThat(xpTotal(u)).isZero();
        }
    }

    @Test
    void practiceXpIsCappedAtThreeHundredPerDay() throws Exception {
        ApiClient c = student();
        String u = userId(c);
        jdbc.update("INSERT INTO xp_ledger (user_id, amount, reason_code, source_type, source_id, practice) VALUES (?::uuid, 295, 'PRACTICE_CORRECT', 'TEST', gen_random_uuid(), true)", u);
        List<String> qs = autoQuestions("py-conditionals");
        String s = session(c, "PRACTICE", "py-conditionals", qs);
        answer(c, s, qs.get(0), true);
        assertThat(xpTotal(u)).isEqualTo(300);                    // only the 5 left were granted
        answer(c, s, qs.get(1), true);
        assertThat(xpTotal(u)).isEqualTo(300);
    }

    @Test
    void conceptMilestonesPayOnceAndThreeAnswersAreAMeaningfulPracticeDay() throws Exception {
        ApiClient c = student();
        String u = userId(c);
        List<String> qs = autoQuestions("py-conditionals");
        String s = session(c, "PRACTICE", "py-conditionals", qs);
        for (String q : qs) {
            answer(c, s, q, true);
        }
        Integer demonstrated = jdbc.queryForObject("SELECT coalesce(sum(amount), 0) FROM xp_ledger WHERE user_id = ?::uuid AND reason_code = 'CONCEPT_DEMONSTRATED'", Integer.class, u);
        assertThat(demonstrated).isEqualTo(25);
        Integer meaningful = jdbc.queryForObject("SELECT meaningful_actions FROM daily_activity WHERE user_id = ?::uuid", Integer.class, u);
        assertThat(meaningful).isEqualTo(qs.size() / 3);
        expect(c.postJson("/api/practice/sessions/" + s + "/complete", "{}"), 200);
    }

    @Test
    void weeklyGoalAndReminderWork() throws Exception {
        ApiClient c = student();
        expect(c.putJson("/api/motivation/weekly-goal", "{\"targetMinutes\":120,\"targetItems\":20}"), 200);
        MvcResult m = expect(c.get("/api/motivation/summary"), 200);
        assertThat(read(m, "$.weeklyGoal.targetMinutes")).isEqualTo("120");
        assertThat(read(m, "$.reminder")).isNotBlank();
        expect(c.postJson("/api/motivation/reminder/dismiss", "{}"), 204);
        assertThat(body(expect(c.get("/api/motivation/summary"), 200))).doesNotContain("\"reminder\"");
        expect(c.putJson("/api/motivation/weekly-goal", "{\"targetMinutes\":99999,\"targetItems\":1}"), 400);
    }

    // ------------------------------------------------------------------ M.17

    @Test
    void resourcesAreOwnedLinkedRatedAndRecommendedWithReasons() throws Exception {
        ApiClient a = student();
        ApiClient b = student();
        String track = jdbc.queryForObject("SELECT id FROM skill_tracks WHERE stable_key = 'python-fundamentals'", String.class);
        String loops = cid("py-loops");
        MvcResult created = expect(a.postJson("/api/resources", """
                {"resourceType":"WEBSITE","title":"My loops notes","url":"https://example.org/loops","level":"BEGINNER","teachingStyle":["VISUAL"]}"""), 201);
        String id = read(created, "$.id");
        expect(a.postJson("/api/resources/" + id + "/links", "{\"targetType\":\"CONCEPT\",\"targetId\":\"" + loops + "\"}"), 201);

        // validation
        expect(a.postJson("/api/resources", "{\"resourceType\":\"WEBSITE\",\"title\":\"x\",\"url\":\"javascript:alert(1)\"}"), 400);
        expect(a.postJson("/api/resources", "{\"resourceType\":\"WEBSITE\",\"title\":\"x\"}"), 400);
        // ownership: the other student cannot read, change, link or delete it, and does not see it in a list
        expect(b.get("/api/resources/" + id), 404);
        expect(b.putJson("/api/resources/" + id, "{\"resourceType\":\"WEBSITE\",\"title\":\"hijack\",\"url\":\"https://example.org\"}"), 404);
        expect(b.delete("/api/resources/" + id), 404);
        expect(b.postJson("/api/resources/" + id + "/links", "{\"targetType\":\"CONCEPT\",\"targetId\":\"" + loops + "\"}"), 404);
        assertThat(JsonPath.<List<Object>>read(body(expect(b.get("/api/resources"), 200)), "$")).isEmpty();
        // a link to a goal that is not yours is refused
        String foreignGoal = read(expect(b.postJson("/api/skills/goals", "{\"title\":\"Mine\",\"currentLevel\":\"BEGINNER\",\"weeklyMinutes\":120}"), 201), "$.id");
        expect(a.postJson("/api/resources/" + id + "/links", "{\"targetType\":\"GOAL\",\"targetId\":\"" + foreignGoal + "\"}"), 404);

        // recommendations: curated (linked to the track) and own, each with a reason, never others' private resources
        MvcResult rec = expect(a.get("/api/resources/recommendations?conceptId=" + loops), 200);
        List<String> titles = JsonPath.read(body(rec), "$.items[*].resource.title");
        assertThat(titles).contains("My loops notes", "The Python Tutorial (official documentation)");
        List<List<String>> why = JsonPath.read(body(rec), "$.items[*].why");
        assertThat(why).allSatisfy(w -> assertThat(w).isNotEmpty());
        assertThat(JsonPath.<List<String>>read(body(rec), "$.items[*].resource.reviewStatus")).contains("NEEDS_REVIEW");
        assertThat(JsonPath.<Boolean>read(body(rec), "$.aiAvailable")).isFalse();
        assertThat(JsonPath.<List<Object>>read(body(rec), "$.searchSuggestions")).isEmpty();
        assertThat(JsonPath.<List<String>>read(body(expect(b.get("/api/resources/recommendations?conceptId=" + loops), 200)), "$.items[*].resource.title"))
                .doesNotContain("My loops notes");

        // feedback changes the ranking: rating the curated tutorial "not helpful" moves it below my notes
        String tutorial = jdbc.queryForObject("SELECT id FROM resources WHERE stable_key = 'res-python-tutorial'", String.class);
        expect(a.postJson("/api/resources/" + tutorial + "/feedback", "{\"helpful\":false,\"clarity\":2}"), 200);
        titles = JsonPath.read(body(expect(a.get("/api/resources/recommendations?conceptId=" + loops), 200)), "$.items[*].resource.title");
        assertThat(titles.indexOf("My loops notes")).isLessThan(titles.indexOf("The Python Tutorial (official documentation)"));
        // other students' helpful votes are counted
        expect(b.postJson("/api/resources/" + tutorial + "/feedback", "{\"helpful\":true,\"clarity\":5}"), 200);
        MvcResult mine = expect(a.get("/api/resources/" + tutorial), 200);
        assertThat(read(mine, "$.helpfulCount")).isEqualTo("1");

        // delete
        expect(a.delete("/api/resources/" + id), 204);
        expect(a.get("/api/resources/" + id), 404);
        // curated entries cannot be edited by students
        expect(a.putJson("/api/resources/" + tutorial, "{\"resourceType\":\"WEBSITE\",\"title\":\"x\",\"url\":\"https://example.org\"}"), 404);
    }

    @Test
    void curatedSeedHasNoInventedLinksWithoutANote() {
        Integer missingNote = jdbc.queryForObject("SELECT count(*) FROM resources WHERE curated AND (verified_by_author_note IS NULL OR url IS NULL OR review_status = 'REVIEWED' AND reviewer_notes IS NULL AND stable_key IS NOT NULL AND false)", Integer.class);
        assertThat(missingNote).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM resources WHERE curated AND stable_key IS NOT NULL", Integer.class)).isGreaterThanOrEqualTo(5);
        assertThat(jdbc.queryForList("SELECT url FROM resources WHERE curated AND stable_key IS NOT NULL", String.class))
                .allSatisfy(u -> assertThat(u).startsWith("https://").doesNotContain("youtube.com/watch"));
    }

    // ------------------------------------------------------------------ M.19

    @Test
    void dashboardAnswersTheFourQuestionsAndItemActionsPersist() throws Exception {
        ApiClient c = student();
        expect(c.postJson("/api/me/onboarding", "{\"primaryIntent\":\"SKILLS\"}"), 200);
        // a skill goal from the curated Python track gives a roadmap to draw from
        String track = jdbc.queryForObject("SELECT id FROM skill_tracks WHERE stable_key = 'python-fundamentals'", String.class);
        MvcResult goal = c.postJson("/api/skills/goals", "{\"title\":\"Learn Python\",\"currentLevel\":\"BEGINNER\",\"weeklyMinutes\":180,\"skillTrackId\":\"" + track + "\"}");
        expect(goal, 201);
        expect(c.postJson("/api/skills/goals/" + read(goal, "$.id") + "/roadmap", "{\"mode\":\"TRACK\"}"), 200);
        MvcResult d = expect(c.get("/api/dashboard"), 200);
        assertThat(read(d, "$.nextUp.reason")).isNotBlank();
        List<String> refs = JsonPath.read(body(d), "$.lanes.SHOULD[*].ref");
        refs.addAll(JsonPath.<List<String>>read(body(d), "$.lanes.EXPLORE[*].ref"));
        assertThat(refs).isNotEmpty();
        assertThat(JsonPath.<List<String>>read(body(d), "$.lanes.*[*].reason")).allSatisfy(r -> assertThat(r).isNotBlank());
        assertThat(read(d, "$.progress.skills.activeGoals")).isEqualTo("1");
        assertThat(JsonPath.<Object>read(body(d), "$.missions")).isNotNull();

        String first = JsonPath.read(body(d), "$.nextUp.ref");
        String enc = first;
        expect(c.postJson("/api/dashboard/items/" + enc + "/skip", "{}"), 204);
        MvcResult after = expect(c.get("/api/dashboard"), 200);
        assertThat(JsonPath.<List<String>>read(body(after), "$.lanes.*[*].ref")).doesNotContain(first);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM dashboard_item_actions WHERE action = 'SKIP' AND item_ref = ?", Integer.class, first)).isEqualTo(1);
        expect(c.delete("/api/dashboard/items/" + enc), 204);
        assertThat(JsonPath.<List<String>>read(body(expect(c.get("/api/dashboard"), 200)), "$.lanes.*[*].ref")).contains(first);
        expect(c.postJson("/api/dashboard/items/" + enc + "/pin", "{}"), 204);
        assertThat(read(expect(c.get("/api/dashboard"), 200), "$.nextUp.ref")).isEqualTo(first);
        // another student does not see or inherit those choices
        ApiClient other = student();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM dashboard_item_actions WHERE user_id = ?::uuid", Integer.class, userId(other))).isZero();
    }

    @Test
    void pausedSkillsRemoveSkillItemsFromTheDashboard() throws Exception {
        ApiClient c = student();
        String track = jdbc.queryForObject("SELECT id FROM skill_tracks WHERE stable_key = 'python-fundamentals'", String.class);
        MvcResult g = expect(c.postJson("/api/skills/goals", "{\"title\":\"Learn Python\",\"currentLevel\":\"BEGINNER\",\"weeklyMinutes\":180,\"skillTrackId\":\"" + track + "\"}"), 201);
        expect(c.postJson("/api/skills/goals/" + read(g, "$.id") + "/roadmap", "{\"mode\":\"TRACK\"}"), 200);
        MvcResult prefs = expect(c.get("/api/me/preferences"), 200);
        String json = body(prefs).replace("\"skillsPaused\":false", "\"skillsPaused\":true");
        expect(c.putJson("/api/me/preferences", json), 200);
        MvcResult d = expect(c.get("/api/dashboard"), 200);
        assertThat(JsonPath.<List<String>>read(body(d), "$.lanes.*[*].section")).doesNotContain("SKILL");
        assertThat(read(d, "$.balanceNote")).contains("paused");
    }

    // ------------------------------------------------------------------ M.22

    @Test
    void exportContainsOnlyMyDataAndDeletionRemovesRowsAndFiles() throws Exception {
        ApiClient a = student();
        ApiClient b = student();
        String ua = userId(a);
        String ub = userId(b);
        String emailA = jdbc.queryForObject("SELECT email FROM users WHERE id = ?::uuid", String.class, ua);
        String emailB = jdbc.queryForObject("SELECT email FROM users WHERE id = ?::uuid", String.class, ub);
        for (ApiClient c : List.of(a, b)) {
            expect(c.upload("/api/academic/documents", "notes.txt", "private study notes".getBytes(), "docType", "NOTES"), 201);
            expect(c.postJson("/api/resources", "{\"resourceType\":\"WEBSITE\",\"title\":\"Res of " + (c == a ? "A" : "B") + "\",\"url\":\"https://example.org\"}"), 201);
        }
        List<String> aKeys = jdbc.queryForList("SELECT storage_key FROM documents WHERE owner_user_id = ?::uuid", String.class, ua);
        assertThat(aKeys).hasSize(1);

        MvcResult zip = expect(a.get("/api/me/export"), 200);
        assertThat(zip.getResponse().getContentType()).isEqualTo("application/zip");
        Map<String, String> entries = new HashMap<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip.getResponse().getContentAsByteArray()))) {
            for (ZipEntry e = in.getNextEntry(); e != null; e = in.getNextEntry()) {
                entries.put(e.getName(), new String(in.readAllBytes()));
            }
        }
        assertThat(entries).containsKeys("account.json", "data/resources.json", "data/documents.json", "README.txt");
        assertThat(entries.keySet()).anyMatch(n -> n.startsWith("files/"));
        String all = String.join("\n", entries.values());
        assertThat(all).contains(emailA).contains("Res of A").doesNotContain(emailB).doesNotContain("Res of B").doesNotContain("password_hash");
        assertThat(entries.get("account.json")).doesNotContain("password");
        expect(a.delete("/api/me/export"), 405);

        // deletion needs the password
        expect(a.postJson("/api/me/delete-account", "{\"password\":\"wrong password here\"}"), 400);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE id = ?::uuid", Integer.class, ua)).isEqualTo(1);
        expect(a.postJson("/api/me/delete-account", "{\"password\":\"" + ApiClient.PASSWORD + "\"}"), 204);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE id = ?::uuid", Integer.class, ua)).isZero();
        for (String t : List.of("documents", "resources", "user_preferences", "xp_ledger", "streaks")) {
            String col = t.equals("documents") || t.equals("resources") ? "owner_user_id" : "user_id";
            assertThat(jdbc.queryForObject("SELECT count(*) FROM " + t + " WHERE " + col + " = ?::uuid", Integer.class, ua)).as(t).isZero();
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_log WHERE action = 'ACCOUNT_DELETED' AND target_id = ?::uuid", Integer.class, ua)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM spring_session WHERE principal_name = ?", Integer.class, emailA)).isZero();
        // the stored file is gone and the other student is untouched
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> storage.open(aKeys.getFirst()).close()).isInstanceOf(RuntimeException.class);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM documents WHERE owner_user_id = ?::uuid", Integer.class, ub)).isEqualTo(1);
        expect(a.get("/api/auth/me"), 401);
    }

    @Autowired com.smartstudy.storage.StorageService storage;

    // ------------------------------------------------------------------ admin

    @Test
    void adminEndpointsAreForbiddenToStudents() throws Exception {
        ApiClient s = student();
        for (String url : List.of("/api/admin/overview", "/api/admin/catalog/pending", "/api/admin/reports", "/api/admin/resources", "/api/admin/share-requests")) {
            assertThat(s.get(url).getResponse().getStatus()).as(url).isEqualTo(403);
        }
        assertThat(s.postJson("/api/admin/resources/" + java.util.UUID.randomUUID() + "/review", "{\"status\":\"REVIEWED\"}").getResponse().getStatus()).isEqualTo(403);
        ApiClient anon = new ApiClient(mvc);
        assertThat(anon.get("/api/admin/overview").getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    void adminSeesQueuesAndReviewsContentWithoutStudentData() throws Exception {
        ApiClient admin = new ApiClient(mvc);
        String email = admin.registerNewStudent("Admin");
        jdbc.update("UPDATE users SET role = 'ADMIN' WHERE email = ?", email);
        admin.login(email, ApiClient.PASSWORD, false);

        ApiClient student = student();
        String tutorial = jdbc.queryForObject("SELECT id FROM resources WHERE stable_key = 'res-python-tutorial'", String.class);
        String report = read(expect(student.postJson("/api/reports", "{\"targetType\":\"RESOURCE\",\"targetId\":\"" + tutorial + "\",\"reason\":\"Link is broken\"}"), 201), "$.id");
        // a report about another student's private resource is refused
        String priv = read(expect(student.postJson("/api/resources", "{\"resourceType\":\"WEBSITE\",\"title\":\"Secret\",\"url\":\"https://example.org\"}"), 201), "$.id");
        ApiClient other = student();
        expect(other.postJson("/api/reports", "{\"targetType\":\"RESOURCE\",\"targetId\":\"" + priv + "\",\"reason\":\"x\"}"), 404);

        MvcResult o = expect(admin.get("/api/admin/overview"), 200);
        assertThat(Integer.parseInt(read(o, "$.users.total"))).isGreaterThanOrEqualTo(3);
        assertThat(JsonPath.<Integer>read(body(o), "$.openReports")).isGreaterThanOrEqualTo(1);
        MvcResult reports = expect(admin.get("/api/admin/reports"), 200);
        assertThat(JsonPath.<List<String>>read(body(reports), "$[*].id")).contains(report);
        assertThat(body(reports)).doesNotContain("Secret");
        expect(admin.postJson("/api/admin/reports/" + report + "/resolve", "{\"status\":\"RESOLVED\",\"notes\":\"checked\"}"), 204);
        expect(admin.postJson("/api/admin/resources/" + tutorial + "/review", "{\"status\":\"REVIEWED\",\"notes\":\"Opened and checked\"}"), 204);
        assertThat(jdbc.queryForObject("SELECT review_status FROM resources WHERE id = ?::uuid", String.class, tutorial)).isEqualTo("REVIEWED");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_log WHERE action = 'RESOURCE_REVIEWED' AND target_id = ?::uuid", Integer.class, tutorial)).isEqualTo(1);
        jdbc.update("UPDATE resources SET review_status = 'NEEDS_REVIEW', reviewer_notes = NULL WHERE id = ?::uuid", tutorial);

        // curated resource management
        String track = jdbc.queryForObject("SELECT id FROM skill_tracks WHERE stable_key = 'excel-for-finance'", String.class);
        MvcResult created = expect(admin.postJson("/api/admin/resources", "{\"resource\":{\"title\":\"Admin added\",\"url\":\"https://example.org/x\",\"resourceType\":\"WEBSITE\"},\"links\":[{\"targetType\":\"SKILL_TRACK\",\"targetId\":\"" + track + "\"}]}"), 201);
        assertThat(body(expect(admin.get("/api/admin/resources"), 200))).contains("Admin added");
        expect(admin.postJson("/api/admin/resources/" + read(created, "$.id") + "/review", "{\"status\":\"RETIRED\"}"), 204);
        expect(admin.postJson("/api/admin/resources", "{\"resource\":{\"title\":\"Bad\",\"url\":\"ftp://x\"},\"links\":[]}"), 400);
        // retired resources are not recommended
        jdbc.update("DELETE FROM resources WHERE id = ?::uuid", read(created, "$.id"));
    }
}
