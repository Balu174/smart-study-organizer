package com.smartstudy.resource;

import com.smartstudy.academic.CurriculumAccess;
import com.smartstudy.ai.AiFeature;
import com.smartstudy.ai.AiGateway;
import com.smartstudy.ai.AiRequest;
import com.smartstudy.ai.PromptTemplates;
import com.smartstudy.common.exception.AiUnavailableException;
import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.resource.ResourceDtos.*;
import com.smartstudy.user.model.UserPreferences;
import com.smartstudy.user.service.UserService;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Resource organiser, links, feedback and recommendations (M.17). Every private row is checked against the signed-in student. */
@Service
public class ResourceService {

    static final Set<String> TYPES = Set.of("PDF", "TEXTBOOK", "BOOK_CHAPTER", "NOTES", "VIDEO", "WEBSITE", "ONLINE_COURSE",
            "PREVIOUS_YEAR_PAPER", "STUDY_GUIDE", "EXERCISE", "INTERACTIVE", "OTHER");
    static final Set<String> LEVELS = Set.of("BEGINNER", "INTERMEDIATE", "ADVANCED");
    static final Set<String> STYLES = Set.of("VISUAL", "STEP_BY_STEP", "EXAMPLES", "CONCISE", "THEORY");
    static final Set<String> LINK_TYPES = Set.of("SUBJECT", "UNIT", "CONCEPT", "GOAL", "SKILL_TRACK");
    static final int MAX_RESOURCES = 500;

    private final NamedParameterJdbcTemplate jdbc;
    private final CurriculumAccess access;
    private final UserService users;
    private final AiGateway gateway;
    private final PromptTemplates prompts;

    public ResourceService(NamedParameterJdbcTemplate jdbc, CurriculumAccess access, UserService users, AiGateway gateway,
                           PromptTemplates prompts) {
        this.jdbc = jdbc;
        this.access = access;
        this.users = users;
        this.gateway = gateway;
        this.prompts = prompts;
    }

    // ---------------------------------------------------------------- CRUD

