package com.logismart;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.logismart.model.Order;
import com.logismart.model.PlanResult;
import com.logismart.model.Priority;
import com.logismart.model.Trip;
import com.logismart.model.Vehicle;
import com.logismart.model.VehicleType;
import com.logismart.service.PlannerConfig;
import com.logismart.service.RoutePlanner;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class RoutePlannerTest {

    private PlanResult plan(List<Order> orders, List<Vehicle> vehicles, PlannerConfig cfg) {
        return new RoutePlanner(TestData.network(), cfg).plan(orders, vehicles);
    }

    /** TC-01: normal case, a valid order is allocated to a compatible vehicle. */
    @Test
    public void tc01_validOrdersAreAllocated() {
        List<Order> orders = Arrays.asList(
                TestData.vanOrder("O1", "Zone A", 40, Priority.MEDIUM),
                TestData.vanOrder("O2", "Zone B", 60, Priority.HIGH));
        PlanResult r = plan(orders, Arrays.asList(TestData.van("V1")), new PlannerConfig());
        assertEquals(2, r.allocatedOrders());
        assertTrue(r.unallocated.isEmpty());
        for (Trip t : r.trips) assertTrue(t.loadKg <= t.vehicle.capacityKg);
    }

    /** TC-02: a vehicle in maintenance must never be used. */
    @Test
    public void tc02_unavailableVehicleIsNotUsed() {
        Vehicle broken = new Vehicle("V-BROKEN", "North Hub", VehicleType.VAN, 180, 11, "Maintenance", 480);
        PlanResult r = plan(Arrays.asList(TestData.vanOrder("O1", "Zone A", 40, Priority.MEDIUM)),
                Arrays.asList(broken, TestData.van("V-OK")), new PlannerConfig());
        assertEquals(1, r.trips.size());
        assertEquals("V-OK", r.trips.get(0).vehicle.id);
    }

    /** TC-03: an order heavier than every vehicle is flagged with a clear reason (not silently dropped). */
    @Test
    public void tc03_overweightOrderIsFlagged() {
        Order heavy = Order.of("O-HEAVY", "North Hub", "Zone A", 600, Priority.HIGH, "Flexible",
                VehicleType.MINI_TRUCK, 10);
        PlanResult r = plan(Arrays.asList(heavy), Arrays.asList(TestData.truck("T1"), TestData.van("V1")),
                new PlannerConfig());
        assertEquals(0, r.allocatedOrders());
        assertEquals(1, r.unallocated.size());
        assertTrue(r.unallocated.get(0).reason.startsWith("Overweight"));
    }

    /** TC-06: a trip that cannot finish inside the working minutes is flagged. */
    @Test
    public void tc06_noFeasibleRouteIsFlagged() {
        Vehicle shortShift = new Vehicle("V-SHORT", "North Hub", VehicleType.VAN, 180, 11, "Available", 300);
        PlanResult r = plan(Arrays.asList(TestData.vanOrder("O-FAR", "Zone Far", 20, Priority.MEDIUM)),
                Arrays.asList(shortShift), new PlannerConfig());
        assertEquals(1, r.unallocated.size());
        assertTrue(r.unallocated.get(0).reason.startsWith("Trip too long"));
    }

    /** TC-07: if the hub has no bike, a bike-class order goes to a bigger vehicle. */
    @Test
    public void tc07_bikeOrderFallsBackToVanWhenHubHasNoBike() {
        PlannerConfig cfg = new PlannerConfig();
        cfg.allowLargerVehicle = false;
        PlanResult r = plan(Arrays.asList(TestData.bikeOrder("O-BIKE", "Zone A", 5)),
                Arrays.asList(TestData.van("V1")), cfg);
        assertEquals(1, r.allocatedOrders());
        assertEquals(VehicleType.VAN, r.trips.get(0).vehicle.type);
    }

    /** With larger vehicles switched off and a bike available, the bike order must use the bike. */
    @Test
    public void bikeOrderUsesBikeWhenAvailable() {
        PlannerConfig cfg = new PlannerConfig();
        cfg.allowLargerVehicle = false;
        PlanResult r = plan(Arrays.asList(TestData.bikeOrder("O-BIKE", "Zone A", 5)),
                Arrays.asList(TestData.van("V1"), TestData.bike("B1")), cfg);
        assertEquals(1, r.trips.size());
        assertEquals(VehicleType.BIKE, r.trips.get(0).vehicle.type);
    }

    /** TC-08: with only one trip possible per day, the High priority order is delivered first. */
    @Test
    public void tc08_highPriorityIsPlannedBeforeLow() {
        Vehicle oneTripVan = new Vehicle("V1", "North Hub", VehicleType.VAN, 180, 11, "Available", 150);
        PlannerConfig cfg = new PlannerConfig();
        cfg.multiDrop = false;   // one order per trip, so the day-1 trip is the most urgent order
        List<Order> orders = Arrays.asList(
                TestData.vanOrder("A-LOW", "Zone A", 30, Priority.LOW),
                TestData.vanOrder("B-HIGH", "Zone A", 30, Priority.HIGH));
        PlanResult r = plan(orders, Arrays.asList(oneTripVan), cfg);
        assertEquals(2, r.trips.size());
        assertEquals("B-HIGH", r.trips.get(0).stops.get(0).order.id);
        assertEquals(1, r.trips.get(0).day);
        assertEquals("A-LOW", r.trips.get(1).stops.get(0).order.id);
        assertEquals(2, r.trips.get(1).day);
    }

    /**
     * TC-09 (algorithm validation): small case worked out by hand.
     * Van from North Hub, three orders (Zone A, Zone A, Zone B). Expected route:
     * North->A 18.75, A->A local hop 2.00, A->B 11.63, B->North 16.44 = 48.82 km in ONE trip.
     */
    @Test
    public void tc09_routeMatchesHandCalculation() {
        List<Order> orders = Arrays.asList(
                TestData.vanOrder("O1", "Zone A", 40, Priority.MEDIUM),
                TestData.vanOrder("O2", "Zone A", 50, Priority.MEDIUM),
                TestData.vanOrder("O3", "Zone B", 30, Priority.MEDIUM));
        PlanResult r = plan(orders, Arrays.asList(TestData.van("V1")), new PlannerConfig());
        assertEquals(1, r.trips.size());
        Trip t = r.trips.get(0);
        assertEquals(3, t.stops.size());
        assertEquals("O1", t.stops.get(0).order.id);
        assertEquals("O2", t.stops.get(1).order.id);
        assertEquals("O3", t.stops.get(2).order.id);
        assertEquals(48.82, t.distanceKm, 0.01);
        assertEquals(120.0, t.loadKg, 0.001);
        assertEquals(48.82 * 11, t.cost(), 0.2);
    }

    /** The load of a trip never goes above the vehicle capacity, even with many small orders. */
    @Test
    public void capacityIsNeverExceeded() {
        List<Order> orders = new ArrayList<Order>();
        for (int i = 0; i < 20; i++) orders.add(TestData.vanOrder("O" + i, "Zone A", 30, Priority.MEDIUM));
        PlanResult r = plan(orders, Arrays.asList(TestData.van("V1")), new PlannerConfig());
        assertEquals(20, r.allocatedOrders());
        for (Trip t : r.trips) {
            assertTrue(t.loadKg <= 180.0001);
            assertTrue(t.stops.size() <= 6);   // 6 x 30 kg = 180 kg
        }
    }

    /** A vehicle never works more than its maximum minutes in one day. */
    @Test
    public void workingMinutesAreRespected() {
        List<Order> orders = new ArrayList<Order>();
        for (int i = 0; i < 30; i++) orders.add(TestData.vanOrder("O" + i, "Zone B", 100, Priority.MEDIUM));
        PlanResult r = plan(orders, Arrays.asList(TestData.van("V1")), new PlannerConfig());
        assertFalse(r.trips.isEmpty());
        for (Trip t : r.trips) assertTrue(t.endMin <= 480.0001);
        assertEquals(30, r.allocatedOrders());
    }

    /** Switching multi-drop off gives one order per trip. */
    @Test
    public void multiDropOffGivesOneOrderPerTrip() {
        PlannerConfig cfg = new PlannerConfig();
        cfg.multiDrop = false;
        List<Order> orders = Arrays.asList(
                TestData.vanOrder("O1", "Zone A", 10, Priority.MEDIUM),
                TestData.vanOrder("O2", "Zone A", 10, Priority.MEDIUM));
        PlanResult r = plan(orders, Arrays.asList(TestData.van("V1")), cfg);
        assertEquals(2, r.trips.size());
    }
}
