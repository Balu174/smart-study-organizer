package com.smartstudy.document;

import static com.smartstudy.support.TestData.expect;
import static com.smartstudy.support.TestData.read;
import static com.smartstudy.support.TestData.studentWithProfile;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import com.smartstudy.academic.CalendarRepository;
import com.smartstudy.support.IntegrationTestBase;
import com.smartstudy.support.TestData.Student;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** A failure half-way through confirming must leave no partial records behind. */
class ConfirmRollbackIntegrationTest extends IntegrationTestBase {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @MockitoSpyBean
    CalendarRepository calendar;

    @Test
    void forcedFailureRollsBackEverything() throws Exception {
        Student s = studentWithProfile(mvc, true);
        String doc = DocumentIntegrationTest.upload(s.client(), "syllabus.txt",
                DocumentIntegrationTest.SYLLABUS_TEXT.getBytes(StandardCharsets.UTF_8), "SYLLABUS");
        MvcResult ex = DocumentIntegrationTest.extractAndWait(s.client(), doc);
        String draft = DocumentIntegrationTest.DRAFT.formatted(java.time.LocalDate.now().plusDays(20));
        MvcResult saved = expect(s.client().putJson("/api/academic/documents/" + doc + "/extraction", draft,
                Integer.parseInt(read(ex, "$.version"))), 200);

        // Subjects, units and topics are written first; then writing the calendar event fails.
        doThrow(new IllegalStateException("simulated failure")).when(calendar)
                .insertEvent(any(), any(), any(), any(), org.mockito.ArgumentMatchers.anyBoolean());
        expect(s.client().withHeaderPost("/api/academic/documents/" + doc + "/extraction/confirm",
                Integer.parseInt(read(saved, "$.version"))), 500);

        String userId = jdbc.queryForObject("SELECT id::text FROM users WHERE email = ?", String.class, s.email());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM subjects s JOIN curricula c ON c.id = s.curriculum_id "
                + "WHERE c.owner_user_id = ?::uuid", Integer.class, userId)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM curricula WHERE owner_user_id = ?::uuid", Integer.class, userId)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM exams WHERE user_id = ?::uuid", Integer.class, userId)).isZero();
        assertThat(read(expect(s.client().get("/api/academic/documents/" + doc + "/extraction"), 200), "$.status"))
                .isEqualTo("AWAITING_CONFIRMATION");
    }
}
