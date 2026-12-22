# Thiết kế HVAC Simulator (`HvacSimulationService`)

## 1. Nguyên lý mô phỏng liên tục
Mỗi bước mô phỏng (`stepSimulationTick`) tính toán biến thiên vật lý có giới hạn mượt (bounded delta), đảm bảo dữ liệu không nhảy đột ngột:
- **Nhiệt độ (`temperature`):** giới hạn biến thiên `±0.60°C / tick` dựa trên trao đổi nhiệt với ngoài trời, nhiệt lượng từ `occupancy` và hiệu quả làm lạnh/sưởi theo `operatingMode`, `fanLevel` và trạng thái thiết bị (`FAULT` làm giảm hiệu suất xuống `30%`).
- **Độ ẩm (`humidity`):** giới hạn `±1.5% / tick`, chịu ảnh hưởng của độ ẩm ngoài trời, mật độ khách và khả năng tách ẩm khi chạy `COOLING`/`AUTO`.
- **CO2 (`co2`):** giới hạn `±45 ppm / tick`, tăng theo `occupancy` (và kịch bản `POOR_AIR_QUALITY`), giảm theo mức thông gió (`ventilationLevel`).
- **AQI, Cooling Load & Energy Consumption:** suy dẫn trực tiếp từ CO2, độ ẩm, chênh lệch nhiệt độ mục tiêu và mức quạt/thông gió.
- **Deterministic Seed:** hỗ trợ `deterministicSeed` trên `HvacSimulation` giúp tái lập kết quả khi kiểm thử.

## 2. Kịch bản mô phỏng (`HvacScenario`)
- `NORMAL_OPERATION`: Vận hành tiêu chuẩn.
- `HIGH_OCCUPANCY`: Mật độ khách tầng 3 tăng cao (~260 người).
- `HOT_WEATHER`: Nhiệt độ ngoài trời tăng cao (~37.5°C).
- `HIGH_HUMIDITY`: Độ ẩm ngoài trời cao (~86%).
- `POOR_AIR_QUALITY`: Tích tụ CO2 cao, đòi hỏi tăng thông gió.
- `EQUIPMENT_FAULT`: Suy giảm hiệu suất làm lạnh mô phỏng.

## 3. Chính sách lưu trữ dữ liệu
`HvacSimulationService` tự động dọn dữ liệu `hvac_sensor_data` cũ hơn `sensorRetentionHours` (mặc định 72 giờ) sau mỗi 20 tick để tránh phình bảng lịch sử.
