package com.logismart.service;

import com.logismart.model.Order;
import com.logismart.model.ValidationIssue;
import com.logismart.model.Vehicle;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Business-rule checks done before optimization:
 * duplicate IDs, impossible numbers, unknown hubs/zones, bad delivery windows,
 * and vehicles that cannot be used (invalid values or not available).
 */
public final class Validator {

    public ValidationReport validate(List<Order> orders, List<Vehicle> vehicles, DistanceNetwork net,
                                     List<ValidationIssue> loaderIssues) {
        ValidationReport report = new ValidationReport();
        if (loaderIssues != null) {
            report.issues.addAll(loaderIssues);
            for (ValidationIssue i : loaderIssues) {
                if ("Order".equals(i.entity)) report.rejectedOrders++;
                if ("Vehicle".equals(i.entity)) report.rejectedVehicles++;
            }
        }
        checkOrders(orders, net, report);
        checkVehicles(vehicles, net, report);
        return report;
    }

    private void checkOrders(List<Order> orders, DistanceNetwork net, ValidationReport report) {
        Set<String> seen = new HashSet<String>();
        for (Order o : orders) {
            String problem = null;
            if (!seen.add(o.id)) {
                problem = "Duplicate Order_ID";
            } else if (o.weightKg <= 0) {
                problem = "Package weight must be more than 0 kg (found " + o.weightKg + ")";
            } else if (o.distanceKm <= 0) {
                problem = "Distance must be more than 0 km (found " + o.distanceKm + ")";
            } else if (o.serviceMin < 0) {
                problem = "Service time cannot be negative";
            } else if (!net.has(o.hub)) {
                problem = "Origin hub '" + o.hub + "' is not in the distance matrix";
            } else if (!net.has(o.zone)) {
                problem = "Destination zone '" + o.zone + "' is not in the distance matrix";
            } else if (!net.hasDistance(o.hub, o.zone) || !net.hasDistance(o.zone, o.hub)) {
                problem = "Distance between " + o.hub + " and " + o.zone + " is missing";
            } else if (o.windowEndMin < 0) {
                problem = "Delivery_Window '" + o.window + "' is not recognised";
            }
            if (problem == null) {
                report.validOrders.add(o);
            } else {
                report.rejectedOrders++;
                report.issues.add(ValidationIssue.error("Order", o.id, problem));
            }
        }
    }

    private void checkVehicles(List<Vehicle> vehicles, DistanceNetwork net, ValidationReport report) {
        Set<String> seen = new HashSet<String>();
        for (Vehicle v : vehicles) {
            String problem = null;
            if (!seen.add(v.id)) {
                problem = "Duplicate Vehicle_ID";
            } else if (v.capacityKg <= 0) {
                problem = "Capacity must be more than 0 kg";
            } else if (v.costPerKm <= 0) {
                problem = "Cost per km must be more than 0";
            } else if (v.maxWorkingMinutes <= 0) {
                problem = "Max working minutes must be more than 0";
            } else if (!net.has(v.hub)) {
                problem = "Hub '" + v.hub + "' is not in the distance matrix";
            }
            if (problem != null) {
                report.rejectedVehicles++;
                report.issues.add(ValidationIssue.error("Vehicle", v.id, problem));
            } else if (!v.isAvailable()) {
                report.excludedVehicles++;
                report.issues.add(ValidationIssue.info("Vehicle", v.id,
                        "Not used: availability is '" + v.availability + "'"));
            } else {
                report.usableVehicles.add(v);
            }
        }
    }
}
