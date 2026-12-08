package com.smartstudy.practice;

import com.smartstudy.academic.ExamRepository;
import com.smartstudy.common.exception.ConflictException;
import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.practice.PracticeRepository.Attempt;
import com.smartstudy.practice.PracticeRepository.Session;
import com.smartstudy.practice.QuestionBank.Row;
import com.smartstudy.practice.code.CodeRunner;
import com.smartstudy.practice.eval.Evaluation;
import com.smartstudy.practice.eval.EvaluatorFactory;
import com.smartstudy.studio.ConceptInfo;
import com.smartstudy.studio.ConceptRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Practice sessions: picks questions, grades answers with the evaluators, counts hints, and builds the results. */
@Service
public class PracticeService {

    public static final Set<String> TYPES = Set.of("LESSON_CHECK", "PRACTICE", "QUIZ", "DIAGNOSTIC", "RETENTION_CHECK", "MOCK_EXAM", "PYQ_PRACTICE");
    static final int MAX_QUESTIONS = 30;
    static final int EXAM_GRACE_SECONDS = 60;
    static final Set<String> WRITTEN = Set.of("SHORT_ANSWER", "LONG_ANSWER");
    static final int MAX_TEXT = 8000;

    public record StartRequest(String type, UUID conceptId, UUID subjectId, UUID examId, List<UUID> questionIds, Integer count, Integer timeLimitMinutes) {}

    public record AnswerRequest(UUID questionId, JsonNode response, Integer timeSpentMs) {}

    private final PracticeRepository repo;
    private final QuestionBank bank;
    private final ConceptRepository concepts;
    private final ExamRepository exams;
    private final EvaluatorFactory evaluators;
    private final WrittenFeedbackService written;
    private final MistakeAnalyzer mistakes;
    private final CodeRunner runner;
    private final ApplicationEventPublisher events;
    private final JsonMapper mapper;

    public PracticeService(PracticeRepository repo, QuestionBank bank, ConceptRepository concepts, ExamRepository exams, EvaluatorFactory evaluators,
                           WrittenFeedbackService written, MistakeAnalyzer mistakes, CodeRunner runner, ApplicationEventPublisher events,
                           JsonMapper mapper) {
        this.repo = repo;
        this.bank = bank;
        this.concepts = concepts;
        this.exams = exams;
        this.evaluators = evaluators;
        this.written = written;
        this.mistakes = mistakes;
        this.runner = runner;
        this.events = events;
        this.mapper = mapper;
    }

    // ------------------------------------------------------------------ start

    @Transactional
    public Map<String, Object> start(UUID userId, StartRequest req) {
        String type = req.type() == null ? "PRACTICE" : req.type().toUpperCase();
        if (!TYPES.contains(type)) {
            throw new ValidationException("Unknown session type. Use one of " + TYPES + ".");
        }
        int count = Math.max(1, Math.min(MAX_QUESTIONS, req.count() == null ? defaultCount(type) : req.count()));
        UUID conceptId = req.conceptId();
        UUID subjectId = req.subjectId();
        UUID examId = null;
        Integer limit = req.timeLimitMinutes();
        String domain = "ACADEMIC";
        List<Row> chosen;
        switch (type) {
            case "LESSON_CHECK" -> {
                if (req.questionIds() == null || req.questionIds().isEmpty() || req.questionIds().size() > 20) {
                    throw new ValidationException("A lesson check needs 1 to 20 questions.");
                }
                chosen = bank.load(userId, req.questionIds());
                if (chosen.size() != new java.util.HashSet<>(req.questionIds()).size()) {
                    throw new NotFoundException("One of the questions");
                }
                if (conceptId != null) {
                    domain = requireConcept(userId, conceptId).domain();
                }
            }
            case "MOCK_EXAM" -> {
                if (req.examId() == null) {
                    throw new ValidationException("Choose an exam to take a mock of.");
                }
                var exam = exams.find(userId, req.examId()).orElseThrow(() -> new NotFoundException("The exam"));
                examId = exam.id();
                subjectId = exam.subjectId();
                limit = limit != null ? limit : exam.durationMinutes();
                chosen = mockPaper(userId, exam, count);
            }
            case "PYQ_PRACTICE" -> {
                if (subjectId == null) {
                    throw new ValidationException("Choose a subject for previous-year practice.");
                }
                chosen = pick(userId, bank.forSubject(userId, subjectId, true), count, 2, true);
            }
            default -> {
                if (conceptId == null) {
                    throw new ValidationException("Choose a topic to practise.");
                }
                ConceptInfo c = requireConcept(userId, conceptId);
                domain = c.domain();
                subjectId = c.subjectId();
                List<UUID> scope = new ArrayList<>(List.of(conceptId));
                if (type.equals("DIAGNOSTIC")) {
                    c.prerequisites().forEach(p -> scope.add(p.id()));
                }
                int target = targetDifficulty(userId, conceptId, req);
                chosen = pick(userId, bank.forConcepts(userId, scope), count, target, true);
            }
        }
        if (chosen.isEmpty()) {
            throw new ValidationException(switch (type) {
                case "MOCK_EXAM" -> "There are no questions for this exam's subject yet. Add previous-year questions in the question bank first.";
                case "PYQ_PRACTICE" -> "You have not added any previous-year questions for this subject yet.";
                default -> "There are no practice questions for this topic yet.";
            });
        }
        if (subjectId == null && !chosen.isEmpty()) {
            subjectId = chosen.getFirst().subjectId();
        }
        UUID id = repo.insertSession(userId, domain, type, examId, conceptId, subjectId, chosen.stream().map(Row::id).toList(), limit);
        return sessionView(userId, repo.session(userId, id).orElseThrow());
    }

