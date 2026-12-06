package com.smartstudy.question;

import static org.assertj.core.api.Assertions.assertThat;

import com.smartstudy.question.PatternCounter.Pyq;
import com.smartstudy.question.QuestionDtos.PatternRow;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PatternCounterTest {

    final UUID u1 = UUID.randomUUID();
    final UUID u2 = UUID.randomUUID();
    final UUID t1 = UUID.randomUUID();

    @Test
    void countsDistinctPapersPerUnitAndTopic() {
        List<Pyq> qs = List.of(
                new Pyq(2023, "Nov", u1, List.of(t1), new BigDecimal("5")),
                new Pyq(2023, "Nov", u1, List.of(t1), new BigDecimal("2")),    // same paper again: still one paper
                new Pyq(2024, "Nov", u1, List.of(), new BigDecimal("10")),
                new Pyq(2024, "Apr", u2, List.of(t1), null),
                new Pyq(2022, null, null, List.of(), new BigDecimal("4")));
        var r = PatternCounter.count(qs, Map.of(u1, "Unit 1", u2, "Unit 2"), Map.of(t1, "Journal entries"));
        assertThat(r.papers()).hasSize(4);
        assertThat(r.papers().getFirst().year()).isEqualTo(2024);
        PatternRow unit1 = r.units().getFirst();
        assertThat(unit1.label()).isEqualTo("Unit 1");
        assertThat(unit1.papers()).isEqualTo(2);
        assertThat(unit1.questions()).isEqualTo(3);
        assertThat(unit1.marks()).isEqualByComparingTo("17");
        assertThat(unit1.text()).isEqualTo("Appeared in 2 of the 4 papers you've added");
        assertThat(r.units().get(1).papers()).isEqualTo(1);
        assertThat(r.concepts()).singleElement().satisfies(c -> {
            assertThat(c.papers()).isEqualTo(2);
            assertThat(c.questions()).isEqualTo(3);
        });
        assertThat(r.withoutUnit()).isEqualTo(1);
    }

    @Test
    void noPapersMeansNoRows() {
        var r = PatternCounter.count(List.of(), Map.of(), Map.of());
        assertThat(r.papers()).isEmpty();
        assertThat(r.units()).isEmpty();
        assertThat(PatternCounter.describe(1, 1)).isEqualTo("Appeared in 1 of the 1 paper you've added");
    }

    @Test
    void originLabelsAreExplicitAndSamplesSaySo() {
        assertThat(QuestionService.originLabel("PREVIOUS_YEAR", 2023, false)).isEqualTo("Previous-year question (2023)");
        assertThat(QuestionService.originLabel("AI_GENERATED", null, false)).isEqualTo("AI-generated practice question");
        assertThat(QuestionService.originLabel("CURATED", null, true)).isEqualTo("SAMPLE · Curated question");
        assertThat(QuestionService.originLabel("STUDENT_ADDED", null, false)).isEqualTo("Added by you");
    }
}
