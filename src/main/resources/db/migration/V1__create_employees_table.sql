CREATE TABLE employees (
                           id BIGSERIAL PRIMARY KEY,

    -- Basic Info
                           employee_id VARCHAR(20) NOT NULL UNIQUE,
                           full_name VARCHAR(100) NOT NULL,
                           mobile_number VARCHAR(15) UNIQUE,
                           email VARCHAR(100) UNIQUE,
                           password VARCHAR(255) NOT NULL,

    -- Organization Info
                           branch VARCHAR(50),
                           department VARCHAR(50),
                           job_title VARCHAR(50),

    -- Role & Status
                           role VARCHAR(20) NOT NULL,
                           is_active BOOLEAN NOT NULL DEFAULT TRUE,
                           is_deleted BOOLEAN NOT NULL DEFAULT FALSE,

    -- Dates
                           joining_date DATE,
                           date_of_birth DATE,

    -- Photo
                           photo_url VARCHAR(255),

    -- Points & Gamification
                           daily_points INT DEFAULT 0,
                           monthly_points INT DEFAULT 0,
                           yearly_points INT DEFAULT 0,
                           total_points INT DEFAULT 0,

    -- Leave Balance
                           annual_leave_balance INT DEFAULT 30,
                           sick_leave_balance INT DEFAULT 15,

    -- Performance
                           performance_rating DOUBLE PRECISION,

    -- Audit Fields
                           created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                           updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Indexes (PostgreSQL way)
CREATE INDEX idx_employee_id ON employees(employee_id);
CREATE INDEX idx_email ON employees(email);
CREATE INDEX idx_mobile ON employees(mobile_number);
CREATE INDEX idx_branch ON employees(branch);
CREATE INDEX idx_department ON employees(department);
CREATE INDEX idx_role ON employees(role);
CREATE INDEX idx_is_active ON employees(is_active);
CREATE INDEX idx_is_deleted ON employees(is_deleted);

-- Role constraint
ALTER TABLE employees
    ADD CONSTRAINT chk_role
        CHECK (role IN ('STAFF', 'TEAM_LEADER', 'MANAGER', 'ADMIN', 'HR'));