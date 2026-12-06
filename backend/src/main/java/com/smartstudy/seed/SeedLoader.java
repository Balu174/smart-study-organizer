package com.smartstudy.seed;

import com.smartstudy.common.graph.Dag;
import com.smartstudy.common.jdbc.JsonbSupport;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Loads the curated skill tracks, their concept graphs and project templates from {@code resources/seed/}.
 * Idempotent: everything is matched by a stable key, so running it again updates instead of duplicating.
 * A cycle in a seeded prerequisite graph stops the start-up, because it would be a content bug.
 */
@Component
@Order(10)
public class SeedLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedLoader.class);

    public record SeedFile(List<Track> tracks, List<Connection> connections) {}

    public record Connection(String key, String subjectCategory, String trackKey, String relation, String rationale) {}

    public record Track(String key, String title, String category, String level, boolean curated, String description,
                        List<Concept> concepts, List<Project> projects) {}

    public record Concept(String key, String title, String kind, int minutes, int difficulty, List<String> prerequisites,
                          String summary) {}

    public record Project(String key, String title, String description, List<Milestone> milestones) {}

    public record Milestone(String title, int minutes, String description, List<String> checklist, List<String> concepts) {}

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonMapper mapper;
    private final JsonbSupport json;

    public SeedLoader(NamedParameterJdbcTemplate jdbc, JsonMapper mapper, JsonbSupport json) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.json = json;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws IOException {
        SeedFile file;
        try (InputStream in = new ClassPathResource("seed/skill-tracks.json").getInputStream()) {
            file = mapper.readValue(in, SeedFile.class);
        }
        int concepts = 0;
        for (Track t : file.tracks()) {
            validate(t);
            UUID trackId = jdbc.queryForObject("""
                    INSERT INTO skill_tracks (stable_key, title, category, description, level, curated, has_curated_content)
                    VALUES (:k, :t, :c, :d, :l, :cur, false)
                    ON CONFLICT (stable_key) DO UPDATE SET title = EXCLUDED.title, category = EXCLUDED.category,
                        description = EXCLUDED.description, level = EXCLUDED.level, curated = EXCLUDED.curated, updated_at = now()
                    RETURNING id""",
                    new MapSqlParameterSource("k", t.key()).addValue("t", t.title()).addValue("c", t.category())
                            .addValue("d", t.description()).addValue("l", t.level()).addValue("cur", t.curated()), UUID.class);
            Map<String, UUID> ids = new HashMap<>();
            List<Concept> list = t.concepts() == null ? List.of() : t.concepts();
            for (int i = 0; i < list.size(); i++) {
                Concept c = list.get(i);
                ids.put(c.key(), jdbc.queryForObject("""
                        INSERT INTO concepts (domain, skill_track_id, title, summary, kind, estimated_minutes, difficulty, order_index, stable_key)
                        VALUES ('SKILL', :track, :t, :s, :k, :m, :d, :o, :key)
                        ON CONFLICT (stable_key) DO UPDATE SET title = EXCLUDED.title, summary = EXCLUDED.summary, kind = EXCLUDED.kind,
                            estimated_minutes = EXCLUDED.estimated_minutes, difficulty = EXCLUDED.difficulty,
                            order_index = EXCLUDED.order_index, updated_at = now()
                        RETURNING id""",
                        new MapSqlParameterSource("track", trackId).addValue("t", c.title()).addValue("s", c.summary())
                                .addValue("k", c.kind()).addValue("m", c.minutes()).addValue("d", c.difficulty())
                                .addValue("o", i).addValue("key", c.key()), UUID.class));
                concepts++;
            }
            for (Concept c : list) {
                for (String p : c.prerequisites()) {
                    jdbc.update("""
                            INSERT INTO concept_prerequisites (concept_id, prerequisite_concept_id, strength, source, confirmed)
                            VALUES (:c, :p, 'REQUIRED', 'CURATED', true) ON CONFLICT DO NOTHING""",
                            Map.of("c", ids.get(c.key()), "p", ids.get(p)));
                }
            }
            for (Project p : t.projects() == null ? List.<Project>of() : t.projects()) {
                jdbc.update("""
                        INSERT INTO project_templates (stable_key, skill_track_id, title, description, milestones)
                        VALUES (:k, :track, :t, :d, :m)
                        ON CONFLICT (stable_key) DO UPDATE SET title = EXCLUDED.title, description = EXCLUDED.description,
                            milestones = EXCLUDED.milestones, updated_at = now()""",
                        new MapSqlParameterSource("k", p.key()).addValue("track", trackId).addValue("t", p.title())
                                .addValue("d", p.description()).addValue("m", json.toJsonb(p.milestones())));
            }
        }
        for (Connection c : file.connections() == null ? List.<Connection>of() : file.connections()) {
            jdbc.update("""
                    INSERT INTO concept_connections (academic_subject_category, skill_track_id, relation, rationale, source, stable_key)
                    SELECT :cat, t.id, :rel, :why, 'CURATED', :k FROM skill_tracks t WHERE t.stable_key = :track
                    ON CONFLICT (stable_key) DO UPDATE SET rationale = EXCLUDED.rationale, relation = EXCLUDED.relation""",
                    Map.of("cat", c.subjectCategory(), "rel", c.relation(), "why", c.rationale(), "k", c.key(), "track", c.trackKey()));
        }
        log.info("Seed content loaded: {} skill tracks, {} concepts", file.tracks().size(), concepts);
    }

    /** Unknown prerequisite keys, unknown milestone concepts or a cycle are content bugs. */
    static void validate(Track t) {
        List<Concept> list = t.concepts() == null ? List.of() : t.concepts();
        var keys = new HashSet<String>();
        list.forEach(c -> {
            if (!keys.add(c.key())) {
                throw new IllegalStateException("Duplicate concept key " + c.key() + " in track " + t.key());
            }
        });
        List<Dag.Edge<String>> edges = new ArrayList<>();
        for (Concept c : list) {
            for (String p : c.prerequisites()) {
                if (!keys.contains(p)) {
                    throw new IllegalStateException("Unknown prerequisite " + p + " for " + c.key());
                }
                edges.add(new Dag.Edge<>(c.key(), p));
            }
        }
        Dag.findCycle(keys, edges).ifPresent(cycle -> {
            throw new IllegalStateException("Prerequisite cycle in track " + t.key() + ": " + cycle);
        });
        for (Project p : t.projects() == null ? List.<Project>of() : t.projects()) {
            for (Milestone m : p.milestones()) {
                for (String c : m.concepts()) {
                    if (!keys.contains(c)) {
                        throw new IllegalStateException("Milestone " + m.title() + " links unknown concept " + c);
                    }
                }
            }
        }
    }
}
