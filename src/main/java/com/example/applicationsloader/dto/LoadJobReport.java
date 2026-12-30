package com.example.applicationsloader.dto;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Thread-safe mutable state and summary report for a background CSV load job.
 */
public class LoadJobReport {

    private final String jobId;
    private final String fileName;
    private volatile JobState state;
    private final Instant startedAt;
    private volatile Instant finishedAt;
    private volatile int totalRows;
    private volatile int loadedCount;
    private volatile int skippedCount;
    private volatile int failedCount;
    private volatile long databaseRecordCount;
    private volatile String errorMessage;
    private final List<RowReport> rows = Collections.synchronizedList(new ArrayList<>());

    public LoadJobReport(String jobId, String fileName) {
        this.jobId = jobId;
        this.fileName = fileName;
        this.state = JobState.QUEUED;
        this.startedAt = Instant.now();
    }

    public String getJobId() {
        return jobId;
    }

    public String getFileName() {
        return fileName;
    }

    public JobState getState() {
        return state;
    }

    public void setState(JobState state) {
        this.state = state;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }

    public void setFinishedAt(Instant finishedAt) {
        this.finishedAt = finishedAt;
    }

    public int getTotalRows() {
        return totalRows;
    }

    public int getLoadedCount() {
        return loadedCount;
    }

    public int getSkippedCount() {
        return skippedCount;
    }

    public int getFailedCount() {
        return failedCount;
    }

    public long getDatabaseRecordCount() {
        return databaseRecordCount;
    }

    public void setDatabaseRecordCount(long databaseRecordCount) {
        this.databaseRecordCount = databaseRecordCount;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public List<RowReport> getRows() {
        synchronized (rows) {
            return List.copyOf(rows);
        }
    }

    public void addRowReport(RowReport report) {
        rows.add(report);
        totalRows++;
        switch (report.result()) {
            case LOADED -> loadedCount++;
            case SKIPPED -> skippedCount++;
            case FAILED -> failedCount++;
        }
    }
}
