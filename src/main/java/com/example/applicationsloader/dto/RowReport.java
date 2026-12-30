package com.example.applicationsloader.dto;

/**
 * Row-level report entry describing what happened to one CSV row.
 */
public record RowReport(
    int rowNumber,
    String externalApplicationId,
    String applicantName,
    RowResultStatus result,
    String reason
) {
}
