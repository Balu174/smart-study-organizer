package com.smartstudy.academic;

import static org.assertj.core.api.Assertions.assertThat;

import com.smartstudy.academic.CurriculumMatcher.MatchKind;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The confirmed matching rule: university + programme + regulation + semester + academic year. */
class CurriculumMatcherTest {

    final UUID student = UUID.randomUUID();
    final UUID otherStudent = UUID.randomUUID();
    final UUID college = UUID.randomUUID();
    final UUID university = UUID.randomUUID();
    final UUID programme = UUID.randomUUID();
    final UUID r2023 = UUID.randomUUID();
    final UUID r2019 = UUID.randomUUID();

    AcademicProfile profile(UUID regulation) {
        return new AcademicProfile(UUID.randomUUID(), student, college, university, programme, regulation, regulation != null,
                1, 1, "2026-27", null, 1);
    }

    Curriculum curriculum(UUID regulation, int semester, String year, String status, String visibility, UUID owner) {
        return new Curriculum(UUID.randomUUID(), UUID.randomUUID(), university, programme, regulation, "R", semester, year, 1,
                status, visibility, owner, null, 0, false, Instant.now());
    }

    @Test
    void exactMatchOnlyWhenAllFiveValuesAgree() {
        var same = curriculum(r2023, 1, "2026-27", "STUDENT_UPLOADED", "SHARED", otherStudent);
        var otherRegulation = curriculum(r2019, 1, "2026-27", "OFFICIAL_VERIFIED", "OFFICIAL", null);
        var otherSemester = curriculum(r2023, 2, "2026-27", "OFFICIAL_VERIFIED", "OFFICIAL", null);
        var otherYear = curriculum(r2023, 1, "2025-26", "OFFICIAL_VERIFIED", "OFFICIAL", null);
        var matches = CurriculumMatcher.match(profile(r2023), List.of(same, otherRegulation, otherSemester, otherYear));
        assertThat(matches).extracting(m -> m.curriculum().id()).containsExactly(same.id());
        assertThat(matches.get(0).kind()).isEqualTo(MatchKind.EXACT);
    }

    @Test
    void someoneElsesPrivateSyllabusAndOutdatedVersionsNeverMatch() {
        var privateOfOther = curriculum(r2023, 1, "2026-27", "STUDENT_UPLOADED", "PRIVATE", otherStudent);
        var outdated = curriculum(r2023, 1, "2026-27", "OUTDATED", "OFFICIAL", null);
        var mine = curriculum(r2023, 1, "2026-27", "STUDENT_UPLOADED", "PRIVATE", student);
        assertThat(CurriculumMatcher.match(profile(r2023), List.of(privateOfOther, outdated, mine)))
                .extracting(m -> m.curriculum().id()).containsExactly(mine.id());
    }

    @Test
    void unknownRegulationNeedsExplicitConfirmationAndOfficialRanksFirst() {
        var student = curriculum(r2023, 1, "2026-27", "STUDENT_UPLOADED", "SHARED", otherStudent);
        var official = curriculum(r2019, 1, "2026-27", "OFFICIAL_VERIFIED", "OFFICIAL", null);
        var matches = CurriculumMatcher.match(profile(null), List.of(student, official));
        assertThat(matches).allMatch(m -> m.kind() == MatchKind.NEEDS_REGULATION_CONFIRMATION);
        assertThat(matches.get(0).curriculum().id()).isEqualTo(official.id());
    }

    @Test
    void aDifferentUniversityNeverMatches() {
        var elsewhere = new Curriculum(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), programme, r2023, "R", 1,
                "2026-27", 1, "OFFICIAL_VERIFIED", "OFFICIAL", null, null, 0, false, Instant.now());
        assertThat(CurriculumMatcher.match(profile(r2023), List.of(elsewhere))).isEmpty();
    }
}
