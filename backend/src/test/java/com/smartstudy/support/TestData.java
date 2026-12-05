package com.smartstudy.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Shared helpers for API tests: JSON reading, status checks and a student with an academic profile. */
public final class TestData {
    private TestData() {}

    public record Student(ApiClient client, String email, String universityId, String programmeId, String regulationId) {}

    public static String body(MvcResult r) throws Exception {
        return r.getResponse().getContentAsString();
    }

    public static String read(MvcResult r, String path) throws Exception {
        Object v = JsonPath.read(body(r), path);
        return v == null ? null : v.toString();
    }

    public static MvcResult expect(MvcResult r, int status) throws Exception {
        assertThat(r.getResponse().getStatus()).as(body(r)).isEqualTo(status);
        return r;
    }

    /** A new student who adds a test-only university, programme (B.Com, 6 semesters) and regulation R2023, semester 1, 2026-27. */
    public static Student studentWithProfile(MockMvc mvc, boolean withRegulation) throws Exception {
        ApiClient c = new ApiClient(mvc);
        String email = c.registerNewStudent("Student");
        String uni = read(expect(c.postJson("/api/catalog/institutions", """
                {"name":"Test University %s","type":"UNIVERSITY","city":"Testville"}""".formatted(UUID.randomUUID())), 201), "$.id");
        String prog = read(expect(c.postJson("/api/catalog/programmes", """
                {"institutionId":"%s","name":"B.Com","level":"UG","durationSemesters":6}""".formatted(uni)), 201), "$.id");
        String reg = read(expect(c.postJson("/api/catalog/regulations", """
                {"programmeId":"%s","code":"R2023","effectiveFromAcademicYear":"2023-24"}""".formatted(prog)), 201), "$.id");
        expect(c.putJson("/api/academic/profile", """
                {"institutionId":"%s","programmeId":"%s","regulationId":%s,"currentYear":1,"currentSemester":1,"academicYear":"2026-27"}"""
                .formatted(uni, prog, withRegulation ? "\"" + reg + "\"" : "null")), 200);
        return new Student(c, email, uni, prog, reg);
    }

    /** Saves a profile with the same key as {@code other} (same university, programme, regulation, semester, year). */
    public static Student sameCurriculumAs(MockMvc mvc, Student other) throws Exception {
        ApiClient c = new ApiClient(mvc);
        String email = c.registerNewStudent("Classmate");
        expect(c.putJson("/api/academic/profile", """
                {"institutionId":"%s","programmeId":"%s","regulationId":"%s","currentYear":1,"currentSemester":1,"academicYear":"2026-27"}"""
                .formatted(other.universityId(), other.programmeId(), other.regulationId())), 200);
        return new Student(c, email, other.universityId(), other.programmeId(), other.regulationId());
    }
}
