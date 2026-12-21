package com.logismart.model;

/**
 * One delivery order (immutable value object).
 * Times are "minutes after the start of the working day" (day starts at 08:00).
 */
public final class Order {
    public final String id;
    public final String hub;
    public final String zone;
    public final double distanceKm;
    public final double weightKg;
    public final Priority priority;
    public final String window;          // e.g. "08:00-11:00" or "Flexible"
    public final int windowStartMin;     // -1 if the window text is not recognised
    public final int windowEndMin;       // -1 if the window text is not recognised
    public final VehicleType requiredType;
    public final double serviceMin;
    public final double existingDistanceKm;
    public final double existingTimeMin;
    public final double delayMin;
    public final String status;

    public Order(String id, String hub, String zone, double distanceKm, double weightKg,
                 Priority priority, String window, VehicleType requiredType, double serviceMin,
                 double existingDistanceKm, double existingTimeMin, double delayMin, String status) {
        this.id = id;
        this.hub = hub;
        this.zone = zone;
        this.distanceKm = distanceKm;
        this.weightKg = weightKg;
        this.priority = priority;
        this.window = window;
        int[] w = parseWindow(window);
        this.windowStartMin = w[0];
        this.windowEndMin = w[1];
        this.requiredType = requiredType;
        this.serviceMin = serviceMin;
        this.existingDistanceKm = existingDistanceKm;
        this.existingTimeMin = existingTimeMin;
        this.delayMin = delayMin;
        this.status = status;
    }

    /** Short factory used by the unit tests (baseline fields are not needed there). */
    public static Order of(String id, String hub, String zone, double weightKg, Priority priority,
                           String window, VehicleType requiredType, double serviceMin) {
        return new Order(id, hub, zone, 1.0, weightKg, priority, window, requiredType, serviceMin,
                0, 0, 0, "");
    }

    /**
     * Converts a window text into [startMin, endMin] counted from 08:00.
     * "08:00-11:00" gives [0, 180]. "Flexible" gives the whole day [0, 540].
     * Unknown text gives [-1, -1].
     */
    public static int[] parseWindow(String text) {
        if (text == null) return new int[]{-1, -1};
        String t = text.trim();
        if (t.equalsIgnoreCase("Flexible")) return new int[]{0, 540};
        String[] parts = t.split("-");
        if (parts.length != 2) return new int[]{-1, -1};
        int s = clockToMin(parts[0]);
        int e = clockToMin(parts[1]);
        if (s < 0 || e < 0 || e <= s) return new int[]{-1, -1};
        return new int[]{s, e};
    }

    private static int clockToMin(String hhmm) {
        try {
            String[] p = hhmm.trim().split(":");
            if (p.length != 2) return -1;
            int minutes = Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]);
            int fromEight = minutes - 8 * 60;
            return fromEight < 0 ? -1 : fromEight;
        } catch (NumberFormatException ex) {
            return -1;
        }
    }
}
