package com.smartstudy.resource;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public final class ResourceDtos {

    private ResourceDtos() {}

    public record Input(
            @NotNull String resourceType,
            @NotBlank @Size(max = 200) String title,
            @Size(max = 2000) String url,
            UUID documentId,
            @Size(max = 120) String providerName,
            @Size(max = 2000) String description,
            @Size(max = 8) String language,
            String level,
            @Size(max = 8) List<@Size(max = 30) String> teachingStyle) {}

    public record LinkInput(@NotNull String targetType, @NotNull UUID targetId) {}

    public record FeedbackInput(boolean helpful, Integer clarity, @Size(max = 1000) String comment) {}

    public record Link(UUID id, String targetType, UUID targetId, String domain, String targetTitle) {}

    public record Dto(UUID id, String resourceType, String title, String url, UUID documentId, String providerName, String description,
                      String language, String level, List<String> teachingStyle, boolean curated, boolean mine, String reviewStatus,
                      List<Link> links, Boolean myHelpful, Integer myClarity, int helpfulCount, int notHelpfulCount, int version) {}

    public record Recommendation(Dto resource, double score, List<String> why) {}

    public record SearchSuggestion(String query, String type, String why, String searchUrl) {}

    public record Recommendations(List<Recommendation> items, List<SearchSuggestion> searchSuggestions, boolean aiAvailable) {}
}
