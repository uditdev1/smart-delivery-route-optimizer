package com.logismart.service;

import com.logismart.model.Order;
import com.logismart.model.PlanResult;
import com.logismart.model.Vehicle;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Facade used by both the web layer and the command-line runner.
 * It loads and validates the data once, then runs the planner on request.
 */
public final class DeliveryService {

    public final DistanceNetwork network;
    public final ValidationReport report;
    public final int ordersInFile;
    public final int vehiclesInFile;

    public DeliveryService(Path dataDir) {
        LoadResult<Order> orders = DataLoader.loadOrders(dataDir.resolve("delivery_orders.csv"));
        LoadResult<Vehicle> vehicles = DataLoader.loadVehicles(dataDir.resolve("vehicle_master.csv"));
        this.network = DataLoader.loadNetwork(dataDir.resolve("zone_distance_matrix.csv"));
        List<com.logismart.model.ValidationIssue> loaderIssues = new ArrayList<com.logismart.model.ValidationIssue>();
        loaderIssues.addAll(orders.issues);
        loaderIssues.addAll(vehicles.issues);
        this.report = new Validator().validate(orders.items, vehicles.items, network, loaderIssues);
        this.ordersInFile = orders.items.size() + countRejectedAtLoad(orders);
        this.vehiclesInFile = vehicles.items.size() + countRejectedAtLoad(vehicles);
    }

    private static int countRejectedAtLoad(LoadResult<?> r) {
        return r.issues.size() > 0 ? countDistinctRows(r) : 0;
    }

    private static int countDistinctRows(LoadResult<?> r) {
        java.util.Set<String> rows = new java.util.HashSet<String>();
        for (com.logismart.model.ValidationIssue i : r.issues) rows.add(i.where);
        return rows.size();
    }

    public static Path defaultDataDir() {
        String env = System.getenv("DATA_DIR");
        return Paths.get(env == null || env.isEmpty() ? "data" : env);
    }

    public KpiCalculator kpis(PlannerConfig cfg) {
        return new KpiCalculator(report.usableVehicles, cfg);
    }

    public PlanResult optimize(PlannerConfig cfg) {
        return new RoutePlanner(network, cfg).plan(report.validOrders, report.usableVehicles);
    }
}
