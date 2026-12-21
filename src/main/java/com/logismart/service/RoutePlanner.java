package com.logismart.service;

import com.logismart.model.Order;
import com.logismart.model.PlanResult;
import com.logismart.model.Stop;
import com.logismart.model.Trip;
import com.logismart.model.UnallocatedOrder;
import com.logismart.model.Vehicle;
import com.logismart.model.VehicleType;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.TreeMap;

/**
 * The optimization logic (no web code in here, so it can be tested alone).
 *
 * METHOD (greedy heuristic, planned hub by hub and day by day):
 *  1. Every order goes into its hub's PriorityQueue (High priority first, then earliest window).
 *  2. Orders that can never be served (too heavy, no vehicle, trip too long) are flagged with a reason.
 *  3. Each day, each vehicle (cheapest type first) builds trips until its working minutes are used:
 *       - SEED: the most urgent waiting order the vehicle can carry.
 *       - NEAREST NEIGHBOUR: keep adding the nearest next stop while the load fits,
 *         the vehicle can still return to the hub in time, and the stop is not going to be late.
 *  4. Orders still waiting move to the next day.
 */
public final class RoutePlanner {

    private final DistanceNetwork net;
    private final PlannerConfig cfg;

    public RoutePlanner(DistanceNetwork net, PlannerConfig cfg) {
        this.net = net;
        this.cfg = cfg;
    }

    public PlanResult plan(List<Order> orders, List<Vehicle> vehicles) {
        Comparator<Order> byUrgency = urgencyComparator();

        // available vehicles grouped by hub, cheapest vehicle type first
        Map<String, List<Vehicle>> byHub = new TreeMap<String, List<Vehicle>>();
        for (Vehicle v : vehicles) {
            if (!v.isAvailable()) continue;
            List<Vehicle> list = byHub.get(v.hub);
            if (list == null) {
                list = new ArrayList<Vehicle>();
                byHub.put(v.hub, list);
            }
            list.add(v);
        }
        for (List<Vehicle> list : byHub.values()) {
            Collections.sort(list, new Comparator<Vehicle>() {
                @Override
                public int compare(Vehicle a, Vehicle b) {
                    if (a.type.rank != b.type.rank) return Integer.compare(a.type.rank, b.type.rank);
                    return a.id.compareTo(b.id);
                }
            });
        }

        // step 1 and 2: queue the plannable orders, flag the impossible ones
        Map<String, PriorityQueue<Order>> backlog = new TreeMap<String, PriorityQueue<Order>>();
        List<UnallocatedOrder> unallocated = new ArrayList<UnallocatedOrder>();
        for (Order o : orders) {
            String reason = findBlockingReason(o, byHub.get(o.hub));
            if (reason != null) {
                unallocated.add(new UnallocatedOrder(o, reason));
                continue;
            }
            PriorityQueue<Order> q = backlog.get(o.hub);
            if (q == null) {
                q = new PriorityQueue<Order>(16, byUrgency);
                backlog.put(o.hub, q);
            }
            q.add(o);
        }

        // step 3 and 4: day by day
        List<Trip> trips = new ArrayList<Trip>();
        for (int day = 1; day <= cfg.maxDays; day++) {
            boolean anyWaiting = false;
            for (Map.Entry<String, PriorityQueue<Order>> e : backlog.entrySet()) {
                PriorityQueue<Order> queue = e.getValue();
                if (queue.isEmpty()) continue;
                anyWaiting = true;
                // take today's pool out of the queue in priority order
                List<Order> pool = new ArrayList<Order>();
                while (!queue.isEmpty()) pool.add(queue.poll());
                for (Vehicle v : byHub.get(e.getKey())) {
                    double used = 0;
                    Trip trip;
                    while ((trip = buildTrip(day, v, pool, used, byHub.get(e.getKey()))) != null) {
                        trips.add(trip);
                        used = trip.endMin;
                    }
                }
                queue.addAll(pool); // leftovers wait for tomorrow
            }
            if (!anyWaiting) break;
        }

        // whatever is still waiting could not be fitted into the planning period
        for (PriorityQueue<Order> q : backlog.values()) {
            for (Order o : q) {
                unallocated.add(new UnallocatedOrder(o,
                        "Not scheduled within " + cfg.maxDays + " planning days (vehicle time used up)"));
            }
        }
        return new PlanResult(trips, unallocated, orders.size());
    }

    // ------------------------------------------------------------------ helpers

    private Comparator<Order> urgencyComparator() {
        final boolean prio = cfg.usePriority;
        return new Comparator<Order>() {
            @Override
            public int compare(Order a, Order b) {
                if (prio) {
                    if (a.priority.rank != b.priority.rank) {
                        return Integer.compare(a.priority.rank, b.priority.rank);
                    }
                    if (a.windowEndMin != b.windowEndMin) {
                        return Integer.compare(a.windowEndMin, b.windowEndMin);
                    }
                }
                return a.id.compareTo(b.id);
            }
        };
    }

