package com.smartstudy.academic;

import java.util.UUID;

/** The student's current college situation. One active profile per student. */
public record AcademicProfile(UUID id, UUID userId, UUID institutionId, UUID universityId, UUID programmeId,
                              UUID regulationId, boolean regulationConfirmed, int currentYear, int currentSemester,
                              String academicYear, String examPatternNotes, int version) {}
