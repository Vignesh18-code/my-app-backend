-- V4__create_appointments.sql

CREATE TABLE IF NOT EXISTS appointments (
                                            id BIGSERIAL PRIMARY KEY,

                                            appointment_no VARCHAR(20) UNIQUE NOT NULL,
    patient_id     VARCHAR(20) NOT NULL,

    patient_name   VARCHAR(100) NOT NULL,
    patient_mobile VARCHAR(20)  NOT NULL,

    appointment_date DATE NOT NULL,
    start_time TIME NOT NULL,
    end_time   TIME NOT NULL,

    branch     VARCHAR(20) NOT NULL,
    department VARCHAR(20) NOT NULL,

    status     VARCHAR(20) NOT NULL,

    -- 🔹 NEW REFERRAL COLUMN
    is_referral BOOLEAN NOT NULL DEFAULT FALSE,

    -- 🔹 Optional: who referred
    referral_source VARCHAR(50),

    booked_by_employee_id BIGINT NOT NULL,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_appointments_booked_by
    FOREIGN KEY (booked_by_employee_id)
    REFERENCES employees(id)
    );

-- Helpful indexes
CREATE INDEX IF NOT EXISTS idx_appointments_date_time
    ON appointments (appointment_date, start_time);

CREATE INDEX IF NOT EXISTS idx_appointments_employee
    ON appointments (booked_by_employee_id);

CREATE INDEX IF NOT EXISTS idx_appointments_status
    ON appointments (status);

CREATE INDEX IF NOT EXISTS idx_appointments_referral
    ON appointments (is_referral);