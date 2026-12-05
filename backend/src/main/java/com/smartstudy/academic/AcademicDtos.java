package com.smartstudy.academic;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class AcademicDtos {
    private AcademicDtos() {}

    public record ProfileInput(
            @NotNull(message = "Choose your college or university.") UUID institutionId,
            @NotNull(message = "Choose your programme.") UUID programmeId,
            UUID regulationId,
            @Min(value = 1, message = "Year must be 1 or more.") @Max(value = 8) int currentYear,
            @Min(value = 1, message = "Semester must be 1 or more.") @Max(value = 16) int currentSemester,
            @NotNull @Pattern(regexp = "[0-9]{4}-[0-9]{2}", message = "Use the format 2025-26.") String academicYear,
            @Size(max = 2000) String examPatternNotes) {}

    public record ProfileDto(UUID id, UUID institutionId, String institutionName, String institutionType,
                             UUID universityId, String universityName, UUID programmeId, String programmeName,
                             UUID regulationId, String regulationCode, boolean regulationConfirmed, int currentYear,
                             int currentSemester, String academicYear, String examPatternNotes, boolean catalogueVerified,
                             boolean sample, int version) {}

    /** A curriculum as shown in lists, always with its verification status. */
    public record CurriculumDto(UUID id, String regulationCode, int semesterNo, String academicYear, int version,
                                String verificationStatus, String visibility, boolean mine, int confirmationsCount,
                                long subjectCount, List<String> subjectNames, boolean sample, Instant updatedAt) {}

    public record MatchDto(CurriculumDto curriculum, String matchKind) {}

    public record UseCurriculumInput(boolean confirmRegulation) {}
}
