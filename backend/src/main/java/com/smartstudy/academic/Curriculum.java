package com.smartstudy.academic;

import java.time.Instant;
import java.util.UUID;

/** One semester's syllabus for one programme (and regulation) at one university/college. */
public record Curriculum(UUID id, UUID institutionId, UUID universityId, UUID programmeId, UUID regulationId,
                         String regulationCode, int semesterNo, String academicYear, int version,
                         String verificationStatus, String visibility, UUID ownerUserId, UUID sourceDocumentId,
                         int confirmationsCount, boolean sample, Instant updatedAt) {

    /** The organisation whose syllabus this is: the university for affiliated colleges, else the institution. */
    public UUID syllabusOwnerInstitution() {
        return universityId != null ? universityId : institutionId;
    }

    public boolean ownedBy(UUID userId) {
        return userId.equals(ownerUserId);
    }

    public boolean isShared() {
        return "SHARED".equals(visibility) || "OFFICIAL".equals(visibility);
    }
}
