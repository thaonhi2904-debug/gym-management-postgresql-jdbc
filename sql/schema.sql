-- Gym Management System - PostgreSQL DDL (10 tables, 3NF, 5 indexes)
-- Run: psql -U postgres -d gym_db -f sql/schema.sql

-- Drop existing tables in reverse dependency order
DROP TABLE IF EXISTS maintenance_log CASCADE;
DROP TABLE IF EXISTS weights CASCADE;
DROP TABLE IF EXISTS weight_category CASCADE;
DROP TABLE IF EXISTS machines CASCADE;
DROP TABLE IF EXISTS equipment CASCADE;
DROP TABLE IF EXISTS subscription CASCADE;
DROP TABLE IF EXISTS membership_plan CASCADE;
DROP TABLE IF EXISTS member CASCADE;
DROP TABLE IF EXISTS personal_trainer CASCADE;
DROP TABLE IF EXISTS staff CASCADE;

-- ==========================================
-- GROUP 1: STAFF & PERSONAL TRAINERS (ISA)
-- ==========================================

CREATE TABLE staff (
    staff_id   INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    first_name VARCHAR(50)    NOT NULL,
    last_name  VARCHAR(50)    NOT NULL,
    email      VARCHAR(100)   NOT NULL UNIQUE,
    phone      VARCHAR(20)    NOT NULL,
    role       VARCHAR(30)    NOT NULL
               CHECK (role IN ('Receptionist', 'Manager', 'Cleaner', 'Trainer')),
    hire_date  DATE           NOT NULL DEFAULT CURRENT_DATE,
    salary     NUMERIC(10, 2) NOT NULL CHECK (salary > 0)
);

-- Subtype of staff (ISA 1:1, Table-per-type)
CREATE TABLE personal_trainer (
    staff_id           INTEGER        PRIMARY KEY REFERENCES staff(staff_id) ON DELETE CASCADE,
    specialization     VARCHAR(100)   NOT NULL,
    certification_code VARCHAR(50)    NOT NULL UNIQUE,
    hourly_rate        NUMERIC(10, 2) NOT NULL CHECK (hourly_rate > 0)
);

-- ==========================================
-- GROUP 2: MEMBERS & SUBSCRIPTIONS
-- ==========================================

CREATE TABLE member (
    member_id     INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    trainer_id    INTEGER      REFERENCES personal_trainer(staff_id) ON DELETE SET NULL,
    first_name    VARCHAR(50)  NOT NULL,
    last_name     VARCHAR(50)  NOT NULL,
    email         VARCHAR(100) NOT NULL UNIQUE,
    phone         VARCHAR(20)  NOT NULL,
    date_of_birth DATE         NOT NULL CHECK (date_of_birth < CURRENT_DATE),
    join_date     DATE         NOT NULL DEFAULT CURRENT_DATE,
    status        VARCHAR(20)  NOT NULL DEFAULT 'Active'
                  CHECK (status IN ('Active', 'Frozen', 'Inactive'))
);

-- Codebook for membership plans
CREATE TABLE membership_plan (
    plan_id       INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    plan_name     VARCHAR(50)    NOT NULL UNIQUE,
    duration_days INTEGER        NOT NULL CHECK (duration_days > 0),
    price         NUMERIC(10, 2) NOT NULL CHECK (price >= 0),
    description   TEXT
);

-- Subscription history (preserves historic paid_amount)
CREATE TABLE subscription (
    subscription_id INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    member_id       INTEGER        NOT NULL REFERENCES member(member_id) ON DELETE RESTRICT,
    plan_id         INTEGER        NOT NULL REFERENCES membership_plan(plan_id) ON DELETE RESTRICT,
    start_date      DATE           NOT NULL,
    end_date        DATE           NOT NULL,
    paid_amount     NUMERIC(10, 2) NOT NULL CHECK (paid_amount >= 0),
    payment_status  VARCHAR(20)    NOT NULL DEFAULT 'Paid'
                    CHECK (payment_status IN ('Paid', 'Pending', 'Refunded')),
    CHECK (end_date > start_date)
);

-- ==========================================
-- GROUP 3: EQUIPMENT & MAINTENANCE (ISA)
-- ==========================================

CREATE TABLE equipment (
    equipment_id     INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name             VARCHAR(100) NOT NULL,
    brand            VARCHAR(50)  NOT NULL,
    purchase_date    DATE         NOT NULL CHECK (purchase_date <= CURRENT_DATE),
    condition_status VARCHAR(20)  NOT NULL DEFAULT 'Available'
                     CHECK (condition_status IN ('Available', 'Maintenance', 'Retired')),
    zone             VARCHAR(50)  NOT NULL
);

-- Subtype 1 of equipment (ISA 1:1, Table-per-type)
CREATE TABLE machines (
    equipment_id   INTEGER     PRIMARY KEY REFERENCES equipment(equipment_id) ON DELETE CASCADE,
    serial_number  VARCHAR(50) NOT NULL UNIQUE,
    power_required BOOLEAN     NOT NULL DEFAULT TRUE
);

-- Codebook for weight categories (Dumbbell, Kettlebell, Barbell, Weight Plate)
CREATE TABLE weight_category (
    category_id   INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    category_name VARCHAR(50) NOT NULL UNIQUE,
    description   TEXT
);

-- Subtype 2 of equipment (ISA 1:1, Table-per-type)
CREATE TABLE weights (
    equipment_id INTEGER       PRIMARY KEY REFERENCES equipment(equipment_id) ON DELETE CASCADE,
    category_id  INTEGER       NOT NULL REFERENCES weight_category(category_id) ON DELETE RESTRICT,
    weight_kg    NUMERIC(5, 2) NOT NULL CHECK (weight_kg > 0),
    material     VARCHAR(50)   NOT NULL,
    quantity     INTEGER       NOT NULL CHECK (quantity > 0)
);

-- Equipment maintenance history (M:N bridge between equipment and staff)
CREATE TABLE maintenance_log (
    log_id           INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    equipment_id     INTEGER        NOT NULL REFERENCES equipment(equipment_id) ON DELETE RESTRICT,
    staff_id         INTEGER        NOT NULL REFERENCES staff(staff_id) ON DELETE RESTRICT,
    maintenance_date DATE           NOT NULL DEFAULT CURRENT_DATE,
    cost             NUMERIC(10, 2) NOT NULL DEFAULT 0 CHECK (cost >= 0),
    description      TEXT           NOT NULL
);

-- ==========================================
-- INDEXES FOR QUERY OPTIMIZATION
-- ==========================================

CREATE INDEX idx_member_trainer       ON member(trainer_id);
CREATE INDEX idx_subscription_member  ON subscription(member_id);
CREATE INDEX idx_subscription_dates   ON subscription(end_date);
CREATE INDEX idx_maintenance_equip    ON maintenance_log(equipment_id);
CREATE INDEX idx_maintenance_staff    ON maintenance_log(staff_id);
