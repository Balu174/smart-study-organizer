package com.smartstudy.catalog;

import com.smartstudy.catalog.CatalogDtos.InstitutionDto;
import com.smartstudy.catalog.CatalogDtos.ProgrammeDto;
import com.smartstudy.catalog.CatalogDtos.RegulationDto;
import com.smartstudy.common.exception.ConflictException;
import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.exception.ValidationException;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Search and "add a missing one" for the shared catalogue. Student-added entries start unverified. */
@Service
public class CatalogService {

    private final CatalogRepository repo;

    public CatalogService(CatalogRepository repo) {
        this.repo = repo;
    }

    public List<InstitutionDto> searchInstitutions(UUID userId, String q, String type) {
        if (type != null && !type.matches("UNIVERSITY|AFFILIATED_COLLEGE|AUTONOMOUS_COLLEGE|BOARD")) {
            throw ValidationException.forField("type", "Unknown institution type.");
        }
        return repo.searchInstitutions(userId, q, type, 20);
    }

    @Transactional
    public InstitutionDto addInstitution(UUID userId, CatalogDtos.NewInstitution body) {
        if (repo.institutionNameTakenForUser(userId, body.name())) {
            throw new ConflictException("ALREADY_EXISTS", "This institution is already in the list. Search for it instead.");
        }
        if (body.parentUniversityId() != null) {
            var parent = repo.findInstitution(userId, body.parentUniversityId())
                    .orElseThrow(() -> new NotFoundException("The university"));
            if (!"UNIVERSITY".equals(parent.type()) && !"BOARD".equals(parent.type())) {
                throw ValidationException.forField("parentUniversityId", "Choose a university or board as the parent.");
            }
        }
        UUID id = repo.insertInstitution(userId, body);
        return repo.findInstitution(userId, id).orElseThrow();
    }

    public InstitutionDto institution(UUID userId, UUID id) {
        return repo.findInstitution(userId, id).orElseThrow(() -> new NotFoundException("The institution"));
    }

    public List<ProgrammeDto> programmes(UUID userId, UUID institutionId) {
        institution(userId, institutionId);
        return repo.programmes(userId, institutionId);
    }

    @Transactional
    public ProgrammeDto addProgramme(UUID userId, CatalogDtos.NewProgramme body) {
        institution(userId, body.institutionId());
        boolean exists = repo.programmes(userId, body.institutionId()).stream()
                .anyMatch(p -> p.name().equalsIgnoreCase(body.name().trim()));
        if (exists) {
            throw new ConflictException("ALREADY_EXISTS", "This programme is already listed for that institution.");
        }
        return repo.findProgramme(userId, repo.insertProgramme(userId, body)).orElseThrow();
    }

    public ProgrammeDto programme(UUID userId, UUID id) {
        return repo.findProgramme(userId, id).orElseThrow(() -> new NotFoundException("The programme"));
    }

    public List<RegulationDto> regulations(UUID userId, UUID programmeId) {
        programme(userId, programmeId);
        return repo.regulations(userId, programmeId);
    }

    @Transactional
    public RegulationDto addRegulation(UUID userId, CatalogDtos.NewRegulation body) {
        programme(userId, body.programmeId());
        boolean exists = repo.regulations(userId, body.programmeId()).stream()
                .anyMatch(r -> r.code().equalsIgnoreCase(body.code().trim()));
        if (exists) {
            throw new ConflictException("ALREADY_EXISTS", "This regulation code is already listed.");
        }
        return repo.findRegulation(userId, repo.insertRegulation(userId, body)).orElseThrow();
    }

    public RegulationDto regulation(UUID userId, UUID id) {
        return repo.findRegulation(userId, id).orElseThrow(() -> new NotFoundException("The regulation"));
    }
}
