package com.smartstudy.resource;

import static org.assertj.core.api.Assertions.assertThat;

import com.smartstudy.resource.ResourceRanker.Candidate;
import com.smartstudy.resource.ResourceRanker.Context;
import com.smartstudy.resource.ResourceRanker.Relevance;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ResourceRankerTest {

    static final Context CTX = new Context("BEGINNER", "en", true, "BALANCED");

    static Candidate cand(String title, Relevance rel, Boolean mine, int helpful, int notHelpful) {
        return new Candidate(UUID.randomUUID(), title, "BEGINNER", "en", Set.of("VISUAL"), rel, "Loops", false, mine, null, helpful, notHelpful,
                false, true, "NEEDS_REVIEW");
    }

    @Test
    void ownAndOtherStudentsFeedbackChangeTheOrder() {
        Candidate a = cand("A resource", Relevance.CONCEPT, null, 0, 0);
        Candidate b = cand("B resource", Relevance.CONCEPT, null, 0, 0);
        assertThat(ResourceRanker.rank(List.of(a, b), CTX).getFirst().candidate().title()).isEqualTo("A resource");   // tie: by title

        Candidate bLiked = cand("B resource", Relevance.CONCEPT, null, 12, 0);
        var ranked = ResourceRanker.rank(List.of(a, bLiked), CTX);
        assertThat(ranked.getFirst().candidate().title()).isEqualTo("B resource");
        assertThat(ranked.getFirst().reasons()).contains("Rated helpful by 12 students");

        Candidate aDisliked = cand("A resource", Relevance.CONCEPT, false, 0, 0);
        assertThat(ResourceRanker.rank(List.of(aDisliked, b), CTX).getFirst().candidate().title()).isEqualTo("B resource");
        Candidate bLikedByMe = cand("B resource", Relevance.CONCEPT, true, 0, 0);
        assertThat(ResourceRanker.rank(List.of(a, bLikedByMe), CTX).getFirst().candidate().title()).isEqualTo("B resource");
    }

    @Test
    void relevanceBeatsAHighRatingAndEveryItemExplainsWhy() {
        Candidate exact = cand("Exact match", Relevance.CONCEPT, null, 0, 0);
        Candidate popular = cand("Popular but broader", Relevance.CONTAINER, null, 40, 0);
        var ranked = ResourceRanker.rank(List.of(popular, exact), CTX);
        assertThat(ranked.getFirst().candidate().title()).isEqualTo("Exact match");
        assertThat(ranked).allSatisfy(r -> assertThat(r.reasons()).isNotEmpty());
        assertThat(String.join(" · ", ranked.getFirst().reasons())).contains("Matches Loops", "Beginner level", "Visual explanations");
    }

    @Test
    void levelAndLanguageMatter() {
        Candidate advanced = new Candidate(UUID.randomUUID(), "Advanced text", "ADVANCED", "en", Set.of(), Relevance.CONCEPT, "Loops", false, null, null, 0, 0,
                false, true, "REVIEWED");
        Candidate hindi = new Candidate(UUID.randomUUID(), "Other language", "BEGINNER", "hi", Set.of(), Relevance.CONCEPT, "Loops", false, null, null, 0, 0,
                false, true, "REVIEWED");
        Candidate fit = cand("Fits", Relevance.CONCEPT, null, 0, 0);
        assertThat(ResourceRanker.rank(List.of(advanced, hindi, fit), CTX).getFirst().candidate().title()).isEqualTo("Fits");
    }
}
