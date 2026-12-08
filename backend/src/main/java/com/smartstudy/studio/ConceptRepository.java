package com.smartstudy.studio;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Finds concepts the student may see. Academic topics need a syllabus the student owns or is linked to; skill concepts need a curated track or the student's own. */
@Repository
public class ConceptRepository {

    public static final String VISIBLE = """
            (  (c.domain = 'SKILL' AND (c.owner_user_id = :u OR EXISTS (SELECT 1 FROM skill_tracks t WHERE t.id = c.skill_track_id AND (t.curated OR t.owner_user_id = :u))))
            OR (c.domain = 'ACADEMIC' AND EXISTS (
                  SELECT 1 FROM units un JOIN subjects s ON s.id = un.subject_id JOIN curricula cu ON cu.id = s.curriculum_id
                  WHERE un.id = c.unit_id AND (cu.owner_user_id = :u OR EXISTS (
                      SELECT 1 FROM academic_profile_curricula apc JOIN academic_profiles ap ON ap.id = apc.academic_profile_id
                      WHERE apc.curriculum_id = cu.id AND ap.user_id = :u)))))""";

    private final NamedParameterJdbcTemplate jdbc;

    public ConceptRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<ConceptInfo> visible(UUID userId, UUID conceptId) {
        List<ConceptInfo> rows = jdbc.query("""
                SELECT c.id, c.domain, c.title, c.summary, c.kind, c.goal_id, s.id AS subject_id, s.name AS subject_name,
                       s.subject_category, un.title AS unit_title, t.id AS track_id, t.title AS track_title, t.category AS track_category
                FROM concepts c
                LEFT JOIN units un ON un.id = c.unit_id LEFT JOIN subjects s ON s.id = un.subject_id
                LEFT JOIN skill_tracks t ON t.id = c.skill_track_id
                WHERE c.id = :id AND """ + VISIBLE, Map.of("id", conceptId, "u", userId),
                (rs, i) -> new ConceptInfo(rs.getObject("id", UUID.class), rs.getString("domain"), rs.getString("title"), rs.getString("summary"),
                        rs.getString("kind"), rs.getObject("subject_id", UUID.class), rs.getString("subject_name"), rs.getString("subject_category"),
                        rs.getString("unit_title"), rs.getObject("track_id", UUID.class), rs.getString("track_title"), rs.getString("track_category"),
                        rs.getObject("goal_id", UUID.class), List.of()));
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        ConceptInfo c = rows.getFirst();
        List<ConceptInfo.Prereq> pre = jdbc.query("""
                SELECT p.id, p.title, coalesce(m.state, 'NOT_STARTED') AS state
                FROM concept_prerequisites cp JOIN concepts p ON p.id = cp.prerequisite_concept_id
                LEFT JOIN concept_mastery m ON m.concept_id = p.id AND m.user_id = :u
                WHERE cp.concept_id = :id ORDER BY p.order_index""", Map.of("id", conceptId, "u", userId),
                (rs, i) -> new ConceptInfo.Prereq(rs.getObject("id", UUID.class), rs.getString("title"), rs.getString("state")));
        return Optional.of(new ConceptInfo(c.id(), c.domain(), c.title(), c.summary(), c.kind(), c.subjectId(), c.subjectName(), c.subjectCategory(),
                c.unitTitle(), c.trackId(), c.trackTitle(), c.trackCategory(), c.goalId(), pre));
    }

    /** Short excerpts of the student's OWN uploaded notes that mention the concept (for AI lessons). */
    public List<String> notesExcerpts(UUID userId, String conceptTitle) {
        String first = conceptTitle.split("\\s+")[0].replace("%", "").replace("_", "");
        return jdbc.query("""
                SELECT j.extracted_text_excerpt FROM documents d
                JOIN extraction_jobs j ON j.document_id = d.id AND j.user_id = :u
                WHERE d.owner_user_id = :u AND d.doc_type = 'NOTES' AND j.extracted_text_excerpt ILIKE :like
                ORDER BY j.created_at DESC LIMIT 2""", Map.of("u", userId, "like", "%" + first + "%"),
                (rs, i) -> {
                    String t = rs.getString(1);
                    int at = Math.max(0, t.toLowerCase().indexOf(first.toLowerCase()) - 300);
                    return t.substring(at, Math.min(t.length(), at + 1500));
                });
    }

    public List<String> interests(UUID userId) {
        return jdbc.query("SELECT interests FROM user_preferences WHERE user_id = :u", Map.of("u", userId),
                (rs, i) -> List.of((String[]) rs.getArray(1).getArray())).stream().findFirst().orElse(List.of());
    }
}
