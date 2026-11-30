package com.codelab.service;

import com.codelab.domain.Submission;
import com.codelab.grading.ComparisonMode;
import com.codelab.grading.Grader;
import com.codelab.grading.GradingReport;
import com.codelab.grading.TestSpec;
import com.codelab.repository.SubmissionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Grades one submission. It runs on a background thread from the {@link GradingQueue}.
 *
 * <p>The work is split into three steps on purpose:
 * <ol>
 *   <li>a short database transaction to mark the submission RUNNING and copy what we need;</li>
 *   <li>the slow part (compiling and running), with <em>no</em> transaction open, so a long
 *       grading run never holds database locks;</li>
 *   <li>another short transaction to save the results.</li>
 * </ol>
 * {@link TransactionTemplate} lets us draw those transaction boundaries explicitly in code.
 */
@Component
public class GradingWorker {

    private static final Logger log = LoggerFactory.getLogger(GradingWorker.class);

    /** What step 1 hands to step 2: plain data, no database objects. */
    private record Job(String source, List<Submission.PlannedTest> tests, Duration timeLimit, ComparisonMode mode) {
    }

    private final SubmissionRepository submissions;
    private final Grader grader;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public GradingWorker(SubmissionRepository submissions, Grader grader, PlatformTransactionManager transactions, Clock clock) {
        this.submissions = submissions;
        this.grader = grader;
        this.transaction = new TransactionTemplate(transactions);
        this.clock = clock;
    }

    public void grade(Long submissionId) {
        try {
            Job job = transaction.execute(status -> start(submissionId));
            if (job == null) {
                return; // Already graded, or deleted.
            }
            List<TestSpec> specs = job.tests().stream()
                    .map(t -> new TestSpec(t.name(), t.input(), t.expectedOutput(), t.points()))
                    .toList();
            GradingReport report = grader.grade(job.source(), specs, job.timeLimit(), job.mode());
            transaction.executeWithoutResult(status -> submissions.findById(submissionId)
                    .ifPresent(submission -> submission.recordResult(report, job.tests(), Instant.now(clock))));
            log.info("Graded submission {}: {} ({} of {} tests passed)", submissionId, report.status(),
                    report.passedCount(), job.tests().size());
        } catch (RuntimeException e) {
            log.error("Grading submission {} failed", submissionId, e);
            transaction.executeWithoutResult(status -> submissions.findById(submissionId)
                    .ifPresent(submission -> submission.recordFailure(
                            "CodeLab could not grade this submission because of a problem on the server. "
                                    + "Your lecturer can re-grade it.", Instant.now(clock))));
        }
    }

    private Job start(Long submissionId) {
        Submission submission = submissions.findById(submissionId).orElse(null);
        if (submission == null || submission.getStatus().isFinished()) {
            return null;
        }
        submission.startGrading();
        return new Job(submission.getSourceCode(), submission.planTests(),
                submission.getAssignment().getTimeLimit(), submission.getAssignment().getComparisonMode());
    }
}
