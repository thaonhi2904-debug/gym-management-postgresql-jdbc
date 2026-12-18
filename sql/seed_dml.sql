-- ============================================================================
-- Gym Management System - realistic sample data for all 10 tables.
-- Insertion order respects the ISA parent-child dependencies and foreign keys:
-- staff -> personal_trainer -> member -> membership_plan -> subscription
-- weight_category -> equipment -> machines / weights -> maintenance_log
--
-- Identity columns are GENERATED ALWAYS, so the ids are simply the insertion
-- order; the trailing comments give the resulting id of each row.
-- Run AFTER sql/schema.sql:  psql -d gym_db -f sql/seed_dml.sql
-- ============================================================================

-- 1. staff (ISA supertype) -----------------------------------------------------
INSERT INTO staff (first_name, last_name, email, phone, role, hire_date, salary) VALUES
    ('Petra',  'Horáková', 'petra.horakova@fitzone-ostrava.cz',  '+420 596 111 201', 'Manager',      '2018-03-01', 52000.00),  -- staff_id 1
    ('Tomáš',  'Kučera',   'tomas.kucera@fitzone-ostrava.cz',    '+420 596 111 202', 'Trainer',      '2019-09-15', 38000.00),  -- staff_id 2
    ('Lucie',  'Veselá',   'lucie.vesela@fitzone-ostrava.cz',    '+420 596 111 203', 'Receptionist', '2021-01-11', 29500.00),  -- staff_id 3
    ('Martin', 'Doležal',  'martin.dolezal@fitzone-ostrava.cz',  '+420 596 111 204', 'Trainer',      '2020-06-01', 36500.00),  -- staff_id 4
    ('Radek',  'Sedlák',   'radek.sedlak@fitzone-ostrava.cz',    '+420 596 111 205', 'Cleaner',      '2022-02-14', 24000.00);  -- staff_id 5

-- 2. personal_trainer (ISA subtype of staff, 1:1) -------------------------------
INSERT INTO personal_trainer (staff_id, specialization, certification_code, hourly_rate) VALUES
    (2, 'Strength & Conditioning',  'CZ-SC-2019-0142', 650.00),  -- Tomáš Kučera
    (4, 'Rehabilitation & Mobility', 'CZ-RM-2020-0087', 720.00);  -- Martin Doležal

-- 3. member ----------------------------------------------------------------------
-- trainer_id references personal_trainer(staff_id); NULL means no trainer assigned.
INSERT INTO member (trainer_id, first_name, last_name, email, phone, date_of_birth, join_date, status) VALUES
    (2,    'Jana',     'Novotná',   'jana.novotna@example.com',     '+420 601 220 101', '1992-04-18', '2023-01-10', 'Active'),    -- member_id 1
    (4,    'Filip',    'Marek',     'filip.marek@example.com',      '+420 601 220 102', '1988-11-02', '2022-09-01', 'Active'),    -- member_id 2
    (NULL, 'Klára',    'Bartošová', 'klara.bartosova@example.com',  '+420 601 220 103', '1995-07-23', '2023-06-15', 'Frozen'),    -- member_id 3
    (2,    'Ondřej',   'Zeman',     'ondrej.zeman@example.com',     '+420 601 220 104', '1990-01-30', '2021-11-20', 'Active'),    -- member_id 4
    (NULL, 'Veronika', 'Králová',   'veronika.kralova@example.com', '+420 601 220 105', '1998-03-09', '2024-02-05', 'Inactive'),  -- member_id 5
    (4,    'Adam',     'Šťastný',   'adam.stastny@example.com',     '+420 601 220 106', '1985-12-25', '2024-08-19', 'Active');    -- member_id 6

-- 4. membership_plan (codebook) ---------------------------------------------------
INSERT INTO membership_plan (plan_name, duration_days, price, description) VALUES
    ('Basic Monthly',      30,  690.00,  'Full gym access for 30 days.'),                                   -- plan_id 1
    ('Standard Quarterly', 90,  1790.00, 'Full gym access plus group classes for 90 days.'),                -- plan_id 2
    ('Premium Annual',     365, 5990.00, 'All areas including the wellness zone, plus 2 PT sessions.'),     -- plan_id 3
    ('Student Monthly',    30,  450.00,  'Discounted 30-day plan with a valid student ID.');                -- plan_id 4

