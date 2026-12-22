CREATE TABLE IF NOT EXISTS hvac_equipment (
    id BIGSERIAL PRIMARY KEY,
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
    assigned_technician_id BIGINT REFERENCES users(id),
    description VARCHAR(600),
    deleted_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_hvac_eq_type_status ON hvac_equipment (equipment_type, operating_status);
CREATE INDEX IF NOT EXISTS idx_hvac_eq_floor_zone ON hvac_equipment (floor_number, zone_name);

CREATE TABLE IF NOT EXISTS hvac_simulations (
    id BIGSERIAL PRIMARY KEY,
    scenario VARCHAR(40) NOT NULL DEFAULT 'NORMAL_OPERATION',
    simulation_status VARCHAR(20) NOT NULL DEFAULT 'STOPPED',
    simulation_speed INT NOT NULL DEFAULT 1,
    current_sim_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deterministic_seed BIGINT DEFAULT 2026,
    tick_count BIGINT NOT NULL DEFAULT 0,
    last_ai_decision_at TIMESTAMP,
    ai_degraded BOOLEAN NOT NULL DEFAULT FALSE,
    ai_status_message VARCHAR(300),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS hvac_sensor_data (
    id BIGSERIAL PRIMARY KEY,
    equipment_id BIGINT REFERENCES hvac_equipment(id),
    simulation_id BIGINT NOT NULL REFERENCES hvac_simulations(id),
    temperature NUMERIC(6, 2) NOT NULL,
    humidity NUMERIC(6, 2) NOT NULL,
    co2 INT NOT NULL,
    occupancy INT NOT NULL,
    outdoor_temperature NUMERIC(6, 2) NOT NULL,
    outdoor_humidity NUMERIC(6, 2) NOT NULL,
    air_quality_index INT NOT NULL,
    energy_consumption NUMERIC(10, 2) NOT NULL,
    cooling_load NUMERIC(10, 2) NOT NULL,
    target_temperature NUMERIC(6, 2) NOT NULL,
    operating_mode VARCHAR(20) NOT NULL,
    operating_status VARCHAR(20) NOT NULL,
    recorded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_hvac_sensor_sim_time ON hvac_sensor_data (simulation_id, recorded_at);
CREATE INDEX IF NOT EXISTS idx_hvac_sensor_eq_time ON hvac_sensor_data (equipment_id, recorded_at);

CREATE TABLE IF NOT EXISTS hvac_configurations (
    id BIGSERIAL PRIMARY KEY,
    simulation_id BIGINT NOT NULL REFERENCES hvac_simulations(id),
    operating_mode VARCHAR(20) NOT NULL DEFAULT 'COOLING',
    target_temperature NUMERIC(5, 2) NOT NULL DEFAULT 24.00,
    fan_level VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    ventilation_level VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    operating_schedule VARCHAR(200) DEFAULT '07:30 - 22:00',
    control_mode VARCHAR(20) NOT NULL DEFAULT 'AI_ASSISTED',
    min_target_temp NUMERIC(5, 2) NOT NULL DEFAULT 20.00,
    max_target_temp NUMERIC(5, 2) NOT NULL DEFAULT 28.00,
    max_humidity NUMERIC(5, 2) NOT NULL DEFAULT 70.00,
    max_co2 INT NOT NULL DEFAULT 1000,
    max_fan_level VARCHAR(20) NOT NULL DEFAULT 'HIGH',
    allowed_operating_modes VARCHAR(120) NOT NULL DEFAULT 'COOLING,HEATING,AUTO,FAN_ONLY,OFF',
    allowed_start_hour VARCHAR(5) NOT NULL DEFAULT '06:00',
    allowed_end_hour VARCHAR(5) NOT NULL DEFAULT '23:00',
    max_energy_consumption NUMERIC(10, 2) NOT NULL DEFAULT 350.00,
    ai_decision_interval_seconds INT NOT NULL DEFAULT 30,
    sensor_retention_hours INT NOT NULL DEFAULT 72,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS hvac_ai_recommendations (
    id BIGSERIAL PRIMARY KEY,
    simulation_id BIGINT NOT NULL REFERENCES hvac_simulations(id),
    recommendation_type VARCHAR(40) NOT NULL DEFAULT 'OPTIMIZATION',
    source_engine VARCHAR(30) NOT NULL DEFAULT 'GEMINI',
    input_snapshot TEXT,
    proposed_configuration TEXT,
    recommended_mode VARCHAR(20),
    target_temperature NUMERIC(5, 2),
    fan_level VARCHAR(20),
    ventilation_level VARCHAR(20),
    estimated_energy_consumption NUMERIC(10, 2),
    optimization_objective VARCHAR(80),
    explanation TEXT,
    confidence NUMERIC(4, 2),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    safety_note VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    applied_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_hvac_rec_sim_created ON hvac_ai_recommendations (simulation_id, created_at);

CREATE TABLE IF NOT EXISTS hvac_maintenance_plans (
    id BIGSERIAL PRIMARY KEY,
    equipment_id BIGINT NOT NULL REFERENCES hvac_equipment(id),
    assigned_technician_id BIGINT REFERENCES users(id),
    maintenance_type VARCHAR(30) NOT NULL,
    scheduled_date DATE NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PLANNED',
    priority VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    description VARCHAR(500) NOT NULL,
    created_by_id BIGINT REFERENCES users(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_hvac_mp_eq_date ON hvac_maintenance_plans (equipment_id, scheduled_date);
CREATE INDEX IF NOT EXISTS idx_hvac_mp_status ON hvac_maintenance_plans (status);

CREATE TABLE IF NOT EXISTS hvac_maintenance_history (
    id BIGSERIAL PRIMARY KEY,
    equipment_id BIGINT NOT NULL REFERENCES hvac_equipment(id),
    technician_id BIGINT REFERENCES users(id),
    plan_id BIGINT REFERENCES hvac_maintenance_plans(id),
    maintenance_date TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    description VARCHAR(500) NOT NULL,
    result VARCHAR(40) NOT NULL,
    cost NUMERIC(14, 2) DEFAULT 0.00,
    duration_minutes INT,
    notes TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_hvac_mh_eq_date ON hvac_maintenance_history (equipment_id, maintenance_date);

CREATE TABLE IF NOT EXISTS hvac_anomalies (
    id BIGSERIAL PRIMARY KEY,
    equipment_id BIGINT REFERENCES hvac_equipment(id),
    simulation_id BIGINT NOT NULL REFERENCES hvac_simulations(id),
    anomaly_type VARCHAR(50) NOT NULL,
    severity VARCHAR(20) NOT NULL,
    description TEXT NOT NULL,
    recommendation TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    detected_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_hvac_anom_sim_status ON hvac_anomalies (simulation_id, status, detected_at);

CREATE TABLE IF NOT EXISTS hvac_operation_history (
    id BIGSERIAL PRIMARY KEY,
    simulation_id BIGINT NOT NULL REFERENCES hvac_simulations(id),
    configuration_snapshot TEXT,
    decision_source VARCHAR(40) NOT NULL,
    explanation TEXT,
    actor_username VARCHAR(60),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_hvac_op_sim_created ON hvac_operation_history (simulation_id, created_at);

CREATE TABLE IF NOT EXISTS hvac_operating_schedules (
    id BIGSERIAL PRIMARY KEY,
    simulation_id BIGINT NOT NULL REFERENCES hvac_simulations(id),
    schedule_name VARCHAR(120) NOT NULL,
    day_of_week VARCHAR(20) NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    operating_mode VARCHAR(20) NOT NULL,
    target_temperature NUMERIC(5, 2) NOT NULL,
    holiday_only BOOLEAN NOT NULL DEFAULT FALSE,
    enabled BOOLEAN NOT NULL DEFAULT TRUE
);

ALTER TABLE complaints ADD COLUMN IF NOT EXISTS hvac_equipment_id BIGINT REFERENCES hvac_equipment(id);
