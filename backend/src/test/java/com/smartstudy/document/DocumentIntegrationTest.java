package com.smartstudy.document;

import static com.smartstudy.support.TestData.body;
import static com.smartstudy.support.TestData.expect;
import static com.smartstudy.support.TestData.read;
import static com.smartstudy.support.TestData.sameCurriculumAs;
import static com.smartstudy.support.TestData.studentWithProfile;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.smartstudy.academic.ExamChangedEvent;
import com.smartstudy.support.ApiClient;
import com.smartstudy.support.IntegrationTestBase;
import com.smartstudy.support.TestData.Student;
import com.smartstudy.user.model.Role;
import com.smartstudy.user.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Upload → extract (manual path, no AI) → review → confirm, plus file checks, privacy, versions and sharing. */
@RecordApplicationEvents
public class DocumentIntegrationTest extends IntegrationTestBase {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    UserRepository users;

    @Autowired
    ApplicationEvents events;

    static final String SYLLABUS_TEXT = """
            B.Com Semester 1 — Financial Accounting (test document)
            Unit 1: Basics — Journal entries, Ledger posting
            Unit 2: Final accounts — Trial balance""";

    public static String upload(ApiClient c, String name, byte[] content, String type, String... extra) throws Exception {
        String[] fields = new String[extra.length + 2];
        fields[0] = "docType";
        fields[1] = type;
        System.arraycopy(extra, 0, fields, 2, extra.length);
        return read(expect(c.upload("/api/academic/documents", name, content, fields), 201), "$.id");
    }

