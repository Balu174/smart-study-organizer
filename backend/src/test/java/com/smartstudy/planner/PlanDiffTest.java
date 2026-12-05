package com.smartstudy.planner;

import static org.assertj.core.api.Assertions.assertThat;

import com.smartstudy.planner.PlanModels.PlannedItem;
import com.smartstudy.planner.RoadmapRepository.ItemRow;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PlanDiffTest {

    static final UUID UNIT3 = UUID.randomUUID();
    static final LocalDate MON = LocalDate.of(2026, 12, 7);

    static ItemRow old(String title, LocalDate date, int minutes, String status) {
        return new ItemRow(UUID.randomUUID(), UUID.randomUUID(), UNIT3, null, "PROBLEM_SOLVING", title, date, minutes, 0, "MUST",
                status, false, null, null, null);
    }

    static PlannedItem proposed(String title, LocalDate date, int minutes, String status) {
        return new PlannedItem(UNIT3, "PROBLEM_SOLVING", title, date, minutes, 0, "MUST", status, false, "r");
    }

    @Test
    void explainsMovesLengthChangesAndSetAsideInPlainWords() {
        var current = List.of(old("Unit 3 practice", MON, 50, "PENDING"), old("Unit 5 revision", MON.plusDays(1), 40, "PENDING"),
                old("Unit 6 practice", MON.plusDays(2), 25, "PENDING"));
        var next = List.of(proposed("Unit 3 practice", MON.plusDays(3), 50, "PENDING"),
                proposed("Unit 5 revision", MON.plusDays(1), 25, "PENDING"),
                proposed("Unit 6 practice", null, 25, "DEPRIORITISED"));
        PlanDiff.Result r = PlanDiff.compare(current, next);
        assertThat(r.moved()).isEqualTo(1);
        assertThat(r.resized()).isEqualTo(1);
        assertThat(r.setAside()).isEqualTo(1);
        assertThat(PlanDiff.explain("You missed 2 sessions on Unit 3", r)).isEqualTo(
                "You missed 2 sessions on Unit 3. 1 session moved, 1 changed length, 1 set aside. "
                        + "Unit 3 practice moved from Mon 7 Dec to Thu 10 Dec; Unit 5 revision shortened by 15 minutes; "
                        + "Unit 6 practice set aside (not enough time).");
    }

    @Test
    void identicalPlansHaveNoChanges() {
        var current = List.of(old("A", MON, 30, "PENDING"));
        assertThat(PlanDiff.compare(current, List.of(proposed("A", MON, 30, "PENDING"))).changed()).isZero();
    }
}
