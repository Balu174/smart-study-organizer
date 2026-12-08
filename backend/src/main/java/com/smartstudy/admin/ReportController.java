package com.smartstudy.admin;

import com.smartstudy.academic.CurriculumAccess;
import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Students report a problem with a lesson, question, resource or academic data. Reports go to the admin queue. */
@RestController
@RequestMapping("/api/reports")
@Tag(name = "Reports", description = "Report a problem with content")
public class ReportController {

    public record ReportRequest(@NotNull String targetType, @NotNull UUID targetId, @NotBlank @Size(max = 200) String reason, @Size(max = 2000) String details) {}

    private static final Set<String> TYPES = Set.of("LESSON", "QUESTION", "RESOURCE", "CURRICULUM", "EXAM", "ACADEMIC_EVENT");

    private final NamedParameterJdbcTemplate jdbc;
    private final CurrentUser currentUser;
    private final CurriculumAccess access;

    public ReportController(NamedParameterJdbcTemplate jdbc, CurrentUser currentUser, CurriculumAccess access) {
        this.jdbc = jdbc;
        this.currentUser = currentUser;
        this.access = access;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    @Operation(summary = "Report a problem; only content the student can see can be reported")
    public Map<String, Object> report(@Valid @RequestBody ReportRequest body) {
        UUID me = currentUser.id();
        if (!TYPES.contains(body.targetType())) {
            throw ValidationException.forField("targetType", "You can report a lesson, question, resource, curriculum, exam or calendar event.");
        }
        boolean visible = switch (body.targetType()) {
            case "LESSON" -> exists("SELECT count(*) FROM lessons WHERE id = :i AND (owner_user_id IS NULL OR owner_user_id = :me)", body.targetId(), me);
            case "QUESTION" -> exists("SELECT count(*) FROM questions WHERE id = :i AND (owner_user_id IS NULL OR owner_user_id = :me)", body.targetId(), me);
            case "RESOURCE" -> exists("SELECT count(*) FROM resources WHERE id = :i AND (curated OR owner_user_id = :me)", body.targetId(), me);
            case "EXAM" -> exists("SELECT count(*) FROM exams WHERE id = :i AND user_id = :me", body.targetId(), me);
            case "ACADEMIC_EVENT" -> exists("SELECT count(*) FROM academic_events WHERE id = :i AND user_id = :me", body.targetId(), me);
            default -> {
                access.readable(me, body.targetId());
                yield true;
            }
        };
        if (!visible) {
            throw new NotFoundException("That item");
        }
        UUID id = jdbc.queryForObject("""
                INSERT INTO content_reports (user_id, target_type, target_id, reason, details) VALUES (:me, :t, :i, :r, :d) RETURNING id""",
                new MapSqlParameterSource("me", me).addValue("t", body.targetType()).addValue("i", body.targetId()).addValue("r", body.reason().strip())
                        .addValue("d", body.details() == null || body.details().isBlank() ? null : body.details().strip()), UUID.class);
        if ("QUESTION".equals(body.targetType())) {
            jdbc.update("UPDATE questions SET report_count = report_count + 1 WHERE id = :i", Map.of("i", body.targetId()));
        }
        return Map.of("id", id, "message", "Thank you. An administrator will look at this.");
    }

    private boolean exists(String sql, UUID id, UUID me) {
        Long n = jdbc.queryForObject(sql, Map.of("i", id, "me", me), Long.class);
        return n != null && n > 0;
    }
}
