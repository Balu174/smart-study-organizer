package com.smartstudy.mastery;

import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.practice.PracticeRepository;
import com.smartstudy.practice.QuestionBank;
import com.smartstudy.practice.QuestionBank.Row;
import com.smartstudy.studio.ConceptInfo;
import com.smartstudy.studio.ConceptRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Knowledge-gap detection (M.14), a resumable 7-step flow saved in gap_diagnoses:
 * 1 suspects → 2 diagnostic → 3 confirm → 4 why it matters → 5 learn the gap → 6 reassess → 7 back to the original topic.
 */
@Service
public class GapService {

    static final int MAX_SUSPECTS = 3;
    static final int MAX_QUESTIONS = 8;
    static final double PASS = 0.6;
    /** Types the server can mark without AI, so the diagnostic always works. */
    static final Set<String> AUTO_TYPES = Set.of("MCQ", "MULTI_SELECT", "TRUE_FALSE", "FILL_BLANK", "NUMERICAL", "ORDERING");
    static final List<String> STEP_TITLES = List.of("Find what it builds on", "Short diagnostic", "Confirm the gap", "Why it matters",
            "Learn and practise", "Check again", "Back to your topic");

    private final GapRepository gaps;
    private final ConceptRepository concepts;
    private final QuestionBank bank;
    private final PracticeRepository practice;
    private final tools.jackson.databind.json.JsonMapper mapper;
    private final org.springframework.context.ApplicationEventPublisher events;

    public GapService(GapRepository gaps, ConceptRepository concepts, QuestionBank bank, PracticeRepository practice,
                      tools.jackson.databind.json.JsonMapper mapper, org.springframework.context.ApplicationEventPublisher events) {
        this.mapper = mapper;
        this.events = events;
        this.gaps = gaps;
        this.concepts = concepts;
        this.bank = bank;
        this.practice = practice;
    }

    public record DiagnoseRequest(UUID conceptId, String source) {}

    /** Steps 1–2: rank suspected prerequisites and start a short diagnostic (or conclude there is no prerequisite to check). */
    @Transactional
    public Map<String, Object> diagnose(UUID userId, DiagnoseRequest req) {
        if (req.conceptId() == null) {
            throw new ValidationException("Choose the topic you are stuck on.");
        }
        ConceptInfo target = concept(userId, req.conceptId());
        var existing = gaps.active(userId, target.id());
        if (existing.isPresent()) {
            return view(userId, existing.get());   // resume rather than start a second diagnosis
        }
        List<GapRepository.Suspect> ranked = new ArrayList<>(gaps.suspects(userId, target.id()));
        ranked.sort(Comparator.comparing((GapRepository.Suspect s) -> "REQUIRED".equals(s.strength()) ? 0 : 1)
                .thenComparing(s -> "FORGOTTEN".equals(s.lastError()) ? 0 : s.graded() == 0 ? 1 : 2)
                .thenComparingDouble(GapRepository.Suspect::score)
                .thenComparingInt(GapRepository.Suspect::depth));
        // Keep suspects that have auto-marked questions, up to 3; give each 2–3 questions, at most 8 in all.
        Map<UUID, List<Row>> pool = new LinkedHashMap<>();
        Set<UUID> recent = bank.recentlySeen(userId, 24);
        for (var s : ranked) {
            if (pool.size() == MAX_SUSPECTS) {
                break;
            }
            List<Row> qs = bank.forConcepts(userId, List.of(s.id())).stream()
                    .filter(q -> s.id().equals(q.conceptId()) && AUTO_TYPES.contains(q.type()))
                    .sorted(Comparator.comparing((Row q) -> recent.contains(q.id())).thenComparingInt(Row::difficulty)).toList();
            if (qs.size() >= 2) {
                pool.put(s.id(), qs);
            }
        }
        String trigger = "ADAPTIVE_RULE".equalsIgnoreCase(req.source()) ? "ADAPTIVE_RULE" : "STUDENT";
        UUID id = gaps.insert(userId, target.id(), trigger, new ArrayList<>(pool.keySet()));
        if (pool.isEmpty()) {
            gaps.update(userId, id, "NO_GAP", 7, null, null, null, null, Map.of("conclusion", noGapText(target),
                    "reason", "There are no earlier topics with diagnostic questions to check."));
            return view(userId, gaps.find(userId, id).orElseThrow());
        }
        int perSuspect = Math.max(2, Math.min(3, MAX_QUESTIONS / pool.size()));
        List<UUID> questionIds = new ArrayList<>();
        Map<String, Object> questionConcepts = new LinkedHashMap<>();
        pool.forEach((concept, qs) -> qs.stream().limit(perSuspect).forEach(q -> {
            if (questionIds.size() < MAX_QUESTIONS) {
                questionIds.add(q.id());
                questionConcepts.put(q.id().toString(), concept.toString());
            }
        }));
        UUID session = practice.insertSession(userId, target.domain(), "DIAGNOSTIC", null, target.id(), target.subjectId(), questionIds, null);
        gaps.update(userId, id, "IN_PROGRESS", 2, null, session, null, null, Map.of("questionConcepts", questionConcepts));
        return view(userId, gaps.find(userId, id).orElseThrow());
    }

