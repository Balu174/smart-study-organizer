package com.smartstudy.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.smartstudy.seed.SeedLoader.Concept;
import com.smartstudy.seed.SeedLoader.Milestone;
import com.smartstudy.seed.SeedLoader.Project;
import com.smartstudy.seed.SeedLoader.SeedFile;
import com.smartstudy.seed.SeedLoader.Track;
import java.io.InputStream;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.json.JsonMapper;

class SeedLoaderTest {

    static Concept c(String key, String... pre) {
        return new Concept(key, key, "PROCEDURAL", 30, 2, List.of(pre), "summary");
    }

    static Track track(List<Concept> concepts, List<Project> projects) {
        return new Track("t", "T", "PROGRAMMING", "Beginner", true, "d", concepts, projects);
    }

    @Test
    void shippedSeedFileIsValid() throws Exception {
        SeedFile f;
        try (InputStream in = new ClassPathResource("seed/skill-tracks.json").getInputStream()) {
            f = JsonMapper.builder().build().readValue(in, SeedFile.class);
        }
        f.tracks().forEach(SeedLoader::validate);
        Track python = f.tracks().stream().filter(t -> t.key().equals("python-fundamentals")).findFirst().orElseThrow();
        assertThat(python.concepts()).hasSize(12);
        assertThat(python.projects()).singleElement().satisfies(p -> assertThat(p.milestones()).hasSize(3));
        Track excel = f.tracks().stream().filter(t -> t.key().equals("excel-for-finance")).findFirst().orElseThrow();
        assertThat(excel.concepts()).hasSizeBetween(5, 6);
        assertThat(f.tracks().stream().filter(Track::curated).allMatch(t -> !t.projects().isEmpty())).isTrue();
        // catalogue entries carry descriptions only: no invented lessons or topics
        assertThat(f.tracks().stream().filter(t -> !t.curated()))
                .isNotEmpty().allMatch(t -> (t.concepts() == null || t.concepts().isEmpty()) && t.description() != null);
    }

    @Test
    void rejectsCyclesUnknownPrerequisitesAndUnknownMilestoneConcepts() {
        assertThatThrownBy(() -> SeedLoader.validate(track(List.of(c("a", "b"), c("b", "a")), List.of())))
                .hasMessageContaining("cycle");
        assertThatThrownBy(() -> SeedLoader.validate(track(List.of(c("a", "zzz")), List.of())))
                .hasMessageContaining("Unknown prerequisite");
        assertThatThrownBy(() -> SeedLoader.validate(track(List.of(c("a"), c("a")), List.of())))
                .hasMessageContaining("Duplicate");
        Project p = new Project("p", "P", "d", List.of(new Milestone("M", 60, "d", List.of("x"), List.of("nope"))));
        assertThatThrownBy(() -> SeedLoader.validate(track(List.of(c("a")), List.of(p))))
                .hasMessageContaining("unknown concept");
    }
}
