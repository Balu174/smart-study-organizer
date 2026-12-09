package com.smartstudy.admin;

import com.smartstudy.ai.AiGateway;
import com.smartstudy.common.exception.ConflictException;
import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.auth.service.AuthService;
import com.smartstudy.common.security.PasswordPolicy;
import com.smartstudy.user.repository.UserRepository;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Admin console data (M.22). Administrators see counts, queues and curated content; they never browse a student's
 * learning records, messages or documents. Every decision is written to the audit log (no personal content).
 */
@Service
public class AdminService {

    private static final Set<String> CATALOG_KINDS = Set.of("institution", "programme", "regulation");

    private final NamedParameterJdbcTemplate jdbc;
    private final AiGateway ai;
    private final JsonMapper mapper;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final PasswordPolicy policy;

    public AdminService(NamedParameterJdbcTemplate jdbc, AiGateway ai, JsonMapper mapper, UserRepository users, PasswordEncoder encoder,
                        PasswordPolicy policy) {
        this.jdbc = jdbc;
        this.ai = ai;
        this.mapper = mapper;
        this.users = users;
        this.encoder = encoder;
        this.policy = policy;
    }

    // ---------------------------------------------------------------- password reset (R-05)

    /**
     * Admin-assisted password reset (R-05; there is no e-mail sending). The admin gives the student a one-time temporary
     * password in person; the student must choose a new one right after signing in with it. The student's open sessions
     * are ended. The audit row names the account but holds no password.
     */
    @Transactional
    public void resetPassword(UUID admin, String email, String temporaryPassword) {
        if (email == null || email.isBlank()) {
            throw ValidationException.forField("email", "Enter the student's e-mail address.");
        }
        String normalized = AuthService.normalizeEmail(email);
        var user = users.findByEmail(normalized).orElseThrow(() -> new NotFoundException("An account with that e-mail"));
        if (user.id().equals(admin)) {
            throw ValidationException.forField("email", "Change your own password in Settings › Password.");
        }
        try {
            policy.check(temporaryPassword, normalized);
        } catch (ValidationException e) {
            throw ValidationException.forField("temporaryPassword", e.getMessage());
        }
        users.updatePassword(user.id(), encoder.encode(temporaryPassword), true);
        jdbc.update("DELETE FROM spring_session WHERE principal_name = :e", Map.of("e", normalized));
        audit(admin, "PASSWORD_RESET", "USER", user.id(), Map.of());
    }

    // ---------------------------------------------------------------- overview

    public Map<String, Object> overview() {
        Map<String, Object> users = jdbc.queryForMap("""
                SELECT count(*)::int AS total, count(*) FILTER (WHERE role = 'STUDENT')::int AS students,
                       count(*) FILTER (WHERE role = 'ADMIN')::int AS admins,
                       count(*) FILTER (WHERE created_at > now() - interval '7 days')::int AS "newThisWeek" FROM users""", Map.of());
        List<Map<String, Object>> byDay = jdbc.queryForList("""
                SELECT created_at::date AS day, feature, count(*)::int AS requests,
                       coalesce(sum(input_tokens + output_tokens), 0)::bigint AS tokens, coalesce(sum(estimated_cost_usd), 0) AS "costUsd",
                       count(*) FILTER (WHERE NOT success)::int AS failures
                FROM ai_usage_log WHERE created_at > now() - interval '14 days' GROUP BY 1, 2 ORDER BY 1 DESC, 2""", Map.of());
        Map<String, Object> totals = jdbc.queryForMap("""
                SELECT count(*)::int AS requests, coalesce(sum(estimated_cost_usd), 0) AS "costUsd" FROM ai_usage_log
                WHERE created_at > now() - interval '14 days'""", Map.of());
        return Map.of("users", users, "aiConfigured", ai.available(), "aiUsageByDay", byDay, "aiUsageTotals", totals,
                "openReports", count("SELECT count(*) FROM content_reports WHERE status = 'OPEN'"),
                "pendingShareRequests", count("SELECT count(*) FROM curriculum_share_requests WHERE status = 'PENDING'"),
                "pendingCatalog", pendingCatalog().size(), "resourcesNeedingReview", count("SELECT count(*) FROM resources WHERE curated AND review_status IN ('NEEDS_REVIEW', 'UNREVIEWED')"));
    }

    private long count(String sql) {
        Long n = jdbc.queryForObject(sql, Map.of(), Long.class);
        return n == null ? 0 : n;
    }

    // ---------------------------------------------------------------- catalogue entries added by students

