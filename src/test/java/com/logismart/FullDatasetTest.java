package com.logismart;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.logismart.model.PlanResult;
import com.logismart.model.Stop;
import com.logismart.model.Trip;
import com.logismart.service.DeliveryService;
import com.logismart.service.KpiCalculator;
import com.logismart.service.KpiSet;
import com.logismart.service.PlannerConfig;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.Set;
import org.junit.BeforeClass;
import org.junit.Test;

/** TC-10: runs the real project data (1,800 orders, 52 vehicles) end to end. */
public class FullDatasetTest {

    private static DeliveryService svc;

    @BeforeClass
    public static void load() {
        svc = new DeliveryService(Paths.get("data"));
    }

    @Test
    public void dataIsLoadedAndClean() {
        assertEquals(1800, svc.report.validOrders.size());
        assertEquals(0, svc.report.rejectedOrders);
        assertEquals(47, svc.report.usableVehicles.size());
        assertEquals(5, svc.report.excludedVehicles);
    }

    @Test
    public void everyOrderIsPlannedOrFlaggedNoneDropped() {
        PlanResult plan = svc.optimize(new PlannerConfig());
        assertEquals(1800, plan.allocatedOrders() + plan.unallocated.size());
        Set<String> seen = new HashSet<String>();
        for (Trip t : plan.trips) {
            for (Stop s : t.stops) assertTrue("order planned twice: " + s.order.id, seen.add(s.order.id));
        }
    }

    @Test
    public void allRulesHoldOnEveryTrip() {
        PlanResult plan = svc.optimize(new PlannerConfig());
        for (Trip t : plan.trips) {
            assertTrue(t.vehicle.isAvailable());
            assertTrue("capacity", t.loadKg <= t.vehicle.capacityKg + 1e-6);
            assertTrue("working minutes", t.endMin <= t.vehicle.maxWorkingMinutes + 1e-6);
            for (Stop s : t.stops) {
                assertEquals("hub", t.vehicle.hub, s.order.hub);
                assertTrue("vehicle class", t.vehicle.type.rank >= s.order.requiredType.rank);
            }
        }
    }

    @Test
    public void optimizedBeatsBaselineOnDistanceAndCost() {
        PlannerConfig cfg = new PlannerConfig();
        KpiCalculator calc = svc.kpis(cfg);
        KpiSet base = calc.baseline(svc.report.validOrders);
        KpiSet opt = calc.optimized(svc.optimize(cfg));
        assertEquals(77598.98, base.totalDistanceKm, 0.05);
        assertEquals(67.89, base.onTimeRatePct, 0.01);
        assertTrue(opt.totalDistanceKm < base.totalDistanceKm);
        assertTrue(opt.totalCostInr < base.totalCostInr);
        assertTrue(opt.loadUtilisationPct > base.loadUtilisationPct);
        assertEquals(100.0, opt.allocationRatePct, 0.0001);
    }
}