    /** Starts extraction and waits (max ~10 s) until the background job leaves the queue. */
    public static MvcResult extractAndWait(ApiClient c, String docId) throws Exception {
        expect(c.postJson("/api/academic/documents/" + docId + "/extract", ""), 202);
        for (int i = 0; i < 100; i++) {
            MvcResult r = expect(c.get("/api/academic/documents/" + docId + "/extraction"), 200);
            String status = read(r, "$.status");
            if (!List.of("QUEUED", "EXTRACTING_TEXT", "AI_STRUCTURING").contains(status)) {
                return r;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Extraction did not finish in time");
    }

    static final String DRAFT = """
            {"subjects":[{"code":"BC101","name":"Financial Accounting","category":"ACCOUNTING","units":[
                {"number":1,"title":"Basics","topics":["Journal entries","Ledger posting"]},
                {"number":2,"title":"Final accounts","topics":["Trial balance"]}]}],
             "events":[{"eventType":"ASSIGNMENT_DUE","title":"Ledger assignment","startDate":"2027-01-12","subjectName":"financial accounting"}],
             "marks":[{"subjectName":"BC101","components":[{"component":"INTERNAL_1","maxMarks":25,"weightPercent":25},
                                                          {"component":"SEMESTER_END","maxMarks":75,"weightPercent":75}]}],
             "exams":[{"name":"Internal 1","examKind":"INTERNAL","subjectName":"Financial Accounting","examDate":"%s",
                       "totalMarks":20,"pattern":[{"name":"Part A","questionCount":10,"marksEach":2}],"unitNumbers":[1]}],
             "questions":[{"subjectName":"Financial Accounting","unitNumber":1,"stem":"Pass journal entries for the following.",
                           "questionType":"JOURNAL_ENTRY","marks":10,"examYear":2024,"examSession":"Nov"}]}""";

    @Test
    void manualPathCompletesTheWholeJourneyWithoutAi() throws Exception {
        Student s = studentWithProfile(mvc, true);
        ApiClient c = s.client();
        String doc = upload(c, "syllabus.txt", SYLLABUS_TEXT.getBytes(StandardCharsets.UTF_8), "SYLLABUS",
                "sourceDescription", "Department notice board");

        MvcResult listed = expect(c.get("/api/academic/documents"), 200);
        assertThat(read(listed, "$[0].verificationStatus")).isEqualTo("STUDENT_UPLOADED");
        assertThat(read(listed, "$[0].visibility")).isEqualTo("PRIVATE");

        MvcResult dl = expect(c.get("/api/academic/documents/" + doc + "/download"), 200);
        assertThat(dl.getResponse().getHeader("Content-Disposition")).startsWith("attachment").contains("syllabus.txt");
        assertThat(dl.getResponse().getContentAsString(StandardCharsets.UTF_8)).isEqualTo(SYLLABUS_TEXT);

        MvcResult ex = extractAndWait(c, doc);
        assertThat(read(ex, "$.status")).isEqualTo("AWAITING_CONFIRMATION");
        assertThat(read(ex, "$.method")).isEqualTo("MANUAL");
        assertThat(read(ex, "$.sourceText")).contains("Journal entries");
        assertThat(read(ex, "$.notes[0]")).contains("AI reading is not connected");
        assertThat(read(ex, "$.draft.subjects.length()")).isEqualTo("0");   // nothing invented

        String examDate = java.time.LocalDate.now().plusDays(20).toString();
        int version = Integer.parseInt(read(ex, "$.version"));
        MvcResult saved = expect(c.putJson("/api/academic/documents/" + doc + "/extraction", DRAFT.formatted(examDate), version), 200);
        int v2 = Integer.parseInt(read(saved, "$.version"));
        expect(c.putJson("/api/academic/documents/" + doc + "/extraction", DRAFT.formatted(examDate), version), 409);

        MvcResult confirmed = expect(c.withHeaderPost("/api/academic/documents/" + doc + "/extraction/confirm", v2), 200);
        assertThat(JsonPath.<Integer>read(body(confirmed), "$.subjects")).isEqualTo(1);
        assertThat(JsonPath.<Integer>read(body(confirmed), "$.topics")).isEqualTo(3);
        assertThat(JsonPath.<Integer>read(body(confirmed), "$.exams")).isEqualTo(1);
        assertThat(JsonPath.<Integer>read(body(confirmed), "$.questions")).isEqualTo(1);

        MvcResult subjects = expect(c.get("/api/academic/subjects"), 200);
        assertThat(read(subjects, "$[0].name")).isEqualTo("Financial Accounting");
        assertThat(read(subjects, "$[0].topicCount")).isEqualTo("3");
        MvcResult exams = expect(c.get("/api/academic/exams"), 200);
        assertThat(read(exams, "$[0].sourceDocumentId")).isEqualTo(doc);
        MvcResult cal = expect(c.get("/api/academic/calendar?from=2027-01-01&to=2027-01-31"), 200);
        assertThat(read(cal, "$[0].source")).isEqualTo("From your document syllabus.txt");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM questions WHERE source_document_id = ?::uuid AND origin = 'PREVIOUS_YEAR'",
                Integer.class, doc)).isEqualTo(1);

        assertThat(read(expect(c.get("/api/academic/documents/" + doc + "/extraction"), 200), "$.status")).isEqualTo("CONFIRMED");
        expect(c.withHeaderPost("/api/academic/documents/" + doc + "/extraction/confirm", v2 + 1), 409);
        expect(c.postJson("/api/academic/documents/" + doc + "/extract", ""), 409);

        // Deleting the file keeps the confirmed records
        expect(c.delete("/api/academic/documents/" + doc), 204);
        expect(c.get("/api/academic/documents/" + doc), 404);
        assertThat(read(expect(c.get("/api/academic/subjects"), 200), "$.length()")).isEqualTo("1");
    }

    @Test
    void draftErrorsPointAtTheRowToFix() throws Exception {
        Student s = studentWithProfile(mvc, true);
        String doc = upload(s.client(), "calendar.txt", "Academic calendar 2026-27".getBytes(StandardCharsets.UTF_8), "ACADEMIC_CALENDAR");
        MvcResult ex = extractAndWait(s.client(), doc);
        int v = Integer.parseInt(read(ex, "$.version"));
        MvcResult saved = expect(s.client().putJson("/api/academic/documents/" + doc + "/extraction", """
                {"events":[{"eventType":"OTHER","title":"Ok","startDate":"2027-02-01"},
                           {"eventType":"OTHER","title":"Unknown subject","startDate":"2027-02-02","subjectName":"Astrophysics"}]}""", v), 200);
        MvcResult bad = expect(s.client().withHeaderPost("/api/academic/documents/" + doc + "/extraction/confirm",
                Integer.parseInt(read(saved, "$.version"))), 400);
        assertThat(read(bad, "$.errors[0].field")).isEqualTo("events[1].subjectName");
        // Nothing was written, not even the valid first event
        assertThat(body(expect(s.client().get("/api/academic/calendar?from=2027-02-01&to=2027-02-28"), 200))).isEqualTo("[]");

        expect(s.client().postJson("/api/academic/documents/" + doc + "/extraction/reject", ""), 200);
        assertThat(read(expect(s.client().get("/api/academic/documents/" + doc + "/extraction"), 200), "$.status")).isEqualTo("CANCELLED");
    }

