CREATE TABLE IF NOT EXISTS applications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    external_application_id VARCHAR(64) NOT NULL,
    applicant_name VARCHAR(150) NOT NULL,
    applicant_email VARCHAR(150) NOT NULL,
    phone_number VARCHAR(30),
    program_name VARCHAR(120) NOT NULL,
    gpa DECIMAL(3, 2),
    submitted_date DATE NOT NULL,
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_applications_external_id UNIQUE (external_application_id)
);
