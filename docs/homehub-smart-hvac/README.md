# HomeHub AI Smart HVAC

Module mở rộng của hệ thống **HomeHub · BuildingCare**, cung cấp khả năng quản lý thiết bị HVAC, mô phỏng vận hành & cảm biến bằng phần mềm, tối ưu hóa điều hòa trung tâm bằng AI (Google Gemini + Rule-based Fallback), kiểm tra an toàn qua **Safety Rules**, lập lịch vận hành, phát hiện bất thường và quản lý bảo trì.

> **Lưu ý phạm vi:** Toàn bộ dữ liệu cảm biến, tải lạnh, điện năng và chi phí bảo trì trong module này đều là **dữ liệu mô phỏng phần mềm** cho khu vực **Tầng 3 (Shopping Area & Mechanical Room)** của một trung tâm thương mại; hệ thống không kết nối phần cứng, BMS, PLC, BACnet hay Modbus thật.

## Danh sách tài liệu
1. [functional-requirements.md](./functional-requirements.md) — Yêu cầu chức năng
2. [architecture.md](./architecture.md) — Kiến trúc hệ thống & phân quyền
3. [database-design.md](./database-design.md) — Thiết kế cơ sở dữ liệu & migration `V9`
4. [api-documentation.md](./api-documentation.md) — Tài liệu REST API (`/api/equipment`, `/api/hvac/**`)
5. [ai-design.md](./ai-design.md) — Thiết kế Gemini AI & Rule-based Fallback
6. [simulation-design.md](./simulation-design.md) — Cơ chế mô phỏng vật lý liên tục
7. [safety-rules.md](./safety-rules.md) — Quy tắc an toàn (Safety Rules)
8. [testing.md](./testing.md) — Kiểm thử Backend & Frontend
9. [uml-use-case.md](./uml-use-case.md) — Biểu đồ Use Case
10. [uml-class-diagram.md](./uml-class-diagram.md) — Biểu đồ Lớp (Class Diagram)
11. [uml-sequence-diagram.md](./uml-sequence-diagram.md) — Biểu đồ Tuần tự (Sequence Diagram)
12. [uml-activity-diagram.md](./uml-activity-diagram.md) — Biểu đồ Hoạt động (Activity Diagram)
