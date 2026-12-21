package com.logismart.model;

/** One delivery inside a trip, with the planned arrival time. */
public final class Stop {
    public final Order order;
    public final double arrivalMin;   // minutes after 08:00
    public final double delayMin;     // minutes after the window end (0 if early or on time)

    public Stop(Order order, double arrivalMin) {
        this.order = order;
        this.arrivalMin = arrivalMin;
        this.delayMin = Math.max(0, arrivalMin - order.windowEndMin);
    }
}
