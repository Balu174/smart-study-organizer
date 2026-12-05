package com.smartstudy.catalog;

import com.smartstudy.catalog.CatalogDtos.InstitutionDto;
import com.smartstudy.catalog.CatalogDtos.ProgrammeDto;
import com.smartstudy.catalog.CatalogDtos.RegulationDto;
import com.smartstudy.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/catalog")
@Tag(name = "Catalogue", description = "Universities, colleges, programmes and regulations")
public class CatalogController {

    private final CatalogService service;
    private final CurrentUser currentUser;

    public CatalogController(CatalogService service, CurrentUser currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @GetMapping("/institutions")
    @Operation(summary = "Type-ahead search (verified, sample and your own entries)")
    public List<InstitutionDto> institutions(@RequestParam(required = false) String q, @RequestParam(required = false) String type) {
        return service.searchInstitutions(currentUser.id(), q, type);
    }

    @PostMapping("/institutions")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a missing university or college (unverified until an admin reviews it)")
    public InstitutionDto addInstitution(@Valid @RequestBody CatalogDtos.NewInstitution body) {
        return service.addInstitution(currentUser.id(), body);
    }

    @GetMapping("/institutions/{id}/programmes")
    public List<ProgrammeDto> programmes(@PathVariable UUID id) {
        return service.programmes(currentUser.id(), id);
    }

    @PostMapping("/programmes")
    @ResponseStatus(HttpStatus.CREATED)
    public ProgrammeDto addProgramme(@Valid @RequestBody CatalogDtos.NewProgramme body) {
        return service.addProgramme(currentUser.id(), body);
    }

    @GetMapping("/programmes/{id}/regulations")
    public List<RegulationDto> regulations(@PathVariable UUID id) {
        return service.regulations(currentUser.id(), id);
    }

    @PostMapping("/regulations")
    @ResponseStatus(HttpStatus.CREATED)
    public RegulationDto addRegulation(@Valid @RequestBody CatalogDtos.NewRegulation body) {
        return service.addRegulation(currentUser.id(), body);
    }
}
