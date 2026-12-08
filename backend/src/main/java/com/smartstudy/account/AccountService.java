package com.smartstudy.account;

import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.storage.StorageService;
import com.smartstudy.user.model.Role;
import com.smartstudy.user.model.User;
import com.smartstudy.user.repository.UserRepository;
import com.smartstudy.user.service.UserService;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.annotation.Transactional;

/**
 * "Download my data" and "Delete my account" (M.22). Both touch only the signed-in student's own rows; the export is a
 * zip of JSON files plus the student's uploaded files, and deletion removes the rows and the stored files.
 */
@Service
public class AccountService {

    private static final Logger log = LoggerFactory.getLogger(AccountService.class);

    /** Name of the export file → query. Every query is fixed text bound to one parameter, :u (the student's id). */
    private static final Map<String, String> EXPORT = new LinkedHashMap<>();

    static {
        String[] byUserId = {"user_preferences", "companion_settings", "academic_profiles", "extraction_jobs", "academic_events", "exams",
                "marks_components", "curriculum_confirmations", "learning_goals", "projects", "roadmaps", "conversations", "lesson_jobs",
                "lesson_progress", "practice_sessions", "attempts", "answer_drafts", "concept_mastery", "mastery_events", "adaptation_decisions",
                "gap_diagnoses", "exam_readiness_history", "concept_connections", "learning_outcome_events", "content_reports", "ai_usage_log",
                "ai_daily_usage", "resource_feedback", "xp_ledger", "daily_activity", "streaks", "user_badges", "missions", "weekly_goals",
                "dashboard_item_actions"};
        for (String t : byUserId) {
            EXPORT.put(t, "SELECT to_jsonb(t) FROM " + t + " t WHERE t.user_id = :u");
        }
        for (String t : new String[] {"curricula", "skill_tracks", "concepts", "documents", "questions", "lessons", "resources"}) {
            EXPORT.put(t, "SELECT to_jsonb(t) FROM " + t + " t WHERE t.owner_user_id = :u");
        }
        EXPORT.put("subjects", "SELECT to_jsonb(t) FROM subjects t JOIN curricula c ON c.id = t.curriculum_id WHERE c.owner_user_id = :u");
        EXPORT.put("units", "SELECT to_jsonb(t) FROM units t JOIN subjects s ON s.id = t.subject_id JOIN curricula c ON c.id = s.curriculum_id WHERE c.owner_user_id = :u");
        EXPORT.put("academic_profile_curricula", "SELECT to_jsonb(t) FROM academic_profile_curricula t JOIN academic_profiles p ON p.id = t.academic_profile_id WHERE p.user_id = :u");
        EXPORT.put("exam_portions", "SELECT to_jsonb(t) FROM exam_portions t JOIN exams e ON e.id = t.exam_id WHERE e.user_id = :u");
        EXPORT.put("project_milestones", "SELECT to_jsonb(t) FROM project_milestones t JOIN projects p ON p.id = t.project_id WHERE p.user_id = :u");
        EXPORT.put("roadmap_items", "SELECT to_jsonb(t) FROM roadmap_items t JOIN roadmaps r ON r.id = t.roadmap_id WHERE r.user_id = :u");
        EXPORT.put("plan_changes", "SELECT to_jsonb(t) FROM plan_changes t JOIN roadmaps r ON r.id = t.roadmap_id WHERE r.user_id = :u");
        EXPORT.put("messages", "SELECT to_jsonb(t) FROM messages t JOIN conversations c ON c.id = t.conversation_id WHERE c.user_id = :u");
        EXPORT.put("question_concepts", "SELECT to_jsonb(t) FROM question_concepts t JOIN questions q ON q.id = t.question_id WHERE q.owner_user_id = :u");
        EXPORT.put("resource_links", "SELECT to_jsonb(t) FROM resource_links t JOIN resources r ON r.id = t.resource_id WHERE r.owner_user_id = :u");
        EXPORT.put("concept_prerequisites", "SELECT to_jsonb(t) FROM concept_prerequisites t WHERE t.added_by_user_id = :u");
        EXPORT.put("curriculum_share_requests", "SELECT to_jsonb(t) FROM curriculum_share_requests t WHERE t.requested_by = :u");
    }

    private final NamedParameterJdbcTemplate jdbc;
    private final StorageService storage;
    private final UserService users;
    private final UserRepository userRepo;
    private final PasswordEncoder encoder;

