package com.logismart.service;

import com.logismart.model.Order;
import com.logismart.model.Priority;
import com.logismart.model.ValidationIssue;
import com.logismart.model.Vehicle;
import com.logismart.model.VehicleType;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads the three CSV files. A bad row (missing or non-numeric value) is rejected with a clear
 * message and the program carries on. A missing file or missing column stops loading with a DataException.
 */
public final class DataLoader {

    private DataLoader() {
    }

    // ---------------------------------------------------------------- CSV basics

    /** Splits one CSV line. Handles quoted values that contain commas. */
    static String[] splitCsv(String line) {
        List<String> out = new ArrayList<String>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    cur.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                out.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        out.add(cur.toString());
        return out.toArray(new String[0]);
    }

    private static List<String[]> readRows(Path file) {
        if (file == null || !Files.exists(file)) {
            throw new DataException("Input file not found: " + file);
        }
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new DataException("Could not read file " + file + ": " + e.getMessage(), e);
        }
        List<String[]> rows = new ArrayList<String[]>();
        for (String line : lines) {
            if (line.trim().isEmpty()) continue;
            rows.add(splitCsv(line));
        }
        if (rows.isEmpty()) {
            throw new DataException("Input file is empty: " + file);
        }
        // remove a possible byte-order mark from the first header cell
        String[] header = rows.get(0);
        header[0] = header[0].replace("\uFEFF", "");
        return rows;
    }

    private static Map<String, Integer> headerIndex(String[] header, String file, String... required) {
        Map<String, Integer> idx = new HashMap<String, Integer>();
        for (int i = 0; i < header.length; i++) idx.put(header[i].trim(), i);
        for (String name : required) {
            if (!idx.containsKey(name)) {
                throw new DataException("Column '" + name + "' is missing in " + file);
            }
        }
        return idx;
    }

    /** Helper that reads the cells of one row and remembers if anything was wrong. */
    private static final class Row {
        private final String[] cells;
        private final Map<String, Integer> idx;
        private final String entity;
        private final String where;
        private final List<ValidationIssue> issues;
        boolean ok = true;

        Row(String[] cells, Map<String, Integer> idx, String entity, String where,
            List<ValidationIssue> issues) {
            this.cells = cells;
            this.idx = idx;
            this.entity = entity;
            this.where = where;
            this.issues = issues;
        }

        String text(String column) {
            Integer i = idx.get(column);
            if (i == null || i >= cells.length) return "";
            return cells[i].trim();
        }

        double number(String column) {
            String raw = text(column);
            if (raw.isEmpty()) {
                fail(column + " is missing");
                return 0;
            }
            try {
                double v = Double.parseDouble(raw);
                if (Double.isNaN(v) || Double.isInfinite(v)) {
                    fail(column + " '" + raw + "' is not a valid number");
                    return 0;
                }
                return v;
            } catch (NumberFormatException e) {
                fail(column + " '" + raw + "' is not a number");
                return 0;
            }
        }

        void fail(String message) {
            ok = false;
            issues.add(ValidationIssue.error(entity, where, message));
        }
    }

    // ---------------------------------------------------------------- orders

    public static LoadResult<Order> loadOrders(Path file) {
        List<String[]> rows = readRows(file);
        Map<String, Integer> idx = headerIndex(rows.get(0), String.valueOf(file),
                "Order_ID", "Origin_Hub", "Destination_Zone", "Distance_Km", "Package_Weight_Kg",
                "Priority", "Delivery_Window", "Required_Vehicle_Type", "Service_Time_Min",
                "Existing_Planned_Distance_Km", "Existing_Estimated_Time_Min", "Delay_Min",
                "Delivery_Status");
        LoadResult<Order> result = new LoadResult<Order>();
        for (int i = 1; i < rows.size(); i++) {
            String[] cells = rows.get(i);
            String id = cell(cells, idx, "Order_ID");
            String where = id.isEmpty() ? "row " + (i + 1) : id;
            Row r = new Row(cells, idx, "Order", where, result.issues);
            if (id.isEmpty()) r.fail("Order_ID is missing");
            String hub = r.text("Origin_Hub");
            String zone = r.text("Destination_Zone");
            if (hub.isEmpty()) r.fail("Origin_Hub is missing");
            if (zone.isEmpty()) r.fail("Destination_Zone is missing");
            double dist = r.number("Distance_Km");
            double weight = r.number("Package_Weight_Kg");
            Priority pr = Priority.fromLabel(r.text("Priority"));
            if (pr == null) r.fail("Priority '" + r.text("Priority") + "' is not High, Medium or Low");
            VehicleType vt = VehicleType.fromLabel(r.text("Required_Vehicle_Type"));
            if (vt == null) {
                r.fail("Required_Vehicle_Type '" + r.text("Required_Vehicle_Type") + "' is not known");
            }
            double service = r.number("Service_Time_Min");
            double exDist = r.number("Existing_Planned_Distance_Km");
            double exTime = r.number("Existing_Estimated_Time_Min");
            double delay = r.number("Delay_Min");
            if (r.ok) {
                result.items.add(new Order(id, hub, zone, dist, weight, pr, r.text("Delivery_Window"),
                        vt, service, exDist, exTime, delay, r.text("Delivery_Status")));
            }
        }
        return result;
    }

    private static String cell(String[] cells, Map<String, Integer> idx, String column) {
        Integer i = idx.get(column);
        return (i == null || i >= cells.length) ? "" : cells[i].trim();
    }

    // ---------------------------------------------------------------- vehicles

    public static LoadResult<Vehicle> loadVehicles(Path file) {
        List<String[]> rows = readRows(file);
        Map<String, Integer> idx = headerIndex(rows.get(0), String.valueOf(file),
                "Vehicle_ID", "Hub", "Vehicle_Type", "Capacity_Kg", "Cost_per_Km_INR",
                "Availability", "Max_Working_Minutes");
        LoadResult<Vehicle> result = new LoadResult<Vehicle>();
        for (int i = 1; i < rows.size(); i++) {
            String[] cells = rows.get(i);
            String id = cell(cells, idx, "Vehicle_ID");
            String where = id.isEmpty() ? "row " + (i + 1) : id;
            Row r = new Row(cells, idx, "Vehicle", where, result.issues);
            if (id.isEmpty()) r.fail("Vehicle_ID is missing");
            String hub = r.text("Hub");
            if (hub.isEmpty()) r.fail("Hub is missing");
            VehicleType vt = VehicleType.fromLabel(r.text("Vehicle_Type"));
            if (vt == null) r.fail("Vehicle_Type '" + r.text("Vehicle_Type") + "' is not known");
            double cap = r.number("Capacity_Kg");
            double cost = r.number("Cost_per_Km_INR");
            double mins = r.number("Max_Working_Minutes");
            if (r.ok) {
                result.items.add(new Vehicle(id, hub, vt, cap, cost, r.text("Availability"), (int) mins));
            }
        }
        return result;
    }

    // ---------------------------------------------------------------- distance matrix

    public static DistanceNetwork loadNetwork(Path file) {
        List<String[]> rows = readRows(file);
        String[] header = rows.get(0);
        DistanceNetwork net = new DistanceNetwork();
        for (int i = 1; i < rows.size(); i++) {
            String[] cells = rows.get(i);
            String from = cells[0].trim();
            for (int j = 1; j < header.length && j < cells.length; j++) {
                String raw = cells[j].trim();
                if (raw.isEmpty()) continue; // a missing distance is simply not added
                try {
                    net.put(from, header[j].trim(), Double.parseDouble(raw));
                } catch (NumberFormatException e) {
                    throw new DataException("Distance matrix: '" + raw + "' between " + from
                            + " and " + header[j].trim() + " is not a number");
                }
            }
        }
        return net;
    }
}
