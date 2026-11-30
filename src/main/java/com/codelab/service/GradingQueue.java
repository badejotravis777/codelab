package com.codelab.service;

import com.codelab.config.CodeLabProperties;
import com.codelab.domain.Submission;
import com.codelab.domain.SubmissionStatus;
import com.codelab.repository.SubmissionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Grades submissions in the background, a few at a time.
 *
 * <p>When a student presses Submit, the web request only saves the code and returns at once;
 * the page then shows "Being graded..." and refreshes itself. Meanwhile a fixed pool of worker
 * threads (an {@link ExecutorService}) works through the queue. Limiting the number of workers
 * protects the server when a whole class submits five minutes before the deadline.
 */
@Component
public class GradingQueue implements DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(GradingQueue.class);

    private final GradingWorker worker;
    private final SubmissionRepository submissions;
    private final ExecutorService workers;
    /** Submissions waiting or being graded right now, so none is ever graded twice at once. */
    private final Set<Long> inFlight = ConcurrentHashMap.newKeySet();

    public GradingQueue(GradingWorker worker, SubmissionRepository submissions, CodeLabProperties properties) {
        this.worker = worker;
        this.submissions = submissions;
        AtomicInteger number = new AtomicInteger();
        this.workers = Executors.newFixedThreadPool(Math.max(1, properties.grading().workers()), runnable -> {
            Thread thread = new Thread(runnable, "grading-worker-" + number.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onSubmissionQueued(SubmissionQueuedEvent event) {
        enqueue(event.submissionId());
    }

    public void enqueue(Long submissionId) {
        if (!inFlight.add(submissionId)) {
            return; // Already in the queue.
        }
        workers.submit(() -> {
            try {
                worker.grade(submissionId);
            } finally {
                inFlight.remove(submissionId);
            }
        });
    }

    /** After a restart, pick up anything that was waiting or half-graded when the server stopped. */
    @EventListener(ApplicationReadyEvent.class)
    public void resumeUnfinishedWork() {
        List<Submission> unfinished = submissions.findByStatusInOrderBySubmittedAtAsc(
                EnumSet.of(SubmissionStatus.QUEUED, SubmissionStatus.RUNNING));
        if (!unfinished.isEmpty()) {
            log.info("Resuming grading of {} unfinished submission(s)", unfinished.size());
        }
        for (Submission submission : unfinished) {
            enqueue(submission.getId());
        }
    }

    @Override
    public void destroy() {
        workers.shutdownNow();
    }
}
