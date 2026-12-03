
CREATE TABLE job_applications (
    id CHAR(36) NOT NULL,

    user_id CHAR(36) NOT NULL,

    company_name VARCHAR(255) NULL,

    job_board VARCHAR(255) NULL,

    job_role VARCHAR(255) NULL,

    applied_resume_name VARCHAR(255) NULL,

    current_status VARCHAR(255) NULL,

    note VARCHAR(255) NULL,

    applied_date_time DATETIME(6) NOT NULL,

    CONSTRAINT pk_job_applications PRIMARY KEY (id),

    INDEX idx_job_applications_user_id (user_id),

    INDEX idx_job_applications_applied_date_time (applied_date_time)
) ENGINE = InnoDB
  DEFAULT CHARACTER SET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;
