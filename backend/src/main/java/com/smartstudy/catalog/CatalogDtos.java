package com.smartstudy.catalog;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** Request and response records for the shared catalogue (universities, colleges, programmes, regulations). */
public final class CatalogDtos {
    private CatalogDtos() {}

    /**
     * One catalogue entry as the student sees it. {@code verified=false} entries are shown with a
     * "Student added — not verified yet" label; {@code sample=true} entries are demo data.
     */
    public record InstitutionDto(UUID id, String name, String type, String city, String state, UUID parentUniversityId,
                                 String parentUniversityName, boolean verified, boolean addedByMe, boolean sample) {}

    public record ProgrammeDto(UUID id, UUID institutionId, String name, String level, int durationSemesters,
                               boolean verified, boolean addedByMe, boolean sample) {}

    public record RegulationDto(UUID id, UUID programmeId, String code, String effectiveFromAcademicYear,
                                String description, boolean verified, boolean addedByMe, boolean sample) {}

    public record NewInstitution(
            @NotBlank(message = "Enter the name.") @Size(max = 200) String name,
            @NotNull @Pattern(regexp = "UNIVERSITY|AFFILIATED_COLLEGE|AUTONOMOUS_COLLEGE|BOARD", message = "Choose a type.") String type,
            @Size(max = 100) String city,
            @Size(max = 100) String state,
            UUID parentUniversityId) {}

    public record NewProgramme(
            @NotNull UUID institutionId,
            @NotBlank(message = "Enter the programme name, e.g. B.Com.") @Size(max = 200) String name,
            @NotNull @Pattern(regexp = "UG|PG|DIPLOMA", message = "Choose UG, PG or Diploma.") String level,
            @Min(value = 1, message = "At least 1 semester.") @Max(value = 16, message = "At most 16 semesters.") int durationSemesters) {}

    public record NewRegulation(
            @NotNull UUID programmeId,
            @NotBlank(message = "Enter the regulation code, e.g. R2023.") @Size(max = 40) String code,
            @Pattern(regexp = "^$|[0-9]{4}-[0-9]{2}", message = "Use the format 2025-26.") String effectiveFromAcademicYear,
            @Size(max = 500) String description) {}
}
