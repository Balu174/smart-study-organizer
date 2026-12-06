package com.smartstudy.practice.code;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import tools.jackson.databind.json.JsonMapper;

class Judge0CodeRunnerTest {

    @Test
    void disabledRunnerSaysItIsNotSetUpInsteadOfPretending() {
        CodeRunner r = new DisabledCodeRunner();
        assertThat(r.available()).isFalse();
        assertThatThrownBy(() -> r.run("python", "print(1)", ""))
                .hasMessageContaining("not set up");
    }

    /** Needs a real Judge0 server: runs only when JUDGE0_URL is set (otherwise it is skipped and reported as not executed). */
    @Test
    @EnabledIfEnvironmentVariable(named = "JUDGE0_URL", matches = ".+")
    void realJudge0RunsPythonAndReportsErrors() {
        CodeRunner r = new Judge0CodeRunner(System.getenv("JUDGE0_URL"), System.getenv().getOrDefault("JUDGE0_API_KEY", ""), JsonMapper.builder().build());
        CodeRunner.Result ok = r.run("python", "print(int(input()) + 3)", "4\n");
        assertThat(ok.ok()).isTrue();
        assertThat(ok.stdout().strip()).isEqualTo("7");
        CodeRunner.Result bad = r.run("python", "print(1/0)", "");
        assertThat(bad.ok()).isFalse();
    }
}
