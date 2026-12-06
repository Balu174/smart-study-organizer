package com.smartstudy.practice.eval;

import com.smartstudy.common.exception.ValidationException;
import java.util.List;
import org.springframework.stereotype.Component;

/** Chooses the evaluator for a question type (Factory + Strategy). */
@Component
public class EvaluatorFactory {

    private final List<QuestionEvaluator> evaluators = List.of(new ChoiceEvaluators.Mcq(), new ChoiceEvaluators.MultiSelect(),
            new ChoiceEvaluators.TrueFalse(), new TextEvaluators.FillBlank(), new TextEvaluators.Numerical(), new TextEvaluators.Ordering(),
            new JournalEntryEvaluator(), new RubricEvaluator(), new CodeEvaluator());

    public QuestionEvaluator forType(String type) {
        return evaluators.stream().filter(e -> e.supports(type)).findFirst()
                .orElseThrow(() -> new ValidationException("This question type cannot be graded yet."));
    }
}
