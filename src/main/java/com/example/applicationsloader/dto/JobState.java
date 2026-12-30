package com.example.applicationsloader.dto;

/**
 * Lifecycle state of an asynchronous CSV load job.
 */
public enum JobState {
    QUEUED,
    RUNNING,
    COMPLETED,
    FAILED
}
