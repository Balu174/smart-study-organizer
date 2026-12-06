package com.smartstudy.practice.code;

/** Runs student code in a sandbox. The only real implementation talks to a Judge0 server; without one, {@link #available()} is false. */
public interface CodeRunner {

    record Result(String stdout, String stderr, String status, double timeSeconds, boolean ok) {}

    boolean available();

    /** @throws com.smartstudy.common.exception.AppException when the runner is not set up or fails */
    Result run(String language, String source, String stdin);
}
