package com.logismart.service;

import com.logismart.model.Order;
import com.logismart.model.PlanResult;
import com.logismart.model.Stop;
import com.logismart.model.Trip;
import com.logismart.model.Vehicle;
import com.logismart.model.VehicleType;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Calculates KPIs with the SAME definitions for the baseline and the optimized plan.
 *
 * Baseline = the existing plan in the data: one order per trip, on a vehicle of the required type.
 * Cost = distance x cost per km of the required vehicle type.
 */
public final class KpiCalculator {

    /** Cost per km and capacity for each vehicle type, taken from the usable vehicles. */
    private final Map<VehicleType, Double> costPerKm = new EnumMap<VehicleType, Double>(VehicleType.class);
    private final Map<VehicleType, Double> capacity = new EnumMap<VehicleType, Double>(VehicleType.class);
    private final List<Vehicle> vehicles;
    private final PlannerConfig cfg;

    public KpiCalculator(List<Vehicle> usableVehicles, PlannerConfig cfg) {
        this.vehicles = usableVehicles;
        this.cfg = cfg;
        for (Vehicle v : usableVehicles) {
            if (!costPerKm.containsKey(v.type)) {
                costPerKm.put(v.type, v.costPerKm);
                capacity.put(v.type, v.capacityKg);
            }
        }
    }

    public KpiSet baseline(List<Order> orders) {
        KpiSet k = new KpiSet();
        k.totalOrders = orders.size();
        k.allocatedOrders = orders.size();
        k.allocationRatePct = orders.isEmpty() ? 0 : 100.0;
        k.trips = orders.size();
        double weight = 0, cap = 0, delaySum = 0;
        int onTime = 0;
        Map<String, Double> minutesPerHub = new HashMap<String, Double>();
        for (Order o : orders) {
            k.totalDistanceKm += o.existingDistanceKm;
            Double c = costPerKm.get(o.requiredType);
            k.totalCostInr += o.existingDistanceKm * (c == null ? 0 : c);
            k.totalRouteMinutes += o.existingTimeMin;
            if ("On Time".equalsIgnoreCase(o.status)) onTime++;
            delaySum += o.delayMin;
            Double cp = capacity.get(o.requiredType);
            weight += o.weightKg;
            cap += (cp == null ? 0 : cp);
            Double m = minutesPerHub.get(o.hub);
            minutesPerHub.put(o.hub, (m == null ? 0 : m) + o.existingTimeMin);
        }
        k.onTimeRatePct = orders.isEmpty() ? 0 : onTime * 100.0 / orders.size();
        k.avgDelayMin = orders.isEmpty() ? 0 : delaySum / orders.size();
        k.loadUtilisationPct = cap == 0 ? 0 : weight / cap * 100.0;
        k.workingDays = estimateBaselineDays(minutesPerHub);
        return k;
    }

    /** Capacity-based estimate: the busiest hub decides how many working days the old plan needs. */
    private int estimateBaselineDays(Map<String, Double> minutesPerHub) {
        int days = 0;
        for (Map.Entry<String, Double> e : minutesPerHub.entrySet()) {
            double available = 0;
            for (Vehicle v : vehicles) {
                if (v.hub.equals(e.getKey())) available += v.maxWorkingMinutes;
            }
            if (available > 0) days = Math.max(days, (int) Math.ceil(e.getValue() / available));
        }
        return days;
    }

    public KpiSet optimized(PlanResult plan) {
        KpiSet k = new KpiSet();
        k.totalOrders = plan.totalOrders;
        k.allocatedOrders = plan.allocatedOrders();
        k.allocationRatePct = plan.totalOrders == 0 ? 0 : k.allocatedOrders * 100.0 / plan.totalOrders;
        k.trips = plan.trips.size();
        k.workingDays = plan.daysUsed();
        double load = 0, cap = 0, delaySum = 0;
        int onTime = 0;
        for (Trip t : plan.trips) {
            k.totalDistanceKm += t.distanceKm;
            k.totalCostInr += t.cost();
            k.totalRouteMinutes += t.durationMin();
            load += t.loadKg;
            cap += t.vehicle.capacityKg;
            for (Stop s : t.stops) {
                delaySum += s.delayMin;
                if (s.delayMin <= cfg.onTimeToleranceMin) onTime++;
            }
        }
        k.onTimeRatePct = k.allocatedOrders == 0 ? 0 : onTime * 100.0 / k.allocatedOrders;
        k.avgDelayMin = k.allocatedOrders == 0 ? 0 : delaySum / k.allocatedOrders;
        k.loadUtilisationPct = cap == 0 ? 0 : load / cap * 100.0;
        return k;
    }

    /** Builds the comparison table. Same order of rows every time. */
    public List<KpiRow> compare(KpiSet b, KpiSet o) {
        List<KpiRow> rows = new ArrayList<KpiRow>();
        rows.add(new KpiRow("Total distance", "km", b.totalDistanceKm, o.totalDistanceKm, true, false));
        rows.add(new KpiRow("Estimated cost", "INR", b.totalCostInr, o.totalCostInr, true, false));
        rows.add(new KpiRow("Total vehicle time", "min", b.totalRouteMinutes, o.totalRouteMinutes, true, false));
        rows.add(new KpiRow("Working days needed", "days", b.workingDays, o.workingDays, true, false));
        rows.add(new KpiRow("Vehicle load utilisation", "%", b.loadUtilisationPct, o.loadUtilisationPct, false, true));
        rows.add(new KpiRow("Orders planned", "%", b.allocationRatePct, o.allocationRatePct, false, true));
        rows.add(new KpiRow("On-time deliveries", "%", b.onTimeRatePct, o.onTimeRatePct, false, true));
        rows.add(new KpiRow("Average delay", "min", b.avgDelayMin, o.avgDelayMin, true, false));
        return rows;
    }
}
