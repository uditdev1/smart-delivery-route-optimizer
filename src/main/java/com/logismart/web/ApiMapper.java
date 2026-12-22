package com.logismart.web;

import com.logismart.model.Order;
import com.logismart.model.PlanResult;
import com.logismart.model.Stop;
import com.logismart.model.Trip;
import com.logismart.model.UnallocatedOrder;
import com.logismart.model.ValidationIssue;
import com.logismart.model.Vehicle;
import com.logismart.service.DeliveryService;
import com.logismart.service.KpiCalculator;
import com.logismart.service.KpiRow;
import com.logismart.service.KpiSet;
import com.logismart.service.PlannerConfig;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Turns service results into plain Maps/Lists that Json can write. No business logic here. */
public final class ApiMapper {

    private ApiMapper() {
    }

    // ------------------------------------------------------------------ /api/summary

    public static Map<String, Object> summary(DeliveryService svc) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("ordersRead", svc.ordersInFile);
        m.put("ordersValid", svc.report.validOrders.size());
        m.put("ordersRejected", svc.report.rejectedOrders);
        m.put("vehiclesRead", svc.vehiclesInFile);
        m.put("vehiclesUsable", svc.report.usableVehicles.size());
        m.put("vehiclesNotAvailable", svc.report.excludedVehicles);
        m.put("vehiclesRejected", svc.report.rejectedVehicles);

        Map<String, Integer> byHub = new TreeMap<String, Integer>();
        Map<String, Integer> byPriority = new TreeMap<String, Integer>();
        Map<String, Integer> byType = new TreeMap<String, Integer>();
        double totalWeight = 0;
        for (Order o : svc.report.validOrders) {
            inc(byHub, o.hub);
            inc(byPriority, o.priority.label);
            inc(byType, o.requiredType.label);
            totalWeight += o.weightKg;
        }
        m.put("ordersByHub", byHub);
        m.put("ordersByPriority", byPriority);
        m.put("ordersByVehicleType", byType);
        m.put("totalWeightKg", totalWeight);

        Map<String, Integer> fleet = new TreeMap<String, Integer>();
        for (Vehicle v : svc.report.usableVehicles) inc(fleet, v.hub + " | " + v.type.label);
        m.put("usableFleet", fleet);

        List<Object> issues = new ArrayList<Object>();
        for (ValidationIssue i : svc.report.issues) {
            Map<String, Object> x = new LinkedHashMap<String, Object>();
            x.put("severity", i.severity);
            x.put("entity", i.entity);
            x.put("where", i.where);
            x.put("message", i.message);
            issues.add(x);
        }
        m.put("issues", issues);

