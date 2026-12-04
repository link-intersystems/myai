package com.linkintersystems.myai.plugins.ollama;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.linkintersystems.myai.plugin.api.HttpResult;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import org.junit.jupiter.api.Test;

class OllamaJobsTest {

    private final OllamaJobs jobs = new OllamaJobs();

    @Test
    void isRunningUntilItsJobFinishes() {
        CountDownLatch finish = new CountDownLatch(1);

        jobs.start("ollama", "pull qwen3:8b", progress -> awaitThenSucceed(finish));

        assertThat(jobs.anyRunning("ollama")).isTrue();
        finish.countDown();
        await().atMost(Duration.ofSeconds(5)).until(() -> !jobs.anyRunning("ollama"));
    }

    @Test
    void isNotRunningWhenItsOnlyJobFailed() {
        jobs.start("ollama", "pull nope:1b", progress -> {
            throw new IllegalStateException("model not found");
        });

        await().atMost(Duration.ofSeconds(5)).until(() -> jobs.progressOf("ollama").get("pull nope:1b").failed());
        assertThat(jobs.anyRunning("ollama")).isFalse();
    }

    @Test
    void cancelsACancellableJobAndForgetsIt() {
        jobs.startCancellable("ollama", "pull qwen3:8b", this::runUntilCancelled);

        assertThat(jobs.cancellableJobs("ollama")).containsExactly("pull qwen3:8b");
        assertThat(jobs.cancel("ollama", "pull qwen3:8b")).isTrue();

        await().atMost(Duration.ofSeconds(5)).until(() -> jobs.progressOf("ollama").isEmpty());
        assertThat(jobs.cancellableJobs("ollama")).isEmpty();
    }

    @Test
    void showsThatAJobIsBeingCancelled() {
        CountDownLatch finish = new CountDownLatch(1);
        jobs.startCancellable("ollama", "pull qwen3:8b", status -> reportUntilCancelledThenAwait(status, finish));

        jobs.cancel("ollama", "pull qwen3:8b");

        await().atMost(Duration.ofSeconds(5))
                .until(() -> jobs.progressOf("ollama").get("pull qwen3:8b").status().equals("cancelling"));
        finish.countDown();
    }

    @Test
    void refusesToCancelAJobThatIsNotCancellable() {
        CountDownLatch finish = new CountDownLatch(1);
        jobs.start("ollama", "load qwen3:8b", progress -> awaitThenSucceed(finish));

        assertThat(jobs.cancellableJobs("ollama")).isEmpty();
        assertThat(jobs.cancel("ollama", "load qwen3:8b")).isFalse();
        finish.countDown();
    }

    private HttpResult reportUntilCancelledThenAwait(JobStatus status, CountDownLatch finish) {
        runUntilCancelled(status);
        return awaitThenSucceed(finish);
    }

    private HttpResult runUntilCancelled(JobStatus status) {
        while (!status.cancelled()) {
            status.report(new JobProgress("pulling", 1, 2, false));
            Thread.onSpinWait();
        }
        return new HttpResult(200, "");
    }

    private HttpResult awaitThenSucceed(CountDownLatch finish) {
        try {
            finish.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return new HttpResult(200, "");
    }
}
