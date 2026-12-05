package com.smartstudy.planner;

import com.smartstudy.planner.PlanModels.PlanInput;
import com.smartstudy.planner.PlanModels.PlanResult;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Shared skeleton of the rule-based planners (template method): work out the days and their capacity, then let
 * the concrete planner decide what goes into them. Sessions are always 25–50 minutes and 15% of each day stays free.
 */
public abstract class AbstractPlanner {

    public static final int MIN_SESSION = 25;
    public static final int MAX_SESSION = 50;
    public static final double SLACK = 0.15;

    public final PlanResult plan(PlanInput input) {
        List<LocalDate> days = days(input);
        return compose(input, days);
    }

    /** The days that can be planned (for an exam: today up to the day before the exam). */
    protected abstract List<LocalDate> days(PlanInput input);

    protected abstract PlanResult compose(PlanInput input, List<LocalDate> days);

    /** Usable minutes on a day: the student's minutes minus 15% slack, minus anything already done that day. */
    protected static int capacity(PlanInput input, LocalDate day) {
        if (input.restDays().contains(day.getDayOfWeek())) {
            return 0;
        }
        int minutes = input.minutesByDay().getOrDefault(day.getDayOfWeek(), 0);
        int usable = (int) Math.floor(minutes * (1 - SLACK));
        int used = input.usedMinutesByDate() == null ? 0 : input.usedMinutesByDate().getOrDefault(day, 0);
        return Math.max(0, usable - used);
    }

    /** Splits work into sessions of 25–50 minutes (a small remainder is rounded up to one 25-minute session). */
    public static List<Integer> sessions(int minutes) {
        return sessions(minutes, MAX_SESSION);
    }

    /** Same, but no session is longer than {@code max} (e.g. the longest study day available). */
    public static List<Integer> sessions(int minutes, int max) {
        List<Integer> out = new ArrayList<>();
        if (minutes <= 0) {
            return out;
        }
        int cap = Math.max(MIN_SESSION, Math.min(MAX_SESSION, max));
        int n = Math.max(1, (int) Math.ceil(minutes / (double) cap));
        int size = Math.max(MIN_SESSION, Math.min(cap, (int) Math.round(minutes / (double) n)));
        for (int i = 0; i < n; i++) {
            out.add(size);
        }
        return out;
    }
}
