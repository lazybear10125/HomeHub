package com.buildingcare.config;

import com.buildingcare.entity.Floor;
import com.buildingcare.entity.enums.FloorZoneType;
import com.buildingcare.repository.FloorRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Idempotent startup normalizer ensuring every floor across all buildings
 * strictly follows the official mixed-use zone policy:
 * - Floors 1..4 -> COMMERCIAL
 * - Floors 5+   -> RESIDENTIAL
 */
@Slf4j
@Component
@Order(25)
@RequiredArgsConstructor
public class BuildingZoneNormalizer implements ApplicationRunner {

    private final FloorRepository floorRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<Floor> floors = floorRepository.findAll();
        int updated = 0;
        for (Floor floor : floors) {
            if (floor.getFloorNumber() == null) {
                continue;
            }
            int num = floor.getFloorNumber();
            FloorZoneType expectedZone = FloorZoneType.defaultZoneForFloor(num);
            boolean changed = false;

            if (floor.getZoneType() != expectedZone) {
                floor.setZoneType(expectedZone);
                changed = true;
            }

            String desc = floor.getDescription() != null ? floor.getDescription().trim() : "";
            if (expectedZone == FloorZoneType.COMMERCIAL) {
                if (desc.isEmpty() || desc.contains("Căn hộ") || desc.contains("căn hộ") || desc.contains("tiêu chuẩn")) {
                    floor.setDescription(defaultCommercialDescription(num));
                    changed = true;
                }
            } else if (desc.isEmpty() || desc.contains("thương mại") || desc.contains("giải trí")) {
                floor.setDescription("Khu căn hộ cư dân");
                changed = true;
            }

            if (changed) {
                floorRepository.save(floor);
                updated++;
            }
        }
        if (updated > 0) {
            log.info("Normalized zone_type/description for {} existing floors according to mixed-use policy.", updated);
        }
    }

    public static String defaultCommercialDescription(int floorNumber) {
        return switch (floorNumber) {
            case 1 -> "Khu thương mại và dịch vụ";
            case 2 -> "Khu mua sắm và thương mại";
            case 3 -> "Khu giải trí và thương mại – triển khai Smart HVAC AI";
            default -> "Khu dịch vụ và giải trí";
        };
    }
}
