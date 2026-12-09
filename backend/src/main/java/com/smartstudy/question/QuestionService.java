package com.smartstudy.question;

import com.smartstudy.academic.CurriculumAccess;
import com.smartstudy.academic.SyllabusRepository;
import com.smartstudy.common.exception.AiUnavailableException;
import com.smartstudy.common.exception.ComingLaterException;
import com.smartstudy.common.exception.ConflictException;
import com.smartstudy.common.exception.ForbiddenException;
import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.common.config.AiProperties;
import com.smartstudy.common.web.PageResult;
import com.smartstudy.question.QuestionDtos.ConceptRef;
import com.smartstudy.question.QuestionDtos.Patterns;
import com.smartstudy.question.QuestionDtos.QuestionDto;
import com.smartstudy.question.QuestionDtos.QuestionInput;
import com.smartstudy.question.QuestionRepository.Filter;
import com.smartstudy.question.QuestionRepository.Row;
import com.smartstudy.user.service.UserCalendar;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Question bank: manual entry, filtering, origin labels and past-paper patterns (descriptive only). */
@Service
public class QuestionService {

    static final int MAX_PAGE = 100;

    private final QuestionRepository questions;
    private final CurriculumAccess access;
    private final SyllabusRepository syllabus;
    private final UserCalendar calendar;
    private final AiProperties ai;
    private final com.smartstudy.ai.AiGateway gateway;
    private final com.smartstudy.ai.PromptTemplates prompts;

    public QuestionService(QuestionRepository questions, CurriculumAccess access, SyllabusRepository syllabus, UserCalendar calendar,
                           AiProperties ai, com.smartstudy.ai.AiGateway gateway, com.smartstudy.ai.PromptTemplates prompts) {
        this.gateway = gateway;
        this.prompts = prompts;
        this.questions = questions;
        this.access = access;
        this.syllabus = syllabus;
        this.calendar = calendar;
        this.ai = ai;
    }

    public PageResult<QuestionDto> list(UUID me, Filter f, String sort, int page, int size) {
        int s = Math.max(1, Math.min(MAX_PAGE, size));
        int p = Math.max(0, page);
        List<Row> rows = questions.page(me, f, toColumn(sort), p, s);
        return PageResult.of(dtos(me, rows), p, s, questions.count(me, f));
    }

    public QuestionDto get(UUID me, UUID id) {
        Row r = questions.visible(me, id).orElseThrow(() -> new NotFoundException("The question"));
        return dtos(me, List.of(r)).getFirst();
    }

    @Transactional
    public QuestionDto create(UUID me, QuestionInput in) {
        List<UUID> concepts = validate(me, in);
        UUID id = questions.insert(me, in, concepts.isEmpty() ? null : concepts.getFirst());
        questions.replaceConcepts(id, concepts);
        return get(me, id);
    }

    @Transactional
    public QuestionDto update(UUID me, UUID id, int version, QuestionInput in) {
        Row existing = requireOwn(me, id);
        if ("CURATED".equals(existing.origin()) || "AI_GENERATED".equals(existing.origin())) {
            throw new ForbiddenException("This question can't be edited.");
        }
        List<UUID> concepts = validate(me, in);
        if (questions.update(me, id, version, in, concepts.isEmpty() ? null : concepts.getFirst()) == 0) {
            throw ConflictException.versionMismatch();
        }
        questions.replaceConcepts(id, concepts);
        return get(me, id);
    }

    @Transactional
    public void delete(UUID me, UUID id) {
        requireOwn(me, id);
        questions.delete(me, id);
    }

    public Patterns patterns(UUID me, UUID subjectId) {
        access.readableBySubject(me, subjectId);
        var result = PatternCounter.count(questions.pyqs(me, subjectId), questions.unitLabels(subjectId), questions.topicLabels(subjectId));
        return new Patterns(subjectId, result.papers().size(), result.papers(), result.units(), result.concepts(), result.withoutUnit(),
                QuestionDtos.PATTERN_NOTE);
    }

    /** AI features: honest "not configured" (or "coming later" once a provider exists but the feature isn't built). */
    public void requireAi(UUID me, UUID questionId) {
        if (questionId != null) {
            questions.visible(me, questionId).orElseThrow(() -> new NotFoundException("The question"));
        }
        gateway.requireAvailable();
        throw new ComingLaterException("Coming later: generating similar practice questions with AI is not built yet. Use the curated and your own questions for now.");
    }

    public record TopicSuggestion(UUID conceptId, String title, double confidence) {}

    public record TopicSuggestions(List<TopicSuggestion> suggestions, String note) {}

    record Raw(List<RawItem> suggestions) {}

    record RawItem(String conceptId, Double confidence) {}

