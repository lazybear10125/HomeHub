CREATE TABLE IF NOT EXISTS hvac_equipment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    equipment_code VARCHAR(40) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    equipment_type VARCHAR(40) NOT NULL,
    manufacturer VARCHAR(100),
    model VARCHAR(100),
    serial_number VARCHAR(100),
    building_name VARCHAR(120) DEFAULT 'Trung tâm thương mại',
    location VARCHAR(150),
    floor_number INT DEFAULT 3,
    zone_name VARCHAR(120),
    rated_capacity VARCHAR(80),
    installation_date DATE,
    warranty_expiry_date DATE,
    operating_status VARCHAR(30) NOT NULL DEFAULT 'RUNNING',
    maintenance_status VARCHAR(40) NOT NULL DEFAULT 'UP_TO_DATE',
    assigned_technician_id BIGINT,
    description VARCHAR(600),
    deleted_at DATETIME,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    INDEX idx_hvac_eq_type_status (equipment_type, operating_status),
    INDEX idx_hvac_eq_floor_zone (floor_number, zone_name),
    CONSTRAINT fk_hvac_eq_tech FOREIGN KEY (assigned_technician_id) REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS hvac_simulations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    scenario VARCHAR(40) NOT NULL DEFAULT 'NORMAL_OPERATION',
    simulation_status VARCHAR(20) NOT NULL DEFAULT 'STOPPED',
    simulation_speed INT NOT NULL DEFAULT 1,
    current_sim_time DATETIME NOT NULL,
    deterministic_seed BIGINT DEFAULT 2026,
    tick_count BIGINT NOT NULL DEFAULT 0,
    last_ai_decision_at DATETIME,
    ai_degraded TINYINT(1) NOT NULL DEFAULT 0,
    ai_status_message VARCHAR(300),
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL
);

CREATE TABLE IF NOT EXISTS hvac_sensor_data (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    equipment_id BIGINT,
    simulation_id BIGINT NOT NULL,
    temperature DECIMAL(6, 2) NOT NULL,
    humidity DECIMAL(6, 2) NOT NULL,
    co2 INT NOT NULL,
    occupancy INT NOT NULL,
    outdoor_temperature DECIMAL(6, 2) NOT NULL,
    outdoor_humidity DECIMAL(6, 2) NOT NULL,
    air_quality_index INT NOT NULL,
    energy_consumption DECIMAL(10, 2) NOT NULL,
    cooling_load DECIMAL(10, 2) NOT NULL,
    target_temperature DECIMAL(6, 2) NOT NULL,
    operating_mode VARCHAR(20) NOT NULL,
    operating_status VARCHAR(20) NOT NULL,
    recorded_at DATETIME NOT NULL,
    INDEX idx_hvac_sensor_sim_time (simulation_id, recorded_at),
    INDEX idx_hvac_sensor_eq_time (equipment_id, recorded_at),
    CONSTRAINT fk_hvac_sensor_eq FOREIGN KEY (equipment_id) REFERENCES hvac_equipment (id),
    CONSTRAINT fk_hvac_sensor_sim FOREIGN KEY (simulation_id) REFERENCES hvac_simulations (id)
);

CREATE TABLE IF NOT EXISTS hvac_configurations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    simulation_id BIGINT NOT NULL,
    operating_mode VARCHAR(20) NOT NULL DEFAULT 'COOLING',
    target_temperature DECIMAL(5, 2) NOT NULL DEFAULT 24.00,
    fan_level VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    ventilation_level VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    operating_schedule VARCHAR(200) DEFAULT '07:30 - 22:00',
    control_mode VARCHAR(20) NOT NULL DEFAULT 'AI_ASSISTED',
    min_target_temp DECIMAL(5, 2) NOT NULL DEFAULT 20.00,
    max_target_temp DECIMAL(5, 2) NOT NULL DEFAULT 28.00,
    max_humidity DECIMAL(5, 2) NOT NULL DEFAULT 70.00,
    max_co2 INT NOT NULL DEFAULT 1000,
    max_fan_level VARCHAR(20) NOT NULL DEFAULT 'HIGH',
    allowed_operating_modes VARCHAR(120) NOT NULL DEFAULT 'COOLING,HEATING,AUTO,FAN_ONLY,OFF',
    allowed_start_hour VARCHAR(5) NOT NULL DEFAULT '06:00',
    allowed_end_hour VARCHAR(5) NOT NULL DEFAULT '23:00',
    max_energy_consumption DECIMAL(10, 2) NOT NULL DEFAULT 350.00,
    ai_decision_interval_seconds INT NOT NULL DEFAULT 30,
    sensor_retention_hours INT NOT NULL DEFAULT 72,
    updated_at DATETIME NOT NULL,
    CONSTRAINT fk_hvac_cfg_sim FOREIGN KEY (simulation_id) REFERENCES hvac_simulations (id)
);

