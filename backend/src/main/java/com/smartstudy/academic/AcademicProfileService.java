package com.smartstudy.academic;

import com.smartstudy.academic.AcademicDtos.CurriculumDto;
import com.smartstudy.academic.AcademicDtos.MatchDto;
import com.smartstudy.academic.AcademicDtos.ProfileDto;
import com.smartstudy.academic.AcademicDtos.ProfileInput;
import com.smartstudy.catalog.CatalogDtos.InstitutionDto;
import com.smartstudy.catalog.CatalogDtos.ProgrammeDto;
import com.smartstudy.catalog.CatalogService;
import com.smartstudy.common.exception.ConflictException;
import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.exception.ValidationException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The student's academic profile, curriculum matching and "Use this / enter my own". */
@Service
public class AcademicProfileService {

    private final AcademicProfileRepository profiles;
    private final CurriculumRepository curricula;
    private final CurriculumAccess access;
    private final CatalogService catalog;

    public AcademicProfileService(AcademicProfileRepository profiles, CurriculumRepository curricula,
                                  CurriculumAccess access, CatalogService catalog) {
        this.profiles = profiles;
        this.curricula = curricula;
        this.access = access;
        this.catalog = catalog;
    }

    public Optional<ProfileDto> get(UUID userId) {
        return profiles.findActive(userId).map(p -> toDto(userId, p));
    }

    public Optional<AcademicProfile> findActive(UUID userId) {
        return profiles.findActive(userId);
    }

    public AcademicProfile requireActive(UUID userId) {
        return profiles.findActive(userId).orElseThrow(() -> new NotFoundException("Your academic profile"));
    }

    /**
     * Saves the profile. Changing the college, programme, semester or academic year starts a new profile
     * (the previous one is kept as history) so old syllabus links never leak into the new semester.
     */
    @Transactional
    public ProfileDto save(UUID userId, ProfileInput in, Integer expectedVersion) {
        InstitutionDto inst = catalog.institution(userId, in.institutionId());
        ProgrammeDto prog = catalog.programme(userId, in.programmeId());
        UUID universityId = switch (inst.type()) {
            case "UNIVERSITY", "BOARD" -> inst.id();
            case "AFFILIATED_COLLEGE" -> inst.parentUniversityId();
            default -> null; // autonomous colleges set their own syllabus
        };
        if (!prog.institutionId().equals(inst.id()) && !prog.institutionId().equals(universityId)) {
            throw ValidationException.forField("programmeId", "This programme does not belong to the chosen college or its university.");
        }
        if (in.regulationId() != null && !catalog.regulation(userId, in.regulationId()).programmeId().equals(prog.id())) {
            throw ValidationException.forField("regulationId", "This regulation belongs to a different programme.");
        }
        if (in.currentSemester() > prog.durationSemesters()) {
            throw ValidationException.forField("currentSemester",
                    "This programme has " + prog.durationSemesters() + " semesters.");
        }
        int maxYear = (prog.durationSemesters() + 1) / 2;
        if (in.currentYear() > maxYear) {
            throw ValidationException.forField("currentYear", "This programme lasts " + maxYear + " years.");
        }
        Optional<AcademicProfile> current = profiles.findActive(userId);
        AcademicProfile next = new AcademicProfile(current.map(AcademicProfile::id).orElse(null), userId, inst.id(), universityId,
                prog.id(), in.regulationId(), in.regulationId() != null, in.currentYear(), in.currentSemester(),
                in.academicYear(), blank(in.examPatternNotes()), current.map(AcademicProfile::version).orElse(0));
        if (current.isPresent()) {
            AcademicProfile old = current.get();
            if (expectedVersion != null && expectedVersion != old.version()) {
                throw ConflictException.versionMismatch();
            }
            boolean sameKey = Objects.equals(old.institutionId(), next.institutionId()) && old.programmeId().equals(next.programmeId())
                    && old.currentSemester() == next.currentSemester() && old.academicYear().equals(next.academicYear())
                    && Objects.equals(old.regulationId(), next.regulationId());
            if (sameKey) {
                profiles.update(next);
                return toDto(userId, profiles.findActive(userId).orElseThrow());
            }
            profiles.deactivate(userId, old.id());
        }
        profiles.insert(next);
        return toDto(userId, profiles.findActive(userId).orElseThrow());
    }

    /** Shared curricula that fit the profile under the matching rule, plus the student's own. */
    public List<MatchDto> matches(UUID userId) {
        AcademicProfile p = requireActive(userId);
        UUID owner = p.universityId() != null ? p.universityId() : p.institutionId();
        List<Curriculum> candidates = curricula.candidates(owner, p.programmeId(), p.currentSemester(), p.academicYear());
        return CurriculumMatcher.match(p, candidates).stream()
                .map(m -> new MatchDto(curriculumDto(userId, m.curriculum()), m.kind().name()))
                .toList();
    }

