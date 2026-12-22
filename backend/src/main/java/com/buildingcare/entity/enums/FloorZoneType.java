package com.buildingcare.entity.enums;

public enum FloorZoneType {
    COMMERCIAL("Khu thương mại và giải trí"),
    RESIDENTIAL("Khu căn hộ cư dân");

    public static final int MIN_RESIDENTIAL_FLOOR = 5;

    private final String label;

    FloorZoneType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static FloorZoneType defaultZoneForFloor(int floorNumber) {
        return floorNumber < MIN_RESIDENTIAL_FLOOR ? COMMERCIAL : RESIDENTIAL;
    }

    public boolean allowsResidentialApartments() {
        return this == RESIDENTIAL;
    }
}