CREATE TABLE IF NOT EXISTS hvac_ai_recommendations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    simulation_id BIGINT NOT NULL,
    recommendation_type VARCHAR(40) NOT NULL DEFAULT 'OPTIMIZATION',
    source_engine VARCHAR(30) NOT NULL DEFAULT 'GEMINI',
    input_snapshot TEXT,
    proposed_configuration TEXT,
    recommended_mode VARCHAR(20),
    target_temperature DECIMAL(5, 2),
    fan_level VARCHAR(20),
    ventilation_level VARCHAR(20),
    estimated_energy_consumption DECIMAL(10, 2),
    optimization_objective VARCHAR(80),
    explanation TEXT,
    confidence DECIMAL(4, 2),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    safety_note VARCHAR(500),
    created_at DATETIME NOT NULL,
    applied_at DATETIME,
    INDEX idx_hvac_rec_sim_created (simulation_id, created_at),
    CONSTRAINT fk_hvac_rec_sim FOREIGN KEY (simulation_id) REFERENCES hvac_simulations (id)
);

CREATE TABLE IF NOT EXISTS hvac_maintenance_plans (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    equipment_id BIGINT NOT NULL,
    assigned_technician_id BIGINT,
    maintenance_type VARCHAR(30) NOT NULL,
    scheduled_date DATE NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PLANNED',
    priority VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    description VARCHAR(500) NOT NULL,
    created_by_id BIGINT,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    INDEX idx_hvac_mp_eq_date (equipment_id, scheduled_date),
    INDEX idx_hvac_mp_status (status),
    CONSTRAINT fk_hvac_mp_eq FOREIGN KEY (equipment_id) REFERENCES hvac_equipment (id),
    CONSTRAINT fk_hvac_mp_tech FOREIGN KEY (assigned_technician_id) REFERENCES users (id),
    CONSTRAINT fk_hvac_mp_creator FOREIGN KEY (created_by_id) REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS hvac_maintenance_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    equipment_id BIGINT NOT NULL,
    technician_id BIGINT,
    plan_id BIGINT,
    maintenance_date DATETIME NOT NULL,
    description VARCHAR(500) NOT NULL,
    result VARCHAR(40) NOT NULL,
    cost DECIMAL(14, 2) DEFAULT 0.00,
    duration_minutes INT,
    notes TEXT,
    created_at DATETIME NOT NULL,
    INDEX idx_hvac_mh_eq_date (equipment_id, maintenance_date),
    CONSTRAINT fk_hvac_mh_eq FOREIGN KEY (equipment_id) REFERENCES hvac_equipment (id),
    CONSTRAINT fk_hvac_mh_tech FOREIGN KEY (technician_id) REFERENCES users (id),
    CONSTRAINT fk_hvac_mh_plan FOREIGN KEY (plan_id) REFERENCES hvac_maintenance_plans (id)
);

CREATE TABLE IF NOT EXISTS hvac_anomalies (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    equipment_id BIGINT,
    simulation_id BIGINT NOT NULL,
    anomaly_type VARCHAR(50) NOT NULL,
    severity VARCHAR(20) NOT NULL,
    description TEXT NOT NULL,
    recommendation TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    detected_at DATETIME NOT NULL,
    resolved_at DATETIME,
    INDEX idx_hvac_anom_sim_status (simulation_id, status, detected_at),
    CONSTRAINT fk_hvac_anom_eq FOREIGN KEY (equipment_id) REFERENCES hvac_equipment (id),
    CONSTRAINT fk_hvac_anom_sim FOREIGN KEY (simulation_id) REFERENCES hvac_simulations (id)
);

CREATE TABLE IF NOT EXISTS hvac_operation_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    simulation_id BIGINT NOT NULL,
    configuration_snapshot TEXT,
    decision_source VARCHAR(40) NOT NULL,
    explanation TEXT,
    actor_username VARCHAR(60),
    created_at DATETIME NOT NULL,
    INDEX idx_hvac_op_sim_created (simulation_id, created_at),
    CONSTRAINT fk_hvac_op_sim FOREIGN KEY (simulation_id) REFERENCES hvac_simulations (id)
);

CREATE TABLE IF NOT EXISTS hvac_operating_schedules (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    simulation_id BIGINT NOT NULL,
    schedule_name VARCHAR(120) NOT NULL,
    day_of_week VARCHAR(20) NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    operating_mode VARCHAR(20) NOT NULL,
    target_temperature DECIMAL(5, 2) NOT NULL,
    holiday_only TINYINT(1) NOT NULL DEFAULT 0,
    enabled TINYINT(1) NOT NULL DEFAULT 1,
    CONSTRAINT fk_hvac_sched_sim FOREIGN KEY (simulation_id) REFERENCES hvac_simulations (id)
);

ALTER TABLE complaints ADD COLUMN hvac_equipment_id BIGINT NULL;
