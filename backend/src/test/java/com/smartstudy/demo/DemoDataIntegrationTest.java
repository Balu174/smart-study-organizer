package com.smartstudy.demo;

import static com.smartstudy.support.TestData.body;
import static com.smartstudy.support.TestData.expect;
import static com.smartstudy.support.TestData.read;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.smartstudy.support.ApiClient;
import com.smartstudy.support.IntegrationTestBase;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** The demo profile: clearly labelled SAMPLE data, a demo student, and an exam 20 days after the first sign-in. */
@TestPropertySource(properties = {"app.demo-data=true", "app.demo-password=calm orange river 42"})
class DemoDataIntegrationTest extends IntegrationTestBase {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    DemoDataLoader loader;

    @Test
    void demoStudentSeesSampleDataAndAnExamTwentyDaysAfterFirstLogin() throws Exception {
        ApiClient c = new ApiClient(mvc);
        expect(c.login(DemoDataLoader.DEMO_EMAIL, "calm orange river 42", false), 200);

        MvcResult subjects = expect(c.get("/api/academic/subjects"), 200);
        List<String> names = JsonPath.read(body(subjects), "$[*].name");
        assertThat(names).contains("Financial Accounting I", "Principles of Management");

        MvcResult exams = expect(c.get("/api/academic/exams"), 200);
        assertThat(read(exams, "$[0].name")).isEqualTo("Internal test 1 (SAMPLE)");
        assertThat(read(exams, "$[0].sample")).isEqualTo("true");
        assertThat(read(exams, "$[0].examDate")).isEqualTo(LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(20).toString());

        MvcResult cal = expect(c.get("/api/academic/calendar?from=" + LocalDate.now().minusDays(30) + "&to=" + LocalDate.now().plusDays(60)), 200);
        List<String> sources = JsonPath.read(body(cal), "$[*].source");
        assertThat(sources).isNotEmpty().allMatch("SAMPLE DATA — not a real curriculum"::equals);

        MvcResult qs = expect(c.get("/api/questions?size=50"), 200);
        List<String> labels = JsonPath.read(body(qs), "$.items[?(@.sample==true)].originLabel");
        assertThat(labels).hasSize(10).allMatch(l -> l.startsWith("SAMPLE"));

        // a second sign-in does not move or duplicate the exam
        expect(c.login(DemoDataLoader.DEMO_EMAIL, "calm orange river 42", false), 200);
        assertThat((List<?>) JsonPath.read(body(expect(c.get("/api/academic/exams"), 200)), "$")).hasSize(1);
    }

    @Test
    void loadingAgainDoesNotDuplicateAnything() throws Exception {
        Long before = jdbc.queryForObject("SELECT count(*) FROM concepts WHERE stable_key LIKE 'demo-%'", Long.class);
        loader.run(new DefaultApplicationArguments());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM concepts WHERE stable_key LIKE 'demo-%'", Long.class)).isEqualTo(before);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM institutions WHERE is_sample AND name = 'Demo University'", Long.class))
                .isEqualTo(1L);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM questions WHERE stable_key LIKE 'demo-q%'", Long.class)).isEqualTo(10L);
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM marks_components m JOIN users u ON u.id = m.user_id WHERE u.email = 'demo@smartstudy.local'""",
                Long.class)).isEqualTo(8L);
        assertThat(DemoDataLoader.academicYear(LocalDate.of(2026, 12, 6))).isEqualTo("2026-27");
        assertThat(DemoDataLoader.academicYear(LocalDate.of(2027, 3, 1))).isEqualTo("2026-27");
    }
}
