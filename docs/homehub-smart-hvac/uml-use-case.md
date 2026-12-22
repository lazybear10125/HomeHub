# UML Use Case Diagram — HomeHub AI Smart HVAC

```mermaid
flowchart LR
    ADMIN["ADMIN"]
    MANAGER["MANAGER"]
    TECHNICIAN["TECHNICIAN"]
    ACCOUNTANT["ACCOUNTANT"]
    RESIDENT["RESIDENT (Blocked 403)"]

    subgraph HVAC["HomeHub AI Smart HVAC Module"]
        UC1["Quản lý thiết bị HVAC (CRUD, lọc, xem chi tiết)"]
        UC2["Xem Dashboard & Biểu đồ giám sát HVAC"]
        UC3["Điều khiển HVAC Simulator (Start/Stop/Speed/Scenario/Reset)"]
        UC4["Phân tích AI & Áp dụng chiến lược (Assisted / Automatic)"]
        UC5["Cấu hình Safety Rules & Giới hạn vận hành"]
        UC6["Quản lý Lịch vận hành tự động"]
        UC7["Quản lý Kế hoạch & Lịch sử bảo trì"]
        UC8["Ghi nhận kết quả bảo trì được phân công"]
        UC9["Xem báo cáo chi phí bảo trì mô phỏng"]
        UC10["Xem & Xử lý cảnh báo bất thường (Anomalies)"]
    end

    ADMIN --> UC1
    ADMIN --> UC2
    ADMIN --> UC3
    ADMIN --> UC4
    ADMIN --> UC5
    ADMIN --> UC6
    ADMIN --> UC7
    ADMIN --> UC10

    MANAGER --> UC1
    MANAGER --> UC2
    MANAGER --> UC3
    MANAGER --> UC4
    MANAGER --> UC5
    MANAGER --> UC6
    MANAGER --> UC7
    MANAGER --> UC10

    TECHNICIAN --> UC2
    TECHNICIAN --> UC8
    TECHNICIAN --> UC10

    ACCOUNTANT --> UC9
```