    /** "Use this": links a matching curriculum to the profile. Unknown regulations need explicit confirmation. */
    @Transactional
    public CurriculumDto use(UUID userId, UUID curriculumId, boolean confirmRegulation) {
        AcademicProfile p = requireActive(userId);
        UUID owner = p.universityId() != null ? p.universityId() : p.institutionId();
        CurriculumMatcher.Match match = CurriculumMatcher.match(p,
                        curricula.candidates(owner, p.programmeId(), p.currentSemester(), p.academicYear())).stream()
                .filter(m -> m.curriculum().id().equals(curriculumId)).findFirst()
                .orElseThrow(() -> new NotFoundException("A matching syllabus"));
        if (match.kind() == CurriculumMatcher.MatchKind.NEEDS_REGULATION_CONFIRMATION) {
            if (!confirmRegulation) {
                throw new ConflictException("REGULATION_CONFIRMATION_REQUIRED",
                        "Please confirm that " + regulationLabel(match.curriculum()) + " is your regulation before using this syllabus.");
            }
            if (match.curriculum().regulationId() != null) {
                profiles.confirmRegulation(userId, p.id(), match.curriculum().regulationId());
            }
        }
        curricula.link(p.id(), curriculumId);
        if (match.curriculum().isShared() && !match.curriculum().ownedBy(userId)) {
            curricula.addConfirmation(curriculumId, userId);
        }
        return curriculumDto(userId, curricula.findById(curriculumId).orElseThrow());
    }

    /** "Enter my own": an empty private curriculum for the profile, filled by manual entry or a confirmed upload. */
    @Transactional
    public CurriculumDto createOwn(UUID userId) {
        AcademicProfile p = requireActive(userId);
        UUID id = curricula.insertPrivate(userId, p, null);
        curricula.link(p.id(), id);
        return curriculumDto(userId, curricula.findById(id).orElseThrow());
    }

    /** Creates or reuses the student's own private curriculum (used when a syllabus upload is confirmed). */
    @Transactional
    public UUID ownCurriculumFor(UUID userId, UUID sourceDocumentId) {
        AcademicProfile p = requireActive(userId);
        return curricula.linkedToActiveProfile(userId).stream()
                .filter(c -> c.ownedBy(userId) && "PRIVATE".equals(c.visibility()))
                .map(Curriculum::id).findFirst()
                .orElseGet(() -> {
                    UUID id = curricula.insertPrivate(userId, p, sourceDocumentId);
                    curricula.link(p.id(), id);
                    return id;
                });
    }

    @Transactional
    public void stopUsing(UUID userId, UUID curriculumId) {
        AcademicProfile p = requireActive(userId);
        access.readable(userId, curriculumId);
        curricula.unlink(p.id(), curriculumId);
    }

    public List<CurriculumDto> mine(UUID userId) {
        return curricula.linkedToActiveProfile(userId).stream().map(c -> curriculumDto(userId, c)).toList();
    }

    public CurriculumDto curriculumDto(UUID userId, Curriculum c) {
        return new CurriculumDto(c.id(), c.regulationCode(), c.semesterNo(), c.academicYear(), c.version(),
                c.verificationStatus(), c.visibility(), c.ownedBy(userId), c.confirmationsCount(),
                curricula.subjectCount(c.id()), curricula.subjectNames(c.id()), c.sample(), c.updatedAt());
    }

    private ProfileDto toDto(UUID userId, AcademicProfile p) {
        InstitutionDto inst = catalog.institution(userId, p.institutionId());
        InstitutionDto uni = p.universityId() == null || p.universityId().equals(p.institutionId()) ? null
                : catalog.institution(userId, p.universityId());
        ProgrammeDto prog = catalog.programme(userId, p.programmeId());
        String regCode = p.regulationId() == null ? null : catalog.regulation(userId, p.regulationId()).code();
        boolean verified = inst.verified() && prog.verified();
        return new ProfileDto(p.id(), inst.id(), inst.name(), inst.type(), p.universityId(), uni == null ? null : uni.name(),
                prog.id(), prog.name(), p.regulationId(), regCode, p.regulationConfirmed(), p.currentYear(),
                p.currentSemester(), p.academicYear(), p.examPatternNotes(), verified, inst.sample(), p.version());
    }

    private static String regulationLabel(Curriculum c) {
        return c.regulationCode() == null ? "\"no regulation stated\"" : "regulation " + c.regulationCode();
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
