-- =====================================================================
-- CrisisSync - Assignment 2 prototype database
-- Schema: crisissync_proto   Table: Equipment
--
-- HOW TO RUN
--   Open this file in MySQL Workbench and run it (lightning icon).
--   The assignment requires creating the table manually in Workbench,
--   NOT from the prototype's Java code.
--   Requires MySQL 8.0.16 or newer (older versions ignore CHECK).
--
-- SAFE TO RUN MORE THAN ONCE
--   * If the schema already exists, it is kept.
--   * If the table already exists, it is kept (with all its data).
--   * A seed row is inserted only if its equipment_id does not exist yet.
--   Nothing that already exists is ever deleted or overwritten.
--   To return the data to its initial state, run reset_demo_data.sql.
-- =====================================================================

-- Create the schema (MySQL "database") only if it is missing.
CREATE DATABASE IF NOT EXISTS crisissync_proto;

-- All following statements run inside this schema.
USE crisissync_proto;

-- Create the table only if it is missing.
-- Column names and types are exactly as defined in the assignment.
CREATE TABLE IF NOT EXISTS Equipment (
    -- Unique id of the equipment item (e.g. 101). Set manually, no AUTO_INCREMENT.
    equipment_id       INT          PRIMARY KEY,

    -- Kind of equipment. Allowed values are enforced by chk_equipment_type below.
    equipment_type     VARCHAR(50)  NOT NULL,

    -- Current state. Allowed values are enforced by chk_equipment_status below.
    status             VARCHAR(30)  NOT NULL,

    -- Id of the station where the item is located now.
    current_station_id INT          NOT NULL,

    -- Accumulated engine hours.
    engine_hours       INT          NOT NULL,

    -- When the item was last changed. Set by the server with NOW() on every update.
    last_status_update DATETIME     NOT NULL,

    -- Change counter, required by the assignment. Starts at 1 and the
    -- server adds 1 on every successful update. The team uses pessimistic
    -- locking (SELECT ... FOR UPDATE), so the race-condition protection
    -- does not depend on this column.
    version            INT          NOT NULL DEFAULT 1,

    -- ---------------------------------------------------------------
    -- CHECK constraints: MySQL rejects any INSERT/UPDATE that breaks
    -- them, so a typo such as 'Avalable' can never enter the table.
    -- The values must match exactly (case included) the Java enums
    -- EquipmentType and EquipmentStatus.
    -- ---------------------------------------------------------------
    CONSTRAINT chk_equipment_type
        CHECK (equipment_type IN ('Ambulance', 'FireTruck', 'Bulldozer',
                                  'DecontaminationTent', 'Generator')),
    CONSTRAINT chk_equipment_status
        CHECK (status IN ('Available', 'Reserved', 'OutOfService')),
    CONSTRAINT chk_equipment_station
        CHECK (current_station_id > 0),          -- station ids are positive
    CONSTRAINT chk_equipment_engine_hours
        CHECK (engine_hours >= 0),               -- hours cannot be negative
    CONSTRAINT chk_equipment_version
        CHECK (version >= 1)                     -- version starts at 1
);

-- Seed data: at least one item of every equipment type (assignment requirement).
-- INSERT IGNORE skips a row whose equipment_id already exists instead of
-- failing, so running the script again does not fail and does not reset data.
INSERT IGNORE INTO Equipment
    (equipment_id, equipment_type, status, current_station_id,
     engine_hours, last_status_update, version)
VALUES
    (101, 'Ambulance',           'Available',    1,  420, NOW(), 1),  -- used in the race-condition demo
    (102, 'FireTruck',           'Available',    1,  890, NOW(), 1),
    (103, 'Bulldozer',           'OutOfService', 2, 1540, NOW(), 1),
    (104, 'DecontaminationTent', 'Available',    3,  110, NOW(), 1),
    (105, 'Generator',           'Reserved',     2,  630, NOW(), 1);
