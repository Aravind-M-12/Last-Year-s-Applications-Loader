package com.example.applicationsloader;

import com.example.applicationsloader.dto.JobState;
import com.example.applicationsloader.dto.LoadJobReport;
import com.example.applicationsloader.dto.RowResultStatus;
import com.example.applicationsloader.repository.ApplicationRepository;
import com.example.applicationsloader.service.ApplicationLoaderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.nio.file.Path;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class ApplicationLoaderServiceTest {

    @Autowired
    private ApplicationLoaderService loaderService;

    @Autowired
    private ApplicationRepository applicationRepository;

    @BeforeEach
    void setUp() {
        applicationRepository.deleteAll();
    }

    @Test
    void loadingSampleFileTwiceAddsNoDuplicatesAndKeepsSameRecordCount() throws Exception {
        Path sampleFile = Path.of("data/last_year_applications.csv");

        // First background run
        LoadJobReport firstJob = loaderService.startLoadJobFromPath(sampleFile);
        LoadJobReport firstResult = awaitCompletion(firstJob.getJobId());

        assertThat(firstResult.getState()).isEqualTo(JobState.COMPLETED);
        assertThat(firstResult.getTotalRows()).isEqualTo(8);
        assertThat(firstResult.getLoadedCount()).isEqualTo(5);
        assertThat(firstResult.getSkippedCount()).isEqualTo(0);
        assertThat(firstResult.getFailedCount()).isEqualTo(3);
        assertThat(firstResult.getRows()).hasSize(8);

        long countAfterFirstRun = applicationRepository.count();
        assertThat(countAfterFirstRun).isEqualTo(5);

        // Second background run on the exact same file
        LoadJobReport secondJob = loaderService.startLoadJobFromPath(sampleFile);
        LoadJobReport secondResult = awaitCompletion(secondJob.getJobId());

        assertThat(secondResult.getState()).isEqualTo(JobState.COMPLETED);
        assertThat(secondResult.getTotalRows()).isEqualTo(8);
        assertThat(secondResult.getLoadedCount()).isEqualTo(0);
        assertThat(secondResult.getSkippedCount()).isEqualTo(5);
        assertThat(secondResult.getFailedCount()).isEqualTo(3);
        assertThat(secondResult.getRows()).hasSize(8);
        assertThat(secondResult.getRows())
            .filteredOn(r -> r.result() == RowResultStatus.SKIPPED)
            .hasSize(5);

        long countAfterSecondRun = applicationRepository.count();
        assertThat(countAfterSecondRun).isEqualTo(countAfterFirstRun);
    }

    private LoadJobReport awaitCompletion(String jobId) throws InterruptedException {
        long deadline = System.currentTimeMillis() + Duration.ofSeconds(10).toMillis();
        while (System.currentTimeMillis() < deadline) {
            LoadJobReport report = loaderService.getJobReport(jobId).orElseThrow();
            if (report.getState() == JobState.COMPLETED || report.getState() == JobState.FAILED) {
                return report;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("Background job did not finish in time: " + jobId);
    }
}