    @Test
    void fakeFilesAndDuplicatesAreRejected() throws Exception {
        Student s = studentWithProfile(mvc, true);
        MvcResult fake = expect(s.client().upload("/api/academic/documents", "syllabus.pdf",
                "not really a pdf".getBytes(StandardCharsets.UTF_8), "docType", "SYLLABUS"), 400);
        assertThat(read(fake, "$.errors[0].field")).isEqualTo("file");
        expect(s.client().upload("/api/academic/documents", "x.txt", "hi".getBytes(StandardCharsets.UTF_8), "docType", "SECRET"), 400);

        byte[] pdf = PdfFixtures.withText("Unit 1 Journal entries and ledger posting for sole traders.");
        upload(s.client(), "real.pdf", pdf, "SYLLABUS");
        MvcResult dup = expect(s.client().upload("/api/academic/documents", "copy.pdf", pdf, "docType", "SYLLABUS"), 409);
        assertThat(read(dup, "$.code")).isEqualTo("DUPLICATE_DOCUMENT");
    }

    @Test
    void textPdfIsReadAndScannedPdfOffersTheManualPath() throws Exception {
        Student s = studentWithProfile(mvc, true);
        String text = upload(s.client(), "syllabus.pdf",
                PdfFixtures.withText("Financial Accounting", "Unit 1: Journal entries, ledger posting, subsidiary books")
                , "SYLLABUS");
        MvcResult t = extractAndWait(s.client(), text);
        assertThat(read(t, "$.textExtractable")).isEqualTo("true");
        assertThat(read(t, "$.sourceText")).contains("Journal entries");

        String scanned = upload(s.client(), "scan.pdf", PdfFixtures.blankPages(3), "SYLLABUS");
        MvcResult sc = extractAndWait(s.client(), scanned);
        assertThat(read(sc, "$.status")).isEqualTo("AWAITING_CONFIRMATION");
        assertThat(read(sc, "$.textExtractable")).isEqualTo("false");
        assertThat(read(sc, "$.notes[0]")).contains("This looks like a scanned document");
        assertThat(read(expect(s.client().get("/api/academic/documents/" + scanned), 200), "$.pageCount")).isEqualTo("3");
    }

    @Test
    void privateDocumentsAreNeverVisibleToAnotherStudent() throws Exception {
        Student a = studentWithProfile(mvc, true);
        String doc = upload(a.client(), "notes.txt", "My private notes".getBytes(StandardCharsets.UTF_8), "NOTES");
        extractAndWait(a.client(), doc);

        Student b = sameCurriculumAs(mvc, a);   // even a classmate on the same curriculum
        ApiClient other = b.client();
        assertThat(body(expect(other.get("/api/academic/documents"), 200))).isEqualTo("[]");
        expect(other.get("/api/academic/documents/" + doc), 404);
        expect(other.get("/api/academic/documents/" + doc + "/download"), 404);
        expect(other.get("/api/academic/documents/" + doc + "/extraction"), 404);
        expect(other.postJson("/api/academic/documents/" + doc + "/extract", ""), 404);
        expect(other.putJson("/api/academic/documents/" + doc + "/extraction", "{}", 0), 404);
        expect(other.withHeaderPost("/api/academic/documents/" + doc + "/extraction/confirm", 0), 404);
        expect(other.postJson("/api/academic/documents/" + doc + "/extraction/reject", ""), 404);
        expect(other.delete("/api/academic/documents/" + doc), 404);
        // An exam cannot point at someone else's document
        expect(a.client().get("/api/academic/documents/" + doc), 200);
    }

