package com.logismart.service;

/** Settings that the user can change on the web page. Defaults are documented assumptions. */
public final class PlannerConfig {
    public double speedKmph = 30.0;        // average speed, calibrated from the existing plan (30.5 km/h)
    public double localHopKm = 2.0;        // distance between two stops in the same zone
    public int maxDays = 30;               // planning period limit
    public boolean usePriority = true;     // High priority orders first
    public boolean multiDrop = true;       // several orders in one trip
    public boolean allowLargerVehicle = true;  // let a bigger vehicle take a smaller-class order (tested: lower distance, cost and days)
    public double onTimeToleranceMin = 12; // same rule as the data: delay of 12 min or less is On Time

    public double travelMinutes(double km) {
        return km / speedKmph * 60.0;
    }
}
