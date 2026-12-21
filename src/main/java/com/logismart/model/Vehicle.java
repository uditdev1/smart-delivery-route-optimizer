package com.logismart.model;

/** One vehicle from the Vehicle Master sheet (immutable). */
public final class Vehicle {
    public final String id;
    public final String hub;
    public final VehicleType type;
    public final double capacityKg;
    public final double costPerKm;
    public final String availability;
    public final int maxWorkingMinutes;

    public Vehicle(String id, String hub, VehicleType type, double capacityKg, double costPerKm,
                   String availability, int maxWorkingMinutes) {
        this.id = id;
        this.hub = hub;
        this.type = type;
        this.capacityKg = capacityKg;
        this.costPerKm = costPerKm;
        this.availability = availability;
        this.maxWorkingMinutes = maxWorkingMinutes;
    }

    public boolean isAvailable() {
        return "Available".equalsIgnoreCase(availability);
    }
}
