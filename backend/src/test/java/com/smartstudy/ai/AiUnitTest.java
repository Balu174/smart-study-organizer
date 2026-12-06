package com.smartstudy.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.skills.RoadmapProposal;
import com.smartstudy.skills.RoadmapProposal.Item;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class AiUnitTest {

    // ---- streaming tag filter is package-private in companion.service, so it is exercised through the public class below
    @Test
    void promptTemplatesLoadWithTheirVersionAndFillPlaceholders() {
        PromptTemplates t = new PromptTemplates();
        assertThat(t.version("tutor_system")).isEqualTo("1");
        String s = t.render("tutor_system", java.util.Map.of("name", "Nova", "persona", "p", "style", "s", "appmap", "m", "context", "CTX", "graded", ""));
        assertThat(s).contains("You are Nova").contains("CTX").doesNotContain("{{").doesNotContain("prompt_version");
    }

    @Test
    void jsonIsFoundInsideFencesAndChatter() {
        assertThat(AiGateway.stripFences("Here you go:\n```json\n{\"a\":1}\n```\nHope it helps")).isEqualTo("{\"a\":1}");
        assertThat(AiGateway.stripFences("[1,2]")).isEqualTo("[1,2]");
    }

    @Test
    void aProposalWithALoopIsRepairedFromTheModelButRejectedFromTheStudent() {
        List<Item> items = List.of(
                new Item("A", null, null, 30, List.of("C")), new Item("B", null, null, 30, List.of("A")),
                new Item("C", null, null, 30, List.of("B")));
        RoadmapProposal repaired = RoadmapProposal.validate(new RoadmapProposal(items, null), false);
        assertThat(repaired.concepts()).hasSize(3);
        long edges = repaired.concepts().stream().mapToLong(i -> i.prerequisites().size()).sum();
        assertThat(edges).isEqualTo(2);   // the edge that closed the loop was dropped
        assertThatThrownBy(() -> RoadmapProposal.validate(new RoadmapProposal(items, null), true))
                .isInstanceOf(ValidationException.class).hasMessageContaining("depend on each other");
    }

    @Test
    void proposalSizeUnknownPrerequisitesAndDuplicatesAreChecked() {
        assertThatThrownBy(() -> RoadmapProposal.validate(new RoadmapProposal(List.of(new Item("A", null, null, 30, List.of())), null), false))
                .hasMessageContaining("at least 3");
        List<Item> many = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            many.add(new Item("Topic " + i, null, "WEIRD", null, i == 0 ? List.of("Nope") : List.of("Topic 0")));
        }
        RoadmapProposal lenient = RoadmapProposal.validate(new RoadmapProposal(many, null), false);
        assertThat(lenient.concepts()).hasSize(RoadmapProposal.MAX);
        assertThat(lenient.concepts().getFirst().prerequisites()).isEmpty();
        assertThat(lenient.concepts().getFirst().kind()).isEqualTo("CONCEPTUAL");
        assertThatThrownBy(() -> RoadmapProposal.validate(new RoadmapProposal(many, null), true)).isInstanceOf(ValidationException.class);
        List<Item> dup = List.of(new Item("A", null, null, 30, List.of()), new Item(" a ", null, null, 30, List.of()), new Item("B", null, null, 30, List.of()),
                new Item("C", null, null, 30, List.of("A")));
        assertThat(RoadmapProposal.validate(new RoadmapProposal(dup, null), false).concepts()).hasSize(3);
        assertThatThrownBy(() -> RoadmapProposal.validate(new RoadmapProposal(dup, null), true)).hasMessageContaining("Two topics");
    }
}