    public AccountService(NamedParameterJdbcTemplate jdbc, StorageService storage, UserService users, UserRepository userRepo,
                          PasswordEncoder encoder) {
        this.jdbc = jdbc;
        this.storage = storage;
        this.users = users;
        this.userRepo = userRepo;
        this.encoder = encoder;
    }

    // ---------------------------------------------------------------- export

    /** Writes the student's data as a zip: {@code account.json}, {@code data/<table>.json} and {@code files/<name>}. */
    @Transactional(readOnly = true)
    public void export(UUID userId, OutputStream out) throws IOException {
        User user = users.require(userId);
        MapSqlParameterSource p = new MapSqlParameterSource("u", userId);
        try (ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            put(zip, "README.txt", ("Your data from Smart Study Organizer.\naccount.json: your profile (no password).\n"
                    + "data/: one JSON file per kind of record you created or that belongs to you.\nfiles/: the files you uploaded.\n"
                    + "Shared catalogue data and curated lessons are not yours, so they are not included.\n").getBytes(StandardCharsets.UTF_8));
            List<String> account = jdbc.query("""
                    SELECT to_jsonb(t)::text FROM (SELECT id, email, display_name, role, timezone, onboarding_completed, primary_intent,
                           consent_version, consent_at, created_at FROM users WHERE id = :u) t""", p, (rs, i) -> rs.getString(1));
            put(zip, "account.json", account.getFirst().getBytes(StandardCharsets.UTF_8));
            for (var e : EXPORT.entrySet()) {
                List<String> rows = jdbc.query(e.getValue(), p, (rs, i) -> rs.getString(1));
                put(zip, "data/" + e.getKey() + ".json", ("[" + String.join(",\n", rows) + "]").getBytes(StandardCharsets.UTF_8));
            }
            for (Map<String, Object> d : jdbc.queryForList("SELECT id, original_filename, storage_key FROM documents WHERE owner_user_id = :u", p)) {
                try (InputStream in = storage.open((String) d.get("storage_key"))) {
                    zip.putNextEntry(new ZipEntry("files/" + d.get("id") + "-" + safeName((String) d.get("original_filename"))));
                    in.transferTo(zip);
                    zip.closeEntry();
                } catch (RuntimeException ex) {
                    log.warn("Export: file of document {} could not be read: {}", d.get("id"), ex.toString());
                }
            }
        }
        log.info("Data export produced for user {}", user.id());
    }

    private static void put(ZipOutputStream zip, String name, byte[] bytes) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(bytes);
        zip.closeEntry();
    }

    private static String safeName(String name) {
        String n = name == null ? "file" : name.replaceAll("[^A-Za-z0-9._-]", "_");
        return n.length() > 80 ? n.substring(n.length() - 80) : n;
    }

    // ---------------------------------------------------------------- delete

    /**
     * Permanently deletes the account after the password is confirmed. Every row the student owns goes (foreign keys
     * cascade), their stored files are removed after the commit, and sessions end. Curriculum data the student shared
     * with others stays available to those students without an owner.
     */
    @Transactional
    public void deleteAccount(UUID userId, String password) {
        User user = users.require(userId);
        if (!encoder.matches(password == null ? "" : password, user.passwordHash())) {
            throw ValidationException.forField("password", "That password is not correct.");
        }
        if (user.role() == Role.ADMIN && userRepo.countByRole(Role.ADMIN) <= 1) {
            throw new ValidationException("You are the only administrator. Make another account an administrator before deleting this one.");
        }
        MapSqlParameterSource p = new MapSqlParameterSource("u", userId);
        List<String> keys = jdbc.query("SELECT storage_key FROM documents WHERE owner_user_id = :u", p, (rs, i) -> rs.getString(1));
        jdbc.update("UPDATE curricula SET owner_user_id = NULL WHERE owner_user_id = :u AND visibility IN ('SHARED', 'OFFICIAL')", p);
        jdbc.update("INSERT INTO audit_log (actor_user_id, action, target_type, target_id, details) VALUES (:u, 'ACCOUNT_DELETED', 'USER', :u, CAST('{}' AS jsonb))", p);
        jdbc.update("DELETE FROM spring_session WHERE principal_name = :e", Map.of("e", user.email()));
        jdbc.update("DELETE FROM login_attempts WHERE email = :e", Map.of("e", user.email()));
        userRepo.deleteById(userId);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                for (String key : keys) {
                    try {
                        storage.delete(key);
                    } catch (RuntimeException e) {
                        log.warn("Stored file {} of a deleted account could not be removed: {}", key, e.toString());
                    }
                }
            }
        });
    }
}
