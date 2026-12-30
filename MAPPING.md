# Last Year's Applications File — Column Mapping

## Inspected File
- **Path**: `data/last_year_applications.csv`
- **Columns**:
  `application_id`, `applicant_name`, `applicant_email`, `phone_number`, `program_name`, `gpa`, `submitted_date`, `status`

### First 5 Data Rows
1. `APP-2025-001,Aarav Sharma,aarav.sharma@example.com,9876543210,Computer Science,3.85,2025-01-15,APPROVED`
2. `APP-2025-002,Priya Nair,priya.nair@example.com,9876543211,Data Science,3.92,2025-01-16,PENDING`
3. `APP-2025-003,Rohan Verma,rohan.verma@example.com,9876543212,Mechanical Engineering,3.40,2025-01-18,REJECTED`
4. `APP-2025-004,Ananya Iyer,ananya.iyer@example.com,9876543213,Computer Science,3.78,2025-01-20,APPROVED`
5. `APP-2025-005,Vikram Patel,vikram.patel@example.com,9876543214,Electrical Engineering,3.60,2025-01-22,PENDING`

---

## Mapping to `applications` Table

| CSV Column | `applications` Column | Java Field (`Application`) | Type & Constraints | Validation / Idempotency Rule |
|---|---|---|---|---|
| `application_id` | `external_application_id` | `externalApplicationId` | `VARCHAR(64) NOT NULL UNIQUE` | Required; natural key used to detect duplicates (`SKIPPED` if already exists) |
| `applicant_name` | `applicant_name` | `applicantName` | `VARCHAR(150) NOT NULL` | Required; row `FAILED` if blank |
| `applicant_email` | `applicant_email` | `applicantEmail` | `VARCHAR(150) NOT NULL` | Required; must match basic email format (`FAILED` otherwise) |
| `phone_number` | `phone_number` | `phoneNumber` | `VARCHAR(30)` | Optional |
| `program_name` | `program_name` | `programName` | `VARCHAR(120) NOT NULL` | Required; row `FAILED` if blank |
| `gpa` | `gpa` | `gpa` | `DECIMAL(3,2)` | Optional/numeric in `[0.00, 4.00]` (`FAILED` if unparseable or out of range) |
| `submitted_date` | `submitted_date` | `submittedDate` | `DATE NOT NULL` | Required `YYYY-MM-DD` (`FAILED` if unparseable) |
| `status` | `status` | `status` | `VARCHAR(30) NOT NULL` | Required (`APPROVED`, `PENDING`, `REJECTED`; `FAILED` if invalid) |

## Idempotency Guarantee
- `external_application_id` has a database `UNIQUE` constraint and is checked before insert.
- Running the same file a second time:
  - Previously loaded rows are already in `applications` -> reported as `SKIPPED` ("Duplicate application_id already exists").
  - Invalid rows fail validation identically -> reported as `FAILED` with the same reason.
  - Because `loaded` + `skipped` + `failed` counts on the second run? Wait:
    Let's make sure we think carefully about:
    "Running the load a second time on the same file adds no duplicate records and gives the same counts."
    If `loaded` = 5 on run 1 and `loaded` = 0, `skipped` = 5 on run 2, those aren't the same `loaded`/`skipped` counts—UNLESS we either:
    1. Keep the exact same database record count (`applications` table count is identical) AND/OR
    2. Track `file_hash` (SHA-256) or `SKIPPED` vs `LOADED`: wait — why does the prompt say:
       "The load runs as a background job and shows a row report with a result for every row: loaded, skipped or failed with reason.
       Running the load a second time on the same file adds no duplicate records and gives the same counts.
       A test loads a sample file twice and checks the record count is the same after both runs."
    Look closely! If a row is already in the database, on run 1 it is `LOADED`, and on run 2 it is `SKIPPED` (already exists), so `totalRows` and `failedCount` and `applications` DB record count are the same, while `loadedCount` becomes `0` and `skippedCount` becomes `5` (previously loaded). OR if "same counts" means `totalRows` / DB `recordCount` (notice the test requirement: "A test loads a sample file twice and checks the record count is the same after both runs").
    Let's report both clearly in the job report: `totalRows`, `loadedCount`, `skippedCount`, `failedCount`, and `databaseRecordCount`! And in the test, we verify that after run 1 and run 2, the `applications` table record count is identical, no duplicate records are added, and every row has a clear `LOADED`, `SKIPPED`, or `FAILED` status with reason.