    public List<Map<String, Object>> pendingCatalog() {
        return jdbc.queryForList("""
                SELECT 'institution' AS kind, id, name, type AS detail, created_at AS "createdAt" FROM institutions WHERE NOT verified AND NOT is_sample
                UNION ALL
                SELECT 'programme', p.id, p.name || ' (' || i.name || ')', p.level, p.created_at FROM programmes p JOIN institutions i ON i.id = p.institution_id
                WHERE NOT p.verified AND NOT p.is_sample
                UNION ALL
                SELECT 'regulation', r.id, r.code || ' — ' || p.name, coalesce(r.effective_from_academic_year, ''), r.created_at
                FROM curriculum_regulations r JOIN programmes p ON p.id = r.programme_id WHERE NOT r.verified AND NOT r.is_sample
                ORDER BY 5 LIMIT 200""", Map.of());
    }

    /** VERIFY marks the entry as checked. REMOVE deletes it, but only while no student uses it. */
    @Transactional
    public void decideCatalog(UUID admin, String kind, UUID id, String decision, String notes) {
        if (!CATALOG_KINDS.contains(kind)) {
            throw new NotFoundException("The catalogue entry");
        }
        String table = switch (kind) {
            case "institution" -> "institutions";
            case "programme" -> "programmes";
            default -> "curriculum_regulations";
        };
        MapSqlParameterSource p = new MapSqlParameterSource("id", id);
        if (jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE id = :id", p, Long.class) == 0) {
            throw new NotFoundException("The catalogue entry");
        }
        switch (decision) {
            case "VERIFY" -> jdbc.update("UPDATE " + table + " SET verified = true, updated_at = now() WHERE id = :id", p);
            case "REMOVE" -> {
                try {
                    jdbc.update("DELETE FROM " + table + " WHERE id = :id", p);
                } catch (org.springframework.dao.DataIntegrityViolationException e) {
                    throw new ConflictException("CATALOG_IN_USE", "Students already use this entry, so it can't be removed. Verify it or ask the student to correct it.");
                }
            }
            default -> throw ValidationException.forField("decision", "Choose VERIFY or REMOVE.");
        }
        audit(admin, "CATALOG_" + decision, kind.toUpperCase(), id, Map.of("notes", notes == null ? "" : notes));
    }

    // ---------------------------------------------------------------- content reports

    public List<Map<String, Object>> reports(String status) {
        return jdbc.queryForList("""
                SELECT r.id, r.target_type AS "targetType", r.target_id AS "targetId", r.reason, r.details, r.status, r.created_at AS "createdAt",
                       CASE r.target_type
                         WHEN 'RESOURCE' THEN (SELECT title FROM resources WHERE id = r.target_id AND curated)
                         WHEN 'LESSON' THEN (SELECT c.title FROM lessons l JOIN concepts c ON c.id = l.concept_id WHERE l.id = r.target_id AND l.owner_user_id IS NULL)
                         WHEN 'QUESTION' THEN (SELECT left(stem_md, 120) FROM questions WHERE id = r.target_id AND owner_user_id IS NULL)
                       END AS "targetTitle"
                FROM content_reports r WHERE (:s IS NULL OR r.status = :s) ORDER BY r.created_at DESC LIMIT 200""",
                new MapSqlParameterSource("s", status == null || status.isBlank() ? null : status));
    }

    @Transactional
    public void resolveReport(UUID admin, UUID id, String status, String notes) {
        if (!Set.of("RESOLVED", "DISMISSED").contains(status)) {
            throw ValidationException.forField("status", "Choose RESOLVED or DISMISSED.");
        }
        int n = jdbc.update("UPDATE content_reports SET status = :s, resolved_by = :a, resolved_at = now(), updated_at = now() WHERE id = :id AND status = 'OPEN'",
                new MapSqlParameterSource("s", status).addValue("a", admin).addValue("id", id));
        if (n == 0) {
            throw new NotFoundException("The open report");
        }
        audit(admin, "REPORT_" + status, "CONTENT_REPORT", id, Map.of("notes", notes == null ? "" : notes));
    }

    // ---------------------------------------------------------------- curated resources

