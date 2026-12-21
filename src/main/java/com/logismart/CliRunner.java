package com.logismart;

import com.logismart.model.PlanResult;
import com.logismart.service.DeliveryService;
import com.logismart.service.KpiCalculator;
import com.logismart.service.KpiRow;
import com.logismart.service.KpiSet;
import com.logismart.service.PlannerConfig;
import java.util.List;

/** Prints validation and the baseline vs optimized KPI table in the console. */
public final class CliRunner {

    public static void run(DeliveryService svc, PlannerConfig cfg) {
        System.out.println("Orders valid: " + svc.report.validOrders.size()
                + " | rejected: " + svc.report.rejectedOrders);
        System.out.println("Vehicles usable: " + svc.report.usableVehicles.size()
                + " | not available: " + svc.report.excludedVehicles
                + " | rejected: " + svc.report.rejectedVehicles);
        PlanResult plan = svc.optimize(cfg);
        KpiCalculator calc = svc.kpis(cfg);
        KpiSet base = calc.baseline(svc.report.validOrders);
        KpiSet opt = calc.optimized(plan);
        List<KpiRow> rows = calc.compare(base, opt);
        System.out.println();
        System.out.println(String.format("%-28s %14s %14s %12s", "KPI", "Baseline", "Optimized", "Change"));
        for (KpiRow r : rows) {
            System.out.println(String.format("%-28s %14.1f %14.1f %12s", r.kpi + " (" + r.unit + ")",
                    r.baseline, r.optimized, r.change));
        }
        System.out.println();
        System.out.println("Trips: " + plan.trips.size() + " | planned orders: " + plan.allocatedOrders()
                + " | not planned: " + plan.unallocated.size());
    }
}
