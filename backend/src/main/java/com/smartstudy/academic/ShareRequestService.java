package com.smartstudy.academic;

import com.smartstudy.common.exception.ConflictException;
import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.exception.ValidationException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Opt-in sharing of structured syllabus data (subjects/units/topics — facts, never the uploaded file) with students
 * on the exact same curriculum. An admin approves it as SHARED or, after checking official sources, OFFICIAL_VERIFIED.
 */
@Service
public class ShareRequestService {

    public record ShareRequestDto(UUID id, UUID curriculumId, String status, String reviewNotes, Instant createdAt,
                                  Instant reviewedAt) {}

    /** What an admin needs to judge a request. */
    public record PendingShareRequest(UUID id, UUID curriculumId, String requestedByEmail, String institutionName,
                                      String programmeName, String regulationCode, int semesterNo, String academicYear,
                                      List<String> subjectNames, Instant createdAt) {}

    private final NamedParameterJdbcTemplate jdbc;
    private final CurriculumAccess access;
    private final CurriculumRepository curricula;

    public ShareRequestService(NamedParameterJdbcTemplate jdbc, CurriculumAccess access, CurriculumRepository curricula) {
        this.jdbc = jdbc;
        this.access = access;
        this.curricula = curricula;
    }

    @Transactional
    public ShareRequestDto request(UUID userId, UUID curriculumId) {
        access.editable(userId, curriculumId);   // own + private only
        if (curricula.subjectCount(curriculumId) == 0) {
            throw new ValidationException("Add at least one subject before sharing this syllabus.");
        }
        try {
            UUID id = jdbc.queryForObject("""
                    INSERT INTO curriculum_share_requests (curriculum_id, requested_by) VALUES (:c, :u) RETURNING id""",
                    Map.of("c", curriculumId, "u", userId), UUID.class);
            return find(id);
        } catch (DuplicateKeyException e) {
            throw new ConflictException("SHARE_REQUEST_PENDING", "You already asked to share this syllabus. An admin will review it.");
        }
    }

    public List<ShareRequestDto> forCurriculum(UUID userId, UUID curriculumId) {
        access.readable(userId, curriculumId);
        return jdbc.query("""
                SELECT * FROM curriculum_share_requests WHERE curriculum_id = :c AND requested_by = :u ORDER BY created_at DESC""",
                Map.of("c", curriculumId, "u", userId), (rs, i) -> dto(rs));
    }

    public List<PendingShareRequest> pending() {
        return jdbc.query("""
                SELECT r.id, r.curriculum_id, r.created_at, u.email, i.name AS institution_name, p.name AS programme_name,
                       g.code AS regulation_code, c.semester_no, c.academic_year,
                       ARRAY(SELECT s.name FROM subjects s WHERE s.curriculum_id = c.id ORDER BY s.order_index) AS subject_names
                FROM curriculum_share_requests r
                JOIN curricula c ON c.id = r.curriculum_id
                JOIN users u ON u.id = r.requested_by
                JOIN programmes p ON p.id = c.programme_id
                LEFT JOIN institutions i ON i.id = coalesce(c.university_id, c.institution_id)
                LEFT JOIN curriculum_regulations g ON g.id = c.regulation_id
                WHERE r.status = 'PENDING' ORDER BY r.created_at""", Map.of(),
                (rs, i) -> new PendingShareRequest(rs.getObject("id", UUID.class), rs.getObject("curriculum_id", UUID.class),
                        rs.getString("email"), rs.getString("institution_name"), rs.getString("programme_name"),
                        rs.getString("regulation_code"), rs.getInt("semester_no"), rs.getString("academic_year"),
                        List.of((String[]) rs.getArray("subject_names").getArray()), rs.getTimestamp("created_at").toInstant()));
    }

    @Transactional
    public ShareRequestDto decide(UUID adminId, UUID requestId, String decision, String notes) {
        if (!List.of("APPROVED_SHARED", "VERIFIED_OFFICIAL", "REJECTED").contains(decision)) {
            throw ValidationException.forField("decision", "Choose APPROVED_SHARED, VERIFIED_OFFICIAL or REJECTED.");
        }
        int n = jdbc.update("""
                UPDATE curriculum_share_requests SET status = :s, reviewer_id = :a, review_notes = :n, reviewed_at = now()
                WHERE id = :id AND status = 'PENDING'""",
                new MapSqlParameterSource("id", requestId).addValue("s", decision).addValue("a", adminId)
                        .addValue("n", notes == null || notes.isBlank() ? null : notes.trim()));
        if (n == 0) {
            throw new NotFoundException("The pending request");
        }
        ShareRequestDto r = find(requestId);
        if (!"REJECTED".equals(decision)) {
            boolean official = "VERIFIED_OFFICIAL".equals(decision);
            jdbc.update("""
                    UPDATE curricula SET visibility = :v, verification_status = :vs, updated_at = now() WHERE id = :c""",
                    new MapSqlParameterSource("c", r.curriculumId()).addValue("v", official ? "OFFICIAL" : "SHARED")
                            .addValue("vs", official ? "OFFICIAL_VERIFIED" : "STUDENT_UPLOADED"));
        }
        return r;
    }

    private ShareRequestDto find(UUID id) {
        return jdbc.queryForObject("SELECT * FROM curriculum_share_requests WHERE id = :id", Map.of("id", id), (rs, i) -> dto(rs));
    }

    private static ShareRequestDto dto(java.sql.ResultSet rs) throws java.sql.SQLException {
        var reviewed = rs.getTimestamp("reviewed_at");
        return new ShareRequestDto(rs.getObject("id", UUID.class), rs.getObject("curriculum_id", UUID.class), rs.getString("status"),
                rs.getString("review_notes"), rs.getTimestamp("created_at").toInstant(), reviewed == null ? null : reviewed.toInstant());
    }
}