    public Map<String, Object> get(UUID userId, UUID id) {
        return view(userId, gaps.find(userId, id).orElseThrow(() -> new NotFoundException("The gap check")));
    }

    /** Moves the flow on from the current step once its work is done. */
    @Transactional
    public Map<String, Object> answer(UUID userId, UUID id) {
        GapRepository.Gap g = gaps.lock(userId, id).orElseThrow(() -> new NotFoundException("The gap check"));
        ConceptInfo target = concept(userId, g.targetConceptId());
        Map<String, Object> findings = g.findings() == null ? new LinkedHashMap<>() : new LinkedHashMap<>(toMap(g.findings()));
        switch (g.step()) {
            case 2 -> {
                requireFinished(userId, g.diagnosticSessionId(), "Answer the diagnostic questions first.");
                Map<String, String> qc = new HashMap<>();
                g.findings().path("questionConcepts").properties().forEach(e -> qc.put(e.getKey(), e.getValue().asString("")));
                Map<UUID, double[]> perConcept = new LinkedHashMap<>();
                g.suspected().forEach(s -> perConcept.put(s, new double[2]));
                for (var a : practice.attempts(userId, g.diagnosticSessionId())) {
                    String c = qc.get(a.questionId().toString());
                    if (c != null && a.submitted()) {
                        double[] v = perConcept.computeIfAbsent(UUID.fromString(c), k -> new double[2]);
                        v[0] += a.maxScore() > 0 ? a.score() / a.maxScore() : 0;
                    }
                }
                qc.values().forEach(c -> perConcept.computeIfAbsent(UUID.fromString(c), k -> new double[2])[1]++);
                Map<String, Object> titles = gaps.titles(g.suspected());
                List<Map<String, Object>> results = new ArrayList<>();
                UUID weakest = null;
                double weakestAcc = 2;
                for (var e : perConcept.entrySet()) {
                    double acc = e.getValue()[1] == 0 ? 1 : e.getValue()[0] / e.getValue()[1];
                    results.add(Map.of("conceptId", e.getKey(), "title", titles.getOrDefault(e.getKey().toString(), ""),
                            "score", (int) Math.round(acc * 100), "passed", acc >= PASS));
                    if (acc < PASS && acc < weakestAcc) {
                        weakest = e.getKey();
                        weakestAcc = acc;
                    }
                }
                findings.put("results", results);
                if (weakest == null) {
                    findings.put("conclusion", noGapText(target));
                    gaps.update(userId, id, "NO_GAP", 7, null, g.diagnosticSessionId(), null, null, findings);
                } else {
                    ConceptInfo gap = concept(userId, weakest);
                    findings.put("why", whyText(target, gap));
                    gaps.update(userId, id, "GAP_FOUND", 4, weakest, g.diagnosticSessionId(), null, null, findings);
                }
            }
            case 3, 4 -> gaps.update(userId, id, g.status(), 5, g.gapConceptId(), g.diagnosticSessionId(), g.remediationSessionId(), null, findings);
            case 5 -> {
                ConceptInfo gap = concept(userId, g.gapConceptId());
                Set<UUID> used = new HashSet<>();
                if (g.diagnosticSessionId() != null) {
                    practice.session(userId, g.diagnosticSessionId()).ifPresent(s -> used.addAll(s.questionIds()));
                }
                if (g.reassessmentSessionId() != null) {
                    practice.session(userId, g.reassessmentSessionId()).ifPresent(s -> used.addAll(s.questionIds()));
                }
                List<Row> all = bank.forConcepts(userId, List.of(gap.id())).stream()
                        .filter(q -> gap.id().equals(q.conceptId()) && AUTO_TYPES.contains(q.type())).toList();
                List<Row> fresh = all.stream().filter(q -> !used.contains(q.id())).toList();
                List<Row> chosen = (fresh.size() >= 2 ? fresh : all).stream().limit(3).toList();
                if (chosen.isEmpty()) {
                    throw new ValidationException("There are no questions to check this topic again yet.");
                }
                UUID session = practice.insertSession(userId, gap.domain(), "DIAGNOSTIC", null, gap.id(), gap.subjectId(),
                        chosen.stream().map(Row::id).toList(), null);
                findings.remove("reassessFailed");
                gaps.update(userId, id, g.status(), 6, g.gapConceptId(), g.diagnosticSessionId(), g.remediationSessionId(), session, findings);
            }
            case 6 -> {
                requireFinished(userId, g.reassessmentSessionId(), "Answer the check questions first.");
                double got = 0;
                double max = 0;
                var s = practice.session(userId, g.reassessmentSessionId()).orElseThrow();
                Map<UUID, Double> scored = new HashMap<>();
                practice.attempts(userId, s.id()).stream().filter(PracticeRepository.Attempt::submitted)
                        .forEach(a -> scored.put(a.questionId(), a.maxScore() > 0 ? a.score() / a.maxScore() : 0));
                for (UUID q : s.questionIds()) {
                    got += scored.getOrDefault(q, 0.0);
                    max += 1;
                }
                double acc = max == 0 ? 0 : got / max;
                findings.put("reassessmentScore", (int) Math.round(acc * 100));
                if (acc >= PASS) {
                    gaps.update(userId, id, "RESOLVED", 7, g.gapConceptId(), g.diagnosticSessionId(), g.remediationSessionId(),
                            g.reassessmentSessionId(), findings);
                    events.publishEvent(new com.smartstudy.motivation.LearningActionEvent(userId, "GAP_RESOLVED", null, id,
                            g.targetConceptId(), null));
                } else {
                    findings.put("reassessFailed", true);
                    gaps.update(userId, id, g.status(), 5, g.gapConceptId(), g.diagnosticSessionId(), g.remediationSessionId(),
                            g.reassessmentSessionId(), findings);
                }
            }
            default -> throw new ValidationException("This gap check is already finished.");
        }
        return view(userId, gaps.find(userId, id).orElseThrow());
    }

