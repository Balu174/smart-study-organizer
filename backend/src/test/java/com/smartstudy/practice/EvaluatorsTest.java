package com.smartstudy.practice;

import static org.assertj.core.api.Assertions.assertThat;

import com.smartstudy.practice.eval.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class EvaluatorsTest {

    static final JsonMapper M = JsonMapper.builder().build();

    static JsonNode j(String s) {
        return M.readTree(s);
    }

    static QuestionSpec q(String type, double marks, boolean app, String options, String key, String rubric, String code) {
        return new QuestionSpec(UUID.randomUUID(), type, marks, app, options == null ? null : j(options), key == null ? null : j(key),
                rubric == null ? null : j(rubric), null, null, null, code == null ? null : j(code));
    }

    final EvaluatorFactory factory = new EvaluatorFactory();

    Evaluation grade(QuestionSpec q, String response) {
        return factory.forType(q.type()).evaluate(q, j(response));
    }

    // ---------------------------------------------------------------- MCQ / multi / true-false
    @Test
    void mcqCorrectWrongAndMisconceptionTag() {
        QuestionSpec q = q("MCQ", 1, false, """
                [{"id":"a","text":"x"},{"id":"b","text":"y","misconception":"Confuses = with =="},{"id":"c","text":"z"}]""", "{\"correct\":[\"a\"]}", null, null);
        assertThat(grade(q, "{\"selected\":\"a\"}").correct()).isTrue();
        Evaluation wrong = grade(q, "{\"selected\":\"b\"}");
        assertThat(wrong.correct()).isFalse();
        assertThat(wrong.category()).isEqualTo("CONCEPTUAL");
        assertThat(wrong.feedback()).contains("Confuses");
        assertThat(grade(q, "{\"selected\":\"c\"}").category()).isEqualTo("NEEDS_PRACTICE");
        assertThat(grade(q, "{}").category()).isEqualTo("UNKNOWN");           // nothing chosen
        assertThat(grade(q, "{\"selected\":[\"a\",\"b\"]}").score()).isZero();  // two answers to a single-choice question
    }

    @Test
    void multiSelectExactSetAndConfigurablePartialCredit() {
        QuestionSpec exact = q("MULTI_SELECT", 4, false, null, "{\"correct\":[\"a\",\"c\"]}", null, null);
        assertThat(grade(exact, "{\"selected\":[\"c\",\"a\"]}").correct()).isTrue();
        assertThat(grade(exact, "{\"selected\":[\"a\"]}").score()).isZero();
        assertThat(grade(exact, "{\"selected\":[]}").score()).isZero();
        QuestionSpec partial = q("MULTI_SELECT", 4, false, null, "{\"correct\":[\"a\",\"c\"],\"partialCredit\":true}", null, null);
        assertThat(grade(partial, "{\"selected\":[\"a\"]}").score()).isEqualTo(2.0);
        assertThat(grade(partial, "{\"selected\":[\"a\",\"b\"]}").score()).isZero();     // one right, one wrong → 0
        assertThat(grade(partial, "{\"selected\":[\"a\",\"c\",\"b\"]}").score()).isEqualTo(2.0);  // (2 − 1) / 2
    }

    @Test
    void trueFalseAcceptsBooleansAndTextButNotNothing() {
        QuestionSpec q = q("TRUE_FALSE", 1, false, null, "{\"correct\":false}", null, null);
        assertThat(grade(q, "{\"selected\":false}").correct()).isTrue();
        assertThat(grade(q, "{\"selected\":\"False\"}").correct()).isTrue();
        assertThat(grade(q, "{\"selected\":true}").correct()).isFalse();
        assertThat(grade(q, "{}").category()).isEqualTo("UNKNOWN");
    }

    // ---------------------------------------------------------------- fill blank
    @Test
    void fillBlankNormalisesAndAcceptsAlternativesPerBlank() {
        QuestionSpec q = q("FILL_BLANK", 2, false, null, "{\"accepted\":[[\"for\"],[\"range\",\"range()\"]]}", null, null);
        assertThat(grade(q, "{\"blanks\":[\"  FOR \",\"Range()\"]}").correct()).isTrue();
        Evaluation half = grade(q, "{\"blanks\":[\"for\",\"list\"]}");
        assertThat(half.score()).isEqualTo(1.0);
        assertThat(half.feedback()).contains("1 of 2");
        assertThat(grade(q, "{\"blanks\":[\"\",\"\"]}").score()).isZero();   // empty never matches
        assertThat(grade(q, "{}").score()).isZero();
    }

    // ---------------------------------------------------------------- numerical
    @Test
    void numericalToleranceFormattingUnitsAndDecimalSlips() {
        QuestionSpec q = q("NUMERICAL", 2, true, null, "{\"value\":1250.5,\"absTol\":0.01,\"unit\":\"₹\",\"requireUnit\":false}", null, null);
        assertThat(grade(q, "{\"value\":\"1,250.50\"}").correct()).isTrue();
        assertThat(grade(q, "{\"value\":\"₹ 1250.505\"}").correct()).isTrue();
        assertThat(grade(q, "{\"value\":\"1251\"}").correct()).isFalse();
        Evaluation slip = grade(q, "{\"value\":\"12505\"}");
        assertThat(slip.category()).isEqualTo("CARELESS");
        assertThat(slip.feedback()).contains("factor of 10");
        assertThat(grade(q, "{\"value\":\"abc\"}").category()).isEqualTo("UNKNOWN");
        QuestionSpec withUnit = q("NUMERICAL", 1, false, null, "{\"value\":5,\"relTol\":0.02,\"unit\":\"m\",\"requireUnit\":true}", null, null);
        assertThat(grade(withUnit, "{\"value\":\"5.05\",\"unit\":\"m\"}").correct()).isTrue();     // within 2 %
        assertThat(grade(withUnit, "{\"value\":\"5\",\"unit\":\"cm\"}").feedback()).contains("unit");
        assertThat(grade(withUnit, "{\"value\":\"5\"}").correct()).isFalse();
    }

    // ---------------------------------------------------------------- ordering
    @Test
    void orderingGivesPositionCreditAndRejectsIncompleteAnswers() {
        QuestionSpec q = q("ORDERING", 4, false, null, "{\"order\":[\"a\",\"b\",\"c\",\"d\"]}", null, null);
        assertThat(grade(q, "{\"order\":[\"a\",\"b\",\"c\",\"d\"]}").correct()).isTrue();
        assertThat(grade(q, "{\"order\":[\"b\",\"a\",\"c\",\"d\"]}").score()).isEqualTo(2.0);
        assertThat(grade(q, "{\"order\":[\"a\",\"b\"]}").category()).isEqualTo("UNKNOWN");
        QuestionSpec strict = q("ORDERING", 4, false, null, "{\"order\":[\"a\",\"b\"],\"partialCredit\":false}", null, null);
        assertThat(grade(strict, "{\"order\":[\"b\",\"a\"]}").score()).isZero();
    }

    // ---------------------------------------------------------------- journal entry
    static final String ENTRY = """
            {"entries":[{"account":"Cash","debit":5000,"credit":0},
                        {"account":"Capital","debit":0,"credit":5000,"aliases":["Owner's capital"]}]}""";

    @Test
    void journalEntryNormalisesAccountNamesAndChecksBalance() {
        QuestionSpec q = q("JOURNAL_ENTRY", 4, true, null, ENTRY, null, null);
        assertThat(grade(q, """
                {"rows":[{"account":"cash a/c","debit":"5,000","credit":""},{"account":"Capital Account","debit":"","credit":5000}]}""").correct()).isTrue();
        assertThat(grade(q, """
                {"rows":[{"account":"CASH","debit":5000},{"account":"Owner's capital","credit":5000}]}""").correct()).isTrue();   // alias
        Evaluation unbalanced = grade(q, """
                {"rows":[{"account":"Cash","debit":5000},{"account":"Capital","credit":4000}]}""");
        assertThat(unbalanced.correct()).isFalse();
        assertThat(unbalanced.category()).isEqualTo("CARELESS");
        assertThat(unbalanced.feedback()).contains("not equal");
        Evaluation swapped = grade(q, """
                {"rows":[{"account":"Cash","credit":5000},{"account":"Capital","debit":5000}]}""");
        assertThat(swapped.score()).isZero();                                   // right accounts, wrong sides
        assertThat(grade(q, "{\"rows\":[]}").category()).isEqualTo("UNKNOWN");
        Evaluation extra = grade(q, """
                {"rows":[{"account":"Cash","debit":5000},{"account":"Capital","credit":2500},{"account":"Loan","credit":2500}]}""");
        assertThat(extra.score()).isLessThan(4.0);
    }

    // ---------------------------------------------------------------- rubric (written answers)
    static final String RUBRIC = """
            {"criteria":[{"id":"def","text":"Defines accounting","marks":2},{"id":"ex","text":"Gives an example","marks":1},{"id":"obj","text":"States objectives","marks":2}]}""";

    @Test
    void rubricScoresAreClampedAndSummedAndScaledToTheQuestionMarks() {
        QuestionSpec q = q("SHORT_ANSWER", 5, false, null, null, RUBRIC, null);
        assertThat(grade(q, "{\"criterionScores\":{\"def\":2,\"ex\":1,\"obj\":2}}").correct()).isTrue();
        assertThat(grade(q, "{\"criterionScores\":{\"def\":99,\"ex\":-3,\"obj\":1}}").score()).isEqualTo(3.0);   // 2 (clamped) + 0 + 1
        assertThat(grade(q, "{\"criterionScores\":{}}").score()).isZero();
        QuestionSpec scaled = q("LONG_ANSWER", 10, false, null, null, RUBRIC, null);
        assertThat(grade(scaled, "{\"criterionScores\":{\"def\":2,\"ex\":1,\"obj\":0}}").score()).isEqualTo(6.0);   // 3 of 5 → 6 of 10
        assertThat(RubricEvaluator.rubricTotal(j(RUBRIC))).isEqualTo(5.0);
    }

    @Test
    void withoutARubricTheStudentsOwnScoreIsUsedButCapped() {
        QuestionSpec q = q("SHORT_ANSWER", 5, false, null, null, null, null);
        assertThat(grade(q, "{\"selfScore\":9}").score()).isEqualTo(5.0);
        assertThat(grade(q, "{\"selfScore\":3}").score()).isEqualTo(3.0);
        assertThat(grade(q, "{}").category()).isEqualTo("UNKNOWN");
    }

    // ---------------------------------------------------------------- code
    @Test
    void codeUsesTestResultsWhenExecutedOtherwiseTheSelfCheckAndSaysSo() {
        QuestionSpec q = q("CODE", 4, true, null, null, null, "{\"selfCheck\":[{\"id\":\"s1\"},{\"id\":\"s2\"}]}");
        Evaluation run = grade(q, "{\"passed\":3,\"total\":4}");
        assertThat(run.score()).isEqualTo(3.0);
        assertThat(run.detail()).containsEntry("executed", true);
        assertThat(grade(q, "{\"passed\":4,\"total\":4}").correct()).isTrue();
        Evaluation self = grade(q, "{\"selfChecked\":[\"s1\"]}");
        assertThat(self.score()).isEqualTo(2.0);
        assertThat(self.detail()).containsEntry("executed", false);
        assertThat(self.feedback()).contains("not run");
        assertThat(grade(q, "{\"selfChecked\":[\"bogus\"]}").score()).isZero();
    }
}
