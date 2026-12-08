package com.smartstudy.seed;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Loads the small curated resource catalogue from {@code seed/resources.json}. Every entry starts as NEEDS_REVIEW and
 * carries the author's honest note about what was and was not checked. Idempotent (matched by stable key); an admin's
 * later review status is never overwritten.
 */
@Component
@Order(30)
public class ResourceSeedLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ResourceSeedLoader.class);

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonMapper mapper;

    public ResourceSeedLoader(NamedParameterJdbcTemplate jdbc, JsonMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws IOException {
        JsonNode file;
        try (InputStream in = new ClassPathResource("seed/resources.json").getInputStream()) {
            file = mapper.readTree(in);
        }
        int n = 0;
        for (JsonNode r : file.path("resources")) {
            String styles = "{" + String.join(",", r.path("styles").valueStream().map(JsonNode::asString).toList()) + "}";
            var ids = jdbc.queryForList("""
                    INSERT INTO resources (resource_type, title, url, provider_name, description, language, level, teaching_style, curated,
                                           review_status, verified_by_author_note, stable_key)
                    VALUES (:t, :ti, :u, :p, :d, 'en', :l, CAST(:s AS text[]), true, 'NEEDS_REVIEW', :n, :k)
                    ON CONFLICT (stable_key) DO UPDATE SET title = EXCLUDED.title, url = EXCLUDED.url, provider_name = EXCLUDED.provider_name,
                        description = EXCLUDED.description, level = EXCLUDED.level, teaching_style = EXCLUDED.teaching_style,
                        verified_by_author_note = EXCLUDED.verified_by_author_note, updated_at = now()
                    RETURNING id""", new MapSqlParameterSource("t", r.path("type").asString()).addValue("ti", r.path("title").asString())
                            .addValue("u", r.path("url").asString()).addValue("p", r.path("provider").asString())
                            .addValue("d", r.path("description").asString()).addValue("l", r.path("level").asString())
                            .addValue("s", styles).addValue("n", r.path("note").asString()).addValue("k", r.path("key").asString()));
            Object id = ids.getFirst().get("id");
            String trackKey = r.path("trackKey").asString("");
            if (!trackKey.isEmpty()) {
                jdbc.update("""
                        INSERT INTO resource_links (resource_id, target_type, target_id, domain)
                        SELECT :r, 'SKILL_TRACK', id, 'SKILL' FROM skill_tracks WHERE stable_key = :k
                        ON CONFLICT DO NOTHING""", Map.of("r", id, "k", trackKey));
            }
            n++;
        }
        log.info("Curated resources loaded: {} (all NEEDS_REVIEW until an admin reviews them)", n);
    }
}