        KpiSet base = svc.kpis(new PlannerConfig()).baseline(svc.report.validOrders);
        m.put("baseline", kpiMap(base));
        return m;
    }

    private static void inc(Map<String, Integer> map, String key) {
        Integer n = map.get(key);
        map.put(key, n == null ? 1 : n + 1);
    }

    // ------------------------------------------------------------------ /api/optimize

    public static Map<String, Object> optimize(DeliveryService svc, PlannerConfig cfg) {
        PlanResult plan = svc.optimize(cfg);
        KpiCalculator calc = svc.kpis(cfg);
        KpiSet base = calc.baseline(svc.report.validOrders);
        KpiSet opt = calc.optimized(plan);

        Map<String, Object> m = new LinkedHashMap<String, Object>();
        Map<String, Object> c = new LinkedHashMap<String, Object>();
        c.put("speedKmph", cfg.speedKmph);
        c.put("localHopKm", cfg.localHopKm);
        c.put("maxDays", cfg.maxDays);
        c.put("usePriority", cfg.usePriority);
        c.put("multiDrop", cfg.multiDrop);
        c.put("allowLargerVehicle", cfg.allowLargerVehicle);
        m.put("config", c);
        m.put("baseline", kpiMap(base));
        m.put("optimized", kpiMap(opt));

        List<Object> rows = new ArrayList<Object>();
        for (KpiRow r : calc.compare(base, opt)) {
            Map<String, Object> x = new LinkedHashMap<String, Object>();
            x.put("kpi", r.kpi);
            x.put("unit", r.unit);
            x.put("baseline", r.baseline);
            x.put("optimized", r.optimized);
            x.put("change", r.change);
            x.put("lowerIsBetter", r.lowerIsBetter);
            x.put("improved", r.improved);
            rows.add(x);
        }
        m.put("comparison", rows);

        // per-day summary
        Map<Integer, double[]> perDay = new TreeMap<Integer, double[]>();
        for (Trip t : plan.trips) {
            double[] d = perDay.get(t.day);
            if (d == null) {
                d = new double[3];
                perDay.put(t.day, d);
            }
            d[0] += 1;
            d[1] += t.stops.size();
            d[2] += t.distanceKm;
        }
        List<Object> days = new ArrayList<Object>();
        for (Map.Entry<Integer, double[]> e : perDay.entrySet()) {
            Map<String, Object> x = new LinkedHashMap<String, Object>();
            x.put("day", e.getKey());
            x.put("trips", (int) e.getValue()[0]);
            x.put("orders", (int) e.getValue()[1]);
            x.put("distanceKm", e.getValue()[2]);
            days.add(x);
        }
        m.put("perDay", days);

        List<Object> trips = new ArrayList<Object>();
        int n = 0;
        for (Trip t : plan.trips) {
            n++;
            Map<String, Object> x = new LinkedHashMap<String, Object>();
            x.put("id", String.format("T%03d", n));
            x.put("day", t.day);
            x.put("hub", t.vehicle.hub);
            x.put("vehicleId", t.vehicle.id);
            x.put("vehicleType", t.vehicle.type.label);
            x.put("loadKg", t.loadKg);
            x.put("capacityKg", t.vehicle.capacityKg);
            x.put("distanceKm", t.distanceKm);
            x.put("costInr", t.cost());
            x.put("start", clock(t.startMin));
            x.put("end", clock(t.endMin));
            List<Object> stops = new ArrayList<Object>();
            for (Stop s : t.stops) {
                Map<String, Object> y = new LinkedHashMap<String, Object>();
                y.put("orderId", s.order.id);
                y.put("zone", s.order.zone);
                y.put("priority", s.order.priority.label);
                y.put("window", s.order.window);
                y.put("weightKg", s.order.weightKg);
                y.put("arrival", clock(s.arrivalMin));
                y.put("delayMin", s.delayMin);
                y.put("onTime", s.delayMin <= cfg.onTimeToleranceMin);
                stops.add(y);
            }
            x.put("stops", stops);
            trips.add(x);
        }
        m.put("trips", trips);

        List<Object> un = new ArrayList<Object>();
        for (UnallocatedOrder u : plan.unallocated) {
            Map<String, Object> x = new LinkedHashMap<String, Object>();
            x.put("orderId", u.order.id);
            x.put("hub", u.order.hub);
            x.put("zone", u.order.zone);
            x.put("weightKg", u.order.weightKg);
            x.put("reason", u.reason);
            un.add(x);
        }
        m.put("unallocated", un);
        return m;
    }

    private static Map<String, Object> kpiMap(KpiSet k) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("totalOrders", k.totalOrders);
        m.put("allocatedOrders", k.allocatedOrders);
        m.put("allocationRatePct", k.allocationRatePct);
        m.put("totalDistanceKm", k.totalDistanceKm);
        m.put("totalCostInr", k.totalCostInr);
        m.put("totalRouteMinutes", k.totalRouteMinutes);
        m.put("onTimeRatePct", k.onTimeRatePct);
        m.put("avgDelayMin", k.avgDelayMin);
        m.put("loadUtilisationPct", k.loadUtilisationPct);
        m.put("workingDays", k.workingDays);
        m.put("trips", k.trips);
        return m;
    }

    /** Minutes after 08:00 as a clock time, e.g. 95 gives "09:35". */
    static String clock(double minutesAfterEight) {
        int total = 8 * 60 + (int) Math.round(minutesAfterEight);
        return String.format("%02d:%02d", total / 60, total % 60);
    }
}
