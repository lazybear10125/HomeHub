# UML Activity Diagram — AI Automatic Control Loop

```mermaid
stateDiagram-v2
    [*] --> SchedulerTick : "HvacScheduler (mỗi 5s)"
    SchedulerTick --> CheckSimRunning : "Kiểm tra Simulation RUNNING"
    CheckSimRunning --> [*] : "STOPPED / PAUSED"
    CheckSimRunning --> StepSimulation : "RUNNING"
    StepSimulation --> ApplySchedule : "Kiểm tra HvacOperatingSchedule theo giờ mô phỏng"
    ApplySchedule --> ComputePhysics : "Cập nhật Temp, Humidity, CO2, Energy, CoolingLoad"
    ComputePhysics --> SaveSensorData : "Lưu HvacSensorData"
    SaveSensorData --> DetectAnomalies : "HvacAnomalyService kiểm tra bất thường"
    DetectAnomalies --> CheckControlMode : "Kiểm tra controlMode"
    CheckControlMode --> [*] : "MANUAL hoặc AI_ASSISTED"
    CheckControlMode --> CheckCooldown : "AI_AUTOMATIC"
    CheckCooldown --> [*] : "Chưa hết aiDecisionIntervalSeconds hoặc đang lock"
    CheckCooldown --> RunAiDecision : "Đủ điều kiện thực thi"
    RunAiDecision --> ValidateSafety : "HvacSafetyRulesService.validateDecision"
    ValidateSafety --> RejectDecision : "Vi phạm Safety Rules"
    ValidateSafety --> ApplyConfig : "Hợp lệ"
    RejectDecision --> [*] : "Lưu REJECTED, giữ cấu hình cũ"
    ApplyConfig --> LogHistory : "Cập nhật HvacConfiguration & HvacOperationHistory"
    LogHistory --> [*]
```
