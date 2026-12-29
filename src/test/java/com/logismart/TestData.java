package com.logismart;

import com.logismart.model.Order;
import com.logismart.model.Priority;
import com.logismart.model.Vehicle;
import com.logismart.model.VehicleType;
import com.logismart.service.DistanceNetwork;

/** Small in-memory data used by the unit tests so every result can be checked by hand. */
public final class TestData {

    private TestData() {
    }

    /** North Hub, Zone A, Zone B, Zone Far. Distances are the same in both directions. */
    public static DistanceNetwork network() {
        DistanceNetwork n = new DistanceNetwork();
        both(n, "North Hub", "Zone A", 18.75);
        both(n, "North Hub", "Zone B", 16.44);
        both(n, "Zone A", "Zone B", 11.63);
        both(n, "North Hub", "Zone Far", 100.0);
        both(n, "Zone A", "Zone Far", 90.0);
        both(n, "Zone B", "Zone Far", 95.0);
        n.put("North Hub", "North Hub", 0);
        n.put("Zone A", "Zone A", 0);
        n.put("Zone B", "Zone B", 0);
        n.put("Zone Far", "Zone Far", 0);
        return n;
    }

    private static void both(DistanceNetwork n, String a, String b, double km) {
        n.put(a, b, km);
        n.put(b, a, km);
    }

    public static Vehicle van(String id) {
        return new Vehicle(id, "North Hub", VehicleType.VAN, 180, 11, "Available", 480);
    }

    public static Vehicle bike(String id) {
        return new Vehicle(id, "North Hub", VehicleType.BIKE, 18, 5.5, "Available", 480);
    }

    public static Vehicle truck(String id) {
        return new Vehicle(id, "North Hub", VehicleType.MINI_TRUCK, 500, 18.5, "Available", 480);
    }

    public static Order vanOrder(String id, String zone, double kg, Priority p) {
        return Order.of(id, "North Hub", zone, kg, p, "Flexible", VehicleType.VAN, 10);
    }

    public static Order bikeOrder(String id, String zone, double kg) {
        return Order.of(id, "North Hub", zone, kg, Priority.MEDIUM, "Flexible", VehicleType.BIKE, 10);
    }
}