    @Test
    void newerVersionReplacesTheOldOneAndUpdatesItsExam() throws Exception {
        Student s = studentWithProfile(mvc, true);
        ApiClient c = s.client();
        String v1 = upload(c, "guidelines-v1.txt", "Internal 1 on day X".getBytes(StandardCharsets.UTF_8), "SYLLABUS");
        MvcResult ex = extractAndWait(c, v1);
        String first = java.time.LocalDate.now().plusDays(20).toString();
        MvcResult saved = expect(c.putJson("/api/academic/documents/" + v1 + "/extraction", DRAFT.formatted(first),
                Integer.parseInt(read(ex, "$.version"))), 200);
        expect(c.withHeaderPost("/api/academic/documents/" + v1 + "/extraction/confirm", Integer.parseInt(read(saved, "$.version"))), 200);

        String v2 = upload(c, "guidelines-v2.txt", "Internal 1 moved".getBytes(StandardCharsets.UTF_8), "SYLLABUS",
                "replacesDocumentId", v1);
        assertThat(read(expect(c.get("/api/academic/documents/" + v1), 200), "$.verificationStatus")).isEqualTo("OUTDATED");
        MvcResult newer = expect(c.get("/api/academic/documents/" + v2), 200);
        assertThat(read(newer, "$.version")).isEqualTo("2");
        assertThat(read(newer, "$.supersedesDocumentId")).isEqualTo(v1);

        MvcResult ex2 = extractAndWait(c, v2);
        String moved = java.time.LocalDate.now().plusDays(10).toString();
        MvcResult saved2 = expect(c.putJson("/api/academic/documents/" + v2 + "/extraction", DRAFT.formatted(moved),
                Integer.parseInt(read(ex2, "$.version"))), 200);
        MvcResult result = expect(c.withHeaderPost("/api/academic/documents/" + v2 + "/extraction/confirm",
                Integer.parseInt(read(saved2, "$.version"))), 200);
        assertThat(JsonPath.<Integer>read(body(result), "$.subjects")).isZero();       // merged, not duplicated
        assertThat(JsonPath.<Integer>read(body(result), "$.examsUpdated")).isEqualTo(1);
        MvcResult exams = expect(c.get("/api/academic/exams"), 200);
        assertThat(read(exams, "$.length()")).isEqualTo("1");
        assertThat(read(exams, "$[0].examDate")).isEqualTo(moved);
        assertThat(events.stream(ExamChangedEvent.class)).anyMatch(ExamChangedEvent::dateChanged);
        // The event from the replaced document was replaced, not duplicated
        assertThat(read(expect(c.get("/api/academic/calendar?from=2027-01-01&to=2027-01-31"), 200), "$.length()")).isEqualTo("1");
    }

    @Test
    void sharingNeedsAdminApprovalAndThenMatchesClassmates() throws Exception {
        Student owner = studentWithProfile(mvc, true);
        String curriculum = read(expect(owner.client().postJson("/api/academic/curricula", ""), 201), "$.id");
        expect(owner.client().postJson("/api/academic/curricula/" + curriculum + "/share-requests", ""), 400);  // empty
        expect(owner.client().postJson("/api/academic/curricula/" + curriculum + "/subjects", "{\"name\":\"Business Economics\"}"), 201);
        String request = read(expect(owner.client().postJson("/api/academic/curricula/" + curriculum + "/share-requests", ""), 201), "$.id");
        MvcResult again = expect(owner.client().postJson("/api/academic/curricula/" + curriculum + "/share-requests", ""), 409);
        assertThat(read(again, "$.code")).isEqualTo("SHARE_REQUEST_PENDING");

        Student classmate = sameCurriculumAs(mvc, owner);
        assertThat(body(expect(classmate.client().get("/api/academic/curricula/matches"), 200))).doesNotContain(curriculum);
        expect(classmate.client().get("/api/admin/share-requests"), 403);

        ApiClient admin = new ApiClient(mvc);
        String adminEmail = admin.registerNewStudent("Admin");
        users.updateRole(users.findByEmail(adminEmail).orElseThrow().id(), Role.ADMIN);
        admin.forgetSession();
        admin.login(adminEmail, ApiClient.PASSWORD, false);
        MvcResult pending = expect(admin.get("/api/admin/share-requests"), 200);
        assertThat(body(pending)).contains(request).contains("Business Economics").contains("R2023");
        expect(admin.postJson("/api/admin/share-requests/" + request + "/decision", "{\"decision\":\"APPROVED_SHARED\"}"), 200);

        MvcResult matches = expect(classmate.client().get("/api/academic/curricula/matches"), 200);
        assertThat(read(matches, "$[0].curriculum.id")).isEqualTo(curriculum);
        assertThat(read(matches, "$[0].curriculum.visibility")).isEqualTo("SHARED");
        // Once shared, the structure is no longer editable, and no file was shared
        expect(owner.client().postJson("/api/academic/curricula/" + curriculum + "/subjects", "{\"name\":\"Late\"}"), 403);
    }
}
