package com.example.applicationsloader.service;

import com.example.applicationsloader.dto.JobState;
import com.example.applicationsloader.dto.LoadJobReport;
import com.example.applicationsloader.dto.RowReport;
import com.example.applicationsloader.dto.RowResultStatus;
import com.example.applicationsloader.model.Application;
import com.example.applicationsloader.repository.ApplicationRepository;
import jakarta.annotation.PreDestroy;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

/**
 * Runs CSV application imports asynchronously as background jobs and records row-by-row reports.
 */
@Service
public class ApplicationLoaderService {

    private static final List<String> REQUIRED_HEADERS = List.of(
        "application_id",
        "applicant_name",
        "applicant_email",
        "phone_number",
        "program_name",
        "gpa",
        "submitted_date",
        "status"
    );

    private static final Set<String> ALLOWED_STATUSES = Set.of("APPROVED", "PENDING", "REJECTED");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final ApplicationRepository applicationRepository;
    private final Map<String, LoadJobReport> jobs = new ConcurrentHashMap<>();
    private final ExecutorService executor = Executors.newFixedThreadPool(2);

    public ApplicationLoaderService(ApplicationRepository applicationRepository) {
        this.applicationRepository = applicationRepository;
    }

    /**
     * Submits a CSV byte payload to be processed asynchronously.
     */
    public LoadJobReport startLoadJob(String fileName, byte[] csvBytes) {
        String jobId = UUID.randomUUID().toString();
        LoadJobReport report = new LoadJobReport(jobId, fileName);
        jobs.put(jobId, report);

        executor.submit(() -> processCsv(report, csvBytes));
        return report;
    }

    /**
     * Submits a local CSV file path to be processed asynchronously.
     */
    public LoadJobReport startLoadJobFromPath(Path path) throws IOException {
        byte[] bytes = Files.readAllBytes(path);
        String fileName = path.getFileName() != null ? path.getFileName().toString() : path.toString();
        return startLoadJob(fileName, bytes);
    }

    public Optional<LoadJobReport> getJobReport(String jobId) {
        return Optional.ofNullable(jobs.get(jobId));
    }

    public List<LoadJobReport> listJobs() {
        return jobs.values().stream()
            .sorted(Comparator.comparing(LoadJobReport::getStartedAt).reversed())
            .toList();
    }

    private void processCsv(LoadJobReport report, byte[] csvBytes) {
        report.setState(JobState.RUNNING);
        CSVFormat format = CSVFormat.DEFAULT.builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .setTrim(true)
            .setIgnoreEmptyLines(true)
            .build();

        try (Reader reader = new InputStreamReader(new ByteArrayInputStream(csvBytes), StandardCharsets.UTF_8);
             CSVParser parser = new CSVParser(reader, format)) {

            Map<String, Integer> headerMap = parser.getHeaderMap();
            for (String requiredHeader : REQUIRED_HEADERS) {
                if (headerMap == null || !headerMap.containsKey(requiredHeader)) {
                    report.setState(JobState.FAILED);
                    report.setErrorMessage("Missing required CSV column: " + requiredHeader);
                    report.setDatabaseRecordCount(applicationRepository.count());
                    report.setFinishedAt(Instant.now());
                    return;
                }
            }

            int rowNum = 0;
            for (CSVRecord record : parser) {
                rowNum++;
                RowReport rowReport = processRow(rowNum, record);
                report.addRowReport(rowReport);
            }

            report.setDatabaseRecordCount(applicationRepository.count());
            report.setState(JobState.COMPLETED);
            report.setFinishedAt(Instant.now());
        } catch (Exception ex) {
            report.setState(JobState.FAILED);
            report.setErrorMessage("Failed to parse CSV: " + ex.getMessage());
            report.setDatabaseRecordCount(applicationRepository.count());
            report.setFinishedAt(Instant.now());
        }
    }

    private RowReport processRow(int rowNum, CSVRecord record) {
        String externalId = safeGet(record, "application_id");
        String applicantName = safeGet(record, "applicant_name");

        if (externalId.isEmpty()) {
            return new RowReport(rowNum, externalId, applicantName, RowResultStatus.FAILED,
                "Missing required application_id");
        }
        if (applicantName.isEmpty()) {
            return new RowReport(rowNum, externalId, applicantName, RowResultStatus.FAILED,
                "Missing required applicant_name");
        }

        String email = safeGet(record, "applicant_email");
        if (email.isEmpty() || !EMAIL_PATTERN.matcher(email).matches()) {
            return new RowReport(rowNum, externalId, applicantName, RowResultStatus.FAILED,
                "Invalid or missing applicant_email");
        }

        String programName = safeGet(record, "program_name");
        if (programName.isEmpty()) {
            return new RowReport(rowNum, externalId, applicantName, RowResultStatus.FAILED,
                "Missing required program_name");
        }

        BigDecimal gpa = null;
        String gpaRaw = safeGet(record, "gpa");
        if (!gpaRaw.isEmpty()) {
            try {
                gpa = new BigDecimal(gpaRaw);
                if (gpa.compareTo(BigDecimal.ZERO) < 0 || gpa.compareTo(new BigDecimal("4.00")) > 0) {
                    return new RowReport(rowNum, externalId, applicantName, RowResultStatus.FAILED,
                        "GPA out of valid range (0.00 - 4.00): " + gpaRaw);
                }
            } catch (NumberFormatException ex) {
                return new RowReport(rowNum, externalId, applicantName, RowResultStatus.FAILED,
                    "Invalid numeric gpa: " + gpaRaw);
            }
        }

        LocalDate submittedDate;
        String submittedDateRaw = safeGet(record, "submitted_date");
        if (submittedDateRaw.isEmpty()) {
            return new RowReport(rowNum, externalId, applicantName, RowResultStatus.FAILED,
                "Missing required submitted_date");
        }
        try {
            submittedDate = LocalDate.parse(submittedDateRaw);
        } catch (DateTimeParseException ex) {
            return new RowReport(rowNum, externalId, applicantName, RowResultStatus.FAILED,
                "Invalid submitted_date (expected YYYY-MM-DD): " + submittedDateRaw);
        }

        String status = safeGet(record, "status").toUpperCase();
        if (!ALLOWED_STATUSES.contains(status)) {
            return new RowReport(rowNum, externalId, applicantName, RowResultStatus.FAILED,
                "Invalid status (allowed: APPROVED, PENDING, REJECTED): " + status);
        }

        if (applicationRepository.existsByExternalApplicationId(externalId)) {
            return new RowReport(rowNum, externalId, applicantName, RowResultStatus.SKIPPED,
                "Already exists in applications table");
        }

        Application app = new Application();
        app.setExternalApplicationId(externalId);
        app.setApplicantName(applicantName);
        app.setApplicantEmail(email);
        String phone = safeGet(record, "phone_number");
        app.setPhoneNumber(phone.isEmpty() ? null : phone);
        app.setProgramName(programName);
        app.setGpa(gpa);
        app.setSubmittedDate(submittedDate);
        app.setStatus(status);

        try {
            applicationRepository.save(app);
            return new RowReport(rowNum, externalId, applicantName, RowResultStatus.LOADED,
                "Inserted into applications table");
        } catch (DataIntegrityViolationException ex) {
            return new RowReport(rowNum, externalId, applicantName, RowResultStatus.SKIPPED,
                "Already exists in applications table");
        }
    }

    private String safeGet(CSVRecord record, String column) {
        if (!record.isMapped(column)) {
            return "";
        }
        String value = record.get(column);
        return value == null ? "" : value.trim();
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }
}
