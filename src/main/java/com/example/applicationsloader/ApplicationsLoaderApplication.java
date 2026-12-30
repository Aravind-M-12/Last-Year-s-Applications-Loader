package com.example.applicationsloader;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Main entry point for the Applications Loader application.
 */
@SpringBootApplication
@EnableAsync
public class ApplicationsLoaderApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApplicationsLoaderApplication.class, args);
    }
}