    /** The student's own resources, optionally filtered by text, type or linked target. */
    @Transactional(readOnly = true)
    public List<Dto> list(UUID me, String q, String type, String targetType, UUID targetId) {
        StringBuilder sql = new StringBuilder("SELECT r.* FROM resources r WHERE r.owner_user_id = :me");
        MapSqlParameterSource p = new MapSqlParameterSource("me", me);
        if (q != null && !q.isBlank()) {
            sql.append(" AND (r.title ILIKE :q OR r.description ILIKE :q OR r.provider_name ILIKE :q)");
            p.addValue("q", "%" + q.strip().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%");
        }
        if (type != null && !type.isBlank()) {
            if (!TYPES.contains(type)) {
                throw ValidationException.forField("type", "Unknown resource type.");
            }
            sql.append(" AND r.resource_type = :t");
            p.addValue("t", type);
        }
        if (targetType != null && targetId != null) {
            sql.append(" AND EXISTS (SELECT 1 FROM resource_links l WHERE l.resource_id = r.id AND l.target_type = :tt AND l.target_id = :ti)");
            p.addValue("tt", targetType).addValue("ti", targetId);
        }
        sql.append(" ORDER BY r.created_at DESC LIMIT 300");
        return dtos(me, jdbc.queryForList(sql.toString(), p));
    }

    @Transactional(readOnly = true)
    public Dto get(UUID me, UUID id) {
        Map<String, Object> row = visible(me, id);
        return dtos(me, List.of(row)).getFirst();
    }

    @Transactional
    public Dto create(UUID me, Input in) {
        validate(me, in);
        Integer n = jdbc.queryForObject("SELECT count(*)::int FROM resources WHERE owner_user_id = :me", Map.of("me", me), Integer.class);
        if (n != null && n >= MAX_RESOURCES) {
            throw new ValidationException("You have reached the limit of " + MAX_RESOURCES + " resources. Remove some you no longer use.");
        }
        UUID id = jdbc.queryForObject("""
                INSERT INTO resources (owner_user_id, resource_type, title, url, document_id, provider_name, description, language, level, teaching_style)
                VALUES (:me, :t, :ti, :u, :d, :pr, :de, :la, :le, CAST(:st AS text[])) RETURNING id""", params(me, in), UUID.class);
        return get(me, id);
    }

    @Transactional
    public Dto update(UUID me, UUID id, Input in) {
        owned(me, id);
        validate(me, in);
        jdbc.update("""
                UPDATE resources SET resource_type = :t, title = :ti, url = :u, document_id = :d, provider_name = :pr, description = :de,
                    language = :la, level = :le, teaching_style = CAST(:st AS text[]), version = version + 1, updated_at = now()
                WHERE id = :id AND owner_user_id = :me""", params(me, in).addValue("id", id));
        return get(me, id);
    }

    @Transactional
    public void delete(UUID me, UUID id) {
        owned(me, id);
        jdbc.update("DELETE FROM resources WHERE id = :id AND owner_user_id = :me", Map.of("id", id, "me", me));
    }

    private MapSqlParameterSource params(UUID me, Input in) {
        List<String> styles = in.teachingStyle() == null ? List.of() : in.teachingStyle();
        return new MapSqlParameterSource("me", me).addValue("t", in.resourceType()).addValue("ti", in.title().strip())
                .addValue("u", blank(in.url())).addValue("d", in.documentId()).addValue("pr", blank(in.providerName()))
                .addValue("de", blank(in.description())).addValue("la", in.language() == null || in.language().isBlank() ? "en" : in.language().strip().toLowerCase())
                .addValue("le", blank(in.level())).addValue("st", "{" + String.join(",", styles) + "}");
    }

    private void validate(UUID me, Input in) {
        if (!TYPES.contains(in.resourceType())) {
            throw ValidationException.forField("resourceType", "Choose one of the listed resource types.");
        }
        if (in.level() != null && !in.level().isBlank() && !LEVELS.contains(in.level())) {
            throw ValidationException.forField("level", "Choose Beginner, Intermediate or Advanced.");
        }
        if (in.teachingStyle() != null && !STYLES.containsAll(in.teachingStyle())) {
            throw ValidationException.forField("teachingStyle", "Unknown teaching style.");
        }
        String url = blank(in.url());
        if (url == null && in.documentId() == null) {
            throw new ValidationException("Add a web link or choose an uploaded file.");
        }
        if (url != null) {
            try {
                URI u = URI.create(url);
                String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase();
                if (!(scheme.equals("http") || scheme.equals("https")) || u.getHost() == null) {
                    throw new IllegalArgumentException();
                }
            } catch (IllegalArgumentException e) {
                throw ValidationException.forField("url", "Use a full web address starting with http:// or https://.");
            }
        }
        if (in.documentId() != null) {
            Integer ok = jdbc.queryForObject("SELECT count(*)::int FROM documents WHERE id = :d AND owner_user_id = :me",
                    Map.of("d", in.documentId(), "me", me), Integer.class);
            if (ok == null || ok == 0) {
                throw new NotFoundException("The uploaded file");
            }
        }
    }

    // ---------------------------------------------------------------- links

    @Transactional
    public Dto addLink(UUID me, UUID resourceId, LinkInput in) {
        owned(me, resourceId);
        if (!LINK_TYPES.contains(in.targetType())) {
            throw ValidationException.forField("targetType", "Link to a subject, unit, topic, goal or skill track.");
        }
        String domain = requireTarget(me, in.targetType(), in.targetId());
        jdbc.update("""
                INSERT INTO resource_links (resource_id, target_type, target_id, domain) VALUES (:r, :tt, :ti, :d)
                ON CONFLICT (resource_id, target_type, target_id) DO NOTHING""",
                new MapSqlParameterSource("r", resourceId).addValue("tt", in.targetType()).addValue("ti", in.targetId()).addValue("d", domain));
        return get(me, resourceId);
    }

    @Transactional
    public void removeLink(UUID me, UUID resourceId, UUID linkId) {
        owned(me, resourceId);
        if (jdbc.update("DELETE FROM resource_links WHERE id = :l AND resource_id = :r", Map.of("l", linkId, "r", resourceId)) == 0) {
            throw new NotFoundException("The link");
        }
    }

    /** Checks the student may link to this target and returns its domain. */
    private String requireTarget(UUID me, String type, UUID id) {
        switch (type) {
            case "SUBJECT" -> {
                access.readableBySubject(me, id);
                return "ACADEMIC";
            }
            case "UNIT" -> {
                access.readableByUnit(me, id);
                return "ACADEMIC";
            }
            case "GOAL" -> {
                Integer n = jdbc.queryForObject("SELECT count(*)::int FROM learning_goals WHERE id = :i AND user_id = :me",
                        Map.of("i", id, "me", me), Integer.class);
                if (n == null || n == 0) {
                    throw new NotFoundException("The goal");
                }
                return "SKILL";
            }
            case "SKILL_TRACK" -> {
                Integer n = jdbc.queryForObject("SELECT count(*)::int FROM skill_tracks WHERE id = :i AND (curated OR owner_user_id = :me)",
                        Map.of("i", id, "me", me), Integer.class);
                if (n == null || n == 0) {
                    throw new NotFoundException("The skill track");
                }
                return "SKILL";
            }
            default -> {
                var rows = jdbc.queryForList("SELECT domain, unit_id, skill_track_id, goal_id FROM concepts WHERE id = :i", Map.of("i", id));
                if (rows.isEmpty()) {
                    throw new NotFoundException("The topic");
                }
                Map<String, Object> c = rows.getFirst();
                if ("ACADEMIC".equals(c.get("domain"))) {
                    access.readableByUnit(me, (UUID) c.get("unit_id"));
                } else {
                    Integer n = jdbc.queryForObject("""
                            SELECT count(*)::int FROM concepts c LEFT JOIN skill_tracks t ON t.id = c.skill_track_id
                            LEFT JOIN learning_goals g ON g.id = c.goal_id
                            WHERE c.id = :i AND ((t.id IS NOT NULL AND (t.curated OR t.owner_user_id = :me)) OR g.user_id = :me)""",
                            Map.of("i", id, "me", me), Integer.class);
                    if (n == null || n == 0) {
                        throw new NotFoundException("The topic");
                    }
                }
                return (String) c.get("domain");
            }
        }
    }

    // ---------------------------------------------------------------- feedback

    @Transactional
    public Dto feedback(UUID me, UUID id, FeedbackInput in) {
        visible(me, id);
        if (in.clarity() != null && (in.clarity() < 1 || in.clarity() > 5)) {
            throw ValidationException.forField("clarity", "Clarity is a rating from 1 to 5.");
        }
        jdbc.update("""
                INSERT INTO resource_feedback (user_id, resource_id, helpful, clarity, comment) VALUES (:me, :r, :h, :c, :cm)
                ON CONFLICT (user_id, resource_id) DO UPDATE SET helpful = :h, clarity = :c, comment = :cm, updated_at = now()""",
                new MapSqlParameterSource("me", me).addValue("r", id).addValue("h", in.helpful()).addValue("c", in.clarity())
                        .addValue("cm", blank(in.comment())));
        if (in.helpful()) {
            jdbc.update("INSERT INTO learning_outcome_events (user_id, event_type, payload) VALUES (:me, 'RESOURCE_HELPFUL', CAST(:p AS jsonb))",
                    Map.of("me", me, "p", "{\"resourceId\":\"" + id + "\"}"));
        }
        return get(me, id);
    }

    // ---------------------------------------------------------------- recommendations

    @Transactional(readOnly = true)
    public Recommendations recommendations(UUID me, UUID conceptId, UUID goalId) {
        UserPreferences prefs = users.preferences(me);
        Map<String, ResourceRanker.Relevance> relevance = new HashMap<>();
        Map<String, String> labels = new HashMap<>();
        String studentLevel = "BEGINNER";
        String topic = "this topic";
        Set<UUID> gapConcepts = openGapConcepts(me);
        if (conceptId != null) {
            var rows = jdbc.queryForList("""
                    SELECT c.title, c.difficulty, c.unit_id, c.skill_track_id, c.goal_id, u.subject_id FROM concepts c
                    LEFT JOIN units u ON u.id = c.unit_id WHERE c.id = :c""", Map.of("c", conceptId));
            if (rows.isEmpty()) {
                throw new NotFoundException("The topic");
            }
            requireTarget(me, "CONCEPT", conceptId);
            Map<String, Object> c = rows.getFirst();
            topic = (String) c.get("title");
            int d = ((Number) c.get("difficulty")).intValue();
            studentLevel = d <= 2 ? "BEGINNER" : d == 3 ? "INTERMEDIATE" : "ADVANCED";
            put(relevance, labels, "CONCEPT", conceptId, ResourceRanker.Relevance.CONCEPT, topic);
            for (Map<String, Object> pr : jdbc.queryForList("""
                    SELECT c.id, c.title FROM concept_prerequisites cp JOIN concepts c ON c.id = cp.prerequisite_concept_id
                    WHERE cp.concept_id = :c AND (cp.added_by_user_id IS NULL OR cp.added_by_user_id = :me)""", Map.of("c", conceptId, "me", me))) {
                put(relevance, labels, "CONCEPT", (UUID) pr.get("id"), ResourceRanker.Relevance.PREREQUISITE, (String) pr.get("title"));
            }
            if (c.get("unit_id") != null) {
                put(relevance, labels, "UNIT", (UUID) c.get("unit_id"), ResourceRanker.Relevance.CONTAINER, "this unit");
                put(relevance, labels, "SUBJECT", (UUID) c.get("subject_id"), ResourceRanker.Relevance.CONTAINER, "this subject");
            }
            if (c.get("skill_track_id") != null) {
                put(relevance, labels, "SKILL_TRACK", (UUID) c.get("skill_track_id"), ResourceRanker.Relevance.CONTAINER, "this skill track");
            }
            if (c.get("goal_id") != null) {
                put(relevance, labels, "GOAL", (UUID) c.get("goal_id"), ResourceRanker.Relevance.GOAL, "your goal");
            }
        }
        if (goalId != null) {
            var rows = jdbc.queryForList("SELECT title, current_level, skill_track_id FROM learning_goals WHERE id = :g AND user_id = :me",
                    Map.of("g", goalId, "me", me));
            if (rows.isEmpty()) {
                throw new NotFoundException("The goal");
            }
            Map<String, Object> g = rows.getFirst();
            topic = (String) g.get("title");
            studentLevel = "ADVANCED".equals(g.get("current_level")) ? "ADVANCED" : "INTERMEDIATE".equals(g.get("current_level")) ? "INTERMEDIATE" : "BEGINNER";
            put(relevance, labels, "GOAL", goalId, ResourceRanker.Relevance.GOAL, topic);
            if (g.get("skill_track_id") != null) {
                put(relevance, labels, "SKILL_TRACK", (UUID) g.get("skill_track_id"), ResourceRanker.Relevance.CONTAINER, "the skill track");
            }
        }
        List<Recommendation> items = new ArrayList<>();
        if (!relevance.isEmpty()) {
            List<UUID> targetIds = relevance.keySet().stream().map(k -> UUID.fromString(k.substring(k.indexOf(':') + 1))).toList();
            var rows = jdbc.queryForList("""
                    SELECT r.id, r.title, r.level, r.language, r.teaching_style, r.owner_user_id, r.curated, r.review_status,
                           l.target_type, l.target_id
                    FROM resources r JOIN resource_links l ON l.resource_id = r.id
                    WHERE l.target_id = ANY(CAST(:ids AS uuid[])) AND r.review_status <> 'RETIRED'
                      AND ((r.curated AND r.owner_user_id IS NULL) OR r.owner_user_id = :me)""",
                    new MapSqlParameterSource("ids", "{" + String.join(",", targetIds.stream().map(UUID::toString).toList()) + "}").addValue("me", me));
            Map<UUID, Map<String, Object>> best = new LinkedHashMap<>();
            Map<UUID, ResourceRanker.Relevance> bestRel = new HashMap<>();
            Map<UUID, String> bestLabel = new HashMap<>();
            Map<UUID, Boolean> gapHit = new HashMap<>();
            for (Map<String, Object> r : rows) {
                String key = r.get("target_type") + ":" + r.get("target_id");
                ResourceRanker.Relevance rel = relevance.get(key);
                if (rel == null) {
                    continue;
                }
                UUID rid = (UUID) r.get("id");
                best.putIfAbsent(rid, r);
                if (bestRel.get(rid) == null || rel.weight > bestRel.get(rid).weight) {
                    bestRel.put(rid, rel);
                    bestLabel.put(rid, labels.get(key));
                }
                if ("CONCEPT".equals(r.get("target_type")) && gapConcepts.contains((UUID) r.get("target_id"))) {
                    gapHit.put(rid, true);
                }
            }
            Map<UUID, int[]> others = feedbackCounts(me, best.keySet());
            Map<UUID, Object[]> mine = myFeedback(me, best.keySet());
            List<ResourceRanker.Candidate> cands = new ArrayList<>();
            for (var e : best.entrySet()) {
                Map<String, Object> r = e.getValue();
                int[] o = others.getOrDefault(e.getKey(), new int[] {0, 0});
                Object[] m = mine.get(e.getKey());
                cands.add(new ResourceRanker.Candidate(e.getKey(), (String) r.get("title"), (String) r.get("level"), (String) r.get("language"),
                        styles(r.get("teaching_style")), bestRel.get(e.getKey()), bestLabel.get(e.getKey()), me.equals(r.get("owner_user_id")),
                        m == null ? null : (Boolean) m[0], m == null ? null : (Integer) m[1], o[0], o[1], gapHit.containsKey(e.getKey()),
                        (Boolean) r.get("curated"), (String) r.get("review_status")));
            }
            var ctx = new ResourceRanker.Context(studentLevel, prefs.preferredLanguage(), prefs.prefersVisuals(), prefs.explanationStyle().name());
            Map<UUID, Dto> dtos = new HashMap<>();
            dtos(me, jdbcResources(me, best.keySet())).forEach(d -> dtos.put(d.id(), d));
            for (var s : ResourceRanker.rank(cands, ctx)) {
                items.add(new Recommendation(dtos.get(s.candidate().id()), s.score(), s.reasons()));
            }
        }
        return new Recommendations(items.stream().limit(8).toList(), searchSuggestions(me, topic, studentLevel, prefs, conceptId != null || goalId != null),
                gateway.available());
    }

    /** AI-assisted: search queries only, rendered as search links and never presented as verified resources. */
    private List<SearchSuggestion> searchSuggestions(UUID me, String topic, String level, UserPreferences prefs, boolean haveTopic) {
        if (!haveTopic || !gateway.available()) {
            return List.of();
        }
        record Q(String query, String type, String why) {}
        record Out(List<Q> queries) {}
        try {
            String style = prefs.prefersVisuals() ? "visual" : "text-based";
            String system = prompts.render("resource_search", Map.of("topic", topic, "level", level.toLowerCase(), "style", style));
            Out out = gateway.completeJson(AiRequest.of(AiFeature.MAPPING, me, AiRequest.Tier.FAST, system, "Suggest search queries.", 500, true), Out.class);
            List<SearchSuggestion> list = new ArrayList<>();
            for (Q q : out.queries() == null ? List.<Q>of() : out.queries()) {
                if (q.query() == null || q.query().isBlank() || list.size() == 4) {
                    continue;
                }
                String query = q.query().strip().substring(0, Math.min(120, q.query().strip().length()));
                String type = q.type() != null && TYPES.contains(q.type()) ? q.type() : "WEBSITE";
                String base = "VIDEO".equals(type) ? "https://www.youtube.com/results?search_query=" : "https://www.google.com/search?q=";
                list.add(new SearchSuggestion(query, type, q.why() == null ? "" : q.why().strip().substring(0, Math.min(200, q.why().strip().length())),
                        base + URLEncoder.encode(query, StandardCharsets.UTF_8)));
            }
            return list;
        } catch (AiUnavailableException e) {
            return List.of();
        }
    }

    // ---------------------------------------------------------------- helpers

    private void put(Map<String, ResourceRanker.Relevance> relevance, Map<String, String> labels, String type, UUID id,
                     ResourceRanker.Relevance rel, String label) {
        String key = type + ":" + id;
        if (!relevance.containsKey(key) || relevance.get(key).weight < rel.weight) {
            relevance.put(key, rel);
            labels.put(key, label);
        }
    }

    private Set<UUID> openGapConcepts(UUID me) {
        Set<UUID> out = new HashSet<>();
        jdbc.query("""
                SELECT confirmed_gap_concept_id AS c, unnest(suspected_prerequisite_ids) AS s FROM gap_diagnoses
                WHERE user_id = :me AND status IN ('IN_PROGRESS', 'GAP_FOUND')""", Map.of("me", me), rs -> {
            if (rs.getObject("c") != null) {
                out.add((UUID) rs.getObject("c"));
            }
            out.add((UUID) rs.getObject("s"));
        });
        return out;
    }

    @SuppressWarnings("unchecked")
    private static Set<String> styles(Object arr) {
        try {
            return arr == null ? Set.of() : Set.of((String[]) ((java.sql.Array) arr).getArray());
        } catch (java.sql.SQLException e) {
            return Set.of();
        }
    }

    private Map<UUID, int[]> feedbackCounts(UUID me, Set<UUID> ids) {
        Map<UUID, int[]> out = new HashMap<>();
        jdbc.query("""
                SELECT resource_id, count(*) FILTER (WHERE helpful)::int AS h, count(*) FILTER (WHERE NOT helpful)::int AS n
                FROM resource_feedback WHERE resource_id = ANY(CAST(:ids AS uuid[])) AND user_id <> :me GROUP BY resource_id""",
                new MapSqlParameterSource("ids", uuidArray(ids)).addValue("me", me),
                rs -> {
                    out.put((UUID) rs.getObject("resource_id"), new int[] {rs.getInt("h"), rs.getInt("n")});
                });
        return out;
    }

    private Map<UUID, Object[]> myFeedback(UUID me, Set<UUID> ids) {
        Map<UUID, Object[]> out = new HashMap<>();
        jdbc.query("SELECT resource_id, helpful, clarity FROM resource_feedback WHERE user_id = :me AND resource_id = ANY(CAST(:ids AS uuid[]))",
                new MapSqlParameterSource("ids", uuidArray(ids)).addValue("me", me), rs -> {
                    int c = rs.getInt("clarity");
                    out.put((UUID) rs.getObject("resource_id"), new Object[] {rs.getBoolean("helpful"), rs.wasNull() ? null : c});
                });
        return out;
    }

    private static String uuidArray(Set<UUID> ids) {
        return "{" + String.join(",", ids.stream().map(UUID::toString).toList()) + "}";
    }

    private List<Map<String, Object>> jdbcResources(UUID me, Set<UUID> ids) {
        return jdbc.queryForList("SELECT * FROM resources WHERE id = ANY(CAST(:ids AS uuid[]))", new MapSqlParameterSource("ids", uuidArray(ids)));
    }

    /** Own resource or an active curated one (never someone else's private resource). */
    private Map<String, Object> visible(UUID me, UUID id) {
        var rows = jdbc.queryForList("""
                SELECT * FROM resources WHERE id = :id AND (owner_user_id = :me OR (curated AND review_status <> 'RETIRED'))""",
                Map.of("id", id, "me", me));
        if (rows.isEmpty()) {
            throw new NotFoundException("The resource");
        }
        return rows.getFirst();
    }

    private Map<String, Object> owned(UUID me, UUID id) {
        var rows = jdbc.queryForList("SELECT * FROM resources WHERE id = :id AND owner_user_id = :me", Map.of("id", id, "me", me));
        if (rows.isEmpty()) {
            throw new NotFoundException("The resource");
        }
        return rows.getFirst();
    }

    private List<Dto> dtos(UUID me, List<Map<String, Object>> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Set<UUID> ids = new HashSet<>();
        rows.forEach(r -> ids.add((UUID) r.get("id")));
        Map<UUID, List<Link>> links = new HashMap<>();
        jdbc.query("""
                SELECT l.id, l.resource_id, l.target_type, l.target_id, l.domain, coalesce(s.name, un.title, c.title, g.title, t.title) AS title
                FROM resource_links l
                LEFT JOIN subjects s ON l.target_type = 'SUBJECT' AND s.id = l.target_id
                LEFT JOIN units un ON l.target_type = 'UNIT' AND un.id = l.target_id
                LEFT JOIN concepts c ON l.target_type = 'CONCEPT' AND c.id = l.target_id
                LEFT JOIN learning_goals g ON l.target_type = 'GOAL' AND g.id = l.target_id
                LEFT JOIN skill_tracks t ON l.target_type = 'SKILL_TRACK' AND t.id = l.target_id
                WHERE l.resource_id = ANY(CAST(:ids AS uuid[])) ORDER BY l.created_at""", new MapSqlParameterSource("ids", uuidArray(ids)), rs -> {
            links.computeIfAbsent((UUID) rs.getObject("resource_id"), k -> new ArrayList<>()).add(new Link((UUID) rs.getObject("id"),
                    rs.getString("target_type"), (UUID) rs.getObject("target_id"), rs.getString("domain"), rs.getString("title")));
        });
        Map<UUID, int[]> others = feedbackCounts(me, ids);
        Map<UUID, Object[]> mine = myFeedback(me, ids);
        List<Dto> out = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            UUID id = (UUID) r.get("id");
            int[] o = others.getOrDefault(id, new int[] {0, 0});
            Object[] m = mine.get(id);
            out.add(new Dto(id, (String) r.get("resource_type"), (String) r.get("title"), (String) r.get("url"), (UUID) r.get("document_id"),
                    (String) r.get("provider_name"), (String) r.get("description"), (String) r.get("language"), (String) r.get("level"),
                    List.copyOf(styles(r.get("teaching_style"))), (Boolean) r.get("curated"), me.equals(r.get("owner_user_id")),
                    (String) r.get("review_status"), links.getOrDefault(id, List.of()), m == null ? null : (Boolean) m[0],
                    m == null ? null : (Integer) m[1], o[0], o[1], ((Number) r.get("version")).intValue()));
        }
        return out;
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
