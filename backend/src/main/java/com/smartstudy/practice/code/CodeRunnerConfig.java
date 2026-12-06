package com.smartstudy.practice.code;

import com.smartstudy.common.config.CodeRunnerProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration
public class CodeRunnerConfig {

    @Bean
    public CodeRunner codeRunner(CodeRunnerProperties props, JsonMapper mapper) {
        return props.isConfigured() ? new Judge0CodeRunner(props.judge0Url(), props.judge0ApiKey(), mapper) : new DisabledCodeRunner();
    }
}
