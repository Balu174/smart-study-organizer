package com.smartstudy.academic;

import com.smartstudy.common.exception.ForbiddenException;
import com.smartstudy.common.exception.NotFoundException;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Central ownership rules for curriculum data. Reading needs ownership or a link from the student's profile;
 * editing needs ownership of a private curriculum (shared/official curricula are read-only).
 */
@Component
public class CurriculumAccess {

    private final CurriculumRepository curricula;
    private final SyllabusRepository syllabus;

    public CurriculumAccess(CurriculumRepository curricula, SyllabusRepository syllabus) {
        this.curricula = curricula;
        this.syllabus = syllabus;
    }

    public Curriculum readable(UUID userId, UUID curriculumId) {
        return curricula.findReadable(userId, curriculumId).orElseThrow(() -> new NotFoundException("The syllabus"));
    }

    public Curriculum editable(UUID userId, UUID curriculumId) {
        Curriculum c = readable(userId, curriculumId);
        if (!c.ownedBy(userId)) {
            throw new ForbiddenException("This syllabus is shared by others and cannot be edited. Upload or enter your own instead.");
        }
        if (!"PRIVATE".equals(c.visibility())) {
            throw new ForbiddenException("This syllabus has been shared and can no longer be edited.");
        }
        return c;
    }

    public Curriculum readableBySubject(UUID userId, UUID subjectId) {
        return readable(userId, syllabus.curriculumOfSubject(subjectId).orElseThrow(() -> new NotFoundException("The subject")));
    }

    public Curriculum editableBySubject(UUID userId, UUID subjectId) {
        return editable(userId, syllabus.curriculumOfSubject(subjectId).orElseThrow(() -> new NotFoundException("The subject")));
    }

    public Curriculum readableByUnit(UUID userId, UUID unitId) {
        return readable(userId, syllabus.curriculumOfUnit(unitId).orElseThrow(() -> new NotFoundException("The unit")));
    }

    public Curriculum editableByUnit(UUID userId, UUID unitId) {
        return editable(userId, syllabus.curriculumOfUnit(unitId).orElseThrow(() -> new NotFoundException("The unit")));
    }

    public Curriculum readableByTopic(UUID userId, UUID topicId) {
        return readable(userId, syllabus.curriculumOfTopic(topicId).orElseThrow(() -> new NotFoundException("The topic")));
    }

    public Curriculum editableByTopic(UUID userId, UUID topicId) {
        return editable(userId, syllabus.curriculumOfTopic(topicId).orElseThrow(() -> new NotFoundException("The topic")));
    }
}
