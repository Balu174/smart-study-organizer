package com.smartstudy.companion.service;

import com.smartstudy.ai.AiFeature;
import com.smartstudy.ai.AiGateway;
import com.smartstudy.ai.AiRequest;
import com.smartstudy.ai.AiResponse;
import com.smartstudy.ai.PromptTemplates;
import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.jdbc.JsonbSupport;
import com.smartstudy.companion.dto.CompanionDtos.Action;
import com.smartstudy.companion.dto.CompanionDtos.ConversationDto;
import com.smartstudy.companion.dto.CompanionDtos.MessageDto;
import com.smartstudy.companion.dto.CompanionDtos.NewConversation;
import com.smartstudy.companion.dto.CompanionDtos.Overview;
import com.smartstudy.companion.dto.CompanionDtos.PageContext;
import com.smartstudy.companion.dto.CompanionDtos.QuickLink;
import com.smartstudy.companion.dto.CompanionDtos.SendMessage;
import com.smartstudy.companion.model.CompanionSettings;
import com.smartstudy.companion.repository.CompanionSettingsRepository;
import com.smartstudy.companion.repository.ConversationRepository;
import com.smartstudy.companion.repository.ConversationRepository.ConversationRow;
import com.smartstudy.companion.repository.ConversationRepository.MessageRow;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** The AI tutor: conversations, the prompt (policy + scoped context), streaming and validated action buttons. */
@Service
public class TutorService {

    static final int HISTORY_TURNS = 12;
    static final int MAX_CONVERSATIONS_TITLE = 60;

    private final ConversationRepository conversations;
    private final CompanionSettingsRepository settings;
    private final ContextBuilder contexts;
    private final AiGateway gateway;
    private final PromptTemplates prompts;
    private final JsonMapper mapper;
    private final JsonbSupport jsonb;

    public TutorService(ConversationRepository conversations, CompanionSettingsRepository settings, ContextBuilder contexts,
                        AiGateway gateway, PromptTemplates prompts, JsonMapper mapper, JsonbSupport jsonb) {
        this.conversations = conversations;
        this.settings = settings;
        this.contexts = contexts;
        this.gateway = gateway;
        this.prompts = prompts;
        this.mapper = mapper;
        this.jsonb = jsonb;
    }

    public Overview overview(UUID userId) {
        CompanionSettings s = loadSettings(userId);
        boolean ai = gateway.available();
        List<QuickLink> links = List.of(new QuickLink("Today's plan", "/app"), new QuickLink("My exams and study plans", "/app/college/exams"),
                new QuickLink("My skill goals", "/app/skills"), new QuickLink("Help and status", "/app/help"));
        return new Overview(ai, TutorPolicy.greeting(s),
                ai ? null : "The AI tutor isn't set up yet — see README › Configure AI. Everything else in the app still works.",
                links, List.of("Explain this simpler", "Give me a hint", "Quiz me", "What should I do next?", "Why did I get this wrong?", "Find resources"));
    }

    public List<ConversationDto> list(UUID userId, String contextType, UUID contextId) {
        return conversations.list(userId, contextType, contextId).stream().map(TutorService::dto).toList();
    }

    public ConversationDto create(UUID userId, NewConversation in) {
        String type = in.contextType() == null ? "GENERAL" : in.contextType();
        if (!"GENERAL".equals(type) && in.contextId() == null) {
            throw com.smartstudy.common.exception.ValidationException.forField("contextId", "Say which item this chat is about.");
        }
        UUID id = conversations.create(userId, in.domain() == null ? "GENERAL" : in.domain(), type,
                "GENERAL".equals(type) ? null : in.contextId(), "New chat");
        return dto(conversations.find(userId, id).orElseThrow());
    }

    public List<MessageDto> messages(UUID userId, UUID conversationId) {
        require(userId, conversationId);
        return conversations.messages(conversationId).stream().map(this::dto).toList();
    }

    /** Fails with 404 (not yours) or 503 (AI not set up) before a stream is opened. */
    public void preflight(UUID userId, UUID conversationId) {
        require(userId, conversationId);
        gateway.requireAvailable();
    }

    public void delete(UUID userId, UUID conversationId) {
        if (conversations.delete(userId, conversationId) == 0) {
            throw new NotFoundException("The conversation");
        }
    }

