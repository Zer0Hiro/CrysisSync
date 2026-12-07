-- CrisisSync prototype database, Assignment 2.
-- Run it in MySQL Workbench. Needs MySQL 8.0.16 or newer for CHECK.
--
-- You can run it again at any time. It drops the Equipment table first,
-- so changes to the data are lost.

CREATE DATABASE IF NOT EXISTS crisissync_proto;
USE crisissync_proto;

DROP TABLE IF EXISTS Equipment;

CREATE TABLE Equipment (
    equipment_id       INT          PRIMARY KEY,
    equipment_type     VARCHAR(50)  NOT NULL,
    status             VARCHAR(30)  NOT NULL,
    current_station_id INT          NOT NULL,
    engine_hours       INT          NOT NULL,
    last_status_update DATETIME     NOT NULL,
    version            INT          NOT NULL DEFAULT 1,

    -- Values are the assignment's. The class diagram spells the EquipmentType and
    -- ResourceStatus constants differently (OUT_OF_SERVICE), so the DAO must map them.
    CONSTRAINT chk_equipment_type
        CHECK (equipment_type IN ('Ambulance', 'FireTruck', 'Bulldozer',
                                  'DecontaminationTent', 'Generator')),
    CONSTRAINT chk_equipment_status
        CHECK (status IN ('Available', 'Reserved', 'OutOfService')),
    CONSTRAINT chk_equipment_station
        CHECK (current_station_id > 0),
    CONSTRAINT chk_equipment_engine_hours
        CHECK (engine_hours >= 0),
    CONSTRAINT chk_equipment_version
        CHECK (version >= 1)
);

-- One item of each type. 101 is the one we use in the race condition demo.
INSERT INTO Equipment
    (equipment_id, equipment_type, status, current_station_id,
     engine_hours, last_status_update, version)
VALUES
    (101, 'Ambulance',           'Available',    1,  420, NOW(), 1),
    (102, 'FireTruck',           'Available',    1,  890, NOW(), 1),
    (103, 'Bulldozer',           'OutOfService', 2, 1540, NOW(), 1),
    (104, 'DecontaminationTent', 'Available',    3,  110, NOW(), 1),
    (105, 'Generator',           'Reserved',     2,  630, NOW(), 1);
