# Last Year's Applications Loader

Full-stack **Java 21 / Spring Boot / MySQL / REST API / HTML / CSS / Bootstrap / JavaScript** project that imports `data/last_year_applications.csv` as an asynchronous background job, produces a row-by-row report (`LOADED`, `SKIPPED`, `FAILED` with reason), and guarantees idempotent re-runs with zero duplicate records.

## 1. Column Mapping
See [MAPPING.md](MAPPING.md) for the inspected CSV columns, first 5 rows, and table field mappings.

## 2. MySQL Setup
Create the database/table (or let Spring JPA `ddl-auto=update` create it) using [src/main/resources/schema.sql](src/main/resources/schema.sql), and update credentials in [src/main/resources/application.properties](src/main/resources/application.properties):
```properties
spring.datasource.url=jdbc:mysql://localhost:3306/applications_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
spring.datasource.username=root
spring.datasource.password=root
```

## 3. Run Tests & Application
```bash
mvn test
mvn spring-boot:run
```
Then open `http://localhost:8080` in your browser.

## 4. REST API Endpoints
- `POST /api/jobs/load` — Upload a CSV file (`multipart/form-data`, field `file`) and start a background job (`202 Accepted`).
- `POST /api/jobs/load-default` — Start a background job for `data/last_year_applications.csv` (`202 Accepted`).
- `GET /api/jobs/{jobId}` — Poll job status, counts, and row-by-row report.
- `GET /api/jobs` — List all submitted jobs.
- `GET /api/applications` — List persisted records and total count in MySQL.