    /** Sends the student's message; {@code onDelta} (nullable) receives streamed text. Returns the saved answer. */
    public MessageDto send(UUID userId, UUID conversationId, SendMessage in, Consumer<String> onDelta) {
        ConversationRow conv = require(userId, conversationId);
        gateway.requireAvailable();
        List<MessageRow> history = conversations.messages(conversationId);
        AiRequest request = buildRequest(userId, conv, history, in);
        conversations.addMessage(conversationId, "USER", in.content().trim(), null, 0, 0, null);
        if (history.isEmpty()) {
            String t = in.content().trim().replaceAll("\\s+", " ");
            conversations.setTitle(conversationId, t.length() > MAX_CONVERSATIONS_TITLE ? t.substring(0, MAX_CONVERSATIONS_TITLE) + "…" : t);
        }
        AiResponse res;
        ActionTagFilter filter = onDelta == null ? null : new ActionTagFilter(onDelta);
        if (filter != null) {
            res = gateway.stream(request, filter::accept);
            filter.finish();
        } else {
            res = gateway.complete(request);
        }
        Parsed parsed = splitActions(userId, res.text());
        MessageRow saved = conversations.addMessage(conversationId, "ASSISTANT", parsed.text(),
                parsed.actions().isEmpty() ? null : parsed.actions(), res.inputTokens(), res.outputTokens(), res.model());
        return dto(saved);
    }

    /** Package-visible so tests can check exactly what the model is told (including the graded-attempt flag). */
    AiRequest buildRequest(UUID userId, ConversationRow conv, List<MessageRow> history, SendMessage in) {
        CompanionSettings s = loadSettings(userId);
        PageContext page = in.page();
        boolean graded = page != null && page.gradedAttemptActive();
        String context = contexts.build(userId, page, conv.contextType(), conv.contextId());
        String system = prompts.render("tutor_system", TutorPolicy.values(s, context, graded));
        List<AiRequest.Turn> turns = new ArrayList<>();
        int from = Math.max(0, history.size() - HISTORY_TURNS);
        for (MessageRow m : history.subList(from, history.size())) {
            if ("USER".equals(m.role()) || "ASSISTANT".equals(m.role())) {
                turns.add(new AiRequest.Turn("USER".equals(m.role()) ? AiRequest.Role.USER : AiRequest.Role.ASSISTANT, m.content()));
            }
        }
        turns.add(new AiRequest.Turn(AiRequest.Role.USER, in.content().trim()));
        return new AiRequest(AiFeature.TUTOR_CHAT, userId, AiRequest.Tier.PRIMARY, system, turns, 1500, false);
    }

    record Parsed(String text, List<Action> actions) {}

    /** Removes the optional {@code <actions>} line and keeps only actions that are on the allow-list and refer to the student's own items. */
    Parsed splitActions(UUID userId, String raw) {
        int at = raw.indexOf(ActionTagFilter.OPEN);
        if (at < 0) {
            return new Parsed(raw.strip(), List.of());
        }
        String text = raw.substring(0, at).strip();
        int end = raw.indexOf("</actions>", at);
        String body = raw.substring(at + ActionTagFilter.OPEN.length(), end < 0 ? raw.length() : end);
        List<Action> ok = new ArrayList<>();
        try {
            List<Action> parsed = mapper.readValue(body.strip(), new TypeReference<List<Action>>() {});
            for (Action a : parsed) {
                if (ok.size() == 3 || a == null || a.action() == null) {
                    continue;
                }
                switch (a.action()) {
                    case "OPEN_PAGE" -> {
                        if (a.path() != null && TutorPolicy.PAGES.contains(a.path())) {
                            ok.add(new Action("OPEN_PAGE", a.path(), label(a.label(), "Open page"), null));
                        }
                    }
                    case "OPEN_LESSON", "START_PRACTICE", "START_GAP_DIAGNOSIS" -> {
                        if (a.conceptId() != null && contexts.concept(userId, a.conceptId()).isPresent()) {
                            ok.add(new Action(a.action(), null, label(a.label(), a.action().replace('_', ' ').toLowerCase()), a.conceptId()));
                        }
                    }
                    default -> { }
                }
            }
        } catch (RuntimeException e) {
            // A broken suggestion line is simply dropped; the answer text is still shown.
        }
        return new Parsed(text, ok);
    }

    private static String label(String s, String fallback) {
        return s == null || s.isBlank() ? fallback : s.strip().substring(0, Math.min(s.strip().length(), 60));
    }

    private ConversationRow require(UUID userId, UUID id) {
        return conversations.find(userId, id).orElseThrow(() -> new NotFoundException("The conversation"));
    }

    private CompanionSettings loadSettings(UUID userId) {
        return settings.findByUserId(userId).orElseGet(() -> {
            settings.insertDefaults(userId);
            return settings.findByUserId(userId).orElseThrow();
        });
    }

    private static ConversationDto dto(ConversationRow c) {
        return new ConversationDto(c.id(), c.domain(), c.contextType(), c.contextId(), c.title(), c.updatedAt());
    }

    private MessageDto dto(MessageRow m) {
        List<Action> actions = m.actionsJson() == null ? List.of() : mapper.readValue(m.actionsJson(), new TypeReference<List<Action>>() {});
        return new MessageDto(m.id(), m.role(), m.content(), actions, m.createdAt());
    }
}