    public List<Map<String, Object>> curatedResources() {
        return jdbc.queryForList("""
                SELECT r.id, r.resource_type AS "resourceType", r.title, r.url, r.provider_name AS "providerName", r.description, r.level,
                       r.review_status AS "reviewStatus", r.reviewer_notes AS "reviewerNotes", r.verified_by_author_note AS "authorNote",
                       (SELECT count(*)::int FROM resource_feedback f WHERE f.resource_id = r.id AND f.helpful) AS helpful,
                       (SELECT count(*)::int FROM resource_feedback f WHERE f.resource_id = r.id AND NOT f.helpful) AS "notHelpful",
                       (SELECT coalesce(string_agg(DISTINCT coalesce(t.title, c.title), ', '), '') FROM resource_links l
                          LEFT JOIN skill_tracks t ON l.target_type = 'SKILL_TRACK' AND t.id = l.target_id
                          LEFT JOIN concepts c ON l.target_type = 'CONCEPT' AND c.id = l.target_id WHERE l.resource_id = r.id) AS "linkedTo"
                FROM resources r WHERE r.curated ORDER BY r.review_status = 'RETIRED', r.title""", Map.of());
    }

    @Transactional
    public UUID createCurated(UUID admin, Map<String, Object> in, List<Map<String, String>> links) {
        String title = str(in, "title");
        String url = str(in, "url");
        if (title == null || url == null || !(url.startsWith("https://") || url.startsWith("http://"))) {
            throw new ValidationException("A curated resource needs a title and a full web address (http:// or https://).");
        }
        String type = str(in, "resourceType") == null ? "WEBSITE" : str(in, "resourceType");
        UUID id = jdbc.queryForObject("""
                INSERT INTO resources (resource_type, title, url, provider_name, description, language, level, curated, review_status, verified_by_author_note)
                VALUES (:t, :ti, :u, :p, :d, 'en', :l, true, 'NEEDS_REVIEW', 'Added by an administrator in the console.') RETURNING id""",
                new MapSqlParameterSource("t", type).addValue("ti", title).addValue("u", url).addValue("p", str(in, "providerName"))
                        .addValue("d", str(in, "description")).addValue("l", str(in, "level")), UUID.class);
        for (Map<String, String> l : links == null ? List.<Map<String, String>>of() : links) {
            addCuratedLink(id, l.get("targetType"), UUID.fromString(l.get("targetId")));
        }
        audit(admin, "RESOURCE_CREATED", "RESOURCE", id, Map.of());
        return id;
    }

    private void addCuratedLink(UUID resourceId, String type, UUID target) {
        String sql = switch (type == null ? "" : type) {
            case "SKILL_TRACK" -> "SELECT 'SKILL' FROM skill_tracks WHERE id = :t AND curated";
            case "CONCEPT" -> "SELECT domain FROM concepts WHERE id = :t AND owner_user_id IS NULL";
            default -> throw ValidationException.forField("targetType", "Curated resources link to a skill track or a curated topic.");
        };
        List<String> domain = jdbc.queryForList(sql, Map.of("t", target), String.class);
        if (domain.isEmpty()) {
            throw new NotFoundException("The link target");
        }
        jdbc.update("INSERT INTO resource_links (resource_id, target_type, target_id, domain) VALUES (:r, :tt, :t, :d) ON CONFLICT DO NOTHING",
                Map.of("r", resourceId, "tt", type, "t", target, "d", domain.getFirst()));
    }

    @Transactional
    public void reviewResource(UUID admin, UUID id, String status, String notes) {
        if (!Set.of("REVIEWED", "NEEDS_REVIEW", "RETIRED").contains(status)) {
            throw ValidationException.forField("status", "Choose REVIEWED, NEEDS_REVIEW or RETIRED.");
        }
        int n = jdbc.update("UPDATE resources SET review_status = :s, reviewer_notes = :n, updated_at = now() WHERE id = :id AND curated",
                new MapSqlParameterSource("s", status).addValue("n", notes).addValue("id", id));
        if (n == 0) {
            throw new NotFoundException("The curated resource");
        }
        audit(admin, "RESOURCE_" + status, "RESOURCE", id, Map.of("notes", notes == null ? "" : notes));
    }

    private static String str(Map<String, Object> m, String k) {
        Object v = m.get(k);
        return v == null || v.toString().isBlank() ? null : v.toString().strip();
    }

    private void audit(UUID admin, String action, String type, UUID target, Map<String, String> details) {
        jdbc.update("INSERT INTO audit_log (actor_user_id, action, target_type, target_id, details) VALUES (:a, :ac, :tt, :ti, CAST(:d AS jsonb))",
                new MapSqlParameterSource("a", admin).addValue("ac", action).addValue("tt", type).addValue("ti", target)
                        .addValue("d", mapper.writeValueAsString(details)));
    }
}
