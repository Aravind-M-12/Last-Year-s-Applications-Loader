package com.example.applicationsloader.controller;

import com.example.applicationsloader.dto.LoadJobReport;
import com.example.applicationsloader.model.Application;
import com.example.applicationsloader.repository.ApplicationRepository;
import com.example.applicationsloader.service.ApplicationLoaderService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * REST API for triggering background CSV loads, polling job reports, and viewing persisted applications.
 */
@RestController
@RequestMapping("/api")
public class ApplicationController {

    private final ApplicationLoaderService loaderService;
    private final ApplicationRepository applicationRepository;
    private final Path defaultCsvPath;

    public ApplicationController(
        ApplicationLoaderService loaderService,
        ApplicationRepository applicationRepository,
        @Value("${app.default-csv-path:data/last_year_applications.csv}") String defaultCsvPath
    ) {
        this.loaderService = loaderService;
        this.applicationRepository = applicationRepository;
        this.defaultCsvPath = Path.of(defaultCsvPath);
    }

    /**
     * Uploads a CSV file and starts a background load job.
     */
    @PostMapping("/jobs/load")
    public ResponseEntity<?> uploadAndStartJob(@RequestParam("file") MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Please select a non-empty CSV file."));
        }
        String fileName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "uploaded.csv";
        LoadJobReport report = loaderService.startLoadJob(fileName, file.getBytes());
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(report);
    }

    /**
     * Starts a background load job using the configured last year's CSV file on disk.
     */
    @PostMapping("/jobs/load-default")
    public ResponseEntity<?> startDefaultJob() throws IOException {
        if (!Files.exists(defaultCsvPath)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("error", "Default CSV file not found: " + defaultCsvPath));
        }
        LoadJobReport report = loaderService.startLoadJobFromPath(defaultCsvPath);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(report);
    }

    /**
     * Returns the current status and row-by-row report for a job.
     */
    @GetMapping("/jobs/{jobId}")
    public ResponseEntity<?> getJob(@PathVariable String jobId) {
        return loaderService.getJobReport(jobId)
            .<ResponseEntity<?>>map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("error", "Job not found: " + jobId)));
    }

    /**
     * Lists all submitted background jobs (newest first).
     */
    @GetMapping("/jobs")
    public List<LoadJobReport> listJobs() {
        return loaderService.listJobs();
    }

    /**
     * Lists persisted applications and total count from MySQL.
     */
    @GetMapping("/applications")
    public Map<String, Object> listApplications() {
        List<Application> items = applicationRepository.findAllByOrderByIdDesc();
        return Map.of(
            "count", items.size(),
            "applications", items
        );
    }
}
