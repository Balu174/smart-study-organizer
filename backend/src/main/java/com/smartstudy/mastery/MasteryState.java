package com.smartstudy.mastery;

import java.util.Set;

/** The seven mastery states of M.13, with a plain-language label for each (colour is never the only signal). */
public enum MasteryState {
    NOT_STARTED("Not started"),
    UPCOMING("Upcoming"),
    CURRENTLY_LEARNING("Learning"),
    NEEDS_PRACTICE("Needs practice"),
    NEEDS_REVISION("Needs revision"),
    DEMONSTRATED_UNDERSTANDING("Understood"),
    MASTERED("Mastered");

    public static final Set<MasteryState> STRONG = Set.of(DEMONSTRATED_UNDERSTANDING, MASTERED);

    private final String label;

    MasteryState(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static MasteryState of(String s) {
        return s == null ? NOT_STARTED : valueOf(s);
    }
}
