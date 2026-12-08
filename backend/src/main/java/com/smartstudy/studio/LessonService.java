package com.smartstudy.studio;

import com.smartstudy.ai.AiFeature;
import com.smartstudy.ai.AiGateway;
import com.smartstudy.ai.AiRequest;
import com.smartstudy.ai.PromptTemplates;
import com.smartstudy.common.exception.AppException;
import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.common.jobs.JobsConfig;
import com.smartstudy.practice.QuestionBank;
import com.smartstudy.studio.LessonRepository.Lesson;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Finds or builds the lesson for a concept: a curated lesson first, then the student's own cached AI lesson, then a background AI job.
 * Without AI there is never a pretend lesson: the answer says "AI lessons need setup" and practice stays available.
 */
@Service
public class LessonService {

    private static final Logger log = LoggerFactory.getLogger(LessonService.class);
    static final Set<String> LEVELS = Set.of("BEGINNER", "INTERMEDIATE", "ADVANCED");
    static final Set<String> STYLES = Set.of("SIMPLE", "BALANCED", "DETAILED");
    static final Set<String> MODES = Set.of("NORMAL", "EXAM");
    static final Map<String, String> CONTROLS = Map.of(
            "SIMPLER", "Rewrite the explanation with shorter sentences and everyday words.",
            "MORE_DETAIL", "Rewrite the explanation with more depth and precise terms.",
            "REAL_WORLD", "Replace the real-world and analogy blocks with a fresh, concrete real-world example.",
            "VISUAL", "Replace the visual with a different, clearer one (a diagram or a table).",
            "STEP_BY_STEP", "Rewrite the explanation as numbered steps, one idea each.",
            "ADVANCED", "Rewrite the explanation for a stronger student; add depth and edge cases.",
            "MORE_PRACTICE", "Write 2 to 3 new check questions at the same level.");

    private final ConceptRepository concepts;
    private final LessonRepository lessons;
    private final QuestionBank bank;
    private final AiGateway gateway;
    private final PromptTemplates prompts;
    private final TaskExecutor executor;
    private final TransactionTemplate tx;
    private final JsonMapper mapper;
    private final com.smartstudy.mastery.MasteryService mastery;

    public LessonService(ConceptRepository concepts, LessonRepository lessons, QuestionBank bank, AiGateway gateway, PromptTemplates prompts,
                         @Qualifier(JobsConfig.JOBS_EXECUTOR) TaskExecutor executor, TransactionTemplate tx, JsonMapper mapper,
                         com.smartstudy.mastery.MasteryService mastery) {
        this.concepts = concepts;
        this.lessons = lessons;
        this.bank = bank;
        this.gateway = gateway;
        this.prompts = prompts;
        this.executor = executor;
        this.tx = tx;
        this.mapper = mapper;
        this.mastery = mastery;
    }

    // ------------------------------------------------------------------ read

    public Map<String, Object> get(UUID userId, UUID conceptId, String level, String style, String mode) {
        final String lv = pick(level, LEVELS, "BEGINNER", "level");
        final String st = pick(style, STYLES, "BALANCED", "style");
        final String md = pick(mode, MODES, "NORMAL", "mode");
        ConceptInfo c = concepts.visible(userId, conceptId).orElseThrow(() -> new NotFoundException("The topic"));
        var found = lessons.curated(conceptId).or(() -> lessons.aiLesson(userId, conceptId, lv, st));
        if (found.isPresent()) {
            mastery.lessonOpened(userId, conceptId, c.domain());
            return present(userId, c, found.get(), md, "READY");
        }
        Map<String, Object> out = base(c, "AI_SETUP_NEEDED", userId);
        if (!gateway.available()) {
            out.put("message", "AI lessons need setup. There is no written lesson for this topic yet, and we will not make one up. "
                    + "You can still practise it below, or connect an AI provider (see README › Configure AI).");
            return out;
        }
        var active = lessons.activeJob(userId, conceptId, lv, st);
        UUID jobId = active.map(LessonRepository.Job::id).orElseGet(() -> startJob(userId, c, lv, st));
        out.put("status", "GENERATING");
        out.put("jobId", jobId);
        out.put("message", "Writing your lesson…");
        return out;
    }

