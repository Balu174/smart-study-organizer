package com.smartstudy.ai;

import com.smartstudy.common.config.AiProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/** Chooses the provider from {@code AI_PROVIDER}. No key (or an unknown provider) means the disabled provider. */
@Configuration
public class AiConfig {

    @Bean
    public AiProvider aiProvider(AiProperties props, JsonMapper mapper) {
        if (!props.isConfigured()) {
            return new DisabledAiProvider();
        }
        return "anthropic".equalsIgnoreCase(props.provider())
                ? new AnthropicProvider(props, mapper)
                : new OpenAiCompatibleProvider(props, mapper);
    }
}