    private void requireFinished(UUID userId, UUID sessionId, String message) {
        var s = practice.session(userId, sessionId).orElseThrow(() -> new NotFoundException("The session"));
        long answered = practice.attempts(userId, sessionId).stream().filter(PracticeRepository.Attempt::submitted).count();
        if (!"COMPLETED".equals(s.status()) && answered < s.questionIds().size()) {
            throw new ValidationException(message);
        }
    }

    private Map<String, Object> view(UUID userId, GapRepository.Gap g) {
        ConceptInfo target = concept(userId, g.targetConceptId());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", g.id());
        out.put("status", g.status());
        out.put("step", g.step());
        out.put("steps", STEP_TITLES);
        out.put("target", Map.of("id", target.id(), "title", target.title()));
        Map<String, Object> titles = gaps.titles(g.suspected());
        out.put("suspected", g.suspected().stream().map(s -> Map.of("id", s, "title", titles.getOrDefault(s.toString(), ""))).toList());
        if (g.gapConceptId() != null) {
            ConceptInfo gap = concept(userId, g.gapConceptId());
            Map<String, Object> gm = new LinkedHashMap<>();
            gm.put("id", gap.id());
            gm.put("title", gap.title());
            gm.put("summary", gap.summary());
            out.put("gap", gm);
        }
        out.put("diagnosticSessionId", g.diagnosticSessionId());
        out.put("reassessmentSessionId", g.reassessmentSessionId());
        Map<String, Object> f = g.findings() == null ? Map.of() : toMap(g.findings());
        Map<String, Object> visible = new LinkedHashMap<>(f);
        visible.remove("questionConcepts");
        out.put("findings", visible);
        out.put("createdAt", g.createdAt());
        return out;
    }

    static String noGapText(ConceptInfo target) {
        return "No prerequisite gap found — \"" + target.title() + "\" itself needs more practice.";
    }

    static String whyText(ConceptInfo target, ConceptInfo gap) {
        return "\"" + target.title() + "\" builds on \"" + gap.title() + "\", so being solid on \"" + gap.title() + "\" is needed first."
                + (gap.summary() == null || gap.summary().isBlank() ? "" : " " + gap.summary());
    }

    private ConceptInfo concept(UUID userId, UUID id) {
        return concepts.visible(userId, id).orElseThrow(() -> new NotFoundException("The topic"));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> toMap(tools.jackson.databind.JsonNode n) {
        return mapper.convertValue(n, Map.class);
    }
}