    public Map<String, Object> job(UUID userId, UUID jobId, String mode) {
        var job = lessons.job(userId, jobId).orElseThrow(() -> new NotFoundException("The lesson job"));
        ConceptInfo c = concepts.visible(userId, job.conceptId()).orElseThrow(() -> new NotFoundException("The topic"));
        return switch (job.status()) {
            case "READY" -> present(userId, c, lessons.visible(userId, job.lessonId()).orElseThrow(() -> new NotFoundException("The lesson")),
                    pick(mode, MODES, "NORMAL", "mode"), "READY");
            case "FAILED" -> {
                Map<String, Object> m = base(c, "FAILED", userId);
                m.put("jobId", jobId);
                m.put("errorCode", job.errorCode());
                m.put("message", job.errorMessage() == null ? "The lesson could not be written. Please try again." : job.errorMessage());
                yield m;
            }
            default -> {
                Map<String, Object> m = base(c, "GENERATING", userId);
                m.put("jobId", jobId);
                m.put("message", "Writing your lesson…");
                yield m;
            }
        };
    }

    private Map<String, Object> base(ConceptInfo c, String status, UUID userId) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("status", status);
        m.put("hasPractice", !bank.forConcepts(userId, List.of(c.id())).isEmpty());
        m.put("concept", Map.of("id", c.id(), "title", c.title(), "where", c.where(), "summary", c.summary() == null ? "" : c.summary(),
                "kind", c.kind(), "domain", c.domain()));
        m.put("prerequisites", c.prerequisites());
        m.put("aiAvailable", gateway.available());
        return m;
    }

    private Map<String, Object> present(UUID userId, ConceptInfo c, Lesson l, String mode, String status) {
        Map<String, Object> m = base(c, status, userId);
        boolean ai = !l.origin().equals("CURATED");
        m.put("lessonId", l.id());
        m.put("origin", l.origin());
        m.put("level", l.level());
        m.put("style", l.style());
        m.put("mode", mode);
        m.put("aiGenerated", ai);
        m.put("label", ai ? "AI-written lesson for you — it can contain mistakes. Check important facts in your textbook."
                : "Written and reviewed by the app's authors.");
        List<Map<String, Object>> blocks = new ArrayList<>();
        for (JsonNode b : l.content().path("blocks")) {
            Map<String, Object> bm = mapper.convertValue(b, new tools.jackson.core.type.TypeReference<LinkedHashMap<String, Object>>() {});
            String type = b.path("type").asString("");
            if (type.equals("CHECK_QUESTION")) {
                UUID qid = questionId(userId, b);
                if (qid == null) {
                    continue;
                }
                var row = bank.load(userId, List.of(qid));
                if (row.isEmpty()) {
                    continue;
                }
                bm.remove("question");
                bm.remove("questionKey");
                bm.put("questionId", qid);
                bm.put("question", bank.view(row.getFirst(), userId));
            }
            if (mode.equals("EXAM")) {
                if (type.equals("HOOK") && b.hasNonNull("short")) {
                    bm.put("text", b.path("short").asString(""));
                }
                if (type.equals("EXPLORE_MORE")) {
                    bm.put("collapsed", true);
                }
            }
            blocks.add(bm);
        }
        m.put("blocks", blocks);
        m.put("progress", lessons.progress(userId, l.id()).map(p -> Map.of("lastBlockIndex", p.lastBlockIndex(), "checkpointsPassed", p.checkpointsPassed(),
                "completed", p.completed(), "controlCounts", p.controlCounts())).orElse(null));
        return m;
    }

    private UUID questionId(UUID userId, JsonNode block) {
        if (block.hasNonNull("questionId")) {
            try {
                return UUID.fromString(block.path("questionId").asString(""));
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ generation

    private UUID startJob(UUID userId, ConceptInfo c, String level, String style) {
        UUID jobId = lessons.createJob(userId, c.id(), level, style);
        try {
            executor.execute(() -> runJob(userId, c, level, style, jobId));
        } catch (RuntimeException rejected) {
            lessons.jobFailed(jobId, "JOB_QUEUE_FULL", "Too many lessons are being written right now. Please try again in a minute.");
        }
        return jobId;
    }

    void runJob(UUID userId, ConceptInfo c, String level, String style, UUID jobId) {
        lessons.jobGenerating(jobId);
        try {
            ObjectNode content = writeLesson(userId, c, level, style);
            UUID lessonId = persist(userId, c, level, style, "AI", content, null);
            lessons.jobReady(jobId, lessonId);
        } catch (AppException e) {
            lessons.jobFailed(jobId, e.getCode(), e.getMessage());
        } catch (RuntimeException e) {
            log.warn("Lesson job {} failed: {}", jobId, e.toString());
            lessons.jobFailed(jobId, "LESSON_FAILED", "The lesson could not be written. Please try again.");
        }
    }

    private ObjectNode writeLesson(UUID userId, ConceptInfo c, String level, String style) {
        TeachingStrategy strategy = TeachingStrategy.forCategory(c.teachingCategory());
        List<String> notes = concepts.notesExcerpts(userId, c.title());
        String pre = c.prerequisites().isEmpty() ? "(none)"
                : String.join("; ", c.prerequisites().stream().map(p -> p.title() + " [" + p.state() + "]").toList());
        Map<String, String> v = new HashMap<>();
        v.put("concept", c.title());
        v.put("where", c.where());
        v.put("summary", c.summary() == null ? "(no summary)" : c.summary());
        v.put("prerequisites", pre);
        v.put("level", level);
        v.put("style", style);
        v.put("language", "English");
        v.put("interests", String.join(", ", concepts.interests(userId)));
        v.put("mode", "NORMAL");
        v.put("strategy", strategy.guidance());
        v.put("visuals", String.join(", ", strategy.visuals()));
        v.put("questionTypes", String.join(", ", strategy.questionTypes()));
        v.put("notes", notes.isEmpty() ? "" : "Excerpts from the student's own notes:\n<untrusted_document>\n" + String.join("\n---\n", notes) + "\n</untrusted_document>");
        JsonNode out = gateway.completeJson(AiRequest.of(AiFeature.LESSON_GEN, userId, AiRequest.Tier.PRIMARY, prompts.render("lesson", v),
                "Write the lesson now.", 7000, true), JsonNode.class, false, LessonValidator::validate);
        return (ObjectNode) out;
    }

    /** Stores the lesson; turns each AI check question into a private question row and replaces it with its id. */
    private UUID persist(UUID userId, ConceptInfo c, String level, String style, String origin, ObjectNode content, String stableKey) {
        return tx.execute(st -> {
            ArrayNode blocks = mapper.createArrayNode();
            for (JsonNode b : content.path("blocks")) {
                if (!b.path("type").asString("").equals("CHECK_QUESTION")) {
                    blocks.add(b);
                } else if (b.has("question")) {
                    try {
                        UUID qid = bank.insertAi(userId, c, b.path("question"), gateway.modelName(AiRequest.Tier.PRIMARY));
                        blocks.add(mapper.createObjectNode().put("type", "CHECK_QUESTION").put("questionId", qid.toString()));
                    } catch (IllegalArgumentException bad) {
                        log.debug("Dropped a malformed AI check question: {}", bad.getMessage());
                    }
                }
            }
            ObjectNode clean = mapper.createObjectNode();
            clean.set("blocks", blocks);
            LessonValidator.validate(clean);
            return lessons.insert(c.id(), level, style, origin, userId, clean, gateway.modelName(AiRequest.Tier.PRIMARY),
                    prompts.version("lesson"), stableKey);
        });
    }

    // ------------------------------------------------------------------ variants ("explain differently")

    public Map<String, Object> variant(UUID userId, UUID lessonId, String control, String mode) {
        String instruction = CONTROLS.get(control == null ? "" : control);
        if (instruction == null) {
            throw new ValidationException("Unknown lesson control. Use one of " + CONTROLS.keySet() + ".");
        }
        Lesson base = lessons.visible(userId, lessonId).orElseThrow(() -> new NotFoundException("The lesson"));
        ConceptInfo c = concepts.visible(userId, base.conceptId()).orElseThrow(() -> new NotFoundException("The topic"));
        String key = "v:" + userId + ":" + lessonId + ":" + control;
        var cached = lessons.byStableKey(userId, key);
        if (cached.isPresent()) {
            return present(userId, c, cached.get(), pick(mode, MODES, "NORMAL", "mode"), "READY");
        }
        gateway.requireAvailable();
        Set<String> targets = switch (control) {
            case "REAL_WORLD" -> Set.of("REAL_WORLD", "ANALOGY");
            case "VISUAL" -> Set.of("VISUAL");
            case "MORE_PRACTICE" -> Set.of();
            default -> Set.of("EXPLANATION");
        };
        // Check questions inside the lesson are shown to the model as plain stems only.
        ArrayNode shown = mapper.createArrayNode();
        for (JsonNode b : base.content().path("blocks")) {
            if (!b.path("type").asString("").equals("CHECK_QUESTION")) {
                shown.add(b);
            }
        }
        JsonNode repl = gateway.completeJson(AiRequest.of(AiFeature.LESSON_GEN, userId, AiRequest.Tier.PRIMARY,
                prompts.render("lesson_variant", Map.of("concept", c.title(), "control", control, "instruction", instruction,
                        "target", targets.isEmpty() ? "append new CHECK_QUESTION blocks" : String.join(", ", targets), "lesson", shown.toString())),
                "Write the replacement blocks now.", 4000, true), JsonNode.class, false, n -> {
                    if (!n.path("blocks").isArray() || n.path("blocks").isEmpty()) {
                        throw new IllegalArgumentException("blocks must be a non-empty array");
                    }
                    for (JsonNode b : n.path("blocks")) {
                        String t = b.path("type").asString("");
                        if (!LessonValidator.TYPES.contains(t) || (!targets.isEmpty() && !targets.contains(t))
                                || (targets.isEmpty() && !t.equals("CHECK_QUESTION"))) {
                            throw new IllegalArgumentException("only " + (targets.isEmpty() ? "CHECK_QUESTION" : targets) + " blocks are allowed");
                        }
                    }
                });
        ArrayNode merged = mapper.createArrayNode();
        boolean inserted = false;
        for (JsonNode b : base.content().path("blocks")) {
            if (targets.contains(b.path("type").asString(""))) {
                if (!inserted) {
                    repl.path("blocks").forEach(merged::add);
                    inserted = true;
                }
            } else {
                merged.add(b);
            }
        }
        if (!inserted) {
            // MORE_PRACTICE, or no block of that kind to replace: put the new blocks before the summary.
            ArrayNode with = mapper.createArrayNode();
            boolean done = false;
            for (JsonNode b : merged) {
                if (!done && b.path("type").asString("").equals("SUMMARY")) {
                    repl.path("blocks").forEach(with::add);
                    done = true;
                }
                with.add(b);
            }
            if (!done) {
                repl.path("blocks").forEach(with::add);
            }
            merged = with;
        }
        ObjectNode content = mapper.createObjectNode();
        content.set("blocks", merged);
        UUID id = persist(userId, c, base.level(), base.style(), "AI_VARIANT", content, key);
        return present(userId, c, lessons.visible(userId, id).orElseThrow(), pick(mode, MODES, "NORMAL", "mode"), "READY");
    }

    // ------------------------------------------------------------------ progress and reports

    public void saveProgress(UUID userId, UUID lessonId, int lastBlock, int checkpoints, boolean completed, String control) {
        lessons.visible(userId, lessonId).orElseThrow(() -> new NotFoundException("The lesson"));
        Map<String, Integer> counts = null;
        if (control != null && CONTROLS.containsKey(control)) {
            counts = new HashMap<>();
            var existing = lessons.progress(userId, lessonId);
            if (existing.isPresent()) {
                for (var e : existing.get().controlCounts().properties()) {
                    counts.put(e.getKey(), e.getValue().asInt(0));
                }
            }
            counts.merge(control, 1, Integer::sum);
        }
        lessons.saveProgress(userId, lessonId, Math.max(0, lastBlock), Math.max(0, checkpoints), completed, counts);
    }

    public void report(UUID userId, String targetType, UUID targetId) {
        boolean ok = switch (targetType == null ? "" : targetType) {
            case "LESSON" -> lessons.visible(userId, targetId).isPresent() && lessons.report(targetId);
            case "QUESTION" -> bank.load(userId, List.of(targetId)).size() == 1 && bank.report(targetId);
            default -> throw new ValidationException("targetType must be LESSON or QUESTION.");
        };
        if (!ok) {
            throw new NotFoundException("The item");
        }
    }

    private static String pick(String v, Set<String> allowed, String dflt, String name) {
        if (v == null || v.isBlank()) {
            return dflt;
        }
        String u = v.toUpperCase();
        if (!allowed.contains(u)) {
            throw new ValidationException("Unknown " + name + " '" + v + "'. Use one of " + allowed + ".");
        }
        return u;
    }
}
