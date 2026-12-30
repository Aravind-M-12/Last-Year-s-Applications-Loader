package com.example.applicationsloader.dto;

/**
 * Outcome for a single CSV row processed by a load job.
 */
public enum RowResultStatus {
    LOADED,
    SKIPPED,
    FAILED
}