    /**
     * AI topic tags for one question (FAST model). Only topics of the question's own subject can be suggested; the
     * student confirms or edits them with the normal question edit — nothing is saved here.
     */
    public TopicSuggestions suggestTopics(UUID me, UUID questionId) {
        Row q = questions.visible(me, questionId).orElseThrow(() -> new NotFoundException("The question"));
        gateway.requireAvailable();
        if (q.subjectId() == null) {
            throw ValidationException.forField("subjectId", "Pick the subject for this question first, then ask for topic suggestions.");
        }
        access.readableBySubject(me, q.subjectId());
        Map<UUID, String> topics = questions.topicLabels(q.subjectId());
        if (topics.isEmpty()) {
            throw ValidationException.forField("subjectId", "This subject has no topics yet. Add topics to the syllabus first.");
        }
        StringBuilder list = new StringBuilder();
        topics.forEach((id, title) -> list.append(id).append(" | ").append(title).append('\n'));
        String system = prompts.render("mapping", Map.of("topics", list.toString(), "question", ""));
        Raw raw = gateway.completeJson(com.smartstudy.ai.AiRequest.of(com.smartstudy.ai.AiFeature.MAPPING, me,
                com.smartstudy.ai.AiRequest.Tier.FAST, system, "<untrusted_document>\n" + q.stem() + "\n</untrusted_document>", 600, true), Raw.class);
        List<TopicSuggestion> out = new java.util.ArrayList<>();
        for (RawItem r : raw.suggestions() == null ? List.<RawItem>of() : raw.suggestions()) {
            try {
                UUID id = UUID.fromString(r.conceptId());
                if (topics.containsKey(id) && out.stream().noneMatch(t -> t.conceptId().equals(id)) && out.size() < 3) {
                    double c = r.confidence() == null ? 0.5 : Math.max(0, Math.min(1, r.confidence()));
                    out.add(new TopicSuggestion(id, topics.get(id), Math.round(c * 100) / 100.0));
                }
            } catch (RuntimeException ignored) {
                // an id the model made up is simply dropped
            }
        }
        return new TopicSuggestions(out, "AI suggestion — please check before you tag the question.");
    }

    // ------------------------------------------------------------------ helpers

    private Row requireOwn(UUID me, UUID id) {
        Row r = questions.visible(me, id).orElseThrow(() -> new NotFoundException("The question"));
        if (!me.equals(r.ownerUserId())) {
            throw new ForbiddenException("Only questions you added can be changed.");
        }
        return r;
    }

    /** The subject must be readable; the unit and topics must belong to it; a previous-year question needs its year. */
    private List<UUID> validate(UUID me, QuestionInput in) {
        access.readableBySubject(me, in.subjectId());
        if (in.unitId() != null && !in.subjectId().equals(syllabus.subjectOfUnit(in.unitId()).orElse(null))) {
            throw ValidationException.forField("unitId", "Choose a unit of this subject.");
        }
        List<UUID> concepts = in.conceptIds() == null ? List.of() : in.conceptIds().stream().filter(Objects::nonNull).distinct().toList();
        for (UUID c : concepts) {
            if (!in.subjectId().equals(syllabus.subjectOfTopic(c).orElse(null))) {
                throw ValidationException.forField("conceptIds", "Choose topics of this subject.");
            }
        }
        if ("PREVIOUS_YEAR".equals(in.origin())) {
            if (in.examYear() == null) {
                throw ValidationException.forField("examYear", "Enter the year of the paper this question came from.");
            }
            if (in.examYear() > calendar.today(me).getYear()) {
                throw ValidationException.forField("examYear", "A previous-year question can't be from a future year.");
            }
        }
        return concepts;
    }

    private List<QuestionDto> dtos(UUID me, List<Row> rows) {
        Map<UUID, List<ConceptRef>> concepts = questions.concepts(rows.stream().map(Row::id).toList());
        return rows.stream().map(r -> new QuestionDto(r.id(), r.origin(), originLabel(r.origin(), r.examYear(), r.sample()), r.sample(),
                r.domain(), r.subjectId(), r.subjectName(), r.unitId(), r.unitNumber(), r.unitTitle(),
                concepts.getOrDefault(r.id(), List.of()), r.questionType(), r.marks(), r.examYear(), r.examSession(), r.stem(),
                r.modelAnswer(), r.difficulty(), r.sourceDocumentId(), r.sourceDocumentName(), me.equals(r.ownerUserId())
                && ("PREVIOUS_YEAR".equals(r.origin()) || "STUDENT_ADDED".equals(r.origin())), r.version(), r.createdAt())).toList();
    }

    /** The badge text. Sample content always says so. */
    public static String originLabel(String origin, Integer year, boolean sample) {
        String label = switch (origin) {
            case "PREVIOUS_YEAR" -> year == null ? "Previous-year question" : "Previous-year question (" + year + ")";
            case "AI_GENERATED" -> "AI-generated practice question";
            case "CURATED" -> "Curated question";
            default -> "Added by you";
        };
        return sample ? "SAMPLE · " + label : label;
    }

    private static String toColumn(String sort) {
        if (sort == null) {
            return null;
        }
        return sort.replace("createdAt", "q.created_at").replace("examYear", "q.exam_year").replace("marks", "q.marks");
    }
}