-- 5. subscription (transaction / historic data) -----------------------------------
-- paid_amount is the price actually paid at the time of purchase; older rows
-- intentionally differ from the current list price (e.g. Basic Monthly was 590
-- in 2023, Premium Annual was 5490 before the 2024 price change).
INSERT INTO subscription (member_id, plan_id, start_date, end_date, paid_amount, payment_status) VALUES
    (1, 1, '2023-01-10', '2023-02-09', 590.00,  'Paid'),      -- subscription_id 1  old price, kept as history
    (1, 1, '2024-11-05', '2024-12-05', 690.00,  'Paid'),      -- subscription_id 2
    (2, 3, '2022-09-01', '2023-09-01', 5490.00, 'Paid'),      -- subscription_id 3  old annual price
    (2, 3, '2024-09-02', '2025-09-02', 5990.00, 'Paid'),      -- subscription_id 4
    (3, 1, '2023-06-15', '2023-07-15', 690.00,  'Refunded'),  -- subscription_id 5  membership frozen after injury
    (4, 2, '2024-10-01', '2024-12-30', 1790.00, 'Paid'),      -- subscription_id 6
    (5, 4, '2024-02-05', '2024-03-06', 450.00,  'Paid'),      -- subscription_id 7
    (6, 1, '2025-08-19', '2025-09-18', 690.00,  'Pending');   -- subscription_id 8  invoice not settled yet

-- 6. equipment (ISA supertype) -----------------------------------------------------
-- equipment_id 1-4 are machines, 5-7 are free-weight sets.
INSERT INTO equipment (name, brand, purchase_date, condition_status, zone) VALUES
    ('Treadmill Run Personal',              'Technogym',     '2021-05-10', 'Available',   'Cardio Zone'),        -- equipment_id 1
    ('RowErg Model D',                      'Concept2',      '2020-08-22', 'Available',   'Cardio Zone'),        -- equipment_id 2
    ('Leg Press Plate-Loaded',              'Hammer Strength', '2019-11-30', 'Maintenance', 'Strength Zone'),    -- equipment_id 3
    ('Functional Trainer Cable Station',    'Technogym',     '2022-03-15', 'Available',   'Functional Zone'),    -- equipment_id 4
    ('Dumbbell Set 2-24 kg',                'Rogue',         '2021-02-08', 'Available',   'Free Weights Zone'),  -- equipment_id 5
    ('Competition Kettlebell Pair',         'Eleiko',        '2022-06-17', 'Available',   'Functional Zone'),    -- equipment_id 6
    ('Olympic Barbell 20 kg',               'Eleiko',        '2020-10-05', 'Available',   'Free Weights Zone');  -- equipment_id 7

-- 7. machines (ISA subtype of equipment, 1:1) ---------------------------------------
INSERT INTO machines (equipment_id, serial_number, power_required) VALUES
    (1, 'TG-RP-2021-0031',  TRUE),   -- motorized treadmill
    (2, 'C2-ROWD-2020-1188', FALSE), -- flywheel rower, no power supply
    (3, 'HS-LP-2019-0455',  FALSE),  -- plate-loaded, no power supply
    (4, 'TG-FT-2022-0077',  TRUE);   -- cable station with electronic stack

-- 8. weight_category (codebook) -------------------------------------------------------
INSERT INTO weight_category (category_name, description) VALUES
    ('Dumbbell',     'Short handheld weights for isolated and unilateral exercises.'),  -- category_id 1
    ('Kettlebell',   'Cannonball-shaped weights with a handle for ballistic exercises.'), -- category_id 2
    ('Barbell',      'Long bar loaded with plates for compound lifts.'),               -- category_id 3
    ('Weight Plate', 'Calibrated discs loaded onto barbells and plate-loaded machines.'); -- category_id 4

-- 9. weights (ISA subtype of equipment, 1:1) -------------------------------------------
INSERT INTO weights (equipment_id, category_id, weight_kg, material, quantity) VALUES
    (5, 1, 24.00, 'Rubber-coated steel', 26),  -- heaviest dumbbell of the set, 26 pieces in total
    (6, 2, 16.00, 'Cast iron',            8),
    (7, 3, 20.00, 'Stainless steel',      4);

-- 10. maintenance_log (M:N bridge / history) ---------------------------------------------
INSERT INTO maintenance_log (equipment_id, staff_id, maintenance_date, cost, description) VALUES
    (3, 1, '2025-09-12', 4850.00, 'Replaced worn cable stack guide rods and lubricated the rails.'),
    (1, 2, '2025-06-03', 1290.00, 'Replaced the running belt and lubricated the running deck.'),
    (2, 2, '2025-03-21',  350.00, 'Adjusted the chain tension and cleaned the sprocket.'),
    (4, 4, '2024-12-09', 2100.00, 'Replaced both pulley assemblies and the weight stack pins.'),
    (7, 1, '2025-10-02',    0.00, 'Scheduled inspection of sleeves and collars, no faults found.');
