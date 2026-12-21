package com.logismart.model;

import java.util.List;

/** Output of the planner: all trips plus the orders that could not be planned. */
public final class PlanResult {
    public final List<Trip> trips;
    public final List<UnallocatedOrder> unallocated;
    public final int totalOrders;

    public PlanResult(List<Trip> trips, List<UnallocatedOrder> unallocated, int totalOrders) {
        this.trips = trips;
        this.unallocated = unallocated;
        this.totalOrders = totalOrders;
    }

    public int allocatedOrders() {
        int n = 0;
        for (Trip t : trips) n += t.stops.size();
        return n;
    }

    public int daysUsed() {
        int max = 0;
        for (Trip t : trips) max = Math.max(max, t.day);
        return max;
    }
}
