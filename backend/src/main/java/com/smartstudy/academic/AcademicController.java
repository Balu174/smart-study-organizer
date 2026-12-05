package com.smartstudy.academic;

import com.smartstudy.academic.AcademicDtos.CurriculumDto;
import com.smartstudy.academic.AcademicDtos.MatchDto;
import com.smartstudy.academic.AcademicDtos.ProfileDto;
import com.smartstudy.academic.SyllabusDtos.SubjectDetail;
import com.smartstudy.academic.SyllabusDtos.SubjectSummary;
import com.smartstudy.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/academic")
@Tag(name = "Academic profile and syllabus")
public class AcademicController {

    private final AcademicProfileService profiles;
    private final SyllabusService syllabus;
    private final CurrentUser currentUser;

    public AcademicController(AcademicProfileService profiles, SyllabusService syllabus, CurrentUser currentUser) {
        this.profiles = profiles;
        this.syllabus = syllabus;
        this.currentUser = currentUser;
    }

    @GetMapping("/profile")
    @Operation(summary = "Your active academic profile (204 if not set up yet)")
    public ResponseEntity<ProfileDto> profile() {
        return profiles.get(currentUser.id()).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PutMapping("/profile")
    public ProfileDto saveProfile(@Valid @RequestBody AcademicDtos.ProfileInput body,
                                  @RequestHeader(value = "If-Match", required = false) Integer version) {
        return profiles.save(currentUser.id(), body, version);
    }

    @GetMapping("/curricula/matches")
    @Operation(summary = "Syllabi that match your profile exactly (or need your regulation confirmed)")
    public List<MatchDto> matches() {
        return profiles.matches(currentUser.id());
    }

    @GetMapping("/curricula/mine")
    public List<CurriculumDto> myCurricula() {
        return profiles.mine(currentUser.id());
    }

    @PostMapping("/curricula/{id}/use")
    public CurriculumDto use(@PathVariable UUID id, @RequestBody(required = false) AcademicDtos.UseCurriculumInput body) {
        return profiles.use(currentUser.id(), id, body != null && body.confirmRegulation());
    }

    @DeleteMapping("/curricula/{id}/use")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void stopUsing(@PathVariable UUID id) {
        profiles.stopUsing(currentUser.id(), id);
    }

    @PostMapping("/curricula")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Start your own (private) syllabus for manual entry")
    public CurriculumDto createOwn() {
        return profiles.createOwn(currentUser.id());
    }

    @GetMapping("/subjects")
    public List<SubjectSummary> subjects() {
        return syllabus.mySubjects(currentUser.id());
    }

    @PostMapping("/curricula/{id}/subjects")
    @ResponseStatus(HttpStatus.CREATED)
    public SubjectDetail addSubject(@PathVariable UUID id, @Valid @RequestBody SyllabusDtos.SubjectInput body) {
        return syllabus.addSubject(currentUser.id(), id, body);
    }

    @GetMapping("/subjects/{id}")
    public SubjectDetail subject(@PathVariable UUID id) {
        return syllabus.subject(currentUser.id(), id);
    }

    @PutMapping("/subjects/{id}")
    public SubjectDetail updateSubject(@PathVariable UUID id, @Valid @RequestBody SyllabusDtos.SubjectInput body) {
        return syllabus.updateSubject(currentUser.id(), id, body);
    }

    @DeleteMapping("/subjects/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSubject(@PathVariable UUID id) {
        syllabus.deleteSubject(currentUser.id(), id);
    }

    @PostMapping("/subjects/{id}/units")
    @ResponseStatus(HttpStatus.CREATED)
    public SubjectDetail addUnit(@PathVariable UUID id, @Valid @RequestBody SyllabusDtos.UnitInput body) {
        return syllabus.addUnit(currentUser.id(), id, body);
    }

    @PutMapping("/units/{id}")
    public SubjectDetail updateUnit(@PathVariable UUID id, @Valid @RequestBody SyllabusDtos.UnitInput body) {
        return syllabus.updateUnit(currentUser.id(), id, body);
    }

    @DeleteMapping("/units/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteUnit(@PathVariable UUID id) {
        syllabus.deleteUnit(currentUser.id(), id);
    }

    @PostMapping("/units/{id}/topics")
    @ResponseStatus(HttpStatus.CREATED)
    public SubjectDetail addTopic(@PathVariable UUID id, @Valid @RequestBody SyllabusDtos.TopicInput body) {
        return syllabus.addTopic(currentUser.id(), id, body);
    }

    @PutMapping("/topics/{id}")
    public SubjectDetail updateTopic(@PathVariable UUID id, @Valid @RequestBody SyllabusDtos.TopicInput body) {
        return syllabus.updateTopic(currentUser.id(), id, body);
    }

    @DeleteMapping("/topics/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTopic(@PathVariable UUID id) {
        syllabus.deleteTopic(currentUser.id(), id);
    }

    @PostMapping("/topics/{id}/prerequisites")
    public SubjectDetail addPrerequisite(@PathVariable UUID id, @RequestBody SyllabusDtos.PrerequisiteInput body) {
        return syllabus.addPrerequisite(currentUser.id(), id, body.prerequisiteId());
    }

    @DeleteMapping("/topics/{id}/prerequisites/{prerequisiteId}")
    public SubjectDetail removePrerequisite(@PathVariable UUID id, @PathVariable UUID prerequisiteId) {
        return syllabus.removePrerequisite(currentUser.id(), id, prerequisiteId);
    }
}