    private int defaultCount(String type) {
        return switch (type) {
            case "DIAGNOSTIC" -> 6;
            case "RETENTION_CHECK" -> 4;
            case "MOCK_EXAM" -> 20;
            default -> 5;
        };
    }

    private ConceptInfo requireConcept(UUID userId, UUID id) {
        return concepts.visible(userId, id).orElseThrow(() -> new NotFoundException("The topic"));
    }

    /** Adaptive by default: the recent accuracy on this topic moves the target difficulty between 1 and 4. */
    int targetDifficulty(UUID userId, UUID conceptId, StartRequest req) {
        int base = repo.recentAccuracy(userId, conceptId, 10).map(a -> a >= 0.85 ? 4 : a >= 0.65 ? 3 : a >= 0.4 ? 2 : 1).orElse(2);
        // The student's own choice ("easier/harder", "go slower/faster") wins over the system's estimate.
        return Math.max(1, Math.min(5, base + repo.difficultyShift(userId, conceptId)));
    }

    /** Unseen first, then nearest to the target difficulty; recently seen ones last; at least one application item when there are 3+. */
    List<Row> pick(UUID userId, List<Row> pool, int count, int target, boolean wantApplication) {
        Set<UUID> recent = bank.recentlySeen(userId, 24);
        Set<UUID> ever = bank.everSeen(userId, pool.stream().map(Row::id).toList());
        List<Row> sorted = new ArrayList<>(pool);
        Collections.shuffle(sorted, new java.util.Random(userId.hashCode() ^ System.currentTimeMillis() / 60_000));
        sorted.sort(Comparator.<Row>comparingInt(q -> recent.contains(q.id()) ? 1 : 0)
                .thenComparingInt(q -> ever.contains(q.id()) ? 1 : 0)
                .thenComparingInt(q -> Math.abs(q.difficulty() - target)));
        List<Row> out = new ArrayList<>(sorted.subList(0, Math.min(count, sorted.size())));
        if (wantApplication && count >= 3 && out.stream().noneMatch(Row::application)) {
            sorted.stream().filter(q -> q.application() && !out.contains(q)).findFirst().ifPresent(app -> {
                if (out.size() >= count) {
                    out.removeLast();
                }
                out.add(app);
            });
        }
        // Easy to hard inside a session reads better.
        out.sort(Comparator.comparingInt(Row::difficulty));
        return out;
    }

    private List<Row> mockPaper(UUID userId, ExamRepository.ExamRow exam, int count) {
        List<Row> pool = bank.forSubject(userId, exam.subjectId(), false);
        if (exam.pattern() == null || exam.pattern().isEmpty()) {
            return pick(userId, pool, count, 3, true);
        }
        List<Row> out = new ArrayList<>();
        for (var section : exam.pattern()) {
            int want = section.attemptAny() != null ? section.attemptAny() : section.questionCount();
            List<Row> same = pool.stream().filter(q -> !out.contains(q) && section.marksEach() != null
                    && Math.abs(q.marks() - section.marksEach().doubleValue()) < 0.01).toList();
            out.addAll(pick(userId, same, want, 3, false));
        }
        if (out.isEmpty()) {
            return pick(userId, pool, count, 3, true);
        }
        return out.subList(0, Math.min(out.size(), MAX_QUESTIONS));
    }

