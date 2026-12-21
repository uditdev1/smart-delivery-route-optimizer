package com.logismart.model;

/** Vehicle classes, ordered from smallest (rank 0) to largest (rank 2). */
public enum VehicleType {
    BIKE("Bike", 0),
    VAN("Van", 1),
    MINI_TRUCK("Mini Truck", 2);

    public final String label;
    public final int rank;

    VehicleType(String label, int rank) {
        this.label = label;
        this.rank = rank;
    }

    /** Returns the matching type, or null if the text is not a known vehicle type. */
    public static VehicleType fromLabel(String text) {
        if (text == null) return null;
        for (VehicleType t : values()) {
            if (t.label.equalsIgnoreCase(text.trim())) return t;
        }
        return null;
    }
}
