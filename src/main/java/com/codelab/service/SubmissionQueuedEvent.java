package com.codelab.service;

/**
 * Announces "submission N is waiting to be graded". The {@link GradingQueue} listens for it, but
 * only acts once the database transaction that saved the submission has committed, so the worker
 * never looks for a submission that is not saved yet.
 */
public record SubmissionQueuedEvent(Long submissionId) {
}
