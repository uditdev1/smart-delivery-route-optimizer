package com.logismart.model;

/** An order that could not be planned, together with a clear reason. */
public final class UnallocatedOrder {
    public final Order order;
    public final String reason;

    public UnallocatedOrder(Order order, String reason) {
        this.order = order;
        this.reason = reason;
    }
}
