CREATE TABLE employee_otps (
                               id BIGSERIAL PRIMARY KEY,

                               employee_db_id BIGINT NOT NULL,

                               otp_code VARCHAR(6) NOT NULL,

                               expires_at TIMESTAMP NOT NULL,

                               verified BOOLEAN NOT NULL DEFAULT FALSE,

                               attempt_count INT NOT NULL DEFAULT 0,

                               created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

                               CONSTRAINT fk_employee_otps_employee
                                   FOREIGN KEY (employee_db_id)
                                       REFERENCES employees(id)
                                       ON DELETE CASCADE
);

CREATE INDEX idx_employee_otps_employee
    ON employee_otps(employee_db_id);

CREATE INDEX idx_employee_otps_code
    ON employee_otps(otp_code);