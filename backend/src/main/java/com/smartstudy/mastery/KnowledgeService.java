package com.smartstudy.mastery;

import com.smartstudy.common.exception.ConflictException;
import com.smartstudy.common.exception.ForbiddenException;
import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.connections.ConnectionService;
import com.smartstudy.studio.ConceptInfo;
import com.smartstudy.studio.ConceptRepository;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Knowledge maps (two separate maps, never merged), concept detail, prerequisite edits and pace choices (M.13/M.14). */
@Service
public class KnowledgeService {

    static final Set<String> STRENGTHS = Set.of("REQUIRED", "HELPFUL");

    private final KnowledgeRepository repo;
    private final ConceptRepository concepts;
    private final MasteryRepository mastery;
    private final MasteryService masteryService;
    private final ConnectionService connections;
    private final GapRepository gaps;

    public KnowledgeService(KnowledgeRepository repo, ConceptRepository concepts, MasteryRepository mastery, MasteryService masteryService,
                            ConnectionService connections, GapRepository gaps) {
        this.repo = repo;
        this.concepts = concepts;
        this.mastery = mastery;
        this.masteryService = masteryService;
        this.connections = connections;
        this.gaps = gaps;
    }

    public List<Map<String, Object>> scopes(UUID userId, String domain) {
        return repo.scopes(userId, domain(domain));
    }

