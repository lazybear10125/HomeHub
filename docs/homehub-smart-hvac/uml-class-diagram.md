# UML Class Diagram — HomeHub AI Smart HVAC

```mermaid
classDiagram
    class HvacEquipment {
        +Long id
        +String equipmentCode
        +String name
        +HvacEquipmentType equipmentType
        +String location
        +String floor
        +String zone
        +BigDecimal ratedCapacity
        +HvacOperatingStatus operatingStatus
        +HvacMaintenanceStatus maintenanceStatus
        +Boolean deleted
    }

    class HvacSimulation {
        +Long id
        +HvacScenario scenario
        +HvacSimulationStatus simulationStatus
        +Integer simulationSpeed
        +LocalDateTime simulatedTime
    }

    class HvacConfiguration {
        +Long id
        +HvacOperatingMode operatingMode
        +BigDecimal targetTemperature
        +HvacLevel fanLevel
        +HvacLevel ventilationLevel
        +HvacControlMode controlMode
        +BigDecimal minTargetTemp
        +BigDecimal maxTargetTemp
        +Integer aiDecisionIntervalSeconds
    }

    class HvacSensorData {
        +Long id
        +BigDecimal temperature
        +BigDecimal humidity
        +Integer co2
        +Integer occupancy
        +BigDecimal outdoorTemperature
        +BigDecimal energyConsumption
        +BigDecimal coolingLoad
        +LocalDateTime recordedAt
    }

    class HvacAiRecommendation {
        +Long id
        +HvacOperatingMode recommendedMode
        +BigDecimal proposedTargetTemp
        +HvacLevel proposedFanLevel
        +HvacLevel proposedVentilationLevel
        +String explanation
        +BigDecimal confidence
        +HvacRecommendationStatus status
    }

    class HvacOperationHistory {
        +Long id
        +String decisionSource
        +String configurationSnapshot
        +String explanation
        +LocalDateTime createdAt
    }

    class HvacOperatingSchedule {
        +Long id
        +String dayOfWeek
        +LocalTime startTime
        +LocalTime endTime
        +HvacOperatingMode operatingMode
        +BigDecimal targetTemperature
        +Boolean enabled
    }

    class HvacMaintenancePlan {
        +Long id
        +HvacMaintenanceType maintenanceType
        +LocalDate scheduledDate
        +HvacMaintenanceStatus status
        +HvacMaintenancePriority priority
        +String description
    }

    class HvacMaintenanceHistory {
        +Long id
        +LocalDateTime maintenanceDate
        +String result
        +BigDecimal cost
        +Integer durationMinutes
        +String notes
    }

    class HvacAnomaly {
        +Long id
        +String anomalyType
        +HvacAnomalySeverity severity
        +String description
        +String recommendation
        +HvacAnomalyStatus status
        +LocalDateTime detectedAt
    }

    class HvacSimulationService
    class HvacAiService
    class HvacSafetyRulesService
    class HvacAnomalyService

    HvacSimulation "1" --> "1" HvacConfiguration : configures
    HvacSimulation "1" --> "*" HvacSensorData : generates
    HvacSimulation "1" --> "*" HvacAiRecommendation : evaluates
    HvacSimulation "1" --> "*" HvacOperationHistory : logs
    HvacSimulation "1" --> "*" HvacOperatingSchedule : schedules
    HvacSimulation "1" --> "*" HvacAnomaly : detects
    HvacEquipment "1" --> "*" HvacSensorData : measures
    HvacEquipment "1" --> "*" HvacMaintenancePlan : plans
    HvacEquipment "1" --> "*" HvacMaintenanceHistory : records
    HvacMaintenancePlan "0..1" --> "*" HvacMaintenanceHistory : produces

    HvacAiService --> HvacSafetyRulesService : validates with
    HvacAiService --> HvacSimulationService : reads state / applies config
    HvacSimulationService --> HvacAnomalyService : triggers detection
```
