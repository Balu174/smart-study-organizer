package com.smartstudy.academic;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * The curriculum matching rule (confirmed requirement). A curriculum may be offered to a student only when
 * university/institution + programme + regulation + semester + academic year all match. When the student does
 * not know their regulation, candidates with the same other four values are offered only with an explicit
 * "This is my regulation" confirmation, and the regulation code is shown prominently.
 * A student's own private curricula never match anyone else.
 */
public final class CurriculumMatcher {
    private CurriculumMatcher() {}

    public enum MatchKind {
        /** Every part of the key matches, including the regulation. */
        EXACT,
        /** Everything except the regulation matches because the student's regulation is unknown. */
        NEEDS_REGULATION_CONFIRMATION
    }

    public record Match(Curriculum curriculum, MatchKind kind) {}

    public static List<Match> match(AcademicProfile profile, List<Curriculum> candidates) {
        UUID syllabusOwner = profile.universityId() != null ? profile.universityId() : profile.institutionId();
        return candidates.stream()
                .filter(c -> !"OUTDATED".equals(c.verificationStatus()))
                .filter(c -> c.isShared() || c.ownedBy(profile.userId()))
                .filter(c -> syllabusOwner != null && syllabusOwner.equals(c.syllabusOwnerInstitution()))
                .filter(c -> c.programmeId().equals(profile.programmeId()))
                .filter(c -> c.semesterNo() == profile.currentSemester())
                .filter(c -> c.academicYear().equals(profile.academicYear()))
                .map(c -> classify(profile, c))
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing((Match m) -> m.kind())
                        .thenComparing(m -> rank(m.curriculum().verificationStatus()))
                        .thenComparing(m -> -m.curriculum().confirmationsCount()))
                .toList();
    }

    private static Match classify(AcademicProfile profile, Curriculum c) {
        if (profile.regulationId() != null) {
            // A known regulation must match exactly; a curriculum without a regulation cannot be assumed to fit.
            return profile.regulationId().equals(c.regulationId()) ? new Match(c, MatchKind.EXACT) : null;
        }
        return new Match(c, MatchKind.NEEDS_REGULATION_CONFIRMATION);
    }

    private static int rank(String verificationStatus) {
        return switch (verificationStatus) {
            case "OFFICIAL_VERIFIED" -> 0;
            case "STUDENT_UPLOADED" -> 1;
            default -> 2;
        };
    }
}
