package com.smartstudy.intelligence;

import static org.assertj.core.api.Assertions.assertThat;

import com.smartstudy.intelligence.NextActivityRanker.Candidate;
import com.smartstudy.intelligence.NextActivityRanker.ItemAction;
import com.smartstudy.intelligence.NextActivityRanker.Ranked;
import com.smartstudy.intelligence.NextActivityRanker.Settings;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NextActivityRankerTest {

    static final LocalDate TODAY = LocalDate.of(2026, 12, 8);
    static final DashboardResponse.Action GO = new DashboardResponse.Action("OPEN_PAGE", "/app/x");

    static Candidate c(String ref, String section, String lane, double urgency, double importance, double need) {
        return new Candidate(ref, section, lane, ref, "because " + ref, 10, GO, urgency, importance, need);
    }

    static List<String> refs(List<Ranked> l) {
        return l.stream().map(r -> r.c().ref()).toList();
    }

    /** Fixture: an exam in 3 days with plenty of College work, and a lot of skill work. */
    static List<Candidate> busyExamWeek() {
        List<Candidate> l = new ArrayList<>();
        for (int i = 1; i <= 3; i++) {
            l.add(c("plan" + i, "ACADEMIC", "MUST", 0.8, 1.0, 0.9 - i / 10.0));
        }
        for (int i = 1; i <= 3; i++) {
            l.add(c("revise" + i, "ACADEMIC", "SHOULD", 0.6, 0.7, 0.8));
        }
        for (int i = 1; i <= 4; i++) {
            l.add(c("skill" + i, "SKILL", "SHOULD", 0.9, 0.9, 0.9));    // would out-score the College revision items
        }
        l.add(c("explore1", "SKILL", "EXPLORE", 0.4, 0.45, 0.8));
        return l;
    }

    @Test
    void examInThreeDaysKeepsMostItemsAcademicButOneSkillItemStaysVisible() {
        var r = NextActivityRanker.rank(busyExamWeek(), Map.of(), new Settings(60, false, true, TODAY));
        List<Ranked> must = r.shown().get("MUST");
        List<Ranked> should = r.shown().get("SHOULD");
        long total = must.size() + should.size();
        long academic = java.util.stream.Stream.concat(must.stream(), should.stream()).filter(x -> x.c().section().equals("ACADEMIC")).count();
        assertThat(academic * 1.0 / total).isGreaterThanOrEqualTo(0.7);
        boolean skillVisible = java.util.stream.Stream.concat(r.shown().get("SHOULD").stream(), r.shown().get("EXPLORE").stream())
                .anyMatch(x -> x.c().section().equals("SKILL"));
        assertThat(skillVisible).isTrue();
        assertThat(refs(must)).containsExactly("plan1", "plan2", "plan3");
        assertThat(r.nextUp().c().ref()).isEqualTo("plan1");
    }

    @Test
    void withNoExamSkillItemsCompeteOnScoreAndLanesHoldAtMostThree() {
        var r = NextActivityRanker.rank(busyExamWeek(), Map.of(), new Settings(40, false, false, TODAY));
        assertThat(r.shown().get("SHOULD")).hasSize(3);
        assertThat(r.all().get("SHOULD")).hasSize(7);               // "See all" has everything
        assertThat(r.shown().get("SHOULD")).allSatisfy(x -> assertThat(x.c().section()).isEqualTo("SKILL"));
    }

    @Test
    void pausedSkillsHideEverySkillItem() {
        var r = NextActivityRanker.rank(busyExamWeek(), Map.of(), new Settings(60, true, true, TODAY));
        assertThat(r.all().values().stream().flatMap(List::stream)).noneMatch(x -> x.c().section().equals("SKILL"));
        assertThat(r.shown().get("EXPLORE")).isEmpty();
    }

    @Test
    void pinSnoozeAndSkipChangeWhatIsShown() {
        var cands = List.of(c("a", "ACADEMIC", "SHOULD", 0.9, 0.9, 0.9), c("b", "ACADEMIC", "SHOULD", 0.5, 0.5, 0.5), c("c", "ACADEMIC", "SHOULD", 0.4, 0.4, 0.4));
        Settings s = new Settings(60, false, false, TODAY);
        assertThat(refs(NextActivityRanker.rank(cands, Map.of(), s).shown().get("SHOULD"))).containsExactly("a", "b", "c");
        assertThat(refs(NextActivityRanker.rank(cands, Map.of("c", new ItemAction("PIN", null)), s).shown().get("SHOULD"))).containsExactly("c", "a", "b");
        assertThat(refs(NextActivityRanker.rank(cands, Map.of("a", new ItemAction("SKIP", TODAY.plusDays(1))), s).shown().get("SHOULD"))).containsExactly("b", "c");
        assertThat(refs(NextActivityRanker.rank(cands, Map.of("a", new ItemAction("SNOOZE", TODAY.plusDays(3))), s).shown().get("SHOULD"))).containsExactly("b", "c");
        var later = new Settings(60, false, false, TODAY.plusDays(3));
        assertThat(refs(NextActivityRanker.rank(cands, Map.of("a", new ItemAction("SNOOZE", TODAY.plusDays(3))), later).shown().get("SHOULD"))).contains("a");
    }

    @Test
    void sectionBalanceShiftsTheOrder() {
        var cands = List.of(c("college", "ACADEMIC", "SHOULD", 0.6, 0.7, 0.8), c("skill", "SKILL", "SHOULD", 0.6, 0.7, 0.8));
        assertThat(NextActivityRanker.rank(cands, Map.of(), new Settings(80, false, false, TODAY)).nextUp().c().ref()).isEqualTo("college");
        assertThat(NextActivityRanker.rank(cands, Map.of(), new Settings(20, false, false, TODAY)).nextUp().c().ref()).isEqualTo("skill");
    }

    @Test
    void nothingToDoGivesNoNextUp() {
        var r = NextActivityRanker.rank(List.of(), Map.of(), new Settings(60, false, false, TODAY));
        assertThat(r.nextUp()).isNull();
        assertThat(r.shown().values()).allSatisfy(l -> assertThat(l).isEmpty());
    }
}
