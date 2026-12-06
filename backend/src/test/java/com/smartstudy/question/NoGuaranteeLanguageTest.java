package com.smartstudy.question;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * M.6: no predictive or guarantee wording about exam questions anywhere in the product (backend code, seed content
 * and the React app). The fixed note "Future questions cannot be guaranteed." is the only allowed use of the word.
 */
class NoGuaranteeLanguageTest {

    static final Pattern BANNED = Pattern.compile(
            "(questions?|topics?|units?|this) (that |which )?(will|is going to|are going to) (surely |definitely )?(come|appear|be asked)"
                    + "|will (surely |definitely )?(come|appear|be asked) in (the|your|this|next) (exam|paper|test)"
                    + "|sure[- ]shot|guaranteed (question|to)|expected to (come|appear) in|100% (sure|coming)|predicted (question|paper)"
                    + "|likely (exam )?questions",
            Pattern.CASE_INSENSITIVE);

    @Test
    void sourcesContainNoGuaranteeLanguage() throws IOException {
        List<String> hits = new ArrayList<>();
        for (Path root : List.of(Path.of("src/main"), Path.of("../frontend/src"))) {
            if (!Files.exists(root)) {
                continue;
            }
            try (Stream<Path> files = Files.walk(root)) {
                for (Path f : files.filter(Files::isRegularFile).filter(NoGuaranteeLanguageTest::isText).toList()) {
                    String text = Files.readString(f);
                    var m = BANNED.matcher(text);
                    while (m.find()) {
                        hits.add(f + ": " + m.group());
                    }
                    if (text.toLowerCase(Locale.ROOT).contains("guarantee")) {
                        for (String line : text.split("\n")) {
                            if (line.toLowerCase(Locale.ROOT).contains("guarantee") && !line.contains("cannot be guaranteed")
                                    && !line.contains("NoGuaranteeLanguage") && !line.contains("guarantee language")) {
                                hits.add(f + ": " + line.trim());
                            }
                        }
                    }
                }
            }
        }
        assertThat(hits).isEmpty();
    }

    @Test
    void patternNoteIsTheFixedWording() {
        assertThat(QuestionDtos.PATTERN_NOTE).isEqualTo("Based on past papers only. Future questions cannot be guaranteed.");
    }

    private static boolean isText(Path p) {
        String n = p.getFileName().toString();
        return n.endsWith(".java") || n.endsWith(".json") || n.endsWith(".ts") || n.endsWith(".tsx") || n.endsWith(".yml")
                || n.endsWith(".sql") || n.endsWith(".md");
    }
}
