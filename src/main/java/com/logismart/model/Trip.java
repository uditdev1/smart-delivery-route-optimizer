package com.logismart.model;

import java.util.List;

/** One trip: a vehicle leaves its hub, delivers its stops in order and returns to the hub. */
public final class Trip {
    public final int day;
    public final Vehicle vehicle;
    public final List<Stop> stops;
    public final double distanceKm;
    public final double loadKg;
    public final double startMin;
    public final double endMin;

    public Trip(int day, Vehicle vehicle, List<Stop> stops, double distanceKm, double loadKg,
                double startMin, double endMin) {
        this.day = day;
        this.vehicle = vehicle;
        this.stops = stops;
        this.distanceKm = distanceKm;
        this.loadKg = loadKg;
        this.startMin = startMin;
        this.endMin = endMin;
    }

    public double cost() {
        return distanceKm * vehicle.costPerKm;
    }

    public double durationMin() {
        return endMin - startMin;
    }
}
