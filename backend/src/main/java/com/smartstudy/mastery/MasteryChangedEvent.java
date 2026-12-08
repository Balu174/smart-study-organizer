package com.smartstudy.mastery;

import java.util.UUID;

/** Published when a concept's mastery state changes, so the planner can react ("learned faster" / "took longer"). */
public record MasteryChangedEvent(UUID userId, UUID conceptId, MasteryState before, MasteryState after) {}