    /** Returns why an order can never be planned, or null if it can. */
    String findBlockingReason(Order o, List<Vehicle> hubVehicles) {
        if (hubVehicles == null || hubVehicles.isEmpty()) {
            return "No available vehicle at " + o.hub;
        }
        Set<VehicleType> typesAtHub = typesOf(hubVehicles);
        double maxCap = 0;
        double bestLimit = 0;
        boolean eligibleFound = false;
        double roundTrip = cfg.travelMinutes(net.get(o.hub, o.zone) + net.get(o.zone, o.hub)) + o.serviceMin;
        for (Vehicle v : hubVehicles) {
            maxCap = Math.max(maxCap, v.capacityKg);
            if (canCarry(v, o, typesAtHub)) {
                eligibleFound = true;
                bestLimit = Math.max(bestLimit, v.maxWorkingMinutes);
            }
        }
        if (o.weightKg > maxCap) {
            return "Overweight: " + round(o.weightKg) + " kg is more than the largest available vehicle at "
                    + o.hub + " (" + round(maxCap) + " kg)";
        }
        if (!eligibleFound) {
            return "No compatible vehicle: needs " + o.requiredType.label + " or bigger with enough capacity at " + o.hub;
        }
        if (roundTrip > bestLimit) {
            return "Trip too long: needs " + round(roundTrip) + " min, more than the " + round(bestLimit)
                    + " min working limit";
        }
        return null;
    }

    private Set<VehicleType> typesOf(List<Vehicle> vehicles) {
        Set<VehicleType> types = new HashSet<VehicleType>();
        for (Vehicle v : vehicles) types.add(v.type);
        return types;
    }

    /**
     * Can this vehicle carry this order at all?
     * Same class: yes. Bigger class: only if allowed in the settings, or if the hub has no vehicle of the required class.
     * Smaller class: never. Weight must fit.
     */
    boolean canCarry(Vehicle v, Order o, Set<VehicleType> typesAtHub) {
        if (v.capacityKg < o.weightKg) return false;
        if (v.type == o.requiredType) return true;
        if (v.type.rank < o.requiredType.rank) return false;
        return cfg.allowLargerVehicle || !typesAtHub.contains(o.requiredType);
    }

    /** Builds one trip for the vehicle starting at 'startMin', or returns null if nothing fits. */
    private Trip buildTrip(int day, Vehicle v, List<Order> pool, double startMin, List<Vehicle> hubVehicles) {
        Set<VehicleType> typesAtHub = typesOf(hubVehicles);
        Order seed = pickSeed(v, pool, startMin, typesAtHub);
        if (seed == null) return null;

        List<Stop> stops = new ArrayList<Stop>();
        double load = seed.weightKg;
        double km = net.get(v.hub, seed.zone);
        double clock = startMin + cfg.travelMinutes(km);          // arrival at the first stop
        stops.add(new Stop(seed, clock));
        clock += seed.serviceMin;
        String here = seed.zone;
        pool.remove(seed);

        while (cfg.multiDrop) {
            Order best = null;
            double bestHop = 0;
            for (Order o : pool) {
                if (!canCarry(v, o, typesAtHub) || load + o.weightKg > v.capacityKg) continue;
                double hop = here.equals(o.zone) ? cfg.localHopKm : net.get(here, o.zone);
                double arrival = clock + cfg.travelMinutes(hop);
                if (arrival - o.windowEndMin > cfg.onTimeToleranceMin) continue;   // would be late
                double back = arrival + o.serviceMin + cfg.travelMinutes(net.get(o.zone, v.hub));
                if (back > v.maxWorkingMinutes) continue;                          // cannot get home in time
                if (best == null || isBetterNext(o, hop, best, bestHop)) {
                    best = o;
                    bestHop = hop;
                }
            }
            if (best == null) break;
            clock += cfg.travelMinutes(bestHop);
            stops.add(new Stop(best, clock));
            clock += best.serviceMin;
            km += bestHop;
            load += best.weightKg;
            here = best.zone;
            pool.remove(best);
        }

        double back = net.get(here, v.hub);
        km += back;
        clock += cfg.travelMinutes(back);
        return new Trip(day, v, stops, km, load, startMin, clock);
    }

    /** Nearest first; if equal distance, the more urgent order wins. */
    private boolean isBetterNext(Order o, double hop, Order best, double bestHop) {
        if (Math.abs(hop - bestHop) > 1e-9) return hop < bestHop;
        if (o.priority.rank != best.priority.rank) return o.priority.rank < best.priority.rank;
        return o.windowEndMin < best.windowEndMin;
    }

    /** Most urgent order that fits. Orders of the vehicle's own class are tried first. */
    private Order pickSeed(Vehicle v, List<Order> pool, double startMin, Set<VehicleType> typesAtHub) {
        for (int pass = 0; pass < 2; pass++) {
            for (Order o : pool) {
                boolean exact = o.requiredType == v.type;
                if ((pass == 0) != exact) continue;
                if (!canCarry(v, o, typesAtHub)) continue;
                double out = cfg.travelMinutes(net.get(v.hub, o.zone));
                double back = cfg.travelMinutes(net.get(o.zone, v.hub));
                if (startMin + out + o.serviceMin + back <= v.maxWorkingMinutes) return o;
            }
        }
        return null;
    }

    private static double round(double x) {
        return Math.round(x * 10.0) / 10.0;
    }
}
