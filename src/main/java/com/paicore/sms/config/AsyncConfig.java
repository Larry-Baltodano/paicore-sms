package com.paicore.sms.config;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

@Configuration
public class AsyncConfig {
    private static final Logger log = LoggerFactory.getLogger(AsyncConfig.class);

    private ExecutorService submissionExecutor;

    @Value("${submission.shutdown-timeout-seconds:30}")
    private long shutdownTimeoutSeconds;

    /**
     * Executor backed by Virtual Threads. One VT per submission task.
     * The executor is shut down in {@link #shutdownExecutor()} on app shutdown.
     */
    @Bean(destroyMethod = "")
    public ExecutorService submissionExecutor() {
        this.submissionExecutor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("Virtual-thread submission executor initialized");
        return this.submissionExecutor;
    }

    /**
     * Limits the number of submissions being processed simultaneously.
     * Distinct from the SMPP session lock: this protects system capacity,
     * the lock protects the single shared SMPP session.
     */
    @Bean
    public Semaphore submissionSemaphore(
            @Value("${submission.concurrency-limit:20}") int concurrencyLimit) {
                log.info("Submission semaphore permits={}", concurrencyLimit);
                return new Semaphore(concurrencyLimit);
    }

    /**
     * Orderly shutdown: stop accepting new tasks, wait up to
     * submission.shutdown-timeout-seconds for in-flight tasks, then force shutdown.
     */
    @PreDestroy
    public void shutdownExecutor() throws InterruptedException {
        if (submissionExecutor == null) return;
        log.info("Shutting down submission executor (timeout={}s)", shutdownTimeoutSeconds);
        submissionExecutor.shutdown();
        if (!submissionExecutor.awaitTermination(shutdownTimeoutSeconds, TimeUnit.SECONDS)) {
            log.warn("Submission executor did not terminate in {}s; forcing shutdown", shutdownTimeoutSeconds);
            submissionExecutor.shutdownNow();
        } else {
            log.info("Submission executor terminated cleanly");
        }
    }
}
