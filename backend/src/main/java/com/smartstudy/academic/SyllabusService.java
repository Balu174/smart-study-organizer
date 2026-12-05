package com.smartstudy.academic;

import com.smartstudy.academic.SyllabusDtos.SubjectDetail;
import com.smartstudy.academic.SyllabusDtos.SubjectSummary;
import com.smartstudy.academic.SyllabusDtos.TopicDto;
import com.smartstudy.academic.SyllabusDtos.UnitDto;
import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.common.graph.Dag;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reading and (for the owner of a private syllabus) editing subjects, units, topics and prerequisites. */
@Service
public class SyllabusService {

    private final SyllabusRepository repo;
    private final CurriculumRepository curricula;
    private final CurriculumAccess access;

    public SyllabusService(SyllabusRepository repo, CurriculumRepository curricula, CurriculumAccess access) {
        this.repo = repo;
        this.curricula = curricula;
        this.access = access;
    }

    /** Subjects of every curriculum linked to the student's active profile. */
    public List<SubjectSummary> mySubjects(UUID userId) {
        List<UUID> ids = curricula.linkedToActiveProfile(userId).stream().map(Curriculum::id).toList();
        return repo.subjects(userId, ids);
    }

    public SubjectDetail subject(UUID userId, UUID subjectId) {
        Curriculum c = access.readableBySubject(userId, subjectId);
        Map<String, Object> s = repo.subjectRow(subjectId).orElseThrow(() -> new NotFoundException("The subject"));
        List<TopicDto> topics = repo.topics(userId, subjectId);
        List<UnitDto> units = repo.unitRows(subjectId).stream().map(u -> {
            UUID unitId = (UUID) u.get("id");
            return new UnitDto(unitId, (Integer) u.get("number"), (String) u.get("title"), (Integer) u.get("order_index"),
                    topics.stream().filter(t -> t.unitId().equals(unitId)).toList());
        }).toList();
        boolean editable = c.ownedBy(userId) && "PRIVATE".equals(c.visibility());
        return new SubjectDetail(subjectId, c.id(), (String) s.get("code"), (String) s.get("name"),
                (BigDecimal) s.get("credits"), (String) s.get("subject_category"), (String) s.get("map_mode"),
                c.verificationStatus(), c.confirmationsCount(), editable, c.sample(), units);
    }

    @Transactional
    public SubjectDetail addSubject(UUID userId, UUID curriculumId, SyllabusDtos.SubjectInput in) {
        access.editable(userId, curriculumId);
        String category = in.category() == null ? "GENERAL" : in.category();
        String mode = in.mapMode() == null ? SyllabusDtos.defaultMapMode(category) : in.mapMode();
        UUID id = repo.insertSubject(curriculumId, in, category, mode);
        curricula.touch(curriculumId);
        return subject(userId, id);
    }

    @Transactional
    public SubjectDetail updateSubject(UUID userId, UUID subjectId, SyllabusDtos.SubjectInput in) {
        Curriculum c = access.editableBySubject(userId, subjectId);
        String category = in.category() == null ? "GENERAL" : in.category();
        String mode = in.mapMode() == null ? SyllabusDtos.defaultMapMode(category) : in.mapMode();
        repo.updateSubject(subjectId, in, category, mode);
        curricula.touch(c.id());
        return subject(userId, subjectId);
    }

    @Transactional
    public void deleteSubject(UUID userId, UUID subjectId) {
        Curriculum c = access.editableBySubject(userId, subjectId);
        repo.deleteSubject(subjectId);
        curricula.touch(c.id());
    }

    @Transactional
    public SubjectDetail addUnit(UUID userId, UUID subjectId, SyllabusDtos.UnitInput in) {
        access.editableBySubject(userId, subjectId);
        repo.insertUnit(subjectId, in.number(), in.title());
        return subject(userId, subjectId);
    }

    @Transactional
    public SubjectDetail updateUnit(UUID userId, UUID unitId, SyllabusDtos.UnitInput in) {
        access.editableByUnit(userId, unitId);
        repo.updateUnit(unitId, in.number(), in.title());
        return subject(userId, repo.subjectOfUnit(unitId).orElseThrow());
    }

    @Transactional
    public void deleteUnit(UUID userId, UUID unitId) {
        access.editableByUnit(userId, unitId);
        repo.deleteUnit(unitId);
    }

    @Transactional
    public SubjectDetail addTopic(UUID userId, UUID unitId, SyllabusDtos.TopicInput in) {
        Curriculum c = access.editableByUnit(userId, unitId);
        repo.insertTopic(unitId, c.ownerUserId(), in);
        return subject(userId, repo.subjectOfUnit(unitId).orElseThrow());
    }

    @Transactional
    public SubjectDetail updateTopic(UUID userId, UUID topicId, SyllabusDtos.TopicInput in) {
        access.editableByTopic(userId, topicId);
        repo.updateTopic(topicId, in);
        return subject(userId, repo.subjectOfTopic(topicId).orElseThrow());
    }

    @Transactional
    public void deleteTopic(UUID userId, UUID topicId) {
        access.editableByTopic(userId, topicId);
        repo.deleteTopic(topicId);
    }

    /** Adds "topic needs prerequisite first". Both must be in the same subject, and loops are refused. */
    @Transactional
    public SubjectDetail addPrerequisite(UUID userId, UUID topicId, UUID prerequisiteId) {
        access.editableByTopic(userId, topicId);
        UUID subjectId = repo.subjectOfTopic(topicId).orElseThrow();
        if (prerequisiteId == null || !Objects.equals(repo.subjectOfTopic(prerequisiteId).orElse(null), subjectId)) {
            throw ValidationException.forField("prerequisiteId", "Choose a topic from the same subject.");
        }
        if (Dag.wouldCreateCycle(repo.edgesForSubject(subjectId), topicId, prerequisiteId)) {
            throw ValidationException.forField("prerequisiteId",
                    "That would create a loop: the chosen topic already depends on this one.");
        }
        repo.addPrerequisite(topicId, prerequisiteId, userId);
        return subject(userId, subjectId);
    }

    @Transactional
    public SubjectDetail removePrerequisite(UUID userId, UUID topicId, UUID prerequisiteId) {
        access.editableByTopic(userId, topicId);
        repo.removePrerequisite(topicId, prerequisiteId);
        return subject(userId, repo.subjectOfTopic(topicId).orElseThrow());
    }
}
