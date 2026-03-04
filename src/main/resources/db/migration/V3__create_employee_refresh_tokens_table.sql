CREATE TABLE employee_refresh_tokens (
                                         id BIGSERIAL PRIMARY KEY,
                                         employee_db_id BIGINT NOT NULL,
                                         token TEXT NOT NULL UNIQUE,
                                         expires_at TIMESTAMP NOT NULL,
                                         revoked BOOLEAN NOT NULL DEFAULT FALSE,
                                         created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

                                         CONSTRAINT fk_refresh_employee
                                             FOREIGN KEY (employee_db_id) REFERENCES employees(id)
                                                 ON DELETE CASCADE
);

CREATE INDEX idx_refresh_employee ON employee_refresh_tokens(employee_db_id);
CREATE INDEX idx_refresh_token ON employee_refresh_tokens(token);