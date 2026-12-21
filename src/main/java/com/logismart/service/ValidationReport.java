package com.logismart.service;

import com.logismart.model.Order;
import com.logismart.model.ValidationIssue;
import com.logismart.model.Vehicle;
import java.util.ArrayList;
import java.util.List;

/** Result of the data-quality checks: clean data to use plus every issue that was found. */
public final class ValidationReport {
    public final List<Order> validOrders = new ArrayList<Order>();
    public final List<Vehicle> usableVehicles = new ArrayList<Vehicle>();
    public final List<ValidationIssue> issues = new ArrayList<ValidationIssue>();
    public int rejectedOrders;
    public int rejectedVehicles;
    public int excludedVehicles;   // valid vehicles that are not available (e.g. in maintenance)

    public int errorCount() {
        int n = 0;
        for (ValidationIssue i : issues) if ("ERROR".equals(i.severity)) n++;
        return n;
    }
}
