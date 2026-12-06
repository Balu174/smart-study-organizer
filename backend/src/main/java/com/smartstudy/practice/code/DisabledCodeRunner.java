package com.smartstudy.practice.code;

import com.smartstudy.common.exception.AiUnavailableException;

public class DisabledCodeRunner implements CodeRunner {

    @Override
    public boolean available() {
        return false;
    }

    @Override
    public Result run(String language, String source, String stdin) {
        throw new AiUnavailableException("CODE_RUNNER_NOT_CONFIGURED",
                "The code runner is not set up, so code cannot be run here. You can still write your answer and check it yourself. See README › Code runner.");
    }
}