    public Map<String, Object> map(UUID userId, String domain, UUID subjectId, UUID trackId, UUID goalId) {
        String d = domain(domain);
        KnowledgeRepository.Scope scope;
        if (d.equals("ACADEMIC")) {
            if (subjectId == null) {
                throw new ValidationException("Choose a subject for the College Academic Knowledge Map.");
            }
            scope = repo.subject(userId, subjectId).orElseThrow(() -> new NotFoundException("The subject"));
        } else if (trackId != null) {
            scope = repo.track(userId, trackId).orElseThrow(() -> new NotFoundException("The skill track"));
        } else if (goalId != null) {
            scope = repo.goal(userId, goalId).orElseThrow(() -> new NotFoundException("The goal"));
        } else {
            throw new ValidationException("Choose a skill track or goal for the Skill Development Knowledge Map.");
        }
        masteryService.refreshDueReviews(userId);
        List<KnowledgeRepository.Node> nodes = repo.nodes(userId, scope);
        List<UUID> ids = nodes.stream().map(KnowledgeRepository.Node::id).toList();
        Set<UUID> inScope = Set.copyOf(ids);
        List<KnowledgeRepository.Edge> edges = repo.edges(userId, ids).stream().filter(e -> inScope.contains(e.prerequisite())).toList();
        DependencyGraph g = new DependencyGraph(ids);
        Map<UUID, MasteryState> states = new HashMap<>();
        nodes.forEach(n -> states.put(n.id(), n.state()));
        edges.stream().filter(e -> "REQUIRED".equals(e.strength())).forEach(e -> g.addEdge(e.concept(), e.prerequisite()));
        Set<UUID> frontier = Set.copyOf(g.frontier(states));
        List<UUID> order = g.topologicalOrder();
        Map<UUID, Integer> position = new HashMap<>();
        for (int i = 0; i < order.size(); i++) {
            position.put(order.get(i), i);
        }

        Map<MasteryState, Integer> counts = new EnumMap<>(MasteryState.class);
        List<Map<String, Object>> outNodes = new ArrayList<>();
        Map<UUID, Integer> written = "COVERAGE".equals(scope.mapMode()) ? repo.writtenPractice(userId, ids) : Map.of();
        for (var n : nodes) {
            counts.merge(n.state(), 1, Integer::sum);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", n.id());
            m.put("title", n.title());
            m.put("unitNumber", n.unitNumber());
            m.put("unitTitle", n.unitTitle());
            m.put("state", n.state().name());
            m.put("stateLabel", n.state().label());
            m.put("score", pct(n.score()));
            m.put("nextReviewAt", n.nextReviewAt());
            m.put("frontier", frontier.contains(n.id()));
            m.put("order", position.get(n.id()));
            if ("COVERAGE".equals(scope.mapMode())) {
                m.put("coverage", Map.of(
                        "learned", n.state() != MasteryState.NOT_STARTED && n.state() != MasteryState.UPCOMING,
                        "practised", written.getOrDefault(n.id(), 0) > 0,
                        "revised", n.retentionPassedAt() != null,
                        "lastReviewed", n.lastEvidenceAt() == null ? "" : n.lastEvidenceAt().toString()));
            }
            outNodes.add(m);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("domain", d);
        out.put("title", d.equals("ACADEMIC") ? "College Academic Knowledge Map" : "Skill Development Knowledge Map");
        out.put("scope", Map.of("kind", scope.kind(), "id", scope.id(), "title", scope.title()));
        out.put("mode", scope.mapMode());
        out.put("nodes", outNodes);
        out.put("edges", edges.stream().map(e -> Map.of("from", e.prerequisite(), "to", e.concept(), "strength", e.strength(),
                "source", e.source(), "confirmed", e.confirmed(), "mine", e.mine())).toList());
        Map<String, Integer> c = new LinkedHashMap<>();
        for (MasteryState s : MasteryState.values()) {
            c.put(s.name(), counts.getOrDefault(s, 0));
        }
        out.put("counts", c);
        out.put("states", stateLegend());
        out.put("related", related(userId, scope));
        return out;
    }

    /** Academic↔skill links, shown as titles only — never with the other journey's states. */
    private List<Map<String, Object>> related(UUID userId, KnowledgeRepository.Scope scope) {
        if (scope.kind().equals("SUBJECT")) {
            return connections.forSubject(userId, scope.id()).stream()
                    .<Map<String, Object>>map(c -> Map.of("id", c.trackId(), "title", c.trackTitle(), "relation", c.relation(), "rationale", c.rationale()))
                    .toList();
        }
        if (scope.kind().equals("TRACK")) {
            return repo.relatedForTrack(userId, scope.id()).stream()
                    .<Map<String, Object>>map(r -> Map.of("id", r.get("subjectId"), "title", r.get("title"), "relation", r.get("relation"),
                            "rationale", r.get("rationale")))
                    .toList();
        }
        return List.of();
    }

    public static List<Map<String, String>> stateLegend() {
        List<Map<String, String>> out = new ArrayList<>();
        for (MasteryState s : MasteryState.values()) {
            out.add(Map.of("state", s.name(), "label", s.label()));
        }
        return out;
    }

    public Map<String, Object> concept(UUID userId, UUID conceptId) {
        ConceptInfo c = visible(userId, conceptId);
        masteryService.refreshDueReviews(userId);
        MasteryRow m = mastery.find(userId, conceptId).orElseGet(() -> MasteryRow.fresh(userId, conceptId, c.domain()));
        Map<String, Object> ms = new LinkedHashMap<>();
        ms.put("state", m.state.name());
        ms.put("stateLabel", m.state.label());
        ms.put("score", pct(m.score));
        ms.put("gradedAttempts", m.graded);
        ms.put("questionTypes", m.distinctTypes());
        ms.put("applicationSuccesses", m.applicationSuccesses);
        ms.put("daysWithEvidence", m.evidenceDays);
        ms.put("lastEvidenceAt", m.lastEvidenceAt);
        ms.put("demonstratedAt", m.demonstratedAt);
        ms.put("masteredAt", m.masteredAt);
        ms.put("nextReviewAt", m.nextReviewAt);
        ms.put("reviewIntervalDays", m.reviewIntervalDays);
        ms.put("lastErrorCategory", m.lastErrorCategory);
        ms.put("lastErrorText", m.lastErrorCategory == null ? null : ErrorClassifier.PLAIN.get(m.lastErrorCategory));
        ms.put("paceLevel", m.paceLevel);
        ms.put("paceChoice", m.paceOverride == null ? "SYSTEM" : m.paceOverride < 0 ? "SLOWER" : "FASTER");
        ms.put("difficultyPreference", m.difficultyPreference);
        ms.put("explanationStyle", m.explanationStyle);
        ms.put("nextStep", nextStep(m));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", c.id());
        out.put("title", c.title());
        out.put("summary", c.summary());
        out.put("domain", c.domain());
        out.put("where", c.domain().equals("ACADEMIC") ? c.subjectName() : c.trackTitle());
        out.put("subjectId", c.subjectId());
        out.put("trackId", c.trackId());
        out.put("goalId", c.goalId());
        out.put("mastery", ms);
        out.put("evidence", mastery.events(userId, conceptId, 8));
        out.put("adaptations", mastery.decisions(userId, conceptId, 5));
        out.put("prerequisites", repo.prerequisitesWithState(userId, conceptId));
        out.put("dependants", repo.dependants(userId, conceptId));
        out.put("activeGap", gaps.active(userId, conceptId).map(GapRepository.Gap::id).orElse(null));
        out.put("resources", Map.of("status", "COMING_LATER", "message", "Coming later: curated resources arrive in a later phase."));
        return out;
    }

    static String nextStep(MasteryRow m) {
        return switch (m.state) {
            case NOT_STARTED, UPCOMING -> "Open the lesson to start.";
            case CURRENTLY_LEARNING -> "Practise a few questions, including one you have not seen before.";
            case NEEDS_PRACTICE -> "APPLICATION".equals(m.lastErrorCategory)
                    ? "You understand the idea but struggle to apply it — try 3 guided application exercises."
                    : "Practise with easier questions and hints, then try again.";
            case NEEDS_REVISION -> "Take a short retention check to refresh this topic.";
            case DEMONSTRATED_UNDERSTANDING -> m.nextReviewAt == null ? "Keep practising application questions."
                    : "Take the retention check when it is due to work towards mastery.";
            case MASTERED -> "Mastered. A quick review will come up when it is due.";
        };
    }

    @Transactional
    public Map<String, Object> addPrerequisite(UUID userId, UUID conceptId, UUID prerequisiteId, String strength) {
        if (prerequisiteId == null) {
            throw new ValidationException("Choose the topic this one builds on.");
        }
        String s = strength == null ? "REQUIRED" : strength.toUpperCase();
        if (!STRENGTHS.contains(s)) {
            throw new ValidationException("Strength must be REQUIRED or HELPFUL.");
        }
        ConceptInfo c = visible(userId, conceptId);
        ConceptInfo p = visible(userId, prerequisiteId);
        if (!c.domain().equals(p.domain())) {
            throw new ValidationException("Academic and skill topics are kept on separate maps, so they cannot depend on each other.");
        }
        if (conceptId.equals(prerequisiteId)) {
            throw new ValidationException("A topic cannot be its own prerequisite.");
        }
        if (repo.edgeExists(conceptId, prerequisiteId)) {
            throw new ConflictException("PREREQUISITE_EXISTS", "This link already exists.");
        }
        List<KnowledgeRepository.Edge> up = repo.ancestorEdges(userId, prerequisiteId);
        DependencyGraph g = new DependencyGraph(List.of(conceptId, prerequisiteId));
        up.forEach(e -> g.addEdge(e.concept(), e.prerequisite()));
        if (g.wouldCreateCycle(conceptId, prerequisiteId)) {
            throw new ConflictException("PREREQUISITE_CYCLE", "\"" + p.title() + "\" already builds on \"" + c.title()
                    + "\", so this link would create a loop.");
        }
        repo.insertEdge(userId, conceptId, prerequisiteId, s);
        return Map.of("prerequisites", repo.prerequisitesWithState(userId, conceptId));
    }

    @Transactional
    public void removePrerequisite(UUID userId, UUID conceptId, UUID prerequisiteId) {
        visible(userId, conceptId);
        Optional<KnowledgeRepository.Edge> e = repo.edge(userId, conceptId, prerequisiteId);
        if (e.isEmpty()) {
            throw new NotFoundException("The prerequisite link");
        }
        if (!e.get().mine()) {
            throw new ForbiddenException("Curated links cannot be removed. You can add your own links instead.");
        }
        repo.deleteEdge(userId, conceptId, prerequisiteId);
    }

    @Transactional
    public Map<String, Object> confirmPrerequisite(UUID userId, UUID conceptId, UUID prerequisiteId) {
        visible(userId, conceptId);
        var e = repo.edge(userId, conceptId, prerequisiteId).orElseThrow(() -> new NotFoundException("The prerequisite link"));
        if (!e.mine()) {
            throw new ForbiddenException("Only suggestions made for you can be confirmed.");
        }
        repo.confirmEdge(userId, conceptId, prerequisiteId);
        return Map.of("prerequisites", repo.prerequisitesWithState(userId, conceptId));
    }

    public record PaceRequest(String pace, String difficultyPreference, String explanationStyle) {}

    static final Set<String> DIFFICULTY = Set.of("EASIER", "HARDER");
    static final Set<String> STYLES = Set.of("VISUAL", "STEP_BY_STEP", "ANALOGY", "CONCISE");

    /** "Go slower / Go faster / Let the system decide", plus difficulty and explanation-style preferences. Recorded as overrides. */
    @Transactional
    public Map<String, Object> pace(UUID userId, UUID conceptId, PaceRequest req) {
        ConceptInfo c = visible(userId, conceptId);
        String pace = req.pace() == null ? "SYSTEM" : req.pace().toUpperCase();
        Integer override = switch (pace) {
            case "SLOWER" -> -1;
            case "FASTER" -> 1;
            case "SYSTEM" -> null;
            default -> throw new ValidationException("Pace must be SLOWER, FASTER or SYSTEM.");
        };
        String diff = blankToNull(req.difficultyPreference());
        String style = blankToNull(req.explanationStyle());
        if (diff != null && !DIFFICULTY.contains(diff)) {
            throw new ValidationException("Difficulty preference must be EASIER or HARDER.");
        }
        if (style != null && !STYLES.contains(style)) {
            throw new ValidationException("Explanation style must be one of " + STYLES + ".");
        }
        MasteryRow m = mastery.lock(userId, conceptId).orElseGet(() -> MasteryRow.fresh(userId, conceptId, c.domain()));
        m.paceOverride = override;
        m.difficultyPreference = diff;
        m.explanationStyle = style;
        mastery.save(m);
        String text = switch (pace) {
            case "SLOWER" -> "You chose to go slower: more time is planned and harder questions wait until you are ready.";
            case "FASTER" -> "You chose to go faster: less time is planned and questions step up sooner.";
            default -> "You let the system decide the pace from your answers.";
        };
        mastery.insertDecision(userId, conceptId, "PACE_" + pace, "STUDENT_CHOICE", text, true, !"SYSTEM".equals(pace));
        return concept(userId, conceptId);
    }

    private ConceptInfo visible(UUID userId, UUID conceptId) {
        return concepts.visible(userId, conceptId).orElseThrow(() -> new NotFoundException("The topic"));
    }

    private static String domain(String d) {
        String v = d == null ? "" : d.toUpperCase();
        if (!v.equals("ACADEMIC") && !v.equals("SKILL")) {
            throw new ValidationException("Domain must be ACADEMIC or SKILL.");
        }
        return v;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.toUpperCase();
    }

    static int pct(double v) {
        return (int) Math.round(v * 100);
    }

    static <T> Map<T, Long> countBy(List<T> list) {
        return list.stream().collect(Collectors.groupingBy(x -> x, Collectors.counting()));
    }
}
