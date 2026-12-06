package com.smartstudy.skills;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.skills.SkillDtos.GoalConcept;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PrerequisiteCheckTest {

    final UUID a = UUID.randomUUID();
    final UUID b = UUID.randomUUID();
    final UUID c = UUID.randomUUID();

    List<GoalConcept> graph() {   // a <- b <- c
        return List.of(new GoalConcept(a, "A", null, "CONCEPTUAL", 30, 0, List.of(), "NOT_STARTED"),
                new GoalConcept(b, "B", null, "CONCEPTUAL", 30, 1, List.of(a), "NOT_STARTED"),
                new GoalConcept(c, "C", null, "CONCEPTUAL", 30, 2, List.of(b), "NOT_STARTED"));
    }

    @Test
    void loopIsRejected() {
        assertThatThrownBy(() -> SkillService.checkPrerequisites(graph(), a, List.of(c)))
                .isInstanceOf(ValidationException.class).hasMessageContaining("loop");
    }

    @Test
    void selfAndForeignPrerequisitesAreRejected() {
        assertThatThrownBy(() -> SkillService.checkPrerequisites(graph(), a, List.of(a))).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> SkillService.checkPrerequisites(graph(), null, List.of(UUID.randomUUID())))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void validEdgesAreKeptOnceEach() {
        assertThat(SkillService.checkPrerequisites(graph(), c, List.of(a, b, a))).containsExactly(a, b);
        assertThat(SkillService.checkPrerequisites(graph(), null, null)).isEmpty();
    }
}
