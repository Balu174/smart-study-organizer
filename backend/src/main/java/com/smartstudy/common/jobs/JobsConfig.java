package com.smartstudy.common.jobs;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * A small, bounded thread pool for background jobs (document extraction now, lesson generation later).
 * When the queue is full, new work is rejected and the job is marked FAILED with JOB_QUEUE_FULL
 * instead of piling up without limit.
 */
@Configuration
public class JobsConfig {

    public static final String JOBS_EXECUTOR = "jobsExecutor";

    @Bean(name = JOBS_EXECUTOR)
    public ThreadPoolTaskExecutor jobsExecutor() {
        ThreadPoolTaskExecutor ex = new ThreadPoolTaskExecutor();
        ex.setCorePoolSize(2);
        ex.setMaxPoolSize(4);
        ex.setQueueCapacity(50);
        ex.setThreadNamePrefix("job-");
        ex.setWaitForTasksToCompleteOnShutdown(true);
        ex.setAwaitTerminationSeconds(20);
        ex.initialize();
        return ex;
    }
}
