package com.smartstudy.companion.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ActionTagFilterTest {

    private static String run(String... pieces) {
        StringBuilder out = new StringBuilder();
        ActionTagFilter f = new ActionTagFilter(out::append);
        for (String p : pieces) {
            f.accept(p);
        }
        f.finish();
        return out.toString();
    }

    @Test
    void plainTextPassesThroughUnchanged() {
        assertThat(run("Hello ", "there, 2 < 3 and <b>", " ok")).isEqualTo("Hello there, 2 < 3 and <b> ok");
    }

    @Test
    void theTagIsHeldBackEvenWhenItIsSplitAcrossPieces() {
        assertThat(run("Do this.\n<act", "ions>[{\"action\":\"OPEN_PAGE\"}]</act", "ions>").strip()).isEqualTo("Do this.");
        assertThat(run("Text <actions>[]</actions>")).isEqualTo("Text");
    }

    @Test
    void aTrailingPartialTagThatNeverCompletesIsStillShown() {
        assertThat(run("Use the <act")).isEqualTo("Use the <act");
    }
}
