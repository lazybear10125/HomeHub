# Thiết kế Cơ sở dữ liệu — HomeHub AI Smart HVAC

Migration scripts:
- MySQL / MariaDB: `backend/src/main/resources/db/migration/mysql/V9__hvac_smart_module.sql`
- PostgreSQL: `backend/src/main/resources/db/migration/postgresql/V9__hvac_smart_module.sql` (đăng ký trong `PostgresSchemaHardener`)

## Các bảng chính
1. `hvac_equipment`: Danh mục thiết bị HVAC (`equipment_code` unique, `equipment_type`, `operating_status`, `floor_number`, `zone_name`, `assigned_technician_id`, `deleted_at` soft delete). Index: `idx_hvac_eq_type_status`, `idx_hvac_eq_floor_zone`.
2. `hvac_simulations`: Trạng thái phiên mô phỏng (`scenario`, `simulation_status`, `simulation_speed`, `current_sim_time`, `deterministic_seed`, `tick_count`, `last_ai_decision_at`, `ai_degraded`).
3. `hvac_sensor_data`: Dữ liệu cảm biến theo thời gian (`temperature`, `humidity`, `co2`, `occupancy`, `outdoor_temperature`, `outdoor_humidity`, `air_quality_index`, `energy_consumption`, `cooling_load`, `target_temperature`, `operating_mode`, `operating_status`, `recorded_at`). Index: `idx_hvac_sensor_sim_time`, `idx_hvac_sensor_eq_time`.
4. `hvac_configurations`: Cấu hình vận hành hiện tại (`operating_mode`, `target_temperature`, `fan_level`, `ventilation_level`, `control_mode`) và giới hạn Safety Rules (`min_target_temp`, `max_target_temp`, `max_humidity`, `max_co2`, `max_fan_level`, `allowed_operating_modes`, `allowed_start_hour`, `allowed_end_hour`, `max_energy_consumption`, `ai_decision_interval_seconds`, `sensor_retention_hours`).
5. `hvac_ai_recommendations`: Lịch sử đề xuất AI (`source_engine`, `input_snapshot`, `proposed_configuration`, `recommended_mode`, `target_temperature`, `fan_level`, `ventilation_level`, `explanation`, `confidence`, `status`, `safety_note`, `applied_at`). Index: `idx_hvac_rec_sim_created`.
6. `hvac_maintenance_plans`: Kế hoạch bảo trì (`equipment_id`, `assigned_technician_id`, `maintenance_type`, `scheduled_date`, `status`, `priority`, `description`). Index: `idx_hvac_mp_eq_date`, `idx_hvac_mp_status`.
7. `hvac_maintenance_history`: Lịch sử bảo trì & chi phí mô phỏng (`equipment_id`, `technician_id`, `plan_id`, `maintenance_date`, `result`, `cost`, `duration_minutes`, `notes`). Index: `idx_hvac_mh_eq_date`.
8. `hvac_anomalies`: Cảnh báo bất thường (`equipment_id`, `simulation_id`, `anomaly_type`, `severity`, `description`, `recommendation`, `status`, `detected_at`). Index: `idx_hvac_anom_sim_status`.
9. `hvac_operation_history`: Nhật ký thay đổi vận hành (`decision_source`, `configuration_snapshot`, `explanation`, `actor_username`, `created_at`). Index: `idx_hvac_op_sim_created`.
10. `hvac_operating_schedules`: Lịch vận hành (`schedule_name`, `day_of_week`, `start_time`, `end_time`, `operating_mode`, `target_temperature`, `holiday_only`, `enabled`).
11. `complaints.hvac_equipment_id`: Cột khóa ngoại tùy chọn (nullable) liên kết phản ánh tới thiết bị HVAC.