    // ------------------------------------------------------------------ read

    public Map<String, Object> get(UUID userId, UUID sessionId) {
        return sessionView(userId, repo.session(userId, sessionId).orElseThrow(() -> new NotFoundException("The practice session")));
    }

    public List<Map<String, Object>> recent(UUID userId) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Session s : repo.recent(userId, 20)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.id());
            m.put("type", s.type());
            m.put("status", s.status());
            m.put("conceptId", s.conceptId());
            m.put("questionCount", s.questionIds().size());
            m.put("startedAt", s.startedAt());
            m.put("score", s.score());
            m.put("maxScore", s.maxScore());
            out.add(m);
        }
        return out;
    }

    private Map<String, Object> sessionView(UUID userId, Session s) {
        boolean deferred = deferred(s);
        List<Attempt> attempts = repo.attempts(userId, s.id());
        Map<UUID, Attempt> byQuestion = new HashMap<>();
        attempts.forEach(a -> byQuestion.put(a.questionId(), a));
        List<Map<String, Object>> questions = new ArrayList<>();
        for (Row q : bank.load(userId, s.questionIds())) {
            Map<String, Object> qv = bank.view(q, userId);
            Attempt a = byQuestion.get(q.id());
            Map<String, Object> state = new LinkedHashMap<>();
            state.put("submitted", a != null && a.submitted());
            state.put("hintsUsed", a == null ? 0 : a.hintsUsed());
            state.put("solutionViewed", a != null && a.solutionViewed());
            if (a != null && a.submitted() && !deferred) {
                state.put("result", resultOf(q, a));
            }
            if (a != null && !a.submitted() && a.response() != null && a.feedbackSource() == null && WRITTEN.contains(q.type())) {
                state.put("pendingSelfEvaluation", selfEvalPayload(q));
            }
            if (a != null && a.response() != null && !a.submitted()) {
                state.put("response", a.response());
            }
            qv.put("state", state);
            questions.add(qv);
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.id());
        m.put("type", s.type());
        m.put("status", s.status());
        m.put("conceptId", s.conceptId());
        m.put("subjectId", s.subjectId());
        m.put("examId", s.examId());
        m.put("startedAt", s.startedAt());
        m.put("timeLimitMinutes", s.timeLimitMinutes());
        m.put("deadline", deadline(s));
        m.put("feedbackDeferred", deferred);
        m.put("graded", s.type().equals("MOCK_EXAM") || s.type().equals("QUIZ") || s.type().equals("DIAGNOSTIC"));
        m.put("questions", questions);
        m.put("answered", attempts.stream().filter(Attempt::submitted).count());
        m.put("codeRunnerAvailable", runner.available());
        m.put("aiFeedbackAvailable", written.available());
        return m;
    }

    private static boolean deferred(Session s) {
        return s.type().equals("MOCK_EXAM") && s.status().equals("ACTIVE");
    }

    private static Instant deadline(Session s) {
        return s.timeLimitMinutes() == null ? null : s.startedAt().plus(Duration.ofMinutes(s.timeLimitMinutes()));
    }

    private Map<String, Object> selfEvalPayload(Row q) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("modelAnswer", q.modelAnswer());
        m.put("criteria", rubricCriteria(q));
        m.put("marks", q.marks());
        return m;
    }

    private List<Map<String, Object>> rubricCriteria(Row q) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (q.rubric() != null) {
            for (JsonNode c : q.rubric().path("criteria")) {
                out.add(Map.of("id", c.path("id").asString(""), "text", c.path("text").asString(""), "marks", c.path("marks").asDouble(0)));
            }
        }
        return out;
    }

    /** What the screen shows once a question is answered: score, feedback, the correct answer and the explanation. */
    private Map<String, Object> resultOf(Row q, Attempt a) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("correct", a.correct());
        r.put("score", a.score());
        r.put("maxScore", a.maxScore());
        r.put("errorCategory", a.errorCategory());
        r.put("feedbackSource", a.feedbackSource());
        r.put("aiEstimate", a.aiEstimate());
        if (a.aiEstimate()) {
            r.put("aiNote", WrittenFeedbackService.ESTIMATE_NOTE);
        }
        r.put("feedback", a.feedback());
        r.put("explanation", q.explanation());
        r.put("correctAnswer", correctAnswer(q));
        r.put("response", a.response());
        r.put("hintsUsed", a.hintsUsed());
        r.put("solutionViewed", a.solutionViewed());
        return r;
    }

    /** The answer key in a screen-friendly form. Hidden code tests and misconception notes are never included. */
    Object correctAnswer(Row q) {
        JsonNode k = q.answerKey();
        return switch (q.type()) {
            case "SHORT_ANSWER", "LONG_ANSWER" -> Map.of("modelAnswer", q.modelAnswer() == null ? "" : q.modelAnswer(), "criteria", rubricCriteria(q));
            case "CODE" -> Map.of("modelAnswer", q.modelAnswer() == null ? "" : q.modelAnswer());
            default -> k;
        };
    }

    // ------------------------------------------------------------------ hints and solutions

    @Transactional
    public Map<String, Object> hint(UUID userId, UUID sessionId, UUID questionId) {
        Session s = activeSession(userId, sessionId);
        if (s.type().equals("MOCK_EXAM")) {
            throw new ConflictException("HINTS_OFF", "Hints are switched off in a mock exam.");
        }
        Row q = questionOf(userId, s, questionId);
        Attempt a = attemptFor(userId, s, q);
        if (a.submitted()) {
            throw new ConflictException("ALREADY_ANSWERED", "You already answered this question.");
        }
        JsonNode hints = q.hints();
        int count = hints == null || !hints.isArray() ? 0 : hints.size();
        if (a.hintsUsed() >= count) {
            return Map.of("hint", "", "number", a.hintsUsed(), "total", count, "message", count == 0
                    ? "This question has no hints. Try the lesson, or ask the AI tutor for a nudge." : "No more hints for this question.");
        }
        int used = repo.addHint(userId, sessionId, questionId);
        return Map.of("hint", hints.get(used - 1).asString(""), "number", used, "total", count);
    }

    @Transactional
    public Map<String, Object> solution(UUID userId, UUID sessionId, UUID questionId) {
        Session s = repo.session(userId, sessionId).orElseThrow(() -> new NotFoundException("The practice session"));
        if (deferred(s)) {
            throw new ConflictException("SOLUTIONS_LATER", "Solutions are shown after the mock exam is finished.");
        }
        Row q = questionOf(userId, s, questionId);
        Attempt a = attemptFor(userId, s, q);
        repo.markSolutionViewed(userId, sessionId, questionId);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("explanation", q.explanation());
        m.put("correctAnswer", correctAnswer(q));
        m.put("note", a.submitted() ? "" : "You looked at the solution before answering, so this attempt is marked as assisted.");
        return m;
    }

    // ------------------------------------------------------------------ answer

    @Transactional
    public Map<String, Object> answer(UUID userId, UUID sessionId, AnswerRequest req) {
        Session s = repo.session(userId, sessionId).orElseThrow(() -> new NotFoundException("The practice session"));
        if (!s.status().equals("ACTIVE")) {
            throw new ConflictException("SESSION_FINISHED", "This session is already finished.");
        }
        Instant dl = deadline(s);
        if (dl != null && Instant.now().isAfter(dl.plusSeconds(EXAM_GRACE_SECONDS))) {
            throw new ConflictException("TIME_UP", "The time for this exam is over. Finish the exam to see your results.");
        }
        if (req.questionId() == null || req.response() == null || !req.response().isObject()) {
            throw new ValidationException("An answer needs a questionId and a response.");
        }
        if (req.response().toString().length() > MAX_TEXT + 4000) {
            throw new ValidationException("That answer is too long.");
        }
        Row q = questionOf(userId, s, req.questionId());
        Attempt a = attemptFor(userId, s, q);
        if (a.submitted()) {
            throw new ConflictException("ALREADY_ANSWERED", "You already answered this question.");
        }
        JsonNode response = req.response();
        Evaluation ev;
        String source = "RULES";
        boolean aiEstimate = false;
        Object feedback = null;
        if (WRITTEN.contains(q.type())) {
            String text = response.path("text").asString("");
            if (text.length() > MAX_TEXT) {
                throw new ValidationException("A written answer can be up to " + MAX_TEXT + " characters.");
            }
            boolean selfScored = response.has("criterionScores") || response.has("selfScore");
            if (!selfScored) {
                if (text.isBlank()) {
                    throw new ValidationException("Write your answer first.");
                }
                var graded = written.grade(userId, q, text);
                if (graded.isEmpty()) {
                    // No AI (or it failed): keep the text, ask for a self-evaluation against the model answer.
                    repo.saveResult(userId, sessionId, q.id(), response, null, 0, q.marks(), req.timeSpentMs(), "UNKNOWN", null, null, false, false);
                    return Map.of("status", "SELF_EVALUATION_NEEDED", "reason", written.available()
                            ? "The AI could not mark this answer. Compare it with the model answer and score yourself."
                            : "AI marking is not connected. Compare your answer with the model answer and score yourself.",
                            "selfEvaluation", selfEvalPayload(q));
                }
                ev = graded.get().evaluation();
                feedback = graded.get().feedback();
                source = "AI";
                aiEstimate = true;
            } else {
                ev = evaluators.forType(q.type()).evaluate(q.spec(), response);
                source = "SELF";
                Map<String, Object> f = new LinkedHashMap<>();
                f.put("note", "You scored this answer yourself against the rubric.");
                f.put("criterionScores", ev.detail());
                feedback = f;
            }
        } else if (q.type().equals("CODE")) {
            response = codeResponse(q, response);
            ev = evaluators.forType("CODE").evaluate(q.spec(), response);
            Map<String, Object> f = new LinkedHashMap<>(ev.detail());
            f.put("message", ev.feedback());
            f.put("executed", Boolean.TRUE.equals(ev.detail().get("executed")));
            if (!Boolean.TRUE.equals(ev.detail().get("executed"))) {
                f.put("notExecutedNote", "This code was not run. The score comes from your own self-check.");
                source = "SELF";
            }
            feedback = f;
        } else {
            ev = evaluators.forType(q.type()).evaluate(q.spec(), response);
            Map<String, Object> f = new LinkedHashMap<>(ev.detail());
            f.put("message", ev.feedback());
            feedback = f;
        }
        String category = ev.correct() ? "NONE" : mistakes.categorise(userId, q, ev, a, req.timeSpentMs(), sessionId);
        repo.saveResult(userId, sessionId, q.id(), response, ev.correct(), ev.score(), ev.max(), req.timeSpentMs(), category, feedback, source,
                aiEstimate, true);
        repo.deleteDraft(userId, q.id());
        UUID attemptId = repo.attemptId(userId, sessionId, q.id()).orElseThrow();
        events.publishEvent(new AttemptGradedEvent(userId, attemptId, sessionId, s.type(), q.id(), bank.conceptsOf(q.id()), ev.correct(), ev.score(),
                ev.max(), category, a.hintsUsed(), a.solutionViewed(), aiEstimate));
        if (deferred(s)) {
            return Map.of("status", "SAVED", "message", "Answer saved. Results are shown when you finish the exam.");
        }
        Attempt saved = repo.attempt(userId, sessionId, q.id()).orElseThrow();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", "GRADED");
        out.putAll(resultOf(q, saved));
        return out;
    }

    /** Runs the tests on the server when a code runner is connected; otherwise the answer is scored by the student's self-check. */
    private JsonNode codeResponse(Row q, JsonNode response) {
        String source = response.path("source").asString("");
        if (source.length() > 20_000) {
            throw new ValidationException("The code is too long (20,000 characters at most).");
        }
        if (runner.available() && q.codeSpec() != null && q.codeSpec().path("tests").isArray() && !q.codeSpec().path("tests").isEmpty()) {
            int passed = 0;
            int total = 0;
            List<Map<String, Object>> results = new ArrayList<>();
            for (JsonNode t : q.codeSpec().path("tests")) {
                total++;
                boolean hidden = t.path("hidden").asBoolean(false);
                var r = runner.run(q.codeSpec().path("language").asString("python"), source, t.path("input").asString(""));
                boolean ok = r.ok() && r.stdout().strip().equals(t.path("expected").asString("").strip());
                passed += ok ? 1 : 0;
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", t.path("id").asString(""));
                row.put("passed", ok);
                row.put("hidden", hidden);
                if (!hidden) {
                    row.put("actual", r.stdout().strip());
                    row.put("error", r.ok() ? "" : r.status());
                }
                results.add(row);
            }
            var out = mapper.createObjectNode();
            out.put("source", source);
            out.put("passed", passed);
            out.put("total", total);
            out.set("tests", mapper.valueToTree(results));
            return out;
        }
        var out = mapper.createObjectNode();
        out.put("source", source);
        out.set("selfChecked", response.path("selfChecked").isArray() ? response.path("selfChecked") : mapper.createArrayNode());
        return out;
    }

    /** Runs the student's code once (not graded). */
    public Map<String, Object> runCode(UUID userId, UUID questionId, String source, String stdin) {
        Row q = bank.require(userId, questionId);
        if (!q.type().equals("CODE")) {
            throw new ValidationException("This question does not take code.");
        }
        var r = runner.run(q.codeSpec() == null ? "python" : q.codeSpec().path("language").asString("python"), source, stdin);
        return Map.of("stdout", r.stdout(), "stderr", r.stderr(), "status", r.status(), "timeSeconds", r.timeSeconds(), "ok", r.ok());
    }

    // ------------------------------------------------------------------ complete and results

    @Transactional
    public Map<String, Object> complete(UUID userId, UUID sessionId) {
        Session s = repo.session(userId, sessionId).orElseThrow(() -> new NotFoundException("The practice session"));
        if (s.status().equals("ACTIVE")) {
            List<Row> rows = bank.load(userId, s.questionIds());
            double score = 0;
            double max = 0;
            for (Row q : rows) {
                Attempt a = repo.attempt(userId, sessionId, q.id()).orElse(null);
                max += q.marks();
                if (a != null && a.submitted()) {
                    score += a.score();
                }
            }
            repo.completeSession(sessionId, "COMPLETED", score, max);
            events.publishEvent(new com.smartstudy.motivation.LearningActionEvent(userId, "SESSION_COMPLETED", s.domain(), sessionId,
                    null, s.type()));
        }
        return results(userId, sessionId);
    }

    public Map<String, Object> results(UUID userId, UUID sessionId) {
        Session s = repo.session(userId, sessionId).orElseThrow(() -> new NotFoundException("The practice session"));
        if (s.status().equals("ACTIVE")) {
            throw new ConflictException("SESSION_ACTIVE", "Finish the session to see its results.");
        }
        List<Row> rows = bank.load(userId, s.questionIds());
        Map<UUID, Attempt> att = new HashMap<>();
        repo.attempts(userId, sessionId).forEach(a -> att.put(a.questionId(), a));
        List<Map<String, Object>> items = new ArrayList<>();
        Map<String, double[]> perConcept = new LinkedHashMap<>();
        Map<UUID, String> conceptTitles = new HashMap<>();
        Map<String, Integer> categories = new LinkedHashMap<>();
        boolean anyAi = false;
        for (Row q : rows) {
            Attempt a = att.get(q.id());
            Map<String, Object> it = new LinkedHashMap<>();
            it.put("questionId", q.id());
            it.put("type", q.type());
            it.put("stem", q.stem());
            it.put("marks", q.marks());
            boolean answered = a != null && a.submitted();
            it.put("answered", answered);
            if (answered) {
                it.putAll(resultOf(q, a));
                anyAi |= a.aiEstimate();
                if (!a.correct()) {
                    categories.merge(a.errorCategory(), 1, Integer::sum);
                }
            } else {
                it.put("explanation", q.explanation());
                it.put("correctAnswer", correctAnswer(q));
            }
            items.add(it);
            for (UUID cid : bank.conceptsOf(q.id()).stream().limit(1).toList()) {
                String title = conceptTitles.computeIfAbsent(cid, k -> concepts.visible(userId, k).map(ConceptInfo::title).orElse("This topic"));
                double[] acc = perConcept.computeIfAbsent(cid + "|" + title, k -> new double[2]);
                acc[0] += answered ? a.score() : 0;
                acc[1] += q.marks();
            }
        }
        List<Map<String, Object>> breakdown = new ArrayList<>();
        perConcept.forEach((k, v) -> {
            String[] p = k.split("\\|", 2);
            breakdown.add(Map.of("conceptId", p[0], "title", p[1], "score", round(v[0]), "max", round(v[1]), "percent", v[1] == 0 ? 0 : (int) Math.round(100 * v[0] / v[1])));
        });
        breakdown.sort(Comparator.comparingInt(m -> (int) m.get("percent")));
        double score = s.score() == null ? 0 : s.score();
        double max = s.maxScore() == null ? 0 : s.maxScore();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("sessionId", sessionId);
        m.put("type", s.type());
        m.put("conceptId", s.conceptId());
        m.put("score", round(score));
        m.put("maxScore", round(max));
        m.put("percent", max == 0 ? 0 : (int) Math.round(100 * score / max));
        m.put("answered", att.values().stream().filter(Attempt::submitted).count());
        m.put("questionCount", rows.size());
        m.put("items", items);
        m.put("byConcept", breakdown);
        m.put("errorCategories", categories);
        m.put("hasAiEstimate", anyAi);
        if (anyAi) {
            m.put("aiNote", WrittenFeedbackService.ESTIMATE_NOTE);
        }
        m.put("nextSteps", nextSteps(s, breakdown, categories, att.size() < rows.size() || att.values().stream().anyMatch(a -> !a.submitted())));
        return m;
    }

    private List<Map<String, Object>> nextSteps(Session s, List<Map<String, Object>> breakdown, Map<String, Integer> categories, boolean skipped) {
        List<Map<String, Object>> steps = new ArrayList<>();
        if (!breakdown.isEmpty() && (int) breakdown.getFirst().get("percent") < 70) {
            var w = breakdown.getFirst();
            steps.add(Map.of("kind", "REVIEW_LESSON", "label", "Re-read the lesson: " + w.get("title"), "conceptId", w.get("conceptId")));
            steps.add(Map.of("kind", "PRACTICE", "label", "Practise more: " + w.get("title"), "conceptId", w.get("conceptId")));
        } else if (!breakdown.isEmpty()) {
            steps.add(Map.of("kind", "PRACTICE", "label", "Try a harder set on " + breakdown.getFirst().get("title"), "conceptId", breakdown.getFirst().get("conceptId")));
        }
        if (categories.getOrDefault("FORGOTTEN", 0) > 0) {
            steps.add(Map.of("kind", "NOTE", "label", "You got something wrong that you knew before — a short review soon will help it stick."));
        }
        if (categories.getOrDefault("CARELESS", 0) > 0) {
            steps.add(Map.of("kind", "NOTE", "label", "Some mistakes look careless — slow down and re-read the question once before answering."));
        }
        if (skipped) {
            steps.add(Map.of("kind", "NOTE", "label", "Some questions were not answered. Unanswered questions count as zero."));
        }
        return steps;
    }

    // ------------------------------------------------------------------ explain a mistake (optional AI)

    public Map<String, Object> explainMistake(UUID userId, UUID sessionId, UUID questionId) {
        Session s = repo.session(userId, sessionId).orElseThrow(() -> new NotFoundException("The practice session"));
        if (deferred(s)) {
            throw new ConflictException("SOLUTIONS_LATER", "Explanations are shown after the mock exam is finished.");
        }
        Row q = questionOf(userId, s, questionId);
        Attempt a = repo.attempt(userId, sessionId, questionId).filter(Attempt::submitted)
                .orElseThrow(() -> new ConflictException("NOT_ANSWERED", "Answer the question first."));
        return Map.of("explanation", mistakes.explainWithAi(userId, q, a, correctAnswer(q)), "source", "AI");
    }

    // ------------------------------------------------------------------ drafts

    public void saveDraft(UUID userId, UUID questionId, String content) {
        bank.require(userId, questionId);
        if (content == null || content.length() > MAX_TEXT) {
            throw new ValidationException("A draft can be up to " + MAX_TEXT + " characters.");
        }
        repo.saveDraft(userId, questionId, content);
    }

    public Map<String, Object> draft(UUID userId, UUID questionId) {
        bank.require(userId, questionId);
        return Map.of("content", repo.draft(userId, questionId).orElse(""));
    }

    // ------------------------------------------------------------------ helpers

    private Session activeSession(UUID userId, UUID sessionId) {
        Session s = repo.session(userId, sessionId).orElseThrow(() -> new NotFoundException("The practice session"));
        if (!s.status().equals("ACTIVE")) {
            throw new ConflictException("SESSION_FINISHED", "This session is already finished.");
        }
        return s;
    }

    private Row questionOf(UUID userId, Session s, UUID questionId) {
        if (questionId == null || !s.questionIds().contains(questionId)) {
            throw new NotFoundException("The question");
        }
        return bank.require(userId, questionId);
    }

    private Attempt attemptFor(UUID userId, Session s, Row q) {
        repo.ensureAttempt(userId, s.id(), q.id(), q.marks());
        return repo.attempt(userId, s.id(), q.id()).orElseThrow();
    }

    private static double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
